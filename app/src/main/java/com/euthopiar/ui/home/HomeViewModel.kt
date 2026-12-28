package com.euthopiar.ui.home

import android.app.Application
import kotlin.coroutines.coroutineContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.transformations
import com.euthopiar.ui.util.TrimTransparentTransformation
import com.euthopiar.core.addons.CatalogMetadataMediator
import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.repository.ProviderRepository
import com.euthopiar.core.util.AppSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.repository.LibraryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

import com.euthopiar.ui.util.UserError
import com.euthopiar.ui.util.toUserError
import com.euthopiar.ui.theme.ItemRemovalVisualState
import com.euthopiar.ui.theme.QuietRecedeMotionTokens
import com.euthopiar.ui.theme.computeBatchExitStaggers
import com.euthopiar.ui.theme.computeClearAllExitStaggers
import kotlinx.coroutines.Job

enum class HomeFilterTab(
    val label: String,
    @androidx.annotation.StringRes val labelRes: Int
) {
    ALL("All", com.euthopiar.R.string.home_tab_all),
    MOVIES("Movies", com.euthopiar.R.string.home_tab_movies),
    TV_SHOWS("TV Shows", com.euthopiar.R.string.home_tab_tv_shows),
    ANIME("Anime", com.euthopiar.R.string.home_tab_anime),
    TRENDING("Trending", com.euthopiar.R.string.home_tab_trending)
}

sealed interface HomeUiState {
    object Loading : HomeUiState
    data class Success(
        val heroItems: List<MediaItem>,
        val catalogRows: List<CatalogRow>,
        val availableTabs: List<HomeFilterTab> = listOf(HomeFilterTab.ALL),
        val filteredRows: List<CatalogRow> = catalogRows,
        val rowsByTab: Map<HomeFilterTab, List<CatalogRow>> = emptyMap(),
        val heroItemsByTab: Map<HomeFilterTab, List<MediaItem>> = emptyMap()
    ) : HomeUiState
    data class Error(
        val error: UserError = UserError.Unknown,
        val message: String = ""
    ) : HomeUiState
}

