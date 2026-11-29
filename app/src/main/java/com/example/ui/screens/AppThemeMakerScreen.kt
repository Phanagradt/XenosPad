package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFeatureSection
import com.example.model.AppPlatformTheme
import com.example.model.CustomAppThemeConfig
import com.example.model.FeatureAppearanceConfig
import com.example.model.FeatureHeaderStyle
import com.example.ui.theme.GeForceLime
import java.util.UUID
import kotlin.math.roundToInt

private val THEME_BG_SWATCHES = listOf(
    0xFF0A0F18L, 0xFF0E141BL, 0xFF101014L, 0xFF060B17L, 0xFF12081CL, 0xFF0B160EL, 0xFF1A0B0EL, 0xFFF2F4F8L
)
private val THEME_SURFACE_SWATCHES = listOf(
    0xFF131C2BL, 0xFF171D25L, 0xFF1E1E24L, 0xFF101C36L, 0xFF1F1233L, 0xFF142417L, 0xFF281217L, 0xFFFFFFFFL
)
private val THEME_ACCENT_SWATCHES = listOf(
    0xFF8CE000L, 0xFF00E5FFL, 0xFF66C0F4L, 0xFF0078F2L, 0xFF107C10L, 0xFFE60012L, 0xFFB388FFL, 0xFFFFB300L, 0xFFFF4081L
)

