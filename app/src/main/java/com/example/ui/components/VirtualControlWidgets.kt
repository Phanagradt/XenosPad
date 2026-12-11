package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.HitboxUnionLayout
import com.example.capture.ScreenMirrorBridge
import com.example.data.VibrationMode
import com.example.input.InputBridge
import com.example.model.AxisPair
import com.example.model.CommandCatalog
import com.example.model.ControlShape
import com.example.model.ControlType
import com.example.model.ControllerNotation
import com.example.model.ControllerProfile
import com.example.model.TouchpadMode
import com.example.model.TriggerBehavior
import com.example.model.VirtualControl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.ButtonImageCodec
import com.example.util.SystemIntegrations
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

fun computeControlDimensionsDp(control: VirtualControl): Pair<Float, Float> {
    val isBgPad = control.controlType == ControlType.INVISIBLE_TOUCHPAD
    val isMirrorPanel = control.controlType == ControlType.SCREEN_MIRROR
    val baseW = when {
        isMirrorPanel -> control.sizeDp * 1.35f
        control.shape == ControlShape.PILL -> control.sizeDp * 1.45f
        control.shape == ControlShape.PADDLE -> control.sizeDp * 1.35f
        control.shape == ControlShape.KEYCAP -> control.sizeDp * 1.08f
        control.shape == ControlShape.TOUCHPAD_RECT -> control.sizeDp * 1.45f
        else -> control.sizeDp
    }
    val baseH = when {
        isMirrorPanel -> control.sizeDp
        control.shape == ControlShape.PILL -> control.sizeDp * 0.78f
        control.shape == ControlShape.PADDLE -> control.sizeDp * 0.84f
        control.shape == ControlShape.KEYCAP -> control.sizeDp * 0.94f
        control.shape == ControlShape.TOUCHPAD_RECT -> control.sizeDp
        else -> control.sizeDp
    }
    val maxScale = when {
        isBgPad -> 4.5f
        isMirrorPanel -> 3.6f
        else -> 2.6f
    }
    val maxDim = when {
        isBgPad -> 960f
        isMirrorPanel -> 520f
        else -> 360f
    }
    val w = (baseW * control.widthScale.coerceIn(0.45f, maxScale)).coerceIn(30f, maxDim)
    val h = (baseH * control.heightScale.coerceIn(0.45f, maxScale)).coerceIn(30f, maxDim)
    return w to h
}

fun buildControlBadgeText(
    control: VirtualControl,
    displayCode: String,
    isToggled: Boolean
): String {
    if (control.controlType == ControlType.CANCEL_AIM ||
        control.controlType == ControlType.LAYER_TOGGLE ||
        control.controlType == ControlType.INVISIBLE_TOUCHPAD ||
        control.controlType == ControlType.RADIAL_WHEEL ||
        control.controlType == ControlType.SCREEN_MIRROR
    ) {
        return ""
    }
    return if (control.label.isNotBlank() && control.label != displayCode) displayCode else ""
}

@Composable
fun VirtualControlCanvasItem(
    control: VirtualControl,
    notation: ControllerNotation,
    globalOpacity: Float,
    vibrationMode: VibrationMode,
    isEditMode: Boolean,
    isSelected: Boolean,
    isPressed: Boolean,
    isToggled: Boolean,
    onSelect: () -> Unit,
    onDragDelta: (dxPx: Float, dyPx: Float) -> Unit,
    modifier: Modifier = Modifier,
    activeProfile: ControllerProfile? = null
) {
    val view = LocalView.current
    val currentVibration by rememberUpdatedState(vibrationMode)
    val currentControl by rememberUpdatedState(control)
    val currentProfile by rememberUpdatedState(activeProfile)

    val effectiveAlpha = (control.opacity * globalOpacity).coerceIn(0.18f, 1.0f)
    val accentColor = Color(control.accent.hex)

    val displayCode = remember(control.binding, notation) {
        CommandCatalog.formatFaceLabel(control.binding, notation)
    }

    var isTurboHolding by remember(control.id) { mutableStateOf(false) }

    LaunchedEffect(isTurboHolding, control.behavior, control.turboRateHz, isEditMode) {
        if (!isEditMode && isTurboHolding && control.behavior == TriggerBehavior.TURBO) {
            val intervalMs = (1000L / control.turboRateHz.coerceIn(2, 24)).coerceAtLeast(35L)
            while (isTurboHolding) {
                InputBridge.pulseTurbo(
                    sourceLabel = currentControl.label,
                    binding = currentControl.binding,
                    extraBindings = currentControl.comboExtraBindings
                )
                delay(intervalMs)
            }
        }
    }

    val density = LocalDensity.current
    val (widthDpRaw, heightDpRaw) = computeControlDimensionsDp(control)
    val widthDp = widthDpRaw.dp
    val heightDp = heightDpRaw.dp
    val supportsCustomHitbox = control.controlType == ControlType.BUTTON ||
        control.controlType == ControlType.SHOULDER_PADDLE ||
        control.controlType == ControlType.LAYER_TOGGLE
    val hitboxLayout = remember(widthDpRaw, heightDpRaw, control.hitboxConfig, density.density, supportsCustomHitbox, isEditMode) {
        if (!isEditMode && supportsCustomHitbox && control.hitboxConfig?.enabled == true) {
            ScreenMirrorBridge.computeHitboxUnionLayout(
                visualWidthPx = widthDpRaw * density.density,
                visualHeightPx = heightDpRaw * density.density,
                hitbox = control.hitboxConfig,
                density = density.density
            )
        } else {
            null
        }
    }

    if (control.controlType == ControlType.CANCEL_AIM && !isEditMode) {
        val isAimHoldActive by InputBridge.isAimHoldActive.collectAsState()
        if (!isAimHoldActive) {
            DisposableEffect(control.id) {
                InputBridge.unregisterCancelZone(control.id)
                onDispose { InputBridge.unregisterCancelZone(control.id) }
            }
            return
        }
    }

    val boxAlpha = when {
        control.controlType == ControlType.INVISIBLE_TOUCHPAD && !isEditMode -> 1f
        isEditMode -> 0.96f
        else -> effectiveAlpha
    }

    val outerWidthDp = if (hitboxLayout != null && hitboxLayout.isCustomActive) {
        (hitboxLayout.unionWidthPx / density.density).dp
    } else {
        widthDp
    }
    val outerHeightDp = if (hitboxLayout != null && hitboxLayout.isCustomActive) {
        (hitboxLayout.unionHeightPx / density.density).dp
    } else {
        heightDp
    }

    Box(
        modifier = modifier
            .size(width = outerWidthDp, height = outerHeightDp)
            .alpha(boxAlpha)
            .testTag("virtual_control_${control.id}"),
        contentAlignment = if (hitboxLayout != null && hitboxLayout.isCustomActive) Alignment.TopStart else Alignment.Center
    ) {
        when (control.controlType) {
            ControlType.ANALOG_STICK -> {
                AnalogStickSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    vibrationMode = currentVibration
                )
            }
            ControlType.TOUCHPAD -> {
                TouchpadSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    isInvisibleBackground = false
                )
            }
            ControlType.INVISIBLE_TOUCHPAD -> {
                TouchpadSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    isInvisibleBackground = true
                )
            }
            ControlType.CANCEL_AIM -> {
                CancelAimButtonSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    vibrationMode = currentVibration
                )
            }
            ControlType.LAYER_TOGGLE -> {
                LayerToggleButtonSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    vibrationMode = currentVibration,
                    activeProfile = currentProfile,
                    hitboxLayout = hitboxLayout
                )
            }
            ControlType.RADIAL_WHEEL -> {
                RadialWheelSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    vibrationMode = currentVibration
                )
            }
            ControlType.SCREEN_MIRROR -> {
                StandaloneMirrorSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected
                )
            }
            ControlType.DPAD_CLUSTER, ControlType.WASD_CLUSTER -> {
                DirectionalPadSurface(
                    control = control,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    vibrationMode = currentVibration
                )
            }
            else -> {
                ActionButtonSurface(
                    control = control,
                    displayCode = displayCode,
                    accentColor = accentColor,
                    isEditMode = isEditMode,
                    isSelected = isSelected,
                    isPressed = isPressed || isTurboHolding,
                    isToggled = isToggled,
                    vibrationMode = currentVibration,
                    hitboxLayout = hitboxLayout,
                    onPressStart = {
                        SystemIntegrations.performKeyHaptic(
                            view = view,
                            vibrationMode = currentVibration,
                            controlEnabled = currentControl.hapticOnPress
                        )
                        val extras = currentControl.comboExtraBindings
                        when (currentControl.behavior) {
                            TriggerBehavior.HOLD -> {
                                InputBridge.pressControlWithCombos(
                                    currentControl.id,
                                    currentControl.label,
                                    currentControl.binding,
                                    extras
                                )
                            }
                            TriggerBehavior.HOLD_AIM_RELEASE_FIRE -> {
                                InputBridge.pressControlWithCombos(
                                    currentControl.id,
                                    currentControl.label,
                                    currentControl.binding,
                                    extras
                                )
                            }
                            TriggerBehavior.TOGGLE -> {
                                InputBridge.toggleControl(
                                    controlId = currentControl.id,
                                    sourceLabel = currentControl.label,
                                    binding = currentControl.binding,
                                    extraBindings = currentControl.comboExtraBindings,
                                    disableOnOtherToggle = currentControl.disableOnOtherToggle
                                )
                            }
                            TriggerBehavior.TURBO -> {
                                isTurboHolding = true
                            }
                        }
                    },
                    onPressEnd = {
                        val extras = currentControl.comboExtraBindings
                        when (currentControl.behavior) {
                            TriggerBehavior.HOLD -> {
                                InputBridge.releaseControlWithCombos(
                                    currentControl.id,
                                    currentControl.label,
                                    currentControl.binding,
                                    extras
                                )
                            }
                            TriggerBehavior.HOLD_AIM_RELEASE_FIRE -> {
                                val fireBinding = currentControl.releaseBinding
                                    ?: InputBridge.defaultReleaseFireBindingFor(currentControl.binding)
                                InputBridge.triggerReleaseFireAndEndAim(
                                    controlId = currentControl.id,
                                    sourceLabel = currentControl.label,
                                    aimBinding = currentControl.binding,
                                    fireBinding = fireBinding,
                                    pulseMs = currentControl.releasePulseMs.toLong()
                                )
                                if (extras.isNotEmpty()) {
                                    InputBridge.releaseControlWithCombos(
                                        currentControl.id,
                                        currentControl.label,
                                        currentControl.binding,
                                        extras
                                    )
                                }
                            }
                            TriggerBehavior.TURBO -> {
                                isTurboHolding = false
                            }
                            TriggerBehavior.TOGGLE -> Unit
                        }
                    }
                )
            }
        }

        if (isEditMode && isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 2.dp,
                        color = Color(0xFF8CE000),
                        shape = RoundedCornerShape(14.dp)
                    )
            )
        }
    }
}

