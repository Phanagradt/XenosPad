package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudUserInfo
import com.example.cloud.FilterWorkshopItem
import com.example.cloud.FilterWorkshopRepository
import com.example.model.FilterEngineMode
import com.example.model.GameFilterState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.FullScreenImageViewerDialog
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import com.example.util.ButtonImageCodec
import kotlinx.coroutines.launch

@Composable
fun FilterWorkshopTabContent(
    cloudUser: CloudUserInfo?,
    filterState: GameFilterState,
    workshopPresets: List<FilterWorkshopItem>,
    likedIds: Set<String>,
    isLoading: Boolean,
    isPublishing: Boolean,
    onSignInClick: () -> Unit,
    onRefresh: () -> Unit,
    onPublishPreset: (
        name: String,
        gameTitle: String,
        description: String,
        engineMode: FilterEngineMode,
        presetPayload: String,
        effectTags: List<String>,
        previewImagesBase64: List<String>,
        onSuccess: () -> Unit
    ) -> Unit,
    onUpdatePreset: (
        existingItem: FilterWorkshopItem,
        name: String,
        gameTitle: String,
        description: String,
        engineMode: FilterEngineMode,
        presetPayload: String,
        effectTags: List<String>,
        previewImagesBase64: List<String>,
        onSuccess: () -> Unit
    ) -> Unit,
    onInstallPreset: (FilterWorkshopItem) -> Unit,
    onToggleLike: (FilterWorkshopItem) -> Unit,
    onDeletePreset: (String) -> Unit,
    onOpenAuthorProfile: (String) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, RESHADE, FREESTYLE, MINE
    var showUploadDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<FilterWorkshopItem?>(null) }
    var deletingItem by remember { mutableStateOf<FilterWorkshopItem?>(null) }
    var fullScreenPreview by remember { mutableStateOf<Triple<ImageBitmap, String, String>?>(null) }

    LaunchedEffect(cloudUser?.uid) {
        if (cloudUser != null && workshopPresets.isEmpty()) {
            onRefresh()
        }
    }

    val filteredItems = remember(workshopPresets, searchQuery, selectedFilter, cloudUser?.uid) {
        val q = searchQuery.trim().lowercase()
        workshopPresets.filter { item ->
            val engineOk = when (selectedFilter) {
                "RESHADE" -> item.engineMode == FilterEngineMode.RESHADE
                "FREESTYLE" -> item.engineMode == FilterEngineMode.GEFORCE_FREESTYLE
                "MINE" -> cloudUser?.uid != null && item.ownerId == cloudUser.uid
                else -> true
            }
            val queryOk = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.gameTitle.lowercase().contains(q) ||
                item.authorName.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.effectTags.any { it.lowercase().contains(q) }
            engineOk && queryOk
        }
    }

    if (cloudUser == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Filter & ReShade Workshop",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sign in with Google to browse community ReShade (.ini) and GeForce Freestyle presets with real gameplay screenshots, or publish your own!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onSignInClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("filter_workshop_signin_btn")
                    ) {
                        Text("Sign In with Google", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("filter_workshop_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Upload CTA Banner
        item(key = "filter_workshop_cta") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TacticalCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Publish Filter / ReShade",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Share your ReShade .ini or Freestyle preset. At least 1 preview screenshot is required before upload.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showUploadDialog = true },
                        enabled = !isPublishing,
                        colors = ButtonDefaults.buttonColors(containerColor = primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("filter_workshop_upload_btn")
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Search & Filter Bar
        item(key = "filter_workshop_search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search game, shader (.fx), or creator...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("filter_workshop_search_input")
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("filter_workshop_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh presets")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "ALL" to "All (${workshopPresets.size})",
                        "RESHADE" to "ReShade FX",
                        "FREESTYLE" to "GeForce Freestyle",
                        "MINE" to "My Uploads"
                    )
                    items(chips, key = { it.first }) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("filter_workshop_chip_$key")
                        )
                    }
                }
            }
        }

        when {
            isLoading && workshopPresets.isEmpty() -> {
                item(key = "filter_workshop_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            filteredItems.isEmpty() -> {
                item(key = "filter_workshop_empty") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (workshopPresets.isEmpty()) {
                                    "No community filter presets yet"
                                } else {
                                    "No presets match your search"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Upload your favorite ReShade .ini or GeForce Freestyle look with a preview screenshot to kick things off.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            else -> {
                items(filteredItems, key = { it.id }) { item ->
                    FilterWorkshopPresetCard(
                        item = item,
                        isOwner = item.ownerId == cloudUser.uid,
                        isLiked = item.id in likedIds,
                        onOpenFullScreen = { bmp, index ->
                            fullScreenPreview = Triple(
                                bmp,
                                item.name,
                                "${item.engineMode.displayName} • ${item.gameTitle} • Photo ${index + 1}/${item.previewImagesBase64.size}"
                            )
                        },
                        onInstall = { onInstallPreset(item) },
                        onToggleLike = { onToggleLike(item) },
                        onEdit = { editingItem = item },
                        onDelete = { deletingItem = item },
                        onOpenAuthorProfile = { onOpenAuthorProfile(item.ownerId) }
                    )
                }
            }
        }
    }

    if (showUploadDialog) {
        FilterPresetUploadDialog(
            filterState = filterState,
            existingItem = null,
            isSubmitting = isPublishing,
            onDismiss = { showUploadDialog = false },
            onSubmit = { name, game, desc, engine, payload, tags, images ->
                onPublishPreset(name, game, desc, engine, payload, tags, images) {
                    showUploadDialog = false
                }
            }
        )
    }

    editingItem?.let { target ->
        FilterPresetUploadDialog(
            filterState = filterState,
            existingItem = target,
            isSubmitting = isPublishing,
            onDismiss = { editingItem = null },
            onSubmit = { name, game, desc, engine, payload, tags, images ->
                onUpdatePreset(target, name, game, desc, engine, payload, tags, images) {
                    editingItem = null
                }
            }
        )
    }

    deletingItem?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Preset?",
            message = "Remove \"${target.name}\" from the Filter & ReShade Workshop? This cannot be undone.",
            onConfirm = {
                val id = target.id
                deletingItem = null
                onDeletePreset(id)
            },
            onDismiss = { deletingItem = null }
        )
    }

    fullScreenPreview?.let { (bmp, title, subtitle) ->
        FullScreenImageViewerDialog(
            imageBitmap = bmp,
            title = title,
            subtitle = subtitle,
            onDismiss = { fullScreenPreview = null }
        )
    }
}

