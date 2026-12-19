package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CosmeticItem
import com.example.model.LoginCalendarDayReward
import com.example.model.RewardCampaignConfig
import com.example.model.UserRewardClaimState
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

/**
 * Compact Main-Menu banner showing the player's Daily Login Calendar streak, total reward points,
 * and an attention badge whenever today's reward or Tutorial Completion Reward is ready to claim.
 */
@Composable
fun DailyLoginRewardsBannerCard(
    campaign: RewardCampaignConfig,
    claimState: UserRewardClaimState,
    isSignedIn: Boolean,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { RewardCampaignConfig.todayDateKey() }
    val claimedDays = campaign.effectiveClaimedDays(claimState)
    val canClaimToday = campaign.canClaimToday(claimState, todayKey)
    val nextDay = campaign.nextClaimableDay(claimState)
    val canClaimTutorial = campaign.canClaimTutorialReward(claimState)
    val hasPendingReward = canClaimToday || canClaimTutorial

    if (!campaign.calendarEnabled && !canClaimTutorial) return

    val accent = if (hasPendingReward) TurboAmber else TacticalCyan

    Surface(
        onClick = onOpenCalendar,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.8f),
                        TacticalCyan.copy(alpha = 0.4f),
                        GeForceLime.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("cockpit_daily_rewards_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (campaign.calendarEnabled) Icons.Default.CalendarMonth else Icons.Default.EmojiEvents,
                    contentDescription = "Daily Login Calendar",
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
                if (hasPendingReward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 4.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(GeForceLime)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (campaign.calendarEnabled) campaign.calendarTitle else campaign.tutorialRewardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (claimState.totalRewardPoints > 0) {
                        Surface(
                            shape = CircleShape,
                            color = TurboAmber.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${claimState.totalRewardPoints} Pts",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TurboAmber,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        !isSignedIn -> "Sign in with Google to claim daily check-in & tutorial rewards!"
                        canClaimToday && nextDay != null ->
                            "Day ${nextDay.dayNumber} Ready: ${nextDay.title} (+${nextDay.bonusPoints} Pts)"
                        campaign.calendarEnabled ->
                            "${claimedDays.size}/${campaign.calendarDays.size} days claimed • Come back tomorrow!"
                        else ->
                            "Tutorial Completion Reward available (+${campaign.tutorialBonusPoints} Pts)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (hasPendingReward) GeForceLime else TacticalCyan.copy(alpha = 0.2f),
                modifier = Modifier.heightIn(min = 38.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (canClaimToday && nextDay != null) {
                            "Claim D${nextDay.dayNumber}"
                        } else if (hasPendingReward) {
                            "Claim"
                        } else {
                            "Calendar"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasPendingReward) Color(0xFF061014) else TacticalCyan
                    )
                }
            }
        }
    }
}

@Composable
fun ConsoleDailyRewardsPill(
    campaign: RewardCampaignConfig,
    claimState: UserRewardClaimState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayKey = remember { RewardCampaignConfig.todayDateKey() }
    val hasUnclaimedReward = campaign.canClaimToday(claimState, todayKey) ||
        campaign.canClaimTutorialReward(claimState)
    Box(modifier = modifier.fillMaxWidth().heightIn(min = 0.dp), contentAlignment = Alignment.BottomEnd) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (hasUnclaimedReward) TurboAmber else Color(0xCC121A26),
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(end = 16.dp, bottom = 76.dp)
                .heightIn(min = 48.dp)
                .testTag("console_daily_rewards_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = "Open Daily Login Calendar",
                    tint = if (hasUnclaimedReward) Color(0xFF061014) else TurboAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (hasUnclaimedReward) "Claim Rewards" else "Daily Calendar",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (hasUnclaimedReward) Color(0xFF061014) else Color.White
                )
            }
        }
    }
}

/**
 * Full interactive Daily Login Calendar & Tutorial Completion Rewards Modal.
 */
