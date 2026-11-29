package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.PinnedGame
import com.example.ui.theme.JetBrainsMonoFontFamily

/**
 * Renders 1:1 Logo artwork for square Quick Launch tiles (Xbox, PS5, Nintendo Switch, Steam capsules).
 *
 * Priority:
 * 1. User-uploaded custom 1:1 logo (`customLogoPath`) — rendered full-bleed 1:1.
 * 2. Auto-fetched game logo (`logoImageUrl`) — transparent title logos (e.g. Steam `logo.png`)
 *    render crisply centered with `ContentScale.Fit` over a dimmed banner atmosphere;
 *    opaque square/box art renders full-bleed `ContentScale.Crop`.
 * 3. Automatic fallback to `resolvedBannerModel()` if the remote logo URL fails to load.
 * 4. Styled fallback icon or monogram if no artwork is set.
 */
@Composable
fun PinnedGameLogoArt(
    game: PinnedGame,
    modifier: Modifier = Modifier,
    fallbackIcon: ImageVector? = null,
    iconTint: Color = Color.White,
    logoPadding: Dp = 10.dp
) {
    val customLogo = remember(game.customLogoPath) {
        if (game.hasCustomLogo()) java.io.File(game.customLogoPath) else null
    }
    val bannerModel = remember(game.customBannerPath, game.coverImageUrl) {
        when {
            game.hasCustomBanner() -> java.io.File(game.customBannerPath)
            game.coverImageUrl.isNotBlank() -> game.coverImageUrl
            else -> null
        }
    }
    val remoteLogo = game.logoImageUrl.takeIf { it.isNotBlank() }
    val isTransparentEmblem = game.isTransparentEmblemLogo()

    var remoteLogoFailed by remember(remoteLogo) { mutableStateOf(false) }
    var bannerFailed by remember(bannerModel) { mutableStateOf(false) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            customLogo != null -> {
                AsyncImage(
                    model = customLogo,
                    contentDescription = "${game.title} logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            remoteLogo != null && !remoteLogoFailed -> {
                if (isTransparentEmblem) {
                    if (bannerModel != null && !bannerFailed) {
                        AsyncImage(
                            model = bannerModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.42f,
                            onError = { bannerFailed = true },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Black.copy(alpha = 0.68f)
                                    )
                                )
                            )
                    )
                    AsyncImage(
                        model = remoteLogo,
                        contentDescription = "${game.title} logo",
                        contentScale = ContentScale.Fit,
                        onError = { remoteLogoFailed = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(logoPadding)
                    )
                } else {
                    AsyncImage(
                        model = remoteLogo,
                        contentDescription = "${game.title} logo",
                        contentScale = ContentScale.Crop,
                        onError = { remoteLogoFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            bannerModel != null && !bannerFailed -> {
                AsyncImage(
                    model = bannerModel,
                    contentDescription = game.title,
                    contentScale = ContentScale.Crop,
                    onError = { bannerFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }

            fallbackIcon != null -> {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = game.title,
                    tint = iconTint,
                    modifier = Modifier.size(32.dp)
                )
            }

            else -> {
                Text(
                    text = game.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G",
                    color = iconTint,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
        }
    }
}

/**
 * Renders Landscape Banner artwork for widescreen Quick Launch cards and full-bleed hero backdrops
 * (Cockpit Hub, Epic Quick Launch, Steam focused hero poster, Xbox & PS5 ambient backgrounds).
 *
 * Priority: user-uploaded custom banner (`customBannerPath`) -> fetched banner (`coverImageUrl`)
 * -> custom logo -> remote logo.
 */
@Composable
fun PinnedGameBannerArt(
    game: PinnedGame,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    showBottomScrim: Boolean = false
) {
    val bannerModel = remember(
        game.customBannerPath,
        game.coverImageUrl,
        game.customLogoPath,
        game.logoImageUrl
    ) {
        game.resolvedBannerModel()
    }
    var bannerFailed by remember(bannerModel) { mutableStateOf(false) }

    Box(modifier = modifier) {
        if (bannerModel != null && !bannerFailed) {
            AsyncImage(
                model = bannerModel,
                contentDescription = "${game.title} banner",
                contentScale = ContentScale.Crop,
                alpha = alpha,
                onError = { bannerFailed = true },
                modifier = Modifier.fillMaxSize()
            )
            if (showBottomScrim) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Black.copy(alpha = 0.42f),
                                    Color.Black.copy(alpha = 0.80f)
                                )
                            )
                        )
                )
            }
        }
    }
}
