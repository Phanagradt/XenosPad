package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.filter.FreestyleGlTextureView
import com.example.filter.GameFilterBridge
import com.example.filter.GpuPerfStats
import com.example.model.ColorMatrixBuilder
import com.example.model.CrosshairPreset
import com.example.model.CrosshairSettings
import com.example.model.FilterEngineMode
import com.example.model.GameFilterState
import com.example.model.GameFilterStyle
import com.example.model.LocalNexusStrings
import com.example.model.ReshadeState
import com.example.ui.components.CrosshairOverlayCanvas
import com.example.ui.components.CrosshairPanelContent
import com.example.ui.components.GeForceFilterPanelContent
import com.example.ui.components.PlatformFeatureHeader
import com.example.ui.components.PlatformSegmentedTabs
import com.example.ui.components.ReshadeLiveFpsHud
import com.example.ui.components.ReshadeOverlayPanel
import com.example.ui.components.StickerOverlayCanvas
import com.example.ui.components.LocalTutorialRegistry
import com.example.ui.components.TutorialEvent
import com.example.ui.components.TutorialTargetIds
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.components.tutorialTarget
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TacticalCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun GameFilterScreen(
    filterState: GameFilterState,
    isGpuShaderActive: Boolean,
    crosshair: CrosshairSettings,
    isOverlayRunning: Boolean,
    initialSection: Int = 0,
    onSelectSlot: (Int) -> Unit,
    onPreviewStyle: (GameFilterStyle) -> Unit,
    onUpdateStyle: (GameFilterStyle) -> Unit,
    onResetSlot: () -> Unit,
    onSelectEngineMode: (FilterEngineMode) -> Unit = {},
    onPreviewReshade: (ReshadeState) -> Unit = {},
    onUpdateReshade: (ReshadeState) -> Unit = {},
    onReloadReshade: () -> Unit = {},
    onToggleGpuShader: () -> Unit,
    onPickStickerImage: (Uri) -> Unit,
    onUpdateCrosshair: (CrosshairSettings) -> Unit,
    onSelectCrosshairPreset: (CrosshairPreset) -> Unit,
    onResetCrosshair: () -> Unit,
    onPickCrosshairImage: (Uri) -> Unit,
    onToggleOverlay: () -> Unit,
    onOpenFilterWorkshop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalNexusStrings.current
    val gpuStats by GameFilterBridge.gpuPerfStats.collectAsStateWithLifecycle()
    val reshadeLogs by GameFilterBridge.reshadeLogs.collectAsStateWithLifecycle()
    val reshadeReloadNonce by GameFilterBridge.reshadeReloadNonce.collectAsStateWithLifecycle()
    var selectedSection by remember(initialSection) { mutableIntStateOf(initialSection.coerceIn(0, 1)) }
    LaunchedEffect(initialSection) {
        selectedSection = initialSection.coerceIn(0, 1)
    }

    var compareOriginal by remember { mutableStateOf(false) }
    var customPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var shareFilterCode by remember { mutableStateOf<String?>(null) }
    var showImportFilterDialog by remember { mutableStateOf(false) }
    var importFilterError by remember { mutableStateOf<String?>(null) }

    val activeStyle = filterState.activeStyle
    val appliedColorFilter = remember(activeStyle, compareOriginal) {
        if (!compareOriginal && activeStyle != null) {
            ColorFilter.colorMatrix(ColorMatrixBuilder.toComposeColorMatrix(activeStyle))
        } else {
            null
        }
    }

    val previewBitmap by produceState<Bitmap?>(initialValue = null, customPreviewUri) {
        value = withContext(Dispatchers.IO) {
            if (customPreviewUri != null) {
                decodePreviewBitmapFromUri(context, customPreviewUri!!)
                    ?: decodeDefaultArenaBitmap(context)
            } else {
                decodeDefaultArenaBitmap(context)
            }
        }
    }

    val previewImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            customPreviewUri = uri
        }
    }

    val stickerImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickStickerImage(uri)
        }
    }

    val crosshairImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickCrosshairImage(uri)
        }
    }

    val palette = rememberPlatformFeaturePalette()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.pageBrush),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Segmented Switcher (Game Filter vs Crosshair)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlatformFeatureHeader(
                        title = if (selectedSection == 0) strings.visualsGameFilterTab else strings.crosshairTitle,
                        subtitle = if (selectedSection == 0) {
                            strings.visualsFilterSubtitle
                        } else {
                            strings.visualsCrosshairSubtitle
                        },
                        icon = if (selectedSection == 0) Icons.Default.Tune else Icons.Default.CenterFocusStrong,
                        trailing = {
                            Button(
                                onClick = onToggleOverlay,
                                shape = palette.pillShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isOverlayRunning) MacroCoral else palette.accent,
                                    contentColor = if (isOverlayRunning) Color.White else palette.onAccent
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("filters_overlay_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (isOverlayRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (isOverlayRunning) strings.commonStop else strings.commonOverlay)
                            }
                        }
                    )

                    PlatformSegmentedTabs(
                        tabs = listOf(
                            strings.visualsGameFilterTab to Icons.Default.Tune,
                            strings.visualsCrosshairTab to Icons.Default.CenterFocusStrong
                        ),
                        selectedIndex = selectedSection,
                        onSelect = { selectedSection = it },
                        testTagPrefix = "visuals_section_tab"
                    )
                }
            }

            if (selectedSection == 0) {
                // Shader Engine Selector: GeForce Freestyle vs ReShade FX
                item {
                    ShaderEngineModeSelector(
                        engineMode = filterState.engineMode,
                        onSelectMode = onSelectEngineMode
                    )
                }

                // Quick-launch banner for the Community Filter / ReShade Preset Workshop
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, TacticalCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                tint = TacticalCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Filter & ReShade Workshop",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Browse community presets with screenshots or upload yours",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenFilterWorkshop,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .tutorialTarget(TutorialTargetIds.FILTER_OPEN_WORKSHOP)
                                    .testTag("filters_open_workshop_button")
                            ) {
                                Text("Workshop", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // Real OpenGL ES 2.0 Live GPU Shader Preview + Interactive Splitscreen Handle
                item {
                    LiveGpuShaderPreviewCard(
                        bitmap = previewBitmap,
                        filterState = filterState,
                        gpuStats = gpuStats,
                        reloadNonce = reshadeReloadNonce,
                        compareOriginal = compareOriginal,
                        isGpuShaderActive = isGpuShaderActive,
                        onToggleCompare = { compareOriginal = !compareOriginal },
                        onPickPhoto = {
                            previewImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onPreviewSplitPosition = { pos ->
                            val current = activeStyle ?: return@LiveGpuShaderPreviewCard
                            onPreviewStyle(current.copy(splitscreenPosition = pos))
                        },
                        onCommitSplitPosition = { pos ->
                            val current = activeStyle ?: return@LiveGpuShaderPreviewCard
                            onUpdateStyle(current.copy(splitscreenPosition = pos))
                        }
                    )
                }

                if (filterState.isReshadeMode) {
                    // Authentic Desktop ReShade ImGui-Style FX Panel
                    item {
                        ReshadeOverlayPanel(
                            reshade = filterState.reshade,
                            gpuStats = gpuStats,
                            logs = reshadeLogs,
                            onPreviewReshade = onPreviewReshade,
                            onUpdateReshade = onUpdateReshade,
                            onReloadShaders = onReloadReshade,
                            onClearLogs = { GameFilterBridge.clearReshadeLogs() },
                            isGpuShaderActive = isGpuShaderActive,
                            onToggleGpuShader = onToggleGpuShader,
                            compactMode = false
                        )
                    }
                } else {
                    // Visual Filter Share QR & Import Code Bar
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val target = activeStyle ?: filterState.styleForSlot(1)
                                    shareFilterCode = com.example.util.PresetShareCodec.encodeFilterPreset(target)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("filter_share_qr_button")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Filter QR", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    importFilterError = null
                                    showImportFilterDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("filter_import_code_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import Filter", fontSize = 12.sp)
                            }
                        }
                    }

                    // Full 18-Module GeForce Experience Freestyle Panel
                    item {
                        GeForceFilterPanelContent(
                            filterState = filterState,
                            onSelectSlot = onSelectSlot,
                            onUpdateStyle = onUpdateStyle,
                            onResetSlot = onResetSlot,
                            onPreviewStyle = onPreviewStyle,
                            isGpuShaderActive = isGpuShaderActive,
                            onToggleGpuShader = onToggleGpuShader,
                            onUploadStickerClick = {
                                stickerImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            compactMode = false
                        )
                    }
                }
            } else {
                // Live Crosshair HUD Preview Box
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(184.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.5.dp,
                                if (crosshair.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(16.dp)
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_game_arena_bg),
                            contentDescription = "Crosshair Live Preview",
                            contentScale = ContentScale.Crop,
                            colorFilter = appliedColorFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x55080B10))
                        )
                        CrosshairOverlayCanvas(settings = crosshair)
                        Surface(
                            color = Color(0xCC0A0E14),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .border(1.dp, Color(0xFF2B384A), RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = if (crosshair.enabled) {
                                    "CROSSHAIR: ${crosshair.style.displayName.uppercase()}"
                                } else {
                                    "CROSSHAIR: OFF"
                                },
                                color = if (crosshair.enabled) MaterialTheme.colorScheme.primary else Color(0xFFB4C3D6),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                item {
                    CrosshairPanelContent(
                        crosshair = crosshair,
                        onUpdate = onUpdateCrosshair,
                        onSelectPreset = onSelectCrosshairPreset,
                        onReset = onResetCrosshair,
                        onUploadCustomImageClick = {
                            crosshairImagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        compactMode = false
                    )
                }
            }
        }
    }

    shareFilterCode?.let { code ->
        val slotLabel = activeStyle?.name ?: filterState.styleForSlot(1).name
        com.example.ui.components.PresetShareQrDialog(
            title = "Share Filter: $slotLabel",
            subtitle = "Friends can scan this QR code with their camera or paste the code in Visuals -> Import Filter.",
            shareCode = code,
            onDismiss = { shareFilterCode = null }
        )
    }

    if (showImportFilterDialog) {
        com.example.ui.components.PresetCodeImportDialog(
            title = "Import Visual Filter",
            subtitle = "Paste a XenosPad Filter code (XNF1:...) or xenospad:// link to load into the active style slot.",
            placeholder = "XNF1:...",
            errorMessage = importFilterError,
            onImportRaw = { raw ->
                com.example.util.PresetShareCodec.decodeFilterPreset(raw)
                    .onSuccess { decoded ->
                        val targetSlot = if (filterState.activeSlot in 1..3) filterState.activeSlot else 1
                        val imported = decoded.copy(slot = targetSlot)
                        onSelectSlot(targetSlot)
                        onUpdateStyle(imported)
                        importFilterError = null
                        showImportFilterDialog = false
                    }
                    .onFailure { err ->
                        importFilterError = err.localizedMessage ?: "Invalid Filter code"
                    }
            },
            onDismiss = { showImportFilterDialog = false }
        )
    }
}

