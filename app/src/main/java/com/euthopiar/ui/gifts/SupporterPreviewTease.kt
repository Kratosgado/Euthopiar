package com.euthopiar.ui.gifts

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.BuildConfig as CoreBuildConfig
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.data.common.DonationConfig
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.settings.components.settingsGlass
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

private data class SupporterTierPreviewOption(
    val id: String,
    val priceTag: String,
    val title: String,
    val summary: String,
    val badgeLabel: String,
    val ctaText: String,
)

/**
 * High-craft Obsidian Liquid Glass preview tease shown ONLY when the signed-in or local user
 * holds zero unlocked cosmetics (`!entitlements.hasAnyCosmetics`) on sideload builds.
 * Renders a live interactive Profile Stage matching the app's own theme tokens cleanly.
 */
@Composable
fun SupporterCosmeticsPreviewCard(
    onClaimOrTransferClick: (() -> Unit)? = null,
    claimButtonLabel: String = "Claim / Shift",
    onViewSupportersClick: (() -> Unit)? = null,
    previewProfileName: String = "Your Profile",
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    if (!CoreBuildConfig.IS_SIDELOAD_BUILD) return
    val entitlements = LocalEntitlements.current
    if (entitlements.hasAnyCosmetics) return

    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val allDescriptors = remember { PixelArtCatalog.allBundledCosmeticDescriptors() }
    val previewAvatars = remember(allDescriptors) {
        allDescriptors[CosmeticSlot.AVATAR_PRESET].orEmpty()
    }
    val previewBannerKeys = remember { PixelArtCatalog.bundledBannerKeys }
    val totalCatalogCount = previewAvatars.size + previewBannerKeys.size

    val tierOptions = remember(totalCatalogCount) {
        listOf(
            SupporterTierPreviewOption(
                id = "tier3",
                priceTag = "\$5+ / Member",
                title = "Full Vault Pass",
                summary = "All $totalCatalogCount items now + every future cosmetic drop",
                badgeLabel = "Full Vault",
                ctaText = "Unlock Full Vault on BMAC",
            ),
            SupporterTierPreviewOption(
                id = "tier2",
                priceTag = "\$1.01 – \$5",
                title = "Curator Pick",
                summary = "Hand-pick any 5 Collector Avatars & 5 Pixel Scenes",
                badgeLabel = "Curator Pick",
                ctaText = "Pick Your 10 on BMAC",
            ),
            SupporterTierPreviewOption(
                id = "tier1",
                priceTag = "\$1 or less",
                title = "Starter Drop",
                summary = "2 random Collector Avatars + 2 random Pixel Scenes",
                badgeLabel = "Starter",
                ctaText = "Unlock Starter on BMAC",
            ),
        )
    }

    var selectedBannerIndex by remember(previewBannerKeys) { mutableIntStateOf(0) }
    val selectedBannerKey = previewBannerKeys.getOrElse(selectedBannerIndex) { "pixel.neon_skyline" }
    var selectedAvatarKey by remember(previewAvatars) {
        mutableStateOf(previewAvatars.firstOrNull()?.key)
    }
    var selectedTierId by remember { mutableStateOf("tier3") }

    val bannerMeta = remember(selectedBannerKey) {
        PixelArtCatalog.resolveBanner(selectedBannerKey)
    }
    val selectedAvatarMeta = remember(selectedAvatarKey, previewAvatars) {
        previewAvatars.firstOrNull { it.key == selectedAvatarKey }
    }
    val selectedTier = remember(selectedTierId, tierOptions) {
        tierOptions.firstOrNull { it.id == selectedTierId } ?: tierOptions.first()
    }
    val cleanProfileName = remember(previewProfileName) {
        previewProfileName.trim().ifEmpty { "Your Profile" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
            .padding(Dimens.spacing16),
    ) {
        // 1. Live Interactive Profile Hero Stage (shows how User Profile transforms)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2.25f)
                .clip(ShapeL)
                .background(EuthopiarColors.LcdBackground)
                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeL)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next Pixel Scene",
                    onClick = {
                        if (previewBannerKeys.isNotEmpty()) {
                            selectedBannerIndex = (selectedBannerIndex + 1) % previewBannerKeys.size
                        }
                    },
                ),
        ) {
            Crossfade(
                targetState = selectedBannerKey,
                animationSpec = if (reduceMotion) snap() else tween(220, easing = Motion.EaseOutQuint),
                label = "previewHeroBanner",
            ) { sceneKey ->
                PixelArtBannerBackdrop(
                    bannerKey = sceneKey,
                    requireEntitlementCheck = false,
                    topScrimAlpha = 0.22f,
                    bottomScrimAlpha = 0.80f,
                    horizontalLeftScrimAlpha = 0.56f,
                    showBottomAccentHairline = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Quiet tabular scene index readout (top-right)
            if (previewBannerKeys.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(ShapeFull)
                        .background(Color.Black.copy(alpha = 0.54f))
                        .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.18f), ShapeFull)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${selectedBannerIndex + 1}/${previewBannerKeys.size}",
                        style = AppTypography.captionCompat(10).tabularNumbers().copy(
                            color = EuthopiarColors.TextWhite88,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite72,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            // Live composited identity lockup matching SettingsRootScreen active profile row
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White.copy(alpha = 0.86f), CircleShape)
                        .padding(2.dp)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val activeAvatar = selectedAvatarMeta
                    if (activeAvatar != null) {
                        Crossfade(
                            targetState = activeAvatar.key,
                            animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
                            label = "previewHeroAvatar",
                        ) { avatarKey ->
                            val item = previewAvatars.firstOrNull { it.key == avatarKey } ?: activeAvatar
                            GiftedAvatarThumbnail(
                                avatarKey = item.key,
                                label = item.label,
                                artUrl = item.artUrl,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = cleanProfileName,
                            style = AppTypography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Box(
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(Color.Black.copy(alpha = 0.50f))
                                .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.24f), ShapeFull)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = selectedTier.badgeLabel,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = EuthopiarColors.TextWhite88,
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = buildString {
                            append(bannerMeta.title)
                            if (selectedAvatarMeta != null) {
                                append(" · ")
                                append(selectedAvatarMeta.label)
                            }
                        },
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 2. Scene Thumbnail Strip (matches ProfileStudioSheet scene card proportions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pixel scenes (${previewBannerKeys.size})",
                style = AppGlassTypography.sectionLabel,
            )
            Text(
                text = bannerMeta.title,
                style = AppGlassTypography.caption.copy(
                    fontSize = 11.sp,
                    color = EuthopiarColors.TextWhite82,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            previewBannerKeys.forEachIndexed { idx, key ->
                val resolved = remember(key) { PixelArtCatalog.resolveBanner(key) }
                val active = idx == selectedBannerIndex
                Column(
                    modifier = Modifier
                        .width(108.dp)
                        .clip(ShapeM)
                        .background(
                            if (active) Color.White.copy(alpha = 0.12f)
                            else EuthopiarColors.SurfaceSubtle,
                        )
                        .border(
                            width = if (active) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                            color = if (active) Color.White else EuthopiarGlassTokens.HairlineBorder,
                            shape = ShapeM,
                        )
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { selectedBannerIndex = idx },
                        ),
                ) {
                    PixelBannerBitmapImage(
                        bundled = resolved,
                        animate = false,
                        contentDescription = resolved.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    )
                    Text(
                        text = resolved.title,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (active) Color.White else EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 3. Collector Avatar Rail (matches ProfileStudioSheet AvatarWithThinRing chrome)
        if (previewAvatars.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Collector avatars (${previewAvatars.size})",
                    style = AppGlassTypography.sectionLabel,
                )
                if (selectedAvatarMeta != null) {
                    Text(
                        text = selectedAvatarMeta.label,
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite82,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                previewAvatars.forEach { avatar ->
                    val active = avatar.key == selectedAvatarKey
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (active) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                color = if (active) Color.White else EuthopiarGlassTokens.HairlineBorder,
                                shape = CircleShape,
                            )
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = { selectedAvatarKey = avatar.key },
                            )
                            .padding(3.dp),
                    ) {
                        GiftedAvatarThumbnail(
                            avatarKey = avatar.key,
                            label = avatar.label,
                            artUrl = avatar.artUrl,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))
        HairlineDivider()
        Spacer(modifier = Modifier.height(Dimens.spacing12))

        // 4. Scannable Tier Comparison Selector (Monochrome Obsidian Chrome)
        Text(
            text = "Unlock tiers on Buy Me a Coffee",
            style = AppGlassTypography.sectionLabel,
        )
        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tierOptions.forEach { option ->
                val isSelected = option.id == selectedTierId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeM)
                        .background(
                            if (isSelected) Color.White.copy(alpha = 0.11f)
                            else EuthopiarColors.SurfaceSubtle,
                        )
                        .border(
                            width = if (isSelected) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                            color = if (isSelected) Color.White.copy(alpha = 0.72f) else EuthopiarGlassTokens.HairlineBorder,
                            shape = ShapeM,
                        )
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { selectedTierId = option.id },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(
                                        if (isSelected) Color.White
                                        else EuthopiarColors.SurfaceElevated,
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = option.priceTag,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        color = if (isSelected) EuthopiarColors.TextDark else EuthopiarColors.TextWhite88,
                                    ).tabularNumbers(),
                                )
                            }
                            Text(
                                text = option.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = option.summary,
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                color = if (isSelected) EuthopiarColors.TextWhite72 else EuthopiarColors.TextWhite54,
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color.White else EuthopiarColors.HairlineBorderActive,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = EuthopiarColors.TextDark,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing16))

        // 5. Primary Pure-White Pill CTA (matches GiftBoxScreen primary action buttons)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                .clip(ShapeFull)
                .background(Color.White)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                    role = Role.Button,
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(DonationConfig.BUY_ME_A_COFFEE_URL))
                            )
                        }
                    },
                )
                .padding(horizontal = Dimens.spacing16),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Coffee,
                    contentDescription = null,
                    tint = EuthopiarColors.TextDark,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = selectedTier.ctaText,
                    style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = EuthopiarColors.TextDark,
                    modifier = Modifier.size(13.dp),
                )
            }
        }

        // Secondary Obsidian Actions Row (Supporters Wall + Claim/Shift)
        if (onViewSupportersClick != null || onClaimOrTransferClick != null) {
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
            ) {
                if (onViewSupportersClick != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(ShapeFull)
                            .background(EuthopiarColors.SurfaceSubtle)
                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onViewSupportersClick,
                            )
                            .padding(horizontal = Dimens.spacing12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite88,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Supporters",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (onClaimOrTransferClick != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 42.dp)
                            .clip(ShapeFull)
                            .background(EuthopiarColors.SurfaceSubtle)
                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onClaimOrTransferClick,
                            )
                            .padding(horizontal = Dimens.spacing12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LockOpen,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite88,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = claimButtonLabel,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))
        Text(
            text = "Bound to 1 Google account at a time · Shift perks between accounts anytime.",
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                color = EuthopiarColors.TextWhite54,
            ),
        )
    }
}

private fun AppTypography.captionCompat(sizeSp: Int): TextStyle = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp + 4).sp,
)
