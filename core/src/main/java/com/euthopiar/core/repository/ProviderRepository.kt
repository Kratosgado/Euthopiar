package com.euthopiar.core.repository

import com.euthopiar.core.addons.*
import com.euthopiar.core.matcher.MatchScorer
import com.euthopiar.core.model.*
import com.euthopiar.core.network.DohDns
import com.euthopiar.core.registry.PluginRegistry
import com.euthopiar.core.util.TmdbBridge
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient

private const val GLOBAL_TMDB_SEARCH_TIMEOUT_MS = 6_000L
private const val GLOBAL_PLUGIN_SEARCH_TIMEOUT_MS = 3_500L
private const val GLOBAL_ADDON_SEARCH_TIMEOUT_MS = 4_000L
private const val GLOBAL_SECONDARY_SEARCH_CAP_MS = 4_500L
private val NORMALIZE_TITLE_PUNCT_REGEX = Regex("""[:'\u2019\-.,!?/]+""")
private val MULTI_SPACE_REGEX = Regex("""\s+""")

data class GlobalSearchSnapshot(
    val items: List<MediaItem>,
    val isRefining: Boolean
)

internal fun normalizeSearchTitle(title: String): String = title
    .lowercase(java.util.Locale.US)
    .replace(NORMALIZE_TITLE_PUNCT_REGEX, " ")
    .replace(MULTI_SPACE_REGEX, " ")
    .trim()

internal fun deduplicateSearchResults(items: List<MediaItem>): List<MediaItem> {
    val seenIds = HashSet<String>(items.size * 2)
    val seenTitleYears = HashSet<String>(items.size * 2)
    return items.filter { item ->
        val normalizedId = item.id
            .lowercase(java.util.Locale.US)
            .trim()
            .removePrefix("tmdb:")
            .removePrefix("tmdb/")
        if (!seenIds.add("${item.type.name}|$normalizedId")) return@filter false

        val year = item.year
        val normTitle = normalizeSearchTitle(item.title)
        if (year != null && year > 1900 && normTitle.isNotEmpty()) {
            if (!seenTitleYears.add("${item.type.name}|$normTitle|$year")) return@filter false
        }
        true
    }
}

/**
 * High-level unified data broker connecting ViewModels and UI layers to active or global streaming providers.
 */
