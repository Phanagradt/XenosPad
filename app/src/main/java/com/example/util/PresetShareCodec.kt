package com.example.util

import android.net.Uri
import android.util.Base64
import com.example.cloud.CloudLayoutSyncRepository
import com.example.model.ButtonThemePreset
import com.example.model.GameFilterStyle
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

sealed class ParsedShareImport {
    data class LayoutCode(val shareCode: String) : ParsedShareImport()
    data class FilterPreset(val style: GameFilterStyle) : ParsedShareImport()
    data class ButtonTheme(val theme: ButtonThemePreset) : ParsedShareImport()
}

/**
 * Compact GZIP+Base64URL share codes and `xenospad://import?code=...` deep-link helpers
 * for instant QR / code sharing of Layouts, Visual Filters, and Button Themes.
 */
object PresetShareCodec {

    const val PREFIX_FILTER = "XNF1:"
    const val PREFIX_THEME = "XNT1:"
    const val DEEP_LINK_SCHEME = "xenospad"
    const val DEEP_LINK_HOST = "import"

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val filterAdapter by lazy { moshi.adapter(GameFilterStyle::class.java) }
    private val themeAdapter by lazy { moshi.adapter(ButtonThemePreset::class.java) }

    fun buildDeepLink(code: String): String =
        "$DEEP_LINK_SCHEME://$DEEP_LINK_HOST?code=${Uri.encode(code.trim())}"

    fun extractCodeFromDeepLink(uri: Uri?): String? {
        if (uri == null) return null
        if (!uri.scheme.equals(DEEP_LINK_SCHEME, ignoreCase = true)) return null
        val fromQuery = uri.getQueryParameter("code")?.trim()
        if (!fromQuery.isNullOrBlank()) return fromQuery
        val fromPath = uri.lastPathSegment?.trim()
        return fromPath?.takeIf { it.isNotBlank() && !it.equals(DEEP_LINK_HOST, ignoreCase = true) }
    }

    fun encodeFilterPreset(style: GameFilterStyle): String {
        // Strip custom sticker image bytes so QR code remains ultra-compact and fast to scan
        val compact = style.copy(customStickerBase64 = null)
        val json = filterAdapter.toJson(compact)
        return PREFIX_FILTER + compressBase64Url(json)
    }

    fun decodeFilterPreset(raw: String): Result<GameFilterStyle> = runCatching {
        val cleaned = unwrapCode(raw)
        require(cleaned.startsWith(PREFIX_FILTER)) { "Not a XenosPad Filter share code" }
        val json = decompressBase64Url(cleaned.removePrefix(PREFIX_FILTER))
        filterAdapter.fromJson(json) ?: error("Corrupted filter preset data")
    }

    fun encodeButtonTheme(theme: ButtonThemePreset): String {
        // Strip heavy raster image blobs so theme codes stay compact and QR-scannable
        val compact = theme.copy(
            id = "",
            ownerId = "",
            authorAvatarBase64 = null,
            isDraft = true,
            isPublished = false,
            defaultStyle = theme.defaultStyle.copy(
                customImageBase64 = null,
                customPressedImageBase64 = null,
                customBackgroundBase64 = null,
                customStrokeBase64 = null
            ),
            buttonStyles = theme.buttonStyles.mapValues { (_, ov) ->
                ov.copy(
                    customImageBase64 = null,
                    customPressedImageBase64 = null,
                    customBackgroundBase64 = null,
                    customStrokeBase64 = null
                )
            },
            likesCount = 0,
            favoritesCount = 0,
            downloadsCount = 0,
            commentsCount = 0
        )
        val json = themeAdapter.toJson(compact)
        return PREFIX_THEME + compressBase64Url(json)
    }

    fun decodeButtonTheme(raw: String): Result<ButtonThemePreset> = runCatching {
        val cleaned = unwrapCode(raw)
        require(cleaned.startsWith(PREFIX_THEME)) { "Not a XenosPad Button Theme share code" }
        val json = decompressBase64Url(cleaned.removePrefix(PREFIX_THEME))
        val parsed = themeAdapter.fromJson(json) ?: error("Corrupted button theme data")
        parsed.copy(
            id = "theme_${UUID.randomUUID().toString().take(10)}",
            isDraft = true,
            isPublished = false,
            updatedAtMs = System.currentTimeMillis()
        )
    }

    fun parseAnyImport(raw: String): Result<ParsedShareImport> = runCatching {
        val cleaned = unwrapCode(raw)
        when {
            cleaned.startsWith(PREFIX_FILTER) -> {
                ParsedShareImport.FilterPreset(decodeFilterPreset(cleaned).getOrThrow())
            }
            cleaned.startsWith(PREFIX_THEME) -> {
                ParsedShareImport.ButtonTheme(decodeButtonTheme(cleaned).getOrThrow())
            }
            else -> {
                val normalized = CloudLayoutSyncRepository.normalizeShareCode(cleaned)
                if (CloudLayoutSyncRepository.isValidShareCode(normalized)) {
                    ParsedShareImport.LayoutCode(normalized)
                } else {
                    error("Unrecognized share code. Paste a 6-character Layout code, Filter code (XNF1:...), or Theme code (XNT1:...).")
                }
            }
        }
    }

    private fun unwrapCode(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("$DEEP_LINK_SCHEME://", ignoreCase = true)) {
            runCatching { Uri.parse(trimmed) }.getOrNull()?.let { uri ->
                extractCodeFromDeepLink(uri)?.let { return it }
            }
        }
        return trimmed.replace("\n", "").replace("\r", "")
    }

    private fun compressBase64Url(text: String): String {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(text.toByteArray(Charsets.UTF_8))
        }
        return Base64.encodeToString(
            bos.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
    }

    private fun decompressBase64Url(encoded: String): String {
        val compressed = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}
