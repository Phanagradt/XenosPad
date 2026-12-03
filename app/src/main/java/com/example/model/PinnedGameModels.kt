package com.example.model

import com.squareup.moshi.JsonClass
import java.io.File
import java.util.UUID

/**
 * Target cloud or local-streaming platform for a pinned game.
 */
enum class PinnedGamePlatform(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val accentHex: Long
) {
    GEFORCE_NOW(
        displayName = "GeForce NOW",
        shortLabel = "GeForce NOW",
        subtitle = "Launches directly in XenosPad GeForce NOW Web Play",
        accentHex = 0xFF76B900L
    ),
    XBOX_CLOUD(
        displayName = "Xbox Cloud (xCloud)",
        shortLabel = "xCloud",
        subtitle = "Launches directly in XenosPad Xbox Cloud Gaming Web Play",
        accentHex = 0xFF107C10L
    ),
    STEAM_LINK(
        displayName = "Steam Link",
        shortLabel = "Steam Link",
        subtitle = "Opens Steam Link app (or Play Store if not installed) with Touch HUD",
        accentHex = 0xFF1A9FFFL
    )
}

/**
 * A user-pinned game entry displayed in the Cockpit & Console Pinned Games Hub.
 * Launching a pinned game automatically loads its assigned control layout profile,
 * Freestyle visual filter slot, and Built-in Region Bypass server before launching the chosen service.
 */
@JsonClass(generateAdapter = true)
data class PinnedGame(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val profileId: String,
    val filterSlot: Int = 0, // 0 = Off, 1..3 = Style 1..3
    val regionPreset: GfnRegionPreset = GfnRegionPreset.OFF,
    val accentHex: Long = ControlAccent.LIME.hex,
    val customLaunchUrl: String = "",
    val lastPlayedAtMs: Long = 0L,
    val platform: PinnedGamePlatform = PinnedGamePlatform.GEFORCE_NOW,
    val coverImageUrl: String = "",
    val logoImageUrl: String = "",
    val customLogoPath: String = "",
    val customBannerPath: String = "",
    val buttonThemeId: String = ""
) {
    fun normalizedLaunchUrl(): String? {
        val trimmed = customLaunchUrl.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            null
        }
    }

    fun hasCustomLogo(): Boolean =
        customLogoPath.isNotBlank() && File(customLogoPath).exists()

    fun hasCustomBanner(): Boolean =
        customBannerPath.isNotBlank() && File(customBannerPath).exists()

    /**
     * Preferred artwork for 1:1 square Quick Launch tiles (Xbox, PS5, Nintendo Switch, Steam capsules).
     * Prefers user-uploaded custom 1:1 logo -> auto-fetched game logo -> banner fallback.
     */
    fun resolvedLogoModel(): Any? = when {
        hasCustomLogo() -> File(customLogoPath)
        logoImageUrl.isNotBlank() -> logoImageUrl
        hasCustomBanner() -> File(customBannerPath)
        coverImageUrl.isNotBlank() -> coverImageUrl
        else -> null
    }

    /**
     * Preferred artwork for landscape Quick Launch cards & full-bleed hero backdrops
     * (Cockpit Hub, Epic Quick Launch, Steam focused hero, Xbox/PS5 background).
     */
    fun resolvedBannerModel(): Any? = when {
        hasCustomBanner() -> File(customBannerPath)
        coverImageUrl.isNotBlank() -> coverImageUrl
        hasCustomLogo() -> File(customLogoPath)
        logoImageUrl.isNotBlank() -> logoImageUrl
        else -> null
    }

    /**
     * True when the active logo artwork is a transparent emblem/title-logo (e.g. Steam `logo.png`)
     * that looks best rendered with ContentScale.Fit over a dark gradient or banner backdrop.
     */
    fun isTransparentEmblemLogo(): Boolean {
        if (hasCustomLogo()) return false
        return logoImageUrl.endsWith("/logo.png", ignoreCase = true) ||
            logoImageUrl.contains("lettermark_logo.png", ignoreCase = true)
    }
}

object PinnedGameCatalog {
    val quickSuggestions: List<String> = listOf(
        "Fortnite",
        "Apex Legends",
        "Cyberpunk 2077",
        "Genshin Impact",
        "Call of Duty",
        "Counter-Strike 2",
        "Dead by Daylight",
        "Starfield",
        "Forza Horizon 5",
        "Rocket League"
    )
}
