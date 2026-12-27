package com.euthopiar.ui.longpress

import android.graphics.BlurMaskFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.model.MediaType
import com.euthopiar.ui.components.AppAsyncImage
import com.euthopiar.ui.components.rememberPosterTint
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.library.sanitizeTitle
import com.euthopiar.ui.theme.Accent
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LiquidDropletPhysics
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalWindowDimensions
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Style A: Floating Cinema Poster with Optical Glass Context Menu (Apple iOS 26 style)
 *
 * - Floating 2:3 poster flies out smoothly from the pressed card bounds with poster-tinted ambient aura,
 *   optical top specular lip, integrated lower title/metadata scrim, and thin resume progress indicator.
 * - Calibrated Liquid / Frosted glass context capsule unfolds downward from the poster (`TransformOrigin(0.5, 0)`)
 *   with grouped destructive separation, subtle tactile press physics, and velocity-aware drag-to-dismiss.
 */
@Composable
fun GlassMenuSheet(
    item: SheetItem,
    actions: SheetActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalLongPressHazeState.current
) {
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val openAnim = remember { Animatable(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var rawDragAccumulator by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    val posterTint = rememberPosterTint(
        itemId = item.id,
        imageUrl = item.posterUrl ?: item.backdropUrl,
        fallbackColor = Color.White
    )

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val windowDimensions = LocalWindowDimensions.current
    val screenHeight = configuration.screenHeightDp.dp

    val dismissDistancePx = with(density) { EuthopiarSlideUpTokens.DismissDragDistanceDp.toPx() }
    val dismissVelocityPx = with(density) { EuthopiarSlideUpTokens.DismissVelocityDpPerSec.toPx() }
    val maxUpwardPullPx = with(density) { EuthopiarSlideUpTokens.MaxUpwardRubberBandDp.toPx() }
    val dismissSlideDistancePx = with(density) { 420.dp.toPx() }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            openAnim.snapTo(1f)
        } else {
            openAnim.animateTo(
                targetValue = 1f,
                animationSpec = EuthopiarMotionTokens.SpringLiquidDialogEnter
            )
        }
    }

    val dismissWithAnim: (Float) -> Unit = { velocityPxPerSec ->
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!reduceMotion) {
                    val activeDrag = dragOffsetY.coerceAtLeast(0f)
                    val startProgress = (openAnim.value - (activeDrag / dismissSlideDistancePx)).coerceIn(0f, 1f)
                    dragOffsetY = 0f
                    openAnim.snapTo(startProgress)
                    val normalizedVelocity = (-velocityPxPerSec / dismissSlideDistancePx).coerceAtMost(0f)
                    if (velocityPxPerSec > dismissVelocityPx) {
                        openAnim.animateTo(
                            targetValue = 0f,
                            initialVelocity = normalizedVelocity,
                            animationSpec = EuthopiarSlideUpTokens.FlickDismissSpring
                        )
                    } else {
                        openAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = Motion.DurationExit, easing = Motion.DrawerCurve)
                        )
                    }
                }
                onDismiss()
            }
        }
    }

    BackHandler(enabled = !isDismissing) { dismissWithAnim(0f) }

    val stackedRows = if (actions.onAddToPlaylist != null) 3 else 2
    val menuHeight = (64 + stackedRows * 48 + 4).dp
    val menuBottomMargin = 18.dp
    val gapBetweenPosterAndMenu = if (windowDimensions.isCompactHeight) 12.dp else 18.dp
    val minTopStatusMargin = if (windowDimensions.isCompactHeight) 16.dp else 36.dp

    val availablePosterHeight = screenHeight - minTopStatusMargin - gapBetweenPosterAndMenu - menuHeight - menuBottomMargin
    val minPosterHeight = if (windowDimensions.isCompactHeight) 104.dp else 156.dp
    val posterHeight = availablePosterHeight.coerceIn(minPosterHeight, 252.dp)
    val posterWidth = posterHeight * (2f / 3f)

    var isInWatchlist by remember(item.id, item.inWatchlist) { mutableStateOf(item.inWatchlist) }

    val animProgress = openAnim.value
    val menuShape = RoundedCornerShape(22.dp)
    val posterShape = ShapeL

    Box(
        modifier = modifier
            .fillMaxSize()
            .draggable(
                state = rememberDraggableState { delta ->
                    if (isDismissing) return@rememberDraggableState
                    rawDragAccumulator += delta
                    dragOffsetY = if (rawDragAccumulator >= 0f) {
                        rawDragAccumulator
                    } else {
                        LiquidDropletPhysics.rubberBand(rawDragAccumulator, maxUpwardPullPx)
                    }
                },
                orientation = Orientation.Vertical,
                onDragStarted = {
                    if (!isDismissing) {
                        rawDragAccumulator = dragOffsetY
                    }
                },
                onDragStopped = { velocity ->
                    if (isDismissing) return@draggable
                    val currentDrag = dragOffsetY
                    rawDragAccumulator = 0f
                    val projected = currentDrag + velocity * EuthopiarSlideUpTokens.MomentumProjectionSeconds
                    val shouldDismiss = currentDrag > 0f && (
                        projected > dismissDistancePx || velocity > dismissVelocityPx
                    )
                    if (shouldDismiss) {
                        dismissWithAnim(velocity.coerceAtLeast(0f))
                    } else {
                        coroutineScope.launch {
                            Animatable(currentDrag).animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                initialVelocity = velocity * 0.25f
                            ) {
                                dragOffsetY = value
                            }
                        }
                    }
                }
            )
    ) {
        SharedScrim(
            onDismiss = { dismissWithAnim(0f) },
            scrimAlpha = 0.74f,
            progress = animProgress,
            hazeState = hazeState
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .adaptiveHorizontalSafePadding(includeRailClearance = false)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = screenHeight < 420.dp)
                .navigationBarsPadding()
                .padding(start = Dimens.spacing20, end = Dimens.spacing20, bottom = menuBottomMargin)
                .graphicsLayer {
                    translationY = dragOffsetY
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- A. Floating Cinema Poster Card with Poster-Tinted Halo & Integrated Metadata Scrim ---
            val cardBounds = item.cardBounds
            var posterCenterInRoot by remember { mutableStateOf<Offset?>(null) }
            val posterScale = if (reduceMotion) {
                1f
            } else if (cardBounds != null) {
                val initialScale = (cardBounds.width / with(density) { posterWidth.toPx() }).coerceIn(0.45f, 1.15f)
                initialScale + (1f - initialScale) * animProgress
            } else {
                0.88f + 0.12f * animProgress
            }

            val cleanTitle = remember(item.title) { sanitizeTitle(item.title) }
            val metaLine = remember(item.year, item.type, item.rating) {
                buildList {
                    if (item.year != null && item.year > 0) add(item.year.toString())
                    add(if (item.type == MediaType.TV_SERIES) "Series" else "Movie")
                    val cleanRating = item.rating?.trim()?.takeIf { it.isNotBlank() && it != "0.0" && it != "0" }
                    if (cleanRating != null) add("★ $cleanRating")
                }.joinToString(" · ")
            }

            Box(
                modifier = Modifier
                    .size(width = posterWidth, height = posterHeight)
                    .onGloballyPositioned { coords ->
                        if (posterCenterInRoot == null) {
                            posterCenterInRoot = coords.boundsInRoot().center
                        }
                    }
                    .graphicsLayer {
                        clip = false
                        if (!reduceMotion && cardBounds != null && posterCenterInRoot != null) {
                            translationX = (cardBounds.center.x - posterCenterInRoot!!.x) * (1f - animProgress)
                            translationY = (cardBounds.center.y - posterCenterInRoot!!.y) * (1f - animProgress)
                        }
                        scaleX = posterScale
                        scaleY = posterScale
                        alpha = animProgress.coerceIn(0f, 1f)
                    }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val cornerPx = 16.dp.toPx()
                        val haloBlurPx = 22.dp.toPx().coerceAtLeast(1f)
                        val shadowBlurPx = 14.dp.toPx().coerceAtLeast(1f)
                        val haloPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            maskFilter = BlurMaskFilter(haloBlurPx, BlurMaskFilter.Blur.NORMAL)
                        }
                        val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            maskFilter = BlurMaskFilter(shadowBlurPx, BlurMaskFilter.Blur.NORMAL)
                            color = Color.Black.copy(alpha = 0.52f).toArgb()
                        }
                        val dropPx = 8.dp.toPx()
                        onDrawWithContent {
                            haloPaint.color = posterTint.copy(alpha = 0.24f * animProgress.coerceIn(0f, 1f)).toArgb()
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                native.drawRoundRect(-4f, 4f, w + 4f, h + 10f, cornerPx, cornerPx, haloPaint)
                                native.drawRoundRect(2f, dropPx, w - 2f, h + dropPx, cornerPx, cornerPx, shadowPaint)
                            }
                            drawContent()
                        }
                    }
                    .clip(posterShape)
                    .background(LongPressPlaceholder)
                    .drawWithCache {
                        val outline = posterShape.createOutline(size, layoutDirection, this)
                        val path = Path().apply { addOutline(outline) }
                        val strokePx = 0.9.dp.toPx()
                        val rimBrush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.34f),
                            0.35f to Color.White.copy(alpha = 0.08f),
                            1.0f to Color.White.copy(alpha = 0.14f)
                        )
                        onDrawWithContent {
                            drawContent()
                            clipPath(path) {
                                drawPath(
                                    path = path,
                                    brush = rimBrush,
                                    style = Stroke(width = strokePx * 2f)
                                )
                            }
                        }
                    }
            ) {
                AppAsyncImage(
                    model = item.posterUrl ?: item.backdropUrl,
                    contentDescription = cleanTitle,
                    contentScale = ContentScale.Crop,
                    titleForFallback = cleanTitle,
                    modifier = Modifier.fillMaxSize()
                )

                // Soft cinematic bottom scrim carrying title, tabular meta, and resume bar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.42f to Color.Black.copy(alpha = 0.62f),
                                1.0f to Color.Black.copy(alpha = 0.92f)
                            )
                        )
                        .padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = if (item.progressPercent > 0) 10.dp else 11.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = cleanTitle,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                lineHeight = 16.sp,
                                color = Color.White
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (metaLine.isNotBlank()) {
                            Text(
                                text = metaLine,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 11.sp,
                                    color = EuthopiarColors.TextWhite72
                                ).tabularNumbers(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (item.progressPercent > 0) {
                    val frac = (item.progressPercent / 100f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(3.dp)
                                .background(Color.White)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(gapBetweenPosterAndMenu))

            // --- B. Optical Glass Context Menu Capsule (scales cleanly from poster anchor) ---
            val menuScale = if (reduceMotion) 1f else 0.92f + 0.08f * animProgress
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        clip = false
                        // Keep default Auto compositing here so glassElevationShadow is never clipped during spring scale
                        scaleX = menuScale
                        scaleY = menuScale
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        translationY = if (reduceMotion) 0f else (1f - animProgress) * 18f
                        alpha = animProgress.coerceIn(0f, 1f)
                    }
                    .glassElevationShadow(cornerRadius = 22.dp, elevationAlpha = 0.30f)
                    .longPressOpticalGlassSurface(
                        shape = menuShape,
                        hazeState = hazeState,
                        isAmoled = isAmoled,
                        isBottomSheet = false
                    )
            ) {
                val isResume = item.progressPercent > 0
                val playLabel = if (isResume) "Resume" else "Play"
                val resumeTag = when {
                    !isResume -> null
                    item.runtimeMinutes != null && item.runtimeMinutes > 0 -> "${item.runtimeMinutes}m left"
                    else -> "${item.progressPercent}%"
                }

                // Compact 3-tile quick-action strip (Play/Resume · Watchlist · Share)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassMenuQuickTile(
                        label = playLabel,
                        subLabel = resumeTag,
                        icon = LucideIcons.Play,
                        isEmphasized = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } catch (_: Throwable) {}
                            dismissWithAnim(0f)
                            if (isResume) actions.onResume() else actions.onPlay()
                        }
                    )
                    Box(
                        modifier = Modifier
                            .width(EuthopiarGlassTokens.HairlineWidth)
                            .height(34.dp)
                            .background(EuthopiarGlassTokens.HairlineDivider)
                    )
                    GlassMenuQuickTile(
                        label = if (isInWatchlist) "Saved" else "Save",
                        icon = null,
                        customIcon = {
                            WatchlistIcon(
                                inWatchlist = isInWatchlist,
                                tint = if (isInWatchlist) GoldAccent else LongPressPrimaryText.copy(alpha = 0.90f),
                                modifier = Modifier.size(19.dp)
                            )
                        },
                        tint = if (isInWatchlist) Color.White else LongPressPrimaryText,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } catch (_: Throwable) {}
                            isInWatchlist = !isInWatchlist
                            actions.onToggleWatchlist()
                        }
                    )
                    Box(
                        modifier = Modifier
                            .width(EuthopiarGlassTokens.HairlineWidth)
                            .height(34.dp)
                            .background(EuthopiarGlassTokens.HairlineDivider)
                    )
                    GlassMenuQuickTile(
                        label = "Share",
                        icon = Icons.Outlined.Share,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            dismissWithAnim(0f)
                            actions.onShare()
                        }
                    )
                }

                HorizontalDivider(color = EuthopiarGlassTokens.HairlineDivider, thickness = EuthopiarGlassTokens.HairlineWidth)

                if (actions.onAddToPlaylist != null) {
                    GlassMenuRow(
                        label = "Add to playlist",
                        icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            dismissWithAnim(0f)
                            actions.onAddToPlaylist.invoke()
                        }
                    )
                    HorizontalDivider(color = EuthopiarGlassTokens.HairlineDivider, thickness = EuthopiarGlassTokens.HairlineWidth)
                }

                GlassMenuRow(
                    label = "View details",
                    icon = Icons.Outlined.Info,
                    onClick = {
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                        dismissWithAnim(0f)
                        actions.onOpenDetails()
                    }
                )

                HorizontalDivider(color = EuthopiarGlassTokens.HairlineDivider, thickness = EuthopiarGlassTokens.HairlineWidth)

                GlassMenuRow(
                    label = "Not interested",
                    icon = Icons.Outlined.Block,
                    tint = LongPressDestructive,
                    onClick = {
                        try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Throwable) {}
                        dismissWithAnim(0f)
                        actions.onNotInterested()
                    }
                )
            }
        }
    }
}

