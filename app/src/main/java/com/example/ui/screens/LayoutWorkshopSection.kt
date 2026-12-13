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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudUserInfo
import com.example.cloud.LayoutWorkshopRepository
import com.example.cloud.WorkshopLayoutItem
import com.example.model.BindingDomain
import com.example.model.ControllerProfile
import com.example.model.GameGenre
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.FullLayoutPreviewCanvas
import com.example.ui.components.PlatformFeatureCard
import com.example.ui.components.WorkshopLayoutDetailSheet
import com.example.ui.components.WorkshopLayoutTestDialog
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

@Composable
internal fun LayoutWorkshopTabContent(
    cloudUser: CloudUserInfo?,
    localProfiles: List<ControllerProfile>,
    workshopLayouts: List<WorkshopLayoutItem>,
    likedIds: Set<String>,
    isLoading: Boolean,
    isPublishing: Boolean,
    onSignInClick: () -> Unit,
    onRefresh: () -> Unit,
    onOpenUploadPicker: () -> Unit,
    onDownloadLayout: (WorkshopLayoutItem) -> Unit,
    onToggleLike: (WorkshopLayoutItem) -> Unit,
    onDeleteLayout: (String) -> Unit,
    onUpdateLayout: (WorkshopLayoutItem, String, String, GameGenre, String, ControllerProfile, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onOpenAuthorProfile: (String) -> Unit = {},
    topHeader: (@Composable () -> Unit)? = null
) {
    val palette = rememberPlatformFeaturePalette()
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<GameGenre?>(null) }
    var inspectingLayout by remember { mutableStateOf<WorkshopLayoutItem?>(null) }
    var testingLayout by remember { mutableStateOf<WorkshopLayoutItem?>(null) }
    var deletingLayout by remember { mutableStateOf<WorkshopLayoutItem?>(null) }
    var updatingLayout by remember { mutableStateOf<WorkshopLayoutItem?>(null) }

    LaunchedEffect(cloudUser?.uid) {
        if (cloudUser != null && workshopLayouts.isEmpty()) {
            onRefresh()
        }
    }

    if (cloudUser == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (topHeader != null) {
                item(key = "layout_ws_top_header_signedout") { topHeader() }
            }
            item(key = "layout_ws_signin_card") {
                PlatformFeatureCard(highlighted = true) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Community Layout Workshop",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Sign in with Google to browse touch layouts built by other players, view full details, download them in one tap, and upload your own custom layouts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = palette.pillShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("layout_workshop_signin_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    val filtered = remember(workshopLayouts, searchQuery, selectedGenre) {
        workshopLayouts.filter { item ->
            val matchesGenre = selectedGenre == null || item.genre == selectedGenre
            val matchesQuery = searchQuery.isBlank() ||
                item.name.contains(searchQuery, ignoreCase = true) ||
                item.gameTitle.contains(searchQuery, ignoreCase = true) ||
                item.authorName.contains(searchQuery, ignoreCase = true) ||
                item.description.contains(searchQuery, ignoreCase = true)
            matchesGenre && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (topHeader != null) {
            item(key = "layout_ws_top_header") {
                topHeader()
            }
        }

        item(key = "layout_ws_actions_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenUploadPicker,
                    enabled = localProfiles.isNotEmpty() && !isPublishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = palette.pillShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("layout_workshop_upload_button")
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.onAccent
                        )
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Upload My Layout", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    shape = palette.pillShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("layout_workshop_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Workshop", modifier = Modifier.size(18.dp))
                }
            }
        }

        item(key = "layout_ws_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search game, layout name, or creator...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = palette.pillShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("layout_workshop_search_input")
            )
        }

        item(key = "layout_ws_genres") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedGenre == null,
                        onClick = { selectedGenre = null },
                        label = { Text("All") }
                    )
                }
                items(GameGenre.entries) { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
                        label = { Text(genre.displayName) }
                    )
                }
            }
        }

        when {
            isLoading && workshopLayouts.isEmpty() -> {
                item(key = "layout_ws_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
            }
            filtered.isEmpty() -> {
                item(key = "layout_ws_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (workshopLayouts.isEmpty()) "No community layouts yet" else "No layouts match your search",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Be the first to upload a layout so other players can download and play with it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
            else -> {
                items(filtered, key = { it.id }) { item ->
                    WorkshopLayoutCard(
                        item = item,
                        isLiked = item.id in likedIds,
                        isOwner = item.ownerId == cloudUser.uid,
                        onViewDetails = { inspectingLayout = item },
                        onTest = { testingLayout = item },
                        onOpenAuthorProfile = {
                            if (item.ownerId.isNotBlank()) onOpenAuthorProfile(item.ownerId)
                        },
                        onDownload = { onDownloadLayout(item) },
                        onToggleLike = { onToggleLike(item) },
                        onUpdate = { updatingLayout = item },
                        onDelete = { deletingLayout = item }
                    )
                }
            }
        }
    }

    inspectingLayout?.let { selected ->
        val liveItem = workshopLayouts.firstOrNull { it.id == selected.id } ?: selected
        WorkshopLayoutDetailSheet(
            item = liveItem,
            isLiked = liveItem.id in likedIds,
            isOwner = liveItem.ownerId == cloudUser.uid,
            onDismiss = { inspectingLayout = null },
            onTest = {
                inspectingLayout = null
                testingLayout = liveItem
            },
            onDownload = {
                onDownloadLayout(liveItem)
                inspectingLayout = null
            },
            onToggleLike = { onToggleLike(liveItem) },
            onDelete = { deletingLayout = liveItem },
            onOpenAuthorProfile = { uid ->
                inspectingLayout = null
                onOpenAuthorProfile(uid)
            },
            onUpdate = {
                inspectingLayout = null
                updatingLayout = liveItem
            }
        )
    }

    testingLayout?.let { selected ->
        val liveItem = workshopLayouts.firstOrNull { it.id == selected.id } ?: selected
        WorkshopLayoutTestDialog(
            item = liveItem,
            onDismiss = { testingLayout = null },
            onDownloadAndActivate = {
                onDownloadLayout(liveItem)
                testingLayout = null
            }
        )
    }

    updatingLayout?.let { target ->
        val liveTarget = workshopLayouts.firstOrNull { it.id == target.id } ?: target
        UpdateWorkshopLayoutDialog(
            item = liveTarget,
            localProfiles = localProfiles,
            isPublishing = isPublishing,
            onDismiss = { updatingLayout = null },
            onSaveUpdate = { name, gameTitle, genre, description, sourceProfile ->
                onUpdateLayout(liveTarget, name, gameTitle, genre, description, sourceProfile) {
                    updatingLayout = null
                }
            }
        )
    }

    deletingLayout?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Workshop Layout?",
            message = "Remove \"${target.name}\" from the Layout Workshop? This cannot be undone.",
            onConfirm = {
                onDeleteLayout(target.id)
                if (inspectingLayout?.id == target.id) inspectingLayout = null
                if (testingLayout?.id == target.id) testingLayout = null
                if (updatingLayout?.id == target.id) updatingLayout = null
                deletingLayout = null
            },
            onDismiss = { deletingLayout = null }
        )
    }
}

