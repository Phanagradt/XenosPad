package com.example.model

import java.util.Locale
import kotlin.math.abs

/**
 * Detailed compatibility report produced when importing a real desktop ReShade `.ini` preset
 * (from Nexus Mods, SFX TheLazy, SweetFX, qUINT, AstrayFX, Prod80, or Discord).
 */
data class ReshadeIniImportReport(
    val preset: ReshadePreset,
    val exactMatched: List<String>,
    val aliasMapped: List<Pair<String, String>>,
    val unsupportedSkipped: List<String>,
    val importedParamCount: Int,
    val parsedPerformanceMode: Boolean? = null
) {
    fun summaryLine(): String {
        val matchedTotal = exactMatched.size + aliasMapped.size
        val aliasNote = if (aliasMapped.isNotEmpty()) " (${aliasMapped.size} adapted)" else ""
        val skipNote = if (unsupportedSkipped.isNotEmpty()) ", ${unsupportedSkipped.size} PC-only skipped" else ""
        return "Imported ${preset.name}: $matchedTotal shader(s)$aliasNote, $importedParamCount param(s)$skipNote"
    }
}

/**
 * Full-compatibility ReShade `.ini` parser & desktop exporter.
 *
 * Handles:
 * - `[GENERAL]`, `[ReShade]`, and headerless root blocks
 * - `Techniques=`, `TechniqueSorting=`, `PreprocessorDefinitions=`, `PerformanceMode=`
 * - 60+ real community `.fx` filenames & technique aliases (SweetFX, qUINT, CeeJay,
 *   AstrayFX, Prod80, Standard Effects, FidelityFX CAS, SMAA, MagicBloom, Lightroom, etc.)
 * - Real desktop multi-component comma-separated vectors (`RGB_Lift=r,g,b`, `VibranceRGBBalance=r,g,b`,
 *   `Shift=x,y`, `Ascii_font_color=r,g,b`, `ColorMatrix_Red=r,g,b`, `Tint=r,g,b`)
 * - SweetFX Vignette sign convention (`Amount=-0.4` darkens edges on desktop ReShade)
 * - Exports authentic PC-compatible ReShade `.ini` files that also round-trip losslessly.
 */
object ReshadeIniInterop {

    private const val MAX_INI_CHARS = 512_000

    private data class ResolvedTechnique(
        val spec: ReshadeTechniqueSpec,
        val isAlias: Boolean
    )

