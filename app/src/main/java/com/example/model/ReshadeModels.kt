package com.example.model

import com.squareup.moshi.JsonClass
import java.util.Locale

enum class FilterEngineMode(val displayName: String) {
    GEFORCE_FREESTYLE("GeForce Freestyle"),
    RESHADE("ReShade FX")
}

enum class ReshadeHudCorner(val label: String) {
    TOP_RIGHT("Top Right"),
    TOP_LEFT("Top Left"),
    BOTTOM_RIGHT("Bottom Right"),
    BOTTOM_LEFT("Bottom Left")
}

enum class ReshadeUiStyle(val label: String) {
    CLASSIC_DARK("Classic Dark"),
    MIDNIGHT_BLUE("Midnight Blue"),
    LIGHT("Light"),
    SOLARIZED_DARK("Solarized Dark"),
    HIGH_CONTRAST("High Contrast")
}

enum class ReshadeParamKind {
    SLIDER,
    DROPDOWN,
    COLOR_CHANNEL_R,
    COLOR_CHANNEL_G,
    COLOR_CHANNEL_B
}

data class ReshadeParamSpec(
    val key: String,
    val label: String,
    val section: String,
    val min: Float,
    val max: Float,
    val step: Float,
    val defaultValue: Float,
    val kind: ReshadeParamKind = ReshadeParamKind.SLIDER,
    val options: List<String> = emptyList(),
    val formatDecimals: Int = 2
) {
    fun formatValue(value: Float): String {
        if (kind == ReshadeParamKind.DROPDOWN && options.isNotEmpty()) {
            val idx = value.toInt().coerceIn(0, options.lastIndex)
            return options[idx]
        }
        return when (kind) {
            ReshadeParamKind.COLOR_CHANNEL_R -> "R:${(value * 255f).toInt().coerceIn(0, 255)}"
            ReshadeParamKind.COLOR_CHANNEL_G -> "G:${(value * 255f).toInt().coerceIn(0, 255)}"
            ReshadeParamKind.COLOR_CHANNEL_B -> "B:${(value * 255f).toInt().coerceIn(0, 255)}"
            else -> if (formatDecimals <= 0) {
                value.toInt().toString()
            } else {
                String.format(Locale.US, "%.${formatDecimals}f", value)
            }
        }
    }
}

enum class ReshadeTechniqueCost(val label: String, val estimatedTaps: Int) {
    ULTRA_LOW("Ultra Low", 0),
    LOW("Low", 0),
    MEDIUM("Medium", 4),
    HIGH("High", 8)
}

