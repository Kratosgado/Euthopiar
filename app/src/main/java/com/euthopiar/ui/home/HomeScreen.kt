package com.euthopiar.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import com.euthopiar.R
import com.euthopiar.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay
import com.euthopiar.ui.theme.rememberWindowDimensions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import com.euthopiar.ui.longpress.LocalLongPressHazeState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.registry.PluginRegistry
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import com.euthopiar.ui.components.EmptyState
import com.euthopiar.ui.components.SnapWheelSelector
import com.euthopiar.ui.components.CompactErrorState
import com.euthopiar.ui.components.ContentRow
import com.euthopiar.ui.components.ContinueWatchingRow
import com.euthopiar.ui.components.ErrorState
import com.euthopiar.ui.components.HeroCarousel
import com.euthopiar.ui.details.sheets.MediaDetailsActionSheet
import com.euthopiar.ui.details.sheets.SheetScreen
import com.euthopiar.ui.components.rememberHeroStretchState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.components.OfflineBanner
import com.euthopiar.ui.library.components.AddToPlaylistSheet
import com.euthopiar.ui.longpress.LongPressHost
import com.euthopiar.ui.longpress.SheetActions
import com.euthopiar.ui.longpress.UserReaction
import com.euthopiar.ui.longpress.toSheetItem
import com.euthopiar.ui.components.TopHeaderBar
import com.euthopiar.ui.components.TopTenRow
import com.euthopiar.ui.components.HomeUpdateBanner
import com.euthopiar.ui.components.UpdateInfoDialog
import com.euthopiar.ui.components.DonationReminderDialog
import com.euthopiar.data.common.DonationConfig
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.update.AppUpdateManager
import com.euthopiar.data.update.UpdateCheckState
import kotlinx.coroutines.flow.first
import com.euthopiar.ui.navigation.ObserveScrollForNavbar
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalNavigationLayout
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.gpuStaggeredEntrance
import com.euthopiar.ui.theme.headerMotionGraphics
import com.euthopiar.ui.theme.LiquidBackdropController
import com.euthopiar.ui.theme.QuietRecedeMotionTokens
import com.euthopiar.ui.theme.liquidBackdropSource
import androidx.compose.ui.draw.drawWithContent

private enum class HomeStage {
    LOADING,
    ERROR,
    SUCCESS
}

private class HomeStageCache {
    var error: HomeUiState.Error? = null
    var success: HomeUiState.Success? = null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onMediaClick: (MediaItem) -> Unit,
    onContinueWatchingClick: ((com.euthopiar.data.local.PlaybackHistoryEntity) -> Unit)? = null,
    onPlayHero: ((MediaItem, com.euthopiar.data.local.PlaybackHistoryEntity?) -> Unit)? = null,
    onNavigateToPluginManager: (() -> Unit)? = null,
    onOpenGiftBox: (() -> Unit)? = null,
    onOpenRecommender: (() -> Unit)? = null,
    onOpenCatalogRail: ((
        title: String,
        items: List<MediaItem>,
        provider: com.euthopiar.core.model.StreamingProvider,
        presets: List<com.euthopiar.core.model.ContentRegionPreset>
    ) -> Unit)? = null,
    viewModel: HomeViewModel = viewModel(),
    registry: PluginRegistry = PluginRegistry.Default,
    liquidBackdropController: LiquidBackdropController? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val continueWatching by viewModel.continueWatching.collectAsState()
    val continueWatchingRemovalStates by viewModel.continueWatchingRemovalStates.collectAsState()
    val isContinueWatchingClearing by viewModel.isContinueWatchingClearing.collectAsState()
    val isContinueWatchingShelfCollapsed by viewModel.isContinueWatchingShelfCollapsed.collectAsState()
    val keepContinueWatchingShelfAlive by viewModel.keepContinueWatchingShelfAlive.collectAsState()
    val universalTopTen by viewModel.universalTopTen.collectAsState()
    val playbackHistoryMap by viewModel.playbackHistoryMap.collectAsState()
    val bookmarkedIds by viewModel.bookmarkedIds.collectAsState()
    val watchlistItems by viewModel.watchlistItems.collectAsState()
    val watchlistStatusMap by viewModel.watchlistStatusMap.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val top10Style by viewModel.top10Style.collectAsState()
    val sectionLabelStyle by viewModel.sectionLabelStyle.collectAsState()
    val longPressStyle by viewModel.longPressStyle.collectAsState()
    val mediaReactions by viewModel.mediaReactions.collectAsState()
    val snackbarController = LocalSnackbarController.current
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isProgressiveLoading by viewModel.isProgressiveLoading.collectAsState()
    val isAnimeLoading by viewModel.isAnimeLoading.collectAsState()
    val availableStreamingProviders by viewModel.availableStreamingProviders.collectAsState()
    val selectedStreamingProvider by viewModel.selectedStreamingProvider.collectAsState()
    val isProviderLoading by viewModel.isProviderLoading.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var quickActionItem by remember { mutableStateOf<MediaItem?>(null) }
    var addToPlaylistMedia by remember { mutableStateOf<MediaItem?>(null) }
    var watchlistSheetMedia by remember { mutableStateOf<MediaItem?>(null) }

    // GitHub Release Update Management
    val updateManager = remember(context) { AppUpdateManager.getInstance(context) }
    val updateState by updateManager.updateState.collectAsState()
    val downloadState by updateManager.downloadState.collectAsState()
    val autoPopupShown by updateManager.autoPopupShownForSession.collectAsState()
    val preferencesRepository = remember(context) { PreferencesRepository.getInstance(context) }
    val autoCheckUpdates by preferencesRepository.autoCheckUpdates.collectAsState(initial = true)
    val skippedUpdateVersion by preferencesRepository.skippedUpdateVersion.collectAsState(initial = "")
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showDonationDialog by remember { mutableStateOf(false) }