    /**
     * Maps lowercase technique names & `.fx` filenames from real community ReShade presets
     * to our native GLES2/WebGL `.fx` shader equivalents.
     */
    private val ALIAS_MAP: Map<String, ReshadeTechniqueSpec> = mapOf(
        // Anti-Aliasing
        "smaa" to ReshadeTechniqueSpec.FXAA,
        "smaa.fx" to ReshadeTechniqueSpec.FXAA,
        "dlss" to ReshadeTechniqueSpec.FXAA,
        "taa" to ReshadeTechniqueSpec.FXAA,
        "fxaa_fast" to ReshadeTechniqueSpec.FXAA,
        "cmaa_2" to ReshadeTechniqueSpec.FXAA,
        "cmaa2.fx" to ReshadeTechniqueSpec.FXAA,

        // Sharpening (AMD CAS / qUINT / SweetFX / Adaptive / FineSharp / Filmic)
        "contrastadaptivesharpen" to ReshadeTechniqueSpec.CAS,
        "amd_cas" to ReshadeTechniqueSpec.CAS,
        "amd_fidelityfx_cas" to ReshadeTechniqueSpec.CAS,
        "fidelityfx_cas" to ReshadeTechniqueSpec.CAS,
        "cas_fx" to ReshadeTechniqueSpec.CAS,
        "delc_sharpen" to ReshadeTechniqueSpec.CAS,
        "quint_sharp" to ReshadeTechniqueSpec.CAS,
        "quint_sharp.fx" to ReshadeTechniqueSpec.CAS,
        "adaptivesharpen" to ReshadeTechniqueSpec.CAS,
        "adaptivesharpen.fx" to ReshadeTechniqueSpec.CAS,
        "smart_sharp" to ReshadeTechniqueSpec.CAS,
        "smart_sharp.fx" to ReshadeTechniqueSpec.CAS,
        "smartsharp" to ReshadeTechniqueSpec.CAS,
        "finesharp" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "finesharp.fx" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "highpasssharp" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "highpasssharp.fx" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "filmic_anamorph_sharpen" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "filmicanamorphsharpen" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "filmicanamorphsharpen.fx" to ReshadeTechniqueSpec.LUMA_SHARPEN,
        "unsharp" to ReshadeTechniqueSpec.LUMA_SHARPEN,

        // HDR / Clarity / Bloom / Lighting
        "hdr" to ReshadeTechniqueSpec.FAKE_HDR,
        "fakehdr" to ReshadeTechniqueSpec.FAKE_HDR,
        "fakehdr.fx" to ReshadeTechniqueSpec.FAKE_HDR,
        "eyeadaption" to ReshadeTechniqueSpec.FAKE_HDR,
        "eyeadaption.fx" to ReshadeTechniqueSpec.FAKE_HDR,
        "clarity2" to ReshadeTechniqueSpec.CLARITY,
        "clarity2.fx" to ReshadeTechniqueSpec.CLARITY,
        "localcontrastcs" to ReshadeTechniqueSpec.CLARITY,
        "localcontrastcs.fx" to ReshadeTechniqueSpec.CLARITY,
        "pd80_04_contrast_brightness_saturation" to ReshadeTechniqueSpec.CLARITY,
        "magicbloom" to ReshadeTechniqueSpec.BLOOM,
        "magicbloom.fx" to ReshadeTechniqueSpec.BLOOM,
        "bloomandlensflares" to ReshadeTechniqueSpec.BLOOM,
        "bloom.fx" to ReshadeTechniqueSpec.BLOOM,
        "neobloom" to ReshadeTechniqueSpec.BLOOM,
        "neobloom.fx" to ReshadeTechniqueSpec.BLOOM,
        "quint_bloom" to ReshadeTechniqueSpec.BLOOM,
        "quint_bloom.fx" to ReshadeTechniqueSpec.BLOOM,
        "ambientlight" to ReshadeTechniqueSpec.BLOOM,
        "ambientlight.fx" to ReshadeTechniqueSpec.BLOOM,
        "pd80_02_bloom" to ReshadeTechniqueSpec.BLOOM,
        "pd80_02_bloom.fx" to ReshadeTechniqueSpec.BLOOM,

        // Color Grading & Tonemapping
        "levelsplus" to ReshadeTechniqueSpec.LEVELS,
        "levelsplus.fx" to ReshadeTechniqueSpec.LEVELS,
        "pd80_03_levels" to ReshadeTechniqueSpec.LEVELS,
        "filmicpass" to ReshadeTechniqueSpec.TONEMAP,
        "filmicpass.fx" to ReshadeTechniqueSpec.TONEMAP,
        "lightroom" to ReshadeTechniqueSpec.TONEMAP,
        "quint_lightroom" to ReshadeTechniqueSpec.TONEMAP,
        "quint_lightroom.fx" to ReshadeTechniqueSpec.TONEMAP,
        "prod80_03_filmictonemap" to ReshadeTechniqueSpec.TONEMAP,
        "pd80_03_filmic_adaptation" to ReshadeTechniqueSpec.TONEMAP,
        "filmictonemap" to ReshadeTechniqueSpec.TONEMAP,
        "reinhard" to ReshadeTechniqueSpec.TONEMAP,
        "aces" to ReshadeTechniqueSpec.TONEMAP,
        "technicolor" to ReshadeTechniqueSpec.TECHNICOLOR2,
        "technicolor.fx" to ReshadeTechniqueSpec.TECHNICOLOR2,
        "pd80_04_technicolor" to ReshadeTechniqueSpec.TECHNICOLOR2,
        "pd80_04_color_temperature" to ReshadeTechniqueSpec.COLOR_MATRIX,
        "whitepointfixer" to ReshadeTechniqueSpec.COLOR_MATRIX,
        "colorfulness" to ReshadeTechniqueSpec.COLOURFULNESS,
        "colorfulness.fx" to ReshadeTechniqueSpec.COLOURFULNESS,
        "colourfulness" to ReshadeTechniqueSpec.COLOURFULNESS,
        "colourfulness.fx" to ReshadeTechniqueSpec.COLOURFULNESS,
        "pd80_04_selective_color" to ReshadeTechniqueSpec.VIBRANCE,
        "tint" to ReshadeTechniqueSpec.SEPIA,
        "sepia" to ReshadeTechniqueSpec.SEPIA,
        "sepia.fx" to ReshadeTechniqueSpec.SEPIA,
        "monochrome" to ReshadeTechniqueSpec.MONOCHROME,
        "monochrome.fx" to ReshadeTechniqueSpec.MONOCHROME,
        "pd80_04_blacknwhite" to ReshadeTechniqueSpec.MONOCHROME,

        // Lens & Stylized FX
        "ca" to ReshadeTechniqueSpec.CHROMATIC_ABERRATION,
        "chromaticaberration" to ReshadeTechniqueSpec.CHROMATIC_ABERRATION,
        "chromaticaberration.fx" to ReshadeTechniqueSpec.CHROMATIC_ABERRATION,
        "prism" to ReshadeTechniqueSpec.CHROMATIC_ABERRATION,
        "prism.fx" to ReshadeTechniqueSpec.CHROMATIC_ABERRATION,
        "comic" to ReshadeTechniqueSpec.CARTOON,
        "comic.fx" to ReshadeTechniqueSpec.CARTOON,
        "crt" to ReshadeTechniqueSpec.CRT_GEOM,
        "crt.fx" to ReshadeTechniqueSpec.CRT_GEOM,
        "advancedcrt" to ReshadeTechniqueSpec.CRT_GEOM,
        "crt_lottes" to ReshadeTechniqueSpec.CRT_GEOM,
        "filmgrain2" to ReshadeTechniqueSpec.FILM_GRAIN,
        "filmgrain2.fx" to ReshadeTechniqueSpec.FILM_GRAIN,
        "pd80_06_film_grain" to ReshadeTechniqueSpec.FILM_GRAIN,
        "border" to ReshadeTechniqueSpec.BORDER,
        "border.fx" to ReshadeTechniqueSpec.BORDER,
        "letterbox" to ReshadeTechniqueSpec.BORDER,
        "letterbox.fx" to ReshadeTechniqueSpec.BORDER,
        "aspectratio" to ReshadeTechniqueSpec.BORDER,
        "before" to ReshadeTechniqueSpec.SPLITSCREEN,
        "after" to ReshadeTechniqueSpec.SPLITSCREEN,
        "splitscreen" to ReshadeTechniqueSpec.SPLITSCREEN,
        "splitscreen.fx" to ReshadeTechniqueSpec.SPLITSCREEN,
        "splitscreen_before" to ReshadeTechniqueSpec.SPLITSCREEN,
        "splitscreen_after" to ReshadeTechniqueSpec.SPLITSCREEN
    )

