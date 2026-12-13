package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.model.ControllerProfile
import com.example.model.LAYER_ID_MAIN
import com.example.model.LayoutLayer
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber

/**
 * Shared Layers manager sheet for both Layout Studio and Web Player Live Studio.
 * Displays layers visually from highest Z-order (top) down to lowest (Invisible Touchpad pinned at bottom).
 */
@Composable
fun LayoutLayersSheetContent(
    profile: ControllerProfile,
    activeLayerId: String,
    editorHiddenLayerIds: Set<String>,
    onSelectActiveLayer: (String) -> Unit,
    onAddLayer: (name: String) -> Unit,
    onRenameLayer: (layerId: String, newName: String) -> Unit,
    onDeleteLayer: (layerId: String) -> Unit,
    onToggleEditorVisibility: (layerId: String) -> Unit,
    onToggleDefaultVisible: (layerId: String) -> Unit,
    onToggleLocked: (layerId: String) -> Unit,
    onMoveLayer: (layerId: String, moveUp: Boolean) -> Unit,
    onClose: () -> Unit
) {
    val layersTopToBottom = remember(profile.layers, profile.controls) {
        profile.resolvedLayers().sortedByDescending { it.zOrder }
    }
    val nonBgLayers = remember(layersTopToBottom) {
        layersTopToBottom.filter { !it.isBackgroundTouchpadLayer }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var renamingLayer by remember { mutableStateOf<LayoutLayer?>(null) }
    var deletingLayer by remember { mutableStateOf<LayoutLayer?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = GeForceLime,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text("Layout Layers", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Higher layers appear above lower ones. Hide a layer at game start to toggle it with Layer Switch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { showAddDialog = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("layers_add_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Layer")
            }
            TextButton(onClick = onClose, modifier = Modifier.testTag("layers_done_button")) {
                Text("Done")
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(layersTopToBottom, key = { _, layer -> layer.id }) { _, layer ->
                val controlCount = profile.controls.count { profile.effectiveLayerIdFor(it) == layer.id }
                val isActive = !layer.isBackgroundTouchpadLayer && activeLayerId == layer.id
                val isHiddenInEditor = layer.id in editorHiddenLayerIds
                val nonBgIndex = nonBgLayers.indexOfFirst { it.id == layer.id }
                val canMoveUp = !layer.isBackgroundTouchpadLayer && nonBgIndex > 0
                val canMoveDown = !layer.isBackgroundTouchpadLayer && nonBgIndex >= 0 && nonBgIndex < nonBgLayers.lastIndex
                val canDelete = !layer.isBackgroundTouchpadLayer && layer.id != LAYER_ID_MAIN && nonBgLayers.size > 1

                val borderColor = when {
                    layer.isBackgroundTouchpadLayer -> TacticalCyan.copy(alpha = 0.55f)
                    isActive -> GeForceLime
                    else -> MaterialTheme.colorScheme.outlineVariant
                }

                Surface(
                    color = if (isActive) {
                        GeForceLime.copy(alpha = 0.10f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(if (isActive) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable(enabled = !layer.isBackgroundTouchpadLayer) {
                            onSelectActiveLayer(layer.id)
                        }
                        .testTag("layer_row_${layer.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            layer.isBackgroundTouchpadLayer -> TacticalCyan.copy(alpha = 0.16f)
                                            isActive -> GeForceLime.copy(alpha = 0.22f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (layer.isBackgroundTouchpadLayer) Icons.Default.TouchApp else Icons.Default.Layers,
                                    contentDescription = null,
                                    tint = when {
                                        layer.isBackgroundTouchpadLayer -> TacticalCyan
                                        isActive -> GeForceLime
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = layer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Text(
                                            text = "ACTIVE",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = GeForceLime
                                        )
                                    } else if (layer.isBackgroundTouchpadLayer) {
                                        Text(
                                            text = "BOTTOM",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TacticalCyan
                                        )
                                    }
                                }
                                Text(
                                    text = "$controlCount control${if (controlCount == 1) "" else "s"}" +
                                        when {
                                            layer.isBackgroundTouchpadLayer -> " • Always behind all buttons"
                                            isHiddenInEditor -> " • Hidden (invisible at start)"
                                            layer.defaultVisible -> " • Visible at game start"
                                            else -> " • Hidden until Layer Switch pressed"
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { onToggleEditorVisibility(layer.id) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("layer_eye_${layer.id}")
                            ) {
                                Icon(
                                    imageVector = if (isHiddenInEditor) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isHiddenInEditor) "Show in Studio" else "Hide in Studio",
                                    tint = if (isHiddenInEditor) MaterialTheme.colorScheme.onSurfaceVariant else TacticalCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { onToggleLocked(layer.id) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("layer_lock_${layer.id}")
                            ) {
                                Icon(
                                    imageVector = if (layer.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = if (layer.isLocked) "Unlock layer" else "Lock layer",
                                    tint = if (layer.isLocked) TurboAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        if (!layer.isBackgroundTouchpadLayer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = layer.defaultVisible,
                                    onClick = { onToggleDefaultVisible(layer.id) },
                                    label = {
                                        Text(
                                            text = if (layer.defaultVisible) "Start: ON" else "Start: OFF",
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("layer_start_visible_${layer.id}")
                                )
                                Spacer(Modifier.weight(1f))
                                IconButton(
                                    onClick = { renamingLayer = layer },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename Layer", modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = { onMoveLayer(layer.id, true) },
                                    enabled = canMoveUp,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move Layer Up", modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = { onMoveLayer(layer.id, false) },
                                    enabled = canMoveDown,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move Layer Down", modifier = Modifier.size(17.dp))
                                }
                                if (canDelete) {
                                    IconButton(
                                        onClick = { deletingLayer = layer },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("layer_delete_${layer.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Delete Layer",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newName by remember { mutableStateOf("Layer ${nonBgLayers.size + 1}") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Layer") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(24) },
                    label = { Text("Layer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddLayer(newName.trim().ifBlank { "Layer ${nonBgLayers.size + 1}" })
                        showAddDialog = false
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    renamingLayer?.let { target ->
        var editName by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renamingLayer = null },
            title = { Text("Rename Layer") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it.take(24) },
                    label = { Text("Layer Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameLayer(target.id, editName.trim().ifBlank { target.name })
                        renamingLayer = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingLayer = null }) { Text("Cancel") }
            }
        )
    }

    deletingLayer?.let { target ->
        val count = profile.controls.count { profile.effectiveLayerIdFor(it) == target.id }
        ConfirmDeleteDialog(
            title = "Delete Layer?",
            message = if (count > 0) {
                "Delete \"${target.name}\"? Its $count control${if (count == 1) "" else "s"} will be moved back to Layer 1."
            } else {
                "Delete \"${target.name}\"? This cannot be undone."
            },
            onConfirm = {
                onDeleteLayer(target.id)
                deletingLayer = null
            },
            onDismiss = { deletingLayer = null }
        )
    }
}
