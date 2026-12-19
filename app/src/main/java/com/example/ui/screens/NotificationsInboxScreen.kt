package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.AutoFixHigh
import com.example.model.CreatorNotification
import com.example.model.NotificationType
import com.example.ui.components.FramedCommunityAvatar
import com.example.ui.theme.GeForceLime
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.TacticalCyan

private fun notificationIcon(type: NotificationType): ImageVector = when (type) {
    NotificationType.NEW_BUTTON_THEME -> Icons.Default.Palette
    NotificationType.NEW_APP_THEME -> Icons.Default.DashboardCustomize
    NotificationType.NEW_LAYOUT -> Icons.Default.Gamepad
    NotificationType.NEW_FILTER_PRESET -> Icons.Default.AutoFixHigh
    NotificationType.NEW_POST -> Icons.Default.Forum
    NotificationType.NEW_FOLLOWER -> Icons.Default.PersonAdd
}

private fun notificationAccent(type: NotificationType): Color = when (type) {
    NotificationType.NEW_BUTTON_THEME -> GeForceLime
    NotificationType.NEW_APP_THEME -> Color(0xFFB388FF)
    NotificationType.NEW_LAYOUT -> TacticalCyan
    NotificationType.NEW_FILTER_PRESET -> Color(0xFF00E5FF)
    NotificationType.NEW_POST -> Color(0xFFFFB300)
    NotificationType.NEW_FOLLOWER -> Color(0xFFFF4081)
}

private fun formatRelativeTime(createdAtMs: Long): String {
    if (createdAtMs <= 0L) return "Just now"
    val diffSec = ((System.currentTimeMillis() - createdAtMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86400L}d ago"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsInboxScreen(
    notifications: List<CreatorNotification>,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onOpenWorkshopTarget: (NotificationType) -> Unit
) {
    val unreadCount = notifications.count { !it.read }
    var deletingNotification by remember { mutableStateOf<CreatorNotification?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = GeForceLime
                        )
                        Text("Notifications", fontWeight = FontWeight.Bold)
                        if (unreadCount > 0) {
                            Surface(
                                color = Color(0xFFE53935),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "$unreadCount",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notifications_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read_btn")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Read All", fontSize = 12.sp)
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("notifications_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Notifications")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isSignedIn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Sign in to view your Inbox",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Follow your favorite theme & layout creators to receive instant alerts when they upload new creations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (notifications.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "Your Inbox is Quiet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Follow creators in the Workshop to get notified whenever they drop new Button Themes, App Themes, Layouts, or Posts!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("notifications_list"),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    val accent = notificationAccent(notif.type)
                    val shape = RoundedCornerShape(14.dp)
                    Card(
                        shape = shape,
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.read) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                accent.copy(alpha = 0.11f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (notif.read) 1.dp else 1.4.dp,
                                color = if (notif.read) MaterialTheme.colorScheme.outlineVariant else accent.copy(alpha = 0.65f),
                                shape = shape
                            )
                            .clickable {
                                if (!notif.read) onMarkRead(notif.id)
                                if (notif.type == NotificationType.NEW_FOLLOWER && notif.senderUid.isNotBlank()) {
                                    onOpenCreatorProfile(notif.senderUid)
                                } else {
                                    onOpenWorkshopTarget(notif.type)
                                }
                            }
                            .testTag("notification_card_${notif.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box {
                                FramedCommunityAvatar(
                                    avatarBase64 = notif.senderAvatarBase64,
                                    username = notif.senderName,
                                    frameItem = null,
                                    size = 44.dp,
                                    onClick = if (notif.senderUid.isNotBlank()) {
                                        {
                                            if (!notif.read) onMarkRead(notif.id)
                                            onOpenCreatorProfile(notif.senderUid)
                                        }
                                    } else null
                                )
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(accent)
                                        .border(1.5.dp, Color(0xFF0A0F18), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = notificationIcon(notif.type),
                                        contentDescription = notif.type.badgeLabel,
                                        tint = Color.Black,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!notif.read) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFE53935))
                                        )
                                    }
                                    Surface(
                                        color = accent.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = notif.type.badgeLabel.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = formatRelativeTime(notif.createdAtMs),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    text = notif.title.ifBlank { notif.type.badgeLabel },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (notif.read) FontWeight.SemiBold else FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (notif.body.isNotBlank()) {
                                    Text(
                                        text = notif.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(
                                onClick = { deletingNotification = notif },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("notification_delete_${notif.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Notification",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deletingNotification?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Notification?",
            message = "Remove \"${target.title.ifBlank { target.type.badgeLabel }}\" from your inbox?",
            onConfirm = {
                onDeleteNotification(target.id)
                deletingNotification = null
            },
            onDismiss = { deletingNotification = null }
        )
    }
}