@Composable
fun DailyLoginCalendarDialog(
    campaign: RewardCampaignConfig,
    claimState: UserRewardClaimState,
    cosmeticItems: List<CosmeticItem>,
    isSignedIn: Boolean,
    isClaiming: Boolean,
    hasCompletedTutorial: Boolean,
    onClaimToday: () -> Unit,
    onClaimTutorialReward: () -> Unit,
    onStartTutorial: () -> Unit,
    onSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { RewardCampaignConfig.todayDateKey() }
    val claimedDays = campaign.effectiveClaimedDays(claimState)
    val canClaimToday = campaign.canClaimToday(claimState, todayKey)
    val nextDay = campaign.nextClaimableDay(claimState)
    val cosmeticById = remember(cosmeticItems) { cosmeticItems.associateBy { it.id } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .border(1.2.dp, AdminRoleGoldLight.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .testTag("daily_login_calendar_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TurboAmber.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = TurboAmber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = campaign.calendarTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Season v${campaign.campaignVersion} • ${claimedDays.size}/${campaign.calendarDays.size} Claimed • ${claimState.totalRewardPoints} Pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalCyan
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("daily_calendar_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close calendar")
                    }
                }

                if (campaign.calendarDescription.isNotBlank()) {
                    Text(
                        text = campaign.calendarDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isSignedIn) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = TacticalCyan.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, TacticalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = TacticalCyan)
                            Text(
                                text = "Sign in with Google to save your login streak and unlock cosmetics.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onSignIn,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("daily_calendar_signin_btn")
                            ) {
                                Text("Sign In")
                            }
                        }
                    }
                }

                // Scrollable Calendar Days + Tutorial Reward Card
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    if (campaign.calendarEnabled) {
                        items(campaign.calendarDays, key = { "cal_day_${it.dayNumber}" }) { day ->
                            val isClaimed = day.dayNumber in claimedDays
                            val isCurrentClaimable = isSignedIn && canClaimToday && nextDay?.dayNumber == day.dayNumber
                            val cosmetic = cosmeticById[day.cosmeticItemId]
                            PlayerCalendarDayRow(
                                day = day,
                                cosmetic = cosmetic,
                                isClaimed = isClaimed,
                                isClaimableNow = isCurrentClaimable,
                                isClaiming = isClaiming,
                                onClaim = onClaimToday
                            )
                        }
                    }

                    if (campaign.tutorialRewardEnabled) {
                        item(key = "tutorial_reward_section") {
                            val tutorialCosmetic = cosmeticById[campaign.tutorialCosmeticItemId]
                            val alreadyClaimed = campaign.isTutorialRewardAlreadyClaimed(claimState)
                            TutorialRewardDialogCard(
                                campaign = campaign,
                                cosmetic = tutorialCosmetic,
                                alreadyClaimed = alreadyClaimed,
                                hasCompletedTutorial = hasCompletedTutorial,
                                isSignedIn = isSignedIn,
                                isClaiming = isClaiming,
                                onClaim = onClaimTutorialReward,
                                onStartTutorial = {
                                    onDismiss()
                                    onStartTutorial()
                                }
                            )
                        }
                    }
                }

                // Bottom Primary Claim CTA
                if (campaign.calendarEnabled && isSignedIn) {
                    Button(
                        onClick = onClaimToday,
                        enabled = canClaimToday && !isClaiming,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canClaimToday) GeForceLime else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (canClaimToday) Color(0xFF061014) else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("daily_calendar_claim_btn")
                    ) {
                        if (isClaiming) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Claiming...")
                        } else if (canClaimToday && nextDay != null) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Claim Day ${nextDay.dayNumber}: ${nextDay.title}", fontWeight = FontWeight.ExtraBold)
                        } else if (nextDay == null) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("All ${campaign.calendarDays.size} Days Claimed!")
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Today's Reward Claimed — Come Back Tomorrow!")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerCalendarDayRow(
    day: LoginCalendarDayReward,
    cosmetic: CosmeticItem?,
    isClaimed: Boolean,
    isClaimableNow: Boolean,
    isClaiming: Boolean,
    onClaim: () -> Unit
) {
    val borderColor = when {
        isClaimableNow -> GeForceLime
        isClaimed -> GeForceLime.copy(alpha = 0.4f)
        cosmetic != null -> AdminRoleGoldLight.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val bgColor = when {
        isClaimableNow -> GeForceLime.copy(alpha = 0.14f)
        isClaimed -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(if (isClaimableNow) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .then(if (isClaimableNow && !isClaiming) Modifier.clickable(onClick = onClaim) else Modifier)
            .testTag("calendar_day_row_${day.dayNumber}")
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isClaimed -> GeForceLime.copy(alpha = 0.22f)
                            isClaimableNow -> TurboAmber.copy(alpha = 0.24f)
                            else -> TacticalCyan.copy(alpha = 0.14f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isClaimed) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Claimed", tint = GeForceLime, modifier = Modifier.size(22.dp))
                } else {
                    Text(
                        text = "D${day.dayNumber}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isClaimableNow) TurboAmber else TacticalCyan
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = day.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (day.rewardNote.isNotBlank()) {
                    Text(
                        text = day.rewardNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (day.bonusPoints > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.Stars, contentDescription = null, tint = TurboAmber, modifier = Modifier.size(13.dp))
                            Text(
                                text = "+${day.bonusPoints} Pts",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TurboAmber
                            )
                        }
                    }
                    if (cosmetic != null) {
                        Text(
                            text = "• ${cosmetic.name}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MacroViolet,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (cosmetic != null) {
                CosmeticItemPreviewTile(item = cosmetic, modifier = Modifier.size(44.dp))
            }

            if (isClaimableNow) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = GeForceLime
                ) {
                    Text(
                        text = "READY",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF061014),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialRewardDialogCard(
    campaign: RewardCampaignConfig,
    cosmetic: CosmeticItem?,
    alreadyClaimed: Boolean,
    hasCompletedTutorial: Boolean,
    isSignedIn: Boolean,
    isClaiming: Boolean,
    onClaim: () -> Unit,
    onStartTutorial: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = TurboAmber.copy(alpha = 0.12f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, TurboAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .testTag("calendar_tutorial_reward_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (cosmetic != null) {
                    CosmeticItemPreviewTile(item = cosmetic, modifier = Modifier.size(44.dp))
                } else {
                    Icon(Icons.Default.School, contentDescription = null, tint = TurboAmber, modifier = Modifier.size(28.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TUTORIAL COMPLETION REWARD",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TurboAmber
                    )
                    Text(
                        text = campaign.tutorialRewardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            if (campaign.tutorialBonusPoints > 0) append("+${campaign.tutorialBonusPoints} Pts")
                            if (cosmetic != null) {
                                if (isNotEmpty()) append(" • ")
                                append("Unlocks ${cosmetic.name}")
                            }
                        }.ifBlank { campaign.tutorialRewardDescription },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (alreadyClaimed) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GeForceLime, modifier = Modifier.size(16.dp))
                    Text("Claimed!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GeForceLime)
                }
            } else if (hasCompletedTutorial && isSignedIn) {
                Button(
                    onClick = onClaim,
                    enabled = !isClaiming,
                    colors = ButtonDefaults.buttonColors(containerColor = TurboAmber, contentColor = Color(0xFF061014)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("calendar_claim_tutorial_reward_btn")
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Claim Tutorial Reward", fontWeight = FontWeight.ExtraBold)
                }
            } else {
                OutlinedButton(
                    onClick = onStartTutorial,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("calendar_start_tutorial_btn")
                ) {
                    Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Complete Tutorial to Earn Reward")
                }
            }
        }
    }
}
