package com.example.filter

import android.view.Surface
import com.example.model.FilterEngineMode
import com.example.model.GameFilterState
import com.example.model.GameFilterStyle
import com.example.model.ReshadeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GpuPerfStats(
    val fps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val compileTimeMs: Float = 0f,
    val activePassCount: Int = 0,
    val estimatedTaps: Int = 1,
    val cacheHits: Int = 0,
    val cacheSize: Int = 0,
    val performanceMode: Boolean = false,
    val engineMode: FilterEngineMode = FilterEngineMode.GEFORCE_FREESTYLE,
    val glRenderer: String = "OpenGL ES 2.0",
    val resolutionLabel: String = "1280x720",
    val activeTechniques: List<String> = emptyList()
)

/**
 * Zero-latency in-memory bridge connecting smooth 120Hz slider drags,
 * the OpenGL ES Freestyle / ReShade Shader Overlay, Web Play WebGL renderer,
 * and MediaProjection Live Capture.
 */
object GameFilterBridge {

    private val _liveFilterState = MutableStateFlow(GameFilterState.default())
    val liveFilterState: StateFlow<GameFilterState> = _liveFilterState.asStateFlow()

    private val _isGpuShaderActive = MutableStateFlow(false)
    val isGpuShaderActive: StateFlow<Boolean> = _isGpuShaderActive.asStateFlow()

    private val _gpuTargetSurface = MutableStateFlow<Surface?>(null)
    val gpuTargetSurface: StateFlow<Surface?> = _gpuTargetSurface.asStateFlow()

    private val _gpuContentSize = MutableStateFlow(1280 to 720)
    val gpuContentSize: StateFlow<Pair<Int, Int>> = _gpuContentSize.asStateFlow()

    private val _gpuPerfStats = MutableStateFlow(GpuPerfStats())
    val gpuPerfStats: StateFlow<GpuPerfStats> = _gpuPerfStats.asStateFlow()

    private val _reshadeReloadNonce = MutableStateFlow(0)
    val reshadeReloadNonce: StateFlow<Int> = _reshadeReloadNonce.asStateFlow()

    private val _reshadeLogs = MutableStateFlow(
        listOf(
            formatLogLine("INFO", "ReShade GLES 2.0FX Runtime initialized"),
            formatLogLine("INFO", "Dynamic specialized shader compiler ready (LRU cache = 10)")
        )
    )
    val reshadeLogs: StateFlow<List<String>> = _reshadeLogs.asStateFlow()

    fun syncFromPersisted(state: GameFilterState) {
        _liveFilterState.value = state
    }

    fun updateLiveStyle(style: GameFilterStyle) {
        val current = _liveFilterState.value
        _liveFilterState.value = current
            .withUpdatedStyle(style)
            .copy(
                engineMode = FilterEngineMode.GEFORCE_FREESTYLE,
                activeSlot = style.slot.coerceIn(1, 3)
            )
    }

    fun selectLiveSlot(slot: Int) {
        _liveFilterState.value = _liveFilterState.value.copy(
            engineMode = FilterEngineMode.GEFORCE_FREESTYLE,
            activeSlot = slot.coerceIn(0, 3)
        )
    }

    fun setEngineMode(mode: FilterEngineMode) {
        val prev = _liveFilterState.value
        if (prev.engineMode == mode) return
        _liveFilterState.value = prev.copy(engineMode = mode)
        appendReshadeLog("INFO", "Switched shader engine to ${mode.displayName}")
    }

    fun updateReshadeState(reshade: ReshadeState) {
        _liveFilterState.value = _liveFilterState.value.copy(
            engineMode = FilterEngineMode.RESHADE,
            reshade = reshade
        )
    }

    fun triggerReshadeReload() {
        _reshadeReloadNonce.value = _reshadeReloadNonce.value + 1
        appendReshadeLog("INFO", "Reloading active ReShade pipeline...")
    }

    fun publishGpuPerfStats(stats: GpuPerfStats) {
        _gpuPerfStats.value = stats
    }

    fun appendReshadeLog(level: String, message: String) {
        val entry = formatLogLine(level, message)
        val current = _reshadeLogs.value
        val next = if (current.size >= 80) current.drop(current.size - 79) + entry else current + entry
        _reshadeLogs.value = next
    }

    fun clearReshadeLogs() {
        _reshadeLogs.value = listOf(formatLogLine("INFO", "Log cleared"))
    }

    fun setGpuShaderActive(active: Boolean) {
        _isGpuShaderActive.value = active
        if (!active) {
            _gpuTargetSurface.value = null
        }
    }

    fun publishGpuTargetSurface(surface: Surface?, width: Int = 0, height: Int = 0) {
        if (width > 0 && height > 0) {
            _gpuContentSize.value = width to height
        }
        _gpuTargetSurface.value = surface
    }

    fun updateGpuContentSize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            _gpuContentSize.value = width to height
        }
    }

    private fun formatLogLine(level: String, message: String): String {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        return "$ts | $level | $message"
    }
}
