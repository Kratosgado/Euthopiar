package com.euthopiar.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.euthopiar.ui.theme.LocalLiquidBackdropController
import com.euthopiar.ui.theme.rememberIsHostedInSeparateWindow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt

/**
 * In-window overlay registry that allows glass dialogs and popovers to render directly inside the
 * Activity window over a shared [HazeState], avoiding Android OS cross-window Dialog blur gaps.
 */
@Stable
class GlassOverlayHostState {
    internal val entries = mutableStateMapOf<Any, @Composable (HazeState?) -> Unit>()
    internal val entryOrder = mutableStateListOf<Any>()
    internal var activeSeparateWindowCount by mutableIntStateOf(0)

    val hasEntries: Boolean
        get() = entryOrder.isNotEmpty()

    val hasActiveSeparateWindow: Boolean
        get() = activeSeparateWindowCount > 0
}

val LocalGlassOverlayHost = staticCompositionLocalOf<GlassOverlayHostState?> { null }
val LocalActiveHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalHazeMaxSourceZIndex = staticCompositionLocalOf<Float?> { null }

/**
 * Returns the Activity-window [GlassOverlayHostState] when safe to render in-window, or `null`
 * if the caller is inside a separate OS window or a separate OS modal window is currently open above
 * the Activity (preventing dialogs from opening behind that window).
 */
@Composable
fun rememberWindowSafeGlassOverlayHost(): GlassOverlayHostState? {
    val overlayHost = LocalGlassOverlayHost.current ?: return null
    val inSeparateWindow = rememberIsHostedInSeparateWindow()
    return if (inSeparateWindow || overlayHost.hasActiveSeparateWindow) null else overlayHost
}

/**
 * Registers the current separate OS window ([Dialog] or [ModalBottomSheet]) so sibling
 * [EuthopiarGlassDialog] calls promote to their own OS window above it.
 */
@Composable
fun RegisterSeparateOverlayWindow() {
    val overlayHost = LocalGlassOverlayHost.current
    DisposableEffect(overlayHost) {
        if (overlayHost != null) {
            overlayHost.activeSeparateWindowCount++
        }
        onDispose {
            if (overlayHost != null) {
                overlayHost.activeSeparateWindowCount =
                    (overlayHost.activeSeparateWindowCount - 1).coerceAtLeast(0)
            }
        }
    }
}

/**
 * Registers the current separate OS window and clears Activity-window Haze/overlay locals inside
 * [content].
 */
@Composable
fun IsolateSeparateWindowOverlayLocals(content: @Composable () -> Unit) {
    RegisterSeparateOverlayWindow()
    CompositionLocalProvider(
        LocalGlassOverlayHost provides null,
        LocalActiveHazeState provides null,
        LocalHazeMaxSourceZIndex provides null,
        LocalLiquidBackdropController provides null,
        content = content
    )
}

/**
 * Registers an active in-window overlay composable under [key] while [visible] is true.
 * Removes it cleanly when dismissed or disposed.
 */
@Composable
fun RegisterInWindowGlassOverlay(
    host: GlassOverlayHostState,
    key: Any,
    visible: Boolean,
    content: @Composable (HazeState?) -> Unit
) {
    if (visible) {
        SideEffect {
            if (!host.entryOrder.contains(key)) {
                host.entryOrder.add(key)
            }
            host.entries[key] = content
        }
    }
    DisposableEffect(host, key, visible) {
        if (visible) {
            if (!host.entryOrder.contains(key)) {
                host.entryOrder.add(key)
            }
            host.entries[key] = content
        } else {
            host.entryOrder.remove(key)
            host.entries.remove(key)
        }
        onDispose {
            host.entryOrder.remove(key)
            host.entries.remove(key)
        }
    }
}

/**
 * Attaches [hazeState] as an ordered Haze source at [zIndex] when both [hazeState] is non-null
 * and [active] is true, allowing higher overlays and snackbars to blur this layer.
 */
internal fun Modifier.registerAsOverlayHazeSource(
    hazeState: HazeState?,
    zIndex: Float,
    active: Boolean = true
): Modifier {
    return if (active && hazeState != null) {
        this.hazeSource(state = hazeState, zIndex = zIndex)
    } else {
        this
    }
}

/**
 * Renders registered in-window glass overlays in stacked order above the main screen hierarchy.
 */
@Composable
fun GlassOverlayHostLayer(
    hostState: GlassOverlayHostState,
    hazeState: HazeState?,
    modifier: Modifier = Modifier
) {
    if (hostState.entryOrder.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        hostState.entryOrder.toList().forEachIndexed { idx, key ->
            val renderer = hostState.entries[key]
            if (renderer != null) {
                val layerZIndex = 10f + (idx * 10f)
                androidx.compose.runtime.key(key) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .registerAsOverlayHazeSource(hazeState = hazeState, zIndex = layerZIndex)
                    ) {
                        CompositionLocalProvider(
                            LocalActiveHazeState provides hazeState,
                            LocalHazeMaxSourceZIndex provides layerZIndex
                        ) {
                            renderer(hazeState)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders an anchored glass dropdown/menu inside [GlassOverlayHostLayer] in the same Activity window
 * so Frosted Haze and Liquid Glass sample the real live [HazeState], falling back cleanly to a
 * standard [Popup] when no [LocalGlassOverlayHost] is present.
 */
@Composable
fun AnchoredInWindowGlassPopup(
    overlayKey: Any,
    visible: Boolean,
    triggerBoundsInRoot: Rect?,
    alignment: Alignment = Alignment.TopStart,
    verticalOffsetPx: Int = 0,
    onDismissRequest: () -> Unit,
    popupContent: @Composable (inWindowHazeState: HazeState?) -> Unit
) {
    val overlayHost = rememberWindowSafeGlassOverlayHost()
    if (overlayHost != null && triggerBoundsInRoot != null) {
        RegisterInWindowGlassOverlay(
            host = overlayHost,
            key = overlayKey,
            visible = visible
        ) { hostHaze ->
            BackHandler(enabled = visible) { onDismissRequest() }
            val density = LocalDensity.current
            val edgeMarginPx = with(density) { 12.dp.roundToPx() }
            var menuSize by remember { mutableStateOf(IntSize.Zero) }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest
                    )
            ) {
                val maxW = constraints.maxWidth
                val maxH = constraints.maxHeight
                val rawX = when (alignment) {
                    Alignment.TopEnd, Alignment.BottomEnd, Alignment.CenterEnd ->
                        triggerBoundsInRoot.right - menuSize.width
                    Alignment.TopCenter, Alignment.BottomCenter, Alignment.Center ->
                        ((triggerBoundsInRoot.left + triggerBoundsInRoot.right) * 0.5f) - (menuSize.width * 0.5f)
                    else -> triggerBoundsInRoot.left
                }
                val rawY = triggerBoundsInRoot.top + verticalOffsetPx
                val maxX = (maxW - menuSize.width - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val maxY = (maxH - menuSize.height - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                val clampedX = rawX.roundToInt().coerceIn(edgeMarginPx, maxX)
                val clampedY = rawY.roundToInt().coerceIn(edgeMarginPx, maxY)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(clampedX, clampedY) }
                        .onSizeChanged { menuSize = it }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { /* consume taps inside menu */ }
                        )
                ) {
                    popupContent(hostHaze)
                }
            }
        }
    } else if (visible) {
        Popup(
            alignment = alignment,
            offset = IntOffset(0, verticalOffsetPx),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true)
        ) {
            IsolateSeparateWindowOverlayLocals {
                popupContent(null)
            }
        }
    }
}
