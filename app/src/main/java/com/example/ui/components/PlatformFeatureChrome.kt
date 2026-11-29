package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFeatureSection
import com.example.model.AppPlatformTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppPlatformTheme
import com.example.ui.theme.LocalCustomAppTheme
import com.example.ui.theme.LocalNintendoSwitchDarkMode

@Immutable
data class PlatformFeaturePalette(
    val theme: AppPlatformTheme,
    val pageBackgroundTop: Color,
    val pageBackgroundBottom: Color,
    val sidebarBackground: Color,
    val cardBackground: Color,
    val cardElevated: Color,
    val cardBorder: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardCornerDp: Dp,
    val pillCornerDp: Dp,
    val platformBadge: String
) {
    val cardSurface: Color get() = cardBackground
    val cardShape: Shape get() = RoundedCornerShape(cardCornerDp)
    val pillShape: Shape get() = RoundedCornerShape(pillCornerDp)
    val pageBrush: Brush
        get() = Brush.verticalGradient(listOf(pageBackgroundTop, pageBackgroundBottom))
}

@Composable
fun rememberPlatformFeaturePalette(
    section: AppFeatureSection = AppFeatureSection.HOME
): PlatformFeaturePalette {
    val platformTheme = LocalAppPlatformTheme.current
    val switchDark = LocalNintendoSwitchDarkMode.current
    val customTheme = LocalCustomAppTheme.current
    val cs = MaterialTheme.colorScheme

    return remember(platformTheme, switchDark, customTheme, section, cs) {
        val base = when (platformTheme) {
            AppPlatformTheme.STEAM_DECK -> PlatformFeaturePalette(
                theme = platformTheme,
                pageBackgroundTop = Color(0xFF0E141B),
                pageBackgroundBottom = Color(0xFF171D25),
                sidebarBackground = Color(0xFF141A22),
                cardBackground = Color(0xFF1D242E),
                cardElevated = Color(0xFF262F3C),
                cardBorder = Color(0xFF323E4F),
                accent = Color(0xFF1A9FFF),
                secondaryAccent = Color(0xFF66C0F4),
                onAccent = Color.White,
                textPrimary = Color(0xFFF3F6FA),
                textSecondary = Color(0xFF98A6B8),
                cardCornerDp = 6.dp,
                pillCornerDp = 4.dp,
                platformBadge = "STEAM BIG PICTURE"
            )
            AppPlatformTheme.EPIC_GAMES -> PlatformFeaturePalette(
                theme = platformTheme,
                pageBackgroundTop = Color(0xFF121212),
                pageBackgroundBottom = Color(0xFF161616),
                sidebarBackground = Color(0xFF181818),
                cardBackground = Color(0xFF202020),
                cardElevated = Color(0xFF2A2A2A),
                cardBorder = Color(0xFF333333),
                accent = Color(0xFF0074E4),
                secondaryAccent = Color(0xFF3399FF),
                onAccent = Color.White,
                textPrimary = Color(0xFFF5F5F5),
                textSecondary = Color(0xFFA0A0A0),
                cardCornerDp = 8.dp,
                pillCornerDp = 6.dp,
                platformBadge = "EPIC LAUNCHER"
            )
            AppPlatformTheme.XBOX -> PlatformFeaturePalette(
                theme = platformTheme,
                pageBackgroundTop = Color(0xFF0E1710),
                pageBackgroundBottom = Color(0xFF141414),
                sidebarBackground = Color(0xFF151A16),
                cardBackground = Color(0xFF1E221F),
                cardElevated = Color(0xFF272D28),
                cardBorder = Color(0xFF324034),
                accent = Color(0xFF107C10),
                secondaryAccent = Color(0xFF52B043),
                onAccent = Color.White,
                textPrimary = Color(0xFFF4F7F4),
                textSecondary = Color(0xFFA2B0A4),
                cardCornerDp = 10.dp,
                pillCornerDp = 8.dp,
                platformBadge = "XBOX"
            )
            AppPlatformTheme.PLAYSTATION -> PlatformFeaturePalette(
                theme = platformTheme,
                pageBackgroundTop = Color(0xFF060B17),
                pageBackgroundBottom = Color(0xFF0D172B),
                sidebarBackground = Color(0xFF0A1224),
                cardBackground = Color(0xFF131E34),
                cardElevated = Color(0xFF1B2945),
                cardBorder = Color(0xFF2B416E),
                accent = Color(0xFF0070D1),
                secondaryAccent = Color(0xFF4CA8FF),
                onAccent = Color.White,
                textPrimary = Color(0xFFF4F7FF),
                textSecondary = Color(0xFF9FB0D1),
                cardCornerDp = 22.dp,
                pillCornerDp = 999.dp,
                platformBadge = "PS5 UI"
            )
            AppPlatformTheme.NINTENDO_SWITCH -> if (switchDark) {
                PlatformFeaturePalette(
                    theme = platformTheme,
                    pageBackgroundTop = Color(0xFF282828),
                    pageBackgroundBottom = Color(0xFF2D2D2D),
                    sidebarBackground = Color(0xFF232323),
                    cardBackground = Color(0xFF363636),
                    cardElevated = Color(0xFF424242),
                    cardBorder = Color(0xFF4F4F4F),
                    accent = Color(0xFF0AB9E6),
                    secondaryAccent = Color(0xFFFF3C28),
                    onAccent = Color(0xFF101010),
                    textPrimary = Color(0xFFF5F5F5),
                    textSecondary = Color(0xFFB8B8B8),
                    cardCornerDp = 8.dp,
                    pillCornerDp = 999.dp,
                    platformBadge = "SWITCH DARK"
                )
            } else {
                PlatformFeaturePalette(
                    theme = platformTheme,
                    pageBackgroundTop = Color(0xFFEBEBEB),
                    pageBackgroundBottom = Color(0xFFE5E5E5),
                    sidebarBackground = Color(0xFFF4F4F4),
                    cardBackground = Color(0xFFFFFFFF),
                    cardElevated = Color(0xFFF7F7F7),
                    cardBorder = Color(0xFFD4D4D4),
                    accent = Color(0xFF0AB9E6),
                    secondaryAccent = Color(0xFFE60012),
                    onAccent = Color.White,
                    textPrimary = Color(0xFF2D2D2D),
                    textSecondary = Color(0xFF666666),
                    cardCornerDp = 8.dp,
                    pillCornerDp = 999.dp,
                    platformBadge = "SWITCH WHITE"
                )
            }
            AppPlatformTheme.XENOS_DEFAULT -> PlatformFeaturePalette(
                theme = platformTheme,
                pageBackgroundTop = cs.background,
                pageBackgroundBottom = cs.background,
                sidebarBackground = cs.surfaceContainerLow,
                cardBackground = cs.surfaceContainer,
                cardElevated = cs.surfaceContainerHigh,
                cardBorder = cs.outlineVariant,
                accent = cs.primary,
                secondaryAccent = cs.secondary,
                onAccent = cs.onPrimary,
                textPrimary = cs.onSurface,
                textSecondary = cs.onSurfaceVariant,
                cardCornerDp = 18.dp,
                pillCornerDp = 12.dp,
                platformBadge = ""
            )
        }
        if (customTheme != null) {
            val featureStyle = customTheme.styleFor(section)
            val customBg = Color(customTheme.canvasBgHex)
            val customSurf = Color(featureStyle.surfaceHex ?: customTheme.surfaceHex)
            val customAccent = Color(featureStyle.accentHex ?: customTheme.accentPrimaryHex)
            val customSecondary = Color(customTheme.accentSecondaryHex)
            val customCorner = (featureStyle.cardCornerDp ?: customTheme.cardCornerDp).coerceIn(4f, 28f).dp
            base.copy(
                pageBackgroundTop = customBg,
                pageBackgroundBottom = customBg,
                cardBackground = customSurf,
                cardElevated = customSurf,
                cardBorder = customAccent.copy(alpha = 0.42f),
                accent = customAccent,
                secondaryAccent = customSecondary,
                cardCornerDp = customCorner,
                platformBadge = customTheme.name.take(16).uppercase()
            )
        } else {
            base
        }
    }
}

