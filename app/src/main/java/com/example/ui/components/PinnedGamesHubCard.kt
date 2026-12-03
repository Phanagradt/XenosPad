package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.ControlAccent
import com.example.model.ControllerProfile
import com.example.model.CustomAssetStorage
import com.example.model.GameFilterState
import com.example.model.GfnRegionPreset
import androidx.compose.material.icons.filled.Palette
import com.example.model.ButtonThemePreset
import com.example.model.PinnedGame
import com.example.model.PinnedGamePlatform
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TacticalCyan
import com.example.webplayer.GameCatalogSearchEngine
import com.example.webplayer.GameSearchCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

val LocalAvailableButtonThemes = androidx.compose.runtime.compositionLocalOf<List<ButtonThemePreset>> { emptyList() }

/**
 * Cockpit "Pinned Games" Quick-Launch Hub.
 * Each pinned game automatically switches to its linked Control Layout,
 * Button Theme, Freestyle Filter slot, and Region Bypass, then directly launches GeForce NOW,
 * Xbox Cloud (xCloud), or Steam Link.
 */
@Composable
fun PinnedGamesHubCard(
    pinnedGames: List<PinnedGame>,
    profiles: List<ControllerProfile>,
    activeProfileId: String? = null,
    filterState: GameFilterState,
    defaultRegion: GfnRegionPreset,
    buttonThemes: List<ButtonThemePreset> = LocalAvailableButtonThemes.current,
    onLaunchPinnedGame: (PinnedGame) -> Unit,
    onSavePinnedGame: (PinnedGame) -> Unit,
    onDeletePinnedGame: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    var editingGame by remember { mutableStateOf<PinnedGame?>(null) }
    var deletingGame by remember { mutableStateOf<PinnedGame?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
            .testTag("cockpit_pinned_games_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = primary.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "PINNED GAMES HUB",
                            style = MaterialTheme.typography.labelMedium,
                            color = primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Search any game • Launch on GeForce NOW, xCloud, or Steam Link",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showCreateDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("cockpit_add_pinned_game_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pin Game", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (pinnedGames.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCreateDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = TacticalCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pin your favorite games — no URLs needed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Search a game by name, choose GeForce NOW, Xbox Cloud, or Steam Link, and launch in 1 tap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(pinnedGames, key = { it.id }) { game ->
                        val linkedProfile = profiles.firstOrNull { it.id == game.profileId }
                        val linkedThemeName = buttonThemes.firstOrNull { it.id == game.buttonThemeId }?.name
                        val filterLabel = when (game.filterSlot) {
                            in 1..3 -> filterState.styles.getOrNull(game.filterSlot - 1)?.name
                                ?: "Style ${game.filterSlot}"
                            else -> "Filter Off"
                        }
                        PinnedGameCardItem(
                            game = game,
                            profileName = linkedProfile?.name ?: "Default Layout",
                            filterLabel = filterLabel,
                            buttonThemeName = linkedThemeName,
                            onPlay = { onLaunchPinnedGame(game) },
                            onEdit = { editingGame = game }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PinnedGameEditorDialog(
            existing = null,
            profiles = profiles,
            filterState = filterState,
            defaultRegion = defaultRegion,
            buttonThemes = buttonThemes,
            onDismiss = { showCreateDialog = false },
            onSave = { saved ->
                onSavePinnedGame(saved)
                showCreateDialog = false
            },
            onDelete = null
        )
    }

    editingGame?.let { target ->
        PinnedGameEditorDialog(
            existing = target,
            profiles = profiles,
            filterState = filterState,
            defaultRegion = defaultRegion,
            buttonThemes = buttonThemes,
            onDismiss = { editingGame = null },
            onSave = { saved ->
                onSavePinnedGame(saved)
                editingGame = null
            },
            onDelete = {
                deletingGame = target
            }
        )
    }

    deletingGame?.let { target ->
        ConfirmDeleteDialog(
            title = "Remove Pinned Game?",
            message = "Unpin \"${target.title}\" from your launcher?",
            confirmLabel = "Remove",
            onConfirm = {
                onDeletePinnedGame(target.id)
                if (editingGame?.id == target.id) editingGame = null
                deletingGame = null
            },
            onDismiss = { deletingGame = null }
        )
    }
}

@Composable
private fun PinnedGameCardItem(
    game: PinnedGame,
    profileName: String,
    filterLabel: String,
    buttonThemeName: String? = null,
    onPlay: () -> Unit,
    onEdit: () -> Unit
) {
    val platformAccent = Color(game.platform.accentHex)
    val accent = if (game.accentHex != ControlAccent.LIME.hex) Color(game.accentHex) else platformAccent
    val badgeLetter = game.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .width(236.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .testTag("pinned_game_card_${game.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Landscape cover banner header + 1:1 game logo badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.28f),
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        )
                    )
            ) {
                if (game.resolvedBannerModel() != null) {
                    PinnedGameBannerArt(
                        game = game,
                        showBottomScrim = true,
                        modifier = Modifier.matchParentSize()
                    )
                }

                // Platform pill top-left
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .border(1.dp, platformAccent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = platformIcon(game.platform),
                            contentDescription = null,
                            tint = platformAccent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = game.platform.shortLabel.uppercase(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                // Edit icon top-right
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .testTag("edit_pinned_game_${game.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit pinned game",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }

                // 1:1 Game Logo + Title along bottom of landscape banner
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0D1117))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (game.resolvedLogoModel() != null) {
                            PinnedGameLogoArt(
                                game = game,
                                logoPadding = 3.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = badgeLetter,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        }
                    }
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PinnedSpecRow(
                        icon = Icons.Default.Gamepad,
                        text = profileName,
                        tint = accent
                    )
                    if (!buttonThemeName.isNullOrBlank()) {
                        PinnedSpecRow(
                            icon = Icons.Default.Palette,
                            text = "Theme: $buttonThemeName",
                            tint = Color(0xFFB388FF)
                        )
                    }
                    if (game.platform != PinnedGamePlatform.STEAM_LINK) {
                        PinnedSpecRow(
                            icon = Icons.Default.FilterVintage,
                            text = filterLabel,
                            tint = TacticalCyan
                        )
                        PinnedSpecRow(
                            icon = Icons.Default.Public,
                            text = if (game.regionPreset.isEnabled) {
                                "Region: ${game.regionPreset.shortCode}"
                            } else {
                                "Local Region"
                            },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        PinnedSpecRow(
                            icon = Icons.Default.Computer,
                            text = "Touch Overlay + Steam Link",
                            tint = platformAccent
                        )
                    }
                }

                Button(
                    onClick = onPlay,
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = platformAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("play_pinned_game_${game.id}")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Play on ${game.platform.shortLabel}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun platformIcon(platform: PinnedGamePlatform): ImageVector = when (platform) {
    PinnedGamePlatform.GEFORCE_NOW -> Icons.Default.CloudQueue
    PinnedGamePlatform.XBOX_CLOUD -> Icons.Default.SportsEsports
    PinnedGamePlatform.STEAM_LINK -> Icons.Default.Computer
}

@Composable
private fun PinnedSpecRow(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean 2-step Pinned Game Picker & Editor Dialog:
 * Step 1: Search any game by name (live Steam Store search + curated cloud hits) — zero URL pasting!
 * Step 2: Choose which platform to play on (GeForce NOW, Xbox Cloud / xCloud, or Steam Link)
 *         plus optional control layout, visual filter, and region.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinnedGameEditorDialog(
    existing: PinnedGame?,
    profiles: List<ControllerProfile>,
    filterState: GameFilterState,
    defaultRegion: GfnRegionPreset,
    buttonThemes: List<ButtonThemePreset> = LocalAvailableButtonThemes.current,
    onDismiss: () -> Unit,
    onSave: (PinnedGame) -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = existing != null
    val draftGameId = remember(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    // Step 0 = Search & Pick Game, Step 1 = Choose Platform, Custom Artwork & Settings
    var step by remember { mutableIntStateOf(if (isEditing) 1 else 0) }
    var searchQuery by remember { mutableStateOf(existing?.title ?: "") }
    var searchResults by remember { mutableStateOf(GameCatalogSearchEngine.popularDefaults()) }
    var isSearching by remember { mutableStateOf(false) }

    var selectedTitle by remember { mutableStateOf(existing?.title ?: "") }
    var selectedCoverUrl by remember { mutableStateOf(existing?.coverImageUrl ?: "") }
    var selectedLogoUrl by remember { mutableStateOf(existing?.logoImageUrl ?: "") }
    var customLogoPath by remember { mutableStateOf(existing?.customLogoPath ?: "") }
    var customBannerPath by remember { mutableStateOf(existing?.customBannerPath ?: "") }
    var isSavingArt by remember { mutableStateOf(false) }

    var selectedPlatform by remember {
        mutableStateOf(existing?.platform ?: PinnedGamePlatform.GEFORCE_NOW)
    }
    var selectedProfileId by remember {
        mutableStateOf(existing?.profileId ?: profiles.firstOrNull { it.isActive }?.id ?: profiles.firstOrNull()?.id.orEmpty())
    }
    var selectedButtonThemeId by remember { mutableStateOf(existing?.buttonThemeId ?: "") }
    var selectedFilterSlot by remember { mutableIntStateOf(existing?.filterSlot ?: filterState.activeSlot) }
    var selectedRegion by remember { mutableStateOf(existing?.regionPreset ?: defaultRegion) }
    var selectedAccentHex by remember { mutableLongStateOf(existing?.accentHex ?: selectedPlatform.accentHex) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isSavingArt = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    CustomAssetStorage.savePinnedGameLogoFromUri(context, draftGameId, uri)
                }
                isSavingArt = false
                result.onSuccess { savedPath ->
                    customLogoPath = savedPath
                    Toast.makeText(context, "Custom 1:1 Logo uploaded", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Failed to load logo image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isSavingArt = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    CustomAssetStorage.savePinnedGameBannerFromUri(context, draftGameId, uri)
                }
                isSavingArt = false
                result.onSuccess { savedPath ->
                    customBannerPath = savedPath
                    Toast.makeText(context, "Custom Landscape Banner uploaded", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Failed to load banner image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(searchQuery, step) {
        if (step != 0) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            searchResults = GameCatalogSearchEngine.popularDefaults()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(260L)
        searchResults = GameCatalogSearchEngine.searchGames(q)
        isSearching = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (step == 1 && !isEditing) {
                    IconButton(
                        onClick = { step = 0 },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to game search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = if (step == 0) Icons.Default.Search else Icons.Default.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = when {
                            isEditing -> "Edit Pinned Game"
                            step == 0 -> "Pin a Game"
                            else -> "Choose Platform"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            step == 0 -> "Step 1 of 2 • Search game title"
                            else -> "Step 2 of 2 • Where do you want to play?"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            if (step == 0) {
                // STEP 1: Clean live game search
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search game (Fortnite, Cyberpunk, Starfield...)") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            when {
                                isSearching -> CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                searchQuery.isNotEmpty() -> IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pinned_game_title_input")
                    )

                    Text(
                        text = if (searchQuery.isBlank()) "POPULAR GAMES" else "MATCHING GAMES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 330.dp)
                    ) {
                        items(searchResults, key = { it.id }) { candidate ->
                            GameSearchResultRow(
                                candidate = candidate,
                                onSelect = {
                                    selectedTitle = candidate.title
                                    selectedCoverUrl = candidate.coverImageUrl
                                    selectedLogoUrl = candidate.logoImageUrl
                                    selectedPlatform = candidate.recommendedPlatform
                                    selectedAccentHex = candidate.accentHex
                                    step = 1
                                }
                            )
                        }

                        if (searchQuery.trim().length >= 2 &&
                            searchResults.none { it.title.equals(searchQuery.trim(), ignoreCase = true) }
                        ) {
                            item(key = "custom_typed_game") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            selectedTitle = searchQuery.trim()
                                            selectedCoverUrl = ""
                                            selectedLogoUrl = ""
                                            step = 1
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Use \"${searchQuery.trim()}\"",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Pin this custom title and pick your platform next",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // STEP 2: Selected game preview + Custom Logo & Banner upload + Platform selector + Layout/Filter/Region
                val previewGame = PinnedGame(
                    id = draftGameId,
                    title = selectedTitle.ifBlank { "Untitled Game" },
                    profileId = selectedProfileId,
                    filterSlot = selectedFilterSlot,
                    regionPreset = selectedRegion,
                    accentHex = selectedAccentHex,
                    platform = selectedPlatform,
                    coverImageUrl = selectedCoverUrl,
                    logoImageUrl = selectedLogoUrl,
                    customLogoPath = customLogoPath,
                    customBannerPath = customBannerPath
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Selected game card header
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(selectedPlatform.accentHex).copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                PinnedGameLogoArt(
                                    game = previewGame,
                                    fallbackIcon = Icons.Default.Gamepad,
                                    iconTint = Color(selectedPlatform.accentHex),
                                    logoPadding = 5.dp,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedTitle.ifBlank { "Untitled Game" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "1:1 Logo for square tiles • Banner for landscape",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isEditing) {
                                TextButton(onClick = { step = 0 }) {
                                    Text("Change", fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // Custom 1:1 Logo & Landscape Banner Artwork Upload Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GAME LOGO & BANNER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (isSavingArt) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1:1 Game Logo slot
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    1.dp,
                                    if (previewGame.hasCustomLogo()) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF141821))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            logoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("pinned_upload_logo_preview"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PinnedGameLogoArt(
                                        game = previewGame,
                                        fallbackIcon = Icons.Default.AddPhotoAlternate,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        logoPadding = 6.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    text = "1:1 Logo",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            logoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("pinned_upload_logo_btn")
                                    ) {
                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Upload", fontSize = 10.sp)
                                    }
                                    if (customLogoPath.isNotBlank()) {
                                        IconButton(
                                            onClick = { customLogoPath = "" },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = "Reset custom logo",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Landscape Banner slot
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1.35f)
                                .border(
                                    1.dp,
                                    if (previewGame.hasCustomBanner()) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF141821))
                                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            bannerPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("pinned_upload_banner_preview"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewGame.resolvedBannerModel() != null) {
                                        PinnedGameBannerArt(
                                            game = previewGame,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Image,
                                            contentDescription = "Upload landscape banner",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Landscape Banner",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            bannerPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .height(30.dp)
                                            .testTag("pinned_upload_banner_btn")
                                    ) {
                                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Upload", fontSize = 10.sp)
                                    }
                                    if (customBannerPath.isNotBlank()) {
                                        IconButton(
                                            onClick = { customBannerPath = "" },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Refresh,
                                                contentDescription = "Reset custom banner",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Platform selector: GeForce NOW, Xbox Cloud (xCloud), Steam Link
                    Text(
                        text = "PLAY ON PLATFORM",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PinnedGamePlatform.entries.forEach { platform ->
                            val isSelected = selectedPlatform == platform
                            val pAccent = Color(platform.accentHex)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) pAccent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) pAccent else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        selectedPlatform = platform
                                        selectedAccentHex = platform.accentHex
                                    }
                                    .testTag("pinned_platform_${platform.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(pAccent.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = platformIcon(platform),
                                            contentDescription = null,
                                            tint = pAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = platform.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = platform.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = pAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Control Layout selector
                    Text(
                        text = "AUTO-LOAD CONTROL LAYOUT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profiles.forEach { profile ->
                            FilterChip(
                                selected = selectedProfileId == profile.id,
                                onClick = { selectedProfileId = profile.id },
                                label = { Text(profile.name, fontSize = 11.sp, maxLines = 1) }
                            )
                        }
                    }

                    // Auto-Load Button Theme selector (Game Bundle: Layout + Filter + Theme)
                    if (buttonThemes.isNotEmpty()) {
                        Text(
                            text = "AUTO-LOAD BUTTON THEME",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedButtonThemeId.isBlank(),
                                onClick = { selectedButtonThemeId = "" },
                                label = { Text("Keep Current", fontSize = 11.sp) }
                            )
                            buttonThemes.forEach { theme ->
                                FilterChip(
                                    selected = selectedButtonThemeId == theme.id,
                                    onClick = { selectedButtonThemeId = theme.id },
                                    label = { Text(theme.name, fontSize = 11.sp, maxLines = 1) }
                                )
                            }
                        }
                    }

                    // Freestyle filter & Region (shown for Web Play platforms)
                    if (selectedPlatform != PinnedGamePlatform.STEAM_LINK) {
                        Text(
                            text = "FREESTYLE FILTER SLOT",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedFilterSlot == 0,
                                onClick = { selectedFilterSlot = 0 },
                                label = { Text("Off", fontSize = 11.sp) }
                            )
                            (1..3).forEach { slot ->
                                val slotName = filterState.styles.getOrNull(slot - 1)?.name ?: "Style $slot"
                                FilterChip(
                                    selected = selectedFilterSlot == slot,
                                    onClick = { selectedFilterSlot = slot },
                                    label = { Text(slotName, fontSize = 11.sp) }
                                )
                            }
                        }

                        Text(
                            text = "REGION BYPASS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(GfnRegionPreset.entries) { region ->
                                FilterChip(
                                    selected = selectedRegion == region,
                                    onClick = { selectedRegion = region },
                                    label = {
                                        Text(
                                            if (region == GfnRegionPreset.OFF) "Local" else region.shortCode,
                                            fontSize = 11.sp
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TacticalCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = TacticalCyan
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                Button(
                    onClick = {
                        val cleanTitle = selectedTitle.trim()
                        if (cleanTitle.isNotEmpty()) {
                            onSave(
                                PinnedGame(
                                    id = draftGameId,
                                    title = cleanTitle,
                                    profileId = selectedProfileId,
                                    filterSlot = selectedFilterSlot,
                                    regionPreset = selectedRegion,
                                    accentHex = selectedAccentHex,
                                    customLaunchUrl = existing?.customLaunchUrl ?: "",
                                    lastPlayedAtMs = existing?.lastPlayedAtMs ?: 0L,
                                    platform = selectedPlatform,
                                    coverImageUrl = selectedCoverUrl,
                                    logoImageUrl = selectedLogoUrl,
                                    customLogoPath = customLogoPath,
                                    customBannerPath = customBannerPath,
                                    buttonThemeId = selectedButtonThemeId
                                )
                            )
                        }
                    },
                    enabled = selectedTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(selectedPlatform.accentHex),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("pinned_game_save_btn")
                ) {
                    Text(if (isEditing) "Save Changes" else "Pin Game")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun GameSearchResultRow(
    candidate: GameSearchCandidate,
    onSelect: () -> Unit
) {
    val accent = Color(candidate.accentHex)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
            .testTag("game_search_item_${candidate.id}")
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (candidate.coverImageUrl.isNotBlank()) {
                AsyncImage(
                    model = candidate.coverImageUrl,
                    contentDescription = candidate.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 80.dp, height = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 80.dp, height = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Gamepad,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = candidate.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = candidate.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Select game",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
