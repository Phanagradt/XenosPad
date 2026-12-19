package com.example.cloud

import android.content.Context
import com.example.R
import com.example.model.AdminConfig
import com.example.model.ClaimCalendarDayResult
import com.example.model.ClaimTutorialRewardResult
import com.example.model.LoginCalendarDayReward
import com.example.model.RewardCampaignConfig
import com.example.model.UserRewardClaimState
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Cloud-backed repository for Admin-managed Daily Login Calendar & Tutorial Completion Rewards
 * (`/reward_campaigns/default`) and per-player claim progress (`/users/{uid}/reward_claims/state`).
 *
 * Also unlocks any configured cosmetic item (including EXCLUSIVE Admin cosmetics listed in
 * `allowedRewardCosmeticIds`) into `/public_profiles/{uid}/owned_items/{itemId}`.
 */
class RewardCampaignRepository(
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
        check(!uid.isNullOrBlank()) { "Please sign in with Google to access rewards." }
        return uid
    }

    private fun requirePrimaryAdminUid(): String {
        val user = auth.currentUser
        val uid = user?.uid
        check(!uid.isNullOrBlank() && AdminConfig.isPrimaryAdminEmail(user.email)) {
            "Only the primary administrator can modify reward campaigns."
        }
        return uid
    }

    suspend fun fetchCampaignConfig(): Result<RewardCampaignConfig> {
        runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_REWARD_CAMPAIGNS/${RewardCampaignConfig.DEFAULT_CAMPAIGN_ID}"
        return try {
            val snap = db.collection(COLLECTION_REWARD_CAMPAIGNS)
                .document(RewardCampaignConfig.DEFAULT_CAMPAIGN_ID)
                .get()
                .await()
            if (!snap.exists()) {
                return Result.success(RewardCampaignConfig())
            }
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(RewardCampaignConfig())
            Result.success(fromCampaignMap(snap.id, data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveCampaignConfig(config: RewardCampaignConfig): Result<RewardCampaignConfig> {
        val adminUid = runCatching { requirePrimaryAdminUid() }.getOrElse { return Result.failure(it) }
        val normalized = config.normalized()
        val docRef = db.collection(COLLECTION_REWARD_CAMPAIGNS)
            .document(RewardCampaignConfig.DEFAULT_CAMPAIGN_ID)
        val path = "$COLLECTION_REWARD_CAMPAIGNS/${RewardCampaignConfig.DEFAULT_CAMPAIGN_ID}"

        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = buildCampaignUpdateMap(normalized, adminUid)
                docRef.update(updatePayload).await()
            } else {
                val createPayload = buildCampaignCreateMap(normalized, adminUid)
                docRef.set(createPayload).await()
            }
            val nowMs = System.currentTimeMillis()
            Result.success(
                normalized.copy(
                    updatedByUid = adminUid,
                    createdAtMs = normalized.createdAtMs.takeIf { it > 0L } ?: nowMs,
                    updatedAtMs = nowMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchUserClaimState(): Result<UserRewardClaimState> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_REWARD_CLAIMS/${UserRewardClaimState.STATE_DOC_ID}"
        return try {
            val snap = db.collection(COLLECTION_USERS)
                .document(uid)
                .collection(SUBCOLLECTION_REWARD_CLAIMS)
                .document(UserRewardClaimState.STATE_DOC_ID)
                .get()
                .await()
            if (!snap.exists()) {
                return Result.success(UserRewardClaimState(userId = uid))
            }
            val data = snap.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(UserRewardClaimState(userId = uid))
            Result.success(fromClaimStateMap(uid, data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun claimNextCalendarDay(
        config: RewardCampaignConfig,
        currentState: UserRewardClaimState,
        todayDateKey: String = RewardCampaignConfig.todayDateKey()
    ): Result<ClaimCalendarDayResult> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        if (!config.calendarEnabled) {
            return Result.failure(IllegalStateException("Daily Login Calendar is currently disabled."))
        }
        if (config.hasClaimedToday(currentState, todayDateKey)) {
            return Result.failure(IllegalStateException("You already claimed today's login reward. Come back tomorrow!"))
        }
        val nextDay = config.nextClaimableDay(currentState)
            ?: return Result.failure(IllegalStateException("All calendar rewards for this season have been claimed!"))

        val updatedDays = (config.effectiveClaimedDays(currentState) + nextDay.dayNumber).sorted()
        val newTotalPoints = (currentState.totalRewardPoints + nextDay.bonusPoints)
            .coerceIn(0, UserRewardClaimState.MAX_TOTAL_POINTS)
        val nowMs = System.currentTimeMillis()
        val updatedState = currentState.copy(
            userId = uid,
            campaignVersion = config.campaignVersion,
            claimedDays = updatedDays,
            lastClaimDateKey = todayDateKey,
            totalRewardPoints = newTotalPoints,
            createdAtMs = currentState.createdAtMs.takeIf { it > 0L } ?: nowMs,
            updatedAtMs = nowMs
        )

        val claimRef = db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_REWARD_CLAIMS)
            .document(UserRewardClaimState.STATE_DOC_ID)
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_REWARD_CLAIMS/${UserRewardClaimState.STATE_DOC_ID}"

        return try {
            val existing = claimRef.get().await()
            if (existing.exists()) {
                claimRef.update(buildClaimStateUpdateMap(updatedState)).await()
            } else {
                claimRef.set(buildClaimStateCreateMap(updatedState)).await()
            }

            var unlockedCosmeticId: String? = null
            val targetCosmeticId = nextDay.cosmeticItemId.trim()
            if (targetCosmeticId.isNotEmpty()) {
                val unlocked = unlockRewardCosmeticIfNeeded(uid, targetCosmeticId)
                if (unlocked) unlockedCosmeticId = targetCosmeticId
            }

            Result.success(
                ClaimCalendarDayResult(
                    claimedDay = nextDay,
                    updatedState = updatedState,
                    unlockedCosmeticId = unlockedCosmeticId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimTutorialReward(
        config: RewardCampaignConfig,
        currentState: UserRewardClaimState
    ): Result<ClaimTutorialRewardResult> {
        val uid = runCatching { requireUid() }.getOrElse { return Result.failure(it) }
        if (!config.tutorialRewardEnabled) {
            return Result.failure(IllegalStateException("Tutorial completion reward is not currently active."))
        }
        if (!config.canClaimTutorialReward(currentState)) {
            return Result.failure(IllegalStateException("Tutorial completion reward has already been claimed."))
        }

        val nowMs = System.currentTimeMillis()
        val newTotalPoints = (currentState.totalRewardPoints + config.tutorialBonusPoints)
            .coerceIn(0, UserRewardClaimState.MAX_TOTAL_POINTS)
        val updatedState = currentState.copy(
            userId = uid,
            campaignVersion = currentState.campaignVersion.coerceAtLeast(1),
            tutorialRewardClaimed = true,
            tutorialRewardClaimedVersion = config.tutorialRewardVersion,
            totalRewardPoints = newTotalPoints,
            createdAtMs = currentState.createdAtMs.takeIf { it > 0L } ?: nowMs,
            updatedAtMs = nowMs
        )

        val claimRef = db.collection(COLLECTION_USERS)
            .document(uid)
            .collection(SUBCOLLECTION_REWARD_CLAIMS)
            .document(UserRewardClaimState.STATE_DOC_ID)
        val path = "$COLLECTION_USERS/$uid/$SUBCOLLECTION_REWARD_CLAIMS/${UserRewardClaimState.STATE_DOC_ID}"

        return try {
            val existing = claimRef.get().await()
            if (existing.exists()) {
                claimRef.update(buildClaimStateUpdateMap(updatedState)).await()
            } else {
                claimRef.set(buildClaimStateCreateMap(updatedState)).await()
            }

            var unlockedCosmeticId: String? = null
            val targetCosmeticId = config.tutorialCosmeticItemId.trim()
            if (targetCosmeticId.isNotEmpty()) {
                val unlocked = unlockRewardCosmeticIfNeeded(uid, targetCosmeticId)
                if (unlocked) unlockedCosmeticId = targetCosmeticId
            }

            Result.success(
                ClaimTutorialRewardResult(
                    title = config.tutorialRewardTitle,
                    bonusPoints = config.tutorialBonusPoints,
                    unlockedCosmeticId = unlockedCosmeticId,
                    updatedState = updatedState
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Unlocks a reward cosmetic into `/public_profiles/{uid}/owned_items/{itemId}` if not already owned.
     * Returns true if newly unlocked or already owned.
     */
    private suspend fun unlockRewardCosmeticIfNeeded(uid: String, itemId: String): Boolean {
        val ownedRef = db.collection(COLLECTION_PUBLIC_PROFILES)
            .document(uid)
            .collection(SUBCOLLECTION_OWNED_ITEMS)
            .document(itemId)
        val path = "$COLLECTION_PUBLIC_PROFILES/$uid/$SUBCOLLECTION_OWNED_ITEMS/$itemId"
        return try {
            val snap = ownedRef.get().await()
            if (snap.exists()) return true
            val payload = hashMapOf<String, Any>(
                "itemId" to itemId,
                "grantedByAdmin" to false,
                "grantedAt" to FieldValue.serverTimestamp()
            )
            ownedRef.set(payload).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.CREATE, path)
            false
        }
    }

    companion object {
        const val COLLECTION_REWARD_CAMPAIGNS = "reward_campaigns"
        const val COLLECTION_USERS = "users"
        const val SUBCOLLECTION_REWARD_CLAIMS = "reward_claims"
        const val COLLECTION_PUBLIC_PROFILES = "public_profiles"
        const val SUBCOLLECTION_OWNED_ITEMS = "owned_items"

        fun buildCampaignCreateMap(
            config: RewardCampaignConfig,
            adminUid: String,
            nowToken: Any = FieldValue.serverTimestamp()
        ): Map<String, Any> {
            val clean = config.normalized()
            return linkedMapOf(
                "calendarEnabled" to clean.calendarEnabled,
                "calendarTitle" to clean.calendarTitle,
                "calendarDescription" to clean.calendarDescription,
                "campaignVersion" to clean.campaignVersion,
                "calendarDays" to clean.calendarDays.map { dayToMap(it) },
                "tutorialRewardEnabled" to clean.tutorialRewardEnabled,
                "tutorialRewardVersion" to clean.tutorialRewardVersion,
                "tutorialRewardTitle" to clean.tutorialRewardTitle,
                "tutorialRewardDescription" to clean.tutorialRewardDescription,
                "tutorialCosmeticItemId" to clean.tutorialCosmeticItemId,
                "tutorialBonusPoints" to clean.tutorialBonusPoints,
                "allowedRewardCosmeticIds" to clean.computeAllowedCosmeticIds(),
                "updatedByUid" to adminUid,
                "createdAt" to nowToken,
                "updatedAt" to nowToken
            )
        }

        fun buildCampaignUpdateMap(
            config: RewardCampaignConfig,
            adminUid: String,
            nowToken: Any = FieldValue.serverTimestamp()
        ): Map<String, Any> {
            val clean = config.normalized()
            return linkedMapOf(
                "calendarEnabled" to clean.calendarEnabled,
                "calendarTitle" to clean.calendarTitle,
                "calendarDescription" to clean.calendarDescription,
                "campaignVersion" to clean.campaignVersion,
                "calendarDays" to clean.calendarDays.map { dayToMap(it) },
                "tutorialRewardEnabled" to clean.tutorialRewardEnabled,
                "tutorialRewardVersion" to clean.tutorialRewardVersion,
                "tutorialRewardTitle" to clean.tutorialRewardTitle,
                "tutorialRewardDescription" to clean.tutorialRewardDescription,
                "tutorialCosmeticItemId" to clean.tutorialCosmeticItemId,
                "tutorialBonusPoints" to clean.tutorialBonusPoints,
                "allowedRewardCosmeticIds" to clean.computeAllowedCosmeticIds(),
                "updatedByUid" to adminUid,
                "updatedAt" to nowToken
            )
        }

        fun buildClaimStateCreateMap(
            state: UserRewardClaimState,
            nowToken: Any = FieldValue.serverTimestamp()
        ): Map<String, Any> = linkedMapOf(
            "userId" to state.userId,
            "campaignVersion" to state.campaignVersion.coerceAtLeast(1),
            "claimedDays" to state.claimedDays.distinct().sorted().take(RewardCampaignConfig.MAX_CALENDAR_DAYS),
            "lastClaimDateKey" to state.lastClaimDateKey.trim(),
            "tutorialRewardClaimed" to state.tutorialRewardClaimed,
            "tutorialRewardClaimedVersion" to state.tutorialRewardClaimedVersion.coerceAtLeast(0),
            "totalRewardPoints" to state.totalRewardPoints.coerceIn(0, UserRewardClaimState.MAX_TOTAL_POINTS),
            "createdAt" to nowToken,
            "updatedAt" to nowToken
        )

        fun buildClaimStateUpdateMap(
            state: UserRewardClaimState,
            nowToken: Any = FieldValue.serverTimestamp()
        ): Map<String, Any> = linkedMapOf(
            "campaignVersion" to state.campaignVersion.coerceAtLeast(1),
            "claimedDays" to state.claimedDays.distinct().sorted().take(RewardCampaignConfig.MAX_CALENDAR_DAYS),
            "lastClaimDateKey" to state.lastClaimDateKey.trim(),
            "tutorialRewardClaimed" to state.tutorialRewardClaimed,
            "tutorialRewardClaimedVersion" to state.tutorialRewardClaimedVersion.coerceAtLeast(0),
            "totalRewardPoints" to state.totalRewardPoints.coerceIn(0, UserRewardClaimState.MAX_TOTAL_POINTS),
            "updatedAt" to nowToken
        )

        private fun dayToMap(day: LoginCalendarDayReward): Map<String, Any> = linkedMapOf(
            "dayNumber" to day.dayNumber,
            "title" to day.title,
            "rewardNote" to day.rewardNote,
            "cosmeticItemId" to day.cosmeticItemId,
            "bonusPoints" to day.bonusPoints
        )

        fun fromCampaignMap(docId: String, data: Map<String, Any?>): RewardCampaignConfig {
            val rawDays = (data["calendarDays"] as? List<*>) ?: emptyList<Any?>()
            val parsedDays = rawDays.mapIndexedNotNull { idx, entry ->
                val map = entry as? Map<*, *> ?: return@mapIndexedNotNull null
                val dayNum = (map["dayNumber"] as? Number)?.toInt() ?: (idx + 1)
                val title = (map["title"] as? String).orEmpty()
                val note = (map["rewardNote"] as? String).orEmpty()
                val cosmeticId = (map["cosmeticItemId"] as? String).orEmpty()
                val pts = (map["bonusPoints"] as? Number)?.toInt() ?: 0
                LoginCalendarDayReward(
                    dayNumber = dayNum,
                    title = title,
                    rewardNote = note,
                    cosmeticItemId = cosmeticId,
                    bonusPoints = pts
                ).normalized(idx + 1)
            }
            return RewardCampaignConfig(
                id = docId,
                calendarEnabled = (data["calendarEnabled"] as? Boolean) ?: false,
                calendarTitle = (data["calendarTitle"] as? String)?.ifBlank { "Daily Login Rewards" } ?: "Daily Login Rewards",
                calendarDescription = (data["calendarDescription"] as? String).orEmpty(),
                campaignVersion = ((data["campaignVersion"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
                calendarDays = parsedDays,
                tutorialRewardEnabled = (data["tutorialRewardEnabled"] as? Boolean) ?: false,
                tutorialRewardVersion = ((data["tutorialRewardVersion"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
                tutorialRewardTitle = (data["tutorialRewardTitle"] as? String)?.ifBlank { "Tutorial Reward" } ?: "Tutorial Reward",
                tutorialRewardDescription = (data["tutorialRewardDescription"] as? String).orEmpty(),
                tutorialCosmeticItemId = (data["tutorialCosmeticItemId"] as? String).orEmpty(),
                tutorialBonusPoints = ((data["tutorialBonusPoints"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                updatedByUid = (data["updatedByUid"] as? String).orEmpty(),
                createdAtMs = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: 0L,
                updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
            )
        }

        fun fromClaimStateMap(uid: String, data: Map<String, Any?>): UserRewardClaimState {
            val rawDays = (data["claimedDays"] as? List<*>) ?: emptyList<Any?>()
            val parsedDays = rawDays.mapNotNull { (it as? Number)?.toInt() }.distinct().sorted()
            return UserRewardClaimState(
                userId = (data["userId"] as? String)?.ifBlank { uid } ?: uid,
                campaignVersion = ((data["campaignVersion"] as? Number)?.toInt() ?: 1).coerceAtLeast(1),
                claimedDays = parsedDays,
                lastClaimDateKey = (data["lastClaimDateKey"] as? String).orEmpty(),
                tutorialRewardClaimed = (data["tutorialRewardClaimed"] as? Boolean) ?: false,
                tutorialRewardClaimedVersion = ((data["tutorialRewardClaimedVersion"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                totalRewardPoints = ((data["totalRewardPoints"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                createdAtMs = (data["createdAt"] as? Timestamp)?.toDate()?.time ?: 0L,
                updatedAtMs = (data["updatedAt"] as? Timestamp)?.toDate()?.time ?: 0L
            )
        }
    }
}