@Composable
private fun ActionButtonSurface(
    control: VirtualControl,
    displayCode: String,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    isPressed: Boolean,
    isToggled: Boolean,
    vibrationMode: VibrationMode,
    hitboxLayout: HitboxUnionLayout? = null,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var isLocallyPressed by remember(control.id) { mutableStateOf(false) }
    var buttonOriginInRoot by remember(control.id) { mutableStateOf(Offset.Zero) }
    var lastTapUpMs by remember(control.id) { mutableStateOf(0L) }
    var pendingSingleTapJob by remember(control.id) { mutableStateOf<Job?>(null) }
    val globalPressHighlight by InputBridge.buttonPressHighlightEnabled.collectAsState()
    val active = isPressed || isLocallyPressed || isToggled
    val showPressTint = active && globalPressHighlight && control.showPressHighlight
    val fillAlpha = if (showPressTint) 0.42f else 0.16f
    val borderColor = if (showPressTint) accentColor else accentColor.copy(alpha = 0.72f)
    val latestOnPressStart by rememberUpdatedState(onPressStart)
    val latestOnPressEnd by rememberUpdatedState(onPressEnd)
    val latestControl by rememberUpdatedState(control)
    val latestVibration by rememberUpdatedState(vibrationMode)
    val dragStickRadiusPx = with(density) { 46.dp.toPx() }.coerceAtLeast(24f)

    DisposableEffect(control.id) {
        onDispose { pendingSingleTapJob?.cancel() }
    }

    val touchModifier = if (!isEditMode) {
        Modifier.pointerInput(
            control.id,
            control.behavior,
            control.dragToAimEnabled,
            control.dragAimMode,
            control.dragAimSensitivity,
            control.dragAimInvertY,
            control.holdBinding,
            control.doubleTapBinding,
            control.dualActionHoldMs,
            control.comboExtraBindings,
            control.hitboxConfig
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val hb = latestControl.hitboxConfig
                if (hb != null && hb.enabled && !ScreenMirrorBridge.isPointInsideHitbox(
                        localX = down.position.x,
                        localY = down.position.y,
                        hitboxWidthPx = size.width.toFloat(),
                        hitboxHeightPx = size.height.toFloat(),
                        hitboxShape = hb.shape,
                        visualShape = latestControl.shape
                    )
                ) {
                    return@awaitEachGesture
                }
                val pointerId = down.id
                down.consume()
                isLocallyPressed = true
                InputBridge.beginOverlayTouch()
                InputBridge.emitTouchVisualizerRipple(
                    xPx = buttonOriginInRoot.x + down.position.x,
                    yPx = buttonOriginInRoot.y + down.position.y,
                    accentHex = latestControl.accent.hex,
                    label = latestControl.label.ifBlank { latestControl.binding.codeLabel }
                )

                val dualHoldBinding = latestControl.holdBinding
                val dualDoubleTapBinding = latestControl.doubleTapBinding
                val useDualGestureMode = (dualHoldBinding != null || dualDoubleTapBinding != null) &&
                    latestControl.behavior == TriggerBehavior.HOLD &&
                    !latestControl.dragToAimEnabled

                if (useDualGestureMode) {
                    SystemIntegrations.performKeyHaptic(
                        view = view,
                        vibrationMode = latestVibration,
                        controlEnabled = latestControl.hapticOnPress
                    )
                    var holdTriggered = false
                    val holdJob = if (dualHoldBinding != null) {
                        scope.launch {
                            delay(latestControl.dualActionHoldMs.coerceIn(150, 650).toLong())
                            holdTriggered = true
                            SystemIntegrations.performKeyHaptic(
                                view = view,
                                vibrationMode = latestVibration,
                                controlEnabled = latestControl.hapticOnPress
                            )
                            InputBridge.pressControl(
                                controlId = "${latestControl.id}_hold",
                                sourceLabel = "${latestControl.label.ifBlank { latestControl.binding.codeLabel }} (Hold)",
                                binding = dualHoldBinding
                            )
                        }
                    } else null

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val tracked = event.changes.firstOrNull { it.id == pointerId }
                            if (tracked == null || !tracked.pressed) break
                            tracked.consume()
                        }
                    } finally {
                        holdJob?.cancel()
                        isLocallyPressed = false
                        if (holdTriggered && dualHoldBinding != null) {
                            InputBridge.releaseControl(
                                controlId = "${latestControl.id}_hold",
                                sourceLabel = "${latestControl.label.ifBlank { latestControl.binding.codeLabel }} (Hold)",
                                binding = dualHoldBinding
                            )
                        } else {
                            val now = System.currentTimeMillis()
                            if (dualDoubleTapBinding != null && (now - lastTapUpMs) in 1L..270L) {
                                pendingSingleTapJob?.cancel()
                                pendingSingleTapJob = null
                                lastTapUpMs = 0L
                                InputBridge.pulseBinding(
                                    sourceLabel = "${latestControl.label.ifBlank { latestControl.binding.codeLabel }} (2x)",
                                    binding = dualDoubleTapBinding,
                                    pulseMs = 80L,
                                    accentHex = latestControl.accent.hex
                                )
                            } else if (dualDoubleTapBinding != null) {
                                lastTapUpMs = now
                                pendingSingleTapJob?.cancel()
                                pendingSingleTapJob = scope.launch {
                                    delay(215L)
                                    InputBridge.pulseBinding(
                                        sourceLabel = latestControl.label.ifBlank { latestControl.binding.codeLabel },
                                        binding = latestControl.binding,
                                        extraBindings = latestControl.comboExtraBindings,
                                        pulseMs = 75L,
                                        accentHex = latestControl.accent.hex
                                    )
                                }
                            } else {
                                InputBridge.pulseBinding(
                                    sourceLabel = latestControl.label.ifBlank { latestControl.binding.codeLabel },
                                    binding = latestControl.binding,
                                    extraBindings = latestControl.comboExtraBindings,
                                    pulseMs = 75L,
                                    accentHex = latestControl.accent.hex
                                )
                            }
                        }
                        InputBridge.endOverlayTouch()
                    }
                    return@awaitEachGesture
                }

                val supportsCancel = latestControl.dragToAimEnabled ||
                    latestControl.behavior == TriggerBehavior.HOLD_AIM_RELEASE_FIRE
                if (supportsCancel) {
                    InputBridge.beginAimHold(
                        controlId = latestControl.id,
                        sourceLabel = latestControl.label,
                        binding = latestControl.binding
                    )
                }
                latestOnPressStart()

                val dragEnabled = latestControl.dragToAimEnabled
                val dragMode = latestControl.dragAimMode
                var anchorPos = down.position
                var prevPos = down.position
                var netDx = 0f
                var netDy = 0f
                var didAimMove = false
                var hoveringCancel = false

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val tracked = event.changes.firstOrNull { it.id == pointerId }
                        if (tracked == null || !tracked.pressed) {
                            break
                        }
                        tracked.consume()

                        if (supportsCancel) {
                            val rootX = buttonOriginInRoot.x + tracked.position.x
                            val rootY = buttonOriginInRoot.y + tracked.position.y
                            val nowHovering = InputBridge.isPointInCancelZone(rootX, rootY)
                            if (nowHovering != hoveringCancel) {
                                hoveringCancel = nowHovering
                                InputBridge.setHoveringCancelZone(nowHovering)
                            }
                        }

                        if (dragEnabled) {
                            val dx = tracked.position.x - prevPos.x
                            val dy = tracked.position.y - prevPos.y
                            prevPos = tracked.position
                            if (dragMode == TouchpadMode.MOUSE) {
                                if (dx != 0f || dy != 0f) {
                                    didAimMove = true
                                    netDx += dx
                                    netDy += dy
                                    InputBridge.updateTouchpadMouseMove(
                                        controlId = latestControl.id,
                                        sourceLabel = "${latestControl.label} Aim",
                                        axisPair = AxisPair.TOUCHPAD_DIRECT_PASS,
                                        deltaXPx = dx,
                                        deltaYPx = dy,
                                        sensitivity = latestControl.dragAimSensitivity,
                                        invertY = latestControl.dragAimInvertY,
                                        isFlickInertia = false,
                                        active = true
                                    )
                                }
                            } else {
                                var adx = tracked.position.x - anchorPos.x
                                var ady = tracked.position.y - anchorPos.y
                                var dist = hypot(adx, ady)
                                if (dist > dragStickRadiusPx) {
                                    // Follow-anchor: pull anchor smoothly behind finger so reversing direction has zero lag
                                    val pull = dist - dragStickRadiusPx
                                    anchorPos = Offset(
                                        anchorPos.x + (adx / dist) * pull,
                                        anchorPos.y + (ady / dist) * pull
                                    )
                                    adx = tracked.position.x - anchorPos.x
                                    ady = tracked.position.y - anchorPos.y
                                    dist = hypot(adx, ady)
                                }
                                val clamped = dist.coerceAtMost(dragStickRadiusPx)
                                val angle = kotlin.math.atan2(ady, adx)
                                val nx = if (dragStickRadiusPx > 0f) (clamped * cos(angle)) / dragStickRadiusPx else 0f
                                val ny = if (dragStickRadiusPx > 0f) (clamped * sin(angle)) / dragStickRadiusPx else 0f
                                didAimMove = true
                                InputBridge.updateAnalogStick(
                                    axisPair = AxisPair.RIGHT_STICK,
                                    sourceLabel = "${latestControl.label} Aim",
                                    rawX = nx,
                                    rawY = if (latestControl.dragAimInvertY) -ny else ny,
                                    deadzone = latestControl.deadzone,
                                    sensitivity = latestControl.dragAimSensitivity,
                                    active = true
                                )
                            }
                        }
                    }
                } finally {
                    isLocallyPressed = false
                    if (hoveringCancel) {
                        InputBridge.setHoveringCancelZone(false)
                        InputBridge.cancelActiveAimHolds()
                    }
                    val wasCancelled = if (supportsCancel) {
                        InputBridge.consumeCancelledAimHold(latestControl.id)
                    } else {
                        false
                    }
                    if (supportsCancel) {
                        InputBridge.endAimHold(latestControl.id)
                    }
                    if (dragEnabled && didAimMove) {
                        if (dragMode == TouchpadMode.MOUSE) {
                            if (!wasCancelled && !InputBridge.hasWebInputSink()) {
                                InputBridge.commitTouchpadFlickSwipe(
                                    sourceLabel = "${latestControl.label} Aim",
                                    totalDeltaXPx = netDx,
                                    totalDeltaYPx = netDy,
                                    sensitivity = latestControl.dragAimSensitivity,
                                    invertY = latestControl.dragAimInvertY
                                )
                            }
                            InputBridge.endTouchpadMouseMove()
                        } else {
                            InputBridge.updateAnalogStick(
                                axisPair = AxisPair.RIGHT_STICK,
                                sourceLabel = "${latestControl.label} Aim",
                                rawX = 0f,
                                rawY = 0f,
                                deadzone = latestControl.deadzone,
                                sensitivity = latestControl.dragAimSensitivity,
                                active = false
                            )
                        }
                    }
                    if (!wasCancelled) {
                        latestOnPressEnd()
                    }
                    InputBridge.endOverlayTouch()
                }
            }
        }
    } else {
        Modifier
    }

    val customBitmap = remember(control.customImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customImageBase64)
    }
    val customPressedBitmap = remember(control.customPressedImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customPressedImageBase64)
    }
    val activeIconBitmap = if (active && customPressedBitmap != null) customPressedBitmap else customBitmap
    val customBgBitmap = remember(control.customBackgroundBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customBackgroundBase64)
    }
    val customStrokeBitmap = remember(control.customStrokeBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customStrokeBase64)
    }
    val clipShape = remember(control.shape) { shapeForControl(control.shape) }
    val resolvedBgBaseColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF0E141E)
    val resolvedStrokeBaseColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val effectiveBorderColor = if (showPressTint) resolvedStrokeBaseColor else resolvedStrokeBaseColor.copy(alpha = 0.78f)
    val imageScale = control.customImageScale.coerceIn(0.30f, 1.80f)
    val imageOpacity = control.customImageOpacity.coerceIn(0.10f, 1.0f)

    val mirrorCfg = control.mirrorConfig?.takeIf { it.enabled }
    val hideBaseForMirror = mirrorCfg != null && mirrorCfg.hideUnderlyingVisuals
    val useSeparateHitbox = hitboxLayout != null && hitboxLayout.isCustomActive && !isEditMode

    val visualContainerModifier = if (useSeparateHitbox && hitboxLayout != null) {
        Modifier
            .offset {
                IntOffset(
                    hitboxLayout.visualLeftInUnionPx.roundToInt(),
                    hitboxLayout.visualTopInUnionPx.roundToInt()
                )
            }
            .size(
                width = (hitboxLayout.visualWidthPx / density.density).dp,
                height = (hitboxLayout.visualHeightPx / density.density).dp
            )
    } else {
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                buttonOriginInRoot = coords.positionInRoot()
            }
            .then(touchModifier)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = visualContainerModifier,
            contentAlignment = Alignment.Center
        ) {
        // Layer 1: Custom uploaded button background image (if present and background enabled)
        if (control.showBackground && !hideBaseForMirror && customBgBitmap != null) {
            Image(
                bitmap = customBgBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(1.dp)
                    .clip(clipShape)
                    .alpha(control.customBackgroundOpacity.coerceIn(0.10f, 1.0f))
            )
        }

        // Layer 2: Vector background fill (when showBackground is true)
        if (control.showBackground && !hideBaseForMirror) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseStrokePx = control.strokeWidthDp.coerceIn(0.5f, 6.0f).dp.toPx()
                val strokePx = if (showPressTint) (baseStrokePx + 1.0.dp.toPx()) else baseStrokePx
                val hasAnyArtwork = customBitmap != null || customBgBitmap != null
                val surfaceBaseAlpha = when {
                    customBgBitmap != null -> 0.12f
                    customBitmap != null -> 0.28f
                    else -> 0.78f
                }
                val accentOverlayAlpha = if (hasAnyArtwork) (if (showPressTint) 0.28f else 0.05f) else fillAlpha
                when (control.shape) {
                    ControlShape.CIRCLE, ControlShape.RING -> {
                        val radius = (size.minDimension / 2f) - strokePx * 0.5f
                        drawCircle(color = resolvedBgBaseColor.copy(alpha = surfaceBaseAlpha), radius = radius)
                        drawCircle(color = accentColor.copy(alpha = accentOverlayAlpha), radius = radius)
                    }
                    ControlShape.HEX -> {
                        val path = buildHexagonPath(size.width, size.height, strokePx * 0.5f)
                        drawPath(path, resolvedBgBaseColor.copy(alpha = surfaceBaseAlpha))
                        drawPath(path, accentColor.copy(alpha = accentOverlayAlpha))
                    }
                    ControlShape.PADDLE -> {
                        val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                        val inset = strokePx * 0.5f
                        drawRoundRect(
                            color = resolvedBgBaseColor.copy(alpha = surfaceBaseAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = accentColor.copy(alpha = accentOverlayAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                    }
                    ControlShape.KEYCAP -> {
                        val corner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
                        val inset = strokePx * 0.5f
                        drawRoundRect(
                            color = resolvedBgBaseColor.copy(alpha = surfaceBaseAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = accentColor.copy(alpha = accentOverlayAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                    }
                    else -> {
                        val corner = CornerRadius(size.height / 2f, size.height / 2f)
                        val inset = strokePx * 0.5f
                        drawRoundRect(
                            color = resolvedBgBaseColor.copy(alpha = surfaceBaseAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                        drawRoundRect(
                            color = accentColor.copy(alpha = accentOverlayAlpha),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        // Layer 2.5: Live 30 FPS Screen Region Mirror (when enabled on this button)
        if (mirrorCfg != null) {
            ButtonMirrorFeedLayer(
                mirrorConfig = mirrorCfg,
                isEditMode = isEditMode,
                accentColor = accentColor,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 3: Custom icon artwork (or pressed-state artwork when active) with independent size scale & opacity
        if (activeIconBitmap != null && !hideBaseForMirror) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(clipShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = activeIconBitmap,
                    contentDescription = if (control.label.isNotBlank()) "${control.label} custom icon" else "Custom button icon",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pressBoost = if (active) 1.05f else 1.0f
                            scaleX = imageScale * pressBoost
                            scaleY = imageScale * pressBoost
                            alpha = imageOpacity
                        }
                )
            }
        }

        // Active press highlight glow (skipped when Press Highlight Tint is disabled)
        if (showPressTint) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(clipShape)
                    .background(accentColor.copy(alpha = if (customPressedBitmap != null) 0.10f else 0.24f))
            )
        }

        // Layer 4: Custom uploaded stroke/frame image OR vector stroke border (when showStroke is true)
        if (control.showStroke) {
            if (customStrokeBitmap != null) {
                Image(
                    bitmap = customStrokeBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(control.customStrokeOpacity.coerceIn(0.10f, 1.0f))
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseStrokePx = control.strokeWidthDp.coerceIn(0.5f, 6.0f).dp.toPx()
                    val strokePx = if (showPressTint) (baseStrokePx + 1.0.dp.toPx()) else baseStrokePx
                    when (control.shape) {
                        ControlShape.CIRCLE, ControlShape.RING -> {
                            val radius = (size.minDimension / 2f) - strokePx * 0.5f
                            drawCircle(
                                color = effectiveBorderColor,
                                radius = radius,
                                style = Stroke(width = strokePx)
                            )
                        }
                        ControlShape.HEX -> {
                            val path = buildHexagonPath(size.width, size.height, strokePx * 0.5f)
                            drawPath(path, effectiveBorderColor, style = Stroke(width = strokePx))
                        }
                        ControlShape.PADDLE -> {
                            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                            drawRoundRect(
                                color = effectiveBorderColor,
                                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = corner,
                                style = Stroke(width = strokePx)
                            )
                        }
                        ControlShape.KEYCAP -> {
                            val corner = CornerRadius(11.dp.toPx(), 11.dp.toPx())
                            val inset = strokePx + 3.dp.toPx()
                            if (customBitmap == null && customBgBitmap == null && control.showBackground) {
                                drawRoundRect(
                                    color = effectiveBorderColor.copy(alpha = 0.30f),
                                    topLeft = Offset(inset, inset),
                                    size = Size(
                                        (size.width - inset * 2).coerceAtLeast(4f),
                                        (size.height - inset * 2.3f).coerceAtLeast(4f)
                                    ),
                                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }
                            drawRoundRect(
                                color = effectiveBorderColor,
                                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = corner,
                                style = Stroke(width = strokePx)
                            )
                        }
                        else -> {
                            val corner = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = effectiveBorderColor,
                                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                                size = Size(size.width - strokePx, size.height - strokePx),
                                cornerRadius = corner,
                                style = Stroke(width = strokePx)
                            )
                        }
                    }
                }
            }
        }

        // Layer 5: Label & Badge — completely hidden (NO empty dark pill/line!) when label is blank and badge is empty
        val badge = buildControlBadgeText(control, displayCode, isToggled)
        val hasVisibleText = !hideBaseForMirror && (control.label.isNotBlank() || badge.isNotEmpty())
        if (hasVisibleText) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .then(
                        if (customBitmap != null || customBgBitmap != null || mirrorCfg != null) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xA6080C12))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        } else {
                            Modifier
                        }
                    )
            ) {
                if (control.label.isNotBlank()) {
                    Text(
                        text = control.label,
                        color = if (active) Color.White else Color(0xFFF0F4FA),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (control.label.length > 4) 11.sp else 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                if (badge.isNotEmpty()) {
                    Text(
                        text = badge,
                        color = accentColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (isToggled && !isEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8CE000))
            )
        } else if (isEditMode && isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8CE000))
            )
        }
        } // end visualContainer Box

        // Independent invisible Custom Touch Hitbox receiver (does NOT affect visual size or position)
        if (useSeparateHitbox && hitboxLayout != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            hitboxLayout.hitboxLeftInUnionPx.roundToInt(),
                            hitboxLayout.hitboxTopInUnionPx.roundToInt()
                        )
                    }
                    .size(
                        width = (hitboxLayout.hitboxWidthPx / density.density).dp,
                        height = (hitboxLayout.hitboxHeightPx / density.density).dp
                    )
                    .onGloballyPositioned { coords ->
                        buttonOriginInRoot = coords.positionInRoot()
                    }
                    .then(touchModifier)
            )
        }
    }
}

