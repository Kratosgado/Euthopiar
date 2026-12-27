package com.euthopiar.ui.details

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.core.model.CastMember
import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.core.model.MediaDetail
import com.euthopiar.core.model.MediaTrailer
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.util.MediaProviderBranding
import com.euthopiar.core.util.PersonProfile
import com.euthopiar.core.util.TmdbMediaExtrasClient
import com.euthopiar.core.repository.ProviderRepository
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.repository.LibraryRepository
import com.euthopiar.ui.details.downloads.BatchDownloadCoordinator
import com.euthopiar.ui.details.downloads.BatchDownloadState
import com.euthopiar.ui.details.downloads.BatchPreferredQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

import com.euthopiar.ui.util.UserError
import com.euthopiar.ui.util.toUserError

sealed interface CastDialogState {
    data object Hidden : CastDialogState
    data class Loading(val cast: CastMember) : CastDialogState
    data class Loaded(val cast: CastMember, val profile: PersonProfile) : CastDialogState
    data class Unavailable(val cast: CastMember) : CastDialogState
}

sealed interface MediaDetailsUiState {
    data class Loading(
        val title: String? = null,
        val posterUrl: String? = null,
        val logoUrl: String? = null
    ) : MediaDetailsUiState
    data class Success(
        val detail: MediaDetail,
        val recsLoading: Boolean = false
    ) : MediaDetailsUiState
    data class Error(
        val error: UserError = UserError.Unknown,
        val message: String = ""
    ) : MediaDetailsUiState
}