enum class ReshadeTechniqueSpec(
    val id: String,
    val techniqueName: String,
    val fxFileName: String,
    val category: String,
    val description: String,
    val cost: ReshadeTechniqueCost,
    val usesTime: Boolean = false,
    val params: List<ReshadeParamSpec>
) {
    FXAA(
        id = "fxaa",
        techniqueName = "FXAA",
        fxFileName = "FXAA.fx",
        category = "Anti-Aliasing",
        description = "Fast approximate anti-aliasing to smooth jagged edges",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("subpix", "Subpixel Quality", "Anti-Aliasing", 0f, 1f, 0.05f, 0.75f),
            ReshadeParamSpec("edge_threshold", "Edge Detection Threshold", "Anti-Aliasing", 0.06f, 0.33f, 0.01f, 0.16f),
            ReshadeParamSpec("edge_min", "Darkness Threshold", "Anti-Aliasing", 0.0f, 0.12f, 0.01f, 0.04f)
        )
    ),
    CAS(
        id = "cas",
        techniqueName = "CAS",
        fxFileName = "CAS.fx",
        category = "Sharpening",
        description = "AMD FidelityFX Contrast Adaptive Sharpening without halos",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("contrast", "Contrast Adaptation", "Sharpening", 0f, 1f, 0.05f, 0.35f),
            ReshadeParamSpec("sharpening", "Sharpening Intensity", "Sharpening", 0f, 1f, 0.05f, 0.85f)
        )
    ),
    LUMA_SHARPEN(
        id = "luma_sharpen",
        techniqueName = "LumaSharpen",
        fxFileName = "LumaSharpen.fx",
        category = "Sharpening",
        description = "Luminance-only edge sharpening that preserves true colors",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("strength", "Sharpening Strength", "Sharpening", 0.1f, 3.0f, 0.05f, 0.95f),
            ReshadeParamSpec("clamp", "Sharpening Limit", "Sharpening", 0.01f, 0.25f, 0.005f, 0.045f, formatDecimals = 3),
            ReshadeParamSpec("offset_bias", "Offset Bias", "Sampling", 0.5f, 2.5f, 0.1f, 1.0f)
        )
    ),
    FAKE_HDR(
        id = "fake_hdr",
        techniqueName = "HDR",
        fxFileName = "FakeHDR.fx",
        category = "Lighting",
        description = "Simulates high dynamic range local luminance expansion",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("power", "Power", "HDR", 0.5f, 2.2f, 0.05f, 1.28f),
            ReshadeParamSpec("radius1", "Radius 1", "HDR", 0.2f, 2.5f, 0.05f, 0.80f),
            ReshadeParamSpec("radius2", "Radius 2", "HDR", 0.5f, 4.0f, 0.05f, 1.85f)
        )
    ),
    CLARITY(
        id = "clarity",
        techniqueName = "Clarity",
        fxFileName = "Clarity.fx",
        category = "Lighting",
        description = "Mid-tone local micro-contrast enhancement",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("strength", "Clarity Strength", "Clarity", -1.0f, 1.0f, 0.05f, 0.40f),
            ReshadeParamSpec("radius", "Clarity Radius", "Clarity", 1.0f, 5.0f, 0.25f, 2.5f),
            ReshadeParamSpec(
                "blend_mode", "Blend Mode", "Clarity", 0f, 2f, 1f, 0f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Soft Light", "Overlay", "Hard Light"),
                formatDecimals = 0
            )
        )
    ),
    BLOOM(
        id = "bloom",
        techniqueName = "Bloom",
        fxFileName = "qUINT_bloom.fx",
        category = "Lighting",
        description = "Soft atmospheric highlight glow",
        cost = ReshadeTechniqueCost.HIGH,
        params = listOf(
            ReshadeParamSpec("intensity", "Bloom Intensity", "Bloom", 0f, 2.0f, 0.05f, 0.45f),
            ReshadeParamSpec("threshold", "Luminance Threshold", "Bloom", 0.2f, 0.95f, 0.02f, 0.62f),
            ReshadeParamSpec("saturation", "Bloom Saturation", "Bloom", 0f, 2.0f, 0.05f, 1.15f),
            ReshadeParamSpec("spread", "Bloom Spread", "Bloom", 1.0f, 6.0f, 0.25f, 3.0f)
        )
    ),
    LIFT_GAMMA_GAIN(
        id = "lift_gamma_gain",
        techniqueName = "LiftGammaGain",
        fxFileName = "LiftGammaGain.fx",
        category = "Color Grading",
        description = "3-way RGB color grading for shadows, midtones, and highlights",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("lift_r", "RGB Lift", "Shadows (Lift)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_R),
            ReshadeParamSpec("lift_g", "RGB Lift", "Shadows (Lift)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_G),
            ReshadeParamSpec("lift_b", "RGB Lift", "Shadows (Lift)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_B),
            ReshadeParamSpec("gamma_r", "RGB Gamma", "Midtones (Gamma)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_R),
            ReshadeParamSpec("gamma_g", "RGB Gamma", "Midtones (Gamma)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_G),
            ReshadeParamSpec("gamma_b", "RGB Gamma", "Midtones (Gamma)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_B),
            ReshadeParamSpec("gain_r", "RGB Gain", "Highlights (Gain)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_R),
            ReshadeParamSpec("gain_g", "RGB Gain", "Highlights (Gain)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_G),
            ReshadeParamSpec("gain_b", "RGB Gain", "Highlights (Gain)", 0.5f, 1.5f, 0.01f, 1.00f, ReshadeParamKind.COLOR_CHANNEL_B)
        )
    ),
    LEVELS(
        id = "levels",
        techniqueName = "Levels",
        fxFileName = "Levels.fx",
        category = "Color Grading",
        description = "Sets black and white points to expand dynamic range",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("black_point", "Black Point", "Input Range", 0f, 64f, 1f, 10f, formatDecimals = 0),
            ReshadeParamSpec("white_point", "White Point", "Input Range", 190f, 255f, 1f, 245f, formatDecimals = 0)
        )
    ),
    CURVES(
        id = "curves",
        techniqueName = "Curves",
        fxFileName = "Curves.fx",
        category = "Color Grading",
        description = "Applies S-curve contrast to luma, chroma, or both",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec(
                "mode", "Mode", "Tone Curve", 0f, 2f, 1f, 0f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Luma", "Chroma", "Both Luma & Chroma"),
                formatDecimals = 0
            ),
            ReshadeParamSpec(
                "formula", "Formula", "Tone Curve", 0f, 2f, 1f, 0f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Sine S-Curve", "Smoothstep", "Filmic Contrast"),
                formatDecimals = 0
            ),
            ReshadeParamSpec("contrast", "Contrast", "Tone Curve", -1.0f, 1.0f, 0.05f, 0.25f)
        )
    ),
    TONEMAP(
        id = "tonemap",
        techniqueName = "Tonemap",
        fxFileName = "Tonemap.fx",
        category = "Color Grading",
        description = "Filmic exposure, gamma, saturation, bleach bypass, and defog",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("gamma", "Gamma", "Tonemap", 0.5f, 2.0f, 0.02f, 1.00f),
            ReshadeParamSpec("exposure", "Exposure", "Tonemap", -1.0f, 1.0f, 0.02f, 0.00f),
            ReshadeParamSpec("saturation", "Saturation", "Tonemap", -1.0f, 1.0f, 0.05f, 0.05f),
            ReshadeParamSpec("bleach", "Bleach Bypass", "Tonemap", 0f, 1.0f, 0.05f, 0.0f),
            ReshadeParamSpec("defog", "Defog", "Tonemap", 0f, 0.5f, 0.02f, 0.0f)
        )
    ),
    TECHNICOLOR2(
        id = "technicolor2",
        techniqueName = "Technicolor2",
        fxFileName = "Technicolor2.fx",
        category = "Color Grading",
        description = "Rich 3-strip Technicolor film dye emulation",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("strength", "Effect Strength", "Technicolor", 0f, 1.0f, 0.05f, 0.55f),
            ReshadeParamSpec("brightness", "Brightness", "Technicolor", 0.5f, 1.5f, 0.02f, 1.00f),
            ReshadeParamSpec("saturation", "Saturation", "Technicolor", 0f, 1.5f, 0.05f, 1.05f)
        )
    ),
    DPX(
        id = "dpx",
        techniqueName = "DPX",
        fxFileName = "DPX.fx",
        category = "Color Grading",
        description = "Cineon DPX film print curve and color richness",
        cost = ReshadeTechniqueCost.LOW,
        params = listOf(
            ReshadeParamSpec("strength", "Strength", "Cineon DPX", 0f, 1.0f, 0.05f, 0.35f),
            ReshadeParamSpec("contrast", "Contrast", "Cineon DPX", 0f, 0.5f, 0.02f, 0.12f),
            ReshadeParamSpec("saturation", "Colorfulness", "Cineon DPX", 0.5f, 2.5f, 0.05f, 1.25f),
            ReshadeParamSpec("red", "Red Curve", "RGB Balance", 1.0f, 15.0f, 0.5f, 8.0f, formatDecimals = 1),
            ReshadeParamSpec("green", "Green Curve", "RGB Balance", 1.0f, 15.0f, 0.5f, 8.0f, formatDecimals = 1),
            ReshadeParamSpec("blue", "Blue Curve", "RGB Balance", 1.0f, 15.0f, 0.5f, 8.0f, formatDecimals = 1)
        )
    ),
    COLOR_MATRIX(
        id = "color_matrix",
        techniqueName = "ColorMatrix",
        fxFileName = "ColorMatrix.fx",
        category = "Color Grading",
        description = "Custom 3x3 RGB channel mixing matrix",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("strength", "Matrix Strength", "Color Matrix", 0f, 1.0f, 0.05f, 0.65f),
            ReshadeParamSpec("red_boost", "Red Channel", "Matrix Weights", 0.5f, 1.5f, 0.02f, 1.04f),
            ReshadeParamSpec("green_boost", "Green Channel", "Matrix Weights", 0.5f, 1.5f, 0.02f, 0.98f),
            ReshadeParamSpec("blue_boost", "Blue Channel", "Matrix Weights", 0.5f, 1.5f, 0.02f, 1.06f)
        )
    ),
    VIBRANCE(
        id = "vibrance",
        techniqueName = "Vibrance",
        fxFileName = "Vibrance.fx",
        category = "Color Grading",
        description = "Intelligently saturates muted colors while protecting skin tones",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("vibrance", "Vibrance", "Vibrance", -1.0f, 1.0f, 0.05f, 0.25f),
            ReshadeParamSpec("r_bal", "Red Balance", "RGB Balance", 0.2f, 2.0f, 0.05f, 1.00f),
            ReshadeParamSpec("g_bal", "Green Balance", "RGB Balance", 0.2f, 2.0f, 0.05f, 1.00f),
            ReshadeParamSpec("b_bal", "Blue Balance", "RGB Balance", 0.2f, 2.0f, 0.05f, 1.00f)
        )
    ),
    DALTONIZE(
        id = "daltonize",
        techniqueName = "Daltonize",
        fxFileName = "Daltonize.fx",
        category = "Accessibility",
        description = "LMS colorblindness shift correction",
        cost = ReshadeTechniqueCost.LOW,
        params = listOf(
            ReshadeParamSpec(
                "type", "Type", "Colorblind Correction", 0f, 2f, 1f, 1f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Protanopia", "Deuteranopia", "Tritanopia"),
                formatDecimals = 0
            ),
            ReshadeParamSpec("strength", "Strength", "Colorblind Correction", 0f, 1.0f, 0.05f, 0.75f)
        )
    ),
    CHROMATIC_ABERRATION(
        id = "ca",
        techniqueName = "CA",
        fxFileName = "ChromaticAberration.fx",
        category = "Lens & FX",
        description = "Radial optical lens RGB channel dispersion",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("shift_x", "Shift X (px)", "Lens Dispersion", -6.0f, 6.0f, 0.25f, 2.25f),
            ReshadeParamSpec("shift_y", "Shift Y (px)", "Lens Dispersion", -6.0f, 6.0f, 0.25f, -0.75f),
            ReshadeParamSpec("strength", "Strength", "Lens Dispersion", 0f, 1.0f, 0.05f, 0.60f)
        )
    ),
    CARTOON(
        id = "cartoon",
        techniqueName = "Cartoon",
        fxFileName = "Cartoon.fx",
        category = "Stylized",
        description = "Sobel ink edge outlines and cel-shaded color bands",
        cost = ReshadeTechniqueCost.MEDIUM,
        params = listOf(
            ReshadeParamSpec("power", "Power", "Outline", 0.1f, 8.0f, 0.1f, 1.8f, formatDecimals = 1),
            ReshadeParamSpec("edge_slope", "Edge Slope", "Outline", 0.2f, 5.0f, 0.1f, 1.6f, formatDecimals = 1)
        )
    ),
    ASCII(
        id = "ascii",
        techniqueName = "ASCII",
        fxFileName = "ASCII.fx",
        category = "Stylized",
        description = "Real-time procedural 5x5 / 3x5 ASCII character glyph shader",
        cost = ReshadeTechniqueCost.LOW,
        params = listOf(
            ReshadeParamSpec("spacing", "Character Spacing", "Font style", 0f, 5f, 1f, 1f, formatDecimals = 0),
            ReshadeParamSpec(
                "font_size", "Font Size", "Font style", 0f, 1f, 1f, 0f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Normal 5x5 font", "Small 3x5 font"),
                formatDecimals = 0
            ),
            ReshadeParamSpec(
                "color_mode", "Font Color Mode", "Color options", 0f, 2f, 1f, 1f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Monochrome Font Color", "Full Source Color", "Tinted Source Color"),
                formatDecimals = 0
            ),
            ReshadeParamSpec("color_r", "Font Color", "Color options", 0f, 1f, 0.02f, 1.0f, ReshadeParamKind.COLOR_CHANNEL_R),
            ReshadeParamSpec("color_g", "Font Color", "Color options", 0f, 1f, 0.02f, 1.0f, ReshadeParamKind.COLOR_CHANNEL_G),
            ReshadeParamSpec("color_b", "Font Color", "Color options", 0f, 1f, 0.02f, 1.0f, ReshadeParamKind.COLOR_CHANNEL_B)
        )
    ),
    CRT_GEOM(
        id = "crt_geom",
        techniqueName = "CRT",
        fxFileName = "CRTGeom.fx",
        category = "Stylized",
        description = "Retro arcade CRT curvature, scanlines, and aperture grille",
        cost = ReshadeTechniqueCost.LOW,
        params = listOf(
            ReshadeParamSpec("curvature", "Screen Curvature", "CRT Geometry", 0f, 0.35f, 0.02f, 0.12f),
            ReshadeParamSpec("scanlines", "Scanline Intensity", "CRT Mask", 0f, 1.0f, 0.05f, 0.38f),
            ReshadeParamSpec("grille", "Phosphor Grille", "CRT Mask", 0f, 0.6f, 0.05f, 0.18f)
        )
    ),
    FILM_GRAIN(
        id = "film_grain",
        techniqueName = "FilmGrain",
        fxFileName = "FilmGrain.fx",
        category = "Lens & FX",
        description = "Procedural cinema film grain",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        usesTime = true,
        params = listOf(
            ReshadeParamSpec("intensity", "Intensity", "Grain", 0f, 1.0f, 0.02f, 0.28f),
            ReshadeParamSpec("variance", "Variance", "Grain", 0f, 1.0f, 0.05f, 0.45f),
            ReshadeParamSpec("snr", "Signal-to-Noise Ratio", "Grain", 0f, 12f, 1f, 6f, formatDecimals = 0)
        )
    ),
    VIGNETTE(
        id = "vignette",
        techniqueName = "Vignette",
        fxFileName = "Vignette.fx",
        category = "Lens & FX",
        description = "Natural optical lens edge darkening",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("amount", "Amount", "Vignette", -1.0f, 1.0f, 0.05f, 0.35f),
            ReshadeParamSpec("radius", "Radius", "Vignette", 0.3f, 2.0f, 0.05f, 1.10f),
            ReshadeParamSpec("slope", "Slope", "Vignette", 1.0f, 8.0f, 0.25f, 2.25f)
        )
    ),
    COLOURFULNESS(
        id = "colourfulness",
        techniqueName = "Colourfulness",
        fxFileName = "Colourfulness.fx",
        category = "Color Grading",
        description = "Perceptual saturation boost that protects highlights and shadows",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("colourfulness", "Colourfulness", "Color", -1.0f, 2.0f, 0.05f, 0.40f),
            ReshadeParamSpec("lim_luma", "Luma Limiter", "Color", 0.1f, 1.0f, 0.05f, 0.70f)
        )
    ),
    MONOCHROME(
        id = "monochrome",
        techniqueName = "Monochrome",
        fxFileName = "Monochrome.fx",
        category = "Color Grading",
        description = "Cinema black-and-white conversion with adjustable color bleed",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("saturation", "Color Bleed", "Monochrome", 0.0f, 1.0f, 0.05f, 0.0f),
            ReshadeParamSpec("contrast", "Luma Contrast", "Monochrome", -0.5f, 0.8f, 0.05f, 0.10f)
        )
    ),
    SEPIA(
        id = "sepia",
        techniqueName = "Tint",
        fxFileName = "Sepia.fx",
        category = "Color Grading",
        description = "Warm vintage sepia & tint toning",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("strength", "Strength", "Sepia", 0.0f, 1.0f, 0.05f, 0.45f),
            ReshadeParamSpec("tint_r", "Tint Color", "Sepia", 0.0f, 1.0f, 0.02f, 0.55f, ReshadeParamKind.COLOR_CHANNEL_R),
            ReshadeParamSpec("tint_g", "Tint Color", "Sepia", 0.0f, 1.0f, 0.02f, 0.43f, ReshadeParamKind.COLOR_CHANNEL_G),
            ReshadeParamSpec("tint_b", "Tint Color", "Sepia", 0.0f, 1.0f, 0.02f, 0.28f, ReshadeParamKind.COLOR_CHANNEL_B)
        )
    ),
    BORDER(
        id = "border",
        techniqueName = "Border",
        fxFileName = "Border.fx",
        category = "Lens & FX",
        description = "Cinematic letterbox & pillarbox framing bars",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec("border_y", "Top / Bottom Height", "Framing", 0.0f, 0.30f, 0.01f, 0.11f),
            ReshadeParamSpec("border_x", "Left / Right Width", "Framing", 0.0f, 0.30f, 0.01f, 0.0f)
        )
    ),
    SPLITSCREEN(
        id = "splitscreen",
        techniqueName = "Splitscreen",
        fxFileName = "Splitscreen.fx",
        category = "Utility",
        description = "Live Before/After split-screen comparison against vanilla frame",
        cost = ReshadeTechniqueCost.ULTRA_LOW,
        params = listOf(
            ReshadeParamSpec(
                "mode", "Split Mode", "Comparison", 0f, 2f, 1f, 0f,
                kind = ReshadeParamKind.DROPDOWN,
                options = listOf("Vertical (Left/Right)", "Horizontal (Top/Bottom)", "Diagonal Wipe"),
                formatDecimals = 0
            ),
            ReshadeParamSpec("position", "Split Position", "Comparison", 0.05f, 0.95f, 0.02f, 0.50f)
        )
    );

    val displayTitle: String
        get() = "$techniqueName [$fxFileName]"

    fun defaultParamMap(): Map<String, Float> =
        params.associate { it.key to it.defaultValue }

    companion object {
        val defaultOrderIds: List<String> = entries.map { it.id }

        private val byId: Map<String, ReshadeTechniqueSpec> = entries.associateBy { it.id }

        fun findById(id: String): ReshadeTechniqueSpec? = byId[id]

        fun findByTechniqueOrFile(token: String): ReshadeTechniqueSpec? {
            val clean = token.trim()
            val atSplit = clean.split("@")
            val tech = atSplit.firstOrNull()?.trim().orEmpty()
            val file = atSplit.getOrNull(1)?.trim().orEmpty()
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) ||
                    it.fxFileName.equals(clean, ignoreCase = true) ||
                    it.techniqueName.equals(tech, ignoreCase = true) ||
                    (file.isNotEmpty() && it.fxFileName.equals(file, ignoreCase = true))
            }
        }
    }
}

