package com.example.filter

import com.example.model.GameFilterStyle
import com.example.model.ReshadePreset
import com.example.model.ReshadeState
import com.example.model.ReshadeTechniqueSpec
import com.example.model.SpecialFxMode
import java.util.Locale
import kotlin.math.abs

data class CompiledShaderSpec(
    val fragmentSource: String,
    val cacheKey: String,
    val activePassCount: Int,
    val isPerformanceMode: Boolean,
    val usesTime: Boolean,
    val estimatedTaps: Int,
    val activeTechniques: List<String> = emptyList()
)

/**
 * Dynamic OpenGL ES 2.0 / WebGL 1.0 GLSL Fragment Shader Compiler for BOTH:
 * 1. **Optimized GeForce Freestyle**: compiles a minimal specialized fragment shader containing
 *    ONLY currently enabled filter modules (eliminates dead-code register pressure & branches).
 * 2. **Authentic ReShade FX Pipeline**: compiles ONLY checked `.fx` techniques in exact user
 *    pipeline order, with true **Performance Mode** (constant-folding all numeric parameters
 *    directly into GLSL `const` literals and stripping uniform overhead for maximum FPS).
 */
object ReshadeGlslCompiler {

    private fun glFloat(v: Float): String {
        val safe = if (v.isFinite()) v else 0f
        return String.format(Locale.US, "%.5f", safe)
    }

