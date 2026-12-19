package com.example.webplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Message
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.capture.CaptureBridge
import com.example.capture.ScreenMirrorBridge
import com.example.data.ButtonThemeLocalStore
import com.example.data.NexusDatabase
import com.example.data.OverlaySettings
import com.example.data.PreferencesRepository
import com.example.data.ProfileRepository
import com.example.filter.GameFilterBridge
import com.example.filter.GpuPerfStats
import com.example.input.GyroAimEngine
import com.example.input.InputBridge
import com.example.input.PhysicalControllerInfo
import com.example.input.PhysicalControllerMonitor
import com.example.model.AppLocalization
import com.example.model.AxisPair
import com.example.model.ButtonMirrorConfig
import com.example.model.ControlType
import com.example.model.ControllerProfile
import com.example.model.FilterEngineMode
import com.example.model.GameFilterState
import com.example.model.GameFilterStyle
import com.example.model.GfnRegionPreset
import com.example.model.LAYER_ID_BG_TOUCHPAD
import com.example.model.LAYER_ID_MAIN
import com.example.model.LayoutLayer
import com.example.model.LocalNexusStrings
import com.example.model.PhysicalControllerConfig
import com.example.model.ReshadeState
import com.example.model.StickerPreset
import com.example.model.VirtualControl
import com.example.model.WebRtcStreamStats
import com.example.model.WebStreamQualityConfig
import com.example.service.GfnQueueKeeperService
import com.example.service.PerformanceMonitor
import com.example.service.ScreenCaptureService
import com.example.ui.components.CommandPickerSheetContent
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ControlInspectorSheetContent
import com.example.ui.components.CrosshairOverlayCanvas
import com.example.ui.components.EditProfileMetaDialog
import com.example.ui.components.GeForceFilterPanelContent
import com.example.ui.components.GridSettingsContent
import com.example.ui.components.LayoutLayersSheetContent
import com.example.ui.components.LayoutStudioHelper
import com.example.ui.components.MirrorRegionEditorOverlay
import com.example.ui.components.PositionedVirtualControl
import com.example.ui.components.ReshadeLiveFpsHud
import com.example.ui.components.ReshadeOverlayPanel
import com.example.ui.components.toBoxAlignment
import com.example.ui.components.StickerOverlayCanvas
import com.example.ui.screens.ShaderEngineModeSelector
import com.example.ui.theme.NexusPadTheme
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import com.example.util.ButtonImageCodec
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class VirtualMouseCursorState(
    val xPx: Float = 0f,
    val yPx: Float = 0f,
    val visible: Boolean = false,
    val leftPressed: Boolean = false,
    val rightPressed: Boolean = false,
    val initialized: Boolean = false,
    val lastActivityMs: Long = 0L
)

/**
 * Dedicated Better xCloud-style GeForce NOW Web Player Activity.
 *
 * Hosts https://play.geforcenow.com in a hardware-accelerated landscape WebView with:
 * - Direct JavaScript Virtual Xbox 360 Gamepad + KB/Mouse/Wheel injection via InputBridge.WebInputSink
 *   (zero IME, Accessibility, or Draw-Over-Other-Apps permissions required)
 * - Built-in Better xCloud-style Region Bypass (X-Forwarded-For + Accept-Language + optional Intl timezone/locale)
 * - Zero-permission GPU CSS Freestyle filters & Stretch-to-Fill video mode
 * - Real RTCPeerConnection.getStats() telemetry pill + device battery/temperature
 * - Full XenosPad virtual control overlay, Crosshair HUD, Gyroscope Aiming, and Live On-Game Layout Edit
 * - In-app OAuth popup window support for NVIDIA / Steam / Epic / Microsoft sign-in
 */
class XenosWebPlayerActivity : ComponentActivity() {

    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var gyroAimEngine: GyroAimEngine
    private lateinit var performanceMonitor: PerformanceMonitor

    private var mainWebView: WebView? = null
    private var initialLaunchUrl: String? = null
    private val _activeServiceUrl = MutableStateFlow(BetterGfnScriptEngine.GFN_WEB_URL)
    private val activeServiceUrl = _activeServiceUrl.asStateFlow()
    private var latestWebConfig: WebStreamQualityConfig = WebStreamQualityConfig()
    private var latestSettings: OverlaySettings = OverlaySettings()

    private val _streamStats = MutableStateFlow(WebRtcStreamStats())
    private val streamStats = _streamStats.asStateFlow()

    private val _pageProgress = MutableStateFlow(0)
    private val pageProgress = _pageProgress.asStateFlow()

    private val _mouseCursorState = MutableStateFlow(VirtualMouseCursorState())
    private val mouseCursorState = _mouseCursorState.asStateFlow()

    private val _inGameStream = MutableStateFlow(false)
    private val inGameStream = _inGameStream.asStateFlow()

    private val _isInGfnQueue = MutableStateFlow(false)
    private val isInGfnQueue = _isInGfnQueue.asStateFlow()

    private val _queueGamersAhead = MutableStateFlow(-1)
    private val queueGamersAhead = _queueGamersAhead.asStateFlow()

    private val _queueStatusText = MutableStateFlow("")
    private val queueStatusText = _queueStatusText.asStateFlow()

    private val _showAutoWaitQueuePrompt = MutableStateFlow(false)
    private val showAutoWaitQueuePrompt = _showAutoWaitQueuePrompt.asStateFlow()

    private val _backgroundQueueKeeperEnabled = MutableStateFlow(false)
    private val backgroundQueueKeeperEnabled = _backgroundQueueKeeperEnabled.asStateFlow()

    private var queuePromptAnsweredForSession = false

    private var mouseButtonMask: Int = 0
    private var mouseDownTimeMs: Long = 0L
    private var mouseHoverEntered: Boolean = false
    private val buttonDownUptimeMs = LongArray(3)
    private val pendingButtonRelease = arrayOfNulls<Runnable>(3)
    private val setActionButtonMethod by lazy {
        runCatching {
            MotionEvent::class.java.getMethod("setActionButton", Int::class.javaPrimitiveType)
        }.getOrNull()
    }

    private var popupWebViewState by mutableStateOf<WebView?>(null)

    private val webInputSink = object : InputBridge.WebInputSink {
        override fun onGamepadButton(androidKeyCode: Int, isDown: Boolean) {
            val idx = BetterGfnScriptEngine.mapKeyCodeToGamepadButtonIndex(androidKeyCode)
            if (idx != null) {
                evalJs(BetterGfnScriptEngine.buildGamepadButtonJs(idx, isDown))
            } else {
                evalJs(BetterGfnScriptEngine.buildKeyboardJs(androidKeyCode, 0, isDown))
            }
        }

        override fun onKeyboardKey(androidKeyCode: Int, metaState: Int, isDown: Boolean) {
            evalJs(BetterGfnScriptEngine.buildKeyboardJs(androidKeyCode, metaState, isDown))
        }

        override fun onMouseButton(button: Int, isDown: Boolean) {
            dispatchNativeMouseButton(button, isDown)
        }

        override fun onMouseScroll(scrollUp: Boolean) {
            dispatchNativeMouseScroll(scrollUp)
        }

        override fun onMouseMove(dxPx: Float, dyPx: Float) {
            dispatchNativeMouseMove(dxPx, dyPx)
        }

        override fun onAnalogStick(isLeft: Boolean, x: Float, y: Float) {
            evalJs(BetterGfnScriptEngine.buildAnalogStickJs(isLeft, x, y))
        }

        override fun onResetAll() {
            resetNativeMouseState()
            evalJs(BetterGfnScriptEngine.buildResetAllInputsJs())
        }
    }

    private inner class XenosWebJsBridge {
        @JavascriptInterface
        fun onWebRtcStats(rawJson: String) {
            val parsed = BetterGfnScriptEngine.parseWebRtcStatsJson(rawJson)
            _streamStats.value = parsed
            if (parsed.connected && (parsed.fps > 0 || parsed.resolution.isNotBlank())) {
                if (!_inGameStream.value) {
                    _inGameStream.value = true
                    _mouseCursorState.value = _mouseCursorState.value.copy(visible = false)
                    handleQueueCompletedIfNeeded()
                }
            }
        }

        @JavascriptInterface
        fun onStreamStateChanged(active: Boolean) {
            _inGameStream.value = active
            if (active) {
                mouseHoverEntered = false
                _mouseCursorState.value = _mouseCursorState.value.copy(visible = false)
                handleQueueCompletedIfNeeded()
            }
        }

        @JavascriptInterface
        fun reportReshadePerf(fps: Float, frameMs: Float, compileMs: Float, renderer: String, width: Int, height: Int) {
            val reshade = GameFilterBridge.liveFilterState.value.reshade
            val activeSpecs = reshade.activePreset.activeOrderedSpecs()
            GameFilterBridge.publishGpuPerfStats(
                GpuPerfStats(
                    fps = fps.coerceIn(1f, 240f),
                    frameTimeMs = frameMs.coerceIn(0.1f, 250f),
                    compileTimeMs = compileMs.coerceAtLeast(0f),
                    activePassCount = activeSpecs.size,
                    estimatedTaps = 1 + activeSpecs.sumOf { it.cost.estimatedTaps },
                    performanceMode = reshade.performanceMode,
                    engineMode = FilterEngineMode.RESHADE,
                    glRenderer = renderer.ifBlank { "WebGL 1.0" },
                    resolutionLabel = "${width}x${height}",
                    activeTechniques = activeSpecs.map { it.displayTitle }
                )
            )
        }

        @JavascriptInterface
        fun onQueueStateChanged(inQueue: Boolean, gamersAhead: Int, statusText: String) {
            runOnUiThread {
                val prevInQueue = _isInGfnQueue.value
                _isInGfnQueue.value = inQueue
                _queueGamersAhead.value = gamersAhead
                _queueStatusText.value = statusText

                if (inQueue && !BetterGfnScriptEngine.isXboxCloudUrl(_activeServiceUrl.value)) {
                    if (_backgroundQueueKeeperEnabled.value) {
                        GfnQueueKeeperService.startOrUpdate(applicationContext, gamersAhead, statusText)
                    } else if (!queuePromptAnsweredForSession) {
                        if (latestWebConfig.autoWaitInGfnQueue) {
                            queuePromptAnsweredForSession = true
                            activateBackgroundQueueKeeper(gamersAhead, statusText, moveToBackground = false)
                        } else {
                            _showAutoWaitQueuePrompt.value = true
                        }
                    }
                } else if (!inQueue && prevInQueue) {
                    queuePromptAnsweredForSession = false
                    _showAutoWaitQueuePrompt.value = false
                    if (_backgroundQueueKeeperEnabled.value) {
                        if (_inGameStream.value) {
                            handleQueueCompletedIfNeeded()
                        } else {
                            deactivateBackgroundQueueKeeper()
                        }
                    }
                }
            }
        }
    }

    private fun activateBackgroundQueueKeeper(
        gamersAhead: Int,
        statusText: String,
        moveToBackground: Boolean
    ) {
        _backgroundQueueKeeperEnabled.value = true
        _showAutoWaitQueuePrompt.value = false
        evalJs("window.__xenosQueueKeeperActive = true;")
        GfnQueueKeeperService.startOrUpdate(applicationContext, gamersAhead, statusText)
        Toast.makeText(
            this,
            "Auto-Wait ON • Queue count is live in your notification bar",
            Toast.LENGTH_SHORT
        ).show()
        if (moveToBackground) {
            moveTaskToBack(true)
        }
    }

    private fun deactivateBackgroundQueueKeeper() {
        _backgroundQueueKeeperEnabled.value = false
        evalJs("window.__xenosQueueKeeperActive = false;")
        GfnQueueKeeperService.stop(applicationContext)
    }

