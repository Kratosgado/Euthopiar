package com.euthopiar.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.euthopiar.core.registry.PluginRegistry
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.splash.AppLaunchCoordinator
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarHeaderHazeTokens
import com.euthopiar.ui.theme.EuthopiarHeaderTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LiquidBackdropController
import com.euthopiar.ui.theme.LiquidGlassBackdropLayer
import com.euthopiar.ui.theme.LiquidGlassPreset
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveGlassSurface
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.animateHeaderVisibilityProgress
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.appleFrostedEdgeIllumination
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.headerBottomEdgeIllumination
import com.euthopiar.ui.theme.headerMotionGraphics
import com.euthopiar.ui.theme.headerScrollRevealTransform
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.liquidButtonIconMotion
import com.euthopiar.ui.theme.liquidGlassPressable
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.animation.core.EaseInOut
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy

/**
 * Shared Top Header Bar surface implementing Euthopiar's canonical Home Header design tokens:
 * - Supports both **Frosted Glass** ([EuthopiarHeaderHazeTokens]: 36dp diffusion blur, smoked cool-grey tint, bottom-only edge glow & hairline)
 *   and **Liquid Glass** ([LiquidGlassPreset.HEADER_BAR]: optical AGSL backdrop bending along the bottom meniscus, smoked cool-grey rim).
 * - Drives continuous scroll activation & distinct Frosted vs Liquid appear/disappear transforms.
 */