@Composable
fun ShaderEngineModeSelector(
    engineMode: FilterEngineMode,
    onSelectMode: (FilterEngineMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val tutorialRegistry = LocalTutorialRegistry.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0E14))
            .border(1.dp, Color(0xFF283446), RoundedCornerShape(10.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        FilterEngineMode.entries.forEach { mode ->
            val selected = engineMode == mode
            val accent = if (mode == FilterEngineMode.RESHADE) Color(0xFF4B82CE) else GeForceLime
            val modeTag = "filter_engine_mode_${mode.name.lowercase()}"
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) accent else Color.Transparent)
                    .clickable {
                        onSelectMode(mode)
                        tutorialRegistry?.notifyEvent(TutorialEvent.FILTER_ENGINE_SWITCHED)
                    }
                    .tutorialTarget(modeTag)
                    .testTag(modeTag)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = mode.displayName,
                        color = if (selected && mode == FilterEngineMode.GEFORCE_FREESTYLE) Color(0xFF081200) else if (selected) Color.White else Color(0xFF9EB0C6),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Text(
                        text = if (mode == FilterEngineMode.RESHADE) "Sequential .fx • Perf Mode" else "NVIDIA Freestyle Stack",
                        color = if (selected && mode == FilterEngineMode.GEFORCE_FREESTYLE) Color(0xFF152900) else if (selected) Color(0xFFDCEBFF) else Color(0xFF6B7B91),
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveGpuShaderPreviewCard(
    bitmap: Bitmap?,
    filterState: GameFilterState,
    gpuStats: GpuPerfStats,
    reloadNonce: Int,
    compareOriginal: Boolean,
    isGpuShaderActive: Boolean,
    onToggleCompare: () -> Unit,
    onPickPhoto: () -> Unit,
    onPreviewSplitPosition: (Float) -> Unit,
    onCommitSplitPosition: (Float) -> Unit
) {
    val strings = LocalNexusStrings.current
    val effectiveState = if (compareOriginal) null else filterState
    val activeStyle = filterState.activeStyle
    val effectiveStyle = if (compareOriginal) null else activeStyle
    val isReshade = filterState.isReshadeMode
    var glViewRef by remember { mutableStateOf<FreestyleGlTextureView?>(null) }

    LaunchedEffect(reloadNonce) {
        if (reloadNonce > 0) {
            glViewRef?.forceReloadShaders()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.setFilterState(null)
            glViewRef = null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0A0E14))
            .border(
                1.5.dp,
                when {
                    isReshade && !compareOriginal && filterState.reshade.hasActiveTechniques -> Color(0xFF4B82CE)
                    isGpuShaderActive && effectiveStyle != null -> MaterialTheme.colorScheme.primary
                    effectiveStyle != null -> TacticalCyan
                    else -> MaterialTheme.colorScheme.outline
                },
                RoundedCornerShape(16.dp)
            )
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }

        // Real OpenGL ES 2.0 Specialized Dynamic GLSL Fragment Shader Surface (Freestyle + ReShade FX)
        AndroidView(
            factory = { ctx ->
                FreestyleGlTextureView(ctx, FreestyleGlTextureView.Mode.BITMAP).apply {
                    glViewRef = this
                    setSourceBitmap(bitmap)
                    setFilterState(effectiveState)
                }
            },
            update = { view ->
                view.setSourceBitmap(bitmap)
                view.setFilterState(effectiveState)
            },
            modifier = Modifier.fillMaxSize()
        )

        // Stickers Layer (Freestyle mode)
        if (!isReshade && effectiveStyle != null && effectiveStyle.stickersEnabled) {
            StickerOverlayCanvas(
                style = effectiveStyle,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Interactive draggable Splitscreen divider handle when Splitscreen is enabled
        if (effectiveStyle != null && effectiveStyle.splitscreenEnabled) {
            val latestPreview by rememberUpdatedState(onPreviewSplitPosition)
            val latestCommit by rememberUpdatedState(onCommitSplitPosition)
            var dragPos by remember(effectiveStyle.slot) {
                mutableFloatStateOf(effectiveStyle.splitscreenPosition.coerceIn(0.05f, 0.95f))
            }
            var isDraggingSplit by remember { mutableStateOf(false) }

            LaunchedEffect(effectiveStyle.splitscreenPosition, isDraggingSplit) {
                if (!isDraggingSplit) {
                    dragPos = effectiveStyle.splitscreenPosition.coerceIn(0.05f, 0.95f)
                }
            }

            val handleX = (dragPos * widthPx).roundToInt()
            val handleHalfPx = with(density) { 20.dp.roundToPx() }

            Box(
                modifier = Modifier
                    .offset { IntOffset((handleX - handleHalfPx).coerceIn(0, (widthPx.roundToInt() - handleHalfPx * 2).coerceAtLeast(0)), 0) }
                    .width(40.dp)
                    .fillMaxHeight()
                    .pointerInput(widthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { isDraggingSplit = true },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragPos + dragAmount / widthPx).coerceIn(0.05f, 0.95f)
                                dragPos = next
                                latestPreview(next)
                            },
                            onDragEnd = {
                                isDraggingSplit = false
                                latestCommit(dragPos)
                            },
                            onDragCancel = {
                                isDraggingSplit = false
                                latestCommit(dragPos)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xEE0B1018))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Drag Splitscreen Divider",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // ORIGINAL vs FILTERED split badges
            Surface(
                color = Color(0xAA080B10),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 34.dp)
            ) {
                Text(
                    text = strings.filterOriginal.uppercase(),
                    color = Color(0xFFB4C3D6),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Surface(
                color = Color(0xAA0A1604),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 34.dp)
            ) {
                Text(
                    text = strings.filterFiltered,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Subtle top/bottom gradient scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color(0x88080B10), Color.Transparent))
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xB8080B10)))
                )
        )

        // Status badge (top-left)
        Surface(
            color = Color(0xCC0A0E14),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .border(1.dp, Color(0xFF2B384A), RoundedCornerShape(8.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = null,
                    tint = when {
                        compareOriginal -> Color(0xFF8C9EB5)
                        isReshade -> Color(0xFF4B82CE)
                        effectiveStyle != null -> MaterialTheme.colorScheme.primary
                        else -> Color(0xFF8C9EB5)
                    },
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = when {
                        compareOriginal -> "GLSL PREVIEW: ORIGINAL"
                        isReshade -> {
                            val passCount = filterState.reshade.activePreset.activeOrderedSpecs().size
                            val tag = if (filterState.reshade.performanceMode) "PERF" else "FX"
                            "RESHADE $tag • ${filterState.reshade.activePreset.name} ($passCount)"
                        }
                        activeStyle != null -> "GLSL S${activeStyle.slot} • ${activeStyle.activeModuleCount()} MODULES"
                        else -> "FILTER: OFF"
                    },
                    color = when {
                        compareOriginal -> Color(0xFFB4C3D6)
                        isReshade -> Color(0xFF8EC0FF)
                        effectiveStyle != null -> MaterialTheme.colorScheme.primary
                        else -> Color(0xFFB4C3D6)
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }
        }

        // Authentic ReShade OSD HUD (FPS / Frame-Time / Clock / Bypass status)
        if (isReshade && (filterState.reshade.showFpsHud || filterState.reshade.showFrameTimeHud || filterState.reshade.showClockHud || !filterState.reshade.effectsEnabled)) {
            ReshadeLiveFpsHud(
                stats = gpuStats,
                showFps = filterState.reshade.showFpsHud,
                showFrameTime = filterState.reshade.showFrameTimeHud,
                showClock = filterState.reshade.showClockHud,
                effectsEnabled = filterState.reshade.effectsEnabled,
                hudCorner = filterState.reshade.hudCorner,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 32.dp)
            )
        }

        // Top-right actions: Pick Photo + Compare
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xCC0A0E14),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF334257), RoundedCornerShape(8.dp))
                    .clickable(onClick = onPickPhoto)
                    .testTag("filter_pick_preview_photo_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Pick Preview Screenshot",
                        tint = TacticalCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = strings.filterPreviewPhoto,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                color = if (compareOriginal) TacticalCyan else Color(0xCC0A0E14),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        1.dp,
                        if (compareOriginal) TacticalCyan else Color(0xFF334257),
                        RoundedCornerShape(8.dp)
                    )
                    .clickable(onClick = onToggleCompare)
                    .tutorialTarget(TutorialTargetIds.FILTER_COMPARE)
                    .testTag("filter_compare_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Compare,
                        contentDescription = strings.filterCompare,
                        tint = if (compareOriginal) Color(0xFF001B21) else Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (compareOriginal) strings.filterOriginal else strings.filterCompare,
                        color = if (compareOriginal) Color(0xFF001B21) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Bottom status strip
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Tune,
                contentDescription = null,
                tint = if (isGpuShaderActive) MaterialTheme.colorScheme.primary else TacticalCyan,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isGpuShaderActive) {
                    strings.filterPreviewActiveBanner
                } else {
                    strings.filterPreviewIdleBanner
                },
                color = Color(0xFFE3ECF7),
                fontSize = 10.sp
            )
        }
    }
}

private fun decodeDefaultArenaBitmap(context: Context): Bitmap? {
    return runCatching {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(context.resources, R.drawable.img_game_arena_bg, opts)
    }.getOrNull()
}

private fun decodePreviewBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 1280) {
                    val scale = 1280f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
        if (raw != null && raw.config != Bitmap.Config.ARGB_8888) {
            raw.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            raw
        }
    }.getOrNull()
}
