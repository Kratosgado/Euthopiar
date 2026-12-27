package com.euthopiar.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalLiquidLightState
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.ShapeSheet
import com.euthopiar.ui.theme.ShapeXS
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.liquidGlassSheetTopRim
import com.euthopiar.ui.theme.rememberIsSheetDismissing
import kotlinx.coroutines.launch

/**
 * Shared drag handle header for modal sheets: renders a luminous specular meniscus lip in
 * Liquid Glass mode (when [drawTopRim] is true) and a calm hairline divider in Frosted Glass mode.
 */
@Composable
fun EuthopiarSheetDragHandle(
    modifier: Modifier = Modifier,
    isLiquidGlass: Boolean = LocalGlassStyle.current == GlassStyle.LIQUID,
    isAmoled: Boolean = LocalAmoledMode.current,
    drawTopRim: Boolean = true
) {
    val lightState = LocalLiquidLightState.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    !drawTopRim -> Modifier
                    isLiquidGlass -> Modifier.liquidGlassSheetTopRim(isAmoled = isAmoled, lightState = lightState, shape = ShapeSheet)
                    else -> Modifier.drawBehind {
                        val strokePx = EuthopiarGlassTokens.HairlineWidth.toPx()
                        drawLine(
                            color = EuthopiarGlassTokens.HairlineBorder,
                            start = Offset(0f, strokePx * 0.5f),
                            end = Offset(size.width, strokePx * 0.5f),
                            strokeWidth = strokePx
                        )
                    }
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .padding(
                    top = EuthopiarSlideUpTokens.HandleTopPadding,
                    bottom = EuthopiarSlideUpTokens.HandleBottomPadding
                )
                .width(EuthopiarSlideUpTokens.HandleWidth)
                .height(EuthopiarSlideUpTokens.HandleHeight)
                .clip(ShapeXS)
                .background(
                    if (isLiquidGlass) EuthopiarSlideUpTokens.HandleColorLiquid
                    else EuthopiarSlideUpTokens.HandleColorFrosted
                )
        )
    }
}

/**
 * Standard Modal Bottom Sheet wrapping Material3 ModalBottomSheet with unified EuthopiarSlideUpTokens,
 * animated Back dismissal, 28dp top corners, and API 29-safe window blur/adjustResize.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    isOverVideo: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val glassStyle = LocalGlassStyle.current
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val effectiveBlur = uiBlurEnabled && !isLowEnd && !isOverVideo
    val containerColor = EuthopiarGlassTokens.resolveSheetContainerColor(
        isLiquidGlass = isLiquidGlass,
        isAmoled = isAmoled,
        blurEnabled = effectiveBlur,
        isOverVideo = isOverVideo
    )
    val scrimColor = EuthopiarSlideUpTokens.scrimTint(glassStyle)
        .copy(alpha = EuthopiarSlideUpTokens.scrimAlpha(glassStyle, blurEnabled = effectiveBlur && !isOverVideo))

    BackHandler {
        coroutineScope.launch {
            runCatching { sheetState.hide() }
            onDismissRequest()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = Dimens.maxSheetWidth,
        shape = ShapeSheet,
        containerColor = containerColor,
        tonalElevation = 0.dp,
        scrimColor = scrimColor,
        dragHandle = {
            EuthopiarSheetDragHandle(
                isLiquidGlass = isLiquidGlass,
                isAmoled = isAmoled,
                drawTopRim = true
            )
        },
        content = {
            IsolateSeparateWindowOverlayLocals {
                val isDismissingSheet = rememberIsSheetDismissing(sheetState)
                ApplyWindowBlurEffect(
                    enabled = effectiveBlur,
                    dismissing = isDismissingSheet,
                    adjustResizeOnLegacy = true
                )
                content()
            }
        }
    )
}
