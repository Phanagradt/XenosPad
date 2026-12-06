package com.example.capture

import android.graphics.Bitmap
import android.media.Image
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.ButtonMirrorConfig
import com.example.model.ControlShape
import com.example.model.CustomHitboxConfig
import com.example.model.HitboxShape
import com.example.model.MirrorSelectionShape
import com.example.model.NormalizedPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Snapshot of the latest live captured screen frame shared across all active mirrored buttons
 * and standalone Screen Mirror displays at 30 FPS.
 */
data class MirrorFrameSnapshot(
    val imageBitmap: ImageBitmap,
    val width: Int,
    val height: Int,
    val version: Long
)

data class MirrorSourceBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

data class HitboxUnionLayout(
    val unionWidthPx: Float,
    val unionHeightPx: Float,
    val unionShiftFromVisualLeftPx: Float,
    val unionShiftFromVisualTopPx: Float,
    val visualLeftInUnionPx: Float,
    val visualTopInUnionPx: Float,
    val visualWidthPx: Float,
    val visualHeightPx: Float,
    val hitboxLeftInUnionPx: Float,
    val hitboxTopInUnionPx: Float,
    val hitboxWidthPx: Float,
    val hitboxHeightPx: Float,
    val isCustomActive: Boolean
)

/**
 * Shared 30 FPS live screen frame hub + pure geometry helpers for Button Mirror masks and
 * independent Custom Button Hitboxes.
 */
object ScreenMirrorBridge {

    const val DEFAULT_FPS: Int = 30
    const val MIN_FPS: Int = 5
    const val MAX_FPS: Int = 60
    val AVAILABLE_FPS_OPTIONS: List<Int> = listOf(10, 15, 20, 30, 45, 60)

    private val _targetFps = MutableStateFlow(DEFAULT_FPS)
    val targetFps: StateFlow<Int> = _targetFps.asStateFlow()

    fun setTargetFps(fps: Int) {
        _targetFps.value = fps.coerceIn(MIN_FPS, MAX_FPS)
    }

    fun frameIntervalMs(): Long = (1000L / _targetFps.value.coerceIn(MIN_FPS, MAX_FPS)).coerceAtLeast(16L)

    private val frameVersionGen = AtomicLong(1L)
    private val bufferLock = Any()
    private var backBufferA: Bitmap? = null
    private var backBufferB: Bitmap? = null
    private var useBufferA: Boolean = true

    private val _latestFrame = MutableStateFlow<MirrorFrameSnapshot?>(null)
    val latestFrame: StateFlow<MirrorFrameSnapshot?> = _latestFrame.asStateFlow()

    private val _isMirrorCaptureActive = MutableStateFlow(false)
    val isMirrorCaptureActive: StateFlow<Boolean> = _isMirrorCaptureActive.asStateFlow()

    private val _isOverlayProjectionActive = MutableStateFlow(false)
    val isOverlayProjectionActive: StateFlow<Boolean> = _isOverlayProjectionActive.asStateFlow()

    fun setMirrorCaptureActive(active: Boolean) {
        _isMirrorCaptureActive.value = active
        if (!active) {
            _latestFrame.value = null
        }
    }

    fun setOverlayProjectionActive(active: Boolean) {
        _isOverlayProjectionActive.value = active
        if (active) {
            _isMirrorCaptureActive.value = true
        }
    }

