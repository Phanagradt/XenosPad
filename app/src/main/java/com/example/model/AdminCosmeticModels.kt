package com.example.model

object AdminConfig {
    const val PRIMARY_ADMIN_EMAIL = "november112561@gmail.com"

    fun isPrimaryAdminEmail(email: String?): Boolean {
        val normalized = email?.trim() ?: return false
        return normalized.equals(PRIMARY_ADMIN_EMAIL, ignoreCase = true)
    }
}

enum class CosmeticItemType(val label: String, val pluralLabel: String) {
    FRAME("Profile Frame", "Frames"),
    NAME_TAG("Name Tag", "Name Tags"),
    BANNER("Profile Banner", "Banners"),
    VERIFICATION_ICON("Verification Icon", "Icons");

    companion object {
        fun fromWire(value: String?): CosmeticItemType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FRAME
    }
}

enum class ItemAvailability(val label: String, val shortBadge: String) {
    FREE_SHOP("Free in Shop", "FREE SHOP"),
    EXCLUSIVE("Exclusive (Admin Only)", "EXCLUSIVE");

    companion object {
        fun fromWire(value: String?): ItemAvailability =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: EXCLUSIVE
    }
}

enum class VerificationIconPreset(val wireId: String, val label: String) {
    CHECK("CHECK", "Check"),
    STAR("STAR", "Star"),
    BOLT("BOLT", "Bolt"),
    SHIELD("SHIELD", "Shield"),
    WORKSPACE("WORKSPACE", "Crown"),
    DIAMOND("DIAMOND", "Gem"),
    VERIFIED("VERIFIED", "Seal"),
    CUSTOM("CUSTOM", "Upload");

    companion object {
        fun fromWire(value: String?): VerificationIconPreset =
            entries.firstOrNull { it.wireId.equals(value, ignoreCase = true) } ?: VERIFIED
    }
}

