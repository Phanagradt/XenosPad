package com.example.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * A single day entry in the Admin-configurable Daily Login Calendar.
 */
data class LoginCalendarDayReward(
    val dayNumber: Int,
    val title: String,
    val rewardNote: String = "",
    val cosmeticItemId: String = "",
    val bonusPoints: Int = 100
) {
    fun normalized(indexOneBased: Int = dayNumber): LoginCalendarDayReward {
        val safeDay = indexOneBased.coerceIn(1, RewardCampaignConfig.MAX_CALENDAR_DAYS)
        val safeTitle = title.trim().ifBlank { "Day $safeDay Reward" }.take(60)
        val safeNote = rewardNote.trim().take(160)
        val safeCosmetic = cosmeticItemId.trim().take(128)
        val safePoints = bonusPoints.coerceIn(0, RewardCampaignConfig.MAX_BONUS_POINTS)
        return copy(
            dayNumber = safeDay,
            title = safeTitle,
            rewardNote = safeNote,
            cosmeticItemId = safeCosmetic,
            bonusPoints = safePoints
        )
    }
}

/**
 * Global reward campaign configured by the Primary Administrator in Firestore
 * (`/reward_campaigns/default`). Controls both the Daily Login Calendar and
 * the Tutorial Completion Reward.
 */
