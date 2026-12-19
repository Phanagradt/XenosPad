package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.filter.GpuPerfStats
import com.example.model.ReshadeParamKind
import com.example.model.ReshadeParamSpec
import com.example.model.ReshadePreset
import com.example.model.ReshadeState
import com.example.model.ReshadeTechniqueSpec
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class ReshadeTab(val label: String) {
    HOME("Home"),
    SETTINGS("Settings"),
    STATISTICS("Statistics"),
    LOG("Log"),
    ABOUT("About")
}

private val RESHADE_CATEGORIES = listOf(
    "All",
    "Active",
    "Sharpening",
    "Lighting",
    "Color Grading",
    "Stylized",
    "Lens & FX",
    "Anti-Aliasing",
    "Utility"
)

/**
 * Authentic Desktop ReShade ImGui-Style Overlay Panel adapted for Android touchscreens.
 * Features:
 * - Top tabs: Home | Settings | Statistics | Log | About | GLES2
 * - `.ini` preset switcher with `<` / `>` cycling, Rename, Duplicate, Reset, `+` New, `.ini` SAF Import/Export, `-` Delete
 * - Global Effects Bypass (`FX: ON/OFF`), Live Before/After Split-Screen Compare bar, and Category filters
 * - Sequential `.fx` technique checklist with execution order up/down controls
 * - Global preprocessor definitions + collapsible per-active-`.fx` parameter groups
 * - Footer `Reload` button + `Performance Mode` checkbox (constant-folds GLSL)
 */
