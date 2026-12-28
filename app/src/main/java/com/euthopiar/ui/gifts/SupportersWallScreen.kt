package com.euthopiar.ui.gifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.euthopiar.R
import com.euthopiar.core.BuildConfig as CoreBuildConfig
import com.euthopiar.core.gifts.BmacSupporterEntry
import com.euthopiar.core.gifts.SupporterConfig
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.components.EuthopiarStickyHeaderBar
import com.euthopiar.ui.components.HeaderGlassActionButton
import com.euthopiar.ui.components.PrimaryButton
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarHeaderTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveGlassSurface
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.liquidBackdropSource
import com.euthopiar.ui.theme.liquidButtonIconMotion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberActiveScreenLiquidBackdropController
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.rememberWindowDimensions
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val SlabSurface = Color(0xFF1C1C1E)
private val SlabHairline = Color.White.copy(alpha = 0.06f)
private val SlabDivider = Color.White.copy(alpha = 0.08f)
private val WallSlabShape = RoundedCornerShape(12.dp)

private enum class ReelFilterTab(val label: String) {
    ALL("All"),
    MEMBERS("Members"),
    SUPPORTERS("Supporters"),
}

/**
 * Supporters Wall — "The Final Reel": theatrical cinema end-credits layout with
 * Executive Producer billing for Monthly Members, dual-column Associate Producers,
 * classic justified Special Thanks roll, vsync-locked Play/Pause/Speed auto-crawl,
 * instant touch-to-pause, and full Euthopiar Liquid/Frosted glass header support.
 */