    /**
     * Builds a minimal specialized GLSL ES 1.00 fragment shader for GeForce Freestyle.
     * Cuts fragment shader instructions by 60-90% and drops register pressure dramatically
     * on mobile Adreno/Mali GPUs compared to running all 17 modules on every pixel.
     */
    fun compileFreestyleFragmentShader(
        style: GameFilterStyle?,
        externalOes: Boolean
    ): CompiledShaderSpec {
        val header = buildShaderHeader(externalOes)
        if (style == null) {
            val passthrough = """
                $header
                varying highp vec2 vTexCoord;
                varying mediump vec2 vScreenUv;
                void main() {
                    gl_FragColor = vec4(texture2D(uTexture, vTexCoord).rgb, 1.0);
                }
            """.trimIndent()
            return CompiledShaderSpec(
                fragmentSource = passthrough,
                cacheKey = "fs_pass_${if (externalOes) 1 else 0}",
                activePassCount = 0,
                isPerformanceMode = true,
                usesTime = false,
                estimatedTaps = 1
            )
        }

        val hasSplit = style.splitscreenEnabled
        val hasSpecialFx = style.specialFxEnabled && style.specialFxIntensity > 0.005f
        val hasRetroPix = hasSpecialFx && style.specialFxMode == SpecialFxMode.RETRO
        val hasPainterly = style.painterlyEnabled
        val hasDof = style.dofEnabled && (style.dofNearBlur > 0.005f || style.dofFarBlur > 0.005f)
        val hasSharpen = style.sharpenEnabled && style.sharpenAmount > 0.005f
        val hasSharpenPlus = style.sharpenPlusEnabled && (style.sharpenPlusIntensity > 0.005f || abs(style.sharpenPlusTextureDetails) > 0.005f)
        val hasDetails = style.detailsEnabled && (style.detailsSharpen > 0.005f || abs(style.detailsClarity) > 0.005f || abs(style.detailsHdrToning) > 0.005f || style.detailsBloom > 0.005f)
        val hasBc = style.brightnessContrastEnabled && (abs(style.effectiveExposure) > 0.005f || abs(style.contrast) > 0.005f || abs(style.highlights) > 0.005f || abs(style.shadows) > 0.005f || abs(style.gamma) > 0.005f)
        val hasColor = style.colorEnabled && (abs(style.temperature) > 0.005f || abs(style.colorVibrance) > 0.005f || style.tintIntensity > 0.005f)
        val hasColorblind = style.colorblindEnabled && style.colorblindIntensity > 0.005f
        val hasNight = style.nightModeEnabled && style.nightModeIntensity > 0.005f
        val hasMood = style.moodEnabled && style.moodIntensity > 0.005f
        val hasBw = style.blackWhiteEnabled && style.blackWhiteIntensity > 0.005f
        val hasSepia = style.sepiaEnabled && style.sepiaIntensity > 0.005f
        val hasOldFilm = style.oldFilmEnabled && style.oldFilmStrength > 0.005f
        val hasVignette = style.vignetteEnabled && abs(style.vignetteIntensity) > 0.005f
        val hasLetterbox = style.letterboxEnabled && (style.letterboxHeight > 0.004f || style.letterboxWidth > 0.004f)

        val mask = buildList {
            if (hasSplit) add("sp")
            if (hasSpecialFx) add("fx${style.specialFxMode.shaderIndex}")
            if (hasPainterly) add("pa")
            if (hasDof) add("df")
            if (hasSharpen) add("sh")
            if (hasSharpenPlus) add("sp2")
            if (hasDetails) add("dt")
            if (hasBc) add("bc")
            if (hasColor) add("cl")
            if (hasColorblind) add("cb")
            if (hasNight) add("nm")
            if (hasMood) add("md")
            if (hasBw) add("bw")
            if (hasSepia) add("se")
            if (hasOldFilm) add("of")
            if (hasVignette) add("vg")
            if (hasLetterbox) add("lb")
        }

        if (mask.isEmpty()) {
            val passthrough = """
                $header
                varying highp vec2 vTexCoord;
                varying mediump vec2 vScreenUv;
                void main() {
                    gl_FragColor = vec4(texture2D(uTexture, vTexCoord).rgb, 1.0);
                }
            """.trimIndent()
            return CompiledShaderSpec(
                fragmentSource = passthrough,
                cacheKey = "fs_pass_${if (externalOes) 1 else 0}",
                activePassCount = 0,
                isPerformanceMode = true,
                usesTime = false,
                estimatedTaps = 1
            )
        }

        val needsNeighbors = hasSharpen || hasSharpenPlus || hasPainterly ||
            (hasDetails && style.detailsSharpen > 0.005f) ||
            (hasSpecialFx && style.specialFxMode == SpecialFxMode.SKETCH)
        val needsRand = hasOldFilm || (hasSpecialFx && style.specialFxMode == SpecialFxMode.SKETCH)
        var taps = 1
        if (needsNeighbors) taps += 4
        if (hasSharpenPlus) taps += 4
        if (hasDetails) taps += 4
        if (hasDof) taps += 8
        if (hasPainterly) taps += 8

        val sb = StringBuilder(4096)
        sb.appendLine(header)
        sb.appendLine("varying highp vec2 vTexCoord;")
        sb.appendLine("varying mediump vec2 vScreenUv;")
        sb.appendLine("uniform highp vec2 uTexelSize;")
        if (hasOldFilm) sb.appendLine("uniform float uTime;")
        if (hasSplit) sb.appendLine("uniform vec2 uSplitParams;")
        if (hasSpecialFx) sb.appendLine("uniform vec2 uSpecialFxParams;")
        if (hasPainterly) sb.appendLine("uniform vec4 uPainterlyParams;")
        if (hasDof) {
            sb.appendLine("uniform vec4 uDofParams;")
            sb.appendLine("uniform float uDofFarBlur;")
        }
        if (hasSharpen) sb.appendLine("uniform vec4 uSharpenParams;")
        if (hasSharpenPlus) sb.appendLine("uniform vec4 uSharpenPlusParams;")
        if (hasDetails) {
            sb.appendLine("uniform vec4 uDetailsParams;")
            sb.appendLine("uniform float uDetailsBloom;")
        }
        if (hasBc) {
            sb.appendLine("uniform vec4 uBcParams1;")
            sb.appendLine("uniform vec4 uBcParams2;")
        }
        if (hasColor) {
            sb.appendLine("uniform vec4 uColorParams;")
            sb.appendLine("uniform vec3 uTintRgb;")
        }
        if (hasColorblind) sb.appendLine("uniform vec2 uColorblindParams;")
        if (hasNight) sb.appendLine("uniform float uNightModeInt;")
        if (hasMood) sb.appendLine("uniform vec2 uMoodParams;")
        if (hasBw) sb.appendLine("uniform vec2 uBwParams;")
        if (hasSepia) sb.appendLine("uniform float uSepiaInt;")
        if (hasOldFilm) {
            sb.appendLine("uniform vec4 uOldFilm1;")
            sb.appendLine("uniform vec4 uOldFilm2;")
        }
        if (hasVignette) sb.appendLine("uniform vec2 uVignetteParams;")
        if (hasLetterbox) sb.appendLine("uniform vec4 uLetterboxParams;")

        sb.appendLine("float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }")
        sb.appendLine("vec3 sampleTex(highp vec2 uv) { return texture2D(uTexture, clamp(uv, vec2(0.001), vec2(0.999))).rgb; }")
        if (needsRand) {
            sb.appendLine("float randHash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }")
        }
        if (hasColorblind) {
            sb.appendLine(DALTONIZE_HELPER)
        }
        if (hasMood) {
            sb.appendLine(MOOD_HELPER)
        }

        sb.appendLine("void main() {")
        sb.appendLine("  highp vec2 uv = vTexCoord;")
        sb.appendLine("  vec3 origColor = sampleTex(uv);")
        if (hasSplit) {
            sb.appendLine("""
              if (uSplitParams.x > 0.5) {
                if (abs(vScreenUv.x - uSplitParams.y) < 0.0028) { gl_FragColor = vec4(0.92, 1.0, 0.75, 1.0); return; }
                if (vScreenUv.x < uSplitParams.y) { gl_FragColor = vec4(origColor, 1.0); return; }
              }
            """.trimIndent())
        }
        sb.appendLine("  highp vec2 workUv = uv;")
        sb.appendLine("  vec3 col = origColor;")
        if (hasRetroPix) {
            sb.appendLine("""
              float pixSize = mix(1.0, 9.0, uSpecialFxParams.y);
              highp vec2 stepUv = uTexelSize * pixSize;
              workUv = (floor(uv / stepUv) + 0.5) * stepUv;
              col = sampleTex(workUv);
            """.trimIndent())
        }
        if (needsNeighbors || hasPainterly || hasDof || hasDetails) {
            sb.appendLine("  highp vec2 tx = uTexelSize;")
        }
        if (needsNeighbors) {
            sb.appendLine("""
              vec3 nL = sampleTex(workUv + vec2(-tx.x, 0.0));
              vec3 nR = sampleTex(workUv + vec2( tx.x, 0.0));
              vec3 nU = sampleTex(workUv + vec2(0.0, -tx.y));
              vec3 nD = sampleTex(workUv + vec2(0.0,  tx.y));
            """.trimIndent())
        }
        if (hasPainterly) {
            sb.appendLine("""
              float pRad = mix(1.2, 4.2, uPainterlyParams.z);
              highp vec2 rOff = tx * pRad;
              vec3 q1 = 0.25 * (col + sampleTex(workUv + vec2(-rOff.x, 0.0)) + sampleTex(workUv + vec2(0.0, -rOff.y)) + sampleTex(workUv + vec2(-rOff.x, -rOff.y)));
              vec3 q2 = 0.25 * (col + sampleTex(workUv + vec2( rOff.x, 0.0)) + sampleTex(workUv + vec2(0.0, -rOff.y)) + sampleTex(workUv + vec2( rOff.x, -rOff.y)));
              vec3 q3 = 0.25 * (col + sampleTex(workUv + vec2(-rOff.x, 0.0)) + sampleTex(workUv + vec2(0.0,  rOff.y)) + sampleTex(workUv + vec2(-rOff.x,  rOff.y)));
              vec3 q4 = 0.25 * (col + sampleTex(workUv + vec2( rOff.x, 0.0)) + sampleTex(workUv + vec2(0.0,  rOff.y)) + sampleTex(workUv + vec2( rOff.x,  rOff.y)));
              float d1 = abs(luma(q1) - luma(col)); float d2 = abs(luma(q2) - luma(col));
              float d3 = abs(luma(q3) - luma(col)); float d4 = abs(luma(q4) - luma(col));
              vec3 bestQ = q1; float bestD = d1;
              if (d2 < bestD) { bestD = d2; bestQ = q2; }
              if (d3 < bestD) { bestD = d3; bestQ = q3; }
              if (d4 < bestD) { bestQ = q4; }
              col = mix(bestQ, floor(bestQ * 14.0 + 0.5) / 14.0, 0.45);
              float pgx = luma(nR) - luma(nL); float pgy = luma(nD) - luma(nU);
              float pEdge = smoothstep(uPainterlyParams.w * 0.45, uPainterlyParams.w * 0.45 + 0.14, sqrt(pgx*pgx + pgy*pgy));
              col = mix(col, col * (1.0 - 0.85 * uPainterlyParams.y), pEdge);
            """.trimIndent())
        }
        if (hasDof) {
            sb.appendLine("""
              float distY = vScreenUv.y - uDofParams.z;
              float bandHalf = mix(0.04, 0.26, 1.0 - uDofParams.y);
              float blurPx = smoothstep(bandHalf, bandHalf + 0.34, abs(distY)) * ((distY > 0.0) ? uDofParams.w : uDofFarBlur) * 7.5;
              if (blurPx > 0.25) {
                highp vec2 b1 = tx * blurPx; highp vec2 b2 = b1 * 0.65;
                col = col * 0.16
                  + (sampleTex(workUv + vec2(b1.x, 0.0)) + sampleTex(workUv + vec2(-b1.x, 0.0))
                  +  sampleTex(workUv + vec2(0.0, b1.y)) + sampleTex(workUv + vec2(0.0, -b1.y))) * 0.11
                  + (sampleTex(workUv + vec2(b2.x, b2.y)) + sampleTex(workUv + vec2(-b2.x, b2.y))
                  +  sampleTex(workUv + vec2(b2.x, -b2.y)) + sampleTex(workUv + vec2(-b2.x, -b2.y))) * 0.10;
              }
            """.trimIndent())
        }
        if (hasSharpen) {
            sb.appendLine("""
              vec3 shHigh = col - 0.25 * (nL + nR + nU + nD);
              float shGate = smoothstep(uSharpenParams.z * 0.095, uSharpenParams.z * 0.095 + 0.04, abs(luma(shHigh)));
              col = clamp(col + shHigh * (uSharpenParams.y * 2.2) * shGate, 0.0, 1.0);
            """.trimIndent())
        }
        if (hasSharpenPlus) {
            sb.appendLine("""
              vec3 blur8 = (nL + nR + nU + nD) * 0.15 + (
                sampleTex(workUv + vec2(-tx.x, -tx.y)) + sampleTex(workUv + vec2(tx.x, -tx.y)) +
                sampleTex(workUv + vec2(-tx.x,  tx.y)) + sampleTex(workUv + vec2(tx.x,  tx.y))) * 0.10;
              vec3 spDet = col - blur8;
              float uiGuard = 1.0 - smoothstep(0.18, 0.42, abs(luma(spDet)));
              col = clamp(col + clamp(spDet * (uSharpenPlusParams.y * 1.9 + uSharpenPlusParams.z * 1.6 * uiGuard), vec3(-0.28), vec3(0.28)), 0.0, 1.0);
            """.trimIndent())
        }
        if (hasDetails) {
            sb.appendLine("""
              highp vec2 wide = tx * 3.0;
              vec3 wideBlur = 0.25 * (sampleTex(workUv + vec2(-wide.x, 0.0)) + sampleTex(workUv + vec2(wide.x, 0.0)) +
                sampleTex(workUv + vec2(0.0, -wide.y)) + sampleTex(workUv + vec2(0.0, wide.y)));
            """.trimIndent())
            if (needsNeighbors) {
                sb.appendLine("  if (uDetailsParams.y > 0.005) col = clamp(col + (col - 0.25*(nL+nR+nU+nD)) * (uDetailsParams.y * 1.6), 0.0, 1.0);")
            }
            sb.appendLine("""
              if (abs(uDetailsParams.z) > 0.005) {
                float dy = luma(col);
                col = clamp(col + (col - wideBlur) * (uDetailsParams.z * 1.35) * (0.35 + 0.65 * (1.0 - abs(dy * 2.0 - 1.0))), 0.0, 1.0);
              }
              if (abs(uDetailsParams.w) > 0.005) {
                float hy = luma(col);
                col = clamp(col + vec3(pow(1.0 - hy, 2.2) * uDetailsParams.w * 0.34 - pow(hy, 2.4) * uDetailsParams.w * 0.16) + (col - wideBlur) * (uDetailsParams.w * 0.45), 0.0, 1.0);
              }
              if (uDetailsBloom > 0.005) col = clamp(col + max(wideBlur - vec3(0.62), vec3(0.0)) * (uDetailsBloom * 1.65), 0.0, 1.0);
            """.trimIndent())
        }
        if (hasBc) {
            sb.appendLine("""
              col = clamp(col * pow(2.0, uBcParams1.y * 1.35), 0.0, 1.0);
              float y1 = luma(col);
              col = clamp(col + col * (uBcParams1.w * 0.48) * smoothstep(0.48, 0.98, y1), 0.0, 1.0);
              float shMask = pow(1.0 - smoothstep(0.0, 0.62, y1), 1.6);
              col = (uBcParams2.x >= 0.0)
                ? clamp(col + (1.0 - col) * (uBcParams2.x * 0.44) * shMask, 0.0, 1.0)
                : clamp(col * (1.0 + uBcParams2.x * 0.55 * shMask), 0.0, 1.0);
              col = clamp((col - 0.5) * (1.0 + uBcParams1.z * 0.85) + 0.5, 0.0, 1.0);
              col = pow(max(col, vec3(0.0001)), vec3(pow(2.0, -uBcParams2.y * 0.85)));
            """.trimIndent())
        }
        if (hasColor) {
            sb.appendLine("""
              col.r = clamp(col.r * (1.0 + uColorParams.y * 0.24), 0.0, 1.0);
              col.g = clamp(col.g * (1.0 + uColorParams.y * 0.04), 0.0, 1.0);
              col.b = clamp(col.b * (1.0 - uColorParams.y * 0.28), 0.0, 1.0);
              float curSat = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
              float cy = luma(col);
              col = clamp(mix(vec3(cy), col, max(1.0 + uColorParams.z * (1.0 - curSat * 0.72), 0.0)), 0.0, 1.0);
              if (uColorParams.w > 0.005) {
                float yT = luma(col);
                vec3 tinted = mix(col * (0.45 + uTintRgb * 0.85), vec3(yT) * (uTintRgb * 1.15 + 0.15), 0.45);
                col = clamp(mix(col, tinted, uColorParams.w * 0.78), 0.0, 1.0);
              }
            """.trimIndent())
        }
        if (hasColorblind) sb.appendLine("  col = applyDaltonize(col, uColorblindParams.x, uColorblindParams.y);")
        if (hasNight) {
            sb.appendLine("  col = vec3(min(col.r * (1.0 + uNightModeInt * 0.08), 1.0), col.g * (1.0 - uNightModeInt * 0.14), col.b * (1.0 - uNightModeInt * 0.62));")
        }
        if (hasMood) sb.appendLine("  col = applyMood(col, uMoodParams.x, uMoodParams.y);")
        if (hasBw) {
            sb.appendLine("""
              float bwy = luma(col); vec3 bwCol = vec3(bwy);
              if (uBwParams.x > 0.5 && uBwParams.x < 1.5) bwCol = vec3(bwy * 1.08, bwy * 1.01, bwy * 0.88);
              else if (uBwParams.x >= 1.5 && uBwParams.x < 2.5) bwCol = vec3(bwy * 0.90, bwy * 0.99, bwy * 1.12);
              else if (uBwParams.x >= 2.5) bwCol = vec3(clamp((bwy - 0.5) * 1.48 + 0.5, 0.0, 1.0));
              col = mix(col, clamp(bwCol, 0.0, 1.0), uBwParams.y);
            """.trimIndent())
        }
        if (hasSepia) {
            sb.appendLine("  col = mix(col, clamp(vec3(dot(col, vec3(0.393,0.769,0.189)), dot(col, vec3(0.349,0.686,0.168)), dot(col, vec3(0.272,0.534,0.131))), 0.0, 1.0), uSepiaInt);")
        }
        if (hasOldFilm) {
            sb.appendLine("""
              vec3 film = clamp(col * pow(2.0, uOldFilm1.z * 1.2), 0.0, 1.0);
              film = clamp((film - 0.5) * (1.0 + uOldFilm1.w * 0.9) + 0.5, 0.0, 1.0);
              film = pow(max(film, vec3(0.0001)), vec3(pow(2.0, -uOldFilm1.y * 0.8)));
              float fy = luma(film);
              vec3 vintage = mix(vec3(fy * 1.06, fy * 0.98, fy * 0.82), film, 0.35) * 0.90 + vec3(0.06, 0.05, 0.03);
              if (uOldFilm2.z > 0.005) {
                float dirt = uOldFilm2.z;
                float flicker = 1.0 + (randHash(vec2(floor(uTime * 14.0), 1.7)) - 0.5) * 0.14 * dirt;
                float grain = (randHash(vScreenUv * 520.0 + vec2(uTime * 37.0, uTime * 19.0)) - 0.5) * 0.24 * dirt;
                float scratchX = fract(randHash(vec2(floor(uTime * 4.5), 9.1)));
                float scratch = smoothstep(0.0032, 0.0, abs(vScreenUv.x - scratchX)) * 0.42 * dirt;
                vintage = clamp(vintage * flicker + vec3(grain + scratch), 0.0, 1.0);
              }
              vintage *= (1.0 - smoothstep(0.32, 0.84, distance(vScreenUv, vec2(0.5))) * uOldFilm2.x * 0.82);
              col = mix(col, clamp(vintage, 0.0, 1.0), uOldFilm2.y);
            """.trimIndent())
        }
        if (hasSpecialFx) {
            when (style.specialFxMode) {
                SpecialFxMode.RETRO -> sb.appendLine("""
                  float rLevels = mix(24.0, 6.0, uSpecialFxParams.y);
                  vec3 rQuant = floor(col * rLevels + 0.5) / rLevels;
                  float rScan = 1.0 - (sin(vScreenUv.y * 420.0) * 0.5 + 0.5) * 0.16 * uSpecialFxParams.y;
                  col = mix(col, rQuant * rScan, uSpecialFxParams.y);
                """.trimIndent())
                SpecialFxMode.SKETCH -> sb.appendLine("""
                  float sgx = luma(nR) - luma(nL); float sgy = luma(nD) - luma(nU);
                  float sEdge = clamp(sqrt(sgx*sgx + sgy*sgy) * 5.2, 0.0, 1.0);
                  vec3 paper = vec3(0.95, 0.93, 0.88) + vec3((randHash(floor(vScreenUv * 260.0)) - 0.5) * 0.08);
                  col = mix(col, mix(vec3(0.11, 0.11, 0.14), paper, clamp((1.0 - sEdge) * (0.45 + 0.55 * smoothstep(0.12, 0.85, luma(col))), 0.0, 1.0)), uSpecialFxParams.y);
                """.trimIndent())
                SpecialFxMode.HALFTONE -> sb.appendLine("""
                  vec2 hp = vScreenUv * vec2(140.0, 82.0);
                  vec2 hRot = vec2(0.866025 * hp.x - 0.5 * hp.y, 0.5 * hp.x + 0.866025 * hp.y);
                  float dotR = sqrt(clamp(1.0 - luma(col), 0.0, 1.0)) * 0.56;
                  float dotM = smoothstep(dotR - 0.06, dotR + 0.06, length(fract(hRot) - 0.5));
                  col = mix(col, mix(col * 0.22, min(col * 1.18 + 0.06, vec3(1.0)), dotM), uSpecialFxParams.y);
                """.trimIndent())
            }
        }
        if (hasVignette) {
            sb.appendLine("""
              float vm = smoothstep(0.28, 0.82, distance(vScreenUv, vec2(0.5)));
              col = (uVignetteParams.y >= 0.0) ? col * (1.0 - vm * uVignetteParams.y * 0.85) : mix(col, vec3(1.0), vm * (-uVignetteParams.y) * 0.55);
            """.trimIndent())
        }
        if (hasLetterbox) {
            sb.appendLine("""
              if (vScreenUv.y < uLetterboxParams.y || vScreenUv.y > (1.0 - uLetterboxParams.y) ||
                  vScreenUv.x < uLetterboxParams.z || vScreenUv.x > (1.0 - uLetterboxParams.z)) { col = vec3(0.0); }
            """.trimIndent())
        }
        sb.appendLine("  gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);")
        sb.appendLine("}")

        val key = "fs_${if (externalOes) 1 else 0}_${mask.joinToString("_")}"
        return CompiledShaderSpec(
            fragmentSource = sb.toString(),
            cacheKey = key,
            activePassCount = mask.size,
            isPerformanceMode = false,
            usesTime = hasOldFilm && style.oldFilmDirtStrength > 0.005f,
            estimatedTaps = taps,
            activeTechniques = mask
        )
    }

