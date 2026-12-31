package com.euthopiar.ui.theme

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.euthopiar.data.preferences.GlassStyle

enum class DialogSizeClass(val maxWidth: Dp) {
    /** Progress, install status, ultra-brief alerts. */
    COMPACT(360.dp),
    /** Default Confirm, Destructive, Alert, PIN, <= 6-row Pickers. */
    STANDARD(Dimens.maxDialogWidth),
    /** Forms, OAuth, Ticket threads, Feedback Composer. */
    WIDE(460.dp),
    /** UpdateInfoDialog / landscape split PIN on wide viewports. */
    WIDE_EXPANDED(520.dp)
}

@Immutable
data class DialogMotionSpec(
    val enterSpring: SpringSpec<Float>,
    val exitDurationMs: Int,
    val initialScale: Float,
    val enterLiftDp: Dp,
    val modalButtonSwellScale: Float
)

/**
 * Single source of truth for Euthopiar **Centered Dialogs** (Optical Liquid Glass v2).
 *
 * Slide-up bottom sheets (DownloadSourcesSheet, SeasonSheet, CastPickerSheet, etc.)
 * and anchored popups are intentionally SEPARATE systems and do not use these tokens.
 *
 * Performance laws:
 * - Zero per-frame full-screen RenderEffect blurs on the Activity root.
 * - Enter/exit transforms run inside GPU-only `graphicsLayer` lambdas.
 * - Spotlight scrim gradients are cached via `remember` rather than allocated per frame.
 * - Content expand/shrink morphs clip inside rounded corners with one settling spring.
 */
object EuthopiarDialogTokens {
    // Geometry & Touch Floor (4dp grid)
    val RadiusModal: Dp = EuthopiarRadii.dialog
    val RadiusIconTile: Dp = EuthopiarRadii.m
    val RadiusInput: Dp = EuthopiarRadii.m
    val RadiusThumb: Dp = EuthopiarRadii.s
    val ShapeModal: Shape = ShapeDialog
    val ShapePill: Shape = ShapeFull
    val ShapeIconTile: Shape = ShapeM

    val OuterMarginCompact: Dp = Dimens.screenHorizontalMarginPhone
    val OuterMarginWide: Dp = Dimens.spacing20
    val PaddingStandard: Dp = Dimens.spacing24
    val IconTileSize: Dp = 44.dp
    val MinTouchTarget: Dp = Dimens.minTouchTarget
    val ButtonHeight: Dp = Dimens.buttonHeight
    val ButtonGap: Dp = Dimens.spacing12
    val StackedButtonGap: Dp = Dimens.spacing8

    // OS Window Blur
    const val DefaultWindowBlurPx: Int = 76

    // Optical Radial Spotlight Scrim (strictly neutral AMOLED/Obsidian theme; balanced for blur ON vs OFF)
    const val LiquidScrimEdgeAlpha: Float = 0.28f
    const val LiquidScrimCenterAlpha: Float = 0.48f
    const val FrostedScrimEdgeAlpha: Float = 0.38f
    const val FrostedScrimCenterAlpha: Float = 0.54f
    const val FallbackScrimEdgeAlpha: Float = 0.54f
    const val FallbackScrimCenterAlpha: Float = 0.72f
    const val NestedLiquidScrimAlpha: Float = 0.20f
    const val NestedFrostedScrimAlpha: Float = 0.24f
    const val NestedScrimMultiplier: Float = 0.45f
    val NestedOverlayMaxBlurRadius: Dp = 12.dp
    const val BackgroundRecedeScale: Float = 0.968f

    // Dedicated modal-only Frosted Quartz tokens (leaves shared AppleHazeMaterial.REGULAR & 0.022f noise untouched!)
    const val DialogFrostNoiseFactor: Float = 0.014f
    val DialogFallbackDark: Color = Color(0xFF161A24).copy(alpha = 0.94f)
    val DialogFallbackAmoled: Color = Color(0xFF0B0D12).copy(alpha = 0.94f)
    val FrostedDialogGlazeDark: Color = Color(0xFF161A24).copy(alpha = 0.52f)
    val FrostedDialogGlazeAmoled: Color = Color(0xFF0E1118).copy(alpha = 0.58f)

