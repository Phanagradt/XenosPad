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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.WorkshopLayoutItem
import com.example.model.AppFeatureSection
import com.example.model.AppThemeWorkshopItem
import com.example.model.BindingDomain
import com.example.ui.screens.CommunityAvatar
import com.example.ui.screens.ProfileMiniMapCanvas
import com.example.ui.screens.StatBadge
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import kotlin.math.roundToInt

/**
 * Full-detail View Menu for a Layout Workshop item.
 * Shows full description, expanded mini-map preview, layer/control counts,
 * like/download actions, and a tappable author profile card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkshopLayoutDetailSheet(
    item: WorkshopLayoutItem,
    isLiked: Boolean,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onToggleLike: () -> Unit,
    onDelete: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onUpdate: (() -> Unit)? = null
) {
    val palette = rememberPlatformFeaturePalette(AppFeatureSection.PROFILES)
    val gamepadCount = item.profile.controls.count {
        it.binding.domain == BindingDomain.CONTROLLER || it.binding.domain == BindingDomain.ANALOG_AXIS
    }
    val mouseCount = item.profile.controls.count { it.binding.domain == BindingDomain.MOUSE }
    val keyCount = item.profile.controls.count { it.binding.domain == BindingDomain.KEYBOARD }
    val comboCount = item.profile.controls.count { it.binding.domain == BindingDomain.COMBO }
    val extraCount = item.profile.controls.count { it.binding.domain == BindingDomain.EXTRA }
    val layerCount = item.profile.layers.size.coerceAtLeast(1)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("workshop_layout_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title + Owner update/delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${item.gameTitle} • ${item.genre.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isOwner) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onUpdate != null) {
                            IconButton(
                                onClick = onUpdate,
                                modifier = Modifier.testTag("layout_detail_update_icon_btn")
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Update uploaded layout",
                                    tint = TacticalCyan
                                )
                            }
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("layout_detail_delete_icon_btn")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete layout",
                                tint = MacroCoral
                            )
                        }
                    }
                }
            }

            // Tappable Author Profile Card
            WorkshopAuthorBannerCard(
                authorUid = item.ownerId,
                authorName = item.authorName,
                authorAvatarBase64 = item.authorAvatarBase64,
                subtitle = "${item.downloadsCount} downloads • ${item.likesCount} likes",
                onOpenAuthorProfile = onOpenAuthorProfile
            )

            // Expanded Layout Preview Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0A0F18))
                    .border(1.2.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                ProfileMiniMapCanvas(
                    profile = item.profile,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color(0xCC0A0F18),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = TacticalCyan, modifier = Modifier.size(13.dp))
                        Text(
                            text = "$layerCount ${if (layerCount == 1) "Layer" else "Layers"} • ${item.profile.controls.size} Controls",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Control domain breakdown chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (gamepadCount > 0) item { StatBadge("$gamepadCount PAD", palette.accent) }
                if (mouseCount > 0) item { StatBadge("$mouseCount MSE", TurboAmber) }
                if (keyCount > 0) item { StatBadge("$keyCount KEY", TacticalCyan) }
                if (comboCount > 0) item { StatBadge("$comboCount MACRO", MacroViolet) }
                if (extraCount > 0) item { StatBadge("$extraCount EXTRA", MacroCoral) }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Description",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.description.ifBlank { "No creator description provided for this layout." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Primary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleLike,
                    shape = palette.pillShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("layout_detail_like_btn")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like layout",
                        tint = if (isLiked) MacroCoral else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${item.likesCount}", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = palette.pillShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("layout_detail_download_btn")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Download & Activate", fontWeight = FontWeight.ExtraBold)
                }
            }

            if (isOwner && onUpdate != null) {
                OutlinedButton(
                    onClick = onUpdate,
                    shape = palette.pillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("layout_detail_update_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = TacticalCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Update Uploaded Layout", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Full-detail View Menu for an App Theme Workshop item.
 * Shows theme description, color palette, shortcut layout specs, customized feature views,
 * like/apply actions, and a tappable author profile card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppThemeDetailSheet(
    item: AppThemeWorkshopItem,
    isLiked: Boolean,
    isOwner: Boolean,
    isActive: Boolean,
    isFollowing: Boolean,
    onDismiss: () -> Unit,
    onDownloadAndApply: () -> Unit,
    onToggleLike: () -> Unit,
    onDelete: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onToggleFollowCreator: (String, String) -> Unit
) {
    val cfg = item.config
    val palette = rememberPlatformFeaturePalette(AppFeatureSection.WORKSHOP)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("app_theme_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Base Platform: ${cfg.resolvedBasePlatformTheme().displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(cfg.accentPrimaryHex),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (isOwner) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Theme", tint = MacroCoral)
                    }
                }
            }

            // Tappable Author Profile Card + Follow shortcut
            WorkshopAuthorBannerCard(
                authorUid = item.ownerId,
                authorName = item.authorName,
                authorAvatarBase64 = item.authorAvatarBase64,
                subtitle = "${item.downloadsCount} uses • ${item.likesCount} likes",
                onOpenAuthorProfile = onOpenAuthorProfile,
                trailing = if (!isOwner && item.ownerId.isNotBlank()) {
                    {
                        OutlinedButton(
                            onClick = { onToggleFollowCreator(item.ownerId, item.authorName) },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(36.dp)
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
                    }
                } else null
            )

            // Live Visual Theme Preview Card
            Surface(
                shape = RoundedCornerShape(cfg.cardCornerDp.dp),
                color = Color(cfg.canvasBgHex),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Color(cfg.accentPrimaryHex).copy(alpha = 0.6f), RoundedCornerShape(cfg.cardCornerDp.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Theme Palette & Shortcut Grid",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeSwatchDot(cfg.canvasBgHex)
                            ThemeSwatchDot(cfg.surfaceHex)
                            ThemeSwatchDot(cfg.accentPrimaryHex)
                            ThemeSwatchDot(cfg.accentSecondaryHex)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repeat(cfg.shortcutColumns.coerceIn(2, 4)) { idx ->
                            Surface(
                                shape = RoundedCornerShape((cfg.cardCornerDp * 0.7f).dp),
                                color = Color(cfg.surfaceHex),
                                modifier = Modifier
                                    .weight(1f)
                                    .height((44f * cfg.shortcutScale).coerceIn(34f, 62f).dp)
                                    .border(
                                        1.dp,
                                        if (idx == 0) Color(cfg.accentPrimaryHex) else Color(cfg.accentSecondaryHex).copy(alpha = 0.5f),
                                        RoundedCornerShape((cfg.cardCornerDp * 0.7f).dp)
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (idx) {
                                            0 -> "Play"
                                            1 -> "Layouts"
                                            2 -> "Shop"
                                            else -> "Setup"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx == 0) Color(cfg.accentPrimaryHex) else Color.White
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Scale ${(cfg.shortcutScale * 100).roundToInt()}% • ${cfg.shortcutColumns} Columns • Corner ${cfg.cardCornerDp.roundToInt()}dp • ${cfg.featureStyles.size} Custom Feature Styles",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color(0xFFB8C4D4)
                    )
                }
            }

            if (cfg.featureStyles.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cfg.featureStyles.entries.toList(), key = { it.key }) { (sectionKey, style) ->
                        val section = AppFeatureSection.fromKey(sectionKey)
                        val surfaceColor = Color(style.surfaceHex ?: cfg.surfaceHex)
                        val accentColor = Color(style.accentHex ?: cfg.accentPrimaryHex)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = surfaceColor,
                            modifier = Modifier.border(1.dp, accentColor, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = section.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Description",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.description.ifBlank { "No description provided by the theme creator." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleLike,
                    shape = palette.pillShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("app_theme_detail_like_btn")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like Theme",
                        tint = if (isLiked) MacroCoral else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("${item.likesCount}", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDownloadAndApply,
                    colors = ButtonDefaults.buttonColors(containerColor = GeForceLime, contentColor = Color.Black),
                    shape = palette.pillShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("app_theme_detail_apply_btn")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isActive) "Applied • Re-apply" else "Download & Apply",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
fun WorkshopAuthorBannerCard(
    authorUid: String,
    authorName: String,
    authorAvatarBase64: String?,
    subtitle: String,
    onOpenAuthorProfile: (String) -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val canOpen = authorUid.isNotBlank()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = canOpen) { onOpenAuthorProfile(authorUid) }
            .testTag("workshop_author_profile_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CommunityAvatar(
                avatarBase64 = authorAvatarBase64,
                username = authorName,
                size = 44.dp,
                onClick = if (canOpen) ({ onOpenAuthorProfile(authorUid) }) else null
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = authorName.ifBlank { "Creator" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (canOpen) "$subtitle • Tap to view profile" else subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                trailing()
            } else if (canOpen) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "View Author Profile",
                    tint = TacticalCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatchDot(hex: Long) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(Color(hex))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
    )
}