    // Notify AppLaunchCoordinator when Home catalog data is ready for dynamic early release
    LaunchedEffect(uiState) {
        if (uiState is HomeUiState.Success) {
            com.euthopiar.ui.splash.AppLaunchCoordinator.notifyHomeDataReady()
        } else if (uiState is HomeUiState.Error) {
            com.euthopiar.ui.splash.AppLaunchCoordinator.notifyHomeDataReady()
        }
    }

    // Re-trigger catalog fetch when the user taps Retry on the Ignition recovery overlay
    val ignitionRetryCount by com.euthopiar.ui.splash.AppLaunchCoordinator.retryRequestCount.collectAsState()
    LaunchedEffect(ignitionRetryCount) {
        if (ignitionRetryCount > 0) {
            viewModel.retryFromIgnition()
        }
    }

    // Automatic update check on app launch (deferred until ignition curtain clears)
    LaunchedEffect(autoCheckUpdates) {
        if (autoCheckUpdates && updateState is UpdateCheckState.Idle) {
            var waitedMs = 0L
            while (com.euthopiar.ui.splash.AppLaunchCoordinator.isIgnitionActive.value && waitedMs < 6_000L) {
                kotlinx.coroutines.delay(50L)
                waitedMs += 50L
            }
            updateManager.checkForUpdates(forceManual = false)
        }
    }

    // Auto-popup update dialog once per app session when update is available and not skipped
    LaunchedEffect(updateState, skippedUpdateVersion, autoPopupShown) {
        val available = updateState as? UpdateCheckState.UpdateAvailable
        if (available != null && !autoPopupShown && available.release.versionName != skippedUpdateVersion) {
            showUpdateDialog = true
            updateManager.markAutoPopupShownForSession()
        }
    }

    // Home Donation Reminder Evaluation (New Install first content load, Post-App Update, 6-Hour Cooldown)
    // Automatically suppressed for active supporters.
    val donationGiftManager = remember(context) { com.euthopiar.data.gifts.GiftManager.getInstance(context) }
    var donationEvaluatedThisSession by rememberSaveable { mutableStateOf(false) }

    val isHomeReadyForDonation = uiState is HomeUiState.Success
    val isUpdateBlockingDonation = updateState is UpdateCheckState.Checking ||
        updateState is UpdateCheckState.UpdateAvailable ||
        showUpdateDialog
    val isSheetBlockingDonation = quickActionItem != null ||
        addToPlaylistMedia != null ||
        watchlistSheetMedia != null

    LaunchedEffect(isHomeReadyForDonation, isUpdateBlockingDonation, isSheetBlockingDonation) {
        if (donationEvaluatedThisSession) return@LaunchedEffect
        // Must wait until home page gets loaded with content for the first time
        if (!isHomeReadyForDonation) return@LaunchedEffect
        // Wait until any in-flight update check, update dialog, or action sheet clears
        if (isUpdateBlockingDonation || isSheetBlockingDonation) return@LaunchedEffect

        // Smooth settling delay after home rails and hero render
        delay(1800L)

        val currentVersion = updateManager.getCurrentVersionName()
        val lastSavedVersion = preferencesRepository.lastAppVersion.first()
        val lastPrompt = preferencesRepository.lastDonationPromptTimestamp.first()
        val now = System.currentTimeMillis()

        // Suppress only for paid SUPPORTER grants or full-access passes (never free goodwill/community drops)
        val isActiveSupporter = isActiveSupporterForDonationReminder(
            entitlements = donationGiftManager.entitlements.value,
            grants = donationGiftManager.grants.value
        )
        if (isActiveSupporter) {
            if (lastSavedVersion != currentVersion) {
                preferencesRepository.setLastAppVersion(currentVersion)
            }
            donationEvaluatedThisSession = true
            return@LaunchedEffect
        }

        // Defensive re-check after suspending DataStore reads
        if (updateState is UpdateCheckState.Checking ||
            updateState is UpdateCheckState.UpdateAvailable ||
            showUpdateDialog ||
            quickActionItem != null ||
            addToPlaylistMedia != null ||
            watchlistSheetMedia != null
        ) {
            return@LaunchedEffect
        }

        // Trigger conditions:
        // 1. New installers after onboarding and content loaded for the first time (lastPrompt == 0L)
        // 2. After application update (lastSavedVersion is set and differs from currentVersion)
        // 3. 6-hour recurring cooldown expired
        // 4. System clock skew recovery
        if (shouldShowDonationReminder(lastPrompt, lastSavedVersion, currentVersion, now)) {
            preferencesRepository.setLastDonationPromptTimestamp(now)
            preferencesRepository.setLastAppVersion(currentVersion)
            showDonationDialog = true
            donationEvaluatedThisSession = true
        } else {
            // Keep app version up-to-date even when donation popup is not triggered
            if (lastSavedVersion != currentVersion) {
                preferencesRepository.setLastAppVersion(currentVersion)
            }
            donationEvaluatedThisSession = true
        }
    }
    val lazyListState = rememberLazyListState()
    val navbarVisible = com.euthopiar.ui.navigation.LocalNavbarVisible.current
    val shouldHideHomeNavbar = showUpdateDialog ||
        showDonationDialog ||
        quickActionItem != null ||
        addToPlaylistMedia != null ||
        watchlistSheetMedia != null

    androidx.compose.runtime.DisposableEffect(shouldHideHomeNavbar) {
        navbarVisible.value = !shouldHideHomeNavbar
        onDispose {
            navbarVisible.value = true
        }
    }

