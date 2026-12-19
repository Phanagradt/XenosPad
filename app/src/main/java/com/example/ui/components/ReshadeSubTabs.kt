package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.filter.GpuPerfStats
import com.example.model.ReshadeHudCorner
import com.example.model.ReshadeState
import com.example.model.ReshadeUiStyle
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Maps a ReShade OSD HUD corner setting to a Compose [Alignment] inside any Box. */
fun ReshadeHudCorner.toBoxAlignment(): Alignment = when (this) {
    ReshadeHudCorner.TOP_RIGHT -> Alignment.TopEnd
    ReshadeHudCorner.TOP_LEFT -> Alignment.TopStart
    ReshadeHudCorner.BOTTOM_RIGHT -> Alignment.BottomEnd
    ReshadeHudCorner.BOTTOM_LEFT -> Alignment.BottomStart
}

/**
 * Authentic ReShade monospace live OSD HUD:
 * supports Clock (`HH:mm:ss`), FPS (`58 fps`), Frame Time (`17.36 ms`),
 * `BYPASSED` notice when global effects are toggled off, and `PERF MODE` badge.
 */
@Composable
fun ReshadeLiveFpsHud(
    stats: GpuPerfStats,
    showFps: Boolean,
    showFrameTime: Boolean,
    showClock: Boolean = false,
    effectsEnabled: Boolean = true,
    hudCorner: ReshadeHudCorner = ReshadeHudCorner.TOP_RIGHT,
    modifier: Modifier = Modifier
) {
    if (!showFps && !showFrameTime && !showClock && effectsEnabled) return

    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(showClock) {
        if (!showClock) return@LaunchedEffect
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
        while (true) {
            clockText = fmt.format(Date())
            delay(1000L)
        }
    }

    val fpsText = "${stats.fps.roundToInt().coerceAtLeast(1)} fps"
    val msText = String.format(Locale.US, "%.2f ms", stats.frameTimeMs.coerceAtLeast(0.1f))
    val horizontalAlign = when (hudCorner) {
        ReshadeHudCorner.TOP_LEFT, ReshadeHudCorner.BOTTOM_LEFT -> Alignment.Start
        else -> Alignment.End
    }

    Column(
        modifier = modifier
            .background(Color(0xA6080A0D), RoundedCornerShape(4.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag("reshade_live_fps_hud"),
        horizontalAlignment = horizontalAlign
    ) {
        if (showClock && clockText.isNotEmpty()) {
            Text(
                text = clockText,
                color = Color(0xFFBBD0EE),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 12.sp
            )
        }
        if (showFps) {
            Text(
                text = fpsText,
                color = Color(0xFFF2F6FC),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 13.sp
            )
        }
        if (showFrameTime) {
            Text(
                text = msText,
                color = Color(0xFFD2DCEB),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp
            )
        }
        if (!effectsEnabled) {
            Text(
                text = "FX BYPASSED",
                color = Color(0xFFE5B44B),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 11.sp
            )
        } else if (stats.performanceMode) {
            Text(
                text = "PERF MODE",
                color = Color(0xFF5AD27D),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 11.sp
            )
        }
    }
}

@Composable
internal fun ReshadeSettingsTabContent(
    reshade: ReshadeState,
    palette: ReshadeImGuiPalette,
    isGpuShaderActive: Boolean,
    onToggleGpuShader: (() -> Unit)?,
    onUpdateReshade: (ReshadeState) -> Unit,
    onOpenImportExportIni: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onToggleGpuShader != null) {
            Surface(
                color = if (isGpuShaderActive) Color(0xFF15291E) else palette.paneBg,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isGpuShaderActive) palette.perfGreen else palette.border,
                        RoundedCornerShape(6.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = if (isGpuShaderActive) palette.perfGreen else palette.blueActive,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGpuShaderActive) "Live GLES 2.0 Overlay Active" else "Live GLES 2.0 Overlay",
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Run ReShade shaders over external games via MediaProjection",
                            color = palette.textSecondary,
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        )
                    }
                    Button(
                        onClick = onToggleGpuShader,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isGpuShaderActive) palette.errorRed else palette.blueAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("reshade_gpu_overlay_toggle")
                    ) {
                        Text(if (isGpuShaderActive) "Stop" else "Enable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Authentic .ini File Import / Export Banner
        Surface(
            color = palette.blueDim,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .border(1.dp, palette.blueAccent, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenImportExportIni)
                .testTag("reshade_open_ini_codec_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Import / Export Desktop ReShade .ini File",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // General ReShade Pipeline & Comparison Settings
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Compare, contentDescription = null, tint = palette.blueActive, modifier = Modifier.size(15.dp))
                    Text(
                        text = "General & Preset Transitions",
                        color = palette.blueActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                ReshadeCheckRow(
                    label = "Effects Enabled (Global ReShade Bypass)",
                    checked = reshade.effectsEnabled,
                    onCheckedChange = { onUpdateReshade(reshade.copy(effectsEnabled = it)) },
                    palette = palette,
                    testTag = "reshade_setting_effects_enabled"
                )
                ReshadeCheckRow(
                    label = "Before / After Split-Screen Comparison",
                    checked = reshade.splitCompareEnabled,
                    onCheckedChange = { onUpdateReshade(reshade.copy(splitCompareEnabled = it)) },
                    palette = palette,
                    testTag = "reshade_setting_split_compare"
                )
                ReshadeCheckRow(
                    label = "Performance Mode (constant-fold GLSL)",
                    checked = reshade.performanceMode,
                    onCheckedChange = { onUpdateReshade(reshade.copy(performanceMode = it)) },
                    palette = palette,
                    testTag = "reshade_setting_perf_mode"
                )

                Text(
                    text = "Preset Transition Duration",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Instant", 250 to "250ms", 500 to "500ms", 1000 to "1.0s").forEach { (ms, label) ->
                        val selected = reshade.presetTransitionMs == ms
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) palette.blueAccent else palette.inputBg)
                                .border(
                                    1.dp,
                                    if (selected) palette.blueActive else palette.borderMuted,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { onUpdateReshade(reshade.copy(presetTransitionMs = ms)) }
                                .testTag("reshade_transition_$ms"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else palette.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // HUD Overlay Statistics & Clock
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "OSD Counters & HUD Position",
                    color = palette.blueActive,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                ReshadeCheckRow(
                    label = "Show FPS counter",
                    checked = reshade.showFpsHud,
                    onCheckedChange = { onUpdateReshade(reshade.copy(showFpsHud = it)) },
                    palette = palette,
                    testTag = "reshade_setting_show_fps"
                )
                ReshadeCheckRow(
                    label = "Show Frame Time (ms)",
                    checked = reshade.showFrameTimeHud,
                    onCheckedChange = { onUpdateReshade(reshade.copy(showFrameTimeHud = it)) },
                    palette = palette,
                    testTag = "reshade_setting_show_frametime"
                )
                ReshadeCheckRow(
                    label = "Show Clock (HH:mm:ss)",
                    checked = reshade.showClockHud,
                    onCheckedChange = { onUpdateReshade(reshade.copy(showClockHud = it)) },
                    palette = palette,
                    testTag = "reshade_setting_show_clock"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ReshadeHudCorner.entries.forEach { corner ->
                        val selected = reshade.hudCorner == corner
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) palette.blueAccent else palette.inputBg)
                                .border(
                                    1.dp,
                                    if (selected) palette.blueActive else palette.borderMuted,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { onUpdateReshade(reshade.copy(hudCorner = corner)) }
                                .testTag("reshade_hud_corner_${corner.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (corner) {
                                    ReshadeHudCorner.TOP_LEFT -> "TL"
                                    ReshadeHudCorner.TOP_RIGHT -> "TR"
                                    ReshadeHudCorner.BOTTOM_LEFT -> "BL"
                                    ReshadeHudCorner.BOTTOM_RIGHT -> "BR"
                                },
                                color = if (selected) Color.White else palette.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // ReShade UI Style Theme Selector (like desktop ReShade Settings -> Style)
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = palette.blueActive, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Overlay Style Theme",
                        color = palette.blueActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReshadeUiStyle.entries.forEach { style ->
                        val selected = reshade.uiStyle == style
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) palette.blueAccent else palette.inputBg)
                                .border(
                                    1.dp,
                                    if (selected) palette.blueActive else palette.borderMuted,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { onUpdateReshade(reshade.copy(uiStyle = style)) }
                                .testTag("reshade_ui_style_${style.name.lowercase()}")
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.label,
                                color = if (selected) Color.White else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Render Resolution Scale for extra mobile FPS
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shader Render Scale",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(reshade.resolutionScale * 100f).roundToInt()}%",
                        color = palette.blueActive,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Lower scale cuts pixel fillrate for higher FPS on multi-pass shaders (Bloom, HDR, FXAA).",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.50f to "50%", 0.75f to "75%", 0.85f to "85%", 1.00f to "100%").forEach { (scale, label) ->
                        val selected = abs(reshade.resolutionScale - scale) < 0.04f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (selected) palette.blueAccent else palette.inputBg)
                                .border(
                                    1.dp,
                                    if (selected) palette.blueActive else palette.borderMuted,
                                    RoundedCornerShape(4.dp)
                                )
                                .clickable { onUpdateReshade(reshade.copy(resolutionScale = scale)) }
                                .testTag("reshade_scale_${(scale * 100).roundToInt()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else palette.textSecondary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReshadeStatisticsTabContent(
    reshade: ReshadeState,
    palette: ReshadeImGuiPalette,
    stats: GpuPerfStats
) {
    val activeSpecs = reshade.activePreset.activeOrderedSpecs()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = palette.blueActive,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "GPU Runtime Telemetry",
                        color = palette.blueActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatRow("Active Preset", reshade.activePreset.name, palette)
                StatRow("Effects Status", if (reshade.effectsEnabled) "Enabled (${activeSpecs.size} active)" else "Bypassed (Passthrough)", palette)
                StatRow("GPU Renderer", stats.glRenderer, palette)
                StatRow("Frame Rate", "${stats.fps.roundToInt().coerceAtLeast(1)} fps (${String.format(Locale.US, "%.2f", stats.frameTimeMs)} ms)", palette)
                StatRow("Resolution", "${stats.resolutionLabel} (${(reshade.resolutionScale * 100).roundToInt()}%)", palette)
                StatRow("Shader Compile Time", "${String.format(Locale.US, "%.2f", stats.compileTimeMs)} ms", palette)
                StatRow("Program Cache", "${stats.cacheSize}/10 cached • ${stats.cacheHits} hit(s)", palette)
                StatRow("Pipeline Mode", if (reshade.performanceMode) "Performance (Constant-Folded)" else "Configuration (Live Uniforms)", palette)
                StatRow("Texture Taps / Pixel", "${stats.estimatedTaps} tap(s)", palette)
            }
        }

        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Active Execution Chain (${activeSpecs.size} pass${if (activeSpecs.size == 1) "" else "es"})",
                    color = palette.blueActive,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!reshade.effectsEnabled) {
                    Text(
                        text = "Global Effects Bypass is ON — shaders are skipped at zero GPU cost.",
                        color = palette.warnAmber,
                        fontSize = 11.sp
                    )
                } else if (activeSpecs.isEmpty()) {
                    Text(
                        text = "No active techniques — pure zero-overhead passthrough shader.",
                        color = palette.textSecondary,
                        fontSize = 11.sp
                    )
                } else {
                    activeSpecs.forEachIndexed { idx, spec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.inputBg, RoundedCornerShape(4.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. ${spec.displayTitle}",
                                color = palette.textPrimary,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${spec.cost.label} (${spec.cost.estimatedTaps}t)",
                                color = when {
                                    spec.cost.estimatedTaps == 0 -> palette.perfGreen
                                    spec.cost.estimatedTaps <= 4 -> palette.warnAmber
                                    else -> palette.errorRed
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReshadeLogTabContent(
    logs: List<String>,
    palette: ReshadeImGuiPalette,
    onClearLogs: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Shader Compiler & Preset Log (${logs.size})",
                color = palette.blueActive,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Surface(
                color = palette.blueDim,
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onClearLogs)
                    .testTag("reshade_clear_log_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear Log",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("Clear", color = palette.textPrimary, fontSize = 11.sp)
                }
            }
        }
        Surface(
            color = palette.paneBg,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                logs.takeLast(28).reversed().forEach { line ->
                    val col = when {
                        "| ERROR |" in line -> palette.errorRed
                        "| WARN |" in line -> palette.warnAmber
                        else -> palette.textSecondary
                    }
                    Text(
                        text = line,
                        color = col,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReshadeAboutTabContent(palette: ReshadeImGuiPalette) {
    Surface(
        color = palette.paneBg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.borderMuted, RoundedCornerShape(6.dp))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "ReShade FX • OpenGL ES 2.0 / WebGL Pipeline",
                color = palette.blueActive,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
            Text(
                text = "Import real community ReShade .ini presets (Nexus Mods, SweetFX, qUINT, Standard Effects) directly from your device storage or clipboard. Active .fx techniques execute strictly top-to-bottom.",
                color = palette.textPrimary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
            Text(
                text = "Compatible Community Shaders (26 Built-In + 60+ Aliases):\n• Anti-Aliasing: FXAA.fx (SMAA/CMAA2 alias)\n• Sharpening: CAS.fx (FidelityFX/qUINT_sharp/AdaptiveSharpen), LumaSharpen.fx\n• Lighting: FakeHDR.fx, Clarity.fx, qUINT_bloom.fx (MagicBloom/AmbientLight)\n• Grading: LiftGammaGain.fx, Levels.fx, Curves.fx, Tonemap.fx (FilmicPass/Lightroom), Technicolor2.fx, DPX.fx, ColorMatrix.fx, Vibrance.fx, Colourfulness.fx, Monochrome.fx, Sepia.fx, Daltonize.fx\n• Lens & FX: ChromaticAberration.fx, Cartoon.fx, ASCII.fx, CRTGeom.fx, FilmGrain.fx, Vignette.fx, Border.fx, Splitscreen.fx",
                color = palette.textSecondary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
            Text(
                text = "Tip: Use Before/After split-screen to compare against vanilla frames, and turn on Performance Mode to constant-fold uniforms into GLSL literals for peak FPS.",
                color = palette.perfGreen,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
internal fun ReshadeCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: ReshadeImGuiPalette,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.blueAccent,
                uncheckedColor = palette.border,
                checkmarkColor = Color.White
            )
        )
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun StatRow(label: String, value: String, palette: ReshadeImGuiPalette) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = palette.textPrimary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
