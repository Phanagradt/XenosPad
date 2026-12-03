package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.input.InputBridge
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

/**
 * Creator Touch Visualizer overlay for recording showcase & tutorial gameplay videos.
 * Renders crisp expanding neon finger ripples and a live floating keypress feed
 * whenever [InputBridge.touchVisualizerEnabled] is active.
 */
@Composable
fun CreatorTouchVisualizerOverlay(
    modifier: Modifier = Modifier
) {
    val enabled by InputBridge.touchVisualizerEnabled.collectAsState()
    if (!enabled) return

    val ripples by InputBridge.visualizerRipples.collectAsState()
    val pills by InputBridge.visualizerKeyPills.collectAsState()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(enabled, ripples.size, pills.size) {
        while (enabled && (ripples.isNotEmpty() || pills.isNotEmpty())) {
            nowMs = System.currentTimeMillis()
            delay(16L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("creator_touch_visualizer_overlay")
    ) {
        // Expanding finger touch ripples
        Canvas(modifier = Modifier.fillMaxSize()) {
            ripples.forEach { ripple ->
                val ageMs = (nowMs - ripple.timestampMs).coerceAtLeast(0L)
                if (ageMs < 620L) {
                    val progress = ageMs / 620f
                    val alpha = (1f - progress).coerceIn(0f, 1f)
                    val color = Color(ripple.accentHex)
                    val center = Offset(ripple.xPx, ripple.yPx)
                    val outerRadius = 18.dp.toPx() + progress * 44.dp.toPx()
                    val innerRadius = 10.dp.toPx() * (1f - progress * 0.6f)
                    drawCircle(
                        color = color.copy(alpha = alpha * 0.22f),
                        radius = outerRadius,
                        center = center
                    )
                    drawCircle(
                        color = color.copy(alpha = alpha * 0.92f),
                        radius = outerRadius,
                        center = center,
                        style = Stroke(width = (2.8f - progress * 1.6f).coerceAtLeast(1f).dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = alpha * 0.85f),
                        radius = innerRadius,
                        center = center
                    )
                }
            }
        }

        // Live floating keypress feed along top-center (safe for landscape video framing)
        val activePills = pills.filter { (nowMs - it.timestampMs) in 0L..2100L }
        if (activePills.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .testTag("creator_visualizer_key_feed"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                activePills.forEach { pill ->
                    val age = (nowMs - pill.timestampMs).coerceAtLeast(0L)
                    val fade = if (age > 1500L) (1f - (age - 1500L) / 600f).coerceIn(0f, 1f) else 1f
                    val accent = Color(pill.accentHex)
                    Box(
                        modifier = Modifier
                            .alpha(fade)
                            .background(Color(0xD6080D16), RoundedCornerShape(9.dp))
                            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(9.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = pill.label,
                            color = Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}
