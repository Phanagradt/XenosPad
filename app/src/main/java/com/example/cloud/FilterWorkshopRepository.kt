package com.example.cloud

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.FilterEngineMode
import com.example.model.GameFilterStyle
import com.example.model.ReshadeIniCodec
import com.example.model.ReshadePreset
import com.example.util.ButtonImageCodec
import com.example.util.PresetShareCodec
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.abs

/**
 * Community-published Game Filter (GeForce Freestyle) or ReShade FX (.ini) preset
 * stored in Firestore /filter_presets/{presetId}. Every published preset MUST carry
 * between 1 and 3 preview screenshots (encoded as Base64 JPEG/WebP).
 */
data class FilterWorkshopItem(
    val id: String,
    val ownerId: String,
    val authorName: String,
    val authorAvatarBase64: String? = null,
    val name: String,
    val gameTitle: String,
    val description: String,
    val engineMode: FilterEngineMode,
    val presetPayload: String,
    val effectTags: List<String> = emptyList(),
    val previewImagesBase64: List<String>,
    val likesCount: Int = 0,
    val downloadsCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = createdAtMs
)

class FilterWorkshopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Please sign in with Google to use the Filter & ReShade Workshop." }
        return uid
    }

    suspend fun fetchPublishedPresets(limitCount: Long = 40L): Result<List<FilterWorkshopItem>> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeLimit = limitCount.coerceIn(1L, 50L)
        return try {
            val snap = db.collection(COLLECTION_FILTER_PRESETS)
                .whereEqualTo("published", true)
                .limit(safeLimit)
                .get()
                .await()
            val items = snap.documents.mapNotNull { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                fromDocumentMap(doc.id, data)
            }.sortedByDescending {
                it.downloadsCount * 3 + it.likesCount * 5 + (it.createdAtMs / 86_400_000L).toInt()
            }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COLLECTION_FILTER_PRESETS)
            Result.failure(e)
        }
    }

    suspend fun publishPreset(
        name: String,
        gameTitle: String,
        description: String,
        engineMode: FilterEngineMode,
        presetPayload: String,
        effectTags: List<String>,
        previewImagesBase64: List<String>,
        authorName: String,
        authorAvatarBase64: String?
    ): Result<FilterWorkshopItem> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val validatedImages = validatePreviewImages(previewImagesBase64)
            .getOrElse { return Result.failure(it) }
        val cleanPayload = presetPayload.trim()
        if (cleanPayload.length < 2 || cleanPayload.length > MAX_PAYLOAD_CHARS) {
            return Result.failure(IllegalArgumentException("Preset configuration data is invalid or too large."))
        }

        val docId = "fp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "$COLLECTION_FILTER_PRESETS/$docId"
        val payload = buildCreatePayload(
            ownerId = uid,
            authorName = authorName,
            authorAvatarBase64 = authorAvatarBase64,
            name = name,
            gameTitle = gameTitle,
            description = description,
            engineMode = engineMode,
            presetPayload = cleanPayload,
            effectTags = effectTags,
            previewImagesBase64 = validatedImages
        )

        return try {
            db.collection(COLLECTION_FILTER_PRESETS).document(docId).set(payload).await()
            val nowMs = System.currentTimeMillis()
            @Suppress("UNCHECKED_CAST")
            Result.success(
                FilterWorkshopItem(
                    id = docId,
                    ownerId = uid,
                    authorName = payload["authorName"] as String,
                    authorAvatarBase64 = payload["authorAvatarBase64"] as? String,
                    name = payload["name"] as String,
                    gameTitle = payload["gameTitle"] as String,
                    description = payload["description"] as String,
                    engineMode = engineMode,
                    presetPayload = cleanPayload,
                    effectTags = payload["effectTags"] as List<String>,
                    previewImagesBase64 = validatedImages,
                    likesCount = 0,
                    downloadsCount = 0,
                    createdAtMs = nowMs,
                    updatedAtMs = nowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreset(
        existingItem: FilterWorkshopItem,
        updatedName: String,
        updatedGameTitle: String,
        updatedDescription: String,
        updatedEngineMode: FilterEngineMode,
        updatedPayload: String,
        updatedEffectTags: List<String>,
        updatedPreviewImagesBase64: List<String>,
        authorName: String,
        authorAvatarBase64: String?
    ): Result<FilterWorkshopItem> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        if (existingItem.ownerId != uid) {
            return Result.failure(IllegalStateException("Only the preset creator can update this upload."))
        }
        val validatedImages = validatePreviewImages(updatedPreviewImagesBase64)
            .getOrElse { return Result.failure(it) }
        val cleanPayload = updatedPayload.trim()
        if (cleanPayload.length < 2 || cleanPayload.length > MAX_PAYLOAD_CHARS) {
            return Result.failure(IllegalArgumentException("Preset configuration data is invalid or too large."))
        }

        val docId = existingItem.id
        val path = "$COLLECTION_FILTER_PRESETS/$docId"
        val updateMap = buildUpdatePayload(
            authorName = authorName,
            authorAvatarBase64 = authorAvatarBase64,
            name = updatedName,
            gameTitle = updatedGameTitle,
            description = updatedDescription,
            engineMode = updatedEngineMode,
            presetPayload = cleanPayload,
            effectTags = updatedEffectTags,
            previewImagesBase64 = validatedImages
        )

        return try {
            db.collection(COLLECTION_FILTER_PRESETS).document(docId).update(updateMap).await()
            val nowMs = System.currentTimeMillis()
            @Suppress("UNCHECKED_CAST")
            Result.success(
                existingItem.copy(
                    authorName = updateMap["authorName"] as String,
                    authorAvatarBase64 = (updateMap["authorAvatarBase64"] as? String) ?: existingItem.authorAvatarBase64,
                    name = updateMap["name"] as String,
                    gameTitle = updateMap["gameTitle"] as String,
                    description = updateMap["description"] as String,
                    engineMode = updatedEngineMode,
                    presetPayload = cleanPayload,
                    effectTags = updateMap["effectTags"] as List<String>,
                    previewImagesBase64 = validatedImages,
                    updatedAtMs = nowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(presetId: String, currentlyLiked: Boolean): Result<Boolean> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection(COLLECTION_FILTER_PRESETS).document(presetId)
        val likeRef = docRef.collection("likes").document(uid)
        val path = "$COLLECTION_FILTER_PRESETS/$presetId/likes/$uid"

        return try {
            if (currentlyLiked) {
                likeRef.delete().await()
                docRef.update("likesCount", FieldValue.increment(-1L)).await()
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                docRef.update("likesCount", FieldValue.increment(1L)).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordDownload(presetId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_FILTER_PRESETS/$presetId"
        return try {
            db.collection(COLLECTION_FILTER_PRESETS)
                .document(presetId)
                .update("downloadsCount", FieldValue.increment(1L))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePreset(presetId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_FILTER_PRESETS/$presetId"
        return try {
            db.collection(COLLECTION_FILTER_PRESETS).document(presetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun checkLikedIds(presetIds: List<String>): Set<String> {
        val uid = auth.currentUser?.uid ?: return emptySet()
        val liked = mutableSetOf<String>()
        for (id in presetIds.take(30)) {
            val exists = runCatching {
                db.collection(COLLECTION_FILTER_PRESETS)
                    .document(id)
                    .collection("likes")
                    .document(uid)
                    .get()
                    .await()
                    .exists()
            }.getOrDefault(false)
            if (exists) liked += id
        }
        return liked
    }

    companion object {
        const val COLLECTION_FILTER_PRESETS = "filter_presets"
        const val MIN_PREVIEW_IMAGES = 1
        const val MAX_PREVIEW_IMAGES = 3
        const val MIN_PREVIEW_BASE64_CHARS = 100
        const val MAX_PREVIEW_BASE64_CHARS = 180_000
        const val MAX_PAYLOAD_CHARS = 60_000
        const val MAX_EFFECT_TAGS = 12

        suspend fun encodePreviewUriToBase64(context: Context, uri: Uri): Result<String> {
            return ButtonImageCodec.encodeUriToBase64(
                context = context,
                uri = uri,
                cropSquare = false,
                maxDimPx = 640,
                maxEncodedBytes = 115 * 1024
            ).mapCatching { encoded ->
                if (encoded.length < MIN_PREVIEW_BASE64_CHARS || encoded.length > MAX_PREVIEW_BASE64_CHARS) {
                    throw IllegalArgumentException("Preview screenshot could not be compressed within size limits.")
                }
                encoded
            }
        }

        fun validatePreviewImages(images: List<String>): Result<List<String>> {
            val cleaned = images.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleaned.size < MIN_PREVIEW_IMAGES) {
                return Result.failure(
                    IllegalArgumentException("At least 1 preview screenshot is required before uploading a preset.")
                )
            }
            if (cleaned.size > MAX_PREVIEW_IMAGES) {
                return Result.failure(
                    IllegalArgumentException("Up to $MAX_PREVIEW_IMAGES preview screenshots are allowed per preset.")
                )
            }
            cleaned.forEachIndexed { index, img ->
                if (img.length < MIN_PREVIEW_BASE64_CHARS || img.length > MAX_PREVIEW_BASE64_CHARS) {
                    return Result.failure(
                        IllegalArgumentException("Preview image #${index + 1} is invalid or exceeds size limit.")
                    )
                }
            }
            return Result.success(cleaned)
        }

        private val freestyleMoshi: Moshi by lazy {
            Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        }
        private val freestyleAdapter by lazy {
            freestyleMoshi.adapter(GameFilterStyle::class.java)
        }

        fun encodeReshadePayload(preset: ReshadePreset): String =
            ReshadeIniCodec.exportIni(preset)

        fun encodeFreestylePayload(style: GameFilterStyle): String =
            freestyleAdapter.toJson(style.copy(customStickerBase64 = null))

        fun decodeReshadePreset(item: FilterWorkshopItem): Result<ReshadePreset> =
            ReshadeIniCodec.importIni(item.presetPayload, item.name)

        fun decodeFreestyleStyle(item: FilterWorkshopItem): Result<GameFilterStyle> {
            val raw = item.presetPayload.trim()
            if (raw.startsWith("{")) {
                return runCatching {
                    freestyleAdapter.fromJson(raw) ?: error("Corrupted Freestyle preset JSON")
                }
            }
            return PresetShareCodec.decodeFilterPreset(raw)
        }

        fun extractReshadeEffectTags(preset: ReshadePreset): List<String> =
            preset.activeOrderedSpecs()
                .map { it.fxFileName.take(40) }
                .distinct()
                .take(MAX_EFFECT_TAGS)

        fun extractFreestyleEffectTags(style: GameFilterStyle): List<String> {
            val tags = mutableListOf<String>()
            if (style.sharpenEnabled && style.sharpenAmount > 0.01f) tags += "Sharpen"
            if (style.sharpenPlusEnabled && style.sharpenPlusIntensity > 0.01f) tags += "Sharpen+"
            if (style.brightnessContrastEnabled && (
                    abs(style.effectiveExposure) > 0.01f ||
                    abs(style.contrast) > 0.01f ||
                    abs(style.highlights) > 0.01f ||
                    abs(style.shadows) > 0.01f ||
                    abs(style.gamma) > 0.01f
                )
            ) tags += "Exposure/Contrast"
            if (style.detailsEnabled) tags += "Details HDR"
            if (style.colorEnabled && (abs(style.colorVibrance) > 0.01f || abs(style.temperature) > 0.01f || style.tintIntensity > 0.01f)) {
                tags += "Color/Vibrance"
            }
            if (style.moodEnabled) tags += style.moodPreset.displayName
            if (style.vignetteEnabled) tags += "Vignette"
            if (style.nightModeEnabled) tags += "Night Mode"
            if (style.colorblindEnabled) tags += style.colorblindMode.shortCode
            if (style.blackWhiteEnabled) tags += "B&W"
            if (style.sepiaEnabled) tags += "Sepia"
            if (style.oldFilmEnabled) tags += "Old Film"
            if (style.specialFxEnabled) tags += style.specialFxMode.displayName
            if (style.painterlyEnabled) tags += "Painterly"
            if (style.dofEnabled) tags += "Depth of Field"
            if (style.letterboxEnabled) tags += "Letterbox"
            if (tags.isEmpty()) tags += "Custom Filter"
            return tags.take(MAX_EFFECT_TAGS)
        }

        fun buildCreatePayload(
            ownerId: String,
            authorName: String,
            authorAvatarBase64: String?,
            name: String,
            gameTitle: String,
            description: String,
            engineMode: FilterEngineMode,
            presetPayload: String,
            effectTags: List<String>,
            previewImagesBase64: List<String>
        ): Map<String, Any> {
            val safeAuthor = authorName.trim().ifEmpty { "XenosPad Player" }.take(80)
            val safeName = name.trim().ifEmpty { "Custom Preset" }.take(80)
            val safeGame = gameTitle.trim().ifEmpty { "All Games" }.take(100)
            val safeDesc = description.trim().take(400)
            val safeAvatar = authorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= 70_000 }
            val safeTags = effectTags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(MAX_EFFECT_TAGS)

            val map = mutableMapOf<String, Any>(
                "ownerId" to ownerId,
                "authorName" to safeAuthor,
                "name" to safeName,
                "gameTitle" to safeGame,
                "description" to safeDesc,
                "engineMode" to engineMode.name,
                "presetPayload" to presetPayload.take(MAX_PAYLOAD_CHARS),
                "effectTags" to safeTags,
                "previewImagesBase64" to previewImagesBase64.take(MAX_PREVIEW_IMAGES),
                "published" to true,
                "likesCount" to 0,
                "downloadsCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeAvatar != null) {
                map["authorAvatarBase64"] = safeAvatar
            }
            return map
        }

        fun buildUpdatePayload(
            authorName: String,
            authorAvatarBase64: String?,
            name: String,
            gameTitle: String,
            description: String,
            engineMode: FilterEngineMode,
            presetPayload: String,
            effectTags: List<String>,
            previewImagesBase64: List<String>
        ): Map<String, Any> {
            val safeAuthor = authorName.trim().ifEmpty { "XenosPad Player" }.take(80)
            val safeName = name.trim().ifEmpty { "Custom Preset" }.take(80)
            val safeGame = gameTitle.trim().ifEmpty { "All Games" }.take(100)
            val safeDesc = description.trim().take(400)
            val safeAvatar = authorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= 70_000 }
            val safeTags = effectTags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(MAX_EFFECT_TAGS)

            val map = mutableMapOf<String, Any>(
                "authorName" to safeAuthor,
                "name" to safeName,
                "gameTitle" to safeGame,
                "description" to safeDesc,
                "engineMode" to engineMode.name,
                "presetPayload" to presetPayload.take(MAX_PAYLOAD_CHARS),
                "effectTags" to safeTags,
                "previewImagesBase64" to previewImagesBase64.take(MAX_PREVIEW_IMAGES),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeAvatar != null) {
                map["authorAvatarBase64"] = safeAvatar
            }
            return map
        }

        fun fromDocumentMap(documentId: String, data: Map<String, Any?>): FilterWorkshopItem? {
            if (documentId.isBlank()) return null
            val ownerId = (data["ownerId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
            val name = (data["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val engineName = data["engineMode"] as? String ?: return null
            val engineMode = FilterEngineMode.entries.firstOrNull { it.name == engineName } ?: return null
            val payload = (data["presetPayload"] as? String)?.takeIf { it.length >= 2 } ?: return null
            val rawPreviews = (data["previewImagesBase64"] as? List<*>)
                ?.mapNotNull { (it as? String)?.takeIf { s -> s.length >= MIN_PREVIEW_BASE64_CHARS } }
                ?: emptyList()
            if (rawPreviews.isEmpty()) return null

            val authorName = (data["authorName"] as? String)?.trim()?.ifEmpty { "XenosPad Player" }
                ?: "XenosPad Player"
            val authorAvatar = (data["authorAvatarBase64"] as? String)?.takeIf { it.isNotBlank() }
            val gameTitle = (data["gameTitle"] as? String)?.trim()?.ifEmpty { "All Games" } ?: "All Games"
            val description = (data["description"] as? String)?.trim().orEmpty()
            val effectTags = (data["effectTags"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?.take(MAX_EFFECT_TAGS)
                ?: emptyList()
            val likesCount = ((data["likesCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            val downloadsCount = ((data["downloadsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            val createdAtMs = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
            val updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: createdAtMs

            return FilterWorkshopItem(
                id = documentId,
                ownerId = ownerId,
                authorName = authorName,
                authorAvatarBase64 = authorAvatar,
                name = name,
                gameTitle = gameTitle,
                description = description,
                engineMode = engineMode,
                presetPayload = payload,
                effectTags = effectTags,
                previewImagesBase64 = rawPreviews,
                likesCount = likesCount,
                downloadsCount = downloadsCount,
                createdAtMs = createdAtMs,
                updatedAtMs = updatedAtMs
            )
        }
    }
}