    // Smoked substrate beneath Error@16% so #FF6B6B keeps >= 5.8:1 over bright translucent glass
    val DestructiveSubstrateColor: Color = Color(0xFF0E1016).copy(alpha = 0.72f)
    val DestructiveFillColor: Color = Color(0xFFFF453A).copy(alpha = 0.16f)
    val DestructiveBorderColor: Color = Color(0xFFFF453A).copy(alpha = 0.40f)
    val DestructiveTextColor: Color = EuthopiarColors.DestructiveText

    val DecorativeGlyphColor: Color get() = EuthopiarColors.TextWhite42
    val CaptionColor: Color get() = EuthopiarColors.TextWhite54
    val BodyColor: Color get() = EuthopiarColors.TextWhite72
    val TitleColor: Color get() = EuthopiarColors.TextWhite96
    val PrimaryButtonFg: Color get() = EuthopiarColors.TextDark
    val SecondaryButtonFg: Color get() = EuthopiarColors.TextWhite96

    // Unified Modal Motion Physics
    val ExitEasing get() = HudExitEasing
    val ContentMorphSpring: SpringSpec<IntSize> = spring(
        dampingRatio = 0.84f,
        stiffness = 420f
    )
    const val ModalButtonSwellScale: Float = 1.03f
    val ErrorShakeAmplitudeDp: Dp = 10.dp

    val FrostedMotion = DialogMotionSpec(
        enterSpring = EuthopiarMotionTokens.SpringDialogScale,
        exitDurationMs = Motion.DurationExit,
        initialScale = EuthopiarMotionTokens.DialogInitialScale,
        enterLiftDp = Dimens.spacing8,
        modalButtonSwellScale = ModalButtonSwellScale
    )

    val LiquidMotion = DialogMotionSpec(
        enterSpring = EuthopiarMotionTokens.SpringLiquidDialogEnter,
        exitDurationMs = Motion.DurationExit,
        initialScale = EuthopiarMotionTokens.LiquidDialogInitialScale,
        enterLiftDp = 14.dp,
        modalButtonSwellScale = ModalButtonSwellScale
    )

    fun motionFor(glassStyle: GlassStyle): DialogMotionSpec =
        if (glassStyle == GlassStyle.LIQUID) LiquidMotion else FrostedMotion

    fun scrimTint(@Suppress("UNUSED_PARAMETER") glassStyle: GlassStyle): Color = Color.Black

    fun scrimCenterAlpha(
        glassStyle: GlassStyle,
        overlayDepth: Int = 0,
        blurActive: Boolean = true
    ): Float = when {
        overlayDepth > 0 && glassStyle == GlassStyle.LIQUID -> NestedLiquidScrimAlpha
        overlayDepth > 0 -> NestedFrostedScrimAlpha
        !blurActive -> FallbackScrimCenterAlpha
        glassStyle == GlassStyle.LIQUID -> LiquidScrimCenterAlpha
        else -> FrostedScrimCenterAlpha
    }

    fun scrimEdgeAlpha(
        glassStyle: GlassStyle,
        overlayDepth: Int = 0,
        blurActive: Boolean = true
    ): Float = when {
        overlayDepth > 0 && glassStyle == GlassStyle.LIQUID -> NestedLiquidScrimAlpha
        overlayDepth > 0 -> NestedFrostedScrimAlpha
        !blurActive -> FallbackScrimEdgeAlpha
        glassStyle == GlassStyle.LIQUID -> LiquidScrimEdgeAlpha
        else -> FrostedScrimEdgeAlpha
    }

    fun dialogFallbackFill(isAmoled: Boolean): Color =
        if (isAmoled) DialogFallbackAmoled else DialogFallbackDark

    /**
     * Scrim-first Frosted Glass dialog Haze stack (`scrim -> Overlay lift -> quartz glaze`) so
     * dialogs stay airy without affecting non-dialog `AppleHazeMaterial.REGULAR` surfaces.
     */
    fun frostedDialogHazeTints(
        isAmoled: Boolean,
        overlayDepth: Int = 0
    ): List<dev.chrisbanes.haze.HazeTint> {
        val scrimAlpha = if (overlayDepth > 0) FrostedScrimCenterAlpha * NestedScrimMultiplier else FrostedScrimCenterAlpha
        return listOf(
            dev.chrisbanes.haze.HazeTint(color = Color.Black.copy(alpha = scrimAlpha)),
            dev.chrisbanes.haze.HazeTint(
                color = Color(0xFFC0CADC).copy(alpha = 0.16f),
                blendMode = androidx.compose.ui.graphics.BlendMode.Overlay
            ),
            dev.chrisbanes.haze.HazeTint(
                color = if (isAmoled) FrostedDialogGlazeAmoled else FrostedDialogGlazeDark
            )
        )
    }

