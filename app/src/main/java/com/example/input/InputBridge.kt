package com.example.input

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import com.example.model.AxisPair
import com.example.model.BindingDomain
import com.example.model.ControlType
import com.example.model.ControllerProfile
import com.example.model.InputBinding
import com.example.model.LAYER_ID_BG_TOUCHPAD
import com.example.model.StickState
import com.example.model.TargetPlatformMode
import com.example.model.TelemetryEvent
import com.example.model.VirtualControl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

object InputBridge {

    fun interface KeyEventSink {
        fun onDispatchKeyEvent(event: KeyEvent)
    }

    interface PointerGestureSink {
        fun onLeftButton(isDown: Boolean)
        fun onRightButton(isDown: Boolean)
        fun onMiddleClick()
        fun onScroll(scrollUp: Boolean)
        fun onMouseSwipeStart() {}
        fun onMouseSwipe(dxPx: Float, dyPx: Float) {}
        fun onMouseSwipeEnd() {}
        fun onMouseFlick(dxPx: Float, dyPx: Float) {}
    }

    interface KeyboardTextSink {
        fun commitText(text: String)
        fun backspace()
        fun enter()
    }

    fun interface KeyboardController {
        fun onShowKeyboard()
    }

    fun interface FloatKeyboardHandler {
        fun onRequestFloatingKeyboard()
    }

