package com.euthopiar.ui.components

import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.GlassSurfaceRole
import com.euthopiar.ui.theme.LiquidDropletPhysics
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.rememberIsHostedInSeparateWindow
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Scope exposed inside [EuthopiarSlideUpSheet] so child buttons/actions can trigger the exact
 * same velocity-safe slide-out animation as scrim taps, drag-to-dismiss, and Back presses.
 *
 * Important: [dismiss] runs only the provided `afterDismiss` lambda — callers that perform a
 * side effect (e.g., selecting a season or navigating) must also invoke `onDismiss()` (or clear
 * the host's visibility state) inside `afterDismiss`, otherwise an invisible full-screen scrim
 * stays mounted and intercepts touches.
 */
class EuthopiarSlideUpSheetScope(
    val dismiss: (afterDismiss: () -> Unit) -> Unit
)

/**
 * Unified Euthopiar slide-up bottom sheet backing Wave 1–4 sheets.
 *
 * Guarantees:
 * - Pure GPU `translationY` motion (zero `saveLayer` alpha/scale during slide on Haze roots).
 * - Draw-phase scrim dimming & `Animatable` drag offset (zero recomposition per drag pixel).
 * - Density-independent `dp.toPx()` thresholds, momentum projection, and hyperbolic rubber-band.
 * - `NestedScrollConnection` `onPreFling` gated strictly on `dragOffsetY > 0f` (never kills upward flings).
 * - Single `navigationBarsPadding()` + outer `imePadding()` + `statusBarsPadding()` safety.
 * - Optional [onDismissAttempt] guard (e.g., unsaved changes confirm in `ProfileStudioSheet`).
 * - Single curved `ShapeSheet` top rim (never doubled on the drag handle).
 */
@Composable
fun EuthopiarSlideUpSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    heightRatio: Float = EuthopiarSlideUpTokens.HeightRatioScrollableList,
    maxWidth: Dp = EuthopiarSlideUpTokens.MaxWidth,
    hazeState: HazeState? = null,
    paneTitleText: String = "Sheet",
    showDragHandle: Boolean = true,
    useSeparateWindow: Boolean = false,
    isOverVideo: Boolean = false,
    onDismissAttempt: (() -> Boolean)? = null,
    content: @Composable ColumnScope.(EuthopiarSlideUpSheetScope) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val inSeparateWindow = useSeparateWindow || rememberIsHostedInSeparateWindow()
    val overlayDepth = if (inSeparateWindow) 0 else LocalOverlayDepth.current
    val effectiveBlur = uiBlurEnabled && !isLowEnd && !isOverVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val sheetProgress = remember { Animatable(0f) } // 0 = hidden, 1 = open
    val dragOffsetPx = remember { Animatable(0f) }  // >0 = pulled down, <0 = upward rubber-band
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val dismissDistancePx = with(density) { EuthopiarSlideUpTokens.DismissDragDistanceDp.toPx() }
    val dismissVelocityPx = with(density) { EuthopiarSlideUpTokens.DismissVelocityDpPerSec.toPx() }
    val maxUpwardPullPx = with(density) { EuthopiarSlideUpTokens.MaxUpwardRubberBandDp.toPx() }

    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnDismissAttempt by rememberUpdatedState(onDismissAttempt)

    val effectiveSlideDistance: () -> Float = {
        sheetHeightPx.takeIf { it > 1f } ?: with(density) { 480.dp.toPx() }
    }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            sheetProgress.snapTo(1f)
        } else {
            sheetProgress.animateTo(
                targetValue = 1f,
                animationSpec = EuthopiarSlideUpTokens.EnterSpring
            )
        }
    }

    val animateBackToOpen: () -> Unit = {
        coroutineScope.launch {
            if (reduceMotion) {
                dragOffsetPx.snapTo(0f)
                sheetProgress.snapTo(1f)
            } else {
                dragOffsetPx.animateTo(0f, EuthopiarSlideUpTokens.SettleSpring)
            }
        }
    }

    val dismissWithVelocity: (Float, () -> Unit) -> Unit = { velocityPxPerSec, after ->
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (reduceMotion) {
                    sheetProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(EuthopiarSlideUpTokens.ReduceMotionFadeExitMs)
                    )
                } else {
                    val slideDist = effectiveSlideDistance()
                    val currentOffset = dragOffsetPx.value.coerceAtLeast(0f)
                    // Fold any active drag offset cleanly into sheetProgress so there is zero jump/double-add.
                    val startProgress = (sheetProgress.value - (currentOffset / slideDist)).coerceIn(0f, 1f)
                    dragOffsetPx.snapTo(0f)
                    sheetProgress.snapTo(startProgress)
                    val normalizedVelocity = (-velocityPxPerSec / slideDist).coerceAtMost(0f)
                    if (velocityPxPerSec > dismissVelocityPx) {
                        sheetProgress.animateTo(
                            targetValue = 0f,
                            initialVelocity = normalizedVelocity,
                            animationSpec = EuthopiarSlideUpTokens.FlickDismissSpring
                        )
                    } else {
                        sheetProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = EuthopiarSlideUpTokens.ExitDurationMs,
                                easing = EuthopiarSlideUpTokens.ExitEasing
                            )
                        )
                    }
                }
                after()
            }
        }
    }

    val requestDismiss: (Float, () -> Unit) -> Unit = { velocity, after ->
        if (!isDismissing) {
            val blocked = currentOnDismissAttempt?.invoke() == true
            if (blocked) {
                animateBackToOpen()
            } else {
                dismissWithVelocity(velocity, after)
            }
        }
    }

    val settleDrag: (Float) -> Unit = { velocityPx ->
        if (!isDismissing) {
            val currentDrag = dragOffsetPx.value
            val slideDist = effectiveSlideDistance()
            val projectedDrag = currentDrag + velocityPx * EuthopiarSlideUpTokens.MomentumProjectionSeconds
            val distanceThreshold = minOf(dismissDistancePx, slideDist * EuthopiarSlideUpTokens.DismissHeightFraction)
            val shouldDismiss = currentDrag > 0f && (
                projectedDrag > distanceThreshold || velocityPx > dismissVelocityPx
            )
            if (shouldDismiss) {
                requestDismiss(velocityPx.coerceAtLeast(0f)) { currentOnDismiss() }
            } else {
                animateBackToOpen()
            }
        }
    }

    val rawDragAccumulator = remember { mutableFloatStateOf(0f) }
    val dragStartOffsetPx = remember { mutableFloatStateOf(0f) }
    val dragStartTimeMs = remember { mutableLongStateOf(0L) }
    val applyDragDelta: (Float) -> Float = { deltaY ->
        if (isDismissing) {
            0f
        } else {
            val prevRaw = rawDragAccumulator.floatValue
            val nextRaw = prevRaw + deltaY
            rawDragAccumulator.floatValue = nextRaw
            val visualOffset = if (nextRaw >= 0f) {
                nextRaw
            } else {
                LiquidDropletPhysics.rubberBand(nextRaw, maxUpwardPullPx)
            }
            coroutineScope.launch {
                // Fold enter progress smoothly if user catches the sheet mid-entry.
                if (sheetProgress.value < 1f && nextRaw > 0f) {
                    sheetProgress.snapTo(1f)
                }
                dragOffsetPx.snapTo(visualOffset)
            }
            deltaY
        }
    }

    val nestedScrollConnection = remember(reduceMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isDismissing) return Offset.Zero
                val currentOffset = dragOffsetPx.value
                if (available.y < 0f && currentOffset > 0f) {
                    val consume = available.y.coerceAtLeast(-currentOffset)
                    val nextRaw = (rawDragAccumulator.floatValue + consume).coerceAtLeast(0f)
                    rawDragAccumulator.floatValue = nextRaw
                    coroutineScope.launch { dragOffsetPx.snapTo(nextRaw) }
                    return Offset(0f, consume)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isDismissing || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) {
                    val nextRaw = rawDragAccumulator.floatValue + available.y
                    rawDragAccumulator.floatValue = nextRaw
                    coroutineScope.launch {
                        if (sheetProgress.value < 1f) sheetProgress.snapTo(1f)
                        dragOffsetPx.snapTo(nextRaw.coerceAtLeast(0f))
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                // STRICT GATE: only intercept fling when sheet is actually pulled down (dragOffsetY > 0f).
                if (isDismissing || (dragOffsetPx.value <= 0f && rawDragAccumulator.floatValue <= 0f)) {
                    return Velocity.Zero
                }
                val velocityY = available.y
                rawDragAccumulator.floatValue = 0f
                settleDrag(velocityY)
                return available
            }
        }
    }

    val handleDragState = rememberDraggableState { delta ->
        applyDragDelta(delta)
    }

    val scrimColorBase = EuthopiarSlideUpTokens.scrimTint(glassStyle)
    val maxScrimAlpha = EuthopiarSlideUpTokens.scrimAlpha(
        glassStyle = glassStyle,
        blurEnabled = effectiveBlur && !isOverVideo,
        overlayDepth = overlayDepth
    )

    val scope = remember(requestDismiss) {
        EuthopiarSlideUpSheetScope(dismiss = { after -> requestDismiss(0f, after) })
    }

    val renderSheet: @Composable () -> Unit = {
        BackHandler(enabled = !isDismissing) {
            requestDismiss(0f) { currentOnDismiss() }
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(120f)
                .imePadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val resolvedMaxHeight = EuthopiarSlideUpTokens.maxHeightFor(
                availableHeight = maxHeight,
                heightRatio = heightRatio
            )
            // Scrim layer: alpha updated strictly in drawBehind (zero recomposition per drag pixel).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val openP = sheetProgress.value.coerceIn(0f, 1f)
                        val slideDist = sheetHeightPx.takeIf { it > 1f } ?: size.height.coerceAtLeast(1f)
                        val dragFrac = (dragOffsetPx.value.coerceAtLeast(0f) / (slideDist * EuthopiarSlideUpTokens.ScrimFadeDistanceFraction))
                            .coerceIn(0f, 1f)
                        val effectiveAlpha = maxScrimAlpha * openP * (1f - dragFrac)
                        if (effectiveAlpha > 0.001f) {
                            drawRect(scrimColorBase.copy(alpha = effectiveAlpha))
                        }
                    }
                    .clickable(
                        enabled = !isDismissing,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { requestDismiss(0f) { currentOnDismiss() } }
                    )
            )

            // Sheet surface: pure translationY on Haze root during slide (never animated alpha/scale saveLayer).
            Column(
                modifier = modifier
                    .statusBarsPadding()
                    .adaptiveHorizontalSafePadding(baseStart = 0.dp, baseEnd = 0.dp, includeRailClearance = false)
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .heightIn(max = resolvedMaxHeight)
                    .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                    .semantics { paneTitle = paneTitleText }
                    .graphicsLayer {
                        val p = sheetProgress.value
                        if (reduceMotion) {
                            translationY = dragOffsetPx.value.coerceAtLeast(0f)
                            alpha = p.coerceIn(0f, 1f)
                        } else {
                            val slideDist = sheetHeightPx.takeIf { it > 1f } ?: 1200f
                            translationY = (1f - p) * slideDist + dragOffsetPx.value
                        }
                    }
                    .euthopiarGlassCard(
                        shape = EuthopiarSlideUpTokens.SheetShape,
                        hazeState = hazeState,
                        isAmoled = isAmoled,
                        surfaceRole = GlassSurfaceRole.MODAL_SHEET,
                        useSpecularBrush = true,
                        isOverVideo = isOverVideo
                    )
                    .nestedScroll(nestedScrollConnection)
                    .clickable(
                        enabled = !isDismissing,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {} // Consume taps inside sheet body
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
            ) {
                if (showDragHandle) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = EuthopiarSlideUpTokens.HandleMinTouchHeight)
                            .draggable(
                                state = handleDragState,
                                orientation = Orientation.Vertical,
                                onDragStarted = {
                                    rawDragAccumulator.floatValue = dragOffsetPx.value
                                    dragStartOffsetPx.floatValue = dragOffsetPx.value
                                    dragStartTimeMs.longValue = SystemClock.elapsedRealtime()
                                },
                                onDragStopped = { velocity ->
                                    val elapsedSec = ((SystemClock.elapsedRealtime() - dragStartTimeMs.longValue) / 1000f)
                                        .coerceAtLeast(0.016f)
                                    val currentRaw = rawDragAccumulator.floatValue
                                    val avgVelocity = (currentRaw - dragStartOffsetPx.floatValue) / elapsedSec
                                    // Only infer flick velocity on very short forward gestures so intentional pauses/reversals never dismiss
                                    val resolvedVelocity = if (
                                        elapsedSec < 0.25f &&
                                        velocity >= 0f &&
                                        kotlin.math.abs(velocity) < 50f &&
                                        currentRaw > 0f &&
                                        avgVelocity > 0f
                                    ) {
                                        avgVelocity
                                    } else {
                                        velocity
                                    }
                                    rawDragAccumulator.floatValue = 0f
                                    settleDrag(resolvedVelocity)
                                }
                            )
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Close sheet"
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = { requestDismiss(0f) { currentOnDismiss() } }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        EuthopiarSheetDragHandle(
                            isLiquidGlass = isLiquidGlass,
                            isAmoled = isAmoled,
                            drawTopRim = false // Single curved top rim drawn once by euthopiarGlassCard(MODAL_SHEET)
                        )
                    }
                }
                content(scope)
            }
        }
    }

    if (useSeparateWindow) {
        Dialog(
            onDismissRequest = { requestDismiss(0f) { currentOnDismiss() } },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            IsolateSeparateWindowOverlayLocals {
                val sheetView = LocalView.current
                // Immediately pass touches through to the underlying screen once dismiss begins
                DisposableEffect(sheetView, isDismissing) {
                    val window = (sheetView.parent as? DialogWindowProvider)?.window
                        ?: generateSequence(sheetView.parent) { it.parent }
                            .filterIsInstance<DialogWindowProvider>()
                            .firstOrNull()?.window
                    if (window != null) {
                        if (isDismissing) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                        }
                    }
                    onDispose {
                        window?.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
                    }
                }
                ApplyWindowBlurEffect(
                    enabled = effectiveBlur && !isOverVideo,
                    blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                    dismissing = isDismissing,
                    adjustResizeOnLegacy = true
                )
                renderSheet()
            }
        }
    } else {
        renderSheet()
    }
}