    private fun handleQueueCompletedIfNeeded() {
        runOnUiThread {
            _isInGfnQueue.value = false
            _showAutoWaitQueuePrompt.value = false
            queuePromptAnsweredForSession = false
            if (_backgroundQueueKeeperEnabled.value) {
                _backgroundQueueKeeperEnabled.value = false
                evalJs("window.__xenosQueueKeeperActive = false;")
                GfnQueueKeeperService.notifyRigReadyAndStop(applicationContext)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()

        initialLaunchUrl = intent?.getStringExtra(EXTRA_INITIAL_URL)?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }
        _activeServiceUrl.value = initialLaunchUrl ?: BetterGfnScriptEngine.GFN_WEB_URL

        prefsRepo = PreferencesRepository(applicationContext)
        profileRepo = ProfileRepository(NexusDatabase.getInstance(applicationContext).profileDao())
        gyroAimEngine = GyroAimEngine(applicationContext)
        performanceMonitor = PerformanceMonitor(applicationContext)
        PhysicalControllerMonitor.ensureStarted(applicationContext)

        lifecycleScope.launch {
            profileRepo.ensureSeeded()
        }

        InputBridge.attachWebInputSink(webInputSink)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val popup = popupWebViewState
                    if (popup != null) {
                        closePopupWebView()
                        return
                    }
                    val web = mainWebView
                    if (web != null && web.canGoBack()) {
                        web.goBack()
                    } else {
                        finish()
                    }
                }
            }
        )

        setContent {
            val settings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = OverlaySettings())
            val liveFilterState by GameFilterBridge.liveFilterState.collectAsStateWithLifecycle()
            val activeProfile by profileRepo.activeProfile.collectAsStateWithLifecycle(initialValue = null)
            val allProfiles by profileRepo.profiles.collectAsStateWithLifecycle(initialValue = emptyList())
            val liveStreamStats by streamStats.collectAsStateWithLifecycle()
            val perfStats by performanceMonitor.stats.collectAsStateWithLifecycle()
            val progress by pageProgress.collectAsStateWithLifecycle()
            val mouseCursor by mouseCursorState.collectAsStateWithLifecycle()
            val isInGameStream by inGameStream.collectAsStateWithLifecycle()
            val pressedIds by InputBridge.pressedControlIds.collectAsStateWithLifecycle()
            val toggledIds by InputBridge.toggledControlIds.collectAsStateWithLifecycle()
            val connectedControllers by PhysicalControllerMonitor.connectedControllers.collectAsStateWithLifecycle()
            val currentServiceUrl by activeServiceUrl.collectAsStateWithLifecycle()
            val isXboxCloud = remember(currentServiceUrl) { BetterGfnScriptEngine.isXboxCloudUrl(currentServiceUrl) }
            val isInstantReplayOn by CaptureBridge.isInstantReplayOn.collectAsStateWithLifecycle()
            val isRecording by CaptureBridge.isRecording.collectAsStateWithLifecycle()
            val recordingElapsedMs by CaptureBridge.recordingElapsedMs.collectAsStateWithLifecycle()
            val captureBanner by CaptureBridge.statusBanner.collectAsStateWithLifecycle()

            LaunchedEffect(captureBanner) {
                val msg = captureBanner
                if (!msg.isNullOrBlank()) {
                    Toast.makeText(this@XenosWebPlayerActivity, msg, Toast.LENGTH_SHORT).show()
                    CaptureBridge.postBanner(null)
                }
            }

            LaunchedEffect(settings.gameFilter) {
                GameFilterBridge.syncFromPersisted(settings.gameFilter)
            }

            val effectiveSettings = remember(settings, liveFilterState) {
                settings.copy(gameFilter = liveFilterState)
            }

            val localizedStrings = remember(settings.appLanguage) {
                AppLocalization.stringsFor(settings.appLanguage)
            }

            LaunchedEffect(effectiveSettings) {
                latestSettings = effectiveSettings
                latestWebConfig = effectiveSettings.webPlayerConfig
                gyroAimEngine.updateConfig(effectiveSettings.gyroAim)
                if (effectiveSettings.webPlayerConfig.showWebRtcStatsHud) {
                    performanceMonitor.start()
                } else {
                    performanceMonitor.stop()
                }
                applyLiveStyleAndBootstrap(effectiveSettings)
            }

            val isInQueue by isInGfnQueue.collectAsStateWithLifecycle()
            val gamersAhead by queueGamersAhead.collectAsStateWithLifecycle()
            val queueStatus by queueStatusText.collectAsStateWithLifecycle()
            val showQueuePrompt by showAutoWaitQueuePrompt.collectAsStateWithLifecycle()
            val isQueueKeeperActive by backgroundQueueKeeperEnabled.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalNexusStrings provides localizedStrings) {
                NexusPadTheme(
                    darkTheme = effectiveSettings.darkTheme,
                    colorSchemeConfig = effectiveSettings.colorScheme,
                    fontConfig = effectiveSettings.fontConfig
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                    WebPlayerScreenContent(
                        settings = effectiveSettings,
                        activeProfile = activeProfile,
                        allProfiles = allProfiles,
                        connectedControllers = connectedControllers,
                        streamStats = liveStreamStats,
                        perfStats = perfStats,
                        loadProgress = progress,
                        mouseCursor = mouseCursor,
                        inGameStream = isInGameStream,
                        onHideMouseCursor = {
                            _mouseCursorState.value = _mouseCursorState.value.copy(visible = false)
                        },
                        pressedIds = pressedIds,
                        toggledIds = toggledIds,
                        popupWebView = popupWebViewState,
                        onClosePopup = { closePopupWebView() },
                        onBindMainWebView = { webView ->
                            mainWebView = webView
                            loadGeForceNow(webView, effectiveSettings.webPlayerConfig, _activeServiceUrl.value)
                        },
                        isXboxCloud = isXboxCloud,
                        isInstantReplayOn = isInstantReplayOn,
                        isRecording = isRecording,
                        recordingElapsedMs = recordingElapsedMs,
                        onSwitchCloudService = { toXboxCloud ->
                            val nextUrl = if (toXboxCloud) {
                                BetterGfnScriptEngine.XBOX_CLOUD_URL
                            } else {
                                BetterGfnScriptEngine.GFN_WEB_URL
                            }
                            _activeServiceUrl.value = nextUrl
                            mainWebView?.let { loadGeForceNow(it, latestWebConfig, nextUrl) }
                        },
                        onToggleInstantReplay = {
                            ScreenCaptureService.toggleInstantReplay(
                                this@XenosWebPlayerActivity,
                                effectiveSettings.instantReplayDurationSec
                            )
                        },
                        onSaveInstantReplay = {
                            ScreenCaptureService.saveInstantReplayClip(
                                this@XenosWebPlayerActivity,
                                effectiveSettings.instantReplayDurationSec
                            )
                        },
                        onReplayDurationChange = { sec ->
                            CaptureBridge.setReplayDurationSec(sec)
                            lifecycleScope.launch { prefsRepo.setInstantReplayDurationSec(sec) }
                        },
                        onToggleManualRecord = {
                            ScreenCaptureService.toggleRecording(this@XenosWebPlayerActivity)
                        },
                        onTakeScreenshot = {
                            ScreenCaptureService.requestScreenshot(this@XenosWebPlayerActivity)
                        },
                        onSelectProfile = { id ->
                            lifecycleScope.launch { profileRepo.setActiveProfile(id) }
                        },
                        onSaveEditedProfile = { updated ->
                            lifecycleScope.launch {
                                profileRepo.saveProfile(updated)
                                Toast.makeText(
                                    this@XenosWebPlayerActivity,
                                    localizedStrings.liveEditSavedToast,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onGridSnapChange = { enabled ->
                            lifecycleScope.launch { prefsRepo.setGridSnapEnabled(enabled) }
                        },
                        onGridDivisionsChange = { divisions ->
                            lifecycleScope.launch { prefsRepo.setGridDivisions(divisions) }
                        },
                        onSelectRegion = { region ->
                            val next = effectiveSettings.webPlayerConfig.copy(regionPreset = region)
                            latestWebConfig = next
                            lifecycleScope.launch { prefsRepo.updateWebPlayerConfig(next) }
                            mainWebView?.let { loadGeForceNow(it, next, _activeServiceUrl.value) }
                        },
                        onSelectFilterSlot = { slot ->
                            GameFilterBridge.selectLiveSlot(slot)
                            val updatedSettings = effectiveSettings.copy(
                                gameFilter = liveFilterState.copy(activeSlot = slot)
                            )
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                            lifecycleScope.launch { prefsRepo.setActiveFilterSlot(slot) }
                        },
                        onPreviewFilterStyle = { previewStyle ->
                            GameFilterBridge.updateLiveStyle(previewStyle)
                            val nextFilter = liveFilterState.withUpdatedStyle(previewStyle)
                                .copy(activeSlot = previewStyle.slot.coerceIn(1, 3))
                            val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                        },
                        onUpdateFilterStyle = { updatedStyle ->
                            GameFilterBridge.updateLiveStyle(updatedStyle)
                            val nextFilter = liveFilterState.withUpdatedStyle(updatedStyle)
                                .copy(activeSlot = updatedStyle.slot.coerceIn(1, 3))
                            val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                            lifecycleScope.launch { prefsRepo.updateFilterStyle(updatedStyle) }
                        },
                        onResetFilterSlot = {
                            val current = GameFilterBridge.liveFilterState.value
                            val slot = current.activeSlot
                            if (slot in 1..3) {
                                val resetState = current.withResetSlot(slot)
                                GameFilterBridge.syncFromPersisted(resetState)
                                val updatedSettings = effectiveSettings.copy(gameFilter = resetState)
                                latestSettings = updatedSettings
                                applyLiveStyleAndBootstrap(updatedSettings)
                                lifecycleScope.launch { prefsRepo.resetFilterSlot(slot) }
                            }
                        },
                        onSelectFilterEngineMode = { mode ->
                            GameFilterBridge.setEngineMode(mode)
                            val nextFilter = GameFilterBridge.liveFilterState.value.copy(engineMode = mode)
                            val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                            lifecycleScope.launch { prefsRepo.setFilterEngineMode(mode) }
                        },
                        onPreviewReshade = { reshade ->
                            GameFilterBridge.updateReshadeState(reshade)
                            val nextFilter = GameFilterBridge.liveFilterState.value.copy(
                                engineMode = FilterEngineMode.RESHADE,
                                reshade = reshade
                            )
                            val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                        },
                        onUpdateReshade = { reshade ->
                            GameFilterBridge.updateReshadeState(reshade)
                            val nextFilter = GameFilterBridge.liveFilterState.value.copy(
                                engineMode = FilterEngineMode.RESHADE,
                                reshade = reshade
                            )
                            val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                            latestSettings = updatedSettings
                            applyLiveStyleAndBootstrap(updatedSettings)
                            lifecycleScope.launch { prefsRepo.updateReshadeState(reshade) }
                        },
                        onReloadReshade = {
                            GameFilterBridge.triggerReshadeReload()
                            applyLiveStyleAndBootstrap(latestSettings, forceReloadReshade = true)
                        },
                        onPickStickerImage = { uri ->
                            lifecycleScope.launch {
                                ButtonImageCodec.encodeUriToBase64(this@XenosWebPlayerActivity, uri, cropSquare = false)
                                    .onSuccess { encoded ->
                                        val currentState = GameFilterBridge.liveFilterState.value
                                        val slot = if (currentState.activeSlot in 1..3) currentState.activeSlot else 1
                                        val updated = currentState.styleForSlot(slot).copy(
                                            stickersEnabled = true,
                                            stickerPreset = StickerPreset.CUSTOM_IMAGE,
                                            customStickerBase64 = encoded
                                        )
                                        GameFilterBridge.updateLiveStyle(updated)
                                        val nextFilter = currentState.withUpdatedStyle(updated).copy(activeSlot = slot)
                                        val updatedSettings = effectiveSettings.copy(gameFilter = nextFilter)
                                        latestSettings = updatedSettings
                                        applyLiveStyleAndBootstrap(updatedSettings)
                                        prefsRepo.updateFilterStyle(updated)
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(
                                            this@XenosWebPlayerActivity,
                                            err.localizedMessage ?: "Unable to load custom sticker",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            }
                        },
                        onToggleStretch = {
                            val next = settings.webPlayerConfig.copy(
                                stretchVideoToFill = !settings.webPlayerConfig.stretchVideoToFill
                            )
                            lifecycleScope.launch { prefsRepo.updateWebPlayerConfig(next) }
                        },
                        onToggleCrosshair = {
                            val next = settings.crosshair.copy(enabled = !settings.crosshair.enabled)
                            lifecycleScope.launch { prefsRepo.updateCrosshair(next) }
                        },
                        onToggleGyro = {
                            val next = settings.gyroAim.copy(enabled = !settings.gyroAim.enabled)
                            lifecycleScope.launch { prefsRepo.updateGyroAim(next) }
                        },
                        onToggleStatsHud = {
                            val next = settings.webPlayerConfig.copy(
                                showWebRtcStatsHud = !settings.webPlayerConfig.showWebRtcStatsHud
                            )
                            lifecycleScope.launch { prefsRepo.updateWebPlayerConfig(next) }
                        },
                        onToggleAntiAfk = {
                            val next = settings.webPlayerConfig.copy(
                                antiAfkEnabled = !settings.webPlayerConfig.antiAfkEnabled
                            )
                            lifecycleScope.launch { prefsRepo.updateWebPlayerConfig(next) }
                            Toast.makeText(
                                this@XenosWebPlayerActivity,
                                if (next.antiAfkEnabled) "Anti-AFK / Queue Keeper ON" else "Anti-AFK OFF",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onToggleAutoHideTouch = {
                            val next = settings.physicalController.copy(
                                autoHideTouchControls = !settings.physicalController.autoHideTouchControls
                            )
                            lifecycleScope.launch { prefsRepo.updatePhysicalController(next) }
                        },
                        onToggleTouchVisualizer = {
                            val next = !settings.touchVisualizerEnabled
                            InputBridge.setTouchVisualizerEnabled(next)
                            lifecycleScope.launch { prefsRepo.setTouchVisualizerEnabled(next) }
                        },
                        onToggleButtonPressHighlight = {
                            val next = !settings.buttonPressHighlightEnabled
                            InputBridge.setButtonPressHighlightEnabled(next)
                            lifecycleScope.launch { prefsRepo.setButtonPressHighlightEnabled(next) }
                            Toast.makeText(
                                this@XenosWebPlayerActivity,
                                if (next) "Button Press Tint ON" else "Button Press Tint OFF",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onBrowserBack = {
                            mainWebView?.let { if (it.canGoBack()) it.goBack() }
                        },
                        onBrowserReload = {
                            mainWebView?.let { loadGeForceNow(it, latestWebConfig, _activeServiceUrl.value) }
                        },
                        onResetInputs = {
                            InputBridge.releaseAll()
                        },
                        onExit = {
                            deactivateBackgroundQueueKeeper()
                            finish()
                        }
                    )

                    // Live floating pill when waiting in queue with Background Keeper active
                    if (isInQueue && isQueueKeeperActive) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xE6101B27),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                                .border(1.dp, Color(0xFF76B900), RoundedCornerShape(999.dp))
                                .testTag("gfn_queue_keeper_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (gamersAhead > 0) {
                                        "BG QUEUE • $gamersAhead ahead"
                                    } else {
                                        "BG QUEUE • Waiting for rig"
                                    },
                                    color = Color(0xFF9AF200),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                TextButton(
                                    onClick = { moveTaskToBack(true) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Minimize", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                TextButton(
                                    onClick = { deactivateBackgroundQueueKeeper() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Stop", color = Color(0xFFFF6B81), fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // GeForce NOW Queue Prompt: "Auto wait in queue?"
                    if (showQueuePrompt) {
                        val queueLine = when {
                            gamersAhead > 1 -> "$gamersAhead gamers ahead of you."
                            gamersAhead == 1 -> "1 gamer ahead of you."
                            queueStatus.isNotBlank() -> queueStatus
                            else -> "GeForce NOW placed you in a queue."
                        }
                        AlertDialog(
                            onDismissRequest = {
                                queuePromptAnsweredForSession = true
                                _showAutoWaitQueuePrompt.value = false
                            },
                            title = {
                                Text(
                                    text = "Auto wait in queue?",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "$queueLine Keep GeForce NOW running in the background with a live queue counter in your notification bar so it won't close while you use other apps?",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Tip: You can enable \"Auto-Wait in GeForce NOW Queue\" in Settings → System so you won't be asked every time.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        queuePromptAnsweredForSession = true
                                        activateBackgroundQueueKeeper(
                                            gamersAhead = gamersAhead,
                                            statusText = queueStatus,
                                            moveToBackground = true
                                        )
                                    },
                                    modifier = Modifier.testTag("gfn_queue_auto_wait_yes")
                                ) {
                                    Text("Yes, Wait in Background")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        queuePromptAnsweredForSession = true
                                        _showAutoWaitQueuePrompt.value = false
                                    },
                                    modifier = Modifier.testTag("gfn_queue_auto_wait_no")
                                ) {
                                    Text("No, Stay Here")
                                }
                            }
                        )
                    }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
        PhysicalControllerMonitor.scanNow()
        InputBridge.attachWebInputSink(webInputSink)
        mainWebView?.onResume()
        if (latestSettings.gyroAim.enabled) gyroAimEngine.start()
        if (latestWebConfig.showWebRtcStatsHud) performanceMonitor.start()
    }

    override fun onPause() {
        super.onPause()
        InputBridge.releaseAll()
        gyroAimEngine.stop()
        performanceMonitor.stop()
        // Keep WebView JS/WebSocket timers alive when Background Queue Keeper is active!
        if (!_backgroundQueueKeeperEnabled.value) {
            mainWebView?.onPause()
        }
        runCatching { CookieManager.getInstance().flush() }
    }

    override fun onDestroy() {
        deactivateBackgroundQueueKeeper()
        InputBridge.releaseAll()
        InputBridge.attachWebInputSink(null)
        gyroAimEngine.stop()
        performanceMonitor.stop()
        closePopupWebView()
        mainWebView?.let { web ->
            web.removeJavascriptInterface("XenosWebBridge")
            web.stopLoading()
            web.destroy()
        }
        mainWebView = null
        super.onDestroy()
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun evalJs(script: String) {
        val web = mainWebView ?: return
        runOnUiThread {
            if (mainWebView === web) {
                web.evaluateJavascript(script, null)
            }
        }
    }

    private fun obtainMouseMotionEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        xPx: Float,
        yPx: Float,
        buttonState: Int,
        actionButton: Int = 0,
        vScroll: Float = 0f
    ): MotionEvent {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_MOUSE
            }
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                x = xPx
                y = yPx
                pressure = if (buttonState != 0) 1f else 0f
                size = 1f
                if (vScroll != 0f) {
                    setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll)
                }
            }
        )
        val ev = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            1,
            props,
            coords,
            0,
            buttonState,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_MOUSE,
            0
        )
        if (actionButton != 0) {
            runCatching { setActionButtonMethod?.invoke(ev, actionButton) }
        }
        return ev
    }

    private fun ensureMouseCursorCoords(web: WebView): Pair<Float, Float> {
        val w = web.width.coerceAtLeast(1).toFloat()
        val h = web.height.coerceAtLeast(1).toFloat()
        val cur = _mouseCursorState.value
        return if (!cur.initialized) {
            (w / 2f) to (h / 2f)
        } else {
            cur.xPx.coerceIn(1f, (w - 1f).coerceAtLeast(1f)) to
                cur.yPx.coerceIn(1f, (h - 1f).coerceAtLeast(1f))
        }
    }

    private fun dispatchNativeMouseMove(dxPx: Float, dyPx: Float) {
        val web = mainWebView ?: return
        runOnUiThread {
            if (mainWebView !== web) return@runOnUiThread
            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            if (_inGameStream.value) {
                // Inside an active GeForce NOW game stream: NEVER show the app's duplicate cursor
                // and NEVER spam clamped Android hover events. Stream pure relative deltas directly
                // into GeForce NOW's locked pointer engine so both the in-game GFN cursor (menus)
                // and 360-degree 3D camera turning (gameplay) work natively.
                if (_mouseCursorState.value.visible) {
                    _mouseCursorState.value = _mouseCursorState.value.copy(visible = false)
                }
                val streamScaleDivisor = density.coerceAtMost(1.85f)
                web.evaluateJavascript(
                    BetterGfnScriptEngine.buildGameMouseMoveJs(
                        dxCss = dxPx / streamScaleDivisor,
                        dyCss = dyPx / streamScaleDivisor
                    ),
                    null
                )
                return@runOnUiThread
            }

            val w = web.width.coerceAtLeast(1).toFloat()
            val h = web.height.coerceAtLeast(1).toFloat()
            val (curX, curY) = ensureMouseCursorCoords(web)
            val rawX = curX + dxPx
            val rawY = curY + dyPx
            val maxX = (w - 1f).coerceAtLeast(1f)
            val maxY = (h - 1f).coerceAtLeast(1f)
            val nextX = rawX.coerceIn(1f, maxX)
            val nextY = rawY.coerceIn(1f, maxY)
            val atEdge = rawX < 1f || rawX > maxX || rawY < 1f || rawY > maxY
            val now = SystemClock.uptimeMillis()

            _mouseCursorState.value = _mouseCursorState.value.copy(
                xPx = nextX,
                yPx = nextY,
                visible = true,
                initialized = true,
                lastActivityMs = now
            )

            if (mouseButtonMask != 0) {
                val moveEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_MOVE,
                    xPx = nextX,
                    yPx = nextY,
                    buttonState = mouseButtonMask
                )
                try {
                    web.dispatchTouchEvent(moveEv)
                } finally {
                    moveEv.recycle()
                }
            } else {
                if (!mouseHoverEntered) {
                    mouseHoverEntered = true
                    val enterEv = obtainMouseMotionEvent(
                        downTime = now,
                        eventTime = now,
                        action = MotionEvent.ACTION_HOVER_ENTER,
                        xPx = nextX,
                        yPx = nextY,
                        buttonState = 0
                    )
                    try {
                        web.dispatchGenericMotionEvent(enterEv)
                    } finally {
                        enterEv.recycle()
                    }
                }
                val hoverEv = obtainMouseMotionEvent(
                    downTime = now,
                    eventTime = now,
                    action = MotionEvent.ACTION_HOVER_MOVE,
                    xPx = nextX,
                    yPx = nextY,
                    buttonState = 0
                )
                try {
                    web.dispatchGenericMotionEvent(hoverEv)
                } finally {
                    hoverEv.recycle()
                }
            }

            web.evaluateJavascript(
                BetterGfnScriptEngine.buildSyncMouseMoveJs(
                    cssX = nextX / density,
                    cssY = nextY / density,
                    dxCss = dxPx / density,
                    dyCss = dyPx / density,
                    forceRelative = atEdge || mouseButtonMask != 0
                ),
                null
            )
        }
    }

    private fun dispatchNativeMouseButton(button: Int, isDown: Boolean) {
        val web = mainWebView ?: return
        val clampedBtn = button.coerceIn(0, 2)
        runOnUiThread {
            if (mainWebView !== web) return@runOnUiThread
            if (!isDown) {
                val elapsed = SystemClock.uptimeMillis() - buttonDownUptimeMs[clampedBtn]
                if (elapsed in 0L until MIN_MOUSE_CLICK_HOLD_MS) {
                    pendingButtonRelease[clampedBtn]?.let { web.removeCallbacks(it) }
                    val delayMs = (MIN_MOUSE_CLICK_HOLD_MS - elapsed).coerceAtLeast(16L)
                    val releaseTask = Runnable {
                        pendingButtonRelease[clampedBtn] = null
                        if (mainWebView === web) {
                            performMouseButtonEventNow(web, clampedBtn, isDown = false)
                        }
                    }
                    pendingButtonRelease[clampedBtn] = releaseTask
                    web.postDelayed(releaseTask, delayMs)
                    return@runOnUiThread
                }
            } else {
                pendingButtonRelease[clampedBtn]?.let { web.removeCallbacks(it) }
                pendingButtonRelease[clampedBtn] = null
            }
            performMouseButtonEventNow(web, clampedBtn, isDown)
        }
    }

    private fun performMouseButtonEventNow(web: WebView, clampedBtn: Int, isDown: Boolean) {
        val (curX, curY) = ensureMouseCursorCoords(web)
        val bit = when (clampedBtn) {
            0 -> MotionEvent.BUTTON_PRIMARY
            1 -> MotionEvent.BUTTON_TERTIARY
            2 -> MotionEvent.BUTTON_SECONDARY
            else -> MotionEvent.BUTTON_PRIMARY
        }
        val prevMask = mouseButtonMask
        mouseButtonMask = if (isDown) (mouseButtonMask or bit) else (mouseButtonMask and bit.inv())
        val now = SystemClock.uptimeMillis()
        if (isDown) {
            buttonDownUptimeMs[clampedBtn] = now
        }

        if (_inGameStream.value) {
            // Inside active GeForce NOW game stream: keep app cursor hidden and dispatch exact
            // LMB / MMB / RMB events directly to GeForce NOW's locked pointer target (avoids
            // Android WebView converting secondary mouse clicks into left clicks or context menus).
            if (isDown) {
                web.requestFocus()
            }
            _mouseCursorState.value = _mouseCursorState.value.copy(
                visible = false,
                leftPressed = (mouseButtonMask and MotionEvent.BUTTON_PRIMARY) != 0,
                rightPressed = (mouseButtonMask and MotionEvent.BUTTON_SECONDARY) != 0,
                lastActivityMs = now
            )
            web.evaluateJavascript(
                BetterGfnScriptEngine.buildGameMouseButtonJs(clampedBtn, isDown),
                null
            )
            return
        }

        _mouseCursorState.value = _mouseCursorState.value.copy(
            xPx = curX,
            yPx = curY,
            visible = true,
            initialized = true,
            leftPressed = (mouseButtonMask and MotionEvent.BUTTON_PRIMARY) != 0,
            rightPressed = (mouseButtonMask and MotionEvent.BUTTON_SECONDARY) != 0,
            lastActivityMs = now
        )

        if (isDown) {
            web.requestFocus()
            if (mouseHoverEntered) {
                mouseHoverEntered = false
                val exitEv = obtainMouseMotionEvent(
                    downTime = now,
                    eventTime = now,
                    action = MotionEvent.ACTION_HOVER_EXIT,
                    xPx = curX,
                    yPx = curY,
                    buttonState = 0
                )
                try {
                    web.dispatchGenericMotionEvent(exitEv)
                } finally {
                    exitEv.recycle()
                }
            }
            if (prevMask == 0) {
                mouseDownTimeMs = now
                val downEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_DOWN,
                    xPx = curX,
                    yPx = curY,
                    buttonState = mouseButtonMask,
                    actionButton = bit
                )
                try {
                    web.dispatchTouchEvent(downEv)
                } finally {
                    downEv.recycle()
                }
            } else {
                val chordEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_MOVE,
                    xPx = curX,
                    yPx = curY,
                    buttonState = mouseButtonMask,
                    actionButton = bit
                )
                try {
                    web.dispatchTouchEvent(chordEv)
                } finally {
                    chordEv.recycle()
                }
            }
            val pressEv = obtainMouseMotionEvent(
                downTime = mouseDownTimeMs,
                eventTime = now,
                action = MotionEvent.ACTION_BUTTON_PRESS,
                xPx = curX,
                yPx = curY,
                buttonState = mouseButtonMask,
                actionButton = bit
            )
            try {
                web.dispatchGenericMotionEvent(pressEv)
            } finally {
                pressEv.recycle()
            }
        } else {
            val releaseEv = obtainMouseMotionEvent(
                downTime = mouseDownTimeMs,
                eventTime = now,
                action = MotionEvent.ACTION_BUTTON_RELEASE,
                xPx = curX,
                yPx = curY,
                buttonState = mouseButtonMask,
                actionButton = bit
            )
            try {
                web.dispatchGenericMotionEvent(releaseEv)
            } finally {
                releaseEv.recycle()
            }
            if (mouseButtonMask == 0) {
                val upEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_UP,
                    xPx = curX,
                    yPx = curY,
                    buttonState = 0,
                    actionButton = bit
                )
                try {
                    web.dispatchTouchEvent(upEv)
                } finally {
                    upEv.recycle()
                }
                mouseHoverEntered = true
                val enterEv = obtainMouseMotionEvent(
                    downTime = now,
                    eventTime = now,
                    action = MotionEvent.ACTION_HOVER_ENTER,
                    xPx = curX,
                    yPx = curY,
                    buttonState = 0
                )
                try {
                    web.dispatchGenericMotionEvent(enterEv)
                } finally {
                    enterEv.recycle()
                }
            } else {
                val chordUpEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_MOVE,
                    xPx = curX,
                    yPx = curY,
                    buttonState = mouseButtonMask,
                    actionButton = bit
                )
                try {
                    web.dispatchTouchEvent(chordUpEv)
                } finally {
                    chordUpEv.recycle()
                }
            }
        }

        // Guarantee GeForce NOW receives pointer/mouse down+up+click/contextmenu even if Android
        // WebView drops ACTION_BUTTON_PRESS on newer APIs (deduplicates automatically against isTrusted!).
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        web.evaluateJavascript(
            BetterGfnScriptEngine.buildEnsureMouseButtonJs(
                button = clampedBtn,
                isDown = isDown,
                cssX = curX / density,
                cssY = curY / density
            ),
            null
        )
    }

    private fun dispatchNativeMouseScroll(scrollUp: Boolean) {
        val web = mainWebView ?: return
        runOnUiThread {
            if (mainWebView !== web) return@runOnUiThread
            if (_inGameStream.value) {
                if (_mouseCursorState.value.visible) {
                    _mouseCursorState.value = _mouseCursorState.value.copy(visible = false)
                }
                web.evaluateJavascript(
                    BetterGfnScriptEngine.buildGameMouseWheelJs(scrollUp),
                    null
                )
                return@runOnUiThread
            }
            val (curX, curY) = ensureMouseCursorCoords(web)
            val now = SystemClock.uptimeMillis()
            _mouseCursorState.value = _mouseCursorState.value.copy(
                xPx = curX,
                yPx = curY,
                visible = true,
                initialized = true,
                lastActivityMs = now
            )
            val scrollEv = obtainMouseMotionEvent(
                downTime = now,
                eventTime = now,
                action = MotionEvent.ACTION_SCROLL,
                xPx = curX,
                yPx = curY,
                buttonState = mouseButtonMask,
                vScroll = if (scrollUp) 1.5f else -1.5f
            )
            try {
                web.dispatchGenericMotionEvent(scrollEv)
            } finally {
                scrollEv.recycle()
            }
        }
    }

    private fun resetNativeMouseState() {
        val web = mainWebView
        runOnUiThread {
            for (i in pendingButtonRelease.indices) {
                pendingButtonRelease[i]?.let { web?.removeCallbacks(it) }
                pendingButtonRelease[i] = null
            }
            if (mouseButtonMask != 0 && web != null && mainWebView === web) {
                val (curX, curY) = ensureMouseCursorCoords(web)
                val now = SystemClock.uptimeMillis()
                val upEv = obtainMouseMotionEvent(
                    downTime = mouseDownTimeMs,
                    eventTime = now,
                    action = MotionEvent.ACTION_UP,
                    xPx = curX,
                    yPx = curY,
                    buttonState = 0
                )
                try {
                    web.dispatchTouchEvent(upEv)
                } finally {
                    upEv.recycle()
                }
            }
            mouseButtonMask = 0
            mouseHoverEntered = false
            _mouseCursorState.value = _mouseCursorState.value.copy(
                leftPressed = false,
                rightPressed = false
            )
        }
    }

    private var lastAppliedBootstrapKey: Pair<WebStreamQualityConfig, PhysicalControllerConfig>? = null
    private var lastAppliedVideoStyleKey: Triple<GameFilterState, Boolean, Boolean>? = null

    private fun applyLiveStyleAndBootstrap(settings: OverlaySettings, forceReloadReshade: Boolean = false) {
        val web = mainWebView ?: return
        runOnUiThread {
            if (mainWebView !== web) return@runOnUiThread
            val desiredUa = settings.webPlayerConfig.userAgentMode.userAgentString
            if (web.settings.userAgentString != desiredUa) {
                web.settings.userAgentString = desiredUa
            }
            val bootstrapKey = settings.webPlayerConfig to settings.physicalController
            if (bootstrapKey != lastAppliedBootstrapKey) {
                lastAppliedBootstrapKey = bootstrapKey
                web.evaluateJavascript(
                    BetterGfnScriptEngine.buildBootstrapScript(
                        config = settings.webPlayerConfig,
                        physicalConfig = settings.physicalController
                    ),
                    null
                )
            }
            val styleKey = Triple(
                settings.gameFilter,
                settings.webPlayerConfig.stretchVideoToFill,
                settings.webPlayerConfig.enableCssFilters
            )
            if (forceReloadReshade || styleKey != lastAppliedVideoStyleKey) {
                lastAppliedVideoStyleKey = styleKey
                if (settings.gameFilter.isReshadeMode) {
                    web.evaluateJavascript(
                        BetterGfnScriptEngine.buildVideoStyleScript(
                            style = null,
                            stretchToFill = settings.webPlayerConfig.stretchVideoToFill,
                            enableCssFilters = false
                        ),
                        null
                    )
                    web.evaluateJavascript(
                        BetterGfnScriptEngine.buildReshadeWebGlScript(
                            reshade = settings.gameFilter.reshade,
                            stretchToFill = settings.webPlayerConfig.stretchVideoToFill,
                            enableFilters = settings.webPlayerConfig.enableCssFilters,
                            forceReload = forceReloadReshade
                        ),
                        null
                    )
                } else {
                    web.evaluateJavascript(
                        BetterGfnScriptEngine.buildReshadeWebGlScript(
                            reshade = null,
                            stretchToFill = settings.webPlayerConfig.stretchVideoToFill,
                            enableFilters = false
                        ),
                        null
                    )
                    web.evaluateJavascript(
                        BetterGfnScriptEngine.buildVideoStyleScript(
                            style = settings.gameFilter.activeStyle,
                            stretchToFill = settings.webPlayerConfig.stretchVideoToFill,
                            enableCssFilters = settings.webPlayerConfig.enableCssFilters
                        ),
                        null
                    )
                }
            }
        }
    }

    private fun loadGeForceNow(
        webView: WebView,
        config: WebStreamQualityConfig,
        overrideUrl: String? = null
    ) {
        webView.settings.userAgentString = config.userAgentMode.userAgentString
        val headers = BetterGfnScriptEngine.buildNavigationHeaders(config)
        val targetUrl = overrideUrl?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: BetterGfnScriptEngine.GFN_WEB_URL
        if (headers.isEmpty()) {
            webView.loadUrl(targetUrl)
        } else {
            webView.loadUrl(targetUrl, headers)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    internal fun createConfiguredMainWebView(context: Context): WebView {
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            isLongClickable = false
            setOnLongClickListener { true }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = true
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = latestWebConfig.userAgentMode.userAgentString
            }
        }

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.addJavascriptInterface(XenosWebJsBridge(), "XenosWebBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    return true
                }
                if (BetterGfnScriptEngine.isTrustedGfnOrigin(url) && latestWebConfig.regionPreset.isEnabled) {
                    val headers = BetterGfnScriptEngine.buildNavigationHeaders(latestWebConfig)
                    view?.loadUrl(url, headers)
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                _inGameStream.value = false
                view?.evaluateJavascript(
                    BetterGfnScriptEngine.buildBootstrapScript(
                        config = latestWebConfig,
                        physicalConfig = latestSettings.physicalController
                    ),
                    null
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                view?.evaluateJavascript(
                    BetterGfnScriptEngine.buildBootstrapScript(
                        config = latestWebConfig,
                        physicalConfig = latestSettings.physicalController
                    ),
                    null
                )
                if (latestSettings.gameFilter.isReshadeMode) {
                    view?.evaluateJavascript(
                        BetterGfnScriptEngine.buildReshadeWebGlScript(
                            reshade = latestSettings.gameFilter.reshade,
                            stretchToFill = latestWebConfig.stretchVideoToFill,
                            enableFilters = latestWebConfig.enableCssFilters
                        ),
                        null
                    )
                } else {
                    view?.evaluateJavascript(
                        BetterGfnScriptEngine.buildVideoStyleScript(
                            style = latestSettings.gameFilter.activeStyle,
                            stretchToFill = latestWebConfig.stretchVideoToFill,
                            enableCssFilters = latestWebConfig.enableCssFilters
                        ),
                        null
                    )
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                _pageProgress.value = newProgress
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                val req = request ?: return
                val origin = req.origin?.toString()
                val allowed = req.resources.filter { res ->
                    res == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID ||
                        (res == PermissionRequest.RESOURCE_AUDIO_CAPTURE &&
                            BetterGfnScriptEngine.isTrustedGfnOrigin(origin))
                }.toTypedArray()
                runOnUiThread {
                    if (allowed.isNotEmpty()) {
                        req.grant(allowed)
                    } else {
                        req.deny()
                    }
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val popup = createAuthPopupWebView(context)
                popupWebViewState = popup
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }
        }

        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createAuthPopupWebView(context: Context): WebView {
        val popup = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                userAgentString = latestWebConfig.userAgentMode.userAgentString
            }
        }
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(popup, true)

        popup.webViewClient = WebViewClient()
        popup.webChromeClient = object : WebChromeClient() {
            override fun onCloseWindow(window: WebView?) {
                runOnUiThread { closePopupWebView() }
            }
        }
        return popup
    }

    private fun closePopupWebView() {
        val popup = popupWebViewState
        popupWebViewState = null
        popup?.let {
            it.stopLoading()
            it.destroy()
        }
        runCatching { CookieManager.getInstance().flush() }
    }

    companion object {
        private const val MIN_MOUSE_CLICK_HOLD_MS = 50L
        const val EXTRA_INITIAL_URL = "extra_initial_url"

        fun launch(context: Context, initialUrl: String? = null) {
            val intent = Intent(context, XenosWebPlayerActivity::class.java).apply {
                if (!initialUrl.isNullOrBlank()) {
                    putExtra(EXTRA_INITIAL_URL, initialUrl)
                }
            }
            context.startActivity(intent)
        }

        fun launchXboxCloud(context: Context) {
            launch(context, BetterGfnScriptEngine.XBOX_CLOUD_URL)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebPlayerScreenContent(
    settings: OverlaySettings,
    activeProfile: ControllerProfile?,
    allProfiles: List<ControllerProfile>,
    connectedControllers: List<PhysicalControllerInfo>,
    streamStats: WebRtcStreamStats,
    perfStats: com.example.service.PerfStatsSnapshot,
    loadProgress: Int,
    mouseCursor: VirtualMouseCursorState,
    inGameStream: Boolean,
    onHideMouseCursor: () -> Unit,
    pressedIds: Set<String>,
    toggledIds: Set<String>,
    popupWebView: WebView?,
    onClosePopup: () -> Unit,
    onBindMainWebView: (WebView) -> Unit,
    isXboxCloud: Boolean,
    isInstantReplayOn: Boolean,
    isRecording: Boolean,
    recordingElapsedMs: Long,
    onSwitchCloudService: (Boolean) -> Unit,
    onToggleInstantReplay: () -> Unit,
    onSaveInstantReplay: () -> Unit,
    onReplayDurationChange: (Int) -> Unit,
    onToggleManualRecord: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onSaveEditedProfile: (ControllerProfile) -> Unit,
    onGridSnapChange: (Boolean) -> Unit,
    onGridDivisionsChange: (Int) -> Unit,
    onSelectRegion: (GfnRegionPreset) -> Unit,
    onSelectFilterSlot: (Int) -> Unit,
    onPreviewFilterStyle: (GameFilterStyle) -> Unit,
    onUpdateFilterStyle: (GameFilterStyle) -> Unit,
    onResetFilterSlot: () -> Unit,
    onSelectFilterEngineMode: (FilterEngineMode) -> Unit = {},
    onPreviewReshade: (ReshadeState) -> Unit = {},
    onUpdateReshade: (ReshadeState) -> Unit = {},
    onReloadReshade: () -> Unit = {},
    onPickStickerImage: (Uri) -> Unit,
    onToggleStretch: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleGyro: () -> Unit,
    onToggleStatsHud: () -> Unit,
    onToggleAntiAfk: () -> Unit,
    onToggleAutoHideTouch: () -> Unit,
    onToggleTouchVisualizer: () -> Unit = {},
    onToggleButtonPressHighlight: () -> Unit = {},
    onBrowserBack: () -> Unit,
    onBrowserReload: () -> Unit,
    onResetInputs: () -> Unit,
    onExit: () -> Unit
) {
    val strings = LocalNexusStrings.current
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(settings.touchVisualizerEnabled) {
        InputBridge.setTouchVisualizerEnabled(settings.touchVisualizerEnabled)
    }
    LaunchedEffect(settings.buttonPressHighlightEnabled) {
        InputBridge.setButtonPressHighlightEnabled(settings.buttonPressHighlightEnabled)
    }
    LaunchedEffect(settings.mirrorFps) {
        ScreenMirrorBridge.setTargetFps(settings.mirrorFps)
    }

    var controlsVisible by remember { mutableStateOf(settings.webPlayerConfig.showControlsByDefault) }
    var manualShowControlsOverride by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showFullFilterStudio by remember { mutableStateOf(false) }
    var isLiveEditMode by remember { mutableStateOf(false) }
    var liveEditDraft by remember { mutableStateOf<ControllerProfile?>(null) }
    var liveEditUndoStack by remember { mutableStateOf<List<ControllerProfile>>(emptyList()) }
    var selectedEditControlId by remember { mutableStateOf<String?>(null) }
    var snapToGrid by remember(settings.gridSnapEnabled) { mutableStateOf(settings.gridSnapEnabled) }
    var gridDivisions by remember(settings.gridDivisions) { mutableIntStateOf(settings.gridDivisions.coerceIn(4, 32)) }
    var hideLiveStudioTools by remember { mutableStateOf(false) }
    var showLiveAddSheet by remember { mutableStateOf(false) }
    var showLiveRebindSheet by remember { mutableStateOf(false) }
    var showLiveInspectorSheet by remember { mutableStateOf(false) }
    var showLiveLayersSheet by remember { mutableStateOf(false) }
    var showLiveGridDialog by remember { mutableStateOf(false) }
    var showLiveMetaDialog by remember { mutableStateOf(false) }
    var showAllHitboxes by remember { mutableStateOf(false) }
    var mirrorEditorControlId by remember { mutableStateOf<String?>(null) }
    var liveEditActiveLayerId by remember { mutableStateOf(LAYER_ID_MAIN) }
    var liveEditHiddenLayerIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingDeleteLiveControl by remember { mutableStateOf<VirtualControl?>(null) }
    var bubbleOffsetX by remember { mutableFloatStateOf(24f) }
    var bubbleOffsetY by remember { mutableFloatStateOf(16f) }
    val visibleLayerIds by InputBridge.visibleLayerIds.collectAsState()

    LaunchedEffect(activeProfile?.id, activeProfile?.layers, isLiveEditMode) {
        if (!isLiveEditMode) {
            activeProfile?.let { InputBridge.initProfileLayers(it, forceReset = true) }
        }
    }

    val stickerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickStickerImage(uri)
        }
    }

    LaunchedEffect(connectedControllers.isEmpty()) {
        if (connectedControllers.isEmpty()) {
            manualShowControlsOverride = false
        }
    }

    val touchAutoHidden = PhysicalControllerMonitor.shouldAutoHideTouchControls(
        connectedCount = connectedControllers.size,
        autoHideEnabled = settings.physicalController.autoHideTouchControls,
        manualOverrideShow = manualShowControlsOverride
    )
    val effectiveControlsVisible = controlsVisible && !touchAutoHidden
    val primaryControllerName = connectedControllers.firstOrNull()?.name

    val displayedProfile = if (isLiveEditMode) liveEditDraft ?: activeProfile else activeProfile

    // Zero-permission 30 FPS live screen mirror capture loop for Web Player
    val hasMirrorControls = remember(displayedProfile) {
        displayedProfile?.controls?.any {
            it.controlType == ControlType.SCREEN_MIRROR || it.mirrorConfig?.enabled == true
        } == true
    }
    val shouldRunWebMirrorCapture = (hasMirrorControls && (effectiveControlsVisible || isLiveEditMode)) ||
        mirrorEditorControlId != null

    LaunchedEffect(shouldRunWebMirrorCapture) {
        if (!shouldRunWebMirrorCapture) {
            if (!ScreenMirrorBridge.isOverlayProjectionActive.value) {
                ScreenMirrorBridge.setMirrorCaptureActive(false)
            }
            return@LaunchedEffect
        }
        val activity = context as? XenosWebPlayerActivity ?: return@LaunchedEffect
        val copyThread = HandlerThread("XenosMirrorCopy").apply { start() }
        val copyHandler = Handler(copyThread.looper)
        val inFlight = AtomicBoolean(false)
        ScreenMirrorBridge.setMirrorCaptureActive(true)
        try {
            while (true) {
                if (inFlight.compareAndSet(false, true)) {
                    val window = activity.window
                    val decor = window?.decorView
                    val viewW = decor?.width ?: 0
                    val viewH = decor?.height ?: 0
                    if (viewW > 32 && viewH > 32 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        val maxEdge = 960f
                        val scale = (maxEdge / maxOf(viewW, viewH)).coerceAtMost(1f)
                        val targetW = (viewW * scale).roundToInt().coerceAtLeast(64)
                        val targetH = (viewH * scale).roundToInt().coerceAtLeast(64)
                        val dest = ScreenMirrorBridge.acquireReusableBitmap(targetW, targetH)
                        val srcRect = Rect(0, 0, viewW, viewH)
                        try {
                            PixelCopy.request(
                                window,
                                srcRect,
                                dest,
                                { copyResult ->
                                    if (copyResult == PixelCopy.SUCCESS) {
                                        ScreenMirrorBridge.publishBitmap(dest)
                                    }
                                    inFlight.set(false)
                                },
                                copyHandler
                            )
                        } catch (_: Throwable) {
                            inFlight.set(false)
                        }
                    } else {
                        inFlight.set(false)
                    }
                }
                delay(ScreenMirrorBridge.frameIntervalMs()) // User-selected mirror FPS cadence
            }
        } finally {
            copyThread.quitSafely()
            if (!ScreenMirrorBridge.isOverlayProjectionActive.value) {
                ScreenMirrorBridge.setMirrorCaptureActive(false)
                ScreenMirrorBridge.clearFrames()
            }
        }
    }

    fun mutateLiveDraft(
        nextSelectedId: String? = selectedEditControlId,
        transform: (ControllerProfile) -> ControllerProfile
    ) {
        val current = liveEditDraft ?: return
        val updated = transform(current)
        liveEditUndoStack = (liveEditUndoStack + current).takeLast(15)
        liveEditDraft = updated
        selectedEditControlId = nextSelectedId
    }

    fun exitLiveEdit() {
        isLiveEditMode = false
        liveEditDraft = null
        liveEditUndoStack = emptyList()
        selectedEditControlId = null
        hideLiveStudioTools = false
        showLiveAddSheet = false
        showLiveRebindSheet = false
        showLiveInspectorSheet = false
        showLiveLayersSheet = false
        showLiveGridDialog = false
        showLiveMetaDialog = false
        mirrorEditorControlId = null
        liveEditActiveLayerId = LAYER_ID_MAIN
        liveEditHiddenLayerIds = emptySet()
    }

    BackHandler(enabled = isLiveEditMode) {
        when {
            mirrorEditorControlId != null -> mirrorEditorControlId = null
            showLiveAddSheet -> showLiveAddSheet = false
            showLiveRebindSheet -> showLiveRebindSheet = false
            showLiveInspectorSheet -> showLiveInspectorSheet = false
            showLiveLayersSheet -> showLiveLayersSheet = false
            showLiveGridDialog -> showLiveGridDialog = false
            showLiveMetaDialog -> showLiveMetaDialog = false
            else -> exitLiveEdit()
        }
    }

    BackHandler(enabled = showFullFilterStudio && !isLiveEditMode) {
        showFullFilterStudio = false
    }

    BackHandler(enabled = menuExpanded && !isLiveEditMode && !showFullFilterStudio) {
        menuExpanded = false
    }

    LaunchedEffect(mouseCursor.lastActivityMs, mouseCursor.visible, mouseCursor.leftPressed, mouseCursor.rightPressed) {
        if (mouseCursor.visible && !mouseCursor.leftPressed && !mouseCursor.rightPressed) {
            delay(6000L)
            onHideMouseCursor()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val canvasHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        // 1. Hardware-accelerated GeForce NOW WebView
        AndroidView(
            factory = { ctx ->
                val activity = ctx as XenosWebPlayerActivity
                activity.createConfiguredMainWebView(ctx).also(onBindMainWebView)
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("web_player_webview")
        )

        // Page loading indicator
        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = accent,
                trackColor = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.TopCenter)
            )
        }

        // 1b. Non-interactive Virtual Mouse Cursor overlay (ONLY outside active game streams,
        // auto-hides after 6s idle — inside games GeForce NOW renders & owns the cursor directly)
        if (mouseCursor.visible && !isLiveEditMode && !inGameStream) {
            VirtualMouseCursorOverlay(
                cursor = mouseCursor,
                accentColor = accent,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1c. Freestyle Stickers & Frame Overlay (Tactical HUD, Cinema REC, Neon Corners, CRT Bezel, Custom PNG)
        val activeFilterStyle = settings.gameFilter.activeStyle
        if (settings.webPlayerConfig.enableCssFilters && activeFilterStyle != null && activeFilterStyle.stickersEnabled && !isLiveEditMode) {
            StickerOverlayCanvas(
                style = activeFilterStyle,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Crosshair HUD (non-interactive overlay)
        if (settings.crosshair.enabled && !isLiveEditMode) {
            CrosshairOverlayCanvas(
                settings = settings.crosshair,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2b. Touch-Blocking Live Edit Canvas Scrim + Grid
        // While editing layout live in-game, consumes 100% of background touches so nothing
        // behind the user's controls or edit studio tools can ever tap the GeForce NOW screen.
        if (isLiveEditMode && mirrorEditorControlId == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF06070F).copy(alpha = 0.56f))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var allReleased = false
                            while (!allReleased) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) {
                                    allReleased = true
                                }
                            }
                            selectedEditControlId = null
                        }
                    }
                    .testTag("web_player_live_edit_scrim")
            ) {
                if (snapToGrid && !hideLiveStudioTools) {
                    val cols = gridDivisions.coerceIn(4, 32)
                    val rows = (cols * 0.66f).roundToInt().coerceIn(4, 24)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 1.dp.toPx()
                        for (c in 1 until cols) {
                            val isCenter = c == cols / 2
                            val x = size.width * (c.toFloat() / cols.toFloat())
                            drawLine(
                                color = Color.White.copy(alpha = if (isCenter) 0.22f else 0.10f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = if (isCenter) 1.5.dp.toPx() else strokePx
                            )
                        }
                        for (r in 1 until rows) {
                            val isCenter = r == rows / 2
                            val y = size.height * (r.toFloat() / rows.toFloat())
                            drawLine(
                                color = Color.White.copy(alpha = if (isCenter) 0.22f else 0.10f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = if (isCenter) 1.5.dp.toPx() else strokePx
                            )
                        }
                    }
                }
            }
        }

        // 3. XenosPad Virtual Controls layer (direct WebInputSink routing in play mode,
        //    auto-hides when a physical controller is connected unless manually overridden)
        if ((effectiveControlsVisible || isLiveEditMode) && displayedProfile != null && mirrorEditorControlId == null) {
            val lockedLayerIds = remember(displayedProfile) {
                displayedProfile.resolvedLayers().filter { it.isLocked }.map { it.id }.toSet()
            }
            val orderedControls = if (isLiveEditMode) {
                displayedProfile.sortedControlsForRendering(
                    editorHiddenLayerIds = liveEditHiddenLayerIds,
                    isEditMode = true
                )
            } else {
                val effectiveVisibleLayers = InputBridge.resolveLiveVisibleLayerIds(
                    profile = displayedProfile,
                    liveVisibleLayerIds = visibleLayerIds
                )
                displayedProfile.sortedControlsForRendering(
                    visibleLayerIds = effectiveVisibleLayers,
                    isEditMode = false
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                orderedControls.forEach { control ->
                    val isControlLocked = isLiveEditMode &&
                        displayedProfile.effectiveLayerIdFor(control) in lockedLayerIds
                    PositionedVirtualControl(
                        control = control,
                        containerWidthPx = canvasWidthPx,
                        containerHeightPx = canvasHeightPx,
                        notation = settings.controllerNotation,
                        globalOpacity = settings.globalOpacity,
                        vibrationMode = settings.vibrationMode,
                        isEditMode = isLiveEditMode,
                        isSelected = isLiveEditMode && control.id == selectedEditControlId,
                        isPressed = !isLiveEditMode && control.id in pressedIds,
                        isToggled = !isLiveEditMode && control.id in toggledIds,
                        isLocked = isControlLocked,
                        showAllHitboxes = showAllHitboxes,
                        activeProfile = displayedProfile,
                        onSelect = {
                            if (isLiveEditMode) {
                                selectedEditControlId = control.id
                            }
                        },
                        onCommitPercent = { rawX, rawY ->
                            if (isLiveEditMode && !isControlLocked) {
                                val divs = gridDivisions.coerceIn(4, 32).toFloat()
                                val aspectY = (divs * 0.66f).roundToInt().coerceIn(4, 24).toFloat()
                                val clampedX = rawX.coerceIn(0.02f, 0.98f)
                                val clampedY = rawY.coerceIn(0.03f, 0.97f)
                                val finalX = if (snapToGrid) {
                                    ((clampedX * divs).roundToInt() / divs).coerceIn(0.02f, 0.98f)
                                } else {
                                    clampedX
                                }
                                val finalY = if (snapToGrid) {
                                    ((clampedY * aspectY).roundToInt() / aspectY).coerceIn(0.03f, 0.97f)
                                } else {
                                    clampedY
                                }
                                mutateLiveDraft(nextSelectedId = control.id) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == control.id) c.copy(xPercent = finalX, yPercent = finalY) else c
                                        }
                                    )
                                }
                            }
                        },
                        onResizeScales = { wScale, hScale ->
                            if (isLiveEditMode && !isControlLocked) {
                                mutateLiveDraft(nextSelectedId = control.id) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == control.id) {
                                                val maxScale = if (c.controlType == ControlType.INVISIBLE_TOUCHPAD) 4.5f else 2.6f
                                                c.copy(
                                                    widthScale = wScale.coerceIn(0.45f, maxScale),
                                                    heightScale = hScale.coerceIn(0.45f, maxScale)
                                                )
                                            } else {
                                                c
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        // 3b. Creator Touch Visualizer (expanding neon ripples & floating keypress feed)
        if (!isLiveEditMode) {
            com.example.ui.components.CreatorTouchVisualizerOverlay(modifier = Modifier.fillMaxSize())
        }

        // 4. WebRTC Stream Stats + Device Telemetry Pill (top-end)
        if (settings.webPlayerConfig.showWebRtcStatsHud && !isLiveEditMode) {
            WebPlayerStatsPill(
                streamStats = streamStats,
                perfStats = perfStats,
                region = settings.webPlayerConfig.regionPreset,
                accentColor = accent,
                antiAfkEnabled = settings.webPlayerConfig.antiAfkEnabled,
                connectedControllerName = primaryControllerName,
                isXboxCloud = isXboxCloud,
                isInstantReplayOn = isInstantReplayOn,
                isRecording = isRecording,
                recordingElapsedMs = recordingElapsedMs,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 16.dp)
            )
        }

        // 5. Full In-Game Layout Studio HUD (matching LayoutEditorScreen full capabilities!)
        if (isLiveEditMode && liveEditDraft != null && mirrorEditorControlId == null) {
            val draft = liveEditDraft!!
            val selectedCtrl = draft.controls.firstOrNull { it.id == selectedEditControlId }
            val hasChanges = liveEditUndoStack.isNotEmpty()

            // Top-Left Pill: Cancel + Save
            Surface(
                color = Color(0xE60B0E14),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp)
                    .border(
                        width = 1.dp,
                        color = if (hasChanges) accent else Color(0xFF314057),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = { exitLiveEdit() },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("live_edit_cancel_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.liveEditCancelButton, tint = Color.White)
                    }
                    Button(
                        onClick = {
                            val toSave = liveEditDraft?.copy(
                                gridSnap = snapToGrid,
                                updatedAt = System.currentTimeMillis()
                            )
                            exitLiveEdit()
                            if (toSave != null) {
                                onSaveEditedProfile(toSave)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasChanges) accent else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (hasChanges) MaterialTheme.colorScheme.onPrimary else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("live_edit_save_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (hasChanges) strings.liveEditSaveButton else "Saved",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
            }

            // Top-Right Pill: Add, Grid Settings, Undo, Profile Meta, Hide Tools
            Surface(
                color = Color(0xE60B0E14),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp, top = 10.dp)
                    .border(1.dp, Color(0xFF314057), RoundedCornerShape(24.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    if (!hideLiveStudioTools) {
                        IconButton(
                            onClick = { showLiveAddSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("live_edit_add_control_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add Control", tint = accent)
                        }
                        IconButton(
                            onClick = { showLiveLayersSheet = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("live_edit_layers_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = "Layers",
                                tint = if (draft.resolvedLayers().size > 1) Color(0xFFFF5277) else Color(0xFF9FB0C7)
                            )
                        }
                        IconButton(
                            onClick = { showLiveGridDialog = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("live_edit_grid_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GridOn,
                                contentDescription = "Grid Settings",
                                tint = if (snapToGrid) accent else Color(0xFF9FB0C7)
                            )
                        }
                        IconButton(
                            onClick = { showAllHitboxes = !showAllHitboxes },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("live_edit_toggle_hitboxes_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = if (showAllHitboxes) "Hide All Hitboxes" else "Show All Hitboxes",
                                tint = if (showAllHitboxes) TurboAmber else Color(0xFF9FB0C7)
                            )
                        }
                        if (liveEditUndoStack.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val prev = liveEditUndoStack.lastOrNull() ?: return@IconButton
                                    liveEditUndoStack = liveEditUndoStack.dropLast(1)
                                    liveEditDraft = prev
                                    if (selectedEditControlId !in prev.controls.map { it.id }) {
                                        selectedEditControlId = prev.controls.firstOrNull()?.id
                                    }
                                },
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("live_edit_undo_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = Color.White)
                            }
                        }
                        IconButton(
                            onClick = { showLiveMetaDialog = true },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("live_edit_meta_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Profile Details", tint = TacticalCyan)
                        }
                    }
                    IconButton(
                        onClick = { hideLiveStudioTools = !hideLiveStudioTools },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("live_edit_toggle_hud_button")
                    ) {
                        Icon(
                            imageVector = if (hideLiveStudioTools) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = if (hideLiveStudioTools) "Show Studio Tools" else "Hide Studio Tools",
                            tint = Color(0xFF9FB0C7)
                        )
                    }
                }
            }

            // Auto-flipping contextual Selected-Control Studio Capsule (Bind, Style, Duplicate, Delete)
            if (selectedCtrl != null && !hideLiveStudioTools) {
                val dockTop = selectedCtrl.yPercent >= 0.52f
                Surface(
                    color = Color(0xEE121721),
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .align(if (dockTop) Alignment.TopCenter else Alignment.BottomCenter)
                        .padding(
                            top = if (dockTop) 60.dp else 0.dp,
                            bottom = if (dockTop) 0.dp else 14.dp,
                            start = 12.dp,
                            end = 12.dp
                        )
                        .border(1.dp, Color(selectedCtrl.accent.hex).copy(alpha = 0.72f), RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isSpecialExtra = selectedCtrl.controlType == ControlType.CANCEL_AIM ||
                            selectedCtrl.controlType == ControlType.LAYER_TOGGLE ||
                            selectedCtrl.controlType == ControlType.INVISIBLE_TOUCHPAD ||
                            selectedCtrl.controlType == ControlType.RADIAL_WHEEL ||
                            selectedCtrl.controlType == ControlType.SCREEN_MIRROR
                        val capsuleTitle = selectedCtrl.label.ifBlank {
                            when (selectedCtrl.controlType) {
                                ControlType.CANCEL_AIM -> "Cancel Aim"
                                ControlType.LAYER_TOGGLE -> "Layer Switch"
                                ControlType.INVISIBLE_TOUCHPAD -> "Invisible Touchpad"
                                ControlType.RADIAL_WHEEL -> "Radial Wheel"
                                ControlType.SCREEN_MIRROR -> "Mirror Display"
                                else -> selectedCtrl.binding.codeLabel
                            }
                        }
                        Column(modifier = Modifier.padding(start = 4.dp, end = 4.dp)) {
                            Text(
                                text = capsuleTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(selectedCtrl.accent.hex),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedCtrl.binding.codeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9FB0C7)
                            )
                        }

                        if (!isSpecialExtra) {
                            OutlinedButton(
                                onClick = { showLiveRebindSheet = true },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("live_edit_rebind_button")
                            ) {
                                Text("Bind", fontSize = 12.sp)
                            }
                        }

                        if (selectedCtrl.controlType == ControlType.SCREEN_MIRROR || selectedCtrl.mirrorConfig?.enabled == true) {
                            OutlinedButton(
                                onClick = { mirrorEditorControlId = selectedCtrl.id },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("live_edit_mirror_region_quick_button")
                            ) {
                                Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Region", fontSize = 12.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { showLiveInspectorSheet = true },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("live_edit_customize_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isSpecialExtra) "Setup" else "Style", fontSize = 12.sp)
                        }

                        IconButton(
                            onClick = {
                                val clone = LayoutStudioHelper.duplicateControl(selectedCtrl)
                                mutateLiveDraft(nextSelectedId = clone.id) { current ->
                                    current.copy(controls = current.controls + clone)
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("live_edit_duplicate_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = Color.White, modifier = Modifier.size(18.dp))
                        }

                        IconButton(
                            onClick = { pendingDeleteLiveControl = selectedCtrl },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("live_edit_delete_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { selectedEditControlId = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Deselect", tint = Color(0xFF9FB0C7), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        } else {
            // 6. Draggable Quick Menu Bubble
            val maxBubbleX = (canvasWidthPx - with(density) { 56.dp.toPx() }).coerceAtLeast(0f)
            val maxBubbleY = (canvasHeightPx - with(density) { 56.dp.toPx() }).coerceAtLeast(0f)
            WebPlayerQuickBubble(
                accentColor = accent,
                regionActive = settings.webPlayerConfig.regionPreset.isEnabled,
                controlsVisible = effectiveControlsVisible,
                isRecording = isRecording,
                isInstantReplayOn = isInstantReplayOn,
                onClick = {
                    val opening = !menuExpanded
                    if (opening) {
                        InputBridge.releaseAll()
                    }
                    menuExpanded = opening
                },
                onDrag = { dx, dy ->
                    bubbleOffsetX = (bubbleOffsetX + dx).coerceIn(0f, maxBubbleX)
                    bubbleOffsetY = (bubbleOffsetY + dy).coerceIn(0f, maxBubbleY)
                },
                modifier = Modifier.offset {
                    IntOffset(bubbleOffsetX.roundToInt(), bubbleOffsetY.roundToInt())
                }
            )
        }

        // 7. Touch-Blocking Scrim + Slide-Out Quick Menu Card
        // While the menu is open, all touches outside the menu are intercepted and consumed
        // so nothing underneath (WebView, virtual buttons, bubble) can be triggered; tapping
        // outside automatically closes the menu first before normal screen touches resume.
        if (menuExpanded && !isLiveEditMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var allReleased = false
                            while (!allReleased) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) {
                                    allReleased = true
                                }
                            }
                            menuExpanded = false
                        }
                    }
                    .testTag("web_player_menu_scrim")
            )
            WebPlayerQuickMenuCard(
                activeProfile = activeProfile,
                allProfiles = allProfiles,
                webConfig = settings.webPlayerConfig,
                filterState = settings.gameFilter,
                controlsVisible = effectiveControlsVisible,
                crosshairEnabled = settings.crosshair.enabled,
                gyroEnabled = settings.gyroAim.enabled,
                touchVisualizerEnabled = settings.touchVisualizerEnabled,
                buttonPressHighlightEnabled = settings.buttonPressHighlightEnabled,
                accentColor = accent,
                connectedControllerName = primaryControllerName,
                autoHideTouchForController = settings.physicalController.autoHideTouchControls,
                touchAutoHiddenByController = touchAutoHidden,
                isXboxCloud = isXboxCloud,
                isInstantReplayOn = isInstantReplayOn,
                isRecording = isRecording,
                recordingElapsedMs = recordingElapsedMs,
                replayDurationSec = settings.instantReplayDurationSec,
                onSwitchCloudService = { toXbox ->
                    onSwitchCloudService(toXbox)
                    menuExpanded = false
                },
                onToggleInstantReplay = onToggleInstantReplay,
                onSaveInstantReplay = onSaveInstantReplay,
                onReplayDurationChange = onReplayDurationChange,
                onToggleManualRecord = onToggleManualRecord,
                onTakeScreenshot = {
                    menuExpanded = false
                    onTakeScreenshot()
                },
                onClose = { menuExpanded = false },
                onToggleControlsVisible = {
                    if (touchAutoHidden) {
                        manualShowControlsOverride = true
                        controlsVisible = true
                    } else if (effectiveControlsVisible) {
                        controlsVisible = false
                        manualShowControlsOverride = false
                    } else {
                        controlsVisible = true
                        manualShowControlsOverride = true
                    }
                },
                onEnterLiveEdit = {
                    if (activeProfile != null) {
                        InputBridge.releaseAll()
                        liveEditDraft = activeProfile
                        liveEditUndoStack = emptyList()
                        val resolvedLayers = activeProfile.resolvedLayers()
                        val initialHidden = resolvedLayers.filter { it.editorHidden }.map { it.id }.toSet()
                        liveEditHiddenLayerIds = initialHidden
                        liveEditActiveLayerId = resolvedLayers
                            .firstOrNull { !it.isBackgroundTouchpadLayer && it.id !in initialHidden }?.id
                            ?: resolvedLayers.firstOrNull { !it.isBackgroundTouchpadLayer }?.id
                            ?: LAYER_ID_MAIN
                        selectedEditControlId = activeProfile.controls.firstOrNull {
                            activeProfile.effectiveLayerIdFor(it) !in initialHidden
                        }?.id
                        snapToGrid = activeProfile.gridSnap
                        gridDivisions = settings.gridDivisions.coerceIn(4, 32)
                        hideLiveStudioTools = false
                        isLiveEditMode = true
                        controlsVisible = true
                        manualShowControlsOverride = true
                        menuExpanded = false
                    }
                },
                onSelectProfile = onSelectProfile,
                onSelectRegion = { region ->
                    onSelectRegion(region)
                    menuExpanded = false
                },
                onSelectFilterSlot = onSelectFilterSlot,
                onUpdateFilterStyle = onUpdateFilterStyle,
                onOpenFullFilterStudio = {
                    menuExpanded = false
                    if (settings.gameFilter.activeSlot == 0) {
                        onSelectFilterSlot(1)
                    }
                    showFullFilterStudio = true
                },
                onToggleStretch = onToggleStretch,
                onToggleCrosshair = onToggleCrosshair,
                onToggleGyro = onToggleGyro,
                onToggleStatsHud = onToggleStatsHud,
                onToggleAntiAfk = onToggleAntiAfk,
                onToggleAutoHideTouch = onToggleAutoHideTouch,
                onToggleTouchVisualizer = onToggleTouchVisualizer,
                onToggleButtonPressHighlight = onToggleButtonPressHighlight,
                onBrowserBack = onBrowserBack,
                onBrowserReload = {
                    onBrowserReload()
                    menuExpanded = false
                },
                onResetInputs = {
                    onResetInputs()
                    menuExpanded = false
                },
                onExitPlayer = onExit,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(16.dp)
            )
        }

        // 7b. Full 18-Module GeForce Freestyle Filter Studio Side Drawer inside Web Play Mode
        if (showFullFilterStudio && !isLiveEditMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            var allReleased = false
                            while (!allReleased) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) {
                                    allReleased = true
                                }
                            }
                            showFullFilterStudio = false
                        }
                    }
                    .testTag("web_player_filter_studio_scrim")
            )
            Surface(
                shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp),
                color = Color(0xF20D1117),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .widthIn(min = 320.dp, max = 385.dp)
                    .padding(vertical = 8.dp)
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
                    )
                    .pointerInput(Unit) {
                        // Intercept touches inside the Filter Studio drawer so they never hit the scrim or game
                    }
                    .testTag("web_player_full_filter_studio")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val gpuStats by GameFilterBridge.gpuPerfStats.collectAsStateWithLifecycle()
                    val reshadeLogs by GameFilterBridge.reshadeLogs.collectAsStateWithLifecycle()
                    ShaderEngineModeSelector(
                        engineMode = settings.gameFilter.engineMode,
                        onSelectMode = onSelectFilterEngineMode
                    )
                    if (settings.gameFilter.isReshadeMode) {
                        ReshadeOverlayPanel(
                            reshade = settings.gameFilter.reshade,
                            gpuStats = gpuStats,
                            logs = reshadeLogs,
                            onPreviewReshade = onPreviewReshade,
                            onUpdateReshade = onUpdateReshade,
                            onReloadShaders = onReloadReshade,
                            onClearLogs = { GameFilterBridge.clearReshadeLogs() },
                            compactMode = true,
                            onClose = { showFullFilterStudio = false }
                        )
                    } else {
                        GeForceFilterPanelContent(
                            filterState = settings.gameFilter,
                            onSelectSlot = onSelectFilterSlot,
                            onPreviewStyle = onPreviewFilterStyle,
                            onUpdateStyle = onUpdateFilterStyle,
                            onResetSlot = onResetFilterSlot,
                            onUploadStickerClick = {
                                stickerPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            compactMode = true,
                            onClose = { showFullFilterStudio = false }
                        )
                    }
                }
            }
        }

        // Authentic ReShade OSD HUD (FPS / Frame-Time / Clock / Bypass) in Web Play
        val rsHud = settings.gameFilter.reshade
        if (settings.gameFilter.isReshadeMode &&
            (rsHud.hasActiveTechniques || !rsHud.effectsEnabled) &&
            (rsHud.showFpsHud || rsHud.showFrameTimeHud || rsHud.showClockHud || !rsHud.effectsEnabled)
        ) {
            val gpuStats by GameFilterBridge.gpuPerfStats.collectAsStateWithLifecycle()
            ReshadeLiveFpsHud(
                stats = gpuStats,
                showFps = rsHud.showFpsHud,
                showFrameTime = rsHud.showFrameTimeHud,
                showClock = rsHud.showClockHud,
                effectsEnabled = rsHud.effectsEnabled,
                hudCorner = rsHud.hudCorner,
                modifier = Modifier
                    .align(rsHud.hudCorner.toBoxAlignment())
                    .padding(12.dp)
            )
        }

        // 8. In-App OAuth Popup Window Overlay (NVIDIA / Steam / Epic / Microsoft sign-in)
        if (popupWebView != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF13111E),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .testTag("web_player_auth_popup")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1C1A2D))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.webPlayerAuthPopupTitle,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClosePopup,
                            modifier = Modifier.testTag("web_player_auth_popup_close")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = strings.commonClose,
                                tint = Color.White
                            )
                        }
                    }
                    AndroidView(
                        factory = { popupWebView },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    // 9. Full Layout Studio Sheets & Dialogs for Live Edit Mode
    val activeLiveDraft = liveEditDraft
    if (isLiveEditMode && activeLiveDraft != null) {
        val activeSelectedControl = remember(activeLiveDraft, selectedEditControlId) {
            activeLiveDraft.controls.firstOrNull { it.id == selectedEditControlId }
        }

        if (showLiveAddSheet) {
            ModalBottomSheet(
                onDismissRequest = { showLiveAddSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                CommandPickerSheetContent(
                    title = "Add Virtual Control",
                    includeClusters = true,
                    onPick = { binding ->
                        val activeTheme = ButtonThemeLocalStore(context).getActiveTheme()
                        val resolved = activeLiveDraft.resolvedLayers()
                        val defaultTargetLayer = resolved.firstOrNull {
                            it.id != LAYER_ID_BG_TOUCHPAD && it.id != liveEditActiveLayerId
                        }?.id ?: resolved.firstOrNull { it.id != LAYER_ID_BG_TOUCHPAD }?.id
                        val newCtrl = LayoutStudioHelper.createControlFromBinding(
                            binding = binding,
                            activeTheme = activeTheme,
                            targetLayerId = liveEditActiveLayerId,
                            defaultToggleTargetLayerId = defaultTargetLayer
                        )
                        mutateLiveDraft(nextSelectedId = newCtrl.id) { current ->
                            var updatedLayers = current.resolvedLayers()
                            if (newCtrl.controlType == ControlType.INVISIBLE_TOUCHPAD &&
                                updatedLayers.none { it.id == LAYER_ID_BG_TOUCHPAD }
                            ) {
                                updatedLayers = (listOf(
                                    LayoutLayer(
                                        id = LAYER_ID_BG_TOUCHPAD,
                                        name = "Touchpad Background",
                                        zOrder = -1000,
                                        defaultVisible = true,
                                        isLocked = false,
                                        isBackgroundTouchpadLayer = true
                                    )
                                ) + updatedLayers).sortedBy { it.zOrder }
                            }
                            current.copy(
                                controls = current.controls + newCtrl,
                                layers = updatedLayers
                            )
                        }
                        showLiveAddSheet = false
                    }
                )
            }
        }

        if (showLiveLayersSheet) {
            ModalBottomSheet(
                onDismissRequest = { showLiveLayersSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                LayoutLayersSheetContent(
                    profile = activeLiveDraft,
                    activeLayerId = liveEditActiveLayerId,
                    editorHiddenLayerIds = liveEditHiddenLayerIds,
                    onSelectActiveLayer = { liveEditActiveLayerId = it },
                    onToggleEditorVisibility = { layerId ->
                        val nextHidden = if (layerId in liveEditHiddenLayerIds) {
                            liveEditHiddenLayerIds - layerId
                        } else {
                            liveEditHiddenLayerIds + layerId
                        }
                        val nowHidden = layerId in nextHidden
                        liveEditHiddenLayerIds = nextHidden
                        mutateLiveDraft { current ->
                            current.copy(
                                layers = current.resolvedLayers().map { l ->
                                    if (l.id == layerId) l.copy(editorHidden = nowHidden) else l
                                }
                            )
                        }
                    },
                    onToggleDefaultVisible = { layerId ->
                        mutateLiveDraft { current ->
                            current.copy(
                                layers = current.resolvedLayers().map { l ->
                                    if (l.id == layerId) l.copy(defaultVisible = !l.defaultVisible) else l
                                }
                            )
                        }
                    },
                    onToggleLocked = { layerId ->
                        mutateLiveDraft { current ->
                            current.copy(
                                layers = current.resolvedLayers().map { l ->
                                    if (l.id == layerId) l.copy(isLocked = !l.isLocked) else l
                                }
                            )
                        }
                    },
                    onAddLayer = { name ->
                        val resolved = activeLiveDraft.resolvedLayers()
                        val nonBgLayers = resolved.filterNot { it.isBackgroundTouchpadLayer }
                        val nextZ = (nonBgLayers.maxOfOrNull { it.zOrder } ?: 0) + 1
                        val newLayer = LayoutLayer(
                            id = "layer_${java.util.UUID.randomUUID().toString().take(8)}",
                            name = name.trim().ifBlank { "Layer ${nonBgLayers.size + 1}" },
                            zOrder = nextZ,
                            defaultVisible = nonBgLayers.isEmpty(),
                            isLocked = false
                        )
                        mutateLiveDraft { current ->
                            current.copy(layers = (current.resolvedLayers() + newLayer).sortedBy { it.zOrder })
                        }
                        liveEditActiveLayerId = newLayer.id
                    },
                    onRenameLayer = { layerId, newName ->
                        val clean = newName.trim()
                        if (clean.isNotEmpty()) {
                            mutateLiveDraft { current ->
                                current.copy(
                                    layers = current.resolvedLayers().map { l ->
                                        if (l.id == layerId) l.copy(name = clean) else l
                                    }
                                )
                            }
                        }
                    },
                    onMoveLayer = { layerId, moveUp ->
                        mutateLiveDraft { current ->
                            val resolved = current.resolvedLayers().sortedBy { it.zOrder }
                            val bgLayers = resolved.filter { it.isBackgroundTouchpadLayer || it.id == LAYER_ID_BG_TOUCHPAD }
                            val movable = resolved.filterNot { it.isBackgroundTouchpadLayer || it.id == LAYER_ID_BG_TOUCHPAD }.toMutableList()
                            val idx = movable.indexOfFirst { it.id == layerId }
                            if (idx >= 0) {
                                val delta = if (moveUp) 1 else -1
                                val targetIdx = (idx + delta).coerceIn(0, movable.lastIndex)
                                if (targetIdx != idx) {
                                    val moved = movable.removeAt(idx)
                                    movable.add(targetIdx, moved)
                                }
                            }
                            val normalized = bgLayers.map { it.copy(zOrder = -1000, isBackgroundTouchpadLayer = true) } +
                                movable.mapIndexed { i, l -> l.copy(zOrder = i) }
                            current.copy(layers = normalized)
                        }
                    },
                    onDeleteLayer = { layerId ->
                        if (layerId != LAYER_ID_MAIN) {
                            mutateLiveDraft { current ->
                                val remaining = current.resolvedLayers().filterNot { it.id == layerId }
                                val fallback = remaining.firstOrNull { it.id == LAYER_ID_MAIN }?.id
                                    ?: remaining.firstOrNull()?.id
                                    ?: LAYER_ID_MAIN
                                current.copy(
                                    layers = remaining,
                                    controls = current.controls.map { c ->
                                        c.copy(
                                            layerId = if (c.layerId == layerId) fallback else c.layerId,
                                            layerToggleTargetId = if (c.layerToggleTargetId == layerId) null else c.layerToggleTargetId,
                                            layerToggleFallbackId = if (c.layerToggleFallbackId == layerId) null else c.layerToggleFallbackId
                                        )
                                    }
                                )
                            }
                            if (liveEditActiveLayerId == layerId) {
                                liveEditActiveLayerId = LAYER_ID_MAIN
                            }
                            liveEditHiddenLayerIds = liveEditHiddenLayerIds - layerId
                        }
                    },
                    onClose = { showLiveLayersSheet = false }
                )
            }
        }

        pendingDeleteLiveControl?.let { target ->
            val displayLabel = target.label.takeIf { it.isNotBlank() }
                ?: target.binding.commandTitle.ifBlank { target.controlType.displayName }
            ConfirmDeleteDialog(
                title = "Delete Control?",
                message = "Remove \"$displayLabel\" from this layout?",
                onConfirm = {
                    mutateLiveDraft(nextSelectedId = null) { current ->
                        current.copy(controls = current.controls.filterNot { it.id == target.id })
                    }
                    pendingDeleteLiveControl = null
                },
                onDismiss = { pendingDeleteLiveControl = null }
            )
        }

        if (showLiveRebindSheet && activeSelectedControl != null) {
            ModalBottomSheet(
                onDismissRequest = { showLiveRebindSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                val isCluster = activeSelectedControl.controlType == ControlType.ANALOG_STICK ||
                    activeSelectedControl.controlType == ControlType.DPAD_CLUSTER ||
                    activeSelectedControl.controlType == ControlType.WASD_CLUSTER ||
                    activeSelectedControl.controlType == ControlType.TOUCHPAD ||
                    activeSelectedControl.controlType == ControlType.INVISIBLE_TOUCHPAD
                CommandPickerSheetContent(
                    title = "Rebind '${activeSelectedControl.label}'",
                    includeClusters = isCluster,
                    onPick = { binding ->
                        val rebound = LayoutStudioHelper.rebindControl(activeSelectedControl, binding)
                        mutateLiveDraft(nextSelectedId = rebound.id) { current ->
                            current.copy(
                                controls = current.controls.map { c ->
                                    if (c.id == rebound.id) rebound else c
                                }
                            )
                        }
                        showLiveRebindSheet = false
                    }
                )
            }
        }

        if (showLiveInspectorSheet && activeSelectedControl != null) {
            ModalBottomSheet(
                onDismissRequest = { showLiveInspectorSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                ControlInspectorSheetContent(
                    control = activeSelectedControl,
                    availableLayers = activeLiveDraft.resolvedLayers(),
                    onChange = { updated ->
                        mutateLiveDraft(nextSelectedId = updated.id) { current ->
                            var layers = current.resolvedLayers()
                            if (updated.controlType == ControlType.INVISIBLE_TOUCHPAD &&
                                layers.none { it.id == LAYER_ID_BG_TOUCHPAD }
                            ) {
                                layers = (listOf(
                                    LayoutLayer(
                                        id = LAYER_ID_BG_TOUCHPAD,
                                        name = "Touchpad Background",
                                        zOrder = -1000,
                                        defaultVisible = true,
                                        isLocked = false,
                                        isBackgroundTouchpadLayer = true
                                    )
                                ) + layers).sortedBy { it.zOrder }
                            }
                            current.copy(
                                layers = layers,
                                controls = current.controls.map { c ->
                                    if (c.id == updated.id) updated else c
                                }
                            )
                        }
                    },
                    onPickCustomImage = { uri ->
                        val targetId = activeSelectedControl.id
                        scope.launch {
                            val result = ButtonImageCodec.encodeUriToBase64(context, uri)
                            result.onSuccess { encoded ->
                                mutateLiveDraft(nextSelectedId = targetId) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == targetId) c.copy(customImageBase64 = encoded) else c
                                        }
                                    )
                                }
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Unable to import image",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onPickCustomPressedImage = { uri ->
                        val targetId = activeSelectedControl.id
                        scope.launch {
                            val result = ButtonImageCodec.encodeUriToBase64(context, uri)
                            result.onSuccess { encoded ->
                                mutateLiveDraft(nextSelectedId = targetId) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == targetId) c.copy(customPressedImageBase64 = encoded) else c
                                        }
                                    )
                                }
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Unable to import pressed image",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onPickCustomBackground = { uri ->
                        val targetId = activeSelectedControl.id
                        val isAnalog = activeSelectedControl.controlType == ControlType.ANALOG_STICK
                        scope.launch {
                            ButtonImageCodec.encodeUriToBase64(
                                context = context,
                                uri = uri,
                                cropSquare = isAnalog,
                                maxDimPx = if (isAnalog) 192 else 144,
                                maxEncodedBytes = if (isAnalog) 38_000 else 32_000
                            ).onSuccess { encoded ->
                                mutateLiveDraft(nextSelectedId = targetId) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == targetId) {
                                                c.copy(customBackgroundBase64 = encoded, showBackground = true)
                                            } else {
                                                c
                                            }
                                        }
                                    )
                                }
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Unable to import background", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onPickCustomStroke = { uri ->
                        val targetId = activeSelectedControl.id
                        val isAnalog = activeSelectedControl.controlType == ControlType.ANALOG_STICK
                        scope.launch {
                            ButtonImageCodec.encodeUriToBase64(
                                context = context,
                                uri = uri,
                                cropSquare = false,
                                maxDimPx = if (isAnalog) 192 else 144,
                                maxEncodedBytes = if (isAnalog) 38_000 else 32_000
                            ).onSuccess { encoded ->
                                mutateLiveDraft(nextSelectedId = targetId) { current ->
                                    current.copy(
                                        controls = current.controls.map { c ->
                                            if (c.id == targetId) {
                                                c.copy(customStrokeBase64 = encoded, showStroke = true)
                                            } else {
                                                c
                                            }
                                        }
                                    )
                                }
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Unable to import stroke frame", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onNudge = { dx, dy ->
                        val nudged = LayoutStudioHelper.nudgeControl(activeSelectedControl, dx, dy)
                        mutateLiveDraft(nextSelectedId = nudged.id) { current ->
                            current.copy(
                                controls = current.controls.map { c ->
                                    if (c.id == nudged.id) nudged else c
                                }
                            )
                        }
                    },
                    onMirror = {
                        val mirrored = LayoutStudioHelper.mirrorControl(activeSelectedControl)
                        mutateLiveDraft(nextSelectedId = mirrored.id) { current ->
                            current.copy(
                                controls = current.controls.map { c ->
                                    if (c.id == mirrored.id) mirrored else c
                                }
                            )
                        }
                    },
                    onClose = { showLiveInspectorSheet = false },
                    onOpenMirrorRegionEditor = {
                        showLiveInspectorSheet = false
                        mirrorEditorControlId = activeSelectedControl.id
                    }
                )
            }
        }

        if (showLiveGridDialog) {
            AlertDialog(
                onDismissRequest = { showLiveGridDialog = false },
                title = { Text("Grid & Snapping") },
                text = {
                    GridSettingsContent(
                        gridSnapEnabled = snapToGrid,
                        gridDivisions = gridDivisions,
                        onGridSnapChange = { enabled ->
                            snapToGrid = enabled
                            onGridSnapChange(enabled)
                        },
                        onGridDivisionsChange = { divisions ->
                            gridDivisions = divisions
                            onGridDivisionsChange(divisions)
                        }
                    )
                },
                confirmButton = {
                    Button(onClick = { showLiveGridDialog = false }) {
                        Text("Done")
                    }
                }
            )
        }

        if (showLiveMetaDialog) {
            EditProfileMetaDialog(
                initialName = activeLiveDraft.name,
                initialGame = activeLiveDraft.gameTitle,
                initialGenre = activeLiveDraft.genre,
                onDismiss = { showLiveMetaDialog = false },
                onConfirm = { name, game, genre ->
                    mutateLiveDraft { current ->
                        current.copy(name = name, gameTitle = game, genre = genre)
                    }
                    showLiveMetaDialog = false
                }
            )
        }

        val liveMirrorTarget = remember(activeLiveDraft, mirrorEditorControlId) {
            mirrorEditorControlId?.let { id -> activeLiveDraft.controls.firstOrNull { it.id == id } }
        }
        if (liveMirrorTarget != null) {
            MirrorRegionEditorOverlay(
                control = liveMirrorTarget,
                initialConfig = liveMirrorTarget.mirrorConfig ?: ButtonMirrorConfig(enabled = true),
                onApply = { updatedMirror ->
                    mutateLiveDraft(nextSelectedId = liveMirrorTarget.id) { current ->
                        current.copy(
                            controls = current.controls.map { c ->
                                if (c.id == liveMirrorTarget.id) c.copy(mirrorConfig = updatedMirror) else c
                            }
                        )
                    }
                    mirrorEditorControlId = null
                },
                onDismiss = { mirrorEditorControlId = null },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun VirtualMouseCursorOverlay(
    cursor: VirtualMouseCursorState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val x = cursor.xPx.coerceIn(0f, size.width)
        val y = cursor.yPx.coerceIn(0f, size.height)
        val scale = 1.dp.toPx()

        if (cursor.leftPressed || cursor.rightPressed) {
            val ringColor = if (cursor.rightPressed) Color(0xFFFFB74D) else accentColor
            drawCircle(
                color = ringColor.copy(alpha = 0.28f),
                radius = 16f * scale,
                center = Offset(x, y)
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.85f),
                radius = 9f * scale,
                center = Offset(x, y),
                style = Stroke(width = 1.8f * scale)
            )
        }

        val pointerPath = Path().apply {
            moveTo(x, y)
            lineTo(x, y + 18f * scale)
            lineTo(x + 4.8f * scale, y + 13.6f * scale)
            lineTo(x + 8.4f * scale, y + 20.5f * scale)
            lineTo(x + 11.4f * scale, y + 19.0f * scale)
            lineTo(x + 7.8f * scale, y + 12.2f * scale)
            lineTo(x + 13.8f * scale, y + 12.0f * scale)
            close()
        }

        // Crisp dark outline + bright white interior (stays visible over light & dark scenes)
        drawPath(
            path = pointerPath,
            color = Color(0xFF0A0C14),
            style = Stroke(
                width = 2.6f * scale,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        drawPath(
            path = pointerPath,
            color = Color.White
        )
    }
}
