package com.euthopiar.data.sync

import android.content.Context
import android.util.Log
import com.euthopiar.core.model.MediaDetail
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.network.DohDns
import com.euthopiar.core.sync.mdblist.MdbListClient
import com.euthopiar.core.sync.mdblist.MdbListEntry
import com.euthopiar.core.sync.mdblist.MdbListIds
import com.euthopiar.core.sync.mdblist.MdbListKind
import com.euthopiar.core.sync.mdblist.MdbListTarget
import com.euthopiar.core.util.TmdbBridge
import com.euthopiar.data.local.AppDatabase
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.local.WatchlistEntity
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.profile.ProfileManager
import com.euthopiar.data.repository.PlaylistRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Two-way synchronization between local Room state and MDBList: watchlist, resume points
 * (playback), watch history and the user's 1-10 ratings.
 *
 * Serialized through [SyncCoordinator.dataMutex] and respects [TrackerReconciliationPolicy] so
 * deletions, dismissals and profile isolation behave safely under concurrent user activity.
 */
class MediaSyncManager private constructor(
    private val context: Context
) {
    private data class SubSyncOutcome(
        val error: String? = null,
        val didMutateLocal: Boolean = false
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db = AppDatabase.getInstance(context)
    private val watchlistDao = db.watchlistDao()
    private val playbackHistoryDao = db.playbackHistoryDao()
    private val playlistRepository = PlaylistRepository.getInstance(context)
    private val preferencesRepository = PreferencesRepository.getInstance(context)
    private val profileManager = ProfileManager.getInstance(context)

    private val mdblist = MdbListClient.getInstance()
    private val nuvio by lazy { NuvioSyncManager.getInstance(context) }
    private val httpClient = DohDns.metadataClient.newBuilder()
        .dispatcher(
            okhttp3.Dispatcher().apply {
                maxRequests = 12
                maxRequestsPerHost = 4
            }
        )
        .build()

    private val syncMutex = Mutex()
    private val pendingSync = AtomicBoolean(false)
    private val authGeneration = AtomicLong(0L)
    private val posterRepairRunning = AtomicBoolean(false)

    private val hydrationSemaphore = Semaphore(4)
    private val hydratedCache = ConcurrentHashMap<String, HydratedMediaMeta>()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _ratings = MutableStateFlow<Map<String, Double>>(emptyMap())
    /** The signed-in MDBList user's ratings, keyed by [ratingKey]. Empty until the first sync. */
    val ratings: StateFlow<Map<String, Double>> = _ratings.asStateFlow()

    internal data class HydratedMediaMeta(
        val mediaId: String,
        val tmdbId: Long?,
        val imdbId: String?,
        val title: String,
        val year: Int?,
        val posterUrl: String?,
        val backdropUrl: String?,
        val rating: Double?,
        val durationMs: Long?
    )

    private fun currentProfileId(): String =
        profileManager.activeProfile.value?.id ?: "default_user"

    private fun isTrackerSyncAllowed(): Boolean =
        TrackerReconciliationPolicy.shouldSyncTrackersForProfile(profileManager.activeProfile.value?.type)

    private fun isSessionStillValid(expectedGen: Long): Boolean =
        authGeneration.get() == expectedGen

    /** Invalidates in-flight syncs and clears cached account state after the user disconnects. */
    fun notifyMdblistDisconnected() {
        authGeneration.incrementAndGet()
        _isSyncing.value = false
        _syncError.value = null
        _syncStatusMessage.value = null
        _ratings.value = emptyMap()
    }

    private fun parseLightweightTmdbJson(
        body: String,
        cleanId: String,
        fallbackTitle: String,
        fallbackYear: Int?,
        isTvEndpoint: Boolean
    ): HydratedMediaMeta? {
        return try {
            val root = JSONObject(body)
            val numericId = root.optLong("id", 0L).takeIf { it > 0L } ?: cleanId.toLongOrNull()
            val resolvedTitle = root.optString("title").ifBlank { root.optString("name") }.ifBlank { fallbackTitle }
            val posterPath = root.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
            val backdropPath = root.optString("backdrop_path").takeIf { it.isNotBlank() && it != "null" }
            val posterUrl = posterPath?.let { "https://image.tmdb.org/t/p/w780$it" }
            val backdropUrl = backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: posterUrl

            val dateStr = root.optString("release_date").ifBlank { root.optString("first_air_date") }
            val yearVal = dateStr.take(4).toIntOrNull() ?: fallbackYear
            val voteAvg = root.optDouble("vote_average", 0.0).takeIf { !it.isNaN() && it > 0.0 }

            val runtimeMins = root.optInt("runtime", 0).takeIf { it > 0 }
                ?: root.optJSONArray("episode_run_time")?.optInt(0, 0)?.takeIf { it > 0 }
            val durationMs = runtimeMins?.let { it * 60_000L }

            val extIds = root.optJSONObject("external_ids")
            val imdbStr = extIds?.optString("imdb_id")?.takeIf { it.startsWith("tt") }
                ?: root.optString("imdb_id").takeIf { it.startsWith("tt") }

            val finalIdStr = numericId?.toString() ?: cleanId
            if (imdbStr != null && numericId != null) {
                TmdbBridge.recordIdMapping(numericId.toString(), imdbStr, isTvEndpoint)
            }

            HydratedMediaMeta(
                mediaId = finalIdStr,
                tmdbId = numericId,
                imdbId = imdbStr,
                title = resolvedTitle,
                year = yearVal,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                rating = voteAvg,
                durationMs = durationMs
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchNuvioCatalogFallbackMeta(
        imdbId: String,
        fallbackTitle: String,
        fallbackYear: Int?,
        isTv: Boolean
    ): HydratedMediaMeta? = withContext(Dispatchers.IO) {
        try {
            val addonType = if (isTv) "series" else "movie"
            val url = "https://catalog.nuvio.tv/meta/$addonType/$imdbId.json"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT)
                .build()
            val body = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string()
            }
            if (body.isNullOrBlank()) return@withContext null
            val parsed = com.euthopiar.core.addons.AddonMetaParser.parseMeta(
                payload = body,
                addonName = "Nuvio Catalog"
            ) ?: return@withContext null

            HydratedMediaMeta(
                mediaId = parsed.id.ifBlank { imdbId },
                tmdbId = null,
                imdbId = parsed.imdbId ?: imdbId,
                title = parsed.title.ifBlank { fallbackTitle },
                year = parsed.year ?: fallbackYear,
                posterUrl = parsed.posterUrl,
                backdropUrl = parsed.backdropUrl ?: parsed.posterUrl,
                rating = parsed.rating?.toDoubleOrNull(),
                durationMs = null
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchLightweightTmdbMeta(
        rawId: String,
        fallbackTitle: String,
        fallbackYear: Int?,
        isTv: Boolean
    ): HydratedMediaMeta? = withContext(Dispatchers.IO) {
        val cleanId = rawId.trim().removePrefix("tmdb:").removePrefix("tmdb/").substringBefore(':').substringBefore('/')
        if (cleanId.isBlank()) return@withContext null

        TmdbBridge.getCachedTmdbDetailsJson(cleanId, isTv)?.let { cachedJson ->
            parseLightweightTmdbJson(cachedJson, cleanId, fallbackTitle, fallbackYear, isTv)?.let { parsed ->
                return@withContext parsed
            }
        }

        if (TmdbBridge.isQuotaLimited()) return@withContext null

        val primaryEndpoint = if (isTv) "tv" else "movie"
        val altEndpoint = if (isTv) "movie" else "tv"

        for (attempt in 1..2) {
            for (endpoint in listOf(primaryEndpoint, altEndpoint)) {
                try {
                    val apiKey = TmdbBridge.DEFAULT_API_KEY
                    val baseUrl = "${TmdbBridge.BASE_URL}/$endpoint/$cleanId?append_to_response=external_ids"
                    val url = if (apiKey.isNotBlank()) "$baseUrl&api_key=$apiKey" else baseUrl
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT)
                        .build()

                    val (code, body) = httpClient.newCall(req).execute().use { resp ->
                        resp.code to (resp.body?.string() ?: "")
                    }

                    if (code in 200..299 && body.isNotBlank()) {
                        TmdbBridge.cacheTmdbDetailsJson(endpoint, cleanId, body)
                        runCatching { JSONObject(body).optJSONObject("external_ids") }.getOrNull()?.let { extObj ->
                            TmdbBridge.cacheTmdbExternalIdsJson(endpoint, cleanId, extObj.toString())
                        }
                        parseLightweightTmdbJson(body, cleanId, fallbackTitle, fallbackYear, endpoint == "tv")?.let { parsed ->
                            return@withContext parsed
                        }
                        break
                    }

                    TmdbBridge.inspectResponseForQuotaLimit(url, code, body)
                    if (TmdbBridge.isQuotaLimited()) return@withContext null
                    if (code == 429) {
                        delay(350L * attempt)
                        break
                    }
                    if (code == 404) {
                        continue
                    }
                    break
                } catch (_: Exception) {}
            }
        }
        null
    }

    internal suspend fun hydrateMediaMeta(
        rawMediaId: String?,
        tmdbId: Long?,
        imdbId: String?,
        title: String,
        year: Int?,
        isTv: Boolean,
        fetchRemoteIfUncached: Boolean = true
    ): HydratedMediaMeta {
        val cleanRaw = rawMediaId?.trim()?.removePrefix("tmdb:")?.removePrefix("tmdb/")
        val initialTmdb = tmdbId ?: cleanRaw?.toLongOrNull()
        val initialImdb = imdbId?.takeIf { it.startsWith("tt") } ?: cleanRaw?.takeIf { it.startsWith("tt") }
        val cacheKey = "${if (isTv) "tv" else "movie"}:${initialTmdb ?: initialImdb ?: "${title.lowercase()}_${year ?: 0}"}"

        hydratedCache[cacheKey]?.takeIf { !it.posterUrl.isNullOrBlank() }?.let { return it }

        var resolvedTmdbStr: String? = initialTmdb?.toString()
        var resolvedImdbStr: String? = initialImdb

        if (resolvedTmdbStr != null) {
            TmdbBridge.getCachedEnrichedDetails(resolvedTmdbStr, isTv)?.let { cached ->
                if (!cached.posterUrl.isNullOrBlank()) {
                    val meta = HydratedMediaMeta(
                        mediaId = resolvedTmdbStr,
                        tmdbId = resolvedTmdbStr.toLongOrNull(),
                        imdbId = cached.imdbId ?: resolvedImdbStr,
                        title = cached.title.ifBlank { title },
                        year = cached.year ?: year,
                        posterUrl = cached.posterUrl,
                        backdropUrl = cached.backdropUrl ?: cached.posterUrl,
                        rating = cached.rating?.toDoubleOrNull(),
                        durationMs = cached.runtimeMinutes?.takeIf { it > 0 }?.let { it * 60_000L }
                    )
                    hydratedCache[cacheKey] = meta
                    return meta
                }
            }
        }

        if (!fetchRemoteIfUncached) {
            val fallbackId = resolvedTmdbStr ?: resolvedImdbStr ?: cleanRaw ?: title
            return HydratedMediaMeta(
                mediaId = fallbackId,
                tmdbId = resolvedTmdbStr?.toLongOrNull(),
                imdbId = resolvedImdbStr,
                title = title,
                year = year,
                posterUrl = null,
                backdropUrl = null,
                rating = null,
                durationMs = null
            )
        }

        return hydrationSemaphore.withPermit {
            hydratedCache[cacheKey]?.takeIf { !it.posterUrl.isNullOrBlank() }?.let { return@withPermit it }
            try {
                if (resolvedTmdbStr == null && !resolvedImdbStr.isNullOrBlank()) {
                    resolvedTmdbStr = TmdbBridge.findTmdbIdByImdb(httpClient, resolvedImdbStr!!, isTv)
                }
                if (resolvedTmdbStr == null && title.isNotBlank()) {
                    resolvedTmdbStr = TmdbBridge.searchTmdbId(httpClient, title, year, isTv)
                }

                val lookupId = resolvedTmdbStr ?: resolvedImdbStr
                val cachedEnriched = if (!lookupId.isNullOrBlank()) {
                    TmdbBridge.getCachedEnrichedDetails(lookupId, isTv)
                } else null

                var meta = if (cachedEnriched != null && !cachedEnriched.posterUrl.isNullOrBlank()) {
                    val finalTmdbStr = cachedEnriched.tmdbId.takeIf { it.isNotBlank() } ?: resolvedTmdbStr
                    val finalImdbStr = cachedEnriched.imdbId?.takeIf { it.startsWith("tt") } ?: resolvedImdbStr
                    HydratedMediaMeta(
                        mediaId = finalTmdbStr ?: finalImdbStr ?: cleanRaw ?: title,
                        tmdbId = finalTmdbStr?.toLongOrNull(),
                        imdbId = finalImdbStr,
                        title = cachedEnriched.title.ifBlank { title },
                        year = cachedEnriched.year ?: year,
                        posterUrl = cachedEnriched.posterUrl,
                        backdropUrl = cachedEnriched.backdropUrl ?: cachedEnriched.posterUrl,
                        rating = cachedEnriched.rating?.toDoubleOrNull(),
                        durationMs = cachedEnriched.runtimeMinutes?.takeIf { it > 0 }?.let { it * 60_000L }
                    )
                } else if (!lookupId.isNullOrBlank()) {
                    fetchLightweightTmdbMeta(lookupId, title, year, isTv)
                } else null

                if (meta == null && !resolvedImdbStr.isNullOrBlank()) {
                    meta = fetchNuvioCatalogFallbackMeta(
                        imdbId = resolvedImdbStr!!,
                        fallbackTitle = title,
                        fallbackYear = year,
                        isTv = isTv
                    )
                }

                if (meta != null) {
                    val mergedImdb = meta.imdbId ?: resolvedImdbStr
                    val finalMeta = meta.copy(imdbId = mergedImdb)
                    if (!finalMeta.posterUrl.isNullOrBlank()) {
                        hydratedCache[cacheKey] = finalMeta
                    }
                    return@withPermit finalMeta
                }

                val fallbackId = resolvedTmdbStr ?: resolvedImdbStr ?: cleanRaw ?: title
                HydratedMediaMeta(
                    mediaId = fallbackId,
                    tmdbId = resolvedTmdbStr?.toLongOrNull(),
                    imdbId = resolvedImdbStr,
                    title = title,
                    year = year,
                    posterUrl = null,
                    backdropUrl = null,
                    rating = null,
                    durationMs = null
                )
            } catch (e: Exception) {
                Log.w(TAG, "Metadata hydration fallback for $title: ${e.message}")
                val fallbackId = resolvedTmdbStr ?: resolvedImdbStr ?: cleanRaw ?: title
                HydratedMediaMeta(
                    mediaId = fallbackId,
                    tmdbId = resolvedTmdbStr?.toLongOrNull(),
                    imdbId = resolvedImdbStr,
                    title = title,
                    year = year,
                    posterUrl = null,
                    backdropUrl = null,
                    rating = null,
                    durationMs = null
                )
            }
        }
    }

    /**
     * Background repair job backfilling missing artwork via column-only SQL updates
     * so soft-delete flags and dirty timestamps remain untouched.
     */
    fun repairMissingLocalPostersAsync() {
        scope.launch {
            try {
                SyncCoordinator.dataMutex.withLock {
                    repairMissingLocalPosters(currentProfileId())
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error repairing missing local posters", e)
            }
        }
    }

    suspend fun repairMissingLocalPosters(profileId: String = currentProfileId()) = withContext(Dispatchers.IO) {
        if (!posterRepairRunning.compareAndSet(false, true)) return@withContext
        try {
            val watchlists = watchlistDao.getAllWatchlist().filter {
                it.profileId == profileId && (it.posterUrl.isNullOrBlank() || it.backdropUrl.isNullOrBlank())
            }
            for (w in watchlists) {
                val isTv = !w.mediaType.equals("MOVIE", ignoreCase = true)
                val hydrated = hydrateMediaMeta(
                    rawMediaId = w.mediaId,
                    tmdbId = w.mediaId.toLongOrNull(),
                    imdbId = w.mediaId.takeIf { it.startsWith("tt") },
                    title = w.title,
                    year = w.year,
                    isTv = isTv,
                    fetchRemoteIfUncached = true
                )
                if (!hydrated.posterUrl.isNullOrBlank()) {
                    watchlistDao.backfillArtwork(
                        mediaId = w.mediaId,
                        profileId = profileId,
                        posterUrl = hydrated.posterUrl,
                        backdropUrl = hydrated.backdropUrl ?: hydrated.posterUrl,
                        rating = hydrated.rating,
                        year = hydrated.year
                    )
                }
            }

            val histories = playbackHistoryDao.getAllHistory().filter {
                it.profileId == profileId && (it.posterUrl.isNullOrBlank() || it.backdropUrl.isNullOrBlank())
            }
            for (h in histories) {
                val isTv = h.seasonNumber != null || h.episodeNumber != null ||
                    TrackerReconciliationPolicy.isTvMediaType(h.mediaType)
                val hydrated = hydrateMediaMeta(
                    rawMediaId = h.mediaId,
                    tmdbId = h.mediaId.toLongOrNull(),
                    imdbId = h.mediaId.takeIf { it.startsWith("tt") },
                    title = h.title,
                    year = null,
                    isTv = isTv,
                    fetchRemoteIfUncached = true
                )
                if (!hydrated.posterUrl.isNullOrBlank()) {
                    playbackHistoryDao.backfillArtwork(
                        id = h.id,
                        posterUrl = hydrated.posterUrl,
                        backdropUrl = hydrated.backdropUrl ?: hydrated.posterUrl
                    )
                }
            }

            val playlists = playlistRepository.awaitLoaded()
            for (pl in playlists) {
                if (pl.isSystem || pl.isDeleted) continue
                for (item in pl.items) {
                    if (item.posterUrl.isNullOrBlank() || item.backdropUrl.isNullOrBlank()) {
                        val hydrated = hydrateMediaMeta(
                            rawMediaId = item.mediaId,
                            tmdbId = item.mediaId.toLongOrNull(),
                            imdbId = item.mediaId.takeIf { it.startsWith("tt") },
                            title = item.title,
                            year = item.year,
                            isTv = item.isTvSeries,
                            fetchRemoteIfUncached = true
                        )
                        if (!hydrated.posterUrl.isNullOrBlank()) {
                            playlistRepository.backfillItemArtwork(
                                mediaId = item.mediaId,
                                title = item.title,
                                posterUrl = hydrated.posterUrl,
                                backdropUrl = hydrated.backdropUrl,
                                year = hydrated.year
                            )
                        }
                    }
                }
            }
        } finally {
            posterRepairRunning.set(false)
        }
    }


    /* -------------------------------------------------------------------------- */
    /*                                 ORCHESTRATION                              */
    /* -------------------------------------------------------------------------- */

    /** Syncs every connected service: MDBList first, then the Nuvio account. */
    suspend fun syncAll(force: Boolean = false): Result<Unit> {
        val mdblistResult = syncInternal()
        val nuvioResult = nuvio.sync()
        return if (mdblistResult.isFailure) mdblistResult else nuvioResult
    }

    suspend fun syncMdblistNow(): Result<Unit> = syncInternal()

    private suspend fun syncInternal(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isTrackerSyncAllowed()) return@withContext Result.success(Unit)

        if (syncMutex.isLocked) {
            pendingSync.set(true)
            return@withContext Result.success(Unit)
        }

        val result = syncMutex.withLock {
            if (!isTrackerSyncAllowed()) return@withLock Result.success(Unit)

            val apiKey = preferencesRepository.mdblistApiKey.first()
            val syncProfileId = currentProfileId()

            if (apiKey.isBlank()) {
                SyncCoordinator.dataMutex.withLock { repairMissingLocalPosters(syncProfileId) }
                _syncStatusMessage.value = "MDBList is not connected"
                return@withLock Result.success(Unit)
            }

            val gen = authGeneration.get()
            val watchlistEnabled = preferencesRepository.mdblistSyncWatchlist.first()
            val playbackEnabled = preferencesRepository.mdblistSyncPlayback.first()
            val historyEnabled = preferencesRepository.mdblistSyncHistory.first()

            _isSyncing.value = true
            _syncError.value = null
            _syncStatusMessage.value = "Syncing with MDBList…"

            val errors = mutableListOf<String>()
            try {
                SyncCoordinator.dataMutex.withLock {
                    if (watchlistEnabled && isSessionStillValid(gen)) {
                        _syncStatusMessage.value = "Syncing MDBList watchlist…"
                        syncWatchlistInternal(apiKey, syncProfileId, gen).error?.let(errors::add)
                    }
                    if (playbackEnabled && isSessionStillValid(gen)) {
                        _syncStatusMessage.value = "Syncing Continue Watching…"
                        syncPlaybackInternal(apiKey, syncProfileId, gen).error?.let(errors::add)
                    }
                    if (historyEnabled && isSessionStillValid(gen)) {
                        _syncStatusMessage.value = "Syncing watch history…"
                        syncHistoryInternal(apiKey, syncProfileId, gen).error?.let(errors::add)
                    }
                    repairMissingLocalPosters(syncProfileId)
                }

                if (isSessionStillValid(gen)) {
                    _syncStatusMessage.value = "Syncing ratings…"
                    refreshRatings(apiKey, gen)?.let(errors::add)
                }

                if (isSessionStillValid(gen) && errors.isEmpty()) {
                    val timestamp = System.currentTimeMillis()
                    preferencesRepository.setMdblistLastSyncTimestamp(timestamp)
                    preferencesRepository.setLastMediaSyncTimestamp(timestamp)
                }

                if (errors.isNotEmpty()) {
                    _syncError.value = errors.first()
                    _syncStatusMessage.value = "Synced with warnings: ${errors.first()}"
                    Log.w(TAG, "MDBList sync completed with warnings: $errors")
                } else {
                    _syncStatusMessage.value = "Synchronization completed successfully"
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "MDBList sync failed", e)
                val msg = e.message ?: "Sync encountered an unexpected error"
                _syncError.value = msg
                _syncStatusMessage.value = "Sync failed: $msg"
                Result.failure(e)
            } finally {
                _isSyncing.value = false
                scope.launch {
                    delay(3500)
                    if (_syncStatusMessage.value?.startsWith("Sync") == true) {
                        _syncStatusMessage.value = null
                    }
                }
            }
        }

        if (pendingSync.getAndSet(false)) {
            scope.launch { syncInternal() }
        }
        result
    }

    /* -------------------------------------------------------------------------- */
    /*                                   RATINGS                                  */
    /* -------------------------------------------------------------------------- */

    /** Ids-and-coordinates key shared by the ratings map and its lookups. */
    private fun ratingKey(isTv: Boolean, idKind: String, id: String, season: Int?, episode: Int?): String =
        buildString {
            append(if (isTv) 's' else 'm').append(':').append(idKind).append(':').append(id)
            if (season != null && episode != null) append(':').append(season).append(':').append(episode)
        }

    private fun ratingKeys(isTv: Boolean, ids: MdbListIds, season: Int?, episode: Int?): List<String> = buildList {
        ids.tmdb?.let { add(ratingKey(isTv, "tmdb", it.toString(), season, episode)) }
        ids.imdb?.let { add(ratingKey(isTv, "imdb", it, season, episode)) }
    }

    /** Pulls the account's ratings. Returns an error message, or null on success. */
    private suspend fun refreshRatings(apiKey: String, gen: Long): String? {
        val result = mdblist.getRatings(apiKey)
        if (result.isFailure) return result.exceptionOrNull()?.message ?: "Failed to fetch MDBList ratings"
        if (!isSessionStillValid(gen)) return null
        val map = HashMap<String, Double>()
        for (rating in result.getOrNull().orEmpty()) {
            val isTv = rating.kind != MdbListKind.MOVIE
            when (rating.kind) {
                MdbListKind.MOVIE, MdbListKind.SHOW ->
                    ratingKeys(isTv, rating.ids, null, null)
                MdbListKind.EPISODE ->
                    ratingKeys(true, rating.ids, rating.season, rating.episode)
                MdbListKind.SEASON -> emptyList()
            }.forEach { map[it] = rating.rating }
        }
        _ratings.value = map
        return null
    }

    /** Loads ratings if the account is connected and none are cached yet. */
    suspend fun ensureRatingsLoaded() {
        if (_ratings.value.isNotEmpty()) return
        val apiKey = preferencesRepository.mdblistApiKey.first()
        if (apiKey.isBlank()) return
        refreshRatings(apiKey, authGeneration.get())
    }

    /** True when an MDBList account is connected, so rating UI can be shown. */
    val canRate: Flow<Boolean> = preferencesRepository.mdblistApiKey.map { it.isNotBlank() }.distinctUntilChanged()

    /** Emits the user's 1-10 rating for a title or episode, or null when unrated. */
    fun userRating(
        mediaId: String,
        imdbId: String? = null,
        isTv: Boolean,
        season: Int? = null,
        episode: Int? = null
    ): Flow<Double?> {
        val keys = ratingKeys(isTv, idsFor(mediaId, imdbId), season, episode)
        return _ratings.map { map -> keys.firstNotNullOfOrNull { map[it] } }.distinctUntilChanged()
    }

    /** Sets (1..10) or clears (`null`) the rating. Updates the local cache once MDBList accepts it. */
    suspend fun rate(
        mediaId: String,
        imdbId: String? = null,
        title: String = "",
        isTv: Boolean,
        season: Int? = null,
        episode: Int? = null,
        rating: Int?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val apiKey = preferencesRepository.mdblistApiKey.first()
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalStateException("MDBList is not connected"))

        var ids = idsFor(mediaId, imdbId)
        if (ids.isEmpty) {
            val h = hydrateMediaMeta(mediaId, null, imdbId, title, null, isTv)
            ids = MdbListIds(imdb = h.imdbId, tmdb = h.tmdbId)
        }
        if (ids.isEmpty) return@withContext Result.failure(IllegalArgumentException("This title has no IMDb or TMDB id"))

        val kind = when {
            !isTv -> MdbListKind.MOVIE
            season != null && episode != null -> MdbListKind.EPISODE
            else -> MdbListKind.SHOW
        }
        val res = mdblist.rate(apiKey, MdbListTarget(kind, ids, season, episode), rating)
        res.exceptionOrNull()?.let { return@withContext Result.failure(it) }
        if (res.getOrNull() != true) return@withContext Result.failure(IllegalStateException("MDBList could not match this title"))

        val next = HashMap(_ratings.value)
        val epSeason = season.takeIf { kind == MdbListKind.EPISODE }
        val epNumber = episode.takeIf { kind == MdbListKind.EPISODE }
        ratingKeys(isTv, ids, epSeason, epNumber).forEach { key ->
            if (rating == null) next.remove(key) else next[key] = rating.toDouble()
        }
        _ratings.value = next
        Result.success(Unit)
    }

    private fun cleanId(raw: String): String = raw.trim().removePrefix("tmdb:").removePrefix("tmdb/")

    private fun idsFor(mediaId: String, imdbId: String? = null): MdbListIds {
        val clean = cleanId(mediaId)
        return MdbListIds(
            imdb = imdbId?.takeIf { it.startsWith("tt") } ?: clean.takeIf { it.startsWith("tt") },
            tmdb = clean.toLongOrNull()
        )
    }

    private fun isoOf(epochMs: Long): String = Instant.ofEpochMilli(epochMs).toString()

    /* -------------------------------------------------------------------------- */
    /*                                  WATCHLIST                                 */
    /* -------------------------------------------------------------------------- */

    private suspend fun syncWatchlistInternal(apiKey: String, profileId: String, gen: Long): SubSyncOutcome {
        val result = mdblist.getWatchlist(apiKey)
        if (result.isFailure) {
            val msg = result.exceptionOrNull()?.message ?: "Failed to fetch MDBList watchlist"
            Log.w(TAG, msg)
            return SubSyncOutcome(error = msg)
        }
        if (!isSessionStillValid(gen)) return SubSyncOutcome()

        val remoteItems = result.getOrNull() ?: emptyList()
        val allLocal = watchlistDao.getAllWatchlistIncludingDeleted(profileId)
        val localByMediaId = allLocal.associateBy { it.mediaId }.toMutableMap()

        var mutated = false
        val removedRemoteKeys = mutableSetOf<String>()
        val removeTargets = mutableListOf<MdbListTarget>()

        for (item in remoteItems) {
            if (!isSessionStillValid(gen)) break
            val isMovie = item.kind == MdbListKind.MOVIE
            val tmdbId = item.ids.tmdb
            val imdbId = item.ids.imdb
            val title = item.title ?: continue

            val hydrated = hydrateMediaMeta(
                rawMediaId = tmdbId?.toString() ?: imdbId,
                tmdbId = tmdbId,
                imdbId = imdbId,
                title = title,
                year = item.year,
                isTv = !isMovie
            )

            val existing = localByMediaId[hydrated.mediaId]
                ?: imdbId?.let { localByMediaId[it] }
                ?: tmdbId?.toString()?.let { localByMediaId[it] }

            val addedEpoch = parseIsoTimestamp(item.addedAt)
            when (TrackerReconciliationPolicy.decideWatchlistPull(existing, addedEpoch)) {
                TrackerReconciliationPolicy.WatchlistPullAction.INSERT_LOCAL -> {
                    val now = System.currentTimeMillis()
                    val effectiveAdded = addedEpoch ?: now
                    val entity = WatchlistEntity(
                        mediaId = hydrated.mediaId,
                        profileId = profileId,
                        title = hydrated.title,
                        posterUrl = hydrated.posterUrl,
                        backdropUrl = hydrated.backdropUrl,
                        mediaType = if (isMovie) "MOVIE" else "TV_SERIES",
                        rating = hydrated.rating,
                        year = hydrated.year,
                        status = "TO_BE_WATCHED",
                        addedTimestamp = effectiveAdded,
                        isDirty = true,
                        isDeleted = false,
                        clientUpdatedAtMs = maxOf(now, effectiveAdded)
                    )
                    watchlistDao.insert(entity)
                    localByMediaId[hydrated.mediaId] = entity
                    mutated = true
                }
                TrackerReconciliationPolicy.WatchlistPullAction.RESURRECT_REMOTE_NEWER -> {
                    val cur = existing!!
                    val now = System.currentTimeMillis()
                    val nextTs = maxOf(now, maxOf(cur.clientUpdatedAtMs + 1L, addedEpoch ?: 0L))
                    val updated = cur.copy(
                        title = hydrated.title.ifBlank { cur.title },
                        posterUrl = cur.posterUrl ?: hydrated.posterUrl,
                        backdropUrl = cur.backdropUrl ?: hydrated.backdropUrl,
                        rating = cur.rating ?: hydrated.rating,
                        year = cur.year ?: hydrated.year,
                        status = "TO_BE_WATCHED",
                        addedTimestamp = addedEpoch ?: cur.addedTimestamp,
                        isDeleted = false,
                        isDirty = true,
                        clientUpdatedAtMs = nextTs
                    )
                    watchlistDao.insert(updated)
                    localByMediaId[cur.mediaId] = updated
                    mutated = true
                }
                TrackerReconciliationPolicy.WatchlistPullAction.SKIP_LOCAL_TOMBSTONE_AND_REMOVE_REMOTE -> {
                    tmdbId?.let { removedRemoteKeys.add(it.toString()) }
                    imdbId?.let { removedRemoteKeys.add(it) }
                    removedRemoteKeys.add(hydrated.mediaId)
                    removeTargets.add(
                        MdbListTarget(if (isMovie) MdbListKind.MOVIE else MdbListKind.SHOW, item.ids)
                    )
                }
                TrackerReconciliationPolicy.WatchlistPullAction.KEEP_LOCAL -> {
                    val cur = existing!!
                    if ((cur.posterUrl.isNullOrBlank() || cur.backdropUrl.isNullOrBlank()) &&
                        !hydrated.posterUrl.isNullOrBlank()
                    ) {
                        watchlistDao.backfillArtwork(
                            mediaId = cur.mediaId,
                            profileId = profileId,
                            posterUrl = hydrated.posterUrl,
                            backdropUrl = hydrated.backdropUrl ?: hydrated.posterUrl,
                            rating = hydrated.rating,
                            year = hydrated.year
                        )
                    }
                }
            }
        }

        if (removeTargets.isNotEmpty() && isSessionStillValid(gen)) {
            mdblist.setWatchlisted(apiKey, removeTargets, add = false)
        }

        val liveRemote = remoteItems.filter { item ->
            item.ids.tmdb?.toString() !in removedRemoteKeys && item.ids.imdb !in removedRemoteKeys
        }
        val remoteTmdbIds = liveRemote.mapNotNull { it.ids.tmdb?.toString() }.toSet()
        val remoteImdbIds = liveRemote.mapNotNull { it.ids.imdb }.toSet()
        val remoteTitles = liveRemote.mapNotNull { it.title?.lowercase()?.trim() }.toSet()

        val unsynced = mutableListOf<MdbListTarget>()
        for (local in allLocal) {
            if (local.isDeleted || local.status.equals("COMPLETED", ignoreCase = true)) continue
            val isMovie = local.mediaType.equals("MOVIE", ignoreCase = true)
            val hydrated = hydrateMediaMeta(
                rawMediaId = local.mediaId,
                tmdbId = local.mediaId.toLongOrNull(),
                imdbId = local.mediaId.takeIf { it.startsWith("tt") },
                title = local.title,
                year = local.year,
                isTv = !isMovie,
                fetchRemoteIfUncached = local.mediaId.toLongOrNull() == null && !local.mediaId.startsWith("tt")
            )
            val ids = MdbListIds(imdb = hydrated.imdbId, tmdb = hydrated.tmdbId)
            if (ids.isEmpty) continue

            val alreadyRemote = (ids.tmdb != null && ids.tmdb.toString() in remoteTmdbIds) ||
                (ids.imdb != null && ids.imdb in remoteImdbIds) ||
                local.title.lowercase().trim() in remoteTitles
            if (!alreadyRemote) {
                unsynced.add(MdbListTarget(if (isMovie) MdbListKind.MOVIE else MdbListKind.SHOW, ids))
            }
        }

        if (unsynced.isNotEmpty() && isSessionStillValid(gen)) {
            mdblist.setWatchlisted(apiKey, unsynced, add = true).exceptionOrNull()?.let {
                Log.w(TAG, "Failed to push local watchlist to MDBList: ${it.message}")
            }
        }
        return SubSyncOutcome(didMutateLocal = mutated)
    }

    /* -------------------------------------------------------------------------- */
    /*                        PLAYBACK (TWO-WAY CONTINUE WATCHING)                */
    /* -------------------------------------------------------------------------- */

    private suspend fun syncPlaybackInternal(apiKey: String, profileId: String, gen: Long): SubSyncOutcome {
        val result = mdblist.getPlayback(apiKey)
        if (result.isFailure) {
            val msg = result.exceptionOrNull()?.message ?: "Failed to fetch MDBList playback progress"
            Log.w(TAG, msg)
            return SubSyncOutcome(error = msg)
        }
        if (!isSessionStillValid(gen)) return SubSyncOutcome()

        val remoteProgress = result.getOrNull() ?: emptyList()
        val allLocalHistory = playbackHistoryDao.getAllHistoryIncludingDeleted(profileId)

        var mutated = false
        val remoteMatchedKeys = mutableSetOf<String>()

        for (item in remoteProgress) {
            if (!isSessionStillValid(gen)) break
            val isEpisode = item.isEpisode
            val progressPercent = item.progress.toFloat().coerceIn(1f, 99f)
            val pausedEpoch = parseIsoTimestamp(item.pausedAt)
            val seasonNum = if (isEpisode) (item.season ?: 1).coerceAtLeast(1) else null
            val epNum = if (isEpisode) (item.episode ?: 1).coerceAtLeast(1) else null
            if (isEpisode && (item.season == null || item.episode == null)) continue

            val hydrated = hydrateMediaMeta(
                rawMediaId = item.ids.tmdb?.toString() ?: item.ids.imdb,
                tmdbId = item.ids.tmdb,
                imdbId = item.ids.imdb,
                title = item.title,
                year = item.year,
                isTv = isEpisode
            )
            val mediaId = hydrated.mediaId
            val keySuffix = if (isEpisode) "_s${seasonNum}_e${epNum}" else ""

            val matchingRows = allLocalHistory.filter {
                (it.mediaId == mediaId || it.mediaId == hydrated.imdbId || it.mediaId == hydrated.tmdbId?.toString()) &&
                    it.seasonNumber == seasonNum && it.episodeNumber == epNum
            }

            when (
                TrackerReconciliationPolicy.decidePlaybackPull(
                    localRowsForMedia = matchingRows,
                    remoteEventTsMs = pausedEpoch,
                    remoteIsCompleted = false,
                    isSyntheticPlaceholder = false
                )
            ) {
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_DELETED_OR_DISMISSED -> {
                    if (isSessionStillValid(gen)) {
                        mdblist.clearPlayback(apiKey, playbackTarget(item.isEpisode, item.ids, item.season, item.episode))
                    }
                }
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_NEWER_OR_COMPLETED -> {
                    remoteMatchedKeys.add("$mediaId$keySuffix")
                    hydrated.tmdbId?.let { remoteMatchedKeys.add("$it$keySuffix") }
                    hydrated.imdbId?.let { remoteMatchedKeys.add("$it$keySuffix") }
                    if (!hydrated.posterUrl.isNullOrBlank()) {
                        for (row in matchingRows.filterNot { it.isDeleted }) {
                            if (row.posterUrl.isNullOrBlank() || row.backdropUrl.isNullOrBlank()) {
                                playbackHistoryDao.backfillArtwork(
                                    id = row.id,
                                    posterUrl = hydrated.posterUrl,
                                    backdropUrl = hydrated.backdropUrl ?: hydrated.posterUrl
                                )
                            }
                        }
                    }
                }
                TrackerReconciliationPolicy.PlaybackPullAction.APPLY_REMOTE -> {
                    remoteMatchedKeys.add("$mediaId$keySuffix")
                    hydrated.tmdbId?.let { remoteMatchedKeys.add("$it$keySuffix") }
                    hydrated.imdbId?.let { remoteMatchedKeys.add("$it$keySuffix") }

                    val preferred = matchingRows.firstOrNull { !it.isDeleted } ?: matchingRows.firstOrNull()
                    val effectivePaused = pausedEpoch ?: System.currentTimeMillis()
                    val now = System.currentTimeMillis()
                    val durationMs = preferred?.durationMs?.takeIf { it > 60_000L }
                        ?: item.runtimeMinutes?.takeIf { it > 0 }?.let { it * 60_000L }
                        ?: hydrated.durationMs?.takeIf { it > 60_000L }
                        ?: if (isEpisode) 2_700_000L else 6_000_000L
                    val positionMs = ((progressPercent / 100f) * durationMs).toLong().coerceAtLeast(5_000L)
                    val provider = preferred?.provider ?: "tmdb"
                    val entityId = preferred?.id ?: PlaybackHistoryEntity.buildId(provider, mediaId, seasonNum, epNum, profileId)
                    val ts = maxOf(now, maxOf(preferred?.clientUpdatedAtMs ?: 0L, effectivePaused) + 1L)

                    playbackHistoryDao.upsert(
                        PlaybackHistoryEntity(
                            id = entityId,
                            mediaId = preferred?.mediaId ?: mediaId,
                            title = hydrated.title.ifBlank { item.title },
                            episodeTitle = if (isEpisode) item.episodeTitle ?: preferred?.episodeTitle else null,
                            seasonNumber = seasonNum,
                            episodeNumber = epNum,
                            posterUrl = preferred?.posterUrl ?: hydrated.posterUrl,
                            backdropUrl = preferred?.backdropUrl ?: hydrated.backdropUrl,
                            currentPositionMs = if (preferred != null && !preferred.isDeleted && preferred.lastWatchedTimestamp >= effectivePaused && preferred.currentPositionMs > 1000L) preferred.currentPositionMs else positionMs,
                            durationMs = durationMs,
                            lastWatchedTimestamp = maxOf(preferred?.lastWatchedTimestamp ?: 0L, effectivePaused),
                            isCompleted = false,
                            provider = provider,
                            mediaType = if (isEpisode) "TV_SERIES" else "MOVIE",
                            episodeData = preferred?.episodeData,
                            isDismissedFromContinueWatching = false,
                            profileId = profileId,
                            isDirty = true,
                            isDeleted = false,
                            clientUpdatedAtMs = ts
                        )
                    )
                    mutated = true
                }
            }
        }

        // Push local resume points that MDBList does not know about yet.
        val localContinueWatching = allLocalHistory
            .filter { !it.isDeleted && !it.isCompleted && it.currentPositionMs > 1000L && !it.isDismissedFromContinueWatching }
            .groupBy { it.mediaId }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.lastWatchedTimestamp } }

        for (local in localContinueWatching.take(15)) {
            if (!isSessionStillValid(gen)) break
            val isTv = local.seasonNumber != null || local.episodeNumber != null ||
                TrackerReconciliationPolicy.isTvMediaType(local.mediaType)
            val key = if (isTv) "${local.mediaId}_s${local.seasonNumber ?: 1}_e${local.episodeNumber ?: 1}" else local.mediaId
            if (key in remoteMatchedKeys) continue

            val hydrated = hydrateMediaMeta(
                rawMediaId = local.mediaId,
                tmdbId = local.mediaId.toLongOrNull(),
                imdbId = local.mediaId.takeIf { it.startsWith("tt") },
                title = local.title,
                year = null,
                isTv = isTv,
                fetchRemoteIfUncached = local.mediaId.toLongOrNull() == null && !local.mediaId.startsWith("tt")
            )
            val ids = MdbListIds(imdb = hydrated.imdbId, tmdb = hydrated.tmdbId)
            if (ids.isEmpty) continue

            val progressPercent = if (local.durationMs > 0L) {
                ((local.currentPositionMs.toDouble() / local.durationMs.toDouble()) * 100.0).coerceIn(1.0, 91.0)
            } else 25.0

            mdblist.scrobble(
                apiKey,
                "pause",
                playbackTarget(isTv, ids, local.seasonNumber ?: 1, local.episodeNumber ?: 1),
                progressPercent
            )
        }
        return SubSyncOutcome(didMutateLocal = mutated)
    }

    private fun playbackTarget(isEpisode: Boolean, ids: MdbListIds, season: Int?, episode: Int?) =
        if (isEpisode) MdbListTarget(MdbListKind.EPISODE, ids, season, episode)
        else MdbListTarget(MdbListKind.MOVIE, ids)

    /* -------------------------------------------------------------------------- */
    /*                       WATCH HISTORY (TWO-WAY COMPLETED)                    */
    /* -------------------------------------------------------------------------- */

    private suspend fun syncHistoryInternal(apiKey: String, profileId: String, gen: Long): SubSyncOutcome {
        val result = mdblist.getWatched(apiKey)
        if (result.isFailure) {
            val msg = result.exceptionOrNull()?.message ?: "Failed to fetch MDBList history"
            Log.w(TAG, msg)
            return SubSyncOutcome(error = msg)
        }
        if (!isSessionStillValid(gen)) return SubSyncOutcome()

        val historyItems = result.getOrNull().orEmpty()
            .filter { it.kind == MdbListKind.MOVIE || (it.kind == MdbListKind.EPISODE && it.season != null && it.episode != null) }
        val allLocalHistory = playbackHistoryDao.getAllHistoryIncludingDeleted(profileId)
        val allLocalWatchlist = watchlistDao.getAllWatchlistIncludingDeleted(profileId)
        val localWatchlistMap = allLocalWatchlist.associateBy { it.mediaId }

        val remoteCompletedMediaIds = mutableSetOf<String>()
        val remoteCompletedEpisodeKeys = mutableSetOf<String>()
        var mutated = false
        var hydratedCount = 0
        val seenRemoteKeys = mutableSetOf<String>()

        for (item in historyItems) {
            if (!isSessionStillValid(gen)) break
            val isMovie = item.kind == MdbListKind.MOVIE
            val rawTmdb = item.ids.tmdb
            val rawImdb = item.ids.imdb
            val title = item.title ?: continue
            val baseId = rawTmdb?.toString() ?: rawImdb ?: continue
            remoteCompletedMediaIds.add(baseId)
            rawImdb?.let { remoteCompletedMediaIds.add(it) }

            val seasonNum = if (!isMovie) item.season else null
            val epNum = if (!isMovie) item.episode else null
            val uniqueHistKey = if (!isMovie) "${baseId}_s${seasonNum}_e${epNum}" else baseId
            if (!seenRemoteKeys.add(uniqueHistKey)) continue

            val shouldHydrateRemote = hydratedCount < 80
            val hydrated = hydrateMediaMeta(
                rawMediaId = baseId,
                tmdbId = rawTmdb,
                imdbId = rawImdb,
                title = title,
                year = item.year,
                isTv = !isMovie,
                fetchRemoteIfUncached = shouldHydrateRemote
            )
            if (shouldHydrateRemote) hydratedCount++

            val mediaId = hydrated.mediaId
            remoteCompletedMediaIds.add(mediaId)
            if (!isMovie && seasonNum != null && epNum != null) {
                remoteCompletedEpisodeKeys.add("${mediaId}_s${seasonNum}_e${epNum}")
                remoteCompletedEpisodeKeys.add("${baseId}_s${seasonNum}_e${epNum}")
                rawImdb?.let { remoteCompletedEpisodeKeys.add("${it}_s${seasonNum}_e${epNum}") }
            }

            val activeWl = localWatchlistMap[mediaId]?.takeIf { !it.isDeleted }
                ?: localWatchlistMap[baseId]?.takeIf { !it.isDeleted }
            if (activeWl != null) {
                if (isMovie && !activeWl.status.equals("COMPLETED", ignoreCase = true)) {
                    watchlistDao.updateStatus(activeWl.mediaId, "COMPLETED", profileId)
                    mutated = true
                } else if (!isMovie && activeWl.status.equals("TO_BE_WATCHED", ignoreCase = true)) {
                    watchlistDao.updateStatus(activeWl.mediaId, "WATCHING", profileId)
                    mutated = true
                }
            }

            val matchingRows = allLocalHistory.filter {
                (it.mediaId == mediaId || it.mediaId == baseId || it.mediaId == rawImdb) &&
                    it.seasonNumber == seasonNum && it.episodeNumber == epNum
            }
            val watchedEpoch = parseIsoTimestamp(item.watchedAt)

            when (
                TrackerReconciliationPolicy.decidePlaybackPull(
                    localRowsForMedia = matchingRows,
                    remoteEventTsMs = watchedEpoch,
                    remoteIsCompleted = true,
                    isSyntheticPlaceholder = false
                )
            ) {
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_DELETED_OR_DISMISSED -> Unit
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_NEWER_OR_COMPLETED -> {
                    if (!hydrated.posterUrl.isNullOrBlank()) {
                        for (row in matchingRows.filterNot { it.isDeleted }) {
                            if (row.posterUrl.isNullOrBlank() || row.backdropUrl.isNullOrBlank()) {
                                playbackHistoryDao.backfillArtwork(
                                    id = row.id,
                                    posterUrl = hydrated.posterUrl,
                                    backdropUrl = hydrated.backdropUrl ?: hydrated.posterUrl
                                )
                            }
                        }
                    }
                }
                TrackerReconciliationPolicy.PlaybackPullAction.APPLY_REMOTE -> {
                    val existingHist = matchingRows.firstOrNull { !it.isDeleted } ?: matchingRows.firstOrNull()
                    val resolvedPoster = existingHist?.posterUrl?.takeIf { it.isNotBlank() } ?: hydrated.posterUrl
                    val resolvedBackdrop = existingHist?.backdropUrl?.takeIf { it.isNotBlank() }
                        ?: hydrated.backdropUrl ?: resolvedPoster
                    if (existingHist != null || !resolvedPoster.isNullOrBlank()) {
                        val effectiveWatched = watchedEpoch ?: System.currentTimeMillis()
                        val durationMs = existingHist?.durationMs?.takeIf { it > 60_000L }
                            ?: hydrated.durationMs?.takeIf { it > 60_000L }
                            ?: if (isMovie) 6_000_000L else 2_700_000L
                        val provider = existingHist?.provider ?: "tmdb"
                        val entityId = existingHist?.id ?: PlaybackHistoryEntity.buildId(provider, mediaId, seasonNum, epNum, profileId)
                        val now = System.currentTimeMillis()
                        val ts = maxOf(now, maxOf(existingHist?.clientUpdatedAtMs ?: 0L, effectiveWatched) + 1L)

                        playbackHistoryDao.upsert(
                            PlaybackHistoryEntity(
                                id = entityId,
                                mediaId = existingHist?.mediaId ?: mediaId,
                                title = hydrated.title.ifBlank { title },
                                episodeTitle = existingHist?.episodeTitle,
                                seasonNumber = seasonNum,
                                episodeNumber = epNum,
                                posterUrl = resolvedPoster,
                                backdropUrl = resolvedBackdrop,
                                currentPositionMs = durationMs,
                                durationMs = durationMs,
                                lastWatchedTimestamp = maxOf(existingHist?.lastWatchedTimestamp ?: 0L, effectiveWatched),
                                isCompleted = true,
                                provider = provider,
                                mediaType = if (isMovie) "MOVIE" else "TV_SERIES",
                                episodeData = existingHist?.episodeData,
                                isDismissedFromContinueWatching = true,
                                profileId = profileId,
                                isDirty = true,
                                isDeleted = false,
                                clientUpdatedAtMs = ts
                            )
                        )
                        mutated = true
                    }
                }
            }
        }

        // Push completed local items MDBList has not recorded yet.
        val pending = mutableListOf<MdbListEntry>()
        val pushedMovieKeys = mutableSetOf<String>()
        val episodeShowKeys = mutableSetOf<String>()

        for (local in allLocalHistory.filter { !it.isDeleted && it.isCompleted }) {
            val isTv = local.seasonNumber != null || local.episodeNumber != null ||
                TrackerReconciliationPolicy.isTvMediaType(local.mediaType)
            val ids = idsFor(local.mediaId)
            if (ids.isEmpty) continue
            val watchedAt = isoOf(local.lastWatchedTimestamp.takeIf { it > 0L } ?: System.currentTimeMillis())

            if (isTv && local.seasonNumber != null && local.episodeNumber != null) {
                val epKey = "${local.mediaId}_s${local.seasonNumber}_e${local.episodeNumber}"
                if (epKey in remoteCompletedEpisodeKeys) continue
                episodeShowKeys.add(local.mediaId)
                pending.add(
                    MdbListEntry(
                        MdbListTarget(MdbListKind.EPISODE, ids, local.seasonNumber, local.episodeNumber),
                        watchedAt = watchedAt
                    )
                )
            } else if (!isTv && local.mediaId !in remoteCompletedMediaIds && pushedMovieKeys.add(local.mediaId)) {
                pending.add(MdbListEntry(MdbListTarget(MdbListKind.MOVIE, ids), watchedAt = watchedAt))
            }
        }

        for (local in allLocalWatchlist.filter { !it.isDeleted && it.status.equals("COMPLETED", ignoreCase = true) }) {
            val isMovie = local.mediaType.equals("MOVIE", ignoreCase = true)
            val ids = idsFor(local.mediaId)
            if (ids.isEmpty || local.mediaId in remoteCompletedMediaIds) continue
            if (isMovie) {
                if (pushedMovieKeys.add(local.mediaId)) {
                    pending.add(MdbListEntry(MdbListTarget(MdbListKind.MOVIE, ids), watchedAt = isoOf(local.clientUpdatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis())))
                }
            } else if (local.mediaId !in episodeShowKeys) {
                pending.add(MdbListEntry(MdbListTarget(MdbListKind.SHOW, ids)))
            }
        }

        if (pending.isNotEmpty() && isSessionStillValid(gen)) {
            pending.chunked(100).forEach { chunk ->
                mdblist.setWatched(apiKey, chunk, watched = true).exceptionOrNull()?.let {
                    Log.w(TAG, "Failed to push local history to MDBList: ${it.message}")
                }
            }
        }
        return SubSyncOutcome(didMutateLocal = mutated)
    }

    private fun parseIsoTimestamp(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    /* -------------------------------------------------------------------------- */
    /*                         REAL-TIME EVENT DISPATCH HOOKS                     */
    /* -------------------------------------------------------------------------- */

    private suspend fun connectedKey(syncEnabled: Flow<Boolean>): String? {
        if (!isTrackerSyncAllowed()) return null
        val key = preferencesRepository.mdblistApiKey.first()
        return key.takeIf { it.isNotBlank() && syncEnabled.first() }
    }

    fun notifyWatchlistAdded(item: MediaItem) {
        val isTv = item.type.name.contains("TV", ignoreCase = true) || item.type.name.contains("ANIME", ignoreCase = true)
        pushWatchlist(listOf(Triple(item.id, null, isTv)), add = true)
    }

    fun notifyWatchlistAdded(detail: MediaDetail) {
        val isTv = detail.type.name.contains("TV", ignoreCase = true) || detail.type.name.contains("ANIME", ignoreCase = true)
        pushWatchlist(listOf(Triple(detail.id, detail.imdbId, isTv)), add = true)
    }

    fun notifyWatchlistRemoved(mediaId: String, title: String? = null, isTv: Boolean = false) {
        notifyWatchlistRemovedBatch(listOf(Triple(mediaId, title, isTv)))
    }

    fun notifyWatchlistRemovedBatch(items: List<Triple<String, String?, Boolean>>) {
        if (items.isEmpty()) return
        pushWatchlist(items.map { (id, _, isTv) -> Triple(id, null, isTv) }, add = false)
    }

    /** Each triple is (mediaId, imdbId, isTv). */
    private fun pushWatchlist(items: List<Triple<String, String?, Boolean>>, add: Boolean) {
        nuvio.requestSync()
        scope.launch {
            try {
                val key = connectedKey(preferencesRepository.mdblistSyncWatchlist) ?: return@launch
                val targets = items.mapNotNull { (id, imdb, isTv) ->
                    val ids = idsFor(id, imdb)
                    if (ids.isEmpty) null
                    else MdbListTarget(if (isTv) MdbListKind.SHOW else MdbListKind.MOVIE, ids)
                }
                mdblist.setWatchlisted(key, targets, add)
            } catch (e: Exception) {
                Log.w(TAG, "Failed async watchlist push", e)
            }
        }
    }

    fun notifyMediaCompleted(
        mediaId: String,
        title: String,
        isTv: Boolean,
        season: Int? = null,
        episode: Int? = null
    ) {
        nuvio.requestSync()
        scope.launch {
            try {
                val key = connectedKey(preferencesRepository.mdblistSyncHistory) ?: return@launch
                val ids = idsFor(mediaId)
                if (ids.isEmpty) return@launch
                val target = when {
                    !isTv -> MdbListTarget(MdbListKind.MOVIE, ids)
                    season != null && episode != null -> MdbListTarget(MdbListKind.EPISODE, ids, season, episode)
                    else -> MdbListTarget(MdbListKind.SHOW, ids)
                }
                mdblist.setWatched(key, listOf(MdbListEntry(target, watchedAt = isoOf(System.currentTimeMillis()))), watched = true)
            } catch (e: Exception) {
                Log.w(TAG, "Failed async history push", e)
            }
        }
    }

    /** Removes the MDBList resume point once the local one is dismissed. */
    fun notifyPlaybackCleared(mediaId: String, isTv: Boolean, season: Int? = null, episode: Int? = null) {
        nuvio.requestSync()
        scope.launch {
            try {
                val key = connectedKey(preferencesRepository.mdblistSyncPlayback) ?: return@launch
                val ids = idsFor(mediaId)
                if (ids.isEmpty || (isTv && (season == null || episode == null))) return@launch
                mdblist.clearPlayback(key, playbackTarget(isTv, ids, season, episode))
            } catch (e: Exception) {
                Log.w(TAG, "Failed async playback clear", e)
            }
        }
    }

    companion object {
        private const val TAG = "MediaSyncManager"

        @Volatile
        private var instance: MediaSyncManager? = null

        fun getInstance(context: Context): MediaSyncManager {
            return instance ?: synchronized(this) {
                instance ?: MediaSyncManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
