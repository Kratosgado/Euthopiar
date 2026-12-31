package com.euthopiar.core.util

import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.ReleaseStatus
import com.euthopiar.core.model.StreamingProvider
import com.euthopiar.core.network.DohDns
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Reader for Euthopiar Catalogs v2 lazy static shards hosted on GitHub Pages (`v2/...`):
 * - `v2/manifest.json` (image bases, covered regions, rail index)
 * - `v2/providers/<REGION>/<providerId>.json` (pre-baked rows + Hero ClearLogos = 0 Worker calls)
 * - `v2/pages/global/<slug>.json` & `v2/pages/prov/<IN|US|GB>/<providerId>_<slug>.json` (pages 1..5)
 * - `v2/imdb_to_tmdb.json` (`m:<id>` / `t:<id>` map seeded into [TmdbBridge] once per 24h)
 *
 * Gracefully returns `null` / `emptyList()` on any miss or network issue so callers fall back
 * transparently to live discovery endpoints.
 */
object CatalogV2Client {

    private const val MANIFEST_TTL_MS = 6L * 60L * 60L * 1000L
    private const val SHARD_TTL_MS = 6L * 60L * 60L * 1000L
    private const val IMDB_MAP_TTL_MS = 24L * 60L * 60L * 1000L
    private const val MAX_STALE_AGE_MS = 48L * 60L * 60L * 1000L
    private const val BACKOFF_MS = 10_000L
    private const val MAX_MEMORY_SHARDS = 64

    private const val DEFAULT_POSTER_BASE = "https://image.tmdb.org/t/p/w780"
    private const val DEFAULT_BACKDROP_BASE = "https://image.tmdb.org/t/p/w1280"
    private const val DEFAULT_LOGO_BASE = "https://image.tmdb.org/t/p/w500"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mapStringSerializer = MapSerializer(String.serializer(), String.serializer())

    @Serializable
    internal data class V2ImageBases(
        val poster: String = DEFAULT_POSTER_BASE,
        val backdrop: String = DEFAULT_BACKDROP_BASE,
        val logo: String = DEFAULT_LOGO_BASE
    )

    @Serializable
    internal data class V2RailIndexEntry(
        val path: String = "",
        val title: String = "",
        val maxPage: Int = 0,
        val totalItems: Int = 0
    )

    @Serializable
    internal data class V2Manifest(
        val schemaVersion: Int = 2,
        val generatedAtMs: Long = 0L,
        val imgBase: V2ImageBases = V2ImageBases(),
        val availableProviderRegions: List<String> = emptyList(),
        val pagedProviderRegions: List<String> = emptyList(),
        val providerFiles: Map<String, List<String>> = emptyMap(),
        val railIndex: Map<String, V2RailIndexEntry> = emptyMap()
    )

    @Serializable
    internal data class V2CompactItem(
        val id: String = "",
        val t: String = "",
        val ty: String = "M",
        val p: String? = null,
        val b: String? = null,
        val y: Int? = null,
        val r: Double? = null,
        val vc: Int? = null,
        val rd: String? = null,
        val rs: String? = null,
        val ep: Int? = null,
        val g: List<String> = emptyList(),
        val lang: String? = null,
        val oc: List<String> = emptyList(),
        val l: String? = null,
        val cr: String? = null,
        val rt: String? = null
    )

    @Serializable
    internal data class V2ProviderRow(
        val slug: String = "",
        val title: String = "",
        val eyebrow: String? = null,
        val subtitle: String? = null,
        val type: String = "M",
        val items: List<V2CompactItem> = emptyList()
    )

    @Serializable
    internal data class V2ProviderBundle(
        val generatedAtMs: Long = 0L,
        val region: String = "",
        val provider: String = "",
        val displayName: String = "",
        val rows: List<V2ProviderRow> = emptyList()
    )

    @Serializable
    internal data class V2PageBundle(
        val generatedAtMs: Long = 0L,
        val slug: String = "",
        val title: String = "",
        val eyebrow: String? = null,
        val subtitle: String? = null,
        val type: String = "M",
        val pageSize: Int = 20,
        val maxPage: Int = 0,
        val totalItems: Int = 0,
        val pages: Map<String, List<V2CompactItem>> = emptyMap()
    )

    @Volatile
    private var baseUrl: String = ""

    @Volatile
    private var cacheDir: File? = null

    @Volatile
    private var backoffUntilMs: Long = 0L

    @Volatile
    private var cachedManifest: Pair<Long, V2Manifest>? = null

    @Volatile
    private var imdbSeededAtMs: Long = 0L

    private val providerBundleCache = ConcurrentHashMap<String, Pair<Long, V2ProviderBundle>>()
    private val pageBundleCache = ConcurrentHashMap<String, Pair<Long, V2PageBundle>>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Any?>>()