@JsonClass(generateAdapter = true)
data class ReshadePreset(
    val id: String,
    val name: String,
    val orderedEffects: List<String> = ReshadeTechniqueSpec.defaultOrderIds,
    val enabledEffects: List<String> = emptyList(),
    val params: Map<String, Map<String, Float>> = emptyMap(),
    val globalPreprocessorDefs: Map<String, String> = defaultPreprocessorDefs()
) {
    /** Returns all known technique IDs preserving user execution order and appending any new built-ins. */
    fun resolvedOrder(): List<String> {
        val known = ReshadeTechniqueSpec.defaultOrderIds
        val validExisting = orderedEffects.filter { ReshadeTechniqueSpec.findById(it) != null }.distinct()
        val missing = known.filterNot { it in validExisting }
        return validExisting + missing
    }

    /** Returns enabled techniques in exact sequential execution order. */
    fun activeOrderedSpecs(): List<ReshadeTechniqueSpec> {
        val enabledSet = enabledEffects.toSet()
        return resolvedOrder()
            .filter { it in enabledSet }
            .mapNotNull { ReshadeTechniqueSpec.findById(it) }
    }

    fun isEnabled(effectId: String): Boolean = effectId in enabledEffects

    fun paramValue(spec: ReshadeTechniqueSpec, paramKey: String): Float {
        val stored = params[spec.id]?.get(paramKey)
        if (stored != null && stored.isFinite()) return stored
        return spec.params.firstOrNull { it.key == paramKey }?.defaultValue ?: 0f
    }

    fun withToggleEffect(effectId: String, enabled: Boolean): ReshadePreset {
        val nextEnabled = if (enabled) {
            (enabledEffects + effectId).distinct()
        } else {
            enabledEffects.filterNot { it == effectId }
        }
        return copy(enabledEffects = nextEnabled)
    }

    fun withMoveEffect(effectId: String, delta: Int): ReshadePreset {
        val list = resolvedOrder().toMutableList()
        val index = list.indexOf(effectId)
        if (index < 0) return this
        val target = (index + delta).coerceIn(0, list.lastIndex)
        if (target == index) return this
        val item = list.removeAt(index)
        list.add(target, item)
        return copy(orderedEffects = list)
    }

    fun withParam(effectId: String, paramKey: String, value: Float): ReshadePreset {
        val nextAll = params.toMutableMap()
        val nextFx = (nextAll[effectId] ?: emptyMap()).toMutableMap()
        nextFx[paramKey] = value
        nextAll[effectId] = nextFx
        return copy(params = nextAll)
    }

    fun withResetEffect(effectId: String): ReshadePreset {
        val nextAll = params.toMutableMap()
        nextAll.remove(effectId)
        return copy(params = nextAll)
    }

    companion object {
        fun defaultPreprocessorDefs(): Map<String, String> = linkedMapOf(
            "RESHADE_DEPTH_LINEARIZATION_FAR_PLANE" to "1000.0",
            "RESHADE_DEPTH_INPUT_IS_UPSIDE_DOWN" to "0",
            "RESHADE_DEPTH_INPUT_IS_REVERSED" to "1",
            "RESHADE_DEPTH_INPUT_IS_LOGARITHMIC" to "0"
        )
    }
}

