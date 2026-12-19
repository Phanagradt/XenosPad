package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CosmeticItem
import com.example.model.RewardCampaignConfig
import com.example.model.UserRewardClaimState
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import kotlin.math.roundToInt

/**
 * Interactive live spotlight coach overlay.
 *
 * - Draws a non-blocking visual spotlight cutout (`BlendMode.Clear`) directly over the real UI
 *   button so the user can genuinely TAP the highlighted button underneath.
 * - Automatically docks the compact floating coach card on the opposite half of the screen so it
 *   never covers the highlighted target.
 * - Consumes each [TutorialEvent] strictly once via monotonic sequence numbers and hides the
 *   spotlight immediately upon action completion to guarantee zero tapping loops.
 * - Displays active Admin-configured Tutorial Completion Rewards on Step 1 and Step 12.
 */
@Composable
fun InteractiveTutorialCoachOverlay(
    stepIndex: Int,
    onStepIndexChange: (Int) -> Unit,
    onPerformStepAction: (TutorialStep) -> Unit,
    onFinishToMainMenu: () -> Unit,
    onDismissInPlace: () -> Unit,
    rewardCampaign: RewardCampaignConfig? = null,
    userRewardClaimState: UserRewardClaimState? = null,
    cosmeticItems: List<CosmeticItem> = emptyList(),
    isSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val steps = TutorialGuideSteps.all
    val clampedIndex = stepIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[clampedIndex]
    val isLastStep = clampedIndex == steps.lastIndex
    val registry = LocalTutorialRegistry.current
    val palette = rememberPlatformFeaturePalette()
    val density = LocalDensity.current

    var showFeatureDetails by remember(clampedIndex) { mutableStateOf(true) }
    var actionCompletedFeedback by remember(clampedIndex) { mutableStateOf(false) }
    var lastConsumedSeq by remember { mutableStateOf(registry?.lastEvent?.seq ?: 0L) }

    val tutorialRewardActive = rewardCampaign?.tutorialRewardEnabled == true
    val tutorialRewardAlreadyClaimed = rewardCampaign != null &&
        userRewardClaimState != null &&
        rewardCampaign.isTutorialRewardAlreadyClaimed(userRewardClaimState)
    val tutorialRewardClaimable = tutorialRewardActive && !tutorialRewardAlreadyClaimed
    val tutorialRewardCosmetic = remember(rewardCampaign?.tutorialCosmeticItemId, cosmeticItems) {
        val cid = rewardCampaign?.tutorialCosmeticItemId?.trim().orEmpty()
        if (cid.isEmpty()) null else cosmeticItems.firstOrNull { it.id == cid }
    }

    // Detect live user interaction events on the current step (consume each event strictly once)
    val latestRecord = registry?.lastEvent
    LaunchedEffect(latestRecord?.seq, clampedIndex) {
        val record = latestRecord ?: return@LaunchedEffect
        if (record.seq <= lastConsumedSeq) return@LaunchedEffect
        lastConsumedSeq = record.seq

        val ev = record.event
        val expected = currentStep.autoAdvanceEvent
        when {
            expected != null && ev == expected && clampedIndex < steps.lastIndex -> {
                actionCompletedFeedback = true
                registry.clearEvent()
                kotlinx.coroutines.delay(320L)
                onStepIndexChange(clampedIndex + 1)
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_ADD_CONTROLS &&
                ev == TutorialEvent.EDITOR_ADD_OPENED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_ADD_CONTROLS &&
                ev == TutorialEvent.EDITOR_ADD_CLOSED &&
                clampedIndex < steps.lastIndex -> {
                actionCompletedFeedback = true
                registry.clearEvent()
                kotlinx.coroutines.delay(250L)
                onStepIndexChange(clampedIndex + 1)
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_GRID_HITBOX &&
                ev == TutorialEvent.EDITOR_LAYERS_OPENED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_THEMES_BG_META &&
                ev == TutorialEvent.EDITOR_THEME_OPENED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_BUTTON_INSPECTOR &&
                ev == TutorialEvent.EDITOR_INSPECTOR_OPENED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_STYLE_ADVANCED &&
                ev == TutorialEvent.EDITOR_STYLE_OPENED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
            currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST &&
                ev == TutorialEvent.EDITOR_PLAYTEST_TOGGLED -> {
                actionCompletedFeedback = true
                registry.clearEvent()
            }
        }
    }

    BackHandler {
        if (clampedIndex > 0) {
            onStepIndexChange(clampedIndex - 1)
        } else {
            onDismissInPlace()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "spotlight_pulse")
    val pulseProgress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_progress"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_tutorial_overlay")
    ) {
        val rootWidthPx = with(density) { maxWidth.toPx() }
        val rootHeightPx = with(density) { maxHeight.toPx() }

        val resolvedTarget = if (actionCompletedFeedback) {
            null
        } else {
            registry?.resolveFirstVisible(
                candidateIds = currentStep.targetIds,
                rootWidth = rootWidthPx,
                rootHeight = rootHeightPx
            )
        }
        val targetId = resolvedTarget?.first
        val targetRect = resolvedTarget?.second
        val cardAlignment = TutorialSpotlightLayout.chooseCardAlignment(targetRect, rootHeightPx)

        val livePromptText = when {
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_ADD_CONTROLS ->
                "Awesome! Browse all 11 control types—closing the picker continues automatically."
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_GRID_HITBOX ->
                "Nice! Explore Layers, Grid & Hitboxes freely, then tap Next: Themes & Bg."
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_THEMES_BG_META ->
                "Great! Try Button Themes, Game Screenshot Bg, or Profile Info—then tap Next."
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_BUTTON_INSPECTOR ->
                "Quick Dock open! Try Nudge, Bind, Duplicate, or Mirror—then tap Next: Full Style & Pro."
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_STYLE_ADVANCED ->
                "Style Inspector open! Explore Shapes, PNG/GIF Icons, Hitboxes, Drag-to-Aim & Touchpad tuning—then tap Next."
            actionCompletedFeedback && currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST ->
                "Play-Test active! Try tapping buttons & swiping the camera area, then tap Go to Game Filters."
            actionCompletedFeedback ->
                "Done! Moving to the next step..."
            currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_GRID_HITBOX &&
                targetId == TutorialTargetIds.EDITOR_TOP_NOTCH ->
                "Tap the blue ⌄ tab at the top center to reveal Layers, Grid & Hitbox tools."
            currentStep.id == TutorialGuideSteps.ID_EDITOR_THEMES_BG_META &&
                targetId == TutorialTargetIds.EDITOR_TOP_NOTCH ->
                "Tap the blue ⌄ tab at the top center to reveal Theme, Bg & Info tools."
            currentStep.id == TutorialGuideSteps.ID_EDITOR_STYLE_ADVANCED &&
                targetId == TutorialTargetIds.EDITOR_BOTTOM_INSPECTOR ->
                "Tap the bottom-right blue ^ tab first, then tap Style / Setup to open every setting."
            currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST &&
                targetId == TutorialTargetIds.EDITOR_TOP_NOTCH ->
                "Tap the blue ⌄ tab at the top center to open the tray, then tap Test."
            currentStep.id == TutorialGuideSteps.ID_EDITOR_LAYERS_AND_TEST &&
                targetId == TutorialTargetIds.EDITOR_PLAYTEST ->
                "Now tap the highlighted Test button to try your controls live!"
            currentStep.id == TutorialGuideSteps.ID_EDITOR_ADD_CONTROLS &&
                targetId == TutorialTargetIds.EDITOR_TOP_NOTCH ->
                "Tap the blue ⌄ tab to open the tray, then tap + Add to see all 11 control types."
            else -> currentStep.tapInstruction
        }

        // 1. Pass-through Spotlight Scrim + Cutout + Pulsing Neon Border (NEVER blocks taps!)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            val scrimAlpha = if (targetRect != null) 0.62f else 0.36f
            drawRect(color = Color(0xFF04070E).copy(alpha = scrimAlpha))

            if (targetRect != null) {
                val padPx = 7.dp.toPx()
                val left = (targetRect.left - padPx).coerceAtLeast(2f)
                val top = (targetRect.top - padPx).coerceAtLeast(2f)
                val right = (targetRect.right + padPx).coerceAtMost(size.width - 2f)
                val bottom = (targetRect.bottom + padPx).coerceAtMost(size.height - 2f)
                val holeWidth = (right - left).coerceAtLeast(12f)
                val holeHeight = (bottom - top).coerceAtLeast(12f)
                val corner = 14.dp.toPx()

                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(holeWidth, holeHeight),
                    cornerRadius = CornerRadius(corner, corner),
                    blendMode = BlendMode.Clear
                )

                val expandPx = (4.dp.toPx() + 8.dp.toPx() * pulseProgress)
                drawRoundRect(
                    color = currentStep.accentColor.copy(alpha = 0.55f * (1f - pulseProgress * 0.55f)),
                    topLeft = Offset(left - expandPx, top - expandPx),
                    size = Size(holeWidth + expandPx * 2f, holeHeight + expandPx * 2f),
                    cornerRadius = CornerRadius(corner + expandPx * 0.4f, corner + expandPx * 0.4f),
                    style = Stroke(width = 3.dp.toPx())
                )

                drawRoundRect(
                    color = currentStep.accentColor,
                    topLeft = Offset(left, top),
                    size = Size(holeWidth, holeHeight),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // 2. Animated "TAP HERE" Floating Indicator Pill pinned next to highlighted button
        if (targetRect != null) {
            val showBadgeBelow = targetRect.top < rootHeightPx * 0.35f
            val bouncePx = with(density) { (5.dp.toPx() * pulseProgress) }
            val badgeWidthPx = with(density) { 108.dp.toPx() }
            val badgeHeightPx = with(density) { 28.dp.toPx() }
            val marginPx = with(density) { 12.dp.toPx() }

            val targetCenterX = (targetRect.left + targetRect.right) * 0.5f
            val badgeX = (targetCenterX - badgeWidthPx * 0.5f)
                .coerceIn(marginPx, (rootWidthPx - badgeWidthPx - marginPx).coerceAtLeast(marginPx))
            val badgeY = if (showBadgeBelow) {
                (targetRect.bottom + marginPx + bouncePx)
                    .coerceAtMost((rootHeightPx - badgeHeightPx - marginPx).coerceAtLeast(marginPx))
            } else {
                (targetRect.top - badgeHeightPx - marginPx - bouncePx)
                    .coerceAtLeast(marginPx)
            }

            Surface(
                shape = CircleShape,
                color = currentStep.accentColor,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .offset { IntOffset(badgeX.roundToInt(), badgeY.roundToInt()) }
                    .testTag("tutorial_tap_here_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (showBadgeBelow) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color(0xFF061014),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "TAP HERE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF061014),
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        // 3. Compact Floating Interactive Coach Card (always docked away from targetRect)
        val isCompactHeight = maxHeight < 460.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = cardAlignment
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                currentStep.accentColor.copy(alpha = 0.85f),
                                palette.cardBorder,
                                TacticalCyan.copy(alpha = 0.5f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .testTag("tutorial_coach_card"),
                shape = RoundedCornerShape(20.dp),
                color = palette.cardBackground.copy(alpha = 0.96f),
                shadowElevation = 18.dp,
                tonalElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Top Row: Step Badge + Title + Collapse Details + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(currentStep.accentColor.copy(alpha = 0.18f))
                                .border(
                                    1.dp,
                                    currentStep.accentColor.copy(alpha = 0.5f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = currentStep.heroIcon,
                                contentDescription = null,
                                tint = currentStep.accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${clampedIndex + 1}/${steps.size}  •  ${currentStep.badge}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = currentStep.accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentStep.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = { showFeatureDetails = !showFeatureDetails },
                            shape = RoundedCornerShape(10.dp),
                            color = palette.cardElevated,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("tutorial_toggle_details_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (showFeatureDetails) "Hide" else "Guide",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textSecondary
                                )
                                Icon(
                                    imageVector = if (showFeatureDetails) {
                                        Icons.Default.KeyboardArrowUp
                                    } else {
                                        Icons.Default.KeyboardArrowDown
                                    },
                                    contentDescription = if (showFeatureDetails) "Collapse guide details" else "Expand guide details",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismissInPlace,
                            modifier = Modifier.testTag("tutorial_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close tutorial",
                                tint = palette.textSecondary
                            )
                        }
                    }

                    // Optional Tutorial Completion Reward Banner on Step 1 & Final Step
                    if (tutorialRewardActive && rewardCampaign != null && (clampedIndex == 0 || isLastStep)) {
                        TutorialCompletionRewardBanner(
                            campaign = rewardCampaign,
                            cosmeticItem = tutorialRewardCosmetic,
                            alreadyClaimed = tutorialRewardAlreadyClaimed,
                            isSignedIn = isSignedIn,
                            isFinalStep = isLastStep,
                            palette = palette
                        )
                    }

                    // Live Action Prompt Strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (actionCompletedFeedback) {
                            GeForceLime.copy(alpha = 0.18f)
                        } else {
                            currentStep.accentColor.copy(alpha = 0.13f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (actionCompletedFeedback) {
                                    GeForceLime.copy(alpha = 0.65f)
                                } else {
                                    currentStep.accentColor.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (actionCompletedFeedback) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.TouchApp
                                },
                                contentDescription = null,
                                tint = if (actionCompletedFeedback) GeForceLime else currentStep.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = livePromptText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                lineHeight = 16.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Expandable Detailed Feature Breakdown List
                    AnimatedVisibility(
                        visible = showFeatureDetails,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (isCompactHeight) 108.dp else 184.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            currentStep.features.forEach { item ->
                                CompactTutorialFeatureRow(item = item, palette = palette)
                            }
                        }
                    }

                    // Footer Row: Back / Skip + Progress Dots + Primary Action CTA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (clampedIndex > 0) {
                                OutlinedButton(
                                    onClick = { onStepIndexChange(clampedIndex - 1) },
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("tutorial_prev_btn"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Previous step",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Back", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                TextButton(
                                    onClick = onDismissInPlace,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("tutorial_skip_btn")
                                ) {
                                    Text(
                                        text = "Skip",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }

                        // Compact progress dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            steps.indices.forEach { idx ->
                                val active = idx == clampedIndex
                                Box(
                                    modifier = Modifier
                                        .height(5.dp)
                                        .width(if (active) 14.dp else 5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                active -> currentStep.accentColor
                                                idx < clampedIndex -> GeForceLime.copy(alpha = 0.55f)
                                                else -> palette.cardBorder
                                            }
                                        )
                                )
                            }
                        }

                        val finishCtaLabel = when {
                            isLastStep && tutorialRewardClaimable && isSignedIn -> "Finish & Claim"
                            else -> currentStep.primaryActionLabel
                        }

                        Button(
                            onClick = {
                                if (isLastStep) {
                                    onFinishToMainMenu()
                                } else {
                                    onPerformStepAction(currentStep)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(if (isLastStep) "tutorial_finish_btn" else "tutorial_next_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isLastStep && tutorialRewardClaimable) TurboAmber else currentStep.accentColor,
                                contentColor = Color(0xFF061014)
                            )
                        ) {
                            Text(
                                text = finishCtaLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = when {
                                    isLastStep && tutorialRewardClaimable -> Icons.Default.CardGiftcard
                                    isLastStep -> Icons.Default.Check
                                    else -> Icons.AutoMirrored.Filled.ArrowForward
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialCompletionRewardBanner(
    campaign: RewardCampaignConfig,
    cosmeticItem: CosmeticItem?,
    alreadyClaimed: Boolean,
    isSignedIn: Boolean,
    isFinalStep: Boolean,
    palette: PlatformFeaturePalette
) {
    val accent = if (alreadyClaimed) GeForceLime else TurboAmber
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .testTag("tutorial_reward_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (cosmeticItem != null) {
                CosmeticItemPreviewTile(
                    item = cosmeticItem,
                    modifier = Modifier.size(44.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (alreadyClaimed) Icons.Default.CheckCircle else Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (alreadyClaimed) {
                        "TUTORIAL REWARD CLAIMED"
                    } else if (isFinalStep) {
                        "COMPLETE TO CLAIM: ${campaign.tutorialRewardTitle}"
                    } else {
                        "TUTORIAL COMPLETION REWARD: ${campaign.tutorialRewardTitle}"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val rewardSummary = buildString {
                    if (campaign.tutorialBonusPoints > 0) append("+${campaign.tutorialBonusPoints} Pts")
                    if (cosmeticItem != null) {
                        if (isNotEmpty()) append("  •  ")
                        append("Unlocks ${cosmeticItem.name}")
                    }
                    if (!isSignedIn && !alreadyClaimed) {
                        if (isNotEmpty()) append(" • ")
                        append("Sign in with Google to claim")
                    }
                }.ifBlank { campaign.tutorialRewardDescription }
                Text(
                    text = rewardSummary,
                    fontSize = 11.sp,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactTutorialFeatureRow(
    item: TutorialFeatureItem,
    palette: PlatformFeaturePalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.cardElevated.copy(alpha = 0.9f))
            .border(1.dp, item.accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(item.accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = item.accent,
                modifier = Modifier.size(15.dp)
            )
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
                    text = item.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = item.accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = item.tag,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = item.accent,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = item.description,
                fontSize = 11.sp,
                color = palette.textSecondary,
                lineHeight = 15.sp
            )
        }
    }
}
