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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudUserInfo
import com.example.cloud.WorkshopLayoutItem
import com.example.model.BindingDomain
import com.example.model.ControllerProfile
import com.example.model.GameGenre
import com.example.model.LocalNexusStrings
import com.example.model.ProfileTemplate
import com.example.ui.CloudSaveUiState
import com.example.ui.ShareCodeUiState
import com.example.ui.components.CloudSaveCompactBanner
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.FullLayoutPreviewCanvas
import com.example.ui.components.FullscreenWorkshopLayoutPreviewDialog
import com.example.ui.components.PlatformFeatureCard
import com.example.ui.components.PlatformFeatureHeader
import com.example.ui.components.PlatformSegmentedTabs
import com.example.ui.components.ShareCodeExportDialog
import com.example.ui.components.ShareCodeImportDialog
import com.example.ui.components.TutorialTargetIds
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.components.tutorialTarget
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroViolet
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

@Composable
fun ProfilesScreen(
    profiles: List<ControllerProfile>,
    activeProfileId: String?,
    cloudUser: CloudUserInfo?,
    cloudSyncState: CloudSaveUiState,
    shareCodeState: ShareCodeUiState,
    workshopLayouts: List<WorkshopLayoutItem> = emptyList(),
    likedWorkshopLayoutIds: Set<String> = emptySet(),
    isLayoutWorkshopLoading: Boolean = false,
    isPublishingLayout: Boolean = false,
    onCloudSignIn: () -> Unit,
    onCloudSyncNow: () -> Unit,
    onCreateShareCode: (ControllerProfile) -> Unit,
    onImportByShareCode: (String) -> Unit,
    onDismissShareCode: () -> Unit,
    onSetActive: (String) -> Unit,
    onEditProfile: (String) -> Unit,
    onDuplicateProfile: (ControllerProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onCreateProfile: (name: String, gameTitle: String, genre: GameGenre, template: ProfileTemplate) -> Unit,
    onImportJsonClick: () -> Unit,
    onExportProfileClick: (ControllerProfile) -> Unit,
    onRefreshLayoutWorkshop: () -> Unit = {},
    onPublishLayoutToWorkshop: (ControllerProfile, String, () -> Unit) -> Unit = { _, _, _ -> },
    onDownloadWorkshopLayout: (WorkshopLayoutItem) -> Unit = {},
    onToggleLikeWorkshopLayout: (WorkshopLayoutItem) -> Unit = {},
    onUpdateWorkshopLayout: (WorkshopLayoutItem, String, String, GameGenre, String, ControllerProfile, () -> Unit) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteWorkshopLayout: (String) -> Unit = {},
    onOpenAuthorProfile: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalNexusStrings.current
    val palette = rememberPlatformFeaturePalette()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = My Layouts, 1 = Layout Workshop
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf<GameGenre?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showShareExportDialog by remember { mutableStateOf(false) }
    var showShareImportDialog by remember { mutableStateOf(false) }
    var uploadingProfile by remember { mutableStateOf<ControllerProfile?>(null) }
    var deletingProfile by remember { mutableStateOf<ControllerProfile?>(null) }
    var showUploadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(shareCodeState) {
        if (shareCodeState is ShareCodeUiState.Imported) {
            showShareImportDialog = false
            onDismissShareCode()
        }
    }

    val filtered = remember(profiles, searchQuery, selectedGenre) {
        profiles.filter { profile ->
            val matchesGenre = selectedGenre == null || profile.genre == selectedGenre
            val matchesQuery = searchQuery.isBlank() ||
                profile.name.contains(searchQuery, ignoreCase = true) ||
                profile.gameTitle.contains(searchQuery, ignoreCase = true)
            matchesGenre && matchesQuery
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.pageBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        val headerBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PlatformFeatureHeader(
                    title = strings.profilesTitle,
                    subtitle = if (activeTab == 0) strings.profilesSubtitle else "Browse, upload & download community layouts",
                    icon = if (activeTab == 0) Icons.Default.FolderCopy else Icons.Default.Storefront,
                    trailing = {
                        if (activeTab == 0) {
                            IconButton(
                                onClick = {
                                    onDismissShareCode()
                                    showShareImportDialog = true
                                },
                                modifier = Modifier.testTag("profiles_enter_share_code_button")
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = strings.shareCodeEnterButton,
                                    tint = palette.accent
                                )
                            }
                            IconButton(
                                onClick = onImportJsonClick,
                                modifier = Modifier.testTag("profiles_import_json_button")
                            ) {
                                Icon(
                                    Icons.Default.FileUpload,
                                    contentDescription = strings.profilesImport,
                                    tint = palette.textPrimary
                                )
                            }
                        }
                    }
                )

                PlatformSegmentedTabs(
                    tabs = listOf(
                        "My Layouts" to Icons.Default.FolderCopy,
                        "Layout Workshop" to Icons.Default.CloudUpload
                    ),
                    selectedIndex = activeTab,
                    onSelect = { tab ->
                        activeTab = tab
                        if (tab == 1 && cloudUser != null) {
                            onRefreshLayoutWorkshop()
                        }
                    },
                    testTagPrefix = "profiles_tab"
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
        ) {
            if (activeTab == 1) {
                LayoutWorkshopTabContent(
                    cloudUser = cloudUser,
                    localProfiles = profiles,
                    workshopLayouts = workshopLayouts,
                    likedIds = likedWorkshopLayoutIds,
                    isLoading = isLayoutWorkshopLoading,
                    isPublishing = isPublishingLayout,
                    onSignInClick = onCloudSignIn,
                    onRefresh = onRefreshLayoutWorkshop,
                    onOpenUploadPicker = {
                        uploadingProfile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.firstOrNull()
                        showUploadDialog = true
                    },
                    onDownloadLayout = onDownloadWorkshopLayout,
                    onToggleLike = onToggleLikeWorkshopLayout,
                    onUpdateLayout = onUpdateWorkshopLayout,
                    onDeleteLayout = onDeleteWorkshopLayout,
                    onOpenAuthorProfile = onOpenAuthorProfile,
                    topHeader = headerBlock
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "profiles_header_block") {
                        headerBlock()
                    }
                    item(key = "profiles_cloud_banner") {
                        CloudSaveCompactBanner(
                            user = cloudUser,
                            syncState = cloudSyncState,
                            onSignInClick = onCloudSignIn,
                            onSyncNowClick = onCloudSyncNow
                        )
                    }
                    item(key = "profiles_search_bar") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.profilesSearchHint) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = palette.pillShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profiles_search_input")
                        )
                    }
                    item(key = "profiles_genre_chips") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGenre == null,
                                    onClick = { selectedGenre = null },
                                    label = { Text(strings.commonAll) }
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

                    if (filtered.isEmpty()) {
                        item(key = "profiles_empty_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Gamepad,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = strings.profilesEmptyTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.profilesEmptySub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    } else {
                        val tutorialTargetProfileId = filtered.firstOrNull { it.id == activeProfileId }?.id
                            ?: filtered.firstOrNull()?.id
                        items(filtered, key = { it.id }) { profile ->
                            ProfileCard(
                                profile = profile,
                                isActive = profile.id == activeProfileId,
                                isTutorialEditTarget = profile.id == tutorialTargetProfileId,
                                canDelete = profiles.size > 1,
                                onSetActive = { onSetActive(profile.id) },
                                onEdit = { onEditProfile(profile.id) },
                                onUploadWorkshop = {
                                    if (cloudUser == null) {
                                        onCloudSignIn()
                                    } else {
                                        uploadingProfile = profile
                                        showUploadDialog = true
                                    }
                                },
                                onShareCode = {
                                    showShareExportDialog = true
                                    if (cloudUser != null) {
                                        onCreateShareCode(profile)
                                    }
                                },
                                onDuplicate = { onDuplicateProfile(profile) },
                                onExport = { onExportProfileClick(profile) },
                                onDelete = { deletingProfile = profile }
                            )
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                shape = palette.pillShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("create_profile_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create New Profile")
            }
        }
    }

    deletingProfile?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Layout Profile?",
            message = "Delete \"${target.name}\" (${target.controls.size} controls)? This cannot be undone.",
            onConfirm = {
                onDeleteProfile(target.id)
                deletingProfile = null
            },
            onDismiss = { deletingProfile = null }
        )
    }

    if (showCreateDialog) {
        CreateProfileDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, game, genre, template ->
                showCreateDialog = false
                onCreateProfile(name, game, genre, template)
            }
        )
    }

    if (showUploadDialog) {
        UploadLayoutToWorkshopDialog(
            localProfiles = profiles,
            initialProfile = uploadingProfile,
            isPublishing = isPublishingLayout,
            onDismiss = { showUploadDialog = false },
            onPublish = { chosen, desc ->
                onPublishLayoutToWorkshop(chosen, desc) {
                    showUploadDialog = false
                    activeTab = 1
                }
            }
        )
    }

    if (showShareExportDialog) {
        ShareCodeExportDialog(
            state = shareCodeState,
            isSignedIn = cloudUser != null,
            onSignInClick = {
                showShareExportDialog = false
                onDismissShareCode()
                onCloudSignIn()
            },
            onDismiss = {
                showShareExportDialog = false
                onDismissShareCode()
            }
        )
    }

    if (showShareImportDialog) {
        ShareCodeImportDialog(
            state = shareCodeState,
            isSignedIn = cloudUser != null,
            onSignInClick = {
                showShareImportDialog = false
                onDismissShareCode()
                onCloudSignIn()
            },
            onImportCode = onImportByShareCode,
            onDismiss = {
                showShareImportDialog = false
                onDismissShareCode()
            }
        )
    }
}