@Composable
fun BoxScope.EuthopiarHeaderBackdrop(
    glassFraction: () -> Float,
    hazeState: HazeState?,
    liquidBackdropController: LiquidBackdropController? = null,
    showArtworkScrim: Boolean = false,
    pixelBannerKey: String? = null,
    useProgressiveEdgeBlur: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val glassPerfMode = com.euthopiar.ui.theme.LocalGlassPerformanceMode.current
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val fallbackColor = EuthopiarHeaderHazeTokens.fallbackColor(isAmoled)

    val canUseHeaderLiquidGpu = isLiquidGlass &&
        !useProgressiveEdgeBlur &&
        !glassPerfMode &&
        uiBlurEnabled &&
        !isLowEnd &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        liquidBackdropController != null
    val isUsingHaze = uiBlurEnabled && !isLowEnd && hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val isBarGlassActive by remember(glassFraction) {
        derivedStateOf { glassFraction().coerceIn(0f, 1f) > EuthopiarHeaderTokens.GlassActivationThreshold }
    }

    if (showArtworkScrim || useProgressiveEdgeBlur) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val currentFraction = glassFraction().coerceIn(0f, 1f)
                    val artworkAlpha = if (showArtworkScrim) {
                        (1f - currentFraction).coerceIn(0f, 1f) * EuthopiarHeaderTokens.ArtworkScrimMaxAlpha
                    } else {
                        0f
                    }
                    // Retain gentle top contrast scrim when tintless progressive blur is active over bright posters
                    val progressiveMinAlpha = if (useProgressiveEdgeBlur) currentFraction * 0.62f else 0f
                    val topScrimAlpha = maxOf(artworkAlpha, progressiveMinAlpha)
                    if (topScrimAlpha > 0.002f) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = topScrimAlpha),
                                0.58f to Color.Black.copy(
                                    alpha = topScrimAlpha * 0.56f
                                ),
                                1.0f to Color.Transparent
                            )
                        )
                    }
                }
        )
    }

    if (isBarGlassActive) {
        Box(
            modifier = modifier
                .matchParentSize()
                .clipToBounds()
                .headerScrollRevealTransform(
                    fractionProvider = glassFraction,
                    glassStyle = glassStyle,
                    reduceMotion = reduceMotion
                )
        ) {
            if (canUseHeaderLiquidGpu) {
                LiquidGlassBackdropLayer(
                    shape = RectangleShape,
                    cornerRadius = 1.dp,
                    hazeState = hazeState,
                    preset = LiquidGlassPreset.HEADER_BAR,
                    backdropControllerOverride = liquidBackdropController,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                // Extend 1px past top/left (clipped cleanly by outer clipToBounds) so Haze 1.7.2 never sees
                // effect.positionOnScreen == Offset.Zero and skips the area draw loop.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .layout { measurable, constraints ->
                            val w = if (constraints.hasBoundedWidth) constraints.maxWidth + 2 else constraints.minWidth + 2
                            val h = if (constraints.hasBoundedHeight) constraints.maxHeight + 2 else constraints.minHeight + 2
                            val placeable = measurable.measure(
                                androidx.compose.ui.unit.Constraints.fixed(w.coerceAtLeast(2), h.coerceAtLeast(2))
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(-1, -1)
                            }
                        }
                        .clip(RectangleShape)
                        .then(
                            if (isUsingHaze && useProgressiveEdgeBlur) {
                                // Tintless progressive scroll-edge blur (avoids API 36 Brush-tint bug)
                                // feathered softly at the lower boundary with an offscreen DstIn mask.
                                Modifier
                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.00f to Color.Black,
                                                0.62f to Color.Black,
                                                0.78f to Color.Black.copy(alpha = 0.56f),
                                                0.90f to Color.Black.copy(alpha = 0.18f),
                                                1.00f to Color.Transparent
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                    }
                                    .hazeEffect(state = hazeState!!) {
                                        backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                                        blurRadius = EuthopiarHeaderHazeTokens.BlurRadius
                                        tints = emptyList()
                                        progressive = HazeProgressive.verticalGradient(
                                            easing = EaseInOut,
                                            startIntensity = 1f,
                                            endIntensity = 0f
                                        )
                                        inputScale = HazeInputScale.Fixed(
                                            EuthopiarGlassTokens.effectiveHazeInputScale(glassPerfMode)
                                        )
                                        noiseFactor = 0f
                                        fallbackTint = HazeTint(fallbackColor)
                                    }
                            } else if (isUsingHaze) {
                                Modifier.hazeEffect(state = hazeState!!) {
                                    backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                                    blurRadius = EuthopiarHeaderHazeTokens.BlurRadius
                                    tints = EuthopiarHeaderHazeTokens.tints(isAmoled)
                                    inputScale = HazeInputScale.Fixed(
                                        EuthopiarGlassTokens.effectiveHazeInputScale(glassPerfMode)
                                    )
                                    noiseFactor = EuthopiarHeaderHazeTokens.NoiseFactor
                                    fallbackTint = HazeTint(fallbackColor)
                                }
                            } else {
                                Modifier.background(fallbackColor)
                            }
                        )
                )
            }
            if (!pixelBannerKey.isNullOrBlank()) {
                com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                    bannerKey = pixelBannerKey,
                    topScrimAlpha = 0.56f,
                    bottomScrimAlpha = 0.36f,
                    horizontalLeftScrimAlpha = 0.78f,
                    showBottomAccentHairline = !useProgressiveEdgeBlur,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = if (useProgressiveEdgeBlur) 0.30f else 0.46f }
                )
            }
            if (!canUseHeaderLiquidGpu && !useProgressiveEdgeBlur) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .headerBottomEdgeIllumination(
                            glowColor = EuthopiarHeaderHazeTokens.BottomGlowColor,
                            glowAlpha = EuthopiarHeaderHazeTokens.BottomGlowAlpha,
                            glowHeight = EuthopiarHeaderHazeTokens.BottomGlowHeight,
                            rimBrush = EuthopiarHeaderHazeTokens.bottomRimBrush(isAmoled),
                            rimWidth = EuthopiarHeaderHazeTokens.BottomRimWidth
                        )
                )
            }
        }
    }
}

/**
 * Canonical Sticky Screen Header Container matching Home Header geometry, status bar inset,
 * optional toggle appear/disappear physics (Frosted matte vs Liquid meniscus), and adaptive bottom-edge lighting.
 */