    /**
     * Acquires a reusable ARGB_8888 destination bitmap (double-buffered so the currently rendered
     * frame in Compose is never overwritten mid-draw).
     */
    fun acquireReusableBitmap(width: Int, height: Int): Bitmap {
        val safeW = width.coerceAtLeast(16)
        val safeH = height.coerceAtLeast(16)
        synchronized(bufferLock) {
            val target = if (useBufferA) backBufferA else backBufferB
            val valid = if (target != null && !target.isRecycled && target.width == safeW && target.height == safeH) {
                target
            } else {
                Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888).also { fresh ->
                    if (useBufferA) backBufferA = fresh else backBufferB = fresh
                }
            }
            useBufferA = !useBufferA
            return valid
        }
    }

    /**
     * Publishes a completed Android Bitmap (ideally acquired via [acquireReusableBitmap])
     * to all active mirror displays.
     */
    fun publishBitmap(bitmap: Bitmap) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return
        val version = frameVersionGen.getAndIncrement()
        _latestFrame.value = MirrorFrameSnapshot(
            imageBitmap = bitmap.asImageBitmap(),
            width = bitmap.width,
            height = bitmap.height,
            version = version
        )
        if (!_isMirrorCaptureActive.value) {
            _isMirrorCaptureActive.value = true
        }
    }

    /**
     * Copies an RGBA_8888 MediaProjection [Image] into a double-buffered reusable Bitmap and
     * publishes it to [latestFrame].
     */
    fun publishFromImageReader(image: Image): Boolean {
        val plane = image.planes.firstOrNull() ?: return false
        val buffer = plane.buffer ?: return false
        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return false

        val pixelStride = plane.pixelStride.coerceAtLeast(4)
        val rowStride = plane.rowStride
        val rowPadding = (rowStride - pixelStride * width).coerceAtLeast(0)
        val paddedWidth = width + rowPadding / pixelStride

        return runCatching {
            val temp = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
            buffer.rewind()
            temp.copyPixelsFromBuffer(buffer)
            if (paddedWidth == width) {
                val dest = acquireReusableBitmap(width, height)
                val canvas = android.graphics.Canvas(dest)
                canvas.drawBitmap(temp, 0f, 0f, null)
                temp.recycle()
                publishBitmap(dest)
            } else {
                val dest = acquireReusableBitmap(width, height)
                val canvas = android.graphics.Canvas(dest)
                canvas.drawBitmap(
                    temp,
                    android.graphics.Rect(0, 0, width, height),
                    android.graphics.Rect(0, 0, width, height),
                    null
                )
                temp.recycle()
                publishBitmap(dest)
            }
            true
        }.getOrDefault(false)
    }

    fun clearFrames() {
        _latestFrame.value = null
        _isMirrorCaptureActive.value = false
    }

    /**
     * Simplifies a raw normalized screen stroke from the Pencil tool into a compact closed mask
     * normalized relative to its tight bounding box, so the user can move & resize their
     * freehand-drawn selection just like a preset shape.
     */
    fun normalizeFreehandStroke(
        rawScreenPoints: List<NormalizedPoint>,
        minStep: Float = 0.012f,
        maxVertices: Int = 56
    ): Pair<MirrorSourceBounds, List<NormalizedPoint>>? {
        if (rawScreenPoints.size < 3) return null
        val filtered = ArrayList<NormalizedPoint>(rawScreenPoints.size)
        rawScreenPoints.forEach { pt ->
            val clamped = NormalizedPoint(pt.x.coerceIn(0f, 1f), pt.y.coerceIn(0f, 1f))
            val last = filtered.lastOrNull()
            if (last == null || hypot(clamped.x - last.x, clamped.y - last.y) >= minStep) {
                filtered += clamped
            }
        }
        if (filtered.size < 3) return null

        val decimated = if (filtered.size > maxVertices) {
            val step = filtered.size.toFloat() / maxVertices.toFloat()
            List(maxVertices) { i ->
                filtered[(i * step).toInt().coerceIn(0, filtered.lastIndex)]
            }
        } else {
            filtered
        }

        val minX = decimated.minOf { it.x }
        val maxX = decimated.maxOf { it.x }
        val minY = decimated.minOf { it.y }
        val maxY = decimated.maxOf { it.y }
        val rawW = (maxX - minX).coerceAtLeast(0.03f)
        val rawH = (maxY - minY).coerceAtLeast(0.03f)

        val bounds = MirrorSourceBounds(
            left = minX.coerceIn(0f, (1f - rawW).coerceAtLeast(0f)),
            top = minY.coerceIn(0f, (1f - rawH).coerceAtLeast(0f)),
            width = rawW.coerceIn(0.03f, 1f),
            height = rawH.coerceIn(0.03f, 1f)
        )
        val localPoints = decimated.map { pt ->
            NormalizedPoint(
                x = ((pt.x - bounds.left) / bounds.width).coerceIn(0f, 1f),
                y = ((pt.y - bounds.top) / bounds.height).coerceIn(0f, 1f)
            )
        }
        return bounds to localPoints
    }

    /**
     * Builds the vector clip/outline [Path] for any preset mirror selection shape or freehand
     * Pencil polygon within the target rectangle `(left, top, width, height)`.
     */
    fun buildMirrorMaskPath(
        shape: MirrorSelectionShape,
        freehandPoints: List<NormalizedPoint>,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ): Path {
        val safeW = width.coerceAtLeast(1f)
        val safeH = height.coerceAtLeast(1f)
        val path = Path()
        when (shape) {
            MirrorSelectionShape.RECTANGLE -> {
                path.addRect(Rect(left, top, left + safeW, top + safeH))
            }
            MirrorSelectionShape.ROUNDED_RECT -> {
                val r = (minOf(safeW, safeH) * 0.22f).coerceAtLeast(4f)
                path.addRoundRect(
                    RoundRect(
                        left = left,
                        top = top,
                        right = left + safeW,
                        bottom = top + safeH,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }
            MirrorSelectionShape.CIRCLE -> {
                path.addOval(Rect(left, top, left + safeW, top + safeH))
            }
            MirrorSelectionShape.DIAMOND -> {
                val cx = left + safeW / 2f
                val cy = top + safeH / 2f
                path.moveTo(cx, top)
                path.lineTo(left + safeW, cy)
                path.lineTo(cx, top + safeH)
                path.lineTo(left, cy)
                path.close()
            }
            MirrorSelectionShape.HEXAGON -> {
                val cx = left + safeW / 2f
                val cy = top + safeH / 2f
                val rx = safeW / 2f
                val ry = safeH / 2f
                for (i in 0 until 6) {
                    val angle = Math.toRadians((60 * i - 30).toDouble())
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }
            MirrorSelectionShape.FREEHAND_POLYGON -> {
                if (freehandPoints.size >= 3) {
                    freehandPoints.forEachIndexed { idx, pt ->
                        val px = left + pt.x.coerceIn(0f, 1f) * safeW
                        val py = top + pt.y.coerceIn(0f, 1f) * safeH
                        if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                } else {
                    path.addRect(Rect(left, top, left + safeW, top + safeH))
                }
            }
        }
        return path
    }

    /**
     * Computes the exact union layout combining a control's unchanged visual box and its
     * optional independent custom hitbox (widthScale, heightScale, offsetXDp, offsetYDp).
     * The visual button's screen coordinates stay 100% identical regardless of hitbox edits.
     */
    fun computeHitboxUnionLayout(
        visualWidthPx: Float,
        visualHeightPx: Float,
        hitbox: CustomHitboxConfig?,
        density: Float
    ): HitboxUnionLayout {
        val safeVW = visualWidthPx.coerceAtLeast(1f)
        val safeVH = visualHeightPx.coerceAtLeast(1f)
        if (hitbox == null || !hitbox.enabled) {
            return HitboxUnionLayout(
                unionWidthPx = safeVW,
                unionHeightPx = safeVH,
                unionShiftFromVisualLeftPx = 0f,
                unionShiftFromVisualTopPx = 0f,
                visualLeftInUnionPx = 0f,
                visualTopInUnionPx = 0f,
                visualWidthPx = safeVW,
                visualHeightPx = safeVH,
                hitboxLeftInUnionPx = 0f,
                hitboxTopInUnionPx = 0f,
                hitboxWidthPx = safeVW,
                hitboxHeightPx = safeVH,
                isCustomActive = false
            )
        }

        val hbW = (safeVW * hitbox.widthScale.coerceIn(0.35f, 2.50f)).coerceAtLeast(16f)
        val hbH = (safeVH * hitbox.heightScale.coerceIn(0.35f, 2.50f)).coerceAtLeast(16f)
        val offsetXPx = hitbox.offsetXDp.coerceIn(-60f, 60f) * density
        val offsetYPx = hitbox.offsetYDp.coerceIn(-60f, 60f) * density

        // Hitbox rect in visual-local coordinates (where visual rect is [0..safeVW, 0..safeVH])
        val hbCenterX = safeVW / 2f + offsetXPx
        val hbCenterY = safeVH / 2f + offsetYPx
        val hbLeftRel = hbCenterX - hbW / 2f
        val hbTopRel = hbCenterY - hbH / 2f
        val hbRightRel = hbCenterX + hbW / 2f
        val hbBottomRel = hbCenterY + hbH / 2f

        val unionLeftRel = minOf(0f, hbLeftRel)
        val unionTopRel = minOf(0f, hbTopRel)
        val unionRightRel = maxOf(safeVW, hbRightRel)
        val unionBottomRel = maxOf(safeVH, hbBottomRel)

        return HitboxUnionLayout(
            unionWidthPx = (unionRightRel - unionLeftRel).coerceAtLeast(safeVW),
            unionHeightPx = (unionBottomRel - unionTopRel).coerceAtLeast(safeVH),
            unionShiftFromVisualLeftPx = unionLeftRel,
            unionShiftFromVisualTopPx = unionTopRel,
            visualLeftInUnionPx = -unionLeftRel,
            visualTopInUnionPx = -unionTopRel,
            visualWidthPx = safeVW,
            visualHeightPx = safeVH,
            hitboxLeftInUnionPx = hbLeftRel - unionLeftRel,
            hitboxTopInUnionPx = hbTopRel - unionTopRel,
            hitboxWidthPx = hbW,
            hitboxHeightPx = hbH,
            isCustomActive = true
        )
    }

    /**
     * Exact geometric hit test against the custom hitbox (rect or ellipse/circle).
     * Coordinates `(xPx, yPx)` are in the hitbox's own local `[0..hitboxWidthPx, 0..hitboxHeightPx]` space.
     */
    fun isPointInsideHitbox(
        localX: Float,
        localY: Float,
        hitboxWidthPx: Float,
        hitboxHeightPx: Float,
        hitboxShape: HitboxShape,
        visualShape: ControlShape
    ): Boolean {
        if (hitboxWidthPx <= 0f || hitboxHeightPx <= 0f) return false
        if (localX < 0f || localY < 0f || localX > hitboxWidthPx || localY > hitboxHeightPx) {
            return false
        }
        val useCircle = when (hitboxShape) {
            HitboxShape.CIRCLE -> true
            HitboxShape.RECTANGLE -> false
            HitboxShape.MATCH_VISUAL -> visualShape == ControlShape.CIRCLE || visualShape == ControlShape.RING
        }
        if (!useCircle) return true
        val rx = (hitboxWidthPx / 2f).coerceAtLeast(1f)
        val ry = (hitboxHeightPx / 2f).coerceAtLeast(1f)
        val dx = (localX - rx) / rx
        val dy = (localY - ry) / ry
        return (dx * dx + dy * dy) <= 1.0f
    }

    /**
     * Helper to check whether a [ButtonMirrorConfig] is actively enabled.
     */
    fun isMirrorEnabled(config: ButtonMirrorConfig?): Boolean = config?.enabled == true
}