data class CosmeticItem(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val type: CosmeticItemType = CosmeticItemType.FRAME,
    val availability: ItemAvailability = ItemAvailability.FREE_SHOP,
    val primaryColorHex: Long = 0xFF8CE000L,
    val secondaryColorHex: Long = 0xFF00E5FFL,
    val textColorHex: Long = 0xFFFFFFFFL,
    val borderWidthDp: Float = 3.0f,
    val tagText: String = "",
    val iconPreset: String = VerificationIconPreset.VERIFIED.wireId,
    val imageBase64: String? = null,
    val createdByUid: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

object CosmeticPalettes {
    val PRIMARY_SWATCHES: List<Pair<String, Long>> = listOf(
        "Royal Gold" to 0xFFD4AF37L,
        "Verified Blue" to 0xFF1D9BF0L,
        "GeForce Lime" to 0xFF8CE000L,
        "Tactical Cyan" to 0xFF00E5FFL,
        "DBD Crimson" to 0xFFE53935L,
        "Neon Violet" to 0xFF9C4DFFL,
        "Rose Ember" to 0xFFFF4081L,
        "Solar Amber" to 0xFFFFB300L,
        "Emerald" to 0xFF00C853L,
        "Obsidian" to 0xFF151C28L
    )

    val SECONDARY_SWATCHES: List<Pair<String, Long>> = listOf(
        "Amber Glow" to 0xFFFFD54FL,
        "Sky Pulse" to 0xFF40C4FFL,
        "Dark Gold" to 0xFF4A3500L,
        "Midnight" to 0xFF0B1324L,
        "Crimson Deep" to 0xFF5D0F18L,
        "Void Indigo" to 0xFF28124BL,
        "Lime Frost" to 0xFFC6FF00L,
        "Pure White" to 0xFFFFFFFFL,
        "Steel" to 0xFF37474FL,
        "Coral" to 0xFFFF7043L
    )

    val TEXT_SWATCHES: List<Pair<String, Long>> = listOf(
        "White" to 0xFFFFFFFFL,
        "Gold" to 0xFFFFD54FL,
        "Lime" to 0xFF8CE000L,
        "Cyan" to 0xFF00E5FFL,
        "Dark Ink" to 0xFF0A0F18L
    )
}

object BuiltInShopCatalog {
    val defaultItems: List<CosmeticItem> = listOf(
        // Profile Frames
        CosmeticItem(
            id = "builtin_frame_neon_lime",
            name = "GeForce Pulse Ring",
            description = "Electric lime-to-cyan kinetic avatar ring.",
            type = CosmeticItemType.FRAME,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF8CE000L,
            secondaryColorHex = 0xFF00E5FFL,
            borderWidthDp = 3.4f
        ),
        CosmeticItem(
            id = "builtin_frame_cyber_violet",
            name = "Cyber Nova Halo",
            description = "Synthwave violet and magenta glowing halo.",
            type = CosmeticItemType.FRAME,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFFB388FFL,
            secondaryColorHex = 0xFFFF4081L,
            borderWidthDp = 3.6f
        ),
        CosmeticItem(
            id = "builtin_frame_solar_gold",
            name = "Champion Gold Rim",
            description = "Molten gold tournament frame for top builders.",
            type = CosmeticItemType.FRAME,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFFFFD54FL,
            secondaryColorHex = 0xFFFF6F00L,
            borderWidthDp = 3.8f
        ),
        CosmeticItem(
            id = "builtin_frame_frost_blue",
            name = "PlayStation Frost",
            description = "Ice-blue crystalline edge inspired by console UI.",
            type = CosmeticItemType.FRAME,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF4CA8FFL,
            secondaryColorHex = 0xFF0052B4L,
            borderWidthDp = 3.2f
        ),
        // Name Tags
        CosmeticItem(
            id = "builtin_tag_cloud_ace",
            name = "Cloud Ace Tag",
            description = "Sleek tactical emerald tag for cloud gamers.",
            type = CosmeticItemType.NAME_TAG,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF0F3D2EL,
            secondaryColorHex = 0xFF1F7A54L,
            textColorHex = 0xFF8CE000L,
            borderWidthDp = 1.4f,
            tagText = "CLOUD ACE"
        ),
        CosmeticItem(
            id = "builtin_tag_theme_smith",
            name = "Theme Architect",
            description = "Violet studio tag for custom theme creators.",
            type = CosmeticItemType.NAME_TAG,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF2B1354L,
            secondaryColorHex = 0xFF6A1B9AL,
            textColorHex = 0xFFEAD7FFL,
            borderWidthDp = 1.5f,
            tagText = "THEME MAKER"
        ),
        CosmeticItem(
            id = "builtin_tag_sniper_ads",
            name = "Deadeye Tag",
            description = "Crimson crosshair tag for precision shooters.",
            type = CosmeticItemType.NAME_TAG,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF5C0A18L,
            secondaryColorHex = 0xFFD32F2FL,
            textColorHex = 0xFFFFEBEE,
            borderWidthDp = 1.4f,
            tagText = "DEADEYE"
        ),
        CosmeticItem(
            id = "builtin_tag_console_pro",
            name = "Console Pro",
            description = "Deep ocean blue tag for handheld masters.",
            type = CosmeticItemType.NAME_TAG,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF0B2347L,
            secondaryColorHex = 0xFF0070D1L,
            textColorHex = 0xFFFFFFFFL,
            borderWidthDp = 1.4f,
            tagText = "CONSOLE PRO"
        ),
        // Profile Banners
        CosmeticItem(
            id = "builtin_banner_neon_grid",
            name = "Neon Horizon Banner",
            description = "Electric cyan & midnight horizon header.",
            type = CosmeticItemType.BANNER,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF00B4D8L,
            secondaryColorHex = 0xFF0B132BL,
            textColorHex = 0xFF8CE000L,
            borderWidthDp = 1.5f,
            tagText = "NEON HORIZON"
        ),
        CosmeticItem(
            id = "builtin_banner_crimson_fog",
            name = "Blood Fog Banner",
            description = "Atmospheric crimson mist header for horror fans.",
            type = CosmeticItemType.BANNER,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFFB71C1CL,
            secondaryColorHex = 0xFF14070BL,
            textColorHex = 0xFFFFCDD2L,
            borderWidthDp = 1.5f,
            tagText = "ENTITY FOG"
        ),
        CosmeticItem(
            id = "builtin_banner_xbox_vault",
            name = "Emerald Vault Banner",
            description = "Rich console emerald gradient backdrop.",
            type = CosmeticItemType.BANNER,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF107C10L,
            secondaryColorHex = 0xFF0B170CL,
            textColorHex = 0xFFA5F799L,
            borderWidthDp = 1.5f,
            tagText = "EMERALD VAULT"
        ),
        CosmeticItem(
            id = "builtin_banner_aurora_gold",
            name = "Aurora Gold Banner",
            description = "Royal indigo melting into championship gold.",
            type = CosmeticItemType.BANNER,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFFFFB300L,
            secondaryColorHex = 0xFF1B1038L,
            textColorHex = 0xFFFFF8E1L,
            borderWidthDp = 1.5f,
            tagText = "AURORA GOLD"
        ),
        // Verification / Badge Icons
        CosmeticItem(
            id = "builtin_icon_bolt",
            name = "Overclock Bolt",
            description = "High-voltage lightning badge beside your name.",
            type = CosmeticItemType.VERIFICATION_ICON,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF8CE000L,
            secondaryColorHex = 0xFF00BFA5L,
            textColorHex = 0xFF061108L,
            iconPreset = VerificationIconPreset.BOLT.wireId
        ),
        CosmeticItem(
            id = "builtin_icon_diamond",
            name = "Diamond Creator",
            description = "Faceted crystal emblem for standout designers.",
            type = CosmeticItemType.VERIFICATION_ICON,
            availability = ItemAvailability.FREE_SHOP,
            primaryColorHex = 0xFF00E5FFL,
            secondaryColorHex = 0xFF3D5AFEL,
            textColorHex = 0xFFFFFFFFL,
            iconPreset = VerificationIconPreset.DIAMOND.wireId
        )
    )

    fun mergeWithRemote(remote: List<CosmeticItem>): List<CosmeticItem> {
        val remoteIds = remote.map { it.id }.toSet()
        return remote + defaultItems.filterNot { it.id in remoteIds }
    }
}
