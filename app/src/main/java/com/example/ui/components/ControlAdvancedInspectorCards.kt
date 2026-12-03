package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CommandCatalog
import com.example.model.InputBinding
import com.example.model.RadialWheelSlot
import com.example.model.VirtualControl
import com.example.ui.theme.GeForceLime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import com.example.util.ButtonImageCodec
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class DualActionPickerTarget {
    HOLD,
    DOUBLE_TAP,
    COMBO_EXTRA
}

@Composable
fun AnalogMovementModesCard(
    control: VirtualControl,
    onChange: (VirtualControl) -> Unit
) {
    val shiftBinding = remember { CommandCatalog.findById("key_shift") }
    val l3Binding = remember { CommandCatalog.findById("btn_l3") }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (control.floatingAnalogEnabled || control.autoSprintEnabled) {
                    GeForceLime.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                    contentDescription = null,
                    tint = GeForceLime,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Floating Stick & Auto-Sprint",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = GeForceLime
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating / Dynamic Center", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Stick snaps to wherever your thumb touches inside its zone instead of a fixed center",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = control.floatingAnalogEnabled,
                    onCheckedChange = { onChange(control.copy(floatingAnalogEnabled = it)) },
                    modifier = Modifier.testTag("inspector_floating_analog_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Sprint Lock (Drag Up)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Push past the top rim to lock hands-free forward run. Touch the stick again to cancel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = control.autoSprintEnabled,
                    onCheckedChange = { onChange(control.copy(autoSprintEnabled = it)) },
                    modifier = Modifier.testTag("inspector_auto_sprint_switch")
                )
            }

            if (control.autoSprintEnabled) {
                Text(
                    text = "Bonus Sprint Key While Locked",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = control.autoSprintBonusBinding == null,
                            onClick = { onChange(control.copy(autoSprintBonusBinding = null)) },
                            label = { Text("Forward Only", fontSize = 11.sp) },
                            modifier = Modifier.testTag("auto_sprint_bonus_none")
                        )
                    }
                    item {
                        FilterChip(
                            selected = control.autoSprintBonusBinding?.id == shiftBinding.id,
                            onClick = { onChange(control.copy(autoSprintBonusBinding = shiftBinding)) },
                            label = { Text("Hold SHIFT", fontSize = 11.sp) },
                            modifier = Modifier.testTag("auto_sprint_bonus_shift")
                        )
                    }
                    item {
                        FilterChip(
                            selected = control.autoSprintBonusBinding?.id == l3Binding.id,
                            onClick = { onChange(control.copy(autoSprintBonusBinding = l3Binding)) },
                            label = { Text("Hold L3", fontSize = 11.sp) },
                            modifier = Modifier.testTag("auto_sprint_bonus_l3")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RadialWheelSlotsCard(
    control: VirtualControl,
    onChange: (VirtualControl) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slots = remember(control.radialSlots) {
        control.radialSlots.ifEmpty { CommandCatalog.defaultRadialWheelSlots() }
    }
    val latestControl by rememberUpdatedState(control)
    val latestSlots by rememberUpdatedState(slots)
    val latestOnChange by rememberUpdatedState(onChange)

    var pickingIndex by remember { mutableStateOf<Int?>(null) }
    var imagePickingIndex by remember { mutableStateOf<Int?>(null) }

    val hasActivityResultRegistry = LocalActivityResultRegistryOwner.current != null
    val launchSlotImagePicker: ((Int) -> Unit)? = if (hasActivityResultRegistry) {
        val slotImagePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri: Uri? ->
            val idx = imagePickingIndex
            imagePickingIndex = null
            if (uri != null && idx != null && idx in latestSlots.indices) {
                scope.launch {
                    ButtonImageCodec.encodeUriToBase64(
                        context = context,
                        uri = uri,
                        cropSquare = true,
                        maxDimPx = 128,
                        maxEncodedBytes = 24_000
                    ).onSuccess { encoded ->
                        val updated = latestSlots.toMutableList()
                        if (idx in updated.indices) {
                            updated[idx] = updated[idx].copy(customImageBase64 = encoded)
                            latestOnChange(latestControl.copy(radialSlots = updated))
                        }
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Unable to load slot image",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
        val triggerPicker: (Int) -> Unit = { index ->
            imagePickingIndex = index
            slotImagePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        triggerPicker
    } else {
        null
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, Color(0xFFB388FF).copy(alpha = 0.65f), MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DonutLarge,
                        contentDescription = null,
                        tint = Color(0xFFB388FF),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Radial Wheel Slots (${slots.size}/8)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB388FF)
                    )
                }
                if (slots.size < 8) {
                    OutlinedButton(
                        onClick = {
                            val nextIdx = slots.size + 1
                            val defaultKey = CommandCatalog.findById("key_$nextIdx")
                            val updated = slots + RadialWheelSlot(
                                label = defaultKey.codeLabel,
                                binding = defaultKey
                            )
                            onChange(control.copy(radialSlots = updated))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("radial_add_slot_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Slot", fontSize = 11.sp)
                    }
                }
            }

            Text(
                text = "Hold the wheel anywhere — it opens in the center of the screen while tracking your thumb. Tap any slot's icon box to upload a custom image.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            slots.forEachIndexed { index, slot ->
                val slotBitmap = remember(slot.customImageBase64) {
                    ButtonImageCodec.decodeBase64ToImageBitmap(slot.customImageBase64)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "#${index + 1}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color(0xFFB388FF),
                        modifier = Modifier.width(20.dp)
                    )

                    // Slot custom image thumbnail picker
                    Box(modifier = Modifier.size(44.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0A0F18))
                                .border(
                                    width = if (slotBitmap != null) 1.5.dp else 1.dp,
                                    color = if (slotBitmap != null) Color(0xFFB388FF) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (launchSlotImagePicker != null) {
                                        launchSlotImagePicker(index)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Edit slot images in Layout Studio or Web Player",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .testTag("radial_slot_image_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (slotBitmap != null) {
                                Image(
                                    bitmap = slotBitmap,
                                    contentDescription = "Slot ${index + 1} custom image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = "Upload image for slot ${index + 1}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (slotBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xDD1A1F2B))
                                    .border(1.dp, Color(0xFFFF5277), CircleShape)
                                    .clickable {
                                        val updated = slots.toMutableList()
                                        updated[index] = slot.copy(customImageBase64 = null)
                                        onChange(control.copy(radialSlots = updated))
                                    }
                                    .testTag("radial_slot_clear_image_$index"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove slot ${index + 1} image",
                                    tint = Color(0xFFFF5277),
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = slot.label,
                        onValueChange = { newText ->
                            val updated = slots.toMutableList()
                            updated[index] = slot.copy(label = newText.take(10))
                            onChange(control.copy(radialSlots = updated))
                        },
                        placeholder = {
                            Text(
                                text = if (slotBitmap != null) "Icon only" else slot.binding.codeLabel,
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("radial_slot_label_$index")
                    )
                    OutlinedButton(
                        onClick = { pickingIndex = index },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("radial_slot_bind_$index")
                    ) {
                        Text(
                            text = slot.binding.codeLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (slots.size > 4) {
                        IconButton(
                            onClick = {
                                val updated = slots.toMutableList().apply { removeAt(index) }
                                onChange(control.copy(radialSlots = updated))
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("radial_slot_remove_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove slot ${index + 1}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    val activeIdx = pickingIndex
    if (activeIdx != null && activeIdx in slots.indices) {
        AlertDialog(
            onDismissRequest = { pickingIndex = null },
            title = { Text("Bind Radial Slot #${activeIdx + 1}") },
            text = {
                CommandPickerSheetContent(
                    title = "Pick Key",
                    includeClusters = false,
                    onPick = { picked ->
                        val updated = slots.toMutableList()
                        val oldSlot = updated[activeIdx]
                        val nextLabel = if (oldSlot.customImageBase64 == null &&
                            (oldSlot.label.isBlank() || oldSlot.label == oldSlot.binding.codeLabel)
                        ) {
                            picked.codeLabel
                        } else {
                            oldSlot.label
                        }
                        updated[activeIdx] = oldSlot.copy(label = nextLabel, binding = picked)
                        onChange(control.copy(radialSlots = updated))
                        pickingIndex = null
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { pickingIndex = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DualActionAndComboCard(
    control: VirtualControl,
    onChange: (VirtualControl) -> Unit
) {
    var pickerTarget by remember { mutableStateOf<DualActionPickerTarget?>(null) }
    val hasAnyFeature = control.holdBinding != null ||
        control.doubleTapBinding != null ||
        control.comboExtraBindings.isNotEmpty()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (hasAnyFeature) TurboAmber.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.medium
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ElectricBolt,
                    contentDescription = null,
                    tint = TurboAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Dual Actions & Multi-Key Combo",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TurboAmber
                )
            }
            Text(
                text = "Bind a second action on Hold or Double-Tap, or fire up to 4 keys together with one button.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Hold Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hold Action", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = control.holdBinding?.let { "Holding triggers ${it.codeLabel} (${it.commandTitle})" }
                            ?: "Optional — e.g. Tap = Reload, Hold = Swap",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickerTarget = DualActionPickerTarget.HOLD },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("inspector_pick_hold_binding")
                    ) {
                        Text(control.holdBinding?.codeLabel ?: "Set Hold", fontSize = 11.sp)
                    }
                    if (control.holdBinding != null) {
                        IconButton(
                            onClick = { onChange(control.copy(holdBinding = null)) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("inspector_clear_hold_binding")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Hold Action", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (control.holdBinding != null) {
                var holdMsDraft by remember(control.id) { mutableFloatStateOf(control.dualActionHoldMs.toFloat().coerceIn(150f, 600f)) }
                var holdMsDragging by remember(control.id) { mutableStateOf(false) }
                LaunchedEffect(control.dualActionHoldMs, holdMsDragging) {
                    if (!holdMsDragging) holdMsDraft = control.dualActionHoldMs.toFloat().coerceIn(150f, 600f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Hold Threshold", style = MaterialTheme.typography.bodySmall)
                    Text("${holdMsDraft.roundToInt()} ms", style = MaterialTheme.typography.labelMedium, color = TurboAmber)
                }
                SmoothSlider(
                    value = control.dualActionHoldMs.toFloat().coerceIn(150f, 600f),
                    onValueChange = { v ->
                        holdMsDragging = true
                        holdMsDraft = v
                    },
                    onValueChangeFinished = { v ->
                        holdMsDragging = false
                        val ms = v.roundToInt().coerceIn(150, 600)
                        holdMsDraft = ms.toFloat()
                        onChange(control.copy(dualActionHoldMs = ms))
                    },
                    valueRange = 150f..600f,
                    accentColor = TurboAmber
                )
            }

            // Double-Tap Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Double-Tap Action", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = control.doubleTapBinding?.let { "Double-tap fires ${it.codeLabel} (${it.commandTitle})" }
                            ?: "Optional — e.g. Tap = Crouch, Double-Tap = Prone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickerTarget = DualActionPickerTarget.DOUBLE_TAP },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("inspector_pick_double_tap_binding")
                    ) {
                        Text(control.doubleTapBinding?.codeLabel ?: "Set 2x Tap", fontSize = 11.sp)
                    }
                    if (control.doubleTapBinding != null) {
                        IconButton(
                            onClick = { onChange(control.copy(doubleTapBinding = null)) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("inspector_clear_double_tap_binding")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear Double-Tap Action", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Multi-Key Simultaneous Combo Chord
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Multi-Key Combo Chord", style = MaterialTheme.typography.bodyMedium)
                    if (control.comboExtraBindings.size < 3) {
                        OutlinedButton(
                            onClick = { pickerTarget = DualActionPickerTarget.COMBO_EXTRA },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("inspector_add_combo_key")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Key", fontSize = 11.sp)
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = TacticalCyan.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, TacticalCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = control.binding.codeLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TacticalCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                    control.comboExtraBindings.forEachIndexed { idx, extra ->
                        Surface(
                            color = TurboAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .border(1.dp, TurboAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = control.comboExtraBindings.toMutableList().apply { removeAt(idx) }
                                    onChange(control.copy(comboExtraBindings = next))
                                }
                                .testTag("inspector_remove_combo_key_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "+ ${extra.codeLabel}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = TurboAmber
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove ${extra.codeLabel}",
                                    tint = TurboAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
                if (control.comboExtraBindings.isNotEmpty()) {
                    Text(
                        text = "Tap any amber chip to remove it from the combo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val target = pickerTarget
    if (target != null) {
        val dialogTitle = when (target) {
            DualActionPickerTarget.HOLD -> "Pick Hold Action Key"
            DualActionPickerTarget.DOUBLE_TAP -> "Pick Double-Tap Key"
            DualActionPickerTarget.COMBO_EXTRA -> "Add Simultaneous Combo Key"
        }
        AlertDialog(
            onDismissRequest = { pickerTarget = null },
            title = { Text(dialogTitle) },
            text = {
                CommandPickerSheetContent(
                    title = dialogTitle,
                    includeClusters = false,
                    onPick = { picked ->
                        when (target) {
                            DualActionPickerTarget.HOLD -> onChange(control.copy(holdBinding = picked))
                            DualActionPickerTarget.DOUBLE_TAP -> onChange(control.copy(doubleTapBinding = picked))
                            DualActionPickerTarget.COMBO_EXTRA -> {
                                if (control.comboExtraBindings.size < 3 &&
                                    control.comboExtraBindings.none { it.id == picked.id } &&
                                    picked.id != control.binding.id
                                ) {
                                    onChange(control.copy(comboExtraBindings = control.comboExtraBindings + picked))
                                }
                            }
                        }
                        pickerTarget = null
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { pickerTarget = null }) { Text("Cancel") }
            }
        )
    }
}
