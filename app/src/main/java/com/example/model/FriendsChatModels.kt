package com.example.model

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): FriendRequestStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class FriendshipRelation {
    SELF,
    NONE,
    OUTGOING_PENDING,
    INCOMING_PENDING,
    FRIENDS
}

data class FriendRequestItem(
    val id: String,
    val fromUid: String,
    val toUid: String,
    val fromName: String,
    val fromAvatarBase64: String? = null,
    val toName: String,
    val toAvatarBase64: String? = null,
    val status: FriendRequestStatus = FriendRequestStatus.PENDING,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

data class FriendSummary(
    val friendshipId: String,
    val friendUid: String,
    val friendName: String,
    val friendAvatarBase64: String? = null,
    val sinceMs: Long = 0L
)

data class DirectChatThread(
    val chatId: String,
    val memberUids: List<String>,
    val lastMessageText: String,
    val lastSenderUid: String,
    val lastMessageAtMs: Long
) {
    fun otherUid(myUid: String): String =
        memberUids.firstOrNull { it != myUid }.orEmpty()
}

data class DirectChatMessage(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val senderAvatarBase64: String? = null,
    val text: String,
    val createdAtMs: Long
)

object FriendsChatHelpers {
    fun sortedPair(uid1: String, uid2: String): Pair<String, String> =
        if (uid1 <= uid2) uid1 to uid2 else uid2 to uid1

    fun canonicalPairId(uid1: String, uid2: String): String {
        val (a, b) = sortedPair(uid1, uid2)
        return "${a}__${b}"
    }

    fun friendRequestId(fromUid: String, toUid: String): String =
        "${fromUid}__${toUid}"

    fun resolveRelation(
        targetUid: String,
        myUid: String?,
        friends: List<FriendSummary>,
        incomingRequests: List<FriendRequestItem>,
        outgoingRequests: List<FriendRequestItem>
    ): FriendshipRelation {
        if (myUid.isNullOrBlank() || targetUid.isBlank()) return FriendshipRelation.NONE
        if (targetUid == myUid) return FriendshipRelation.SELF
        if (friends.any { it.friendUid == targetUid }) return FriendshipRelation.FRIENDS
        if (incomingRequests.any { it.fromUid == targetUid && it.status == FriendRequestStatus.PENDING }) {
            return FriendshipRelation.INCOMING_PENDING
        }
        if (outgoingRequests.any { it.toUid == targetUid && it.status == FriendRequestStatus.PENDING }) {
            return FriendshipRelation.OUTGOING_PENDING
        }
        return FriendshipRelation.NONE
    }
}