@Composable
fun ReshadeOverlayPanel(
    reshade: ReshadeState,
    gpuStats: GpuPerfStats,
    logs: List<String>,
    onPreviewReshade: (ReshadeState) -> Unit,
    onUpdateReshade: (ReshadeState) -> Unit,
    onReloadShaders: () -> Unit,
    onClearLogs: () -> Unit,
    isGpuShaderActive: Boolean = false,
    onToggleGpuShader: (() -> Unit)? = null,
    compactMode: Boolean = false,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = remember(reshade.uiStyle) { reshadePaletteFor(reshade.uiStyle) }

    var activeTab by remember { mutableStateOf(ReshadeTab.HOME) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var presetDropdownExpanded by remember { mutableStateOf(false) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var showRenamePresetDialog by remember { mutableStateOf(false) }
    var showPreprocessorDialog by remember { mutableStateOf(false) }
    var showIniCodecDialog by remember { mutableStateOf(false) }
    var lastImportBanner by remember { mutableStateOf<String?>(null) }

    // Smooth Preset Transition interpolation (mirrors desktop ReShade PresetTransitionDuration)
    var transitionSourcePreset by remember { mutableStateOf<ReshadePreset?>(null) }
    var lastSeenPresetId by remember { mutableStateOf(reshade.activePresetId) }
    val latestPreview by rememberUpdatedState(onPreviewReshade)
    val latestReshade by rememberUpdatedState(reshade)

    LaunchedEffect(reshade.activePresetId) {
        val prev = transitionSourcePreset
        val duration = latestReshade.presetTransitionMs
        if (prev != null && prev.id != reshade.activePresetId && duration > 0 && !latestReshade.performanceMode) {
            val target = latestReshade.activePreset
            val steps = (duration / 32).coerceIn(4, 30)
            val stepDelay = (duration / steps).toLong().coerceAtLeast(16L)
            val commonSpecs = target.activeOrderedSpecs().filter { prev.isEnabled(it.id) }
            if (commonSpecs.isNotEmpty()) {
                for (step in 1 until steps) {
                    val t = step.toFloat() / steps.toFloat()
                    val blendedParams = target.params.mapValues { it.value.toMutableMap() }.toMutableMap()
                    commonSpecs.forEach { spec ->
                        val map = blendedParams.getOrPut(spec.id) { mutableMapOf() }
                        spec.params.forEach { p ->
                            val a = prev.paramValue(spec, p.key)
                            val b = target.paramValue(spec, p.key)
                            map[p.key] = a + (b - a) * t
                        }
                    }
                    latestPreview(latestReshade.withUpdatedActivePreset { target.copy(params = blendedParams) })
                    delay(stepDelay)
                }
                latestPreview(latestReshade)
            }
        }
        lastSeenPresetId = reshade.activePresetId
        transitionSourcePreset = reshade.activePreset
    }

    val collapsedEffects = remember { mutableStateMapOf<String, Boolean>() }
    val preset = reshade.activePreset
    val activeSpecs = remember(preset) { preset.activeOrderedSpecs() }

    val orderedIds = remember(preset, reshade.activeToTop, searchQuery, selectedCategory) {
        val base = preset.resolvedOrder()
        val sorted = if (reshade.activeToTop) {
            val enabledSet = preset.enabledEffects.toSet()
            base.filter { it in enabledSet } + base.filterNot { it in enabledSet }
        } else {
            base
        }
        val catFiltered = when (selectedCategory) {
            "All" -> sorted
            "Active" -> sorted.filter { preset.isEnabled(it) }
            else -> sorted.filter { id ->
                ReshadeTechniqueSpec.findById(id)?.category.equals(selectedCategory, ignoreCase = true)
            }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            catFiltered
        } else {
            catFiltered.filter { id ->
                val spec = ReshadeTechniqueSpec.findById(id)
                spec != null && (
                    spec.techniqueName.contains(q, ignoreCase = true) ||
                        spec.fxFileName.contains(q, ignoreCase = true) ||
                        spec.category.contains(q, ignoreCase = true)
                    )
            }
        }
    }

    Surface(
        color = palette.windowBg,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
            .testTag("reshade_overlay_panel")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // === Authentic ImGui Top Tab Strip ===
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.blueDim)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    ReshadeTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (selected) palette.blueActive else Color.Transparent)
                                .clickable { activeTab = tab }
                                .testTag("reshade_tab_${tab.name.lowercase()}")
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) Color.White else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .background(Color(0x55000000), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "GLES2",
                            color = palette.textSecondary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("reshade_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close ReShade Panel",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compactMode) 8.dp else 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                when (activeTab) {
                    ReshadeTab.HOME -> {
                        // 1. .ini Preset Selector Bar ([<] Preset.ini [▼] [>] [+] [↓↑] [-])
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!compactMode) {
                                ImGuiSquareIconButton(
                                    icon = Icons.Default.ChevronLeft,
                                    contentDescription = "Previous Preset",
                                    palette = palette,
                                    onClick = {
                                        transitionSourcePreset = preset
                                        onUpdateReshade(reshade.withCyclePreset(-1))
                                    },
                                    testTag = "reshade_preset_prev_button"
                                )
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.inputBg)
                                        .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                                        .clickable { presetDropdownExpanded = true }
                                        .testTag("reshade_preset_selector")
                                        .padding(start = 10.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = preset.name,
                                        color = palette.textPrimary,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(palette.blueDim, RoundedCornerShape(3.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = "Select ReShade .ini Preset",
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = presetDropdownExpanded,
                                    onDismissRequest = { presetDropdownExpanded = false },
                                    modifier = Modifier.background(palette.windowBg)
                                ) {
                                    reshade.presets.forEach { item ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "${item.name} (${item.enabledEffects.size} fx)",
                                                    color = if (item.id == preset.id) palette.blueActive else palette.textPrimary,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            onClick = {
                                                presetDropdownExpanded = false
                                                transitionSourcePreset = preset
                                                onUpdateReshade(reshade.copy(activePresetId = item.id))
                                            }
                                        )
                                    }
                                    HorizontalDivider(color = palette.borderMuted)
                                    DropdownMenuItem(
                                        text = { Text("Import / Export .ini File...", color = palette.blueActive, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            presetDropdownExpanded = false
                                            showIniCodecDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Rename Active Preset...", color = palette.textPrimary, fontSize = 12.sp) },
                                        onClick = {
                                            presetDropdownExpanded = false
                                            showRenamePresetDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate Preset", color = palette.textPrimary, fontSize = 12.sp) },
                                        onClick = {
                                            presetDropdownExpanded = false
                                            val base = preset.name.removeSuffix(".ini")
                                            onUpdateReshade(reshade.withAddedPreset("${base}_Copy.ini", cloneActive = true))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Reset All Preset Parameters", color = palette.warnAmber, fontSize = 12.sp) },
                                        onClick = {
                                            presetDropdownExpanded = false
                                            onUpdateReshade(reshade.withResetActivePreset())
                                        }
                                    )
                                }
                            }

                            if (!compactMode) {
                                ImGuiSquareIconButton(
                                    icon = Icons.Default.ChevronRight,
                                    contentDescription = "Next Preset",
                                    palette = palette,
                                    onClick = {
                                        transitionSourcePreset = preset
                                        onUpdateReshade(reshade.withCyclePreset(+1))
                                    },
                                    testTag = "reshade_preset_next_button"
                                )
                            }

                            ImGuiSquareIconButton(
                                icon = Icons.Default.Add,
                                contentDescription = "Create New Preset .ini",
                                palette = palette,
                                onClick = { showNewPresetDialog = true },
                                testTag = "reshade_preset_add_button"
                            )
                            ImGuiSquareIconButton(
                                icon = Icons.Default.FileDownload,
                                contentDescription = "Import or Export ReShade .ini File",
                                palette = palette,
                                onClick = { showIniCodecDialog = true },
                                testTag = "reshade_preset_io_button"
                            )
                            ImGuiSquareIconButton(
                                icon = Icons.Default.Remove,
                                contentDescription = "Delete or Clear Active Preset",
                                palette = palette,
                                onClick = { onUpdateReshade(reshade.withDeletedActivePreset()) },
                                testTag = "reshade_preset_remove_button"
                            )
                        }

                        // Import confirmation banner (dismissible)
                        if (lastImportBanner != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.paneBg, RoundedCornerShape(4.dp))
                                    .border(1.dp, palette.perfGreen.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = lastImportBanner!!,
                                    color = palette.perfGreen,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { lastImportBanner = null },
                                    modifier = Modifier.testTag("reshade_dismiss_import_banner")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss import summary",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        // 2. Quick ReShade Utility Strip: Global FX Toggle + Before/After Compare + .ini I/O
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (reshade.effectsEnabled) palette.blueAccent else palette.paneBg,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .border(
                                        1.dp,
                                        if (reshade.effectsEnabled) palette.blueActive else palette.warnAmber,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateReshade(reshade.copy(effectsEnabled = !reshade.effectsEnabled))
                                    }
                                    .testTag("reshade_global_effects_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PowerSettingsNew,
                                        contentDescription = null,
                                        tint = if (reshade.effectsEnabled) Color.White else palette.warnAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (reshade.effectsEnabled) "FX: ON" else "FX: BYPASS",
                                        color = if (reshade.effectsEnabled) Color.White else palette.warnAmber,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Surface(
                                color = if (reshade.splitCompareEnabled) palette.blueActive else palette.blueDim,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, palette.blueAccent, RoundedCornerShape(4.dp))
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateReshade(reshade.copy(splitCompareEnabled = !reshade.splitCompareEnabled))
                                    }
                                    .testTag("reshade_split_compare_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Compare,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Before / After",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Expandable live Before/After Split-Screen Wipe Bar
                        AnimatedVisibility(visible = reshade.splitCompareEnabled) {
                            Surface(
                                color = palette.paneBg,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, palette.blueAccent, RoundedCornerShape(4.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Split-Screen Wipe (Vanilla | ReShade)",
                                            color = palette.blueActive,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf(0 to "Vert", 1 to "Horiz", 2 to "Diag").forEach { (modeIdx, label) ->
                                                val sel = reshade.splitCompareMode == modeIdx
                                                Box(
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(if (sel) palette.blueAccent else palette.inputBg)
                                                        .clickable {
                                                            onUpdateReshade(reshade.copy(splitCompareMode = modeIdx))
                                                        }
                                                        .testTag("reshade_split_mode_$modeIdx")
                                                        .padding(horizontal = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        color = if (sel) Color.White else palette.textSecondary,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val splitSpec = remember {
                                        ReshadeParamSpec("split_pos", "Split Position", "Compare", 0.05f, 0.95f, 0.02f, 0.50f)
                                    }
                                    ImGuiDragSliderRow(
                                        param = splitSpec,
                                        value = reshade.splitComparePosition,
                                        palette = palette,
                                        onPreview = { pos -> onPreviewReshade(reshade.copy(splitComparePosition = pos)) },
                                        onCommit = { pos -> onUpdateReshade(reshade.copy(splitComparePosition = pos)) },
                                        testTag = "reshade_split_pos_slider"
                                    )
                                }
                            }
                        }

                        // 3. Search + Active to top + Collapse all
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.inputBg)
                                    .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search .fx",
                                        color = palette.textMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    cursorBrush = SolidColor(palette.blueActive),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("reshade_search_input")
                                )
                            }

                            ImGuiPillAction(
                                label = "Active to top",
                                active = reshade.activeToTop,
                                palette = palette,
                                onClick = { onUpdateReshade(reshade.copy(activeToTop = !reshade.activeToTop)) },
                                testTag = "reshade_active_to_top_button"
                            )
                            val allCollapsed = activeSpecs.isNotEmpty() && activeSpecs.all { collapsedEffects[it.id] == true }
                            ImGuiPillAction(
                                label = if (allCollapsed) "Expand all" else "Collapse all",
                                active = false,
                                palette = palette,
                                onClick = {
                                    val target = !allCollapsed
                                    activeSpecs.forEach { collapsedEffects[it.id] = target }
                                },
                                testTag = "reshade_collapse_all_button"
                            )
                        }

                        // Category Filter Chips (fast browsing of all 26 .fx shaders)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            RESHADE_CATEGORIES.forEach { cat ->
                                val selected = selectedCategory == cat
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (selected) palette.blueAccent else palette.paneBg)
                                        .border(
                                            1.dp,
                                            if (selected) palette.blueActive else palette.borderMuted,
                                            RoundedCornerShape(4.dp)
                                        )
                                        .clickable { selectedCategory = cat }
                                        .testTag("reshade_cat_${cat.lowercase().replace(" ", "_")}")
                                        .padding(horizontal = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val label = if (cat == "Active") "Active (${activeSpecs.size})" else cat
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else palette.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // 4. Upper Scrollable Pane: Ordered Technique Checklist
                        Surface(
                            color = palette.paneBg,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (compactMode) 186.dp else 224.dp)
                                .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp)
                            ) {
                                orderedIds.forEach { id ->
                                    val spec = ReshadeTechniqueSpec.findById(id) ?: return@forEach
                                    val checked = preset.isEnabled(spec.id)
                                    val locked = reshade.performanceMode
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable(enabled = !locked) {
                                                onUpdateReshade(
                                                    reshade.withUpdatedActivePreset { p ->
                                                        p.withToggleEffect(spec.id, !checked)
                                                    }
                                                )
                                            }
                                            .testTag("reshade_fx_row_${spec.id}")
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            enabled = !locked,
                                            onCheckedChange = { on ->
                                                onUpdateReshade(
                                                    reshade.withUpdatedActivePreset { p ->
                                                        p.withToggleEffect(spec.id, on)
                                                    }
                                                )
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = palette.blueAccent,
                                                uncheckedColor = palette.border,
                                                checkmarkColor = Color.White,
                                                disabledCheckedColor = palette.blueDim,
                                                disabledUncheckedColor = palette.borderMuted
                                            )
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = spec.displayTitle,
                                                color = when {
                                                    checked -> palette.textPrimary
                                                    locked -> palette.textMuted
                                                    else -> palette.textSecondary
                                                },
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!locked) {
                                            IconButton(
                                                onClick = {
                                                    onUpdateReshade(
                                                        reshade.withUpdatedActivePreset { p ->
                                                            p.withMoveEffect(spec.id, -1)
                                                        }
                                                    )
                                                },
                                                modifier = Modifier.testTag("reshade_fx_up_${spec.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowUp,
                                                    contentDescription = "Move ${spec.techniqueName} Earlier in Pipeline",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    onUpdateReshade(
                                                        reshade.withUpdatedActivePreset { p ->
                                                            p.withMoveEffect(spec.id, +1)
                                                        }
                                                    )
                                                },
                                                modifier = Modifier.testTag("reshade_fx_down_${spec.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = "Move ${spec.techniqueName} Later in Pipeline",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Lower Scrollable Pane: Preprocessor Definitions + Per-Active-FX Parameters
                        Surface(
                            color = palette.paneBg,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = if (compactMode) 280.dp else 360.dp)
                                .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.blueDim)
                                        .border(1.dp, palette.blueAccent, RoundedCornerShape(4.dp))
                                        .clickable { showPreprocessorDialog = true }
                                        .testTag("reshade_preprocessor_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Edit global preprocessor definitions",
                                        color = palette.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (reshade.performanceMode) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.cardBg, RoundedCornerShape(4.dp))
                                            .border(1.dp, palette.perfGreen.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = palette.perfGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Performance Mode is enabled — all active parameters are baked directly into GLSL constants for peak FPS. Uncheck Performance Mode below to edit variables.",
                                            color = palette.textPrimary,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp
                                        )
                                    }
                                } else if (activeSpecs.isEmpty()) {
                                    Text(
                                        text = "Check one or more .fx shaders above or import a desktop ReShade .ini preset to configure variables.",
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    activeSpecs.forEach { spec ->
                                        val isCollapsed = collapsedEffects[spec.id] == true
                                        ReshadeEffectParamSection(
                                            spec = spec,
                                            preset = preset,
                                            palette = palette,
                                            collapsed = isCollapsed,
                                            onToggleCollapse = { collapsedEffects[spec.id] = !isCollapsed },
                                            onResetEffect = {
                                                onUpdateReshade(
                                                    reshade.withUpdatedActivePreset { p ->
                                                        p.withResetEffect(spec.id)
                                                    }
                                                )
                                            },
                                            onPreviewParam = { key, value ->
                                                onPreviewReshade(
                                                    reshade.withUpdatedActivePreset { p ->
                                                        p.withParam(spec.id, key, value)
                                                    }
                                                )
                                            },
                                            onCommitParam = { key, value ->
                                                onUpdateReshade(
                                                    reshade.withUpdatedActivePreset { p ->
                                                        p.withParam(spec.id, key, value)
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 6. Bottom Footer: [ Reload ]   [ ] Performance Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.blueAccent)
                                    .clickable(onClick = onReloadShaders)
                                    .testTag("reshade_reload_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Reload",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        onUpdateReshade(reshade.copy(performanceMode = !reshade.performanceMode))
                                    }
                                    .testTag("reshade_performance_mode_toggle")
                                    .padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = reshade.performanceMode,
                                    onCheckedChange = { enabled ->
                                        onUpdateReshade(reshade.copy(performanceMode = enabled))
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = palette.perfGreen,
                                        uncheckedColor = palette.border,
                                        checkmarkColor = Color(0xFF07160C)
                                    )
                                )
                                Text(
                                    text = "Performance Mode",
                                    color = if (reshade.performanceMode) palette.perfGreen else palette.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (reshade.performanceMode) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    ReshadeTab.SETTINGS -> ReshadeSettingsTabContent(
                        reshade = reshade,
                        palette = palette,
                        isGpuShaderActive = isGpuShaderActive,
                        onToggleGpuShader = onToggleGpuShader,
                        onUpdateReshade = onUpdateReshade,
                        onOpenImportExportIni = { showIniCodecDialog = true }
                    )

                    ReshadeTab.STATISTICS -> ReshadeStatisticsTabContent(
                        reshade = reshade,
                        palette = palette,
                        stats = gpuStats
                    )

                    ReshadeTab.LOG -> ReshadeLogTabContent(
                        logs = logs,
                        palette = palette,
                        onClearLogs = onClearLogs
                    )

                    ReshadeTab.ABOUT -> ReshadeAboutTabContent(palette = palette)
                }
            }
        }
    }

    if (showNewPresetDialog) {
        NewReshadePresetDialog(
            palette = palette,
            onCreate = { name, cloneActive ->
                onUpdateReshade(reshade.withAddedPreset(name, cloneActive))
                showNewPresetDialog = false
            },
            onDismiss = { showNewPresetDialog = false }
        )
    }

    if (showRenamePresetDialog) {
        RenameReshadePresetDialog(
            currentName = preset.name,
            palette = palette,
            onRename = { newName ->
                onUpdateReshade(reshade.withRenamedActivePreset(newName))
                showRenamePresetDialog = false
            },
            onDismiss = { showRenamePresetDialog = false }
        )
    }

    if (showPreprocessorDialog) {
        GlobalPreprocessorDialog(
            defs = preset.globalPreprocessorDefs,
            palette = palette,
            onSave = { nextDefs ->
                onUpdateReshade(
                    reshade.withUpdatedActivePreset { it.copy(globalPreprocessorDefs = nextDefs) }
                )
                onReloadShaders()
                showPreprocessorDialog = false
            },
            onDismiss = { showPreprocessorDialog = false }
        )
    }

    if (showIniCodecDialog) {
        ReshadeIniCodecDialog(
            preset = preset,
            palette = palette,
            onImportPreset = { report, addAsNew ->
                var nextState = reshade.withImportedPreset(report.preset, addAsNew)
                report.parsedPerformanceMode?.let { pm ->
                    nextState = nextState.copy(performanceMode = pm)
                }
                onUpdateReshade(nextState)
                onReloadShaders()
                lastImportBanner = report.summaryLine()
            },
            onDismiss = { showIniCodecDialog = false }
        )
    }
}

@Composable
private fun ReshadeEffectParamSection(
    spec: ReshadeTechniqueSpec,
    preset: ReshadePreset,
    palette: ReshadeImGuiPalette,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onResetEffect: () -> Unit,
    onPreviewParam: (String, Float) -> Unit,
    onCommitParam: (String, Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.cardBg, RoundedCornerShape(4.dp))
            .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggleCollapse)
                .testTag("reshade_param_header_${spec.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (collapsed) Icons.Default.ChevronRight else Icons.Default.KeyboardArrowDown,
                contentDescription = if (collapsed) "Expand ${spec.fxFileName}" else "Collapse ${spec.fxFileName}",
                tint = palette.textPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = spec.fxFileName,
                color = palette.textPrimary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = spec.category,
                color = palette.textMuted,
                fontSize = 10.sp
            )
        }

        AnimatedVisibility(visible = !collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.blueDim)
                        .clickable(onClick = onResetEffect)
                        .testTag("reshade_reset_fx_${spec.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset all to default",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                val grouped = remember(spec) { spec.params.groupBy { it.section } }
                grouped.forEach { (sectionName, sectionParams) ->
                    Text(
                        text = "▾ $sectionName",
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    val rgbTriplets = sectionParams.filter {
                        it.kind == ReshadeParamKind.COLOR_CHANNEL_R ||
                            it.kind == ReshadeParamKind.COLOR_CHANNEL_G ||
                            it.kind == ReshadeParamKind.COLOR_CHANNEL_B
                    }
                    val otherParams = sectionParams.filterNot { it in rgbTriplets }

                    otherParams.forEach { param ->
                        val currentVal = preset.paramValue(spec, param.key)
                        if (param.kind == ReshadeParamKind.DROPDOWN && param.options.isNotEmpty()) {
                            ImGuiDropdownRow(
                                param = param,
                                value = currentVal,
                                palette = palette,
                                onSelect = { onCommitParam(param.key, it) },
                                testTag = "reshade_param_${spec.id}_${param.key}"
                            )
                        } else {
                            ImGuiDragSliderRow(
                                param = param,
                                value = currentVal,
                                palette = palette,
                                onPreview = { onPreviewParam(param.key, it) },
                                onCommit = { onCommitParam(param.key, it) },
                                testTag = "reshade_param_${spec.id}_${param.key}"
                            )
                        }
                    }

                    if (rgbTriplets.size == 3) {
                        val rSpec = rgbTriplets.first { it.kind == ReshadeParamKind.COLOR_CHANNEL_R }
                        val gSpec = rgbTriplets.first { it.kind == ReshadeParamKind.COLOR_CHANNEL_G }
                        val bSpec = rgbTriplets.first { it.kind == ReshadeParamKind.COLOR_CHANNEL_B }
                        val rVal = preset.paramValue(spec, rSpec.key)
                        val gVal = preset.paramValue(spec, gSpec.key)
                        val bVal = preset.paramValue(spec, bSpec.key)
                        ImGuiRgbColorGroup(
                            label = rSpec.label,
                            rSpec = rSpec, gSpec = gSpec, bSpec = bSpec,
                            rVal = rVal, gVal = gVal, bVal = bVal,
                            palette = palette,
                            onPreview = onPreviewParam,
                            onCommit = onCommitParam
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImGuiDragSliderRow(
    param: ReshadeParamSpec,
    value: Float,
    palette: ReshadeImGuiPalette,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    testTag: String
) {
    val latestPreview by rememberUpdatedState(onPreview)
    val latestCommit by rememberUpdatedState(onCommit)
    var localVal by remember(param.key) { mutableFloatStateOf(value) }
    var dragging by remember { mutableStateOf(false) }
    if (!dragging) {
        localVal = value
    }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val range = (param.max - param.min).coerceAtLeast(0.0001f)
    val fraction = ((localVal - param.min) / range).coerceIn(0f, 1f)

    fun quantize(raw: Float): Float {
        val clamped = raw.coerceIn(param.min, param.max)
        if (param.step <= 0f) return clamped
        val steps = ((clamped - param.min) / param.step).roundToInt()
        return (param.min + steps * param.step).coerceIn(param.min, param.max)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = param.label,
            color = palette.textSecondary,
            fontSize = 10.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.inputBg)
                    .border(1.dp, palette.borderMuted, RoundedCornerShape(3.dp))
                    .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(param.key, param.min, param.max) {
                        detectTapGestures { offset ->
                            val next = quantize(param.min + (offset.x / trackWidthPx).coerceIn(0f, 1f) * range)
                            localVal = next
                            latestCommit(next)
                        }
                    }
                    .pointerInput(param.key, param.min, param.max) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = true },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val deltaFrac = dragAmount / trackWidthPx
                                val next = quantize(localVal + deltaFrac * range)
                                localVal = next
                                latestPreview(next)
                            },
                            onDragEnd = {
                                dragging = false
                                latestCommit(localVal)
                            },
                            onDragCancel = {
                                dragging = false
                                latestCommit(localVal)
                            }
                        )
                    }
                    .testTag(testTag),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart)
                        .background(palette.blueAccent)
                )
                Text(
                    text = param.formatValue(localVal),
                    color = Color.White,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ImGuiSquareIconButton(
                icon = Icons.Default.ChevronLeft,
                contentDescription = "Decrease ${param.label}",
                palette = palette,
                onClick = {
                    val next = quantize(localVal - param.step)
                    localVal = next
                    onCommit(next)
                },
                testTag = "${testTag}_dec"
            )
            ImGuiSquareIconButton(
                icon = Icons.Default.ChevronRight,
                contentDescription = "Increase ${param.label}",
                palette = palette,
                onClick = {
                    val next = quantize(localVal + param.step)
                    localVal = next
                    onCommit(next)
                },
                testTag = "${testTag}_inc"
            )
        }
    }
}

@Composable
private fun ImGuiDropdownRow(
    param: ReshadeParamSpec,
    value: Float,
    palette: ReshadeImGuiPalette,
    onSelect: (Float) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedIdx = value.roundToInt().coerceIn(0, param.options.lastIndex)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = param.label,
            color = palette.textSecondary,
            fontSize = 10.sp
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.inputBg)
                    .border(1.dp, palette.borderMuted, RoundedCornerShape(3.dp))
                    .clickable { expanded = true }
                    .testTag(testTag)
                    .padding(start = 10.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = param.options[selectedIdx],
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(palette.blueDim, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select ${param.label}",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(palette.windowBg)
            ) {
                param.options.forEachIndexed { idx, opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt,
                                color = if (idx == selectedIdx) palette.blueActive else palette.textPrimary,
                                fontSize = 12.sp
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelect(idx.toFloat())
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ImGuiRgbColorGroup(
    label: String,
    rSpec: ReshadeParamSpec,
    gSpec: ReshadeParamSpec,
    bSpec: ReshadeParamSpec,
    rVal: Float,
    gVal: Float,
    bVal: Float,
    palette: ReshadeImGuiPalette,
    onPreview: (String, Float) -> Unit,
    onCommit: (String, Float) -> Unit
) {
    val swatchColor = Color(
        red = ((rVal - rSpec.min) / (rSpec.max - rSpec.min).coerceAtLeast(0.01f)).coerceIn(0f, 1f),
        green = ((gVal - gSpec.min) / (gSpec.max - gSpec.min).coerceAtLeast(0.01f)).coerceIn(0f, 1f),
        blue = ((bVal - bSpec.min) / (bSpec.max - bSpec.min).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .background(swatchColor, RoundedCornerShape(3.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            )
            Text(
                text = "$label  (${rSpec.formatValue(rVal)} ${gSpec.formatValue(gVal)} ${bSpec.formatValue(bVal)})",
                color = palette.textPrimary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp
            )
        }
        ImGuiDragSliderRow(rSpec, rVal, palette, { onPreview(rSpec.key, it) }, { onCommit(rSpec.key, it) }, "reshade_rgb_${rSpec.key}")
        ImGuiDragSliderRow(gSpec, gVal, palette, { onPreview(gSpec.key, it) }, { onCommit(gSpec.key, it) }, "reshade_rgb_${gSpec.key}")
        ImGuiDragSliderRow(bSpec, bVal, palette, { onPreview(bSpec.key, it) }, { onCommit(bSpec.key, it) }, "reshade_rgb_${bSpec.key}")
    }
}

@Composable
private fun ImGuiSquareIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    palette: ReshadeImGuiPalette,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(palette.blueDim)
            .border(1.dp, palette.borderMuted, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.textPrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ImGuiPillAction(
    label: String,
    active: Boolean,
    palette: ReshadeImGuiPalette,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) palette.blueActive else palette.blueDim)
            .border(1.dp, palette.blueAccent, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) Color.White else palette.textPrimary,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun NewReshadePresetDialog(
    palette: ReshadeImGuiPalette,
    onCreate: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("MyPreset.ini") }
    var cloneCurrent by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.windowBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("New ReShade Preset", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Preset filename (.ini)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.blueActive,
                        unfocusedBorderColor = palette.border,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.testTag("reshade_new_preset_name")
                )
                ReshadeCheckRow(
                    label = "Clone active preset techniques & values",
                    checked = cloneCurrent,
                    onCheckedChange = { cloneCurrent = it },
                    palette = palette,
                    testTag = "reshade_new_preset_clone"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, cloneCurrent) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.blueAccent),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.testTag("reshade_new_preset_confirm")
            ) {
                Text("Create", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

@Composable
private fun GlobalPreprocessorDialog(
    defs: Map<String, String>,
    palette: ReshadeImGuiPalette,
    onSave: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit
) {
    val editable = remember(defs) {
        mutableStateMapOf<String, String>().apply { putAll(defs) }
    }
    var newKey by remember { mutableStateOf("") }
    var newVal by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.windowBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Global Preprocessor Definitions", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                editable.keys.toList().forEach { key ->
                    OutlinedTextField(
                        value = editable[key].orEmpty(),
                        onValueChange = { editable[key] = it },
                        singleLine = true,
                        label = { Text(key, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp) },
                        textStyle = TextStyle(
                            color = palette.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.blueActive,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                HorizontalDivider(color = palette.borderMuted)
                Text("Add Custom #define", color = palette.blueActive, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newKey,
                        onValueChange = { newKey = it },
                        singleLine = true,
                        label = { Text("NAME", fontSize = 10.sp) },
                        textStyle = TextStyle(color = palette.textPrimary, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = newVal,
                        onValueChange = { newVal = it },
                        singleLine = true,
                        label = { Text("VAL", fontSize = 10.sp) },
                        textStyle = TextStyle(color = palette.textPrimary, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
                        modifier = Modifier.weight(0.8f)
                    )
                    ImGuiSquareIconButton(
                        icon = Icons.Default.Add,
                        contentDescription = "Add Preprocessor Define",
                        palette = palette,
                        onClick = {
                            val k = newKey.trim()
                            if (k.isNotEmpty()) {
                                editable[k] = newVal.trim().ifEmpty { "1" }
                                newKey = ""
                                newVal = "1"
                            }
                        },
                        testTag = "reshade_add_preproc_button"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(editable.toMap()) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.blueAccent),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text("Save & Reload", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
