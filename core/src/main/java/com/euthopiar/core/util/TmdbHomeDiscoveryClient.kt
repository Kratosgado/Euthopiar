package com.euthopiar.core.util

import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.StreamingProvider
import com.euthopiar.core.network.DohDns
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Additive Home discovery helper for regional streaming provider filtering and paginated
 * Catalog Rail sub-page loading (pages 1..10). Kept separate from the protected [TmdbBridge].
 */
object TmdbHomeDiscoveryClient {

    private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L
    const val MAX_EXPANDED_PAGES = 10
    private const val MAX_DISK_FILES = 160
    private const val MAX_MEMORY_ENTRIES = 80

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class DiskRowsSnapshot(
        val savedAtMs: Long,
        val rows: List<CatalogRow>
    )

    @Serializable
    private data class DiskItemsSnapshot(
        val savedAtMs: Long,
        val items: List<MediaItem>
    )

    @Volatile
    private var diskCacheDir: File? = null

    private val providerRowsCache = ConcurrentHashMap<String, Pair<Long, List<CatalogRow>>>()
    private val pageItemsCache = ConcurrentHashMap<String, Pair<Long, List<MediaItem>>>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Any?>>()

    private val defaultClient: OkHttpClient
        get() = DohDns.metadataClient.newBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    fun initDiskCache(cacheRootDir: File) {
        runCatching {
            val dir = File(File(cacheRootDir, TmdbBridge.DISK_CACHE_DIR_NAME), "home_discovery")
            if (!dir.exists()) dir.mkdirs()
            diskCacheDir = dir
        }
    }

