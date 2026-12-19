package com.example.model

import com.squareup.moshi.JsonClass

enum class AppFeatureSection(val key: String, val label: String) {
    HOME("home", "Home"),
    PROFILES("profiles", "Layouts"),
    WORKSHOP("workshop", "Workshop"),
    SHOP("shop", "Shop"),
    FILTERS("filters", "Visuals"),
    GALLERY("gallery", "Gallery"),
    SETTINGS("settings", "Settings");

    companion object {
        fun fromKey(key: String?): AppFeatureSection =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: HOME
    }
}

enum class FeatureHeaderStyle(val label: String) {
    STANDARD("Standard Card"),
    BANNER("Accent Banner"),
    COMPACT("Compact Bar"),
    GLASS("Frosted Glass")
}

@JsonClass(generateAdapter = true)
data class FeatureAppearanceConfig(
    val accentHex: Long? = null,
    val surfaceHex: Long? = null,
    val cardCornerDp: Float? = null,
    val headerStyle: FeatureHeaderStyle = FeatureHeaderStyle.STANDARD,
    val compactCards: Boolean = false
)

@JsonClass(generateAdapter = true)
data class CustomAppThemeConfig(
    val id: String = "custom_theme_default",
    val name: String = "My Custom Theme",
    val description: String = "",
    val ownerId: String = "",
    val authorName: String = "",
    val basePlatformTheme: String = AppPlatformTheme.XENOS_DEFAULT.name,
    val canvasBgHex: Long = 0xFF0A0F18L,
    val surfaceHex: Long = 0xFF131C2BL,
    val accentPrimaryHex: Long = 0xFF8CE000L,
    val accentSecondaryHex: Long = 0xFF00E5FFL,
    val cardCornerDp: Float = 16f,
    val borderWidthDp: Float = 1.2f,
    val shortcutScale: Float = 1.0f,
    val shortcutColumns: Int = 3,
    val shortcutCornerDp: Float = 14f,
    val shortcutShowLabels: Boolean = true,
    val featureStyles: Map<String, FeatureAppearanceConfig> = emptyMap(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun styleFor(section: AppFeatureSection): FeatureAppearanceConfig =
        featureStyles[section.key] ?: FeatureAppearanceConfig()

    fun resolvedBasePlatformTheme(): AppPlatformTheme =
        AppPlatformTheme.entries.firstOrNull { it.name == basePlatformTheme }
            ?: AppPlatformTheme.XENOS_DEFAULT
}

data class AppThemeWorkshopItem(
    val id: String = "",
    val ownerId: String = "",
    val authorName: String = "Creator",
    val authorAvatarBase64: String? = null,
    val name: String = "",
    val description: String = "",
    val basePlatformTheme: String = AppPlatformTheme.XENOS_DEFAULT.name,
    val config: CustomAppThemeConfig = CustomAppThemeConfig(),
    val likesCount: Int = 0,
    val downloadsCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

enum class NotificationType(val wireId: String, val badgeLabel: String) {
    NEW_BUTTON_THEME("NEW_BUTTON_THEME", "Button Theme"),
    NEW_APP_THEME("NEW_APP_THEME", "App Theme"),
    NEW_LAYOUT("NEW_LAYOUT", "Button Layout"),
    NEW_FILTER_PRESET("NEW_FILTER_PRESET", "Filter / ReShade"),
    NEW_POST("NEW_POST", "Community Post"),
    NEW_FOLLOWER("NEW_FOLLOWER", "New Follower");

    companion object {
        fun fromWire(value: String?): NotificationType =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: NEW_BUTTON_THEME
    }
}

data class CreatorNotification(
    val id: String = "",
    val recipientUid: String = "",
    val senderUid: String = "",
    val senderName: String = "Creator",
    val senderAvatarBase64: String? = null,
    val type: NotificationType = NotificationType.NEW_BUTTON_THEME,
    val title: String = "",
    val body: String = "",
    val targetId: String? = null,
    val read: Boolean = false,
    val createdAtMs: Long = 0L
)

data class FollowRecord(
    val followerUid: String = "",
    val creatorUid: String = "",
    val displayName: String = "",
    val createdAtMs: Long = 0L
)
