package com.euthopiar.ui.components

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.destructiveDialogPill
import com.euthopiar.ui.theme.dialogContentMorph
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.HudExitEasing
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalLiquidLightState
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.liquidGlassButtonEdgeOverlay
import com.euthopiar.ui.theme.liquidGlassPressable
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch

/**
 * Universal Frosted-Glass Alert & Confirmation Dialog for Euthopiar.
 *
 * Strictly adheres to the UpdateInfoDialog gold-standard formula:
 * - Scrim: Full-screen black at 65% opacity.
 * - Card: Max width 380dp, 16dp horizontal margin, 28dp corner radius.
 * - Surface: Dark frosted obsidian glass (blur 24dp Haze, 0.5dp hairline border @ 16% white).
 * - Inner padding: 24dp all around.
 * - Icon tile (optional): 44x44dp rounded square, 13dp radius, glass fill (white 7%) with 0.5dp hairline (white 16%).
 * - Headline: 20sp Bold, 96% white, line height 24sp.
 * - Body: 13.5sp Normal, 72% white, line height 19sp.
 * - Item row (optional): Bounded between two 0.5dp hairlines (white 10%) with 12dp vertical padding.
 * - Buttons: 48dp height pills (CircleShape), 12dp gap.
 *   - Cancel on the LEFT: Solid white pill (safe default, initial D-pad focus) when `isDestructive = true`,
 *     or frosted glass secondary pill when `isDestructive = false`.
 *   - Confirm on the RIGHT: Solid white primary pill when `isDestructive = false`,
 *     or muted destructive glass pill when `isDestructive = true`.
 *   - Single-button info mode: Full-width solid white pill when dismissText is null or blank.
 */