    fun clearAllCaches() {
        providerRowsCache.clear()
        pageItemsCache.clear()
        val root = diskCacheDir ?: return
        runCatching {
            File(root, "providers").listFiles()?.forEach { runCatching { it.delete() } }
            File(root, "pages").listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> coalesce(key: String, block: suspend () -> T): T {
        inFlight[key]?.let { existing ->
            return try {
                existing.await() as T
            } catch (ce: CancellationException) {
                throw ce
            }
        }
        val deferred = CompletableDeferred<Any?>()
        val prior = inFlight.putIfAbsent(key, deferred)
        if (prior != null) return prior.await() as T
        return try {
            val value = block()
            deferred.complete(value)
            value
        } catch (ce: CancellationException) {
            inFlight.remove(key, deferred)
            deferred.cancel(ce)
            throw ce
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    private fun safeToken(raw: String, maxLen: Int = 80): String =
        raw.lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "_").take(maxLen)

    private fun pageCacheKey(provider: StreamingProvider, region: String, rowTitle: String, page: Int): String =
        "${provider.id}_${region}_${safeToken(rowTitle, 60)}_p$page"

    private fun writeAtomically(subDirName: String, fileName: String, content: String) {
        val root = diskCacheDir ?: return
        runCatching {
            val dir = File(root, subDirName)
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, fileName)
            val tmp = File(dir, "$fileName.tmp")
            try {
                tmp.writeText(content)
                if (!tmp.renameTo(target)) {
                    target.writeText(content)
                }
            } finally {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
            val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
            if (files.size > MAX_DISK_FILES) {
                files.sortedBy { it.lastModified() }
                    .take((files.size - MAX_DISK_FILES + 20).coerceAtMost(files.size))
                    .forEach { runCatching { it.delete() } }
            }
        }
    }

    private fun readProviderRowsFromDisk(key: String, nowMs: Long): List<CatalogRow>? {
        val root = diskCacheDir ?: return null
        return runCatching {
            val file = File(File(root, "providers"), "${safeToken(key, 96)}.json")
            if (!file.exists()) return null
            val snap = json.decodeFromString(DiskRowsSnapshot.serializer(), file.readText())
            if (nowMs - snap.savedAtMs < CACHE_TTL_MS && snap.rows.isNotEmpty()) snap.rows else null
        }.getOrNull()
    }

    private fun readPageItemsFromDisk(key: String, nowMs: Long): List<MediaItem>? {
        val root = diskCacheDir ?: return null
        return runCatching {
            val file = File(File(root, "pages"), "${safeToken(key, 96)}.json")
            if (!file.exists()) return null
            val snap = json.decodeFromString(DiskItemsSnapshot.serializer(), file.readText())
            if (nowMs - snap.savedAtMs < CACHE_TTL_MS && snap.items.isNotEmpty()) snap.items else null
        }.getOrNull()
    }

    private fun <V> trimMemoryOldest(map: ConcurrentHashMap<String, Pair<Long, V>>) {
        if (map.size <= MAX_MEMORY_ENTRIES) return
        val toRemove = map.entries
            .sortedBy { it.value.first }
            .take((map.size - MAX_MEMORY_ENTRIES + 12).coerceAtLeast(1))
            .map { it.key }
        toRemove.forEach { map.remove(it) }
    }

    internal data class ProviderRowSpec(
        val title: String,
        val eyebrow: String,
        val subtitle: String,
        val url: String,
        val forcedType: MediaType? = null
    )

    internal fun buildProviderRowSpecs(
        provider: StreamingProvider,
        watchRegion: String
    ): List<ProviderRowSpec> {
        val ids = provider.tmdbProviderIdsFor(watchRegion)
        val encodedIds = ids.replace("|", "%7C")
        val common = "with_watch_providers=$encodedIds&watch_region=$watchRegion&with_watch_monetization_types=flatrate"
        val name = provider.displayName
        val base = TmdbBridge.BASE_URL
        return listOf(
            ProviderRowSpec(
                title = "Trending Movies on $name",
                eyebrow = name.uppercase(Locale.US),
                subtitle = "Popular films streaming now",
                url = "$base/discover/movie?$common&sort_by=popularity.desc",
                forcedType = MediaType.MOVIE
            ),
            ProviderRowSpec(
                title = "Popular Series on $name",
                eyebrow = name.uppercase(Locale.US),
                subtitle = "Top shows to binge right now",
                url = "$base/discover/tv?$common&without_genres=10766,10767,10763,10764&sort_by=popularity.desc",
                forcedType = MediaType.TV_SERIES
            ),
            ProviderRowSpec(
                title = "Top Rated on $name",
                eyebrow = "TOP RATED",
                subtitle = "Highest rated movies",
                url = "$base/discover/movie?$common&vote_count.gte=120&sort_by=vote_average.desc",
                forcedType = MediaType.MOVIE
            ),
            ProviderRowSpec(
                title = "Action & Thrillers on $name",
                eyebrow = "ACTION",
                subtitle = "High-energy movies & suspense",
                url = "$base/discover/movie?$common&with_genres=28%7C53&sort_by=popularity.desc",
                forcedType = MediaType.MOVIE
            ),
            ProviderRowSpec(
                title = "Sci-Fi & Fantasy on $name",
                eyebrow = "SCI-FI",
                subtitle = "Worlds beyond imagination",
                url = "$base/discover/movie?$common&with_genres=878%7C14&sort_by=popularity.desc",
                forcedType = MediaType.MOVIE
            ),
            ProviderRowSpec(
                title = "Crime & Mystery TV on $name",
                eyebrow = "SERIES",
                subtitle = "Detective & suspense series",
                url = "$base/discover/tv?$common&with_genres=80%7C9648&without_genres=10766,10767,10763,10764&sort_by=popularity.desc",
                forcedType = MediaType.TV_SERIES
            )
        )
    }

    /**
     * Fetches curated Home rails for a specific streaming provider in the active region.
     * Cached in memory + disk for 6 hours so switching between providers is instant.
     */
    suspend fun fetchProviderHomeRows(
        provider: StreamingProvider,
        presets: List<ContentRegionPreset>,
        client: OkHttpClient = defaultClient
    ): List<CatalogRow> = withContext(Dispatchers.IO) {
        if (provider == StreamingProvider.ALL) return@withContext emptyList()
        val region = StreamingProvider.resolveWatchRegion(presets)
        val cacheKey = "${provider.id}_$region"
        val now = System.currentTimeMillis()

        providerRowsCache[cacheKey]?.let { (ts, cached) ->
            if (now - ts < CACHE_TTL_MS && cached.isNotEmpty()) return@withContext cached
        }
        readProviderRowsFromDisk(cacheKey, now)?.let { disk ->
            providerRowsCache[cacheKey] = now to disk
            return@withContext disk
        }

        // Phase B: try zero-Worker Catalogs v2 static provider shard (includes pre-baked Hero ClearLogos).
        CatalogV2Client.fetchProviderHomeRows(provider, region, client, now)?.let { staticRows ->
            providerRowsCache[cacheKey] = now to staticRows
            trimMemoryOldest(providerRowsCache)
            return@withContext staticRows
        }

        if (TmdbBridge.isQuotaLimited()) return@withContext emptyList()

        coalesce("prov:$cacheKey") {
            val specs = buildProviderRowSpecs(provider, region)
            val rows = coroutineScope {
                specs.map { spec ->
                    async {
                        runCatching {
                            TmdbBridge.fetchCatalogRow(
                                client = client,
                                title = spec.title,
                                url = spec.url,
                                providerName = "TMDB",
                                resolveLogos = false,
                                eyebrow = spec.eyebrow,
                                subtitle = spec.subtitle,
                                forceItemType = spec.forcedType
                            )
                        }.getOrNull()?.let { row ->
                            val cleanItems = row.items
                                .filter { !it.posterUrl.isNullOrBlank() }
                                .distinctBy { "${it.type.name}|${it.id}" }
                            if (cleanItems.size >= 3) row.copy(items = cleanItems) else null
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (rows.isNotEmpty()) {
                providerRowsCache[cacheKey] = now to rows
                trimMemoryOldest(providerRowsCache)
                writeAtomically(
                    "providers",
                    "${safeToken(cacheKey, 96)}.json",
                    json.encodeToString(DiskRowsSnapshot.serializer(), DiskRowsSnapshot(now, rows))
                )
            }
            rows
        }
    }

    /**
     * Resolves a paginated TMDB URL template (without `page=`) for any known Home or Provider rail title.
     * Exact matches first; TV-specific signals are checked before movie fallbacks so series rails never return movies.
     */
    fun resolveDiscoverUrlForRow(
        rowTitle: String,
        provider: StreamingProvider,
        presets: List<ContentRegionPreset>
    ): Pair<String, MediaType?>? {
        val region = StreamingProvider.resolveWatchRegion(presets)
        val norm = rowTitle.trim()

        // 1. Active provider rows (exact match)
        if (provider != StreamingProvider.ALL) {
            buildProviderRowSpecs(provider, region).firstOrNull {
                it.title.equals(norm, ignoreCase = true)
            }?.let { return it.url to it.forcedType }
        }

        // 2. Progressive catalog definitions (exact match, preserving Anime type)
        TmdbBridge.PROGRESSIVE_RAIL_DEFINITIONS.firstOrNull { (defTitle, _) ->
            defTitle.equals(norm, ignoreCase = true)
        }?.let { (defTitle, url) ->
            val type = when {
                defTitle.contains("Anime", ignoreCase = true) -> MediaType.ANIME
                url.contains("/discover/tv") -> MediaType.TV_SERIES
                else -> MediaType.MOVIE
            }
            return url to type
        }

        // 3. Known core, anime, and regional row titles (avoid hijacking arbitrary Stremio addon rows)
        val base = TmdbBridge.BASE_URL
        val lower = norm.lowercase(Locale.US)
        val langs = presets.mapNotNull { it.originalLanguages?.takeIf(String::isNotBlank) }
            .flatMap { it.split("|") }
            .distinct()
            .joinToString("|")
        val langQuery = if (langs.isNotEmpty()) "&with_original_language=${langs.replace("|", "%7C")}" else ""
        val isTvTitle = !lower.contains("family drama") && (
            lower.contains("series") ||
            lower.contains("show") ||
            lower.contains(" tv") ||
            lower.endsWith("tv") ||
            lower.contains("serial") ||
            lower.contains("drama")
        )
        val isMovieCrimeMystery = lower.contains("indian thrillers & mysteries")
        val isKnownTvCrimeMystery = (lower.contains("crime & mystery") && !isMovieCrimeMystery)

        return when {
            lower == "trending today" -> "$base/trending/all/day" to null
            lower == "trending movies" -> "$base/trending/movie/week" to MediaType.MOVIE
            lower == "popular movies" -> "$base/movie/popular" to MediaType.MOVIE
            lower == "popular tv shows" -> "$base/tv/popular" to MediaType.TV_SERIES
            lower == "top rated movies" -> "$base/movie/top_rated" to MediaType.MOVIE
            lower == "binge-worthy tv series" -> "$base/trending/tv/week" to MediaType.TV_SERIES
            lower == "trending anime series" || lower == "top rated anime series" || lower == "popular anime series" ->
                "$base/discover/tv?with_genres=16&with_original_language=ja&without_genres=10762,10766,10767,10763,10764&sort_by=${if (lower.contains("top rated")) "vote_average.desc&vote_count.gte=150" else "popularity.desc"}" to MediaType.ANIME
            lower == "action & shonen anime" ->
                "$base/discover/tv?with_genres=16,10759&with_original_language=ja&without_genres=10762,10766,10767,10763,10764&sort_by=popularity.desc&vote_count.gte=120&vote_average.gte=7.0" to MediaType.ANIME
            lower == "fantasy & sci-fi anime" ->
                "$base/discover/tv?with_genres=16,10765&with_original_language=ja&without_genres=10762,10766,10767,10763,10764&sort_by=popularity.desc&vote_count.gte=100&vote_average.gte=7.0" to MediaType.ANIME
            lower == "comedy & slice of life anime" ->
                "$base/discover/tv?with_genres=16,35&with_original_language=ja&without_genres=10762,10766,10767,10763,10764&sort_by=popularity.desc&vote_count.gte=80&vote_average.gte=7.0" to MediaType.ANIME
            lower == "popular anime movies" || lower == "top rated anime movies" || lower == "anime movies" ->
                "$base/discover/movie?with_genres=16&with_original_language=ja&without_genres=10762&sort_by=${if (lower.contains("top rated")) "vote_average.desc&vote_count.gte=150" else "popularity.desc&vote_count.gte=200&vote_average.gte=7.0"}" to MediaType.MOVIE
            lower == "critically acclaimed anime films" ->
                "$base/discover/movie?with_genres=16&with_original_language=ja&sort_by=vote_average.desc&vote_count.gte=500" to MediaType.MOVIE
            lower == "indian family drama" ->
                "$base/discover/movie?with_genres=10751,18&with_original_language=hi%7Cte%7Cta%7Cml%7Ckn%7Cbn%7Cmr%7Cpa&sort_by=popularity.desc&vote_count.gte=15" to MediaType.MOVIE
            lower == "bollywood hits" || lower == "hindi hits" ->
                "$base/discover/movie?with_original_language=hi&sort_by=popularity.desc" to MediaType.MOVIE
            lower == "telugu blockbusters" || lower == "telugu cinema" ->
                "$base/discover/movie?with_original_language=te&sort_by=popularity.desc" to MediaType.MOVIE
            lower == "tamil cinema" || lower == "tamil blockbusters" ->
                "$base/discover/movie?with_original_language=ta&sort_by=popularity.desc" to MediaType.MOVIE
            lower == "malayalam cinema" ->
                "$base/discover/movie?with_original_language=ml&sort_by=popularity.desc" to MediaType.MOVIE
            lower == "kannada cinema" ->
                "$base/discover/movie?with_original_language=kn&sort_by=popularity.desc" to MediaType.MOVIE
            lower.contains("web series") || (isTvTitle && (lower.contains("popular") || lower.contains("trending"))) ->
                "$base/discover/tv?without_genres=10766,10767,10763,10764$langQuery&sort_by=popularity.desc" to MediaType.TV_SERIES
            isKnownTvCrimeMystery ->
                "$base/discover/tv?with_genres=80%7C9648$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
            lower.contains("crime") || lower.contains("mystery") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=80%7C9648$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=80%7C9648$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("thriller") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=9648,80$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=53$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("horror") ->
                "$base/discover/movie?with_genres=27$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
            lower.contains("comedy") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=35$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=35$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("action") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=10759$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=28%7C12$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("adventure") || lower.contains("epic stories") ->
                "$base/discover/movie?with_genres=12$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
            lower.contains("romanc") || lower.contains("romantic") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=18$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=10749$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("sci-fi") || lower.contains("fantasy") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=10765$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=878%7C14$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.contains("family") ->
                if (isTvTitle) {
                    "$base/discover/tv?with_genres=10751$langQuery&without_genres=10766,10767,10763,10764&sort_by=popularity.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?with_genres=10751$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
                }
            lower.endsWith(" drama") ->
                "$base/discover/movie?with_genres=18$langQuery&sort_by=popularity.desc" to MediaType.MOVIE
            lower.startsWith("all-time ") && lower.endsWith(" classics") ->
                "$base/discover/movie?without_genres=99$langQuery&sort_by=vote_count.desc&primary_release_date.lte=2021-01-01" to MediaType.MOVIE
            lower.startsWith("popular ") && lower.endsWith(" movies") ->
                "$base/discover/movie?sort_by=popularity.desc$langQuery" to MediaType.MOVIE
            lower.contains("top rated") ->
                if (isTvTitle) {
                    "$base/discover/tv?vote_count.gte=40&without_genres=10766,10767,10763,10764$langQuery&sort_by=vote_average.desc" to MediaType.TV_SERIES
                } else {
                    "$base/discover/movie?vote_count.gte=40$langQuery&sort_by=vote_average.desc" to MediaType.MOVIE
                }
            lower.startsWith("trending in ") && langQuery.isNotEmpty() ->
                "$base/discover/movie?sort_by=popularity.desc$langQuery" to MediaType.MOVIE
            else -> null
        }
    }

    /**
     * Fetches a single paginated batch (`page` 1..10) for the Catalog Rail sub-page.
     * Never poisons memory/disk cache with empty results on transient errors or 429s.
     */
    suspend fun fetchMoreItemsForRow(
        rowTitle: String,
        provider: StreamingProvider,
        presets: List<ContentRegionPreset>,
        page: Int,
        client: OkHttpClient = defaultClient
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (page !in 1..MAX_EXPANDED_PAGES) return@withContext emptyList()
        val (baseUrl, forcedType) = resolveDiscoverUrlForRow(rowTitle, provider, presets)
            ?: return@withContext emptyList()
        val region = StreamingProvider.resolveWatchRegion(presets)
        val cacheKey = pageCacheKey(provider, region, rowTitle, page)
        val now = System.currentTimeMillis()

        pageItemsCache[cacheKey]?.let { (ts, items) ->
            if (now - ts < CACHE_TTL_MS && items.isNotEmpty()) return@withContext items
        }
        readPageItemsFromDisk(cacheKey, now)?.let { disk ->
            pageItemsCache[cacheKey] = now to disk
            return@withContext disk
        }

        // Phase B: serve pages 1..5 from Catalogs v2 lazy shards with 0 Cloudflare Worker calls.
        if (page in 1..5) {
            CatalogV2Client.fetchPagedItems(rowTitle, provider, region, page, client, now)?.let { staticItems ->
                pageItemsCache[cacheKey] = now to staticItems
                trimMemoryOldest(pageItemsCache)
                return@withContext staticItems
            }
        }

        if (TmdbBridge.isQuotaLimited()) return@withContext emptyList()

        val sep = if (baseUrl.contains('?')) "&" else "?"
        val pagedUrl = "$baseUrl${sep}page=$page"

        coalesce("page:$cacheKey") {
            val row = runCatching {
                TmdbBridge.fetchCatalogRow(
                    client = client,
                    title = rowTitle,
                    url = pagedUrl,
                    providerName = "TMDB",
                    resolveLogos = false,
                    forceItemType = forcedType
                )
            }.getOrNull()
            val items = row?.items
                ?.filter { !it.posterUrl.isNullOrBlank() }
                ?.distinctBy { "${it.type.name}|${it.id}" }
                .orEmpty()
            if (items.isNotEmpty()) {
                pageItemsCache[cacheKey] = now to items
                trimMemoryOldest(pageItemsCache)
                writeAtomically(
                    "pages",
                    "${safeToken(cacheKey, 96)}.json",
                    json.encodeToString(DiskItemsSnapshot.serializer(), DiskItemsSnapshot(now, items))
                )
            }
            items
        }
    }
}
