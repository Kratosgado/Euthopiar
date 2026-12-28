package com.euthopiar.ui.gifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.euthopiar.core.BuildConfig as CoreBuildConfig
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.SupporterConfig
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.ui.components.PrimaryButton
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveGlassSurface
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState


private val PreviewStageShape = RoundedCornerShape(18.dp)
private val LeadSceneShape = RoundedCornerShape(14.dp)
private val SmallSceneShape = RoundedCornerShape(12.dp)

/**
 * Refined v5 Instant View showcase shown ONLY when the user holds zero unlocked cosmetics
 * on sideload builds. Zero horizontal rails, zero card trios, zero overlays stamped on art:
 * live Profile/Switcher/Header morph stage, bright scene grid, expandable 18-avatar grid,
 * and calm hairline tier rows.
 */
@Composable
fun SupporterCosmeticsPreviewCard(
    onClaimOrTransferClick: (() -> Unit)? = null,
    claimButtonLabel: String = "Already supported? Link or shift receipt",
    onViewSupportersClick: (() -> Unit)? = null,
    onSupportClick: (() -> Unit)? = null,
    userEmail: String? = null,
    supportersSummary: String? = null,
    previewProfileName: String = "Your Profile",
    hazeState: HazeState? = null,
    showEmbeddedCta: Boolean = true,
    onActiveSceneAccentChange: ((Color) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!CoreBuildConfig.IS_SIDELOAD_BUILD) return
    val entitlements = LocalEntitlements.current
    if (entitlements.hasAnyCosmetics) return

    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val haptic = LocalHapticFeedback.current
    var showSupportChooser by remember { mutableStateOf(false) }

    val allDescriptors = remember { PixelArtCatalog.allBundledCosmeticDescriptors() }
    val previewAvatars = remember(allDescriptors) {
        allDescriptors[CosmeticSlot.AVATAR_PRESET].orEmpty()
    }
    val previewBannerKeys = remember { PixelArtCatalog.bundledBannerKeys }

    var selectedBannerIndex by remember(previewBannerKeys) { mutableIntStateOf(0) }
    var selectedAvatarKey by remember(previewAvatars) { mutableStateOf(previewAvatars.firstOrNull()?.key) }
    var contextTabIndex by remember { mutableIntStateOf(0) }
    var scenesExpanded by remember { mutableStateOf(false) }
    var avatarsExpanded by remember { mutableStateOf(false) }

    val safeBannerIndex = selectedBannerIndex.coerceIn(0, (previewBannerKeys.size - 1).coerceAtLeast(0))
    val selectedBannerKey = previewBannerKeys.getOrElse(safeBannerIndex) { "pixel.neon_skyline" }
    val bannerMeta = remember(selectedBannerKey) { PixelArtCatalog.resolveBanner(selectedBannerKey) }
    val selectedAvatarMeta = remember(selectedAvatarKey, previewAvatars) {
        previewAvatars.firstOrNull { it.key == selectedAvatarKey }
    }
    val cleanProfileName = remember(previewProfileName) {
        previewProfileName.trim().ifEmpty { "Your Profile" }
    }
    val screenBg = if (isAmoled) Color.Black else Color(0xFF06070B)

    val animatedAccent by animateColorAsState(
        targetValue = bannerMeta.accentColor,
        animationSpec = if (reduceMotion) snap() else tween(360, easing = Motion.EaseOutQuint),
        label = "giftV5Accent",
    )
    LaunchedEffect(bannerMeta.accentColor) {
        onActiveSceneAccentChange?.invoke(bannerMeta.accentColor)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // 1. Live App Preview Stage (uncropped 4.5:1 diorama above calm profile band)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PreviewStageShape)
                .background(Color(0xFF0D0D10))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), PreviewStageShape)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next scene",
                    onClick = {
                        if (previewBannerKeys.size > 1) {
                            selectedBannerIndex = (safeBannerIndex + 1) % previewBannerKeys.size
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = contextTabIndex,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith fadeOut(tween(120, easing = Motion.DrawerCurve))
                },
                contentAlignment = Alignment.Center,
                label = "v5ContextStage",
            ) { tab ->
                when (tab) {
                    0 -> Column(modifier = Modifier.fillMaxWidth()) {
                        Crossfade(
                            targetState = selectedBannerKey,
                            animationSpec = if (reduceMotion) snap() else tween(220, easing = Motion.EaseOutQuint),
                            label = "v5HeroBanner",
                        ) { sceneKey ->
                            PixelBannerBitmapImage(
                                bundled = remember(sceneKey) { PixelArtCatalog.resolveBanner(sceneKey) },
                                animate = true,
                                usePreviewTeaser = true,
                                contentDescription = bannerMeta.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(180f / 40f),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0D0D10))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            selectedAvatarMeta?.let { av ->
                                Crossfade(
                                    targetState = av.key,
                                    animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
                                    label = "v5HeroAvatar",
                                    modifier = Modifier.offset(y = (-22).dp),
                                ) { key ->
                                    val item = previewAvatars.firstOrNull { it.key == key } ?: av
                                    GiftedAvatarThumbnail(
                                        avatarKey = item.key,
                                        label = item.label,
                                        artUrl = item.artUrl,
                                        usePreviewTeaser = true,
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF0D0D10))
                                            .border(2.dp, Color.White, CircleShape),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cleanProfileName,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        letterSpacing = (-0.25).sp,
                                        color = Color.White,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(bannerMeta.title)
                                        if (selectedAvatarMeta != null) {
                                            append(" · ")
                                            append(shortAvatarLabel(selectedAvatarMeta.label))
                                        }
                                    },
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 12.sp,
                                        color = EuthopiarColors.TextWhite72,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    1 -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                selectedAvatarMeta?.let { av ->
                                    GiftedAvatarThumbnail(
                                        avatarKey = av.key,
                                        label = av.label,
                                        artUrl = av.artUrl,
                                        usePreviewTeaser = true,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, Color.White, CircleShape),
                                    )
                                }
                                Text(
                                    text = cleanProfileName,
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
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "G",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 17.sp,
                                            color = EuthopiarColors.TextWhite42,
                                        ),
                                    )
                                }
                                Text(
                                    text = "Guest",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 12.sp,
                                        color = EuthopiarColors.TextWhite42,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(ShapeFull)
                                .border(0.6.dp, Color.White.copy(alpha = 0.18f), ShapeFull),
                        ) {
                            PixelArtBannerBackdrop(
                                bannerKey = selectedBannerKey,
                                requireEntitlementCheck = false,
                                animate = false,
                                usePreviewTeaser = true,
                                topScrimAlpha = 0.25f,
                                bottomScrimAlpha = 0.62f,
                                horizontalLeftScrimAlpha = 0.78f,
                                showBottomAccentHairline = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "EUTHOPIAR",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        letterSpacing = 1.1.sp,
                                        color = Color.White,
                                    ),
                                )
                                selectedAvatarMeta?.let { av ->
                                    GiftedAvatarThumbnail(
                                        avatarKey = av.key,
                                        label = av.label,
                                        artUrl = av.artUrl,
                                        usePreviewTeaser = true,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, Color.White.copy(alpha = 0.92f), CircleShape),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Top bar on your home screen",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.5.sp,
                                color = EuthopiarColors.TextWhite42,
                            ),
                        )
                    }
                }
            }
        }

        // Calm underline context switcher (zero heavy pill boxes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
        ) {
            listOf("Profile", "Switcher", "Header").forEachIndexed { idx, label ->
                val active = idx == contextTabIndex
                val textColor by animateColorAsState(
                    targetValue = if (active) Color.White else EuthopiarColors.TextWhite42,
                    animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
                    label = "v5CtxInk_$idx",
                )
                val lineScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
                    label = "v5CtxLine_$idx",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Tab,
                            onClick = { contextTabIndex = idx },
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = textColor,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .graphicsLayer {
                                scaleX = lineScale
                                alpha = lineScale
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                            }
                            .clip(ShapeFull)
                            .background(Color.White),
                    )
                }
            }
        }

        // 2. Concise Plain Headline
        Text(
            text = "Living worlds for your profile.",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.75).sp,
                color = Color.White,
            ),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${previewBannerKeys.size} pixel scenes, ${previewAvatars.size} avatars, and ${com.euthopiar.data.icons.AppIconManager.premiumIcons.size} launcher icons. Streaming stays free and ad-free.",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 13.5.sp,
                lineHeight = 19.5.sp,
                color = EuthopiarColors.TextWhite72,
            ),
        )

        Spacer(modifier = Modifier.height(24.dp))

        // 3. Open Scene Grid (zero sideways rail, zero overlays stamped on art)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Scenes",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            Text(
                text = "Shuffle",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = animatedAccent,
                ),
                modifier = Modifier
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            if (previewBannerKeys.size > 1) {
                                selectedBannerIndex = (safeBannerIndex + 1) % previewBannerKeys.size
                            }
                            if (previewAvatars.size > 1) {
                                val curAvIdx = previewAvatars.indexOfFirst { it.key == selectedAvatarKey }.coerceAtLeast(0)
                                selectedAvatarKey = previewAvatars[(curAvIdx + 3) % previewAvatars.size].key
                            }
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (previewBannerKeys.isNotEmpty()) {
            val leadKey = previewBannerKeys.first()
            SceneLookbookTile(
                bannerKey = leadKey,
                isSelected = safeBannerIndex == 0,
                isLead = true,
                animate = safeBannerIndex == 0,
                trailingMeta = "${previewBannerKeys.size} scenes",
                onClick = { selectedBannerIndex = 0 },
            )
            val firstPair = previewBannerKeys.drop(1).take(2)
            if (firstPair.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    firstPair.forEachIndexed { idx, key ->
                        val actualIdx = idx + 1
                        SceneLookbookTile(
                            bannerKey = key,
                            isSelected = safeBannerIndex == actualIdx,
                            isLead = false,
                            animate = safeBannerIndex == actualIdx,
                            trailingMeta = null,
                            onClick = { selectedBannerIndex = actualIdx },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (firstPair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }

            val extraScenes = previewBannerKeys.drop(3)
            if (extraScenes.isNotEmpty()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = scenesExpanded,
                    enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180, easing = Motion.EaseOutQuint)) + expandVertically(tween(240, easing = Motion.EaseOutQuint)),
                    exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(120)) + shrinkVertically(tween(180, easing = Motion.DrawerCurve)),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 10.dp),
                    ) {
                        extraScenes.chunked(2).forEachIndexed { pairIdx, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEachIndexed { colIdx, key ->
                                    val actualIdx = 3 + pairIdx * 2 + colIdx
                                    SceneLookbookTile(
                                        bannerKey = key,
                                        isSelected = safeBannerIndex == actualIdx,
                                        isLead = false,
                                        animate = safeBannerIndex == actualIdx,
                                        trailingMeta = null,
                                        onClick = { selectedBannerIndex = actualIdx },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (scenesExpanded) "Show fewer scenes" else "Show all ${previewBannerKeys.size} scenes",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                    modifier = Modifier
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { scenesExpanded = !scenesExpanded },
                        )
                        .padding(vertical = 4.dp),
                )
            }
        }

        // 4. Tactile Fanned Companion Deck (4 animated pixel mascots) + Illustrated Portraits Grid
        if (previewAvatars.isNotEmpty()) {
            val animCompanions = remember(previewAvatars) {
                previewAvatars.filter { PixelArtCatalog.isAnimatedAvatar(it.key) }
            }
            val staticPortraits = remember(previewAvatars) {
                previewAvatars.filterNot { PixelArtCatalog.isAnimatedAvatar(it.key) }
            }
            var activeCompanionIndex by remember(animCompanions) {
                mutableIntStateOf(if (animCompanions.size > 1) 1 else 0)
            }

            if (animCompanions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Companions",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp,
                            letterSpacing = (-0.2).sp,
                            color = Color.White,
                        ),
                    )
                    Text(
                        text = shortAvatarLabel(
                            animCompanions.getOrElse(activeCompanionIndex) { animCompanions.first() }.label,
                        ),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.5.sp,
                            color = EuthopiarColors.TextWhite42,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                CompanionFanDeck(
                    companions = animCompanions,
                    activeIndex = activeCompanionIndex,
                    selectedKey = selectedAvatarKey,
                    ownedKeys = null,
                    equippedKey = null,
                    usePreviewTeaser = true,
                    accentColor = animatedAccent,
                    reduceMotion = reduceMotion,
                    onActiveIndexChange = { newIdx ->
                        activeCompanionIndex = newIdx
                        selectedAvatarKey = animCompanions[newIdx].key
                    },
                    onSelect = { comp ->
                        selectedAvatarKey = comp.key
                    },
                )
            }

            val gridAvatars = if (animCompanions.isNotEmpty()) staticPortraits else previewAvatars
            if (gridAvatars.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (animCompanions.isNotEmpty()) "Portraits" else "Avatars",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp,
                            letterSpacing = (-0.2).sp,
                            color = Color.White,
                        ),
                    )
                    Text(
                        text = "${gridAvatars.size} editions",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite42,
                        ).tabularNumbers(),
                        maxLines = 1,
                    )
                }
                Spacer(modifier = Modifier.height(11.dp))

                val hasMoreAvatars = gridAvatars.size > 10
                val shownAvatars = if (avatarsExpanded || !hasMoreAvatars) gridAvatars else gridAvatars.take(10)
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    shownAvatars.chunked(5).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            rowItems.forEach { av ->
                                AvatarPickerCircle(
                                    avatar = av,
                                    selected = av.key == selectedAvatarKey,
                                    ringGapColor = screenBg,
                                    accentColor = animatedAccent,
                                    reduceMotion = reduceMotion,
                                    onClick = { selectedAvatarKey = av.key },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat((5 - rowItems.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                if (hasMoreAvatars) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (avatarsExpanded) "Show fewer" else "Show all ${gridAvatars.size} avatars",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = EuthopiarColors.TextWhite54,
                        ),
                        modifier = Modifier
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = { avatarsExpanded = !avatarsExpanded },
                            )
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }

        // 4b. Premium App Icons Tease Strip (5 Vault-only colored liquid-glass launcher icons)
        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "App icons",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            Text(
                text = "${com.euthopiar.data.icons.AppIconManager.premiumIcons.size} Vault editions",
                style = AppGlassTypography.caption.tabularNumbers().copy(
                    fontSize = 11.sp,
                    color = EuthopiarColors.TextWhite54,
                ),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                count = com.euthopiar.data.icons.AppIconManager.premiumIcons.size,
                key = { idx -> com.euthopiar.data.icons.AppIconManager.premiumIcons[idx].id },
            ) { idx ->
                val icon = com.euthopiar.data.icons.AppIconManager.premiumIcons[idx]
                val sqShape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier.width(64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(sqShape)
                            .background(Color(0xFF0E1015))
                            .border(0.8.dp, icon.accentColor.copy(alpha = 0.48f), sqShape)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "${icon.label} app icon preview",
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    onActiveSceneAccentChange?.invoke(icon.accentColor)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.euthopiar.ui.icons.AppIconArtwork(
                            icon = icon,
                            contentDescription = icon.label,
                            usePreviewTeaser = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = icon.label.substringBefore(" "),
                        style = AppGlassTypography.caption.copy(
                            fontSize = 10.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 5. Honest Indie Promise + Supporters Wall link (tier selection lives solely in Support dialog)
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Zero ads. Zero locked streams. Built by one indie developer — support keeps servers running and cosmetics are a thank-you.",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = EuthopiarColors.TextWhite54,
            ),
        )
        if (onViewSupportersClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            HairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClick = onViewSupportersClick,
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = supportersSummary ?: "Supporters wall",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = EuthopiarColors.TextWhite82,
                    ).tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite42,
                    modifier = Modifier.size(18.dp),
                )
            }
            HairlineDivider()
        }

        if (showEmbeddedCta) {
            Spacer(modifier = Modifier.height(16.dp))
            PrimaryButton(
                text = "Support Euthopiar",
                icon = Icons.Outlined.Coffee,
                ambientGlowColor = animatedAccent,
                onClick = {
                    if (onSupportClick != null) onSupportClick()
                    else showSupportChooser = true
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (onClaimOrTransferClick != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val secPress = rememberLiquidPressState()
                val secProgress = animateLiquidPressProgress(isPressed = secPress.isPressed)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .adaptiveGlassPressable(
                            pressState = secPress,
                            liquidSwellScale = 1.02f,
                            frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = onClaimOrTransferClick,
                        )
                        .adaptiveGlassSurface(
                            shape = ShapeFull,
                            cornerRadius = 22.dp,
                            hazeState = hazeState,
                            pressProgress = secProgress,
                            appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                            isAmoled = isAmoled,
                        )
                        .padding(horizontal = 12.dp),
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
                                fontSize = 12.5.sp,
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

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = userEmail,
            onDismiss = { showSupportChooser = false },
        )
    }
}

/**
 * Shared spring-driven fanned companion deck supporting horizontal swipe/flick AND tap-to-center.
 * Runs at 120fps on GPU transforms (`graphicsLayer` + placement-phase `offset`).
 */
@Composable
internal fun CompanionFanDeck(
    companions: List<UnlockedCosmeticItem>,
    activeIndex: Int,
    selectedKey: String?,
    ownedKeys: Set<String>?,
    equippedKey: String?,
    usePreviewTeaser: Boolean,
    accentColor: Color,
    reduceMotion: Boolean,
    onActiveIndexChange: (Int) -> Unit,
    onSelect: (UnlockedCosmeticItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (companions.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val safeCompIdx = activeIndex.coerceIn(0, (companions.size - 1).coerceAtLeast(0))
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .pointerInput(companions.size, safeCompIdx) {
                if (companions.size <= 1) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumPx = 0f },
                    onDragCancel = { dragAccumPx = 0f },
                    onDragEnd = {
                        val thresholdPx = 42.dp.toPx()
                        if (dragAccumPx <= -thresholdPx && safeCompIdx < companions.lastIndex) {
                            val next = safeCompIdx + 1
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onActiveIndexChange(next)
                            onSelect(companions[next])
                        } else if (dragAccumPx >= thresholdPx && safeCompIdx > 0) {
                            val prev = safeCompIdx - 1
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onActiveIndexChange(prev)
                            onSelect(companions[prev])
                        }
                        dragAccumPx = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumPx = (dragAccumPx + dragAmount).coerceIn(-160f, 160f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val dragDp = (dragAccumPx * 0.14f).coerceIn(-22f, 22f)
        companions.forEachIndexed { idx, comp ->
            val rel = idx - safeCompIdx
            val absRel = kotlin.math.abs(rel)
            val normKey = com.euthopiar.core.gifts.CosmeticSanitizer.sanitizeCosmeticKey(comp.key)?.lowercase() ?: comp.key.lowercase()
            val isOwned = ownedKeys == null || normKey in ownedKeys
            val isEquipped = equippedKey != null && comp.key == equippedKey
            val isFront = (rel == 0 && selectedKey == comp.key) || (rel == 0 && companions.none { it.key == selectedKey })
            val txTarget = rel * 76f + (if (rel == 0) dragDp else dragDp * 0.55f)
            val tyTarget = absRel * 7f - (if (rel == 0) 5f else 0f)
            val rotTarget = rel * 5f + (dragDp * 0.08f)
            val scTarget = if (rel == 0) 1.06f else (1f - absRel * 0.08f).coerceAtLeast(0.84f)
            val baseAlpha = if (rel == 0) 1f else (0.82f - absRel * 0.16f).coerceAtLeast(0.45f)
            val alphaTarget = if (isOwned) baseAlpha else (baseAlpha * 0.58f)

            val animTx by animateFloatAsState(
                targetValue = txTarget,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "compTx_$idx",
            )
            val animTy by animateFloatAsState(
                targetValue = tyTarget,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "compTy_$idx",
            )
            val animRot by animateFloatAsState(
                targetValue = if (reduceMotion) 0f else rotTarget,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "compRot_$idx",
            )
            val animScale by animateFloatAsState(
                targetValue = if (reduceMotion) (if (rel == 0) 1.02f else 0.94f) else scTarget,
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 360f),
                label = "compScale_$idx",
            )
            val cardShape = RoundedCornerShape(16.dp)
            Column(
                modifier = Modifier
                    .zIndex((10 - absRel).toFloat())
                    .offset { IntOffset(animTx.dp.roundToPx(), animTy.dp.roundToPx()) }
                    .size(width = 104.dp, height = 132.dp)
                    .graphicsLayer {
                        rotationZ = animRot
                        scaleX = animScale
                        scaleY = animScale
                        alpha = alphaTarget
                    }
                    .clip(cardShape)
                    .background(if (rel == 0) Color(0xFF232328) else Color(0xFF1C1C1E))
                    .border(
                        width = if (isFront) 1.5.dp else 0.6.dp,
                        color = when {
                            isFront && isOwned -> Color.White
                            isFront -> accentColor.copy(alpha = 0.75f)
                            else -> Color.White.copy(alpha = 0.12f)
                        },
                        shape = cardShape,
                    )
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = comp.label,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onActiveIndexChange(idx)
                            onSelect(comp)
                        },
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.size(84.dp)) {
                    GiftedAvatarThumbnail(
                        avatarKey = comp.key,
                        label = comp.label,
                        artUrl = comp.artUrl,
                        usePreviewTeaser = usePreviewTeaser || !isOwned,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    if (isEquipped) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF34D399))
                                .border(1.dp, Color(0xFF121216), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Equipped",
                                tint = Color(0xFF062116),
                                modifier = Modifier.size(10.dp),
                            )
                        }
                    } else if (!isOwned) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0D0D12))
                                .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Locked",
                                tint = Color.White,
                                modifier = Modifier.size(9.dp),
                            )
                        }
                    }
                }
                Text(
                    text = shortAvatarLabel(comp.label).substringBefore(" "),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = if (rel == 0) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 11.sp,
                        color = if (rel == 0) Color.White else EuthopiarColors.TextWhite72,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun SceneLookbookTile(
    bannerKey: String,
    isSelected: Boolean,
    isLead: Boolean,
    animate: Boolean,
    trailingMeta: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    usePreviewTeaser: Boolean = true,
    remoteArtUrl: String? = null,
    isEquipped: Boolean = false,
    isLocked: Boolean = false,
) {
    val resolved = remember(bannerKey) { PixelArtCatalog.resolveBanner(bannerKey) }
    val shape = if (isLead) LeadSceneShape else SmallSceneShape
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCard,
                role = Role.Button,
                onClickLabel = resolved.title,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(180f / 40f)
                .graphicsLayer {
                    alpha = when {
                        isSelected -> 1f
                        isLocked -> 0.56f
                        else -> 0.88f
                    }
                }
                .clip(shape)
                .background(Color(0xFF0D1017))
                .then(
                    if (isSelected) Modifier.border(2.dp, Color.White, shape)
                    else Modifier.border(0.5.dp, Color.White.copy(alpha = 0.12f), shape)
                ),
        ) {
            PixelBannerBitmapImage(
                bundled = resolved,
                remoteArtUrl = remoteArtUrl,
                animate = animate,
                usePreviewTeaser = usePreviewTeaser || isLocked,
                contentDescription = resolved.title,
                modifier = Modifier.fillMaxSize(),
            )
            if (isEquipped) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (isLead) 6.dp else 4.dp)
                        .size(if (isLead) 18.dp else 15.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34D399))
                        .border(1.dp, Color(0xFF0A0A0E), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Equipped",
                        tint = Color(0xFF062116),
                        modifier = Modifier.size(if (isLead) 11.dp else 9.dp),
                    )
                }
            } else if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC0D0D12))
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked",
                        tint = Color.White,
                        modifier = Modifier.size(9.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resolved.title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    fontSize = if (isLead) 12.5.sp else 11.5.sp,
                    color = if (isSelected) Color.White else EuthopiarColors.TextWhite72,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (trailingMeta != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = trailingMeta,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        color = if (isEquipped) Color(0xFF34D399) else EuthopiarColors.TextWhite42,
                    ).tabularNumbers(),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AvatarPickerCircle(
    avatar: UnlockedCosmeticItem,
    selected: Boolean,
    ringGapColor: Color,
    accentColor: Color,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAnimated = remember(avatar.key) { PixelArtCatalog.isAnimatedAvatar(avatar.key) }
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "v5AvatarScale",
    )
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = avatar.label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier
                            .border(1.5.dp, Color.White, CircleShape)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(ringGapColor)
                    } else {
                        Modifier.border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            GiftedAvatarThumbnail(
                avatarKey = avatar.key,
                label = avatar.label,
                artUrl = avatar.artUrl,
                usePreviewTeaser = true,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        }
        if (isAnimated) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ringGapColor)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
    }
}