@Composable
fun EuthopiarStickyHeaderBar(
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    glassFraction: () -> Float = { 1f },
    hazeState: HazeState? = null,
    liquidBackdropController: LiquidBackdropController? = null,
    showArtworkScrim: Boolean = false,
    pixelBannerKey: String? = null,
    useProgressiveEdgeBlur: Boolean = com.euthopiar.ui.theme.LocalProgressiveTopBlur.current,
    horizontalBasePadding: Dp? = null,
    includeRailClearance: Boolean = true,
    maxContentWidth: Dp = Dp.Unspecified,
    extraBottomContent: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.(isFloatingOverArtwork: Boolean) -> Unit
) {
    val windowDimensions = rememberWindowDimensions()
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current

    val visibilityProgress = animateHeaderVisibilityProgress(
        visible = visible,
        glassStyle = glassStyle,
        reduceMotion = reduceMotion
    )

    if (!visible && visibilityProgress <= EuthopiarHeaderTokens.GlassActivationThreshold) return

    val resolvedHorizontalMargin = horizontalBasePadding ?: windowDimensions.horizontalMargin
    val isFloatingOverArtwork by remember(glassFraction) {
        derivedStateOf { glassFraction().coerceIn(0f, 1f) < EuthopiarHeaderTokens.FloatingButtonsThreshold }
    }
    val resolvedBarHeight = EuthopiarHeaderTokens.barHeight(windowDimensions.isCompactHeight)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .headerMotionGraphics(
                progress = visibilityProgress,
                isAppearing = visible,
                glassStyle = glassStyle,
                reduceMotion = reduceMotion
            )
    ) {
        EuthopiarHeaderBackdrop(
            glassFraction = glassFraction,
            hazeState = hazeState,
            liquidBackdropController = liquidBackdropController,
            showArtworkScrim = showArtworkScrim,
            pixelBannerKey = pixelBannerKey,
            useProgressiveEdgeBlur = useProgressiveEdgeBlur
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Top)
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(resolvedBarHeight)
                    .adaptiveHorizontalSafePadding(
                        baseStart = resolvedHorizontalMargin,
                        baseEnd = resolvedHorizontalMargin,
                        includeRailClearance = includeRailClearance
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = if (maxContentWidth != Dp.Unspecified) {
                        Modifier
                            .widthIn(max = maxContentWidth)
                            .fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    },
                    contentAlignment = Alignment.Center
                ) {
                    content(isFloatingOverArtwork)
                }
            }

            if (extraBottomContent != null) {
                extraBottomContent()
            }
        }
    }
}

/**
 * Top Header Bar over the Home feed.
 */
