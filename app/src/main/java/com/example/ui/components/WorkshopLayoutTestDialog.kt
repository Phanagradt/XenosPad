package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.cloud.WorkshopLayoutItem
import com.example.data.VibrationMode
import com.example.input.InputBridge
import com.example.model.ControllerNotation
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import java.util.Locale

/**
 * Interactive live Test Mode dialog for trying out any Layout Workshop item
 * before downloading it. Renders real virtual controls backed by [InputBridge]
 * without modifying the user's saved local profiles.
 */
@Composable
fun WorkshopLayoutTestDialog(
    item: WorkshopLayoutItem,
    notation: ControllerNotation = ControllerNotation.XBOX,
    vibrationMode: VibrationMode = VibrationMode.LIGHT,
    onDismiss: () -> Unit,
    onDownloadAndActivate: () -> Unit
) {
    val profile = item.profile
    val pressedIds by InputBridge.pressedControlIds.collectAsState()
    val toggledIds by InputBridge.toggledControlIds.collectAsState()
    val leftStick by InputBridge.leftStick.collectAsState()
    val rightStick by InputBridge.rightStick.collectAsState()
    val visibleLayerIds by InputBridge.visibleLayerIds.collectAsState()
    val telemetry by InputBridge.telemetry.collectAsState()

    var hudCollapsed by remember(item.id) { mutableStateOf(false) }

    // Initialize clean layer & input state for this workshop layout on open
    LaunchedEffect(item.id, profile.layers) {
        InputBridge.releaseAll()
        InputBridge.initProfileLayers(profile, forceReset = true)
    }

    // Release any active presses/toggles when exiting test mode
    DisposableEffect(item.id) {
        onDispose {
            InputBridge.releaseAll()
        }
    }

    val effectiveVisibleLayers = InputBridge.resolveLiveVisibleLayerIds(
        profile = profile,
        liveVisibleLayerIds = visibleLayerIds
    )
    val orderedControls = remember(profile, effectiveVisibleLayers) {
        profile.sortedControlsForRendering(
            visibleLayerIds = effectiveVisibleLayers,
            isEditMode = false
        )
    }
    val activeLayerNames = remember(profile, effectiveVisibleLayers) {
        profile.resolvedLayers()
            .filter { !it.isBackgroundTouchpadLayer && it.id in effectiveVisibleLayers }
            .joinToString(", ") { it.name }
            .ifBlank { "None" }
    }
    val latestEvent = telemetry.firstOrNull()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070A10))
                .testTag("workshop_layout_test_dialog")
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val isPortrait = maxHeight > maxWidth

            // 1. Live simulated gameplay backdrop
            Image(
                painter = painterResource(id = R.drawable.img_game_arena_bg),
                contentDescription = "Workshop Layout Test Arena",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x660B0E14))
            )

            // 2. Live dual-stick target reticle reacting to real stick movement
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val reticle = Offset(
                    x = (center.x + rightStick.x * size.width * 0.22f + leftStick.x * size.width * 0.08f)
                        .coerceIn(28f, size.width - 28f),
                    y = (center.y + rightStick.y * size.height * 0.22f + leftStick.y * size.height * 0.08f)
                        .coerceIn(28f, size.height - 28f)
                )
                drawCircle(
                    color = TacticalCyan.copy(alpha = 0.22f),
                    radius = 28.dp.toPx(),
                    center = reticle
                )
                drawCircle(
                    color = GeForceLime,
                    radius = 18.dp.toPx(),
                    center = reticle,
                    style = Stroke(width = 1.6.dp.toPx())
                )
                drawCircle(
                    color = GeForceLime,
                    radius = 3.dp.toPx(),
                    center = reticle
                )
            }

            // 3. Touch visualizer ripples for live feedback
            CreatorTouchVisualizerOverlay(modifier = Modifier.fillMaxSize())

            // 4. Real interactive virtual controls in layer Z-order
            orderedControls.forEach { control ->
                PositionedVirtualControl(
                    control = control,
                    containerWidthPx = widthPx,
                    containerHeightPx = heightPx,
                    notation = notation,
                    globalOpacity = profile.globalOpacity,
                    vibrationMode = vibrationMode,
                    isEditMode = false,
                    isSelected = false,
                    isPressed = control.id in pressedIds,
                    isToggled = control.id in toggledIds,
                    activeProfile = profile,
                    onSelect = {},
                    onDragDelta = { _, _ -> }
                )
            }

            // 5. Floating Test Mode HUD (collapsible so top buttons are never blocked)
            if (hudCollapsed) {
                Surface(
                    color = Color(0xD90B0E14),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 8.dp)
                        .border(1.dp, GeForceLime.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                        .clickable { hudCollapsed = false }
                        .testTag("workshop_test_expand_hud_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(GeForceLime)
                        )
                        Text(
                            text = "TEST HUD",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit test mode",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDismiss() }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = Color(0xDD0B0F17),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GeForceLime.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gamepad,
                                contentDescription = null,
                                tint = GeForceLime,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "TEST BEFORE DOWNLOAD • Layer: $activeLayerNames",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.sp,
                                    color = TacticalCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    InputBridge.releaseAll()
                                    InputBridge.initProfileLayers(profile, forceReset = true)
                                },
                                modifier = Modifier.testTag("workshop_test_reset_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Reset layers and toggles",
                                    tint = TurboAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = { hudCollapsed = true },
                                modifier = Modifier.testTag("workshop_test_hide_hud_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VisibilityOff,
                                    contentDescription = "Minimize test bar",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Button(
                                onClick = onDownloadAndActivate,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GeForceLime,
                                    contentColor = Color(0xFF0A0F14)
                                ),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("workshop_test_download_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Download",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("workshop_test_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close test mode",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    // Live compact input & stick telemetry pill
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color(0xCC0B0F17),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "L:%+.1f,%+.1f", leftStick.x, leftStick.y),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                color = GeForceLime,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = Color(0xCC0B0F17),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = latestEvent?.let {
                                    "${it.sourceLabel.ifBlank { it.codeLabel }} • ${it.actionName}"
                                } ?: if (isPortrait) {
                                    "Tap controls to test • Rotate for landscape"
                                } else {
                                    "Tap buttons, sticks & camera area to test"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = Color(0xCC0B0F17),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "R:%+.1f,%+.1f", rightStick.x, rightStick.y),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 9.sp,
                                color = TacticalCyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