data class RewardCampaignConfig(
    val id: String = DEFAULT_CAMPAIGN_ID,
    val calendarEnabled: Boolean = false,
    val calendarTitle: String = "Daily Login Rewards",
    val calendarDescription: String = "Log in each day to claim bonus points and exclusive profile cosmetics!",
    val campaignVersion: Int = 1,
    val calendarDays: List<LoginCalendarDayReward> = defaultSevenDayTemplate(),
    val tutorialRewardEnabled: Boolean = false,
    val tutorialRewardVersion: Int = 1,
    val tutorialRewardTitle: String = "Tutorial Graduate Pack",
    val tutorialRewardDescription: String = "Complete the interactive XenosPad tutorial to unlock your welcome bonus!",
    val tutorialCosmeticItemId: String = "",
    val tutorialBonusPoints: Int = 500,
    val updatedByUid: String = "",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    /**
     * Denormalized list of cosmetic IDs eligible for player self-unlock via Firestore security rules.
     * Only includes non-blank cosmetic IDs from enabled campaign features (max 32 unique IDs).
     */
    fun computeAllowedCosmeticIds(): List<String> {
        val ids = linkedSetOf<String>()
        if (calendarEnabled) {
            calendarDays.forEach { day ->
                val cid = day.cosmeticItemId.trim()
                if (cid.isNotEmpty()) ids += cid
            }
        }
        if (tutorialRewardEnabled) {
            val tid = tutorialCosmeticItemId.trim()
            if (tid.isNotEmpty()) ids += tid
        }
        return ids.take(MAX_ALLOWED_COSMETICS)
    }

    /**
     * Returns the player's claimed day numbers that apply to the CURRENT [campaignVersion].
     * If the Admin bumped [campaignVersion] for a new season, previous claims reset cleanly.
     */
    fun effectiveClaimedDays(state: UserRewardClaimState): Set<Int> {
        return if (state.campaignVersion == campaignVersion) {
            state.claimedDays.filter { it in 1..calendarDays.size }.toSet()
        } else {
            emptySet()
        }
    }

    fun hasClaimedToday(state: UserRewardClaimState, todayDateKey: String): Boolean {
        if (state.campaignVersion != campaignVersion) return false
        return state.lastClaimDateKey.isNotBlank() && state.lastClaimDateKey == todayDateKey
    }

    fun nextClaimableDay(state: UserRewardClaimState): LoginCalendarDayReward? {
        if (!calendarEnabled || calendarDays.isEmpty()) return null
        val claimed = effectiveClaimedDays(state)
        return calendarDays
            .sortedBy { it.dayNumber }
            .firstOrNull { it.dayNumber !in claimed }
    }

    fun canClaimToday(state: UserRewardClaimState, todayDateKey: String): Boolean {
        if (!calendarEnabled) return false
        if (hasClaimedToday(state, todayDateKey)) return false
        return nextClaimableDay(state) != null
    }

    fun canClaimTutorialReward(state: UserRewardClaimState): Boolean {
        if (!tutorialRewardEnabled) return false
        return !(state.tutorialRewardClaimed && state.tutorialRewardClaimedVersion >= tutorialRewardVersion)
    }

    fun isTutorialRewardAlreadyClaimed(state: UserRewardClaimState): Boolean {
        return state.tutorialRewardClaimed && state.tutorialRewardClaimedVersion >= tutorialRewardVersion
    }

    fun normalized(): RewardCampaignConfig {
        val cleanDays = calendarDays
            .take(MAX_CALENDAR_DAYS)
            .mapIndexed { idx, day -> day.normalized(idx + 1) }
        return copy(
            id = DEFAULT_CAMPAIGN_ID,
            calendarTitle = calendarTitle.trim().ifBlank { "Daily Login Rewards" }.take(80),
            calendarDescription = calendarDescription.trim().take(260),
            campaignVersion = campaignVersion.coerceAtLeast(1),
            calendarDays = cleanDays,
            tutorialRewardVersion = tutorialRewardVersion.coerceAtLeast(1),
            tutorialRewardTitle = tutorialRewardTitle.trim().ifBlank { "Tutorial Reward" }.take(80),
            tutorialRewardDescription = tutorialRewardDescription.trim().take(260),
            tutorialCosmeticItemId = tutorialCosmeticItemId.trim().take(128),
            tutorialBonusPoints = tutorialBonusPoints.coerceIn(0, MAX_BONUS_POINTS)
        )
    }

    companion object {
        const val DEFAULT_CAMPAIGN_ID = "default"
        const val MAX_CALENDAR_DAYS = 31
        const val MAX_BONUS_POINTS = 100_000
        const val MAX_ALLOWED_COSMETICS = 32

        private val DATE_KEY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun todayDateKey(date: LocalDate = LocalDate.now()): String {
            return date.format(DATE_KEY_FORMATTER)
        }

        fun defaultSevenDayTemplate(): List<LoginCalendarDayReward> = listOf(
            LoginCalendarDayReward(1, "Day 1 Welcome", "Kick off your streak!", "", 100),
            LoginCalendarDayReward(2, "Day 2 Boost", "Keep the momentum going.", "", 150),
            LoginCalendarDayReward(3, "Day 3 Stash", "Mid-week bonus drop.", "", 200),
            LoginCalendarDayReward(4, "Day 4 Supply", "Extra points for loyal players.", "", 250),
            LoginCalendarDayReward(5, "Day 5 Surge", "Almost at the grand prize!", "", 350),
            LoginCalendarDayReward(6, "Day 6 Elite", "One more day until Day 7!", "", 500),
            LoginCalendarDayReward(7, "Day 7 Grand Prize", "Weekly completion jackpot!", "", 1000)
        )

        fun buildDaysTemplate(dayCount: Int, existing: List<LoginCalendarDayReward> = emptyList()): List<LoginCalendarDayReward> {
            val count = dayCount.coerceIn(1, MAX_CALENDAR_DAYS)
            return (1..count).map { day ->
                existing.getOrNull(day - 1)?.normalized(day)
                    ?: LoginCalendarDayReward(
                        dayNumber = day,
                        title = if (day == count) "Day $day Grand Prize" else "Day $day Check-In",
                        rewardNote = if (day == count) "Final milestone reward!" else "Daily check-in bonus",
                        cosmeticItemId = "",
                        bonusPoints = if (day == count) 1000 else (100 + (day - 1) * 50).coerceAtMost(500)
                    )
            }
        }
    }
}

/**
 * Per-player claim progress synced to Firestore (`/users/{uid}/reward_claims/state`).
 */
data class UserRewardClaimState(
    val userId: String = "",
    val campaignVersion: Int = 1,
    val claimedDays: List<Int> = emptyList(),
    val lastClaimDateKey: String = "",
    val tutorialRewardClaimed: Boolean = false,
    val tutorialRewardClaimedVersion: Int = 0,
    val totalRewardPoints: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
) {
    companion object {
        const val STATE_DOC_ID = "state"
        const val MAX_TOTAL_POINTS = 10_000_000
    }
}

data class ClaimCalendarDayResult(
    val claimedDay: LoginCalendarDayReward,
    val updatedState: UserRewardClaimState,
    val unlockedCosmeticId: String?
)

data class ClaimTutorialRewardResult(
    val title: String,
    val bonusPoints: Int,
    val unlockedCosmeticId: String?,
    val updatedState: UserRewardClaimState
)
