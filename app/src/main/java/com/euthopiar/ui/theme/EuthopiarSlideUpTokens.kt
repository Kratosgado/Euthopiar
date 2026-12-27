package com.euthopiar.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.euthopiar.data.preferences.GlassStyle
import dev.chrisbanes.haze.HazeTint

/**
 * Single source of truth for Euthopiar **Slide-Up Bottom Sheets** (Wave 0–4 unified tokens).
 *
 * Linked directly to [EuthopiarLiquidGlassTokens] and [EuthopiarDialogTokens] so centered dialogs
 * and bottom sheets share one luminous glass language while keeping geometry and motion distinct.
 * Non-sheet surfaces (1.9.7 Settings, Navbar, TopHeaderBar, Snackbars) are completely unaffected.
 */
object EuthopiarSlideUpTokens {
    // 1. Geometry (4dp grid, concentric with EuthopiarRadii.sheet = 28.dp)
    val TopCornerRadius: Dp = EuthopiarRadii.sheet          // 28.dp
    val SheetShape: Shape = ShapeSheet                     // topStart = topEnd = 28.dp, bottom = 0.dp
    val MaxWidth: Dp = Dimens.maxSheetWidth                // 560.dp
    val MaxCompactMenuWidth: Dp = 360.dp                   // GlassMenuSheet floating capsule
    val HorizontalPadding: Dp = Dimens.spacing20           // 20.dp content inset
    val BottomContentPadding: Dp = Dimens.spacing24

    // Height caps as fraction of available height (safe from status bar & landscape squeeze)
    const val HeightRatioCompactPicker: Float = 0.56f
    const val HeightRatioScrollableList: Float = 0.78f
    const val HeightRatioRichDetail: Float = 0.88f
    const val HeightRatioCompactViewport: Float = 0.92f
    val MinSheetHeightFloor: Dp = 280.dp

    // Drag Handle (visual 36x4dp pill inside a generous 48dp overlapping grab target)
    val HandleWidth: Dp = Dimens.dragHandleWidth           // 36.dp
    val HandleHeight: Dp = Dimens.dragHandleHeight         // 4.dp
    val HandleTopPadding: Dp = Dimens.spacing12
    val HandleBottomPadding: Dp = Dimens.spacing8
    val HandleMinTouchHeight: Dp = Dimens.minTouchTarget   // 48.dp a11y target
    val HandleColorLiquid: Color = EuthopiarColors.TextWhite72
    val HandleColorFrosted: Color = Color.White.copy(alpha = 0.36f)

    // 2. Scrim-First Glass Surfaces (guarantees >= 4.7:1 body contrast even over pure white posters)
    const val LiquidScrimAlpha: Float = EuthopiarDialogTokens.LiquidScrimCenterAlpha      // 0.44f
    const val FrostedScrimAlpha: Float = EuthopiarDialogTokens.FrostedScrimCenterAlpha    // 0.56f
    const val FallbackScrimAlpha: Float = 0.58f
    const val NestedLiquidScrimAlpha: Float = EuthopiarDialogTokens.NestedLiquidScrimAlpha
    const val NestedFrostedScrimAlpha: Float = EuthopiarDialogTokens.NestedFrostedScrimAlpha
    const val ScrimFadeDistanceFraction: Float = 0.65f

    val FrostedGlazeDark: Color = Color(0xFF161A24).copy(alpha = 0.62f)
    val FrostedGlazeAmoled: Color = Color(0xFF0E1118).copy(alpha = 0.68f)
    val FallbackFillDark: Color = Color(0xFF161A24).copy(alpha = 0.96f)
    val FallbackFillAmoled: Color = Color(0xFF0B0D12).copy(alpha = 0.96f)
    // Calibrated smoked glass for separate OS windows over ExoPlayer video (avoids TextureView blur hitches/DRM blackouts)
    val OverVideoFallbackDark: Color = Color(0xFF13161E).copy(alpha = 0.92f)
    val OverVideoFallbackAmoled: Color = Color(0xFF080A0E).copy(alpha = 0.94f)

    // 3. Motion Physics (pure translationY, zero saveLayer alpha/scale during slide)
    val EnterSpring: SpringSpec<Float> = EuthopiarMotionTokens.SpringSheet
    val SettleSpring: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 420f)
    val FlickDismissSpring: SpringSpec<Float> = spring(dampingRatio = 1.0f, stiffness = 500f)
    const val ExitDurationMs: Int = Motion.DurationSheetExit
    val ExitEasing = Motion.DrawerCurve
    const val ReduceMotionFadeEnterMs: Int = 140
    const val ReduceMotionFadeExitMs: Int = 110

    // Density-independent gesture & rubber-band physics
    val DismissDragDistanceDp: Dp = 104.dp
    const val DismissHeightFraction: Float = 0.28f
    val DismissVelocityDpPerSec: Dp = 620.dp
    val MaxUpwardRubberBandDp: Dp = 32.dp
    const val MomentumProjectionSeconds: Float = 0.15f

    fun scrimTint(glassStyle: GlassStyle): Color =
        if (glassStyle == GlassStyle.LIQUID) EuthopiarLiquidGlassTokens.DialogScrimTint else Color.Black

    fun scrimAlpha(
        glassStyle: GlassStyle,
        blurEnabled: Boolean = true,
        overlayDepth: Int = 0
    ): Float = when {
        overlayDepth > 0 && glassStyle == GlassStyle.LIQUID -> NestedLiquidScrimAlpha
        overlayDepth > 0 -> NestedFrostedScrimAlpha
        !blurEnabled -> FallbackScrimAlpha
        glassStyle == GlassStyle.LIQUID -> LiquidScrimAlpha
        else -> FrostedScrimAlpha
    }

    fun sheetFallbackFill(isAmoled: Boolean): Color =
        if (isAmoled) FallbackFillAmoled else FallbackFillDark

    fun overVideoFallbackFill(isAmoled: Boolean): Color =
        if (isAmoled) OverVideoFallbackAmoled else OverVideoFallbackDark

    fun frostedWindowFill(isAmoled: Boolean): Color =
        if (isAmoled) FrostedGlazeAmoled else FrostedGlazeDark

    fun frostedSheetHazeTints(
        isAmoled: Boolean,
        overlayDepth: Int = 0
    ): List<HazeTint> {
        val scrimAlpha = if (overlayDepth > 0) {
            FrostedScrimAlpha * EuthopiarDialogTokens.NestedScrimMultiplier
        } else {
            FrostedScrimAlpha
        }
        return listOf(
            HazeTint(color = Color.Black.copy(alpha = scrimAlpha)),
            HazeTint(
                color = Color(0xFFC0CADC).copy(alpha = 0.14f),
                blendMode = BlendMode.Overlay
            ),
            HazeTint(color = frostedWindowFill(isAmoled))
        )
    }

    fun maxHeightFor(
        availableHeight: Dp,
        heightRatio: Float,
        isCompactHeight: Boolean = availableHeight < 520.dp
    ): Dp {
        val effectiveRatio = if (isCompactHeight) HeightRatioCompactViewport else heightRatio
        return (availableHeight * effectiveRatio)
            .coerceAtLeast(MinSheetHeightFloor)
            .coerceAtMost((availableHeight - 16.dp).coerceAtLeast(240.dp))
    }
}
