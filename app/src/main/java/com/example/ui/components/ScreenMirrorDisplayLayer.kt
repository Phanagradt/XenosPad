package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.ScreenMirrorBridge
import com.example.model.ButtonMirrorConfig
import com.example.model.CustomHitboxConfig
import com.example.model.HitboxShape
import com.example.model.VirtualControl
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.roundToInt

/**
 * Renders the live 30 FPS mirrored screen region inside the control's configured
 * Custom Display Area, clipped to the chosen Preset Shape or Pencil Freehand polygon.
 */
@Composable
fun ButtonMirrorFeedLayer(
    mirrorConfig: ButtonMirrorConfig,
    isEditMode: Boolean,
    accentColor: Color = Color(0xFFB388FF),
    modifier: Modifier = Modifier
) {
    val frame by ScreenMirrorBridge.latestFrame.collectAsState()

    Canvas(modifier = modifier.fillMaxSize()) {
        val dstLeft = (mirrorConfig.displayLeft.coerceIn(0f, 0.85f) * size.width)
        val dstTop = (mirrorConfig.displayTop.coerceIn(0f, 0.85f) * size.height)
        val dstWidth = (mirrorConfig.displayWidth.coerceIn(0.15f, 1f) * size.width)
            .coerceAtMost(size.width - dstLeft)
            .coerceAtLeast(4f)
        val dstHeight = (mirrorConfig.displayHeight.coerceIn(0.15f, 1f) * size.height)
            .coerceAtMost(size.height - dstTop)
            .coerceAtLeast(4f)

        val maskPath = ScreenMirrorBridge.buildMirrorMaskPath(
            shape = mirrorConfig.selectionShape,
            freehandPoints = mirrorConfig.freehandPoints,
            left = dstLeft,
            top = dstTop,
            width = dstWidth,
            height = dstHeight
        )

        val currentFrame = frame
        clipPath(maskPath) {
            if (currentFrame != null && currentFrame.width > 0 && currentFrame.height > 0) {
                val zoom = mirrorConfig.contentZoom.coerceIn(0.5f, 3.0f)
                val baseSrcW = (mirrorConfig.sourceWidth.coerceIn(0.03f, 1f) * currentFrame.width)
                val baseSrcH = (mirrorConfig.sourceHeight.coerceIn(0.03f, 1f) * currentFrame.height)
                val baseCenterX = (mirrorConfig.sourceLeft.coerceIn(0f, 0.97f) * currentFrame.width) + baseSrcW / 2f
                val baseCenterY = (mirrorConfig.sourceTop.coerceIn(0f, 0.97f) * currentFrame.height) + baseSrcH / 2f

                val zoomedW = (baseSrcW / zoom).coerceIn(4f, currentFrame.width.toFloat())
                val zoomedH = (baseSrcH / zoom).coerceIn(4f, currentFrame.height.toFloat())
                val srcX = (baseCenterX - zoomedW / 2f)
                    .coerceIn(0f, (currentFrame.width - zoomedW).coerceAtLeast(0f))
                    .roundToInt()
                val srcY = (baseCenterY - zoomedH / 2f)
                    .coerceIn(0f, (currentFrame.height - zoomedH).coerceAtLeast(0f))
                    .roundToInt()
                val srcW = zoomedW.roundToInt().coerceIn(2, (currentFrame.width - srcX).coerceAtLeast(2))
                val srcH = zoomedH.roundToInt().coerceIn(2, (currentFrame.height - srcY).coerceAtLeast(2))

                drawImage(
                    image = currentFrame.imageBitmap,
                    srcOffset = IntOffset(srcX, srcY),
                    srcSize = IntSize(srcW, srcH),
                    dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
                    dstSize = IntSize(dstWidth.roundToInt().coerceAtLeast(2), dstHeight.roundToInt().coerceAtLeast(2)),
                    alpha = mirrorConfig.mirrorOpacity.coerceIn(0.15f, 1.0f)
                )
            } else {
                // Tactical translucent preview grid when no live frame is streaming yet (e.g., Layout Studio)
                drawRect(
                    color = Color(0xFF0E1525).copy(alpha = 0.72f * mirrorConfig.mirrorOpacity),
                    topLeft = Offset(dstLeft, dstTop),
                    size = androidx.compose.ui.geometry.Size(dstWidth, dstHeight)
                )
                val gridSteps = 3
                val gridColor = accentColor.copy(alpha = 0.22f)
                for (i in 1 until gridSteps) {
                    val gx = dstLeft + (dstWidth / gridSteps) * i
                    val gy = dstTop + (dstHeight / gridSteps) * i
                    drawLine(gridColor, Offset(gx, dstTop), Offset(gx, dstTop + dstHeight), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(dstLeft, gy), Offset(dstLeft + dstWidth, gy), strokeWidth = 1.dp.toPx())
                }
            }
        }

        // Subtle mask outline when editing or when custom display area is inset
        if (isEditMode) {
            drawPath(
                path = maskPath,
                color = accentColor.copy(alpha = 0.85f),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                )
            )
        }
    }
}

