package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.data.VibrationMode
import com.example.input.InputBridge
import com.example.model.CommandCatalog
import com.example.model.RadialWheelSlot
import com.example.model.VirtualControl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.ButtonImageCodec
import com.example.util.SystemIntegrations
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Positions the expanded radial wheel visually in the exact center of the window/screen,
 * regardless of where the trigger button sits on the layout, while the user continues
 * controlling selection smoothly from wherever their finger is holding the trigger button.
 */
private object ScreenCenterPopupPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset(
        x = ((windowSize.width - popupContentSize.width) / 2).coerceAtLeast(0),
        y = ((windowSize.height - popupContentSize.height) / 2).coerceAtLeast(0)
    )
}

/**
 * Interactive 4–8 slot Radial Wheel control.
 * Hold the wheel trigger anywhere on screen to visually pop the radial wheel into the
 * center of the screen, slide your finger relative to where you pressed to aim at any
 * slice (with custom per-slot images or key labels), and release to trigger that bind.
 */
@Composable
fun RadialWheelSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    vibrationMode: VibrationMode
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val latestVibration by rememberUpdatedState(vibrationMode)
    val latestControl by rememberUpdatedState(control)
    val slots: List<RadialWheelSlot> = remember(control.radialSlots) {
        if (control.radialSlots.size >= 4) {
            control.radialSlots.take(8)
        } else {
            CommandCatalog.defaultRadialWheelSlots()
        }
    }
    val latestSlots by rememberUpdatedState(slots)

    val slotBitmaps: List<ImageBitmap?> = remember(slots) {
        slots.map { ButtonImageCodec.decodeBase64ToImageBitmap(it.customImageBase64) }
    }

    var isOpen by remember(control.id) { mutableStateOf(false) }
    var highlightedSlot by remember(control.id) { mutableIntStateOf(-1) }
    var dragVector by remember(control.id) { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember(control.id) { mutableStateOf(Offset.Zero) }

    val customBitmap = remember(control.customImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customImageBase64)
    }
    val customPressedBitmap = remember(control.customPressedImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customPressedImageBase64)
    }
    val customBgBitmap = remember(control.customBackgroundBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customBackgroundBase64)
    }
    val customStrokeBitmap = remember(control.customStrokeBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customStrokeBase64)
    }
    val resolvedBgColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF0E141E)
    val resolvedStrokeColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val cancelDeadzonePx = with(density) { 26.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(control.id, slots.size) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            down.consume()
                            isOpen = true
                            highlightedSlot = -1
                            dragVector = Offset.Zero
                            InputBridge.beginOverlayTouch()
                            InputBridge.emitTouchVisualizerRipple(
                                xPx = rootOrigin.x + down.position.x,
                                yPx = rootOrigin.y + down.position.y,
                                accentHex = latestControl.accent.hex,
                                label = latestControl.label.ifBlank { "WHEEL" }
                            )
                            SystemIntegrations.performKeyHaptic(
                                view = view,
                                vibrationMode = latestVibration,
                                controlEnabled = latestControl.hapticOnPress
                            )

                            val origin = down.position
                            var currentIdx = -1
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val tracked = event.changes.firstOrNull { it.id == pointerId }
                                    if (tracked == null || !tracked.pressed) break
                                    tracked.consume()
                                    val dx = tracked.position.x - origin.x
                                    val dy = tracked.position.y - origin.y
                                    dragVector = Offset(dx, dy)
                                    val dist = hypot(dx, dy)
                                    val count = latestSlots.size.coerceAtLeast(4)
                                    val nextIdx = if (dist < cancelDeadzonePx) {
                                        -1
                                    } else {
                                        val deg = ((atan2(dy, dx) * 180.0 / PI) + 360.0 + 90.0) % 360.0
                                        val sweep = 360.0 / count
                                        (((deg + sweep / 2.0) % 360.0) / sweep).toInt().coerceIn(0, count - 1)
                                    }
                                    if (nextIdx != currentIdx) {
                                        currentIdx = nextIdx
                                        highlightedSlot = nextIdx
                                        if (nextIdx >= 0) {
                                            SystemIntegrations.performKeyHaptic(
                                                view = view,
                                                vibrationMode = latestVibration,
                                                controlEnabled = latestControl.hapticOnPress
                                            )
                                        }
                                    }
                                }
                            } finally {
                                val chosen = currentIdx
                                isOpen = false
                                highlightedSlot = -1
                                dragVector = Offset.Zero
                                if (chosen in latestSlots.indices) {
                                    val slot = latestSlots[chosen]
                                    InputBridge.pulseBinding(
                                        sourceLabel = slot.label.ifBlank { slot.binding.codeLabel },
                                        binding = slot.binding,
                                        pulseMs = 80L,
                                        accentHex = latestControl.accent.hex
                                    )
                                }
                                InputBridge.endOverlayTouch()
                            }
                        }
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Resting hub background
        if (control.showBackground && customBgBitmap != null) {
            Image(
                bitmap = customBgBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
                    .clip(CircleShape)
                    .alpha(control.customBackgroundOpacity.coerceIn(0.10f, 1.0f))
            )
        }

        val globalPressHighlight by InputBridge.buttonPressHighlightEnabled.collectAsState()
        val showHubPressTint = isOpen && globalPressHighlight && control.showPressHighlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = control.strokeWidthDp.coerceIn(0.5f, 6.0f).dp.toPx()
            val outerR = (size.minDimension / 2f) - strokePx * 0.5f
            val center = Offset(size.width / 2f, size.height / 2f)

            if (control.showBackground && customBgBitmap == null) {
                drawCircle(
                    color = resolvedBgColor.copy(alpha = if (showHubPressTint) 0.90f else 0.72f),
                    radius = outerR
                )
                drawCircle(
                    color = accentColor.copy(alpha = if (showHubPressTint) 0.34f else 0.14f),
                    radius = outerR
                )
            }

            if (control.showStroke && customStrokeBitmap == null) {
                drawCircle(
                    color = resolvedStrokeColor.copy(alpha = if (showHubPressTint || isSelected) 0.95f else 0.72f),
                    radius = outerR,
                    style = Stroke(width = if (showHubPressTint) strokePx + 1.dp.toPx() else strokePx)
                )
            }

            // Draw clean radial pie spokes inside the hub when no custom icon replaces it
            val activeIcon = if (isOpen && customPressedBitmap != null) customPressedBitmap else customBitmap
            if (activeIcon == null) {
                val spokeCount = slots.size.coerceIn(4, 8)
                val innerR = outerR * 0.30f
                val spokeR = outerR * 0.74f
                drawCircle(
                    color = resolvedStrokeColor.copy(alpha = 0.78f),
                    radius = innerR,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                for (i in 0 until spokeCount) {
                    val angleRad = Math.toRadians((360.0 / spokeCount) * i - 90.0)
                    drawLine(
                        color = resolvedStrokeColor.copy(alpha = 0.55f),
                        start = Offset(
                            center.x + (cos(angleRad) * innerR).toFloat(),
                            center.y + (sin(angleRad) * innerR).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angleRad) * spokeR).toFloat(),
                            center.y + (sin(angleRad) * spokeR).toFloat()
                        ),
                        strokeWidth = 1.3.dp.toPx()
                    )
                }
            }
        }

        val activeIcon = if (isOpen && customPressedBitmap != null) customPressedBitmap else customBitmap
        if (activeIcon != null) {
            val scale = control.customImageScale.coerceIn(0.30f, 1.80f)
            Image(
                bitmap = activeIcon,
                contentDescription = if (control.label.isNotBlank()) control.label else "Radial Wheel",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(CircleShape)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = control.customImageOpacity.coerceIn(0.10f, 1.0f)
                    }
            )
        }

        if (control.showStroke && customStrokeBitmap != null) {
            Image(
                bitmap = customStrokeBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(control.customStrokeOpacity.coerceIn(0.10f, 1.0f))
            )
        }

        if (control.label.isNotBlank()) {
            Text(
                text = control.label,
                color = Color.White,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xA6080C12))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }

        // Expanded radial menu popup: visually centered on the middle of the screen
        // while still controlled from wherever the user's finger is holding the button!
        if (isOpen && !isEditMode) {
            Popup(
                popupPositionProvider = ScreenCenterPopupPositionProvider,
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    clippingEnabled = false
                )
            ) {
                val wheelSizeDp = 256.dp
                val wheelRadiusPx = with(density) { (wheelSizeDp / 2f).toPx() }
                val slotOrbitRadiusPx = wheelRadiusPx * 0.65f
                val maxPointerRadiusPx = wheelRadiusPx * 0.86f

                Box(
                    modifier = Modifier.size(wheelSizeDp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val count = slots.size.coerceIn(4, 8)
                        val sweep = 360f / count
                        val outerR = size.minDimension / 2f - 4.dp.toPx()
                        val innerR = 32.dp.toPx()
                        val center = Offset(size.width / 2f, size.height / 2f)

                        // Wheel disc backdrop
                        drawCircle(
                            color = Color(0xEB090E17),
                            radius = outerR
                        )

                        // Highlighted wedge fill
                        if (highlightedSlot in 0 until count) {
                            val startDeg = -90f + highlightedSlot * sweep - sweep / 2f
                            drawArc(
                                color = accentColor.copy(alpha = 0.38f),
                                startAngle = startDeg,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = Offset(center.x - outerR, center.y - outerR),
                                size = Size(outerR * 2f, outerR * 2f)
                            )
                            drawArc(
                                color = accentColor,
                                startAngle = startDeg,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(center.x - outerR, center.y - outerR),
                                size = Size(outerR * 2f, outerR * 2f),
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Butt)
                            )
                        }

                        // Wedge divider lines
                        for (i in 0 until count) {
                            val sepAngle = Math.toRadians(-90.0 + i * sweep - sweep / 2.0)
                            drawLine(
                                color = Color.White.copy(alpha = 0.16f),
                                start = Offset(
                                    center.x + (cos(sepAngle) * innerR).toFloat(),
                                    center.y + (sin(sepAngle) * innerR).toFloat()
                                ),
                                end = Offset(
                                    center.x + (cos(sepAngle) * outerR).toFloat(),
                                    center.y + (sin(sepAngle) * outerR).toFloat()
                                ),
                                strokeWidth = 1.2.dp.toPx()
                            )
                        }

                        // Outer wheel ring
                        drawCircle(
                            color = accentColor.copy(alpha = 0.72f),
                            radius = outerR,
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // Live thumb-tracking aim ray + glowing cursor mirroring the user's finger delta
                        val rawDist = hypot(dragVector.x, dragVector.y)
                        if (rawDist > 2f) {
                            val clampedDist = rawDist.coerceAtMost(maxPointerRadiusPx)
                            val scale = clampedDist / rawDist
                            val aimPt = Offset(
                                x = center.x + dragVector.x * scale,
                                y = center.y + dragVector.y * scale
                            )
                            drawLine(
                                color = accentColor.copy(alpha = 0.50f),
                                start = center,
                                end = aimPt,
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = accentColor.copy(alpha = 0.35f),
                                radius = 10.dp.toPx(),
                                center = aimPt
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 4.dp.toPx(),
                                center = aimPt
                            )
                        }

                        // Center cancel hub
                        drawCircle(
                            color = Color(0xFF0E1522),
                            radius = innerR
                        )
                        drawCircle(
                            color = if (highlightedSlot < 0) Color(0xFFFF5277) else accentColor.copy(alpha = 0.85f),
                            radius = innerR,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }

                    // Center hub indicator: cancel X or active slot preview
                    if (highlightedSlot !in slots.indices) {
                        Text(
                            text = "✕",
                            color = Color(0xFFFF5277),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    } else {
                        val activeSlot = slots[highlightedSlot]
                        val activeSlotBmp = slotBitmaps.getOrNull(highlightedSlot)
                        if (activeSlotBmp != null) {
                            Image(
                                bitmap = activeSlotBmp,
                                contentDescription = activeSlot.label.ifBlank { activeSlot.binding.codeLabel },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, accentColor, CircleShape)
                            )
                        } else {
                            Text(
                                text = activeSlot.label.ifBlank { activeSlot.binding.codeLabel },
                                color = accentColor,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    // Slot badges / custom images arranged cleanly around the centered ring
                    val count = slots.size.coerceIn(4, 8)
                    val sweep = 360.0 / count
                    slots.forEachIndexed { idx, slot ->
                        val angleRad = Math.toRadians(-90.0 + idx * sweep)
                        val ox = (cos(angleRad) * slotOrbitRadiusPx).roundToInt()
                        val oy = (sin(angleRad) * slotOrbitRadiusPx).roundToInt()
                        val isActiveSlot = highlightedSlot == idx
                        val slotBmp = slotBitmaps.getOrNull(idx)

                        if (slotBmp != null) {
                            val imgSize = if (isActiveSlot) 48.dp else 42.dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.offset { IntOffset(ox, oy) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(imgSize)
                                        .clip(CircleShape)
                                        .background(Color(0xCC0D131F))
                                        .border(
                                            width = if (isActiveSlot) 2.2.dp else 1.2.dp,
                                            color = if (isActiveSlot) Color.White else accentColor.copy(alpha = 0.6f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = slotBmp,
                                        contentDescription = slot.label.ifBlank { slot.binding.codeLabel },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (slot.label.isNotBlank()) {
                                    Text(
                                        text = slot.label,
                                        color = if (isActiveSlot) Color(0xFF080D14) else Color.White,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (isActiveSlot) accentColor else Color(0xCC0A0F18))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(ox, oy) }
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isActiveSlot) accentColor else Color(0xCC131C2B))
                                    .border(
                                        width = if (isActiveSlot) 1.8.dp else 1.dp,
                                        color = if (isActiveSlot) Color.White else accentColor.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = slot.label.ifBlank { slot.binding.codeLabel },
                                    color = if (isActiveSlot) Color(0xFF080D14) else Color.White,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
