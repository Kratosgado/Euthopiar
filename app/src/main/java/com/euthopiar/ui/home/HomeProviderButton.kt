package com.euthopiar.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.euthopiar.R
import com.euthopiar.core.model.StreamingProvider
import com.euthopiar.ui.components.AnchoredInWindowGlassPopup
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarRadii
import com.euthopiar.ui.theme.GlassSurfaceRole
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.SurfaceHigh
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable

/**
 * Clean single-logo streaming provider selector anchored in the top-right corner of Home.
 *
 * - Shows ONLY the active selected provider logo (defaults to `All` frosted 2x2 grid icon).
 * - Zero text titles anywhere (keeps full TalkBack accessibility via `contentDescription`).
 * - Smooth GPU-only scale & horizontal shift into `TopHeaderBar` on scroll (zero recomposition
 *   per scroll pixel, full 48dp hit target never clipped).
 * - Tap opens a clean frosted logo-only picker grid (`3` or `4` columns with zero M3 background bleed).
 */
@Composable
fun HomeProviderButton(
    providers: List<StreamingProvider>,
    selectedProvider: StreamingProvider,
    isLoading: Boolean,
    scrollFraction: () -> Float,
    dockedEndShift: Dp = 0.dp,
    onSelectProvider: (StreamingProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    if (providers.size <= 1) return

    val reduceMotion = LocalReduceMotion.current
    var menuExpanded by remember { mutableStateOf(false) }
    var triggerBounds by remember { mutableStateOf<Rect?>(null) }

    val isFiltered = selectedProvider != StreamingProvider.ALL

    val buttonShape = RoundedCornerShape(12.dp)
    val rimBrush = remember(isFiltered) {
        Brush.verticalGradient(
            colors = if (isFiltered) {
                listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.18f))
            } else {
                listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.12f))
            }
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.padding(end = dockedEndShift)
    ) {
        // One-tap icon-only clear button (visible only when filtered to a specific provider)
        AnimatedVisibility(
            visible = isFiltered,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                fadeIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint)) +
                    scaleIn(initialScale = 0.88f, animationSpec = EuthopiarMotionTokens.SpringMicro)
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                fadeOut(tween(Motion.DurationSnap, easing = Motion.EaseOutQuint)) +
                    scaleOut(targetScale = 0.88f, animationSpec = tween(Motion.DurationSnap))
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .sizeIn(minWidth = 40.dp, minHeight = 40.dp)
                    .tvFocusable(shape = CircleShape)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.home_provider_clear),
                        onClick = { onSelectProvider(StreamingProvider.ALL) }
                    )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer {
                            val t = scrollFraction().coerceIn(0f, 1f)
                            val s = 1f - 0.08f * t
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(Color(0xC8141720))
                        .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.home_provider_clear),
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // Single selected provider button (48dp a11y target wrapping crisp 36dp squircle)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .tvFocusable(shape = buttonShape)
                .semantics(mergeDescendants = true) {
                    contentDescription = selectedProvider.displayName
                }
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.DropdownList,
                    onClickLabel = selectedProvider.displayName,
                    onClick = { menuExpanded = true }
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .onGloballyPositioned { coords -> triggerBounds = coords.boundsInRoot() }
                    .graphicsLayer {
                        val t = scrollFraction().coerceIn(0f, 1f)
                        val s = 1.0f - 0.12f * t
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        scaleX = s
                        scaleY = s
                        shadowElevation = 10f - 6f * t
                    }
                    .clip(buttonShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xE01C202B), Color(0xE0101219))
                        )
                    )
                    .border(
                        width = if (isFiltered) 1.25.dp else 1.dp,
                        brush = rimBrush,
                        shape = buttonShape
                    )
            ) {
                AnimatedContent(
                    targetState = selectedProvider,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint)) +
                                scaleIn(initialScale = 0.88f, animationSpec = EuthopiarMotionTokens.SpringMicro))
                                .togetherWith(
                                    fadeOut(tween(Motion.DurationSnap, easing = Motion.EaseOutQuint)) +
                                        scaleOut(targetScale = 0.88f, animationSpec = tween(Motion.DurationSnap))
                                )
                        }
                    },
                    label = "homeSelectedProviderLogo"
                ) { provider ->
                    val logoRes = streamingProviderLogoRes(provider)
                    if (logoRes != null) {
                        Image(
                            painter = painterResource(id = logoRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.94f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.48f))
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            color = Color.White,
                            strokeWidth = 1.8.dp
                        )
                    }
                }
            }

            ProviderLogoGridDropdown(
                expanded = menuExpanded,
                triggerBoundsInRoot = triggerBounds,
                providers = providers,
                selectedProvider = selectedProvider,
                onDismiss = { menuExpanded = false },
                onPick = { picked ->
                    menuExpanded = false
                    onSelectProvider(picked)
                }
            )
        }
    }
}

/**
 * Clean frosted/liquid glass logo-only picker box anchored in-window via [AnchoredInWindowGlassPopup]
 * so it samples the live Home backdrop blur with zero stock M3 DropdownMenu bleed or text labels.
 * Uses 3 columns for <= 9 items and 4 columns for 10+ to avoid lonely orphan slots.
 */
@Composable
internal fun ProviderLogoGridDropdown(
    expanded: Boolean,
    triggerBoundsInRoot: Rect?,
    providers: List<StreamingProvider>,
    selectedProvider: StreamingProvider,
    onDismiss: () -> Unit,
    onPick: (StreamingProvider) -> Unit
) {
    val density = LocalDensity.current
    val gapPx = with(density) { 8.dp.roundToPx() }
    val menuShape = RoundedCornerShape(EuthopiarRadii.l)
    val columns = if (providers.size >= 10) 4 else 3
    val rows = remember(providers, columns) { providers.chunked(columns) }

    AnchoredInWindowGlassPopup(
        overlayKey = "home_provider_logo_picker",
        visible = expanded,
        triggerBoundsInRoot = triggerBoundsInRoot,
        alignment = Alignment.TopEnd,
        gapPx = gapPx,
        onDismissRequest = onDismiss
    ) { hostHaze ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .glassElevationShadow(cornerRadius = EuthopiarRadii.l, elevationAlpha = 0.28f)
                .euthopiarGlassCard(
                    shape = menuShape,
                    cornerRadius = EuthopiarRadii.l,
                    hazeState = hostHaze,
                    useSpecularBrush = true,
                    surfaceRole = GlassSurfaceRole.MODAL_DIALOG,
                    scrimBacked = false
                )
                .padding(12.dp)
        ) {
            rows.forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowItems.forEach { option ->
                        val isCurrent = option == selectedProvider
                        val logoRes = streamingProviderLogoRes(option)
                        val shape = RoundedCornerShape(13.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(50.dp)
                                .tvFocusable(shape = shape)
                                .semantics {
                                    selected = isCurrent
                                    contentDescription = option.displayName
                                }
                                .clip(shape)
                                .background(if (logoRes == null) SurfaceHigh else Color(0xFF0E1016))
                                .border(
                                    width = if (isCurrent) 1.75.dp else 1.dp,
                                    color = if (isCurrent) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f),
                                    shape = shape
                                )
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = "Filter by ${option.displayName}",
                                    onClick = { onPick(option) }
                                )
                        ) {
                            if (logoRes != null) {
                                Image(
                                    painter = painterResource(id = logoRes),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            if (isCurrent) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0B0B0F))
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF0B0B0F),
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.width(50.dp))
                    }
                }
            }
        }
    }
}