    private val defaultClient: OkHttpClient
        get() = DohDns.metadataClient.newBuilder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

    fun configure(staticCatalogBaseUrl: String, cacheRootDir: File? = null) {
        baseUrl = staticCatalogBaseUrl.trim().trimEnd('/')
        backoffUntilMs = 0L
        if (cacheRootDir != null) {
            runCatching {
                val dir = File(File(cacheRootDir, TmdbBridge.DISK_CACHE_DIR_NAME), "catalog_v2")
                if (!dir.exists()) dir.mkdirs()
                cacheDir = dir
            }
        }
    }

    fun clearBackoff() {
        backoffUntilMs = 0L
    }

    fun clearAllCaches() {
        cachedManifest = null
        backoffUntilMs = 0L
        imdbSeededAtMs = 0L
        providerBundleCache.clear()
        pageBundleCache.clear()
        cacheDir?.listFiles()?.forEach { runCatching { it.delete() } }
    }

    internal fun resetForTesting() {
        baseUrl = ""
        cacheDir = null
        backoffUntilMs = 0L
        cachedManifest = null
        imdbSeededAtMs = 0L
        providerBundleCache.clear()
        pageBundleCache.clear()
        inFlight.clear()
    }

    fun isConfigured(): Boolean = baseUrl.isNotBlank()

    private fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        baseUrl.isNotBlank() && nowMs >= backoffUntilMs

    fun slugifyRail(title: String): String =
        title.lowercase(Locale.US)
            .replace("&", "and")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { "rail" }

    internal fun resolveProviderRowSlug(rowTitle: String, provider: StreamingProvider): String? {
        val lower = rowTitle.trim().lowercase(Locale.US)
        val name = provider.displayName.lowercase(Locale.US)
        return when (lower) {
            "trending movies on $name" -> "trending_movies"
            "popular series on $name" -> "popular_series"
            "top rated on $name" -> "top_rated"
            "action & thrillers on $name" -> "action_thrillers"
            "sci-fi & fantasy on $name" -> "scifi_fantasy"
            "crime & mystery tv on $name" -> "crime_mystery_tv"
            else -> null
        }
    }

    private fun expandUrl(value: String?, prefix: String): String? {
        val raw = value?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        return if (raw.startsWith("/")) "$prefix$raw" else "$prefix/$raw"
    }

    internal fun decodeCompactItem(
        raw: V2CompactItem,
        imgBase: V2ImageBases = V2ImageBases()
    ): MediaItem? {
        val cleanId = raw.id.trim()
        if (cleanId.isEmpty() || raw.t.isBlank()) return null
        val posterUrl = expandUrl(raw.p, imgBase.poster) ?: return null
        val backdropUrl = expandUrl(raw.b, imgBase.backdrop) ?: posterUrl
        val logoUrl = expandUrl(raw.l, imgBase.logo)
        val mediaType = when (raw.ty.uppercase(Locale.US)) {
            "A" -> MediaType.ANIME
            "T" -> MediaType.TV_SERIES
            else -> MediaType.MOVIE
        }
        val status = when (raw.rs?.uppercase(Locale.US)) {
            "U" -> ReleaseStatus.UPCOMING
            "C" -> ReleaseStatus.IN_CINEMAS
            else -> ReleaseStatus.RELEASED
        }
        val ratingStr = raw.r?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.1f", it) }
        return MediaItem(
            id = cleanId,
            title = raw.t,
            url = "tmdb://$cleanId",
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            type = mediaType,
            year = raw.y?.takeIf { it > 0 },
            rating = ratingStr,
            quality = "1080p",
            provider = "tmdb",
            logoUrl = logoUrl,
            contentRating = raw.cr?.takeIf { it.isNotBlank() },
            rottenTomatoesRating = raw.rt?.takeIf { it.isNotBlank() },
            genres = raw.g,
            releaseDate = raw.rd?.takeIf { it.isNotBlank() },
            releaseStatus = status,
            episodeCount = raw.ep?.takeIf { it > 0 },
            voteCount = raw.vc?.takeIf { it > 0 },
            originalLanguage = raw.lang?.takeIf { it.isNotBlank() },
            originCountry = raw.oc
        )
    }

