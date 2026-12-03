package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cloud.CloudLayoutSyncRepository
import com.example.model.LocalNexusStrings
import com.example.ui.ShareCodeUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.TacticalCyan
import com.example.util.PresetShareCodec
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.delay

@Composable
fun QrCodePreviewBox(
    payload: String,
    size: Dp = 176.dp,
    modifier: Modifier = Modifier
) {
    val qrBitmap = remember(payload) {
        QrCodeGenerator.encodeToImageBitmap(content = payload, sizePx = 512)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.5.dp, Color(0xFFE2E8F0), RoundedCornerShape(14.dp))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap,
                contentDescription = "Scannable QR Code",
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(size - 16.dp)
            )
        } else {
            Text(
                text = "Code too large for QR — use Copy Code below",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ShareCodeExportDialog(
    state: ShareCodeUiState,
    isSignedIn: Boolean,
    onSignInClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalNexusStrings.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    var copied by remember(state) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = null,
                tint = primary
            )
        },
        title = { Text(strings.shareCodeCreateTitle) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = strings.shareCodeCreateSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    !isSignedIn -> {
                        Surface(
                            color = TacticalCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = strings.shareCodeSignInRequired,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Button(
                                    onClick = onSignInClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("share_code_signin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.cloudSaveSignInButton)
                                }
                            }
                        }
                    }

                    state is ShareCodeUiState.Creating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(strings.shareCodeGenerating, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    state is ShareCodeUiState.Created -> {
                        var remainingSec by remember(state.result.expiresAtMs) {
                            mutableLongStateOf(((state.result.expiresAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
                        }
                        LaunchedEffect(state.result.expiresAtMs) {
                            while (remainingSec > 0L) {
                                delay(1000L)
                                remainingSec = ((state.result.expiresAtMs - System.currentTimeMillis()) / 1000L)
                                    .coerceAtLeast(0L)
                            }
                        }
                        val minPart = remainingSec / 60L
                        val secPart = remainingSec % 60L
                        val deepLink = remember(state.result.shareCode) {
                            PresetShareCodec.buildDeepLink(state.result.shareCode)
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, primary, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 12.dp)
                            ) {
                                Text(
                                    text = state.result.profileName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                QrCodePreviewBox(
                                    payload = deepLink,
                                    size = 168.dp,
                                    modifier = Modifier.testTag("generated_share_qr_image")
                                )
                                Text(
                                    text = state.result.shareCode.chunked(3).joinToString(" "),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 3.sp,
                                    color = primary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("generated_share_code_text")
                                )
                                Text(
                                    text = "Scan QR with camera or enter code in XenosPad",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = TacticalCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${strings.shareCodeExpiresNote} (%d:%02d)".format(minPart, secPart),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TacticalCyan
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.result.shareCode))
                                    copied = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_share_code_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (copied) strings.shareCodeCopied else strings.shareCodeCopyButton, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Import my XenosPad layout \"${state.result.profileName}\" — Code: ${state.result.shareCode}\n$deepLink"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Layout Code"))
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("share_layout_link_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share link", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    state is ShareCodeUiState.Error -> {
                        ShareCodeErrorBox(state.message)
                    }

                    else -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_share_code_dialog_button")
            ) {
                Text(strings.commonClose)
            }
        }
    )
}

@Composable
fun PresetShareQrDialog(
    title: String,
    subtitle: String,
    shareCode: String,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    var copied by remember(shareCode) { mutableStateOf(false) }
    val deepLink = remember(shareCode) { PresetShareCodec.buildDeepLink(shareCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = null,
                tint = primary
            )
        },
        title = { Text(title) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                QrCodePreviewBox(
                    payload = deepLink,
                    size = 188.dp,
                    modifier = Modifier.testTag("preset_share_qr_image")
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = shareCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = primary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(shareCode))
                            copied = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preset_share_copy_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied!" else "Copy Code")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "$title\n$shareCode\n$deepLink")
                            }
                            context.startActivity(Intent.createChooser(intent, title))
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("preset_share_send_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share code", modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun PresetCodeImportDialog(
    title: String,
    subtitle: String,
    placeholder: String,
    errorMessage: String? = null,
    onImportRaw: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text(placeholder, fontSize = 12.sp) },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_code_import_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    ShareCodeErrorBox(errorMessage)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImportRaw(rawText.trim()) },
                enabled = rawText.trim().length >= 6,
                modifier = Modifier.testTag("preset_code_import_confirm")
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ShareCodeImportDialog(
    state: ShareCodeUiState,
    isSignedIn: Boolean,
    onSignInClick: () -> Unit,
    onImportCode: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalNexusStrings.current
    val primary = MaterialTheme.colorScheme.primary
    var codeText by remember { mutableStateOf("") }
    val normalized = CloudLayoutSyncRepository.normalizeShareCode(codeText)
    val isImporting = state is ShareCodeUiState.Importing

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = primary
            )
        },
        title = { Text(strings.shareCodeImportTitle) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.shareCodeImportSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isSignedIn) {
                    Surface(
                        color = TacticalCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = strings.shareCodeSignInRequired,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = onSignInClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("import_code_signin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(strings.cloudSaveSignInButton)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = codeText,
                        onValueChange = { raw ->
                            codeText = CloudLayoutSyncRepository.normalizeShareCode(raw).take(10)
                        },
                        label = { Text(strings.shareCodeInputLabel) },
                        singleLine = true,
                        enabled = !isImporting,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("share_code_input_field")
                    )

                    if (isImporting) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(strings.shareCodeImporting, style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    if (state is ShareCodeUiState.Error) {
                        ShareCodeErrorBox(state.message)
                    }
                }
            }
        },
        confirmButton = {
            if (isSignedIn) {
                Button(
                    onClick = { onImportCode(normalized) },
                    enabled = !isImporting && CloudLayoutSyncRepository.isValidShareCode(normalized),
                    modifier = Modifier.testTag("confirm_import_share_code_button")
                ) {
                    Text(strings.shareCodeImportButton)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.commonCancel)
            }
        }
    )
}

@Composable
private fun ShareCodeErrorBox(message: String) {
    Surface(
        color = MacroCoral.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MacroCoral,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MacroCoral
            )
        }
    }
}