private fun featureSectionIcon(section: AppFeatureSection): ImageVector = when (section) {
    AppFeatureSection.HOME -> Icons.Default.Home
    AppFeatureSection.PROFILES -> Icons.Default.Gamepad
    AppFeatureSection.WORKSHOP -> Icons.Default.DashboardCustomize
    AppFeatureSection.SHOP -> Icons.Default.Storefront
    AppFeatureSection.FILTERS -> Icons.Default.Tune
    AppFeatureSection.GALLERY -> Icons.Default.PhotoLibrary
    AppFeatureSection.SETTINGS -> Icons.Default.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppThemeMakerScreen(
    initialConfig: CustomAppThemeConfig?,
    isSignedIn: Boolean,
    isPublishing: Boolean,
    onBack: () -> Unit,
    onApplyLocally: (CustomAppThemeConfig) -> Unit,
    onResetDefault: () -> Unit,
    onUploadToWorkshop: (CustomAppThemeConfig) -> Unit
) {
    var draft by remember(initialConfig?.id) {
        mutableStateOf(
            initialConfig ?: CustomAppThemeConfig(
                id = "custom_theme_${UUID.randomUUID().toString().take(8)}",
                name = "My Xenos Theme",
                description = "Custom resizable shortcuts & per-feature styling."
            )
        )
    }
    var selectedFeature by remember { mutableStateOf(AppFeatureSection.HOME) }
    val selectedFeatureStyle = draft.styleFor(selectedFeature)

    fun updateFeatureStyle(transform: (FeatureAppearanceConfig) -> FeatureAppearanceConfig) {
        val updated = transform(draft.styleFor(selectedFeature))
        draft = draft.copy(
            featureStyles = draft.featureStyles + (selectedFeature.key to updated),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DashboardCustomize, contentDescription = null, tint = Color(draft.accentPrimaryHex))
                        Text("Custom App Theme Maker", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("theme_maker_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onResetDefault, modifier = Modifier.testTag("theme_maker_reset_btn")) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset to Default Theme")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("app_theme_maker_screen"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Interactive Preview Stage
            item(key = "live_preview") {
                LiveAppThemePreviewStage(
                    config = draft,
                    focusedFeature = selectedFeature
                )
            }

            // 2. Identity & Base Console Style
            item(key = "identity_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme Identity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = { draft = draft.copy(name = it.take(60)) },
                            label = { Text("Theme Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_maker_name_input")
                        )
                        OutlinedTextField(
                            value = draft.description,
                            onValueChange = { draft = draft.copy(description = it.take(260)) },
                            label = { Text("Description (Shown in Workshop)") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_maker_desc_input")
                        )
                        Text("Base Console Layout", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AppPlatformTheme.entries, key = { it.name }) { platform ->
                                FilterChip(
                                    selected = draft.basePlatformTheme == platform.name,
                                    onClick = { draft = draft.copy(basePlatformTheme = platform.name) },
                                    label = { Text(platform.shortName, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Menu Shortcuts Resizer
            item(key = "shortcut_resizer_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Menu Shortcuts Resizer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Shortcut Tile Scale: ${(draft.shortcutScale * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = draft.shortcutScale,
                            onValueChange = { draft = draft.copy(shortcutScale = it.coerceIn(0.75f, 1.40f)) },
                            valueRange = 0.75f..1.40f,
                            modifier = Modifier.testTag("theme_maker_shortcut_scale_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Grid Columns", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2, 3, 4).forEach { cols ->
                                    FilterChip(
                                        selected = draft.shortcutColumns == cols,
                                        onClick = { draft = draft.copy(shortcutColumns = cols) },
                                        label = { Text("$cols Cols", fontSize = 11.sp) },
                                        modifier = Modifier.testTag("theme_maker_cols_$cols")
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Shortcut Corner Radius: ${draft.shortcutCornerDp.roundToInt()} dp",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = draft.shortcutCornerDp,
                            onValueChange = { draft = draft.copy(shortcutCornerDp = it) },
                            valueRange = 4f..26f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Show Shortcut Labels", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Hide labels for ultra-clean icon-only dock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = draft.shortcutShowLabels,
                                onCheckedChange = { draft = draft.copy(shortcutShowLabels = it) }
                            )
                        }
                    }
                }
            }

            // 4. Global Palette & Card Geometry
            item(key = "global_palette_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Global Palette & Cards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        ThemeColorSwatchRow(
                            label = "Canvas Background",
                            swatches = THEME_BG_SWATCHES,
                            selectedHex = draft.canvasBgHex,
                            onSelect = { draft = draft.copy(canvasBgHex = it) }
                        )
                        ThemeColorSwatchRow(
                            label = "Card Surface",
                            swatches = THEME_SURFACE_SWATCHES,
                            selectedHex = draft.surfaceHex,
                            onSelect = { draft = draft.copy(surfaceHex = it) }
                        )
                        ThemeColorSwatchRow(
                            label = "Primary Accent",
                            swatches = THEME_ACCENT_SWATCHES,
                            selectedHex = draft.accentPrimaryHex,
                            onSelect = { draft = draft.copy(accentPrimaryHex = it) }
                        )
                        ThemeColorSwatchRow(
                            label = "Secondary Accent",
                            swatches = THEME_ACCENT_SWATCHES,
                            selectedHex = draft.accentSecondaryHex,
                            onSelect = { draft = draft.copy(accentSecondaryHex = it) }
                        )

                        Text("Global Card Corners: ${draft.cardCornerDp.roundToInt()} dp", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = draft.cardCornerDp,
                            onValueChange = { draft = draft.copy(cardCornerDp = it) },
                            valueRange = 4f..28f
                        )
                    }
                }
            }

            // 5. Per-Feature Custom Appearance Studio
            item(key = "per_feature_card") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Per-Feature Appearance",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pick any in-app feature below to customize its unique accent, card surface, corners, and header style.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(AppFeatureSection.entries, key = { it.key }) { sec ->
                                FilterChip(
                                    selected = selectedFeature == sec,
                                    onClick = { selectedFeature = sec },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = featureSectionIcon(sec),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(sec.label, fontSize = 11.sp) },
                                    modifier = Modifier.testTag("theme_maker_feature_${sec.key}")
                                )
                            }
                        }

                        ThemeColorSwatchRow(
                            label = "${selectedFeature.label} Accent Color",
                            swatches = THEME_ACCENT_SWATCHES,
                            selectedHex = selectedFeatureStyle.accentHex ?: draft.accentPrimaryHex,
                            onSelect = { hex -> updateFeatureStyle { it.copy(accentHex = hex) } }
                        )
                        ThemeColorSwatchRow(
                            label = "${selectedFeature.label} Surface Color",
                            swatches = THEME_SURFACE_SWATCHES,
                            selectedHex = selectedFeatureStyle.surfaceHex ?: draft.surfaceHex,
                            onSelect = { hex -> updateFeatureStyle { it.copy(surfaceHex = hex) } }
                        )

                        Text(
                            text = "${selectedFeature.label} Header Style",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(FeatureHeaderStyle.entries, key = { it.name }) { hs ->
                                FilterChip(
                                    selected = selectedFeatureStyle.headerStyle == hs,
                                    onClick = { updateFeatureStyle { it.copy(headerStyle = hs) } },
                                    label = { Text(hs.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        val effectiveCorner = selectedFeatureStyle.cardCornerDp ?: draft.cardCornerDp
                        Text(
                            text = "${selectedFeature.label} Card Radius: ${effectiveCorner.roundToInt()} dp",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = effectiveCorner,
                            onValueChange = { v -> updateFeatureStyle { it.copy(cardCornerDp = v) } },
                            valueRange = 4f..28f
                        )
                    }
                }
            }

            // 6. Save Locally & Upload to Workshop Actions
            item(key = "actions_card") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onApplyLocally(draft) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("theme_maker_apply_local_btn")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Locally", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onUploadToWorkshop(draft) },
                            enabled = !isPublishing && draft.name.trim().isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = GeForceLime),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("theme_maker_upload_workshop_btn")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isPublishing) "Uploading..." else "Upload to Workshop",
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!isSignedIn) {
                        Text(
                            text = "Note: Applying locally works offline. Sign in with Google to publish your custom App Theme to the Workshop!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAppThemePreviewStage(
    config: CustomAppThemeConfig,
    focusedFeature: AppFeatureSection
) {
    val bg = Color(config.canvasBgHex)
    val featureStyle = config.styleFor(focusedFeature)
    val surface = Color(featureStyle.surfaceHex ?: config.surfaceHex)
    val accent = Color(featureStyle.accentHex ?: config.accentPrimaryHex)
    val secondary = Color(config.accentSecondaryHex)
    val corner = (featureStyle.cardCornerDp ?: config.cardCornerDp).dp
    val shortcutHeight = (54f * config.shortcutScale).dp
    val shortcutCorner = config.shortcutCornerDp.dp
    val isLightBg = (bg.red * 0.299f + bg.green * 0.587f + bg.blue * 0.114f) > 0.6f
    val onBg = if (isLightBg) Color(0xFF12161E) else Color.White

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .testTag("theme_maker_live_preview")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Mini Feature Header reflecting chosen HeaderStyle
            val headerBg = when (featureStyle.headerStyle) {
                FeatureHeaderStyle.BANNER -> Brush.horizontalGradient(listOf(accent.copy(alpha = 0.35f), surface))
                FeatureHeaderStyle.GLASS -> Brush.horizontalGradient(listOf(surface.copy(alpha = 0.7f), secondary.copy(alpha = 0.2f)))
                else -> Brush.horizontalGradient(listOf(surface, surface))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(corner))
                    .background(headerBg)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(corner))
                    .padding(horizontal = 12.dp, vertical = if (featureStyle.headerStyle == FeatureHeaderStyle.COMPACT) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(featureSectionIcon(focusedFeature), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${focusedFeature.label} Preview",
                        color = onBg,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp
                    )
                }
                Text(
                    text = "LIVE",
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Resizable Menu Shortcuts Live Grid Preview
            val previewShortcuts = listOf(
                AppFeatureSection.PROFILES,
                AppFeatureSection.WORKSHOP,
                AppFeatureSection.SHOP,
                AppFeatureSection.FILTERS,
                AppFeatureSection.GALLERY,
                AppFeatureSection.SETTINGS
            ).take(config.shortcutColumns * 2)

            previewShortcuts.chunked(config.shortcutColumns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        val itemAccent = Color(config.styleFor(item).accentHex ?: config.accentPrimaryHex)
                        val itemSurface = Color(config.styleFor(item).surfaceHex ?: config.surfaceHex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(shortcutHeight)
                                .clip(RoundedCornerShape(shortcutCorner))
                                .background(itemSurface)
                                .border(1.dp, itemAccent.copy(alpha = 0.45f), RoundedCornerShape(shortcutCorner)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = featureSectionIcon(item),
                                    contentDescription = item.label,
                                    tint = itemAccent,
                                    modifier = Modifier.size((20f * config.shortcutScale).coerceIn(16f, 28f).dp)
                                )
                                if (config.shortcutShowLabels) {
                                    Text(
                                        text = item.label,
                                        color = onBg,
                                        fontSize = (10f * config.shortcutScale).coerceIn(8.5f, 13f).sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun ThemeColorSwatchRow(
    label: String,
    swatches: List<Long>,
    selectedHex: Long,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(swatches, key = { it }) { hex ->
                val isSelected = hex == selectedHex
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.3f),
                            shape = CircleShape
                        )
                        .clickable { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val c = Color(hex)
                        val isLight = (c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f) > 0.6f
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = if (isLight) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