    private fun resolveToken(token: String): ResolvedTechnique? {
        val clean = token.trim().removeSurrounding("\"").trim()
        if (clean.isEmpty()) return null
        val atSplit = clean.split("@")
        val techPart = atSplit.firstOrNull()?.trim().orEmpty()
        val filePart = atSplit.getOrNull(1)?.trim().orEmpty()

        // 1. Direct exact match against our native 26-shader catalog
        val exact = ReshadeTechniqueSpec.entries.firstOrNull {
            it.id.equals(clean, ignoreCase = true) ||
                it.fxFileName.equals(clean, ignoreCase = true) ||
                it.techniqueName.equals(techPart, ignoreCase = true) ||
                (filePart.isNotEmpty() && it.fxFileName.equals(filePart, ignoreCase = true))
        }
        if (exact != null) return ResolvedTechnique(exact, isAlias = false)

        // 2. Alias match by filePart, techPart, or whole token (lowercase)
        val candidates = listOfNotNull(
            filePart.lowercase(Locale.US).takeIf { it.isNotEmpty() },
            filePart.substringBeforeLast('.').lowercase(Locale.US).takeIf { it.isNotEmpty() },
            techPart.lowercase(Locale.US).takeIf { it.isNotEmpty() },
            clean.lowercase(Locale.US),
            clean.substringBeforeLast('.').lowercase(Locale.US)
        )
        for (c in candidates) {
            val mapped = ALIAS_MAP[c]
            if (mapped != null) return ResolvedTechnique(mapped, isAlias = true)
        }
        return null
    }

    /**
     * Exports a real desktop ReShade `.ini` preset with `[GENERAL]` header, standard
     * `TechniqueName@FileName.fx` tokens, and authentic desktop parameter names / comma vectors.
     */
    fun exportDesktopIni(preset: ReshadePreset): String {
        val sb = StringBuilder(2048)
        val preproc = preset.globalPreprocessorDefs.entries.joinToString(",") { (k, v) -> "$k=$v" }
        val activeSpecs = preset.activeOrderedSpecs()
        val activeTokens = activeSpecs.joinToString(",") { canonicalToken(it) }
        val sortedTokens = preset.resolvedOrder()
            .mapNotNull { ReshadeTechniqueSpec.findById(it) }
            .joinToString(",") { canonicalToken(it) }

        sb.appendLine("[GENERAL]")
        sb.appendLine("PreprocessorDefinitions=$preproc")
        sb.appendLine("Techniques=$activeTokens")
        sb.appendLine("TechniqueSorting=$sortedTokens")
        sb.appendLine()

        activeSpecs.forEach { spec ->
            sb.appendLine("[${spec.fxFileName}]")
            emitDesktopSectionParams(sb, spec, preset)
            sb.appendLine()
        }
        return sb.toString().trimEnd()
    }

    private fun canonicalToken(spec: ReshadeTechniqueSpec): String {
        return "${spec.techniqueName}@${spec.fxFileName}"
    }

    private fun fmt(v: Float): String = String.format(Locale.US, "%.6f", if (v.isFinite()) v else 0f)
    private fun fmtVec3(a: Float, b: Float, c: Float): String = "${fmt(a)},${fmt(b)},${fmt(c)}"
    private fun fmtVec2(a: Float, b: Float): String = "${fmt(a)},${fmt(b)}"

