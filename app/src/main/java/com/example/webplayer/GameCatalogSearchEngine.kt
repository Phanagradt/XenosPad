package com.example.webplayer

import com.example.model.PinnedGamePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GameSearchCandidate(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverImageUrl: String,
    val logoImageUrl: String = "",
    val recommendedPlatform: PinnedGamePlatform = PinnedGamePlatform.GEFORCE_NOW,
    val accentHex: Long = 0xFF76B900L
)

/**
 * Live game search helper for Pinning Games without copying URLs manually.
 * Combines curated cloud-gaming hits (including non-Steam titles like Fortnite, Genshin, Minecraft,
 * Starfield, and Forza) with live Steam Store public catalog search results.
 * Supplies both a landscape banner (`coverImageUrl`) and a dedicated logo/icon (`logoImageUrl`).
 */
object GameCatalogSearchEngine {

    private fun steamBanner(appId: Int): String =
        "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg"

    private fun steamLogo(appId: Int): String =
        "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$appId/logo.png"

    private val curatedCatalog: List<GameSearchCandidate> = listOf(
        GameSearchCandidate(
            id = "curated_fortnite",
            title = "Fortnite",
            subtitle = "Battle Royale • GeForce NOW / xCloud",
            coverImageUrl = "https://cdn2.unrealengine.com/fortnite-chapter-5-key-art-1920x1080-7b6f2b9d72b1.jpg",
            logoImageUrl = "https://upload.wikimedia.org/wikipedia/commons/7/7c/Fortnite_F_lettermark_logo.png",
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF00D4FFL
        ),
        GameSearchCandidate(
            id = "curated_dbd",
            title = "Dead by Daylight",
            subtitle = "Survival Horror • GFN / xCloud / Steam",
            coverImageUrl = steamBanner(381210),
            logoImageUrl = steamLogo(381210),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFFF4D6DL
        ),
        GameSearchCandidate(
            id = "curated_cyberpunk",
            title = "Cyberpunk 2077",
            subtitle = "Open World RPG • GFN / Steam Link",
            coverImageUrl = steamBanner(1091500),
            logoImageUrl = steamLogo(1091500),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFFACC15L
        ),
        GameSearchCandidate(
            id = "curated_apex",
            title = "Apex Legends",
            subtitle = "FPS Battle Royale • GFN / Steam Link",
            coverImageUrl = steamBanner(1172470),
            logoImageUrl = steamLogo(1172470),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFFF4D6DL
        ),
        GameSearchCandidate(
            id = "curated_cs2",
            title = "Counter-Strike 2",
            subtitle = "Tactical FPS • GFN / Steam Link",
            coverImageUrl = steamBanner(730),
            logoImageUrl = steamLogo(730),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFF97316L
        ),
        GameSearchCandidate(
            id = "curated_starfield",
            title = "Starfield",
            subtitle = "Sci-Fi RPG • Xbox Cloud / GFN / Steam",
            coverImageUrl = steamBanner(1716740),
            logoImageUrl = steamLogo(1716740),
            recommendedPlatform = PinnedGamePlatform.XBOX_CLOUD,
            accentHex = 0xFF107C10L
        ),
        GameSearchCandidate(
            id = "curated_forza5",
            title = "Forza Horizon 5",
            subtitle = "Racing • Xbox Cloud / GFN / Steam",
            coverImageUrl = steamBanner(1551360),
            logoImageUrl = steamLogo(1551360),
            recommendedPlatform = PinnedGamePlatform.XBOX_CLOUD,
            accentHex = 0xFF107C10L
        ),
        GameSearchCandidate(
            id = "curated_halo_inf",
            title = "Halo Infinite",
            subtitle = "Arena FPS • Xbox Cloud / Steam Link",
            coverImageUrl = steamBanner(1240440),
            logoImageUrl = steamLogo(1240440),
            recommendedPlatform = PinnedGamePlatform.XBOX_CLOUD,
            accentHex = 0xFF107C10L
        ),
        GameSearchCandidate(
            id = "curated_cod",
            title = "Call of Duty",
            subtitle = "FPS • GeForce NOW / Xbox Cloud / Steam",
            coverImageUrl = steamBanner(1938090),
            logoImageUrl = steamLogo(1938090),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF76B900L
        ),
        GameSearchCandidate(
            id = "curated_genshin",
            title = "Genshin Impact",
            subtitle = "Action RPG • GeForce NOW / xCloud",
            coverImageUrl = "https://upload.wikimedia.org/wikipedia/en/5/5d/Impact_Genshin_cover.jpg",
            logoImageUrl = "https://upload.wikimedia.org/wikipedia/en/5/5d/Impact_Genshin_cover.jpg",
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF38BDF8L
        ),
        GameSearchCandidate(
            id = "curated_marvel_rivals",
            title = "Marvel Rivals",
            subtitle = "Hero Shooter • GeForce NOW / Steam",
            coverImageUrl = steamBanner(2767030),
            logoImageUrl = steamLogo(2767030),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFEF4444L
        ),
        GameSearchCandidate(
            id = "curated_destiny2",
            title = "Destiny 2",
            subtitle = "Looter Shooter • GeForce NOW / Steam",
            coverImageUrl = steamBanner(1085660),
            logoImageUrl = steamLogo(1085660),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF60A5FAL
        ),
        GameSearchCandidate(
            id = "curated_elden_ring",
            title = "ELDEN RING",
            subtitle = "Action RPG • Steam Link",
            coverImageUrl = steamBanner(1245620),
            logoImageUrl = steamLogo(1245620),
            recommendedPlatform = PinnedGamePlatform.STEAM_LINK,
            accentHex = 0xFFD97706L
        ),
        GameSearchCandidate(
            id = "curated_gtav",
            title = "Grand Theft Auto V",
            subtitle = "Open World • Xbox Cloud / Steam Link",
            coverImageUrl = steamBanner(271590),
            logoImageUrl = steamLogo(271590),
            recommendedPlatform = PinnedGamePlatform.STEAM_LINK,
            accentHex = 0xFF22C55EL
        ),
        GameSearchCandidate(
            id = "curated_witcher3",
            title = "The Witcher 3: Wild Hunt",
            subtitle = "Action RPG • GFN / Steam Link",
            coverImageUrl = steamBanner(292030),
            logoImageUrl = steamLogo(292030),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFDC2626L
        ),
        GameSearchCandidate(
            id = "curated_palworld",
            title = "Palworld",
            subtitle = "Survival Craft • Xbox Cloud / GFN / Steam",
            coverImageUrl = steamBanner(1623730),
            logoImageUrl = steamLogo(1623730),
            recommendedPlatform = PinnedGamePlatform.XBOX_CLOUD,
            accentHex = 0xFF38BDF8L
        ),
        GameSearchCandidate(
            id = "curated_rocket_league",
            title = "Rocket League",
            subtitle = "Sports Arcade • GeForce NOW",
            coverImageUrl = steamBanner(252950),
            logoImageUrl = steamLogo(252950),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF3B82F6L
        ),
        GameSearchCandidate(
            id = "curated_r6",
            title = "Tom Clancy's Rainbow Six Siege",
            subtitle = "Tactical FPS • GFN / xCloud / Steam",
            coverImageUrl = steamBanner(359550),
            logoImageUrl = steamLogo(359550),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF38BDF8L
        ),
        GameSearchCandidate(
            id = "curated_bg3",
            title = "Baldur's Gate 3",
            subtitle = "CRPG • GeForce NOW / Steam Link",
            coverImageUrl = steamBanner(1086940),
            logoImageUrl = steamLogo(1086940),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFA855F7L
        ),
        GameSearchCandidate(
            id = "curated_rust",
            title = "Rust",
            subtitle = "Survival • GeForce NOW / Steam Link",
            coverImageUrl = steamBanner(252490),
            logoImageUrl = steamLogo(252490),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFEA580CL
        ),
        GameSearchCandidate(
            id = "curated_minecraft",
            title = "Minecraft",
            subtitle = "Sandbox • Xbox Cloud / PC",
            coverImageUrl = "https://www.minecraft.net/content/dam/games/minecraft/key-art/Vanilla-PMP_Collection-Carousel-0_Buzzy-Bees_1280x768.jpg",
            logoImageUrl = "https://upload.wikimedia.org/wikipedia/en/b/b6/Minecraft_2024_cover_art.png",
            recommendedPlatform = PinnedGamePlatform.XBOX_CLOUD,
            accentHex = 0xFF22C55EL
        ),
        GameSearchCandidate(
            id = "curated_wukong",
            title = "Black Myth: Wukong",
            subtitle = "Action RPG • GeForce NOW / Steam Link",
            coverImageUrl = steamBanner(2358720),
            logoImageUrl = steamLogo(2358720),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFF59E0BL
        ),
        GameSearchCandidate(
            id = "curated_warframe",
            title = "Warframe",
            subtitle = "Co-Op Action • GeForce NOW / Steam",
            coverImageUrl = steamBanner(230410),
            logoImageUrl = steamLogo(230410),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFF06B6D4L
        ),
        GameSearchCandidate(
            id = "curated_overwatch2",
            title = "Overwatch 2",
            subtitle = "Hero Shooter • GeForce NOW / Steam",
            coverImageUrl = steamBanner(2357570),
            logoImageUrl = steamLogo(2357570),
            recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
            accentHex = 0xFFF97316L
        )
    )