class HomeViewModel(
    application: Application,
    private val repository: ProviderRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, ProviderRepository.Default)

    private val libraryRepository = LibraryRepository.getInstance(application)
    private val topTenRepository = com.euthopiar.data.repository.TopTenRepository.getInstance(application)
    private val preferencesRepository = com.euthopiar.data.preferences.PreferencesRepository.getInstance(application)
    private val _pendingRemovalContinueWatchingIds = MutableStateFlow<Set<String>>(emptySet())
    private val _pendingClearContinueWatching = MutableStateFlow(false)
    private val _continueWatchingRemovalStates = MutableStateFlow<Map<String, ItemRemovalVisualState>>(emptyMap())
    val continueWatchingRemovalStates: StateFlow<Map<String, ItemRemovalVisualState>> = _continueWatchingRemovalStates.asStateFlow()

    private val _isContinueWatchingClearing = MutableStateFlow(false)
    val isContinueWatchingClearing: StateFlow<Boolean> = _isContinueWatchingClearing.asStateFlow()

    private val _isContinueWatchingShelfCollapsed = MutableStateFlow(false)
    val isContinueWatchingShelfCollapsed: StateFlow<Boolean> = _isContinueWatchingShelfCollapsed.asStateFlow()

    private val _keepContinueWatchingShelfAlive = MutableStateFlow(false)
    val keepContinueWatchingShelfAlive: StateFlow<Boolean> = _keepContinueWatchingShelfAlive.asStateFlow()

    private var removalTxCounter = 0L
    private val continueWatchingMutationMutex = Mutex()

    val top10Style: StateFlow<com.euthopiar.data.preferences.Top10Style> = preferencesRepository.top10Style
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.euthopiar.data.preferences.Top10Style.PosterTinted)

    val sectionLabelStyle: StateFlow<com.euthopiar.data.preferences.SectionLabelStyle> = preferencesRepository.sectionLabelStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.euthopiar.data.preferences.SectionLabelStyle.AccentBar)

    val longPressStyle: StateFlow<com.euthopiar.ui.longpress.LongPressSheetStyle> = preferencesRepository.longPressStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.euthopiar.ui.longpress.LongPressSheetStyle.GLASS_MENU)

    val mediaReactions: StateFlow<Map<String, String>> = preferencesRepository.mediaReactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun setMediaReaction(mediaId: String, reaction: com.euthopiar.ui.longpress.UserReaction) {
        viewModelScope.launch {
            preferencesRepository.setMediaReaction(mediaId, if (reaction == com.euthopiar.ui.longpress.UserReaction.NONE) null else reaction.id)
        }
    }

    private val _selectedTab = MutableStateFlow(HomeFilterTab.ALL)
    val selectedTab: StateFlow<HomeFilterTab> = _selectedTab.asStateFlow()

    private var activeRegionPresetsList: List<com.euthopiar.core.model.ContentRegionPreset> =
        listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)
    val activeRegionPresets: List<com.euthopiar.core.model.ContentRegionPreset>
        get() = activeRegionPresetsList

    private val _availableStreamingProviders = MutableStateFlow(
        com.euthopiar.core.model.StreamingProvider.forPresets(activeRegionPresetsList)
    )
    val availableStreamingProviders: StateFlow<List<com.euthopiar.core.model.StreamingProvider>> =
        _availableStreamingProviders.asStateFlow()

    private val _selectedStreamingProvider = MutableStateFlow(com.euthopiar.core.model.StreamingProvider.ALL)
    val selectedStreamingProvider: StateFlow<com.euthopiar.core.model.StreamingProvider> =
        _selectedStreamingProvider.asStateFlow()

    private val _isProviderLoading = MutableStateFlow(false)
    val isProviderLoading: StateFlow<Boolean> = _isProviderLoading.asStateFlow()

    private var providerCatalogRows: List<CatalogRow> = emptyList()
    private var providerHeroItems: List<MediaItem> = emptyList()
    private var providerLoadJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val universalTopTen: StateFlow<List<MediaItem>> =
        combine(_selectedTab, preferencesRepository.contentRegionPresets) { tab, presets ->
            tab to presets
        }.flatMapLatest { (tab, presets) ->
            when (tab) {
                HomeFilterTab.TRENDING -> flow {
                    val isGlobal = presets == listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)
                    val trendingAll = if (isGlobal) {
                        runCatching {
                            com.euthopiar.core.util.TmdbBridge.fetchTrendingAll(timeWindow = "day")
                        }.getOrDefault(emptyList()).filter { isTopTenSafe(it) }
                    } else {
                        emptyList()
                    }
                    if (trendingAll.isNotEmpty()) {
                        emit(trendingAll)
                    } else {
                        topTenRepository.observeTopTen(MediaType.MOVIE, presets = presets)
                            .collect { emit(it) }
                    }
                }
                HomeFilterTab.TV_SHOWS -> topTenRepository.observeTopTen(
                    MediaType.TV_SERIES,
                    presets = presets
                ).map { items -> items.filter { isTopTenSafe(it) } }
                HomeFilterTab.ANIME -> topTenRepository.observeTopTen(
                    MediaType.ANIME,
                    presets = presets
                ).map { items -> items.filter { isTopTenSafe(it) } }
                else -> topTenRepository.observeTopTen(
                    MediaType.MOVIE,
                    presets = presets
                )
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val watchlistItems: StateFlow<List<MediaItem>> =
        libraryRepository.watchlist
            .map { list ->
                list.map { entity ->
                    val type = try {
                        com.euthopiar.core.model.MediaType.valueOf(entity.mediaType)
                    } catch (_: Exception) {
                        com.euthopiar.core.model.MediaType.MOVIE
                    }
                    MediaItem(
                        id = entity.mediaId,
                        title = entity.title,
                        url = "",
                        posterUrl = entity.posterUrl,
                        backdropUrl = entity.backdropUrl,
                        type = type,
                        rating = entity.rating?.toString(),
                        year = entity.year
                    )
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                emptyList()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val continueWatching: StateFlow<List<PlaybackHistoryEntity>> =
        combine(
            libraryRepository.continueWatching,
            _pendingRemovalContinueWatchingIds,
            _pendingClearContinueWatching
        ) { items, pendingIds, pendingClear ->
            if (pendingClear) {
                emptyList()
            } else {
                items
                    .filter { it.id !in pendingIds }
                    .distinctBy { it.mediaId }
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val bookmarkedIds: StateFlow<Set<String>> =
        libraryRepository.watchlist
            .map { list -> list.map { it.mediaId }.toSet() }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                emptySet()
            )

    val playbackHistoryMap: StateFlow<Map<String, PlaybackHistoryEntity>> =
        combine(
            continueWatching,
            libraryRepository.history
        ) { cwList, histList ->
            val map = mutableMapOf<String, PlaybackHistoryEntity>()
            histList.forEach { item ->
                map.putIfAbsent(item.mediaId, item)
            }
            cwList.forEach { item ->
                map.putIfAbsent(item.mediaId, item)
            }
            map
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyMap()
        )

    val watchlistStatusMap: StateFlow<Map<String, String>> =
        libraryRepository.watchlist
            .map { list -> list.associate { it.mediaId to it.status } }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                emptyMap()
            )

    fun toggleBookmark(item: MediaItem) {
        viewModelScope.launch {
            libraryRepository.toggleWatchlist(item)
        }
    }

    fun setWatchlistStatus(item: MediaItem, status: String) {
        viewModelScope.launch {
            if (status == "REMOVE") {
                libraryRepository.removeFromWatchlist(item.id)
            } else {
                libraryRepository.setWatchlistStatus(item, status)
            }
        }
    }

    fun removeFromWatchlist(mediaId: String) {
        viewModelScope.launch {
            libraryRepository.removeFromWatchlist(mediaId)
        }
    }

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var rawCatalogRows: List<CatalogRow> = emptyList()
    private var rawHeroItems: List<MediaItem> = emptyList()
    private var rawHeroItemsByTab: Map<HomeFilterTab, List<MediaItem>> = emptyMap()
    private var computedTabs: List<HomeFilterTab> = listOf(HomeFilterTab.ALL)
    private var savedProviderRestored: Boolean = false
    private var animeCatalogRows: List<CatalogRow> = emptyList()
    private var lastHeroSeed: Long = 0L
    private val resolvedHeroLogoCache = mutableMapOf<String, String>()
    private var animeLoadJob: kotlinx.coroutines.Job? = null
    private val _isAnimeLoading = MutableStateFlow(false)
    val isAnimeLoading: StateFlow<Boolean> = _isAnimeLoading.asStateFlow()

    private fun isTopTenSafe(item: MediaItem): Boolean {
        if ((item.episodeCount ?: 0) > MAX_HERO_EPISODE_COUNT) return false
        if (item.genres.any { it.equals("Soap", ignoreCase = true) }) return false
        if (item.type == MediaType.TV_SERIES &&
            com.euthopiar.core.util.TmdbBridge.isIndianTvSerial(item)
        ) return false
        return true
    }

    private fun deduplicateCatalogRows(rows: List<CatalogRow>): List<CatalogRow> =
        deduplicateHomeRowHeaders(rows)

    private fun buildHeroMap(
        tabs: List<HomeFilterTab>,
        rowsMap: Map<HomeFilterTab, List<CatalogRow>>,
        allHeroes: List<MediaItem> = rawHeroItems
    ): Map<HomeFilterTab, List<MediaItem>> {
        val topTenFallback = universalTopTen.value
        return tabs.associateWith { tab ->
            val baseList = if (tab == HomeFilterTab.ALL && allHeroes.isNotEmpty()) {
                allHeroes.filter { isHeroEligible(it) }.takeIf { it.isNotEmpty() }
                    ?: buildHeroItemsForTab(tab, rowsMap[tab].orEmpty(), topTenFallback, lastHeroSeed)
            } else {
                buildHeroItemsForTab(tab, rowsMap[tab].orEmpty(), topTenFallback, lastHeroSeed)
            }
            baseList.map { item ->
                if (!item.logoUrl.isNullOrBlank()) {
                    item
                } else {
                    val backfilled = resolvedHeroLogoCache[item.id]
                    if (!backfilled.isNullOrBlank()) item.copy(logoUrl = backfilled) else item
                }
            }
        }
    }

    fun selectTab(tab: HomeFilterTab) {
        _selectedTab.value = tab
        updateSuccessState()
        if (tab == HomeFilterTab.ANIME && animeCatalogRows.isEmpty()) {
            loadAnimeCatalogIfNeeded()
        }
    }

    private fun loadAnimeCatalogIfNeeded() {
        if (_isAnimeLoading.value) return
        animeLoadJob?.cancel()
        animeLoadJob = viewModelScope.launch {
            _isAnimeLoading.value = true
            try {
                val fetched = repository.getAnimeCatalog()
                if (fetched.isNotEmpty()) {
                    animeCatalogRows = deduplicateCatalogRows(fetched)
                    updateSuccessState()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w("HomeViewModel", "Failed to load anime catalog: ${e.message}")
            } finally {
                _isAnimeLoading.value = false
            }
        }
    }

    private fun activeSourceRows(): List<CatalogRow> =
        if (_selectedStreamingProvider.value != com.euthopiar.core.model.StreamingProvider.ALL && providerCatalogRows.isNotEmpty()) {
            providerCatalogRows
        } else {
            rawCatalogRows
        }

    private fun activeSourceHeroes(): List<MediaItem> =
        if (_selectedStreamingProvider.value != com.euthopiar.core.model.StreamingProvider.ALL && providerHeroItems.isNotEmpty()) {
            providerHeroItems
        } else {
            rawHeroItems
        }

    fun selectStreamingProvider(
        provider: com.euthopiar.core.model.StreamingProvider,
        persist: Boolean = true,
        onError: ((String) -> Unit)? = null
    ) {
        if (provider == _selectedStreamingProvider.value &&
            (provider == com.euthopiar.core.model.StreamingProvider.ALL || providerCatalogRows.isNotEmpty())
        ) {
            return
        }
        providerLoadJob?.cancel()
        heroLogoBackfillJob?.cancel()

        if (provider == com.euthopiar.core.model.StreamingProvider.ALL) {
            _selectedStreamingProvider.value = com.euthopiar.core.model.StreamingProvider.ALL
            _isProviderLoading.value = false
            providerCatalogRows = emptyList()
            providerHeroItems = emptyList()
            if (persist) {
                viewModelScope.launch {
                    runCatching { preferencesRepository.setSelectedStreamingProviderId(provider.id) }
                }
            }
            computedTabs = computeHomeTabs(rawCatalogRows)
            if (_selectedTab.value !in computedTabs) _selectedTab.value = HomeFilterTab.ALL
            updateSuccessState()
            return
        }

        // Atomic commit: keep current feed and logo visible while new provider rows load.
        _isProviderLoading.value = true
        val targetPresets = activeRegionPresetsList
        providerLoadJob = viewModelScope.launch {
            try {
                val rows = com.euthopiar.core.util.TmdbHomeDiscoveryClient.fetchProviderHomeRows(
                    provider = provider,
                    presets = targetPresets
                )
                if (activeRegionPresetsList != targetPresets) return@launch
                if (rows.isEmpty()) {
                    _isProviderLoading.value = false
                    if (rawCatalogRows.isNotEmpty() && _uiState.value !is HomeUiState.Success) {
                        _selectedStreamingProvider.value = com.euthopiar.core.model.StreamingProvider.ALL
                        computedTabs = computeHomeTabs(rawCatalogRows)
                        updateSuccessState()
                    }
                    onError?.invoke("Couldn't load ${provider.displayName} right now")
                    return@launch
                }

                val dedupedRows = deduplicateCatalogRows(rows).map { row ->
                    row.copy(items = row.items.map { hydrateCachedLogo(it) })
                }

                val heroCandidates = dedupedRows
                    .flatMap { it.items }
                    .distinctBy { it.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US) }
                    .filter { isHeroEligible(it) }
                    .take(12)

                val skipRemoteLogos = com.euthopiar.core.util.TmdbBridge.isQuotaLimited() ||
                    _uiState.value !is HomeUiState.Success
                val resolvedCandidates = if (skipRemoteLogos) {
                    heroCandidates.sortedByDescending { !it.logoUrl.isNullOrBlank() }.take(6)
                } else {
                    val alreadyHasLogo = heroCandidates.filter { !it.logoUrl.isNullOrBlank() }
                    val needsLogo = heroCandidates.filter { it.logoUrl.isNullOrBlank() }.take((6 - alreadyHasLogo.size).coerceAtLeast(0))
                    val fetchedMissing = coroutineScope {
                        needsLogo.map { item ->
                            async(Dispatchers.IO) {
                                try {
                                    withTimeoutOrNull(1800L) {
                                        repository.resolveHeroItem(item)
                                    } ?: item
                                } catch (_: Throwable) {
                                    item
                                }
                            }
                        }.awaitAll()
                    }
                    alreadyHasLogo + fetchedMissing
                }

                if (activeRegionPresetsList != targetPresets) return@launch

                val withLogos = resolvedCandidates.filter { !it.logoUrl.isNullOrBlank() }
                val finalHeroes = if (withLogos.size >= 4) {
                    withLogos.take(6)
                } else {
                    (withLogos + resolvedCandidates.filter { it.logoUrl.isNullOrBlank() }).take(6)
                }
                val newLogosById = finalHeroes
                    .mapNotNull { h -> h.logoUrl?.takeIf { it.isNotBlank() }?.let { h.id to it } }
                    .toMap()
                resolvedHeroLogoCache.putAll(newLogosById)

                providerCatalogRows = dedupedRows.map { row ->
                    row.copy(items = row.items.map { item ->
                        val resolved = newLogosById[item.id]
                        if (item.logoUrl.isNullOrBlank() && !resolved.isNullOrBlank()) {
                            item.copy(logoUrl = resolved)
                        } else {
                            item
                        }
                    })
                }
                providerHeroItems = finalHeroes
                _selectedStreamingProvider.value = provider
                if (persist) {
                    viewModelScope.launch {
                        runCatching { preferencesRepository.setSelectedStreamingProviderId(provider.id) }
                    }
                }
                computedTabs = computeHomeTabs(providerCatalogRows)
                if (_selectedTab.value !in computedTabs) _selectedTab.value = HomeFilterTab.ALL
                _isProviderLoading.value = false
                updateSuccessState()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("HomeViewModel", "Failed to load provider ${provider.id}: ${e.message}")
                if (activeRegionPresetsList == targetPresets) {
                    _isProviderLoading.value = false
                    onError?.invoke("Couldn't load ${provider.displayName} right now")
                }
            }
        }
    }

    private fun hydrateCachedLogo(item: MediaItem): MediaItem {
        if (!item.logoUrl.isNullOrBlank()) return item
        val isTv = item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME
        val cachedLogo = resolvedHeroLogoCache[item.id]
            ?: com.euthopiar.core.util.TmdbBridge.getCachedLogo(item.id, isTv)
            ?: CatalogMetadataMediator.getCachedLogoUrl(item.id)
        return if (!cachedLogo.isNullOrBlank()) item.copy(logoUrl = cachedLogo) else item
    }

    fun canOpenRailSubPage(rowTitle: String): Boolean =
        com.euthopiar.core.util.TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow(
            rowTitle = rowTitle,
            provider = _selectedStreamingProvider.value,
            presets = activeRegionPresetsList
        ) != null

    private fun updateSuccessState() {
        val sourceRows = activeSourceRows()
        if (sourceRows.isEmpty()) return
        val sourceHeroes = activeSourceHeroes()
        val rowsMap = computedTabs.associateWith { tab -> filterRowsForTab(tab, sourceRows) }
        val heroMap = buildHeroMap(computedTabs, rowsMap, sourceHeroes)
        rawHeroItemsByTab = heroMap
        val currentTab = _selectedTab.value
        val filtered = rowsMap[currentTab] ?: filterRowsForTab(currentTab, sourceRows)
        val activeHeroes = heroMap[currentTab]?.takeIf { it.isNotEmpty() } ?: sourceHeroes
        _uiState.value = HomeUiState.Success(
            heroItems = activeHeroes,
            catalogRows = sourceRows,
            availableTabs = computedTabs,
            filteredRows = filtered,
            rowsByTab = rowsMap,
            heroItemsByTab = heroMap
        )
    }

    private fun filterRowsForTab(tab: HomeFilterTab, rows: List<CatalogRow>): List<CatalogRow> {
        return when (tab) {
            HomeFilterTab.ALL -> rows
            HomeFilterTab.TRENDING -> {
                val trendingRows = rows.filter { row ->
                    val t = row.title.lowercase()
                    val eb = row.eyebrow?.lowercase().orEmpty()
                    t.contains("trend") || t.contains("popular") || t.contains("featured") || t.contains("top") ||
                        eb == "trending" || eb == "spotlight"
                }
                if (trendingRows.isNotEmpty()) trendingRows else rows.take(2)
            }
            HomeFilterTab.MOVIES -> {
                val filtered = rows.mapNotNull { row ->
                    val matching = row.items.filter { classifyItem(it, row.title) == HomeFilterTab.MOVIES }
                    if (matching.isNotEmpty()) row.copy(items = matching) else null
                }
                if (filtered.isNotEmpty()) filtered else rows
            }
            HomeFilterTab.TV_SHOWS -> {
                val filtered = rows.mapNotNull { row ->
                    val matching = row.items.filter { classifyItem(it, row.title) == HomeFilterTab.TV_SHOWS }
                    if (matching.isNotEmpty()) row.copy(items = matching) else null
                }
                if (filtered.isNotEmpty()) filtered else rows
            }
            HomeFilterTab.ANIME -> {
                val existingAnimeRows = rows.mapNotNull { row ->
                    val matching = row.items.filter { classifyItem(it, row.title) == HomeFilterTab.ANIME }
                    if (matching.isNotEmpty()) row.copy(items = matching) else null
                }
                if (_selectedStreamingProvider.value != com.euthopiar.core.model.StreamingProvider.ALL) {
                    val merged = deduplicateCatalogRows(existingAnimeRows)
                    if (merged.isNotEmpty()) merged else animeCatalogRows
                } else {
                    deduplicateCatalogRows(animeCatalogRows + existingAnimeRows)
                }
            }
        }
    }

    private fun classifyItem(item: MediaItem, rowTitle: String): HomeFilterTab =
        classifyCatalogItem(item, rowTitle)

    init {
        com.euthopiar.core.util.TmdbHomeDiscoveryClient.initDiskCache(getApplication<Application>().cacheDir)
        viewModelScope.launch {
            preferencesRepository.contentRegionPresets
                .distinctUntilChanged()
                .collect { presets ->
                    activeRegionPresetsList = presets
                    providerLoadJob?.cancel()
                    _isProviderLoading.value = false
                    val providers = com.euthopiar.core.model.StreamingProvider.forPresets(presets)
                    _availableStreamingProviders.value = providers
                    if (!savedProviderRestored) {
                        savedProviderRestored = true
                        val savedId = runCatching {
                            preferencesRepository.selectedStreamingProviderId.first()
                        }.getOrNull().orEmpty()
                        val savedProvider = providers.firstOrNull { it.id == savedId }
                        if (savedProvider != null && savedProvider != com.euthopiar.core.model.StreamingProvider.ALL) {
                            _selectedStreamingProvider.value = savedProvider
                            com.euthopiar.core.util.TmdbBridge.activeRegionPresets = presets
                            com.euthopiar.core.addons.CatalogMetadataMediator.updateLocaleAndRegion(
                                appLanguageTag = com.euthopiar.data.preferences.AppLocaleManager.readSavedTagSync(getApplication()),
                                regionPresets = presets
                            )
                            loadCatalog()
                            selectStreamingProvider(savedProvider, persist = false)
                            return@collect
                        }
                    }
                    if (_selectedStreamingProvider.value !in providers) {
                        _selectedStreamingProvider.value = com.euthopiar.core.model.StreamingProvider.ALL
                        providerCatalogRows = emptyList()
                        providerHeroItems = emptyList()
                        runCatching { preferencesRepository.setSelectedStreamingProviderId("all") }
                    }
                    com.euthopiar.core.util.TmdbBridge.activeRegionPresets = presets
                    com.euthopiar.core.addons.CatalogMetadataMediator.updateLocaleAndRegion(
                        appLanguageTag = com.euthopiar.data.preferences.AppLocaleManager.readSavedTagSync(getApplication()),
                        regionPresets = presets
                    )
                    loadCatalog()
                }
        }
        viewModelScope.launch {
            var lastRealPluginName: String? = null
            repository.activePlugin.collect { plugin ->
                val pluginName = plugin.name.trim()
                if (pluginName.isNotBlank() && !pluginName.equals("No Provider", ignoreCase = true)) {
                    if (lastRealPluginName != null && lastRealPluginName != pluginName) {
                        _selectedTab.value = HomeFilterTab.ALL
                    }
                    lastRealPluginName = pluginName
                }
            }
        }
    }

    fun removeFromContinueWatching(id: String) {
        viewModelScope.launch {
            libraryRepository.dismissFromContinueWatching(id)
        }
    }

    fun clearContinueWatching() {
        viewModelScope.launch {
            libraryRepository.clearContinueWatching(null)
        }
    }

    fun removeFromContinueWatchingWithUndo(
        id: String,
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        _pendingRemovalContinueWatchingIds.update { it + id }
        var affectedIds: List<String> = emptyList()
        var undoRequestedBeforeCommit = false
        val dismissJob = viewModelScope.launch {
            continueWatchingMutationMutex.withLock {
                if (!undoRequestedBeforeCommit) {
                    affectedIds = libraryRepository.dismissFromContinueWatching(id)
                }
            }
            _pendingRemovalContinueWatchingIds.update { it - id }
        }
        onUndoAvailable {
            viewModelScope.launch {
                continueWatchingMutationMutex.withLock {
                    undoRequestedBeforeCommit = true
                    if (affectedIds.isNotEmpty()) {
                        libraryRepository.undismissContinueWatchingIds(affectedIds)
                    }
                }
                dismissJob.join()
                _pendingRemovalContinueWatchingIds.update { it - id }
            }
        }
    }

    fun clearContinueWatchingWithUndo(
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        _pendingClearContinueWatching.value = true
        var affectedIds: List<String> = emptyList()
        var undoRequestedBeforeCommit = false
        val clearJob = viewModelScope.launch {
            continueWatchingMutationMutex.withLock {
                if (!undoRequestedBeforeCommit) {
                    affectedIds = libraryRepository.clearContinueWatching(null)
                }
            }
            _pendingClearContinueWatching.value = false
        }
        onUndoAvailable {
            viewModelScope.launch {
                continueWatchingMutationMutex.withLock {
                    undoRequestedBeforeCommit = true
                    if (affectedIds.isNotEmpty()) {
                        libraryRepository.undismissContinueWatchingIds(affectedIds)
                    }
                }
                clearJob.join()
                _pendingClearContinueWatching.value = false
            }
        }
    }

    fun requestRemoveFromContinueWatchingWithUndo(
        id: String,
        reduceMotion: Boolean = false,
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        val currentList = continueWatching.value
        val activeRemaining = currentList.count {
            it.id != id && _continueWatchingRemovalStates.value[it.id] !is ItemRemovalVisualState.Exiting
        }
        val isLastRemaining = activeRemaining == 0
        val txId = ++removalTxCounter
        val handoffDelay = if (reduceMotion) 0L else QuietRecedeMotionTokens.DialogHandoffMs

        if (isLastRemaining) {
            _isContinueWatchingClearing.value = true
            _keepContinueWatchingShelfAlive.value = true
            _isContinueWatchingShelfCollapsed.value = false
            _continueWatchingRemovalStates.update { it + (id to ItemRemovalVisualState.Exiting(txId, 0L)) }

            var affectedIds: List<String> = emptyList()
            var undoRequested = false
            lateinit var coordinatorJob: Job

            val undoAction: () -> Unit = {
                undoRequested = true
                coordinatorJob.cancel()
                val restoreTxId = ++removalTxCounter
                _isContinueWatchingClearing.value = false
                _isContinueWatchingShelfCollapsed.value = false
                _keepContinueWatchingShelfAlive.value = false
                _continueWatchingRemovalStates.update { it + (id to ItemRemovalVisualState.Restoring(restoreTxId, 0L)) }
                _pendingRemovalContinueWatchingIds.update { it - id }
                viewModelScope.launch {
                    continueWatchingMutationMutex.withLock {
                        if (affectedIds.isNotEmpty()) {
                            libraryRepository.undismissContinueWatchingIds(affectedIds)
                        }
                    }
                    delay(QuietRecedeMotionTokens.RestoreCleanupDelayMs)
                    _continueWatchingRemovalStates.update { state ->
                        state.filterValues { (it as? ItemRemovalVisualState.Restoring)?.transactionId != restoreTxId }
                    }
                }
            }

            coordinatorJob = viewModelScope.launch {
                val collapseDelay = handoffDelay + if (reduceMotion) {
                    QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong()
                } else {
                    QuietRecedeMotionTokens.ClearAllCollapseDelayMs
                }
                delay(collapseDelay)
                _isContinueWatchingShelfCollapsed.value = true

                val undoBeatOffset = if (reduceMotion) 0L else 20L
                if (undoBeatOffset > 0L) delay(undoBeatOffset)
                onUndoAvailable(undoAction)

                val settleDelay = if (reduceMotion) QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong() else 240L
                delay(settleDelay)
                _pendingRemovalContinueWatchingIds.update { it + id }
                _continueWatchingRemovalStates.update { state ->
                    state.filterValues { (it as? ItemRemovalVisualState.Exiting)?.transactionId != txId }
                }
                _isContinueWatchingClearing.value = false
                _keepContinueWatchingShelfAlive.value = false
                _isContinueWatchingShelfCollapsed.value = false

                continueWatchingMutationMutex.withLock {
                    if (!undoRequested) {
                        affectedIds = withContext(NonCancellable) {
                            libraryRepository.dismissFromContinueWatching(id)
                        }
                    }
                }
                _pendingRemovalContinueWatchingIds.update { it - id }
            }
            return
        }

        _continueWatchingRemovalStates.update { it + (id to ItemRemovalVisualState.Exiting(txId, 0L)) }
        var affectedIds: List<String> = emptyList()
        var undoRequested = false
        lateinit var exitJob: Job

        val undoAction: () -> Unit = {
            undoRequested = true
            exitJob.cancel()
            val restoreTxId = ++removalTxCounter
            _continueWatchingRemovalStates.update { it + (id to ItemRemovalVisualState.Restoring(restoreTxId, 0L)) }
            _pendingRemovalContinueWatchingIds.update { it - id }
            viewModelScope.launch {
                continueWatchingMutationMutex.withLock {
                    if (affectedIds.isNotEmpty()) {
                        libraryRepository.undismissContinueWatchingIds(affectedIds)
                    }
                }
                delay(QuietRecedeMotionTokens.RestoreCleanupDelayMs)
                _continueWatchingRemovalStates.update { state ->
                    state.filterValues { (it as? ItemRemovalVisualState.Restoring)?.transactionId != restoreTxId }
                }
            }
        }

        val commitDelay = if (reduceMotion) {
            QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong()
        } else {
            handoffDelay + QuietRecedeMotionTokens.ReflowCommitOffsetMs
        }
        exitJob = viewModelScope.launch {
            delay(commitDelay)
            _pendingRemovalContinueWatchingIds.update { it + id }
            _continueWatchingRemovalStates.update { state ->
                state.filterValues { (it as? ItemRemovalVisualState.Exiting)?.transactionId != txId }
            }
            continueWatchingMutationMutex.withLock {
                if (!undoRequested) {
                    affectedIds = withContext(NonCancellable) {
                        libraryRepository.dismissFromContinueWatching(id)
                    }
                }
            }
            _pendingRemovalContinueWatchingIds.update { it - id }
            onUndoAvailable(undoAction)
        }
    }

    fun requestClearContinueWatchingWithUndo(
        visibleIdsInOrder: List<String> = emptyList(),
        reduceMotion: Boolean = false,
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        val currentItems = continueWatching.value
        if (currentItems.isEmpty()) return

        val txId = ++removalTxCounter
        val allIds = currentItems.map { it.id }
        val staggers = if (reduceMotion) {
            allIds.associateWith { 0L }
        } else {
            computeClearAllExitStaggers(allIds, visibleIdsInOrder)
        }
        val handoffDelay = if (reduceMotion) 0L else QuietRecedeMotionTokens.DialogHandoffMs

        _isContinueWatchingClearing.value = true
        _keepContinueWatchingShelfAlive.value = true
        _isContinueWatchingShelfCollapsed.value = false
        _continueWatchingRemovalStates.update { state ->
            state + allIds.associateWith { ItemRemovalVisualState.Exiting(txId, staggers[it] ?: 0L) }
        }

        var affectedIds: List<String> = emptyList()
        var undoRequested = false
        lateinit var coordinatorJob: Job

        val undoAction: () -> Unit = {
            undoRequested = true
            coordinatorJob.cancel()
            val restoreTxId = ++removalTxCounter
            val restoreStaggers = if (reduceMotion) {
                allIds.associateWith { 0L }
            } else {
                computeBatchExitStaggers(allIds.toSet(), visibleIdsInOrder, perItemCapMs = 16L, totalBudgetMs = 48L)
            }
            _isContinueWatchingClearing.value = false
            _isContinueWatchingShelfCollapsed.value = false
            _keepContinueWatchingShelfAlive.value = false
            _continueWatchingRemovalStates.update { state ->
                state + allIds.associateWith { ItemRemovalVisualState.Restoring(restoreTxId, restoreStaggers[it] ?: 0L) }
            }
            _pendingClearContinueWatching.value = false
            viewModelScope.launch {
                continueWatchingMutationMutex.withLock {
                    if (affectedIds.isNotEmpty()) {
                        libraryRepository.undismissContinueWatchingIds(affectedIds)
                    }
                }
                delay(QuietRecedeMotionTokens.RestoreCleanupDelayMs + 48L)
                _continueWatchingRemovalStates.update { state ->
                    state.filterValues { (it as? ItemRemovalVisualState.Restoring)?.transactionId != restoreTxId }
                }
            }
        }

        coordinatorJob = viewModelScope.launch {
            val collapseDelay = handoffDelay + if (reduceMotion) {
                QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong()
            } else {
                QuietRecedeMotionTokens.ClearAllCollapseDelayMs
            }
            delay(collapseDelay)
            _isContinueWatchingShelfCollapsed.value = true

            if (!reduceMotion) delay(70L)
            onUndoAvailable(undoAction)

            val settleDelay = if (reduceMotion) QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong() else 240L
            delay(settleDelay)
            _pendingClearContinueWatching.value = true
            _continueWatchingRemovalStates.update { state ->
                state.filterValues { (it as? ItemRemovalVisualState.Exiting)?.transactionId != txId }
            }
            _isContinueWatchingClearing.value = false
            _keepContinueWatchingShelfAlive.value = false
            _isContinueWatchingShelfCollapsed.value = false

            continueWatchingMutationMutex.withLock {
                if (!undoRequested) {
                    affectedIds = withContext(NonCancellable) {
                        libraryRepository.clearContinueWatching(null)
                    }
                }
            }
            _pendingClearContinueWatching.value = false
        }
    }

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refreshCatalog() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                providerLoadJob?.cancel()
                animeCatalogRows = emptyList()
                com.euthopiar.core.util.TmdbBridge.clearHomeCatalogCache()
                com.euthopiar.core.util.TmdbHomeDiscoveryClient.clearAllCaches()
                com.euthopiar.core.util.CatalogV2Client.clearAllCaches()
                AppSessionManager.increment()
                val activeProv = _selectedStreamingProvider.value
                fetchCatalog(
                    isPullToRefresh = true,
                    emitUiState = activeProv == com.euthopiar.core.model.StreamingProvider.ALL
                )
                if (activeProv != com.euthopiar.core.model.StreamingProvider.ALL) {
                    val refreshedRows = com.euthopiar.core.util.TmdbHomeDiscoveryClient.fetchProviderHomeRows(
                        provider = activeProv,
                        presets = activeRegionPresetsList
                    )
                    if (refreshedRows.isNotEmpty()) {
                        providerCatalogRows = deduplicateCatalogRows(refreshedRows).map { r ->
                            r.copy(items = r.items.map { hydrateCachedLogo(it) })
                        }
                        providerHeroItems = providerCatalogRows
                            .flatMap { it.items }
                            .distinctBy { it.id }
                            .filter { isHeroEligible(it) }
                            .take(6)
                        computedTabs = computeHomeTabs(providerCatalogRows)
                    } else {
                        _selectedStreamingProvider.value = com.euthopiar.core.model.StreamingProvider.ALL
                        providerCatalogRows = emptyList()
                        providerHeroItems = emptyList()
                        computedTabs = computeHomeTabs(rawCatalogRows)
                    }
                    updateSuccessState()
                }
                if (_selectedTab.value == HomeFilterTab.ANIME &&
                    _selectedStreamingProvider.value == com.euthopiar.core.model.StreamingProvider.ALL
                ) {
                    loadAnimeCatalogIfNeeded()
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private var loadCatalogJob: kotlinx.coroutines.Job? = null
    private var heroLogoBackfillJob: kotlinx.coroutines.Job? = null

    fun retryFromIgnition() {
        com.euthopiar.core.util.CatalogV2Client.clearBackoff()
        com.euthopiar.core.util.TmdbBridge.clearStaticCatalogBackoff()
        val activeProv = _selectedStreamingProvider.value
        if (rawCatalogRows.isEmpty() || _uiState.value is HomeUiState.Error) {
            loadCatalog()
        }
        if (activeProv != com.euthopiar.core.model.StreamingProvider.ALL && providerCatalogRows.isEmpty()) {
            selectStreamingProvider(activeProv, persist = false)
        }
    }

    fun loadCatalog() {
        heroLogoBackfillJob?.cancel()
        val prevJob = loadCatalogJob
        loadCatalogJob = viewModelScope.launch {
            prevJob?.cancelAndJoin()
            fetchCatalog(isPullToRefresh = false)
        }
    }

    private var progressiveOffset: Int = 0
    private var hasMoreRails: Boolean = true
    private val _isProgressiveLoading = MutableStateFlow(false)
    val isProgressiveLoading: StateFlow<Boolean> = _isProgressiveLoading.asStateFlow()

    fun loadMoreRails() {
        if (_isProgressiveLoading.value || !hasMoreRails ||
            _selectedStreamingProvider.value != com.euthopiar.core.model.StreamingProvider.ALL
        ) return
        viewModelScope.launch {
            _isProgressiveLoading.value = true
            try {
                val limit = 4
                val newRails = repository.getProgressiveHomeRails(progressiveOffset, limit)
                if (newRails.isNotEmpty()) {
                    progressiveOffset += limit
                    rawCatalogRows = deduplicateCatalogRows(rawCatalogRows + newRails)
                    updateSuccessState()
                } else {
                    hasMoreRails = false
                }
            } catch (e: Exception) {
                android.util.Log.w("HomeViewModel", "Failed to load progressive rails: ${e.message}")
            } finally {
                _isProgressiveLoading.value = false
            }
        }
    }

    private suspend fun fetchCatalog(
        isPullToRefresh: Boolean,
        emitUiState: Boolean = true
    ) {
        if (!isPullToRefresh && rawCatalogRows.isEmpty()) {
            _uiState.value = HomeUiState.Loading
        }
        progressiveOffset = if (com.euthopiar.core.util.TmdbBridge.activeRegionPresets == listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)) {
            com.euthopiar.core.util.TmdbBridge.INITIAL_PROGRESSIVE_RAIL_COUNT
        } else {
            0
        }
        hasMoreRails = true

        try {
            // 1. Fetch entire home catalog rows with graceful polling for startup plugin readiness
            var rows = repository.getHomeCatalog()
            var attempts = 0
            while (rows.isEmpty() && attempts < 6) {
                delay(500)
                if (!coroutineContext.isActive) return
                attempts++
                rows = repository.getHomeCatalog()
            }
            if (!coroutineContext.isActive) return

            if (rows.isEmpty()) {
                android.util.Log.w("HomeViewModel", "No content available for current provider after $attempts attempts")
                if (rawCatalogRows.isEmpty()) {
                    _uiState.value = HomeUiState.Error(
                        error = UserError.NoSources,
                        message = "No sources yet"
                    )
                }
                return
            }

                // 2. Deterministic provider + session seed ensures carousel & feed change per provider and launch
                val currentProvider = repository.activePlugin.value.name
                val providerHash = currentProvider.hashCode().toLong()
                val sessionIdx = AppSessionManager.getSessionIndex().toLong()
                val combinedSeed = (providerHash * 37L) xor (sessionIdx * 10007L)
                lastHeroSeed = combinedSeed
                val providerRandom = kotlin.random.Random(combinedSeed)

                // 3. Select hero candidates from the top regional/core rows so regional presets never get diluted by global progressive rails
                val activePresets = com.euthopiar.core.util.TmdbBridge.activeRegionPresets
                val activePreset = activePresets.firstOrNull() ?: com.euthopiar.core.model.ContentRegionPreset.GLOBAL
                val pinnedCoreCount = when {
                    activePresets.size > 1 -> (activePresets.size * 2).coerceAtLeast(4)
                    activePreset == com.euthopiar.core.model.ContentRegionPreset.GLOBAL -> 4
                    activePreset == com.euthopiar.core.model.ContentRegionPreset.SOUTH_INDIA_ALL -> 9
                    else -> 5
                }.coerceAtMost(rows.size)

                val heroSourceRows = rows.take(pinnedCoreCount).ifEmpty { rows }
                val rawCandidates = heroSourceRows
                    .filterNot { row ->
                        val t = row.title.lowercase()
                        val eb = row.eyebrow?.lowercase().orEmpty()
                        t.contains("serial") || t.contains("soap") || eb.contains("serial")
                    }
                    .ifEmpty { heroSourceRows }
                    .flatMap { it.items }
                    .filter { isHeroEligible(it) }
                    .distinctBy { it.id }

                val candidates = rawCandidates.map { item ->
                    if (!item.logoUrl.isNullOrBlank()) {
                        item
                    } else {
                        val isTv = item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME
                        val cachedLogo = com.euthopiar.core.util.TmdbBridge.getCachedLogo(item.id, isTv)
                            ?: CatalogMetadataMediator.getCachedLogoUrl(item.id)
                        if (!cachedLogo.isNullOrBlank()) item.copy(logoUrl = cachedLogo) else item
                    }
                }

                val skipVaultHeroCalls = com.euthopiar.core.util.TmdbBridge.isQuotaLimited()

                val candidatesWithLogos = candidates.filter { !it.logoUrl.isNullOrBlank() }.shuffled(providerRandom)
                val otherCandidates = candidates.filter { it.logoUrl.isNullOrBlank() }.shuffled(providerRandom)
                val heroCandidatesToResolve = if (candidatesWithLogos.size >= 4) {
                    candidatesWithLogos.take(6)
                } else {
                    (candidatesWithLogos + otherCandidates).take(6)
                }

                // 4. Emit immediately with pre-baked/cached logos (0 blocking Cloudflare Worker calls on Ignition);
                // background heroLogoBackfillJob below fills any missing ClearLogos seamlessly after paint.
                val heroItems = if (candidatesWithLogos.size >= 4) {
                    candidatesWithLogos.take(6)
                } else {
                    (candidatesWithLogos + otherCandidates).take(6)
                }

                val resolvedLogosById = heroItems
                    .mapNotNull { h -> h.logoUrl?.takeIf { it.isNotBlank() }?.let { h.id to it } }
                    .toMap()
                resolvedHeroLogoCache.putAll(resolvedLogosById)

                // 5. Keep regional/core rows pinned at the top; permute secondary discovery rows and rotate item offsets
                val processedRows = if (rows.size > pinnedCoreCount) {
                    val pinnedRows = rows.take(pinnedCoreCount)
                    val otherRows = rows.drop(pinnedCoreCount).shuffled(providerRandom)
                    pinnedRows + otherRows.map { row ->
                        if (row.items.size > 4) {
                            val offset = providerRandom.nextInt(row.items.size)
                            row.copy(items = row.items.drop(offset) + row.items.take(offset))
                        } else {
                            row
                        }
                    }
                } else {
                    rows
                }

                val enrichedRows = processedRows.map { row ->
                    val hydratedItems = row.items.map { item ->
                        if (!item.logoUrl.isNullOrBlank()) {
                            item
                        } else {
                            val isTv = item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME
                            val cachedLogo = resolvedLogosById[item.id]
                                ?: com.euthopiar.core.util.TmdbBridge.getCachedLogo(item.id, isTv)
                                ?: CatalogMetadataMediator.getCachedLogoUrl(item.id)
                            if (!cachedLogo.isNullOrBlank()) item.copy(logoUrl = cachedLogo) else item
                        }
                    }
                    val rowWithLogos = row.copy(items = hydratedItems)
                    val t = rowWithLogos.title.lowercase()
                    when {
                        t.contains("trend") -> rowWithLogos.copy(
                            subtitle = rowWithLogos.subtitle ?: "Based on recent views",
                            eyebrow = rowWithLogos.eyebrow ?: "Right now"
                        )
                        t.contains("popular") -> rowWithLogos.copy(
                            subtitle = rowWithLogos.subtitle ?: "Most watched this week",
                            eyebrow = rowWithLogos.eyebrow ?: "Featured"
                        )
                        else -> rowWithLogos
                    }
                }

                val distinctRowHeaders = deduplicateCatalogRows(enrichedRows)
                rawCatalogRows = distinctRowHeaders
                rawHeroItems = heroItems

                val hasActiveProvider = _selectedStreamingProvider.value != com.euthopiar.core.model.StreamingProvider.ALL &&
                    providerCatalogRows.isNotEmpty()
                if (hasActiveProvider) {
                    if (!coroutineContext.isActive) return
                    if (emitUiState) updateSuccessState()
                } else {
                    // Compute bulletproof self-pruning tabs (with first-class Anime tab always accessible)
                    computedTabs = computeHomeTabs(distinctRowHeaders)

                    if (_selectedTab.value !in computedTabs) {
                        _selectedTab.value = HomeFilterTab.ALL
                    }

                    val rowsMap = computedTabs.associateWith { tab -> filterRowsForTab(tab, distinctRowHeaders) }
                    val heroMap = buildHeroMap(computedTabs, rowsMap, heroItems)
                    rawHeroItemsByTab = heroMap
                    val currentTab = _selectedTab.value
                    val filtered = rowsMap[currentTab] ?: filterRowsForTab(currentTab, distinctRowHeaders)
                    val activeHeroes = heroMap[currentTab]?.takeIf { it.isNotEmpty() } ?: heroItems

                    if (!coroutineContext.isActive) return
                    // 6. Emit Success IMMEDIATELY so the home feed appears instantaneously
                    if (emitUiState) {
                        _uiState.value = HomeUiState.Success(
                            heroItems = activeHeroes,
                            catalogRows = distinctRowHeaders,
                            availableTabs = computedTabs,
                            filteredRows = filtered,
                            rowsByTab = rowsMap,
                            heroItemsByTab = heroMap
                        )
                    }
                }

                // Preload anime catalog quietly in background so swiping to Anime renders Hero + rows immediately
                if (animeCatalogRows.isEmpty()) {
                    loadAnimeCatalogIfNeeded()
                }

                // Merge optional Stremio addon catalog rails asynchronously without ever blocking Ignition
                if (com.euthopiar.core.util.TmdbBridge.activeRegionPresets == listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val addonRails = try {
                            repository.getStremioHomeAddonRails(offset = 0, limit = 6, perCatalogTimeoutMs = 4_000L)
                        } catch (_: Throwable) {
                            emptyList()
                        }
                        if (addonRails.isNotEmpty() && isActive) {
                            rawCatalogRows = deduplicateCatalogRows(rawCatalogRows + addonRails)
                            if (_selectedStreamingProvider.value == com.euthopiar.core.model.StreamingProvider.ALL) {
                                updateSuccessState()
                            }
                        }
                    }
                }

                // Non-blocking backfill for any hero slide whose logo timed out during initial paint
                val missingHeroLogos = heroItems.filter { it.logoUrl.isNullOrBlank() }
                if (missingHeroLogos.isNotEmpty() && !com.euthopiar.core.util.TmdbBridge.isQuotaLimited()) {
                    heroLogoBackfillJob?.cancel()
                    heroLogoBackfillJob = viewModelScope.launch(Dispatchers.IO) {
                        val backfilled = coroutineScope {
                            missingHeroLogos.map { item ->
                                async {
                                    val resolved = try {
                                        withTimeoutOrNull(4500L) {
                                            repository.resolveLogo(item, item.provider)
                                        }
                                    } catch (_: Throwable) {
                                        null
                                    }
                                    if (!resolved.isNullOrBlank()) item.id to resolved else null
                                }
                            }.awaitAll().filterNotNull().toMap()
                        }
                        if (backfilled.isNotEmpty() && isActive) {
                            resolvedHeroLogoCache.putAll(backfilled)
                            rawHeroItems = rawHeroItems.map { hero ->
                                val logo = backfilled[hero.id]
                                if (!logo.isNullOrBlank() && hero.logoUrl.isNullOrBlank()) hero.copy(logoUrl = logo) else hero
                            }
                            rawCatalogRows = rawCatalogRows.map { row ->
                                row.copy(items = row.items.map { item ->
                                    val logo = backfilled[item.id]
                                    if (!logo.isNullOrBlank() && item.logoUrl.isNullOrBlank()) item.copy(logoUrl = logo) else item
                                })
                            }
                            updateSuccessState()
                        }
                    }
                }

                // 7. Preload above-the-fold hero & first two rows gently without flooding Coil's network queue
                viewModelScope.launch(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val imageLoader = app.imageLoader

                    val heroBackdropUrls = heroItems.take(2).mapNotNull { it.backdropUrl }
                    val heroLogoUrls = heroItems.take(4).mapNotNull { it.logoUrl }.distinct()
                    val visiblePosterUrls = rows.take(2).flatMap { it.items.take(6) }
                        .mapNotNull { it.posterUrl }

                    for (logoUrl in heroLogoUrls) {
                        try {
                            val req = ImageRequest.Builder(app)
                                .data(logoUrl)
                                .size(600, 260)
                                .transformations(TrimTransparentTransformation())
                                .build()
                            imageLoader.enqueue(req)
                        } catch (_: Exception) {}
                    }

                    for (url in heroBackdropUrls.distinct()) {
                        try {
                            val req = ImageRequest.Builder(app)
                                .data(url)
                                .size(1080, 608)
                                .build()
                            imageLoader.enqueue(req)
                        } catch (_: Exception) {}
                    }
                    for (url in visiblePosterUrls.distinct()) {
                        try {
                            val req = ImageRequest.Builder(app)
                                .data(url)
                                .size(342, 513)
                                .build()
                            imageLoader.enqueue(req)
                        } catch (_: Exception) {}
                    }
                }

            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) {
                    throw e
                }
                if (!coroutineContext.isActive) return
                android.util.Log.w("HomeViewModel", "Failed to load catalog", e)
                if (rawCatalogRows.isEmpty()) {
                    _uiState.value = HomeUiState.Error(
                        error = e.toUserError(),
                        message = ""
                    )
                }
            }
    }
}

