package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.filter.GameFilterBridge
import com.example.model.ReshadeIniCodec
import com.example.model.ReshadeIniImportReport
import com.example.model.ReshadePreset
import com.example.model.ReshadeUiStyle
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Dynamic ImGui-style color palette matching desktop ReShade's Settings -> Style options.
 */
data class ReshadeImGuiPalette(
    val windowBg: Color,
    val paneBg: Color,
    val inputBg: Color,
    val cardBg: Color,
    val border: Color,
    val borderMuted: Color,
    val blueAccent: Color,
    val blueActive: Color,
    val blueDim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val perfGreen: Color,
    val warnAmber: Color,
    val errorRed: Color
)

fun reshadePaletteFor(style: ReshadeUiStyle): ReshadeImGuiPalette = when (style) {
    ReshadeUiStyle.CLASSIC_DARK -> ReshadeImGuiPalette(
        windowBg = Color(0xF5181B20),
        paneBg = Color(0xFF101317),
        inputBg = Color(0xFF0E1115),
        cardBg = Color(0xFF14181E),
        border = Color(0xFF334154),
        borderMuted = Color(0xFF252E3B),
        blueAccent = Color(0xFF3A67A8),
        blueActive = Color(0xFF4B82CE),
        blueDim = Color(0xFF233856),
        textPrimary = Color(0xFFE6ECF5),
        textSecondary = Color(0xFF96A5BA),
        textMuted = Color(0xFF667488),
        perfGreen = Color(0xFF5AD27D),
        warnAmber = Color(0xFFE5B44B),
        errorRed = Color(0xFFE56B6F)
    )
    ReshadeUiStyle.MIDNIGHT_BLUE -> ReshadeImGuiPalette(
        windowBg = Color(0xF5121826),
        paneBg = Color(0xFF0C111C),
        inputBg = Color(0xFF090D16),
        cardBg = Color(0xFF131B2B),
        border = Color(0xFF2D436B),
        borderMuted = Color(0xFF1F2F4C),
        blueAccent = Color(0xFF2D76D6),
        blueActive = Color(0xFF4F9BFF),
        blueDim = Color(0xFF1C355E),
        textPrimary = Color(0xFFEAF2FF),
        textSecondary = Color(0xFF8FAAD4),
        textMuted = Color(0xFF5D769C),
        perfGreen = Color(0xFF4CE08A),
        warnAmber = Color(0xFFF0BE52),
        errorRed = Color(0xFFFF6B78)
    )
    ReshadeUiStyle.LIGHT -> ReshadeImGuiPalette(
        windowBg = Color(0xF7ECEFF4),
        paneBg = Color(0xFFE2E7EF),
        inputBg = Color(0xFFF7F9FC),
        cardBg = Color(0xFFE8EDF5),
        border = Color(0xFFB3C0D4),
        borderMuted = Color(0xFFC8D2E2),
        blueAccent = Color(0xFF2E63B3),
        blueActive = Color(0xFF1F53A3),
        blueDim = Color(0xFFD0DFF4),
        textPrimary = Color(0xFF161D29),
        textSecondary = Color(0xFF445269),
        textMuted = Color(0xFF6E7C94),
        perfGreen = Color(0xFF1B8A45),
        warnAmber = Color(0xFFB37B0A),
        errorRed = Color(0xFFC93842)
    )
    ReshadeUiStyle.SOLARIZED_DARK -> ReshadeImGuiPalette(
        windowBg = Color(0xF5002B36),
        paneBg = Color(0xFF073642),
        inputBg = Color(0xFF00212B),
        cardBg = Color(0xFF0A3D4A),
        border = Color(0xFF2E616E),
        borderMuted = Color(0xFF1A4B57),
        blueAccent = Color(0xFF268BD2),
        blueActive = Color(0xFF2AA198),
        blueDim = Color(0xFF114B59),
        textPrimary = Color(0xFFEEE8D5),
        textSecondary = Color(0xFF93A1A1),
        textMuted = Color(0xFF657B83),
        perfGreen = Color(0xFF859900),
        warnAmber = Color(0xFFB58900),
        errorRed = Color(0xFFDC322F)
    )
    ReshadeUiStyle.HIGH_CONTRAST -> ReshadeImGuiPalette(
        windowBg = Color(0xFA050608),
        paneBg = Color(0xFF000000),
        inputBg = Color(0xFF0B0E14),
        cardBg = Color(0xFF0D1118),
        border = Color(0xFF66B2FF),
        borderMuted = Color(0xFF3A5A82),
        blueAccent = Color(0xFF0077FF),
        blueActive = Color(0xFF33A3FF),
        blueDim = Color(0xFF0D2D57),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFD0DEF0),
        textMuted = Color(0xFF8FA6C4),
        perfGreen = Color(0xFF4AFF88),
        warnAmber = Color(0xFFFFD24A),
        errorRed = Color(0xFFFF5A66)
    )
}

