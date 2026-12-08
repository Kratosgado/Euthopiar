package com.euthopiar.ui.longpress

import android.content.Context
import android.net.ConnectivityManager
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.euthopiar.core.repository.ProviderRepository
import com.euthopiar.ui.components.AppAsyncImage
import com.euthopiar.ui.components.EuthopiarSheetDragHandle
import com.euthopiar.ui.components.PrimaryButton
import com.euthopiar.ui.components.TrailerPlayerSurface
import com.euthopiar.ui.components.rememberPosterTint
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.library.sanitizeTitle
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LiquidGlassVariant
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalWindowDimensions
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveGlassSurface
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Style B: Cinematic 16:9 Trailer Preview Sheet (Apple TV+ style)
 *
 * - Calibrated Liquid / Frosted optical glass sheet with top meniscus catchlight and subtle
 *   poster-tinted ambient backlight behind the 16:9 stage.
 * - Inline auto-playing muted trailer (honors power saver & metered networks) with optical glass play trigger.
 * - Signature Luminous Porcelain Play CTA paired with directional Liquid Glass Watchlist pill
 *   and consistent thin-stroke glass utility tiles.
 */
@OptIn(UnstableApi::class)
@Composable
fun TrailerCardSheet(
    item: SheetItem,
    actions: SheetActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = LocalLongPressHazeState.current
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val openAnim = remember { Animatable(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }

    val posterTint = rememberPosterTint(
        itemId = item.id,
        imageUrl = item.backdropUrl ?: item.posterUrl,
        fallbackColor = Color.White
    )

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            openAnim.snapTo(1f)
        } else {
            openAnim.animateTo(
                targetValue = 1f,
                animationSpec = EuthopiarMotionTokens.SpringSheet
            )
        }
    }

    val dismissWithAnim: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!reduceMotion) {
                    openAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = Motion.DurationSheetExit, easing = Motion.DrawerCurve)
                    )
                }
                onDismiss()
            }
        }
    }

    BackHandler { dismissWithAnim() }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val maxHeight = (configuration.screenHeightDp * 0.88f).dp
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }

    val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val isPowerSaver = powerManager?.isPowerSaveMode == true
    val connectivityManager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
    val isDataSaver = connectivityManager?.isActiveNetworkMetered == true

    var resolvedTrailerUrl by remember(item.id, item.trailerUrl) { mutableStateOf(item.trailerUrl) }
    var isResolvingTrailer by remember(item.id) { mutableStateOf(item.trailerUrl.isNullOrBlank()) }
    var isInWatchlist by remember(item.id, item.inWatchlist) { mutableStateOf(item.inWatchlist) }

    LaunchedEffect(item.id) {
        if (resolvedTrailerUrl.isNullOrBlank()) {
            isResolvingTrailer = true
            try {
                val details = ProviderRepository.Default.getDetails(item.id, item.type)
                resolvedTrailerUrl = details.trailerUrl
            } catch (_: Exception) {
            } finally {
                isResolvingTrailer = false
            }
        }
    }

    val hasTrailer = !resolvedTrailerUrl.isNullOrBlank()
    val canAutoplay = hasTrailer && !isPowerSaver && !isDataSaver
    val isMuted = true
    var isVideoStopped by remember { mutableStateOf(!canAutoplay) }

    LaunchedEffect(resolvedTrailerUrl) {
        if (!resolvedTrailerUrl.isNullOrBlank() && !isPowerSaver && !isDataSaver) {
            isVideoStopped = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val animProgress = openAnim.value
        val slideOffset = (sheetHeightPx.takeIf { it > 0f } ?: with(density) { 460.dp.toPx() }) * (1f - animProgress)
        val totalOffsetY = slideOffset + dragOffsetY

        SharedScrim(
            onDismiss = dismissWithAnim,
            scrimAlpha = 0.72f,
            progress = animProgress,
            hazeState = hazeState
        )

        val windowDimensions = LocalWindowDimensions.current

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .adaptiveHorizontalSafePadding(includeRailClearance = false)
                .widthIn(max = Dimens.maxSheetWidth)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .graphicsLayer {
                    translationY = totalOffsetY
                }
                .onGloballyPositioned { coordinates ->
                    sheetHeightPx = coordinates.size.height.toFloat()
                }
                .draggable(
                    state = rememberDraggableState { delta ->
                        dragOffsetY = if (dragOffsetY + delta < 0f) {
                            (dragOffsetY + delta * 0.16f).coerceAtLeast(-24f)
                        } else {
                            (dragOffsetY + delta).coerceAtLeast(-24f)
                        }
                    },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        val pastThreshold = sheetHeightPx > 0 && dragOffsetY > sheetHeightPx * 0.28f
                        if (pastThreshold || (dragOffsetY > 40f && velocity > 950f)) {
                            dismissWithAnim()
                        } else {
                            coroutineScope.launch {
                                Animatable(dragOffsetY).animateTo(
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
                .longPressOpticalGlassSurface(
                    shape = LongPressSheetShape,
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                    isBottomSheet = true
                )
                .drawBehind {
                    // Subtle poster-tinted ambient top bloom behind the 16:9 cinema stage
                    if (!isAmoled && size.width >= 2f && size.height >= 2f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to posterTint.copy(alpha = 0.15f),
                                0.65f to posterTint.copy(alpha = 0.04f),
                                1.0f to Color.Transparent,
                                center = Offset(size.width * 0.5f, size.height * 0.14f),
                                radius = size.width * 0.85f
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.14f),
                            radius = size.width * 0.85f
                        )
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(bottom = Dimens.spacing20)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    EuthopiarSheetDragHandle()
                }

                // 1. Cinema 16:9 Stage with Top Optical Specular Catchlight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16)
                        .heightIn(max = if (windowDimensions.isCompactHeight) 180.dp else 300.dp)
                        .aspectRatio(16f / 9f)
                        .clip(ShapeL)
                        .background(LongPressPlaceholder)
                        .drawWithCache {
                            val outline = ShapeL.createOutline(size, layoutDirection, this)
                            val path = Path().apply { addOutline(outline) }
                            val strokePx = 0.85.dp.toPx()
                            val frameRim = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.28f),
                                0.35f to Color.White.copy(alpha = 0.07f),
                                1.0f to Color.White.copy(alpha = 0.12f)
                            )
                            onDrawWithContent {
                                drawContent()
                                clipPath(path) {
                                    drawPath(
                                        path = path,
                                        brush = frameRim,
                                        style = Stroke(width = strokePx * 2f)
                                    )
                                }
                            }
                        }
                ) {
                    val backdropUrl = item.backdropUrl ?: item.posterUrl

                    AppAsyncImage(
                        model = backdropUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        titleForFallback = item.title,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (hasTrailer && !isVideoStopped && resolvedTrailerUrl != null) {
                        TrailerPlayerSurface(
                            trailerUrl = resolvedTrailerUrl!!,
                            modifier = Modifier.fillMaxSize(),
                            startMuted = isMuted,
                            autoPlay = true,
                            onCloseVideo = { isVideoStopped = true }
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                                .clip(ShapeFull)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(EuthopiarGlassTokens.HairlineWidth, Color.White.copy(alpha = 0.22f), ShapeFull)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "Trailer",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            )
                        }
                    } else if (hasTrailer && isVideoStopped) {
                        ImageTopScrim()
                        val trailerPlayPressState = rememberLiquidPressState()
                        val trailerPlayProgress = animateLiquidPressProgress(trailerPlayPressState.isPressed)
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(52.dp)
                                .adaptiveGlassPressable(
                                    pressState = trailerPlayPressState,
                                    liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                                    frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    onClickLabel = "Play trailer",
                                    onClick = { isVideoStopped = false }
                                )
                                .glassElevationShadow(cornerRadius = 26.dp, elevationAlpha = 0.24f)
                                .adaptiveGlassSurface(
                                    shape = CircleShape,
                                    cornerRadius = 26.dp,
                                    hazeState = hazeState,
                                    pressProgress = trailerPlayProgress,
                                    isAmoled = isAmoled,
                                    variant = LiquidGlassVariant.DARK_CRYSTAL,
                                    touchPointNormalized = trailerPlayPressState.touchNormalized,
                                    pressState = trailerPlayPressState
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.Play,
                                contentDescription = "Play trailer",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    } else if (isResolvingTrailer) {
                        ImageTopScrim()
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.50f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        ImageTopScrim()
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Editorial Title, Meta Row & Optional Resume Progress
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing20),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = sanitizeTitle(item.title),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 20.sp,
                            lineHeight = 25.sp,
                            letterSpacing = (-0.015).em,
                            fontWeight = FontWeight.SemiBold,
                            color = LongPressPrimaryText
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val genreStr = item.genres.take(2).joinToString(", ").takeIf { it.isNotBlank() }
                    MetaRow(item = item, extraMeta = genreStr)

                    if (item.progressPercent > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThinProgress(
                                progressPercent = item.progressPercent,
                                modifier = Modifier.weight(1f)
                            )
                            val resumeLabel = if (item.runtimeMinutes != null && item.runtimeMinutes > 0) {
                                "${item.runtimeMinutes}m left"
                            } else {
                                "${item.progressPercent}%"
                            }
                            Text(
                                text = resumeLabel,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EuthopiarColors.TextWhite72
                                ).tabularNumbers(),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3. Primary Luminous Porcelain Play CTA + Directional Liquid Glass Watchlist Pill
                val isResume = item.progressPercent > 0
                val watchlistPressState = rememberLiquidPressState()
                val watchlistPressProgress = animateLiquidPressProgress(watchlistPressState.isPressed)
                val watchlistTint by animateColorAsState(
                    targetValue = if (isInWatchlist) GoldAccent else Color.White,
                    animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast),
                    label = "trailerWatchlistTint"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing20),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PrimaryButton(
                        text = if (isResume) "Resume" else "Play",
                        icon = LucideIcons.Play,
                        ambientGlowColor = posterTint,
                        onClick = {
                            dismissWithAnim()
                            if (isResume) actions.onResume() else actions.onPlay()
                        },
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(Dimens.buttonHeight)
                            .adaptiveGlassPressable(
                                pressState = watchlistPressState,
                                liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScalePill,
                                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                onClickLabel = if (isInWatchlist) "In watchlist" else "Watchlist",
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } catch (_: Throwable) {}
                                    isInWatchlist = !isInWatchlist
                                    actions.onToggleWatchlist()
                                }
                            )
                            .glassElevationShadow(cornerRadius = 24.dp, elevationAlpha = 0.16f)
                            .adaptiveGlassSurface(
                                shape = ShapeFull,
                                cornerRadius = 24.dp,
                                hazeState = hazeState,
                                appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                                pressProgress = watchlistPressProgress,
                                isAmoled = isAmoled,
                                variant = LiquidGlassVariant.DARK_CRYSTAL,
                                touchPointNormalized = watchlistPressState.touchNormalized,
                                pressState = watchlistPressState
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        WatchlistIcon(
                            inWatchlist = isInWatchlist,
                            tint = watchlistTint,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isInWatchlist) "Saved" else "Watchlist",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 4. Unified Thin-Stroke Glass Utility Tiles (Matching MediaDetailsScreen ActionButtonItem)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing20),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrailerGlassTileAction(
                        icon = Icons.Outlined.Share,
                        label = "Share",
                        hazeState = hazeState,
                        onClick = {
                            dismissWithAnim()
                            actions.onShare()
                        }
                    )
                    if (actions.onAddToPlaylist != null) {
                        TrailerGlassTileAction(
                            icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                            label = "Playlist",
                            hazeState = hazeState,
                            onClick = {
                                dismissWithAnim()
                                actions.onAddToPlaylist.invoke()
                            }
                        )
                    }
                    TrailerGlassTileAction(
                        icon = Icons.Outlined.Info,
                        label = "Details",
                        hazeState = hazeState,
                        onClick = {
                            dismissWithAnim()
                            actions.onOpenDetails()
                        }
                    )
                    TrailerGlassTileAction(
                        icon = Icons.Outlined.Download,
                        label = "Download",
                        hazeState = hazeState,
                        onClick = {
                            dismissWithAnim()
                            actions.onDownload()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrailerGlassTileAction(
    icon: ImageVector,
    label: String,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(pressState.isPressed)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .adaptiveGlassPressable(
                    pressState = pressState,
                    liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                    frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    onClickLabel = label,
                    onClick = onClick
                )
                .glassElevationShadow(cornerRadius = 14.dp, elevationAlpha = 0.14f)
                .adaptiveGlassSurface(
                    shape = ShapeCard,
                    cornerRadius = 14.dp,
                    hazeState = hazeState,
                    appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                    pressProgress = pressProgress,
                    isAmoled = isAmoled,
                    variant = LiquidGlassVariant.DARK_CRYSTAL,
                    touchPointNormalized = pressState.touchNormalized,
                    pressState = pressState
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = EuthopiarColors.TextWhite72
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