    /**
     * Direct JavaScript input sink used by XenosWebPlayerActivity (Better-GFN Web Player).
     * When attached, all virtual buttons, sticks, touchpads, and gyro aim deltas route
     * directly into the embedded GeForce NOW WebView with zero IME or Accessibility latency.
     */
    interface WebInputSink {
        fun onGamepadButton(androidKeyCode: Int, isDown: Boolean)
        fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean)
        fun onMouseButton(button: Int, isDown: Boolean)
        fun onMouseScroll(scrollUp: Boolean)
        fun onMouseMove(dxPx: Float, dyPx: Float)
        fun onAnalogStick(isLeft: Boolean, x: Float, y: Float)
        fun onResetAll() {}
    }

    private var activeSink: KeyEventSink? = null
    private var pointerSink: PointerGestureSink? = null
    private var webInputSink: WebInputSink? = null
    private var textSink: KeyboardTextSink? = null
    private var keyboardController: KeyboardController? = null
    private var floatKeyboardHandler: FloatKeyboardHandler? = null
    private val eventIdGen = AtomicLong(1L)
    private val activeDownTimes = ConcurrentHashMap<Int, Long>()
    private val activeModifiers = ConcurrentHashMap<Int, Int>()

    private val _isImeConnected = MutableStateFlow(false)
    val isImeConnected: StateFlow<Boolean> = _isImeConnected.asStateFlow()

    private val _isAccessibilityConnected = MutableStateFlow(false)
    val isAccessibilityConnected: StateFlow<Boolean> = _isAccessibilityConnected.asStateFlow()

    private val _isOverlayRunning = MutableStateFlow(false)
    val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    private val _isAppInForeground = MutableStateFlow(false)
    val isAppInForeground: StateFlow<Boolean> = _isAppInForeground.asStateFlow()

    private val _targetMode = MutableStateFlow(TargetPlatformMode.GEFORCE_NOW)
    val targetMode: StateFlow<TargetPlatformMode> = _targetMode.asStateFlow()

    private val _pressedControlIds = MutableStateFlow<Set<String>>(emptySet())
    val pressedControlIds: StateFlow<Set<String>> = _pressedControlIds.asStateFlow()

    private data class ActiveToggleEntry(
        val controlId: String,
        val sourceLabel: String,
        val binding: InputBinding,
        val extraBindings: List<InputBinding>,
        val disableOnOtherToggle: Boolean
    )

    private val _toggledControlIds = MutableStateFlow<Set<String>>(emptySet())
    val toggledControlIds: StateFlow<Set<String>> = _toggledControlIds.asStateFlow()
    private val activeToggleEntries = ConcurrentHashMap<String, ActiveToggleEntry>()

    private val _leftStick = MutableStateFlow(StickState())
    val leftStick: StateFlow<StickState> = _leftStick.asStateFlow()

    private val _rightStick = MutableStateFlow(StickState())
    val rightStick: StateFlow<StickState> = _rightStick.asStateFlow()

    private val _telemetry = MutableStateFlow<List<TelemetryEvent>>(emptyList())
    val telemetry: StateFlow<List<TelemetryEvent>> = _telemetry.asStateFlow()

    private val _activeClusterDirections = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    private val activeAdsControlIds = ConcurrentHashMap.newKeySet<String>()
    private val _isAdsActive = MutableStateFlow(false)
    val isAdsActive: StateFlow<Boolean> = _isAdsActive.asStateFlow()
    private val activeOverlayTouchCount = AtomicInteger(0)
    private var lastSwipeTelemetryMs = 0L
    private var lastGyroTelemetryMs = 0L
    private val releaseFireScope: CoroutineScope by lazy {
        val dispatcher = runCatching { Dispatchers.Main.immediate }.getOrElse { Dispatchers.Default }
        CoroutineScope(SupervisorJob() + dispatcher)
    }
    private val activeReleaseFireJobs = ConcurrentHashMap<String, Job>()

    private val keyboardAnalogScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val keyboardAnalogLock = Any()
    @Volatile
    private var keyboardAnalogDuty = KeyboardAnalogModulator.DutyVector()
    @Volatile
    private var keyboardAnalogSourceLabel: String = "WASD 360°"
    private val keyboardAnalogStepper = KeyboardAnalogModulator.Stepper()
    private var keyboardAnalogHeldKeys: Set<Int> = emptySet()
    private var keyboardAnalogJob: Job? = null
    private var lastKeyboardAnalogTelemetryMs: Long = 0L

    data class ActiveAimHold(
        val controlId: String,
        val sourceLabel: String,
        val binding: InputBinding
    )

    data class ScreenBoundsRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    private val activeAimHolds = ConcurrentHashMap<String, ActiveAimHold>()
    private val cancelledAimHoldIds = ConcurrentHashMap.newKeySet<String>()
    private val cancelZones = ConcurrentHashMap<String, ScreenBoundsRect>()

    private val _isAimHoldActive = MutableStateFlow(false)
    val isAimHoldActive: StateFlow<Boolean> = _isAimHoldActive.asStateFlow()

    private val _isHoveringCancelZone = MutableStateFlow(false)
    val isHoveringCancelZone: StateFlow<Boolean> = _isHoveringCancelZone.asStateFlow()

    private var activeLayerProfileId: String? = null
    private var activeLayerDefaultsSignature: Set<String> = emptySet()
    private val _visibleLayerIds = MutableStateFlow<Set<String>>(emptySet())
    val visibleLayerIds: StateFlow<Set<String>> = _visibleLayerIds.asStateFlow()

    data class TouchVisualizerRipple(
        val id: Long,
        val xPx: Float,
        val yPx: Float,
        val accentHex: Long,
        val label: String,
        val timestampMs: Long
    )

    data class VisualizerKeyPill(
        val id: Long,
        val label: String,
        val accentHex: Long,
        val timestampMs: Long
    )

    private val _touchVisualizerEnabled = MutableStateFlow(false)
    val touchVisualizerEnabled: StateFlow<Boolean> = _touchVisualizerEnabled.asStateFlow()

    private val _buttonPressHighlightEnabled = MutableStateFlow(true)
    val buttonPressHighlightEnabled: StateFlow<Boolean> = _buttonPressHighlightEnabled.asStateFlow()

    private val _visualizerRipples = MutableStateFlow<List<TouchVisualizerRipple>>(emptyList())
    val visualizerRipples: StateFlow<List<TouchVisualizerRipple>> = _visualizerRipples.asStateFlow()

    private val _visualizerKeyPills = MutableStateFlow<List<VisualizerKeyPill>>(emptyList())
    val visualizerKeyPills: StateFlow<List<VisualizerKeyPill>> = _visualizerKeyPills.asStateFlow()

    fun setTouchVisualizerEnabled(enabled: Boolean) {
        _touchVisualizerEnabled.value = enabled
        if (!enabled) {
            _visualizerRipples.value = emptyList()
            _visualizerKeyPills.value = emptyList()
        }
    }

    fun setButtonPressHighlightEnabled(enabled: Boolean) {
        _buttonPressHighlightEnabled.value = enabled
    }

    fun emitTouchVisualizerRipple(
        xPx: Float,
        yPx: Float,
        accentHex: Long = 0xFF8CE000L,
        label: String = ""
    ) {
        if (!_touchVisualizerEnabled.value) return
        val now = System.currentTimeMillis()
        val ripple = TouchVisualizerRipple(
            id = eventIdGen.getAndIncrement(),
            xPx = xPx,
            yPx = yPx,
            accentHex = accentHex,
            label = label,
            timestampMs = now
        )
        _visualizerRipples.update { list ->
            (list.filter { now - it.timestampMs < 900L } + ripple).takeLast(14)
        }
        if (label.isNotBlank()) {
            emitVisualizerKeyEvent(label, accentHex)
        }
    }

    fun emitVisualizerKeyEvent(label: String, accentHex: Long = 0xFF00E5FFL) {
        if (!_touchVisualizerEnabled.value || label.isBlank()) return
        val now = System.currentTimeMillis()
        val pill = VisualizerKeyPill(
            id = eventIdGen.getAndIncrement(),
            label = label.take(14),
            accentHex = accentHex,
            timestampMs = now
        )
        _visualizerKeyPills.update { list ->
            (list.filter { now - it.timestampMs < 2400L } + pill).takeLast(6)
        }
    }

    private sealed interface PendingPointerAction {
        data object LeftTap : PendingPointerAction
        data object RightTap : PendingPointerAction
        data object MiddleTap : PendingPointerAction
        data class Scroll(val scrollUp: Boolean) : PendingPointerAction
        data class FlickSwipe(val dxPx: Float, val dyPx: Float) : PendingPointerAction
    }

    private var pendingPointerAction: PendingPointerAction? = null

    fun beginOverlayTouch() {
        activeOverlayTouchCount.incrementAndGet()
    }

    fun endOverlayTouch() {
        val remaining = activeOverlayTouchCount.decrementAndGet().coerceAtLeast(0)
        if (remaining <= 0) {
            activeOverlayTouchCount.set(0)
            flushPendingPointerAction()
        }
    }

    private fun canDispatchAccessibilityGestureNow(): Boolean =
        !_isAppInForeground.value && activeOverlayTouchCount.get() <= 0

    private fun flushPendingPointerAction() {
        if (!canDispatchAccessibilityGestureNow()) return
        val action = pendingPointerAction ?: return
        pendingPointerAction = null
        val sink = pointerSink ?: return
        when (action) {
            is PendingPointerAction.LeftTap -> {
                sink.onLeftButton(true)
                sink.onLeftButton(false)
            }
            is PendingPointerAction.RightTap -> {
                sink.onRightButton(true)
                sink.onRightButton(false)
            }
            is PendingPointerAction.MiddleTap -> {
                sink.onMiddleClick()
            }
            is PendingPointerAction.Scroll -> {
                sink.onScroll(action.scrollUp)
            }
            is PendingPointerAction.FlickSwipe -> {
                sink.onMouseFlick(action.dxPx, action.dyPx)
            }
        }
    }

    fun attachImeSink(sink: KeyEventSink?) {
        activeSink = sink
        _isImeConnected.value = sink != null
    }

    fun attachPointerSink(sink: PointerGestureSink?) {
        pointerSink = sink
        _isAccessibilityConnected.value = sink != null
    }

    fun attachKeyboardTextSink(sink: KeyboardTextSink?) {
        textSink = sink
    }

    fun attachKeyboardController(controller: KeyboardController?) {
        keyboardController = controller
    }

    fun attachFloatKeyboardHandler(handler: FloatKeyboardHandler?) {
        floatKeyboardHandler = handler
    }

    fun attachWebInputSink(sink: WebInputSink?) {
        webInputSink = sink
    }

    fun requestShowKeyboard(): Boolean {
        val controller = keyboardController ?: return false
        controller.onShowKeyboard()
        return true
    }

    fun requestFloatingKeyboard(): Boolean {
        val handler = floatKeyboardHandler ?: return false
        handler.onRequestFloatingKeyboard()
        return true
    }

    fun dispatchCommitText(text: String) {
        val sink = textSink
        if (sink != null) {
            sink.commitText(text)
        }
        recordTelemetry("Keyboard", text, "TEXT", "Floating KB", BindingDomain.KEYBOARD)
    }

    fun dispatchBackspace() {
        val sink = textSink
        if (sink != null) {
            sink.backspace()
        } else {
            dispatchRawKey(KeyEvent.KEYCODE_DEL, KeyEvent.ACTION_DOWN)
            dispatchRawKey(KeyEvent.KEYCODE_DEL, KeyEvent.ACTION_UP)
        }
    }

    fun dispatchEnter() {
        val sink = textSink
        if (sink != null) {
            sink.enter()
        } else {
            dispatchRawKey(KeyEvent.KEYCODE_ENTER, KeyEvent.ACTION_DOWN)
            dispatchRawKey(KeyEvent.KEYCODE_ENTER, KeyEvent.ACTION_UP)
        }
    }

    fun setOverlayRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }

    fun setAppForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }

    fun setTargetMode(mode: TargetPlatformMode) {
        _targetMode.value = mode
    }

    private fun isAdsBinding(sourceLabel: String, binding: InputBinding): Boolean {
        val idLower = binding.id.lowercase()
        val labelUpper = sourceLabel.uppercase()
        return idLower == "btn_lt" ||
            idLower == "mouse_right" ||
            idLower == "mouse_m2" ||
            binding.primaryKeyCode == KeyEvent.KEYCODE_BUTTON_L2 ||
            labelUpper == "LT" ||
            labelUpper == "L2" ||
            labelUpper == "RMB" ||
            labelUpper.contains("ADS") ||
            labelUpper.contains("AIM")
    }

    fun pressControl(controlId: String, sourceLabel: String, binding: InputBinding) {
        _pressedControlIds.update { it + controlId }
        if (isAdsBinding(sourceLabel, binding)) {
            activeAdsControlIds += controlId
            _isAdsActive.value = activeAdsControlIds.isNotEmpty()
        }
        dispatchBindingAction(sourceLabel, binding, isDown = true)
        emitVisualizerKeyEvent(sourceLabel.ifBlank { binding.codeLabel })
    }

    fun releaseControl(controlId: String, sourceLabel: String, binding: InputBinding) {
        _pressedControlIds.update { it - controlId }
        if (activeAdsControlIds.remove(controlId)) {
            _isAdsActive.value = activeAdsControlIds.isNotEmpty()
        }
        dispatchBindingAction(sourceLabel, binding, isDown = false)
    }

    fun pressControlWithCombos(
        controlId: String,
        sourceLabel: String,
        primary: InputBinding,
        extraBindings: List<InputBinding>
    ) {
        pressControl(controlId, sourceLabel, primary)
        extraBindings.forEach { extra ->
            dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = true)
        }
        if (extraBindings.isNotEmpty()) {
            val comboTag = (listOf(primary.codeLabel) + extraBindings.map { it.codeLabel }).joinToString("+")
            emitVisualizerKeyEvent(comboTag, 0xFFB388FFL)
        }
    }

    fun releaseControlWithCombos(
        controlId: String,
        sourceLabel: String,
        primary: InputBinding,
        extraBindings: List<InputBinding>
    ) {
        extraBindings.asReversed().forEach { extra ->
            dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = false)
        }
        releaseControl(controlId, sourceLabel, primary)
    }

    fun pulseBinding(
        sourceLabel: String,
        binding: InputBinding,
        extraBindings: List<InputBinding> = emptyList(),
        pulseMs: Long = 75L,
        accentHex: Long = 0xFF00E5FFL
    ) {
        val safeMs = pulseMs.coerceIn(30L, 260L)
        val displayLabel = if (extraBindings.isEmpty()) {
            sourceLabel.ifBlank { binding.codeLabel }
        } else {
            (listOf(binding.codeLabel) + extraBindings.map { it.codeLabel }).joinToString("+")
        }
        emitVisualizerKeyEvent(displayLabel, accentHex)
        releaseFireScope.launch {
            dispatchBindingAction(sourceLabel, binding, isDown = true)
            extraBindings.forEach { extra ->
                dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = true)
            }
            delay(safeMs)
            extraBindings.asReversed().forEach { extra ->
                dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = false)
            }
            dispatchBindingAction(sourceLabel, binding, isDown = false)
        }
    }

    fun toggleControl(
        controlId: String,
        sourceLabel: String,
        binding: InputBinding,
        extraBindings: List<InputBinding> = emptyList(),
        disableOnOtherToggle: Boolean = false
    ): Boolean {
        val willBeActive = controlId !in _toggledControlIds.value
        if (willBeActive) {
            // Auto-disable any other currently-active toggle that opted into "disable if other toggle is active"
            val toDisable = activeToggleEntries.values.filter {
                it.controlId != controlId && it.disableOnOtherToggle
            }
            toDisable.forEach { other ->
                activeToggleEntries.remove(other.controlId)
                _toggledControlIds.update { it - other.controlId }
                _pressedControlIds.update { it - other.controlId }
                if (activeAdsControlIds.remove(other.controlId)) {
                    _isAdsActive.value = activeAdsControlIds.isNotEmpty()
                }
                other.extraBindings.asReversed().forEach { extra ->
                    dispatchBindingAction("${other.sourceLabel}+${extra.codeLabel}", extra, isDown = false)
                }
                dispatchBindingAction(other.sourceLabel, other.binding, isDown = false)
            }

            activeToggleEntries[controlId] = ActiveToggleEntry(
                controlId = controlId,
                sourceLabel = sourceLabel,
                binding = binding,
                extraBindings = extraBindings,
                disableOnOtherToggle = disableOnOtherToggle
            )
            _toggledControlIds.update { it + controlId }
            _pressedControlIds.update { it + controlId }
            if (isAdsBinding(sourceLabel, binding)) {
                activeAdsControlIds += controlId
                _isAdsActive.value = activeAdsControlIds.isNotEmpty()
            }
            emitVisualizerKeyEvent(sourceLabel.ifBlank { binding.codeLabel })
            dispatchBindingAction(sourceLabel, binding, isDown = true)
            extraBindings.forEach { extra ->
                dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = true)
            }
        } else {
            activeToggleEntries.remove(controlId)
            _toggledControlIds.update { it - controlId }
            _pressedControlIds.update { it - controlId }
            if (activeAdsControlIds.remove(controlId)) {
                _isAdsActive.value = activeAdsControlIds.isNotEmpty()
            }
            extraBindings.asReversed().forEach { extra ->
                dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = false)
            }
            dispatchBindingAction(sourceLabel, binding, isDown = false)
        }
        return willBeActive
    }

    fun pulseTurbo(
        sourceLabel: String,
        binding: InputBinding,
        extraBindings: List<InputBinding> = emptyList()
    ) {
        dispatchBindingAction(sourceLabel, binding, isDown = true, actionOverride = "TURBO_HIT")
        extraBindings.forEach { extra ->
            dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = true, actionOverride = "TURBO_HIT")
        }
        val web = webInputSink
        if (binding.domain == BindingDomain.MOUSE) {
            if (web != null) {
                when (binding.id) {
                    "mouse_left", "mouse_m1" -> web.onMouseButton(0, false)
                    "mouse_right", "mouse_m2" -> web.onMouseButton(2, false)
                    "mouse_middle", "mouse_m3" -> web.onMouseButton(1, false)
                }
            } else if (canDispatchAccessibilityGestureNow()) {
                if (binding.id == "mouse_left" || binding.id == "mouse_m1") {
                    pointerSink?.onLeftButton(false)
                } else if (binding.id == "mouse_right" || binding.id == "mouse_m2") {
                    pointerSink?.onRightButton(false)
                }
            }
        } else {
            sendKeyToSink(binding.primaryKeyCode, KeyEvent.ACTION_UP, 0, binding.domain)
        }
        extraBindings.asReversed().forEach { extra ->
            dispatchBindingAction("$sourceLabel+${extra.codeLabel}", extra, isDown = false)
        }
    }

    /**
     * Executes Hold-to-Aim / Release-to-Fire on finger release:
     * Fires [fireBinding] while [aimBinding] is still held so scoped/ADS accuracy is preserved,
     * holds the fire pulse for [pulseMs], then releases [fireBinding] followed by [aimBinding].
     */
    fun triggerReleaseFireAndEndAim(
        controlId: String,
        sourceLabel: String,
        aimBinding: InputBinding,
        fireBinding: InputBinding,
        pulseMs: Long = 90L
    ) {
        activeReleaseFireJobs.remove(controlId)?.cancel()
        val safePulseMs = pulseMs.coerceIn(35L, 260L)
        val job = releaseFireScope.launch {
            dispatchBindingAction("$sourceLabel (Fire)", fireBinding, isDown = true, actionOverride = "REL_FIRE_DOWN")
            delay(safePulseMs)
            dispatchBindingAction("$sourceLabel (Fire)", fireBinding, isDown = false, actionOverride = "REL_FIRE_UP")
            delay(18L)
            releaseControl(controlId, sourceLabel, aimBinding)
            activeReleaseFireJobs.remove(controlId)
        }
        activeReleaseFireJobs[controlId] = job
    }

    fun beginAimHold(controlId: String, sourceLabel: String, binding: InputBinding) {
        cancelledAimHoldIds.remove(controlId)
        activeAimHolds[controlId] = ActiveAimHold(controlId, sourceLabel, binding)
        _isAimHoldActive.value = activeAimHolds.isNotEmpty()
    }

    fun endAimHold(controlId: String) {
        activeAimHolds.remove(controlId)
        val hasAny = activeAimHolds.isNotEmpty()
        _isAimHoldActive.value = hasAny
        if (!hasAny) {
            _isHoveringCancelZone.value = false
        }
    }

    fun registerCancelZone(controlId: String, left: Float, top: Float, right: Float, bottom: Float) {
        cancelZones[controlId] = ScreenBoundsRect(left, top, right, bottom)
    }

    fun unregisterCancelZone(controlId: String) {
        cancelZones.remove(controlId)
    }

    fun isPointInCancelZone(rootX: Float, rootY: Float, slopPx: Float = 14f): Boolean =
        cancelZones.values.any { rect ->
            rootX >= (rect.left - slopPx) &&
                rootX <= (rect.right + slopPx) &&
                rootY >= (rect.top - slopPx) &&
                rootY <= (rect.bottom + slopPx)
        }

    fun setHoveringCancelZone(hovering: Boolean) {
        if (_isHoveringCancelZone.value != hovering) {
            _isHoveringCancelZone.value = hovering
        }
    }

    /**
     * Immediately cancels all active Drag-to-Aim and Hold-to-Aim / Release-to-Fire holds:
     * releases held aim bindings (e.g. RMB / LT) cleanly and suppresses Release-to-Fire on finger lift.
     */
    fun cancelActiveAimHolds(): Boolean {
        if (activeAimHolds.isEmpty()) return false
        activeReleaseFireJobs.values.forEach { it.cancel() }
        activeReleaseFireJobs.clear()
        val holds = activeAimHolds.values.toList()
        activeAimHolds.clear()
        _isAimHoldActive.value = false
        _isHoveringCancelZone.value = false
        holds.forEach { hold ->
            cancelledAimHoldIds += hold.controlId
            releaseControl(hold.controlId, hold.sourceLabel, hold.binding)
        }
        recordTelemetry(
            sourceLabel = "Cancel",
            codeLabel = "X",
            actionName = "AIM_CANCEL",
            detail = "Released ${holds.size} held aim binding(s)",
            domain = BindingDomain.EXTRA
        )
        return true
    }

    fun consumeCancelledAimHold(controlId: String): Boolean =
        cancelledAimHoldIds.remove(controlId)

    fun initProfileLayers(profile: ControllerProfile, forceReset: Boolean = false) {
        val resolvedIds = profile.resolvedLayers().map { it.id }.toSet()
        val defaultVisible = profile.defaultVisibleLayerIds()
        if (forceReset ||
            activeLayerProfileId != profile.id ||
            activeLayerDefaultsSignature != defaultVisible ||
            _visibleLayerIds.value.isEmpty()
        ) {
            activeLayerProfileId = profile.id
            activeLayerDefaultsSignature = defaultVisible
            _visibleLayerIds.value = defaultVisible
        } else {
            // Keep existing live visibility while ensuring bg touchpad layer stays available
            // and pruning removed layer IDs.
            val current = _visibleLayerIds.value.intersect(resolvedIds).toMutableSet()
            if (LAYER_ID_BG_TOUCHPAD in resolvedIds) {
                current += LAYER_ID_BG_TOUCHPAD
            }
            if (current.isEmpty()) {
                _visibleLayerIds.value = defaultVisible
            } else {
                _visibleLayerIds.value = current
            }
        }
    }

    /**
     * Returns the live visible layer set if InputBridge is already synced to [profile]'s
     * current layer defaults; otherwise immediately returns [ControllerProfile.defaultVisibleLayerIds]
     * so Frame 0 on launch never displays stale or invisible layers before LaunchedEffect runs.
     */
    fun resolveLiveVisibleLayerIds(
        profile: ControllerProfile,
        liveVisibleLayerIds: Set<String>
    ): Set<String> {
        val defaultVisible = profile.defaultVisibleLayerIds()
        return if (
            activeLayerProfileId == profile.id &&
            activeLayerDefaultsSignature == defaultVisible &&
            liveVisibleLayerIds.isNotEmpty()
        ) {
            liveVisibleLayerIds
        } else {
            defaultVisible
        }
    }

    fun toggleLayer(
        targetLayerId: String,
        fallbackLayerId: String? = null,
        profile: ControllerProfile? = null
    ): Boolean {
        if (targetLayerId.isBlank()) return false
        val current = _visibleLayerIds.value
        val wasVisible = targetLayerId in current
        val next = current.toMutableSet()
        val validFallback = fallbackLayerId?.takeIf { it.isNotBlank() && it != targetLayerId }

        if (wasVisible) {
            next.remove(targetLayerId)
            releaseControlsForHiddenLayer(profile, targetLayerId)
            if (validFallback != null) {
                next.add(validFallback)
            }
        } else {
            next.add(targetLayerId)
            if (validFallback != null) {
                next.remove(validFallback)
                releaseControlsForHiddenLayer(profile, validFallback)
            }
        }
        _visibleLayerIds.value = next
        val targetName = profile?.resolvedLayers()?.firstOrNull { it.id == targetLayerId }?.name ?: targetLayerId
        recordTelemetry(
            sourceLabel = "Layer Switch",
            codeLabel = targetName,
            actionName = if (!wasVisible) "LAYER_ON" else "LAYER_OFF",
            detail = validFallback?.let { fb ->
                val fbName = profile?.resolvedLayers()?.firstOrNull { it.id == fb }?.name ?: fb
                if (wasVisible) "Enabled $fbName" else "Disabled $fbName"
            } ?: "Active layers: ${next.size}",
            domain = BindingDomain.EXTRA
        )
        return !wasVisible
    }

    private fun releaseControlsForHiddenLayer(profile: ControllerProfile?, hiddenLayerId: String) {
        if (profile == null) return
        val controlsOnLayer = profile.controls.filter { control ->
            profile.effectiveLayerIdFor(control) == hiddenLayerId &&
                !(control.controlType == ControlType.LAYER_TOGGLE && control.keepSwitchVisible)
        }
        controlsOnLayer.forEach { control ->
            releaseHiddenControlIfActive(control)
        }
    }

    private fun releaseHiddenControlIfActive(control: VirtualControl) {
        activeReleaseFireJobs.remove(control.id)?.cancel()
        if (activeAimHolds.remove(control.id) != null) {
            cancelledAimHoldIds += control.id
            _isAimHoldActive.value = activeAimHolds.isNotEmpty()
            if (!_isAimHoldActive.value) _isHoveringCancelZone.value = false
        }
        val wasPressed = control.id in _pressedControlIds.value
        val wasToggled = control.id in _toggledControlIds.value
        if (wasToggled) {
            activeToggleEntries.remove(control.id)
            _toggledControlIds.update { it - control.id }
        }
        if (wasPressed || wasToggled) {
            releaseControl(control.id, control.label, control.binding)
        }
    }

    fun defaultReleaseFireBindingFor(aimBinding: InputBinding): InputBinding =
        if (aimBinding.domain == BindingDomain.CONTROLLER) {
            InputBinding(
                id = "btn_rt",
                domain = BindingDomain.CONTROLLER,
                primaryKeyCode = KeyEvent.KEYCODE_BUTTON_R2,
                codeLabel = "RT",
                commandTitle = "Right Trigger (Fire)"
            )
        } else {
            InputBinding(
                id = "mouse_left",
                domain = BindingDomain.MOUSE,
                primaryKeyCode = KeyEvent.KEYCODE_BUTTON_1,
                codeLabel = "LMB",
                commandTitle = "Left Mouse Click (Fire)"
            )
        }

    @Volatile
    private var lastOverlayRightStickSwipeMs: Long = 0L

    fun updateAnalogStick(
        axisPair: AxisPair,
        sourceLabel: String,
        rawX: Float,
        rawY: Float,
        deadzone: Float,
        sensitivity: Float,
        active: Boolean
    ) {
        if (axisPair == AxisPair.WASD_ANALOG) {
            updateKeyboardAnalogStick(
                sourceLabel = sourceLabel,
                rawX = rawX,
                rawY = rawY,
                deadzone = deadzone,
                sensitivity = sensitivity,
                active = active
            )
            return
        }

        val adjX = applyDeadzoneAndCurve(rawX, deadzone, sensitivity)
        val adjY = applyDeadzoneAndCurve(rawY, deadzone, sensitivity)
        val state = StickState(x = adjX, y = adjY, active = active)

        val web = webInputSink
        if (axisPair == AxisPair.RIGHT_STICK) {
            _rightStick.value = state
            if (web != null) {
                web.onAnalogStick(isLeft = false, x = if (active) adjX else 0f, y = if (active) adjY else 0f)
            } else {
                // Overlay Mode fallback: route Right Stick to smooth camera swipe or arrow keys
                val ptr = pointerSink
                if (ptr != null && canDispatchAccessibilityGestureNow()) {
                    if (active && (kotlin.math.abs(adjX) > 0.08f || kotlin.math.abs(adjY) > 0.08f)) {
                        val now = safeUptimeMillis()
                        if (now - lastOverlayRightStickSwipeMs >= 55L) {
                            lastOverlayRightStickSwipeMs = now
                            val stepScale = (28f * sensitivity.coerceIn(0.4f, 4.0f))
                            ptr.onMouseSwipe(adjX * stepScale, adjY * stepScale)
                        }
                    }
                } else {
                    updateDirectionalCluster(
                        controlId = "__rstick_overlay__",
                        sourceLabel = sourceLabel,
                        axisPair = AxisPair.ARROW_KEYS,
                        x = if (active) adjX else 0f,
                        y = if (active) adjY else 0f,
                        active = active
                    )
                }
            }
        } else {
            _leftStick.value = state
            if (web != null) {
                web.onAnalogStick(isLeft = true, x = if (active) adjX else 0f, y = if (active) adjY else 0f)
            } else {
                // Overlay Mode fallback: route Left Stick to WASD movement keys so Controller layouts work in overlay
                updateDirectionalCluster(
                    controlId = "__lstick_overlay__",
                    sourceLabel = sourceLabel,
                    axisPair = AxisPair.WASD_KEYS,
                    x = if (active) adjX else 0f,
                    y = if (active) adjY else 0f,
                    active = active
                )
            }
        }

        if (active && (kotlin.math.abs(adjX) > 0.02f || kotlin.math.abs(adjY) > 0.02f)) {
            recordTelemetry(
                sourceLabel = sourceLabel,
                codeLabel = if (axisPair == AxisPair.RIGHT_STICK) "AXIS_Z/RZ" else "AXIS_X/Y",
                actionName = "AXIS_MOVE",
                detail = "X=%.2f  Y=%.2f".format(adjX, adjY),
                domain = BindingDomain.ANALOG_AXIS
            )
        } else if (!active) {
            recordTelemetry(
                sourceLabel = sourceLabel,
                codeLabel = if (axisPair == AxisPair.RIGHT_STICK) "AXIS_Z/RZ" else "AXIS_X/Y",
                actionName = "AXIS_CENTER",
                detail = "X=0.00  Y=0.00",
                domain = BindingDomain.ANALOG_AXIS
            )
        }
    }

    private fun updateKeyboardAnalogStick(
        sourceLabel: String,
        rawX: Float,
        rawY: Float,
        deadzone: Float,
        sensitivity: Float,
        active: Boolean
    ) {
        val duty = KeyboardAnalogModulator.computeDuty(
            rawX = rawX,
            rawY = rawY,
            deadzone = deadzone,
            sensitivity = sensitivity,
            active = active
        )
        // Update local stick visual preview only — NEVER call webInputSink.onAnalogStick()
        // so games like Dead by Daylight see pure Keyboard input with zero controller prompt flicker.
        _leftStick.value = StickState(x = duty.adjX, y = duty.adjY, active = active && !duty.isIdle)

        if (duty.isIdle) {
            stopKeyboardAnalogModulator()
            if (!active) {
                recordTelemetry(
                    sourceLabel = sourceLabel.ifBlank { "WASD 360°" },
                    codeLabel = "WASD 360°",
                    actionName = "KBD_CENTER",
                    detail = "W/A/S/D released",
                    domain = BindingDomain.KEYBOARD
                )
            }
            return
        }

        keyboardAnalogSourceLabel = sourceLabel.ifBlank { "WASD 360°" }
        keyboardAnalogDuty = duty

        synchronized(keyboardAnalogLock) {
            if (keyboardAnalogJob?.isActive != true) {
                // Immediately step tick 0 for zero-latency initial key press
                applyKeyboardAnalogKeySet(keyboardAnalogStepper.step(duty))
                keyboardAnalogJob = keyboardAnalogScope.launch {
                    while (true) {
                        delay(16L)
                        val currentDuty = keyboardAnalogDuty
                        if (currentDuty.isIdle) {
                            break
                        }
                        synchronized(keyboardAnalogLock) {
                            applyKeyboardAnalogKeySet(keyboardAnalogStepper.step(currentDuty))
                        }
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastKeyboardAnalogTelemetryMs >= 160L) {
            lastKeyboardAnalogTelemetryMs = now
            val deg = ((Math.toDegrees(kotlin.math.atan2(duty.adjX.toDouble(), (-duty.adjY).toDouble())) + 360.0) % 360.0).toInt()
            recordTelemetry(
                sourceLabel = keyboardAnalogSourceLabel,
                codeLabel = "WASD 360°",
                actionName = "KBD_STEER",
                detail = "${deg}°  W=${(duty.dutyW * 100).toInt()}% S=${(duty.dutyS * 100).toInt()}% A=${(duty.dutyA * 100).toInt()}% D=${(duty.dutyD * 100).toInt()}%",
                domain = BindingDomain.KEYBOARD
            )
        }
    }

    private fun applyKeyboardAnalogKeySet(desired: Set<Int>) {
        val previous = keyboardAnalogHeldKeys
        if (previous == desired) return
        val released = previous - desired
        val pressed = desired - previous
        // Release opposite/inactive keys first for SOCD-clean transitions
        released.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_UP, 0, BindingDomain.KEYBOARD)
        }
        pressed.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_DOWN, 0, BindingDomain.KEYBOARD)
        }
        keyboardAnalogHeldKeys = desired
        _activeClusterDirections.update { it + ("__wasd_analog__" to desired) }
    }

    private fun stopKeyboardAnalogModulator() {
        synchronized(keyboardAnalogLock) {
            keyboardAnalogDuty = KeyboardAnalogModulator.DutyVector()
            keyboardAnalogJob?.cancel()
            keyboardAnalogJob = null
            keyboardAnalogStepper.reset()
            applyKeyboardAnalogKeySet(emptySet())
        }
    }

    fun updateDirectionalCluster(
        controlId: String,
        sourceLabel: String,
        axisPair: AxisPair,
        x: Float,
        y: Float,
        active: Boolean
    ) {
        val threshold = 0.35f
        val keySet = if (!active) {
            emptySet()
        } else {
            val codes = mutableSetOf<Int>()
            when (axisPair) {
                AxisPair.WASD_KEYS -> {
                    if (y < -threshold) codes += KeyEvent.KEYCODE_W
                    if (y > threshold) codes += KeyEvent.KEYCODE_S
                    if (x < -threshold) codes += KeyEvent.KEYCODE_A
                    if (x > threshold) codes += KeyEvent.KEYCODE_D
                }
                AxisPair.TOUCHPAD_QE -> {
                    if (x < -threshold) codes += KeyEvent.KEYCODE_Q
                    if (x > threshold) codes += KeyEvent.KEYCODE_E
                    if (y < -threshold) codes += KeyEvent.KEYCODE_DPAD_UP
                    if (y > threshold) codes += KeyEvent.KEYCODE_DPAD_DOWN
                }
                AxisPair.TOUCHPAD_IJKL -> {
                    if (y < -threshold) codes += KeyEvent.KEYCODE_I
                    if (y > threshold) codes += KeyEvent.KEYCODE_K
                    if (x < -threshold) codes += KeyEvent.KEYCODE_J
                    if (x > threshold) codes += KeyEvent.KEYCODE_L
                }
                AxisPair.TOUCHPAD_DIRECT_PASS, AxisPair.TOUCHPAD_INVISIBLE -> Unit
                else -> {
                    if (y < -threshold) codes += KeyEvent.KEYCODE_DPAD_UP
                    if (y > threshold) codes += KeyEvent.KEYCODE_DPAD_DOWN
                    if (x < -threshold) codes += KeyEvent.KEYCODE_DPAD_LEFT
                    if (x > threshold) codes += KeyEvent.KEYCODE_DPAD_RIGHT
                }
            }
            codes
        }

        val previous = _activeClusterDirections.value[controlId] ?: emptySet()
        val released = previous - keySet
        val pressed = keySet - previous

        val domain = when (axisPair) {
            AxisPair.DPAD_4WAY, AxisPair.TOUCHPAD_DPAD -> BindingDomain.CONTROLLER
            else -> BindingDomain.KEYBOARD
        }

        pressed.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_DOWN, 0, domain)
            recordTelemetry(
                sourceLabel = sourceLabel,
                codeLabel = safeKeyCodeName(code),
                actionName = "KEY_DOWN",
                detail = "scan=${resolveLinuxScanCode(code, domain)}",
                domain = domain
            )
        }
        released.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_UP, 0, domain)
            recordTelemetry(
                sourceLabel = sourceLabel,
                codeLabel = safeKeyCodeName(code),
                actionName = "KEY_UP",
                detail = "scan=${resolveLinuxScanCode(code, domain)}",
                domain = domain
            )
        }

        _activeClusterDirections.update { it + (controlId to keySet) }
    }

    fun hasWebInputSink(): Boolean = webInputSink != null

    fun updateTouchpadLook(
        controlId: String,
        sourceLabel: String,
        axisPair: AxisPair,
        normX: Float,
        normY: Float,
        deadzone: Float,
        invertY: Boolean,
        active: Boolean
    ) {
        val effY = if (invertY) -normY else normY
        val web = webInputSink
        if (web != null) {
            val adjX = if (active) applyDeadzoneAndCurve(normX, deadzone, 1.0f) else 0f
            val adjY = if (active) applyDeadzoneAndCurve(effY, deadzone, 1.0f) else 0f
            _rightStick.value = StickState(
                x = adjX.coerceIn(-1f, 1f),
                y = adjY.coerceIn(-1f, 1f),
                active = active
            )
            web.onAnalogStick(isLeft = false, x = adjX, y = adjY)
            return
        }

        val thresh = (deadzone * 2.2f).coerceIn(0.14f, 0.45f)
        val filteredX = if (!active || kotlin.math.abs(normX) < thresh) 0f else normX
        val filteredY = if (!active || kotlin.math.abs(effY) < thresh) 0f else effY

        _rightStick.value = StickState(
            x = filteredX.coerceIn(-1f, 1f),
            y = filteredY.coerceIn(-1f, 1f),
            active = active
        )

        if (axisPair != AxisPair.TOUCHPAD_DIRECT_PASS && axisPair != AxisPair.TOUCHPAD_INVISIBLE) {
            // Map continuous swipe vector cleanly to held directional look keys with threshold 0.35
            val scaledX = if (filteredX == 0f) 0f else kotlin.math.sign(filteredX) * 0.8f
            val scaledY = if (filteredY == 0f) 0f else kotlin.math.sign(filteredY) * 0.8f
            updateDirectionalCluster(
                controlId = controlId,
                sourceLabel = sourceLabel,
                axisPair = axisPair,
                x = scaledX,
                y = scaledY,
                active = active
            )
        }
    }

    fun startTouchpadMouseMove() {
        if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onMouseSwipeStart()
        }
    }

    fun endTouchpadMouseMove() {
        _rightStick.value = StickState()
        if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onMouseSwipeEnd()
        }
    }

    fun commitTouchpadFlickSwipe(
        sourceLabel: String,
        totalDeltaXPx: Float,
        totalDeltaYPx: Float,
        sensitivity: Float,
        invertY: Boolean
    ) {
        // Web Player already receives live frame-by-frame mouse deltas during drag;
        // re-sending totalDelta on finger lift would cause the mouse cursor to jump twice.
        if (webInputSink != null) return

        val effDy = if (invertY) -totalDeltaYPx else totalDeltaYPx
        val scaledDx = deltaXScaled(totalDeltaXPx, sensitivity)
        val scaledDy = deltaXScaled(effDy, sensitivity)
        if (kotlin.math.abs(scaledDx) < 0.5f && kotlin.math.abs(scaledDy) < 0.5f) return

        if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onMouseFlick(scaledDx, scaledDy)
        } else if (!_isAppInForeground.value) {
            pendingPointerAction = PendingPointerAction.FlickSwipe(scaledDx, scaledDy)
        }
        recordTelemetry(
            sourceLabel = sourceLabel,
            codeLabel = "FLICK",
            actionName = "CAMERA_SWIPE",
            detail = "dx=%.1f  dy=%.1f (%s)".format(scaledDx, scaledDy, _targetMode.value.shortLabel),
            domain = BindingDomain.MOUSE
        )
    }

    fun updateTouchpadMouseMove(
        controlId: String,
        sourceLabel: String,
        axisPair: AxisPair,
        deltaXPx: Float,
        deltaYPx: Float,
        sensitivity: Float,
        invertY: Boolean,
        isFlickInertia: Boolean,
        active: Boolean
    ) {
        if (!active) {
            endTouchpadMouseMove()
            return
        }

        val effDy = if (invertY) -deltaYPx else deltaYPx
        val scaledDx = deltaXScaled(deltaXPx, sensitivity)
        val scaledDy = deltaXScaled(effDy, sensitivity)

        val normX = (scaledDx / 22f).coerceIn(-1f, 1f)
        val normY = (scaledDy / 22f).coerceIn(-1f, 1f)
        _rightStick.value = StickState(x = normX, y = normY, active = true)

        if (kotlin.math.abs(scaledDx) > 0.05f || kotlin.math.abs(scaledDy) > 0.05f) {
            val web = webInputSink
            if (web != null) {
                web.onMouseMove(scaledDx, scaledDy)
            } else if (canDispatchAccessibilityGestureNow()) {
                // Only stream live Accessibility pointer gestures when no physical overlay fingers are held;
                // otherwise Physical-Touch Touchpads commit their accumulated flick smoothly on release so Android doesn't cancel the drag!
                pointerSink?.onMouseSwipe(scaledDx, scaledDy)
            }
            // Throttle telemetry writes during continuous drags/flicks to avoid 120Hz list allocations
            val now = System.currentTimeMillis()
            if (now - lastSwipeTelemetryMs >= 180L) {
                lastSwipeTelemetryMs = now
                recordTelemetry(
                    sourceLabel = sourceLabel,
                    codeLabel = if (isFlickInertia) "FLICK" else "MOUSE_PAD",
                    actionName = if (isFlickInertia) "INERTIA" else "SWIPE",
                    detail = "dx=%.1f  dy=%.1f (%s)".format(scaledDx, scaledDy, _targetMode.value.shortLabel),
                    domain = BindingDomain.MOUSE
                )
            }
        }
    }

    fun dispatchMouseTapClick(sourceLabel: String) {
        val web = webInputSink
        if (web != null) {
            web.onMouseButton(0, true)
            web.onMouseButton(0, false)
            recordTelemetry(sourceLabel, "LMB", "TAP_CLICK", "Web Touchpad Tap", BindingDomain.MOUSE)
            return
        }
        sendKeyToSink(KeyEvent.KEYCODE_BUTTON_1, KeyEvent.ACTION_DOWN, 0, BindingDomain.MOUSE)
        sendKeyToSink(KeyEvent.KEYCODE_BUTTON_1, KeyEvent.ACTION_UP, 0, BindingDomain.MOUSE)
        if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onLeftButton(true)
            pointerSink?.onLeftButton(false)
        } else if (!_isAppInForeground.value) {
            pendingPointerAction = PendingPointerAction.LeftTap
        }
        recordTelemetry(sourceLabel, "LMB", "TAP_CLICK", "Touchpad Tap", BindingDomain.MOUSE)
    }

    fun dispatchMouseRightTapClick(sourceLabel: String) {
        val web = webInputSink
        if (web != null) {
            web.onMouseButton(2, true)
            web.onMouseButton(2, false)
            recordTelemetry(sourceLabel, "RMB", "TAP_CLICK", "Web Touchpad 2-Finger Tap", BindingDomain.MOUSE)
            return
        }
        sendKeyToSink(KeyEvent.KEYCODE_BUTTON_2, KeyEvent.ACTION_DOWN, 0, BindingDomain.MOUSE)
        sendKeyToSink(KeyEvent.KEYCODE_BUTTON_2, KeyEvent.ACTION_UP, 0, BindingDomain.MOUSE)
        if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onRightButton(true)
            pointerSink?.onRightButton(false)
        } else if (!_isAppInForeground.value) {
            pendingPointerAction = PendingPointerAction.RightTap
        }
        recordTelemetry(sourceLabel, "RMB", "TAP_CLICK", "Touchpad 2-Finger Tap", BindingDomain.MOUSE)
    }

    private fun deltaXScaled(rawPx: Float, sensitivity: Float): Float =
        TouchpadSwipePlanner.scaleTouchpadDelta(rawPx, sensitivity)

    fun recordPhysicalInput(keyCode: Int, actionName: String, detail: String, domain: BindingDomain) {
        recordTelemetry("Hardware", safeKeyCodeName(keyCode), actionName, detail, domain)
    }

    fun clearTelemetry() {
        _telemetry.value = emptyList()
    }

    fun dispatchGyroAimDelta(dxPx: Float, dyPx: Float) {
        if (kotlin.math.abs(dxPx) < 0.05f && kotlin.math.abs(dyPx) < 0.05f) return
        val normX = (dxPx / 18f).coerceIn(-1f, 1f)
        val normY = (dyPx / 18f).coerceIn(-1f, 1f)
        _rightStick.value = StickState(x = normX, y = normY, active = true)

        val web = webInputSink
        if (web != null) {
            web.onMouseMove(dxPx, dyPx)
        } else if (canDispatchAccessibilityGestureNow()) {
            pointerSink?.onMouseSwipe(dxPx, dyPx)
        }
        val now = System.currentTimeMillis()
        if (now - lastGyroTelemetryMs >= 220L) {
            lastGyroTelemetryMs = now
            recordTelemetry(
                sourceLabel = "Gyro",
                codeLabel = "GYRO_AIM",
                actionName = "TILT_LOOK",
                detail = "dx=%.1f  dy=%.1f".format(dxPx, dyPx),
                domain = BindingDomain.MOUSE
            )
        }
    }

    fun resetGyroAim() {
        if (_rightStick.value.active) {
            _rightStick.value = StickState()
        }
    }

    fun releaseAll() {
        stopKeyboardAnalogModulator()
        activeReleaseFireJobs.values.forEach { it.cancel() }
        activeReleaseFireJobs.clear()
        activeAimHolds.clear()
        cancelledAimHoldIds.clear()
        _isAimHoldActive.value = false
        _isHoveringCancelZone.value = false
        pendingPointerAction = null
        activeOverlayTouchCount.set(0)
        activeAdsControlIds.clear()
        _isAdsActive.value = false
        webInputSink?.onResetAll()
        if (!_isAppInForeground.value) {
            pointerSink?.onMouseSwipeEnd()
            pointerSink?.onLeftButton(false)
            pointerSink?.onRightButton(false)
        }
        val heldKeys = activeDownTimes.keys.toList()
        val nonModifierKeys = heldKeys.filter { modifierBitsForKeyCode(it) == 0 }
        val modifierKeys = (heldKeys.filter { modifierBitsForKeyCode(it) != 0 } + activeModifiers.keys).distinct()
        nonModifierKeys.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_UP, 0, effectiveDomainForKey(code, BindingDomain.KEYBOARD))
        }
        modifierKeys.forEach { code ->
            sendKeyToSink(code, KeyEvent.ACTION_UP, 0, effectiveDomainForKey(code, BindingDomain.KEYBOARD))
        }
        activeModifiers.clear()
        activeDownTimes.clear()
        _pressedControlIds.value = emptySet()
        _toggledControlIds.value = emptySet()
        activeToggleEntries.clear()
        _activeClusterDirections.value = emptyMap()
        _leftStick.value = StickState()
        _rightStick.value = StickState()
    }

    fun dispatchRawKey(keyCode: Int, action: Int, metaState: Int = 0) {
        sendKeyToSink(keyCode, action, metaState, BindingDomain.KEYBOARD)
    }

    private fun dispatchBindingAction(
        sourceLabel: String,
        binding: InputBinding,
        isDown: Boolean,
        actionOverride: String? = null
    ) {
        if (binding.domain == BindingDomain.MOUSE) {
            dispatchMouseBinding(sourceLabel, binding, isDown, actionOverride)
            return
        }

        val action = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        if (binding.secondaryKeyCode != KeyEvent.KEYCODE_UNKNOWN) {
            val secDomain = effectiveDomainForKey(binding.secondaryKeyCode, binding.domain)
            val priDomain = effectiveDomainForKey(binding.primaryKeyCode, binding.domain)
            if (isDown) {
                sendKeyToSink(binding.secondaryKeyCode, KeyEvent.ACTION_DOWN, binding.modifierMetaState, secDomain)
                sendKeyToSink(binding.primaryKeyCode, KeyEvent.ACTION_DOWN, binding.modifierMetaState, priDomain)
            } else {
                sendKeyToSink(binding.primaryKeyCode, KeyEvent.ACTION_UP, 0, priDomain)
                sendKeyToSink(binding.secondaryKeyCode, KeyEvent.ACTION_UP, 0, secDomain)
            }
        } else if (binding.primaryKeyCode != KeyEvent.KEYCODE_UNKNOWN) {
            val extraMeta = if (isDown) binding.modifierMetaState else 0
            sendKeyToSink(binding.primaryKeyCode, action, extraMeta, effectiveDomainForKey(binding.primaryKeyCode, binding.domain))
        }

        val keyDesc = if (binding.secondaryKeyCode != KeyEvent.KEYCODE_UNKNOWN) {
            "${safeKeyCodeName(binding.secondaryKeyCode)}+${safeKeyCodeName(binding.primaryKeyCode)}"
        } else {
            "${safeKeyCodeName(binding.primaryKeyCode)} (scan=${resolveLinuxScanCode(binding.primaryKeyCode, binding.domain)})"
        }

        recordTelemetry(
            sourceLabel = sourceLabel,
            codeLabel = binding.codeLabel,
            actionName = actionOverride ?: if (isDown) "KEY_DOWN" else "KEY_UP",
            detail = keyDesc,
            domain = binding.domain
        )
    }

    private fun dispatchMouseBinding(
        sourceLabel: String,
        binding: InputBinding,
        isDown: Boolean,
        actionOverride: String?
    ) {
        val web = webInputSink
        if (web != null) {
            val webDetail = when (binding.id) {
                "mouse_left", "mouse_m1" -> {
                    web.onMouseButton(0, isDown)
                    "LMB • Web Direct"
                }
                "mouse_right", "mouse_m2" -> {
                    web.onMouseButton(2, isDown)
                    "RMB • Web Direct"
                }
                "mouse_middle", "mouse_m3" -> {
                    web.onMouseButton(1, isDown)
                    "MMB • Web Direct"
                }
                "mouse_scroll_up", "mouse_m5" -> {
                    if (isDown) web.onMouseScroll(scrollUp = true)
                    "Scroll Up • Web Direct"
                }
                "mouse_scroll_down", "mouse_m4" -> {
                    if (isDown) web.onMouseScroll(scrollUp = false)
                    "Scroll Down • Web Direct"
                }
                else -> {
                    web.onMouseButton(0, isDown)
                    "LMB • Web Direct"
                }
            }
            val actionName = actionOverride ?: when (binding.id) {
                "mouse_scroll_up", "mouse_scroll_down", "mouse_m4", "mouse_m5" ->
                    if (isDown) "SCROLL" else "SCROLL_END"
                else -> if (isDown) "MOUSE_DOWN" else "MOUSE_UP"
            }
            recordTelemetry(sourceLabel, binding.codeLabel, actionName, webDetail, BindingDomain.MOUSE)
            return
        }

        // Never dispatch Accessibility touch gestures while NexusPad is foreground OR while any physical overlay finger is down,
        // otherwise InputDispatcher cancels the held physical touch on the overlay button!
        val canInjectNow = canDispatchAccessibilityGestureNow()
        val sink = if (canInjectNow) pointerSink else null
        val shouldQueueTap = !_isAppInForeground.value && pointerSink != null && !canInjectNow
        val keyAction = if (isDown) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP
        val modeTag = _targetMode.value.shortLabel

        val detail = when (binding.id) {
            "mouse_left", "mouse_m1" -> {
                sendKeyToSink(KeyEvent.KEYCODE_BUTTON_1, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null) {
                    sink.onLeftButton(isDown)
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.LeftTap
                }
                if (sink != null || shouldQueueTap) "LMB • $modeTag (scan=272 + Touch)" else "LMB • $modeTag (scan=272)"
            }
            "mouse_right", "mouse_m2" -> {
                sendKeyToSink(KeyEvent.KEYCODE_BUTTON_2, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null) {
                    sink.onRightButton(isDown)
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.RightTap
                }
                if (sink != null || shouldQueueTap) "RMB • $modeTag (scan=273 + Touch)" else "RMB • $modeTag (scan=273)"
            }
            "mouse_middle", "mouse_m3" -> {
                sendKeyToSink(KeyEvent.KEYCODE_BUTTON_3, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null && isDown) {
                    sink.onMiddleClick()
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.MiddleTap
                }
                if (sink != null || shouldQueueTap) "MMB • $modeTag (scan=274 + Touch)" else "MMB • $modeTag (scan=274)"
            }
            "mouse_scroll_up", "mouse_m5" -> {
                sendKeyToSink(KeyEvent.KEYCODE_PAGE_UP, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null && isDown) {
                    sink.onScroll(scrollUp = true)
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.Scroll(scrollUp = true)
                }
                if (sink != null || shouldQueueTap) "Scroll Up ($modeTag)" else "Scroll Up KeyEvent"
            }
            "mouse_scroll_down", "mouse_m4" -> {
                sendKeyToSink(KeyEvent.KEYCODE_PAGE_DOWN, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null && isDown) {
                    sink.onScroll(scrollUp = false)
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.Scroll(scrollUp = false)
                }
                if (sink != null || shouldQueueTap) "Scroll Down ($modeTag)" else "Scroll Down KeyEvent"
            }
            else -> {
                sendKeyToSink(KeyEvent.KEYCODE_BUTTON_1, keyAction, 0, BindingDomain.MOUSE)
                if (sink != null) {
                    sink.onLeftButton(isDown)
                } else if (shouldQueueTap && !isDown) {
                    pendingPointerAction = PendingPointerAction.LeftTap
                }
                if (sink != null || shouldQueueTap) "LMB • $modeTag (scan=272 + Touch)" else "LMB • $modeTag (scan=272)"
            }
        }

        val actionName = actionOverride ?: when (binding.id) {
            "mouse_scroll_up", "mouse_scroll_down", "mouse_m4", "mouse_m5" ->
                if (isDown) "SCROLL" else "SCROLL_END"
            else -> if (isDown) "MOUSE_DOWN" else "MOUSE_UP"
        }

        recordTelemetry(
            sourceLabel = sourceLabel,
            codeLabel = binding.codeLabel,
            actionName = actionName,
            detail = detail,
            domain = BindingDomain.MOUSE
        )
    }

    private fun modifierBitsForKeyCode(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_SHIFT_LEFT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_RIGHT_ON
        KeyEvent.KEYCODE_CTRL_LEFT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_RIGHT_ON
        KeyEvent.KEYCODE_ALT_LEFT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.META_ALT_ON or KeyEvent.META_ALT_RIGHT_ON
        else -> 0
    }

    private fun currentModifierMetaState(): Int =
        activeModifiers.values.fold(0) { acc, mask -> acc or mask }

    fun currentEffectiveMetaState(extraMeta: Int = 0): Int =
        currentModifierMetaState() or extraMeta

    private fun effectiveDomainForKey(keyCode: Int, fallback: BindingDomain): BindingDomain = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_1,
        KeyEvent.KEYCODE_BUTTON_2,
        KeyEvent.KEYCODE_BUTTON_3,
        KeyEvent.KEYCODE_BUTTON_4,
        KeyEvent.KEYCODE_BUTTON_5 -> BindingDomain.MOUSE
        KeyEvent.KEYCODE_BUTTON_A,
        KeyEvent.KEYCODE_BUTTON_B,
        KeyEvent.KEYCODE_BUTTON_C,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_Y,
        KeyEvent.KEYCODE_BUTTON_Z,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_BUTTON_R2,
        KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_MODE,
        KeyEvent.KEYCODE_BUTTON_THUMBL,
        KeyEvent.KEYCODE_BUTTON_THUMBR -> BindingDomain.CONTROLLER
        else -> if (fallback == BindingDomain.COMBO) BindingDomain.KEYBOARD else fallback
    }

    private fun safeKeyCodeName(keyCode: Int): String =
        runCatching { KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_") }
            .getOrElse {
                when (keyCode) {
                    KeyEvent.KEYCODE_W -> "W"
                    KeyEvent.KEYCODE_A -> "A"
                    KeyEvent.KEYCODE_S -> "S"
                    KeyEvent.KEYCODE_D -> "D"
                    KeyEvent.KEYCODE_Q -> "Q"
                    KeyEvent.KEYCODE_E -> "E"
                    KeyEvent.KEYCODE_I -> "I"
                    KeyEvent.KEYCODE_J -> "J"
                    KeyEvent.KEYCODE_K -> "K"
                    KeyEvent.KEYCODE_L -> "L"
                    KeyEvent.KEYCODE_DPAD_UP -> "DPAD_UP"
                    KeyEvent.KEYCODE_DPAD_DOWN -> "DPAD_DOWN"
                    KeyEvent.KEYCODE_DPAD_LEFT -> "DPAD_LEFT"
                    KeyEvent.KEYCODE_DPAD_RIGHT -> "DPAD_RIGHT"
                    KeyEvent.KEYCODE_BUTTON_1 -> "LMB"
                    KeyEvent.KEYCODE_BUTTON_2 -> "RMB"
                    KeyEvent.KEYCODE_BUTTON_3 -> "MMB"
                    KeyEvent.KEYCODE_PAGE_UP -> "SCR_UP"
                    KeyEvent.KEYCODE_PAGE_DOWN -> "SCR_DN"
                    KeyEvent.KEYCODE_BUTTON_L2 -> "BUTTON_L2"
                    KeyEvent.KEYCODE_BUTTON_R2 -> "BUTTON_R2"
                    else -> "KEY_$keyCode"
                }
            }

    private fun safeUptimeMillis(): Long =
        runCatching { SystemClock.uptimeMillis() }.getOrElse { System.currentTimeMillis() }

    private fun sendKeyToSink(
        keyCode: Int,
        action: Int,
        metaState: Int,
        domain: BindingDomain
    ) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return
        val modBits = modifierBitsForKeyCode(keyCode)
        if (modBits != 0) {
            if (action == KeyEvent.ACTION_DOWN) {
                activeModifiers[keyCode] = modBits
            } else {
                activeModifiers.remove(keyCode)
            }
        }
        val combinedMetaState = currentEffectiveMetaState(metaState)

        val web = webInputSink
        if (web != null) {
            val isDown = action == KeyEvent.ACTION_DOWN
            if (domain == BindingDomain.CONTROLLER) {
                web.onGamepadButton(keyCode, isDown)
            } else {
                web.onKeyboardKey(keyCode, combinedMetaState, isDown)
            }
            return
        }

        val sink = activeSink ?: return
        val now = safeUptimeMillis()
        val downTime = if (action == KeyEvent.ACTION_DOWN) {
            activeDownTimes[keyCode] = now
            now
        } else {
            activeDownTimes.remove(keyCode) ?: now
        }
        val scanCode = resolveLinuxScanCode(keyCode, domain)
        val source = when (domain) {
            BindingDomain.CONTROLLER -> when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER -> InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_DPAD
                else -> InputDevice.SOURCE_GAMEPAD
            }
            BindingDomain.MOUSE -> InputDevice.SOURCE_MOUSE or InputDevice.SOURCE_KEYBOARD
            else -> InputDevice.SOURCE_KEYBOARD
        }
        // Keep touch mode intact without setting FLAG_SOFT_KEYBOARD, which causes cloud streaming
        // clients (like GeForce NOW) to ignore hardware scanCode and treat KEYCODE_A(29) as CTRL(29).
        val flags = effectiveDispatchFlags()
        val event = KeyEvent(
            downTime,
            now,
            action,
            keyCode,
            0,
            combinedMetaState,
            -1,
            scanCode,
            flags,
            source
        )
        sink.onDispatchKeyEvent(event)
    }

    fun effectiveDispatchFlags(): Int = KeyEvent.FLAG_KEEP_TOUCH_MODE

    /**
     * Maps Android KeyEvent keycodes to exact Linux evdev scan codes (uapi/linux/input-event-codes.h)
     * so cloud streaming clients like GeForce NOW do not fall back to interpreting Android keyCode
     * integers as raw Linux scan codes (e.g. Android KEYCODE_A=29 vs Linux KEY_LEFTCTRL=29).
     */
    fun resolveLinuxScanCode(keyCode: Int, domain: BindingDomain): Int = when (keyCode) {
        KeyEvent.KEYCODE_ESCAPE -> 1
        KeyEvent.KEYCODE_1 -> 2
        KeyEvent.KEYCODE_2 -> 3
        KeyEvent.KEYCODE_3 -> 4
        KeyEvent.KEYCODE_4 -> 5
        KeyEvent.KEYCODE_5 -> 6
        KeyEvent.KEYCODE_6 -> 7
        KeyEvent.KEYCODE_7 -> 8
        KeyEvent.KEYCODE_8 -> 9
        KeyEvent.KEYCODE_9 -> 10
        KeyEvent.KEYCODE_0 -> 11
        KeyEvent.KEYCODE_MINUS -> 12
        KeyEvent.KEYCODE_EQUALS -> 13
        KeyEvent.KEYCODE_DEL -> 14
        KeyEvent.KEYCODE_TAB -> 15
        KeyEvent.KEYCODE_Q -> 16
        KeyEvent.KEYCODE_W -> 17
        KeyEvent.KEYCODE_E -> 18
        KeyEvent.KEYCODE_R -> 19
        KeyEvent.KEYCODE_T -> 20
        KeyEvent.KEYCODE_Y -> 21
        KeyEvent.KEYCODE_U -> 22
        KeyEvent.KEYCODE_I -> 23
        KeyEvent.KEYCODE_O -> 24
        KeyEvent.KEYCODE_P -> 25
        KeyEvent.KEYCODE_LEFT_BRACKET -> 26
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 27
        KeyEvent.KEYCODE_ENTER -> 28
        KeyEvent.KEYCODE_CTRL_LEFT -> 29
        KeyEvent.KEYCODE_A -> 30
        KeyEvent.KEYCODE_S -> 31
        KeyEvent.KEYCODE_D -> 32
        KeyEvent.KEYCODE_F -> 33
        KeyEvent.KEYCODE_G -> 34
        KeyEvent.KEYCODE_H -> 35
        KeyEvent.KEYCODE_J -> 36
        KeyEvent.KEYCODE_K -> 37
        KeyEvent.KEYCODE_L -> 38
        KeyEvent.KEYCODE_SEMICOLON -> 39
        KeyEvent.KEYCODE_APOSTROPHE -> 40
        KeyEvent.KEYCODE_GRAVE -> 41
        KeyEvent.KEYCODE_SHIFT_LEFT -> 42
        KeyEvent.KEYCODE_BACKSLASH -> 43
        KeyEvent.KEYCODE_Z -> 44
        KeyEvent.KEYCODE_X -> 45
        KeyEvent.KEYCODE_C -> 46
        KeyEvent.KEYCODE_V -> 47
        KeyEvent.KEYCODE_B -> 48
        KeyEvent.KEYCODE_N -> 49
        KeyEvent.KEYCODE_M -> 50
        KeyEvent.KEYCODE_COMMA -> 51
        KeyEvent.KEYCODE_PERIOD -> 52
        KeyEvent.KEYCODE_SLASH -> 53
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 54
        KeyEvent.KEYCODE_ALT_LEFT -> 56
        KeyEvent.KEYCODE_SPACE -> 57
        KeyEvent.KEYCODE_CAPS_LOCK -> 58
        KeyEvent.KEYCODE_F1 -> 59
        KeyEvent.KEYCODE_F2 -> 60
        KeyEvent.KEYCODE_F3 -> 61
        KeyEvent.KEYCODE_F4 -> 62
        KeyEvent.KEYCODE_F5 -> 63
        KeyEvent.KEYCODE_F6 -> 64
        KeyEvent.KEYCODE_F7 -> 65
        KeyEvent.KEYCODE_F8 -> 66
        KeyEvent.KEYCODE_F9 -> 67
        KeyEvent.KEYCODE_F10 -> 68
        KeyEvent.KEYCODE_F11 -> 87
        KeyEvent.KEYCODE_F12 -> 88
        KeyEvent.KEYCODE_CTRL_RIGHT -> 97
        KeyEvent.KEYCODE_ALT_RIGHT -> 100
        KeyEvent.KEYCODE_DPAD_UP -> if (domain == BindingDomain.CONTROLLER) 544 else 103
        KeyEvent.KEYCODE_DPAD_LEFT -> if (domain == BindingDomain.CONTROLLER) 546 else 105
        KeyEvent.KEYCODE_DPAD_RIGHT -> if (domain == BindingDomain.CONTROLLER) 547 else 106
        KeyEvent.KEYCODE_DPAD_DOWN -> if (domain == BindingDomain.CONTROLLER) 545 else 108
        KeyEvent.KEYCODE_BUTTON_A -> 304
        KeyEvent.KEYCODE_BUTTON_B -> 305
        KeyEvent.KEYCODE_BUTTON_C -> 306
        KeyEvent.KEYCODE_BUTTON_X -> 307
        KeyEvent.KEYCODE_BUTTON_Y -> 308
        KeyEvent.KEYCODE_BUTTON_Z -> 309
        KeyEvent.KEYCODE_BUTTON_L1 -> 310
        KeyEvent.KEYCODE_BUTTON_R1 -> 311
        KeyEvent.KEYCODE_BUTTON_L2 -> 312
        KeyEvent.KEYCODE_BUTTON_R2 -> 313
        KeyEvent.KEYCODE_BUTTON_SELECT -> 314
        KeyEvent.KEYCODE_BUTTON_START -> 315
        KeyEvent.KEYCODE_BUTTON_MODE -> 316
        KeyEvent.KEYCODE_BUTTON_THUMBL -> 317
        KeyEvent.KEYCODE_BUTTON_THUMBR -> 318
        KeyEvent.KEYCODE_PAGE_UP -> 104
        KeyEvent.KEYCODE_PAGE_DOWN -> 109
        KeyEvent.KEYCODE_BUTTON_1 -> 272 // BTN_LEFT
        KeyEvent.KEYCODE_BUTTON_2 -> 273 // BTN_RIGHT
        KeyEvent.KEYCODE_BUTTON_3 -> 274 // BTN_MIDDLE
        else -> 0
    }

    private fun recordTelemetry(
        sourceLabel: String,
        codeLabel: String,
        actionName: String,
        detail: String,
        domain: BindingDomain
    ) {
        val entry = TelemetryEvent(
            id = eventIdGen.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            sourceLabel = sourceLabel,
            codeLabel = codeLabel,
            actionName = actionName,
            detail = detail,
            domain = domain
        )
        _telemetry.update { list -> (listOf(entry) + list).take(40) }
    }

    private fun applyDeadzoneAndCurve(value: Float, deadzone: Float, sensitivity: Float): Float {
        val abs = kotlin.math.abs(value)
        if (abs <= deadzone) return 0f
        val normalized = ((abs - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
        val curved = (normalized * sensitivity).coerceIn(0f, 1f)
        return if (value < 0f) -curved else curved
    }
}
