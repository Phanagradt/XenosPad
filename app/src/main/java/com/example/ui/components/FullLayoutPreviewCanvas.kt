package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.VibrationMode
import com.example.model.ControlType
import com.example.model.ControllerNotation
import com.example.model.ControllerProfile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TacticalCyan
import kotlin.math.roundToInt

private const val PREVIEW_REFERENCE_WIDTH_DP = 820f
private const val PREVIEW_REFERENCE_HEIGHT_DP = 380f

/**
 * Full-fidelity layout preview canvas that renders the actual virtual controls
 * (shapes, labels, custom icons/backgrounds/strokes, sticks, D-pads, WASD clusters,
 * touchpads, radial wheels, mirrors, and layer Z-order) scaled cleanly to fit any
 * preview container without simplifying controls into dots or circles.
 *
 * When [visibleLayerIds] is empty (default), automatically previews the profile's
 * starting visible layers ([ControllerProfile.defaultVisibleLayerIds]). Pass `null`
 * to display all layers simultaneously, or pass a specific layer ID set to inspect
 * individual layers.
 */
@Composable
fun FullLayoutPreviewCanvas(
    profile: ControllerProfile,
    modifier: Modifier = Modifier,
    notation: ControllerNotation = ControllerNotation.XBOX,
    visibleLayerIds: Set<String>? = profile.defaultVisibleLayerIds(),
    showBackdropImage: Boolean = true,
    showInvisibleTouchpadOutline: Boolean = true
) {
    val controlsToRender = remember(profile, visibleLayerIds, showInvisibleTouchpadOutline) {
        profile.sortedControlsForRendering(
            visibleLayerIds = visibleLayerIds,
            isEditMode = false
        ).filter { ctrl ->
            showInvisibleTouchpadOutline || ctrl.controlType != ControlType.INVISIBLE_TOUCHPAD
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .background(Color(0xFF070B12))
            .testTag("full_layout_preview_canvas_${profile.id}"),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val availW = maxWidth.value.coerceAtLeast(1f)
        val availH = maxHeight.value.coerceAtLeast(1f)

        // Backdrop approximating an actual gameplay viewport
        if (showBackdropImage) {
            Image(
                painter = painterResource(id = R.drawable.img_game_arena_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA070B12),
                                Color(0x660A101B),
                                Color(0xBB06090F)
                            )
                        )
                    )
            )
        }

        // Subtle HUD reference grid lines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = 8
            val rows = 4
            for (c in 1 until cols) {
                val x = size.width * (c.toFloat() / cols)
                drawLine(
                    color = Color.White.copy(alpha = if (c == cols / 2) 0.09f else 0.04f),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
            }
            for (r in 1 until rows) {
                val y = size.height * (r.toFloat() / rows)
                drawLine(
                    color = Color.White.copy(alpha = if (r == rows / 2) 0.09f else 0.04f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }
        }

        // Compute uniform scale relative to a real landscape gameplay screen (820x380dp),
        // then create a virtual stage matching the container's exact aspect ratio so every
        // control lands at its exact (xPercent, yPercent) position with true gameplay proportions.
        val scale = minOf(
            availW / PREVIEW_REFERENCE_WIDTH_DP,
            availH / PREVIEW_REFERENCE_HEIGHT_DP
        ).coerceIn(0.12f, 1.0f)

        val stageWidthDp = (availW / scale).dp
        val stageHeightDp = (availH / scale).dp
        val stageWidthPx = with(density) { stageWidthDp.toPx() }
        val stageHeightPx = with(density) { stageHeightDp.toPx() }

        Box(
            modifier = Modifier
                .requiredSize(width = stageWidthDp, height = stageHeightDp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin.Center
                }
        ) {
            controlsToRender.forEach { control ->
                val (ctrlWdp, ctrlHdp) = computeControlDimensionsDp(control)
                val ctrlWpx = with(density) { ctrlWdp.dp.toPx() }
                val ctrlHpx = with(density) { ctrlHdp.dp.toPx() }
                val leftPx = (control.xPercent * stageWidthPx - ctrlWpx / 2f)
                    .coerceIn(0f, (stageWidthPx - ctrlWpx).coerceAtLeast(0f))
                val topPx = (control.yPercent * stageHeightPx - ctrlHpx / 2f)
                    .coerceIn(0f, (stageHeightPx - ctrlHpx).coerceAtLeast(0f))

                val previewAlpha = if (control.controlType == ControlType.INVISIBLE_TOUCHPAD) {
                    0.58f
                } else {
                    (control.opacity * profile.globalOpacity).coerceIn(0.45f, 1.0f)
                }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                        .alpha(previewAlpha)
                ) {
                    VirtualControlCanvasItem(
                        control = control,
                        notation = notation,
                        globalOpacity = profile.globalOpacity,
                        vibrationMode = VibrationMode.NONE,
                        isEditMode = true,
                        isSelected = false,
                        isPressed = false,
                        isToggled = false,
                        activeProfile = profile,
                        onSelect = {},
                        onDragDelta = { _, _ -> }
                    )
                }
            }
        }
    }
}

