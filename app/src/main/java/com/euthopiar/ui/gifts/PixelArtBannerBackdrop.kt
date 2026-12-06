package com.euthopiar.ui.gifts

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.data.gifts.BundledPixelBanner
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.ShapeS
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Renders an unlocked pixel-art scene cleanly inside any showcase container
 * (Settings Google Card, Settings Account Row, Home Header, Profile Switcher)
 * using nearest-neighbor (`FilterQuality.None`) pixel scaling and calibrated dark scrims
 * so overlaid white text remains crisp and high-contrast.
 */
@Composable
fun PixelArtBannerBackdrop(
    bannerKey: String?,
    modifier: Modifier = Modifier,
    requireEntitlementCheck: Boolean = true,
    topScrimAlpha: Float = 0.42f,
    bottomScrimAlpha: Float = 0.68f,
    horizontalLeftScrimAlpha: Float = 0.56f,
    showBottomAccentHairline: Boolean = true,
) {
    if (bannerKey.isNullOrBlank()) return
    val entitlements = LocalEntitlements.current
    if (requireEntitlementCheck && !entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, bannerKey)) {
        return
    }

    val unlockedItem = entitlements.findCosmetic(CosmeticSlot.PIXEL_BANNER, bannerKey)
    val bundled = remember(bannerKey, unlockedItem?.label) {
        PixelArtCatalog.resolveBanner(bannerKey, unlockedItem?.label)
    }

    Box(modifier = modifier) {
        PixelBannerBitmapImage(
            bundled = bundled,
            remoteArtUrl = unlockedItem?.artUrl,
            animate = true,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )

        // Calibrated left-weighted + vertical obsidian scrims preserve legibility over bright pixels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to bundled.scrimTint.copy(alpha = horizontalLeftScrimAlpha),
                        0.55f to bundled.scrimTint.copy(alpha = horizontalLeftScrimAlpha * 0.45f),
                        1.0f to Color.Transparent
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = topScrimAlpha),
                        1.0f to Color.Black.copy(alpha = bottomScrimAlpha)
                    )
                )
        )

        if (showBottomAccentHairline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(EuthopiarGlassTokens.HairlineWidth)
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.18f to bundled.accentColor.copy(alpha = 0.28f),
                            0.55f to bundled.accentColor.copy(alpha = 0.50f),
                            0.88f to bundled.accentColor.copy(alpha = 0.22f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }
    }
}

@Composable
fun PixelSceneBadgeChip(
    bannerKey: String?,
    modifier: Modifier = Modifier,
) {
    if (bannerKey.isNullOrBlank()) return
    val entitlements = LocalEntitlements.current
    if (!entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, bannerKey)) return
    val unlockedItem = entitlements.findCosmetic(CosmeticSlot.PIXEL_BANNER, bannerKey)
    val bundled = remember(bannerKey, unlockedItem?.label) {
        PixelArtCatalog.resolveBanner(bannerKey, unlockedItem?.label)
    }

    Row(
        modifier = modifier
            .clip(ShapeS)
            .background(Color.Black.copy(alpha = 0.50f))
            .border(EuthopiarGlassTokens.HairlineWidth, bundled.accentColor.copy(alpha = 0.45f), ShapeS)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PixelBannerBitmapImage(
            bundled = bundled,
            remoteArtUrl = unlockedItem?.artUrl,
            animate = false,
            contentDescription = null,
            modifier = Modifier
                .size(width = 16.dp, height = 10.dp)
                .clip(ShapeS),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = bundled.title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.90f),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(bundled.accentColor)
        )
    }
}

/**
 * Shared nearest-neighbor pixel banner renderer. Plays multi-frame asset sprite sheets
 * smoothly unless [animate] is false or system Reduced Motion is active.
 */
@Composable
fun PixelBannerBitmapImage(
    bundled: BundledPixelBanner,
    remoteArtUrl: String? = null,
    animate: Boolean = true,
    contentDescription: String? = bundled.title,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current

    if (!remoteArtUrl.isNullOrBlank()) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(remoteArtUrl)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.None,
            modifier = modifier,
        )
        return
    }

    val frames = remember(bundled.key, bundled.spriteSheetAssetPath) {
        PixelArtCatalog.resolveBannerFrames(context, bundled.key)
    }
    val shouldAnimate = animate && !reduceMotion && frames.size > 1
    var frameIndex by remember(bundled.key, frames.size) { mutableIntStateOf(0) }

    if (shouldAnimate) {
        val frameMs = bundled.frameDurationMs.toLong().coerceAtLeast(32L)
        LaunchedEffect(bundled.key, frames.size, frameMs) {
            while (isActive) {
                delay(frameMs)
                frameIndex = (frameIndex + 1) % frames.size
            }
        }
    }

    val displayedBitmap = frames.getOrElse(if (shouldAnimate) frameIndex else 0) { bundled.bitmap }
    Image(
        bitmap = displayedBitmap,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.None,
        modifier = modifier,
    )
}