    /**
     * Compiles an authentic sequential **ReShade FX** GLSL ES 1.00 fragment shader.
     *
     * Key differences from GeForce Freestyle:
     * - Emits ONLY checked `.fx` techniques in the **exact user-configured execution order**!
     * - In **Performance Mode** (`state.performanceMode == true`), constant-folds every parameter
     *   directly into GLSL `const float` literals, eliminating uniform reads & dynamic branches
     *   for maximum mobile GPU FPS.
     * - In **Configuration Mode** (`performanceMode == false`), exposes per-technique `uniform float`
     *   handles (`u_rs_<id>_<param>`) so sliders update instantaneously at 120Hz with zero recompile!
     */
    fun compileReshadeFragmentShader(
        state: ReshadeState,
        externalOes: Boolean
    ): CompiledShaderSpec {
        val preset = state.activePreset
        val activeSpecs = if (state.effectsEnabled) preset.activeOrderedSpecs() else emptyList()
        val header = buildShaderHeader(externalOes)

        if (activeSpecs.isEmpty()) {
            val passthrough = """
                $header
                varying highp vec2 vTexCoord;
                varying mediump vec2 vScreenUv;
                void main() {
                    gl_FragColor = vec4(texture2D(uTexture, vTexCoord).rgb, 1.0);
                }
            """.trimIndent()
            return CompiledShaderSpec(
                fragmentSource = passthrough,
                cacheKey = "rs_pass_${if (externalOes) 1 else 0}_${if (state.effectsEnabled) 1 else 0}",
                activePassCount = 0,
                isPerformanceMode = state.performanceMode,
                usesTime = false,
                estimatedTaps = 1
            )
        }

        val perf = state.performanceMode
        val usesTime = activeSpecs.any { it.usesTime }
        val totalTaps = 1 + activeSpecs.sumOf { it.cost.estimatedTaps }
        val needsOrigSnapshot = state.splitCompareEnabled || activeSpecs.any { it == ReshadeTechniqueSpec.SPLITSCREEN }

        fun pExpr(spec: ReshadeTechniqueSpec, key: String): String {
            return if (perf) {
                glFloat(preset.paramValue(spec, key))
            } else {
                uniformName(spec.id, key)
            }
        }

        val sb = StringBuilder(4096)
        sb.appendLine(header)
        sb.appendLine("varying highp vec2 vTexCoord;")
        sb.appendLine("varying mediump vec2 vScreenUv;")
        sb.appendLine("uniform highp vec2 uTexelSize;")
        if (usesTime) sb.appendLine("uniform float uTime;")

        if (!perf) {
            activeSpecs.forEach { spec ->
                spec.params.forEach { p ->
                    sb.appendLine("uniform float ${uniformName(spec.id, p.key)};")
                }
            }
        }
        if (state.splitCompareEnabled) {
            sb.appendLine("uniform float u_rs_split_pos;")
            sb.appendLine("uniform float u_rs_split_mode;")
        }

        sb.appendLine("float rsLuma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }")
        sb.appendLine("vec3 rsSample(highp vec2 uv) { return texture2D(uTexture, clamp(uv, vec2(0.001), vec2(0.999))).rgb; }")

        if (activeSpecs.any { it == ReshadeTechniqueSpec.FILM_GRAIN }) {
            sb.appendLine("float rsHash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }")
        }
        if (activeSpecs.any { it == ReshadeTechniqueSpec.DALTONIZE }) {
            sb.appendLine(DALTONIZE_HELPER)
        }
        if (activeSpecs.any { it == ReshadeTechniqueSpec.ASCII }) {
            sb.appendLine(ASCII_GLYPH_HELPER)
        }

        sb.appendLine("void main() {")
        sb.appendLine("  highp vec2 uv = vTexCoord;")
        sb.appendLine("  highp vec2 tx = uTexelSize;")
        sb.appendLine("  vec3 col = rsSample(uv);")
        if (needsOrigSnapshot) {
            sb.appendLine("  vec3 rsOrig = col;")
        }

        // Emit each enabled .fx technique in the exact user pipeline order!
        activeSpecs.forEach { spec ->
            sb.appendLine("  // === Pass: ${spec.displayTitle} ===")
            when (spec) {
                ReshadeTechniqueSpec.FXAA -> emitFxaa(sb, pExpr(spec, "subpix"), pExpr(spec, "edge_threshold"), pExpr(spec, "edge_min"))
                ReshadeTechniqueSpec.CAS -> emitCas(sb, pExpr(spec, "contrast"), pExpr(spec, "sharpening"))
                ReshadeTechniqueSpec.LUMA_SHARPEN -> emitLumaSharpen(sb, pExpr(spec, "strength"), pExpr(spec, "clamp"), pExpr(spec, "offset_bias"))
                ReshadeTechniqueSpec.FAKE_HDR -> emitFakeHdr(sb, pExpr(spec, "power"), pExpr(spec, "radius1"), pExpr(spec, "radius2"))
                ReshadeTechniqueSpec.CLARITY -> emitClarity(sb, pExpr(spec, "strength"), pExpr(spec, "radius"), pExpr(spec, "blend_mode"))
                ReshadeTechniqueSpec.BLOOM -> emitBloom(sb, pExpr(spec, "intensity"), pExpr(spec, "threshold"), pExpr(spec, "saturation"), pExpr(spec, "spread"))
                ReshadeTechniqueSpec.LIFT_GAMMA_GAIN -> emitLiftGammaGain(sb, spec, ::pExpr)
                ReshadeTechniqueSpec.LEVELS -> emitLevels(sb, pExpr(spec, "black_point"), pExpr(spec, "white_point"))
                ReshadeTechniqueSpec.CURVES -> emitCurves(sb, pExpr(spec, "mode"), pExpr(spec, "formula"), pExpr(spec, "contrast"))
                ReshadeTechniqueSpec.TONEMAP -> emitTonemap(sb, pExpr(spec, "gamma"), pExpr(spec, "exposure"), pExpr(spec, "saturation"), pExpr(spec, "bleach"), pExpr(spec, "defog"))
                ReshadeTechniqueSpec.TECHNICOLOR2 -> emitTechnicolor2(sb, pExpr(spec, "strength"), pExpr(spec, "brightness"), pExpr(spec, "saturation"))
                ReshadeTechniqueSpec.DPX -> emitDpx(sb, spec, ::pExpr)
                ReshadeTechniqueSpec.COLOR_MATRIX -> emitColorMatrix(sb, pExpr(spec, "strength"), pExpr(spec, "red_boost"), pExpr(spec, "green_boost"), pExpr(spec, "blue_boost"))
                ReshadeTechniqueSpec.VIBRANCE -> emitVibrance(sb, pExpr(spec, "vibrance"), pExpr(spec, "r_bal"), pExpr(spec, "g_bal"), pExpr(spec, "b_bal"))
                ReshadeTechniqueSpec.DALTONIZE -> emitDaltonize(sb, pExpr(spec, "type"), pExpr(spec, "strength"))
                ReshadeTechniqueSpec.CHROMATIC_ABERRATION -> emitChromaticAberration(sb, pExpr(spec, "shift_x"), pExpr(spec, "shift_y"), pExpr(spec, "strength"))
                ReshadeTechniqueSpec.CARTOON -> emitCartoon(sb, pExpr(spec, "power"), pExpr(spec, "edge_slope"))
                ReshadeTechniqueSpec.ASCII -> emitAscii(sb, spec, ::pExpr)
                ReshadeTechniqueSpec.CRT_GEOM -> emitCrtGeom(sb, pExpr(spec, "curvature"), pExpr(spec, "scanlines"), pExpr(spec, "grille"))
                ReshadeTechniqueSpec.FILM_GRAIN -> emitFilmGrain(sb, pExpr(spec, "intensity"), pExpr(spec, "variance"), pExpr(spec, "snr"))
                ReshadeTechniqueSpec.VIGNETTE -> emitVignette(sb, pExpr(spec, "amount"), pExpr(spec, "radius"), pExpr(spec, "slope"))
                ReshadeTechniqueSpec.COLOURFULNESS -> emitColourfulness(sb, pExpr(spec, "colourfulness"), pExpr(spec, "lim_luma"))
                ReshadeTechniqueSpec.MONOCHROME -> emitMonochrome(sb, pExpr(spec, "saturation"), pExpr(spec, "contrast"))
                ReshadeTechniqueSpec.SEPIA -> emitSepia(sb, pExpr(spec, "strength"), pExpr(spec, "tint_r"), pExpr(spec, "tint_g"), pExpr(spec, "tint_b"))
                ReshadeTechniqueSpec.BORDER -> emitBorder(sb, pExpr(spec, "border_x"), pExpr(spec, "border_y"))
                ReshadeTechniqueSpec.SPLITSCREEN -> emitSplitscreen(sb, pExpr(spec, "mode"), pExpr(spec, "position"))
            }
        }

        if (state.splitCompareEnabled) {
            sb.appendLine("  // === Global Before/After Split-Screen Comparison ===")
            emitSplitscreen(sb, "u_rs_split_mode", "u_rs_split_pos")
        }

        sb.appendLine("  gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);")
        sb.appendLine("}")

        val orderSig = activeSpecs.joinToString(">") { it.id }
        val splitSig = if (state.splitCompareEnabled) "_split" else ""
        val perfHash = if (perf) {
            val paramSig = activeSpecs.joinToString("|") { s ->
                s.params.joinToString(",") { p -> "${p.key}=${glFloat(preset.paramValue(s, p.key))}" }
            }
            "perf_${paramSig.hashCode()}"
        } else {
            "cfg"
        }

        return CompiledShaderSpec(
            fragmentSource = sb.toString(),
            cacheKey = "rs_${if (externalOes) 1 else 0}_${orderSig}_${perfHash}$splitSig",
            activePassCount = activeSpecs.size,
            isPerformanceMode = perf,
            usesTime = usesTime,
            estimatedTaps = totalTaps,
            activeTechniques = activeSpecs.map { it.displayTitle }
        )
    }