@Composable
fun TopHeaderBar(
    registry: PluginRegistry = PluginRegistry.Default,
    modifier: Modifier = Modifier,
    isScrolled: Boolean = false,
    scrollFraction: () -> Float = { if (isScrolled) 1f else 0f },
    hazeState: HazeState? = null,
    hasUpdateAvailable: Boolean = false,
    updateVersionLabel: String? = null,
    onUpdateBadgeClick: (() -> Unit)? = null,
    liquidBackdropController: LiquidBackdropController? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val profileManager = remember { com.euthopiar.data.profile.ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()
    val isIgnitionActive by AppLaunchCoordinator.isIgnitionActive.collectAsState()
    val isHeaderRevealReady by AppLaunchCoordinator.isHeaderRevealReady.collectAsState()

    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val headerRevealTarget = !isIgnitionActive || isHeaderRevealReady || reduceMotion
    val headerRevealAnim = remember { Animatable(if (headerRevealTarget) 1f else 0f) }

    LaunchedEffect(headerRevealTarget, reduceMotion) {
        if (!headerRevealTarget) {
            headerRevealAnim.snapTo(0f)
        } else if (reduceMotion || !isIgnitionActive) {
            headerRevealAnim.snapTo(1f)
        } else {
            headerRevealAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 190, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f))
            )
        }
    }

    EuthopiarStickyHeaderBar(
        modifier = modifier,
        visible = true,
        glassFraction = scrollFraction,
        hazeState = hazeState,
        liquidBackdropController = liquidBackdropController,
        showArtworkScrim = true,
        pixelBannerKey = activeProfile.equippedPixelBannerKey()
    ) { isButtonsFloatingOverArtwork ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "EUTHOPIAR",
                style = AppTypography.titleMedium.copy(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    letterSpacing = 0.2.em
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        AppLaunchCoordinator.reportWordmarkTarget(pos)
                    }
                    .graphicsLayer {
                        val hp = headerRevealAnim.value
                        alpha = hp
                        translationY = if (!reduceMotion && hp < 0.999f) {
                            (1f - hp) * with(density) { -3.dp.toPx() }
                        } else {
                            0f
                        }
                    }
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                modifier = if (isIgnitionActive && !reduceMotion) {
                    Modifier.graphicsLayer {
                        val hp = headerRevealAnim.value
                        alpha = hp
                        translationY = if (hp < 0.999f) {
                            (1f - hp) * with(density) { -3.dp.toPx() }
                        } else {
                            0f
                        }
                    }
                } else {
                    Modifier
                }
            ) {
                if (hasUpdateAvailable && onUpdateBadgeClick != null) {
                    val cleanVer = updateVersionLabel?.removePrefix("v")?.removePrefix("V")?.takeIf { it.isNotBlank() }
                    if (cleanVer != null) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(ShapeFull)
                                .background(
                                    if (isButtonsFloatingOverArtwork) {
                                        Color(0xFF101014).copy(alpha = 0.72f)
                                    } else {
                                        Color.White.copy(alpha = 0.12f)
                                    }
                                )
                                .border(0.75.dp, Color.White.copy(alpha = 0.22f), ShapeFull)
                                .pressable(
                                    scaleDown = 0.94f,
                                    role = Role.Button,
                                    onClickLabel = "Update $cleanVer available",
                                    onClick = onUpdateBadgeClick
                                )
                                .tvFocusable(shape = ShapeFull, focusedScale = 1.04f)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF6EF2B7))
                            )
                            Text(
                                text = cleanVer,
                                style = AppTypography.labelSmall.tabularNumbers().copy(
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                ),
                                maxLines = 1
                            )
                        }
                    } else {
                        HeaderGlassActionButton(
                            onClickLabel = "Update available",
                            onClick = onUpdateBadgeClick,
                            floatingOverArtwork = isButtonsFloatingOverArtwork,
                            hazeState = hazeState,
                            isAmoled = isAmoled,
                            reduceMotion = reduceMotion
                        ) { pressProgress ->
                            Icon(
                                imageVector = LucideIcons.Download,
                                contentDescription = "Update available",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(Dimens.iconS)
                                    .liquidButtonIconMotion(
                                        pressProgress = pressProgress,
                                        nudgeY = 2.dp,
                                        scaleBoost = 0.16f,
                                        reduceMotion = reduceMotion
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 6.dp, end = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF6EF2B7))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Canonical header action button extracted from the Home Header.
 * Renders a 48dp accessible hit target housing an adaptive 40dp glass circle (or custom shape)
 * with crisp hold-only pure-white fill and dark icon contrast inversion.
 */
@Composable
fun HeaderGlassActionButton(
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    floatingOverArtwork: Boolean = false,
    hazeState: HazeState? = null,
    isAmoled: Boolean = LocalAmoledMode.current,
    reduceMotion: Boolean = LocalReduceMotion.current,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    cornerRadius: Dp = EuthopiarHeaderTokens.ActionButtonCornerRadius,
    size: Dp = EuthopiarHeaderTokens.ActionButtonSize,
    innerPadding: Dp = 0.dp,
    scrollDockFraction: Float? = null,
    content: @Composable BoxScope.(Float) -> Unit
) {
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(
        isPressed = pressState.isPressed,
        enabled = enabled
    )
    val clampedDock = scrollDockFraction?.coerceIn(0f, 1f)
    val resolvedElevation = if (clampedDock != null) {
        EuthopiarHeaderTokens.ActionButtonElevationAlpha +
            (0.05f - EuthopiarHeaderTokens.ActionButtonElevationAlpha) * clampedDock
    } else if (floatingOverArtwork) {
        EuthopiarHeaderTokens.ActionButtonElevationAlpha
    } else {
        0.05f
    }
    val resolvedCustomFill = clampedDock?.let { frac ->
        lerp(
            EuthopiarGlassTokens.appleDarkFillColor(EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN, isAmoled),
            EuthopiarGlassTokens.appleDarkFillColor(EuthopiarGlassTokens.AppleHazeMaterial.THIN, isAmoled),
            frac
        )
    }

    val buttonSurface = Modifier
        .glassElevationShadow(
            cornerRadius = cornerRadius,
            elevationAlpha = resolvedElevation
        )
        .adaptiveGlassSurface(
            shape = shape,
            cornerRadius = cornerRadius,
            hazeState = hazeState,
            appleHazeMaterial = if (floatingOverArtwork) {
                EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN
            } else {
                EuthopiarGlassTokens.AppleHazeMaterial.THIN
            },
            pressProgress = pressProgress,
            isAmoled = isAmoled,
            touchPointNormalized = pressState.touchNormalized,
            pressState = pressState,
            customFillColor = resolvedCustomFill
        )

    Box(
        modifier = modifier
            .size(Dimens.minTouchTarget)
            .aspectRatio(1f)
            .adaptiveGlassPressable(
                pressState = pressState,
                enabled = enabled,
                liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                onClickLabel = onClickLabel,
                onClick = onClick
            )
            .tvFocusable(shape = ShapeFull),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .aspectRatio(1f)
                .then(buttonSurface)
                .let { if (innerPadding > 0.dp) it.padding(innerPadding) else it },
            contentAlignment = Alignment.Center,
            content = { content(pressProgress) }
        )
    }
}
