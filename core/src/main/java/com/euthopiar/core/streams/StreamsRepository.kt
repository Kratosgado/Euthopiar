package com.euthopiar.core.streams

import com.euthopiar.core.addons.isCustomStremioAddonId
import com.euthopiar.core.js.JsPluginStorage
import com.euthopiar.core.js.PluginRuntime
import com.euthopiar.core.js.normalizePluginType
import com.euthopiar.core.js.pluginContentId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

object StreamsRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _uiState = MutableStateFlow(StreamsUiState())
    val uiState: StateFlow<StreamsUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeRequestKey: String? = null
    private var lastLoadedKey: String? = null
    private var lastLoadedHadImdb: Boolean = false
    private var lastLoadedHadTitle: Boolean = false

    fun requestToken(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        imdbId: String? = null
    ): String {
        val p2pEnabled = com.euthopiar.core.p2p.P2pSettingsRepository.isP2pEnabled()
        val hasActiveDebrid = com.euthopiar.core.debrid.DebridManager.hasActiveDebrid()
        return "$type::$videoId::$season::$episode::$title::$year::$imdbId::p2p=$p2pEnabled::debrid=$hasActiveDebrid"
    }

    fun load(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        forceRefresh: Boolean = false,
        originalLanguage: String? = null,
        imdbId: String? = null
    ) {
        val requestToken = requestToken(type, videoId, season, episode, title, year, imdbId)
        val currentState = _uiState.value

        if (!forceRefresh &&
            lastLoadedKey == requestToken &&
            currentState.allStreams.isNotEmpty() &&
            (imdbId == null || lastLoadedHadImdb) &&
            (title == null || lastLoadedHadTitle)
        ) {
            return
        }

        lastLoadedKey = requestToken
        lastLoadedHadImdb = !imdbId.isNullOrBlank()
        lastLoadedHadTitle = !title.isNullOrBlank()
        activeRequestKey = requestToken
        activeJob?.cancel()

        val embedded = EmbeddedStreamStore.find(videoId, season, episode)
        if (embedded.isNotEmpty()) {
            val first = embedded.first()
            _uiState.value = StreamsUiState(
                requestToken = requestToken,
                groups = listOf(
                    AddonStreamGroup(
                        addonName = first.addonName,
                        addonId = first.addonId,
                        streams = embedded,
                        isLoading = false
                    )
                ),
                isAnyLoading = false,
                autoPlayStream = embedded.firstOrNull { it.playableDirectUrl != null }
            )
            return
        }

        val prepared = prepareStreamQuery(
            type = type,
            videoId = videoId,
            season = season,
            episode = episode,
            title = title,
            year = year,
            originalLanguage = originalLanguage,
            imdbId = imdbId
        )

        if (prepared.scrapers.isEmpty() && prepared.addons.isEmpty()) {
            _uiState.value = StreamsUiState(
                requestToken = requestToken,
                isAnyLoading = false,
                emptyStateReason = StreamsEmptyStateReason.NoCompatibleAddons
            )
            return
        }

        val initialGroups = buildInitialGroups(prepared)

        _uiState.value = StreamsUiState(
            requestToken = requestToken,
            groups = initialGroups,
            isAnyLoading = true,
            emptyStateReason = null
        )

        activeJob = scope.launch {
            executeStreamTasks(prepared) { completion ->
                _uiState.update { current ->
                    val updatedGroups = current.groups.map { group ->
                        if (group.addonId != completion.addonId) {
                            group
                        } else {
                            val mergedStreams = if (prepared.isLiveTv || prepared.isCustomId) {
                                (group.streams + completion.streams)
                            } else {
                                (group.streams + completion.streams).sortedForGroupedDisplay()
                            }
                            group.copy(
                                streams = mergedStreams,
                                isLoading = false,
                                error = if (mergedStreams.isEmpty()) completion.error else null
                            )
                        }
                    }

                    val stillLoading = updatedGroups.any { it.isLoading }
                    val allAvailable = updatedGroups.flatMap { it.streams }
                    val bestAutoPlay = current.autoPlayStream ?: allAvailable.firstOrNull { it.playableDirectUrl != null }

                    current.copy(
                        groups = updatedGroups,
                        isAnyLoading = stillLoading,
                        autoPlayStream = bestAutoPlay,
                        emptyStateReason = if (!stillLoading && allAvailable.isEmpty()) {
                            StreamsEmptyStateReason.NoStreamsFound
                        } else null
                    )
                }
            }
        }
    }

    /**
     * Fetches streams in an isolated coroutine without mutating [uiState] or cancelling
     * any foreground stream loading (used by background batch episode downloads).
     */
    suspend fun fetchStreamsSnapshot(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        originalLanguage: String? = null,
        imdbId: String? = null,
        timeoutMs: Long = 35_000L
    ): List<StreamItem> {
        EmbeddedStreamStore.find(videoId, season, episode).takeIf { it.isNotEmpty() }?.let { return it }
        val prepared = prepareStreamQuery(
            type = type,
            videoId = videoId,
            season = season,
            episode = episode,
            title = title,
            year = year,
            originalLanguage = originalLanguage,
            imdbId = imdbId
        )
        if (prepared.scrapers.isEmpty() && prepared.addons.isEmpty()) return emptyList()

        val collected = java.util.Collections.synchronizedList(mutableListOf<StreamItem>())
        withTimeoutOrNull(timeoutMs) {
            executeStreamTasks(prepared) { completion ->
                if (completion.streams.isNotEmpty()) {
                    collected.addAll(completion.streams)
                }
            }
        }
        val snapshot = synchronized(collected) { collected.toList() }
        return if (prepared.isLiveTv || prepared.isCustomId) {
            snapshot
        } else {
            snapshot.sortedForGroupedDisplay()
        }
    }

    private data class PreparedStreamQuery(
        val rawVideoId: String,
        val normType: String,
        val isCustomId: Boolean,
        val isLiveTv: Boolean,
        val cleanTmdbId: String,
        val effectiveOriginalLanguage: String?,
        val season: Int?,
        val episode: Int?,
        val title: String?,
        val year: Int?,
        val imdbId: String?,
        val scrapers: List<com.euthopiar.core.js.PluginScraper>,
        val addons: List<com.euthopiar.core.addons.ManagedAddon>
    )

    private fun prepareStreamQuery(
        type: String,
        videoId: String,
        season: Int?,
        episode: Int?,
        title: String?,
        year: Int?,
        originalLanguage: String?,
        imdbId: String?
    ): PreparedStreamQuery {
        val normType = normalizePluginType(type)
        val isCustomId = isCustomStremioAddonId(videoId)
        val isLiveTv = normType == "live" || normType == "channel" || normType == "live_tv" || (normType == "tv" && isCustomId)
        val cleanTmdbId = if (isLiveTv) videoId.trim() else pluginContentId(videoId, season, episode)
        val effectiveOriginalLanguage = originalLanguage ?: if (normType == "anime") "ja" else null

        val storage = JsPluginStorage.getInstanceOrNull()
        // A custom (non-TMDB/IMDb) id can only be cross-matched by title, so plugins need one.
        val canCrossMatch = isCustomId && !isLiveTv && !title.isNullOrBlank()
        val scrapers = if (isLiveTv || (isCustomId && !canCrossMatch)) emptyList() else (storage?.getEnabledScrapersForType(normType) ?: emptyList())
        val addonRepo = com.euthopiar.core.addons.AddonRepository.getInstanceOrNull()
        val targetAddonType = if (isLiveTv) "live" else normType
        val ownAddons = addonRepo?.getEnabledAddonsForType(targetAddonType, cleanTmdbId) ?: emptyList()
        val addons = if (canCrossMatch) {
            // The source's own addon first, then addons that may know the title under an IMDb id.
            val others = addonRepo?.getEnabledAddonsForType(targetAddonType, "").orEmpty()
                .filter { other -> ownAddons.none { it.manifestUrl == other.manifestUrl } }
            ownAddons + others
        } else ownAddons

        return PreparedStreamQuery(
            rawVideoId = videoId.trim(),
            normType = normType,
            isCustomId = isCustomId,
            isLiveTv = isLiveTv,
            cleanTmdbId = cleanTmdbId,
            effectiveOriginalLanguage = effectiveOriginalLanguage,
            season = season,
            episode = episode,
            title = title,
            year = year,
            imdbId = imdbId,
            scrapers = scrapers,
            addons = addons
        )
    }

    private fun buildInitialGroups(prepared: PreparedStreamQuery): List<AddonStreamGroup> {
        val scraperGroups = prepared.scrapers.map { scraper ->
            AddonStreamGroup(
                addonName = scraper.name,
                addonId = "plugin:${scraper.id}",
                streams = emptyList(),
                isLoading = true
            )
        }
        val addonGroups = prepared.addons.map { addon ->
            AddonStreamGroup(
                addonName = addon.displayTitle,
                addonId = addon.streamAddonInstanceId(addon.manifest?.id ?: addon.displayTitle),
                streams = emptyList(),
                isLoading = true
            )
        }
        // Addons that serve the title's own id come before plugins that had to match it by title.
        return if (prepared.isCustomId) addonGroups + scraperGroups else scraperGroups + addonGroups
    }

    private suspend fun executeStreamTasks(
        prepared: PreparedStreamQuery,
        onCompletion: (StreamLoadCompletion.PluginScraper) -> Unit
    ) {
        coroutineScope {
            val normType = prepared.normType
            val isCustomId = prepared.isCustomId
            val isLiveTv = prepared.isLiveTv
            val cleanTmdbId = prepared.cleanTmdbId
            val effectiveOriginalLanguage = prepared.effectiveOriginalLanguage
            val season = prepared.season
            val episode = prepared.episode
            val title = prepared.title
            val year = prepared.year
            val imdbId = prepared.imdbId
            val scrapers = prepared.scrapers
            val addons = prepared.addons

            val totalTasks = scrapers.size + addons.size
            val completions = Channel<StreamLoadCompletion>(capacity = Channel.BUFFERED)

            val baseId = if (isLiveTv || isCustomId) cleanTmdbId else cleanTmdbId.substringBefore(':')
            val isTv = !isLiveTv && (normType == "series" || normType == "tv")

            // Asks one Stremio addon for streams of [streamId], trusting its answer as is.
            fun launchAddonRequest(
                addon: com.euthopiar.core.addons.ManagedAddon,
                addonId: String,
                targetType: String,
                perAddonStreamId: String
            ) {
                launch(Dispatchers.IO) {
                    try {
                        val url = com.euthopiar.core.addons.buildAddonResourceUrl(
                            manifestUrl = addon.manifestUrl,
                            resource = "stream",
                            type = targetType,
                            id = perAddonStreamId,
                            extraPathSegment = null
                        )
                        val response = withTimeoutOrNull(20_000L) {
                            com.euthopiar.core.js.network.httpRequestRaw("GET", url, emptyMap(), "", followRedirects = true)
                        }
                        android.util.Log.d("StreamsRepo", "addon=${addon.displayTitle} GET $url -> ${response?.status} (${response?.body?.length ?: 0} bytes)")
                        val streamItems = if (response != null && response.status in 200..299 && response.body.isNotBlank()) {
                            StreamParser.parse(
                                payload = response.body,
                                addonName = addon.displayTitle,
                                addonId = addonId,
                                addonLogo = addon.manifest?.logoUrl,
                                originalLanguage = effectiveOriginalLanguage
                            ).filter { item ->
                                !item.directPlaybackUrl.isNullOrBlank() || item.isTorrentStream || item.externalOpenUrl != null
                            }
                        } else emptyList()

                        // An addon is asked for one exact id (its own, or the title's IMDb id), so its
                        // answer is trusted as is, the way Stremio and Nuvio do. Title-guessing only
                        // applies to plugins that search by name.
                        val verifiedStreams = streamItems.map { item ->
                            if (item.matchScore <= 0.0) {
                                item.copy(matchScore = 1.0, isLive = item.isLive || isLiveTv)
                            } else {
                                item.copy(isLive = item.isLive || isLiveTv)
                            }
                        }

                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = addon.displayTitle,
                                streams = verifiedStreams,
                                error = null
                            )
                        )
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.CancellationException) throw t
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = addon.displayTitle,
                                streams = emptyList(),
                                error = t.localizedMessage ?: "Failed to resolve addon streams"
                            )
                        )
                    }
                }
            }

            fun addonResourceFor(addon: com.euthopiar.core.addons.ManagedAddon) =
                addon.manifest?.resources?.firstOrNull { it.name.equals("stream", ignoreCase = true) }

            fun addonTargetType(addon: com.euthopiar.core.addons.ManagedAddon, isSeries: Boolean): String {
                val declaredTypes = (addonResourceFor(addon)?.types?.takeIf { it.isNotEmpty() } ?: addon.manifest?.types.orEmpty())
                    .map { it.lowercase() }
                return when {
                    isLiveTv -> listOf("tv", "channel", "live", "live_tv").firstOrNull { it in declaredTypes } ?: "tv"
                    normType == "anime" && ("anime" in declaredTypes) -> "anime"
                    isSeries -> when {
                        normType == "other" && "other" in declaredTypes && isCustomId -> "other"
                        "series" in declaredTypes -> "series"
                        "tv" in declaredTypes -> "tv"
                        normType in declaredTypes -> normType
                        "other" in declaredTypes -> "other"
                        else -> "series"
                    }
                    normType == "movie" -> when {
                        "movie" in declaredTypes -> "movie"
                        "movies" in declaredTypes -> "movies"
                        "other" in declaredTypes -> "other"
                        else -> "movie"
                    }
                    else -> listOf(normType, "movie", "other").firstOrNull { it in declaredTypes } ?: normType
                }
            }

            // Like Nuvio: an addon whose id prefixes cover the title's own id is asked for that exact id
            // straight away, without waiting on TMDB/IMDb lookups.
            val rawId = prepared.rawVideoId
            val rawIsSeries = !isLiveTv && (normType == "tv" || normType == "series" || (season != null && episode != null && season > 0))
            val eagerAddonUrls = mutableSetOf<String>()
            if (!isLiveTv) {
                addons.forEach { addon ->
                    val prefixes = addonResourceFor(addon)?.idPrefixes?.takeIf { it.isNotEmpty() }
                        ?: addon.manifest?.idPrefixes.orEmpty()
                    // No declared prefixes means the addon serves any id (a custom id included), as in Nuvio.
                    val servesRawId = if (prefixes.isEmpty()) isCustomId else prefixes.any { rawId.startsWith(it, ignoreCase = true) }
                    if (!servesRawId) return@forEach
                    val id = if (rawIsSeries && season != null && episode != null && season > 0 &&
                        rawId.count { it == ':' } < 2 && !rawId.endsWith(":$season:$episode")
                    ) "$rawId:$season:$episode" else rawId
                    eagerAddonUrls += addon.manifestUrl
                    launchAddonRequest(
                        addon,
                        addon.streamAddonInstanceId(addon.manifest?.id ?: addon.displayTitle),
                        addonTargetType(addon, rawIsSeries),
                        id
                    )
                }
            }

            val canonicalTmdbId: String
            val effectiveImdbId: String?
            val effectiveTitle: String?
            val effectiveYear: Int?
            var cachedEnriched: com.euthopiar.core.util.TmdbBridge.EnrichedMetadata? = null

            val crossMatchByTitle = isCustomId && !isLiveTv && !title.isNullOrBlank()
            if (isLiveTv || (isCustomId && !crossMatchByTitle)) {
                canonicalTmdbId = cleanTmdbId
                effectiveImdbId = null
                effectiveTitle = title
                effectiveYear = year
            } else {
                var resolvedTmdbId = if (baseId.startsWith("tt") && scrapers.isNotEmpty()) {
                    com.euthopiar.core.util.TmdbBridge.findTmdbIdByImdb(
                        client = com.euthopiar.core.network.DohDns.metadataClient,
                        imdbId = baseId,
                        isTv = isTv
                    ) ?: baseId
                } else {
                    baseId
                }

                if (resolvedTmdbId.startsWith("mal:", ignoreCase = true) ||
                    resolvedTmdbId.startsWith("jikan:", ignoreCase = true) ||
                    (!resolvedTmdbId.all { it.isDigit() } && !resolvedTmdbId.startsWith("tt"))
                ) {
                    if (!title.isNullOrBlank()) {
                        val searched = com.euthopiar.core.util.TmdbBridge.searchTmdbId(
                            client = com.euthopiar.core.network.DohDns.metadataClient,
                            title = title,
                            year = year,
                            isTv = isTv
                        )
                        if (searched != null) {
                            resolvedTmdbId = searched
                        }
                    }
                }

                canonicalTmdbId = resolvedTmdbId

                val canonicalImdbId = when {
                    !imdbId.isNullOrBlank() && imdbId.startsWith("tt") -> imdbId
                    baseId.startsWith("tt") -> baseId
                    canonicalTmdbId.all { it.isDigit() } -> com.euthopiar.core.util.TmdbBridge.resolveImdbId(
                        tmdbId = canonicalTmdbId,
                        isTv = isTv
                    )
                    else -> null
                }

                cachedEnriched = com.euthopiar.core.util.TmdbBridge.loadCachedEnrichedDetails(canonicalTmdbId, isTv = isTv)
                val preliminaryImdbId = canonicalImdbId?.takeIf { it.startsWith("tt") }
                    ?: cachedEnriched?.imdbId?.takeIf { it.startsWith("tt") }
                val needsLiveEnrichment = title.isNullOrBlank() ||
                    year == null ||
                    preliminaryImdbId.isNullOrBlank() ||
                    normType.equals("anime", ignoreCase = true)
                if (cachedEnriched == null &&
                    needsLiveEnrichment &&
                    (canonicalTmdbId.all { it.isDigit() } || canonicalTmdbId.startsWith("tt"))
                ) {
                    cachedEnriched = com.euthopiar.core.util.TmdbBridge.fetchEnrichedDetails(
                        client = com.euthopiar.core.network.DohDns.metadataClient,
                        tmdbId = canonicalTmdbId,
                        isTv = isTv,
                        providerName = "tmdb"
                    )
                }

                effectiveImdbId = canonicalImdbId?.takeIf { it.startsWith("tt") }
                    ?: cachedEnriched?.imdbId?.takeIf { it.startsWith("tt") }
                    ?: if (canonicalTmdbId.all { it.isDigit() }) {
                        com.euthopiar.core.util.TmdbBridge.resolveImdbId(
                            tmdbId = canonicalTmdbId,
                            isTv = isTv
                        )
                    } else null
                effectiveTitle = title ?: cachedEnriched?.title
                effectiveYear = year ?: cachedEnriched?.year
            }

            val isAnime = !isLiveTv && (normType == "anime" || effectiveOriginalLanguage.equals("ja", ignoreCase = true))
            val absoluteEpisode = if (!isLiveTv && season != null && episode != null) {
                val shouldCalculate = isAnime || (cachedEnriched?.isAnime == true)
                if (shouldCalculate) {
                    com.euthopiar.core.util.TmdbBridge.resolveAnimeAbsoluteEpisode(
                        tmdbId = canonicalTmdbId,
                        imdbId = effectiveImdbId,
                        season = season,
                        episode = episode,
                        seasonEpisodeCounts = cachedEnriched?.seasonEpisodeCounts ?: emptyMap()
                    )
                } else null
            } else null

            val effectiveAddonId = effectiveImdbId ?: canonicalTmdbId
            val addonStreamId = if (!isLiveTv && season != null && episode != null && season > 0) "$effectiveAddonId:$season:$episode" else effectiveAddonId

            val streamHints = cachedEnriched?.toMatchHints(
                isTv = isTv,
                season = season,
                episode = episode,
                absoluteEpisode = absoluteEpisode
            ) ?: com.euthopiar.core.model.MatchHints(
                tmdbId = canonicalTmdbId.toIntOrNull() ?: 0,
                imdbId = effectiveImdbId,
                type = if (isAnime) com.euthopiar.core.model.ContentType.ANIME else if (isTv) com.euthopiar.core.model.ContentType.TV_SERIES else com.euthopiar.core.model.ContentType.MOVIE,
                titles = setOfNotNull(effectiveTitle).filter { it.isNotBlank() }.toSet(),
                year = effectiveYear,
                season = season,
                episode = episode,
                absoluteEpisode = absoluteEpisode
            )

            // Concurrently query each enabled JS scraper using 3-tier priority scheduling
            // Tier 0: Euthopiar Official Plugins (0ms)
            // Tier 1: Healthy non-anime-specialist 3rd-party scrapers (150ms yield when official present)
            // Tier 2: Degraded scrapers or anime-specialist 3rd-party scrapers on non-anime lookups (400ms yield)
            val isAnimeLookup = normType.equals("anime", ignoreCase = true)
            val hasOfficial = scrapers.any { it.isOfficialEuthopiar }
            val prioritizedScrapers = scrapers.map { scraper ->
                val tier = when {
                    scraper.isOfficialEuthopiar -> 0
                    !isAnimeLookup && scraper.isAnimeSpecialized -> 2
                    PluginRuntime.isScraperDegraded(scraper.id) -> 2
                    else -> 1
                }
                scraper to tier
            }.sortedBy { it.second }
            val hasTier0Or1 = prioritizedScrapers.any { it.second <= 1 }

            prioritizedScrapers.forEach { (scraper, tier) ->
                val addonId = "plugin:${scraper.id}"
                val jsMediaType = when {
                    normType.equals("movie", ignoreCase = true) && (season == null || season <= 0) -> "movie"
                    scraper.supportedTypes.any { it.equals("tv", ignoreCase = true) } -> "tv"
                    scraper.supportedTypes.any { it.equals("series", ignoreCase = true) } -> "tv"
                    else -> normType.lowercase()
                }
                launch(Dispatchers.IO) {
                    try {
                        if (isCustomId && !(canonicalTmdbId.all { it.isDigit() } || canonicalTmdbId.startsWith("tt"))) {
                            // The title could not be matched to a TMDB/IMDb id, so a plugin has nothing to look up.
                            completions.trySend(
                                StreamLoadCompletion.PluginScraper(
                                    addonId = addonId,
                                    addonName = scraper.name,
                                    streams = emptyList(),
                                    error = null
                                )
                            )
                            return@launch
                        }
                        if (tier == 1 && hasOfficial) {
                            delay(150L)
                        } else if (tier == 2 && hasTier0Or1) {
                            delay(400L)
                        }
                        val results = withTimeoutOrNull(120_000L) {
                            PluginRuntime.executePlugin(
                                code = scraper.code,
                                tmdbId = canonicalTmdbId,
                                mediaType = jsMediaType,
                                season = season,
                                episode = episode,
                                scraperId = scraper.id,
                                imdbId = effectiveImdbId,
                                absoluteEpisode = absoluteEpisode,
                                title = effectiveTitle,
                                year = effectiveYear,
                                repoId = scraper.canonicalRepoId,
                                originalTitle = cachedEnriched?.originalTitle,
                                alternativeTitles = cachedEnriched?.alternativeTitles ?: emptySet(),
                                tvdbId = cachedEnriched?.tvdbId,
                                seasonYear = season?.let { cachedEnriched?.seasonYears?.get(it) },
                                seasonName = season?.let { cachedEnriched?.seasonNames?.get(it) },
                                malId = cachedEnriched?.malId,
                                anilistId = cachedEnriched?.anilistId,
                                romajiTitle = cachedEnriched?.romajiTitle,
                                englishTitle = cachedEnriched?.englishTitle,
                                seasonSpecificTitle = season?.let { cachedEnriched?.seasonSpecificTitles?.get(it)?.firstOrNull() },
                                isOfficial = scraper.isOfficialEuthopiar
                            )
                        } ?: emptyList()

                        val streamItems = results.map { res ->
                            res.toStreamItem(
                                scraper = scraper,
                                addonName = scraper.name,
                                addonId = addonId,
                                originalLanguage = effectiveOriginalLanguage
                            )
                        }
                        val verifiedStreams = com.euthopiar.core.matcher.MatchScorer.filterAndRankStreams(streamHints, streamItems)
                            

                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = scraper.name,
                                streams = verifiedStreams,
                                error = null
                            )
                        )
                    } catch (t: Throwable) {
                        if (t is kotlinx.coroutines.CancellationException) throw t
                        completions.trySend(
                            StreamLoadCompletion.PluginScraper(
                                addonId = addonId,
                                addonName = scraper.name,
                                streams = emptyList(),
                                error = t.localizedMessage ?: "Failed to resolve streams"
                            )
                        )
                    }
                }
            }

            // Concurrently query each enabled Stremio addon
            addons.forEach { addon ->
                if (addon.manifestUrl in eagerAddonUrls) return@forEach
                val addonId = addon.streamAddonInstanceId(addon.manifest?.id ?: addon.displayTitle)
                val streamResource = addon.manifest?.resources?.firstOrNull { it.name.equals("stream", ignoreCase = true) }
                val streamTypes = streamResource?.types?.takeIf { it.isNotEmpty() } ?: addon.manifest?.types.orEmpty()
                val declaredTypes = streamTypes.map { it.lowercase() }
                val effectivePrefixes = if (!streamResource?.idPrefixes.isNullOrEmpty()) {
                    streamResource!!.idPrefixes
                } else {
                    addon.manifest?.idPrefixes.orEmpty()
                }
                val addonSupportsTt = effectivePrefixes.isEmpty() || effectivePrefixes.any { it.startsWith("tt", ignoreCase = true) }
                val matchesPrefixes = effectivePrefixes.any { prefix ->
                    cleanTmdbId.startsWith(prefix, ignoreCase = true) ||
                    (prefix.endsWith(":") && cleanTmdbId.startsWith(prefix.removeSuffix(":"), ignoreCase = true))
                }
                val isSeries = !isLiveTv && (normType == "tv" || normType == "series" || (season != null && episode != null && season > 0))

                val perAddonStreamId = when {
                    isLiveTv -> cleanTmdbId
                    matchesPrefixes || (isCustomId && !addonSupportsTt) -> {
                        if (isSeries && season != null && episode != null && season > 0 && !cleanTmdbId.endsWith(":$season:$episode")) {
                            "$cleanTmdbId:$season:$episode"
                        } else {
                            cleanTmdbId
                        }
                    }
                    !effectiveImdbId.isNullOrBlank() && effectiveImdbId.startsWith("tt") && addonSupportsTt -> {
                        if (isSeries && season != null && episode != null && season > 0 && !effectiveImdbId.endsWith(":$season:$episode")) {
                            "$effectiveImdbId:$season:$episode"
                        } else {
                            effectiveImdbId
                        }
                    }
                    // A custom id means nothing to an addon that doesn't serve it, and the title
                    // could not be matched to an IMDb id for it either: nothing to ask.
                    isCustomId -> null
                    else -> addonStreamId
                }

                val targetType = addonTargetType(addon, isSeries)

                if (perAddonStreamId == null) {
                    completions.trySend(
                        StreamLoadCompletion.PluginScraper(
                            addonId = addonId,
                            addonName = addon.displayTitle,
                            streams = emptyList(),
                            error = null
                        )
                    )
                    return@forEach
                }

                launchAddonRequest(addon, addonId, targetType, perAddonStreamId)
            }

            repeat(totalTasks) {
                val completion = completions.receive()
                if (completion is StreamLoadCompletion.PluginScraper) {
                    onCompletion(completion)
                }
            }
        }
    }

    fun reload(
        type: String,
        videoId: String,
        season: Int? = null,
        episode: Int? = null,
        title: String? = null,
        year: Int? = null,
        imdbId: String? = null
    ) {
        load(type, videoId, season, episode, title, year, forceRefresh = true, imdbId = imdbId)
    }

    fun clear() {
        activeJob?.cancel()
        activeJob = null
        activeRequestKey = null
        _uiState.value = StreamsUiState()
    }
}