    fun uniformName(effectId: String, paramKey: String): String = "u_rs_${effectId}_$paramKey"

    /** Returns flat map of uniformName -> float value for live ReShade uniform uploads. */
    fun collectReshadeUniformValues(preset: ReshadePreset): Map<String, Float> {
        val out = LinkedHashMap<String, Float>()
        preset.activeOrderedSpecs().forEach { spec ->
            spec.params.forEach { p ->
                out[uniformName(spec.id, p.key)] = preset.paramValue(spec, p.key)
            }
        }
        return out
    }

    /** Returns all active runtime uniforms including global Before/After split-screen parameters. */
    fun collectReshadeStateUniformValues(state: ReshadeState): Map<String, Float> {
        val out = LinkedHashMap<String, Float>()
        if (!state.performanceMode) {
            out.putAll(collectReshadeUniformValues(state.activePreset))
        }
        if (state.splitCompareEnabled) {
            out["u_rs_split_pos"] = state.splitComparePosition.coerceIn(0.02f, 0.98f)
            out["u_rs_split_mode"] = state.splitCompareMode.coerceIn(0, 2).toFloat()
        }
        return out
    }

    private fun buildShaderHeader(externalOes: Boolean): String = if (externalOes) {
        "#extension GL_OES_EGL_image_external : require\nprecision mediump float;\nuniform samplerExternalOES uTexture;"
    } else {
        "precision mediump float;\nuniform sampler2D uTexture;"
    }