@Composable
private fun AnalogStickSurface(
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
    var stickX by remember(control.id) { mutableFloatStateOf(0f) }
    var stickY by remember(control.id) { mutableFloatStateOf(0f) }
    var isActive by remember(control.id) { mutableStateOf(false) }
    var isAutoSprintLocked by remember(control.id) { mutableStateOf(false) }
    var isHoveringSprintLock by remember(control.id) { mutableStateOf(false) }
    var floatingAnchorX by remember(control.id) { mutableFloatStateOf(0f) }
    var floatingAnchorY by remember(control.id) { mutableFloatStateOf(0f) }
    var rootOrigin by remember(control.id) { mutableStateOf(Offset.Zero) }

    val customThumbBitmap = remember(control.customImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customImageBase64)
    }
    val customPressedThumbBitmap = remember(control.customPressedImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customPressedImageBase64)
    }
    val customBgBitmap = remember(control.customBackgroundBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customBackgroundBase64)
    }
    val customStrokeBitmap = remember(control.customStrokeBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customStrokeBase64)
    }
    val resolvedBgColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF0C121B)
    val resolvedStrokeColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val thumbScale = control.customImageScale.coerceIn(0.30f, 1.80f)
    val thumbOpacity = control.customImageOpacity.coerceIn(0.10f, 1.0f)
    val bgOpacity = control.customBackgroundOpacity.coerceIn(0.10f, 1.0f)
    val strokeOpacity = control.customStrokeOpacity.coerceIn(0.10f, 1.0f)
    val baseStrokeDp = control.strokeWidthDp.coerceIn(0.5f, 6.0f)

    DisposableEffect(control.id) {
        onDispose {
            if (isAutoSprintLocked) {
                isAutoSprintLocked = false
                latestControl.autoSprintBonusBinding?.let { bonus ->
                    InputBridge.releaseControl("${latestControl.id}_autosprint", "Auto-Sprint", bonus)
                }
                InputBridge.updateAnalogStick(
                    axisPair = latestControl.binding.axisPair,
                    sourceLabel = latestControl.label,
                    rawX = 0f,
                    rawY = 0f,
                    deadzone = latestControl.deadzone,
                    sensitivity = latestControl.sensitivity,
                    active = false
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() },
        contentAlignment = Alignment.Center
    ) {
        val baseDiameterDp = minOf(maxWidth, maxHeight)
        val radiusPx = with(density) { (baseDiameterDp / 2f).toPx() }
        val thumbRadiusPx = radiusPx * 0.36f
        val thumbDiameterDp = baseDiameterDp * 0.36f
        val maxTravel = (radiusPx - thumbRadiusPx).coerceAtLeast(12f)
        val engaged = isActive || isAutoSprintLocked

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isEditMode) {
                        Modifier.pointerInput(
                            control.id,
                            control.deadzone,
                            control.sensitivity,
                            control.floatingAnalogEnabled,
                            control.autoSprintEnabled,
                            control.autoSprintBonusBinding,
                            maxTravel
                        ) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                down.consume()

                                // If Auto-Sprint Lock was active, touching the stick unlocks it cleanly
                                if (isAutoSprintLocked) {
                                    isAutoSprintLocked = false
                                    latestControl.autoSprintBonusBinding?.let { bonus ->
                                        InputBridge.releaseControl("${latestControl.id}_autosprint", "Auto-Sprint", bonus)
                                    }
                                }

                                isActive = true
                                isHoveringSprintLock = false
                                InputBridge.beginOverlayTouch()
                                InputBridge.emitTouchVisualizerRipple(
                                    xPx = rootOrigin.x + down.position.x,
                                    yPx = rootOrigin.y + down.position.y,
                                    accentHex = latestControl.accent.hex,
                                    label = latestControl.label.ifBlank { "STICK" }
                                )
                                SystemIntegrations.performKeyHaptic(
                                    view = view,
                                    vibrationMode = latestVibration,
                                    controlEnabled = latestControl.hapticOnPress
                                )

                                val boxCenter = Offset(size.width / 2f, size.height / 2f)
                                val anchor = if (latestControl.floatingAnalogEnabled) {
                                    val maxAnchorX = ((size.width / 2f) - radiusPx * 0.35f).coerceAtLeast(0f)
                                    val maxAnchorY = ((size.height / 2f) - radiusPx * 0.35f).coerceAtLeast(0f)
                                    val ax = (down.position.x - boxCenter.x).coerceIn(-maxAnchorX, maxAnchorX)
                                    val ay = (down.position.y - boxCenter.y).coerceIn(-maxAnchorY, maxAnchorY)
                                    floatingAnchorX = ax
                                    floatingAnchorY = ay
                                    Offset(boxCenter.x + ax, boxCenter.y + ay)
                                } else {
                                    floatingAnchorX = 0f
                                    floatingAnchorY = 0f
                                    boxCenter
                                }

                                fun updateFromPos(pos: Offset) {
                                    val dx = pos.x - anchor.x
                                    val dy = pos.y - anchor.y
                                    val dist = hypot(dx, dy)
                                    val clamped = dist.coerceAtMost(maxTravel)
                                    val angle = kotlin.math.atan2(dy, dx)
                                    val normX = if (maxTravel > 0f) (clamped * cos(angle)) / maxTravel else 0f
                                    val normY = if (maxTravel > 0f) (clamped * sin(angle)) / maxTravel else 0f
                                    stickX = normX
                                    stickY = normY

                                    if (latestControl.autoSprintEnabled) {
                                        val nowHoverLock = dy < -(maxTravel * 1.16f) && kotlin.math.abs(dx) < (maxTravel * 0.72f)
                                        if (nowHoverLock != isHoveringSprintLock) {
                                            isHoveringSprintLock = nowHoverLock
                                            if (nowHoverLock) {
                                                SystemIntegrations.performKeyHaptic(
                                                    view = view,
                                                    vibrationMode = latestVibration,
                                                    controlEnabled = latestControl.hapticOnPress
                                                )
                                            }
                                        }
                                    }

                                    InputBridge.updateAnalogStick(
                                        axisPair = latestControl.binding.axisPair,
                                        sourceLabel = latestControl.label,
                                        rawX = normX,
                                        rawY = normY,
                                        deadzone = latestControl.deadzone,
                                        sensitivity = latestControl.sensitivity,
                                        active = true
                                    )
                                }

                                if (!latestControl.floatingAnalogEnabled) {
                                    updateFromPos(down.position)
                                } else {
                                    stickX = 0f
                                    stickY = 0f
                                }

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pointer = event.changes.firstOrNull { it.id == pointerId }
                                        if (pointer == null || !pointer.pressed) {
                                            break
                                        }
                                        pointer.consume()
                                        updateFromPos(pointer.position)
                                    }
                                } finally {
                                    val shouldLockSprint = latestControl.autoSprintEnabled && isHoveringSprintLock
                                    isActive = false
                                    isHoveringSprintLock = false
                                    if (shouldLockSprint) {
                                        isAutoSprintLocked = true
                                        stickX = 0f
                                        stickY = -1f
                                        InputBridge.updateAnalogStick(
                                            axisPair = latestControl.binding.axisPair,
                                            sourceLabel = latestControl.label,
                                            rawX = 0f,
                                            rawY = -1f,
                                            deadzone = latestControl.deadzone,
                                            sensitivity = latestControl.sensitivity,
                                            active = true
                                        )
                                        latestControl.autoSprintBonusBinding?.let { bonus ->
                                            InputBridge.pressControl(
                                                "${latestControl.id}_autosprint",
                                                "Auto-Sprint",
                                                bonus
                                            )
                                        }
                                        InputBridge.emitVisualizerKeyEvent("AUTO-SPRINT LOCK", latestControl.accent.hex)
                                    } else {
                                        stickX = 0f
                                        stickY = 0f
                                        floatingAnchorX = 0f
                                        floatingAnchorY = 0f
                                        InputBridge.updateAnalogStick(
                                            axisPair = latestControl.binding.axisPair,
                                            sourceLabel = latestControl.label,
                                            rawX = 0f,
                                            rawY = 0f,
                                            deadzone = latestControl.deadzone,
                                            sensitivity = latestControl.sensitivity,
                                            active = false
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
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = floatingAnchorX.roundToInt(),
                            y = floatingAnchorY.roundToInt()
                        )
                    }
                    .size(baseDiameterDp)
                    .alpha(if (control.floatingAnalogEnabled && !engaged && !isEditMode) 0.45f else 1f),
                contentAlignment = Alignment.Center
            ) {
                // Layer 1: Custom analog background image (if enabled and uploaded)
                if (control.showBackground && customBgBitmap != null) {
                    Image(
                        bitmap = customBgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(1.dp)
                            .clip(CircleShape)
                            .alpha(bgOpacity)
                    )
                }

                // Layer 2: Vector background fill, guides, and vector outer stroke (when no custom stroke PNG)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseStrokePx = baseStrokeDp.dp.toPx()
                    val strokePx = if (engaged) (baseStrokePx + 1.0.dp.toPx()) else baseStrokePx
                    val outerR = (size.minDimension / 2f) - (strokePx * 0.5f).coerceAtLeast(1.dp.toPx())

                    if (control.showBackground) {
                        if (customBgBitmap == null) {
                            drawCircle(
                                color = resolvedBgColor.copy(alpha = 0.62f),
                                radius = outerR
                            )
                            drawCircle(
                                color = resolvedStrokeColor.copy(alpha = 0.22f),
                                radius = outerR * control.deadzone.coerceIn(0.05f, 0.45f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                            drawLine(
                                color = resolvedStrokeColor.copy(alpha = 0.16f),
                                start = Offset(center.x - outerR * 0.7f, center.y),
                                end = Offset(center.x + outerR * 0.7f, center.y),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawLine(
                                color = resolvedStrokeColor.copy(alpha = 0.16f),
                                start = Offset(center.x, center.y - outerR * 0.7f),
                                end = Offset(center.x, center.y + outerR * 0.7f),
                                strokeWidth = 1.dp.toPx()
                            )
                        } else if (engaged) {
                            drawCircle(
                                color = resolvedStrokeColor.copy(alpha = 0.12f),
                                radius = outerR
                            )
                        }
                    }

                    if (control.showStroke && customStrokeBitmap == null) {
                        drawCircle(
                            color = resolvedStrokeColor.copy(alpha = if (engaged || isSelected) 0.90f else 0.55f),
                            radius = outerR,
                            style = Stroke(width = strokePx)
                        )
                    }
                }

                // Layer 3: Custom outer ring / stroke frame image (if enabled and uploaded)
                if (control.showStroke && customStrokeBitmap != null) {
                    Image(
                        bitmap = customStrokeBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(strokeOpacity)
                    )
                }

                // Layer 4: Draggable thumbstick puck (supports dedicated pressed-state thumbstick artwork)
                val activeThumbBitmap = if (engaged && customPressedThumbBitmap != null) {
                    customPressedThumbBitmap
                } else {
                    customThumbBitmap
                }
                if (activeThumbBitmap != null) {
                    val activeBoost = if (engaged) 1.06f else 1.0f
                    Image(
                        bitmap = activeThumbBitmap,
                        contentDescription = if (control.label.isNotBlank()) "${control.label} thumbstick" else "Analog thumbstick",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (stickX * maxTravel).roundToInt(),
                                    y = (stickY * maxTravel).roundToInt()
                                )
                            }
                            .size(thumbDiameterDp * thumbScale)
                            .clip(CircleShape)
                            .graphicsLayer {
                                scaleX = activeBoost
                                scaleY = activeBoost
                                alpha = thumbOpacity
                            }
                    )
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val puckCenter = Offset(
                            x = center.x + stickX * maxTravel,
                            y = center.y + stickY * maxTravel
                        )
                        if (engaged) {
                            drawLine(
                                color = resolvedStrokeColor.copy(alpha = 0.65f),
                                start = center,
                                end = puckCenter,
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                        drawCircle(
                            color = Color(0xFF1A2434).copy(alpha = 0.92f),
                            radius = thumbRadiusPx,
                            center = puckCenter
                        )
                        drawCircle(
                            color = resolvedStrokeColor.copy(alpha = if (engaged) 0.45f else 0.24f),
                            radius = thumbRadiusPx,
                            center = puckCenter
                        )
                        drawCircle(
                            color = resolvedStrokeColor,
                            radius = thumbRadiusPx,
                            center = puckCenter,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Auto-Sprint Lock indicator pill above the stick when pushing upward or locked
                val showAutoSprintPill = control.autoSprintEnabled &&
                    !isEditMode &&
                    (isAutoSprintLocked || (isActive && stickY < -0.58f))
                if (showAutoSprintPill) {
                    val lockHighlighted = isHoveringSprintLock || isAutoSprintLocked
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-28).dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (lockHighlighted) Color(0xFF8CE000) else Color(0xD80A101A)
                            )
                            .border(
                                width = 1.4.dp,
                                color = if (lockHighlighted) Color.White else accentColor,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isAutoSprintLocked) "SPRINT LOCKED" else "▲ LOCK SPRINT",
                            color = if (lockHighlighted) Color(0xFF070B10) else Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }

                // Layer 5: Optional label (hidden when blank for clean custom artwork)
                if (control.label.isNotBlank()) {
                    Text(
                        text = control.label,
                        color = Color(0xFFF0F4FA).copy(alpha = 0.88f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                            .then(
                                if (customBgBitmap != null || activeThumbBitmap != null) {
                                    Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xA6080C12))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }

                if (isEditMode && isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8CE000))
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectionalPadSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    vibrationMode: VibrationMode
) {
    val view = LocalView.current
    val latestVibration by rememberUpdatedState(vibrationMode)
    var activeX by remember(control.id) { mutableFloatStateOf(0f) }
    var activeY by remember(control.id) { mutableFloatStateOf(0f) }
    var isPressed by remember(control.id) { mutableStateOf(false) }

    val isWasd = control.binding.axisPair == AxisPair.WASD_KEYS
    val labels = if (isWasd) listOf("W", "D", "S", "A") else listOf("▲", "▶", "▼", "◀")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!isEditMode) {
                    Modifier.pointerInput(control.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            down.consume()
                            isPressed = true
                            InputBridge.beginOverlayTouch()
                            SystemIntegrations.performKeyHaptic(
                                view = view,
                                vibrationMode = latestVibration,
                                controlEnabled = control.hapticOnPress
                            )
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxR = (size.width.coerceAtMost(size.height) / 2f).coerceAtLeast(16f)

                            fun dispatchAt(pos: Offset) {
                                val nx = ((pos.x - center.x) / maxR).coerceIn(-1f, 1f)
                                val ny = ((pos.y - center.y) / maxR).coerceIn(-1f, 1f)
                                activeX = nx
                                activeY = ny
                                InputBridge.updateDirectionalCluster(
                                    controlId = control.id,
                                    sourceLabel = control.label,
                                    axisPair = control.binding.axisPair,
                                    x = nx,
                                    y = ny,
                                    active = true
                                )
                            }

                            dispatchAt(down.position)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == pointerId }
                                    if (pointer == null || !pointer.pressed) {
                                        break
                                    }
                                    pointer.consume()
                                    dispatchAt(pointer.position)
                                }
                            } finally {
                                isPressed = false
                                activeX = 0f
                                activeY = 0f
                                InputBridge.updateDirectionalCluster(
                                    controlId = control.id,
                                    sourceLabel = control.label,
                                    axisPair = control.binding.axisPair,
                                    x = 0f,
                                    y = 0f,
                                    active = false
                                )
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
        val globalPressHighlight by InputBridge.buttonPressHighlightEnabled.collectAsState()
        val showPadPressTint = isPressed && globalPressHighlight && control.showPressHighlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val arm = w * 0.34f
            val pad = 3.dp.toPx()

            drawRoundRect(
                color = Color(0xFF0E141E).copy(alpha = 0.78f),
                topLeft = Offset((w - arm) / 2f, pad),
                size = Size(arm, h - pad * 2),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            drawRoundRect(
                color = Color(0xFF0E141E).copy(alpha = 0.78f),
                topLeft = Offset(pad, (h - arm) / 2f),
                size = Size(w - pad * 2, arm),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )

            if (showPadPressTint && activeY < -0.35f) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.48f),
                    topLeft = Offset((w - arm) / 2f, pad),
                    size = Size(arm, h * 0.36f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
            if (showPadPressTint && activeY > 0.35f) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.48f),
                    topLeft = Offset((w - arm) / 2f, h * 0.64f - pad),
                    size = Size(arm, h * 0.36f),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
            if (showPadPressTint && activeX < -0.35f) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.48f),
                    topLeft = Offset(pad, (h - arm) / 2f),
                    size = Size(w * 0.36f, arm),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }
            if (showPadPressTint && activeX > 0.35f) {
                drawRoundRect(
                    color = accentColor.copy(alpha = 0.48f),
                    topLeft = Offset(w * 0.64f - pad, (h - arm) / 2f),
                    size = Size(w * 0.36f, arm),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }

            val strokeColor = if (showPadPressTint || isSelected) accentColor else accentColor.copy(alpha = 0.6f)
            drawCircle(
                color = strokeColor,
                radius = w * 0.47f,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Text(
            text = labels[0],
            color = Color.White,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
        )
        Text(
            text = labels[1],
            color = Color.White,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
        )
        Text(
            text = labels[2],
            color = Color.White,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
        )
        Text(
            text = labels[3],
            color = Color.White,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 8.dp)
        )
    }
}

@Composable
private fun TouchpadSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    isInvisibleBackground: Boolean = false
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isPassThrough = control.binding.axisPair == AxisPair.TOUCHPAD_DIRECT_PASS
    val isMouseFlickMode = control.touchpadMode == TouchpadMode.MOUSE
    var isSwiping by remember(control.id) { mutableStateOf(false) }
    var isCoasting by remember(control.id) { mutableStateOf(false) }
    var fingerPos by remember(control.id) { mutableStateOf(Offset.Zero) }
    var anchorPos by remember(control.id) { mutableStateOf(Offset.Zero) }
    var normX by remember(control.id) { mutableFloatStateOf(0f) }
    var normY by remember(control.id) { mutableFloatStateOf(0f) }
    var edgeTurnDir by remember(control.id) { mutableIntStateOf(0) } // -1 = left, 0 = none, +1 = right
    var flickJob by remember(control.id) { mutableStateOf<Job?>(null) }
    var edgeTurnJob by remember(control.id) { mutableStateOf<Job?>(null) }

    val latestControl by rememberUpdatedState(control)
    val defaultStickRadiusPx = with(density) { 48.dp.toPx() }.coerceAtLeast(24f)
    val minStickRadiusPx = with(density) { 38.dp.toPx() }
    val maxStickRadiusPx = with(density) { 64.dp.toPx() }
    var activeStickRadiusPx by remember(control.id) { mutableFloatStateOf(defaultStickRadiusPx) }

    DisposableEffect(control.id) {
        onDispose {
            flickJob?.cancel()
            edgeTurnJob?.cancel()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!isEditMode && !isPassThrough && isMouseFlickMode) {
                    Modifier.pointerInput(
                        control.id,
                        control.touchpadMode
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var activePointerId = down.id
                            down.consume()
                            flickJob?.cancel()
                            edgeTurnJob?.cancel()
                            isCoasting = false
                            edgeTurnDir = 0
                            isSwiping = true
                            val zoneW = size.width.toFloat().coerceAtLeast(1f)
                            val zoneH = size.height.toFloat().coerceAtLeast(1f)
                            anchorPos = Offset(
                                down.position.x.coerceIn(0f, zoneW),
                                down.position.y.coerceIn(0f, zoneH)
                            )
                            fingerPos = anchorPos
                            InputBridge.beginOverlayTouch()

                            val velocityTracker = VelocityTracker().apply {
                                addPosition(down.uptimeMillis, down.position)
                            }
                            var prevPos = down.position
                            var prevTimeMs = down.uptimeMillis
                            var smoothedDx = 0f
                            var smoothedDy = 0f
                            var totalTravel = 0f
                            var netDx = 0f
                            var netDy = 0f
                            var sawSecondFinger = false
                            var hasDraggedPastSlop = false
                            val touchSlop = viewConfiguration.touchSlop
                            val tapSlop = maxOf(touchSlop * 1.45f, 20f)
                            val downTime = down.uptimeMillis

                            // Continuous horizontal edge auto-turn when enabled and thumb rests near zone border
                            edgeTurnJob = scope.launch {
                                while (true) {
                                    delay(16L)
                                    val cfg = latestControl
                                    if (!isSwiping || !hasDraggedPastSlop || !cfg.touchpadEdgeTurnEnabled) {
                                        if (edgeTurnDir != 0) edgeTurnDir = 0
                                        continue
                                    }
                                    val autoDx = com.example.input.TouchpadSwipePlanner.computeEdgeAutoTurnDx(
                                        fingerX = fingerPos.x,
                                        zoneWidthPx = zoneW
                                    )
                                    if (kotlin.math.abs(autoDx) > 0.1f) {
                                        edgeTurnDir = if (autoDx < 0f) -1 else 1
                                        netDx += autoDx
                                        normX = (autoDx / 14f).coerceIn(-1f, 1f)
                                        InputBridge.updateTouchpadMouseMove(
                                            controlId = cfg.id,
                                            sourceLabel = cfg.label,
                                            axisPair = cfg.binding.axisPair,
                                            deltaXPx = autoDx,
                                            deltaYPx = 0f,
                                            sensitivity = cfg.sensitivity,
                                            invertY = cfg.invertY,
                                            isFlickInertia = false,
                                            active = true
                                        )
                                    } else if (edgeTurnDir != 0) {
                                        edgeTurnDir = 0
                                    }
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        sawSecondFinger = true
                                    }
                                    val pointer = event.changes.firstOrNull { it.id == activePointerId }
                                    if (pointer == null || !pointer.pressed) {
                                        // Seamless multi-touch finger handoff during an active camera swipe
                                        val handoff = if (hasDraggedPastSlop) {
                                            event.changes.firstOrNull { it.pressed && it.id != activePointerId }
                                        } else {
                                            null
                                        }
                                        if (handoff != null) {
                                            activePointerId = handoff.id
                                            prevPos = handoff.position
                                            prevTimeMs = handoff.uptimeMillis
                                            smoothedDx = 0f
                                            smoothedDy = 0f
                                            fingerPos = Offset(
                                                handoff.position.x.coerceIn(0f, zoneW),
                                                handoff.position.y.coerceIn(0f, zoneH)
                                            )
                                            handoff.consume()
                                            continue
                                        }
                                        break
                                    }
                                    pointer.consume()
                                    val rawDx = pointer.position.x - prevPos.x
                                    val rawDy = pointer.position.y - prevPos.y
                                    val dtMs = (pointer.uptimeMillis - prevTimeMs).coerceAtLeast(1L)
                                    prevPos = pointer.position
                                    prevTimeMs = pointer.uptimeMillis
                                    fingerPos = Offset(
                                        pointer.position.x.coerceIn(0f, zoneW),
                                        pointer.position.y.coerceIn(0f, zoneH)
                                    )
                                    totalTravel += hypot(rawDx, rawDy)
                                    if (totalTravel >= tapSlop) {
                                        hasDraggedPastSlop = true
                                    }
                                    velocityTracker.addPosition(pointer.uptimeMillis, pointer.position)

                                    val cfg = latestControl
                                    val processed = com.example.input.TouchpadSwipePlanner.processCameraDelta(
                                        rawDx = rawDx,
                                        rawDy = rawDy,
                                        elapsedMs = dtMs,
                                        deadzone = cfg.deadzone,
                                        ySensitivityScale = cfg.touchpadYSensitivityScale,
                                        acceleration = cfg.touchpadAcceleration,
                                        smoothing = cfg.touchpadSmoothing,
                                        prevSmoothedX = smoothedDx,
                                        prevSmoothedY = smoothedDy
                                    )
                                    smoothedDx = processed.smoothedX
                                    smoothedDy = processed.smoothedY

                                    if (kotlin.math.abs(processed.dx) > 0.01f || kotlin.math.abs(processed.dy) > 0.01f) {
                                        netDx += processed.dx
                                        netDy += processed.dy
                                        normX = (processed.dx / 16f).coerceIn(-1f, 1f)
                                        normY = (processed.dy / 16f).coerceIn(-1f, 1f)
                                        InputBridge.updateTouchpadMouseMove(
                                            controlId = cfg.id,
                                            sourceLabel = cfg.label,
                                            axisPair = cfg.binding.axisPair,
                                            deltaXPx = processed.dx,
                                            deltaYPx = processed.dy,
                                            sensitivity = cfg.sensitivity,
                                            invertY = cfg.invertY,
                                            isFlickInertia = false,
                                            active = true
                                        )
                                    }
                                }
                            } finally {
                                isSwiping = false
                                edgeTurnJob?.cancel()
                                edgeTurnDir = 0
                                val elapsed = android.os.SystemClock.uptimeMillis() - downTime
                                val vel = velocityTracker.calculateVelocity()
                                var vx = vel.x.coerceIn(-9000f, 9000f)
                                var vy = vel.y.coerceIn(-9000f, 9000f)
                                val speed = hypot(vx, vy)
                                val inWebPlayer = InputBridge.hasWebInputSink()
                                val activeCtrl = latestControl

                                if (totalTravel < tapSlop && elapsed < 320L) {
                                    normX = 0f
                                    normY = 0f
                                    if (sawSecondFinger) {
                                        if (activeCtrl.touchpadTwoFingerRightClickEnabled) {
                                            InputBridge.dispatchMouseRightTapClick(activeCtrl.label)
                                        }
                                    } else {
                                        if (activeCtrl.touchpadTapToClickEnabled) {
                                            InputBridge.dispatchMouseTapClick(activeCtrl.label)
                                        }
                                    }
                                    InputBridge.endTouchpadMouseMove()
                                    InputBridge.endOverlayTouch()
                                } else if (activeCtrl.touchpadFlickInertiaEnabled && speed > if (inWebPlayer) 700f else 180f) {
                                    val yScale = activeCtrl.touchpadYSensitivityScale.coerceIn(0.30f, 1.50f)
                                    if (!inWebPlayer) {
                                        val flickBoostX = netDx + vx * 0.16f
                                        val flickBoostY = netDy + vy * 0.16f * yScale
                                        InputBridge.commitTouchpadFlickSwipe(
                                            sourceLabel = activeCtrl.label,
                                            totalDeltaXPx = flickBoostX,
                                            totalDeltaYPx = flickBoostY,
                                            sensitivity = activeCtrl.sensitivity,
                                            invertY = activeCtrl.invertY
                                        )
                                    }
                                    InputBridge.endOverlayTouch()
                                    isCoasting = true
                                    val decay = if (inWebPlayer) 0.85f else 0.90f
                                    flickJob = scope.launch {
                                        try {
                                            while (hypot(vx, vy) > 40f) {
                                                val stepX = vx * 0.016f
                                                val stepY = vy * 0.016f * yScale
                                                normX = (stepX / 16f).coerceIn(-1f, 1f)
                                                normY = (stepY / 16f).coerceIn(-1f, 1f)
                                                InputBridge.updateTouchpadMouseMove(
                                                    controlId = activeCtrl.id,
                                                    sourceLabel = activeCtrl.label,
                                                    axisPair = activeCtrl.binding.axisPair,
                                                    deltaXPx = stepX,
                                                    deltaYPx = stepY,
                                                    sensitivity = activeCtrl.sensitivity,
                                                    invertY = activeCtrl.invertY,
                                                    isFlickInertia = true,
                                                    active = true
                                                )
                                                vx *= decay
                                                vy *= decay
                                                delay(16L)
                                            }
                                        } finally {
                                            isCoasting = false
                                            normX = 0f
                                            normY = 0f
                                            InputBridge.endTouchpadMouseMove()
                                        }
                                    }
                                } else {
                                    if (!inWebPlayer) {
                                        InputBridge.commitTouchpadFlickSwipe(
                                            sourceLabel = activeCtrl.label,
                                            totalDeltaXPx = netDx,
                                            totalDeltaYPx = netDy,
                                            sensitivity = activeCtrl.sensitivity,
                                            invertY = activeCtrl.invertY
                                        )
                                    }
                                    normX = 0f
                                    normY = 0f
                                    InputBridge.endTouchpadMouseMove()
                                    InputBridge.endOverlayTouch()
                                }
                            }
                        }
                    }
                } else if (!isEditMode && !isPassThrough) {
                    // Analog mode: acts as a smooth floating Right Analog Stick with dynamic follow-anchor
                    Modifier.pointerInput(
                        control.id,
                        control.touchpadMode
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var activePointerId = down.id
                            down.consume()
                            isSwiping = true
                            val zoneW = size.width.toFloat().coerceAtLeast(1f)
                            val zoneH = size.height.toFloat().coerceAtLeast(1f)
                            val dynamicRadius = (minOf(zoneW, zoneH) * 0.26f)
                                .coerceIn(minStickRadiusPx, maxStickRadiusPx)
                            activeStickRadiusPx = dynamicRadius
                            val clampedAnchor = Offset(
                                down.position.x.coerceIn(0f, zoneW),
                                down.position.y.coerceIn(0f, zoneH)
                            )
                            anchorPos = clampedAnchor
                            fingerPos = clampedAnchor
                            InputBridge.beginOverlayTouch()

                            fun updateRightStick(pos: Offset) {
                                val cfg = latestControl
                                var dx = pos.x - anchorPos.x
                                var dy = pos.y - anchorPos.y
                                var dist = hypot(dx, dy)
                                if (dist > dynamicRadius) {
                                    // Follow-anchor: slide the virtual origin behind the thumb so
                                    // sweeping wide across the pad never hits a sticky dead-zone wall
                                    val pull = dist - dynamicRadius
                                    anchorPos = Offset(
                                        (anchorPos.x + (dx / dist) * pull).coerceIn(0f, zoneW),
                                        (anchorPos.y + (dy / dist) * pull).coerceIn(0f, zoneH)
                                    )
                                    dx = pos.x - anchorPos.x
                                    dy = pos.y - anchorPos.y
                                    dist = hypot(dx, dy)
                                }
                                val clamped = dist.coerceAtMost(dynamicRadius)
                                val angle = kotlin.math.atan2(dy, dx)
                                val nx = if (dynamicRadius > 0f) (clamped * cos(angle)) / dynamicRadius else 0f
                                val ny = if (dynamicRadius > 0f) (clamped * sin(angle)) / dynamicRadius else 0f
                                val scaledY = (ny * cfg.touchpadYSensitivityScale.coerceIn(0.30f, 1.50f)).coerceIn(-1f, 1f)
                                normX = nx
                                normY = scaledY
                                fingerPos = Offset(
                                    anchorPos.x + nx * dynamicRadius,
                                    anchorPos.y + ny * dynamicRadius
                                )
                                InputBridge.updateAnalogStick(
                                    axisPair = AxisPair.RIGHT_STICK,
                                    sourceLabel = cfg.label,
                                    rawX = nx,
                                    rawY = if (cfg.invertY) -scaledY else scaledY,
                                    deadzone = cfg.deadzone,
                                    sensitivity = cfg.sensitivity,
                                    active = true
                                )
                            }

                            updateRightStick(down.position)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pointer = event.changes.firstOrNull { it.id == activePointerId }
                                    if (pointer == null || !pointer.pressed) {
                                        val handoff = event.changes.firstOrNull { it.pressed && it.id != activePointerId }
                                        if (handoff != null) {
                                            activePointerId = handoff.id
                                            anchorPos = Offset(
                                                handoff.position.x.coerceIn(0f, zoneW),
                                                handoff.position.y.coerceIn(0f, zoneH)
                                            )
                                            fingerPos = anchorPos
                                            handoff.consume()
                                            continue
                                        }
                                        break
                                    }
                                    pointer.consume()
                                    updateRightStick(pointer.position)
                                }
                            } finally {
                                val cfg = latestControl
                                isSwiping = false
                                normX = 0f
                                normY = 0f
                                InputBridge.updateAnalogStick(
                                    axisPair = AxisPair.RIGHT_STICK,
                                    sourceLabel = cfg.label,
                                    rawX = 0f,
                                    rawY = 0f,
                                    deadzone = cfg.deadzone,
                                    sensitivity = cfg.sensitivity,
                                    active = false
                                )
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
        if (!isInvisibleBackground) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                val activeGlow = isSwiping || isCoasting
                val strokePx = if (activeGlow || isSelected) 2.2.dp.toPx() else 1.2.dp.toPx()
                val bgAlpha = when {
                    isPassThrough && !isEditMode -> 0.14f
                    activeGlow -> 0.40f
                    else -> 0.26f
                }

                drawRoundRect(
                    color = Color(0xFF0A1019).copy(alpha = bgAlpha),
                    topLeft = Offset(strokePx, strokePx),
                    size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = accentColor.copy(alpha = if (activeGlow || isSelected) 0.78f else 0.40f),
                    topLeft = Offset(strokePx, strokePx),
                    size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                    cornerRadius = corner,
                    style = Stroke(width = strokePx)
                )

                // Viewfinder corner brackets for crisp camera-zone identity
                val inset = 8.dp.toPx()
                val bracketLen = minOf(16.dp.toPx(), minOf(size.width, size.height) * 0.18f)
                val bracketColor = accentColor.copy(alpha = if (activeGlow || isSelected) 0.90f else 0.45f)
                val bracketStroke = 2.dp.toPx()
                // Top-left
                drawLine(bracketColor, Offset(inset, inset + bracketLen), Offset(inset, inset), bracketStroke)
                drawLine(bracketColor, Offset(inset, inset), Offset(inset + bracketLen, inset), bracketStroke)
                // Top-right
                drawLine(bracketColor, Offset(size.width - inset - bracketLen, inset), Offset(size.width - inset, inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + bracketLen), bracketStroke)
                // Bottom-left
                drawLine(bracketColor, Offset(inset, size.height - inset - bracketLen), Offset(inset, size.height - inset), bracketStroke)
                drawLine(bracketColor, Offset(inset, size.height - inset), Offset(inset + bracketLen, size.height - inset), bracketStroke)
                // Bottom-right
                drawLine(bracketColor, Offset(size.width - inset - bracketLen, size.height - inset), Offset(size.width - inset, size.height - inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset, size.height - inset - bracketLen), Offset(size.width - inset, size.height - inset), bracketStroke)

                // Edge Auto-Turn active side glow indicator
                if (edgeTurnDir != 0 && !isEditMode) {
                    val glowWidth = (size.width * 0.14f).coerceAtLeast(18.dp.toPx())
                    val leftX = if (edgeTurnDir < 0) strokePx else (size.width - glowWidth - strokePx)
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.24f),
                        topLeft = Offset(leftX, strokePx),
                        size = Size(glowWidth, size.height - strokePx * 2),
                        cornerRadius = corner
                    )
                }

                // Subtle center camera crosshair
                val cx = size.width / 2f
                val cy = size.height / 2f
                val crossArm = 14.dp.toPx()
                val crossGap = 4.dp.toPx()
                val crossColor = accentColor.copy(alpha = if (activeGlow) 0.28f else 0.16f)
                drawLine(crossColor, Offset(cx - crossArm, cy), Offset(cx - crossGap, cy), 1.2.dp.toPx())
                drawLine(crossColor, Offset(cx + crossGap, cy), Offset(cx + crossArm, cy), 1.2.dp.toPx())
                drawLine(crossColor, Offset(cx, cy - crossArm), Offset(cx, cy - crossGap), 1.2.dp.toPx())
                drawLine(crossColor, Offset(cx, cy + crossGap), Offset(cx, cy + crossArm), 1.2.dp.toPx())

                if ((isSwiping || isCoasting) && !isPassThrough) {
                    if (!isMouseFlickMode) {
                        val stickR = activeStickRadiusPx
                        // Floating Right Analog Stick ring + deadzone + puck
                        drawCircle(
                            color = Color(0xFF0C121B).copy(alpha = 0.46f),
                            radius = stickR,
                            center = anchorPos
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.65f),
                            radius = stickR,
                            center = anchorPos,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.24f),
                            radius = stickR * control.deadzone.coerceIn(0.05f, 0.45f),
                            center = anchorPos,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawLine(
                            color = accentColor.copy(alpha = 0.65f),
                            start = anchorPos,
                            end = fingerPos,
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = Color(0xFF1A2434).copy(alpha = 0.92f),
                            radius = 18.dp.toPx(),
                            center = fingerPos
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.45f),
                            radius = 18.dp.toPx(),
                            center = fingerPos
                        )
                        drawCircle(
                            color = accentColor,
                            radius = 18.dp.toPx(),
                            center = fingerPos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else {
                        // Velocity-reactive mouse camera reticle & motion trail
                        val trailOffset = Offset(
                            (fingerPos.x - normX * 24.dp.toPx()).coerceIn(0f, size.width),
                            (fingerPos.y - normY * 24.dp.toPx()).coerceIn(0f, size.height)
                        )
                        if (hypot(normX, normY) > 0.08f) {
                            drawLine(
                                color = accentColor.copy(alpha = 0.55f),
                                start = trailOffset,
                                end = fingerPos,
                                strokeWidth = 2.5.dp.toPx()
                            )
                        }
                        drawCircle(
                            color = accentColor.copy(alpha = if (isCoasting) 0.16f else 0.24f),
                            radius = 20.dp.toPx(),
                            center = fingerPos
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = if (isCoasting) 0.55f else 0.95f),
                            radius = 10.dp.toPx(),
                            center = fingerPos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }

            if (isEditMode && !isPassThrough) {
                Surface(
                    color = Color(0xCC0A1019),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = if (isMouseFlickMode) {
                            "CAM • MOUSE ${String.format(java.util.Locale.US, "%.1f", control.sensitivity)}x"
                        } else {
                            "CAM • ANALOG ${String.format(java.util.Locale.US, "%.1f", control.sensitivity)}x"
                        },
                        color = accentColor,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (control.label.isNotBlank()) {
                Text(
                    text = control.label,
                    color = Color(0xFFF0F4FA).copy(alpha = if (isEditMode || isSwiping || isCoasting) 0.9f else 0.55f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                )
            }
        } else if (isEditMode) {
            // Invisible Touchpad in Edit Mode ONLY: crisp camera viewfinder frame, 100% invisible during live play
            Canvas(modifier = Modifier.fillMaxSize()) {
                val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                val strokePx = if (isSelected) 2.2.dp.toPx() else 1.4.dp.toPx()
                drawRoundRect(
                    color = accentColor.copy(alpha = if (isSelected) 0.14f else 0.06f),
                    topLeft = Offset(strokePx, strokePx),
                    size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = accentColor.copy(alpha = if (isSelected) 0.88f else 0.48f),
                    topLeft = Offset(strokePx, strokePx),
                    size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
                    cornerRadius = corner,
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                )
                // Corner viewfinder brackets
                val inset = 9.dp.toPx()
                val bracketLen = minOf(18.dp.toPx(), minOf(size.width, size.height) * 0.16f)
                val bracketColor = accentColor.copy(alpha = if (isSelected) 0.95f else 0.55f)
                val bracketStroke = 2.dp.toPx()
                drawLine(bracketColor, Offset(inset, inset + bracketLen), Offset(inset, inset), bracketStroke)
                drawLine(bracketColor, Offset(inset, inset), Offset(inset + bracketLen, inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset - bracketLen, inset), Offset(size.width - inset, inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset, inset), Offset(size.width - inset, inset + bracketLen), bracketStroke)
                drawLine(bracketColor, Offset(inset, size.height - inset - bracketLen), Offset(inset, size.height - inset), bracketStroke)
                drawLine(bracketColor, Offset(inset, size.height - inset), Offset(inset + bracketLen, size.height - inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset - bracketLen, size.height - inset), Offset(size.width - inset, size.height - inset), bracketStroke)
                drawLine(bracketColor, Offset(size.width - inset, size.height - inset - bracketLen), Offset(size.width - inset, size.height - inset), bracketStroke)

                // Subtle center crosshair for camera area placement
                val cx = size.width / 2f
                val cy = size.height / 2f
                val crossArm = 16.dp.toPx()
                val crossGap = 4.dp.toPx()
                drawLine(accentColor.copy(alpha = 0.36f), Offset(cx - crossArm, cy), Offset(cx - crossGap, cy), 1.4.dp.toPx())
                drawLine(accentColor.copy(alpha = 0.36f), Offset(cx + crossGap, cy), Offset(cx + crossArm, cy), 1.4.dp.toPx())
                drawLine(accentColor.copy(alpha = 0.36f), Offset(cx, cy - crossArm), Offset(cx, cy - crossGap), 1.4.dp.toPx())
                drawLine(accentColor.copy(alpha = 0.36f), Offset(cx, cy + crossGap), Offset(cx, cy + crossArm), 1.4.dp.toPx())
            }
            Surface(
                color = Color(0xCC0A1019),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "CAM AREA • ${if (isMouseFlickMode) "MOUSE" else "ANALOG"} ${String.format(java.util.Locale.US, "%.1f", control.sensitivity)}x",
                    color = accentColor,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun CancelAimButtonSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    vibrationMode: VibrationMode
) {
    val view = LocalView.current
    val latestVibration by rememberUpdatedState(vibrationMode)
    val latestControl by rememberUpdatedState(control)
    val isHovering by InputBridge.isHoveringCancelZone.collectAsState()
    var isLocallyPressed by remember(control.id) { mutableStateOf(false) }

    DisposableEffect(control.id, isEditMode) {
        onDispose {
            InputBridge.unregisterCancelZone(control.id)
        }
    }

    val active = isLocallyPressed || (!isEditMode && isHovering)
    val clipShape = remember(control.shape) { shapeForControl(control.shape) }
    val resolvedBgBaseColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF1A0E14)
    val resolvedStrokeColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val customBitmap = remember(control.customImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customImageBase64)
    }

    val touchModifier = if (!isEditMode) {
        Modifier.pointerInput(control.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                down.consume()
                isLocallyPressed = true
                InputBridge.beginOverlayTouch()
                SystemIntegrations.performKeyHaptic(
                    view = view,
                    vibrationMode = latestVibration,
                    controlEnabled = latestControl.hapticOnPress
                )
                InputBridge.cancelActiveAimHolds()
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == pointerId }
                        if (pointer == null || !pointer.pressed) break
                        pointer.consume()
                    }
                } finally {
                    isLocallyPressed = false
                    InputBridge.endOverlayTouch()
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (!isEditMode) {
                    val b = coords.boundsInRoot()
                    InputBridge.registerCancelZone(control.id, b.left, b.top, b.right, b.bottom)
                }
            }
            .graphicsLayer {
                val scale = if (active) 1.12f else 1f
                scaleX = scale
                scaleY = scale
            }
            .then(touchModifier),
        contentAlignment = Alignment.Center
    ) {
        val globalPressHighlight by InputBridge.buttonPressHighlightEnabled.collectAsState()
        val showCancelTint = active && globalPressHighlight && control.showPressHighlight
        if (control.showBackground || control.showStroke) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseStrokePx = control.strokeWidthDp.coerceIn(0.5f, 6.0f).dp.toPx()
                val strokePx = if (showCancelTint) (baseStrokePx + 1.2.dp.toPx()) else baseStrokePx
                val radius = (size.minDimension / 2f) - strokePx * 0.5f
                if (control.showBackground) {
                    drawCircle(
                        color = resolvedBgBaseColor.copy(alpha = if (showCancelTint) 0.88f else 0.78f),
                        radius = radius
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = if (showCancelTint) 0.45f else 0.22f),
                        radius = radius
                    )
                }
                if (control.showStroke) {
                    drawCircle(
                        color = if (showCancelTint) Color.White else resolvedStrokeColor.copy(alpha = 0.88f),
                        radius = radius,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }

        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = "Cancel Aim",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(clipShape)
            )
        } else {
            // Crisp X mark logo
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                val strokeW = (size.minDimension * 0.14f).coerceIn(2.6.dp.toPx(), 6.dp.toPx())
                val inset = strokeW * 0.6f
                val xColor = if (active) Color.White else Color(0xFFFFE4EA)
                drawLine(
                    color = xColor,
                    start = Offset(inset, inset),
                    end = Offset(size.width - inset, size.height - inset),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = xColor,
                    start = Offset(size.width - inset, inset),
                    end = Offset(inset, size.height - inset),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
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
                    .padding(bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun LayerToggleButtonSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean,
    vibrationMode: VibrationMode,
    activeProfile: ControllerProfile?,
    hitboxLayout: HitboxUnionLayout? = null
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val latestVibration by rememberUpdatedState(vibrationMode)
    val latestControl by rememberUpdatedState(control)
    val latestProfile by rememberUpdatedState(activeProfile)
    val visibleLayerIds by InputBridge.visibleLayerIds.collectAsState()
    var isLocallyPressed by remember(control.id) { mutableStateOf(false) }

    val targetEnabled = !isEditMode &&
        !control.layerToggleTargetId.isNullOrBlank() &&
        control.layerToggleTargetId in visibleLayerIds
    val active = isLocallyPressed || targetEnabled
    val clipShape = remember(control.shape) { shapeForControl(control.shape) }
    val resolvedBgBaseColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF0E141E)
    val resolvedStrokeColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val customBitmap = remember(control.customImageBase64) {
        ButtonImageCodec.decodeBase64ToImageBitmap(control.customImageBase64)
    }

    val touchModifier = if (!isEditMode) {
        Modifier.pointerInput(control.id, control.layerToggleTargetId, control.layerToggleFallbackId, control.hitboxConfig) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val hb = latestControl.hitboxConfig
                if (hb != null && hb.enabled && !ScreenMirrorBridge.isPointInsideHitbox(
                        localX = down.position.x,
                        localY = down.position.y,
                        hitboxWidthPx = size.width.toFloat(),
                        hitboxHeightPx = size.height.toFloat(),
                        hitboxShape = hb.shape,
                        visualShape = latestControl.shape
                    )
                ) {
                    return@awaitEachGesture
                }
                val pointerId = down.id
                down.consume()
                isLocallyPressed = true
                InputBridge.beginOverlayTouch()
                SystemIntegrations.performKeyHaptic(
                    view = view,
                    vibrationMode = latestVibration,
                    controlEnabled = latestControl.hapticOnPress
                )
                val targetId = latestControl.layerToggleTargetId
                if (!targetId.isNullOrBlank()) {
                    InputBridge.toggleLayer(
                        targetLayerId = targetId,
                        fallbackLayerId = latestControl.layerToggleFallbackId,
                        profile = latestProfile
                    )
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointer = event.changes.firstOrNull { it.id == pointerId }
                        if (pointer == null || !pointer.pressed) break
                        pointer.consume()
                    }
                } finally {
                    isLocallyPressed = false
                    InputBridge.endOverlayTouch()
                }
            }
        }
    } else {
        Modifier
    }

    val useSeparateHitbox = hitboxLayout != null && hitboxLayout.isCustomActive && !isEditMode
    val visualMod = if (useSeparateHitbox && hitboxLayout != null) {
        Modifier
            .offset {
                IntOffset(
                    hitboxLayout.visualLeftInUnionPx.roundToInt(),
                    hitboxLayout.visualTopInUnionPx.roundToInt()
                )
            }
            .size(
                width = (hitboxLayout.visualWidthPx / density.density).dp,
                height = (hitboxLayout.visualHeightPx / density.density).dp
            )
    } else {
        Modifier
            .fillMaxSize()
            .then(touchModifier)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = visualMod,
            contentAlignment = Alignment.Center
        ) {
        val globalPressHighlight by InputBridge.buttonPressHighlightEnabled.collectAsState()
        val showLayerTint = active && globalPressHighlight && control.showPressHighlight
        val mirrorCfg = control.mirrorConfig?.takeIf { it.enabled }
        if (control.showBackground || control.showStroke) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseStrokePx = control.strokeWidthDp.coerceIn(0.5f, 6.0f).dp.toPx()
                val strokePx = if (showLayerTint) (baseStrokePx + 1.0.dp.toPx()) else baseStrokePx
                val fillAlpha = if (showLayerTint) 0.40f else 0.16f
                val borderCol = if (showLayerTint) resolvedStrokeColor else resolvedStrokeColor.copy(alpha = 0.78f)
                when (control.shape) {
                    ControlShape.CIRCLE, ControlShape.RING -> {
                        val r = (size.minDimension / 2f) - strokePx * 0.5f
                        if (control.showBackground) {
                            drawCircle(color = resolvedBgBaseColor.copy(alpha = 0.78f), radius = r)
                            drawCircle(color = accentColor.copy(alpha = fillAlpha), radius = r)
                        }
                        if (control.showStroke) {
                            drawCircle(color = borderCol, radius = r, style = Stroke(width = strokePx))
                        }
                    }
                    ControlShape.HEX -> {
                        val path = buildHexagonPath(size.width, size.height, strokePx * 0.5f)
                        if (control.showBackground) {
                            drawPath(path, resolvedBgBaseColor.copy(alpha = 0.78f))
                            drawPath(path, accentColor.copy(alpha = fillAlpha))
                        }
                        if (control.showStroke) {
                            drawPath(path, borderCol, style = Stroke(width = strokePx))
                        }
                    }
                    else -> {
                        val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        val inset = strokePx * 0.5f
                        if (control.showBackground) {
                            drawRoundRect(
                                color = resolvedBgBaseColor.copy(alpha = 0.78f),
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2, size.height - inset * 2),
                                cornerRadius = corner
                            )
                            drawRoundRect(
                                color = accentColor.copy(alpha = fillAlpha),
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2, size.height - inset * 2),
                                cornerRadius = corner
                            )
                        }
                        if (control.showStroke) {
                            drawRoundRect(
                                color = borderCol,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - inset * 2, size.height - inset * 2),
                                cornerRadius = corner,
                                style = Stroke(width = strokePx)
                            )
                        }
                    }
                }
            }
        }

        if (mirrorCfg != null) {
            ButtonMirrorFeedLayer(
                mirrorConfig = mirrorCfg,
                isEditMode = isEditMode,
                accentColor = accentColor,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (mirrorCfg == null || !mirrorCfg.hideUnderlyingVisuals) {
            if (customBitmap != null) {
                Image(
                    bitmap = customBitmap,
                    contentDescription = control.label.ifBlank { "Layer Switch" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .clip(clipShape)
                )
            } else if (control.label.isNotBlank()) {
                Text(
                    text = control.label,
                    color = if (active) Color.White else Color(0xFFF0F4FA),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (control.label.length > 4) 11.sp else 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "Layer Switch",
                    tint = if (active) Color.White else Color(0xFFF0F4FA),
                    modifier = Modifier.size((control.sizeDp * 0.42f).coerceIn(18f, 34f).dp)
                )
            }
        }

        if (targetEnabled && !isEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8CE000))
            )
        }
        } // end visual Box

        if (useSeparateHitbox && hitboxLayout != null) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            hitboxLayout.hitboxLeftInUnionPx.roundToInt(),
                            hitboxLayout.hitboxTopInUnionPx.roundToInt()
                        )
                    }
                    .size(
                        width = (hitboxLayout.hitboxWidthPx / density.density).dp,
                        height = (hitboxLayout.hitboxHeightPx / density.density).dp
                    )
                    .then(touchModifier)
            )
        }
    }
}