@Composable
private fun GlassMenuQuickTile(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    customIcon: (@Composable () -> Unit)? = null,
    tint: Color = LongPressPrimaryText,
    isEmphasized: Boolean = false
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.12f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 100),
        label = "glassQuickTileBg"
    )
    val tileScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.94f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "glassQuickTileScale"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(Color.White.copy(alpha = pressAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = if (!subLabel.isNullOrBlank()) "$label, $subLabel" else label,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = tileScale
                scaleY = tileScale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (subLabel != null) 2.dp else 5.dp, Alignment.CenterVertically)
    ) {
        if (customIcon != null) {
            customIcon()
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isEmphasized) Color.White else tint.copy(alpha = 0.90f),
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 11.5.sp,
                fontWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isEmphasized) Color.White else tint
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subLabel.isNullOrBlank()) {
            Text(
                text = subLabel,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = EuthopiarColors.TextWhite72
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassMenuRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LongPressPrimaryText,
    trailingBadge: String? = null,
    isEmphasized: Boolean = false
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.11f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 100),
        label = "glassMenuRowBg"
    )
    val rowScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.985f else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "glassMenuRowScale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(Color.White.copy(alpha = pressAlpha))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 15.sp,
                    fontWeight = if (isEmphasized) FontWeight.SemiBold else FontWeight.Medium,
                    color = tint
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!trailingBadge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.16f), ShapeFull)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = trailingBadge,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite82
                        ).tabularNumbers(),
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(Dimens.spacing12))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isEmphasized) tint else tint.copy(alpha = 0.88f),
            modifier = Modifier.size(19.dp)
        )
    }
}