    private fun emitFxaa(sb: StringBuilder, subpix: String, edgeThresh: String, edgeMin: String) {
        sb.appendLine("""
          {
            vec3 rgbNW = rsSample(uv + vec2(-tx.x, -tx.y));
            vec3 rgbNE = rsSample(uv + vec2( tx.x, -tx.y));
            vec3 rgbSW = rsSample(uv + vec2(-tx.x,  tx.y));
            vec3 rgbSE = rsSample(uv + vec2( tx.x,  tx.y));
            float lM = rsLuma(col); float lNW = rsLuma(rgbNW); float lNE = rsLuma(rgbNE);
            float lSW = rsLuma(rgbSW); float lSE = rsLuma(rgbSE);
            float lMin = min(lM, min(min(lNW, lNE), min(lSW, lSE)));
            float lMax = max(lM, max(max(lNW, lNE), max(lSW, lSE)));
            float lRange = lMax - lMin;
            if (lRange >= max($edgeMin, lMax * $edgeThresh)) {
              vec2 dir = vec2(-((lNW + lNE) - (lSW + lSE)), ((lNW + lSW) - (lNE + lSE)));
              float dirReduce = max((lNW + lNE + lSW + lSE) * 0.03125, 0.0078125);
              float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
              dir = clamp(dir * rcpDirMin, vec2(-4.0), vec2(4.0)) * tx;
              vec3 rgbA = 0.5 * (rsSample(uv + dir * -0.1667) + rsSample(uv + dir * 0.1667));
              vec3 rgbB = rgbA * 0.5 + 0.25 * (rsSample(uv + dir * -0.5) + rsSample(uv + dir * 0.5));
              float lB = rsLuma(rgbB);
              vec3 fxaaCol = (lB < lMin || lB > lMax) ? rgbA : rgbB;
              col = mix(col, fxaaCol, $subpix);
            }
          }
        """.trimIndent())
    }