@JsonClass(generateAdapter = true)
data class ReshadeState(
    val activePresetId: String = "preset_default",
    val presets: List<ReshadePreset> = defaultPresets(),
    val effectsEnabled: Boolean = true,
    val performanceMode: Boolean = false,
    val showFpsHud: Boolean = true,
    val showFrameTimeHud: Boolean = true,
    val showClockHud: Boolean = false,
    val hudCorner: ReshadeHudCorner = ReshadeHudCorner.TOP_RIGHT,
    val uiStyle: ReshadeUiStyle = ReshadeUiStyle.CLASSIC_DARK,
    val activeToTop: Boolean = false,
    val resolutionScale: Float = 1.0f, // 0.50..1.00 for GPU fillrate optimization
    val splitCompareEnabled: Boolean = false,
    val splitComparePosition: Float = 0.5f,
    val splitCompareMode: Int = 0, // 0 = Vertical, 1 = Horizontal, 2 = Diagonal
    val presetTransitionMs: Int = 0 // 0 = instant, 250 / 500 / 1000 ms smooth transition
) {
    val activePreset: ReshadePreset
        get() = presets.firstOrNull { it.id == activePresetId }
            ?: presets.firstOrNull()
            ?: defaultPresets().first()

    val hasActiveTechniques: Boolean
        get() = effectsEnabled && activePreset.activeOrderedSpecs().isNotEmpty()

    fun withUpdatedActivePreset(transform: (ReshadePreset) -> ReshadePreset): ReshadeState {
        val current = activePreset
        val updated = transform(current)
        val exists = presets.any { it.id == current.id }
        val nextList = if (exists) {
            presets.map { if (it.id == current.id) updated else it }
        } else {
            presets + updated
        }
        return copy(activePresetId = updated.id, presets = nextList)
    }

    fun withAddedPreset(name: String, cloneActive: Boolean = true): ReshadeState {
        val cleanName = sanitizePresetName(name, fallback = "Custom.ini")
        val newId = "preset_${System.currentTimeMillis()}_${presets.size}"
        val base = if (cloneActive) activePreset else ReshadePreset(id = newId, name = cleanName)
        val created = base.copy(id = newId, name = cleanName)
        return copy(activePresetId = newId, presets = presets + created)
    }

    fun withImportedPreset(imported: ReshadePreset, addAsNew: Boolean): ReshadeState {
        val cleanName = sanitizePresetName(imported.name, fallback = "Imported.ini")
        return if (addAsNew) {
            val newId = "preset_${System.currentTimeMillis()}_${presets.size}"
            val created = imported.copy(id = newId, name = cleanName)
            copy(activePresetId = newId, presets = presets + created, effectsEnabled = true)
        } else {
            withUpdatedActivePreset { current ->
                imported.copy(id = current.id, name = cleanName)
            }.copy(effectsEnabled = true)
        }
    }

    fun withCyclePreset(delta: Int): ReshadeState {
        if (presets.size <= 1) return this
        val idx = presets.indexOfFirst { it.id == activePreset.id }.coerceAtLeast(0)
        val nextIdx = Math.floorMod(idx + delta, presets.size)
        return copy(activePresetId = presets[nextIdx].id)
    }

    fun withRenamedActivePreset(newName: String): ReshadeState {
        val cleanName = sanitizePresetName(newName, fallback = activePreset.name)
        return withUpdatedActivePreset { it.copy(name = cleanName) }
    }

    fun withResetActivePreset(): ReshadeState {
        return withUpdatedActivePreset { it.copy(params = emptyMap()) }
    }

    fun withDeletedActivePreset(): ReshadeState {
        if (presets.size <= 1) {
            // Reset single remaining preset to clean slate
            val only = activePreset.copy(enabledEffects = emptyList(), params = emptyMap())
            return copy(presets = listOf(only))
        }
        val remaining = presets.filterNot { it.id == activePreset.id }
        return copy(activePresetId = remaining.first().id, presets = remaining)
    }

    companion object {
        fun sanitizePresetName(raw: String, fallback: String = "Custom.ini"): String {
            val base = raw.trim()
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .ifBlank { fallback }
            return if (base.endsWith(".ini", ignoreCase = true)) base else "$base.ini"
        }
        fun defaultPresets(): List<ReshadePreset> = listOf(
            ReshadePreset(
                id = "preset_default",
                name = "Default.ini",
                enabledEffects = listOf("cas", "curves", "vibrance"),
                params = mapOf(
                    "cas" to mapOf("contrast" to 0.35f, "sharpening" to 0.80f),
                    "curves" to mapOf("mode" to 0f, "formula" to 0f, "contrast" to 0.22f),
                    "vibrance" to mapOf("vibrance" to 0.24f)
                )
            ),
            ReshadePreset(
                id = "preset_competitive",
                name = "Competitive_FPS.ini",
                enabledEffects = listOf("cas", "levels", "vibrance"),
                params = mapOf(
                    "cas" to mapOf("contrast" to 0.45f, "sharpening" to 0.95f),
                    "levels" to mapOf("black_point" to 6f, "white_point" to 248f),
                    "vibrance" to mapOf("vibrance" to 0.35f)
                )
            ),
            ReshadePreset(
                id = "preset_cinematic_hdr",
                name = "Cinematic_HDR.ini",
                enabledEffects = listOf("fake_hdr", "clarity", "dpx", "bloom", "vignette"),
                params = mapOf(
                    "fake_hdr" to mapOf("power" to 1.32f, "radius1" to 0.80f, "radius2" to 1.90f),
                    "clarity" to mapOf("strength" to 0.35f, "radius" to 2.5f, "blend_mode" to 0f),
                    "dpx" to mapOf("strength" to 0.32f, "contrast" to 0.14f, "saturation" to 1.25f),
                    "bloom" to mapOf("intensity" to 0.38f, "threshold" to 0.66f, "spread" to 3.0f),
                    "vignette" to mapOf("amount" to 0.32f, "radius" to 1.15f, "slope" to 2.2f)
                )
            ),
            ReshadePreset(
                id = "preset_retro_ascii",
                name = "Retro_ASCII.ini",
                enabledEffects = listOf("ascii"),
                params = mapOf(
                    "ascii" to mapOf(
                        "spacing" to 1f,
                        "font_size" to 0f,
                        "color_mode" to 1f,
                        "color_r" to 1.0f,
                        "color_g" to 1.0f,
                        "color_b" to 1.0f
                    )
                )
            ),
            ReshadePreset(
                id = "preset_anime_cel",
                name = "Anime_Cel.ini",
                enabledEffects = listOf("cartoon", "vibrance", "ca"),
                params = mapOf(
                    "cartoon" to mapOf("power" to 1.9f, "edge_slope" to 1.7f),
                    "vibrance" to mapOf("vibrance" to 0.42f),
                    "ca" to mapOf("shift_x" to 1.75f, "shift_y" to -0.50f, "strength" to 0.45f)
                )
            )
        )

        fun default(): ReshadeState = ReshadeState()
    }
}

/**
 * Real ReShade-compatible `.ini` preset serializer & parser.
 * Delegates to [ReshadeIniInterop] so presets downloaded from Nexus Mods, TheLazy,
 * SweetFX, qUINT, and desktop ReShade import with full alias & multi-vector mapping,
 * and exported `.ini` files work directly in desktop ReShade on PC as well.
 */
object ReshadeIniCodec {

    fun exportIni(preset: ReshadePreset): String =
        ReshadeIniInterop.exportDesktopIni(preset)

    fun importIni(rawIni: String, presetName: String = "Imported.ini"): Result<ReshadePreset> =
        ReshadeIniInterop.importIniWithReport(rawIni, presetName).map { it.preset }

    fun importIniWithReport(rawIni: String, presetName: String = "Imported.ini"): Result<ReshadeIniImportReport> =
        ReshadeIniInterop.importIniWithReport(rawIni, presetName)
}
