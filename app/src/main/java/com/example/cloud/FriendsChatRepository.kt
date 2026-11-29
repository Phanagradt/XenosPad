package com.example.cloud

import android.content.Context
import com.example.R
import com.example.model.CommunityUserProfile
import com.example.model.DirectChatMessage
import com.example.model.DirectChatThread
import com.example.model.FriendRequestItem
import com.example.model.FriendRequestStatus
import com.example.model.FriendSummary
import com.example.model.FriendsChatHelpers
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Firestore repository managing:
 * 1. Bounded player profile discovery (so users can view profiles before adding or following)
 * 2. Mutual friend requests & friendships (/friend_requests & /friendships)
 * 3. Real-time friend-gated 1-on-1 direct chat (/direct_chats & /messages)
 */
class FriendsChatRepository(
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
        check(!uid.isNullOrBlank()) { "Please sign in with Google to use Friends & Chat." }
        return uid
    }

    // -------------------------------------------------------------------------
    // Player Discovery (View Profile Before Adding / Following)
    // -------------------------------------------------------------------------

    suspend fun searchPublicProfiles(query: String): Result<List<CommunityUserProfile>> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "public_profiles"
        return try {
            val snap = db.collection("public_profiles")
                .limit(50)
                .get()
                .await()
            val trimmed = query.trim()
            val profiles = snap.documents
                .mapNotNull { docToPublicProfile(it) }
                .filter { it.uid != myUid }
                .filter { p ->
                    trimmed.isEmpty() ||
                        p.username.contains(trimmed, ignoreCase = true) ||
                        p.bio.contains(trimmed, ignoreCase = true)
                }
                .sortedWith(
                    compareByDescending<CommunityUserProfile> {
                        trimmed.isNotEmpty() && it.username.startsWith(trimmed, ignoreCase = true)
                    }.thenByDescending { it.followersCount }
                        .thenBy { it.username.lowercase() }
                )
            Result.success(profiles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Real-time Observers
    // -------------------------------------------------------------------------

    fun observeFriendRequests(myUid: String): Flow<List<FriendRequestItem>> = callbackFlow {
        val path = "friend_requests"
        val reg = db.collection("friend_requests")
            .whereArrayContains("participantUids", myUid)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { docToFriendRequest(it) }
                    ?.sortedByDescending { it.updatedAtMs }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFriendships(myUid: String): Flow<List<FriendSummary>> = callbackFlow {
        val path = "friendships"
        val reg = db.collection("friendships")
            .whereArrayContains("memberUids", myUid)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { docToFriendSummary(it, myUid) }
                    ?.sortedBy { it.friendName.lowercase() }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeChatThreads(myUid: String): Flow<List<DirectChatThread>> = callbackFlow {
        val path = "direct_chats"
        val reg = db.collection("direct_chats")
            .whereArrayContains("memberUids", myUid)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { docToChatThread(it) }
                    ?.sortedByDescending { it.lastMessageAtMs }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeChatMessages(chatId: String, myUid: String): Flow<List<DirectChatMessage>> = callbackFlow {
        val path = "direct_chats/$chatId/messages"
        val reg = db.collection("direct_chats")
            .document(chatId)
            .collection("messages")
            .whereArrayContains("memberUids", myUid)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    FirestoreErrorHandler.handleFirestoreError(err, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { docToChatMessage(it) }
                    ?.sortedBy { it.createdAtMs }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    // -------------------------------------------------------------------------
    // Friend Request & Friendship Mutations
    // -------------------------------------------------------------------------

    suspend fun sendFriendRequest(
        myName: String,
        myAvatarBase64: String?,
        targetUid: String,
        targetName: String,
        targetAvatarBase64: String?
    ): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val safeTarget = sanitizeId(targetUid)
        if (safeTarget.isEmpty() || safeTarget == myUid) {
            return Result.failure(IllegalArgumentException("Cannot send a friend request to yourself."))
        }
        val reqId = FriendsChatHelpers.friendRequestId(myUid, safeTarget)
        val path = "friend_requests/$reqId"
        return try {
            // Check if already friends
            val pairId = FriendsChatHelpers.canonicalPairId(myUid, safeTarget)
            val existingFriend = db.collection("friendships").document(pairId).get().await()
            if (existingFriend.exists()) {
                return Result.success(Unit)
            }

            // If they already sent us a pending request, accept it automatically
            val reverseId = FriendsChatHelpers.friendRequestId(safeTarget, myUid)
            val reverseSnap = db.collection("friend_requests").document(reverseId).get().await()
            if (reverseSnap.exists() && reverseSnap.getString("status") == FriendRequestStatus.PENDING.name) {
                val reverseItem = docToFriendRequest(reverseSnap)
                if (reverseItem != null) {
                    return acceptFriendRequest(reverseItem, myName, myAvatarBase64)
                }
            }

            // Remove stale previous request from us if previously declined/accepted
            val existingReq = db.collection("friend_requests").document(reqId).get().await()
            if (existingReq.exists()) {
                if (existingReq.getString("status") == FriendRequestStatus.PENDING.name) {
                    return Result.success(Unit)
                }
                db.collection("friend_requests").document(reqId).delete().await()
            }

            val payload = hashMapOf<String, Any>(
                "fromUid" to myUid,
                "toUid" to safeTarget,
                "participantUids" to listOf(myUid, safeTarget),
                "fromName" to myName.trim().ifEmpty { "Player" }.take(50),
                "toName" to targetName.trim().ifEmpty { "Player" }.take(50),
                "status" to FriendRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!myAvatarBase64.isNullOrBlank()) {
                payload["fromAvatarBase64"] = myAvatarBase64.take(350_000)
            }
            if (!targetAvatarBase64.isNullOrBlank()) {
                payload["toAvatarBase64"] = targetAvatarBase64.take(350_000)
            }

            db.collection("friend_requests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(
        request: FriendRequestItem,
        myName: String,
        myAvatarBase64: String?
    ): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val otherUid = request.fromUid
        val pairId = FriendsChatHelpers.canonicalPairId(myUid, otherUid)
        val path = "friendships/$pairId"
        return try {
            // 1. Mark request ACCEPTED first
            db.collection("friend_requests").document(request.id)
                .update(
                    mapOf(
                        "status" to FriendRequestStatus.ACCEPTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            // 2. Create canonical mutual friendship doc (uidA < uidB)
            val myCleanName = myName.trim().ifEmpty { request.toName.ifBlank { "Player" } }.take(50)
            val otherCleanName = request.fromName.trim().ifEmpty { "Player" }.take(50)
            val (uidA, uidB) = FriendsChatHelpers.sortedPair(myUid, otherUid)
            val isMyUidA = uidA == myUid

            val payload = hashMapOf<String, Any>(
                "uidA" to uidA,
                "uidB" to uidB,
                "memberUids" to listOf(uidA, uidB),
                "nameA" to if (isMyUidA) myCleanName else otherCleanName,
                "nameB" to if (isMyUidA) otherCleanName else myCleanName,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val avatarA = if (isMyUidA) myAvatarBase64 else request.fromAvatarBase64
            val avatarB = if (isMyUidA) request.fromAvatarBase64 else myAvatarBase64
            if (!avatarA.isNullOrBlank()) payload["avatarA"] = avatarA.take(350_000)
            if (!avatarB.isNullOrBlank()) payload["avatarB"] = avatarB.take(350_000)

            db.collection("friendships").document(pairId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun declineFriendRequest(requestId: String): Result<Unit> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "friend_requests/$requestId"
        return try {
            db.collection("friend_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelFriendRequest(requestId: String): Result<Unit> =
        declineFriendRequest(requestId)

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val pairId = FriendsChatHelpers.canonicalPairId(myUid, friendUid)
        val path = "friendships/$pairId"
        return try {
            db.collection("friendships").document(pairId).delete().await()
            // Best-effort cleanup of any old request docs in either direction
            runCatching {
                db.collection("friend_requests").document(FriendsChatHelpers.friendRequestId(myUid, friendUid)).delete().await()
            }
            runCatching {
                db.collection("friend_requests").document(FriendsChatHelpers.friendRequestId(friendUid, myUid)).delete().await()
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
    // Direct Chat Messaging
    // -------------------------------------------------------------------------

    suspend fun sendDirectMessage(
        friendUid: String,
        myName: String,
        myAvatarBase64: String?,
        rawText: String
    ): Result<Unit> {
        val myUid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val cleanText = rawText.trim().take(1000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))

        val (uidA, uidB) = FriendsChatHelpers.sortedPair(myUid, friendUid)
        val chatId = FriendsChatHelpers.canonicalPairId(myUid, friendUid)
        val members = listOf(uidA, uidB)
        val msgId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val msgPath = "direct_chats/$chatId/messages/$msgId"

        return try {
            val chatRef = db.collection("direct_chats").document(chatId)
            val chatSnap = chatRef.get().await()
            val preview = cleanText.take(500)

            if (chatSnap.exists()) {
                chatRef.update(
                    mapOf(
                        "lastMessageText" to preview,
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                chatRef.set(
                    mapOf(
                        "memberUids" to members,
                        "lastMessageText" to preview,
                        "lastSenderUid" to myUid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val msgPayload = hashMapOf<String, Any>(
                "senderUid" to myUid,
                "senderName" to myName.trim().ifEmpty { "Player" }.take(50),
                "memberUids" to members,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!myAvatarBase64.isNullOrBlank()) {
                msgPayload["senderAvatarBase64"] = myAvatarBase64.take(350_000)
            }
            chatRef.collection("messages").document(msgId).set(msgPayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, msgPath)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Document Mappers
    // -------------------------------------------------------------------------

    private fun docToPublicProfile(doc: DocumentSnapshot): CommunityUserProfile? {
        val uid = doc.getString("userId") ?: doc.id
        if (uid.isBlank()) return null
        return CommunityUserProfile(
            uid = uid,
            username = doc.getString("username").orEmpty().ifBlank { "Player" },
            bio = doc.getString("bio").orEmpty(),
            avatarBase64 = doc.getString("avatarBase64"),
            avatarUrl = doc.getString("avatarUrl"),
            adminRole = doc.getBoolean("adminRole") ?: false,
            verifiedRole = doc.getBoolean("verifiedRole") ?: false,
            equippedFrameId = doc.getString("equippedFrameId"),
            equippedNameTagId = doc.getString("equippedNameTagId"),
            equippedBannerId = doc.getString("equippedBannerId"),
            equippedVerificationIconId = doc.getString("equippedVerificationIconId"),
            followersCount = (doc.getLong("followersCount") ?: 0L).toInt(),
            followingCount = (doc.getLong("followingCount") ?: 0L).toInt(),
            updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L
        )
    }

    private fun docToFriendRequest(doc: DocumentSnapshot): FriendRequestItem? {
        val fromUid = doc.getString("fromUid") ?: return null
        val toUid = doc.getString("toUid") ?: return null
        return FriendRequestItem(
            id = doc.id,
            fromUid = fromUid,
            toUid = toUid,
            fromName = doc.getString("fromName").orEmpty().ifBlank { "Player" },
            fromAvatarBase64 = doc.getString("fromAvatarBase64"),
            toName = doc.getString("toName").orEmpty().ifBlank { "Player" },
            toAvatarBase64 = doc.getString("toAvatarBase64"),
            status = FriendRequestStatus.fromRaw(doc.getString("status")),
            createdAtMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L,
            updatedAtMs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L
        )
    }

    private fun docToFriendSummary(doc: DocumentSnapshot, myUid: String): FriendSummary? {
        val uidA = doc.getString("uidA") ?: return null
        val uidB = doc.getString("uidB") ?: return null
        val isMyA = uidA == myUid
        return FriendSummary(
            friendshipId = doc.id,
            friendUid = if (isMyA) uidB else uidA,
            friendName = if (isMyA) {
                doc.getString("nameB").orEmpty().ifBlank { "Friend" }
            } else {
                doc.getString("nameA").orEmpty().ifBlank { "Friend" }
            },
            friendAvatarBase64 = if (isMyA) doc.getString("avatarB") else doc.getString("avatarA"),
            sinceMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun docToChatThread(doc: DocumentSnapshot): DirectChatThread? {
        val members = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
        if (members.size != 2) return null
        return DirectChatThread(
            chatId = doc.id,
            memberUids = members,
            lastMessageText = doc.getString("lastMessageText").orEmpty(),
            lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
            lastMessageAtMs = doc.getTimestamp("lastMessageAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: 0L
        )
    }

    private fun docToChatMessage(doc: DocumentSnapshot): DirectChatMessage? {
        val senderUid = doc.getString("senderUid") ?: return null
        val text = doc.getString("text") ?: return null
        return DirectChatMessage(
            id = doc.id,
            senderUid = senderUid,
            senderName = doc.getString("senderName").orEmpty().ifBlank { "Player" },
            senderAvatarBase64 = doc.getString("senderAvatarBase64"),
            text = text,
            createdAtMs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(128)
}
