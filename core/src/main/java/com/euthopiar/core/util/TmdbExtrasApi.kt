package com.euthopiar.core.util

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.TmdbCollection
import com.euthopiar.core.model.TmdbCompany
import com.euthopiar.core.model.TmdbExtras
import com.euthopiar.core.model.TmdbVideo
import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Fetches the "everything else" TMDB data for a title: all videos (trailers, teasers, clips,
 * behind the scenes), production companies / networks, collection, status, languages, budget.
 */
object TmdbExtrasApi {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = ConcurrentHashMap<String, TmdbExtras>()

    /** Most recent seasons to query for season-specific videos; keeps request fan-out bounded. */
    private const val MAX_SEASON_VIDEO_REQUESTS = 6

    /** Display order for video categories. Unknown types sort after these. */
    private val TYPE_ORDER = listOf(
        "Trailer", "Teaser", "Clip", "Behind the Scenes", "Featurette", "Bloopers", "Opening Credits", "Recap"
    )

    /**
     * Resolves a numeric TMDB id from whatever ids we have, then fetches extras.
     * Returns null if no TMDB id can be resolved or the request fails.
     */
    suspend fun fetch(
        mediaId: String,
        imdbId: String?,
        isTv: Boolean,
        client: OkHttpClient = DohDns.metadataClient,
        apiKey: String = TmdbBridge.DEFAULT_API_KEY
    ): TmdbExtras? = withContext(Dispatchers.IO) {
        val tmdbId = resolveTmdbId(client, mediaId, imdbId, isTv, apiKey) ?: return@withContext null
        val key = "${if (isTv) "tv" else "movie"}:$tmdbId"
        cache[key]?.let { return@withContext it }
        try {
            val extras = coroutineScope {
                val root = getJson(client, "$BASE/${if (isTv) "tv" else "movie"}/$tmdbId", apiKey,
                    "append_to_response=videos&include_video_language=en,null")
                    ?: return@coroutineScope null

                val mainVideos = root["videos"]?.jsonObject?.get("results")?.jsonArray
                    ?.mapNotNull { parseVideo(it, null) }.orEmpty()

                val seasonVideos = if (isTv) {
                    val seasons = root["seasons"]?.jsonArray
                        ?.mapNotNull { it.jsonObject.int("season_number") }
                        ?.filter { it > 0 }
                        ?.sortedDescending()
                        ?.take(MAX_SEASON_VIDEO_REQUESTS)
                        .orEmpty()
                    seasons.map { n ->
                        async {
                            getJson(client, "$BASE/tv/$tmdbId/season/$n/videos", apiKey, "include_video_language=en,null")
                                ?.get("results")?.jsonArray?.mapNotNull { parseVideo(it, n) }.orEmpty()
                        }
                    }.awaitAll().flatten()
                } else emptyList()

                val collectionRef = root["belongs_to_collection"] as? JsonObject
                val collection = collectionRef?.str("id")?.let { cid ->
                    val c = getJson(client, "$BASE/collection/$cid", apiKey, "")
                    val parts = c?.get("parts")?.jsonArray
                        ?.mapNotNull { parseCollectionPart(it.jsonObject) }
                        ?.sortedBy { it.releaseDate.orEmpty().ifBlank { "9999" } }
                        .orEmpty()
                    // A collection with only the current title adds nothing.
                    if (parts.size > 1) TmdbCollection(cid, collectionRef.str("name") ?: c?.str("name").orEmpty(), parts) else null
                }

                parseExtras(tmdbId, isTv, root, mainVideos + seasonVideos, collection)
            }
            extras?.also { cache[key] = it }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun resolveTmdbId(
        client: OkHttpClient, mediaId: String, imdbId: String?, isTv: Boolean, apiKey: String
    ): String? {
        val clean = mediaId.trim().removePrefix("tmdb:").removePrefix("tmdb/").substringBefore(':').substringBefore('/')
        if (clean.isNotEmpty() && clean.all { it.isDigit() }) return clean
        TmdbBridge.getCachedEnrichedDetails(mediaId, isTv)?.tmdbId?.takeIf { it.isNotBlank() }?.let { return it }
        val imdb = imdbId?.takeIf { it.startsWith("tt") } ?: clean.takeIf { it.startsWith("tt") }
        return imdb?.let { TmdbBridge.findTmdbIdByImdb(client, it, isTv, apiKey) }
    }

    internal fun parseExtras(
        tmdbId: String,
        isTv: Boolean,
        root: JsonObject,
        videos: List<TmdbVideo>,
        collection: TmdbCollection?
    ): TmdbExtras {
        val companies = buildList {
            if (isTv) root["networks"]?.jsonArray?.forEach { parseCompany(it.jsonObject, true)?.let(::add) }
            root["production_companies"]?.jsonArray?.forEach { parseCompany(it.jsonObject, false)?.let(::add) }
        }.distinctBy { it.id to it.isNetwork }

        return TmdbExtras(
            tmdbId = tmdbId,
            tagline = root.str("tagline")?.takeIf { it.isNotBlank() },
            status = root.str("status")?.takeIf { it.isNotBlank() },
            releaseDate = root.str(if (isTv) "first_air_date" else "release_date")?.takeIf { it.isNotBlank() },
            lastAirDate = root.str("last_air_date")?.takeIf { it.isNotBlank() },
            originalLanguage = root.str("original_language")?.let(::languageName),
            spokenLanguages = root["spoken_languages"]?.jsonArray
                ?.mapNotNull { it.jsonObject.str("english_name") }.orEmpty(),
            originCountries = root["origin_country"]?.jsonArray?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                ?: root["production_countries"]?.jsonArray?.mapNotNull { it.jsonObject.str("name") }.orEmpty(),
            homepage = root.str("homepage")?.takeIf { it.startsWith("http") },
            budget = root["budget"]?.let { (it as? JsonPrimitive)?.longOrNull }?.takeIf { it > 0 },
            revenue = root["revenue"]?.let { (it as? JsonPrimitive)?.longOrNull }?.takeIf { it > 0 },
            seasonCount = root.int("number_of_seasons"),
            episodeCount = root.int("number_of_episodes"),
            videos = sortVideos(videos),
            companies = companies,
            collection = collection
        )
    }

    internal fun sortVideos(videos: List<TmdbVideo>): List<TmdbVideo> =
        videos.distinctBy { it.key }
            .sortedWith(
                compareBy<TmdbVideo> {
                    val i = TYPE_ORDER.indexOfFirst { t -> t.equals(it.type, ignoreCase = true) }
                    if (i < 0) TYPE_ORDER.size else i
                }
                    // Show-level videos first, then newest season first.
                    .thenBy { it.seasonNumber != null }
                    .thenByDescending { it.seasonNumber ?: 0 }
                    .thenByDescending { it.official }
                    .thenByDescending { it.publishedAt.orEmpty() }
            )

    internal fun parseVideo(e: JsonElement, season: Int?): TmdbVideo? {
        val o = e.jsonObject
        if (!o.str("site").equals("YouTube", ignoreCase = true)) return null
        val key = o.str("key")?.takeIf { it.isNotBlank() } ?: return null
        return TmdbVideo(
            id = o.str("id") ?: key,
            key = key,
            name = o.str("name")?.takeIf { it.isNotBlank() } ?: "Video",
            type = o.str("type")?.takeIf { it.isNotBlank() } ?: "Trailer",
            official = (o["official"] as? JsonPrimitive)?.contentOrNull == "true",
            publishedAt = o.str("published_at"),
            seasonNumber = season
        )
    }

    private fun parseCompany(o: JsonObject, isNetwork: Boolean): TmdbCompany? {
        val id = o.str("id") ?: return null
        val name = o.str("name") ?: return null
        return TmdbCompany(
            id = id,
            name = name,
            logoUrl = o.str("logo_path")?.let { "https://image.tmdb.org/t/p/w185$it" },
            isNetwork = isNetwork
        )
    }

    private fun parseCollectionPart(o: JsonObject): MediaItem? {
        val id = o.str("id") ?: return null
        val title = o.str("title") ?: return null
        val date = o.str("release_date")?.takeIf { it.isNotBlank() }
        val poster = o.str("poster_path")?.let { "https://image.tmdb.org/t/p/w780$it" }
        return MediaItem(
            id = id,
            title = title,
            url = "tmdb://$id",
            posterUrl = poster,
            backdropUrl = o.str("backdrop_path")?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: poster,
            type = MediaType.MOVIE,
            year = date?.take(4)?.toIntOrNull(),
            rating = (o["vote_average"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it > 0 }
                ?.let { String.format(Locale.US, "%.1f", it) },
            provider = "tmdb",
            releaseDate = date
        )
    }

    private fun languageName(code: String): String =
        runCatching { Locale(code).getDisplayLanguage(Locale.ENGLISH) }.getOrNull()
            ?.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) } ?: code.uppercase()

    private fun getJson(client: OkHttpClient, base: String, apiKey: String, query: String): JsonObject? {
        val url = buildString {
            append(base)
            val params = listOf(query, if (apiKey.isNotBlank()) "api_key=$apiKey" else "").filter { it.isNotEmpty() }
            if (params.isNotEmpty()) append('?').append(params.joinToString("&"))
        }
        return try {
            val req = Request.Builder().url(url).header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                json.parseToJsonElement(resp.body?.string() ?: return null).jsonObject
            }
        } catch (_: Exception) {
            null
        }
    }

    private val BASE get() = TmdbBridge.BASE_URL

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
}
