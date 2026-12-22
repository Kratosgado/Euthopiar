package com.euthopiar.data.sync

import android.content.Context
import android.util.Log
import com.euthopiar.core.addons.AddonRepository
import com.euthopiar.core.sync.nuvio.NuvioAddon
import com.euthopiar.core.sync.nuvio.NuvioApiException
import com.euthopiar.core.sync.nuvio.NuvioClient
import com.euthopiar.core.sync.nuvio.NuvioDelta
import com.euthopiar.core.sync.nuvio.NuvioLibraryItem
import com.euthopiar.core.sync.nuvio.NuvioLibraryKey
import com.euthopiar.core.sync.nuvio.NuvioProgress
import com.euthopiar.core.sync.nuvio.NuvioServer
import com.euthopiar.core.sync.nuvio.NuvioSession
import com.euthopiar.core.sync.nuvio.NuvioWatched
import com.euthopiar.core.sync.nuvio.NuvioWatchedKey
import com.euthopiar.data.local.AppDatabase
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.local.WatchlistEntity
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.core.sync.nuvio.NuvioRemoteProfile
import com.euthopiar.data.profile.ProfileManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Per local profile bookkeeping: server delta cursors and the push watermark. */
@Serializable
internal data class NuvioProfileSyncState(
    val libraryCursor: Long? = null,
    val progressCursor: Long? = null,
    val watchedCursor: Long? = null,
    /** Local rows changed after this instant still need to be pushed. */
    val watermarkMs: Long = 0L,
    /** Addon manifest URLs as of the last successful addon sync (base of the three-way merge). */
    val addonBase: List<String>? = null
)

@Serializable
internal data class NuvioSyncState(
    val profiles: Map<String, NuvioProfileSyncState> = emptyMap()
)

/**
 * Two-way sync with a Nuvio account (Supabase backend): library, watch progress, watched items and
 * addons. Remote changes arrive as delta events after an initial snapshot; local changes are found
 * through each row's `clientUpdatedAtMs` against a per-profile watermark, so deletions travel as
 * tombstones.
 */
class NuvioSyncManager private constructor(private val context: Context) {

    data class Account(val server: NuvioServer, val session: NuvioSession)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = PreferencesRepository.getInstance(context)
    private val db = AppDatabase.getInstance(context)
    private val watchlistDao = db.watchlistDao()
    private val historyDao = db.playbackHistoryDao()
    private val profileManager = ProfileManager.getInstance(context)
    private val media by lazy { MediaSyncManager.getInstance(context) }
    private val client = NuvioClient.getInstance()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val syncMutex = Mutex()
    private val sessionMutex = Mutex()
    private var debounceJob: Job? = null

    /** Keys ("w:media:ts" / "h:id:ts") of local rows written by this sync run, so they are not pushed back. */
    private val applied = HashSet<String>()

    private suspend fun markAppliedWatchlist(profileId: String, mediaId: String) {
        watchlistDao.getRawItem(mediaId, profileId)?.let { applied.add("w:${it.mediaId}:${it.clientUpdatedAtMs}") }
    }

    private suspend fun markAppliedHistory(id: String) {
        historyDao.getRawById(id)?.let { applied.add("h:${it.id}:${it.clientUpdatedAtMs}") }
    }

    /** Oldest local change this run did not write itself, minus one; or [endMs] when there is none. */
    private suspend fun nextWatermark(profileId: String, startMs: Long, endMs: Long): Long {
        var oldest = Long.MAX_VALUE
        for (w in watchlistDao.getAllWatchlistIncludingDeleted(profileId)) {
            if (w.clientUpdatedAtMs > startMs && "w:${w.mediaId}:${w.clientUpdatedAtMs}" !in applied) oldest = minOf(oldest, w.clientUpdatedAtMs)
        }
        for (h in historyDao.getAllHistoryIncludingDeleted(profileId)) {
            val changed = maxOf(h.clientUpdatedAtMs, h.lastWatchedTimestamp)
            if (changed > startMs && "h:${h.id}:${h.clientUpdatedAtMs}" !in applied) oldest = minOf(oldest, changed)
        }
        return if (oldest == Long.MAX_VALUE) endMs else oldest - 1
    }

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _status.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _error.asStateFlow()

