package com.euthopiar.core.sync.mdblist

import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** External ids understood by MDBList. At least one must be set. */
data class MdbListIds(
    val imdb: String? = null,
    val tmdb: Long? = null,
    val tvdb: Long? = null
) {
    val isEmpty: Boolean get() = imdb.isNullOrBlank() && tmdb == null && tvdb == null

    fun toJson(): JsonObject = buildJsonObject {
        imdb?.takeIf { it.isNotBlank() }?.let { put("imdb", it) }
        tmdb?.let { put("tmdb", it) }
        tvdb?.let { put("tvdb", it) }
    }
}

enum class MdbListKind { MOVIE, SHOW, SEASON, EPISODE }

/** A title (or season/episode of a show) addressed on MDBList. */
data class MdbListTarget(
    val kind: MdbListKind,
    val ids: MdbListIds,
    val season: Int? = null,
    val episode: Int? = null
)

data class MdbListUser(val id: Long?, val name: String?, val isVip: Boolean)

data class MdbListRating(
    val kind: MdbListKind,
    val ids: MdbListIds,
    val rating: Double,
    val ratedAt: String?,
    val season: Int?,
    val episode: Int?
)

data class MdbListWatched(
    val kind: MdbListKind,
    val ids: MdbListIds,
    val title: String?,
    val year: Int?,
    val watchedAt: String?,
    val season: Int?,
    val episode: Int?
)

data class MdbListWatchlistItem(
    val kind: MdbListKind,
    val ids: MdbListIds,
    val title: String?,
    val year: Int?,
    val addedAt: String?
)

/** A paused (resumable) playback session stored on MDBList. [progress] is 0..100. */
data class MdbListPlayback(
    val id: Long,
    val isEpisode: Boolean,
    val ids: MdbListIds,
    val title: String,
    val year: Int?,
    val season: Int?,
    val episode: Int?,
    val episodeTitle: String?,
    val progress: Double,
    val pausedAt: String?,
    val runtimeMinutes: Int?
)

/** One title/episode to write, with optional per-item `watched_at` (ISO-8601) and `rating` (1..10). */
data class MdbListEntry(
    val target: MdbListTarget,
    val watchedAt: String? = null,
    val rating: Int? = null
)

class MdbListApiException(val status: Int, message: String) : IOException(message)

/**
 * Thin MDBList REST client authenticated with the user's personal API key
 * (https://mdblist.com/preferences/).
 */