/**
 * Full ReShade `.ini` File & Clipboard Import / Export Dialog.
 * Supports:
 * - Zero-permission Storage Access Framework (SAF) file picker to import real `.ini` presets
 *   downloaded from Nexus Mods, TheLazy, SweetFX, qUINT, or Discord.
 * - SAF file saver to export genuine PC ReShade-compatible `.ini` files.
 * - Android Share Sheet, Clipboard Copy / Paste, and detailed shader compatibility report.
 */
@Composable
internal fun ReshadeIniCodecDialog(
    preset: ReshadePreset,
    palette: ReshadeImGuiPalette,
    onImportPreset: (ReshadeIniImportReport, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hasActivityRegistry = LocalActivityResultRegistryOwner.current != null

    val exported = remember(preset) { ReshadeIniCodec.exportIni(preset) }
    var textValue by remember(preset) { mutableStateOf(exported) }
    var targetFileName by remember(preset) { mutableStateOf(preset.name) }
    var addAsNewPreset by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var lastReport by remember { mutableStateOf<ReshadeIniImportReport?>(null) }

    fun parseAndPreview(raw: String, suggestedName: String): ReshadeIniImportReport? {
        val result = ReshadeIniCodec.importIniWithReport(raw, suggestedName)
        return result.fold(
            onSuccess = { report ->
                lastReport = report
                errorMsg = null
                statusMsg = report.summaryLine()
                report
            },
            onFailure = { err ->
                lastReport = null
                statusMsg = null
                errorMsg = err.localizedMessage ?: "Invalid ReShade .ini preset"
                null
            }
        )
    }

    // SAF launchers only attach when hosted in an Activity (Studio & Web Play); gracefully skipped in WindowManager overlay service
    val openIniLauncher = if (hasActivityRegistry) {
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                val (fileName, content) = readIniFromUri(context, uri)
                if (content != null) {
                    val resolvedName = fileName?.ifBlank { "Imported.ini" } ?: "Imported.ini"
                    targetFileName = resolvedName
                    textValue = content
                    parseAndPreview(content, resolvedName)
                } else {
                    errorMsg = "Could not read selected .ini file."
                }
            }
        }
    } else {
        null
    }

    val exportIniLauncher = if (hasActivityRegistry) {
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) {
                val ok = writeIniToUri(context, uri, textValue)
                if (ok) {
                    statusMsg = "Exported ${preset.name} to device storage"
                    errorMsg = null
                    GameFilterBridge.appendReshadeLog("INFO", "Exported desktop ReShade preset: ${preset.name}")
                } else {
                    errorMsg = "Failed to save .ini file to selected location."
                }
            }
        }
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.windowBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = "ReShade Preset .ini I/O",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Load any real ReShade .ini preset from Nexus Mods, SweetFX, qUINT, or Discord — or export a PC-compatible .ini file.",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    lineHeight = 14.sp
                )

                // File I/O Action Row (SAF Open / SAF Save / Share)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (openIniLauncher != null) {
                        Button(
                            onClick = { openIniLauncher.launch(arrayOf("*/*")) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.blueAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reshade_pick_ini_file_button")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open .ini", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (exportIniLauncher != null) {
                        Button(
                            onClick = { exportIniLauncher.launch(preset.name) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.blueDim,
                                contentColor = palette.textPrimary
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reshade_save_ini_file_button")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save .ini", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Quick Clipboard & Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = palette.paneBg,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                val clipText = clipboard.getText()?.text.orEmpty()
                                if (clipText.isNotBlank()) {
                                    textValue = clipText
                                    targetFileName = "Pasted_Preset.ini"
                                    parseAndPreview(clipText, targetFileName)
                                } else {
                                    errorMsg = "Clipboard is empty."
                                }
                            }
                            .testTag("reshade_paste_ini_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = palette.blueActive, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Paste", color = palette.textPrimary, fontSize = 11.sp)
                        }
                    }

                    Surface(
                        color = palette.paneBg,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(textValue))
                                statusMsg = "Copied .ini preset to clipboard"
                                errorMsg = null
                            }
                            .testTag("reshade_copy_ini_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = palette.blueActive, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", color = palette.textPrimary, fontSize = 11.sp)
                        }
                    }

                    Surface(
                        color = palette.paneBg,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, palette.borderMuted, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                shareIniText(context, targetFileName, textValue)
                            }
                            .testTag("reshade_share_ini_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = palette.blueActive, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", color = palette.textPrimary, fontSize = 11.sp)
                        }
                    }
                }

                // Target Preset Name Input
                OutlinedTextField(
                    value = targetFileName,
                    onValueChange = { targetFileName = it },
                    singleLine = true,
                    label = { Text("Preset filename (.ini)", fontSize = 11.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reshade_ini_filename_input"),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = palette.textPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.blueActive,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.inputBg,
                        unfocusedContainerColor = palette.inputBg,
                        focusedLabelColor = palette.blueActive,
                        unfocusedLabelColor = palette.textSecondary
                    )
                )

                // Raw .ini text editor
                OutlinedTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        errorMsg = null
                        lastReport = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .testTag("reshade_ini_text_input"),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = palette.textPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.blueActive,
                        unfocusedBorderColor = palette.border,
                        focusedContainerColor = palette.inputBg,
                        unfocusedContainerColor = palette.inputBg
                    )
                )

                // Import mode checkbox
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { addAsNewPreset = !addAsNewPreset }
                        .testTag("reshade_import_as_new_checkbox"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = addAsNewPreset,
                        onCheckedChange = { addAsNewPreset = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.blueAccent,
                            uncheckedColor = palette.border,
                            checkmarkColor = Color.White
                        )
                    )
                    Text(
                        text = "Import as new preset (keep current preset)",
                        color = palette.textPrimary,
                        fontSize = 11.sp
                    )
                }

                // Detailed Compatibility Report Card when a real preset is parsed
                val report = lastReport
                if (report != null) {
                    Surface(
                        color = palette.paneBg,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = report.summaryLine(),
                                color = palette.perfGreen,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (report.exactMatched.isNotEmpty()) {
                                Text(
                                    text = "Matched: ${report.exactMatched.joinToString(", ")}",
                                    color = palette.textPrimary,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                            if (report.aliasMapped.isNotEmpty()) {
                                Text(
                                    text = "Adapted: ${report.aliasMapped.joinToString(", ") { "${it.first} -> ${it.second}" }}",
                                    color = palette.blueActive,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                            if (report.unsupportedSkipped.isNotEmpty()) {
                                Text(
                                    text = "PC-only skipped: ${report.unsupportedSkipped.joinToString(", ")}",
                                    color = palette.warnAmber,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                } else if (statusMsg != null) {
                    Text(
                        text = statusMsg!!,
                        color = palette.perfGreen,
                        fontSize = 11.sp
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = palette.errorRed,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val report = parseAndPreview(textValue, targetFileName)
                    if (report != null) {
                        GameFilterBridge.appendReshadeLog("INFO", report.summaryLine())
                        if (report.aliasMapped.isNotEmpty()) {
                            GameFilterBridge.appendReshadeLog(
                                "INFO",
                                "Adapted aliases: ${report.aliasMapped.joinToString(", ") { "${it.first}->${it.second}" }}"
                            )
                        }
                        if (report.unsupportedSkipped.isNotEmpty()) {
                            GameFilterBridge.appendReshadeLog(
                                "WARN",
                                "Skipped PC-only shaders: ${report.unsupportedSkipped.joinToString(", ")}"
                            )
                        }
                        onImportPreset(report, addAsNewPreset)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.blueAccent),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("reshade_import_ini_confirm")
            ) {
                Text("Import .ini", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = palette.textSecondary)
            }
        }
    )
}

@Composable
internal fun RenameReshadePresetDialog(
    currentName: String,
    palette: ReshadeImGuiPalette,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.windowBg,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = "Rename Preset (.ini)",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Preset filename") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reshade_rename_preset_input"),
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = palette.textPrimary,
                    fontSize = 13.sp
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.blueActive,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.inputBg,
                    unfocusedContainerColor = palette.inputBg
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { onRename(name) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.blueAccent),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.testTag("reshade_rename_preset_confirm")
            ) {
                Text("Save", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}

private fun readIniFromUri(context: Context, uri: Uri): Pair<String?, String?> {
    return runCatching {
        var displayName: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) displayName = cursor.getString(idx)
            }
        }
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = ByteArray(512_000)
            val total = stream.read(buf)
            if (total > 0) String(buf, 0, total, Charsets.UTF_8) else ""
        }
        displayName to text
    }.getOrDefault(null to null)
}

private fun writeIniToUri(context: Context, uri: Uri, content: String): Boolean {
    return runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
        true
    }.getOrDefault(false)
}

private fun shareIniText(context: Context, presetName: String, content: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "ReShade Preset: $presetName")
            putExtra(Intent.EXTRA_TEXT, content)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share $presetName").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