@Composable
private fun WorkshopLayoutCard(
    item: WorkshopLayoutItem,
    isLiked: Boolean,
    isOwner: Boolean,
    onViewDetails: () -> Unit,
    onTest: () -> Unit,
    onOpenAuthorProfile: () -> Unit,
    onDownload: () -> Unit,
    onToggleLike: () -> Unit,
    onUpdate: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    val gamepadCount = item.profile.controls.count {
        it.binding.domain == BindingDomain.CONTROLLER || it.binding.domain == BindingDomain.ANALOG_AXIS
    }
    val mouseCount = item.profile.controls.count { it.binding.domain == BindingDomain.MOUSE }
    val keyCount = item.profile.controls.count { it.binding.domain == BindingDomain.KEYBOARD }
    val comboCount = item.profile.controls.count { it.binding.domain == BindingDomain.COMBO }

    PlatformFeatureCard(
        modifier = Modifier
            .clickable(onClick = onViewDetails)
            .testTag("workshop_layout_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CommunityAvatar(
                avatarBase64 = item.authorAvatarBase64,
                username = item.authorName,
                size = 38.dp,
                onClick = if (item.ownerId.isNotBlank()) onOpenAuthorProfile else null
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.gameTitle} • ${item.genre.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "by ${item.authorName} • ${item.profile.controls.size} controls",
                    fontSize = 11.sp,
                    color = TacticalCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = item.ownerId.isNotBlank()) {
                        onOpenAuthorProfile()
                    }
                )
            }
            if (isOwner) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onUpdate,
                        modifier = Modifier.testTag("update_workshop_layout_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Update uploaded layout",
                            tint = TacticalCyan
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_workshop_layout_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete uploaded layout",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (item.description.isNotBlank()) {
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Full-width actual layout preview (renders real buttons, sticks, icons, shapes, and active layers)
        val nonBgLayerCount = item.profile.resolvedLayers().count { !it.isBackgroundTouchpadLayer }.coerceAtLeast(1)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 8.8f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0A0F18))
                .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
        ) {
            FullLayoutPreviewCanvas(
                profile = item.profile,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color(0xCC0A0F18),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = if (nonBgLayerCount > 1) {
                        "${nonBgLayerCount}L • ${item.profile.controls.size} CTRL"
                    } else {
                        "${item.profile.controls.size} CTRL"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (gamepadCount > 0) item { StatBadge("$gamepadCount PAD", palette.accent) }
                if (mouseCount > 0) item { StatBadge("$mouseCount MSE", TurboAmber) }
                if (keyCount > 0) item { StatBadge("$keyCount KEY", TacticalCyan) }
                if (comboCount > 0) item { StatBadge("$comboCount MACRO", MacroViolet) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onTest,
                    shape = palette.pillShape,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("test_workshop_layout_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Test layout before downloading",
                        tint = TacticalCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("Test", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TacticalCyan, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onViewDetails,
                    shape = palette.pillShape,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("view_workshop_layout_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "View details",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("View", fontSize = 12.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onToggleLike,
                    shape = palette.pillShape,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("like_workshop_layout_${item.id}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like layout",
                        tint = if (isLiked) MacroCoral else palette.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${item.likesCount}",
                        color = palette.textPrimary,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = palette.pillShape,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("download_workshop_layout_${item.id}")
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${item.downloadsCount}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun UpdateWorkshopLayoutDialog(
    item: WorkshopLayoutItem,
    localProfiles: List<ControllerProfile>,
    isPublishing: Boolean,
    onDismiss: () -> Unit,
    onSaveUpdate: (
        name: String,
        gameTitle: String,
        genre: GameGenre,
        description: String,
        sourceProfile: ControllerProfile
    ) -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    var name by remember(item.id) { mutableStateOf(item.name) }
    var gameTitle by remember(item.id) { mutableStateOf(item.gameTitle) }
    var selectedGenre by remember(item.id) { mutableStateOf(item.genre) }
    var description by remember(item.id) { mutableStateOf(item.description) }
    // null = keep currently uploaded controls; non-null = replace with chosen local layout's controls/settings
    var selectedLocalProfileId by remember(item.id) { mutableStateOf<String?>(null) }

    val selectedLocalProfile = remember(selectedLocalProfileId, localProfiles) {
        localProfiles.firstOrNull { it.id == selectedLocalProfileId }
    }
    val effectiveSourceProfile = selectedLocalProfile ?: item.profile

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        title = { Text("Update Uploaded Layout") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Update button layout from one of your saved profiles, or keep the current uploaded controls:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "keep_current_controls") {
                        val active = selectedLocalProfileId == null
                        Surface(
                            shape = palette.pillShape,
                            color = if (active) palette.accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(palette.pillShape)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) palette.accent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = palette.pillShape
                                )
                                .clickable { selectedLocalProfileId = null }
                                .testTag("update_layout_keep_current_controls")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Keep Current Controls",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${item.profile.controls.size} uploaded controls",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    items(localProfiles, key = { it.id }) { p ->
                        val active = selectedLocalProfileId == p.id
                        Surface(
                            shape = palette.pillShape,
                            color = if (active) palette.accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(palette.pillShape)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) palette.accent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = palette.pillShape
                                )
                                .clickable { selectedLocalProfileId = p.id }
                                .testTag("update_layout_source_${p.id}")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${p.gameTitle} • ${p.controls.size} controls",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A0F18))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                ) {
                    FullLayoutPreviewCanvas(profile = effectiveSourceProfile, modifier = Modifier.fillMaxSize())
                }

                if (effectiveSourceProfile.controls.size > LayoutWorkshopRepository.MAX_WORKSHOP_CONTROLS) {
                    Text(
                        text = "Workshop layouts support up to ${LayoutWorkshopRepository.MAX_WORKSHOP_CONTROLS} controls; extra controls will be trimmed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TurboAmber
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Layout Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workshop_update_name_input")
                )

                OutlinedTextField(
                    value = gameTitle,
                    onValueChange = { if (it.length <= 100) gameTitle = it },
                    label = { Text("Game Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workshop_update_game_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameGenre.entries, key = { it.name }) { genre ->
                        FilterChip(
                            selected = selectedGenre == genre,
                            onClick = { selectedGenre = genre },
                            label = { Text(genre.displayName, fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 400) description = it },
                    label = { Text("Notes / Changelog (optional)") },
                    placeholder = { Text("e.g., Adjusted trigger positions and added gyro toggle") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workshop_update_description_input")
                )

                Text(
                    text = "Existing likes (${item.likesCount}) and downloads (${item.downloadsCount}) will be preserved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveUpdate(name, gameTitle, selectedGenre, description, effectiveSourceProfile)
                },
                enabled = name.isNotBlank() && gameTitle.isNotBlank() && !isPublishing,
                modifier = Modifier.testTag("confirm_update_layout_workshop_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("Save Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPublishing) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun UploadLayoutToWorkshopDialog(
    localProfiles: List<ControllerProfile>,
    initialProfile: ControllerProfile?,
    isPublishing: Boolean,
    onDismiss: () -> Unit,
    onPublish: (ControllerProfile, String) -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    var selectedProfile by remember(initialProfile, localProfiles) {
        mutableStateOf(initialProfile ?: localProfiles.firstOrNull())
    }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        title = { Text("Upload to Layout Workshop") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose a layout to share with the community:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(localProfiles, key = { it.id }) { p ->
                        val active = selectedProfile?.id == p.id
                        Surface(
                            shape = palette.pillShape,
                            color = if (active) palette.accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(palette.pillShape)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) palette.accent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = palette.pillShape
                                )
                                .clickable { selectedProfile = p }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${p.gameTitle} • ${p.controls.size} controls",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                selectedProfile?.let { chosen ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A0F18))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                    ) {
                        FullLayoutPreviewCanvas(profile = chosen, modifier = Modifier.fillMaxSize())
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 360) description = it },
                    label = { Text("Notes / Tips (optional)") },
                    placeholder = { Text("e.g., 4-finger claw setup for GeForce NOW & Xbox Cloud") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workshop_upload_description_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedProfile?.let { onPublish(it, description) }
                },
                enabled = selectedProfile != null && !isPublishing,
                modifier = Modifier.testTag("confirm_upload_layout_workshop_button")
            ) {
                if (isPublishing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("Upload Layout")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPublishing) {
                Text("Cancel")
            }
        }
    )
}