@Composable
private fun FilterWorkshopPresetCard(
    item: FilterWorkshopItem,
    isOwner: Boolean,
    isLiked: Boolean,
    onOpenFullScreen: (ImageBitmap, Int) -> Unit,
    onInstall: () -> Unit,
    onToggleLike: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenAuthorProfile: () -> Unit
) {
    val isReshade = item.engineMode == FilterEngineMode.RESHADE
    val engineColor = if (isReshade) TacticalCyan else GeForceLime
    var currentImageIndex by remember(item.id, item.previewImagesBase64.size) { mutableIntStateOf(0) }
    val safeIndex = currentImageIndex.coerceIn(0, (item.previewImagesBase64.size - 1).coerceAtLeast(0))
    val currentBase64 = item.previewImagesBase64.getOrNull(safeIndex)
    val previewBitmap = remember(currentBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(currentBase64)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, engineColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("filter_workshop_card_${item.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Mandatory 16:9 Preview Image Showcase
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color(0xFF0A0E16))
                    .clickable(enabled = previewBitmap != null) {
                        previewBitmap?.let { onOpenFullScreen(it, safeIndex) }
                    }
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "${item.name} preview screenshot ${safeIndex + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = "Preview image",
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                // Subtle top & bottom gradients for badge legibility
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                            )
                        )
                )

                // Top-left engine badge
                Surface(
                    color = engineColor.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isReshade) Icons.Default.AutoFixHigh else Icons.Default.Tune,
                            contentDescription = null,
                            tint = Color(0xFF071018),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isReshade) "ReShade .ini" else "Freestyle",
                            color = Color(0xFF071018),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp
                        )
                    }
                }

                // Top-right game pill
                Surface(
                    color = Color(0xCC0B0E14),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = item.gameTitle,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                // Multi-image navigation arrows
                if (item.previewImagesBase64.size > 1) {
                    IconButton(
                        onClick = {
                            currentImageIndex = (safeIndex - 1 + item.previewImagesBase64.size) % item.previewImagesBase64.size
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 4.dp)
                    ) {
                        Surface(color = Color(0xAA0B0E14), shape = CircleShape) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous preview image",
                                tint = Color.White,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            currentImageIndex = (safeIndex + 1) % item.previewImagesBase64.size
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                    ) {
                        Surface(color = Color(0xAA0B0E14), shape = CircleShape) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next preview image",
                                tint = Color.White,
                                modifier = Modifier.padding(4.dp)
                            )
                        }
                    }
                }

                // Bottom-left photo counter + bottom-right fullscreen hint
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Color(0xCC0B0E14), shape = RoundedCornerShape(999.dp)) {
                        Text(
                            text = "${safeIndex + 1} / ${item.previewImagesBase64.size}",
                            color = Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    color = Color(0xAA0B0E14),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = "Zoom preview screenshot",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }

            // Card Content Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable(onClick = onOpenAuthorProfile)
                        ) {
                            CommunityAvatar(
                                avatarBase64 = item.authorAvatarBase64,
                                username = item.authorName,
                                size = 22.dp,
                                borderColor = engineColor
                            )
                            Text(
                                text = item.authorName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "• ${item.downloadsCount} installs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isOwner) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("filter_workshop_edit_${item.id}")
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Update preset",
                                    tint = TacticalCyan
                                )
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("filter_workshop_delete_${item.id}")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete preset",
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.effectTags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(item.effectTags) { tag ->
                            Surface(
                                color = engineColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.border(
                                    width = 1.dp,
                                    color = engineColor.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            ) {
                                Text(
                                    text = tag,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = engineColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = engineColor, contentColor = Color(0xFF071018)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("filter_workshop_install_${item.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isReshade) "Install & Apply .ini" else "Install & Apply Filter",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleLike,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("filter_workshop_like_${item.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike preset" else "Like preset",
                            tint = if (isLiked) MacroCoral else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(item.likesCount.toString(), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPresetUploadDialog(
    filterState: GameFilterState,
    existingItem: FilterWorkshopItem?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        gameTitle: String,
        description: String,
        engineMode: FilterEngineMode,
        presetPayload: String,
        effectTags: List<String>,
        previewImagesBase64: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = existingItem != null

    var engineMode by remember {
        mutableStateOf(existingItem?.engineMode ?: filterState.engineMode)
    }
    var selectedReshadePresetId by remember {
        mutableStateOf(filterState.reshade.activePreset.id)
    }
    var selectedFreestyleSlot by remember {
        mutableIntStateOf(if (filterState.activeSlot in 1..3) filterState.activeSlot else 1)
    }
    var keepExistingPayload by remember { mutableStateOf(isEditing) }

    val selectedReshadePreset = remember(filterState.reshade.presets, selectedReshadePresetId) {
        filterState.reshade.presets.firstOrNull { it.id == selectedReshadePresetId }
            ?: filterState.reshade.activePreset
    }
    val selectedFreestyleStyle = remember(filterState.styles, selectedFreestyleSlot) {
        filterState.styles.firstOrNull { it.slot == selectedFreestyleSlot }
            ?: filterState.styles.first()
    }

    var presetName by remember {
        mutableStateOf(
            existingItem?.name
                ?: if (engineMode == FilterEngineMode.RESHADE) {
                    selectedReshadePreset.name.removeSuffix(".ini")
                } else {
                    selectedFreestyleStyle.name
                }
        )
    }
    var gameTitle by remember { mutableStateOf(existingItem?.gameTitle ?: "All Games") }
    var description by remember { mutableStateOf(existingItem?.description ?: "") }
    var previewImagesBase64 by remember {
        mutableStateOf(existingItem?.previewImagesBase64 ?: emptyList())
    }
    var isEncodingImages by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf<String?>(null) }

    val remainingSlots = (FilterWorkshopRepository.MAX_PREVIEW_IMAGES - previewImagesBase64.size).coerceAtLeast(0)

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(FilterWorkshopRepository.MAX_PREVIEW_IMAGES)
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            isEncodingImages = true
            imageError = null
            val added = mutableListOf<String>()
            val slotsLeft = (FilterWorkshopRepository.MAX_PREVIEW_IMAGES - previewImagesBase64.size).coerceAtLeast(0)
            for (uri in uris.take(slotsLeft)) {
                val res = FilterWorkshopRepository.encodePreviewUriToBase64(context, uri)
                res.onSuccess { b64 -> added += b64 }
                    .onFailure { err -> imageError = err.message ?: "Failed to process image" }
            }
            if (added.isNotEmpty()) {
                previewImagesBase64 = (previewImagesBase64 + added).take(FilterWorkshopRepository.MAX_PREVIEW_IMAGES)
            }
            isEncodingImages = false
        }
    }

    val canSubmit = !isSubmitting &&
        !isEncodingImages &&
        presetName.trim().isNotEmpty() &&
        gameTitle.trim().isNotEmpty() &&
        previewImagesBase64.isNotEmpty()

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = if (isEditing) "Update Workshop Preset" else "Upload Filter / ReShade Preset",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Engine Mode Switcher
                Text(
                    text = "Preset Engine",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = engineMode == FilterEngineMode.RESHADE,
                        onClick = {
                            engineMode = FilterEngineMode.RESHADE
                            keepExistingPayload = false
                        },
                        label = { Text("ReShade FX (.ini)") },
                        modifier = Modifier.testTag("upload_filter_engine_reshade")
                    )
                    FilterChip(
                        selected = engineMode == FilterEngineMode.GEFORCE_FREESTYLE,
                        onClick = {
                            engineMode = FilterEngineMode.GEFORCE_FREESTYLE
                            keepExistingPayload = false
                        },
                        label = { Text("GeForce Freestyle") },
                        modifier = Modifier.testTag("upload_filter_engine_freestyle")
                    )
                }

                // Local source preset selector
                if (isEditing && existingItem != null && engineMode == existingItem.engineMode) {
                    FilterChip(
                        selected = keepExistingPayload,
                        onClick = { keepExistingPayload = !keepExistingPayload },
                        label = {
                            Text(
                                if (keepExistingPayload) {
                                    "Keeping current shader config (tap to replace)"
                                } else {
                                    "Replacing config with local preset below"
                                },
                                fontSize = 12.sp
                            )
                        }
                    )
                }

                if (!keepExistingPayload) {
                    if (engineMode == FilterEngineMode.RESHADE) {
                        Text(
                            text = "Select Local ReShade Preset",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filterState.reshade.presets, key = { it.id }) { p ->
                                FilterChip(
                                    selected = p.id == selectedReshadePreset.id,
                                    onClick = {
                                        selectedReshadePresetId = p.id
                                        if (!isEditing) presetName = p.name.removeSuffix(".ini")
                                    },
                                    label = { Text("${p.name} (${p.enabledEffects.size} fx)", fontSize = 11.sp) }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Select GeForce Freestyle Slot",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filterState.styles, key = { it.slot }) { s ->
                                FilterChip(
                                    selected = s.slot == selectedFreestyleStyle.slot,
                                    onClick = {
                                        selectedFreestyleSlot = s.slot
                                        if (!isEditing) presetName = s.name
                                    },
                                    label = { Text("Slot ${s.slot}: ${s.name}", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it.take(80) },
                    label = { Text("Preset Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_filter_name_input")
                )

                OutlinedTextField(
                    value = gameTitle,
                    onValueChange = { gameTitle = it.take(100) },
                    label = { Text("Game Title *") },
                    placeholder = { Text("e.g., Cyberpunk 2077, Fortnite, All Games") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_filter_game_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(400) },
                    label = { Text("Description & Notes") },
                    placeholder = { Text("Describe lighting, sharpness, FPS impact, or recommended brightness...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_filter_desc_input")
                )

                // MANDATORY Preview Images Picker Card
                val hasPreviews = previewImagesBase64.isNotEmpty()
                Surface(
                    color = if (hasPreviews) {
                        GeForceLime.copy(alpha = 0.08f)
                    } else {
                        TurboAmber.copy(alpha = 0.10f)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (hasPreviews) GeForceLime.copy(alpha = 0.55f) else TurboAmber.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (hasPreviews) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (hasPreviews) GeForceLime else TurboAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Preview Screenshots (${previewImagesBase64.size}/${FilterWorkshopRepository.MAX_PREVIEW_IMAGES}) • Required",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (hasPreviews) GeForceLime else TurboAmber
                            )
                        }

                        Text(
                            text = "Add 1 to 3 in-game screenshots (e.g., Before/After or live gameplay) so players can see how this preset looks before installing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (previewImagesBase64.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(previewImagesBase64) { idx, b64 ->
                                    val bmp = remember(b64) { ButtonImageCodec.decodeBase64ToImageBitmap(b64) }
                                    Box(
                                        modifier = Modifier
                                            .width(124.dp)
                                            .height(74.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0D111A))
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    ) {
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = "Selected preview ${idx + 1}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                previewImagesBase64 = previewImagesBase64.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .testTag("upload_filter_remove_preview_$idx")
                                        ) {
                                            Surface(color = Color(0xCC000000), shape = CircleShape) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove preview image",
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .padding(3.dp)
                                                        .size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (imageError != null) {
                            Text(
                                text = imageError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                multiPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = remainingSlots > 0 && !isEncodingImages && !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("upload_filter_pick_preview_btn")
                        ) {
                            if (isEncodingImages) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Compressing image...")
                            } else {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (previewImagesBase64.isEmpty()) {
                                        "Add Preview Screenshot (Required)"
                                    } else if (remainingSlots > 0) {
                                        "Add Another Screenshot ($remainingSlots left)"
                                    } else {
                                        "Maximum 3 Screenshots Added"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val (payload, tags) = if (keepExistingPayload && existingItem != null) {
                        existingItem.presetPayload to existingItem.effectTags
                    } else if (engineMode == FilterEngineMode.RESHADE) {
                        FilterWorkshopRepository.encodeReshadePayload(selectedReshadePreset) to
                            FilterWorkshopRepository.extractReshadeEffectTags(selectedReshadePreset)
                    } else {
                        FilterWorkshopRepository.encodeFreestylePayload(selectedFreestyleStyle) to
                            FilterWorkshopRepository.extractFreestyleEffectTags(selectedFreestyleStyle)
                    }
                    onSubmit(
                        presetName.trim(),
                        gameTitle.trim(),
                        description.trim(),
                        engineMode,
                        payload,
                        tags,
                        previewImagesBase64
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("upload_filter_submit_btn")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (isEditing) "Save Update" else "Publish Preset", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