/**
 * Platform-matched header banner for feature screens (Profiles, Settings, Filters, Gallery, Sandbox).
 * Authentically renders Steam Big Picture left-bar headers, PS5 airy glass headers,
 * Switch clean hairline dividers, Xbox green accent rails, and Epic dark studio bars.
 */
@Composable
fun PlatformFeatureHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val palette = rememberPlatformFeaturePalette()
    val isSteam = palette.theme == AppPlatformTheme.STEAM_DECK
    val isSwitch = palette.theme == AppPlatformTheme.NINTENDO_SWITCH
    val isXbox = palette.theme == AppPlatformTheme.XBOX
    val isPs5 = palette.theme == AppPlatformTheme.PLAYSTATION

    Surface(
        shape = palette.cardShape,
        color = when {
            isSteam -> palette.cardBackground
            isPs5 -> palette.cardBackground.copy(alpha = 0.85f)
            else -> palette.cardBackground
        },
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (isSteam || isXbox || isSwitch) 1.2.dp else 1.dp,
                color = when {
                    isSteam -> palette.accent.copy(alpha = 0.42f)
                    isXbox -> palette.secondaryAccent.copy(alpha = 0.45f)
                    else -> palette.cardBorder
                },
                shape = palette.cardShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSteam || isXbox || palette.theme == AppPlatformTheme.EPIC_GAMES) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isXbox) palette.secondaryAccent else palette.accent)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(if (isPs5 || isSwitch) CircleShape else palette.pillShape)
                    .background(palette.accent.copy(alpha = 0.16f))
                    .border(
                        1.dp,
                        palette.accent.copy(alpha = 0.45f),
                        if (isPs5 || isSwitch) CircleShape else palette.pillShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isXbox) palette.secondaryAccent else palette.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (palette.platformBadge.isNotBlank()) {
                    Surface(
                        shape = palette.pillShape,
                        color = palette.accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = palette.platformBadge,
                            fontSize = 9.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (isXbox) palette.secondaryAccent else palette.accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (isSteam) title.uppercase() else title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    content = trailing
                )
            }
        }
    }
}

