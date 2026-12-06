package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.ScreenMirrorBridge
import com.example.data.PreferencesRepository
import com.example.model.ButtonMirrorConfig
import com.example.model.ControlShape
import com.example.model.ControlType
import com.example.model.CustomHitboxConfig
import com.example.model.HitboxShape
import com.example.model.MirrorSelectionShape
import com.example.model.VirtualControl
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Inspector card for configuring a live 30 FPS Button Mirror (inside any button or on a
 * standalone Screen Mirror Display panel).
 */
@Composable
fun ButtonMirrorInspectorCard(
    control: VirtualControl,
    onChange: (VirtualControl) -> Unit,
    onOpenRegionEditor: (() -> Unit)? = null
) {
    val isStandalone = control.controlType == ControlType.SCREEN_MIRROR
    val mirror = control.mirrorConfig ?: ButtonMirrorConfig(enabled = isStandalone)
    val mirrorActive = isStandalone || mirror.enabled
    val accent = Color(0xFFB388FF)
    val activeMirrorFps by ScreenMirrorBridge.targetFps.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (mirrorActive) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CropFree,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (isStandalone) "Screen Mirror Display (${activeMirrorFps} FPS)" else "Button Mirror (${activeMirrorFps} FPS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = "Mirror a live part of the screen onto this control",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!isStandalone) {
                    Switch(
                        checked = mirror.enabled,
                        onCheckedChange = { enabled ->
                            onChange(control.copy(mirrorConfig = mirror.copy(enabled = enabled)))
                        },
                        modifier = Modifier.testTag("inspector_mirror_enable_switch")
                    )
                }
            }

            if (mirrorActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A101B))
                            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    ) {
                        ButtonMirrorFeedLayer(
                            mirrorConfig = mirror.copy(enabled = true),
                            isEditMode = true,
                            accentColor = accent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Mask: ${mirror.selectionShape.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Source ${(mirror.sourceWidth * 100).roundToInt()}%×${(mirror.sourceHeight * 100).roundToInt()}%  •  Display ${(mirror.displayWidth * 100).roundToInt()}%×${(mirror.displayHeight * 100).roundToInt()}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (onOpenRegionEditor != null) {
                    Button(
                        onClick = onOpenRegionEditor,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0B0E16)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inspector_open_mirror_editor_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Select Screen Area, Pencil & Display Area", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Text(
                    text = "Quick Selection Shape",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            MirrorSelectionShape.RECTANGLE,
                            MirrorSelectionShape.ROUNDED_RECT,
                            MirrorSelectionShape.CIRCLE,
                            MirrorSelectionShape.DIAMOND,
                            MirrorSelectionShape.HEXAGON
                        )
                    ) { shape ->
                        FilterChip(
                            selected = mirror.selectionShape == shape,
                            onClick = {
                                onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, selectionShape = shape)))
                            },
                            label = { Text(shape.displayName, fontSize = 11.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mirror Refresh Rate",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$activeMirrorFps FPS",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GeForceLime
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ScreenMirrorBridge.AVAILABLE_FPS_OPTIONS) { fpsOption ->
                        FilterChip(
                            selected = activeMirrorFps == fpsOption,
                            onClick = {
                                ScreenMirrorBridge.setTargetFps(fpsOption)
                                scope.launch {
                                    PreferencesRepository(context.applicationContext).setMirrorFps(fpsOption)
                                }
                            },
                            label = { Text("$fpsOption FPS", fontSize = 11.sp) },
                            modifier = Modifier.testTag("inspector_mirror_fps_$fpsOption")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mirror Zoom", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${"%.1f".format(mirror.contentZoom)}x",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TacticalCyan
                    )
                }
                SmoothSlider(
                    value = mirror.contentZoom.coerceIn(0.5f, 3.0f),
                    onValueChange = { onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, contentZoom = it))) },
                    onValueChangeFinished = { onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, contentZoom = it))) },
                    valueRange = 0.5f..3.0f,
                    accentColor = TacticalCyan
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mirror Opacity", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${(mirror.mirrorOpacity * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accent
                    )
                }
                SmoothSlider(
                    value = mirror.mirrorOpacity.coerceIn(0.15f, 1.0f),
                    onValueChange = { onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, mirrorOpacity = it))) },
                    onValueChangeFinished = { onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, mirrorOpacity = it))) },
                    valueRange = 0.15f..1.0f,
                    accentColor = accent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pure Mirror Face", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Hide default fill, icon & label so only the mirrored crop displays",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = mirror.hideUnderlyingVisuals,
                        onCheckedChange = { hide ->
                            onChange(control.copy(mirrorConfig = mirror.copy(enabled = true, hideUnderlyingVisuals = hide)))
                        },
                        modifier = Modifier.testTag("inspector_mirror_hide_base_switch")
                    )
                }
            }
        }
    }
}

