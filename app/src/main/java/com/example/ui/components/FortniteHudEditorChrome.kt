package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlType
import com.example.model.VirtualControl
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

private val FortniteHudBlue = Color(0xFF0A66FF)
private val FortniteHudRed = Color(0xFFE02828)
private val FortniteDrawerBg = Color(0xEC0C121D)
private val FortniteDrawerBorder = Color(0xFF283A54)

/**
 * Fortnite Mobile HUD-inspired minimal top-center notch (`[ ⌄ ] [ Exit ]`) + smooth pull-down
 * tool tray. Keeps top-left, top-right, and side canvas corners 100% unobstructed while editing.
 */
@Composable
fun BoxScope.FortniteEditorTopNotchAndDrawer(
    profileName: String,
    layerCount: Int,
    hasUnsavedChanges: Boolean,
    isPlayTestMode: Boolean,
    isTopDrawerOpen: Boolean,
    hideFloatingTools: Boolean,
    gridSnapEnabled: Boolean,
    showAllHitboxes: Boolean,
    canUndo: Boolean,
    hasActiveTheme: Boolean,
    hasCustomBg: Boolean,
    onToggleTopDrawer: () -> Unit,
    onToggleHideTools: () -> Unit,
    onExitClick: () -> Unit,
    onSave: () -> Unit,
    onAddControl: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenGrid: () -> Unit,
    onToggleHitboxes: () -> Unit,
    onUndo: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenBg: () -> Unit,
    onOpenMeta: () -> Unit,
    onTogglePlayTest: () -> Unit
) {
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (hideFloatingTools) {
            // Ultra-minimal translucent peek handle when user chose "Hide UI"
            Surface(
                color = FortniteHudBlue.copy(alpha = 0.55f),
                shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
                    .clickable(onClick = onToggleHideTools)
                    .testTag("editor_toggle_hud_button")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "Show Editor Tools",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            return@Column
        }

        // Top-Center Fortnite Mobile HUD Notch: [ ⌄ ] [ Exit ]
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Blue pull-down drawer toggle handle
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 66.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                    .background(FortniteHudBlue)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
                    )
                    .clickable(onClick = onToggleTopDrawer)
                    .tutorialTarget(TutorialTargetIds.EDITOR_TOP_NOTCH)
                    .testTag("editor_top_drawer_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTopDrawerOpen) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                    contentDescription = if (isTopDrawerOpen) "Collapse Editor Bar" else "Expand Editor Tools",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
                if (hasUnsavedChanges && !isTopDrawerOpen) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(TurboAmber)
                    )
                }
            }

            // Red exit door button (flush top-center beside blue handle)
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 50.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                    .background(FortniteHudRed)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)
                    )
                    .clickable(onClick = onExitClick)
                    .tutorialTarget(TutorialTargetIds.EDITOR_EXIT)
                    .testTag("editor_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Exit Layout Editor",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Collapsible Pull-Down Tool Tray
        AnimatedVisibility(
            visible = isTopDrawerOpen,
            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
        ) {
            Surface(
                color = FortniteDrawerBg,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .widthIn(max = 640.dp)
                    .border(1.dp, FortniteDrawerBorder, RoundedCornerShape(18.dp))
                    .testTag("editor_top_drawer_panel")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header row: Profile Name + Save + Play-Test
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profileName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isPlayTestMode) {
                                    "Play-Test Mode Active"
                                } else if (hasUnsavedChanges) {
                                    "Unsaved changes • Tap Save"
                                } else {
                                    "All changes saved"
                                },
                                color = if (hasUnsavedChanges) TurboAmber else Color(0xFF9FB0C7),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = onSave,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (hasUnsavedChanges) GeForceLime else Color(0xFF233044),
                                contentColor = if (hasUnsavedChanges) Color(0xFF071018) else Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("editor_save_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (hasUnsavedChanges) "Save" else "Saved",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = onTogglePlayTest,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPlayTestMode) FortniteHudRed else FortniteHudBlue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .tutorialTarget(TutorialTargetIds.EDITOR_PLAYTEST)
                                .testTag("editor_playtest_toggle")
                        ) {
                            Icon(
                                imageVector = if (isPlayTestMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (isPlayTestMode) "Edit" else "Test",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Compact horizontal tool strip
                    if (!isPlayTestMode) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "tool_add") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.Add,
                                    label = "Add",
                                    tint = GeForceLime,
                                    highlighted = false,
                                    testTag = "editor_add_control_button",
                                    onClick = onAddControl
                                )
                            }
                            item(key = "tool_layers") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.Layers,
                                    label = if (layerCount > 1) "Layers ($layerCount)" else "Layers",
                                    tint = if (layerCount > 1) GeForceLime else TacticalCyan,
                                    highlighted = layerCount > 1,
                                    testTag = "editor_layers_button",
                                    onClick = onOpenLayers
                                )
                            }
                            item(key = "tool_grid") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.GridOn,
                                    label = "Grid",
                                    tint = if (gridSnapEnabled) FortniteHudBlue else Color(0xFFB3C2D6),
                                    highlighted = gridSnapEnabled,
                                    testTag = "editor_grid_settings_button",
                                    onClick = onOpenGrid
                                )
                            }
                            item(key = "tool_hitboxes") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.CropFree,
                                    label = "Hitbox",
                                    tint = if (showAllHitboxes) TurboAmber else Color(0xFFB3C2D6),
                                    highlighted = showAllHitboxes,
                                    testTag = "editor_toggle_hitboxes_button",
                                    onClick = onToggleHitboxes
                                )
                            }
                            if (canUndo) {
                                item(key = "tool_undo") {
                                    EditorDrawerToolTile(
                                        icon = Icons.AutoMirrored.Filled.Undo,
                                        label = "Undo",
                                        tint = Color.White,
                                        highlighted = false,
                                        testTag = "editor_undo_button",
                                        onClick = onUndo
                                    )
                                }
                            }
                            item(key = "tool_theme") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.Palette,
                                    label = "Theme",
                                    tint = if (hasActiveTheme) GeForceLime else Color(0xFFB3C2D6),
                                    highlighted = hasActiveTheme,
                                    testTag = "editor_theme_preset_button",
                                    onClick = onOpenTheme
                                )
                            }
                            item(key = "tool_bg") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.Image,
                                    label = "Bg",
                                    tint = if (hasCustomBg) TacticalCyan else Color(0xFFB3C2D6),
                                    highlighted = hasCustomBg,
                                    testTag = "editor_custom_bg_button",
                                    onClick = onOpenBg
                                )
                            }
                            item(key = "tool_meta") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.Edit,
                                    label = "Info",
                                    tint = TacticalCyan,
                                    highlighted = false,
                                    testTag = "editor_meta_button",
                                    onClick = onOpenMeta
                                )
                            }
                            item(key = "tool_hide") {
                                EditorDrawerToolTile(
                                    icon = Icons.Default.VisibilityOff,
                                    label = "Hide",
                                    tint = Color(0xFFB3C2D6),
                                    highlighted = false,
                                    testTag = "editor_toggle_hud_button",
                                    onClick = onToggleHideTools
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorDrawerToolTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) tint.copy(alpha = 0.16f) else Color(0xFF172030),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 58.dp, minHeight = 54.dp)
            .border(
                width = 1.dp,
                color = if (highlighted) tint.copy(alpha = 0.65f) else Color(0xFF28364C),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .tutorialTarget(testTag)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Fortnite Mobile HUD-inspired bottom-right blue `^` toggle tab + collapsible Selected Control
 * Quick-Action Dock. Shifts gracefully to bottom-left if the selected control sits near the
 * bottom-right corner so it never overlaps the active button.
 */
@Composable
fun BoxScope.FortniteBottomControlInspectorDock(
    selected: VirtualControl,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRebind: () -> Unit,
    onOpenMirrorRegion: () -> Unit,
    onOpenInspector: () -> Unit,
    onDuplicate: () -> Unit,
    onMirror: () -> Unit,
    onNudge: (dxPercent: Float, dyPercent: Float) -> Unit,
    onRequestDelete: () -> Unit,
    onDeselect: () -> Unit
) {
    val accentColor = Color(selected.accent.hex)
    val isSpecialExtraControl = selected.controlType == ControlType.INVISIBLE_TOUCHPAD ||
        selected.controlType == ControlType.CANCEL_AIM ||
        selected.controlType == ControlType.LAYER_TOGGLE ||
        selected.controlType == ControlType.RADIAL_WHEEL ||
        selected.controlType == ControlType.SCREEN_MIRROR

    val avoidBottomRight = selected.xPercent > 0.72f && selected.yPercent > 0.72f
    val tabAlignment = if (avoidBottomRight) Alignment.BottomStart else Alignment.BottomEnd

    Column(
        modifier = Modifier
            .align(if (isExpanded) Alignment.BottomCenter else tabAlignment)
            .padding(horizontal = 8.dp),
        horizontalAlignment = if (isExpanded) {
            Alignment.CenterHorizontally
        } else if (avoidBottomRight) {
            Alignment.Start
        } else {
            Alignment.End
        }
    ) {
        // Collapsible Selected Control Action Bar
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut()
        ) {
            Surface(
                color = FortniteDrawerBg,
                shape = RoundedCornerShape(18.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .widthIn(max = 680.dp)
                    .border(1.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .testTag("editor_bottom_inspector_panel")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selected.label.ifBlank { selected.binding.codeLabel },
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selected.binding.codeLabel} • ${selected.controlType.displayName}",
                                color = Color(0xFF9FB0C7),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }

                        // Fine-nudge compact D-pad
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onNudge(-0.005f, 0f) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Nudge Left",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onNudge(0f, -0.005f) }) {
                                Icon(
                                    Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Nudge Up",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onNudge(0f, 0.005f) }) {
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Nudge Down",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onNudge(0.005f, 0f) }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Nudge Right",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = onDeselect) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Deselect",
                                    tint = Color(0xFF9FB0C7),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isSpecialExtraControl) {
                            item(key = "act_bind") {
                                OutlinedButton(
                                    onClick = onRebind,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tutorialTarget(TutorialTargetIds.EDITOR_REBIND)
                                        .testTag("editor_rebind_button")
                                ) {
                                    Text("Bind", fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }

                        if (selected.controlType == ControlType.SCREEN_MIRROR || selected.mirrorConfig?.enabled == true) {
                            item(key = "act_region") {
                                OutlinedButton(
                                    onClick = onOpenMirrorRegion,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("editor_mirror_region_quick_button")
                                ) {
                                    Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(16.dp), tint = TacticalCyan)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Region", fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }

                        item(key = "act_style") {
                            Button(
                                onClick = onOpenInspector,
                                colors = ButtonDefaults.buttonColors(containerColor = FortniteHudBlue, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .tutorialTarget(TutorialTargetIds.EDITOR_STYLE)
                                    .testTag("editor_customize_button")
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (isSpecialExtraControl) "Setup" else "Style", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        item(key = "act_dup") {
                            IconButton(
                                onClick = onDuplicate,
                                modifier = Modifier.testTag("editor_duplicate_control_button")
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Duplicate",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        item(key = "act_mirror") {
                            IconButton(
                                onClick = onMirror,
                                modifier = Modifier.testTag("editor_mirror_control_button")
                            ) {
                                Icon(
                                    Icons.Default.Flip,
                                    contentDescription = "Mirror Horizontally",
                                    tint = TacticalCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        item(key = "act_delete") {
                            IconButton(
                                onClick = onRequestDelete,
                                modifier = Modifier.testTag("editor_delete_control_button")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete Control",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fortnite Bottom-Right Blue `^` Toggle Handle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isExpanded) {
                Surface(
                    color = FortniteDrawerBg.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .border(
                            1.dp,
                            accentColor.copy(alpha = 0.55f),
                            RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                        )
                        .clickable(onClick = onToggleExpanded)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selected.label.ifBlank { selected.binding.codeLabel },
                            color = accentColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 62.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                    .background(FortniteHudBlue)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
                    )
                    .clickable(onClick = onToggleExpanded)
                    .tutorialTarget(TutorialTargetIds.EDITOR_BOTTOM_INSPECTOR)
                    .testTag("editor_bottom_drawer_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Default.KeyboardArrowDown
                    } else {
                        Icons.Default.KeyboardArrowUp
                    },
                    contentDescription = if (isExpanded) "Collapse Button Controls" else "Expand Button Controls",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