    private fun emitCas(sb: StringBuilder, contrast: String, sharpening: String) {
        // Authentic AMD FidelityFX CAS 5-tap contrast-adaptive sharpening
        sb.appendLine("""
          {
            vec3 b = rsSample(uv + vec2(0.0, -tx.y));
            vec3 d = rsSample(uv + vec2(-tx.x, 0.0));
            vec3 f = rsSample(uv + vec2( tx.x, 0.0));
            vec3 h = rsSample(uv + vec2(0.0,  tx.y));
            vec3 mn = min(col, min(min(b, d), min(f, h)));
            vec3 mx = max(col, max(max(b, d), max(f, h)));
            vec3 rcpM = 1.0 / max(mx, vec3(0.0001));
            vec3 amp = clamp(min(mn, 1.0 - mx) * rcpM, 0.0, 1.0);
            amp = sqrt(amp);
            float peak = -1.0 / mix(8.0, 5.0, clamp($contrast, 0.0, 1.0));
            vec3 w = amp * peak;
            vec3 casOut = (col + (b + d + f + h) * w) / (1.0 + 4.0 * w);
            col = mix(col, clamp(casOut, 0.0, 1.0), clamp($sharpening, 0.0, 1.0));
          }
        """.trimIndent())
    }

    private fun emitLumaSharpen(sb: StringBuilder, strength: String, clampLim: String, bias: String) {
        sb.appendLine("""
          {
            highp vec2 o = tx * $bias;
            vec3 blur = 0.25 * (rsSample(uv + vec2(-o.x, 0.0)) + rsSample(uv + vec2(o.x, 0.0)) +
              rsSample(uv + vec2(0.0, -o.y)) + rsSample(uv + vec2(0.0, o.y)));
            float sharpLuma = dot(col - blur, vec3(0.2126, 0.7152, 0.0722)) * ($strength * 1.5);
            sharpLuma = clamp(sharpLuma, -$clampLim, $clampLim);
            col = clamp(col + vec3(sharpLuma), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitFakeHdr(sb: StringBuilder, power: String, radius1: String, radius2: String) {
        sb.appendLine("""
          {
            highp vec2 r1 = tx * ($radius1 * 2.2);
            highp vec2 r2 = tx * ($radius2 * 3.0);
            vec3 b1 = 0.25 * (rsSample(uv + vec2(r1.x, 0.0)) + rsSample(uv + vec2(-r1.x, 0.0)) +
              rsSample(uv + vec2(0.0, r1.y)) + rsSample(uv + vec2(0.0, -r1.y)));
            vec3 b2 = 0.25 * (rsSample(uv + vec2(r2.x, r2.y)) + rsSample(uv + vec2(-r2.x, r2.y)) +
              rsSample(uv + vec2(r2.x, -r2.y)) + rsSample(uv + vec2(-r2.x, -r2.y)));
            vec3 hdr = pow(max(col, vec3(0.0001)), vec3($power));
            vec3 bloomSum = (b1 + b2) * 0.5;
            col = clamp(mix(col, hdr + (col - bloomSum) * 0.38, 0.72), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitClarity(sb: StringBuilder, strength: String, radius: String, blendMode: String) {
        sb.appendLine("""
          {
            highp vec2 cr = tx * $radius;
            vec3 cb = 0.25 * (rsSample(uv + vec2(cr.x, 0.0)) + rsSample(uv + vec2(-cr.x, 0.0)) +
              rsSample(uv + vec2(0.0, cr.y)) + rsSample(uv + vec2(0.0, -cr.y)));
            vec3 hp = clamp((col - cb) * 0.5 + 0.5, 0.0, 1.0);
            vec3 blended;
            if ($blendMode < 0.5) {
              blended = mix(2.0 * col * hp, 1.0 - 2.0 * (1.0 - col) * (1.0 - hp), step(0.5, hp));
            } else if ($blendMode < 1.5) {
              blended = mix(2.0 * col * hp, 1.0 - 2.0 * (1.0 - col) * (1.0 - hp), step(0.5, col));
            } else {
              blended = clamp(col + (col - cb) * 1.4, 0.0, 1.0);
            }
            col = clamp(mix(col, blended, $strength), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitBloom(sb: StringBuilder, intensity: String, threshold: String, sat: String, spread: String) {
        sb.appendLine("""
          {
            highp vec2 bs1 = tx * $spread;
            highp vec2 bs2 = bs1 * 1.85;
            vec3 acc = max(col - vec3($threshold), vec3(0.0)) * 0.20;
            acc += max(rsSample(uv + vec2( bs1.x, 0.0)) - vec3($threshold), vec3(0.0)) * 0.12;
            acc += max(rsSample(uv + vec2(-bs1.x, 0.0)) - vec3($threshold), vec3(0.0)) * 0.12;
            acc += max(rsSample(uv + vec2(0.0,  bs1.y)) - vec3($threshold), vec3(0.0)) * 0.12;
            acc += max(rsSample(uv + vec2(0.0, -bs1.y)) - vec3($threshold), vec3(0.0)) * 0.12;
            acc += max(rsSample(uv + vec2( bs2.x,  bs2.y)) - vec3($threshold), vec3(0.0)) * 0.08;
            acc += max(rsSample(uv + vec2(-bs2.x,  bs2.y)) - vec3($threshold), vec3(0.0)) * 0.08;
            acc += max(rsSample(uv + vec2( bs2.x, -bs2.y)) - vec3($threshold), vec3(0.0)) * 0.08;
            acc += max(rsSample(uv + vec2(-bs2.x, -bs2.y)) - vec3($threshold), vec3(0.0)) * 0.08;
            vec3 bloomCol = mix(vec3(rsLuma(acc)), acc, $sat);
            col = clamp(col + bloomCol * ($intensity * 1.35), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitLiftGammaGain(
        sb: StringBuilder,
        spec: ReshadeTechniqueSpec,
        pExpr: (ReshadeTechniqueSpec, String) -> String
    ) {
        val lr = pExpr(spec, "lift_r"); val lg = pExpr(spec, "lift_g"); val lb = pExpr(spec, "lift_b")
        val gr = pExpr(spec, "gamma_r"); val gg = pExpr(spec, "gamma_g"); val gb = pExpr(spec, "gamma_b")
        val hr = pExpr(spec, "gain_r"); val hg = pExpr(spec, "gain_g"); val hb = pExpr(spec, "gain_b")
        sb.appendLine("""
          {
            vec3 lift = vec3($lr, $lg, $lb);
            vec3 gamma = vec3($gr, $gg, $gb);
            vec3 gain = vec3($hr, $hg, $hb);
            col = col * (1.5 - 0.5 * lift) + 0.5 * lift - 0.5;
            col = clamp(col, 0.0, 1.0);
            col *= gain;
            col = pow(max(col, vec3(0.0001)), 1.0 / max(gamma, vec3(0.1)));
            col = clamp(col, 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitLevels(sb: StringBuilder, bp: String, wp: String) {
        sb.appendLine("""
          {
            float bPt = $bp / 255.0;
            float wPt = max($wp / 255.0, bPt + 0.02);
            col = clamp((col - bPt) / (wPt - bPt), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitCurves(sb: StringBuilder, mode: String, formula: String, contrast: String) {
        sb.appendLine("""
          {
            float y = rsLuma(col);
            vec3 chroma = col - vec3(y);
            vec3 x = ($mode < 0.5) ? vec3(y) : (($mode < 1.5) ? clamp(chroma + 0.5, 0.0, 1.0) : col);
            vec3 curved;
            if ($formula < 0.5) {
              curved = sin(3.1415926 * 0.5 * x); curved *= curved;
            } else if ($formula < 1.5) {
              curved = x * x * (3.0 - 2.0 * x);
            } else {
              curved = clamp((x - 0.5) * 1.45 + 0.5, 0.0, 1.0);
            }
            vec3 res = mix(x, curved, $contrast);
            if ($mode < 0.5) col = clamp(vec3(res.x) + chroma, 0.0, 1.0);
            else if ($mode < 1.5) col = clamp(vec3(y) + (res - 0.5), 0.0, 1.0);
            else col = clamp(res, 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitTonemap(sb: StringBuilder, gamma: String, exp: String, sat: String, bleach: String, defog: String) {
        sb.appendLine("""
          {
            col = clamp(col - vec3($defog * 0.35), 0.0, 1.0);
            col *= pow(2.0, $exp);
            col = pow(max(col, vec3(0.0001)), vec3($gamma));
            float ty = rsLuma(col);
            if ($bleach > 0.001) {
              vec3 bPass = mix(2.0 * col * vec3(ty), 1.0 - 2.0 * (1.0 - col) * (1.0 - vec3(ty)), step(0.5, ty));
              col = mix(col, bPass, $bleach);
            }
            col = clamp(mix(vec3(rsLuma(col)), col, 1.0 + $sat), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitTechnicolor2(sb: StringBuilder, strength: String, brightness: String, sat: String) {
        sb.appendLine("""
          {
            vec3 tCol = vec3(1.0) - col;
            vec3 target = vec3(tCol.g * tCol.b, tCol.r * tCol.b, tCol.r * tCol.g);
            vec3 tech = col * mix(vec3(1.0), vec3(1.0) - target * 0.65, 0.85) * $brightness;
            tech = mix(vec3(rsLuma(tech)), tech, $sat);
            col = clamp(mix(col, tech, $strength), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitDpx(
        sb: StringBuilder,
        spec: ReshadeTechniqueSpec,
        pExpr: (ReshadeTechniqueSpec, String) -> String
    ) {
        val str = pExpr(spec, "strength"); val con = pExpr(spec, "contrast"); val sat = pExpr(spec, "saturation")
        val r = pExpr(spec, "red"); val g = pExpr(spec, "green"); val b = pExpr(spec, "blue")
        sb.appendLine("""
          {
            vec3 dpxExp = vec3($r, $g, $b) * 0.125;
            vec3 dpx = pow(max(col, vec3(0.0001)), vec3(1.0) / max(dpxExp, vec3(0.2)));
            dpx = clamp((dpx - 0.5) * (1.0 + $con * 2.0) + 0.5, 0.0, 1.0);
            dpx = mix(vec3(rsLuma(dpx)), dpx, $sat);
            col = clamp(mix(col, dpx, $str), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitColorMatrix(sb: StringBuilder, strength: String, rB: String, gB: String, bB: String) {
        sb.appendLine("""
          {
            vec3 cm = vec3(col.r * $rB, col.g * $gB, col.b * $bB);
            col = clamp(mix(col, cm, $strength), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitVibrance(sb: StringBuilder, vib: String, rBal: String, gBal: String, bBal: String) {
        sb.appendLine("""
          {
            float vy = rsLuma(col);
            float maxC = max(col.r, max(col.g, col.b));
            float minC = min(col.r, min(col.g, col.b));
            float satC = maxC - minC;
            vec3 coeff = vec3($rBal, $gBal, $bBal) * $vib;
            col = clamp(mix(vec3(vy), col, vec3(1.0) + coeff * (1.0 - sign(coeff) * satC)), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitDaltonize(sb: StringBuilder, type: String, strength: String) {
        sb.appendLine("  col = applyDaltonize(col, $type + 1.0, $strength);")
    }

    private fun emitChromaticAberration(sb: StringBuilder, sx: String, sy: String, strength: String) {
        sb.appendLine("""
          {
            vec2 radial = (vScreenUv - 0.5) * 2.0;
            highp vec2 shift = vec2($sx, $sy) * tx * length(radial);
            vec3 caCol = vec3(rsSample(uv + shift).r, col.g, rsSample(uv - shift).b);
            col = mix(col, caCol, $strength);
          }
        """.trimIndent())
    }

    private fun emitCartoon(sb: StringBuilder, power: String, slope: String) {
        sb.appendLine("""
          {
            float lL = rsLuma(rsSample(uv + vec2(-tx.x, 0.0)));
            float lR = rsLuma(rsSample(uv + vec2( tx.x, 0.0)));
            float lU = rsLuma(rsSample(uv + vec2(0.0, -tx.y)));
            float lD = rsLuma(rsSample(uv + vec2(0.0,  tx.y)));
            float edge = clamp(pow(abs(lL - lR) + abs(lU - lD), $slope) * ($power * 4.5), 0.0, 1.0);
            col = clamp(col * (1.0 - edge), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitAscii(
        sb: StringBuilder,
        spec: ReshadeTechniqueSpec,
        pExpr: (ReshadeTechniqueSpec, String) -> String
    ) {
        val spacing = pExpr(spec, "spacing")
        val fontSize = pExpr(spec, "font_size")
        val colorMode = pExpr(spec, "color_mode")
        val cr = pExpr(spec, "color_r")
        val cg = pExpr(spec, "color_g")
        val cb = pExpr(spec, "color_b")
        sb.appendLine("""
          {
            float baseW = ($fontSize < 0.5) ? 5.0 : 3.0;
            float baseH = 5.0;
            vec2 cellPx = vec2(baseW + $spacing, baseH + $spacing);
            highp vec2 cellUv = cellPx * tx;
            highp vec2 cellIdx = floor(uv / max(cellUv, vec2(0.0005)));
            highp vec2 cellCenter = (cellIdx + 0.5) * cellUv;
            vec3 sampleC = rsSample(cellCenter);
            float lum = rsLuma(sampleC);
            vec2 localPx = floor(fract(uv / max(cellUv, vec2(0.0005))) * cellPx);
            float glyph = 0.0;
            if (localPx.x < baseW && localPx.y < baseH) {
              vec2 gUv = vec2(localPx.x / max(baseW - 1.0, 1.0), localPx.y / 4.0);
              glyph = asciiGlyphBit(lum, floor(gUv * vec2(4.0, 4.0) + 0.5));
            }
            vec3 fontTint = vec3($cr, $cg, $cb);
            vec3 fgCol = ($colorMode < 0.5) ? fontTint : (($colorMode < 1.5) ? sampleC : sampleC * fontTint);
            col = fgCol * glyph;
          }
        """.trimIndent())
    }

    private fun emitCrtGeom(sb: StringBuilder, curvature: String, scanlines: String, grille: String) {
        sb.appendLine("""
          {
            vec2 centered = vScreenUv * 2.0 - 1.0;
            vec2 curved = centered * (1.0 + dot(centered, centered) * $curvature);
            vec2 cUv = curved * 0.5 + 0.5;
            if (cUv.x < 0.0 || cUv.x > 1.0 || cUv.y < 0.0 || cUv.y > 1.0) {
              col = vec3(0.0);
            } else {
              if ($curvature > 0.005) col = rsSample(cUv);
              float scan = 1.0 - (0.5 + 0.5 * sin(cUv.y / max(tx.y, 0.0005) * 3.14159)) * $scanlines;
              float mask = 1.0 - (0.5 + 0.5 * sin(cUv.x / max(tx.x, 0.0005) * 3.14159)) * $grille;
              col = clamp(col * scan * mask, 0.0, 1.0);
            }
          }
        """.trimIndent())
    }

    private fun emitFilmGrain(sb: StringBuilder, intensity: String, variance: String, snr: String) {
        sb.appendLine("""
          {
            float n = (rsHash(vScreenUv * 640.0 + vec2(uTime * 43.0, uTime * 27.0)) - 0.5) * 2.0;
            float y = rsLuma(col);
            float response = mix(1.0, 1.0 - abs(y * 2.0 - 1.0), clamp($snr / 12.0, 0.0, 1.0));
            col = clamp(col + vec3(n * $intensity * (0.35 + $variance * 0.65) * response * 0.25), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitVignette(sb: StringBuilder, amount: String, radius: String, slope: String) {
        sb.appendLine("""
          {
            float d = distance(vScreenUv, vec2(0.5)) * 2.0;
            float vig = pow(clamp(d / max($radius, 0.1), 0.0, 1.5), $slope);
            col = clamp(col * (1.0 - vig * $amount * 0.65), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitColourfulness(sb: StringBuilder, colourfulness: String, limLuma: String) {
        sb.appendLine("""
          {
            float y = rsLuma(col);
            vec3 diff = col - vec3(y);
            float maxC = max(col.r, max(col.g, col.b));
            float minC = min(col.r, min(col.g, col.b));
            float sat = maxC - minC;
            float lumaProtect = 1.0 - smoothstep($limLuma, 1.0, maxC);
            float boost = 1.0 + $colourfulness * (1.0 - sat * 0.5) * (0.4 + 0.6 * lumaProtect);
            col = clamp(vec3(y) + diff * boost, 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitMonochrome(sb: StringBuilder, saturation: String, contrast: String) {
        sb.appendLine("""
          {
            float y = rsLuma(col);
            y = clamp((y - 0.5) * (1.0 + $contrast) + 0.5, 0.0, 1.0);
            col = mix(vec3(y), col, clamp($saturation, 0.0, 1.0));
          }
        """.trimIndent())
    }

    private fun emitSepia(sb: StringBuilder, strength: String, tr: String, tg: String, tb: String) {
        sb.appendLine("""
          {
            float y = rsLuma(col);
            vec3 tinted = vec3(y) * vec3($tr, $tg, $tb) * 2.0;
            col = clamp(mix(col, tinted, clamp($strength, 0.0, 1.0)), 0.0, 1.0);
          }
        """.trimIndent())
    }

    private fun emitBorder(sb: StringBuilder, bx: String, by: String) {
        sb.appendLine("""
          {
            if (vScreenUv.x < $bx || vScreenUv.x > (1.0 - $bx) || vScreenUv.y < $by || vScreenUv.y > (1.0 - $by)) {
              col = vec3(0.0);
            }
          }
        """.trimIndent())
    }

    private fun emitSplitscreen(sb: StringBuilder, modeExpr: String, posExpr: String) {
        sb.appendLine("""
          {
            float splitCoord = ($modeExpr < 0.5) ? vScreenUv.x : (($modeExpr < 1.5) ? vScreenUv.y : ((vScreenUv.x + vScreenUv.y) * 0.5));
            float edgeDist = abs(splitCoord - $posExpr);
            if (splitCoord < $posExpr) {
              col = rsOrig;
            }
            if (edgeDist < 0.0025) {
              col = mix(col, vec3(0.35, 0.68, 1.0), 0.92);
            }
          }
        """.trimIndent())
    }

    private const val DALTONIZE_HELPER = """
        vec3 applyDaltonize(vec3 rgb, float mode, float intensity) {
            float L = 17.8824 * rgb.r + 43.5161 * rgb.g + 4.11935 * rgb.b;
            float M = 3.45565 * rgb.r + 27.1554 * rgb.g + 3.86714 * rgb.b;
            float S = 0.0299566 * rgb.r + 0.184309 * rgb.g + 1.46709 * rgb.b;
            float Ls = L; float Ms = M; float Ss = S;
            if (mode < 1.5) Ls = 2.02344 * M - 2.52581 * S;
            else if (mode < 2.5) Ms = 0.494207 * L + 1.24827 * S;
            else Ss = -0.395913 * L + 0.801109 * M;
            vec3 sim = vec3(
                0.080944 * Ls - 0.130504 * Ms + 0.116721 * Ss,
                -0.0102485 * Ls + 0.0540194 * Ms - 0.113615 * Ss,
                -0.000365294 * Ls - 0.00412163 * Ms + 0.693513 * Ss
            );
            vec3 err = rgb - clamp(sim, 0.0, 1.0);
            vec3 shift = vec3(0.7 * err.g + 0.7 * err.b, 0.7 * err.r, 0.7 * err.r + 0.7 * err.g);
            return clamp(rgb + shift * intensity, 0.0, 1.0);
        }
    """

    private const val MOOD_HELPER = """
        vec3 applyMood(vec3 c, float preset, float intensity) {
            vec3 graded = c; float y = luma(c);
            if (preset < 1.5) graded = mix(c * 0.85 + vec3(0.22,0.08,0.16) * 0.35, c * vec3(1.12,0.96,0.78), smoothstep(0.15, 0.85, y));
            else if (preset < 2.5) graded = mix(c * 0.88 + vec3(0.02,0.12,0.20) * 0.40, c * vec3(0.92,1.02,1.12), smoothstep(0.15, 0.85, y));
            else if (preset < 3.5) { graded = c * 0.84 + vec3(0.10,0.09,0.07); graded = mix(vec3(luma(graded)), graded, 0.80); }
            else if (preset < 4.5) graded = mix(c * 0.90 + vec3(0.24,0.02,0.28) * 0.32, c * vec3(0.86,1.10,1.18), smoothstep(0.20, 0.80, y));
            else if (preset < 5.5) graded = vec3(c.r * 0.92, c.g * 1.08 + 0.03 * (1.0 - y), c.b * 0.98 + 0.04 * (1.0 - y));
            else { vec3 gld = vec3(y*1.15, y*1.02, y*0.72); graded = mix(mix(vec3(y)*0.82, gld, smoothstep(0.35,0.90,y)), c, 0.28); }
            return mix(c, clamp(graded, 0.0, 1.0), intensity);
        }
    """

    // Pure GLSL ES 1.00 5x5 procedural ASCII density bitmap (no bitwise ops required!)
    private const val ASCII_GLYPH_HELPER = """
        float asciiGlyphBit(float lum, vec2 p) {
            float x = p.x; float y = p.y;
            if (lum < 0.08) return 0.0;
            if (lum < 0.18) return (abs(x - 2.0) < 0.5 && abs(y - 4.0) < 0.5) ? 1.0 : 0.0; // '.'
            if (lum < 0.30) return (abs(x - 2.0) < 0.5 && (abs(y - 1.0) < 0.5 || abs(y - 3.0) < 0.5)) ? 1.0 : 0.0; // ':'
            if (lum < 0.42) return (abs(y - 2.0) < 0.5 && x >= 1.0 && x <= 3.0) ? 1.0 : 0.0; // '-'
            if (lum < 0.54) return ((abs(x - 2.0) < 0.5 && y >= 1.0 && y <= 3.0) || (abs(y - 2.0) < 0.5 && x >= 1.0 && x <= 3.0)) ? 1.0 : 0.0; // '+'
            if (lum < 0.66) return ((abs(x - 1.0) < 0.5 || abs(x - 3.0) < 0.5) && y >= 1.0 && y <= 3.0 || (abs(y - 1.0) < 0.5 || abs(y - 3.0) < 0.5) && x >= 1.0 && x <= 3.0) ? 1.0 : 0.0; // 'o'
            if (lum < 0.78) return (abs(x - y) < 0.6 || abs((4.0 - x) - y) < 0.6) ? 1.0 : 0.0; // 'X'
            if (lum < 0.90) return (abs(x - 1.0) < 0.5 || abs(x - 3.0) < 0.5 || abs(y - 1.0) < 0.5 || abs(y - 3.0) < 0.5) ? 1.0 : 0.0; // '#'
            return (x >= 0.0 && x <= 4.0 && y >= 0.0 && y <= 4.0 && !(abs(x - 2.0) < 0.5 && abs(y - 2.0) < 0.5)) ? 1.0 : 0.0; // '@'
        }
    """
}