/**
 * Inspector card for editing a button's independent Custom Touch Hitbox (width, height,
 * X/Y offset, and shape) without altering the button's visual appearance or size.
 */
@Composable
fun CustomHitboxInspectorCard(
    control: VirtualControl,
    onChange: (VirtualControl) -> Unit
) {
    val hitbox = control.hitboxConfig ?: CustomHitboxConfig()
    val enabled = hitbox.enabled

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (enabled) TurboAmber.copy(alpha = 0.72f) else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TouchApp,
                        contentDescription = null,
                        tint = TurboAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Custom Touch Hitbox",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TurboAmber
                        )
                        Text(
                            text = "Resize & shift the touch area without changing visual button size",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { next ->
                        onChange(control.copy(hitboxConfig = hitbox.copy(enabled = next)))
                    },
                    modifier = Modifier.testTag("inspector_custom_hitbox_switch")
                )
            }

            if (enabled) {
                // Live miniature diagram comparing fixed Visual box (green) vs Custom Hitbox (dashed amber)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0F1A))
                        .border(1.dp, Color(0xFF233044), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val baseSize = size.minDimension * 0.36f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val visLeft = cx - baseSize / 2f
                        val visTop = cy - baseSize / 2f

                        // Fixed Visual button preview
                        if (control.shape == ControlShape.CIRCLE || control.shape == ControlShape.RING) {
                            drawCircle(
                                color = GeForceLime.copy(alpha = 0.22f),
                                radius = baseSize / 2f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = GeForceLime,
                                radius = baseSize / 2f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        } else {
                            drawRoundRect(
                                color = GeForceLime.copy(alpha = 0.22f),
                                topLeft = Offset(visLeft, visTop),
                                size = Size(baseSize, baseSize),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                            drawRoundRect(
                                color = GeForceLime,
                                topLeft = Offset(visLeft, visTop),
                                size = Size(baseSize, baseSize),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }

                        // Independent Custom Hitbox preview
                        val hbW = (baseSize * hitbox.widthScale.coerceIn(0.35f, 2.50f))
                        val hbH = (baseSize * hitbox.heightScale.coerceIn(0.35f, 2.50f))
                        val offX = (hitbox.offsetXDp.coerceIn(-60f, 60f) / 60f) * (size.width * 0.26f)
                        val offY = (hitbox.offsetYDp.coerceIn(-60f, 60f) / 60f) * (size.height * 0.26f)
                        val hbLeft = cx + offX - hbW / 2f
                        val hbTop = cy + offY - hbH / 2f
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        val stroke = Stroke(width = 2.dp.toPx(), pathEffect = dash)
                        val useCircle = when (hitbox.shape) {
                            HitboxShape.CIRCLE -> true
                            HitboxShape.RECTANGLE -> false
                            HitboxShape.MATCH_VISUAL -> control.shape == ControlShape.CIRCLE || control.shape == ControlShape.RING
                        }
                        if (useCircle) {
                            drawOval(
                                color = TurboAmber.copy(alpha = 0.16f),
                                topLeft = Offset(hbLeft, hbTop),
                                size = Size(hbW, hbH)
                            )
                            drawOval(
                                color = TurboAmber,
                                topLeft = Offset(hbLeft, hbTop),
                                size = Size(hbW, hbH),
                                style = stroke
                            )
                        } else {
                            drawRoundRect(
                                color = TurboAmber.copy(alpha = 0.16f),
                                topLeft = Offset(hbLeft, hbTop),
                                size = Size(hbW, hbH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                            drawRoundRect(
                                color = TurboAmber,
                                topLeft = Offset(hbLeft, hbTop),
                                size = Size(hbW, hbH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                style = stroke
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("■ Visual", color = GeForceLime, fontSize = 9.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text("▢ Touch Hitbox", color = TurboAmber, fontSize = 9.sp, fontFamily = JetBrainsMonoFontFamily)
                    }
                }

                // Hitbox Shape chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(HitboxShape.entries) { shape ->
                        FilterChip(
                            selected = hitbox.shape == shape,
                            onClick = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, shape = shape))) },
                            label = { Text(shape.displayName, fontSize = 11.sp) },
                            modifier = Modifier.testTag("inspector_hitbox_shape_${shape.name.lowercase()}")
                        )
                    }
                }

                // Width Scale
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hitbox Width", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${(hitbox.widthScale * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TurboAmber
                    )
                }
                SmoothSlider(
                    value = hitbox.widthScale.coerceIn(0.35f, 2.50f),
                    onValueChange = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, widthScale = it))) },
                    onValueChangeFinished = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, widthScale = it))) },
                    valueRange = 0.35f..2.50f,
                    accentColor = TurboAmber,
                    modifier = Modifier.testTag("inspector_hitbox_width_slider")
                )

                // Height Scale
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hitbox Height", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${(hitbox.heightScale * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TurboAmber
                    )
                }
                SmoothSlider(
                    value = hitbox.heightScale.coerceIn(0.35f, 2.50f),
                    onValueChange = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, heightScale = it))) },
                    onValueChangeFinished = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, heightScale = it))) },
                    valueRange = 0.35f..2.50f,
                    accentColor = TurboAmber,
                    modifier = Modifier.testTag("inspector_hitbox_height_slider")
                )

                // Offset X
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hitbox Offset X", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${hitbox.offsetXDp.roundToInt()} dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TacticalCyan
                    )
                }
                SmoothSlider(
                    value = hitbox.offsetXDp.coerceIn(-60f, 60f),
                    onValueChange = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, offsetXDp = it))) },
                    onValueChangeFinished = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, offsetXDp = it))) },
                    valueRange = -60f..60f,
                    accentColor = TacticalCyan,
                    modifier = Modifier.testTag("inspector_hitbox_offset_x_slider")
                )

                // Offset Y
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hitbox Offset Y", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${hitbox.offsetYDp.roundToInt()} dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TacticalCyan
                    )
                }
                SmoothSlider(
                    value = hitbox.offsetYDp.coerceIn(-60f, 60f),
                    onValueChange = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, offsetYDp = it))) },
                    onValueChangeFinished = { onChange(control.copy(hitboxConfig = hitbox.copy(enabled = true, offsetYDp = it))) },
                    valueRange = -60f..60f,
                    accentColor = TacticalCyan,
                    modifier = Modifier.testTag("inspector_hitbox_offset_y_slider")
                )

                OutlinedButton(
                    onClick = {
                        onChange(
                            control.copy(
                                hitboxConfig = CustomHitboxConfig(
                                    enabled = true,
                                    widthScale = 1.0f,
                                    heightScale = 1.0f,
                                    offsetXDp = 0f,
                                    offsetYDp = 0f,
                                    shape = HitboxShape.MATCH_VISUAL
                                )
                            )
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("inspector_hitbox_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Hitbox to Visual", fontSize = 12.sp)
                }
            }
        }
    }
}
