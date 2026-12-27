package com.euthopiar.ui.details

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Frosted Glass Guide Modal displayed when tapping the faded Play button
 * without any streaming provider plugins installed.
 *
 * Designed with the exact same visual luxury, glassmorphism, and Emil Kowalski
 * spring physics as [com.euthopiar.ui.components.UpdateInfoDialog].
 */
@Composable
fun NoStreamingEngineDialog(
    onDismiss: () -> Unit,
    onNavigateToPlugins: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val coroutineScope = rememberCoroutineScope()
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID

    val dialogProgress = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            dialogProgress.snapTo(1f)
        } else {
            dialogProgress.animateTo(
                targetValue = 1f,
                animationSpec = if (isLiquidGlass) {
                    EuthopiarMotionTokens.SpringLiquidDialogEnter
                } else {
                    EuthopiarMotionTokens.SpringDialogScale
                }
            )
        }
    }

    val dismissWithAnim: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (reduceMotion) {
                    onDismiss()
                } else {
                    dialogProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = Motion.DurationExit, easing = EuthopiarDialogTokens.ExitEasing)
                    )
                    onDismiss()
                }
            }
        }
    }

    BackHandler { dismissWithAnim() }

    val glassStyle = LocalGlassStyle.current
    val motionSpec = EuthopiarDialogTokens.motionFor(glassStyle)
    val density = LocalDensity.current
    val overlayDepth = if (hazeState == null) 0 else com.euthopiar.ui.components.LocalOverlayDepth.current
    val initialScale = motionSpec.initialScale
    val liftPx = with(density) { motionSpec.enterLiftDp.toPx() }

    val cardShape = RoundedCornerShape(EuthopiarGlassTokens.RadiusDialog)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(200f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = dismissWithAnim
            ),
        contentAlignment = Alignment.Center
    ) {
        val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
        val spotlightBrush = remember(glassStyle, spotlightRadiusPx, overlayDepth) {
            EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = overlayDepth)
        }
        // Scrim backdrop
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (reduceMotion) 1f else dialogProgress.value.coerceIn(0f, 1f)
                }
                .background(spotlightBrush)
        )

        // Modal Dialog Card
        val windowDims = rememberWindowDimensions()
        Box(
            modifier = Modifier
                .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                .widthIn(max = Dimens.maxDialogWidth)
                .fillMaxWidth()
                .heightIn(max = windowDims.dialogMaxHeight())
                .graphicsLayer {
                    val animValue = dialogProgress.value
                    val cardScale = if (reduceMotion) 1f else initialScale + (1f - initialScale) * animValue
                    scaleX = cardScale
                    scaleY = cardScale
                    translationY = if (reduceMotion) 0f else (1f - animValue) * liftPx
                    alpha = if (reduceMotion) 1f else animValue.coerceIn(0f, 1f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* prevent dismiss on card click */ }
                )
                .glassElevationShadow(
                    cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                    elevationAlpha = if (isLiquidGlass) 0.36f else 0.22f,
                    ambientBlur = 20.dp,
                    ambientDrop = 10.dp
                )
                .euthopiarGlassCard(
                    shape = cardShape,
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                    useSpecularBrush = true,
                    scrimBacked = true
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.spacing24, vertical = Dimens.spacing24),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Outlined.Extension,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite88,
                    modifier = Modifier.size(Dimens.iconXL)
                )

                Spacer(modifier = Modifier.height(Dimens.spacing16))

                // Title
                Text(
                    text = "Streaming provider needed",
                    style = EuthopiarGlassTokens.HeaderTitle,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Dimens.spacing8))

                // Concise body copy
                Text(
                    text = "Install a streaming provider plugin from a repository to play movies and series.",
                    style = EuthopiarGlassTokens.BodyText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(Dimens.spacing24))

                // Pinned Actions
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    // Primary 48dp Solid White Pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                onClickLabel = "Set up plugins",
                                onClick = {
                                    dismissWithAnim()
                                    onNavigateToPlugins()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Set up plugins",
                            style = EuthopiarGlassTokens.PrimaryButtonText
                        )
                    }

                    // Secondary Quiet Text Action (>=48dp touch height)
                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .clip(ShapeS)
                            .pressable(
                                onClickLabel = "Maybe later",
                                onClick = dismissWithAnim
                            )
                            .padding(horizontal = Dimens.spacing16),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Maybe later",
                            style = EuthopiarGlassTokens.SecondaryButtonText
                        )
                    }
                }
            }
        }
    }
}