    fun spotlightScrimBrush(
        glassStyle: GlassStyle,
        radiusPx: Float,
        overlayDepth: Int = 0,
        blurActive: Boolean = true
    ): Brush {
        val tint = scrimTint(glassStyle)
        if (overlayDepth > 0) {
            val flatAlpha = if (glassStyle == GlassStyle.LIQUID) NestedLiquidScrimAlpha else NestedFrostedScrimAlpha
            return Brush.radialGradient(
                colors = listOf(tint.copy(alpha = flatAlpha), tint.copy(alpha = flatAlpha)),
                radius = radiusPx.coerceAtLeast(1f)
            )
        }
        val center = scrimCenterAlpha(glassStyle, overlayDepth = 0, blurActive = blurActive)
        val edge = scrimEdgeAlpha(glassStyle, overlayDepth = 0, blurActive = blurActive)
        return Brush.radialGradient(
            colors = listOf(tint.copy(alpha = center), tint.copy(alpha = edge)),
            radius = radiusPx.coerceAtLeast(1f)
        )
    }

    /** True when OS-level Android 12+ dialog window blur can actually render on this device. */
    fun isWindowBlurActive(uiBlurEnabled: Boolean, isLowEnd: Boolean): Boolean =
        uiBlurEnabled && !isLowEnd && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    /** Exact pinned dock tint matching Liquid vs Frosted acrylic (replaces alpha cleanly). */
    fun footerDockTint(glassStyle: GlassStyle, isAmoled: Boolean): Color =
        if (glassStyle == GlassStyle.LIQUID) Color.Black.copy(alpha = 0.24f)
        else EuthopiarGlassTokens.cardFill(isAmoled).copy(alpha = 0.36f)

    fun primaryButtonBg(glassStyle: GlassStyle): Color =
        if (glassStyle == GlassStyle.LIQUID) Color.White.copy(alpha = 0.96f) else Color.White

    fun secondaryButtonBg(glassStyle: GlassStyle): Color =
        if (glassStyle == GlassStyle.LIQUID) Color.White.copy(alpha = 0.11f) else EuthopiarColors.SurfaceSubtle

    /**
     * Strict vertical max-height budget so header + close button + primary footer stay reachable
     * across regular phones, compact 360x740 devices, landscape, and open IME keyboards.
     */
    fun maxDialogHeight(
        availableHeight: Dp,
        isCuratedHero: Boolean = false,
        imeVisible: Boolean = false
    ): Dp {
        if (imeVisible) return (availableHeight - 24.dp).coerceAtLeast(240.dp)
        val cap = if (isCuratedHero) 620.dp else 560.dp
        val ratio = if (isCuratedHero) 0.84f else 0.78f
        return minOf(cap, availableHeight * ratio).coerceAtLeast(260.dp)
    }

    /** Shared validation / wrong-PIN shake curve honoring LocalReduceMotion. */
    fun errorShakeSpec(amplitudePx: Float, reduceMotion: Boolean): AnimationSpec<Float> =
        if (reduceMotion) snap() else keyframes {
            durationMillis = 240
            0f at 0
            -amplitudePx at 40
            amplitudePx at 80
            (-amplitudePx * 0.7f) at 120
            (amplitudePx * 0.5f) at 160
            (-amplitudePx * 0.25f) at 200
            0f at 240
        }
}

/**
 * Applies smooth expand/shrink height morphing inside rounded dialog corners when motion is enabled.
 */
fun Modifier.dialogContentMorph(reduceMotion: Boolean): Modifier =
    if (reduceMotion) this else this.animateContentSize(animationSpec = EuthopiarDialogTokens.ContentMorphSpring)

/**
 * Calm smoked-substrate destructive pill surface (#0E1016 @ 0.72f under Error @ 0.16f + Error @ 0.40f border).
 * Keeps #FF6B6B text razor-sharp (>= 5.8:1) even when white cards bleed behind translucent Liquid Glass.
 */
fun Modifier.destructiveDialogPill(shape: Shape = ShapeFull): Modifier = composed {
    this
        .background(EuthopiarDialogTokens.DestructiveSubstrateColor, shape)
        .background(EuthopiarDialogTokens.DestructiveFillColor, shape)
        .border(0.6.dp, EuthopiarDialogTokens.DestructiveBorderColor, shape)
}