@Composable
fun SupportersWallScreen(
    onBack: () -> Unit,
    onOpenGiftBox: (() -> Unit)? = null,
    onOpenSupport: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }

    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val windowDims = rememberWindowDimensions()
    val hazeState = remember { HazeState() }
    val ambientHazeState = remember { HazeState() }
    val wallBackdropController = rememberActiveScreenLiquidBackdropController()
    val scrollState = rememberScrollState()
    val isUserDragging by scrollState.interactionSource.collectIsDraggedAsState()

    val session by syncManager.sessionFlow.collectAsState()
    val wall by giftManager.supportersWall.collectAsState()
    var isLoading by remember { mutableStateOf(wall == null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(ReelFilterTab.ALL) }
    var expandedNoteId by remember { mutableStateOf<String?>(null) }
    var showSupportChooser by remember { mutableStateOf(false) }

    var isRolling by remember { mutableStateOf(false) }
    var rollSpeedMultiplier by remember { mutableIntStateOf(1) }

    val screenBg = if (isAmoled) Color.Black else Color(0xFF06070B)
    val topBarHeight = EuthopiarHeaderTokens.barHeight(windowDims.isCompactHeight)
    val headerFadePx = with(density) { 80.dp.toPx() }
    val headerGlassFraction by remember {
        derivedStateOf {
            EuthopiarHeaderTokens.smootherStep(scrollState.value.toFloat() / headerFadePx)
        }
    }

    // One-shot calm opening reveal (never replays on scroll)
    val heroReveal = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            heroReveal.snapTo(1f)
        } else if (heroReveal.value < 1f) {
            heroReveal.animateTo(1f, tween(durationMillis = 360, easing = Motion.EaseOutQuint))
        }
    }

    fun loadWall(isManual: Boolean) {
        coroutineScope.launch {
            if (isManual) isRefreshing = true else if (wall == null) isLoading = true
            loadError = null
            val res = giftManager.refreshSupportersWall(syncManager.giftClient)
            isLoading = false
            isRefreshing = false
            res.exceptionOrNull()?.let {
                loadError = if (wall == null) {
                    "Unable to load the credits right now."
                } else {
                    "Couldn't refresh · showing saved credits."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadWall(isManual = false)
    }

    // Pause auto-crawl the instant the user touches/drags
    LaunchedEffect(isUserDragging) {
        if (isUserDragging && isRolling) {
            isRolling = false
        }
    }

    // Vsync-locked smooth credit crawl (respects Reduce Motion and stops cleanly at end of reel)
    val basePxPerSecond = with(density) { 38.dp.toPx() }
    LaunchedEffect(isRolling, rollSpeedMultiplier, reduceMotion, basePxPerSecond) {
        if (!isRolling || reduceMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (isRolling) {
            val frameDeltaSec = withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0f else ((now - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
                lastNanos = now
                dt
            }
            if (frameDeltaSec <= 0f) continue
            if (scrollState.value >= scrollState.maxValue && scrollState.maxValue > 0) {
                isRolling = false
                break
            }
            val consumed = scrollState.dispatchRawDelta(frameDeltaSec * basePxPerSecond * rollSpeedMultiplier)
            if (scrollState.value >= scrollState.maxValue && consumed == 0f) {
                isRolling = false
                break
            }
        }
    }

    val members = remember(wall) { wall?.members.orEmpty() }
    val donators = remember(wall) { wall?.donators.orEmpty() }
    val associateProducers = remember(donators) {
        donators.filter { isAssociateProducer(it) }
    }
    val specialThanks = remember(donators) {
        donators.filterNot { isAssociateProducer(it) }
    }
    val totalListed = members.size + donators.size
    val totalHeadline = (wall?.membersCount ?: members.size) + (wall?.donatorsCount ?: donators.size)
    val hasBottomDock = CoreBuildConfig.IS_SIDELOAD_BUILD || onOpenGiftBox != null
    val canRoll = !reduceMotion && totalListed > 0

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg),
    ) {
        SupportersWallScrollBody(
            screenBg = screenBg,
            topBarHeight = topBarHeight,
            hasBottomDock = hasBottomDock,
            isAmoled = isAmoled,
            reduceMotion = reduceMotion,
            hazeState = hazeState,
            ambientHazeState = ambientHazeState,
            wallBackdropController = wallBackdropController,
            scrollState = scrollState,
            heroRevealProgress = heroReveal.value,
            totalHeadline = totalHeadline,
            totalListed = totalListed,
            canRoll = canRoll,
            isRolling = isRolling,
            rollSpeedMultiplier = rollSpeedMultiplier,
            activeFilter = activeFilter,
            isLoading = isLoading,
            loadError = loadError,
            members = members,
            donatorsCount = donators.size,
            associateProducers = associateProducers,
            specialThanks = specialThanks,
            expandedNoteId = expandedNoteId,
            onToggleRoll = {
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                if (!isRolling && scrollState.value >= scrollState.maxValue - 4 && scrollState.maxValue > 0) {
                    coroutineScope.launch {
                        scrollState.animateScrollTo(0, tween(340, easing = Motion.EaseOutQuint))
                        isRolling = true
                    }
                } else {
                    isRolling = !isRolling
                }
            },
            onToggleSpeed = {
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                rollSpeedMultiplier = if (rollSpeedMultiplier == 1) 2 else 1
            },
            onResetTop = {
                isRolling = false
                coroutineScope.launch {
                    if (reduceMotion) scrollState.scrollTo(0)
                    else scrollState.animateScrollTo(0, tween(380, easing = Motion.EaseOutQuint))
                }
            },
            onSelectFilter = { tab ->
                if (activeFilter != tab) {
                    isRolling = false
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    activeFilter = tab
                    expandedNoteId = null
                }
            },
            onRetry = { loadWall(isManual = true) },
            onToggleExpandedNote = { keyId ->
                expandedNoteId = if (expandedNoteId == keyId) null else keyId
            },
            onOpenSupportChooser = {
                isRolling = false
                if (onOpenSupport != null) onOpenSupport()
                else showSupportChooser = true
            },
        )

        SupportersWallHeader(
            headerGlassFraction = headerGlassFraction,
            hazeState = hazeState,
            wallBackdropController = wallBackdropController,
            reduceMotion = reduceMotion,
            totalHeadline = totalHeadline,
            isRefreshing = isRefreshing,
            onBack = {
                isRolling = false
                onBack()
            },
            onRefresh = { if (!isRefreshing) loadWall(isManual = true) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(20f),
        )

        if (hasBottomDock) {
            SupportersWallBottomDock(
                screenBg = screenBg,
                hazeState = hazeState,
                isAmoled = isAmoled,
                onOpenGiftBox = onOpenGiftBox?.let { callback ->
                    {
                        isRolling = false
                        callback()
                    }
                },
                onJoinCredits = {
                    isRolling = false
                    if (onOpenSupport != null) onOpenSupport()
                    else showSupportChooser = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(24f),
            )
        }
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = session?.email,
            onDismiss = { showSupportChooser = false },
        )
    }
}

@Composable
private fun SupportersWallScrollBody(
    screenBg: Color,
    topBarHeight: androidx.compose.ui.unit.Dp,
    hasBottomDock: Boolean,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    hazeState: HazeState,
    ambientHazeState: HazeState,
    wallBackdropController: com.euthopiar.ui.theme.LiquidBackdropController?,
    scrollState: androidx.compose.foundation.ScrollState,
    heroRevealProgress: Float,
    totalHeadline: Int,
    totalListed: Int,
    canRoll: Boolean,
    isRolling: Boolean,
    rollSpeedMultiplier: Int,
    activeFilter: ReelFilterTab,
    isLoading: Boolean,
    loadError: String?,
    members: List<BmacSupporterEntry>,
    donatorsCount: Int,
    associateProducers: List<BmacSupporterEntry>,
    specialThanks: List<BmacSupporterEntry>,
    expandedNoteId: String?,
    onToggleRoll: () -> Unit,
    onToggleSpeed: () -> Unit,
    onResetTop: () -> Unit,
    onSelectFilter: (ReelFilterTab) -> Unit,
    onRetry: () -> Unit,
    onToggleExpandedNote: (String) -> Unit,
    onOpenSupportChooser: () -> Unit,
) {
    // Outer source feeds sticky header (Haze + AGSL LiquidBackdropController).
    // Inner sibling Box feeds ambient glass controls with zero self-nesting.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .hazeSource(state = hazeState)
            .liquidBackdropSource(wallBackdropController, active = wallBackdropController != null),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isAmoled) Modifier.hazeSource(state = ambientHazeState) else Modifier)
                .drawBehind {
                    drawRect(screenBg)
                    // Subtle neutral warmth at the top only — slabs and avatars stay clean
                    drawRect(
                        brush = Brush.radialGradient(
                            0.0f to GoldAccent.copy(alpha = if (isAmoled) 0.045f else 0.065f),
                            0.55f to Color.Transparent,
                            1.0f to Color.Transparent,
                            center = Offset(size.width * 0.28f, 72.dp.toPx()),
                            radius = size.width * 0.85f,
                        ),
                    )
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Top)
                    )
                )
                .navigationBarsPadding()
                .adaptiveHorizontalSafePadding(baseStart = 16.dp, baseEnd = 16.dp, includeRailClearance = false)
                .padding(
                    top = topBarHeight + 4.dp,
                    bottom = if (hasBottomDock) 104.dp else 32.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
            ) {
                // Clean left-aligned heading & inline playback control row (supporters appear immediately above the fold)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 12.dp)
                        .graphicsLayer {
                            alpha = heroRevealProgress
                            translationY = (1f - heroRevealProgress) * 10.dp.toPx()
                        },
                ) {
                    Text(
                        text = "Backed by you",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            letterSpacing = (-0.5).sp,
                            color = Color(0xFFF5F5F7),
                        ),
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (totalHeadline > 0) {
                            "Zero ads. Zero locked streams. Supported by $totalHeadline ${if (totalHeadline == 1) "person" else "people"}."
                        } else {
                            "Zero ads. Zero locked streams. Supported by the community."
                        },
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = EuthopiarColors.TextWhite54,
                        ).tabularNumbers(),
                    )

                    if (totalListed >= 4) {
                        Spacer(modifier = Modifier.height(12.dp))
                        ReelSegmentedFilter(
                            active = activeFilter,
                            allCount = totalListed,
                            membersCount = members.size,
                            supportersCount = donatorsCount,
                            hazeState = if (!isAmoled) ambientHazeState else null,
                            isAmoled = isAmoled,
                            reduceMotion = reduceMotion,
                            onSelect = onSelectFilter,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (canRoll) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Auto-scroll",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = EuthopiarColors.TextWhite42,
                                ),
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            ReelTransportControls(
                                isRolling = isRolling,
                                speedMultiplier = rollSpeedMultiplier,
                                hazeState = if (!isAmoled) ambientHazeState else null,
                                isAmoled = isAmoled,
                                reduceMotion = reduceMotion,
                                onToggleRoll = onToggleRoll,
                                onToggleSpeed = onToggleSpeed,
                                onResetTop = onResetTop,
                            )
                        }
                    }
                }

                SupportersWallReelStates(
                    isLoading = isLoading,
                    loadError = loadError,
                    totalListed = totalListed,
                    activeFilter = activeFilter,
                    members = members,
                    donatorsCount = donatorsCount,
                    associateProducers = associateProducers,
                    specialThanks = specialThanks,
                    expandedNoteId = expandedNoteId,
                    reduceMotion = reduceMotion,
                    onRetry = onRetry,
                    onToggleExpandedNote = onToggleExpandedNote,
                    onOpenSupportChooser = onOpenSupportChooser,
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Names, avatars, and public notes come from verified contributions. Emails stay private.",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = EuthopiarColors.TextWhite42,
                    ),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SupportersWallReelStates(
    isLoading: Boolean,
    loadError: String?,
    totalListed: Int,
    activeFilter: ReelFilterTab,
    members: List<BmacSupporterEntry>,
    donatorsCount: Int,
    associateProducers: List<BmacSupporterEntry>,
    specialThanks: List<BmacSupporterEntry>,
    expandedNoteId: String?,
    reduceMotion: Boolean,
    onRetry: () -> Unit,
    onToggleExpandedNote: (String) -> Unit,
    onOpenSupportChooser: () -> Unit,
) {
    when {
        isLoading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Loading credits",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                )
            }
        }

        loadError != null && totalListed == 0 -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WallSlabShape)
                    .background(SlabSurface)
                    .border(1.dp, SlabHairline, WallSlabShape)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = loadError,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.5.sp,
                        color = EuthopiarColors.TextWhite72,
                    ),
                    textAlign = TextAlign.Center,
                )
                PrimaryButton(
                    text = "Try again",
                    onClick = onRetry,
                    ambientGlowColor = GoldAccent,
                    modifier = Modifier.widthIn(min = 160.dp),
                )
            }
        }

        totalListed == 0 -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WallSlabShape)
                    .background(SlabSurface)
                    .border(1.dp, SlabHairline, WallSlabShape)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Be the first supporter",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.5.sp,
                        color = Color(0xFFF5F5F7),
                    ),
                )
                Text(
                    text = "Verified Ko-fi, Patreon, GitHub Sponsors, and GRAM / TON supporters appear here automatically with their tier and optional note. Emails stay private.",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                )
            }
        }

        else -> {
            val showMembers = activeFilter != ReelFilterTab.SUPPORTERS && members.isNotEmpty()
            val showAssociates = activeFilter != ReelFilterTab.MEMBERS && associateProducers.isNotEmpty()
            val showSpecialThanks = activeFilter != ReelFilterTab.MEMBERS && specialThanks.isNotEmpty()

            // 1. Monthly members — single aligned slab with straight left rail
            if (showMembers) {
                CreditSectionHeader(title = "Monthly members", count = members.size)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WallSlabShape)
                        .background(SlabSurface)
                        .border(1.dp, SlabHairline, WallSlabShape),
                ) {
                    members.forEachIndexed { idx, member ->
                        if (idx > 0) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = SlabDivider,
                                modifier = Modifier.padding(start = 68.dp),
                            )
                        }
                        MemberCreditRow(supporter = member)
                    }
                }
            }

            // 2. Featured supporters — symmetric 2-column grid with independent spring expand/collapse
            if (showAssociates) {
                Spacer(modifier = Modifier.height(if (showMembers) 20.dp else 4.dp))
                CreditSectionHeader(title = "Featured supporters", count = associateProducers.size)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    associateProducers.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            pair.forEach { supporter ->
                                val keyId = supporter.id.ifBlank { supporter.displayName }
                                FeaturedSupporterTile(
                                    supporter = supporter,
                                    expanded = expandedNoteId == keyId,
                                    reduceMotion = reduceMotion,
                                    onClick = {
                                        if (!supporter.publicNote.isNullOrBlank()) {
                                            onToggleExpandedNote(keyId)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 3. All supporters — grouped inside ONE slab with straight optical rails
            if (showSpecialThanks) {
                Spacer(modifier = Modifier.height(if (showMembers || showAssociates) 20.dp else 4.dp))
                CreditSectionHeader(title = "All supporters", count = specialThanks.size)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WallSlabShape)
                        .background(SlabSurface)
                        .border(1.dp, SlabHairline, WallSlabShape),
                ) {
                    specialThanks.forEachIndexed { idx, supporter ->
                        if (idx > 0) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = SlabDivider,
                                modifier = Modifier.padding(start = 56.dp),
                            )
                        }
                        val keyId = supporter.id.ifBlank { "${supporter.displayName}_${supporter.supportedAtMs}" }
                        SupporterLedgerRow(
                            supporter = supporter,
                            expanded = expandedNoteId == keyId,
                            reduceMotion = reduceMotion,
                            onClick = {
                                if (!supporter.publicNote.isNullOrBlank()) {
                                    onToggleExpandedNote(keyId)
                                }
                            },
                        )
                    }
                }
            }

            val filteredEmpty = (activeFilter == ReelFilterTab.MEMBERS && members.isEmpty()) ||
                (activeFilter == ReelFilterTab.SUPPORTERS && donatorsCount == 0)
            if (filteredEmpty) {
                Text(
                    text = if (activeFilter == ReelFilterTab.MEMBERS) {
                        "No active monthly members listed yet."
                    } else {
                        "No one-time supporters listed yet."
                    },
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                    modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
                )
            }

            if (loadError != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WallSlabShape)
                        .background(Color(0xFF231315))
                        .border(0.75.dp, Color(0xFFFF6B6B).copy(alpha = 0.30f), WallSlabShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = loadError,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFFFD1D1),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    )
                    Text(
                        text = "Retry",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = Color.White,
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = onRetry,
                            )
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WallSlabShape)
                    .background(SlabSurface)
                    .border(1.dp, SlabHairline, WallSlabShape)
                    .then(
                        if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                            Modifier.pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                role = Role.Button,
                                onClick = onOpenSupportChooser,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (CoreBuildConfig.IS_SIDELOAD_BUILD) "Add your name to the wall" else "Thank you for watching",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color(0xFFF5F5F7),
                    ),
                )
                if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                    Text(
                        text = "Support",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = GoldAccent,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportersWallHeader(
    headerGlassFraction: Float,
    hazeState: HazeState,
    wallBackdropController: com.euthopiar.ui.theme.LiquidBackdropController?,
    reduceMotion: Boolean,
    totalHeadline: Int,
    isRefreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Canonical Euthopiar Glass Sticky Header (AGSL Liquid Glass OR Frosted Haze per setting)
    EuthopiarStickyHeaderBar(
        modifier = modifier
            .then(
                if (headerGlassFraction > 0.25f) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { /* Absorb header taps while scrolled */ }
                } else {
                    Modifier
                }
            ),
        visible = true,
        glassFraction = { headerGlassFraction },
        hazeState = hazeState,
        liquidBackdropController = wallBackdropController,
        showArtworkScrim = false,
        horizontalBasePadding = Dimens.spacing16,
        includeRailClearance = false,
    ) { isFloatingOverArtwork ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeaderGlassActionButton(
                onClickLabel = stringResource(R.string.onboarding_back),
                onClick = onBack,
                floatingOverArtwork = isFloatingOverArtwork,
                hazeState = hazeState,
                scrollDockFraction = headerGlassFraction,
            ) { pressProgress ->
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.onboarding_back),
                    tint = Color.White.copy(alpha = 0.96f),
                    modifier = Modifier
                        .size(20.dp)
                        .liquidButtonIconMotion(
                            pressProgress = pressProgress,
                            nudgeX = (-2).dp,
                            scaleBoost = 0.16f,
                            reduceMotion = reduceMotion,
                        ),
                )
            }
            Text(
                text = "Supporters",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.25).sp,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = (0.86f + 0.14f * headerGlassFraction).coerceIn(0f, 1f) },
            )
            if (totalHeadline > 0) {
                Text(
                    text = "$totalHeadline",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = EuthopiarColors.TextWhite54,
                    ).tabularNumbers(),
                    maxLines = 1,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }
            HeaderGlassActionButton(
                onClickLabel = "Refresh supporters wall",
                onClick = onRefresh,
                floatingOverArtwork = isFloatingOverArtwork,
                hazeState = hazeState,
                scrollDockFraction = headerGlassFraction,
            ) { pressProgress ->
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 1.75.dp,
                        modifier = Modifier.size(15.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh",
                        tint = Color.White,
                        modifier = Modifier
                            .size(18.dp)
                            .liquidButtonIconMotion(
                                pressProgress = pressProgress,
                                scaleBoost = 0.16f,
                                reduceMotion = reduceMotion,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportersWallBottomDock(
    screenBg: Color,
    hazeState: HazeState,
    isAmoled: Boolean,
    onOpenGiftBox: (() -> Unit)?,
    onJoinCredits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Bottom Floating Support / Gift Box Dock (with soft vignette fade so rolling credits dissolve behind it)
    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { /* Block taps behind the dock */ }
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.32f to screenBg.copy(alpha = 0.88f),
                    1.0f to screenBg.copy(alpha = 0.99f),
                ),
            )
            .navigationBarsPadding()
            .adaptiveHorizontalSafePadding(baseStart = 16.dp, baseEnd = 16.dp, includeRailClearance = false)
            .padding(top = 18.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onOpenGiftBox != null) {
                val giftPress = rememberLiquidPressState()
                val giftProgress = animateLiquidPressProgress(isPressed = giftPress.isPressed)
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .adaptiveGlassPressable(
                            pressState = giftPress,
                            liquidSwellScale = 1.025f,
                            frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClickLabel = "Open Gift Box",
                            onClick = onOpenGiftBox,
                        )
                        .adaptiveGlassSurface(
                            shape = ShapeFull,
                            cornerRadius = 24.dp,
                            hazeState = hazeState,
                            pressProgress = giftProgress,
                            appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                            isAmoled = isAmoled,
                        )
                        .padding(horizontal = 15.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CardGiftcard,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Gift Box",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = Color.White,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                PrimaryButton(
                    text = "Join the Credits",
                    icon = Icons.Outlined.Coffee,
                    ambientGlowColor = GoldAccent,
                    onClick = onJoinCredits,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ReelTransportControls(
    isRolling: Boolean,
    speedMultiplier: Int,
    hazeState: HazeState?,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    onToggleRoll: () -> Unit,
    onToggleSpeed: () -> Unit,
    onResetTop: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .adaptiveGlassSurface(
                shape = ShapeFull,
                cornerRadius = 17.dp,
                hazeState = hazeState,
                appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                isAmoled = isAmoled,
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val playBg by animateColorAsState(
            targetValue = if (isRolling) Color.White else Color.Transparent,
            animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
            label = "reelPlayBg",
        )
        val playInk by animateColorAsState(
            targetValue = if (isRolling) EuthopiarColors.TextDark else Color(0xFFF5F5F7),
            animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
            label = "reelPlayInk",
        )
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .clip(ShapeFull)
                .background(playBg)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClickLabel = if (isRolling) "Pause credits" else "Roll credits",
                    onClick = onToggleRoll,
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (isRolling) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = playInk,
                modifier = Modifier.size(14.dp),
            )
            AnimatedContent(
                targetState = if (isRolling) "Pause" else "Roll",
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(140, easing = Motion.EaseOutQuint)) togetherWith fadeOut(tween(90))
                },
                label = "reelRollLabel",
            ) { label ->
                Text(
                    text = label,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        color = playInk,
                    ),
                    maxLines = 1,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .clip(ShapeFull)
                .background(if (speedMultiplier > 1) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClickLabel = "Toggle roll speed",
                    onClick = onToggleSpeed,
                )
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${speedMultiplier}×",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = if (speedMultiplier > 1) Color.White else EuthopiarColors.TextWhite72,
                ).tabularNumbers(),
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClickLabel = "Back to top",
                    onClick = onResetTop,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Replay,
                contentDescription = "Top",
                tint = EuthopiarColors.TextWhite72,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun ReelSegmentedFilter(
    active: ReelFilterTab,
    allCount: Int,
    membersCount: Int,
    supportersCount: Int,
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState?,
    isAmoled: Boolean,
    @Suppress("UNUSED_PARAMETER") reduceMotion: Boolean,
    onSelect: (ReelFilterTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = remember(allCount, membersCount, supportersCount) {
        ReelFilterTab.entries.map { tab ->
            val count = when (tab) {
                ReelFilterTab.ALL -> allCount
                ReelFilterTab.MEMBERS -> membersCount
                ReelFilterTab.SUPPORTERS -> supportersCount
            }
            com.euthopiar.ui.components.EuthopiarSegmentOption(
                value = tab,
                label = tab.label,
                badgeCount = count
            )
        }
    }
    com.euthopiar.ui.components.EuthopiarSegmentedControl(
        options = options,
        selectedValue = active,
        onSelect = onSelect,
        modifier = modifier,
        shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
        size = com.euthopiar.ui.components.EuthopiarSegmentSize.COMPACT,
        equalWidth = true,
        selectionRole = Role.Tab,
        surface = if (isAmoled) {
            com.euthopiar.ui.components.EuthopiarControlSurface.AMOLED
        } else {
            com.euthopiar.ui.components.EuthopiarControlSurface.AUTO
        }
    )
}

@Composable
private fun CreditSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = EuthopiarColors.TextWhite54,
            ),
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "$count",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = EuthopiarColors.TextWhite42,
            ).tabularNumbers(),
        )
    }
}

