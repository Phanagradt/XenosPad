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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFeatureSection
import com.example.model.AppThemeWorkshopItem
import com.example.model.CustomAppThemeConfig
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.MacroCoral
import kotlin.math.roundToInt

/**
 * App Themes sub-tab inside the reworked Unified Workshop Hub.
 * Lets users create custom resizable App Themes, switch saved themes,
 * follow theme creators, and download/apply community App Themes.
 */
@Composable
fun AppThemeWorkshopSection(
    workshopAppThemes: List<AppThemeWorkshopItem>,
    savedCustomThemes: List<CustomAppThemeConfig>,
    activeCustomTheme: CustomAppThemeConfig?,
    likedAppThemeIds: Set<String>,
    myFollowingUids: Set<String>,
    currentUserUid: String?,
    isLoading: Boolean,
    onOpenThemeMaker: () -> Unit,
    onApplySavedTheme: (CustomAppThemeConfig) -> Unit,
    onResetDefaultTheme: () -> Unit,
    onDownloadAndApply: (AppThemeWorkshopItem) -> Unit,
    onToggleLike: (AppThemeWorkshopItem) -> Unit,
    onDeleteWorkshopTheme: (String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onToggleFollowCreator: (String, String) -> Unit
) {
    val palette = rememberPlatformFeaturePalette(AppFeatureSection.WORKSHOP)
    var inspectingTheme by remember { mutableStateOf<AppThemeWorkshopItem?>(null) }
    var deletingTheme by remember { mutableStateOf<AppThemeWorkshopItem?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("workshop_app_themes_tab"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Custom App Theme Maker Hero CTA
        item(key = "app_theme_maker_cta") {
            val shape = RoundedCornerShape(palette.cardCornerDp)
            Card(
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.4.dp, palette.accent.copy(alpha = 0.6f), shape)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DashboardCustomize,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom App Theme Maker",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Resize menu shortcuts, style every in-app feature, and publish to Workshop.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenThemeMaker,
                            colors = ButtonDefaults.buttonColors(containerColor = GeForceLime),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("workshop_open_app_theme_maker_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (activeCustomTheme != null) "Edit / Create App Theme" else "Create Custom App Theme",
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (activeCustomTheme != null) {
                            OutlinedButton(
                                onClick = onResetDefaultTheme,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("workshop_reset_app_theme_btn")
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = "Reset", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // 2. Saved Custom App Themes Strip
        if (savedCustomThemes.isNotEmpty()) {
            item(key = "saved_custom_themes") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "My Saved App Themes (${savedCustomThemes.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedCustomThemes, key = { it.id }) { cfg ->
                            val isActive = activeCustomTheme?.id == cfg.id
                            val shape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = shape,
                                color = Color(cfg.surfaceHex),
                                modifier = Modifier
                                    .width(172.dp)
                                    .border(
                                        width = if (isActive) 2.dp else 1.dp,
                                        color = if (isActive) GeForceLime else Color(cfg.accentPrimaryHex).copy(alpha = 0.5f),
                                        shape = shape
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ColorDot(cfg.canvasBgHex)
                                        ColorDot(cfg.surfaceHex)
                                        ColorDot(cfg.accentPrimaryHex)
                                        ColorDot(cfg.accentSecondaryHex)
                                    }
                                    Text(
                                        text = cfg.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(cfg.shortcutScale * 100).roundToInt()}% • ${cfg.shortcutColumns} Cols",
                                        color = Color(0xFFB8C4D4),
                                        fontSize = 10.sp
                                    )
                                    Button(
                                        onClick = { onApplySavedTheme(cfg) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isActive) GeForceLime else Color(cfg.accentPrimaryHex)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                    ) {
                                        Text(
                                            text = if (isActive) "Active" else "Apply",
                                            color = Color.Black,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Community App Themes Feed
        item(key = "community_app_themes_header") {
            Text(
                text = "Community App Themes (${workshopAppThemes.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (isLoading && workshopAppThemes.isEmpty()) {
            item(key = "app_themes_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.accent)
                }
            }
        } else if (workshopAppThemes.isEmpty()) {
            item(key = "app_themes_empty") {
                Card(
                    shape = RoundedCornerShape(palette.cardCornerDp),
                    colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No community App Themes uploaded yet. Be the first to create & share a custom layout appearance!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(workshopAppThemes, key = { it.id }) { item ->
                val isLiked = item.id in likedAppThemeIds
                val isOwner = currentUserUid != null && item.ownerId == currentUserUid
                val isFollowing = item.ownerId in myFollowingUids
                val isActive = activeCustomTheme?.id == item.id
                val cfg = item.config
                val shape = RoundedCornerShape(palette.cardCornerDp)

                Card(
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = palette.cardSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isActive) 1.8.dp else 1.dp,
                            color = if (isActive) GeForceLime else Color(cfg.accentPrimaryHex).copy(alpha = 0.45f),
                            shape = shape
                        )
                        .clip(shape)
                        .clickable { inspectingTheme = item }
                        .testTag("workshop_app_theme_card_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Author Header + Follow Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FramedCommunityAvatar(
                                avatarBase64 = item.authorAvatarBase64,
                                username = item.authorName,
                                frameItem = null,
                                size = 38.dp,
                                onClick = { if (item.ownerId.isNotBlank()) onOpenAuthorProfile(item.ownerId) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "by ${item.authorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable(enabled = item.ownerId.isNotBlank()) {
                                        onOpenAuthorProfile(item.ownerId)
                                    }
                                )
                            }

                            if (!isOwner && item.ownerId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onToggleFollowCreator(item.ownerId, item.authorName) },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("app_theme_follow_${item.ownerId}")
                                ) {
                                    Icon(
                                        imageVector = if (isFollowing) Icons.Default.NotificationsActive else Icons.Default.PersonAdd,
                                        contentDescription = null,
                                        tint = if (isFollowing) GeForceLime else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isFollowing) "Following" else "Follow",
                                        fontSize = 11.sp,
                                        color = if (isFollowing) GeForceLime else MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else if (isOwner) {
                                IconButton(
                                    onClick = { deletingTheme = item },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Theme", tint = MacroCoral, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Mini Palette & Shortcut Specs Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(cfg.canvasBgHex))
                                .border(1.dp, Color(cfg.accentPrimaryHex).copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ColorDot(cfg.canvasBgHex)
                                ColorDot(cfg.surfaceHex)
                                ColorDot(cfg.accentPrimaryHex)
                                ColorDot(cfg.accentSecondaryHex)
                            }
                            Text(
                                text = "Shortcuts ${(cfg.shortcutScale * 100).roundToInt()}% • ${cfg.shortcutColumns} Cols • ${cfg.featureStyles.size} Custom Views",
                                color = Color(cfg.accentPrimaryHex),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Action Footer: Like, Downloads, Apply
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onToggleLike(item) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = "Like Theme",
                                            tint = if (isLiked) MacroCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text("${item.likesCount}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "${item.downloadsCount} uses",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { inspectingTheme = item },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("workshop_view_app_theme_${item.id}")
                                ) {
                                    Icon(Icons.Default.Visibility, contentDescription = "View Details", modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("View", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { onDownloadAndApply(item) },
                                    colors = ButtonDefaults.buttonColors(containerColor = GeForceLime),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .testTag("workshop_apply_app_theme_${item.id}")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isActive) "Applied" else "Apply",
                                        color = Color.Black,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingTheme?.let { selected ->
        val liveItem = workshopAppThemes.firstOrNull { it.id == selected.id } ?: selected
        AppThemeDetailSheet(
            item = liveItem,
            isLiked = liveItem.id in likedAppThemeIds,
            isOwner = currentUserUid != null && liveItem.ownerId == currentUserUid,
            isActive = activeCustomTheme?.id == liveItem.id,
            isFollowing = liveItem.ownerId in myFollowingUids,
            onDismiss = { inspectingTheme = null },
            onDownloadAndApply = {
                onDownloadAndApply(liveItem)
                inspectingTheme = null
            },
            onToggleLike = { onToggleLike(liveItem) },
            onDelete = { deletingTheme = liveItem },
            onOpenAuthorProfile = { uid ->
                inspectingTheme = null
                onOpenAuthorProfile(uid)
            },
            onToggleFollowCreator = onToggleFollowCreator
        )
    }

    deletingTheme?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete App Theme?",
            message = "Remove \"${target.name}\" from the App Theme Workshop? This cannot be undone.",
            onConfirm = {
                onDeleteWorkshopTheme(target.id)
                if (inspectingTheme?.id == target.id) inspectingTheme = null
                deletingTheme = null
            },
            onDismiss = { deletingTheme = null }
        )
    }
}

@Composable
private fun ColorDot(hex: Long) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(Color(hex))
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
    )
}