internal fun shortAvatarLabel(raw: String): String =
    raw.replace("Premium Avatar ", "Edition ").trim().ifEmpty { "Avatar" }

private fun AppTypography.captionCompat(sizeSp: Int): TextStyle = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = sizeSp.sp,
    lineHeight = (sizeSp + 4).sp,
)

@Composable
fun ProfileCosmeticsTeaseBanner(
    previewProfileName: String,
    onExploreGiftBox: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!CoreBuildConfig.IS_SIDELOAD_BUILD || LocalEntitlements.current.hasAnyCosmetics) return

    val reduceMotion = LocalReduceMotion.current
    val previewBannerKeys = remember { PixelArtCatalog.bundledBannerKeys }
    var selectedBannerIndex by remember(previewBannerKeys) { mutableIntStateOf(0) }
    val selectedBannerKey = previewBannerKeys.getOrElse(selectedBannerIndex) { "pixel.neon_skyline" }
    val bannerMeta = remember(selectedBannerKey) {
        PixelArtCatalog.resolveBanner(selectedBannerKey)
    }
    val collectorAvatar = remember {
        PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty().firstOrNull()
    }
    val cleanProfileName = remember(previewProfileName) {
        previewProfileName.trim().ifEmpty { "Your Profile" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeCard)
            .background(Color(0xFF1C1C1E))
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), ShapeCard),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next pixel scene",
                    onClick = {
                        if (previewBannerKeys.isNotEmpty()) {
                            selectedBannerIndex = (selectedBannerIndex + 1) % previewBannerKeys.size
                        }
                    },
                ),
        ) {
            Crossfade(
                targetState = selectedBannerKey,
                animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
                label = "profileTeaseBanner",
            ) { sceneKey ->
                PixelBannerBitmapImage(
                    bundled = remember(sceneKey) { PixelArtCatalog.resolveBanner(sceneKey) },
                    animate = true,
                    usePreviewTeaser = true,
                    contentDescription = bannerMeta.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(180f / 40f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0D0D10))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-18).dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0D0D10))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (collectorAvatar != null) {
                        GiftedAvatarThumbnail(
                            avatarKey = collectorAvatar.key,
                            label = collectorAvatar.label,
                            artUrl = collectorAvatar.artUrl,
                            usePreviewTeaser = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cleanProfileName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = bannerMeta.title,
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Animated scenes & collector avatars",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Included when you support Euthopiar.",
                    style = AppGlassTypography.caption.copy(
                        fontSize = 11.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(ShapeFull)
                    .background(Color.White)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                        role = Role.Button,
                        onClick = onExploreGiftBox,
                    )
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Explore",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = EuthopiarColors.TextDark,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