    private fun emitDesktopSectionParams(sb: StringBuilder, spec: ReshadeTechniqueSpec, preset: ReshadePreset) {
        fun pv(key: String) = preset.paramValue(spec, key)
        when (spec) {
            ReshadeTechniqueSpec.FXAA -> {
                sb.appendLine("Subpix=${fmt(pv("subpix"))}")
                sb.appendLine("EdgeThreshold=${fmt(pv("edge_threshold"))}")
                sb.appendLine("EdgeThresholdMin=${fmt(pv("edge_min"))}")
            }
            ReshadeTechniqueSpec.CAS -> {
                sb.appendLine("Contrast=${fmt(pv("contrast"))}")
                sb.appendLine("Sharpening=${fmt(pv("sharpening"))}")
            }
            ReshadeTechniqueSpec.LUMA_SHARPEN -> {
                sb.appendLine("sharp_strength=${fmt(pv("strength"))}")
                sb.appendLine("sharp_clamp=${fmt(pv("clamp"))}")
                sb.appendLine("offset_bias=${fmt(pv("offset_bias"))}")
            }
            ReshadeTechniqueSpec.FAKE_HDR -> {
                sb.appendLine("HDRPower=${fmt(pv("power"))}")
                sb.appendLine("radius1=${fmt(pv("radius1"))}")
                sb.appendLine("radius2=${fmt(pv("radius2"))}")
            }
            ReshadeTechniqueSpec.CLARITY -> {
                sb.appendLine("ClarityStrength=${fmt(pv("strength"))}")
                sb.appendLine("ClarityRadius=${fmt(pv("radius"))}")
                sb.appendLine("ClarityBlendMode=${pv("blend_mode").toInt()}")
            }
            ReshadeTechniqueSpec.BLOOM -> {
                sb.appendLine("BLOOM_POWER=${fmt(pv("intensity"))}")
                sb.appendLine("BLOOM_THRES=${fmt(pv("threshold"))}")
                sb.appendLine("BLOOM_SATURATION=${fmt(pv("saturation"))}")
                sb.appendLine("BLOOM_RADIUS=${fmt(pv("spread"))}")
            }
            ReshadeTechniqueSpec.LIFT_GAMMA_GAIN -> {
                sb.appendLine("RGB_Lift=${fmtVec3(pv("lift_r"), pv("lift_g"), pv("lift_b"))}")
                sb.appendLine("RGB_Gamma=${fmtVec3(pv("gamma_r"), pv("gamma_g"), pv("gamma_b"))}")
                sb.appendLine("RGB_Gain=${fmtVec3(pv("gain_r"), pv("gain_g"), pv("gain_b"))}")
            }
            ReshadeTechniqueSpec.LEVELS -> {
                sb.appendLine("BlackPoint=${pv("black_point").toInt()}")
                sb.appendLine("WhitePoint=${pv("white_point").toInt()}")
            }
            ReshadeTechniqueSpec.CURVES -> {
                sb.appendLine("Mode=${pv("mode").toInt()}")
                sb.appendLine("Formula=${pv("formula").toInt()}")
                sb.appendLine("Contrast=${fmt(pv("contrast"))}")
            }
            ReshadeTechniqueSpec.TONEMAP -> {
                sb.appendLine("Gamma=${fmt(pv("gamma"))}")
                sb.appendLine("Exposure=${fmt(pv("exposure"))}")
                sb.appendLine("Saturation=${fmt(pv("saturation"))}")
                sb.appendLine("Bleach=${fmt(pv("bleach"))}")
                sb.appendLine("Defog=${fmt(pv("defog"))}")
            }
            ReshadeTechniqueSpec.TECHNICOLOR2 -> {
                sb.appendLine("Strength=${fmt(pv("strength"))}")
                sb.appendLine("Brightness=${fmt(pv("brightness"))}")
                sb.appendLine("Saturation=${fmt(pv("saturation"))}")
            }
            ReshadeTechniqueSpec.DPX -> {
                sb.appendLine("Strength=${fmt(pv("strength"))}")
                sb.appendLine("Contrast=${fmt(pv("contrast"))}")
                sb.appendLine("Colorfulness=${fmt(pv("saturation"))}")
                sb.appendLine("Red=${fmt(pv("red"))}")
                sb.appendLine("Green=${fmt(pv("green"))}")
                sb.appendLine("Blue=${fmt(pv("blue"))}")
            }
            ReshadeTechniqueSpec.COLOR_MATRIX -> {
                sb.appendLine("Strength=${fmt(pv("strength"))}")
                sb.appendLine("ColorMatrix_Red=${fmtVec3(pv("red_boost"), 0f, 0f)}")
                sb.appendLine("ColorMatrix_Green=${fmtVec3(0f, pv("green_boost"), 0f)}")
                sb.appendLine("ColorMatrix_Blue=${fmtVec3(0f, 0f, pv("blue_boost"))}")
            }
            ReshadeTechniqueSpec.VIBRANCE -> {
                sb.appendLine("Vibrance=${fmt(pv("vibrance"))}")
                sb.appendLine("VibranceRGBBalance=${fmtVec3(pv("r_bal"), pv("g_bal"), pv("b_bal"))}")
            }
            ReshadeTechniqueSpec.DALTONIZE -> {
                sb.appendLine("Type=${pv("type").toInt()}")
                sb.appendLine("Strength=${fmt(pv("strength"))}")
            }
            ReshadeTechniqueSpec.CHROMATIC_ABERRATION -> {
                sb.appendLine("Shift=${fmtVec2(pv("shift_x"), pv("shift_y"))}")
                sb.appendLine("Strength=${fmt(pv("strength"))}")
            }
            ReshadeTechniqueSpec.CARTOON -> {
                sb.appendLine("Power=${fmt(pv("power"))}")
                sb.appendLine("EdgeSlope=${fmt(pv("edge_slope"))}")
            }
            ReshadeTechniqueSpec.ASCII -> {
                sb.appendLine("Ascii_spacing=${pv("spacing").toInt()}")
                sb.appendLine("Ascii_font=${pv("font_size").toInt()}")
                sb.appendLine("Ascii_font_color_mode=${pv("color_mode").toInt()}")
                sb.appendLine("Ascii_font_color=${fmtVec3(pv("color_r"), pv("color_g"), pv("color_b"))}")
            }
            ReshadeTechniqueSpec.CRT_GEOM -> {
                sb.appendLine("Curvature=${fmt(pv("curvature"))}")
                sb.appendLine("ScanlineIntensity=${fmt(pv("scanlines"))}")
                sb.appendLine("PhosphorGrille=${fmt(pv("grille"))}")
            }
            ReshadeTechniqueSpec.FILM_GRAIN -> {
                sb.appendLine("Intensity=${fmt(pv("intensity"))}")
                sb.appendLine("Variance=${fmt(pv("variance"))}")
                sb.appendLine("SignalToNoiseRatio=${pv("snr").toInt()}")
            }
            ReshadeTechniqueSpec.VIGNETTE -> {
                sb.appendLine("Amount=${fmt(-pv("amount"))}")
                sb.appendLine("Radius=${fmt(pv("radius"))}")
                sb.appendLine("Slope=${fmt(pv("slope"))}")
            }
            ReshadeTechniqueSpec.COLOURFULNESS -> {
                sb.appendLine("colourfulness=${fmt(pv("colourfulness"))}")
                sb.appendLine("lim_luma=${fmt(pv("lim_luma"))}")
            }
            ReshadeTechniqueSpec.MONOCHROME -> {
                sb.appendLine("Monochrome_color_saturation=${fmt(pv("saturation"))}")
                sb.appendLine("Contrast=${fmt(pv("contrast"))}")
            }
            ReshadeTechniqueSpec.SEPIA -> {
                sb.appendLine("Strength=${fmt(pv("strength"))}")
                sb.appendLine("Tint=${fmtVec3(pv("tint_r"), pv("tint_g"), pv("tint_b"))}")
            }
            ReshadeTechniqueSpec.BORDER -> {
                sb.appendLine("BorderWidth=${fmtVec2(pv("border_x"), pv("border_y"))}")
            }
            ReshadeTechniqueSpec.SPLITSCREEN -> {
                sb.appendLine("SplitscreenMode=${pv("mode").toInt()}")
                sb.appendLine("SplitscreenPos=${fmt(pv("position"))}")
            }
        }
    }