@Composable
private fun MemberCreditRow(supporter: BmacSupporterEntry) {
    val dateText = remember(supporter.supportedAtMs) { formatCreditDate(supporter.supportedAtMs) }
    val providerTag = remember(supporter.provider) { formatCreditProvider(supporter.provider) }
    val tier = remember(supporter.tierLabel) {
        supporter.tierLabel.trim().ifEmpty { "Monthly member" }
    }
    val metaLine = remember(tier, providerTag, dateText) {
        listOfNotNull(tier, providerTag, dateText?.let { "Since $it" }).joinToString(" · ")
    }
    val note = supporter.publicNote?.trim().orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SupporterMonochromeAvatar(
            displayName = supporter.displayName,
            avatarUrl = supporter.avatarUrl,
            sizeDp = 40,
            ringColor = GoldAccent.copy(alpha = 0.65f),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = supporter.displayName,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFFF5F5F7),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = metaLine,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = GoldAccent.copy(alpha = 0.85f),
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = note,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = EuthopiarColors.TextWhite72,
                    ),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FeaturedSupporterTile(
    supporter: BmacSupporterEntry,
    expanded: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val providerTag = remember(supporter.provider) { formatCreditProvider(supporter.provider) }
    val dateText = remember(supporter.supportedAtMs) { formatCreditDate(supporter.supportedAtMs) }
    val tier = remember(supporter.tierLabel) { supporter.tierLabel.trim().ifEmpty { "Legend" } }
    val note = supporter.publicNote?.trim().orEmpty()
    val hasNote = note.isNotEmpty()
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "featChevronRot",
    )
    val tileSurface by animateColorAsState(
        targetValue = if (expanded) Color(0xFF252529) else SlabSurface,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "featSurface",
    )
    val tileBorder by animateColorAsState(
        targetValue = if (expanded) Color.White.copy(alpha = 0.16f) else SlabHairline,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "featBorder",
    )
    val tileLift by animateFloatAsState(
        targetValue = if (expanded && !reduceMotion) 1.015f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 400f),
        label = "featScale",
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = tileLift
                scaleY = tileLift
            }
            .clip(WallSlabShape)
            .background(tileSurface)
            .border(1.dp, tileBorder, WallSlabShape)
            .animateContentSize(
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 360f),
            )
            .then(
                if (hasNote) {
                    Modifier
                        .defaultMinSize(minHeight = 62.dp)
                        .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = "Read note from ${supporter.displayName}",
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                onClick()
                            },
                        )
                } else {
                    Modifier.defaultMinSize(minHeight = 62.dp)
                }
            )
            .padding(12.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SupporterMonochromeAvatar(
                displayName = supporter.displayName,
                avatarUrl = supporter.avatarUrl,
                sizeDp = 32,
                ringColor = if (expanded) GoldAccent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.24f),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = supporter.displayName,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFFF5F5F7),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(tier, providerTag).joinToString(" · "),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = EuthopiarColors.TextWhite54,
                    ).tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hasNote) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = if (expanded) Color.White else EuthopiarColors.TextWhite42,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = chevronRot },
                )
            }
        }
        if (hasNote) {
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) {
                    fadeIn(snap())
                } else {
                    fadeIn(tween(180, delayMillis = 45, easing = Motion.EaseOutQuint)) +
                        slideInVertically(tween(220, easing = Motion.EaseOutQuint)) { -it / 4 }
                },
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(90, easing = Motion.EaseOutQuint)),
            ) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Text(
                        text = note,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.5.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    if (dateText != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dateText,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.sp,
                                color = EuthopiarColors.TextWhite42,
                            ).tabularNumbers(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupporterLedgerRow(
    supporter: BmacSupporterEntry,
    expanded: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val tier = remember(supporter.tierLabel) { supporter.tierLabel.trim().ifEmpty { "Supporter" } }
    val providerTag = remember(supporter.provider) { formatCreditProvider(supporter.provider) }
    val dateText = remember(supporter.supportedAtMs) { formatCreditDate(supporter.supportedAtMs) }
    val note = supporter.publicNote?.trim().orEmpty()
    val hasNote = note.isNotEmpty()
    val rightMeta = remember(tier, providerTag) {
        listOfNotNull(tier, providerTag).joinToString(" · ")
    }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "ledgerChevronRot",
    )
    val rowBg by animateColorAsState(
        targetValue = if (expanded) Color.White.copy(alpha = 0.045f) else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "ledgerBg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .animateContentSize(
                animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 380f),
            )
            .then(
                if (hasNote) {
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                        .pressable(
                            scaleDown = 0.99f,
                            role = Role.Button,
                            onClickLabel = "Toggle note from ${supporter.displayName}",
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                onClick()
                            },
                        )
                } else {
                    Modifier.defaultMinSize(minHeight = 48.dp)
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SupporterMonochromeAvatar(
                displayName = supporter.displayName,
                avatarUrl = supporter.avatarUrl,
                sizeDp = 28,
                ringColor = if (expanded) GoldAccent.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.18f),
            )
            Text(
                text = supporter.displayName,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFF5F5F7),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = rightMeta,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = EuthopiarColors.TextWhite54,
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasNote) {
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = if (expanded) Color.White else EuthopiarColors.TextWhite42,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = chevronRot },
                )
            }
        }

        if (hasNote) {
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) {
                    fadeIn(snap())
                } else {
                    fadeIn(tween(180, delayMillis = 45, easing = Motion.EaseOutQuint)) +
                        slideInVertically(tween(220, easing = Motion.EaseOutQuint)) { -it / 4 }
                },
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(90, easing = Motion.EaseOutQuint)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 40.dp, top = 8.dp, bottom = 2.dp),
                ) {
                    Text(
                        text = note,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    if (dateText != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = dateText,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.sp,
                                color = EuthopiarColors.TextWhite42,
                            ).tabularNumbers(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupporterMonochromeAvatar(
    displayName: String,
    avatarUrl: String?,
    sizeDp: Int,
    ringColor: Color,
) {
    val context = LocalContext.current
    val initials = remember(displayName) { computeSupporterInitials(displayName) }
    val validUrl = remember(avatarUrl) {
        avatarUrl?.trim()?.takeIf { it.startsWith("https://", ignoreCase = true) }
    }
    var photoFailed by remember(validUrl) { mutableStateOf(false) }

    val ringWidth = if (sizeDp >= 30) 1.dp else 0.7.dp
    val ringGap = if (sizeDp >= 30) 2.dp else 1.2.dp
    val initialSp = (sizeDp * 0.34f).coerceIn(8f, 12f).sp

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .border(ringWidth, ringColor, CircleShape)
            .padding(ringGap)
            .clip(CircleShape)
            .background(Color(0xFF151821)),
        contentAlignment = Alignment.Center,
    ) {
        if (validUrl != null && !photoFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(validUrl)
                    .size(160)
                    .crossfade(true)
                    .build(),
                contentDescription = "$displayName avatar",
                contentScale = ContentScale.Crop,
                onError = { photoFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initials,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = initialSp,
                    color = Color(0xFFF5F5F7).copy(alpha = 0.86f),
                ),
                maxLines = 1,
            )
        }
    }
}

private fun isAssociateProducer(supporter: BmacSupporterEntry): Boolean =
    SupporterConfig.isHighTierSupporter(supporter)

private fun computeSupporterInitials(displayName: String): String {
    val clean = displayName.trim()
    if (clean.isEmpty()) return "EU"
    val tokens = clean.split(Regex("[\\s_\\-.]+")).filter { it.isNotEmpty() }
    return when {
        tokens.size >= 2 -> "${tokens[0].first().uppercaseChar()}${tokens[1].first().uppercaseChar()}"
        clean.length >= 2 -> clean.substring(0, 2).uppercase(Locale.US)
        else -> clean.uppercase(Locale.US)
    }
}

private fun formatCreditProvider(provider: String?): String? =
    SupporterConfig.formatProviderShortTag(provider)

private fun formatCreditDate(supportedAtMs: Long): String? {
    if (supportedAtMs <= 0L) return null
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(supportedAtMs))
}