internal fun classifyCatalogItem(item: MediaItem, rowTitle: String): HomeFilterTab {
    val rLower = rowTitle.lowercase()
    val tLower = item.title.lowercase()

    if (item.type == com.euthopiar.core.model.MediaType.ANIME ||
        rLower.contains("anime") ||
        (tLower.contains("season") && rLower.contains("anime"))
    ) {
        return HomeFilterTab.ANIME
    }
    if (item.type == com.euthopiar.core.model.MediaType.TV_SERIES ||
        rLower.contains("series") || rLower.contains("show") || rLower.contains("season") ||
        tLower.contains("season") || tLower.contains("episode") || tLower.contains("s0") || tLower.contains("s1")
    ) {
        return HomeFilterTab.TV_SHOWS
    }
    return HomeFilterTab.MOVIES
}

internal const val MAX_HERO_EPISODE_COUNT = 100

internal fun deduplicateHomeRowHeaders(rows: List<CatalogRow>): List<CatalogRow> {
    val seenTitleSubtitle = mutableSetOf<String>()
    val seenTitles = mutableSetOf<String>()
    return rows.mapNotNull { row ->
        val normTitle = row.title.trim().lowercase(java.util.Locale.US)
        val normSubtitle = row.subtitle?.trim()?.lowercase(java.util.Locale.US).orEmpty()
        val key = "$normTitle|$normSubtitle"
        // Drop default Nuvio Catalog rows that duplicate an already-present primary row title
        // (e.g. "Trending Movies" / "Popular Movies") while keeping distinct titles & custom addons.
        val isDuplicateNuvioRow = normSubtitle == "nuvio catalog" && normTitle in seenTitles
        if (isDuplicateNuvioRow || !seenTitleSubtitle.add(key)) {
            null
        } else {
            seenTitles.add(normTitle)
            val distinctItems = deduplicateRowItems(row.items)
            if (distinctItems.size == row.items.size) row else row.copy(items = distinctItems)
        }
    }
}

