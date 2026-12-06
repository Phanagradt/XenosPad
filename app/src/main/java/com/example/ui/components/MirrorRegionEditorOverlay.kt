package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.ScreenMirrorBridge
import com.example.model.ButtonMirrorConfig
import com.example.model.MirrorSelectionShape
import com.example.model.NormalizedPoint
import com.example.model.VirtualControl
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TacticalCyan
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class MirrorEditorTab {
    CAPTURE_SOURCE,
    DISPLAY_AREA
}

private enum class DragHandleMode {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

/**
 * Full-screen interactive Screen Mirror calibration overlay.
 * - Capture Source tab: Select any screen region using resizable Preset Shapes (Rectangle,
 *   Rounded, Circle/Oval, Diamond, Hexagon) OR draw a custom mask with the Pencil tool.
 * - Display Area tab: Independently position & resize the custom Display Area inside the
 *   target button/panel, with zoom, opacity, and live 30 FPS preview.
 */
@Composable
fun MirrorRegionEditorOverlay(
    control: VirtualControl,
    initialConfig: ButtonMirrorConfig,
    onApply: (ButtonMirrorConfig) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(0xFFB388FF)
    var draft by remember(control.id) {
        mutableStateOf(initialConfig.copy(enabled = true))
    }
    var activeTab by remember { mutableStateOf(MirrorEditorTab.CAPTURE_SOURCE) }
    var isPencilDrawingMode by remember { mutableStateOf(false) }
    var activePencilStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (activeTab == MirrorEditorTab.CAPTURE_SOURCE) {
                    Color(0x52060A12)
                } else {
                    Color(0xE8070B14)
                }
            )
            .testTag("mirror_region_editor_overlay")
    ) {
        if (activeTab == MirrorEditorTab.CAPTURE_SOURCE) {
            CaptureSourceSelectionCanvas(
                draft = draft,
                isPencilMode = isPencilDrawingMode,
                activePencilStroke = activePencilStroke,
                accent = accent,
                onUpdateDraft = { draft = it },
                onPencilStrokeUpdate = { activePencilStroke = it },
                onPencilStrokeFinish = { rawPts ->
                    val normalized = ScreenMirrorBridge.normalizeFreehandStroke(rawPts)
                    if (normalized != null) {
                        val (bounds, localPts) = normalized
                        draft = draft.copy(
                            sourceLeft = bounds.left,
                            sourceTop = bounds.top,
                            sourceWidth = bounds.width,
                            sourceHeight = bounds.height,
                            selectionShape = MirrorSelectionShape.FREEHAND_POLYGON,
                            freehandPoints = localPts
                        )
                        isPencilDrawingMode = false
                    }
                    activePencilStroke = emptyList()
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            DisplayAreaFramingStage(
                control = control,
                draft = draft,
                accent = accent,
                onUpdateDraft = { draft = it },
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 68.dp, bottom = 92.dp, start = 16.dp, end = 16.dp)
            )
        }

        // Top Header & Tab Switcher
        Surface(
            color = Color(0xE00C121E),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("mirror_editor_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Mirror Editor", tint = Color.White)
                }

                FilterChip(
                    selected = activeTab == MirrorEditorTab.CAPTURE_SOURCE,
                    onClick = { activeTab = MirrorEditorTab.CAPTURE_SOURCE },
                    leadingIcon = { Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Capture Area", fontSize = 12.sp) },
                    modifier = Modifier.testTag("mirror_editor_tab_source")
                )
                FilterChip(
                    selected = activeTab == MirrorEditorTab.DISPLAY_AREA,
                    onClick = {
                        isPencilDrawingMode = false
                        activeTab = MirrorEditorTab.DISPLAY_AREA
                    },
                    leadingIcon = { Icon(Icons.Default.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Display Area", fontSize = 12.sp) },
                    modifier = Modifier.testTag("mirror_editor_tab_display")
                )

                Button(
                    onClick = { onApply(draft.copy(enabled = true)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GeForceLime,
                        contentColor = Color(0xFF070C12)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(40.dp)
                        .testTag("mirror_editor_apply_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Floating 1:1 live preview badge while adjusting Capture Source
        if (activeTab == MirrorEditorTab.CAPTURE_SOURCE) {
            Surface(
                color = Color(0xDE0B111C),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 66.dp, end = 12.dp)
                    .border(1.dp, TacticalCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "PREVIEW",
                        color = TacticalCyan,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF101826))
                            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        ButtonMirrorFeedLayer(
                            mirrorConfig = draft,
                            isEditMode = false,
                            accentColor = accent,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(
                        text = "${(draft.sourceWidth * 100).roundToInt()}%×${(draft.sourceHeight * 100).roundToInt()}%",
                        color = Color(0xFFD0DCEB),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp
                    )
                }
            }
        }

        // Bottom Controls Dock (Preset Shapes + Pencil Tool on Source tab; Reset on Display tab)
        Surface(
            color = Color(0xE80C121E),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
        ) {
            if (activeTab == MirrorEditorTab.CAPTURE_SOURCE) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isPencilDrawingMode) {
                            "Draw freely with your finger around the HUD element to mirror"
                        } else {
                            "Drag inside to move • Drag corner/edge handles to resize • Tap Pencil to draw custom shape"
                        },
                        color = if (isPencilDrawingMode) TacticalCyan else Color(0xFFBFD0E5),
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = isPencilDrawingMode,
                            onClick = { isPencilDrawingMode = !isPencilDrawingMode },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Brush,
                                    contentDescription = "Pencil Tool",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (isPencilDrawingMode) "Drawing..." else "Pencil Tool", fontSize = 11.sp) },
                            modifier = Modifier.testTag("mirror_editor_pencil_tool")
                        )

                        listOf(
                            MirrorSelectionShape.RECTANGLE,
                            MirrorSelectionShape.ROUNDED_RECT,
                            MirrorSelectionShape.CIRCLE,
                            MirrorSelectionShape.DIAMOND,
                            MirrorSelectionShape.HEXAGON
                        ).forEach { shape ->
                            FilterChip(
                                selected = !isPencilDrawingMode && draft.selectionShape == shape,
                                onClick = {
                                    isPencilDrawingMode = false
                                    draft = draft.copy(selectionShape = shape)
                                },
                                label = { Text(shape.displayName, fontSize = 11.sp) },
                                modifier = Modifier.testTag("mirror_editor_shape_${shape.name.lowercase()}")
                            )
                        }

                        if (draft.freehandPoints.size >= 3) {
                            FilterChip(
                                selected = !isPencilDrawingMode && draft.selectionShape == MirrorSelectionShape.FREEHAND_POLYGON,
                                onClick = {
                                    isPencilDrawingMode = false
                                    draft = draft.copy(selectionShape = MirrorSelectionShape.FREEHAND_POLYGON)
                                },
                                label = { Text("My Drawing", fontSize = 11.sp) },
                                modifier = Modifier.testTag("mirror_editor_shape_freehand")
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Drag & resize the violet Display Area inside the button frame",
                        color = Color(0xFFBFD0E5),
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            draft = draft.copy(
                                displayLeft = 0f,
                                displayTop = 0f,
                                displayWidth = 1f,
                                displayHeight = 1f,
                                contentZoom = 1f
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("mirror_editor_reset_display_area")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fill 100%", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptureSourceSelectionCanvas(
    draft: ButtonMirrorConfig,
    isPencilMode: Boolean,
    activePencilStroke: List<NormalizedPoint>,
    accent: Color,
    onUpdateDraft: (ButtonMirrorConfig) -> Unit,
    onPencilStrokeUpdate: (List<NormalizedPoint>) -> Unit,
    onPencilStrokeFinish: (List<NormalizedPoint>) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 26.dp.toPx() }
    var latestDraft by remember { mutableStateOf(draft) }
    latestDraft = draft

    BoxWithConstraints(modifier = modifier) {
        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val gestureMod = Modifier.pointerInput(isPencilMode, canvasW, canvasH) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerId = down.id
                down.consume()

                if (isPencilMode) {
                    val stroke = mutableListOf(
                        NormalizedPoint(
                            (down.position.x / canvasW).coerceIn(0f, 1f),
                            (down.position.y / canvasH).coerceIn(0f, 1f)
                        )
                    )
                    onPencilStrokeUpdate(stroke.toList())
                    while (true) {
                        val event = awaitPointerEvent()
                        val ptr = event.changes.firstOrNull { it.id == pointerId }
                        if (ptr == null || !ptr.pressed) break
                        ptr.consume()
                        stroke += NormalizedPoint(
                            (ptr.position.x / canvasW).coerceIn(0f, 1f),
                            (ptr.position.y / canvasH).coerceIn(0f, 1f)
                        )
                        onPencilStrokeUpdate(stroke.toList())
                    }
                    onPencilStrokeFinish(stroke.toList())
                } else {
                    val cur = latestDraft
                    val rectL = cur.sourceLeft * canvasW
                    val rectT = cur.sourceTop * canvasH
                    val rectR = rectL + cur.sourceWidth * canvasW
                    val rectB = rectT + cur.sourceHeight * canvasH
                    val midX = (rectL + rectR) / 2f
                    val midY = (rectT + rectB) / 2f
                    val px = down.position.x
                    val py = down.position.y

                    val mode = when {
                        hypot(px - rectL, py - rectT) <= handleHitRadiusPx -> DragHandleMode.TOP_LEFT
                        hypot(px - rectR, py - rectT) <= handleHitRadiusPx -> DragHandleMode.TOP_RIGHT
                        hypot(px - rectL, py - rectB) <= handleHitRadiusPx -> DragHandleMode.BOTTOM_LEFT
                        hypot(px - rectR, py - rectB) <= handleHitRadiusPx -> DragHandleMode.BOTTOM_RIGHT
                        hypot(px - rectL, py - midY) <= handleHitRadiusPx -> DragHandleMode.LEFT
                        hypot(px - rectR, py - midY) <= handleHitRadiusPx -> DragHandleMode.RIGHT
                        hypot(px - midX, py - rectT) <= handleHitRadiusPx -> DragHandleMode.TOP
                        hypot(px - midX, py - rectB) <= handleHitRadiusPx -> DragHandleMode.BOTTOM
                        px in (rectL - handleHitRadiusPx * 0.5f)..(rectR + handleHitRadiusPx * 0.5f) &&
                            py in (rectT - handleHitRadiusPx * 0.5f)..(rectB + handleHitRadiusPx * 0.5f) -> DragHandleMode.MOVE
                        else -> DragHandleMode.NONE
                    }

                    if (mode == DragHandleMode.NONE) return@awaitEachGesture
                    var prevPos = down.position
                    val minSize = 0.04f

                    while (true) {
                        val event = awaitPointerEvent()
                        val ptr = event.changes.firstOrNull { it.id == pointerId }
                        if (ptr == null || !ptr.pressed) break
                        ptr.consume()
                        val dxNorm = (ptr.position.x - prevPos.x) / canvasW
                        val dyNorm = (ptr.position.y - prevPos.y) / canvasH
                        prevPos = ptr.position

                        val d = latestDraft
                        var l = d.sourceLeft
                        var t = d.sourceTop
                        var r = (d.sourceLeft + d.sourceWidth).coerceAtMost(1f)
                        var b = (d.sourceTop + d.sourceHeight).coerceAtMost(1f)

                        when (mode) {
                            DragHandleMode.MOVE -> {
                                val w = d.sourceWidth
                                val h = d.sourceHeight
                                l = (l + dxNorm).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                t = (t + dyNorm).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                r = l + w
                                b = t + h
                            }
                            DragHandleMode.TOP_LEFT -> {
                                l = (l + dxNorm).coerceIn(0f, (r - minSize).coerceAtLeast(0f))
                                t = (t + dyNorm).coerceIn(0f, (b - minSize).coerceAtLeast(0f))
                            }
                            DragHandleMode.TOP_RIGHT -> {
                                r = (r + dxNorm).coerceIn((l + minSize).coerceAtMost(1f), 1f)
                                t = (t + dyNorm).coerceIn(0f, (b - minSize).coerceAtLeast(0f))
                            }
                            DragHandleMode.BOTTOM_LEFT -> {
                                l = (l + dxNorm).coerceIn(0f, (r - minSize).coerceAtLeast(0f))
                                b = (b + dyNorm).coerceIn((t + minSize).coerceAtMost(1f), 1f)
                            }
                            DragHandleMode.BOTTOM_RIGHT -> {
                                r = (r + dxNorm).coerceIn((l + minSize).coerceAtMost(1f), 1f)
                                b = (b + dyNorm).coerceIn((t + minSize).coerceAtMost(1f), 1f)
                            }
                            DragHandleMode.LEFT -> {
                                l = (l + dxNorm).coerceIn(0f, (r - minSize).coerceAtLeast(0f))
                            }
                            DragHandleMode.RIGHT -> {
                                r = (r + dxNorm).coerceIn((l + minSize).coerceAtMost(1f), 1f)
                            }
                            DragHandleMode.TOP -> {
                                t = (t + dyNorm).coerceIn(0f, (b - minSize).coerceAtLeast(0f))
                            }
                            DragHandleMode.BOTTOM -> {
                                b = (b + dyNorm).coerceIn((t + minSize).coerceAtMost(1f), 1f)
                            }
                            DragHandleMode.NONE -> Unit
                        }

                        val next = d.copy(
                            sourceLeft = l.coerceIn(0f, 0.96f),
                            sourceTop = t.coerceIn(0f, 0.96f),
                            sourceWidth = (r - l).coerceIn(minSize, 1f),
                            sourceHeight = (b - t).coerceIn(minSize, 1f)
                        )
                        latestDraft = next
                        onUpdateDraft(next)
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize().then(gestureMod)) {
            val l = draft.sourceLeft * size.width
            val t = draft.sourceTop * size.height
            val w = draft.sourceWidth * size.width
            val h = draft.sourceHeight * size.height

            // Bounding box guide (dashed)
            drawRect(
                color = accent.copy(alpha = 0.35f),
                topLeft = Offset(l, t),
                size = Size(w, h),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )

            // Actual selection shape or custom Pencil polygon
            val maskPath = ScreenMirrorBridge.buildMirrorMaskPath(
                shape = draft.selectionShape,
                freehandPoints = draft.freehandPoints,
                left = l,
                top = t,
                width = w,
                height = h
            )
            drawPath(path = maskPath, color = accent.copy(alpha = 0.16f))
            drawPath(
                path = maskPath,
                color = accent,
                style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
            )

            // 8 resize handles (corners + edges) when not mid-pencil stroke
            if (!isPencilMode) {
                val handleR = 8.dp.toPx()
                val handles = listOf(
                    Offset(l, t),
                    Offset(l + w, t),
                    Offset(l, t + h),
                    Offset(l + w, t + h),
                    Offset(l, t + h / 2f),
                    Offset(l + w, t + h / 2f),
                    Offset(l + w / 2f, t),
                    Offset(l + w / 2f, t + h)
                )
                handles.forEachIndexed { idx, pos ->
                    val col = if (idx < 4) GeForceLime else TacticalCyan
                    drawCircle(color = Color(0xFF0A0F18), radius = handleR + 2.dp.toPx(), center = pos)
                    drawCircle(color = col, radius = handleR, center = pos)
                }
            }

            // Live luminous Pencil drawing stroke
            if (activePencilStroke.size >= 2) {
                val strokePath = Path()
                activePencilStroke.forEachIndexed { idx, pt ->
                    val sx = pt.x * size.width
                    val sy = pt.y * size.height
                    if (idx == 0) strokePath.moveTo(sx, sy) else strokePath.lineTo(sx, sy)
                }
                drawPath(
                    path = strokePath,
                    color = TacticalCyan,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun DisplayAreaFramingStage(
    control: VirtualControl,
    draft: ButtonMirrorConfig,
    accent: Color,
    onUpdateDraft: (ButtonMirrorConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 24.dp.toPx() }
    var latestDraft by remember { mutableStateOf(draft) }
    latestDraft = draft

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Custom Display Area Inside ${control.label.ifBlank { control.controlType.displayName }}",
            color = Color.White,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )

        // Interactive magnified target button frame where user moves & resizes display area
        BoxWithConstraints(
            modifier = Modifier
                .size(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0E1524))
                .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(18.dp))
        ) {
            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            ButtonMirrorFeedLayer(
                mirrorConfig = draft,
                isEditMode = true,
                accentColor = accent,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boxW, boxH) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            down.consume()
                            val cur = latestDraft
                            val lPx = cur.displayLeft * boxW
                            val tPx = cur.displayTop * boxH
                            val rPx = lPx + cur.displayWidth * boxW
                            val bPx = tPx + cur.displayHeight * boxH
                            val px = down.position.x
                            val py = down.position.y

                            val mode = when {
                                hypot(px - lPx, py - tPx) <= handleHitRadiusPx -> DragHandleMode.TOP_LEFT
                                hypot(px - rPx, py - tPx) <= handleHitRadiusPx -> DragHandleMode.TOP_RIGHT
                                hypot(px - lPx, py - bPx) <= handleHitRadiusPx -> DragHandleMode.BOTTOM_LEFT
                                hypot(px - rPx, py - bPx) <= handleHitRadiusPx -> DragHandleMode.BOTTOM_RIGHT
                                else -> DragHandleMode.MOVE
                            }
                            var prev = down.position
                            val minSize = 0.20f

                            while (true) {
                                val event = awaitPointerEvent()
                                val ptr = event.changes.firstOrNull { it.id == pointerId }
                                if (ptr == null || !ptr.pressed) break
                                ptr.consume()
                                val dx = (ptr.position.x - prev.x) / boxW
                                val dy = (ptr.position.y - prev.y) / boxH
                                prev = ptr.position

                                val d = latestDraft
                                var l = d.displayLeft
                                var t = d.displayTop
                                var r = (d.displayLeft + d.displayWidth).coerceAtMost(1f)
                                var b = (d.displayTop + d.displayHeight).coerceAtMost(1f)

                                when (mode) {
                                    DragHandleMode.MOVE -> {
                                        val w = d.displayWidth
                                        val h = d.displayHeight
                                        l = (l + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                        t = (t + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                        r = l + w
                                        b = t + h
                                    }
                                    DragHandleMode.TOP_LEFT -> {
                                        l = (l + dx).coerceIn(0f, (r - minSize).coerceAtLeast(0f))
                                        t = (t + dy).coerceIn(0f, (b - minSize).coerceAtLeast(0f))
                                    }
                                    DragHandleMode.TOP_RIGHT -> {
                                        r = (r + dx).coerceIn((l + minSize).coerceAtMost(1f), 1f)
                                        t = (t + dy).coerceIn(0f, (b - minSize).coerceAtLeast(0f))
                                    }
                                    DragHandleMode.BOTTOM_LEFT -> {
                                        l = (l + dx).coerceIn(0f, (r - minSize).coerceAtLeast(0f))
                                        b = (b + dy).coerceIn((t + minSize).coerceAtMost(1f), 1f)
                                    }
                                    DragHandleMode.BOTTOM_RIGHT -> {
                                        r = (r + dx).coerceIn((l + minSize).coerceAtMost(1f), 1f)
                                        b = (b + dy).coerceIn((t + minSize).coerceAtMost(1f), 1f)
                                    }
                                    else -> Unit
                                }
                                val next = d.copy(
                                    displayLeft = l.coerceIn(0f, 0.80f),
                                    displayTop = t.coerceIn(0f, 0.80f),
                                    displayWidth = (r - l).coerceIn(minSize, 1f),
                                    displayHeight = (b - t).coerceIn(minSize, 1f)
                                )
                                latestDraft = next
                                onUpdateDraft(next)
                            }
                        }
                    }
            ) {
                val l = draft.displayLeft * size.width
                val t = draft.displayTop * size.height
                val w = draft.displayWidth * size.width
                val h = draft.displayHeight * size.height
                drawRect(
                    color = TacticalCyan,
                    topLeft = Offset(l, t),
                    size = Size(w, h),
                    style = Stroke(width = 2.dp.toPx())
                )
                val r = 7.dp.toPx()
                listOf(
                    Offset(l, t),
                    Offset(l + w, t),
                    Offset(l, t + h),
                    Offset(l + w, t + h)
                ).forEach { corner ->
                    drawCircle(Color(0xFF0A0F18), r + 2.dp.toPx(), corner)
                    drawCircle(GeForceLime, r, corner)
                }
            }
        }

        // Sliders for Mirror Zoom, Opacity, and Hide Underlying Visuals
        Surface(
            color = Color(0xCC111827),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF283548), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mirror Zoom", color = Color.White, fontSize = 12.sp)
                    Text(
                        "${"%.1f".format(draft.contentZoom)}x",
                        color = TacticalCyan,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp
                    )
                }
                SmoothSlider(
                    value = draft.contentZoom.coerceIn(0.5f, 3.0f),
                    onValueChange = { onUpdateDraft(draft.copy(contentZoom = it)) },
                    onValueChangeFinished = { onUpdateDraft(draft.copy(contentZoom = it)) },
                    valueRange = 0.5f..3.0f,
                    accentColor = TacticalCyan
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mirror Opacity", color = Color.White, fontSize = 12.sp)
                    Text(
                        "${(draft.mirrorOpacity * 100).roundToInt()}%",
                        color = accent,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp
                    )
                }
                SmoothSlider(
                    value = draft.mirrorOpacity.coerceIn(0.15f, 1.0f),
                    onValueChange = { onUpdateDraft(draft.copy(mirrorOpacity = it)) },
                    onValueChangeFinished = { onUpdateDraft(draft.copy(mirrorOpacity = it)) },
                    valueRange = 0.15f..1.0f,
                    accentColor = accent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pure Mirror Face", color = Color.White, fontSize = 12.sp)
                        Text(
                            "Hide button's default fill, icon & label so only the mirrored screen shows",
                            color = Color(0xFF9FB0C7),
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = draft.hideUnderlyingVisuals,
                        onCheckedChange = { onUpdateDraft(draft.copy(hideUnderlyingVisuals = it)) },
                        modifier = Modifier.testTag("mirror_editor_hide_base_switch")
                    )
                }
            }
        }
    }
}