/**
 * Full-screen interactive inspector modal for a Layout Workshop item, letting players
 * view the actual rendered layout at full size and inspect each layer before downloading.
 */
@Composable
fun FullscreenWorkshopLayoutPreviewDialog(
    title: String,
    subtitle: String,
    profile: ControllerProfile,
    notation: ControllerNotation = ControllerNotation.XBOX,
    onLaunchLiveTest: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val resolvedLayers = remember(profile) {
        profile.resolvedLayers().filterNot { it.isBackgroundTouchpadLayer }
    }
    val hasInvisibleTouchpad = remember(profile) {
        profile.controls.any { it.controlType == ControlType.INVISIBLE_TOUCHPAD }
    }
    // null = Start View (defaultVisibleLayerIds), "ALL" = all layers, else single layerId
    var selectedLayerMode by remember(profile.id) { mutableStateOf<String?>(null) }
    var showCamZones by remember(profile.id) { mutableStateOf(true) }

    val previewVisibleLayers: Set<String>? = remember(profile, selectedLayerMode) {
        when (selectedLayerMode) {
            null -> profile.defaultVisibleLayerIds()
            "ALL" -> null
            else -> setOfNotNull(
                selectedLayerMode,
                if (hasInvisibleTouchpad) com.example.model.LAYER_ID_BG_TOUCHPAD else null
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = Color(0xFF070A10),
            modifier = Modifier
                .fillMaxSize()
                .testTag("workshop_fullscreen_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onLaunchLiveTest != null) {
                        Button(
                            onClick = onLaunchLiveTest,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TacticalCyan,
                                contentColor = Color(0xFF061018)
                            ),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("workshop_fullscreen_preview_test_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test Live", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("workshop_fullscreen_preview_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close fullscreen preview",
                            tint = Color.White
                        )
                    }
                }

                // Layer & camera zone filter bar
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "fs_layer_start") {
                        FilterChip(
                            selected = selectedLayerMode == null,
                            onClick = { selectedLayerMode = null },
                            leadingIcon = {
                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(15.dp))
                            },
                            label = { Text("Start View", fontSize = 12.sp) }
                        )
                    }
                    if (resolvedLayers.size > 1) {
                        item(key = "fs_layer_all") {
                            FilterChip(
                                selected = selectedLayerMode == "ALL",
                                onClick = { selectedLayerMode = "ALL" },
                                label = { Text("All Layers", fontSize = 12.sp) }
                            )
                        }
                        items(resolvedLayers, key = { it.id }) { layer ->
                            FilterChip(
                                selected = selectedLayerMode == layer.id,
                                onClick = { selectedLayerMode = layer.id },
                                label = { Text(layer.name, fontSize = 12.sp) }
                            )
                        }
                    }
                    if (hasInvisibleTouchpad) {
                        item(key = "fs_cam_zones") {
                            FilterChip(
                                selected = showCamZones,
                                onClick = { showCamZones = !showCamZones },
                                leadingIcon = {
                                    Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text("Cam Area", fontSize = 12.sp) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, TacticalCyan.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    ) {
                        FullLayoutPreviewCanvas(
                            profile = profile,
                            notation = notation,
                            visibleLayerIds = previewVisibleLayers,
                            showBackdropImage = true,
                            showInvisibleTouchpadOutline = showCamZones,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color(0xCC0A0F18),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            val modeLabel = when (selectedLayerMode) {
                                null -> "START VIEW"
                                "ALL" -> "ALL LAYERS"
                                else -> resolvedLayers.firstOrNull { it.id == selectedLayerMode }?.name?.uppercase() ?: "LAYER"
                            }
                            Text(
                                text = "$modeLabel • ${profile.controls.size} CONTROLS",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TacticalCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
