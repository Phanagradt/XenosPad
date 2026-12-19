package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.capture.CaptureBridge
import com.example.cloud.CloudUserInfo
import com.example.data.OverlaySettings
import com.example.data.VibrationMode
import com.example.input.PhysicalControllerInfo
import com.example.model.AppColorSchemeConfig
import com.example.model.AppFontConfig
import com.example.model.AppLanguage
import com.example.model.AppPlatformTheme
import com.example.model.ControllerNotation
import com.example.model.FloatingBubbleConfig
import com.example.model.GyroAimConfig
import com.example.model.LocalNexusStrings
import com.example.model.PerfHudConfig
import com.example.model.PhysicalControllerConfig
import com.example.model.RecordingConfigHelper
import com.example.model.RecordingFps
import com.example.model.RecordingResolution
import com.example.model.TargetPlatformMode
import com.example.model.WebStreamQualityConfig
import com.example.ui.CloudSaveUiState
import com.example.ui.SystemReadiness
import com.example.ui.components.AppColorSchemeCard
import com.example.ui.components.CloudSaveAccountCard
import com.example.ui.components.FloatingBubbleCustomizationCard
import com.example.ui.components.FontCustomizationCard
import com.example.ui.components.GyroAimSetupCard
import com.example.ui.components.PerfHudSetupCard
import com.example.ui.components.PhysicalControllerSetupCard
import com.example.ui.components.PlatformFeatureCard
import com.example.ui.components.PlatformFeatureHeader
import com.example.ui.components.PlatformThemeSelectorCard
import com.example.ui.components.SmoothSlider
import com.example.ui.components.WebPlayerSetupCard
import com.example.ui.components.rememberPlatformFeaturePalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MacroCoral
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TurboAmber
import com.example.update.ApkUpgradeCompatibility
import com.example.update.GitHubUpdateManager
import com.example.update.UpdateUiState
import kotlin.math.roundToInt