/**
 * Standalone Display-Only Screen Mirror widget (`ControlType.SCREEN_MIRROR`).
 * Displays a live 30 FPS mirrored region of the screen anywhere on the layout without
 * consuming gameplay touches in live play mode.
 */
@Composable
fun StandaloneMirrorSurface(
    control: VirtualControl,
    accentColor: Color,
    isEditMode: Boolean,
    isSelected: Boolean
) {
    val mirror = control.mirrorConfig ?: ButtonMirrorConfig(enabled = true)
    val frame by ScreenMirrorBridge.latestFrame.collectAsState()
    val resolvedBgColor = control.customBackgroundColorHex?.let { Color(it) } ?: Color(0xFF0A101B)
    val resolvedStrokeColor = control.customStrokeColorHex?.let { Color(it) } ?: accentColor
    val cornerShape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (control.showBackground && !mirror.hideUnderlyingVisuals) {
                    Modifier.background(resolvedBgColor.copy(alpha = 0.55f), cornerShape)
                } else {
                    Modifier
                }
            )
            .then(
                if (control.showStroke || isEditMode) {
                    Modifier.border(
                        width = if (isSelected) 2.dp else control.strokeWidthDp.coerceIn(0.8f, 5f).dp,
                        color = if (isSelected) Color(0xFF8CE000) else resolvedStrokeColor.copy(alpha = 0.78f),
                        shape = cornerShape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        ButtonMirrorFeedLayer(
            mirrorConfig = mirror.copy(enabled = true),
            isEditMode = isEditMode,
            accentColor = accentColor,
            modifier = Modifier.fillMaxSize()
        )

        if (frame == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CropFree,
                    contentDescription = "Screen Mirror Display",
                    tint = accentColor.copy(alpha = 0.90f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = control.label.ifBlank { "MIRROR" },
                    color = Color.White,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (isEditMode) {
                    val activeMirrorFps by ScreenMirrorBridge.targetFps.collectAsState()
                    Text(
                        text = "${mirror.selectionShape.displayName} • ${activeMirrorFps} FPS",
                        color = Color(0xFFB388FF),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        } else if (control.label.isNotBlank() && !mirror.hideUnderlyingVisuals) {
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
                    .padding(bottom = 3.dp)
                    .background(Color(0x99080C12), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
    }
}

/**
 * Renders the dashed tactical amber custom hitbox preview outline in Edit Mode so users can see
 * the exact touch boundary relative to the unchanged visual button.
 */
@Composable
fun CustomHitboxEditOverlay(
    hitboxConfig: CustomHitboxConfig,
    visualShape: com.example.model.ControlShape,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = if (isSelected) Color(0xFFFFB300) else Color(0xFF00E5FF)
    Canvas(modifier = modifier.fillMaxSize()) {
        val useCircle = when (hitboxConfig.shape) {
            HitboxShape.CIRCLE -> true
            HitboxShape.RECTANGLE -> false
            HitboxShape.MATCH_VISUAL -> visualShape == com.example.model.ControlShape.CIRCLE ||
                visualShape == com.example.model.ControlShape.RING
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        val stroke = Stroke(width = if (isSelected) 2.dp.toPx() else 1.4.dp.toPx(), pathEffect = dash)
        val fillColor = accent.copy(alpha = if (isSelected) 0.14f else 0.07f)
        val strokeColor = accent.copy(alpha = if (isSelected) 0.95f else 0.65f)

        if (useCircle) {
            drawOval(color = fillColor)
            drawOval(color = strokeColor, style = stroke)
        } else {
            val cr = androidx.compose.ui.geometry.CornerRadius(10.dp.toPx(), 10.dp.toPx())
            drawRoundRect(color = fillColor, cornerRadius = cr)
            drawRoundRect(color = strokeColor, cornerRadius = cr, style = stroke)
        }
    }
}