class MediaDetailsViewModel(
    application: Application,
    private val repository: ProviderRepository,
    private val initialTitle: String? = null,
    private val initialPosterUrl: String? = null,
    private val initialLogoUrl: String? = null
) : AndroidViewModel(application) {

    constructor(application: Application) : this(application, ProviderRepository.Default, null, null, null)

    private val libraryRepository = LibraryRepository.getInstance(application)
    private val playlistRepository = com.euthopiar.data.repository.PlaylistRepository.getInstance(application)
    private val syncManager = com.euthopiar.data.sync.MediaSyncManager.getInstance(application)
    private var watchlistObserverJob: Job? = null
    private var playlistObserverJob: Job? = null
    private var playbackObserverJob: Job? = null

    private val _uiState = MutableStateFlow<MediaDetailsUiState>(MediaDetailsUiState.Loading())
    val uiState: StateFlow<MediaDetailsUiState> = _uiState.asStateFlow()

    /** True when an MDBList account is connected, so rating controls can be shown. */
    val canRate: StateFlow<Boolean> = syncManager.canRate.stateIn(
        viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, false
    )

    private fun MediaDetail.isTvLike() = type == MediaType.TV_SERIES || type == MediaType.ANIME

    /** The signed-in user's 1-10 rating for [detail], or null when unrated. */
    fun userRating(detail: MediaDetail): kotlinx.coroutines.flow.Flow<Double?> =
        syncManager.userRating(detail.id, detail.imdbId, detail.isTvLike())

    fun ensureRatingsLoaded() {
        viewModelScope.launch { syncManager.ensureRatingsLoaded() }
    }

    /** Saves ([rating] 1..10) or clears (null) the rating; [onResult] gets an error message or null. */
    fun rate(detail: MediaDetail, rating: Int?, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val result = syncManager.rate(
                mediaId = detail.id,
                imdbId = detail.imdbId,
                title = detail.title,
                isTv = detail.isTvLike(),
                rating = rating
            )
            onResult(result.exceptionOrNull()?.let { it.message ?: "Could not save rating" })
        }
    }

    private val _selectedSeason = MutableStateFlow(1)
    val selectedSeason: StateFlow<Int> = _selectedSeason.asStateFlow()

    private val _selectedAudioType = MutableStateFlow(com.euthopiar.core.model.AudioReleaseType.SUB)
    val selectedAudioType: StateFlow<com.euthopiar.core.model.AudioReleaseType> = _selectedAudioType.asStateFlow()

    fun selectAudioType(type: com.euthopiar.core.model.AudioReleaseType) {
        _selectedAudioType.value = type
    }

    private val _watchlistStatus = MutableStateFlow<String?>(null)
    val watchlistStatus: StateFlow<String?> = _watchlistStatus.asStateFlow()

    private val _isWatchlist = MutableStateFlow(false)
    val isWatchlist: StateFlow<Boolean> = _isWatchlist.asStateFlow()

    private val _isInPlaylist = MutableStateFlow(false)
    val isInPlaylist: StateFlow<Boolean> = _isInPlaylist.asStateFlow()

    private val _latestPlayback = MutableStateFlow<PlaybackHistoryEntity?>(null)
    val latestPlayback: StateFlow<PlaybackHistoryEntity?> = _latestPlayback.asStateFlow()

    private val _episodePlaybackMap = MutableStateFlow<Map<Pair<Int, Int>, PlaybackHistoryEntity>>(emptyMap())
    val episodePlaybackMap: StateFlow<Map<Pair<Int, Int>, PlaybackHistoryEntity>> = _episodePlaybackMap.asStateFlow()

    private val _cast = MutableStateFlow<List<CastMember>>(emptyList())
    val cast: StateFlow<List<CastMember>> = _cast.asStateFlow()

    private val _extras = MutableStateFlow<com.euthopiar.core.model.TmdbExtras?>(null)
    val extras: StateFlow<com.euthopiar.core.model.TmdbExtras?> = _extras.asStateFlow()

    private val _trailers = MutableStateFlow<List<MediaTrailer>>(emptyList())
    val trailers: StateFlow<List<MediaTrailer>> = _trailers.asStateFlow()

    private val _providerBranding = MutableStateFlow<MediaProviderBranding?>(null)
    val providerBranding: StateFlow<MediaProviderBranding?> = _providerBranding.asStateFlow()

    private val _castDialogState = MutableStateFlow<CastDialogState>(CastDialogState.Hidden)
    val castDialogState: StateFlow<CastDialogState> = _castDialogState.asStateFlow()

    private var castProfileJob: Job? = null
    private var trailerEnrichJob: Job? = null
    private var brandingEnrichJob: Job? = null
    private var recsEnrichJob: Job? = null
    private var seasonExtrasEnrichJob: Job? = null
    private var brandingLoadedKey: String? = null
    private var recsLoadedKey: String? = null
    private val enrichedSeasonExtrasKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private var castRequestSeq: Long = 0L

    private val batchCoordinator = BatchDownloadCoordinator.getInstance(application)
    private val observedMediaIds = MutableStateFlow<Pair<String?, String?>>(null to null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val batchDownloadState: StateFlow<BatchDownloadState> = observedMediaIds
        .flatMapLatest { (navId, detailId) ->
            val primary = detailId ?: navId
            if (primary.isNullOrBlank()) flowOf(BatchDownloadState())
            else batchCoordinator.observeState(primary, navId)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BatchDownloadState())

    val batchNotices: Flow<String> = batchCoordinator.notices
        .filter { notice ->
            val (navId, detailId) = observedMediaIds.value
            notice.mediaId == detailId ||
                notice.mediaId == navId ||
                (notice.aliasId != null && (notice.aliasId == navId || notice.aliasId == detailId))
        }
        .map { it.message }

    private var currentMediaId: String? = null
    private var currentProvider: String? = null
    private var currentType: MediaType? = null
    private var currentFallbackTitle: String? = null
    private var currentFallbackPosterUrl: String? = null
    private var currentFallbackLogoUrl: String? = null
    private var hasUserManuallySelectedSeason = false
    private val loadingSeasons = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun loadDetails(
        mediaId: String,
        provider: String? = null,
        type: MediaType? = null,
        fallbackTitle: String? = initialTitle,
        fallbackPosterUrl: String? = initialPosterUrl,
        fallbackLogoUrl: String? = initialLogoUrl
    ) {
        hasUserManuallySelectedSeason = false
        enrichedSeasonExtrasKeys.clear()
        val existingDetailId = (_uiState.value as? MediaDetailsUiState.Success)
            ?.detail
            ?.id
            ?.takeIf { mediaId == currentMediaId }
        observedMediaIds.value = mediaId to existingDetailId
        watchlistObserverJob?.cancel()
        watchlistObserverJob = viewModelScope.launch {
            libraryRepository.getWatchlistEntity(mediaId).collect { entity ->
                _watchlistStatus.value = entity?.status
                _isWatchlist.value = entity != null
            }
        }

        playlistObserverJob?.cancel()
        playlistObserverJob = viewModelScope.launch {
            playlistRepository.userPlaylists.collect { playlists ->
                _isInPlaylist.value = playlists.any { pl -> pl.items.any { it.mediaId == mediaId } }
            }
        }

        val effectiveProvider = provider ?: currentProvider
        playbackObserverJob?.cancel()
        playbackObserverJob = viewModelScope.launch {
            launch {
                libraryRepository.getLatestPlaybackForMedia(mediaId, effectiveProvider).collect { entity ->
                    _latestPlayback.value = entity
                    if (!hasUserManuallySelectedSeason && entity != null && entity.seasonNumber != null && entity.seasonNumber > 0) {
                        val currentDetail = (_uiState.value as? MediaDetailsUiState.Success)?.detail
                        val availableSeasons = currentDetail?.episodes?.map { it.seasonNumber }?.distinct() ?: emptyList()
                        if (availableSeasons.isEmpty() || entity.seasonNumber in availableSeasons) {
                            _selectedSeason.value = entity.seasonNumber
                            ensureSeasonEpisodesLoaded(entity.seasonNumber)
                        }
                    }
                }
            }
            launch {
                libraryRepository.getPlaybackForMedia(mediaId, effectiveProvider).collect { list ->
                    _episodePlaybackMap.value = list.mapNotNull { item ->
                        val s = item.seasonNumber
                        val e = item.episodeNumber
                        if (s != null && e != null) (s to e) to item else null
                    }.toMap()
                }
            }
        }

        if (currentMediaId == mediaId && currentType == type && _uiState.value is MediaDetailsUiState.Success) return

        currentMediaId = mediaId
        currentProvider = provider
        currentType = type
        currentFallbackTitle = fallbackTitle
        currentFallbackPosterUrl = fallbackPosterUrl
        currentFallbackLogoUrl = fallbackLogoUrl
        _trailers.value = emptyList()
        _providerBranding.value = null
        brandingEnrichJob?.cancel()
        recsEnrichJob?.cancel()
        seasonExtrasEnrichJob?.cancel()
        brandingLoadedKey = null
        recsLoadedKey = null
        dismissCastDialog()

        val isTv = type == MediaType.TV_SERIES || type == MediaType.ANIME
        val preloadedLogo = fallbackLogoUrl?.takeIf { it.isNotBlank() }
            ?: com.euthopiar.core.util.TmdbBridge.getCachedLogo(mediaId, isTv)
            ?: com.euthopiar.core.addons.CatalogMetadataMediator.getCachedLogoUrl(mediaId)
        _uiState.value = MediaDetailsUiState.Loading(
            title = fallbackTitle,
            posterUrl = fallbackPosterUrl,
            logoUrl = preloadedLogo
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (preloadedLogo.isNullOrBlank()) {
                    val diskCached = com.euthopiar.core.util.TmdbBridge.loadCachedEnrichedDetails(mediaId, isTv)
                    val diskLogo = diskCached?.logoUrl
                    if (!diskLogo.isNullOrBlank() && currentMediaId == mediaId) {
                        val current = _uiState.value
                        if (current is MediaDetailsUiState.Loading && current.logoUrl.isNullOrBlank()) {
                            _uiState.value = current.copy(logoUrl = diskLogo)
                        }
                    }
                }
                val hintSeason = if (mediaId.contains(':')) {
                    mediaId.split(':').getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
                } else null
                val lastPlayedSeason = _latestPlayback.value?.seasonNumber?.takeIf { it > 0 }
                    ?: runCatching {
                        libraryRepository.getLatestPlaybackForMedia(mediaId, effectiveProvider).firstOrNull()?.seasonNumber
                    }.getOrNull()?.takeIf { it > 0 }
                val initialPreferredSeason = if (isTv) (hintSeason ?: lastPlayedSeason) else null

                val detail = repository.getDetails(
                    mediaId = mediaId,
                    type = type ?: MediaType.MOVIE,
                    providerName = provider,
                    fallbackTitle = fallbackTitle,
                    fallbackPosterUrl = fallbackPosterUrl,
                    preferredSeason = initialPreferredSeason
                )

                if ((detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME) && detail.episodes.isNotEmpty()) {
                    val availableSeasons = detail.episodes.map { it.seasonNumber }.distinct().sorted()
                    val lastPlayed = _latestPlayback.value?.seasonNumber
                    val hintSeason = if (mediaId.contains(':')) mediaId.split(':').getOrNull(1)?.toIntOrNull() else null
                    val targetSeason = when {
                        !hasUserManuallySelectedSeason && hintSeason != null && hintSeason in availableSeasons -> hintSeason
                        !hasUserManuallySelectedSeason && lastPlayed != null && lastPlayed in availableSeasons -> lastPlayed
                        1 in availableSeasons -> 1
                        else -> availableSeasons.firstOrNull { it > 0 } ?: availableSeasons.firstOrNull() ?: 1
                    }
                    _selectedSeason.value = targetSeason
                    val seasonEps = detail.episodes.filter { it.seasonNumber == targetSeason }
                    val mostCommonAudioType = seasonEps
                        .groupBy { it.audioType }
                        .maxByOrNull { it.value.size }?.key
                        ?: detail.episodes.firstOrNull()?.audioType
                        ?: com.euthopiar.core.model.AudioReleaseType.ORIGINAL
                    _selectedAudioType.value = mostCommonAudioType
                }

                // 1. Immediately reveal the screen with core details and existing cast
                // Swap in schema-v2 cached TMDB viewer-curated recommendations (0 network calls)
                val cachedRecs = if (detail.type != MediaType.LIVE_TV) {
                    runCatching {
                        TmdbMediaExtrasClient.loadCachedRecommendations(
                            mediaId = detail.id,
                            imdbId = detail.imdbId,
                            type = detail.type
                        )
                    }.getOrNull()
                } else emptyList()
                val initialDetail = if (cachedRecs != null) {
                    detail.copy(recommendations = cachedRecs)
                } else {
                    detail
                }
                val initialRecsLoading = detail.type != MediaType.LIVE_TV &&
                    cachedRecs == null &&
                    initialDetail.recommendations.isEmpty()
                _cast.value = initialDetail.cast
                val initialTrailers = TmdbMediaExtrasClient.resolveTrailers(initialDetail)
                _trailers.value = initialTrailers
                enrichTrailerTitlesIfNeeded(initialDetail.id, initialTrailers)
                observedMediaIds.value = mediaId to initialDetail.id
                _uiState.value = MediaDetailsUiState.Success(
                    detail = initialDetail,
                    recsLoading = initialRecsLoading
                )
                _extras.value = null

                if ((initialDetail.type == MediaType.TV_SERIES || initialDetail.type == MediaType.ANIME) &&
                    initialDetail.episodes.isNotEmpty()
                ) {
                    if (!repository.isSeasonLoaded(initialDetail, _selectedSeason.value)) {
                        ensureSeasonEpisodesLoaded(_selectedSeason.value)
                    }
                    enrichSeasonExtras(initialDetail, _selectedSeason.value)
                }

                // 2. Asynchronously fetch studio/network, OTT logos & TMDB recommendations once per tab
                enrichMediaBranding(initialDetail)

                // 3. Asynchronously enrich cast members in the background without gating the UI
                launch {
                    try {
                        val castList = repository.getCast(
                            mediaId = detail.id,
                            imdbId = detail.imdbId,
                            type = detail.type,
                            providerName = provider
                        )
                        if (castList.isNotEmpty()) {
                            _cast.value = castList
                        }
                    } catch (t: Throwable) {
                        android.util.Log.d("MediaDetailsViewModel", "Non-critical async cast load failed: ${t.message}")
                    }
                }

                // 3. TMDB extras (videos, companies, collection, facts), also non-blocking
                launch {
                    try {
                        _extras.value = com.euthopiar.core.util.TmdbExtrasApi.fetch(
                            mediaId = detail.id,
                            imdbId = detail.imdbId,
                            isTv = detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME
                        )
                    } catch (t: Throwable) {
                        android.util.Log.d("MediaDetailsViewModel", "Non-critical TMDB extras load failed: ${t.message}")
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.w("MediaDetailsViewModel", "Failed to load media details for $mediaId", t)
                _uiState.value = MediaDetailsUiState.Error(
                    error = t.toUserError()
                )
            }
        }
    }

    fun selectSeason(season: Int) {
        hasUserManuallySelectedSeason = true
        _selectedSeason.value = season
        ensureSeasonEpisodesLoaded(season)
        (_uiState.value as? MediaDetailsUiState.Success)?.detail?.let { detail ->
            enrichSeasonExtras(detail, season)
        }
    }

    private fun enrichMediaBranding(detail: MediaDetail) {
        if (detail.type == MediaType.LIVE_TV) return
        val region = java.util.Locale.getDefault().country
            .uppercase(java.util.Locale.US)
            .takeIf { it.length == 2 }
            ?: com.euthopiar.core.addons.CatalogMetadataMediator.activeRegionCode
        val key = "${detail.type.name}:${detail.id}:$region"
        if (brandingLoadedKey == key) return
        brandingLoadedKey = key
        brandingEnrichJob?.cancel()
        brandingEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1) Serve immediately from memory/7-day disk cache with zero network calls
                val cached = TmdbMediaExtrasClient.loadCachedMediaBranding(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    type = detail.type,
                    region = region
                )
                if (cached != null) {
                    val latest = _uiState.value
                    if (latest is MediaDetailsUiState.Success && latest.detail.id == detail.id) {
                        _providerBranding.value = cached
                    }
                    enrichRecommendationsIfNeeded(detail)
                    return@launch
                }

                if (com.euthopiar.core.util.TmdbBridge.isQuotaLimited()) {
                    clearRecsLoadingIfCurrent(detail.id, detail.type)
                    return@launch
                }

                // 2) Short dwell timer so quick back-outs / instant Play taps don't hit Cloudflare
                delay(1_200L)
                val stillCurrent = _uiState.value
                if (stillCurrent !is MediaDetailsUiState.Success || stillCurrent.detail.id != detail.id) {
                    return@launch
                }

                val branding = TmdbMediaExtrasClient.fetchMediaBranding(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    type = detail.type,
                    region = region
                )
                val latest = _uiState.value
                if (latest is MediaDetailsUiState.Success && latest.detail.id == detail.id && branding != null) {
                    _providerBranding.value = branding
                }

                // Apply recommendations piggybacked onto fetchMediaBranding (0 extra CF requests)
                val seededRecs = TmdbMediaExtrasClient.loadCachedRecommendations(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    type = detail.type
                )
                if (seededRecs != null) {
                    applyRecommendationsIfCurrent(detail.id, detail.type, seededRecs)
                } else {
                    enrichRecommendationsIfNeeded(detail)
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                if (brandingLoadedKey == key) brandingLoadedKey = null
                clearRecsLoadingIfCurrent(detail.id, detail.type)
            }
        }
    }

    private fun enrichRecommendationsIfNeeded(detail: MediaDetail) {
        if (detail.type == MediaType.LIVE_TV) return
        val key = "${detail.type.name}:${detail.id}"
        if (recsLoadedKey == key) return
        recsLoadedKey = key
        recsEnrichJob?.cancel()
        recsEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val cached = TmdbMediaExtrasClient.loadCachedRecommendations(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    type = detail.type
                )
                if (cached != null) {
                    applyRecommendationsIfCurrent(detail.id, detail.type, cached)
                    return@launch
                }

                if (com.euthopiar.core.util.TmdbBridge.isQuotaLimited()) {
                    clearRecsLoadingIfCurrent(detail.id, detail.type)
                    return@launch
                }

                delay(700L)
                val stillCurrent = _uiState.value
                if (stillCurrent !is MediaDetailsUiState.Success ||
                    stillCurrent.detail.id != detail.id ||
                    stillCurrent.detail.type != detail.type
                ) {
                    return@launch
                }

                val fetched = TmdbMediaExtrasClient.fetchRecommendations(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    type = detail.type,
                    sourceTitle = detail.title,
                    sourceGenres = detail.genres,
                    sourceYear = detail.year,
                    sourceOriginalLanguage = detail.originalLanguage,
                    sourceOriginCountry = detail.originCountry
                )
                if (fetched != null) {
                    applyRecommendationsIfCurrent(detail.id, detail.type, fetched)
                } else {
                    clearRecsLoadingIfCurrent(detail.id, detail.type)
                }
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                if (recsLoadedKey == key) recsLoadedKey = null
                clearRecsLoadingIfCurrent(detail.id, detail.type)
            }
        }
    }

    private fun applyRecommendationsIfCurrent(
        detailId: String,
        detailType: MediaType,
        recs: List<com.euthopiar.core.model.MediaItem>
    ) {
        val latest = _uiState.value
        if (latest is MediaDetailsUiState.Success &&
            latest.detail.id == detailId &&
            latest.detail.type == detailType
        ) {
            _uiState.value = latest.copy(
                detail = latest.detail.copy(recommendations = recs),
                recsLoading = false
            )
        }
    }

    private fun clearRecsLoadingIfCurrent(
        detailId: String,
        detailType: MediaType
    ) {
        val latest = _uiState.value
        if (latest is MediaDetailsUiState.Success &&
            latest.detail.id == detailId &&
            latest.detail.type == detailType &&
            latest.recsLoading
        ) {
            _uiState.value = latest.copy(recsLoading = false)
        }
    }

    private fun enrichSeasonExtras(detail: MediaDetail, season: Int) {
        if (season <= 0) return
        if (detail.type != MediaType.TV_SERIES && detail.type != MediaType.ANIME) return
        val seasonEps = detail.episodes.filter { it.seasonNumber == season }
        val hasSeasonPoster = detail.seasonPosters.containsKey(season)
        val hasEpisodeRatings = seasonEps.any { !it.rating.isNullOrBlank() }
        // Skip Cloudflare completely when Nuvio / primary addon already populated season poster & ratings.
        if (hasSeasonPoster && (hasEpisodeRatings || seasonEps.isEmpty())) return

        val key = "${detail.id}:$season"
        if (!enrichedSeasonExtrasKeys.add(key)) return

        seasonExtrasEnrichJob?.cancel()
        seasonExtrasEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                // Short dwell delay so rapid season tab switching doesn't spam Cloudflare
                delay(600L)
                val extras = TmdbMediaExtrasClient.fetchSeasonExtras(
                    mediaId = detail.id,
                    imdbId = detail.imdbId,
                    seasonNumber = season
                ) ?: return@launch

                val latest = _uiState.value
                if (latest !is MediaDetailsUiState.Success || latest.detail.id != detail.id) return@launch
                val current = latest.detail
                val seasonPosterUrl = extras.seasonPosterUrl
                val updatedPosters = if (seasonPosterUrl != null && !current.seasonPosters.containsKey(season)) {
                    current.seasonPosters + (season to seasonPosterUrl)
                } else {
                    current.seasonPosters
                }
                val updatedEpisodes = if (extras.episodeRatings.isNotEmpty()) {
                    current.episodes.map { ep ->
                        if (ep.seasonNumber == season && ep.rating.isNullOrBlank()) {
                            extras.episodeRatings[ep.episodeNumber]?.let { ep.copy(rating = it) } ?: ep
                        } else {
                            ep
                        }
                    }
                } else {
                    current.episodes
                }
                if (updatedPosters !== current.seasonPosters || updatedEpisodes !== current.episodes) {
                    _uiState.value = latest.copy(
                        detail = current.copy(
                            seasonPosters = updatedPosters,
                            episodes = updatedEpisodes
                        )
                    )
                }
            } catch (t: Throwable) {
                enrichedSeasonExtrasKeys.remove(key)
                if (t is kotlinx.coroutines.CancellationException) throw t
            }
        }
    }

    private fun ensureSeasonEpisodesLoaded(season: Int) {
        if (season <= 0) return
        val state = _uiState.value as? MediaDetailsUiState.Success ?: return
        val detail = state.detail
        if (detail.type != MediaType.TV_SERIES && detail.type != MediaType.ANIME) return
        if (repository.isSeasonLoaded(detail, season)) return

        val key = "${detail.id}:$season"
        if (!loadingSeasons.add(key)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val enriched = repository.loadSeasonEpisodes(detail, season)
                val loadedSeasonEps = enriched.episodes.filter { it.seasonNumber == season }
                if (loadedSeasonEps.isNotEmpty()) {
                    val latest = _uiState.value
                    if (latest is MediaDetailsUiState.Success && latest.detail.id == detail.id) {
                        val merged = (latest.detail.episodes.filter { it.seasonNumber != season } + loadedSeasonEps)
                            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
                        _uiState.value = latest.copy(detail = latest.detail.copy(episodes = merged))
                        enrichedSeasonExtrasKeys.remove(key)
                        enrichSeasonExtras(latest.detail.copy(episodes = merged), season)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                loadingSeasons.remove(key)
            }
        }
    }

    fun setWatchlistCategory(status: String, onError: ((String) -> Unit)? = null) {
        val state = _uiState.value
        if (state is MediaDetailsUiState.Success) {
            val previousStatus = _watchlistStatus.value
            val previousIsWatchlist = _isWatchlist.value

            if (status == "REMOVE") {
                _watchlistStatus.value = null
                _isWatchlist.value = false
            } else {
                _watchlistStatus.value = status
                _isWatchlist.value = true
            }

            viewModelScope.launch {
                try {
                    if (status == "REMOVE") {
                        libraryRepository.removeFromWatchlist(state.detail.id)
                    } else {
                        libraryRepository.setWatchlistStatus(state.detail, status)
                    }
                } catch (e: Exception) {
                    android.util.Log.w("MediaDetailsViewModel", "Failed to update watchlist", e)
                    _watchlistStatus.value = previousStatus
                    _isWatchlist.value = previousIsWatchlist
                    onError?.invoke("Failed to update watchlist")
                }
            }
        }
    }

    fun toggleWatchlist() {
        val current = _watchlistStatus.value
        if (current == null) {
            setWatchlistCategory("TO_BE_WATCHED")
        } else {
            setWatchlistCategory("REMOVE")
        }
    }

    fun toggleEpisodeWatched(detail: MediaDetail, episode: EpisodeItem) {
        val key = episode.seasonNumber to episode.episodeNumber
        val current = _episodePlaybackMap.value[key]
        val isCurrentlyWatched = current?.isCompleted == true || (current != null && current.durationMs > 0 && current.currentPositionMs >= current.durationMs * 0.9)
        viewModelScope.launch {
            if (isCurrentlyWatched) {
                libraryRepository.updatePlaybackProgress(
                    mediaId = detail.id,
                    title = detail.title,
                    episodeTitle = episode.title,
                    seasonNumber = episode.seasonNumber,
                    episodeNumber = episode.episodeNumber,
                    currentPositionMs = 0L,
                    durationMs = current?.durationMs ?: 0L,
                    backdropUrl = detail.backdropUrl ?: detail.posterUrl ?: episode.thumbnail,
                    posterUrl = detail.posterUrl ?: detail.backdropUrl,
                    provider = currentProvider,
                    mediaType = detail.type.name
                )
            } else {
                val duration = if (current != null && current.durationMs > 0) current.durationMs else 1000L
                libraryRepository.updatePlaybackProgress(
                    mediaId = detail.id,
                    title = detail.title,
                    episodeTitle = episode.title,
                    seasonNumber = episode.seasonNumber,
                    episodeNumber = episode.episodeNumber,
                    currentPositionMs = duration,
                    durationMs = duration,
                    backdropUrl = detail.backdropUrl ?: detail.posterUrl ?: episode.thumbnail,
                    posterUrl = detail.posterUrl ?: detail.backdropUrl,
                    provider = currentProvider,
                    mediaType = detail.type.name
                )
            }
        }
    }

    fun startBatchEpisodeDownload(
        detail: MediaDetail,
        episodes: List<EpisodeItem>,
        preferredQuality: BatchPreferredQuality,
        preferSameProvider: Boolean
    ) {
        if (episodes.isEmpty()) return
        observedMediaIds.value = currentMediaId to detail.id
        batchCoordinator.startBatch(
            detail = detail,
            episodes = episodes,
            preferredQuality = preferredQuality,
            preferSameProvider = preferSameProvider,
            navMediaId = currentMediaId
        )
    }

    fun cancelBatchEpisodeDownload() {
        val (navId, detailId) = observedMediaIds.value
        val primary = detailId ?: navId ?: currentMediaId ?: return
        batchCoordinator.cancelBatch(primaryId = primary, aliasId = navId ?: currentMediaId)
    }

    fun openCastMember(member: CastMember) {
        val requestId = ++castRequestSeq
        castProfileJob?.cancel()
        _castDialogState.value = CastDialogState.Loading(member)
        castProfileJob = viewModelScope.launch(Dispatchers.IO) {
            val profile = try {
                TmdbMediaExtrasClient.fetchPersonProfile(member)
            } catch (_: Throwable) {
                null
            }
            if (requestId != castRequestSeq) return@launch
            _castDialogState.value = if (profile != null) {
                CastDialogState.Loaded(member, profile)
            } else {
                CastDialogState.Unavailable(member)
            }
        }
    }

    fun retryCastMember() {
        val current = _castDialogState.value
        val target = when (current) {
            is CastDialogState.Unavailable -> current.cast
            is CastDialogState.Loading -> current.cast
            is CastDialogState.Loaded -> current.cast
            CastDialogState.Hidden -> null
        } ?: return
        openCastMember(target)
    }

    fun dismissCastDialog() {
        castRequestSeq++
        castProfileJob?.cancel()
        castProfileJob = null
        _castDialogState.value = CastDialogState.Hidden
    }

    private fun enrichTrailerTitlesIfNeeded(detailId: String, initial: List<MediaTrailer>) {
        trailerEnrichJob?.cancel()
        if (initial.isEmpty()) return
        val needsTitle = initial.filter { t ->
            t.youtubeKey != null && isGenericTrailerTitle(t.title, t.type)
        }
        if (needsTitle.isEmpty()) return

        trailerEnrichJob = viewModelScope.launch(Dispatchers.IO) {
            var currentList = initial
            for (trailer in needsTitle.take(10)) {
                val key = trailer.youtubeKey ?: continue
                val realTitle = TmdbMediaExtrasClient.fetchYoutubeTitle(key) ?: continue
                if (currentList.isEmpty()) break
                val latestDetailId = (_uiState.value as? MediaDetailsUiState.Success)?.detail?.id
                if (latestDetailId != null && latestDetailId != detailId) return@launch
                currentList = currentList.map { existing ->
                    if (existing.id == trailer.id) existing.copy(title = realTitle) else existing
                }
                _trailers.value = currentList
            }
        }
    }

    private fun isGenericTrailerTitle(title: String, type: String?): Boolean {
        val clean = title.trim().lowercase()
        val cleanType = type?.trim()?.lowercase().orEmpty()
        return clean.isBlank() ||
            clean == "official trailer" ||
            clean == "trailer" ||
            clean == "teaser" ||
            clean == cleanType ||
            clean.matches(Regex("""^(trailer|teaser|preview|clip|featurette)\s+\d+$"""))
    }

    fun retry() {
        currentMediaId?.let { loadDetails(it, currentProvider, currentType, currentFallbackTitle, currentFallbackPosterUrl, currentFallbackLogoUrl) }
    }
}