private enum class SettingsCategory(
    val shortLabel: String,
    val fullTitle: String,
    val subtitle: String,
    val icon: ImageVector
) {
    UPDATE(
        shortLabel = "Update",
        fullTitle = "App Updates",
        subtitle = "Check for updates, view changelog & install releases",
        icon = Icons.Default.SystemUpdate
    ),
    SYSTEM(
        shortLabel = "System",
        fullTitle = "System & Cloud Play",
        subtitle = "Built-in Region VPN, Browser User-Agent, Queue Auto-Wait & Language",
        icon = Icons.Default.Public
    ),
    RECORD(
        shortLabel = "Record",
        fullTitle = "Screen Recording & Audio",
        subtitle = "Capture resolution, FPS, Instant Replay & internal game audio",
        icon = Icons.Default.Videocam
    ),
    THEME(
        shortLabel = "Theme",
        fullTitle = "App Theme & Look",
        subtitle = "Steam Big Picture, Epic, Xbox, PS5, Switch & custom colors",
        icon = Icons.Default.Palette
    ),
    CONTROLS(
        shortLabel = "Controls",
        fullTitle = "Controller & Touch",
        subtitle = "Physical gamepads, Gyro aim, Haptics, Notation & Overlay grid",
        icon = Icons.Default.Gamepad
    ),
    HUD_PERMS(
        shortLabel = "HUD & Perms",
        fullTitle = "HUD & Permissions",
        subtitle = "Performance overlay, Floating keyboard & Android permissions",
        icon = Icons.Default.Tune
    ),
    CLOUD(
        shortLabel = "Cloud",
        fullTitle = "Cloud Sync & Account",
        subtitle = "Google Sign-In, layout backup & cross-device sync",
        icon = Icons.Default.CloudDone
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    settings: OverlaySettings,
    readiness: SystemReadiness,
    updateState: UpdateUiState,
    cloudUser: CloudUserInfo?,
    cloudSyncState: CloudSaveUiState,
    localProfileCount: Int,
    hasHardwareGyro: Boolean,
    connectedControllers: List<PhysicalControllerInfo> = emptyList(),
    onCloudSignIn: () -> Unit,
    onCloudBackupNow: () -> Unit,
    onCloudRestore: () -> Unit,
    onCloudSignOut: () -> Unit,
    onWebPlayerConfigChange: (WebStreamQualityConfig) -> Unit,
    onPhysicalControllerChange: (PhysicalControllerConfig) -> Unit = {},
    onLaunchWebPlayer: () -> Unit,
    onGyroAimChange: (GyroAimConfig) -> Unit,
    onPerfHudChange: (PerfHudConfig) -> Unit,
    onVibrationModeChange: (VibrationMode) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onGridSnapChange: (Boolean) -> Unit,
    onGridDivisionsChange: (Int) -> Unit,
    onNotationChange: (ControllerNotation) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onPlatformThemeChange: (AppPlatformTheme) -> Unit = {},
    onNintendoSwitchDarkModeChange: (Boolean) -> Unit = {},
    onColorSchemeChange: (AppColorSchemeConfig) -> Unit,
    onFontConfigChange: (AppFontConfig) -> Unit,
    onPickCustomFont: (Uri) -> Unit,
    onFloatingBubbleChange: (FloatingBubbleConfig) -> Unit,
    onPickCustomBubbleIcon: (Uri) -> Unit,
    onOpenWhatsNew: () -> Unit,
    onStartTutorial: () -> Unit = {},
    onShowTelemetryChange: (Boolean) -> Unit,
    onTouchVisualizerChange: (Boolean) -> Unit = {},
    onButtonPressHighlightChange: (Boolean) -> Unit = {},
    onMirrorFpsChange: (Int) -> Unit = {},
    onAutoLaunchChange: (Boolean) -> Unit,
    onFloatingKeyboardDefaultChange: (Boolean) -> Unit,
    onOpenFloatingKeyboard: () -> Unit,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onTargetModeChange: (TargetPlatformMode) -> Unit,
    onRecordingResolutionChange: (RecordingResolution) -> Unit,
    onRecordingFpsChange: (RecordingFps) -> Unit,
    onGithubRepoSlugChange: (String) -> Unit,
    onAutoCheckUpdatesChange: (Boolean) -> Unit,
    onCheckForUpdates: (String?) -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalNexusStrings.current
    val context = LocalContext.current
    val palette = rememberPlatformFeaturePalette()
    val primary = palette.accent
    val secondary = palette.secondaryAccent

    val hasNewUpdate = updateState is UpdateUiState.UpdateAvailable ||
        updateState is UpdateUiState.ReadyToInstall

    var selectedCategoryName by rememberSaveable {
        mutableStateOf(SettingsCategory.UPDATE.name)
    }
    val selectedCategory = remember(selectedCategoryName) {
        SettingsCategory.entries.firstOrNull { it.name == selectedCategoryName }
            ?: SettingsCategory.UPDATE
    }

    var hasAudioCapturePerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioCapturePerm = granted
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.pageBrush)
    ) {
        val wideSidebar = maxWidth >= 560.dp
        val sidebarWidth = if (wideSidebar) 186.dp else 86.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Left Category Navigation Sidebar
            Column(
                modifier = Modifier
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .background(palette.sidebarBackground)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp, horizontal = if (wideSidebar) 10.dp else 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (palette.theme == AppPlatformTheme.STEAM_DECK) {
                        strings.setupTitle.uppercase()
                    } else {
                        strings.setupTitle
                    },
                    fontSize = if (wideSidebar) 13.sp else 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(
                        horizontal = if (wideSidebar) 8.dp else 4.dp,
                        vertical = 4.dp
                    )
                )

                SettingsCategory.entries.forEach { category ->
                    val isSelected = category == selectedCategory
                    val showRedDot = category == SettingsCategory.UPDATE && hasNewUpdate
                    val activeBg = when {
                        palette.theme == AppPlatformTheme.STEAM_DECK && isSelected -> Color.White
                        isSelected -> palette.accent.copy(alpha = 0.2f)
                        else -> Color.Transparent
                    }
                    val activeContent = when {
                        palette.theme == AppPlatformTheme.STEAM_DECK && isSelected -> Color(0xFF0E141B)
                        isSelected -> if (palette.theme == AppPlatformTheme.XBOX) palette.secondaryAccent else palette.accent
                        else -> palette.textSecondary
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(palette.pillShape)
                            .background(activeBg)
                            .border(
                                width = if (isSelected && palette.theme != AppPlatformTheme.STEAM_DECK) 1.dp else 0.dp,
                                color = if (isSelected && palette.theme != AppPlatformTheme.STEAM_DECK) {
                                    activeContent.copy(alpha = 0.45f)
                                } else {
                                    Color.Transparent
                                },
                                shape = palette.pillShape
                            )
                            .clickable { selectedCategoryName = category.name }
                            .testTag("settings_cat_${category.name.lowercase()}")
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(3.5.dp)
                                    .height(if (wideSidebar) 28.dp else 36.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (palette.theme == AppPlatformTheme.STEAM_DECK) {
                                            palette.accent
                                        } else {
                                            activeContent
                                        }
                                    )
                            )
                        }

                        if (wideSidebar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SettingsCategoryIconWithDot(
                                    icon = category.icon,
                                    tint = activeContent,
                                    showRedDot = showRedDot
                                )
                                Text(
                                    text = if (palette.theme == AppPlatformTheme.STEAM_DECK) {
                                        category.shortLabel.uppercase()
                                    } else {
                                        category.shortLabel
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        if (palette.theme == AppPlatformTheme.STEAM_DECK) Color(0xFF0E141B) else palette.textPrimary
                                    } else {
                                        palette.textSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SettingsCategoryIconWithDot(
                                    icon = category.icon,
                                    tint = activeContent,
                                    showRedDot = showRedDot
                                )
                                Text(
                                    text = category.shortLabel,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (isSelected) {
                                        if (palette.theme == AppPlatformTheme.STEAM_DECK) Color(0xFF0E141B) else palette.textPrimary
                                    } else {
                                        palette.textSecondary
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.cardBorder)
                )
                Spacer(Modifier.height(4.dp))

                // Always-accessible Tutorial quick-launch button in Settings sidebar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(palette.pillShape)
                        .background(TacticalCyan.copy(alpha = 0.14f))
                        .border(
                            width = 1.dp,
                            color = TacticalCyan.copy(alpha = 0.5f),
                            shape = palette.pillShape
                        )
                        .clickable { onStartTutorial() }
                        .testTag("settings_start_tutorial_sidebar_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    if (wideSidebar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Start Tutorial",
                                tint = TacticalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (palette.theme == AppPlatformTheme.STEAM_DECK) {
                                    "TUTORIAL"
                                } else {
                                    "Tutorial"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TacticalCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Start Tutorial",
                                tint = TacticalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tutorial",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TacticalCyan,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Vertical divider between sidebar and detail pane
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(palette.cardBorder)
            )

            // Right Detail Pane (shows only the active category)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "cat_header_${selectedCategory.name}") {
                    PlatformFeatureHeader(
                        title = selectedCategory.fullTitle,
                        subtitle = selectedCategory.subtitle,
                        icon = selectedCategory.icon,
                        trailing = if (selectedCategory == SettingsCategory.UPDATE && hasNewUpdate) {
                            {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFFF3B30).copy(alpha = 0.18f),
                                    modifier = Modifier.border(1.dp, Color(0xFFFF3B30), CircleShape)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF3B30))
                                        )
                                        Text(
                                            text = "NEW",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFF3B30)
                                        )
                                    }
                                }
                            }
                        } else {
                            null
                        }
                    )
                }

                when (selectedCategory) {
                    SettingsCategory.UPDATE -> {
                        item(key = "tutorial_launcher_card") {
                            PlatformFeatureCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(TacticalCyan.copy(alpha = 0.16f))
                                            .border(
                                                1.dp,
                                                TacticalCyan.copy(alpha = 0.45f),
                                                RoundedCornerShape(12.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.School,
                                            contentDescription = null,
                                            tint = TacticalCyan,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Interactive App Tutorial & Feature Guide",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = "Learn what each button mode does, how to use the HUD Editor, and master Game Filters & ReShade FX.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = onStartTutorial,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_start_tutorial_btn"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TacticalCyan,
                                        contentColor = Color(0xFF061318)
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Start Tutorial on Main Menu",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        item {
                            GitHubUpdateCard(
                                savedRepoSlug = settings.githubRepoSlug,
                                autoCheckUpdates = settings.autoCheckUpdates,
                                canInstallPackages = readiness.canInstallPackages,
                                updateState = updateState,
                                onSaveRepoSlug = onGithubRepoSlugChange,
                                onAutoCheckChange = onAutoCheckUpdatesChange,
                                onCheckNow = onCheckForUpdates,
                                onDownloadUpdate = onDownloadUpdate,
                                onCancelDownload = onCancelUpdateDownload,
                                onInstallUpdate = onInstallUpdate,
                                onOpenWhatsNew = onOpenWhatsNew,
                                onOpenReleaseUrl = { url -> GitHubUpdateManager.openReleaseInBrowser(context, url) }
                            )
                        }
                    }

                    SettingsCategory.SYSTEM -> {
                        item {
                            WebPlayerSetupCard(
                                config = settings.webPlayerConfig,
                                onUpdate = onWebPlayerConfigChange,
                                onLaunchWebPlayer = onLaunchWebPlayer
                            )
                        }

                        item {
                            PlatformFeatureCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = TacticalCyan)
                                    Column {
                                        Text(
                                            text = strings.languageCardTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TacticalCyan
                                        )
                                        Text(
                                            text = strings.languageSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AppLanguage.entries.forEach { lang ->
                                        FilterChip(
                                            selected = settings.appLanguage == lang,
                                            onClick = { onAppLanguageChange(lang) },
                                            label = { Text(lang.nativeLabel) },
                                            modifier = Modifier.testTag("setup_language_${lang.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            PlatformFeatureCard {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Gamepad, contentDescription = null, tint = primary)
                                    Column {
                                        Text(
                                            text = strings.targetModeCardTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primary
                                        )
                                        Text(
                                            text = strings.targetModeSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                                TargetPlatformMode.entries.forEach { mode ->
                                    val title = when (mode) {
                                        TargetPlatformMode.GEFORCE_NOW -> strings.targetModeGfnTitle
                                        TargetPlatformMode.ANDROID_NATIVE -> strings.targetModeAndroidTitle
                                    }
                                    val subtitle = when (mode) {
                                        TargetPlatformMode.GEFORCE_NOW -> strings.targetModeGfnSubtitle
                                        TargetPlatformMode.ANDROID_NATIVE -> strings.targetModeAndroidSubtitle
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onTargetModeChange(mode) }
                                            .padding(vertical = 4.dp)
                                            .testTag("setup_target_mode_${mode.name.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = settings.targetMode == mode,
                                            onClick = { onTargetModeChange(mode) }
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                    }
                                }
                                PreferenceSwitchRow(
                                    icon = Icons.Default.RocketLaunch,
                                    title = strings.setupAutoLaunchTitle,
                                    subtitle = strings.setupAutoLaunchSub,
                                    checked = settings.autoLaunchGeForceNow,
                                    onCheckedChange = onAutoLaunchChange,
                                    testTag = "setup_autolaunch_switch"
                                )
                            }
                        }
                    }

                    SettingsCategory.RECORD -> {
                        item {
                            RecordingQualityCard(
                                resolution = settings.recordingResolution,
                                fps = settings.recordingFps,
                                onResolutionChange = onRecordingResolutionChange,
                                onFpsChange = onRecordingFpsChange
                            )
                        }
                        item {
                            PlatformFeatureCard(highlighted = hasAudioCapturePerm) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = if (hasAudioCapturePerm) primary else TurboAmber
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Internal Game & GeForce NOW Audio Capture",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                                "Android 10+ is required for internal game audio capture."
                                            } else if (hasAudioCapturePerm) {
                                                "Ready — manual screen recordings and Instant Replay capture internal game & GeForce NOW sound directly."
                                            } else {
                                                "Grant audio capture permission so recordings and Instant Replay include game & GeForce NOW sound."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasAudioCapturePerm) {
                                    Button(
                                        onClick = { audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        shape = palette.pillShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("setup_grant_game_audio_button")
                                    ) {
                                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Enable Game Audio Capture", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    SettingsCategory.THEME -> {
                        item {
                            PlatformThemeSelectorCard(
                                selectedTheme = settings.platformTheme,
                                onSelectTheme = onPlatformThemeChange,
                                nintendoSwitchDarkMode = settings.nintendoSwitchDarkMode,
                                onNintendoSwitchDarkModeChange = onNintendoSwitchDarkModeChange
                            )
                        }
                        item {
                            PlatformFeatureCard {
                                PreferenceSwitchRow(
                                    icon = Icons.Default.DarkMode,
                                    title = strings.setupDarkModeTitle,
                                    subtitle = strings.setupDarkModeSub,
                                    checked = settings.darkTheme,
                                    onCheckedChange = onDarkThemeChange,
                                    testTag = "setup_theme_switch"
                                )
                            }
                        }
                        item {
                            AppColorSchemeCard(
                                config = settings.colorScheme,
                                onConfigChange = onColorSchemeChange
                            )
                        }
                        item {
                            FontCustomizationCard(
                                config = settings.fontConfig,
                                onConfigChange = onFontConfigChange,
                                onPickCustomFont = onPickCustomFont
                            )
                        }
                        item {
                            FloatingBubbleCustomizationCard(
                                config = settings.floatingBubble,
                                onConfigChange = onFloatingBubbleChange,
                                onPickCustomBubbleIcon = onPickCustomBubbleIcon
                            )
                        }
                    }

                    SettingsCategory.CONTROLS -> {
                        item {
                            PhysicalControllerSetupCard(
                                config = settings.physicalController,
                                connectedControllers = connectedControllers,
                                onUpdate = onPhysicalControllerChange
                            )
                        }
                        item {
                            GyroAimSetupCard(
                                config = settings.gyroAim,
                                hasHardwareGyro = hasHardwareGyro,
                                onUpdate = onGyroAimChange
                            )
                        }
                        item {
                            PlatformFeatureCard {
                                Text(
                                    text = strings.setupVibrationCardTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary
                                )
                                VibrationMode.entries.forEach { mode ->
                                    val vibTitle = when (mode) {
                                        VibrationMode.NONE -> strings.vibNoneTitle
                                        VibrationMode.LIGHT -> strings.vibLightTitle
                                        VibrationMode.STRONG -> strings.vibStrongTitle
                                    }
                                    val vibSub = when (mode) {
                                        VibrationMode.NONE -> strings.vibNoneSub
                                        VibrationMode.LIGHT -> strings.vibLightSub
                                        VibrationMode.STRONG -> strings.vibStrongSub
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onVibrationModeChange(mode) }
                                            .padding(vertical = 4.dp)
                                            .testTag("setup_vibration_${mode.name.lowercase()}"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = settings.vibrationMode == mode,
                                            onClick = { onVibrationModeChange(mode) }
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(text = vibTitle, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                            Text(text = vibSub, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            PlatformFeatureCard {
                                Text(
                                    text = strings.setupNotationTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = secondary
                                )
                                ControllerNotation.entries.forEach { notation ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNotationChange(notation) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = settings.controllerNotation == notation,
                                            onClick = { onNotationChange(notation) }
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = notation.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            PlatformFeatureCard {
                                Text(
                                    text = strings.setupHudPrefsTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary
                                )
                                Column {
                                    var opacityDraft by remember { mutableFloatStateOf(settings.globalOpacity) }
                                    var opacityDragging by remember { mutableStateOf(false) }
                                    LaunchedEffect(settings.globalOpacity, opacityDragging) {
                                        if (!opacityDragging) opacityDraft = settings.globalOpacity
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(strings.setupGlobalOpacity, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text(
                                            text = "${(opacityDraft * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primary
                                        )
                                    }
                                    SmoothSlider(
                                        value = settings.globalOpacity,
                                        onValueChange = { v ->
                                            opacityDragging = true
                                            opacityDraft = v
                                        },
                                        onValueChangeFinished = { v ->
                                            opacityDragging = false
                                            opacityDraft = v
                                            onOpacityChange(v)
                                        },
                                        valueRange = 0.25f..1.0f,
                                        accentColor = primary,
                                        modifier = Modifier.testTag("setup_opacity_slider")
                                    )
                                }
                                PreferenceSwitchRow(
                                    icon = Icons.Default.GridOn,
                                    title = strings.snapToGridTitle,
                                    subtitle = strings.snapToGridSubtitle,
                                    checked = settings.gridSnapEnabled,
                                    onCheckedChange = onGridSnapChange,
                                    testTag = "setup_gridsnap_switch"
                                )
                                Column {
                                    val persistedDivsX = settings.gridDivisions.coerceIn(4, 32)
                                    var gridDraft by remember { mutableFloatStateOf(persistedDivsX.toFloat()) }
                                    var gridDragging by remember { mutableStateOf(false) }
                                    LaunchedEffect(persistedDivsX, gridDragging) {
                                        if (!gridDragging) gridDraft = persistedDivsX.toFloat()
                                    }
                                    val displayDivsX = gridDraft.roundToInt().coerceIn(4, 32)
                                    val displayDivsY = (displayDivsX * 0.66f).roundToInt().coerceIn(4, 24)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(strings.gridSizeTitle, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text(
                                            text = "${displayDivsX} × ${displayDivsY}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primary
                                        )
                                    }
                                    SmoothSlider(
                                        value = persistedDivsX.toFloat(),
                                        onValueChange = { v ->
                                            gridDragging = true
                                            gridDraft = v
                                        },
                                        onValueChangeFinished = { v ->
                                            gridDragging = false
                                            val snapped = v.roundToInt().coerceIn(4, 32)
                                            gridDraft = snapped.toFloat()
                                            onGridDivisionsChange(snapped)
                                        },
                                        valueRange = 4f..32f,
                                        accentColor = secondary,
                                        modifier = Modifier.testTag("setup_grid_size_slider")
                                    )
                                }
                            }
                        }
                    }

                    SettingsCategory.HUD_PERMS -> {
                        item {
                            PerfHudSetupCard(
                                config = settings.perfHud,
                                onUpdate = onPerfHudChange
                            )
                        }
                        item {
                            PlatformFeatureCard {
                                Text(
                                    text = strings.setupPermsCardTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary
                                )
                                PermissionStepRow(
                                    icon = Icons.Default.Layers,
                                    title = strings.setupPerm1Title,
                                    description = strings.setupPerm1Desc,
                                    granted = readiness.canDrawOverlays,
                                    actionLabel = if (readiness.canDrawOverlays) strings.commonGranted else strings.commonOpenSettings,
                                    testTag = "setup_overlay_perm_button",
                                    onClick = onRequestOverlayPermission
                                )
                                PermissionStepRow(
                                    icon = Icons.Default.Keyboard,
                                    title = strings.setupPerm2Title,
                                    description = strings.setupPerm2Desc,
                                    granted = readiness.isImeEnabled,
                                    actionLabel = if (readiness.isImeEnabled) strings.commonEnabled else strings.setupEnableIme,
                                    testTag = "setup_enable_ime_button",
                                    onClick = onOpenImeSettings
                                )
                                PermissionStepRow(
                                    icon = Icons.Default.Mouse,
                                    title = strings.setupPerm3Title,
                                    description = strings.setupPerm3Desc,
                                    granted = readiness.isAccessibilityEnabled,
                                    actionLabel = if (readiness.isAccessibilityEnabled) strings.commonEnabled else strings.commonEnable,
                                    testTag = "setup_accessibility_button",
                                    onClick = onOpenAccessibilitySettings
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onShowImePicker,
                                        enabled = readiness.isImeEnabled,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("setup_select_ime_button")
                                    ) {
                                        Text(
                                            if (readiness.isImeSelected) strings.setupImeSelected else strings.setupSelectIme,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onRequestNotificationPermission,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("setup_notif_perm_button")
                                    ) {
                                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (readiness.hasNotificationPermission) strings.setupAlertsReady else strings.setupAllowAlerts,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                PreferenceSwitchRow(
                                    icon = Icons.Default.Gamepad,
                                    title = strings.setupTelemetryTitle,
                                    subtitle = strings.setupTelemetrySub,
                                    checked = settings.showTelemetryOverlay,
                                    onCheckedChange = onShowTelemetryChange,
                                    testTag = "setup_telemetry_switch"
                                )
                                PreferenceSwitchRow(
                                    icon = Icons.Default.AutoAwesome,
                                    title = "Creator Touch Visualizer",
                                    subtitle = "Render live neon finger ripples & floating keypress feed for videos and tutorials",
                                    checked = settings.touchVisualizerEnabled,
                                    onCheckedChange = onTouchVisualizerChange,
                                    testTag = "setup_touch_visualizer_switch"
                                )
                                PreferenceSwitchRow(
                                    icon = Icons.Default.TouchApp,
                                    title = "Button Press Highlight",
                                    subtitle = "Turn off to stop buttons from turning grey or tinted whenever you press them",
                                    checked = settings.buttonPressHighlightEnabled,
                                    onCheckedChange = onButtonPressHighlightChange,
                                    testTag = "setup_button_press_highlight_switch"
                                )
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Button Mirror Refresh Rate",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Higher FPS looks smoother; lower FPS saves battery & CPU",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${settings.mirrorFps} FPS",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(com.example.capture.ScreenMirrorBridge.AVAILABLE_FPS_OPTIONS) { fpsOption ->
                                            FilterChip(
                                                selected = settings.mirrorFps == fpsOption,
                                                onClick = { onMirrorFpsChange(fpsOption) },
                                                label = { Text("$fpsOption FPS", fontSize = 12.sp) },
                                                modifier = Modifier.testTag("setup_mirror_fps_$fpsOption")
                                            )
                                        }
                                    }
                                }
                                PreferenceSwitchRow(
                                    icon = Icons.Default.Keyboard,
                                    title = strings.floatingKeyboardTitle,
                                    subtitle = strings.floatingKeyboardSubtitle,
                                    checked = settings.floatingKeyboardDefault,
                                    onCheckedChange = onFloatingKeyboardDefaultChange,
                                    testTag = "setup_floating_kb_switch"
                                )
                                OutlinedButton(
                                    onClick = onOpenFloatingKeyboard,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_open_floating_kb_button")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.openFloatingKeyboard)
                                }
                            }
                        }
                    }

                    SettingsCategory.CLOUD -> {
                        item {
                            CloudSaveAccountCard(
                                user = cloudUser,
                                syncState = cloudSyncState,
                                localProfileCount = localProfileCount,
                                onSignInClick = onCloudSignIn,
                                onBackupNowClick = onCloudBackupNow,
                                onRestoreClick = onCloudRestore,
                                onSignOutClick = onCloudSignOut
                            )
                        }
                        item {
                            PlatformFeatureCard {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.setupInfoNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsCategoryIconWithDot(
    icon: ImageVector,
    tint: Color,
    showRedDot: Boolean
) {
    Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
        if (showRedDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF3B30))
                    .border(1.5.dp, Color(0xFF0E141B), CircleShape)
                    .testTag("settings_update_red_dot")
            )
        }
    }
}

@Composable
private fun PermissionStepRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else icon,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else TurboAmber,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onClick,
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag)
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun PreferenceSwitchRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordingQualityCard(
    resolution: RecordingResolution,
    fps: RecordingFps,
    onResolutionChange: (RecordingResolution) -> Unit,
    onFpsChange: (RecordingFps) -> Unit
) {
    val strings = LocalNexusStrings.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val bitrateLabel = remember(resolution, fps) {
        RecordingConfigHelper.formatBitrateMbps(resolution, fps)
    }
    val storageMbPerMin = remember(resolution, fps) {
        RecordingConfigHelper.estimateStorageMbPerMinute(resolution, fps)
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Videocam, contentDescription = null, tint = secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.recQualityTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = secondary
                    )
                    Text(
                        text = strings.recQualitySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.recResolutionLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecordingResolution.entries.forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { onResolutionChange(res) },
                            label = { Text(res.label) },
                            modifier = Modifier.testTag("setup_rec_res_${res.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = resolution.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = strings.recFpsLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecordingFps.entries.forEach { option ->
                        FilterChip(
                            selected = fps == option,
                            onClick = { onFpsChange(option) },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("setup_rec_fps_${option.fps}")
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.recEncoderProfileLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${resolution.shortLabel} @ ${fps.label} • $bitrateLabel",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = primary
                        )
                    }
                    Surface(
                        color = secondary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "~$storageMbPerMin MB/min",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = strings.recAutoFallbackNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GitHubUpdateCard(
    savedRepoSlug: String,
    autoCheckUpdates: Boolean,
    canInstallPackages: Boolean,
    updateState: UpdateUiState,
    onSaveRepoSlug: (String) -> Unit,
    onAutoCheckChange: (Boolean) -> Unit,
    onCheckNow: (String?) -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit
) {
    val strings = LocalNexusStrings.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val builtInRepo = remember { GitHubUpdateManager.defaultBuiltInRepo() }
    val effectiveSaved = savedRepoSlug.ifBlank { builtInRepo }
    var repoDraft by remember(effectiveSaved) { mutableStateOf(effectiveSaved) }
    val installedSigShort = remember(context) {
        GitHubUpdateManager.installedSigningShortFingerprint(context)
    }

    val highlightBorder = when (updateState) {
        is UpdateUiState.UpdateAvailable -> primary
        is UpdateUiState.ReadyToInstall -> when (updateState.compatibility) {
            is ApkUpgradeCompatibility.Compatible -> primary
            else -> TurboAmber
        }
        is UpdateUiState.Error -> MacroCoral
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, highlightBorder, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = primary)
                    Column {
                        Text(
                            text = strings.updatesCardTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = primary
                        )
                        Text(
                            text = strings.updatesCardSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.updatesInstalledVersion,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "v${GitHubUpdateManager.currentVersionName()} (Build ${GitHubUpdateManager.currentVersionCode()})",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("setup_installed_version_text")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.updatesSigningKeyLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = installedSigShort,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = secondary
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenWhatsNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("setup_open_whats_new_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.updatesViewWhatsNew)
            }

            OutlinedTextField(
                value = repoDraft,
                onValueChange = { repoDraft = it },
                label = { Text(strings.updatesRepoLabel) },
                placeholder = { Text(strings.updatesRepoPlaceholder) },
                singleLine = true,
                supportingText = {
                    Text(
                        if (builtInRepo.isNotBlank()) {
                            "${strings.updatesRepoAutoHint} ($builtInRepo)"
                        } else {
                            strings.updatesRepoManualHint
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_github_repo_input")
            )

            PreferenceSwitchRow(
                icon = Icons.Default.Refresh,
                title = strings.updatesAutoCheckTitle,
                subtitle = strings.updatesAutoCheckSub,
                checked = autoCheckUpdates,
                onCheckedChange = onAutoCheckChange,
                testTag = "setup_auto_update_switch"
            )

            val isBusy = updateState is UpdateUiState.Checking || updateState is UpdateUiState.Downloading
            Button(
                onClick = {
                    onSaveRepoSlug(repoDraft)
                    onCheckNow(repoDraft)
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("setup_check_updates_button")
            ) {
                if (updateState is UpdateUiState.Checking) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.updatesChecking)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.updatesCheckButton)
                }
            }

            when (updateState) {
                is UpdateUiState.Idle -> Unit

                is UpdateUiState.Checking -> Unit

                is UpdateUiState.UpToDate -> {
                    Surface(
                        color = primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                            Text(
                                text = "${strings.updatesUpToDate} (v${updateState.currentVersion} / ${updateState.latestTag})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                is UpdateUiState.UpdateAvailable -> {
                    val release = updateState.release
                    val latestReleasePageUrl = release.htmlUrl.ifBlank {
                        GitHubUpdateManager.normalizeRepoSlug(effectiveSaved)
                            ?.let { "https://github.com/$it/releases/latest" }
                            ?: ""
                    }
                    Surface(
                        color = primary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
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
                                Text(
                                    text = "${strings.updatesNewAvailable} (${release.tagName})",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = primary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (release.apkSizeBytes > 0L) {
                                    Text(
                                        text = CaptureBridge.formatFileSize(release.apkSizeBytes),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (release.releaseNotes.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                ) {
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .padding(10.dp)
                                            .verticalScroll(rememberScrollState())
                                    )
                                }
                            }

                            if (release.apkDownloadUrl != null) {
                                Button(
                                    onClick = onDownloadUpdate,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_download_update_button")
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.updatesDownloadAndUpdate, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (latestReleasePageUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onOpenReleaseUrl(latestReleasePageUrl) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("setup_open_release_button")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("GitHub Release Page")
                                }
                            }
                        }
                    }
                }

                is UpdateUiState.Downloading -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.updatesDownloading} ${updateState.release.tagName}...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (updateState.totalBytes > 0L) {
                                        "${(updateState.progress * 100).roundToInt()}%"
                                    } else {
                                        CaptureBridge.formatFileSize(updateState.bytesDownloaded)
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = secondary
                                )
                            }
                            if (updateState.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { updateState.progress },
                                    color = primary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "${CaptureBridge.formatFileSize(updateState.bytesDownloaded)} / ${CaptureBridge.formatFileSize(updateState.totalBytes)}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = primary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedButton(
                                onClick = onCancelDownload,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("setup_cancel_download_button")
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.updatesCancelDownload)
                            }
                        }
                    }
                }

                is UpdateUiState.ReadyToInstall -> {
                    val compat = updateState.compatibility
                    val isCompatible = compat is ApkUpgradeCompatibility.Compatible
                    val boxTint = if (isCompatible) primary else TurboAmber
                    Surface(
                        color = boxTint.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, boxTint.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (compat) {
                                is ApkUpgradeCompatibility.Compatible -> {
                                    Text(
                                        text = "${strings.updatesReadyTitle} ${updateState.release.tagName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = primary
                                    )
                                    Text(
                                        text = if (canInstallPackages) {
                                            strings.updatesReadyKeepsData
                                        } else {
                                            strings.updatesReadyNeedPerm
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                is ApkUpgradeCompatibility.SignatureMismatch -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = TurboAmber, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = strings.updatesSigMismatchTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TurboAmber
                                        )
                                    }
                                    Text(
                                        text = "${strings.updatesSigMismatchBody}\n(Installed: ${compat.installedShort} → APK: ${compat.apkShort})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                is ApkUpgradeCompatibility.VersionDowngrade -> {
                                    Text(
                                        text = "APK Build (${compat.apkCode}) is lower than installed Build (${compat.installedCode}).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TurboAmber,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                is ApkUpgradeCompatibility.InvalidPackage -> {
                                    Text(
                                        text = compat.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MacroCoral
                                    )
                                }
                            }
                            Button(
                                onClick = onInstallUpdate,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = boxTint,
                                    contentColor = if (isCompatible) MaterialTheme.colorScheme.onPrimary else Color(0xFF0A1400)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("setup_install_update_button")
                            ) {
                                Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (canInstallPackages) strings.updatesInstallButton else strings.updatesAllowAndInstall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                is UpdateUiState.Error -> {
                    Surface(
                        color = MacroCoral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MacroCoral, modifier = Modifier.size(20.dp))
                            Text(
                                text = updateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