open class ProviderRepository(
    val registry: PluginRegistry = PluginRegistry.Default
) {
    private val searchGate = Semaphore(permits = 6)
    internal var metadataClientFactory: () -> OkHttpClient = { DohDns.metadataClient }
    val activePlugin: StateFlow<UniversalPlugin> get() = registry.activePlugin
    val plugins: StateFlow<List<UniversalPlugin>> get() = registry.plugins

    /**
     * Fetches the home catalog rows. Fetches canonical TMDB core rows first (Trending, Popular),
     * then dynamically fetches and appends enabled Stremio addon catalog rails.
     */
    suspend fun getHomeCatalog(): List<CatalogRow> = withContext(Dispatchers.IO) {
        coroutineScope {
            val tmdbDeferred = async {
                try {
                    TmdbBridge.fetchHomeCatalogForRegions(metadataClientFactory())
                } catch (_: Exception) {
                    emptyList<CatalogRow>()
                }
            }
            val stremioDeferred = async {
                if (TmdbBridge.activeRegionPresets == listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)) {
                    withTimeoutOrNull(5_000L) {
                        fetchStremioCatalogRails(offset = 0, limit = 6, perCatalogTimeoutMs = 4_500L)
                    } ?: emptyList()
                } else {
                    emptyList()
                }
            }
            val tmdbRows = tmdbDeferred.await()
            val stremioRows = stremioDeferred.await()
            val fallbackRows = if (tmdbRows.isEmpty() && stremioRows.isEmpty()) {
                withTimeoutOrNull(5_000L) {
                    fetchStremioCatalogRails(offset = 0, limit = 6, perCatalogTimeoutMs = 4_500L)
                } ?: emptyList()
            } else {
                emptyList()
            }
            tmdbRows + stremioRows + fallbackRows
        }
    }

    /**
     * Fetches dedicated Anime catalog rows from TMDB Discover plus any enabled Stremio anime catalogs.
     */
    open suspend fun getAnimeCatalog(): List<CatalogRow> = withContext(Dispatchers.IO) {
        coroutineScope {
            val tmdbDeferred = async {
                try {
                    TmdbBridge.fetchAnimeCatalog(metadataClientFactory())
                } catch (_: Exception) {
                    emptyList<CatalogRow>()
                }
            }
            val stremioAnimeDeferred = async {
                withTimeoutOrNull(5_000L) {
                    val addonRepo = com.euthopiar.core.addons.AddonRepository.getInstanceOrNull()
                        ?: return@withTimeoutOrNull emptyList()
                    val readyAddons = addonRepo.uiState.value.addons.filter { it.enabled && it.manifest != null }
                    if (readyAddons.isEmpty()) return@withTimeoutOrNull emptyList()
                    val animeDefs = com.euthopiar.core.addons.buildHomeCatalogDefinitions(readyAddons)
                        .filter { def ->
                            def.type.equals("anime", ignoreCase = true) ||
                                def.defaultTitle.contains("anime", ignoreCase = true) ||
                                def.catalogName.contains("anime", ignoreCase = true)
                        }
                        .take(4)
                    animeDefs.map { def ->
                        async(Dispatchers.IO) {
                            try {
                                withTimeoutOrNull(4_500L) {
                                    val resp = com.euthopiar.core.js.network.httpRequestRaw(
                                        "GET", def.buildCatalogUrl(), emptyMap(), "", followRedirects = true
                                    )
                                    if (resp.status in 200..299 && resp.body.isNotBlank()) {
                                        val parsed = com.euthopiar.core.addons.HomeCatalogParser.parseCatalog(
                                            payload = resp.body, addonName = def.addonName, maxItems = 20
                                        )
                                        if (parsed.isNotEmpty()) {
                                            CatalogRow(
                                                title = def.defaultTitle,
                                                items = parsed,
                                                subtitle = def.addonName,
                                                eyebrow = "ANIME"
                                            )
                                        } else null
                                    } else null
                                }
                            } catch (_: Exception) { null }
                        }
                    }.awaitAll().filterNotNull()
                } ?: emptyList()
            }
            val tmdbRows = tmdbDeferred.await()
            val stremioRows = stremioAnimeDeferred.await()
            (tmdbRows + stremioRows).distinctBy { it.title.trim().lowercase() }
        }
    }

    /**
     * Progressively loads batches of extra catalog rails for smooth infinite-scrolling.
     * Supports both progressive TMDB genres and Stremio catalog pagination.
     */
    suspend fun getProgressiveHomeRails(offset: Int, limit: Int = 4): List<CatalogRow> = withContext(Dispatchers.IO) {
        if (TmdbBridge.activeRegionPresets != listOf(com.euthopiar.core.model.ContentRegionPreset.GLOBAL)) {
            return@withContext emptyList()
        }
        val tmdbRails = try {
            TmdbBridge.fetchProgressiveRails(metadataClientFactory(), offset, limit)
        } catch (_: Exception) {
            emptyList<CatalogRow>()
        }

        if (tmdbRails.isNotEmpty()) {
            tmdbRails
        } else {
            // Load subsequent Stremio catalog rails if TMDB rails have been exhausted
            val stremioOffset = 6 + (offset - 38).coerceAtLeast(0)
            fetchStremioCatalogRails(offset = stremioOffset, limit = limit)
        }
    }

    private suspend fun fetchStremioCatalogRails(
        offset: Int,
        limit: Int,
        perCatalogTimeoutMs: Long = 10_000L
    ): List<CatalogRow> = withContext(Dispatchers.IO) {
        val addonRepo = com.euthopiar.core.addons.AddonRepository.getInstanceOrNull() ?: return@withContext emptyList()
        val enabledAddons = addonRepo.uiState.value.addons.filter { it.enabled }
        if (enabledAddons.isEmpty()) return@withContext emptyList()

        val readyAddons = enabledAddons.map { addon ->
            if (addon.manifest == null) {
                try {
                    addonRepo.refreshAddon(addon.manifestUrl)
                    addonRepo.uiState.value.addons.firstOrNull { it.manifestUrl == addon.manifestUrl } ?: addon
                } catch (_: Exception) {
                    addon
                }
            } else {
                addon
            }
        }.filter { it.manifest != null }

        if (readyAddons.isEmpty()) return@withContext emptyList()

        val allDefs = com.euthopiar.core.addons.buildHomeCatalogDefinitions(readyAddons)
        val targetDefs = allDefs.drop(offset).take(limit)
        if (targetDefs.isEmpty()) return@withContext emptyList()

        coroutineScope {
            val deferred = targetDefs.map { def ->
                async(Dispatchers.IO) {
                    try {
                        withTimeoutOrNull(perCatalogTimeoutMs) {
                            val url = def.buildCatalogUrl()
                            val response = com.euthopiar.core.js.network.httpRequestRaw("GET", url, emptyMap(), "", followRedirects = true)
                            if (response.status in 200..299 && response.body.isNotBlank()) {
                                val parsed = com.euthopiar.core.addons.HomeCatalogParser.parseCatalog(
                                    payload = response.body,
                                    addonName = def.addonName,
                                    maxItems = 20
                                )
                                if (parsed.isNotEmpty()) {
                                    CatalogRow(
                                        title = def.defaultTitle,
                                        items = parsed,
                                        subtitle = def.addonName,
                                        eyebrow = def.type.uppercase()
                                    )
                                } else null
                            } else null
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            deferred.awaitAll().filterNotNull()
        }
    }

    /**
     * Executes a search for [query].
     * First queries TMDB multi-search to guarantee rich canonical posters, release years,
     * ratings, and media types. Concurrently queries registered plugins and Stremio addons
     * under bounded timeouts, placing TMDB first and deduplicating matching titles.
     *
     * @param includePluginsAndAddons For global search only. When false, only TMDB is queried.
     * @param includeAdult For global search only. Passed to TMDB as `include_adult`.
     */
    suspend fun search(
        query: String,
        isGlobal: Boolean = false,
        includePluginsAndAddons: Boolean = true,
        includeAdult: Boolean = false,
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (!isGlobal) {
            val currentPlugin = registry.activePlugin.value
            return@withContext currentPlugin.search(query).map { item ->
                if (item.provider == null) item.copy(provider = currentPlugin.name) else item
            }
        }

        coroutineScope {
            val tmdbDeferred = launchTmdbGlobalSearch(query, includeAdult)
            val secondaryDeferred = launchSecondaryGlobalSearches(query, includePluginsAndAddons)
            val tmdbItems = tmdbDeferred.await()
            val secondaryItems = withTimeoutOrNull(GLOBAL_SECONDARY_SEARCH_CAP_MS) {
                secondaryDeferred.await()
            } ?: emptyList()
            deduplicateSearchResults(tmdbItems + secondaryItems)
        }
    }

    /**
     * Progressive global search flow: emits canonical TMDB results immediately as soon as
     * TMDB responds while plugins and Stremio addons finish in parallel under a bounded cap.
     */
    open fun searchGlobalProgressive(
        query: String,
        includePluginsAndAddons: Boolean = true,
        includeAdult: Boolean = false,
    ): Flow<GlobalSearchSnapshot> = channelFlow {
        val tmdbDeferred = launchTmdbGlobalSearch(query, includeAdult)
        val secondaryDeferred = launchSecondaryGlobalSearches(query, includePluginsAndAddons)

        val tmdbItems = tmdbDeferred.await()
        if (tmdbItems.isNotEmpty() && !secondaryDeferred.isCompleted) {
            send(
                GlobalSearchSnapshot(
                    items = deduplicateSearchResults(tmdbItems),
                    isRefining = true
                )
            )
        }

        val secondaryItems = withTimeoutOrNull(GLOBAL_SECONDARY_SEARCH_CAP_MS) {
            secondaryDeferred.await()
        } ?: emptyList()

        send(
            GlobalSearchSnapshot(
                items = deduplicateSearchResults(tmdbItems + secondaryItems),
                isRefining = false
            )
        )
    }

    private fun CoroutineScope.launchTmdbGlobalSearch(query: String, includeAdult: Boolean): Deferred<List<MediaItem>> =
        async(Dispatchers.IO) {
            try {
                withTimeoutOrNull(GLOBAL_TMDB_SEARCH_TIMEOUT_MS) {
                    TmdbBridge.searchMulti(metadataClientFactory(), query, includeAdult = includeAdult)
                } ?: emptyList()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                emptyList()
            }
        }

    private fun CoroutineScope.launchSecondaryGlobalSearches(
        query: String,
        includePluginsAndAddons: Boolean
    ): Deferred<List<MediaItem>> =
        async(Dispatchers.IO) {
            if (!includePluginsAndAddons) return@async emptyList()
            val registered = registry.plugins.value
            val pluginDeferreds = registered.map { plugin ->
                async(Dispatchers.IO) {
                    searchGate.withPermit {
                        try {
                            withTimeoutOrNull(GLOBAL_PLUGIN_SEARCH_TIMEOUT_MS) {
                                plugin.search(query).map { item ->
                                    if (item.provider == null) item.copy(provider = plugin.name) else item
                                }
                            } ?: emptyList()
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            emptyList()
                        }
                    }
                }
            }

            val searchDefs = com.euthopiar.core.addons.AddonRepository.getInstanceOrNull()?.let { repo ->
                com.euthopiar.core.addons.buildSearchCatalogDefinitions(repo.uiState.value.addons)
            } ?: emptyList()

            val stremioDeferreds = searchDefs.map { def ->
                async(Dispatchers.IO) {
                    try {
                        withTimeoutOrNull(GLOBAL_ADDON_SEARCH_TIMEOUT_MS) {
                            val url = def.buildCatalogUrl(search = query)
                            val response = com.euthopiar.core.js.network.httpRequestRaw("GET", url, emptyMap(), "", followRedirects = true)
                            if (response.status in 200..299 && response.body.isNotBlank()) {
                                com.euthopiar.core.addons.HomeCatalogParser.parseCatalog(
                                    payload = response.body,
                                    addonName = def.addonName
                                )
                            } else emptyList()
                        } ?: emptyList()
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        emptyList()
                    }
                }
            }

            stremioDeferreds.awaitAll().flatten() + pluginDeferreds.awaitAll().flatten()
        }

    private fun resolveMetaTypeForAddon(manifest: AddonManifest, mediaType: MediaType, rawTypeFromUrl: String?): String? {
        val metaRes = manifest.resources.firstOrNull { it.name.equals("meta", ignoreCase = true) }
        val declaredTypes = (metaRes?.types?.ifEmpty { manifest.types } ?: manifest.types).map { it.lowercase() }

        if (rawTypeFromUrl != null && (declaredTypes.isEmpty() || declaredTypes.contains(rawTypeFromUrl.lowercase()))) {
            return rawTypeFromUrl.lowercase()
        }

        return when (mediaType) {
            MediaType.LIVE_TV -> {
                if (declaredTypes.isEmpty()) "tv"
                else listOf("tv", "channel", "live").firstOrNull { it in declaredTypes } ?: "tv"
            }
            MediaType.TV_SERIES -> {
                if (declaredTypes.isEmpty()) "series"
                else listOf("series", "tv", "other").firstOrNull { it in declaredTypes } ?: "series"
            }
            MediaType.MOVIE -> {
                if (declaredTypes.isEmpty()) "movie"
                else listOf("movie", "movies", "other").firstOrNull { it in declaredTypes } ?: "movie"
            }
            MediaType.ANIME -> {
                if (declaredTypes.isEmpty()) "anime"
                else listOf("anime", "series", "tv", "movie", "other").firstOrNull { it in declaredTypes } ?: "anime"
            }
        }
    }

    private fun isCustomStremioAddonId(id: String): Boolean {
        val clean = id.trim()
        if (clean.isBlank()) return false
        if (clean.all { it.isDigit() }) return false
        if (clean.startsWith("tt", ignoreCase = true)) return false
        val knownPrefixes = listOf("tmdb:", "imdb:", "mal:", "jikan:", "kitsu:", "anilist:", "tmdb/")
        if (knownPrefixes.any { clean.startsWith(it, ignoreCase = true) }) return false
        return true
    }

    /**
     * Loads media details for [mediaItem].
     *
     * @param mediaItem The media item to inspect.
     * @param providerName Optional provider name override; falls back to [MediaItem.provider], then active provider.
     */
    suspend fun getDetails(
        mediaItem: MediaItem,
        providerName: String? = null,
        fallbackTitle: String? = null,
        fallbackPosterUrl: String? = null,
        preferredSeason: Int? = null
    ): MediaDetail = withContext(Dispatchers.IO) {
        val targetName = providerName ?: mediaItem.provider
        val cleanId = mediaItem.id.removePrefix("tmdb:").removePrefix("tmdb/").trim()
        val baseId = cleanId.substringBefore(':').trim()

        val rawTypeFromUrl = if (mediaItem.url.startsWith("stremio_type:")) {
            mediaItem.url.removePrefix("stremio_type:").trim()
        } else null

        val addonRepo = com.euthopiar.core.addons.AddonRepository.getInstanceOrNull()
        val allAddons = addonRepo?.uiState?.value?.addons.orEmpty()
        val enabledAddons = allAddons.filter { it.enabled && it.manifest != null }

        val matchesInstalledAddon = targetName != null && allAddons.any {
            it.displayTitle.equals(targetName, ignoreCase = true) ||
            it.manifest?.name.equals(targetName, ignoreCase = true) ||
            it.manifest?.id.equals(targetName, ignoreCase = true)
        }

        val metaSupportingAddons = enabledAddons.mapNotNull { addon ->
            val manifest = addon.manifest ?: return@mapNotNull null
            val resolvedType = resolveMetaTypeForAddon(manifest, mediaItem.type, rawTypeFromUrl) ?: return@mapNotNull null
            if (manifest.supportsResource("meta", resolvedType, mediaItem.id)) {
                addon to resolvedType
            } else null
        }.sortedByDescending { (addon, _) ->
            if (targetName != null && (
                addon.displayTitle.equals(targetName, ignoreCase = true) ||
                addon.manifest?.name.equals(targetName, ignoreCase = true) ||
                addon.manifest?.id.equals(targetName, ignoreCase = true)
            )) 1 else 0
        }

        val isStremioAddon = matchesInstalledAddon || metaSupportingAddons.isNotEmpty() ||
            targetName?.contains("catalog", ignoreCase = true) == true ||
            targetName?.contains("stremio", ignoreCase = true) == true ||
            targetName?.contains("nuvio", ignoreCase = true) == true ||
            mediaItem.provider?.contains("catalog", ignoreCase = true) == true ||
            mediaItem.provider?.contains("stremio", ignoreCase = true) == true ||
            mediaItem.provider?.contains("nuvio", ignoreCase = true) == true

        // Step 1: Direct Addon meta First
        if (metaSupportingAddons.isNotEmpty()) {
            for ((addon, metaType) in metaSupportingAddons) {
                val metaUrl = com.euthopiar.core.addons.buildAddonResourceUrl(
                    manifestUrl = addon.manifestUrl,
                    resource = "meta",
                    type = metaType,
                    id = mediaItem.id
                )
                val response = runCatching {
                    com.euthopiar.core.js.network.httpRequestRaw("GET", metaUrl, emptyMap(), "", followRedirects = true)
                }.getOrNull()

                if (response != null && response.status in 200..299 && response.body.isNotBlank()) {
                    val parsed = runCatching {
                        com.euthopiar.core.addons.AddonMetaParser.parseMeta(
                            payload = response.body,
                            addonName = addon.displayTitle
                        )
                    }.getOrNull()
                    if (parsed != null) {
                        val effectiveImdb = parsed.imdbId?.takeIf { it.startsWith("tt") }
                            ?: baseId.takeIf { it.startsWith("tt") }

                        if (!effectiveImdb.isNullOrBlank() && mediaItem.type != MediaType.LIVE_TV) {
                            val isTv = parsed.type == MediaType.TV_SERIES || parsed.type == MediaType.ANIME
                            val needsTmdbSupplement = parsed.cast.isEmpty() ||
                                parsed.logoUrl.isNullOrBlank() ||
                                parsed.recommendations.isEmpty()
                            if (needsTmdbSupplement) {
                                runCatching {
                                    val cached = TmdbBridge.loadCachedEnrichedDetails(effectiveImdb, isTv)
                                    val enriched = cached ?: if (!TmdbBridge.isQuotaLimited()) {
                                        val client = metadataClientFactory()
                                        val tmdbId = TmdbBridge.findTmdbIdByImdb(client, effectiveImdb, isTv) ?: effectiveImdb
                                        TmdbBridge.fetchEnrichedDetails(client, tmdbId, isTv, "tmdb")
                                    } else null
                                    if (enriched != null) {
                                        return@withContext parsed.copy(
                                            cast = if (parsed.cast.isNotEmpty()) parsed.cast else enriched.cast,
                                            recommendations = if (parsed.recommendations.isNotEmpty()) parsed.recommendations else enriched.recommendations,
                                            trailerUrl = parsed.trailerUrl ?: enriched.trailerUrl,
                                            logoUrl = parsed.logoUrl ?: enriched.logoUrl,
                                            genres = if (parsed.genres.isNotEmpty()) parsed.genres else enriched.genres,
                                            directors = if (parsed.directors.isNotEmpty()) parsed.directors else enriched.directors
                                        )
                                    }
                                }
                            }
                        }
                        return@withContext parsed
                    }
                }
            }
        }

        val isCustomId = isCustomStremioAddonId(mediaItem.id)
        val isLiveOrCustom = mediaItem.type == MediaType.LIVE_TV || isCustomId

        if (isLiveOrCustom) {
            val effTitle = mediaItem.title.takeIf { it.isNotBlank() && !it.equals("Media Details", ignoreCase = true) }
                ?: fallbackTitle?.takeIf { it.isNotBlank() && !it.equals("Media Details", ignoreCase = true) }
                ?: mediaItem.id
            val effPoster = mediaItem.posterUrl ?: fallbackPosterUrl
            val nonTmdbTarget = targetName?.takeUnless { it.equals("tmdb", ignoreCase = true) }
            val nonTmdbItemProvider = mediaItem.provider?.takeUnless { it.equals("tmdb", ignoreCase = true) }
            val matchedAddon = allAddons.firstOrNull { addon ->
                addon.manifest?.supportsResource("stream", if (mediaItem.type == MediaType.LIVE_TV) "tv" else "movie", mediaItem.id) == true ||
                addon.manifest?.supportsResource("meta", if (mediaItem.type == MediaType.LIVE_TV) "tv" else "movie", mediaItem.id) == true
            }
            val effProvider = nonTmdbTarget ?: nonTmdbItemProvider ?: matchedAddon?.displayTitle ?: "Stremio"
            return@withContext MediaDetail(
                id = mediaItem.id,
                title = effTitle,
                url = mediaItem.url.ifBlank { "stremio_type:${if (mediaItem.type == MediaType.LIVE_TV) "tv" else "movie"}" },
                posterUrl = effPoster,
                backdropUrl = effPoster,
                type = mediaItem.type,
                year = mediaItem.year,
                synopsis = "Live channel / custom stream details.",
                provider = effProvider,
                episodes = listOf(
                    EpisodeItem(
                        id = mediaItem.id,
                        title = effTitle,
                        seasonNumber = 0,
                        episodeNumber = 1,
                        data = mediaItem.id,
                        thumbnail = effPoster
                    )
                )
            )
        }

        // Step 2: Fallback for Catalog-Only Addons (like CyberFlix) & TMDB Targets
        val isTmdbTarget = targetName.equals("tmdb", ignoreCase = true) ||
            mediaItem.provider.equals("tmdb", ignoreCase = true) ||
            baseId.startsWith("tt") ||
            isStremioAddon ||
            (baseId.all { it.isDigit() } && baseId.isNotEmpty() && (targetName.isNullOrBlank() || targetName.equals("No Provider", ignoreCase = true)))

        if (isTmdbTarget) {
            val isTv = mediaItem.type == MediaType.TV_SERIES || mediaItem.type == MediaType.ANIME
            val metadataClient = metadataClientFactory()
            val resolvedTmdbId = if (baseId.startsWith("tt")) {
                TmdbBridge.findTmdbIdByImdb(
                    client = metadataClient,
                    imdbId = baseId,
                    isTv = isTv
                ) ?: baseId
            } else {
                baseId
            }

            var enriched = TmdbBridge.fetchEnrichedDetails(
                client = metadataClient,
                tmdbId = resolvedTmdbId,
                isTv = isTv,
                providerName = "tmdb"
            )

            // Addon catalog fallback (Nuvio Catalog first, Cinemeta secondary) if TMDB returns null and ID is tt...
            if (enriched == null && baseId.startsWith("tt")) {
                val addonType = if (isTv) "series" else "movie"
                val nuvioCatalogAddon = enabledAddons.firstOrNull { addon ->
                    addon.manifestUrl.contains("catalog.nuvio", ignoreCase = true) ||
                        addon.displayTitle.contains("Nuvio Catalog", ignoreCase = true) ||
                        addon.manifest?.name?.contains("Nuvio Catalog", ignoreCase = true) == true
                }
                val nuvioUrl = com.euthopiar.core.addons.buildAddonResourceUrl(
                    manifestUrl = nuvioCatalogAddon?.manifestUrl ?: com.euthopiar.core.addons.AddonRepository.DEFAULT_CATALOG_MANIFEST_URL,
                    resource = "meta",
                    type = addonType,
                    id = baseId
                )
                val nuvioResp = runCatching {
                    com.euthopiar.core.js.network.httpRequestRaw("GET", nuvioUrl, emptyMap(), "", followRedirects = true)
                }.getOrNull()
                if (nuvioResp != null && nuvioResp.status in 200..299 && nuvioResp.body.isNotBlank()) {
                    val nuvioDetail = runCatching {
                        com.euthopiar.core.addons.AddonMetaParser.parseMeta(
                            payload = nuvioResp.body,
                            addonName = "Nuvio Catalog"
                        )
                    }.getOrNull()
                    if (nuvioDetail != null) {
                        return@withContext nuvioDetail
                    }
                }

                val cinemetaUrl = "https://v3-cinemeta.strem.io/meta/$addonType/$baseId.json"
                val cinemetaResp = runCatching {
                    com.euthopiar.core.js.network.httpRequestRaw("GET", cinemetaUrl, emptyMap(), "", followRedirects = true)
                }.getOrNull()
                if (cinemetaResp != null && cinemetaResp.status in 200..299 && cinemetaResp.body.isNotBlank()) {
                    val cinemetaDetail = runCatching {
                        com.euthopiar.core.addons.AddonMetaParser.parseMeta(
                            payload = cinemetaResp.body,
                            addonName = "Cinemeta"
                        )
                    }.getOrNull()
                    if (cinemetaDetail != null) {
                        return@withContext cinemetaDetail
                    }
                }
            }

            if (enriched != null) {
                val safeTmdbId = enriched.tmdbId.ifBlank { resolvedTmdbId }
                val episodes: List<EpisodeItem> = if (isTv) {
                    val targetSeason = preferredSeason?.takeIf { it in enriched.seasonNumbers }
                        ?: if (1 in enriched.seasonNumbers) 1 else enriched.seasonNumbers.firstOrNull()
                    val seasonsMap = if (targetSeason != null) {
                        TmdbBridge.fetchTmdbSeasons(
                            client = metadataClient,
                            tmdbId = safeTmdbId,
                            seasons = listOf(targetSeason)
                        )
                    } else emptyMap()
                    val epList = mutableListOf<EpisodeItem>()
                    for (sNum in enriched.seasonNumbers.sorted()) {
                        val seasonEpisodes = seasonsMap[sNum] ?: TmdbBridge.getCachedSeason(safeTmdbId, sNum)
                        if (!seasonEpisodes.isNullOrEmpty()) {
                            for ((eNum, epDetail) in seasonEpisodes.entries.sortedBy { it.key }) {
                                epList.add(
                                    EpisodeItem(
                                        id = "$safeTmdbId:$sNum:$eNum",
                                        title = epDetail.name.ifBlank { "Episode $eNum" },
                                        seasonNumber = sNum,
                                        episodeNumber = eNum,
                                        data = "$safeTmdbId:$sNum:$eNum",
                                        thumbnail = epDetail.stillUrl,
                                        description = epDetail.overview,
                                        duration = epDetail.duration
                                    )
                                )
                            }
                        } else {
                            val epCount = (enriched.seasonEpisodeCounts[sNum] ?: 1).coerceAtLeast(1)
                            for (eNum in 1..epCount) {
                                epList.add(
                                    EpisodeItem(
                                        id = "$safeTmdbId:$sNum:$eNum",
                                        title = "Episode $eNum",
                                        seasonNumber = sNum,
                                        episodeNumber = eNum,
                                        data = "$safeTmdbId:$sNum:$eNum",
                                        thumbnail = enriched.backdropUrl,
                                        description = null,
                                        duration = null
                                    )
                                )
                            }
                        }
                    }
                    epList
                } else emptyList()

                return@withContext MediaDetail(
                    id = safeTmdbId,
                    title = enriched.title,
                    url = mediaItem.url,
                    posterUrl = enriched.posterUrl,
                    backdropUrl = enriched.backdropUrl,
                    type = mediaItem.type,
                    year = enriched.year,
                    synopsis = enriched.synopsis,
                    genres = enriched.genres,
                    duration = enriched.duration,
                    episodes = episodes,
                    rating = enriched.rating,
                    contentRating = enriched.contentRating,
                    provider = "tmdb",
                    cast = enriched.cast,
                    logoUrl = enriched.logoUrl,
                    imdbId = enriched.imdbId,
                    rottenTomatoesRating = enriched.rottenTomatoesRating,
                    recommendations = enriched.recommendations,
                    trailerUrl = enriched.trailerUrl,
                    directors = enriched.directors
                )
            } else {
                return@withContext MediaDetail(
                    id = cleanId.ifBlank { mediaItem.id },
                    title = mediaItem.title.ifBlank { "Media Details" },
                    url = mediaItem.url,
                    posterUrl = mediaItem.posterUrl,
                    backdropUrl = mediaItem.backdropUrl,
                    type = mediaItem.type,
                    year = mediaItem.year,
                    synopsis = "No synopsis available.",
                    provider = "tmdb"
                )
            }
        }
        val targetPlugin = targetName?.let { registry.getPlugin(it) } ?: registry.activePlugin.value
        val rawDetail = targetPlugin.getDetails(mediaItem)

        // Enrich details with trailer, logo, cast, genres, and TMDB bridge metadata if needed
        val needsEnrichment = (
            rawDetail.trailerUrl.isNullOrBlank() ||
            rawDetail.logoUrl.isNullOrBlank() ||
            rawDetail.cast.isEmpty() ||
            rawDetail.genres.isEmpty() ||
            rawDetail.imdbId.isNullOrBlank() ||
            rawDetail.rottenTomatoesRating.isNullOrBlank() ||
            rawDetail.rating.isNullOrBlank() ||
            ((rawDetail.type == MediaType.TV_SERIES || rawDetail.type == MediaType.ANIME) && (rawDetail.episodes.isEmpty() || rawDetail.episodes.all { it.thumbnail.isNullOrBlank() }))
        )

        if (needsEnrichment) {
            try {
                val isTv = rawDetail.type == MediaType.TV_SERIES ||
                           rawDetail.type == MediaType.ANIME ||
                           rawDetail.title.contains("Season", ignoreCase = true) ||
                           rawDetail.title.contains("Series", ignoreCase = true)
                val cleanTitle = cleanReleaseTitle(rawDetail.title.ifBlank { mediaItem.title })
                val year = rawDetail.year ?: Regex("""(19|20)\d{2}""").find(rawDetail.title)?.value?.toIntOrNull()

                val cleanRawId = rawDetail.id.removePrefix("tmdb:").removePrefix("tmdb/").trim()
                val cleanMediaId = mediaItem.id.removePrefix("tmdb:").removePrefix("tmdb/").trim()
                val rawBaseId = cleanRawId.substringBefore(':').trim()
                val mediaBaseId = cleanMediaId.substringBefore(':').trim()

                val metadataClient = metadataClientFactory()
                var tmdbId = if (rawBaseId.all { it.isDigit() } && rawBaseId.isNotEmpty()) {
                    rawBaseId
                } else if (mediaBaseId.all { it.isDigit() } && mediaBaseId.isNotEmpty()) {
                    mediaBaseId
                } else if (rawBaseId.startsWith("tt")) {
                    TmdbBridge.findTmdbIdByImdb(metadataClient, rawBaseId, isTv)
                } else if (mediaBaseId.startsWith("tt")) {
                    TmdbBridge.findTmdbIdByImdb(metadataClient, mediaBaseId, isTv)
                } else {
                    TmdbBridge.searchTmdbId(
                        client = metadataClient,
                        title = cleanTitle,
                        year = year,
                        isTv = isTv
                    )
                }

                var enriched = if (!tmdbId.isNullOrBlank()) {
                    TmdbBridge.fetchEnrichedDetails(
                        client = metadataClient,
                        tmdbId = tmdbId,
                        isTv = isTv,
                        providerName = targetName ?: "unknown"
                    )
                } else null

                // If numeric ID lookup failed to enrich (e.g. provider ID was internal digits, not a valid TMDB ID),
                // fall back to searchTmdbId by title and year!
                if (enriched == null) {
                    val searchedId = TmdbBridge.searchTmdbId(
                        client = metadataClient,
                        title = cleanTitle,
                        year = year,
                        isTv = isTv
                    )
                    if (!searchedId.isNullOrBlank() && searchedId != tmdbId) {
                        tmdbId = searchedId
                        enriched = TmdbBridge.fetchEnrichedDetails(
                            client = metadataClient,
                            tmdbId = searchedId,
                            isTv = isTv,
                            providerName = targetName ?: "unknown"
                        )
                    }
                }

                if (enriched != null) {
                    val safeTmdbId = enriched.tmdbId.ifBlank { tmdbId ?: rawDetail.id }
                    // Bridge episodes with TMDB metadata & thumbnails (lazy single-season fetch + placeholders)
                    val episodes: List<EpisodeItem> = if (isTv && enriched.seasonNumbers.isNotEmpty()) {
                        try {
                            val targetSeason = preferredSeason?.takeIf { it in enriched.seasonNumbers }
                                ?: if (1 in enriched.seasonNumbers) 1 else enriched.seasonNumbers.firstOrNull()
                            val seasonsMap = if (targetSeason != null) {
                                TmdbBridge.fetchTmdbSeasons(
                                    client = metadataClient,
                                    tmdbId = safeTmdbId,
                                    seasons = listOf(targetSeason)
                                )
                            } else emptyMap()
                            if (rawDetail.episodes.size > 1 && rawDetail.episodes.any { it.episodeNumber > 1 }) {
                                // Enrich existing scraped episodes whose season is fetched or cached
                                rawDetail.episodes.map { ep ->
                                    val epMap = seasonsMap[ep.seasonNumber]
                                        ?: TmdbBridge.getCachedSeason(safeTmdbId, ep.seasonNumber)
                                    val epDetail = epMap?.get(ep.episodeNumber)
                                    if (epDetail != null) {
                                        ep.copy(
                                            title = epDetail.name.ifBlank { ep.title },
                                            thumbnail = epDetail.stillUrl ?: ep.thumbnail ?: enriched.backdropUrl,
                                            description = epDetail.overview ?: ep.description ?: enriched.synopsis,
                                            duration = epDetail.duration ?: ep.duration
                                        )
                                    } else {
                                        ep
                                    }
                                }
                            } else {
                                // Scraped page had only batch pack or single dummy ep; populate full episodic list from TMDB
                                val baseData = rawDetail.episodes.firstOrNull()?.data ?: rawDetail.url.ifBlank { rawDetail.id }
                                val generated = mutableListOf<EpisodeItem>()
                                for (sNum in enriched.seasonNumbers.sorted()) {
                                    val seasonEpisodes = seasonsMap[sNum] ?: TmdbBridge.getCachedSeason(safeTmdbId, sNum)
                                    if (!seasonEpisodes.isNullOrEmpty()) {
                                        for ((eNum, epDetail) in seasonEpisodes.entries.sortedBy { it.key }) {
                                            generated.add(
                                                EpisodeItem(
                                                    id = "${rawDetail.id}_${sNum}_$eNum",
                                                    title = epDetail.name.ifBlank { "Episode $eNum" },
                                                    seasonNumber = sNum,
                                                    episodeNumber = eNum,
                                                    data = "$baseData?season=$sNum&episode=$eNum",
                                                    thumbnail = epDetail.stillUrl ?: enriched.backdropUrl,
                                                    description = epDetail.overview ?: enriched.synopsis,
                                                    duration = epDetail.duration
                                                )
                                            )
                                        }
                                    } else {
                                        val epCount = (enriched.seasonEpisodeCounts[sNum] ?: 1).coerceAtLeast(1)
                                        for (eNum in 1..epCount) {
                                            generated.add(
                                                EpisodeItem(
                                                    id = "${rawDetail.id}_${sNum}_$eNum",
                                                    title = "Episode $eNum",
                                                    seasonNumber = sNum,
                                                    episodeNumber = eNum,
                                                    data = "$baseData?season=$sNum&episode=$eNum",
                                                    thumbnail = enriched.backdropUrl,
                                                    description = null,
                                                    duration = null
                                                )
                                            )
                                        }
                                    }
                                }
                                if (generated.isNotEmpty()) generated else rawDetail.episodes
                            }
                        } catch (_: Throwable) {
                            rawDetail.episodes
                        }
                    } else {
                        rawDetail.episodes
                    }

                    // Determine if title should be sanitized to canonical TMDB title
                    val isTitleTorrentJunk = rawDetail.title.contains(Regex("""(?i)\b(2160p|1080p|720p|hevc|remux|bluray|dovi|hdr|ddp|truehd)\b"""))
                    val finalTitle = if (isTitleTorrentJunk && enriched.title.isNotBlank()) enriched.title else rawDetail.title

                    val effectiveRt = rawDetail.rottenTomatoesRating 
                        ?: enriched.rottenTomatoesRating 
                        ?: (rawDetail.rating ?: enriched.rating)?.toDoubleOrNull()?.let { score ->
                            if (score > 0.0) {
                                val pct = ((score * 10.0) + 2.0).coerceIn(42.0, 98.0).toInt()
                                "$pct%"
                            } else null
                        }

                    return@withContext rawDetail.copy(
                        title = finalTitle,
                        trailerUrl = enriched.trailerUrl ?: (rawDetail.trailerUrl?.takeIf { !it.contains("short") && !it.contains("vertical") }),
                        logoUrl = rawDetail.logoUrl ?: enriched.logoUrl,
                        backdropUrl = enriched.backdropUrl ?: rawDetail.backdropUrl,
                        synopsis = rawDetail.synopsis?.ifBlank { enriched.synopsis } ?: enriched.synopsis,
                        cast = if (rawDetail.cast.isNotEmpty()) rawDetail.cast else enriched.cast,
                        directors = if (rawDetail.directors.isNotEmpty()) rawDetail.directors else enriched.directors,
                        genres = if (rawDetail.genres.isNotEmpty()) rawDetail.genres else enriched.genres,
                        rating = rawDetail.rating ?: enriched.rating,
                        rottenTomatoesRating = effectiveRt,
                        contentRating = rawDetail.contentRating ?: enriched.contentRating,
                        duration = rawDetail.duration ?: enriched.duration,
                        year = rawDetail.year ?: enriched.year,
                        imdbId = rawDetail.imdbId ?: enriched.imdbId,
                        recommendations = if (rawDetail.recommendations.isNotEmpty()) rawDetail.recommendations else enriched.recommendations,
                        episodes = episodes
                    )
                }
            } catch (_: Throwable) {}
        }

        rawDetail
    }

    /**
     * Overload to load details directly by [mediaId], [type], and optional [providerName].
     */
    suspend fun getDetails(
        mediaId: String,
        type: MediaType = MediaType.MOVIE,
        providerName: String? = null,
        fallbackTitle: String? = null,
        fallbackPosterUrl: String? = null,
        preferredSeason: Int? = null
    ): MediaDetail {
        val dummy = MediaItem(
            id = mediaId,
            title = fallbackTitle.orEmpty(),
            url = "stremio_type:${if (type == MediaType.LIVE_TV) "tv" else if (type == MediaType.TV_SERIES) "series" else "movie"}",
            posterUrl = fallbackPosterUrl,
            type = type,
            provider = providerName
        )
        return getDetails(dummy, providerName, fallbackTitle, fallbackPosterUrl, preferredSeason)
    }

    /**
     * Checks whether [seasonNumber] for [detail] already has real episode metadata cached or populated.
     */
    fun isSeasonLoaded(detail: MediaDetail, seasonNumber: Int): Boolean {
        val cleanId = detail.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").substringBefore(':').substringBefore('/').trim()
        val resolvedCachedId = if (cleanId.isNotEmpty() && cleanId.all { it.isDigit() }) {
            cleanId
        } else {
            detail.imdbId?.let { TmdbBridge.getCachedEnrichedDetails(it, isTv = true)?.tmdbId } ?: cleanId
        }
        if (TmdbBridge.getCachedSeason(resolvedCachedId, seasonNumber) != null ||
            TmdbBridge.getCachedSeason(cleanId, seasonNumber) != null
        ) {
            return true
        }
        return detail.episodes.any { ep ->
            ep.seasonNumber == seasonNumber && (
                !ep.description.isNullOrBlank() ||
                    (ep.title.isNotBlank() && ep.title != "Episode ${ep.episodeNumber}")
                )
        }
    }

    /**
     * Lazily fetches TMDB episode metadata for [seasonNumber] and merges it into [detail].
     */
    suspend fun loadSeasonEpisodes(
        detail: MediaDetail,
        seasonNumber: Int
    ): MediaDetail = withContext(Dispatchers.IO) {
        if (seasonNumber <= 0) return@withContext detail
        if (detail.type != MediaType.TV_SERIES && detail.type != MediaType.ANIME) return@withContext detail

        val metadataClient = metadataClientFactory()
        val cleanId = detail.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").substringBefore(':').substringBefore('/').trim()
        val numericTmdbId = if (cleanId.isNotEmpty() && cleanId.all { it.isDigit() }) {
            cleanId
        } else {
            val imdbCandidate = detail.imdbId?.trim()?.takeIf { it.startsWith("tt") }
                ?: cleanId.takeIf { it.startsWith("tt") }
            if (!imdbCandidate.isNullOrBlank()) {
                TmdbBridge.getCachedEnrichedDetails(imdbCandidate, isTv = true)?.tmdbId
                    ?.takeIf { it.isNotBlank() && it.all { c -> c.isDigit() } }
                    ?: if (!TmdbBridge.isQuotaLimited()) {
                        TmdbBridge.findTmdbIdByImdb(metadataClient, imdbCandidate, isTv = true)
                    } else null
            } else null
        }

        if (numericTmdbId.isNullOrBlank()) return@withContext detail

        val seasonsMap = TmdbBridge.fetchTmdbSeasons(metadataClient, numericTmdbId, listOf(seasonNumber))
        val epMap = seasonsMap[seasonNumber] ?: return@withContext detail
        if (epMap.isEmpty()) return@withContext detail

        val existingForSeason = detail.episodes.filter { it.seasonNumber == seasonNumber }
        val updatedEpisodes = if (existingForSeason.isNotEmpty()) {
            val existingEpNums = existingForSeason.map { it.episodeNumber }.toSet()
            val mapped = detail.episodes.map { ep ->
                if (ep.seasonNumber == seasonNumber) {
                    val epDetail = epMap[ep.episodeNumber]
                    if (epDetail != null) {
                        ep.copy(
                            title = epDetail.name.ifBlank { ep.title },
                            thumbnail = epDetail.stillUrl ?: ep.thumbnail,
                            description = epDetail.overview ?: ep.description,
                            duration = epDetail.duration ?: ep.duration
                        )
                    } else {
                        ep
                    }
                } else {
                    ep
                }
            }
            val extra = epMap.entries
                .filter { it.key !in existingEpNums }
                .sortedBy { it.key }
                .map { (eNum, epDetail) ->
                    EpisodeItem(
                        id = "$numericTmdbId:$seasonNumber:$eNum",
                        title = epDetail.name.ifBlank { "Episode $eNum" },
                        seasonNumber = seasonNumber,
                        episodeNumber = eNum,
                        data = "$numericTmdbId:$seasonNumber:$eNum",
                        thumbnail = epDetail.stillUrl ?: detail.backdropUrl,
                        description = epDetail.overview,
                        duration = epDetail.duration
                    )
                }
            mapped + extra
        } else {
            val generated = epMap.entries
                .sortedBy { it.key }
                .map { (eNum, epDetail) ->
                    EpisodeItem(
                        id = "$numericTmdbId:$seasonNumber:$eNum",
                        title = epDetail.name.ifBlank { "Episode $eNum" },
                        seasonNumber = seasonNumber,
                        episodeNumber = eNum,
                        data = "$numericTmdbId:$seasonNumber:$eNum",
                        thumbnail = epDetail.stillUrl ?: detail.backdropUrl,
                        description = epDetail.overview,
                        duration = epDetail.duration
                    )
                }
            detail.episodes + generated
        }

        detail.copy(
            episodes = updatedEpisodes.sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        )
    }

    /**
     * Asynchronously loads cast members for a given media item without blocking details loading.
     */
    suspend fun getCast(
        mediaId: String,
        imdbId: String? = null,
        type: MediaType = MediaType.MOVIE,
        providerName: String? = null
    ): List<CastMember> = withContext(Dispatchers.IO) {
        val targetName = providerName
        val targetPlugin = targetName?.let { registry.getPlugin(it) } ?: registry.activePlugin.value
        try {
            targetPlugin.fetchCast(mediaId, imdbId, type)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Resolves playable streams and subtitle tracks.
     *
     * @param episodeData The episode identifier/payload string.
     * @param providerName Optional provider name override; falls back to active provider.
     */
    suspend fun getStreamLinks(
        episodeData: String,
        providerName: String? = null,
        mediaType: String? = null,
        imdbId: String? = null,
        title: String? = null,
        year: Int? = null
    ): StreamResult = withContext(Dispatchers.IO) {
        val streams = mutableListOf<StreamSource>()
        val subtitles = mutableListOf<SubtitleTrack>()
        try {
            withTimeoutOrNull(30_000L) {
                getStreamFlow(
                    episodeData = episodeData,
                    providerName = providerName,
                    mediaType = mediaType,
                    imdbId = imdbId,
                    title = title,
                    year = year
                ).collect { emission ->
                    when (emission) {
                        is StreamEmission.SourceFound -> streams.add(emission.source)
                        is StreamEmission.SubtitleFound -> subtitles.add(emission.track)
                        else -> {}
                    }
                }
            }
        } catch (_: Exception) {}
        StreamResult(streams.distinctBy { it.url }, subtitles.distinctBy { it.url })
    }

    /**
     * Progressively streams resolved stream sources, subtitles, and server status events.
     */
    fun getStreamFlow(plugin: UniversalPlugin, mediaId: String, episodeData: String?): kotlinx.coroutines.flow.Flow<StreamEmission> =
        plugin.getStreamFlow(mediaId, episodeData)

    /**
     * Progressively streams resolved stream sources, subtitles, and server status events for an episode.
     * Concurrently queries all enabled JavaScript provider scrapers via unified StreamsRepository.
     */
    fun getStreamFlow(
        episodeData: String,
        providerName: String? = null,
        mediaType: String? = null,
        imdbId: String? = null,
        title: String? = null,
        year: Int? = null,
        originalLanguage: String? = null
    ): Flow<StreamEmission> = channelFlow {
        val cleanData = episodeData.removePrefix("tmdb:").removePrefix("tmdb/")
        val isLiveTvType = mediaType != null && (
            mediaType.equals("live", ignoreCase = true) ||
            mediaType.equals("channel", ignoreCase = true) ||
            mediaType.equals("live_tv", ignoreCase = true)
        )

        val (mediaId, season, episode) = if (isLiveTvType) {
            Triple(cleanData, null, null)
        } else {
            val parts = cleanData.split(":")
            val lastSeason = parts.getOrNull(parts.size - 2)?.toIntOrNull()
            val lastEpisode = parts.getOrNull(parts.size - 1)?.toIntOrNull()
            if (parts.size >= 3 && lastSeason != null && lastEpisode != null) {
                Triple(parts.dropLast(2).joinToString(":"), lastSeason, lastEpisode)
            } else if (parts.size == 2 && parts[0].toIntOrNull() != null && parts[1].toIntOrNull() != null) {
                Triple(cleanData, parts[0].toInt(), parts[1].toInt())
            } else {
                Triple(cleanData, null, null)
            }
        }
        val isTv = season != null && episode != null
        val resolvedType = mediaType ?: if (isTv) "tv" else "movie"

        // Delegate to unified StreamsRepository for concurrency limiting, type filtering & caching
        com.euthopiar.core.streams.StreamsRepository.load(
            type = resolvedType,
            videoId = mediaId,
            season = season,
            episode = episode,
            title = title,
            year = year,
            forceRefresh = true,
            originalLanguage = originalLanguage,
            imdbId = imdbId
        )

        val hasActiveDebrid = com.euthopiar.core.debrid.DebridManager.hasActiveDebrid()
        val p2pEnabled = com.euthopiar.core.p2p.P2pSettingsRepository.isP2pEnabled()
        val seenUrls = mutableSetOf<String>()
        var sawLoading = false
        com.euthopiar.core.streams.StreamsRepository.uiState
            .transformWhile { state ->
                emit(state)
                if (state.isAnyLoading || state.groups.any { it.isLoading }) {
                    sawLoading = true
                }
                val isFinished = (sawLoading || state.allStreams.isNotEmpty() || state.emptyStateReason != null) &&
                        !state.isAnyLoading && state.groups.none { it.isLoading }
                !isFinished
            }
            .collect { state ->
                for (group in state.groups) {
                    for (stream in group.streams) {
                        if (!com.euthopiar.core.p2p.P2pStreamPolicy.shouldIncludeStream(
                                isTorrentStream = stream.isTorrentStream,
                                p2pEnabled = p2pEnabled,
                                hasActiveDebrid = hasActiveDebrid
                            )
                        ) {
                            continue
                        }
                        val rawUrl = stream.playableDirectUrl ?: if (stream.isTorrentStream) stream.effectiveMagnetOrHash else null
                        val url = rawUrl ?: continue
                        if (seenUrls.add(url)) {
                            val rLabel = stream.quality ?: "Auto"
                            val hierarchyLabel = listOfNotNull(
                                stream.server?.trim()?.takeIf { it.isNotBlank() },
                                stream.subServer?.trim()?.takeIf { it.isNotBlank() && !it.equals(stream.server?.trim(), ignoreCase = true) }
                            ).joinToString(" › ")
                            val cleanServerName = when {
                                hierarchyLabel.isNotBlank() -> hierarchyLabel
                                stream.addonName.isNotBlank() -> "${stream.addonName} • ${stream.streamLabel}"
                                else -> stream.streamLabel
                            }
                            val serverLabel = if (stream.isTorrentStream) {
                                val tag = when {
                                    hasActiveDebrid && p2pEnabled -> "Debrid/P2P"
                                    hasActiveDebrid -> "Debrid"
                                    else -> "P2P"
                                }
                                "$cleanServerName ($tag)"
                            } else cleanServerName
                            val rawText = "${stream.name.orEmpty()} ${stream.title.orEmpty()} ${stream.quality.orEmpty()} ${stream.description.orEmpty()}"
                            val parsedHdr = stream.hdrType?.takeIf { it.isNotBlank() } ?: when {
                                rawText.contains("Dolby Vision", ignoreCase = true) || rawText.contains("DoVi", ignoreCase = true) || Regex("""\bDV\b""").containsMatchIn(rawText) -> "DV"
                                rawText.contains("HDR10+", ignoreCase = true) || rawText.contains("HDR10Plus", ignoreCase = true) -> "HDR10+"
                                rawText.contains("HDR10", ignoreCase = true) -> "HDR10"
                                Regex("""\bHDR\b""", RegexOption.IGNORE_CASE).containsMatchIn(rawText) -> "HDR"
                                rawText.contains("HLG", ignoreCase = true) -> "HLG"
                                else -> null
                            }
                            val parsedCodec = stream.codec?.takeIf { it.isNotBlank() } ?: when {
                                rawText.contains("AV1", ignoreCase = true) -> "AV1"
                                rawText.contains("HEVC", ignoreCase = true) || rawText.contains("H.265", ignoreCase = true) || rawText.contains("x265", ignoreCase = true) || rawText.contains("H265", ignoreCase = true) -> "HEVC"
                                rawText.contains("AVC", ignoreCase = true) || rawText.contains("H.264", ignoreCase = true) || rawText.contains("x264", ignoreCase = true) || rawText.contains("H264", ignoreCase = true) -> "AVC"
                                rawText.contains("VP9", ignoreCase = true) -> "VP9"
                                else -> null
                            }
                            val effectiveAddon = stream.addonName.ifBlank { stream.sourceName.orEmpty() }
                            val isM3u8Stream = stream.container == StreamContainer.HLS ||
                                stream.streamType?.equals("hls", ignoreCase = true) == true ||
                                stream.streamType?.equals("m3u8", ignoreCase = true) == true ||
                                url.contains(".m3u8", ignoreCase = true)
                            val resolvedContainer = if (stream.container != StreamContainer.AUTO) {
                                stream.container
                            } else if (isM3u8Stream) {
                                StreamContainer.HLS
                            } else {
                                StreamContainer.AUTO
                            }
                            val allSubs = (stream.externalSubtitles + stream.subtitles).distinctBy { it.url }
                            val subTracks = allSubs.map { sub ->
                                SubtitleTrack(
                                    language = sub.name ?: sub.language,
                                    url = sub.url,
                                    headers = sub.headers ?: emptyMap()
                                )
                            }

                            val src = StreamSource(
                                serverName = serverLabel,
                                url = url,
                                quality = stream.quality ?: "Auto",
                                isM3u8 = isM3u8Stream,
                                headers = stream.headers,
                                subtitles = subTracks,
                                infoHash = stream.infoHash,
                                seeders = stream.seeders,
                                fileIdx = stream.fileIdx,
                                addonId = stream.addonId,
                                season = season,
                                episode = episode,
                                responseHeaders = stream.responseHeaders,
                                resolutionLabel = rLabel,
                                matchScore = stream.matchScore,
                                size = stream.size,
                                isCached = if (hasActiveDebrid) stream.isCached else false,
                                hdrType = parsedHdr,
                                codec = parsedCodec,
                                addonName = effectiveAddon,
                                container = resolvedContainer,
                                trackers = stream.trackers,
                                isLive = stream.isLive || (mediaType != null && (mediaType.equals("live", ignoreCase = true) || mediaType.equals("channel", ignoreCase = true) || mediaType.equals("live_tv", ignoreCase = true))),
                                description = stream.description,
                                primaryServer = stream.server,
                                subServer = stream.subServer,
                                streamType = stream.streamType,
                                isAdaptive = stream.isAdaptive,
                                audioFormat = stream.audioFormat,
                                sourceType = stream.sourceType,
                                tags = stream.tags,
                                language = stream.audioLanguages.firstOrNull(),
                                isOfficialProvider = stream.isOfficialProvider
                            )
                            send(StreamEmission.SourceFound(src))
                            for (sub in subTracks) {
                                send(StreamEmission.SubtitleFound(sub))
                            }
                        }
                    }
                }
            }
    }

    /**
     * Resolves dedicated direct download options from the provider website.
     *
     * @param episodeData The media identifier (tmdbId or tmdbId:season:episode).
     * @param providerName Optional provider name override; falls back to active provider.
     */
    suspend fun getDownloadLinks(episodeData: String, providerName: String? = null): List<DownloadOption> = withContext(Dispatchers.IO) {
        val targetName = providerName
        if (targetName.isNullOrBlank() || targetName.equals("tmdb", ignoreCase = true) || targetName.equals("all", ignoreCase = true)) {
            val active = registry.activePlugin.value
            val direct = try {
                active.getDownloadLinks(episodeData)
            } catch (_: Throwable) {
                emptyList<DownloadOption>()
            }
            return@withContext direct.filter { it.url.isNotBlank() && it.url.startsWith("http") }.distinctBy { it.url }
        }
        val targetPlugin = targetName.let { registry.getPlugin(it) } ?: registry.activePlugin.value
        try {
            targetPlugin.getDownloadLinks(episodeData).filter { it.url.isNotBlank() && it.url.startsWith("http") }.distinctBy { it.url }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Resolves official studio clear logo URL for a media item.
     */
    suspend fun resolveLogo(mediaItem: MediaItem, providerName: String? = null): String? = withContext(Dispatchers.IO) {
        if (!mediaItem.logoUrl.isNullOrBlank()) return@withContext mediaItem.logoUrl
        val targetName = providerName ?: mediaItem.provider
        val targetPlugin = targetName?.let { registry.getPlugin(it) } ?: registry.activePlugin.value
        try {
            val logo = targetPlugin.resolveLogo(mediaItem)
            if (!logo.isNullOrBlank()) return@withContext logo
        } catch (_: Throwable) {}

        // Fallback to TMDB Bridge
        try {
            val metadataClient = metadataClientFactory()
            val isTv = mediaItem.type == MediaType.TV_SERIES || mediaItem.type == MediaType.ANIME
            val cleanId = mediaItem.id.removePrefix("tmdb:").removePrefix("tmdb/").trim()
            val tmdbId = if (cleanId.all { it.isDigit() } && cleanId.isNotEmpty()) {
                cleanId
            } else if (cleanId.startsWith("tt")) {
                TmdbBridge.findTmdbIdByImdb(metadataClient, cleanId, isTv)
            } else {
                val clean = cleanReleaseTitle(mediaItem.title)
                TmdbBridge.searchTmdbId(metadataClient, clean, mediaItem.year, isTv)
            }
            if (!tmdbId.isNullOrBlank()) {
                val logo = TmdbBridge.resolveLogo(metadataClient, tmdbId, isTv)
                if (!logo.isNullOrBlank()) return@withContext logo
            }
        } catch (_: Throwable) {}

        null
    }

    /**
     * Resolves enriched metadata for a hero carousel item via TMDB Bridge,
     * including studio clear logo, IMDb rating, Rotten Tomatoes rating, content rating, and release year.
     */
    suspend fun resolveHeroItem(mediaItem: MediaItem, providerName: String? = null): MediaItem = withContext(Dispatchers.IO) {
        val targetName = providerName ?: mediaItem.provider
        val targetPlugin = targetName?.let { registry.getPlugin(it) } ?: registry.activePlugin.value
        var currentItem = mediaItem

        val metadataClient = metadataClientFactory()
        val isTv = currentItem.type == MediaType.TV_SERIES || currentItem.type == MediaType.ANIME
        val cleanId = currentItem.id.removePrefix("tmdb:").removePrefix("tmdb/").trim()
        val tmdbId = if (cleanId.all { it.isDigit() } && cleanId.isNotEmpty()) {
            cleanId
        } else if (cleanId.startsWith("tt")) {
            TmdbBridge.findTmdbIdByImdb(metadataClient, cleanId, isTv)
        } else {
            val clean = cleanReleaseTitle(currentItem.title)
            TmdbBridge.searchTmdbId(metadataClient, clean, currentItem.year, isTv)
        }

        // 1. Enrich metadata & clear logo in a single TMDB call (append_to_response includes images)
        if (!tmdbId.isNullOrBlank()) {
            try {
                val enriched = TmdbBridge.fetchEnrichedDetails(metadataClient, tmdbId, isTv, targetPlugin.name)
                if (enriched != null) {
                    val currentPoster = currentItem.posterUrl
                    val upgradedPoster = if (!currentPoster.isNullOrBlank()) {
                        currentPoster.replace("/w500/", "/w780/")
                    } else {
                        enriched.posterUrl
                    }
                    val currentBackdrop = currentItem.backdropUrl
                    val upgradedBackdrop = if (!currentBackdrop.isNullOrBlank()) {
                        currentBackdrop.replace("/w500/", "/w1280/")
                    } else {
                        enriched.backdropUrl
                    }
                    currentItem = currentItem.withEnrichment(
                        year = enriched.year ?: currentItem.year,
                        rating = enriched.rating ?: currentItem.rating,
                        contentRating = enriched.contentRating ?: currentItem.contentRating,
                        rottenTomatoesRating = enriched.rottenTomatoesRating ?: currentItem.rottenTomatoesRating,
                        logoUrl = if (currentItem.logoUrl.isNullOrBlank()) enriched.logoUrl else currentItem.logoUrl,
                        posterUrl = upgradedPoster,
                        backdropUrl = upgradedBackdrop,
                        genres = if (currentItem.genres.isEmpty()) enriched.genres else currentItem.genres
                    )
                }
            } catch (_: Throwable) {}
        }

        // 2. Fallback to plugin resolveLogo only if logoUrl is still blank
        if (currentItem.logoUrl.isNullOrBlank()) {
            try {
                val logo = targetPlugin.resolveLogo(currentItem)
                val isBogusMetahub = logo?.contains(Regex("""metahub\.space/logo/medium/\d+/img\.png""")) == true
                if (!logo.isNullOrBlank() && !isBogusMetahub) {
                    currentItem = currentItem.copy(logoUrl = logo)
                }
            } catch (_: Throwable) {}
        }

        currentItem
    }

    private fun cleanReleaseTitle(title: String): String {
        var s = title
        s = s.replace(Regex("""(?i)^\s*(?:Download|Watch|Free|Online)\b"""), " ")
        s = s.replace(Regex("""\[.*?\]"""), " ")
        s = s.replace(Regex("""\((?:19|20)\d{2}\)"""), " ")
        s = s.replace(Regex("""\(.*?\)"""), " ")
        s = s.replace(Regex("""(?i)\b(?:4k|2160p|1080p|720p|480p|uhd|fhd|hd|bluray|blu-ray|web-dl|webrip|brrip|dvdrip|hdtv|remux|hevc|x265|x264|avc|10bit|hdr|dovi|sdr|aac|atmos|ddp|truehd|multi|dual\s*audio|multi\s*audio|hindi|english|telugu|tamil|season\s*\d+|s\d+e\d+|s\d+|series|complete|repack|proper|clean|cleaned|uncut|extended|unrated|imax)\b"""), " ")
        s = s.replace(Regex("""[._-]"""), " ")
        val cleaned = s.replace(Regex("""\s+"""), " ").trim()
        return if (cleaned.length >= 2) cleaned else title.replace(Regex("""\[.*?\]|\(.*?\)|[._-]"""), " ").replace(Regex("""\s+"""), " ").trim()
    }

    companion object Default : ProviderRepository(PluginRegistry.Default)
}