    /** Local profile id -> name of the Nuvio profile it matched on the last sync. Absent when unmatched. */
    private val _matchedNuvioProfiles = MutableStateFlow<Map<String, String>>(emptyMap())
    val matchedNuvioProfiles: StateFlow<Map<String, String>> = _matchedNuvioProfiles.asStateFlow()

    // ----- account -----

    suspend fun account(): Account? {
        val server = prefs.nuvioServerJson.first().takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<NuvioServer>(it) }.getOrNull() } ?: return null
        val session = prefs.nuvioSessionJson.first().takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<NuvioSession>(it) }.getOrNull() } ?: return null
        return Account(server, session)
    }

    /** Resolves [serverInput], signs in and stores the account. Returns the signed-in email. */
    suspend fun signIn(serverInput: String, email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val server = client.discover(serverInput).getOrThrow()
            val session = client.signIn(server, email, password).getOrThrow()
            prefs.setNuvioAccount(json.encodeToString(server), json.encodeToString(session))
            session.email ?: email
        }
    }

    suspend fun signOut() {
        debounceJob?.cancel()
        prefs.clearNuvioAccount()
        _error.value = null
        _status.value = null
    }

    /** Returns a usable access token, refreshing the session when it is about to expire. */
    private suspend fun freshAccount(forceRefresh: Boolean = false): Account? = sessionMutex.withLock {
        val current = account() ?: return@withLock null
        val stale = forceRefresh || current.session.expiresAtMs - System.currentTimeMillis() < 60_000L
        if (!stale) return@withLock current
        val refreshed = client.refresh(current.server, current.session.refreshToken).getOrElse { e ->
            if (e is NuvioApiException && e.status in 400..403) {
                // The refresh token was revoked: drop the session but keep the server for a quick re-login.
                prefs.setNuvioSessionJson("")
            }
            throw e
        }
        prefs.setNuvioSessionJson(json.encodeToString(refreshed))
        Account(current.server, refreshed)
    }

    // ----- scheduling -----

    /** Debounced sync request used after local changes. */
    fun requestSync() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(5_000L)
            sync()
        }
    }

    // ----- orchestration -----

    suspend fun sync(): Result<Unit> = withContext(Dispatchers.IO) {
        if (syncMutex.isLocked) return@withContext Result.success(Unit)
        syncMutex.withLock {
            val type = profileManager.activeProfile.value?.type
            if (!TrackerReconciliationPolicy.shouldSyncTrackersForProfile(type)) return@withLock Result.success(Unit)
            if (account() == null) return@withLock Result.success(Unit)

            _isSyncing.value = true
            _error.value = null
            _status.value = "Syncing with Nuvio…"
            applied.clear()
            val errors = mutableListOf<String>()
            try {
                val localProfile = profileManager.activeProfile.value
                val profileId = localProfile?.id ?: "default_user"
                val localName = localProfile?.name.orEmpty()
                val match = retryOnUnauthorizedValue { acc -> resolveNuvioProfile(acc, localName) }
                val nuvioProfile = match?.profileIndex
                if (nuvioProfile == null) {
                    // Never fall back to another profile's data: an unmatched profile simply does not sync.
                    _matchedNuvioProfiles.value = _matchedNuvioProfiles.value - profileId
                    _error.value = "No Nuvio profile named \"$localName\""
                    _status.value = "Sync skipped: no Nuvio profile named \"$localName\""
                    return@withLock Result.success(Unit)
                }
                _matchedNuvioProfiles.value = _matchedNuvioProfiles.value + (profileId to match.name)
                val origin = prefs.nuvioOriginClientId { NuvioClient.generateOriginClientId() }
                var state = loadState()
                // Keyed by both ids so a rename that re-targets another Nuvio profile starts from a clean snapshot.
                val stateKey = "$profileId#$nuvioProfile"
                var profileState = state.profiles[stateKey] ?: NuvioProfileSyncState()
                // Rows changed during the pull/apply phase must not echo back, so the watermark is
                // taken after pulling and before pushing.

                suspend fun step(label: String, enabled: Boolean, block: suspend (Account) -> Unit) {
                    if (!enabled) return
                    _status.value = label
                    try {
                        retryOnUnauthorized(block)
                    } catch (e: Exception) {
                        Log.w(TAG, "$label failed", e)
                        errors.add(e.message ?: label)
                    }
                }

                val wantLibrary = prefs.nuvioSyncLibrary.first()
                val wantProgress = prefs.nuvioSyncProgress.first()
                val wantWatched = prefs.nuvioSyncWatched.first()
                val wantAddons = prefs.nuvioSyncAddons.first()
                val watermark = profileState.watermarkMs
                val runStartedAt = System.currentTimeMillis()

                SyncCoordinator.dataMutex.withLock {
                    step("Syncing library…", wantLibrary) { acc ->
                        profileState = syncLibrary(acc, nuvioProfile, origin, profileId, profileState, watermark)
                    }
                    step("Syncing watch progress…", wantProgress) { acc ->
                        profileState = syncProgress(acc, nuvioProfile, origin, profileId, profileState, watermark)
                    }
                    step("Syncing watched items…", wantWatched) { acc ->
                        profileState = syncWatched(acc, nuvioProfile, origin, profileId, profileState, watermark)
                    }
                }

                step("Syncing addons…", wantAddons) { acc ->
                    profileState = profileState.copy(addonBase = syncAddons(acc, nuvioProfile, origin, profileState.addonBase))
                }

                if (errors.isEmpty()) {
                    profileState = profileState.copy(
                        watermarkMs = nextWatermark(profileId, runStartedAt, System.currentTimeMillis())
                    )
                }
                state = state.copy(profiles = state.profiles + (stateKey to profileState))
                saveState(state)

                if (errors.isEmpty()) {
                    prefs.setNuvioLastSync(System.currentTimeMillis())
                    _status.value = "Synchronization completed successfully"
                } else {
                    _error.value = errors.first()
                    _status.value = "Synced with warnings: ${errors.first()}"
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Nuvio sync failed", e)
                _error.value = e.message ?: "Nuvio sync failed"
                _status.value = "Sync failed: ${_error.value}"
                Result.failure(e)
            } finally {
                _isSyncing.value = false
                scope.launch {
                    delay(3_500L)
                    if (_status.value?.startsWith("Sync") == true) _status.value = null
                }
            }
        }
    }

    /** Matches a local profile to a Nuvio profile by name (trimmed, case-insensitive); lowest index wins. */
    private suspend fun resolveNuvioProfile(acc: Account, localName: String): NuvioRemoteProfile? {
        val wanted = localName.trim()
        if (wanted.isEmpty()) return null
        return client.pullProfiles(acc.server, acc.session.accessToken).getOrThrow()
            .firstOrNull { it.name.trim().equals(wanted, ignoreCase = true) }
    }

    private suspend fun <T> retryOnUnauthorizedValue(block: suspend (Account) -> T): T {
        val acc = freshAccount() ?: throw NuvioApiException(401, "Signed out of Nuvio")
        return try {
            block(acc)
        } catch (e: NuvioApiException) {
            if (!e.isUnauthorized) throw e
            val renewed = freshAccount(forceRefresh = true) ?: throw e
            block(renewed)
        }
    }

    private suspend fun retryOnUnauthorized(block: suspend (Account) -> Unit) {
        val acc = freshAccount() ?: throw NuvioApiException(401, "Signed out of Nuvio")
        try {
            block(acc)
        } catch (e: NuvioApiException) {
            if (!e.isUnauthorized) throw e
            val renewed = freshAccount(forceRefresh = true) ?: throw e
            block(renewed)
        }
    }

    private suspend fun loadState(): NuvioSyncState =
        prefs.nuvioSyncStateJson.first().takeIf { it.isNotBlank() }
            ?.let { runCatching { json.decodeFromString<NuvioSyncState>(it) }.getOrNull() }
            ?: NuvioSyncState()

    private suspend fun saveState(state: NuvioSyncState) = prefs.setNuvioSyncStateJson(json.encodeToString(state))

    // ----- identity helpers -----

    private fun isTvType(mediaType: String?): Boolean = TrackerReconciliationPolicy.isTvMediaType(mediaType)

    private fun nuvioType(isTv: Boolean) = if (isTv) "series" else "movie"

    private fun isSeriesType(type: String) = !type.equals("movie", ignoreCase = true)

    /** Nuvio identifies titles by addon ids (almost always IMDb); resolve ours to that where possible. */
    private suspend fun nuvioContentId(mediaId: String, title: String, year: Int?, isTv: Boolean, allowRemote: Boolean): String {
        val clean = mediaId.trim().removePrefix("tmdb:").removePrefix("tmdb/")
        if (clean.startsWith("tt")) return clean
        if (clean.toLongOrNull() == null) return mediaId
        val meta = media.hydrateMediaMeta(clean, clean.toLongOrNull(), null, title, year, isTv, fetchRemoteIfUncached = allowRemote)
        return meta.imdbId ?: mediaId
    }

    /** Maps a Nuvio content id onto our local media id (TMDB when resolvable). */
    private suspend fun localMeta(contentId: String, title: String, year: Int?, isTv: Boolean, allowRemote: Boolean): MediaSyncManager.HydratedMediaMeta {
        val isImdb = contentId.startsWith("tt")
        val isTmdb = contentId.toLongOrNull() != null
        if (!isImdb && !isTmdb) {
            return MediaSyncManager.HydratedMediaMeta(contentId, null, null, title, year, null, null, null, null)
        }
        return media.hydrateMediaMeta(
            rawMediaId = contentId,
            tmdbId = contentId.toLongOrNull(),
            imdbId = contentId.takeIf { isImdb },
            title = title,
            year = year,
            isTv = isTv,
            fetchRemoteIfUncached = allowRemote
        )
    }

    private fun yearOf(releaseInfo: String?): Int? = releaseInfo?.take(4)?.toIntOrNull()

    // ----- library (watchlist) -----

    private suspend fun syncLibrary(
        acc: Account, nuvioProfile: Int, origin: String, profileId: String,
        state: NuvioProfileSyncState, watermark: Long
    ): NuvioProfileSyncState {
        val token = acc.session.accessToken
        val server = acc.server
        val cursorBefore = client.libraryCursor(server, token, nuvioProfile).getOrThrow()
        val remoteDeletes = mutableListOf<NuvioLibraryKey>()
        var hydrated = 0

        val events: List<NuvioDelta<NuvioLibraryItem>>
        val full = state.libraryCursor == null
        if (full) {
            events = client.pullLibrary(server, token, nuvioProfile).getOrThrow().map { NuvioDelta(0L, "upsert", it) }
        } else {
            events = collectDeltas(state.libraryCursor!!) { since -> client.pullLibraryDelta(server, token, nuvioProfile, since) }
        }

        val local = watchlistDao.getAllWatchlistIncludingDeleted(profileId).associateBy { it.mediaId }.toMutableMap()
        for (event in events) {
            val item = event.item
            val isTv = isSeriesType(item.contentType)
            val meta = localMeta(item.contentId, item.name, yearOf(item.releaseInfo), isTv, allowRemote = hydrated++ < 80)
            val existing = local[meta.mediaId] ?: local[item.contentId] ?: meta.imdbId?.let { local[it] }
            if (event.isDelete) {
                if (existing != null && !existing.isDeleted) {
                    watchlistDao.softDelete(existing.mediaId, profileId)
                    markAppliedWatchlist(profileId, existing.mediaId)
                    local[existing.mediaId] = existing.copy(isDeleted = true)
                }
                continue
            }
            when (TrackerReconciliationPolicy.decideWatchlistPull(existing, item.addedAt.takeIf { it > 0 })) {
                TrackerReconciliationPolicy.WatchlistPullAction.INSERT_LOCAL,
                TrackerReconciliationPolicy.WatchlistPullAction.RESURRECT_REMOTE_NEWER -> {
                    val now = System.currentTimeMillis()
                    val added = item.addedAt.takeIf { it > 0 } ?: now
                    val entity = WatchlistEntity(
                        mediaId = existing?.mediaId ?: meta.mediaId,
                        profileId = profileId,
                        title = meta.title.ifBlank { item.name },
                        posterUrl = existing?.posterUrl ?: item.poster ?: meta.posterUrl,
                        backdropUrl = existing?.backdropUrl ?: item.background ?: meta.backdropUrl ?: item.poster,
                        mediaType = existing?.mediaType ?: if (isTv) "TV_SERIES" else "MOVIE",
                        rating = existing?.rating ?: item.imdbRating?.toDouble() ?: meta.rating,
                        year = existing?.year ?: meta.year,
                        status = existing?.status?.takeIf { !existing.isDeleted } ?: "TO_BE_WATCHED",
                        addedTimestamp = added,
                        isDirty = false,
                        isDeleted = false,
                        clientUpdatedAtMs = maxOf(now, (existing?.clientUpdatedAtMs ?: 0L) + 1L)
                    )
                    watchlistDao.insert(entity)
                    markAppliedWatchlist(profileId, entity.mediaId)
                    local[entity.mediaId] = entity
                }
                TrackerReconciliationPolicy.WatchlistPullAction.SKIP_LOCAL_TOMBSTONE_AND_REMOVE_REMOTE ->
                    remoteDeletes.add(NuvioLibraryKey(item.contentId, item.contentType))
                TrackerReconciliationPolicy.WatchlistPullAction.KEEP_LOCAL -> Unit
            }
        }

        // Push local changes since the last sync (everything on the first sync).
        val upserts = mutableListOf<NuvioLibraryItem>()
        var resolved = 0
        for (row in watchlistDao.getAllWatchlistIncludingDeleted(profileId)) {
            if (row.clientUpdatedAtMs <= watermark || "w:${row.mediaId}:${row.clientUpdatedAtMs}" in applied) continue
            val isTv = isTvType(row.mediaType)
            val contentId = nuvioContentId(row.mediaId, row.title, row.year, isTv, allowRemote = resolved++ < 50)
            if (row.isDeleted) {
                remoteDeletes.add(NuvioLibraryKey(contentId, nuvioType(isTv)))
            } else {
                upserts.add(
                    NuvioLibraryItem(
                        contentId = contentId,
                        contentType = nuvioType(isTv),
                        name = row.title,
                        poster = row.posterUrl,
                        background = row.backdropUrl,
                        releaseInfo = row.year?.toString(),
                        imdbRating = row.rating?.toFloat(),
                        addedAt = row.addedTimestamp
                    )
                )
            }
        }
        client.pushLibrary(server, token, nuvioProfile, origin, upserts).getOrThrow()
        client.deleteLibrary(server, token, nuvioProfile, origin, remoteDeletes.distinct()).getOrThrow()

        val newCursor = if (full) cursorBefore else maxOf(events.maxOfOrNull { it.eventId } ?: 0L, state.libraryCursor!!)
        return state.copy(libraryCursor = newCursor)
    }

    // ----- watch progress (continue watching) -----

    private suspend fun syncProgress(
        acc: Account, nuvioProfile: Int, origin: String, profileId: String,
        state: NuvioProfileSyncState, watermark: Long
    ): NuvioProfileSyncState {
        val token = acc.session.accessToken
        val server = acc.server
        val cursorBefore = client.progressCursor(server, token, nuvioProfile).getOrThrow()
        val full = state.progressCursor == null
        val events: List<NuvioDelta<NuvioProgress>> = if (full) {
            client.pullProgress(server, token, nuvioProfile).getOrThrow().map { NuvioDelta(0L, "upsert", it) }
        } else {
            collectDeltas(state.progressCursor!!) { since -> client.pullProgressDelta(server, token, nuvioProfile, since) }
        }

        val allLocal = historyDao.getAllHistoryIncludingDeleted(profileId)
        var hydrated = 0
        val deleteKeys = mutableListOf<String>()

        for (event in events) {
            val p = event.item
            val isEpisode = p.season != null && p.episode != null
            val title = p.contentId
            val meta = localMeta(p.contentId, title, null, isEpisode, allowRemote = hydrated++ < 80)
            val rows = allLocal.filter {
                (it.mediaId == meta.mediaId || it.mediaId == p.contentId || it.mediaId == meta.imdbId || it.mediaId == meta.tmdbId?.toString()) &&
                    it.seasonNumber == p.season && it.episodeNumber == p.episode
            }
            if (event.isDelete) {
                rows.filter { !it.isCompleted && !it.isDismissedFromContinueWatching && !it.isDeleted }
                    .forEach { historyDao.dismissFromContinueWatching(it.id); markAppliedHistory(it.id) }
                continue
            }
            if (p.duration <= 0L || p.position <= 1000L) continue
            val finished = p.position >= p.duration * 95 / 100
            when (TrackerReconciliationPolicy.decidePlaybackPull(rows, p.lastWatched.takeIf { it > 0 }, remoteIsCompleted = finished, isSyntheticPlaceholder = false)) {
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_DELETED_OR_DISMISSED ->
                    deleteKeys.add(p.progressKey.ifBlank { progressKey(p.contentId, p.season, p.episode) })
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_NEWER_OR_COMPLETED -> Unit
                TrackerReconciliationPolicy.PlaybackPullAction.APPLY_REMOTE -> {
                    val preferred = rows.firstOrNull { !it.isDeleted } ?: rows.firstOrNull()
                    val provider = preferred?.provider ?: "tmdb"
                    val seen = p.lastWatched.takeIf { it > 0 } ?: System.currentTimeMillis()
                    val now = System.currentTimeMillis()
                    val entityId = preferred?.id ?: PlaybackHistoryEntity.buildId(provider, meta.mediaId, p.season, p.episode, profileId)
                    historyDao.upsert(
                        PlaybackHistoryEntity(
                            id = entityId,
                            mediaId = preferred?.mediaId ?: meta.mediaId,
                            title = meta.title.ifBlank { preferred?.title ?: p.contentId },
                            episodeTitle = preferred?.episodeTitle,
                            seasonNumber = p.season,
                            episodeNumber = p.episode,
                            posterUrl = preferred?.posterUrl ?: meta.posterUrl,
                            backdropUrl = preferred?.backdropUrl ?: meta.backdropUrl,
                            currentPositionMs = p.position,
                            durationMs = p.duration,
                            lastWatchedTimestamp = maxOf(preferred?.lastWatchedTimestamp ?: 0L, seen),
                            isCompleted = false,
                            provider = provider,
                            mediaType = if (isEpisode) "TV_SERIES" else "MOVIE",
                            episodeData = preferred?.episodeData,
                            isDismissedFromContinueWatching = false,
                            profileId = profileId,
                            isDirty = false,
                            isDeleted = false,
                            clientUpdatedAtMs = maxOf(now, (preferred?.clientUpdatedAtMs ?: 0L) + 1L)
                        )
                    )
                    markAppliedHistory(entityId)
                }
            }
        }

        // Local → server: resume points that changed, and tombstones/dismissals as deletes.
        val pushes = mutableListOf<NuvioProgress>()
        var resolved = 0
        for (row in historyDao.getAllHistoryIncludingDeleted(profileId)) {
            val changed = maxOf(row.clientUpdatedAtMs, row.lastWatchedTimestamp)
            if (changed <= watermark || "h:${row.id}:${row.clientUpdatedAtMs}" in applied) continue
            val isEpisode = row.seasonNumber != null && row.episodeNumber != null
            val contentId = nuvioContentId(row.mediaId, row.title, null, isEpisode, allowRemote = resolved++ < 50)
            val key = progressKey(contentId, row.seasonNumber, row.episodeNumber)
            if (row.isDeleted || row.isCompleted || row.isDismissedFromContinueWatching) {
                deleteKeys.add(key)
            } else if (row.currentPositionMs > 1000L && row.durationMs > 0L) {
                pushes.add(
                    NuvioProgress(
                        contentId = contentId,
                        contentType = nuvioType(isEpisode),
                        videoId = if (isEpisode) "$contentId:${row.seasonNumber}:${row.episodeNumber}" else contentId,
                        season = row.seasonNumber,
                        episode = row.episodeNumber,
                        position = row.currentPositionMs,
                        duration = row.durationMs,
                        lastWatched = row.lastWatchedTimestamp,
                        progressKey = key
                    )
                )
            }
        }
        client.pushProgress(server, token, nuvioProfile, origin, pushes).getOrThrow()
        client.deleteProgress(server, token, nuvioProfile, origin, deleteKeys.distinct()).getOrThrow()

        val newCursor = if (full) cursorBefore else maxOf(events.maxOfOrNull { it.eventId } ?: 0L, state.progressCursor!!)
        return state.copy(progressCursor = newCursor)
    }

    private fun progressKey(contentId: String, season: Int?, episode: Int?): String =
        if (season != null && episode != null) "${contentId}_s${season}e${episode}" else contentId

    // ----- watched items -----

    private suspend fun syncWatched(
        acc: Account, nuvioProfile: Int, origin: String, profileId: String,
        state: NuvioProfileSyncState, watermark: Long
    ): NuvioProfileSyncState {
        val token = acc.session.accessToken
        val server = acc.server
        val cursorBefore = client.watchedCursor(server, token, nuvioProfile).getOrThrow()
        val full = state.watchedCursor == null
        val events: List<NuvioDelta<NuvioWatched>> = if (full) {
            client.pullWatched(server, token, nuvioProfile).getOrThrow().map { NuvioDelta(0L, "upsert", it) }
        } else {
            collectDeltas(state.watchedCursor!!) { since -> client.pullWatchedDelta(server, token, nuvioProfile, since) }
        }

        val allLocal = historyDao.getAllHistoryIncludingDeleted(profileId)
        var hydrated = 0
        val remoteDeletes = mutableListOf<NuvioWatchedKey>()

        for (event in events) {
            val w = event.item
            val isEpisode = w.season != null && w.episode != null
            val meta = localMeta(w.contentId, w.title, null, isEpisode || isSeriesType(w.contentType), allowRemote = hydrated++ < 80)
            val rows = allLocal.filter {
                (it.mediaId == meta.mediaId || it.mediaId == w.contentId || it.mediaId == meta.imdbId || it.mediaId == meta.tmdbId?.toString()) &&
                    it.seasonNumber == w.season && it.episodeNumber == w.episode
            }
            if (event.isDelete) {
                rows.filter { it.isCompleted && !it.isDeleted }.forEach { historyDao.softDelete(it.id); markAppliedHistory(it.id) }
                continue
            }
            val watchedAt = w.watchedAt.takeIf { it > 0 } ?: System.currentTimeMillis()
            when (TrackerReconciliationPolicy.decidePlaybackPull(rows, watchedAt, remoteIsCompleted = true, isSyntheticPlaceholder = false)) {
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_DELETED_OR_DISMISSED ->
                    remoteDeletes.add(NuvioWatchedKey(w.contentId, w.season, w.episode))
                TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_NEWER_OR_COMPLETED -> Unit
                TrackerReconciliationPolicy.PlaybackPullAction.APPLY_REMOTE -> {
                    val existing = rows.firstOrNull { !it.isDeleted } ?: rows.firstOrNull()
                    val poster = existing?.posterUrl?.takeIf { it.isNotBlank() } ?: meta.posterUrl
                    if (existing == null && poster.isNullOrBlank()) continue
                    val provider = existing?.provider ?: "tmdb"
                    val duration = existing?.durationMs?.takeIf { it > 60_000L } ?: meta.durationMs?.takeIf { it > 60_000L }
                        ?: if (isEpisode) 2_700_000L else 6_000_000L
                    val now = System.currentTimeMillis()
                    val entityId = existing?.id ?: PlaybackHistoryEntity.buildId(provider, meta.mediaId, w.season, w.episode, profileId)
                    historyDao.upsert(
                        PlaybackHistoryEntity(
                            id = entityId,
                            mediaId = existing?.mediaId ?: meta.mediaId,
                            title = meta.title.ifBlank { w.title.ifBlank { w.contentId } },
                            episodeTitle = existing?.episodeTitle,
                            seasonNumber = w.season,
                            episodeNumber = w.episode,
                            posterUrl = poster,
                            backdropUrl = existing?.backdropUrl ?: meta.backdropUrl ?: poster,
                            currentPositionMs = duration,
                            durationMs = duration,
                            lastWatchedTimestamp = maxOf(existing?.lastWatchedTimestamp ?: 0L, watchedAt),
                            isCompleted = true,
                            provider = provider,
                            mediaType = if (isEpisode) "TV_SERIES" else "MOVIE",
                            episodeData = existing?.episodeData,
                            isDismissedFromContinueWatching = true,
                            profileId = profileId,
                            isDirty = false,
                            isDeleted = false,
                            clientUpdatedAtMs = maxOf(now, (existing?.clientUpdatedAtMs ?: 0L) + 1L)
                        )
                    )
                    markAppliedHistory(entityId)
                }
            }
        }

        val pushes = mutableListOf<NuvioWatched>()
        var resolved = 0
        for (row in historyDao.getAllHistoryIncludingDeleted(profileId)) {
            if (!row.isCompleted && !row.isDeleted) continue
            if (maxOf(row.clientUpdatedAtMs, row.lastWatchedTimestamp) <= watermark) continue
            if ("h:${row.id}:${row.clientUpdatedAtMs}" in applied) continue
            val isEpisode = row.seasonNumber != null && row.episodeNumber != null
            val contentId = nuvioContentId(row.mediaId, row.title, null, isEpisode, allowRemote = resolved++ < 50)
            if (row.isDeleted) {
                remoteDeletes.add(NuvioWatchedKey(contentId, row.seasonNumber, row.episodeNumber))
            } else {
                pushes.add(
                    NuvioWatched(
                        contentId = contentId,
                        contentType = nuvioType(isEpisode),
                        title = row.title,
                        season = row.seasonNumber,
                        episode = row.episodeNumber,
                        watchedAt = row.lastWatchedTimestamp
                    )
                )
            }
        }
        client.pushWatched(server, token, nuvioProfile, origin, pushes).getOrThrow()
        client.deleteWatched(server, token, nuvioProfile, origin, remoteDeletes.distinct()).getOrThrow()

        val newCursor = if (full) cursorBefore else maxOf(events.maxOfOrNull { it.eventId } ?: 0L, state.watchedCursor!!)
        return state.copy(watchedCursor = newCursor)
    }

    // ----- addons (three-way merge against the last synced list) -----

    private suspend fun syncAddons(acc: Account, nuvioProfile: Int, origin: String, base: List<String>?): List<String> {
        val repo = AddonRepository.getInstance(context)
        repo.initialize()
        val remote = client.pullAddons(acc.server, acc.session.accessToken, nuvioProfile).getOrThrow()
            .map { it.copy(url = AddonRepository.normalizeAddonUrl(it.url)) }
            .distinctBy { it.url }
        val remoteByUrl = remote.associateBy { it.url }
        val baseSet = base?.toSet()

        var local = repo.uiState.value.addons.distinctBy { it.manifestUrl }
        val localUrls = local.map { it.manifestUrl }.toSet()

        // Removed on another device: in base, gone from the server -> remove here.
        // Removed here: in base, gone locally -> stays out of the pushed list below.
        if (baseSet != null) {
            local.filter { it.manifestUrl in baseSet && it.manifestUrl !in remoteByUrl }
                .forEach { repo.removeAddon(it.manifestUrl) }
        }

        // Added elsewhere: on the server, not here, and not something we deleted on purpose.
        for (addon in remote) {
            if (addon.url in localUrls) {
                val current = local.first { it.manifestUrl == addon.url }
                if (current.enabled != addon.enabled) repo.toggleAddon(addon.url, addon.enabled)
            } else if (baseSet == null || addon.url !in baseSet) {
                repo.installAddon(addon.url).onSuccess { if (!addon.enabled) repo.toggleAddon(addon.url, false) }
            }
        }

        local = repo.uiState.value.addons.distinctBy { it.manifestUrl }
        val remoteOrder = remote.map { it.url }
        val ordered = local.sortedBy { remoteOrder.indexOf(it.manifestUrl).let { i -> if (i < 0) Int.MAX_VALUE else i } }
        val push = ordered.mapIndexed { index, addon ->
            NuvioAddon(
                url = addon.manifestUrl,
                name = addon.userSetName?.takeIf { it.isNotBlank() } ?: addon.manifest?.name.orEmpty(),
                enabled = addon.enabled,
                sortOrder = index
            )
        }
        val unchanged = push.map { it.url to it.enabled } == remote.map { it.url to it.enabled }
        if (!unchanged || baseSet == null) {
            client.pushAddons(acc.server, acc.session.accessToken, nuvioProfile, origin, push).getOrThrow()
        }
        return push.map { it.url }
    }

    // ----- delta paging -----

    private suspend fun <T> collectDeltas(
        since: Long,
        fetch: suspend (Long) -> Result<List<NuvioDelta<T>>>
    ): List<NuvioDelta<T>> {
        val out = mutableListOf<NuvioDelta<T>>()
        var cursor = since
        repeat(200) {
            val page = fetch(cursor).getOrThrow()
            if (page.isEmpty()) return out
            out += page
            cursor = page.maxOf { it.eventId }
            if (page.size < 900) return out
        }
        return out
    }

    companion object {
        private const val TAG = "NuvioSyncManager"

        @Volatile
        private var instance: NuvioSyncManager? = null

        fun getInstance(context: Context): NuvioSyncManager =
            instance ?: synchronized(this) {
                instance ?: NuvioSyncManager(context.applicationContext).also { instance = it }
            }
    }
}