@Composable
fun EuthopiarGlassDialog(
    title: String,
    message: String = "",
    confirmText: String = "Confirm",
    dismissText: String? = "Cancel",
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    itemPreview: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    useInWindowHost: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit = {},
    onDismissRequest: () -> Unit = onDismiss,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val cancelFocusRequester = remember { FocusRequester() }
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val motionSpec = EuthopiarDialogTokens.motionFor(glassStyle)
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val density = LocalDensity.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }

    val dialogProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            dialogProgress.snapTo(1f)
        } else {
            dialogProgress.animateTo(
                targetValue = 1f,
                animationSpec = motionSpec.enterSpring
            )
        }
        try {
            cancelFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val dismissWithAnim: (() -> Unit) -> Unit = { action ->
        if (!isDismissing) {
            isDismissing = true
            if (reduceMotion) {
                action()
            } else {
                coroutineScope.launch {
                    dialogProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = motionSpec.exitDurationMs, easing = EuthopiarDialogTokens.ExitEasing)
                    )
                    action()
                }
            }
        }
    }

    val enterLiftPx = with(density) { motionSpec.enterLiftDp.toPx() }
    val initialScale = motionSpec.initialScale

    val renderModalBody: @Composable (HazeState?) -> Unit = { activeHazeState ->
        val cardShape = EuthopiarDialogTokens.ShapeModal
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismissWithAnim(onDismissRequest) }
                ),
            contentAlignment = Alignment.Center
        ) {
            val overlayDepth = if (activeHazeState == null) 0 else LocalOverlayDepth.current
            val blurActive = EuthopiarDialogTokens.isWindowBlurActive(uiBlurEnabled, isLowEnd)
            val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
            val spotlightBrush = remember(glassStyle, spotlightRadiusPx, overlayDepth, blurActive) {
                EuthopiarDialogTokens.spotlightScrimBrush(
                    glassStyle = glassStyle,
                    radiusPx = spotlightRadiusPx,
                    overlayDepth = overlayDepth,
                    blurActive = activeHazeState != null || blurActive
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (reduceMotion) 1f else dialogProgress.value.coerceIn(0f, 1f)
                    }
                    .background(spotlightBrush)
            )
            val imeVisible = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density) > 0
            val resolvedMaxHeight = EuthopiarDialogTokens.maxDialogHeight(
                availableHeight = maxHeight,
                isCuratedHero = false,
                imeVisible = imeVisible
            )
            Box(
                modifier = modifier
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing16, baseEnd = Dimens.spacing16, includeRailClearance = false)
                    .widthIn(max = Dimens.maxDialogWidth)
                    .fillMaxWidth()
                    .heightIn(max = resolvedMaxHeight)
                    .graphicsLayer {
                        val animValue = dialogProgress.value.coerceIn(0f, 1.05f)
                        val scale = if (reduceMotion) 1f else initialScale + (1f - initialScale) * animValue
                        scaleX = scale
                        scaleY = scale
                        translationY = if (reduceMotion) 0f else (1f - animValue).coerceIn(0f, 1f) * enterLiftPx
                        alpha = if (reduceMotion) 1f else animValue.coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Intercept clicks inside card
                    )
                    .glassElevationShadow(
                        cornerRadius = EuthopiarDialogTokens.RadiusModal,
                        elevationAlpha = if (isLiquidGlass) 0.36f else 0.24f,
                        ambientBlur = 20.dp,
                        ambientDrop = 10.dp
                    )
                    .euthopiarGlassCard(
                        shape = cardShape,
                        hazeState = activeHazeState ?: hazeState,
                        isAmoled = isAmoled,
                        blurRadius = EuthopiarGlassTokens.AppleFrostBlurRadius,
                        useSpecularBrush = true,
                        scrimBacked = true
                    )
                    .dialogContentMorph(reduceMotion = reduceMotion)
                    .padding(Dimens.spacing24)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Optional Icon Tile: 44x44dp, ShapeM, 20dp icon
                    if (icon != null) {
                        val iconBorderModifier = if (isLiquidGlass) {
                            Modifier
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(
                                    0.75.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.28f),
                                            Color.White.copy(alpha = 0.08f)
                                        )
                                    ),
                                    ShapeM
                                )
                        } else {
                            Modifier
                                .background(EuthopiarColors.SurfaceSubtle)
                                .border(
                                    Dimens.HairlineWidth,
                                    EuthopiarColors.HairlineBorder,
                                    ShapeM
                                )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ShapeM)
                                .then(iconBorderModifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite96,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                        }
                        Spacer(modifier = Modifier.height(Dimens.spacing16))
                    }

                    Text(
                        text = title,
                        style = AppGlassTypography.sheetTitle,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (message.isNotBlank()) {
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = message,
                            style = AppGlassTypography.body
                        )
                    }

                    if (itemPreview != null) {
                        Spacer(modifier = Modifier.height(Dimens.spacing16))
                        itemPreview()
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                    } else {
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                    }

                    // Action Buttons: 48dp height pills, 12dp gap
                    val hasDismiss = !dismissText.isNullOrBlank()
                    val lightState = LocalLiquidLightState.current
                    if (hasDismiss) {
                        val cancelPressState = rememberLiquidPressState()
                        val confirmPressState = rememberLiquidPressState()
                        val confirmPressProgress = animateLiquidPressProgress(
                            confirmPressState.isPressed,
                            enabled = isLiquidGlass
                        )
                        val cancelPressProgress = animateLiquidPressProgress(
                            cancelPressState.isPressed,
                            enabled = isLiquidGlass && !isDestructive
                        )
                        val cancelBtn: @Composable (Modifier) -> Unit = { btnMod ->
                            val cancelPressModifier = if (isLiquidGlass) {
                                Modifier.liquidGlassPressable(
                                    pressState = cancelPressState,
                                    swellScale = motionSpec.modalButtonSwellScale,
                                    onClickLabel = dismissText,
                                    onClick = { dismissWithAnim(onDismiss) }
                                )
                            } else {
                                Modifier.pressable(
                                    scaleDown = 0.98f,
                                    onClickLabel = dismissText,
                                    onClick = {
                                        try {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } catch (_: Exception) {}
                                        dismissWithAnim(onDismiss)
                                    }
                                )
                            }
                            val cancelSurface = if (isDestructive) {
                                Modifier
                                    .background(EuthopiarDialogTokens.primaryButtonBg(glassStyle))
                                    .then(
                                        if (isLiquidGlass) {
                                            Modifier.border(
                                                0.5.dp,
                                                Brush.verticalGradient(
                                                    listOf(Color.White, Color.White.copy(alpha = 0.72f))
                                                ),
                                                ShapeFull
                                            )
                                        } else Modifier
                                    )
                            } else {
                                if (isLiquidGlass) {
                                    Modifier
                                        .background(EuthopiarDialogTokens.secondaryButtonBg(glassStyle))
                                        .liquidGlassButtonEdgeOverlay(
                                            shape = ShapeFull,
                                            isAmoled = isAmoled,
                                            pressProgress = cancelPressProgress,
                                            touchNormalized = cancelPressState.touchNormalized,
                                            lightState = lightState
                                        )
                                } else {
                                    Modifier
                                        .background(EuthopiarDialogTokens.secondaryButtonBg(glassStyle))
                                        .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeFull)
                                }
                            }
                            Box(
                                modifier = btnMod
                                    .height(EuthopiarDialogTokens.ButtonHeight)
                                    .focusRequester(cancelFocusRequester)
                                    .clip(ShapeFull)
                                    .then(cancelSurface)
                                    .then(cancelPressModifier)
                                    .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dismissText!!,
                                    style = if (isDestructive) AppGlassTypography.primaryButton else AppGlassTypography.secondaryButton,
                                    color = if (isDestructive) EuthopiarDialogTokens.PrimaryButtonFg else EuthopiarDialogTokens.SecondaryButtonFg,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val confirmBtn: @Composable (Modifier) -> Unit = { btnMod ->
                            val confirmPressModifier = if (isLiquidGlass) {
                                Modifier.liquidGlassPressable(
                                    pressState = confirmPressState,
                                    swellScale = motionSpec.modalButtonSwellScale,
                                    onClickLabel = confirmText,
                                    onClick = { dismissWithAnim(onConfirm) }
                                )
                            } else {
                                Modifier.pressable(
                                    scaleDown = 0.98f,
                                    onClickLabel = confirmText,
                                    onClick = {
                                        try {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } catch (_: Exception) {}
                                        dismissWithAnim(onConfirm)
                                    }
                                )
                            }
                            val confirmSurfaceModifier = if (isDestructive) {
                                Modifier.destructiveDialogPill(ShapeFull)
                            } else {
                                Modifier
                                    .background(EuthopiarDialogTokens.primaryButtonBg(glassStyle))
                                    .then(
                                        if (isLiquidGlass) {
                                            Modifier.border(
                                                0.5.dp,
                                                Brush.verticalGradient(
                                                    listOf(Color.White, Color.White.copy(alpha = 0.72f))
                                                ),
                                                ShapeFull
                                            )
                                        } else Modifier
                                    )
                            }
                            Box(
                                modifier = btnMod
                                    .height(EuthopiarDialogTokens.ButtonHeight)
                                    .clip(ShapeFull)
                                    .then(confirmSurfaceModifier)
                                    .then(confirmPressModifier)
                                    .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = confirmText,
                                    style = if (isDestructive) AppGlassTypography.secondaryButton else AppGlassTypography.primaryButton,
                                    color = if (isDestructive) EuthopiarDialogTokens.DestructiveTextColor else EuthopiarDialogTokens.PrimaryButtonFg,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Auto-stack full-width when translated/large-font labels won't fit comfortably side-by-side.
                        SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
                            val gapPx = EuthopiarDialogTokens.ButtonGap.roundToPx()
                            val stackGapPx = EuthopiarDialogTokens.StackedButtonGap.roundToPx()
                            val maxW = constraints.maxWidth
                            val halfW = ((maxW - gapPx) / 2).coerceAtLeast(0)
                            val padPx = Dimens.spacing12.roundToPx() * 2

                            val cancelProbe = subcompose("cancelProbe") {
                                Text(dismissText!!, style = if (isDestructive) AppGlassTypography.primaryButton else AppGlassTypography.secondaryButton, maxLines = 1, softWrap = false)
                            }.first().measure(Constraints())
                            val confirmProbe = subcompose("confirmProbe") {
                                Text(confirmText, style = if (isDestructive) AppGlassTypography.secondaryButton else AppGlassTypography.primaryButton, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }.first().measure(Constraints())

                            val shouldStack = maxOf(cancelProbe.width, confirmProbe.width) + padPx > halfW
                            if (!shouldStack) {
                                val rowConstraints = Constraints.fixedWidth(halfW)
                                val cancelPlace = subcompose("cancelRow") { cancelBtn(Modifier) }.first().measure(rowConstraints)
                                val confirmPlace = subcompose("confirmRow") { confirmBtn(Modifier) }.first().measure(rowConstraints)
                                val h = maxOf(cancelPlace.height, confirmPlace.height)
                                layout(maxW, h) {
                                    cancelPlace.placeRelative(0, 0)
                                    confirmPlace.placeRelative(halfW + gapPx, 0)
                                }
                            } else {
                                val fullConstraints = Constraints.fixedWidth(maxW)
                                val topPlace = subcompose("topBtn") {
                                    if (isDestructive) cancelBtn(Modifier.fillMaxWidth()) else confirmBtn(Modifier.fillMaxWidth())
                                }.first().measure(fullConstraints)
                                val botPlace = subcompose("botBtn") {
                                    if (isDestructive) confirmBtn(Modifier.fillMaxWidth()) else cancelBtn(Modifier.fillMaxWidth())
                                }.first().measure(fullConstraints)
                                val h = topPlace.height + stackGapPx + botPlace.height
                                layout(maxW, h) {
                                    topPlace.placeRelative(0, 0)
                                    botPlace.placeRelative(0, topPlace.height + stackGapPx)
                                }
                            }
                        }
                    } else {
                        // Single-button information-only mode: full-width solid white pill
                        val singlePressState = rememberLiquidPressState()
                        val singlePressModifier = if (isLiquidGlass) {
                            Modifier.liquidGlassPressable(
                                pressState = singlePressState,
                                swellScale = 1.03f,
                                onClickLabel = confirmText,
                                onClick = { dismissWithAnim(onConfirm) }
                            )
                        } else {
                            Modifier.pressable(
                                scaleDown = 0.98f,
                                onClickLabel = confirmText,
                                onClick = {
                                    try {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } catch (_: Exception) {}
                                    dismissWithAnim(onConfirm)
                                }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .focusRequester(cancelFocusRequester)
                                .clip(ShapeFull)
                                .background(if (isLiquidGlass) Color.White.copy(alpha = 0.95f) else Color.White)
                                .then(
                                    if (isLiquidGlass) {
                                        Modifier.border(
                                            0.5.dp,
                                            Brush.verticalGradient(
                                                listOf(Color.White, Color.White.copy(alpha = 0.72f))
                                            ),
                                            ShapeFull
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .then(singlePressModifier)
                                .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = confirmText,
                                style = AppGlassTypography.primaryButton,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    val overlayHost = if (useInWindowHost) rememberWindowSafeGlassOverlayHost() else null
    val overlayKey = remember { Any() }

    if (overlayHost != null) {
        BackHandler { dismissWithAnim(onDismissRequest) }
        RegisterInWindowGlassOverlay(
            host = overlayHost,
            key = overlayKey,
            visible = true
        ) { hostHaze ->
            renderModalBody(hostHaze)
        }
    } else {
        Dialog(
            onDismissRequest = { dismissWithAnim(onDismissRequest) },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            IsolateSeparateWindowOverlayLocals {
                ApplyWindowBlurEffect(
                    enabled = uiBlurEnabled && !isLowEnd,
                    blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                    dismissing = isDismissing
                )
                renderModalBody(null)
            }
        }
    }
}

/**
 * Single canonical backdrop scrim for all standalone Euthopiar dialogs (strictly neutral AMOLED/Obsidian
 * radial spotlight, automatically lifting alpha when OS window blur is unavailable or disabled).
 */
@Composable
fun EuthopiarDialogSpotlightScrim(
    alpha: Float = 1f,
    overlayDepth: Int = 0,
    blurActiveOverride: Boolean? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val glassStyle = LocalGlassStyle.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val blurActive = blurActiveOverride ?: EuthopiarDialogTokens.isWindowBlurActive(uiBlurEnabled, isLowEnd)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
        val spotlightBrush = remember(glassStyle, spotlightRadiusPx, overlayDepth, blurActive) {
            EuthopiarDialogTokens.spotlightScrimBrush(
                glassStyle = glassStyle,
                radiusPx = spotlightRadiusPx,
                overlayDepth = overlayDepth,
                blurActive = blurActive,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
                .background(spotlightBrush)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick,
                        )
                    } else {
                        Modifier
                    }
                )
        )
    }
}

/**
 * Item row bounded by two 0.5dp hairlines (white 10%) with 12dp vertical padding.
 * Displays a single poster preview (36x52dp, 8dp radius), title, and metadata.
 */
@Composable
fun EuthopiarDialogSingleItemRow(
    title: String,
    metadata: String? = null,
    posterUrl: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!posterUrl.isNullOrBlank()) {
                AppAsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 36.dp, height = 52.dp)
                        .clip(ShapeS)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 52.dp)
                        .clip(ShapeS)
                        .background(EuthopiarColors.SurfaceSubtle)
                        .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LucideIcons.Film,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite54,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                }
            }

            Spacer(modifier = Modifier.width(Dimens.spacing12))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = AppTypography.labelLarge,
                    color = EuthopiarColors.TextWhite96,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!metadata.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Dimens.spacing2))
                    Text(
                        text = metadata,
                        style = AppGlassTypography.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
    }
}

/**
 * Item row bounded by two 0.5dp hairlines (white 10%) with 12dp vertical padding.
 * Displays up to 3 overlapping posters (28x40dp, 8dp radius) and a summary label.
 */
@Composable
fun EuthopiarDialogMultiItemRow(
    posterUrls: List<String>,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val displayPosters = posterUrls.take(3)
            val stackWidth = if (displayPosters.isNotEmpty()) {
                (28 + (displayPosters.size - 1) * 16).dp
            } else {
                28.dp
            }
            Box(
                modifier = Modifier.size(width = stackWidth, height = 40.dp)
            ) {
                displayPosters.forEachIndexed { index, url ->
                    Box(
                        modifier = Modifier
                            .padding(start = (index * 16).dp)
                            .size(width = 28.dp, height = 40.dp)
                            .clip(ShapeS)
                            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS)
                    ) {
                        AppAsyncImage(
                            model = url,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(Dimens.spacing12))

            Text(
                text = label,
                style = AppTypography.labelLarge,
                color = EuthopiarColors.TextWhite96,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
    }
}