internal fun deduplicateRowItems(items: List<MediaItem>): List<MediaItem> =
    items.distinctBy { item ->
        val normId = item.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US)
        "${item.type.name}|$normId"
    }

internal fun isHeroEligible(
    item: MediaItem,
    isSoapCheck: (MediaItem) -> Boolean = { com.euthopiar.core.util.TmdbBridge.isIndianTvSerial(it) }
): Boolean {
    if (item.backdropUrl.isNullOrBlank() && item.posterUrl.isNullOrBlank()) return false
    if ((item.episodeCount ?: 0) > MAX_HERO_EPISODE_COUNT) return false
    if (item.genres.any { it.equals("Soap", ignoreCase = true) }) return false
    if (item.type == MediaType.TV_SERIES && isSoapCheck(item)) return false
    return true
}

internal fun buildHeroItemsForTab(
    tab: HomeFilterTab,
    tabRows: List<CatalogRow>,
    topTenFallback: List<MediaItem>,
    seed: Long,
    isSoapCheck: (MediaItem) -> Boolean = { com.euthopiar.core.util.TmdbBridge.isIndianTvSerial(it) }
): List<MediaItem> {
    val cleanRows = tabRows.filterNot { row ->
        val t = row.title.lowercase()
        val eb = row.eyebrow?.lowercase().orEmpty()
        t.contains("serial") || t.contains("soap") || eb.contains("serial")
    }

    val rawPool = when (tab) {
        HomeFilterTab.MOVIES -> (cleanRows.flatMap { it.items } + topTenFallback)
            .filter { it.type == MediaType.MOVIE }
        HomeFilterTab.TV_SHOWS -> (cleanRows.flatMap { it.items } + topTenFallback)
            .filter { it.type == MediaType.TV_SERIES }
        HomeFilterTab.ANIME -> {
            val combined = cleanRows.flatMap { row ->
                row.items.filter { it.type == MediaType.ANIME || classifyCatalogItem(it, row.title) == HomeFilterTab.ANIME }
            } + topTenFallback
            val animeTyped = combined.filter { it.type == MediaType.ANIME }
            if (animeTyped.isNotEmpty()) animeTyped else combined
        }
        HomeFilterTab.TRENDING -> {
            val trendingRows = cleanRows.filter { row ->
                val t = row.title.lowercase()
                val eb = row.eyebrow?.lowercase().orEmpty()
                t.contains("trend") || t.contains("popular") || t.contains("spotlight") ||
                    eb == "trending" || eb == "spotlight"
            }
            (trendingRows.ifEmpty { cleanRows }.flatMap { it.items } + topTenFallback)
        }
        HomeFilterTab.ALL -> cleanRows.flatMap { it.items } + topTenFallback
    }

    val eligible = rawPool
        .distinctBy { it.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US) }
        .filter { isHeroEligible(it, isSoapCheck) }
        .map { item ->
            if (!item.logoUrl.isNullOrBlank()) {
                item
            } else {
                val isTv = item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME
                val cachedLogo = com.euthopiar.core.util.TmdbBridge.getCachedLogo(item.id, isTv)
                    ?: CatalogMetadataMediator.getCachedLogoUrl(item.id)
                if (!cachedLogo.isNullOrBlank()) item.copy(logoUrl = cachedLogo) else item
            }
        }

    val tabRandom = kotlin.random.Random(seed xor (tab.ordinal.toLong() * 7919L))
    val withLogos = eligible.filter { !it.logoUrl.isNullOrBlank() }.shuffled(tabRandom)
    val withoutLogos = eligible.filter { it.logoUrl.isNullOrBlank() }.shuffled(tabRandom)
    return if (withLogos.size >= 4) {
        withLogos.take(6)
    } else {
        (withLogos + withoutLogos).take(6)
    }
}

internal fun computeHomeTabs(rows: List<CatalogRow>): List<HomeFilterTab> {
    val hasMovies = rows.any { row -> row.items.any { classifyCatalogItem(it, row.title) == HomeFilterTab.MOVIES } }
    val hasTv = rows.any { row -> row.items.any { classifyCatalogItem(it, row.title) == HomeFilterTab.TV_SHOWS } }
    val hasTrending = rows.any {
        val t = it.title.lowercase()
        val eb = it.eyebrow?.lowercase().orEmpty()
        t.contains("trend") || t.contains("popular") || t.contains("featured") || t.contains("top") ||
            eb == "trending" || eb == "spotlight"
    }

    val tabs = mutableListOf<HomeFilterTab>()
    if (hasTrending) tabs.add(HomeFilterTab.TRENDING)
    tabs.add(HomeFilterTab.ANIME)
    tabs.add(HomeFilterTab.ALL)
    if (hasMovies) tabs.add(HomeFilterTab.MOVIES)
    if (hasTv) tabs.add(HomeFilterTab.TV_SHOWS)
    return tabs
}
