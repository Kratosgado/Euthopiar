package com.euthopiar.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.GlassDefaults
import com.euthopiar.ui.theme.LiquidGlassVariant
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.SurfaceMid
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalLiquidLightState
import com.euthopiar.ui.theme.liquidGlassButtonEdgeOverlay
import com.euthopiar.ui.theme.appleFrostedEdgeIllumination
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.rememberLiquidPressState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Secondary Action Button (e.g. "Details", "Add to Watchlist", "Download").
 * Calm SurfaceMid background with hairline outline and 48dp height, or frosted glass when hazeState is provided.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    iconSize: Dp = Dimens.iconM,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    hazeState: HazeState? = null,
) {
    val context = LocalContext.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val glassPerfMode = com.euthopiar.ui.theme.LocalGlassPerformanceMode.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(
        isPressed = pressState.isPressed,
        enabled = enabled && isLiquidGlass
    )
    val lightState = LocalLiquidLightState.current
    val canBlur = hazeState != null && uiBlurEnabled && !isLowEnd && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val backgroundModifier = if (hazeState != null) {
        (if (canBlur) {
            Modifier.hazeEffect(state = hazeState) {
                backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                blurRadius = if (isLiquidGlass) {
                    EuthopiarLiquidGlassTokens.CrystalBlurRadius
                } else {
                    EuthopiarGlassTokens.AppleFrostBlurRadius
                }
                tints = if (isLiquidGlass) {
                    EuthopiarLiquidGlassTokens.crystalHazeTints(
                        isAmoled = isAmoled,
                        variant = LiquidGlassVariant.DARK_CRYSTAL,
                        pressProgress = pressProgress
                    )
                } else {
                    GlassDefaults.appleChromeTints(
                        material = EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                        isAmoled = isAmoled
                    )
                }
                fallbackTint = HazeTint(EuthopiarGlassTokens.fallbackFill(isAmoled))
                inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(
                    EuthopiarGlassTokens.effectiveHazeInputScale(glassPerfMode)
                )
                noiseFactor = if (isLiquidGlass) 0f else EuthopiarGlassTokens.AppleFrostNoiseFactor
            }
        } else {
            Modifier.background(EuthopiarGlassTokens.fallbackFill(isAmoled), ShapeFull)
        })
            .then(
                if (isLiquidGlass) {
                    Modifier.liquidGlassButtonEdgeOverlay(
                        shape = ShapeFull,
                        isAmoled = isAmoled,
                        pressProgress = pressProgress,
                        touchNormalized = pressState.touchNormalized,
                        lightState = lightState
                    )
                } else {
                    Modifier.appleFrostedEdgeIllumination(
                        shape = ShapeFull,
                        isAmoled = isAmoled,
                        borderWidth = 0.85.dp,
                        showBodySheen = canBlur,
                        showInnerTopGlow = canBlur
                    )
                }
            )
    } else if (isLiquidGlass) {
        Modifier
            .background(SurfaceMid)
            .liquidGlassButtonEdgeOverlay(
                shape = ShapeFull,
                isAmoled = isAmoled,
                pressProgress = pressProgress,
                touchNormalized = pressState.touchNormalized,
                lightState = lightState
            )
    } else {
        Modifier
            .background(SurfaceMid)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeFull)
    }

    Row(
        modifier = modifier
            .height(Dimens.buttonHeight)
            .defaultMinSize(minWidth = 80.dp)
            .adaptiveGlassPressable(
                pressState = pressState,
                enabled = enabled,
                liquidSwellScale = 1.04f,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                onClickLabel = text,
                onClick = onClick
            )
            .clip(ShapeFull)
            .then(backgroundModifier)
            .tvFocusable(shape = ShapeFull)
            .padding(horizontal = Dimens.spacing16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null, // decorative - button label provided by Text
                tint = TextPrimary,
                modifier = Modifier
                    .padding(end = Dimens.spacing8)
                    .size(iconSize)
            )
        }
        Text(
            text = text,
            style = AppTypography.labelLarge.copy(fontSize = fontSize),
            fontWeight = fontWeight,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