private fun shapeForControl(shape: ControlShape): Shape = when (shape) {
    ControlShape.CIRCLE, ControlShape.RING -> CircleShape
    ControlShape.HEX -> GenericShape { size, _ ->
        addPath(buildHexagonPath(size.width, size.height, 0f))
    }
    ControlShape.PADDLE -> RoundedCornerShape(14.dp)
    ControlShape.KEYCAP -> RoundedCornerShape(11.dp)
    ControlShape.TOUCHPAD_RECT -> RoundedCornerShape(18.dp)
    ControlShape.PILL, ControlShape.CROSS -> RoundedCornerShape(50)
}

private fun buildHexagonPath(width: Float, height: Float, inset: Float): Path {
    val cx = width / 2f
    val cy = height / 2f
    val rx = (width / 2f) - inset
    val ry = (height / 2f) - inset
    return Path().apply {
        for (i in 0 until 6) {
            val angle = (PI / 3.0) * i - (PI / 6.0)
            val x = cx + rx * cos(angle).toFloat()
            val y = cy + ry * sin(angle).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

@Composable
fun PositionedVirtualControl(
    control: VirtualControl,
    containerWidthPx: Float,
    containerHeightPx: Float,
    notation: ControllerNotation,
    globalOpacity: Float,
    vibrationMode: VibrationMode,
    isEditMode: Boolean,
    isSelected: Boolean,
    isPressed: Boolean,
    isToggled: Boolean,
    onSelect: () -> Unit,
    onDragDelta: (dxPx: Float, dyPx: Float) -> Unit = { _, _ -> },
    onCommitPercent: (xPercent: Float, yPercent: Float) -> Unit = { _, _ -> },
    onResizeScales: ((widthScale: Float, heightScale: Float) -> Unit)? = null,
    isLocked: Boolean = false,
    activeProfile: ControllerProfile? = null,
    showAllHitboxes: Boolean = false
) {
    val density = LocalDensity.current
    val maxScale = when (control.controlType) {
        ControlType.INVISIBLE_TOUCHPAD -> 4.5f
        ControlType.SCREEN_MIRROR -> 3.6f
        else -> 2.6f
    }
    val (widthDp, heightDp) = computeControlDimensionsDp(control)
    val baseWNoScale = (widthDp / control.widthScale.coerceIn(0.45f, maxScale)).coerceAtLeast(32f)
    val baseHNoScale = (heightDp / control.heightScale.coerceIn(0.45f, maxScale)).coerceAtLeast(32f)
    val wPx = with(density) { widthDp.dp.toPx() }
    val hPx = with(density) { heightDp.dp.toPx() }
    val baseWPx = with(density) { baseWNoScale.dp.toPx() }.coerceAtLeast(32f)
    val baseHPx = with(density) { baseHNoScale.dp.toPx() }.coerceAtLeast(32f)

    val maxTopLeftX = (containerWidthPx - wPx).coerceAtLeast(0f)
    val maxTopLeftY = (containerHeightPx - hPx).coerceAtLeast(0f)
    val xPx = (control.xPercent * containerWidthPx - wPx / 2f).coerceIn(0f, maxTopLeftX)
    val yPx = (control.yPercent * containerHeightPx - hPx / 2f).coerceIn(0f, maxTopLeftY)

    val supportsCustomHitbox = control.controlType == ControlType.BUTTON ||
        control.controlType == ControlType.SHOULDER_PADDLE ||
        control.controlType == ControlType.LAYER_TOGGLE
    val customHitbox = control.hitboxConfig?.takeIf { it.enabled && supportsCustomHitbox }
    val hitboxLayout = remember(wPx, hPx, customHitbox, density.density) {
        if (customHitbox != null) {
            ScreenMirrorBridge.computeHitboxUnionLayout(wPx, hPx, customHitbox, density.density)
        } else {
            null
        }
    }

    var dragDeltaX by remember(control.id) { mutableFloatStateOf(0f) }
    var dragDeltaY by remember(control.id) { mutableFloatStateOf(0f) }
    val latestXPx by rememberUpdatedState(xPx)
    val latestYPx by rememberUpdatedState(yPx)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestOnCommit by rememberUpdatedState(onCommitPercent)
    val latestOnResize by rememberUpdatedState(onResizeScales)
    val latestControl by rememberUpdatedState(control)

    val canEditControl = isEditMode && !isLocked
    val showResizeHandles = canEditControl && isSelected && onResizeScales != null
    val handlePadDp = if (showResizeHandles) 16.dp else 0.dp
    val handlePadPx = with(density) { handlePadDp.toPx() }

    // Live edit mode dashed custom hitbox preview (never shifts the visual control or intercepts drag)
    if (isEditMode && customHitbox != null && hitboxLayout != null && (isSelected || showAllHitboxes)) {
        val hbLeftPx = xPx + hitboxLayout.unionShiftFromVisualLeftPx + hitboxLayout.hitboxLeftInUnionPx + dragDeltaX
        val hbTopPx = yPx + hitboxLayout.unionShiftFromVisualTopPx + hitboxLayout.hitboxTopInUnionPx + dragDeltaY
        CustomHitboxEditOverlay(
            hitboxConfig = customHitbox,
            visualShape = control.shape,
            isSelected = isSelected,
            modifier = Modifier
                .offset { IntOffset(hbLeftPx.roundToInt(), hbTopPx.roundToInt()) }
                .size(
                    width = (hitboxLayout.hitboxWidthPx / density.density).dp,
                    height = (hitboxLayout.hitboxHeightPx / density.density).dp
                )
        )
    }

    val usePlayUnion = !isEditMode && hitboxLayout != null && hitboxLayout.isCustomActive
    val outerLeftPx = if (usePlayUnion && hitboxLayout != null) {
        xPx + hitboxLayout.unionShiftFromVisualLeftPx
    } else {
        xPx - handlePadPx
    }
    val outerTopPx = if (usePlayUnion && hitboxLayout != null) {
        yPx + hitboxLayout.unionShiftFromVisualTopPx
    } else {
        yPx - handlePadPx
    }
    val outerWidthDp = if (usePlayUnion && hitboxLayout != null) {
        (hitboxLayout.unionWidthPx / density.density).dp
    } else {
        widthDp.dp + handlePadDp * 2
    }
    val outerHeightDp = if (usePlayUnion && hitboxLayout != null) {
        (hitboxLayout.unionHeightPx / density.density).dp
    } else {
        heightDp.dp + handlePadDp * 2
    }
    val innerWidthDp = if (usePlayUnion && hitboxLayout != null) outerWidthDp else widthDp.dp
    val innerHeightDp = if (usePlayUnion && hitboxLayout != null) outerHeightDp else heightDp.dp

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    outerLeftPx.roundToInt(),
                    outerTopPx.roundToInt()
                )
            }
            .size(
                width = outerWidthDp,
                height = outerHeightDp
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = innerWidthDp, height = innerHeightDp)
                .then(
                    if (canEditControl) {
                        Modifier.pointerInput(control.id, containerWidthPx, containerHeightPx, wPx, hPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val pointerId = down.id
                                down.consume()
                                latestOnSelect()

                                var prevPos = down.position
                                var totalTravel = 0f
                                val touchSlop = viewConfiguration.touchSlop
                                var didDrag = false

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pointer = event.changes.firstOrNull { it.id == pointerId }
                                        if (pointer == null || !pointer.pressed) {
                                            break
                                        }
                                        val dx = pointer.position.x - prevPos.x
                                        val dy = pointer.position.y - prevPos.y
                                        prevPos = pointer.position
                                        totalTravel += hypot(dx, dy)
                                        if (totalTravel > touchSlop) {
                                            didDrag = true
                                        }
                                        if (didDrag) {
                                            pointer.consume()
                                            dragDeltaX = (dragDeltaX + dx).coerceIn(-latestXPx, maxTopLeftX - latestXPx)
                                            dragDeltaY = (dragDeltaY + dy).coerceIn(-latestYPx, maxTopLeftY - latestYPx)
                                        }
                                    }
                                } finally {
                                    if (didDrag && containerWidthPx > 0f && containerHeightPx > 0f) {
                                        val finalTopLeftX = (latestXPx + dragDeltaX).coerceIn(0f, maxTopLeftX)
                                        val finalTopLeftY = (latestYPx + dragDeltaY).coerceIn(0f, maxTopLeftY)
                                        val centerXPercent = ((finalTopLeftX + wPx / 2f) / containerWidthPx)
                                        val centerYPercent = ((finalTopLeftY + hPx / 2f) / containerHeightPx)
                                        dragDeltaX = 0f
                                        dragDeltaY = 0f
                                        latestOnCommit(centerXPercent, centerYPercent)
                                    } else {
                                        dragDeltaX = 0f
                                        dragDeltaY = 0f
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            VirtualControlCanvasItem(
                control = control,
                notation = notation,
                globalOpacity = globalOpacity,
                vibrationMode = vibrationMode,
                isEditMode = isEditMode,
                isSelected = isSelected && !isLocked,
                isPressed = isPressed,
                isToggled = isToggled,
                onSelect = onSelect,
                onDragDelta = onDragDelta,
                activeProfile = activeProfile,
                modifier = if (canEditControl) {
                    Modifier.graphicsLayer {
                        translationX = dragDeltaX
                        translationY = dragDeltaY
                    }
                } else {
                    Modifier
                }
            )
        }

        // Free-style resize dots (X-axis on Right edge, Y-axis on Bottom edge, X+Y Corner on Bottom-Right)
        if (showResizeHandles && dragDeltaX == 0f && dragDeltaY == 0f) {
            // Right edge dot — Free-style X-axis (width) resize
            ResizeHandleDot(
                color = Color(0xFF00E5FF),
                tag = "resize_handle_x_${control.id}",
                modifier = Modifier.align(Alignment.CenterEnd),
                onDragDeltaPx = { dx, _ ->
                    val current = latestControl
                    val nextW = (current.widthScale + (dx * 2f) / baseWPx).coerceIn(0.45f, maxScale)
                    latestOnResize?.invoke(nextW, current.heightScale)
                }
            )
            // Bottom edge dot — Free-style Y-axis (height) resize
            ResizeHandleDot(
                color = Color(0xFFFFB300),
                tag = "resize_handle_y_${control.id}",
                modifier = Modifier.align(Alignment.BottomCenter),
                onDragDeltaPx = { _, dy ->
                    val current = latestControl
                    val nextH = (current.heightScale + (dy * 2f) / baseHPx).coerceIn(0.45f, maxScale)
                    latestOnResize?.invoke(current.widthScale, nextH)
                }
            )
            // Bottom-Right corner dot — Free-style X+Y proportional or diagonal resize
            ResizeHandleDot(
                color = Color(0xFF8CE000),
                tag = "resize_handle_xy_${control.id}",
                modifier = Modifier.align(Alignment.BottomEnd),
                onDragDeltaPx = { dx, dy ->
                    val current = latestControl
                    val nextW = (current.widthScale + (dx * 2f) / baseWPx).coerceIn(0.45f, maxScale)
                    val nextH = (current.heightScale + (dy * 2f) / baseHPx).coerceIn(0.45f, maxScale)
                    latestOnResize?.invoke(nextW, nextH)
                }
            )
        }
    }
}

@Composable
private fun ResizeHandleDot(
    color: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onDragDeltaPx: (dx: Float, dy: Float) -> Unit
) {
    val latestOnDrag by rememberUpdatedState(onDragDeltaPx)
    Box(
        modifier = modifier
            .size(30.dp)
            .testTag(tag)
            .pointerInput(tag) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    latestOnDrag(dragAmount.x, dragAmount.y)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(color)
                .border(2.dp, Color(0xFF080C12), CircleShape)
        )
    }
}