    if (!shouldHideHomeNavbar) {
        ObserveScrollForNavbar(lazyListState)
    }
    val windowDimensions = rememberWindowDimensions()
    val heroPlayFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = lazyListState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadMoreRails()
        }
    }

    LaunchedEffect(windowDimensions.isTV, uiState) {
        if (windowDimensions.isTV && uiState is HomeUiState.Success) {
            kotlinx.coroutines.delay(120)
            try {
                heroPlayFocusRequester.requestFocus()
            } catch (_: Exception) {}
        }
    }

    val tabReselectionEvents = com.euthopiar.ui.navigation.LocalTabReselection.current
    LaunchedEffect(tabReselectionEvents) {
        tabReselectionEvents.collect { tab ->
            if (tab == com.euthopiar.ui.navigation.NavTab.HOME) {
                if (lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 0) {
                    lazyListState.animateScrollToItem(0)
                }
            }
        }
    }

    val isHeroOffScreen by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex > 0
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val heroScrollOffsetPx by remember {
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex == 0) {
                lazyListState.firstVisibleItemScrollOffset.toFloat()
            } else {
                1000f
            }
        }
    }
    val headerScrollFraction by remember {
        derivedStateOf {
            com.euthopiar.ui.theme.EuthopiarHeaderTokens.scrollRevealFraction(
                scrollOffsetPx = heroScrollOffsetPx,
                distancePx = with(density) {
                    com.euthopiar.ui.theme.EuthopiarHeaderTokens.ScrollTransitionDistance.toPx()
                }
            )
        }
    }

    val homeHazeState = rememberHazeState()

    val isAmoled = LocalAmoledMode.current
    val isReducedMotion = LocalReduceMotion.current
    val screenBg = if (isAmoled) EuthopiarColors.AmoledBackground else EuthopiarColors.Background
    val navLayout = LocalNavigationLayout.current
    val isIgnitionActive by com.euthopiar.ui.splash.AppLaunchCoordinator.isIgnitionActive.collectAsState()
    val revealedRowKeys = remember { mutableSetOf<Any>() }

    CompositionLocalProvider(LocalLongPressHazeState provides homeHazeState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(screenBg)
        ) {
            // Screen content behind the sheet & sticky header (single shared Haze + GPU backdrop source).
            // Place background INSIDE hazeSource/liquidBackdropSource so captured layers stay opaque (alpha = 1).
            val giftManager = remember(context) { com.euthopiar.data.gifts.GiftManager.getInstance(context) }
            val unopenedGiftsCount by giftManager.unopenedGiftsCount.collectAsState()
            val needsHomeHaze = liquidBackdropController == null ||
                com.euthopiar.ui.theme.LocalGlassPerformanceMode.current ||
                com.euthopiar.ui.theme.LocalProgressiveTopBlur.current ||
                quickActionItem != null ||
                addToPlaylistMedia != null ||
                watchlistSheetMedia != null ||
                showUpdateDialog ||
                showDonationDialog ||
                updateState is UpdateCheckState.UpdateAvailable ||
                (onOpenGiftBox != null && unopenedGiftsCount > 0)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isIgnitionActive && !isReducedMotion) {
                            Modifier
                                .graphicsLayer {
                                    val p = com.euthopiar.ui.splash.AppLaunchCoordinator.homeRevealFraction.floatValue
                                    if (p >= 0.999f) {
                                        scaleX = 1f
                                        scaleY = 1f
                                        alpha = 1f
                                        return@graphicsLayer
                                    }
                                    val eased = 1f - (1f - p) * (1f - p) * (1f - p)
                                    val s = com.euthopiar.ui.splash.AppIgnitionTokens.HomeRevealInitialScale +
                                        (1f - com.euthopiar.ui.splash.AppIgnitionTokens.HomeRevealInitialScale) * eased
                                    scaleX = s
                                    scaleY = s
                                    alpha = (p * 1.45f).coerceIn(0f, 1f)
                                }
                                .drawWithContent {
                                    drawContent()
                                    val p = com.euthopiar.ui.splash.AppLaunchCoordinator.homeRevealFraction.floatValue
                                    if (p < 0.999f) {
                                        drawRect(Color.Black, alpha = (1f - p) * (1f - p) * 0.55f)
                                    }
                                }
                        } else {
                            Modifier
                        }
                    )
                    .then(if (needsHomeHaze) Modifier.hazeSource(state = homeHazeState) else Modifier)
                    .liquidBackdropSource(
                        controller = liquidBackdropController,
                        active = liquidBackdropController != null
                    )
                    .background(screenBg)
            ) {
        val homeStage = when (uiState) {
            is HomeUiState.Loading -> HomeStage.LOADING
            is HomeUiState.Error -> HomeStage.ERROR
            is HomeUiState.Success -> HomeStage.SUCCESS
        }
        val homeStageCache = remember { HomeStageCache() }
        when (val current = uiState) {
            is HomeUiState.Error -> homeStageCache.error = current
            is HomeUiState.Success -> homeStageCache.success = current
            is HomeUiState.Loading -> Unit
        }
        Crossfade(
            targetState = homeStage,
            animationSpec = if (isReducedMotion || isIgnitionActive) {
                snap()
            } else {
                tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint)
            },
            label = "HomeScreenTransition"
        ) { stage ->
            when (stage) {
                HomeStage.LOADING -> {
                    // Keep canvas quiet obsidian; show subtle spinner once splash ignition completes
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(screenBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!isIgnitionActive) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = EuthopiarColors.TextWhite72,
                                strokeWidth = Dimens.spacing2
                            )
                        }
                    }
                }

                HomeStage.ERROR -> {
                    val state = (uiState as? HomeUiState.Error) ?: homeStageCache.error ?: HomeUiState.Error()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .adaptiveHorizontalSafePadding()
                            .padding(bottom = navLayout.recommendedBottomContentPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.error is com.euthopiar.ui.util.UserError.NoSources) {
                            EmptyState(
                                icon = Icons.Outlined.Extension,
                                title = stringResource(R.string.error_no_sources_title),
                                message = stringResource(R.string.error_no_sources_hint),
                                actionLabel = if (onNavigateToPluginManager != null) {
                                    stringResource(R.string.home_browse_sources)
                                } else {
                                    null
                                },
                                onActionClick = onNavigateToPluginManager
                            )
                        } else {
                            ErrorState(
                                error = state.error,
                                onRetry = { viewModel.loadCatalog() }
                            )
                        }
                    }
                }

                HomeStage.SUCCESS -> {
                    val state = (uiState as? HomeUiState.Success) ?: homeStageCache.success ?: return@Crossfade
                    val activeHeroItems = remember(state.heroItemsByTab, state.heroItems, selectedTab) {
                        state.heroItemsByTab[selectedTab]?.takeIf { it.isNotEmpty() } ?: state.heroItems
                    }

                    if (state.filteredRows.isEmpty() && activeHeroItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .adaptiveHorizontalSafePadding()
                                .padding(bottom = navLayout.recommendedBottomContentPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyState(
                                icon = Icons.Outlined.Extension,
                                title = stringResource(R.string.error_no_sources_title),
                                message = stringResource(R.string.error_no_sources_hint),
                                actionLabel = if (onNavigateToPluginManager != null) {
                                    stringResource(R.string.home_browse_sources)
                                } else {
                                    null
                                },
                                onActionClick = onNavigateToPluginManager
                            )
                        }
                    } else {
                        val heroItemCount = activeHeroItems.size
                        val pagerState = key(selectedTab) {
                            rememberPagerState(
                                initialPage = remember(selectedTab, heroItemCount) {
                                    if (heroItemCount > 1) (1000 / 2) * heroItemCount else 0
                                },
                                pageCount = { if (heroItemCount > 1) heroItemCount * 1000 else heroItemCount.coerceAtLeast(1) }
                            )
                        }
                        LaunchedEffect(selectedTab, selectedStreamingProvider, heroItemCount) {
                            if (heroItemCount > 0 && pagerState.pageCount > 0) {
                                val targetInitial = if (heroItemCount > 1) (1000 / 2) * heroItemCount else 0
                                if (pagerState.currentPage >= pagerState.pageCount ||
                                    pagerState.currentPage % heroItemCount != 0
                                ) {
                                    pagerState.scrollToPage(targetInitial.coerceIn(0, pagerState.pageCount - 1))
                                }
                            }
                        }

                    val heroStretchState = rememberHeroStretchState(
                        listState = lazyListState,
                        onRefresh = null
                    )
                    val isFeedScrolling by remember {
                        derivedStateOf {
                            lazyListState.isScrollInProgress || heroStretchState.stretchPx > 0f
                        }
                    }
                    val heroStretchModifier = if (activeHeroItems.isNotEmpty()) {
                        Modifier.nestedScroll(heroStretchState.nestedScrollConnection)
                    } else {
                        Modifier
                    }

                    val currentTabIndex = state.availableTabs.indexOf(selectedTab).coerceAtLeast(0)
                    val rowsForTab = state.rowsByTab[selectedTab] ?: state.filteredRows
                    val rankedTop10 = remember(rowsForTab) {
                        rowsForTab.firstOrNull { row ->
                            val t = row.title.trim().lowercase()
                            (t == "top 10" || t.startsWith("top 10") || t.startsWith("top ten") || t == "top 10 today") &&
                            row.items.size >= 5
                        }
                    }
                    val topTenForTab = remember(selectedTab, universalTopTen, rankedTop10, selectedStreamingProvider) {
                        if (selectedStreamingProvider != com.euthopiar.core.model.StreamingProvider.ALL) {
                            emptyList()
                        } else if (universalTopTen.isNotEmpty()) {
                            universalTopTen.take(10)
                        } else {
                            rankedTop10?.items?.take(10) ?: emptyList()
                        }
                    }
                    val contentRowsForTab = remember(rowsForTab, rankedTop10, topTenForTab, selectedStreamingProvider) {
                        val base = if (rankedTop10 != null && selectedStreamingProvider == com.euthopiar.core.model.StreamingProvider.ALL) {
                            rowsForTab.filter { it.title != rankedTop10.title }
                        } else {
                            rowsForTab
                        }
                        val distinctRows = base.distinctBy { "${it.title}_${it.subtitle.orEmpty()}_${it.eyebrow.orEmpty()}" }
                        deduplicateHomeCatalogRows(
                            topTenItems = topTenForTab,
                            rows = distinctRows
                        )
                    }

                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {

                        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        val lazyTopPadding = if (activeHeroItems.isEmpty()) {
                            statusBarTop + Dimens.spacing56 + Dimens.spacing16
                        } else {
                            0.dp
                        }

                        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.foundation.LocalOverscrollConfiguration provides null
                        ) {
                            LazyColumn(
                                state = lazyListState,
                                contentPadding = PaddingValues(top = lazyTopPadding),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(heroStretchModifier)
                            ) {
                            // 1. Apple TV Style Hero Carousel
                            if (activeHeroItems.isNotEmpty()) {
                                item(key = "hero_carousel", contentType = "hero") {
                                    key(selectedTab) {
                                        HeroCarousel(
                                            items = activeHeroItems,
                                            pagerState = pagerState,
                                        bookmarkedIds = bookmarkedIds,
                                        playbackMap = playbackHistoryMap,
                                        onPlayClick = { item, history ->
                                            if (onPlayHero != null) {
                                                onPlayHero(item, history)
                                            } else if (history != null && onContinueWatchingClick != null) {
                                                onContinueWatchingClick(history)
                                            } else {
                                                onMediaClick(item)
                                            }
                                        },
                                        onDetailsClick = { onMediaClick(it) },
                                        onBookmarkClick = { watchlistSheetMedia = it },
                                        isOffScreen = isHeroOffScreen || isIgnitionActive,
                                        isFeedScrolling = { isFeedScrolling },
                                        playFocusRequester = heroPlayFocusRequester,
                                        stretchPx = { heroStretchState.stretchPx },
                                        scrollOffsetPx = { heroScrollOffsetPx }
                                    )
                                    }
                                }
                            }

                            // 2. Category Snap Wheel Selector
                            if (state.availableTabs.size > 1) {
                                item(key = "category_tabs", contentType = "snap_wheel") {
                                    val tabLabels = state.availableTabs.map { stringResource(it.labelRes) }
                                    SnapWheelSelector(
                                        options = tabLabels,
                                        selectedIndex = currentTabIndex,
                                        onSelected = { index ->
                                            if (index in state.availableTabs.indices) {
                                                viewModel.selectTab(state.availableTabs[index])
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp, bottom = 6.dp)
                                    )
                                }
                            }

                            // 3. Continue Watching Row
                            if (continueWatching.isNotEmpty() || keepContinueWatchingShelfAlive) {
                                item(key = "continue_watching", contentType = "continue_watching") {
                                    AnimatedVisibility(
                                        visible = !isContinueWatchingShelfCollapsed && continueWatching.isNotEmpty(),
                                        enter = expandVertically(
                                            animationSpec = if (isReducedMotion) {
                                                QuietRecedeMotionTokens.ReduceMotionShelfSpec
                                            } else {
                                                QuietRecedeMotionTokens.ShelfExpandSpring
                                            }
                                        ) + fadeIn(
                                            animationSpec = tween(durationMillis = if (isReducedMotion) 120 else 220)
                                        ),
                                        exit = shrinkVertically(
                                            animationSpec = if (isReducedMotion) {
                                                QuietRecedeMotionTokens.ReduceMotionShelfSpec
                                            } else {
                                                QuietRecedeMotionTokens.ShelfCollapseSpring
                                            }
                                        ) + fadeOut(
                                            animationSpec = tween(durationMillis = if (isReducedMotion) 120 else 180)
                                        )
                                    ) {
                                        ContinueWatchingRow(
                                            items = continueWatching,
                                            sectionLabelStyle = sectionLabelStyle,
                                            removalStates = continueWatchingRemovalStates,
                                            isClearingAll = isContinueWatchingClearing,
                                            onItemClick = { item ->
                                                if (onContinueWatchingClick != null) {
                                                    onContinueWatchingClick(item)
                                                } else {
                                                    val type = if (item.seasonNumber != null) {
                                                        com.euthopiar.core.model.MediaType.TV_SERIES
                                                    } else {
                                                        com.euthopiar.core.model.MediaType.MOVIE
                                                    }
                                                    onMediaClick(
                                                        MediaItem(
                                                            id = item.mediaId,
                                                            title = item.title,
                                                            url = "",
                                                            posterUrl = item.posterUrl,
                                                            backdropUrl = item.backdropUrl,
                                                            type = type
                                                        )
                                                    )
                                                }
                                            },
                                            onDeleteItem = { item ->
                                                viewModel.requestRemoveFromContinueWatchingWithUndo(
                                                    id = item.id,
                                                    reduceMotion = isReducedMotion
                                                ) { undo ->
                                                    snackbarController.show(
                                                        message = context.getString(R.string.home_removed_continue_watching),
                                                        actionLabel = context.getString(R.string.action_undo),
                                                        durationMillis = 5000L
                                                    ) { undo() }
                                                }
                                            },
                                            onClearAllWithVisibleIds = { visibleIds ->
                                                viewModel.requestClearContinueWatchingWithUndo(
                                                    visibleIdsInOrder = visibleIds,
                                                    reduceMotion = isReducedMotion
                                                ) { undo ->
                                                    snackbarController.show(
                                                        message = context.getString(R.string.home_cleared_continue_watching),
                                                        actionLabel = context.getString(R.string.action_undo),
                                                        durationMillis = 5000L
                                                    ) { undo() }
                                                }
                                            },
                                            modifier = Modifier.gpuStaggeredEntrance(
                                                key = "persistent_continue_watching",
                                                index = 0,
                                                revealedKeys = revealedRowKeys
                                            )
                                        )
                                    }
                                }
                            }

                            // 3.5 My List / Watchlist Row
                            if (watchlistItems.isNotEmpty()) {
                                item(key = "watchlist_row", contentType = "watchlist") {
                                    ContentRow(
                                        row = com.euthopiar.core.model.CatalogRow(
                                            title = stringResource(R.string.home_my_list_title),
                                            items = watchlistItems,
                                            subtitle = stringResource(R.string.home_my_list_subtitle),
                                            eyebrow = stringResource(R.string.home_my_list_eyebrow)
                                        ),
                                        sectionLabelStyle = sectionLabelStyle,
                                        onItemClick = { onMediaClick(it) },
                                        onItemLongClick = { quickActionItem = it },
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isReducedMotion) {
                                                    QuietRecedeMotionTokens.ReduceMotionPlacementSpec
                                                } else {
                                                    spring(dampingRatio = 1.0f, stiffness = 280f)
                                                }
                                            )
                                            .gpuStaggeredEntrance(
                                                key = "persistent_watchlist",
                                                index = 1,
                                                revealedKeys = revealedRowKeys
                                            )
                                    )
                                }
                            }

                            // 4. Universal TMDB Top 10 today Row
                            if (topTenForTab.isNotEmpty()) {
                                item(key = "universal_top_10", contentType = "top_10") {
                                    TopTenRow(
                                        title = if (selectedTab == HomeFilterTab.ANIME) {
                                            stringResource(R.string.home_top_10_anime_today)
                                        } else {
                                            stringResource(R.string.home_top_10_today)
                                        },
                                        items = topTenForTab,
                                        style = top10Style,
                                        sectionLabelStyle = sectionLabelStyle,
                                        subtitle = stringResource(R.string.home_top_10_subtitle),
                                        eyebrow = stringResource(R.string.home_top_10_eyebrow),
                                        onItemClick = { onMediaClick(it) },
                                        onItemLongClick = { quickActionItem = it },
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isReducedMotion) {
                                                    QuietRecedeMotionTokens.ReduceMotionPlacementSpec
                                                } else {
                                                    spring(dampingRatio = 1.0f, stiffness = 280f)
                                                }
                                            )
                                            .gpuStaggeredEntrance(
                                                key = "top_10_$selectedTab",
                                                index = 2,
                                                revealedKeys = revealedRowKeys
                                            )
                                    )
                                }
                            }
                            if (selectedTab == HomeFilterTab.ANIME && contentRowsForTab.isEmpty() && isAnimeLoading) {
                                item(key = "anime_tab_loader", contentType = "loader") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(28.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            }

                            // 5. Multi-Category Content Rows (Clean horizontal rails; tap header or View more for full CatalogRailScreen)
                            itemsIndexed(
                                items = contentRowsForTab,
                                key = { _, row -> "stremio_${selectedStreamingProvider.id}_${row.title}_${row.subtitle.orEmpty()}_${row.eyebrow.orEmpty()}" },
                                contentType = { _, _ -> "catalog_row" }
                            ) { index, row ->
                                val rowKey = "row_${selectedStreamingProvider.id}_${row.title}_${row.subtitle.orEmpty()}"
                                val stagger = index + 3
                                val activePresets = viewModel.activeRegionPresets
                                val canOpenSubPage = remember(row.title, selectedStreamingProvider, activePresets, onOpenCatalogRail) {
                                    onOpenCatalogRail != null && viewModel.canOpenRailSubPage(row.title)
                                }
                                if (row.items.isEmpty()) {
                                    val localizedRowTitle = rememberLocalizedCatalogHeader(row).title
                                    CompactErrorState(
                                        message = stringResource(R.string.home_row_load_error, localizedRowTitle),
                                        onRetry = { viewModel.refreshCatalog() },
                                        modifier = Modifier.gpuStaggeredEntrance(
                                            key = rowKey,
                                            index = stagger,
                                            revealedKeys = revealedRowKeys
                                        )
                                    )
                                } else {
                                    ContentRow(
                                        row = row,
                                        sectionLabelStyle = sectionLabelStyle,
                                        onItemClick = { onMediaClick(it) },
                                        onItemLongClick = { quickActionItem = it },
                                        onSeeAllClick = if (canOpenSubPage) {
                                            {
                                                onOpenCatalogRail?.invoke(
                                                    row.title,
                                                    row.items,
                                                    selectedStreamingProvider,
                                                    activePresets
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        scrollStateKey = "${selectedStreamingProvider.id}_${row.title}",
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = if (isReducedMotion) {
                                                    QuietRecedeMotionTokens.ReduceMotionPlacementSpec
                                                } else {
                                                    spring(dampingRatio = 1.0f, stiffness = 280f)
                                                }
                                            )
                                            .gpuStaggeredEntrance(
                                                key = rowKey,
                                                index = stagger,
                                                revealedKeys = revealedRowKeys
                                            )
                                    )
                                }
                            }

                            // Progressive rail loading indicator if more rails are fetching
                            if (isProgressiveLoading) {
                                item(key = "progressive_rail_loader", contentType = "loader") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(80.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = EuthopiarColors.TextWhite72,
                                            strokeWidth = Dimens.spacing2,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom Spacer for Navigation Bar clearance (from LocalNavigationLayout)
                            item(key = "home_bottom_spacer", contentType = "spacer") {
                                Spacer(modifier = Modifier.height(navLayout.recommendedBottomContentPadding))
                            }
                        }
                    }
                }
            }
        }
    }
    }
    } // Close Box(hazeSource)

        val isPreviewActive = quickActionItem != null
        val activeGlassStyle = com.euthopiar.ui.theme.LocalGlassStyle.current
        val headerVisibilityProgress = com.euthopiar.ui.theme.animateHeaderVisibilityProgress(
            visible = !isPreviewActive,
            glassStyle = activeGlassStyle,
            reduceMotion = isReducedMotion
        )

        // Pinned Top Header Bar, Offline Banner & Update Banner (outside hazeSource, samples homeHazeState)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .headerMotionGraphics(
                    progress = headerVisibilityProgress,
                    isAppearing = !isPreviewActive,
                    glassStyle = activeGlassStyle,
                    reduceMotion = isReducedMotion
                )
        ) {
            TopHeaderBar(
                registry = registry,
                scrollFraction = { headerScrollFraction },
                hazeState = if (isPreviewActive) null else homeHazeState,
                hasUpdateAvailable = updateState is UpdateCheckState.UpdateAvailable,
                updateVersionLabel = (updateState as? UpdateCheckState.UpdateAvailable)?.release?.versionName,
                onUpdateBadgeClick = { showUpdateDialog = true },
                liquidBackdropController = if (isPreviewActive) null else liquidBackdropController
            )
            Box(modifier = Modifier.adaptiveHorizontalSafePadding()) {
                OfflineBanner()
            }
            Box(modifier = Modifier.adaptiveHorizontalSafePadding()) {
                HomeUpdateBanner(
                    hazeState = if (isPreviewActive) null else homeHazeState,
                    onOpenUpdatePopup = { _, _ -> showUpdateDialog = true },
                    onDismiss = { updateManager.dismissBannerForSession() }
                )
            }
            if (onOpenGiftBox != null) {
                Box(modifier = Modifier.adaptiveHorizontalSafePadding()) {
                    com.euthopiar.ui.gifts.HomeGiftBanner(
                        onOpenGiftBox = onOpenGiftBox,
                        hazeState = if (isPreviewActive) null else homeHazeState
                    )
                }
            }
        }

        // Single selected provider logo button in top-right (logo-only, default All).
        // Scales gently inside TopHeaderBar on scroll with zero recomposition per pixel.
        if (uiState is HomeUiState.Success && availableStreamingProviders.size > 1) {
            val hasUpdateBadge = updateState is UpdateCheckState.UpdateAvailable
            val headerBarH = com.euthopiar.ui.theme.EuthopiarHeaderTokens.barHeight(windowDimensions.isCompactHeight)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .headerMotionGraphics(
                        progress = headerVisibilityProgress,
                        isAppearing = !isPreviewActive,
                        glassStyle = activeGlassStyle,
                        reduceMotion = isReducedMotion
                    )
                    .padding(
                        top = androidx.compose.foundation.layout.WindowInsets.statusBars
                            .let { sb ->
                                val dc = androidx.compose.foundation.layout.WindowInsets.displayCutout
                                sb.asPaddingValues().calculateTopPadding()
                                    .coerceAtLeast(dc.asPaddingValues().calculateTopPadding())
                            }
                    )
                    .adaptiveHorizontalSafePadding(
                        baseStart = windowDimensions.horizontalMargin,
                        baseEnd = windowDimensions.horizontalMargin
                    )
                    .height(headerBarH),
                contentAlignment = Alignment.CenterEnd
            ) {
                HomeProviderButton(
                    providers = availableStreamingProviders,
                    selectedProvider = selectedStreamingProvider,
                    isLoading = isProviderLoading,
                    scrollFraction = { headerScrollFraction },
                    dockedEndShift = if (hasUpdateBadge) 84.dp else 0.dp,
                    onSelectProvider = { provider ->
                        viewModel.selectStreamingProvider(provider) { err ->
                            snackbarController.show(err)
                        }
                    }
                )
            }
        }

    // Long-Press Quick Actions Host (sits on top of blurred hazeSource content)
    quickActionItem?.let { item ->
        val isBookmarked = item.id in bookmarkedIds
        val reactionStr = mediaReactions[item.id]
        val reaction = UserReaction.fromId(reactionStr)
        val history = playbackHistoryMap[item.id]
        val sheetItem = item.toSheetItem(
            history = history,
            inWatchlist = isBookmarked,
            reaction = reaction
        )

        val actions = SheetActions(
            onPlay = {
                quickActionItem = null
                if (onPlayHero != null) {
                    onPlayHero(item, history)
                } else if (history != null && onContinueWatchingClick != null) {
                    onContinueWatchingClick(history)
                } else {
                    onMediaClick(item)
                }
            },
            onResume = {
                quickActionItem = null
                if (onPlayHero != null) {
                    onPlayHero(item, history)
                } else if (history != null && onContinueWatchingClick != null) {
                    onContinueWatchingClick(history)
                } else {
                    onMediaClick(item)
                }
            },
            onToggleWatchlist = {
                viewModel.toggleBookmark(item)
                snackbarController.show(
                    message = context.getString(
                        if (isBookmarked) R.string.home_removed_from_watchlist else R.string.home_added_to_watchlist
                    ),
                    actionLabel = context.getString(R.string.action_undo),
                    durationMillis = 4000L
                ) {
                    viewModel.toggleBookmark(item)
                }
            },
            onReact = { nextReaction ->
                viewModel.setMediaReaction(item.id, nextReaction)
            },
            onShare = {
                quickActionItem = null
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, item.title)
                    putExtra(android.content.Intent.EXTRA_TEXT, context.getString(R.string.home_share_text, item.title))
                }
                context.startActivity(
                    android.content.Intent.createChooser(
                        shareIntent,
                        context.getString(R.string.home_share_chooser, item.title)
                    )
                )
            },
            onDownload = {
                quickActionItem = null
                onMediaClick(item)
            },
            onOpenDetails = {
                quickActionItem = null
                onMediaClick(item)
            },
            onNotInterested = {
                quickActionItem = null
                snackbarController.show(context.getString(R.string.home_fewer_like_this))
            },
            onAddToPlaylist = {
                val target = item
                quickActionItem = null
                addToPlaylistMedia = target
            }
        )

        LongPressHost(
            item = sheetItem,
            style = longPressStyle,
            actions = actions,
            onDismiss = { quickActionItem = null }
        )
    }

    addToPlaylistMedia?.let { media ->
        AddToPlaylistSheet(
            mediaId = media.id,
            title = media.title,
            posterUrl = media.posterUrl ?: media.backdropUrl,
            backdropUrl = media.backdropUrl ?: media.posterUrl,
            isTvSeries = media.type == com.euthopiar.core.model.MediaType.TV_SERIES,
            year = media.year,
            provider = media.provider,
            hazeState = homeHazeState,
            onDismiss = { addToPlaylistMedia = null },
            onPlaylistAction = { msg -> snackbarController.show(msg) }
        )
    }

    watchlistSheetMedia?.let { media ->
        val currentStatus = watchlistStatusMap[media.id]
        MediaDetailsActionSheet(
            mediaId = media.id,
            title = media.title,
            posterUrl = media.posterUrl ?: media.backdropUrl,
            backdropUrl = media.backdropUrl ?: media.posterUrl,
            isTvSeries = media.type == com.euthopiar.core.model.MediaType.TV_SERIES || media.type == com.euthopiar.core.model.MediaType.ANIME,
            year = media.year,
            provider = media.provider,
            initialScreen = SheetScreen.WATCHLIST_CATEGORY,
            watchlistStatus = currentStatus,
            hazeState = homeHazeState,
            onSelectWatchlistCategory = { statusKey, label ->
                val isMove = !currentStatus.isNullOrBlank() && currentStatus != statusKey
                val toastMsg = if (isMove) {
                    context.getString(R.string.home_moved_to_status, label)
                } else {
                    context.getString(R.string.home_added_to_status, label)
                }
                viewModel.setWatchlistStatus(media, statusKey)
                snackbarController.show(toastMsg)
            },
            onRemoveFromWatchlist = {
                val previousStatus = currentStatus ?: "TO_BE_WATCHED"
                viewModel.removeFromWatchlist(media.id)
                snackbarController.show(
                    message = context.getString(R.string.home_removed_from_watchlist),
                    actionLabel = context.getString(R.string.action_undo),
                    durationMillis = 4000L
                ) {
                    viewModel.setWatchlistStatus(media, previousStatus)
                }
            },
            onPlaylistAction = { msg -> snackbarController.show(msg) },
            onDismiss = { watchlistSheetMedia = null }
        )
    }

    val homeOverlayHost = com.euthopiar.ui.components.rememberWindowSafeGlassOverlayHost()
    val availableUpdateRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
    val availableUpdateCurrentVersion = (updateState as? UpdateCheckState.UpdateAvailable)?.currentVersion.orEmpty()

    if (homeOverlayHost != null) {
        com.euthopiar.ui.components.RegisterInWindowGlassOverlay(
            host = homeOverlayHost,
            key = "home_update_info_dialog",
            visible = showUpdateDialog && availableUpdateRelease != null
        ) { hostHaze ->
            if (availableUpdateRelease != null) {
                UpdateInfoDialog(
                    release = availableUpdateRelease,
                    currentVersion = availableUpdateCurrentVersion,
                    downloadState = downloadState,
                    hazeState = hostHaze ?: homeHazeState,
                    onDismiss = { showUpdateDialog = false },
                    onDownloadAndInstall = { rel -> updateManager.downloadAndInstallUpdate(rel) },
                    onTriggerInstall = { file, fallbackUrl -> updateManager.triggerInstallApk(file, fallbackUrl) },
                    onSkipVersion = { version ->
                        updateManager.skipVersion(version)
                        showUpdateDialog = false
                    }
                )
            }
        }
        com.euthopiar.ui.components.RegisterInWindowGlassOverlay(
            host = homeOverlayHost,
            key = "home_donation_reminder_dialog",
            visible = showDonationDialog && !showUpdateDialog
        ) { hostHaze ->
            DonationReminderDialog(
                hazeState = hostHaze ?: homeHazeState,
                onDismiss = { showDonationDialog = false }
            )
        }
    } else {
        // Application Update Information Popup
        if (showUpdateDialog && availableUpdateRelease != null) {
            UpdateInfoDialog(
                release = availableUpdateRelease,
                currentVersion = availableUpdateCurrentVersion,
                downloadState = downloadState,
                hazeState = homeHazeState,
                onDismiss = { showUpdateDialog = false },
                onDownloadAndInstall = { rel -> updateManager.downloadAndInstallUpdate(rel) },
                onTriggerInstall = { file, fallbackUrl -> updateManager.triggerInstallApk(file, fallbackUrl) },
                onSkipVersion = { version ->
                    updateManager.skipVersion(version)
                    showUpdateDialog = false
                }
            )
        }

        // Home Donation Reminder Popup
        if (showDonationDialog && !showUpdateDialog) {
            DonationReminderDialog(
                hazeState = homeHazeState,
                onDismiss = { showDonationDialog = false }
            )
        }
    }
} // Close outer Box
} // Close CompositionLocalProvider
} // Close fun HomeScreen