    internal fun parseImdbToTmdbMappings(rawJson: String): Map<String, Pair<String, Boolean>> {
        val rawMap = runCatching {
            json.decodeFromString(mapStringSerializer, rawJson)
        }.getOrNull() ?: return emptyMap()
        val result = HashMap<String, Pair<String, Boolean>>(rawMap.size)
        for ((imdbId, taggedTmdb) in rawMap) {
            val cleanImdb = imdbId.trim().lowercase(Locale.US)
            if (!cleanImdb.startsWith("tt")) continue
            val isTv = when {
                taggedTmdb.startsWith("t:") -> true
                taggedTmdb.startsWith("m:") -> false
                else -> continue
            }
            val tmdbId = taggedTmdb.substring(2).trim()
            if (tmdbId.isNotEmpty() && tmdbId.all { it.isDigit() }) {
                result[cleanImdb] = tmdbId to isTv
            }
        }
        return result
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

    private fun safeFileName(relativePath: String): String =
        relativePath.lowercase(Locale.US).replace(Regex("[^a-z0-9._-]"), "_").take(140)

    private fun readDiskFile(relativePath: String, ttlMs: Long, nowMs: Long): String? {
        val dir = cacheDir ?: return null
        return runCatching {
            val file = File(dir, safeFileName(relativePath))
            if (!file.exists()) return null
            if (nowMs - file.lastModified() >= ttlMs) return null
            file.readText().takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun writeDiskFile(relativePath: String, body: String) {
        val dir = cacheDir ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, safeFileName(relativePath))
            val tmp = File(dir, "${target.name}.tmp")
            try {
                tmp.writeText(body)
                if (!tmp.renameTo(target)) target.writeText(body)
            } finally {
                runCatching { if (tmp.exists()) tmp.delete() }
            }
        }
    }

    private fun fetchRaw(
        relativePath: String,
        ttlMs: Long,
        client: OkHttpClient,
        nowMs: Long,
        tripBackoffOnError: Boolean = true
    ): String? {
        readDiskFile(relativePath, ttlMs, nowMs)?.let { return it }
        if (!isActive(nowMs)) return null
        val url = "$baseUrl/${relativePath.trimStart('/')}"
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    // 404 is an expected shard miss (e.g., uncovered region), not a global outage.
                    if (tripBackoffOnError && (resp.code == 429 || resp.code >= 500)) {
                        backoffUntilMs = System.currentTimeMillis() + BACKOFF_MS
                    }
                    return null
                }
                val body = resp.body?.string()?.takeIf { it.isNotBlank() } ?: return null
                writeDiskFile(relativePath, body)
                body
            }
        } catch (_: Exception) {
            if (tripBackoffOnError) {
                backoffUntilMs = System.currentTimeMillis() + BACKOFF_MS
            }
            null
        }
    }

    private fun isSnapshotFresh(generatedAtMs: Long, nowMs: Long): Boolean =
        generatedAtMs <= 0L || (nowMs - generatedAtMs) <= MAX_STALE_AGE_MS

    private fun <V> trimMemory(map: ConcurrentHashMap<String, Pair<Long, V>>) {
        if (map.size <= MAX_MEMORY_SHARDS) return
        val drop = map.entries
            .sortedBy { it.value.first }
            .take((map.size - MAX_MEMORY_SHARDS + 8).coerceAtLeast(1))
            .map { it.key }
        drop.forEach { map.remove(it) }
    }

    internal suspend fun fetchManifest(
        client: OkHttpClient = defaultClient,
        nowMs: Long = System.currentTimeMillis()
    ): V2Manifest? = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext null
        cachedManifest?.let { (ts, m) ->
            if (nowMs - ts < MANIFEST_TTL_MS && isSnapshotFresh(m.generatedAtMs, nowMs)) return@withContext m
        }
        coalesce("v2:manifest") {
            val raw = fetchRaw("v2/manifest.json", MANIFEST_TTL_MS, client, nowMs) ?: return@coalesce null
            val parsed = runCatching { json.decodeFromString(V2Manifest.serializer(), raw) }.getOrNull()
                ?: return@coalesce null
            if (parsed.schemaVersion != 2 || !isSnapshotFresh(parsed.generatedAtMs, nowMs)) {
                return@coalesce null
            }
            cachedManifest = nowMs to parsed
            parsed
        }
    }

    /**
     * Prefetches `v2/imdb_to_tmdb.json` once per 24h and seeds [TmdbBridge]'s in-memory IMDb map
     * so `/find/{imdbId}` calls stay near zero.
     */
    suspend fun prefetchImdbMappings(
        client: OkHttpClient = defaultClient,
        nowMs: Long = System.currentTimeMillis()
    ): Int = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext 0
        if (imdbSeededAtMs > 0L && nowMs - imdbSeededAtMs < IMDB_MAP_TTL_MS) return@withContext 0
        coalesce("v2:imdb_map") {
            val raw = fetchRaw(
                relativePath = "v2/imdb_to_tmdb.json",
                ttlMs = IMDB_MAP_TTL_MS,
                client = client,
                nowMs = nowMs,
                tripBackoffOnError = false
            ) ?: return@coalesce 0
            val mappings = parseImdbToTmdbMappings(raw)
            if (mappings.isNotEmpty()) {
                TmdbBridge.seedImdbMappings(mappings)
                imdbSeededAtMs = nowMs
            }
            mappings.size
        }
    }

    /**
     * Returns pre-baked Home rows (with Hero ClearLogos) for [provider] in [watchRegion],
     * or `null` when that region/provider is not covered so caller can fall back to live discovery.
     */
    suspend fun fetchProviderHomeRows(
        provider: StreamingProvider,
        watchRegion: String,
        client: OkHttpClient = defaultClient,
        nowMs: Long = System.currentTimeMillis()
    ): List<CatalogRow>? = withContext(Dispatchers.IO) {
        if (provider == StreamingProvider.ALL || !isConfigured()) return@withContext null
        val region = watchRegion.uppercase(Locale.US)
        val manifest = fetchManifest(client, nowMs) ?: return@withContext null
        val covered = manifest.providerFiles[region] ?: return@withContext null
        if (provider.id !in covered) return@withContext null

        val relPath = "v2/providers/$region/${provider.id}.json"
        val cached = providerBundleCache[relPath]
        val bundle = if (cached != null && nowMs - cached.first < SHARD_TTL_MS && isSnapshotFresh(cached.second.generatedAtMs, nowMs)) {
            cached.second
        } else {
            coalesce("v2:prov:$relPath") {
                val raw = fetchRaw(relPath, SHARD_TTL_MS, client, nowMs) ?: return@coalesce null
                val parsed = runCatching { json.decodeFromString(V2ProviderBundle.serializer(), raw) }.getOrNull()
                    ?: return@coalesce null
                if (!isSnapshotFresh(parsed.generatedAtMs, nowMs) || parsed.rows.isEmpty()) return@coalesce null
                providerBundleCache[relPath] = nowMs to parsed
                trimMemory(providerBundleCache)
                parsed
            }
        } ?: return@withContext null

        val rows = bundle.rows.mapNotNull { row ->
            val items = row.items.mapNotNull { decodeCompactItem(it, manifest.imgBase) }
                .distinctBy { "${it.type.name}|${it.id}" }
            if (items.size >= 3) {
                CatalogRow(
                    title = row.title,
                    items = items,
                    subtitle = row.subtitle,
                    eyebrow = row.eyebrow
                )
            } else null
        }
        rows.takeIf { it.isNotEmpty() }
    }

    /**
     * Fetches a pre-baked page (`1..5`) from `v2/pages/global/` or `v2/pages/prov/<IN|US|GB>/`.
     * Returns `null` when no shard exists for this rail/region/page so caller falls back cleanly.
     */
    suspend fun fetchPagedItems(
        rowTitle: String,
        provider: StreamingProvider,
        watchRegion: String,
        page: Int,
        client: OkHttpClient = defaultClient,
        nowMs: Long = System.currentTimeMillis()
    ): List<MediaItem>? = withContext(Dispatchers.IO) {
        if (page !in 1..5 || !isConfigured()) return@withContext null
        val manifest = fetchManifest(client, nowMs) ?: return@withContext null
        val region = watchRegion.uppercase(Locale.US)

        val relPath = if (provider != StreamingProvider.ALL) {
            if (region !in manifest.pagedProviderRegions) return@withContext null
            val rowSlug = resolveProviderRowSlug(rowTitle, provider) ?: return@withContext null
            "v2/pages/prov/$region/${provider.id}_$rowSlug.json"
        } else {
            val slug = slugifyRail(rowTitle)
            val entry = manifest.railIndex[slug] ?: return@withContext null
            if (page > entry.maxPage || entry.path.isBlank()) return@withContext null
            entry.path
        }

        val cached = pageBundleCache[relPath]
        val bundle = if (cached != null && nowMs - cached.first < SHARD_TTL_MS && isSnapshotFresh(cached.second.generatedAtMs, nowMs)) {
            cached.second
        } else {
            coalesce("v2:page:$relPath") {
                val raw = fetchRaw(relPath, SHARD_TTL_MS, client, nowMs) ?: return@coalesce null
                val parsed = runCatching { json.decodeFromString(V2PageBundle.serializer(), raw) }.getOrNull()
                    ?: return@coalesce null
                if (!isSnapshotFresh(parsed.generatedAtMs, nowMs)) return@coalesce null
                pageBundleCache[relPath] = nowMs to parsed
                trimMemory(pageBundleCache)
                parsed
            }
        } ?: return@withContext null

        val rawPage = bundle.pages[page.toString()] ?: return@withContext null
        rawPage.mapNotNull { decodeCompactItem(it, manifest.imgBase) }
            .distinctBy { "${it.type.name}|${it.id}" }
            .takeIf { it.isNotEmpty() }
    }
}