@Composable
private fun ProfileCard(
    profile: ControllerProfile,
    isActive: Boolean,
    isTutorialEditTarget: Boolean = false,
    canDelete: Boolean,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onUploadWorkshop: () -> Unit,
    onShareCode: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalNexusStrings.current
    val palette = rememberPlatformFeaturePalette()
    val gamepadCount = profile.controls.count {
        it.binding.domain == BindingDomain.CONTROLLER || it.binding.domain == BindingDomain.ANALOG_AXIS
    }
    val mouseCount = profile.controls.count { it.binding.domain == BindingDomain.MOUSE }
    val keyCount = profile.controls.count { it.binding.domain == BindingDomain.KEYBOARD }
    val comboCount = profile.controls.count { it.binding.domain == BindingDomain.COMBO }

    PlatformFeatureCard(
        highlighted = isActive,
        modifier = Modifier.testTag("profile_card_${profile.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isActive) {
                        Surface(
                            color = palette.accent.copy(alpha = 0.2f),
                            shape = palette.pillShape
                        ) {
                            Text(
                                text = strings.commonActive,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${profile.gameTitle} • ${profile.genre.displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row {
                IconButton(
                    onClick = onUploadWorkshop,
                    modifier = Modifier.testTag("upload_workshop_profile_${profile.id}")
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = "Upload to Layout Workshop",
                        tint = palette.accent
                    )
                }
                IconButton(
                    onClick = onShareCode,
                    modifier = Modifier.testTag("share_code_profile_${profile.id}")
                ) {
                    Icon(
                        Icons.Default.QrCode2,
                        contentDescription = strings.shareCodeAction,
                        tint = TacticalCyan
                    )
                }
                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("duplicate_profile_${profile.id}")
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "Duplicate Profile",
                        tint = palette.textSecondary
                    )
                }
                IconButton(
                    onClick = onExport,
                    modifier = Modifier.testTag("export_profile_${profile.id}")
                ) {
                    Icon(
                        Icons.Default.FileDownload,
                        contentDescription = "Export JSON",
                        tint = palette.textSecondary
                    )
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_profile_${profile.id}")
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = strings.commonDelete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        var showFullscreenPreview by remember(profile.id) { mutableStateOf(false) }
        val nonBgLayerCount = profile.resolvedLayers().count { !it.isBackgroundTouchpadLayer }.coerceAtLeast(1)

        // Full-width actual layout preview (tappable to expand fullscreen)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 8.8f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF0A0F18))
                .border(1.dp, palette.cardBorder, RoundedCornerShape(12.dp))
                .clickable { showFullscreenPreview = true }
                .testTag("profile_layout_preview_${profile.id}")
        ) {
            FullLayoutPreviewCanvas(
                profile = profile,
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
                        "${nonBgLayerCount}L • ${profile.controls.size} CTRL"
                    } else {
                        "${profile.controls.size} CTRL"
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TacticalCyan,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Surface(
                color = Color(0xCC0A0F18),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clickable { showFullscreenPreview = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Expand layout preview",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "PREVIEW",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isActive) {
                    OutlinedButton(
                        onClick = onSetActive,
                        shape = palette.pillShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("activate_profile_${profile.id}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.profilesArm)
                    }
                }
                Button(
                    onClick = onEdit,
                    shape = palette.pillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent.copy(alpha = 0.2f),
                        contentColor = palette.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .then(
                            if (isTutorialEditTarget) {
                                Modifier.tutorialTarget(TutorialTargetIds.PROFILE_EDIT_FIRST)
                            } else {
                                Modifier
                            }
                        )
                        .testTag("edit_profile_${profile.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.commonEdit, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (showFullscreenPreview) {
            FullscreenWorkshopLayoutPreviewDialog(
                title = profile.name,
                subtitle = "${profile.gameTitle} • ${profile.genre.displayName}",
                profile = profile,
                onDismiss = { showFullscreenPreview = false }
            )
        }
    }
}

@Composable
private fun CreateProfileDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, gameTitle: String, genre: GameGenre, template: ProfileTemplate) -> Unit
) {
    val strings = LocalNexusStrings.current
    var name by remember { mutableStateOf("") }
    var gameTitle by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(ProfileTemplate.PC_MOUSE_WASD) }
    var genre by remember { mutableStateOf(template.defaultGenre) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.profilesNewTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.profilesStarterTemplate, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProfileTemplate.entries) { entry ->
                        FilterChip(
                            selected = template == entry,
                            onClick = {
                                template = entry
                                genre = entry.defaultGenre
                            },
                            label = { Text(entry.title) }
                        )
                    }
                }
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.profilesNameLabel) },
                    placeholder = { Text(template.title) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_profile_name_input")
                )
                OutlinedTextField(
                    value = gameTitle,
                    onValueChange = { gameTitle = it },
                    label = { Text(strings.profilesTargetGameLabel) },
                    placeholder = { Text("e.g., Dead by Daylight / Roblox") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_profile_game_input")
                )
                Text(strings.profilesGenreTag, style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameGenre.entries) { entry ->
                        FilterChip(
                            selected = genre == entry,
                            onClick = { genre = entry },
                            label = { Text(entry.displayName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, gameTitle, genre, template) },
                modifier = Modifier.testTag("confirm_create_profile_button")
            ) {
                Text(strings.profilesCreateAndEdit)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.commonCancel)
            }
        }
    )
}