internal fun isActiveSupporterForDonationReminder(
    entitlements: com.euthopiar.core.gifts.EntitlementSnapshot,
    grants: List<com.euthopiar.core.gifts.GiftGrantRecord>
): Boolean =
    entitlements.hasAllCosmeticsAccess ||
        grants.any {
            it.categoryEnum == com.euthopiar.core.gifts.GiftCategory.SUPPORTER &&
                it.statusEnum != com.euthopiar.core.gifts.GiftStatus.REVOKED
        }

internal fun shouldShowDonationReminder(
    lastPromptTimestampMs: Long,
    lastSavedVersion: String,
    currentVersion: String,
    nowMs: Long
): Boolean {
    val isNewInstallFirstContent = lastPromptTimestampMs == 0L
    val isPostAppUpdate = lastSavedVersion.isNotBlank() && lastSavedVersion != currentVersion
    val isCooldownExpired = lastPromptTimestampMs > 0L && (nowMs - lastPromptTimestampMs >= DonationConfig.COOLDOWN_MS)
    val isClockSkew = lastPromptTimestampMs > nowMs
    return isNewInstallFirstContent || isPostAppUpdate || isCooldownExpired || isClockSkew
}

/**
 * Deduplicates content cards sequentially from Top 10 all the way through the bottom catalog row
 * using canonical IDs and canonical type/title/year keys while dropping empty rows.
 */