    fun popularDefaults(): List<GameSearchCandidate> = curatedCatalog.take(12)

    suspend fun searchGames(rawQuery: String): List<GameSearchCandidate> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return popularDefaults()

        val localMatches = curatedCatalog.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true)
        }

        val remoteMatches = withContext(Dispatchers.IO) {
            fetchSteamStoreSearch(query)
        }

        val merged = LinkedHashMap<String, GameSearchCandidate>()
        localMatches.forEach { merged[it.title.lowercase()] = it }
        remoteMatches.forEach { item ->
            val key = item.title.lowercase()
            if (!merged.containsKey(key)) {
                merged[key] = item
            }
        }
        return merged.values.take(16).toList()
    }

    private fun fetchSteamStoreSearch(query: String): List<GameSearchCandidate> {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://store.steampowered.com/api/storesearch/?term=$encoded&l=english&cc=US")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android; XenosPad)")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val items = json.optJSONArray("items") ?: return emptyList()
            val results = ArrayList<GameSearchCandidate>(items.length())
            for (i in 0 until minOf(items.length(), 12)) {
                val obj = items.optJSONObject(i) ?: continue
                val appId = obj.optInt("id", 0)
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val tiny = obj.optString("tiny_image", "")
                val cover = if (appId > 0) steamBanner(appId) else tiny
                val logo = if (appId > 0) steamLogo(appId) else ""
                results += GameSearchCandidate(
                    id = "steam_$appId",
                    title = name,
                    subtitle = "PC / Cloud Title • Pick GeForce NOW, xCloud, or Steam Link",
                    coverImageUrl = cover,
                    logoImageUrl = logo,
                    recommendedPlatform = PinnedGamePlatform.GEFORCE_NOW,
                    accentHex = 0xFF76B900L
                )
            }
            results
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn?.disconnect()
        }
    }
}