class MdbListClient(
    private val httpClient: OkHttpClient = DohDns.createOkHttpClient()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getUser(apiKey: String): Result<MdbListUser> = call(apiKey, "GET", "/user") { body ->
        val o = body.jsonObject
        MdbListUser(
            id = o.long("user_id") ?: o.long("id"),
            name = o.string("username") ?: o.string("name"),
            isVip = o.bool("is_supporter") ?: o.bool("is_vip") ?: false
        )
    }

    suspend fun getRatings(apiKey: String): Result<List<MdbListRating>> =
        pagedSync(apiKey, "/sync/ratings") { row, kind ->
            val rating = row.double("rating_precise") ?: row.double("rating") ?: return@pagedSync null
            if (rating <= 0.0) return@pagedSync null
            val (ids, season, episode) = row.coordinates(kind)
            MdbListRating(kind, ids, rating, row.string("rated_at"), season, episode)
        }

    /** [rating] 1..10 to set, `null` to clear. */
    suspend fun rate(apiKey: String, target: MdbListTarget, rating: Int?): Result<Boolean> {
        require(rating == null || rating in 1..10) { "rating must be 1..10" }
        val body = batchPayload(listOf(MdbListEntry(target, rating = rating)))
        val path = if (rating == null) "/sync/ratings/remove" else "/sync/ratings"
        return call(apiKey, "POST", path, body) { response -> response.notFoundCount() == 0 }
    }

    suspend fun getWatched(apiKey: String): Result<List<MdbListWatched>> =
        pagedSync(apiKey, "/sync/watched") { row, kind ->
            val media = row.obj(kind.name.lowercase()) ?: row
            val (ids, season, episode) = row.coordinates(kind)
            MdbListWatched(
                kind = kind,
                ids = ids,
                title = (media.obj("show") ?: row.obj("show") ?: media).string("title"),
                year = (media.obj("show") ?: row.obj("show") ?: media).int("year"),
                watchedAt = row.string("last_watched_at") ?: row.string("watched_at"),
                season = season,
                episode = episode
            )
        }

    suspend fun setWatched(
        apiKey: String,
        entries: List<MdbListEntry>,
        watched: Boolean
    ): Result<Boolean> {
        if (entries.isEmpty()) return Result.success(true)
        val path = if (watched) "/sync/watched" else "/sync/watched/remove"
        return call(apiKey, "POST", path, batchPayload(entries)) { response -> response.notFoundCount() == 0 }
    }

    suspend fun getWatchlist(apiKey: String): Result<List<MdbListWatchlistItem>> = call(
        apiKey, "GET", "/watchlist/items", query = mapOf("limit" to "1000")
    ) { body ->
        val root = body as? JsonObject
        val rows = buildList {
            root?.let {
                it.array("movies")?.forEach { e -> add(MdbListKind.MOVIE to e) }
                it.array("shows")?.forEach { e -> add(MdbListKind.SHOW to e) }
            }
            if (root == null && body is JsonArray) body.forEach { e ->
                val type = e.jsonObject.string("mediatype") ?: e.jsonObject.string("type")
                add((if (type == "movie") MdbListKind.MOVIE else MdbListKind.SHOW) to e)
            }
        }
        rows.mapNotNull { (kind, element) ->
            val row = element as? JsonObject ?: return@mapNotNull null
            val ids = row.ids()
            if (ids.isEmpty) return@mapNotNull null
            MdbListWatchlistItem(
                kind, ids, row.string("title"), row.int("release_year") ?: row.int("year"),
                row.string("watchlist_at") ?: row.string("added_at")
            )
        }
    }

    suspend fun setWatchlisted(apiKey: String, targets: List<MdbListTarget>, add: Boolean): Result<Boolean> {
        if (targets.isEmpty()) return Result.success(true)
        val path = if (add) "/watchlist/items/add" else "/watchlist/items/remove"
        return call(apiKey, "POST", path, batchPayload(targets.map { MdbListEntry(it) })) { response ->
            response.notFoundCount() == 0
        }
    }

    suspend fun getPlayback(apiKey: String): Result<List<MdbListPlayback>> =
        call(apiKey, "GET", "/sync/playback") { body ->
            (body as? JsonArray).orEmpty().mapNotNull { element ->
                val row = element as? JsonObject ?: return@mapNotNull null
                val isEpisode = row.string("type") == "episode"
                val media = (if (isEpisode) row.obj("show") else row.obj("movie")) ?: return@mapNotNull null
                val ep = if (isEpisode) row.obj("episode") else null
                if (isEpisode && ep == null) return@mapNotNull null
                val progress = row.double("progress") ?: return@mapNotNull null
                MdbListPlayback(
                    id = row.long("id") ?: 0L,
                    isEpisode = isEpisode,
                    ids = media.ids(),
                    title = media.string("title") ?: return@mapNotNull null,
                    year = media.int("year"),
                    season = ep?.int("season"),
                    episode = ep?.int("number"),
                    episodeTitle = ep?.string("title"),
                    progress = progress,
                    pausedAt = row.string("paused_at") ?: row.string("updated_at"),
                    runtimeMinutes = row.int("runtime")
                )
            }
        }

    /** Deletes the paused playback session for [target] (movie, or episode with season/episode). */
    suspend fun clearPlayback(apiKey: String, target: MdbListTarget): Result<Boolean> {
        val body = buildJsonObject {
            if (target.kind == MdbListKind.MOVIE) {
                put("movie", buildJsonObject { put("ids", target.ids.toJson()) })
            } else {
                put("show", buildJsonObject {
                    put("ids", target.ids.toJson())
                    put("season", target.season ?: return Result.failure(IllegalArgumentException("season required")))
                    put("episode", target.episode ?: return Result.failure(IllegalArgumentException("episode required")))
                })
            }
        }
        return call(apiKey, "POST", "/scrobble/clear", body) { true }
    }

    /** [action] is `start`, `pause` or `stop`; [progress] is 0..100. */
    suspend fun scrobble(apiKey: String, action: String, target: MdbListTarget, progress: Double): Result<Boolean> {
        val safe = if (action == "start" || action == "pause") action else "stop"
        val body = buildJsonObject {
            when (target.kind) {
                MdbListKind.MOVIE -> put("movie", buildJsonObject { put("ids", target.ids.toJson()) })
                else -> put("show", buildJsonObject {
                    put("ids", target.ids.toJson())
                    put("season", target.season ?: return Result.failure(IllegalArgumentException("season required")))
                    put("episode", target.episode ?: return Result.failure(IllegalArgumentException("episode required")))
                })
            }
            put("progress", progress.coerceIn(0.0, 100.0))
            put("app_name", "Euthopiar")
            put("app_version", appVersion)
        }
        // On v2 a pause never records a watch, and a repeated stop answers 409: already recorded.
        val result = call(apiKey, "POST", "/v2/scrobble/$safe", body) { true }
        val alreadyRecorded = safe == "stop" && (result.exceptionOrNull() as? MdbListApiException)?.status == 409
        return if (alreadyRecorded) Result.success(true) else result
    }

    // ----- internals -----

    private fun batchPayload(entries: List<MdbListEntry>): JsonObject = buildJsonObject {
        fun kotlinx.serialization.json.JsonObjectBuilder.extras(e: MdbListEntry) {
            e.watchedAt?.let { put("watched_at", it) }
            e.rating?.let { put("rating", it) }
        }
        val movies = entries.filter { it.target.kind == MdbListKind.MOVIE }
        val shows = entries.filter { it.target.kind == MdbListKind.SHOW }
        val nested = entries.filter { it.target.kind == MdbListKind.SEASON || it.target.kind == MdbListKind.EPISODE }
        if (movies.isNotEmpty()) put("movies", buildJsonArray {
            movies.forEach { e -> add(buildJsonObject { put("ids", e.target.ids.toJson()); extras(e) }) }
        })
        val showItems = buildJsonArray {
            shows.forEach { e -> add(buildJsonObject { put("ids", e.target.ids.toJson()); extras(e) }) }
            nested.groupBy { it.target.ids }.forEach { (ids, group) ->
                add(buildJsonObject {
                    put("ids", ids.toJson())
                    put("seasons", buildJsonArray {
                        group.groupBy { it.target.season ?: 0 }.forEach { (season, inSeason) ->
                            add(buildJsonObject {
                                put("number", season)
                                inSeason.firstOrNull { it.target.kind == MdbListKind.SEASON }?.let { extras(it) }
                                val eps = inSeason.filter { it.target.kind == MdbListKind.EPISODE }
                                if (eps.isNotEmpty()) put("episodes", buildJsonArray {
                                    eps.forEach { e ->
                                        add(buildJsonObject { put("number", e.target.episode ?: 0); extras(e) })
                                    }
                                })
                            })
                        }
                    })
                })
            }
        }
        if (showItems.isNotEmpty()) put("shows", showItems)
    }

    private suspend fun <T> pagedSync(
        apiKey: String,
        path: String,
        map: (JsonObject, MdbListKind) -> T?
    ): Result<List<T>> = runCatching {
        val out = mutableListOf<T>()
        var cursor: String? = null
        var offset = 0
        repeat(200) {
            val query = buildMap {
                put("limit", "1000")
                if (cursor != null) put("cursor", cursor!!) else if (offset > 0) put("offset", offset.toString())
            }
            val page = call(apiKey, "GET", path, query = query) { it }.getOrThrow()
            val root = page as? JsonObject ?: return@runCatching out
            var count = 0
            for ((key, kind) in listOf(
                "movies" to MdbListKind.MOVIE, "shows" to MdbListKind.SHOW,
                "seasons" to MdbListKind.SEASON, "episodes" to MdbListKind.EPISODE
            )) {
                root.array(key)?.forEach { element ->
                    count++
                    (element as? JsonObject)?.let { row -> map(row, kind)?.let(out::add) }
                }
            }
            val pagination = root.obj("pagination")
            val hasMore = pagination?.bool("has_more") ?: (count >= 1000)
            if (!hasMore || count == 0) return@runCatching out
            val next = pagination?.string("next_cursor")
            if (next != null) cursor = next else offset += 1000
        }
        out
    }

    private suspend fun <T> call(
        apiKey: String,
        method: String,
        path: String,
        body: JsonObject? = null,
        query: Map<String, String> = emptyMap(),
        parse: (JsonElement) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext Result.failure(IllegalArgumentException("No MDBList API key"))
        try {
            val url: HttpUrl = (BASE_URL + path).toHttpUrl().newBuilder().apply {
                addQueryParameter("apikey", apiKey)
                query.forEach { (k, v) -> addQueryParameter(k, v) }
            }.build()
            val request = Request.Builder().url(url).apply {
                if (method == "GET") get() else post((body?.toString() ?: "{}").toRequestBody(jsonMediaType))
            }.build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val reason = runCatching { json.parseToJsonElement(raw).jsonObject.string("error") }.getOrNull()
                    Result.failure(MdbListApiException(response.code, reason ?: "MDBList HTTP ${response.code}"))
                } else {
                    val element = if (raw.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(raw)
                    Result.success(parse(element))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val BASE_URL = "https://api.mdblist.com"
        private val shared by lazy { MdbListClient() }
        fun getInstance(): MdbListClient = shared

        /** Sent with scrobbles; set once by the app. */
        @Volatile
        var appVersion: String = "dev"
    }
}

// ----- JSON helpers -----

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString || it.contentOrNull != "null" }?.contentOrNull?.takeIf { it.isNotBlank() }
private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
private fun JsonObject.double(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull()
private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
private fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray

private fun JsonObject.ids(): MdbListIds {
    val src = obj("ids") ?: this
    return MdbListIds(
        imdb = src.string("imdb") ?: src.string("imdbid") ?: src.string("imdb_id"),
        tmdb = src.long("tmdb") ?: src.long("tmdbid"),
        tvdb = src.long("tvdb") ?: src.long("tvdbid")
    )
}

/** Show-level ids plus season/episode numbers for a sync row of the given [kind]. */
private fun JsonObject.coordinates(kind: MdbListKind): Triple<MdbListIds, Int?, Int?> {
    val media = obj(kind.name.lowercase()) ?: this
    return when (kind) {
        MdbListKind.MOVIE, MdbListKind.SHOW -> Triple(media.ids().takeUnless { it.isEmpty } ?: ids(), null, null)
        MdbListKind.SEASON -> Triple(
            (obj("show") ?: media.obj("show"))?.ids() ?: media.ids(),
            media.int("number") ?: media.int("season"), null
        )
        MdbListKind.EPISODE -> Triple(
            (obj("show") ?: media.obj("show"))?.ids() ?: media.ids(),
            media.int("season"), media.int("number") ?: media.int("episode")
        )
    }
}

private fun JsonElement.notFoundCount(): Int {
    val o = this as? JsonObject ?: return 0
    val notFound = (o["not_found"] as? JsonObject)?.values.orEmpty().sumOf { v ->
        when (v) {
            is JsonArray -> v.size
            is JsonPrimitive -> v.intOrNull ?: 0
            else -> 0
        }
    }
    return notFound + ((o["errors"] as? JsonArray)?.size ?: 0)
}