internal fun deduplicateHomeCatalogRows(
    topTenItems: List<MediaItem>,
    rows: List<CatalogRow>
): List<CatalogRow> {
    if (rows.isEmpty()) return emptyList()

    val seenIds = HashSet<String>()
    val seenTitleKeys = HashSet<String>()

    fun canonicalIdKey(id: String): String =
        id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US)

    fun normalizeDedupeTitle(t: String): String =
        t.lowercase(java.util.Locale.US).filter { it.isLetterOrDigit() }

    fun canonicalTitleKey(item: MediaItem): String {
        val normTitle = normalizeDedupeTitle(item.title)
        if (normTitle.isEmpty()) return ""
        return if (item.year != null) {
            "${item.type.name}|$normTitle|${item.year}"
        } else {
            "${item.type.name}|$normTitle"
        }
    }

    for (item in topTenItems) {
        val idKey = canonicalIdKey(item.id)
        if (idKey.isNotEmpty()) seenIds.add(idKey)
        val titleKey = canonicalTitleKey(item)
        if (titleKey.isNotEmpty()) seenTitleKeys.add(titleKey)
    }

    return rows.mapNotNull { row ->
        val uniqueItems = row.items.filter { item ->
            val idKey = canonicalIdKey(item.id)
            val titleKey = canonicalTitleKey(item)
            val isDuplicate = (idKey.isNotEmpty() && idKey in seenIds) ||
                (titleKey.isNotEmpty() && titleKey in seenTitleKeys)
            if (!isDuplicate) {
                if (idKey.isNotEmpty()) seenIds.add(idKey)
                if (titleKey.isNotEmpty()) seenTitleKeys.add(titleKey)
                true
            } else {
                false
            }
        }
        if (uniqueItems.isEmpty()) null else row.copy(items = uniqueItems)
    }
}