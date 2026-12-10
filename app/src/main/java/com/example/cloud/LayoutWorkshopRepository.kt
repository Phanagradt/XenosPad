package com.example.cloud

import android.content.Context
import com.example.R
import com.example.model.ControllerProfile
import com.example.model.GameGenre
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class WorkshopLayoutItem(
    val id: String,
    val ownerId: String,
    val authorName: String,
    val authorAvatarBase64: String? = null,
    val name: String,
    val gameTitle: String,
    val genre: GameGenre,
    val description: String,
    val profile: ControllerProfile,
    val likesCount: Int = 0,
    val downloadsCount: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = createdAtMs
)

/**
 * Community Layout Workshop repository backed by Firestore /layout_workshop/{layoutId}.
 * Allows signed-in users to upload their controller layouts, update their uploaded layouts in place,
 * browse/search community layouts, like layouts, download/import them straight into local Profiles,
 * and delete their own uploads.
 */
class LayoutWorkshopRepository(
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
        check(!uid.isNullOrBlank()) { "Please sign in with Google to use the Layout Workshop." }
        return uid
    }

    suspend fun fetchPublishedLayouts(limitCount: Long = 40L): Result<List<WorkshopLayoutItem>> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeLimit = limitCount.coerceIn(1L, 50L)
        return try {
            val snap = db.collection(COLLECTION_LAYOUT_WORKSHOP)
                .whereEqualTo("published", true)
                .limit(safeLimit)
                .get()
                .await()
            val items = snap.documents.mapNotNull { doc ->
                val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                fromDocumentMap(doc.id, data)
            }.sortedByDescending { it.downloadsCount * 3 + it.likesCount * 5 + (it.createdAtMs / 86_400_000L).toInt() }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COLLECTION_LAYOUT_WORKSHOP)
            Result.failure(e)
        }
    }

    suspend fun publishLayout(
        profile: ControllerProfile,
        description: String,
        authorName: String,
        authorAvatarBase64: String?
    ): Result<WorkshopLayoutItem> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val docId = "wl_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "$COLLECTION_LAYOUT_WORKSHOP/$docId"

        val safeAuthor = authorName.trim().ifEmpty { "XenosPad Player" }.take(80)
        val safeName = profile.name.trim().ifEmpty { "Custom Layout" }.take(80)
        val safeGame = profile.gameTitle.trim().ifEmpty { "Cloud Game" }.take(100)
        val safeDesc = description.trim().take(400)
        val safeAvatar = authorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= 70_000 }

        val payload = mutableMapOf<String, Any>(
            "ownerId" to uid,
            "authorName" to safeAuthor,
            "name" to safeName,
            "gameTitle" to safeGame,
            "genre" to profile.genre.name.take(32),
            "description" to safeDesc,
            "globalOpacity" to profile.globalOpacity.toDouble().coerceIn(0.2, 1.0),
            "gridSnap" to profile.gridSnap,
            "controls" to CloudLayoutSyncRepository.serializeControls(
                controls = profile.controls.take(MAX_WORKSHOP_CONTROLS),
                layers = profile.layers
            ),
            "published" to true,
            "likesCount" to 0,
            "downloadsCount" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (safeAvatar != null) {
            payload["authorAvatarBase64"] = safeAvatar
        }

        return try {
            db.collection(COLLECTION_LAYOUT_WORKSHOP).document(docId).set(payload).await()
            val nowMs = System.currentTimeMillis()
            Result.success(
                WorkshopLayoutItem(
                    id = docId,
                    ownerId = uid,
                    authorName = safeAuthor,
                    authorAvatarBase64 = safeAvatar,
                    name = safeName,
                    gameTitle = safeGame,
                    genre = profile.genre,
                    description = safeDesc,
                    profile = profile.copy(
                        id = "ws_$docId",
                        controls = profile.controls.take(MAX_WORKSHOP_CONTROLS),
                        isActive = false,
                        updatedAt = nowMs
                    ),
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

    /**
     * Updates an already uploaded Workshop layout in place, preserving its document ID,
     * likesCount, downloadsCount, and createdAt timestamp.
     */
    suspend fun updateLayout(
        existingItem: WorkshopLayoutItem,
        updatedName: String,
        updatedGameTitle: String,
        updatedGenre: GameGenre,
        updatedDescription: String,
        sourceProfile: ControllerProfile,
        authorName: String,
        authorAvatarBase64: String?
    ): Result<WorkshopLayoutItem> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        if (existingItem.ownerId != uid) {
            return Result.failure(IllegalStateException("Only the layout creator can update this upload."))
        }
        val docId = existingItem.id
        val path = "$COLLECTION_LAYOUT_WORKSHOP/$docId"
        val payload = buildUpdatePayload(
            name = updatedName,
            gameTitle = updatedGameTitle,
            genre = updatedGenre,
            description = updatedDescription,
            sourceProfile = sourceProfile,
            authorName = authorName,
            authorAvatarBase64 = authorAvatarBase64
        )

        return try {
            db.collection(COLLECTION_LAYOUT_WORKSHOP).document(docId).update(payload).await()
            val nowMs = System.currentTimeMillis()
            val safeAuthor = payload["authorName"] as String
            val safeName = payload["name"] as String
            val safeGame = payload["gameTitle"] as String
            val safeDesc = payload["description"] as String
            val safeAvatar = (payload["authorAvatarBase64"] as? String) ?: existingItem.authorAvatarBase64
            val safeOpacity = (payload["globalOpacity"] as Double).toFloat()
            val safeControls = sourceProfile.controls.take(MAX_WORKSHOP_CONTROLS)

            Result.success(
                existingItem.copy(
                    authorName = safeAuthor,
                    authorAvatarBase64 = safeAvatar,
                    name = safeName,
                    gameTitle = safeGame,
                    genre = updatedGenre,
                    description = safeDesc,
                    profile = sourceProfile.copy(
                        id = "ws_$docId",
                        name = safeName,
                        gameTitle = safeGame,
                        genre = updatedGenre,
                        controls = safeControls,
                        globalOpacity = safeOpacity,
                        gridSnap = sourceProfile.gridSnap,
                        isActive = false,
                        updatedAt = nowMs
                    ),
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

    suspend fun toggleLike(layoutId: String, currentlyLiked: Boolean): Result<Boolean> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection(COLLECTION_LAYOUT_WORKSHOP).document(layoutId)
        val likeRef = docRef.collection("likes").document(uid)
        val path = "$COLLECTION_LAYOUT_WORKSHOP/$layoutId/likes/$uid"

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

    suspend fun recordDownload(layoutId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_LAYOUT_WORKSHOP/$layoutId"
        return try {
            db.collection(COLLECTION_LAYOUT_WORKSHOP)
                .document(layoutId)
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

    suspend fun deleteLayout(layoutId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_LAYOUT_WORKSHOP/$layoutId"
        return try {
            db.collection(COLLECTION_LAYOUT_WORKSHOP).document(layoutId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun checkLikedIds(layoutIds: List<String>): Set<String> {
        val uid = auth.currentUser?.uid ?: return emptySet()
        val liked = mutableSetOf<String>()
        for (id in layoutIds.take(30)) {
            val exists = runCatching {
                db.collection(COLLECTION_LAYOUT_WORKSHOP)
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
        private const val COLLECTION_LAYOUT_WORKSHOP = "layout_workshop"
        const val MAX_WORKSHOP_CONTROLS = 40

        /**
         * Builds the Firestore update map using ONLY keys permitted by /layout_workshop/{layoutId}
         * owner update security rules, keeping ownerId, createdAt, likesCount, and downloadsCount intact.
         */
        fun buildUpdatePayload(
            name: String,
            gameTitle: String,
            genre: GameGenre,
            description: String,
            sourceProfile: ControllerProfile,
            authorName: String,
            authorAvatarBase64: String?
        ): Map<String, Any> {
            val safeAuthor = authorName.trim().ifEmpty { "XenosPad Player" }.take(80)
            val safeName = name.trim().ifEmpty { "Custom Layout" }.take(80)
            val safeGame = gameTitle.trim().ifEmpty { "Cloud Game" }.take(100)
            val safeDesc = description.trim().take(400)
            val safeAvatar = authorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= 70_000 }

            val payload = mutableMapOf<String, Any>(
                "authorName" to safeAuthor,
                "name" to safeName,
                "gameTitle" to safeGame,
                "genre" to genre.name.take(32),
                "description" to safeDesc,
                "globalOpacity" to sourceProfile.globalOpacity.toDouble().coerceIn(0.2, 1.0),
                "gridSnap" to sourceProfile.gridSnap,
                "controls" to CloudLayoutSyncRepository.serializeControls(
                    controls = sourceProfile.controls.take(MAX_WORKSHOP_CONTROLS),
                    layers = sourceProfile.layers
                ),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeAvatar != null) {
                payload["authorAvatarBase64"] = safeAvatar
            }
            return payload
        }

        fun fromDocumentMap(documentId: String, data: Map<String, Any?>): WorkshopLayoutItem? {
            if (documentId.isBlank()) return null
            val ownerId = (data["ownerId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
            val name = (data["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val authorName = (data["authorName"] as? String)?.trim()?.ifEmpty { "XenosPad Player" }
                ?: "XenosPad Player"
            val authorAvatar = (data["authorAvatarBase64"] as? String)?.takeIf { it.isNotBlank() }
            val gameTitle = (data["gameTitle"] as? String)?.trim()?.ifEmpty { "Cloud Game" }
                ?: "Cloud Game"
            val genreName = data["genre"] as? String
            val genre = GameGenre.entries.firstOrNull { it.name == genreName } ?: GameGenre.CUSTOM
            val description = (data["description"] as? String)?.trim().orEmpty()
            val globalOpacity = ((data["globalOpacity"] as? Number)?.toFloat() ?: 0.85f).coerceIn(0.2f, 1.0f)
            val gridSnap = (data["gridSnap"] as? Boolean) ?: true
            val rawControls = data["controls"] as? List<*> ?: emptyList<Any?>()
            val controls = rawControls.mapNotNull { entry ->
                (entry as? Map<*, *>)?.let { CloudLayoutSyncRepository.mapToControl(it) }
            }
            val likesCount = ((data["likesCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            val downloadsCount = ((data["downloadsCount"] as? Number)?.toInt() ?: 0).coerceAtLeast(0)
            val createdAtMs = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: System.currentTimeMillis()
            val updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: createdAtMs

            val profile = ControllerProfile(
                id = "ws_$documentId",
                name = name,
                gameTitle = gameTitle,
                genre = genre,
                controls = controls,
                globalOpacity = globalOpacity,
                gridSnap = gridSnap,
                isActive = false,
                updatedAt = updatedAtMs
            )

            return WorkshopLayoutItem(
                id = documentId,
                ownerId = ownerId,
                authorName = authorName,
                authorAvatarBase64 = authorAvatar,
                name = name,
                gameTitle = gameTitle,
                genre = genre,
                description = description,
                profile = profile,
                likesCount = likesCount,
                downloadsCount = downloadsCount,
                createdAtMs = createdAtMs,
                updatedAtMs = updatedAtMs
            )
        }
    }
}
