package com.example.cloud

import android.content.Context
import com.example.R
import com.example.model.AppThemeWorkshopItem
import com.example.model.CreatorNotification
import com.example.model.CustomAppThemeConfig
import com.example.model.NotificationType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository managing:
 * 1. Followers & Following social graph (/users/{uid}/following & /public_profiles/{creatorUid}/followers)
 * 2. Creator Release & Follower Notifications Inbox (/users/{uid}/notifications)
 * 3. Custom App Themes Workshop (/app_themes & likes)
 */
class SocialAndAppThemeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val appThemeAdapter = moshi.adapter(CustomAppThemeConfig::class.java)

    private fun requireUid(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Please sign in with Google to use Workshop, Following & Notifications." }
        return uid
    }

    // -------------------------------------------------------------------------
    // Followers & Following
    // -------------------------------------------------------------------------

    suspend fun fetchMyFollowingIds(): Result<Set<String>> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/following"
        return try {
            val snap = db.collection("users")
                .document(uid)
                .collection("following")
                .limit(100)
                .get()
                .await()
            Result.success(snap.documents.map { it.id }.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun followCreator(
        creatorUid: String,
        creatorName: String,
        myDisplayName: String,
        myAvatarBase64: String?
    ): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeCreator = sanitizeId(creatorUid)
        if (safeCreator == myUid) return Result.failure(IllegalArgumentException("You cannot follow yourself."))
        val path = "public_profiles/$safeCreator/followers/$myUid"
        return try {
            val existing = db.collection("users").document(myUid)
                .collection("following").document(safeCreator).get().await()
            if (existing.exists()) return Result.success(Unit)

            val safeCreatorName = creatorName.trim().ifEmpty { "Creator" }.take(50)
            val safeMyName = myDisplayName.trim().ifEmpty { "Player" }.take(50)

            // 1. Write follower edge on creator's public profile first (required by notification rule)
            db.collection("public_profiles").document(safeCreator)
                .collection("followers").document(myUid)
                .set(
                    mapOf(
                        "followerUid" to myUid,
                        "creatorUid" to safeCreator,
                        "displayName" to safeMyName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // 2. Write following edge on my account
            db.collection("users").document(myUid)
                .collection("following").document(safeCreator)
                .set(
                    mapOf(
                        "followerUid" to myUid,
                        "creatorUid" to safeCreator,
                        "displayName" to safeCreatorName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            // 3. Increment counters safely (best-effort so missing profile doc doesn't block edge)
            runCatching {
                db.collection("public_profiles").document(safeCreator)
                    .update("followersCount", FieldValue.increment(1)).await()
            }
            runCatching {
                db.collection("public_profiles").document(myUid)
                    .update("followingCount", FieldValue.increment(1)).await()
            }

            // 4. Send NEW_FOLLOWER notification to creator
            val notifId = "follow_${myUid.take(12)}_${System.currentTimeMillis()}"
            val notifPayload = mutableMapOf<String, Any>(
                "recipientUid" to safeCreator,
                "senderUid" to myUid,
                "senderName" to safeMyName,
                "type" to NotificationType.NEW_FOLLOWER.wireId,
                "title" to "New Follower",
                "body" to "$safeMyName started following your creator updates!",
                "targetId" to myUid,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            myAvatarBase64?.takeIf { it.isNotBlank() && it.length <= MAX_AVATAR_B64 }?.let {
                notifPayload["senderAvatarBase64"] = it
            }
            runCatching {
                db.collection("users").document(safeCreator)
                    .collection("notifications").document(notifId)
                    .set(notifPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unfollowCreator(creatorUid: String): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeCreator = sanitizeId(creatorUid)
        val path = "public_profiles/$safeCreator/followers/$myUid"
        return try {
            val followingDoc = db.collection("users").document(myUid)
                .collection("following").document(safeCreator)
            val existed = followingDoc.get().await().exists()
            followingDoc.delete().await()
            runCatching {
                db.collection("public_profiles").document(safeCreator)
                    .collection("followers").document(myUid)
                    .delete().await()
            }
            if (existed) {
                runCatching {
                    db.collection("public_profiles").document(safeCreator)
                        .update("followersCount", FieldValue.increment(-1)).await()
                }
                runCatching {
                    db.collection("public_profiles").document(myUid)
                        .update("followingCount", FieldValue.increment(-1)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Notifications Inbox (/users/{uid}/notifications)
    // -------------------------------------------------------------------------

    suspend fun fetchMyNotifications(): Result<List<CreatorNotification>> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/notifications"
        return try {
            val snap = db.collection("users")
                .document(uid)
                .collection("notifications")
                .limit(50)
                .get()
                .await()
            val items = snap.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                CreatorNotification(
                    id = doc.id,
                    recipientUid = d["recipientUid"] as? String ?: uid,
                    senderUid = d["senderUid"] as? String ?: "",
                    senderName = d["senderName"] as? String ?: "Creator",
                    senderAvatarBase64 = d["senderAvatarBase64"] as? String,
                    type = NotificationType.fromWire(d["type"] as? String),
                    title = d["title"] as? String ?: "Creator Update",
                    body = d["body"] as? String ?: "",
                    targetId = d["targetId"] as? String,
                    read = d["read"] as? Boolean ?: false,
                    createdAtMs = extractTimestampMs(d["createdAt"])
                )
            }.sortedByDescending { it.createdAtMs }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeId(notificationId)
        return try {
            db.collection("users").document(uid)
                .collection("notifications").document(safeId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        if (notificationIds.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("notifications")
            notificationIds.take(50).forEach { id ->
                batch.update(col.document(sanitizeId(id)), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return try {
            db.collection("users").document(uid)
                .collection("notifications").document(sanitizeId(notificationId))
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fan-out notification to all followers of the signed-in creator when they publish
     * a new Button Theme, App Theme, Button Layout, or Community Post.
     */
    suspend fun notifyFollowersOfRelease(
        creatorName: String,
        creatorAvatarBase64: String?,
        type: NotificationType,
        itemTitle: String,
        targetId: String
    ) {
        val myUid = auth.currentUser?.uid ?: return
        runCatching {
            val followersSnap = db.collection("public_profiles")
                .document(myUid)
                .collection("followers")
                .limit(100)
                .get()
                .await()
            if (followersSnap.isEmpty) return

            val safeCreator = creatorName.trim().ifEmpty { "Creator" }.take(50)
            val safeTitle = "New ${type.badgeLabel}: ${itemTitle.trim()}".take(100)
            val safeBody = "$safeCreator just published \"${itemTitle.trim()}\" to the Workshop.".take(260)
            val cleanAvatar = creatorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= MAX_AVATAR_B64 }

            followersSnap.documents.forEach { doc ->
                val followerUid = doc.id
                if (followerUid.isBlank() || followerUid == myUid) return@forEach
                val notifId = "rel_${type.wireId.lowercase()}_${UUID.randomUUID().toString().take(8)}"
                val payload = mutableMapOf<String, Any>(
                    "recipientUid" to followerUid,
                    "senderUid" to myUid,
                    "senderName" to safeCreator,
                    "type" to type.wireId,
                    "title" to safeTitle,
                    "body" to safeBody,
                    "targetId" to targetId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                if (cleanAvatar != null) payload["senderAvatarBase64"] = cleanAvatar
                runCatching {
                    db.collection("users").document(followerUid)
                        .collection("notifications").document(notifId)
                        .set(payload)
                        .await()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Custom App Themes Workshop (/app_themes/{themeId})
    // -------------------------------------------------------------------------

    suspend fun fetchPublishedAppThemes(): Result<List<AppThemeWorkshopItem>> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        return try {
            val snap = db.collection(COL_APP_THEMES)
                .whereEqualTo("published", true)
                .limit(50)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val d = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return@mapNotNull null
                decodeAppTheme(doc.id, d)
            }.sortedByDescending { it.updatedAtMs }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, COL_APP_THEMES)
            Result.failure(e)
        }
    }

    suspend fun fetchLikedAppThemeIds(themeIds: List<String>): Result<Set<String>> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val liked = mutableSetOf<String>()
        for (id in themeIds.take(50)) {
            runCatching {
                val doc = db.collection(COL_APP_THEMES).document(sanitizeId(id))
                    .collection("likes").document(uid).get().await()
                if (doc.exists()) liked += id
            }
        }
        return Result.success(liked)
    }

    suspend fun publishAppTheme(
        config: CustomAppThemeConfig,
        authorName: String,
        authorAvatarBase64: String?
    ): Result<AppThemeWorkshopItem> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val docId = "apptheme_${UUID.randomUUID().toString().take(10)}"
        val cleanName = config.name.trim().ifEmpty { "Custom App Theme" }.take(60)
        val cleanDesc = config.description.trim().take(300)
        val cleanAuthor = authorName.trim().ifEmpty { "Creator" }.take(50)
        val cleanAvatar = authorAvatarBase64?.takeIf { it.isNotBlank() && it.length <= MAX_AVATAR_B64 }
        val finalConfig = config.copy(
            id = docId,
            name = cleanName,
            description = cleanDesc,
            ownerId = uid,
            authorName = cleanAuthor,
            updatedAtMs = System.currentTimeMillis()
        )
        val json = appThemeAdapter.toJson(finalConfig)
        if (json.length > 120_000) {
            return Result.failure(IllegalArgumentException("App Theme data is too large to upload."))
        }
        return try {
            val payload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "authorName" to cleanAuthor,
                "name" to cleanName,
                "description" to cleanDesc,
                "basePlatformTheme" to finalConfig.basePlatformTheme.take(40),
                "themeJson" to json,
                "published" to true,
                "likesCount" to 0,
                "downloadsCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanAvatar != null) payload["authorAvatarBase64"] = cleanAvatar

            db.collection(COL_APP_THEMES).document(docId).set(payload).await()

            // Notify followers of the new App Theme drop!
            notifyFollowersOfRelease(
                creatorName = cleanAuthor,
                creatorAvatarBase64 = cleanAvatar,
                type = NotificationType.NEW_APP_THEME,
                itemTitle = cleanName,
                targetId = docId
            )

            val now = System.currentTimeMillis()
            Result.success(
                AppThemeWorkshopItem(
                    id = docId,
                    ownerId = uid,
                    authorName = cleanAuthor,
                    authorAvatarBase64 = cleanAvatar,
                    name = cleanName,
                    description = cleanDesc,
                    basePlatformTheme = finalConfig.basePlatformTheme,
                    config = finalConfig,
                    likesCount = 0,
                    downloadsCount = 0,
                    createdAtMs = now,
                    updatedAtMs = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, "$COL_APP_THEMES/$docId")
            Result.failure(e)
        }
    }

    suspend fun toggleLikeAppTheme(themeId: String): Result<Boolean> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeId(themeId)
        val themeRef = db.collection(COL_APP_THEMES).document(safeId)
        val likeRef = themeRef.collection("likes").document(uid)
        return try {
            val exists = likeRef.get().await().exists()
            if (exists) {
                likeRef.delete().await()
                runCatching { themeRef.update("likesCount", FieldValue.increment(-1)).await() }
                Result.success(false)
            } else {
                likeRef.set(mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
                runCatching { themeRef.update("likesCount", FieldValue.increment(1)).await() }
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "$COL_APP_THEMES/$safeId/likes/$uid")
            Result.failure(e)
        }
    }

    suspend fun recordAppThemeDownload(themeId: String) {
        if (auth.currentUser?.uid.isNullOrBlank()) return
        runCatching {
            db.collection(COL_APP_THEMES)
                .document(sanitizeId(themeId))
                .update("downloadsCount", FieldValue.increment(1))
                .await()
        }
    }

    suspend fun deleteAppTheme(themeId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeId = sanitizeId(themeId)
        return try {
            db.collection(COL_APP_THEMES).document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, "$COL_APP_THEMES/$safeId")
            Result.failure(e)
        }
    }

    private fun decodeAppTheme(id: String, d: Map<String, Any?>): AppThemeWorkshopItem? {
        val json = d["themeJson"] as? String ?: return null
        val config = runCatching { appThemeAdapter.fromJson(json) }.getOrNull()
            ?: CustomAppThemeConfig(id = id, name = d["name"] as? String ?: "Custom Theme")
        return AppThemeWorkshopItem(
            id = id,
            ownerId = d["ownerId"] as? String ?: "",
            authorName = d["authorName"] as? String ?: "Creator",
            authorAvatarBase64 = d["authorAvatarBase64"] as? String,
            name = d["name"] as? String ?: config.name,
            description = d["description"] as? String ?: config.description,
            basePlatformTheme = d["basePlatformTheme"] as? String ?: config.basePlatformTheme,
            config = config.copy(id = id),
            likesCount = (d["likesCount"] as? Number)?.toInt() ?: 0,
            downloadsCount = (d["downloadsCount"] as? Number)?.toInt() ?: 0,
            createdAtMs = extractTimestampMs(d["createdAt"]),
            updatedAtMs = extractTimestampMs(d["updatedAt"])
        )
    }

    private fun extractTimestampMs(value: Any?): Long = when (value) {
        is Timestamp -> value.toDate().time
        is Number -> value.toLong()
        else -> System.currentTimeMillis()
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_-]"), "_").take(128).ifEmpty { "doc" }

    companion object {
        private const val COL_APP_THEMES = "app_themes"
        private const val MAX_AVATAR_B64 = 70_000
    }
}