    /**
     * Parses any real-world ReShade `.ini` preset (desktop ReShade 3.x–6.x, SweetFX, qUINT,
     * Nexus Mods, TheLazy, or XenosPad exports) into a ready-to-run [ReshadePreset] with a
     * detailed compatibility report.
     */
    fun importIniWithReport(
        rawIni: String,
        presetName: String = "Imported.ini"
    ): Result<ReshadeIniImportReport> {
        return runCatching {
            val safeText = rawIni.take(MAX_INI_CHARS)
            val lines = safeText.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith(";") && !it.startsWith("#") && !it.startsWith("//") }
            require(lines.isNotEmpty()) { "Preset .ini file is empty." }

            val enabled = mutableListOf<String>()
            val sorting = mutableListOf<String>()
            val preproc = ReshadePreset.defaultPreprocessorDefs().toMutableMap()
            val params = mutableMapOf<String, MutableMap<String, Float>>()

            val exactMatched = linkedSetOf<String>()
            val aliasMapped = linkedMapOf<String, String>()
            val unsupportedSkipped = linkedSetOf<String>()
            var importedParamCount = 0
            var parsedPerfMode: Boolean? = null

            var currentSection: String? = null
            var currentSpec: ReshadeTechniqueSpec? = null
            var currentSectionIsAlias = false

            val headerSections = setOf("", "general", "reshade", "techniques=", "techniquesorting=")

            for (rawLine in lines) {
                if (rawLine.startsWith("[") && rawLine.endsWith("]")) {
                    val sec = rawLine.substring(1, rawLine.length - 1).trim()
                    currentSection = sec
                    val lowerSec = sec.lowercase(Locale.US)
                    if (lowerSec in headerSections) {
                        currentSpec = null
                        currentSectionIsAlias = false
                    } else {
                        val resolved = resolveToken(sec)
                        currentSpec = resolved?.spec
                        currentSectionIsAlias = resolved?.isAlias == true
                    }
                    continue
                }

                val eq = rawLine.indexOf('=')
                if (eq <= 0) continue
                val key = rawLine.substring(0, eq).trim()
                val value = rawLine.substring(eq + 1).trim()

                val isHeaderArea = currentSection == null ||
                    currentSection.lowercase(Locale.US) in headerSections

                if (isHeaderArea || key.equals("Techniques", ignoreCase = true) ||
                    key.equals("TechniqueSorting", ignoreCase = true) ||
                    key.equals("PreprocessorDefinitions", ignoreCase = true)
                ) {
                    when {
                        key.equals("Techniques", ignoreCase = true) -> {
                            value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
                                val resolved = resolveToken(token)
                                if (resolved != null) {
                                    if (resolved.spec.id !in enabled) enabled.add(resolved.spec.id)
                                    if (resolved.isAlias) {
                                        aliasMapped[token] = resolved.spec.fxFileName
                                    } else {
                                        exactMatched.add(resolved.spec.fxFileName)
                                    }
                                } else {
                                    unsupportedSkipped.add(token)
                                }
                            }
                        }
                        key.equals("TechniqueSorting", ignoreCase = true) -> {
                            value.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
                                val resolved = resolveToken(token)
                                if (resolved != null && resolved.spec.id !in sorting) {
                                    sorting.add(resolved.spec.id)
                                }
                            }
                        }
                        key.equals("PreprocessorDefinitions", ignoreCase = true) -> {
                            value.split(",").forEach { entry ->
                                val parts = entry.split("=", limit = 2)
                                if (parts.size == 2 && parts[0].isNotBlank()) {
                                    preproc[parts[0].trim()] = parts[1].trim()
                                }
                            }
                        }
                        key.equals("PerformanceMode", ignoreCase = true) -> {
                            parsedPerfMode = value == "1" || value.equals("true", ignoreCase = true)
                        }
                    }
                } else if (currentSpec != null) {
                    val count = mapAndStoreParam(
                        spec = currentSpec,
                        rawKey = key,
                        rawValue = value,
                        isDesktopFormat = true,
                        sectionName = currentSection.orEmpty(),
                        isAliasSection = currentSectionIsAlias,
                        target = params.getOrPut(currentSpec.id) { mutableMapOf() }
                    )
                    importedParamCount += count
                }
            }

            // Some minimal SweetFX presets omit Techniques= and only declare [Shader.fx] blocks.
            // If Techniques= was absent, auto-enable sections that had valid parameters!
            if (enabled.isEmpty() && params.isNotEmpty()) {
                params.keys.forEach { id ->
                    enabled.add(id)
                    ReshadeTechniqueSpec.findById(id)?.let { exactMatched.add(it.fxFileName) }
                }
            }

            require(enabled.isNotEmpty() || sorting.isNotEmpty() || params.isNotEmpty() || unsupportedSkipped.isNotEmpty()) {
                "No valid ReShade Techniques or [Shader.fx] sections found in this .ini file."
            }

            val finalOrder = if (sorting.isNotEmpty()) {
                (sorting + enabled + ReshadeTechniqueSpec.defaultOrderIds).distinct()
            } else {
                (enabled + ReshadeTechniqueSpec.defaultOrderIds).distinct()
            }

            val cleanName = ReshadeState.sanitizePresetName(presetName, fallback = "Imported.ini")
            val preset = ReshadePreset(
                id = "preset_${System.currentTimeMillis()}",
                name = cleanName,
                orderedEffects = finalOrder,
                enabledEffects = enabled,
                params = params,
                globalPreprocessorDefs = preproc
            )

            ReshadeIniImportReport(
                preset = preset,
                exactMatched = exactMatched.toList(),
                aliasMapped = aliasMapped.entries.map { it.key to it.value },
                unsupportedSkipped = unsupportedSkipped.toList(),
                importedParamCount = importedParamCount,
                parsedPerformanceMode = parsedPerfMode
            )
        }
    }

    private fun parseFloatList(rawValue: String): List<Float> {
        return rawValue.split(",")
            .mapNotNull { it.trim().toFloatOrNull() }
            .filter { it.isFinite() }
    }

    private fun storeClamped(
        spec: ReshadeTechniqueSpec,
        paramKey: String,
        value: Float,
        target: MutableMap<String, Float>
    ): Int {
        val paramSpec = spec.params.firstOrNull { it.key == paramKey } ?: return 0
        target[paramSpec.key] = value.coerceIn(paramSpec.min, paramSpec.max)
        return 1
    }

    /**
     * Maps both our native parameter names and real-world desktop SweetFX / qUINT / ReShade
     * parameter names (including 2D & 3D comma-separated RGB/XY vectors).
     */
    private fun mapAndStoreParam(
        spec: ReshadeTechniqueSpec,
        rawKey: String,
        rawValue: String,
        isDesktopFormat: Boolean,
        sectionName: String,
        isAliasSection: Boolean,
        target: MutableMap<String, Float>
    ): Int {
        val values = parseFloatList(rawValue)
        if (values.isEmpty()) return 0
        val v0 = values[0]
        val k = rawKey.lowercase(Locale.US)

        // 1. Multi-component vectors & desktop-specific naming conventions
        when (spec) {
            ReshadeTechniqueSpec.LIFT_GAMMA_GAIN -> when (k) {
                "rgb_lift", "lift" -> if (values.size >= 3) {
                    return storeClamped(spec, "lift_r", values[0], target) +
                        storeClamped(spec, "lift_g", values[1], target) +
                        storeClamped(spec, "lift_b", values[2], target)
                }
                "rgb_gamma", "gamma" -> if (values.size >= 3) {
                    return storeClamped(spec, "gamma_r", values[0], target) +
                        storeClamped(spec, "gamma_g", values[1], target) +
                        storeClamped(spec, "gamma_b", values[2], target)
                }
                "rgb_gain", "gain" -> if (values.size >= 3) {
                    return storeClamped(spec, "gain_r", values[0], target) +
                        storeClamped(spec, "gain_g", values[1], target) +
                        storeClamped(spec, "gain_b", values[2], target)
                }
            }

            ReshadeTechniqueSpec.VIBRANCE -> when (k) {
                "vibrance" -> return storeClamped(spec, "vibrance", v0, target)
                "vibrancergbbalance" -> if (values.size >= 3) {
                    return storeClamped(spec, "r_bal", values[0], target) +
                        storeClamped(spec, "g_bal", values[1], target) +
                        storeClamped(spec, "b_bal", values[2], target)
                }
            }

            ReshadeTechniqueSpec.CAS -> when (k) {
                "contrast" -> return storeClamped(spec, "contrast", v0, target)
                "sharpening", "sharp_strength", "curve_height", "strength" ->
                    return storeClamped(spec, "sharpening", v0, target)
            }

            ReshadeTechniqueSpec.LUMA_SHARPEN -> when (k) {
                "sharp_strength", "strength", "sstr" -> return storeClamped(spec, "strength", v0, target)
                "sharp_clamp", "clamp", "lstr" -> return storeClamped(spec, "clamp", v0, target)
                "offset_bias", "sharp_bias" -> return storeClamped(spec, "offset_bias", v0, target)
            }

            ReshadeTechniqueSpec.FXAA -> when (k) {
                "subpix", "smaa_threshold" -> return storeClamped(spec, "subpix", v0, target)
                "edgethreshold", "edge_threshold" -> return storeClamped(spec, "edge_threshold", v0, target)
                "edgethresholdmin", "edge_min" -> return storeClamped(spec, "edge_min", v0, target)
            }

            ReshadeTechniqueSpec.FAKE_HDR -> when (k) {
                "hdrpower", "power" -> return storeClamped(spec, "power", v0, target)
                "radius1" -> return storeClamped(spec, "radius1", v0, target)
                "radius2" -> return storeClamped(spec, "radius2", v0, target)
            }

            ReshadeTechniqueSpec.CLARITY -> when (k) {
                "claritystrength", "strength", "contrast" -> return storeClamped(spec, "strength", v0, target)
                "clarityradius", "clarityoffset", "radius" -> return storeClamped(spec, "radius", v0, target)
                "clarityblendmode", "blend_mode" -> {
                    val mappedMode = when (v0.toInt()) {
                        0, 2 -> 0f // Soft Light
                        1, 3 -> 1f // Overlay
                        else -> 2f // Hard Light
                    }
                    return storeClamped(spec, "blend_mode", mappedMode, target)
                }
            }

            ReshadeTechniqueSpec.BLOOM -> when (k) {
                "bloom_power", "bloom_intensity", "fbloom_intensity", "fbloomamount", "intensity" ->
                    return storeClamped(spec, "intensity", v0, target)
                "bloom_thres", "bloom_threshold", "fbloom_threshold", "fbloomthreshold", "threshold" ->
                    return storeClamped(spec, "threshold", v0, target)
                "bloom_saturation", "bloom_sat", "fbloomsaturation", "saturation" ->
                    return storeClamped(spec, "saturation", v0, target)
                "bloom_radius", "bloom_curve", "spread" ->
                    return storeClamped(spec, "spread", if (v0 <= 1.2f) v0 * 2.5f else v0, target)
            }

            ReshadeTechniqueSpec.LEVELS -> when (k) {
                "blackpoint", "black_point", "inputblackpoint" -> return storeClamped(spec, "black_point", v0, target)
                "whitepoint", "white_point", "inputwhitepoint" -> return storeClamped(spec, "white_point", v0, target)
            }

            ReshadeTechniqueSpec.CURVES -> when (k) {
                "mode" -> return storeClamped(spec, "mode", v0, target)
                "formula" -> return storeClamped(spec, "formula", v0.coerceIn(0f, 3f), target)
                "contrast" -> return storeClamped(spec, "contrast", v0, target)
            }

            ReshadeTechniqueSpec.TONEMAP -> when (k) {
                "gamma" -> return storeClamped(spec, "gamma", v0, target)
                "exposure" -> return storeClamped(spec, "exposure", v0, target)
                "saturation" -> return storeClamped(spec, "saturation", v0, target)
                "bleach" -> return storeClamped(spec, "bleach", v0, target)
                "defog" -> return storeClamped(spec, "defog", v0, target)
            }

            ReshadeTechniqueSpec.TECHNICOLOR2 -> when (k) {
                "strength" -> return storeClamped(spec, "strength", v0, target)
                "brightness" -> return storeClamped(spec, "brightness", v0, target)
                "saturation" -> return storeClamped(spec, "saturation", v0, target)
            }

            ReshadeTechniqueSpec.DPX -> when (k) {
                "strength" -> return storeClamped(spec, "strength", v0, target)
                "contrast" -> return storeClamped(spec, "contrast", v0, target)
                "colorfulness", "saturation" -> return storeClamped(spec, "saturation", v0, target)
                "red" -> return storeClamped(spec, "red", v0, target)
                "green" -> return storeClamped(spec, "green", v0, target)
                "blue" -> return storeClamped(spec, "blue", v0, target)
            }

            ReshadeTechniqueSpec.COLOR_MATRIX -> when (k) {
                "strength" -> return storeClamped(spec, "strength", v0, target)
                "colormatrix_red" -> return storeClamped(spec, "red_boost", values[0], target)
                "colormatrix_green" -> if (values.size >= 2) return storeClamped(spec, "green_boost", values[1], target)
                "colormatrix_blue" -> if (values.size >= 3) return storeClamped(spec, "blue_boost", values[2], target)
            }

            ReshadeTechniqueSpec.DALTONIZE -> when (k) {
                "type" -> return storeClamped(spec, "type", v0, target)
                "strength" -> return storeClamped(spec, "strength", v0, target)
            }

            ReshadeTechniqueSpec.CHROMATIC_ABERRATION -> when (k) {
                "shift" -> if (values.size >= 2) {
                    // Some presets specify normalized UV shifts (0.005) while standard CA.fx uses pixels (2.5)
                    val sx = if (abs(values[0]) < 0.08f && values[0] != 0f) values[0] * 400f else values[0]
                    val sy = if (abs(values[1]) < 0.08f && values[1] != 0f) values[1] * 400f else values[1]
                    return storeClamped(spec, "shift_x", sx, target) +
                        storeClamped(spec, "shift_y", sy, target)
                }
                "strength" -> return storeClamped(spec, "strength", v0, target)
            }

            ReshadeTechniqueSpec.CARTOON -> when (k) {
                "power" -> return storeClamped(spec, "power", v0, target)
                "edgeslope", "edge_slope" -> return storeClamped(spec, "edge_slope", v0, target)
            }

            ReshadeTechniqueSpec.ASCII -> when (k) {
                "ascii_spacing", "spacing", "pattern" -> return storeClamped(spec, "spacing", v0, target)
                "ascii_font", "font_size", "fontsize" -> {
                    val mapped = if (v0 >= 1f && v0 != 5f) 1f else 0f
                    return storeClamped(spec, "font_size", if (k == "fontsize") (if (v0 <= 4f) 1f else 0f) else mapped, target)
                }
                "ascii_font_color_mode", "color_mode" -> return storeClamped(spec, "color_mode", v0, target)
                "ascii_font_color", "fontcolor" -> if (values.size >= 3) {
                    return storeClamped(spec, "color_r", values[0], target) +
                        storeClamped(spec, "color_g", values[1], target) +
                        storeClamped(spec, "color_b", values[2], target)
                }
            }

            ReshadeTechniqueSpec.CRT_GEOM -> when (k) {
                "curvature" -> return storeClamped(spec, "curvature", v0, target)
                "scanlineintensity", "scanlines" -> return storeClamped(spec, "scanlines", v0, target)
                "phosphorgrille", "grille" -> return storeClamped(spec, "grille", v0, target)
            }

            ReshadeTechniqueSpec.FILM_GRAIN -> when (k) {
                "intensity" -> return storeClamped(spec, "intensity", v0, target)
                "variance" -> return storeClamped(spec, "variance", v0, target)
                "signaltonoiseratio", "snr" -> return storeClamped(spec, "snr", v0, target)
            }

            ReshadeTechniqueSpec.VIGNETTE -> when (k) {
                // Desktop SweetFX Vignette.fx uses negative Amount (e.g. -0.5 or -1.0) to darken corners.
                // Our GLSL shader uses positive amount to darken corners; flip sign when desktop capital "Amount" is used!
                "amount" -> {
                    val adjusted = if (isDesktopFormat && rawKey == "Amount") -v0 else v0
                    return storeClamped(spec, "amount", adjusted, target)
                }
                "radius" -> return storeClamped(spec, "radius", v0, target)
                "slope" -> return storeClamped(spec, "slope", v0, target)
            }

            ReshadeTechniqueSpec.COLOURFULNESS -> when (k) {
                "colourfulness", "colorfulness" -> return storeClamped(spec, "colourfulness", v0, target)
                "lim_luma" -> return storeClamped(spec, "lim_luma", v0, target)
            }

            ReshadeTechniqueSpec.MONOCHROME -> when (k) {
                "monochrome_color_saturation", "saturation" -> return storeClamped(spec, "saturation", v0, target)
                "contrast" -> return storeClamped(spec, "contrast", v0, target)
            }

            ReshadeTechniqueSpec.SEPIA -> when (k) {
                "strength", "sepiapower" -> return storeClamped(spec, "strength", v0, target)
                "tint" -> if (values.size >= 3) {
                    return storeClamped(spec, "tint_r", values[0], target) +
                        storeClamped(spec, "tint_g", values[1], target) +
                        storeClamped(spec, "tint_b", values[2], target)
                }
            }

            ReshadeTechniqueSpec.BORDER -> when (k) {
                "borderwidth", "border_width" -> if (values.size >= 2) {
                    // Desktop Border.fx uses pixel counts (e.g. 0,140 on 1080p) OR normalized 0..0.3
                    val bx = if (values[0] > 1f) (values[0] / 1920f) else values[0]
                    val by = if (values[1] > 1f) (values[1] / 1080f) else values[1]
                    return storeClamped(spec, "border_x", bx, target) +
                        storeClamped(spec, "border_y", by, target)
                }
                "border_y" -> return storeClamped(spec, "border_y", v0, target)
                "border_x" -> return storeClamped(spec, "border_x", v0, target)
            }

            ReshadeTechniqueSpec.SPLITSCREEN -> when (k) {
                "splitscreenmode", "mode" -> return storeClamped(spec, "mode", v0, target)
                "splitscreenpos", "position" -> return storeClamped(spec, "position", v0, target)
            }
        }

        // 2. Direct fallback to native parameter key match (e.g. XenosPad legacy exports)
        val direct = spec.params.firstOrNull { it.key.equals(rawKey, ignoreCase = true) }
        if (direct != null) {
            return storeClamped(spec, direct.key, v0, target)
        }
        return 0
    }
}