/**
 * Platform-styled segmented tab switcher (e.g., My Layouts | Layout Workshop in Profiles).
 */
@Composable
fun PlatformSegmentedTabs(
    tabs: List<Pair<String, ImageVector>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val palette = rememberPlatformFeaturePalette()
    val isSteam = palette.theme == AppPlatformTheme.STEAM_DECK
    val isXbox = palette.theme == AppPlatformTheme.XBOX
    val trackShape = palette.pillShape

    Surface(
        shape = trackShape,
        color = palette.cardElevated,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.cardBorder, trackShape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { index, (label, icon) ->
                val selected = index == selectedIndex
                val activeBg = when {
                    isSteam && selected -> Color.White
                    isXbox && selected -> palette.accent
                    selected -> palette.accent
                    else -> Color.Transparent
                }
                val activeFg = when {
                    isSteam && selected -> Color(0xFF0E141B)
                    selected -> palette.onAccent
                    else -> palette.textSecondary
                }
                Surface(
                    shape = trackShape,
                    color = activeBg,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(trackShape)
                        .clickable { onSelect(index) }
                        .testTag("${testTagPrefix}_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = activeFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isSteam) label.uppercase() else label,
                            color = activeFg,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlatformFeatureCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = rememberPlatformFeaturePalette()
    val borderColor = if (highlighted) {
        if (palette.theme == AppPlatformTheme.XBOX) palette.secondaryAccent else palette.accent
    } else {
        palette.cardBorder
    }
    Surface(
        shape = palette.cardShape,
        color = palette.cardBackground,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = borderColor,
                shape = palette.cardShape
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
