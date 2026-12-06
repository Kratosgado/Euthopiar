package com.euthopiar.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.euthopiar.data.profile.CustomAvatarRepository
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens

/**
 * Universal circular profile avatar component for Euthopiar.
 * Seamlessly resolves 8 preset avatars from assets/profiles/, custom cropped user uploads,
 * legacy preset drawables, and URI schemes.
 */
@Composable
fun ProfileAvatarImage(
    avatarId: String,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.spacing48,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
    contentDescription: String? = "Profile Avatar",
) {
    val context = LocalContext.current
    val entitlements = com.euthopiar.data.gifts.LocalEntitlements.current

    val cleanGiftedKey = remember(avatarId) {
        if (avatarId.startsWith("gift:")) {
            com.euthopiar.core.gifts.CosmeticSanitizer.sanitizeCosmeticKey(avatarId)
        } else {
            null
        }
    }
    val unlockedGiftedAvatar = remember(cleanGiftedKey, entitlements) {
        if (cleanGiftedKey != null && entitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.AVATAR_PRESET, cleanGiftedKey)) {
            entitlements.findCosmetic(com.euthopiar.core.gifts.CosmeticSlot.AVATAR_PRESET, cleanGiftedKey)
                ?: com.euthopiar.core.gifts.UnlockedCosmeticItem(
                    slot = com.euthopiar.core.gifts.CosmeticSlot.AVATAR_PRESET,
                    key = cleanGiftedKey,
                    label = cleanGiftedKey,
                )
        } else {
            null
        }
    }
    val effectiveAvatarId = if (cleanGiftedKey != null && unlockedGiftedAvatar == null) {
        com.euthopiar.data.profile.DEFAULT_AVATAR_ID
    } else if (unlockedGiftedAvatar != null) {
        avatarId
    } else {
        com.euthopiar.data.profile.normalizeProfileAvatarId(avatarId)
    }

    val imageModel: Any? = remember(effectiveAvatarId, unlockedGiftedAvatar) {
        if (unlockedGiftedAvatar != null) {
            null
        } else when {
            effectiveAvatarId.startsWith("custom:") -> {
                val fileName = effectiveAvatarId.removePrefix("custom:")
                val file = CustomAvatarRepository.getAvatarFile(context, fileName)
                if (file.exists()) file else "file:///android_asset/profiles/default1.webp"
            }
            effectiveAvatarId.startsWith("file://") || effectiveAvatarId.startsWith("content://") -> {
                effectiveAvatarId
            }
            effectiveAvatarId.startsWith("/") -> {
                val file = java.io.File(effectiveAvatarId)
                if (file.exists()) file else "file:///android_asset/profiles/default1.webp"
            }
            else -> {
                val normalizedId = com.euthopiar.data.profile.normalizeProfileAvatarId(effectiveAvatarId)
                "file:///android_asset/profiles/$normalizedId.webp"
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .clip(CircleShape)
            .then(
                if (borderColor != null && borderWidth > 0.dp) {
                    Modifier.border(borderWidth, borderColor, CircleShape)
                } else {
                    Modifier
                }
            )
            .background(EuthopiarColors.SurfaceLow),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarId.isBlank()) {
            AvatarPlaceholderBox(size = size, contentDescription = contentDescription)
        } else if (unlockedGiftedAvatar != null) {
            GiftedAvatarThumbnail(
                avatarKey = unlockedGiftedAvatar.key,
                label = unlockedGiftedAvatar.label,
                artUrl = unlockedGiftedAvatar.artUrl,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (imageModel != null) {
            var isLoadError by remember(imageModel) { mutableStateOf(false) }
            if (isLoadError) {
                AvatarPlaceholderBox(size = size, contentDescription = contentDescription)
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageModel)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { isLoadError = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            AvatarPlaceholderBox(size = size, contentDescription = contentDescription)
        }
    }
}

@Composable
fun GiftedAvatarThumbnail(
    avatarKey: String,
    label: String,
    artUrl: String? = null,
    contentDescription: String? = label,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resolvedAssetOrRemoteUri = remember(avatarKey, artUrl) {
        artUrl?.takeIf { it.isNotBlank() }
            ?: com.euthopiar.data.gifts.PixelArtCatalog.resolveBundledAvatarAssetUri(avatarKey)
    }
    var useSpriteFallback by remember(resolvedAssetOrRemoteUri) { mutableStateOf(false) }

    if (resolvedAssetOrRemoteUri != null && !useSpriteFallback) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(resolvedAssetOrRemoteUri)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onError = { useSpriteFallback = true },
            modifier = modifier,
        )
    } else {
        val bundledSprite = remember(avatarKey, label) {
            com.euthopiar.data.gifts.PixelArtCatalog.resolveAvatar(avatarKey, label)
        }
        Image(
            bitmap = bundledSprite.bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
            modifier = modifier,
        )
    }
}

@Composable
private fun AvatarPlaceholderBox(
    size: Dp,
    contentDescription: String?
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EuthopiarColors.SurfaceSubtle)
            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Person,
            contentDescription = contentDescription,
            tint = EuthopiarColors.TextWhite54,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
