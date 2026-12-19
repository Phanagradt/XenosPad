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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CosmeticItem
import com.example.model.ItemAvailability
import com.example.model.LoginCalendarDayReward
import com.example.model.RewardCampaignConfig
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

private sealed interface RewardCosmeticPickerTarget {
    data class CalendarDay(val dayIndex: Int) : RewardCosmeticPickerTarget
    data object TutorialReward : RewardCosmeticPickerTarget
}

/**
 * Primary-Admin Rewards Campaign Builder tab for configuring:
 * 1. Global Daily Login Calendar (1..31 days, bonus points, FREE_SHOP or EXCLUSIVE cosmetics, season reset)
 * 2. Tutorial Completion Reward (bonus points + optional cosmetic item unlocked on tutorial completion)
 */
@Composable
fun AdminRewardsTab(
    campaign: RewardCampaignConfig,
    cosmeticItems: List<CosmeticItem>,
    isBusy: Boolean,
    onSaveCampaign: (RewardCampaignConfig) -> Unit
) {
    var draft by remember { mutableStateOf(campaign) }
    var lastSyncedUpdatedAt by remember { mutableStateOf(campaign.updatedAtMs) }
    var pickerTarget by remember { mutableStateOf<RewardCosmeticPickerTarget?>(null) }
    var expandedDayNumber by remember { mutableIntStateOf(1) }

    LaunchedEffect(campaign.updatedAtMs, campaign.campaignVersion, campaign.tutorialRewardVersion) {
        if (campaign.updatedAtMs != lastSyncedUpdatedAt || draft.calendarDays.isEmpty()) {
            draft = campaign
            lastSyncedUpdatedAt = campaign.updatedAtMs
        }
    }

    val cosmeticById = remember(cosmeticItems) { cosmeticItems.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_rewards_tab"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Sticky Publish Summary Header Card
        item(key = "publish_header") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AdminRoleGoldLight.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AdminRoleGoldLight.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = AdminRoleGoldLight,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Player Rewards & Login Calendar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Season v${draft.campaignVersion} • ${draft.calendarDays.size} days • ${draft.computeAllowedCosmeticIds().size} cosmetic drops",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { onSaveCampaign(draft.normalized()) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeForceLime,
                            contentColor = Color(0xFF061014)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_publish_rewards_btn")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Publish Rewards to All Players", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // 2. Tutorial Completion Reward Card
        item(key = "tutorial_reward_card") {
            val tutorialCosmetic = cosmeticById[draft.tutorialCosmeticItemId]
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (draft.tutorialRewardEnabled) TurboAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = TurboAmber)
                            Column {
                                Text(
                                    text = "Tutorial Completion Reward",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Auto-awarded when a player finishes the interactive tutorial (v${draft.tutorialRewardVersion})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = draft.tutorialRewardEnabled,
                            onCheckedChange = { enabled ->
                                draft = draft.copy(tutorialRewardEnabled = enabled)
                            },
                            modifier = Modifier.testTag("admin_tutorial_reward_switch")
                        )
                    }

                    if (draft.tutorialRewardEnabled) {
                        OutlinedTextField(
                            value = draft.tutorialRewardTitle,
                            onValueChange = { draft = draft.copy(tutorialRewardTitle = it.take(80)) },
                            label = { Text("Reward Title") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_tutorial_reward_title_input")
                        )
                        OutlinedTextField(
                            value = draft.tutorialRewardDescription,
                            onValueChange = { draft = draft.copy(tutorialRewardDescription = it.take(260)) },
                            label = { Text("Reward Description") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        PointsSelectorRow(
                            points = draft.tutorialBonusPoints,
                            onPointsChange = { pts -> draft = draft.copy(tutorialBonusPoints = pts) }
                        )

                        CosmeticRewardSelectorRow(
                            selectedCosmetic = tutorialCosmetic,
                            onPickClick = { pickerTarget = RewardCosmeticPickerTarget.TutorialReward },
                            onClearClick = { draft = draft.copy(tutorialCosmeticItemId = "") },
                            testTag = "admin_tutorial_cosmetic_picker_btn"
                        )

                        OutlinedButton(
                            onClick = {
                                draft = draft.copy(tutorialRewardVersion = draft.tutorialRewardVersion + 1)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("admin_reset_tutorial_reward_version_btn")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Allow Re-Claim (Bump to v${draft.tutorialRewardVersion + 1})")
                        }
                    }
                }
            }
        }

        // 3. Daily Login Calendar Settings Card
        item(key = "calendar_settings_card") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (draft.calendarEnabled) TacticalCyan.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = TacticalCyan)
                            Column {
                                Text(
                                    text = "Daily Login Calendar",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Players claim 1 day per calendar date on the Main Menu",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = draft.calendarEnabled,
                            onCheckedChange = { enabled ->
                                draft = draft.copy(calendarEnabled = enabled)
                            },
                            modifier = Modifier.testTag("admin_calendar_enabled_switch")
                        )
                    }

                    OutlinedTextField(
                        value = draft.calendarTitle,
                        onValueChange = { draft = draft.copy(calendarTitle = it.take(80)) },
                        label = { Text("Calendar Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_calendar_title_input")
                    )

                    OutlinedTextField(
                        value = draft.calendarDescription,
                        onValueChange = { draft = draft.copy(calendarDescription = it.take(260)) },
                        label = { Text("Calendar Subtitle") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Quick Calendar Length Presets
                    Text(
                        text = "Calendar Duration (${draft.calendarDays.size} Days)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 14, 30).forEach { count ->
                            item(key = "preset_$count") {
                                FilterChip(
                                    selected = draft.calendarDays.size == count,
                                    onClick = {
                                        draft = draft.copy(
                                            calendarDays = RewardCampaignConfig.buildDaysTemplate(
                                                dayCount = count,
                                                existing = draft.calendarDays
                                            )
                                        )
                                    },
                                    label = { Text("$count-Day") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_calendar_preset_$count")
                                )
                            }
                        }
                        item(key = "add_one_day") {
                            OutlinedButton(
                                onClick = {
                                    if (draft.calendarDays.size < RewardCampaignConfig.MAX_CALENDAR_DAYS) {
                                        val nextNum = draft.calendarDays.size + 1
                                        draft = draft.copy(
                                            calendarDays = draft.calendarDays + LoginCalendarDayReward(
                                                dayNumber = nextNum,
                                                title = "Day $nextNum Reward",
                                                rewardNote = "Daily check-in bonus",
                                                cosmeticItemId = "",
                                                bonusPoints = 150
                                            )
                                        )
                                        expandedDayNumber = nextNum
                                    }
                                },
                                enabled = draft.calendarDays.size < RewardCampaignConfig.MAX_CALENDAR_DAYS,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_calendar_add_day_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Day")
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(campaignVersion = draft.campaignVersion + 1)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_calendar_new_season_btn")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start New Season / Reset Player Claims (v${draft.campaignVersion + 1})")
                    }
                }
            }
        }

        // 4. Individual Calendar Day Editors
        itemsIndexed(
            items = draft.calendarDays,
            key = { index, day -> "day_${index}_${day.dayNumber}" }
        ) { index, day ->
            val isExpanded = expandedDayNumber == day.dayNumber
            val assignedCosmetic = cosmeticById[day.cosmeticItemId]
            AdminCalendarDayCard(
                day = day,
                assignedCosmetic = assignedCosmetic,
                isExpanded = isExpanded,
                canDelete = draft.calendarDays.size > 1,
                onToggleExpand = {
                    expandedDayNumber = if (isExpanded) -1 else day.dayNumber
                },
                onUpdateDay = { updated ->
                    val mutable = draft.calendarDays.toMutableList()
                    mutable[index] = updated.copy(dayNumber = index + 1)
                    draft = draft.copy(calendarDays = mutable)
                },
                onPickCosmetic = {
                    pickerTarget = RewardCosmeticPickerTarget.CalendarDay(index)
                },
                onClearCosmetic = {
                    val mutable = draft.calendarDays.toMutableList()
                    mutable[index] = day.copy(cosmeticItemId = "")
                    draft = draft.copy(calendarDays = mutable)
                },
                onDeleteDay = {
                    val renumbered = draft.calendarDays
                        .filterIndexed { i, _ -> i != index }
                        .mapIndexed { i, d -> d.copy(dayNumber = i + 1) }
                    draft = draft.copy(calendarDays = renumbered)
                }
            )
        }
    }

    // Cosmetic Picker Modal
    val currentPicker = pickerTarget
    if (currentPicker != null) {
        RewardCosmeticPickerDialog(
            cosmeticItems = cosmeticItems,
            selectedItemId = when (currentPicker) {
                is RewardCosmeticPickerTarget.CalendarDay ->
                    draft.calendarDays.getOrNull(currentPicker.dayIndex)?.cosmeticItemId.orEmpty()
                RewardCosmeticPickerTarget.TutorialReward ->
                    draft.tutorialCosmeticItemId
            },
            onSelect = { itemId ->
                when (currentPicker) {
                    is RewardCosmeticPickerTarget.CalendarDay -> {
                        val idx = currentPicker.dayIndex
                        if (idx in draft.calendarDays.indices) {
                            val mutable = draft.calendarDays.toMutableList()
                            mutable[idx] = mutable[idx].copy(cosmeticItemId = itemId)
                            draft = draft.copy(calendarDays = mutable)
                        }
                    }
                    RewardCosmeticPickerTarget.TutorialReward -> {
                        draft = draft.copy(tutorialCosmeticItemId = itemId)
                    }
                }
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null }
        )
    }
}

@Composable
private fun AdminCalendarDayCard(
    day: LoginCalendarDayReward,
    assignedCosmetic: CosmeticItem?,
    isExpanded: Boolean,
    canDelete: Boolean,
    onToggleExpand: () -> Unit,
    onUpdateDay: (LoginCalendarDayReward) -> Unit,
    onPickCosmetic: () -> Unit,
    onClearCosmetic: () -> Unit,
    onDeleteDay: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (assignedCosmetic != null) AdminRoleGoldLight.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(14.dp)
            )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(TacticalCyan.copy(alpha = 0.16f))
                        .border(1.dp, TacticalCyan.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "D${day.dayNumber}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TacticalCyan
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = day.title.ifBlank { "Day ${day.dayNumber} Reward" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("+${day.bonusPoints} Pts")
                            if (assignedCosmetic != null) {
                                append("  •  ${assignedCosmetic.name}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (assignedCosmetic != null) AdminRoleGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (assignedCosmetic != null) {
                    CosmeticItemPreviewTile(item = assignedCosmetic, modifier = Modifier.size(40.dp))
                }

                if (canDelete) {
                    IconButton(onClick = onDeleteDay) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove Day ${day.dayNumber}",
                            tint = MacroCoral
                        )
                    }
                }
            }

            if (isExpanded) {
                HorizontalDivider()
                OutlinedTextField(
                    value = day.title,
                    onValueChange = { onUpdateDay(day.copy(title = it.take(60))) },
                    label = { Text("Day ${day.dayNumber} Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = day.rewardNote,
                    onValueChange = { onUpdateDay(day.copy(rewardNote = it.take(160))) },
                    label = { Text("Note / Subtitle (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PointsSelectorRow(
                    points = day.bonusPoints,
                    onPointsChange = { pts -> onUpdateDay(day.copy(bonusPoints = pts)) }
                )
                CosmeticRewardSelectorRow(
                    selectedCosmetic = assignedCosmetic,
                    onPickClick = onPickCosmetic,
                    onClearClick = onClearCosmetic,
                    testTag = "admin_day_${day.dayNumber}_cosmetic_btn"
                )
            }
        }
    }
}

@Composable
private fun PointsSelectorRow(
    points: Int,
    onPointsChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Bonus Points",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = points.toString(),
                onValueChange = { raw ->
                    val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                    onPointsChange(parsed.coerceIn(0, RewardCampaignConfig.MAX_BONUS_POINTS))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Pts") },
                modifier = Modifier.width(104.dp)
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0, 100, 250, 500, 1000).forEach { preset ->
                    item(key = "pts_$preset") {
                        FilterChip(
                            selected = points == preset,
                            onClick = { onPointsChange(preset) },
                            label = { Text("+$preset") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmeticRewardSelectorRow(
    selectedCosmetic: CosmeticItem?,
    onPickClick: () -> Unit,
    onClearClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedCosmetic != null) {
            CosmeticItemPreviewTile(item = selectedCosmetic, modifier = Modifier.size(44.dp))
        }
        OutlinedButton(
            onClick = onPickClick,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = selectedCosmetic?.name ?: "Attach Cosmetic Reward (Optional)",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selectedCosmetic != null) {
            IconButton(onClick = onClearClick) {
                Icon(Icons.Default.Close, contentDescription = "Remove attached cosmetic")
            }
        }
    }
}

@Composable
private fun RewardCosmeticPickerDialog(
    cosmeticItems: List<CosmeticItem>,
    selectedItemId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Cosmetic Reward", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "none_option") {
                    Surface(
                        onClick = { onSelect("") },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedItemId.isBlank()) GeForceLime.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("None (Points Only)", fontWeight = FontWeight.SemiBold)
                            if (selectedItemId.isBlank()) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = GeForceLime)
                            }
                        }
                    }
                }
                items(cosmeticItems, key = { it.id }) { item ->
                    val selected = item.id == selectedItemId
                    Surface(
                        onClick = { onSelect(item.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) AdminRoleGoldLight.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (selected) AdminRoleGoldLight else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CosmeticItemPreviewTile(item = item, modifier = Modifier.size(44.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.type.label} • ${item.availability.shortBadge}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.availability == ItemAvailability.EXCLUSIVE) {
                                        MacroViolet
                                    } else {
                                        GeForceLime
                                    }
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = "Selected", tint = AdminRoleGoldLight)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
