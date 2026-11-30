package com.euthopiar.core.util

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.PersonCredit
import com.euthopiar.core.model.PersonDetail
import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** TMDB person lookup (bio + combined credits) used by the actor/crew screen. */
object TmdbPeople {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = ConcurrentHashMap<String, PersonDetail>()

    // TMDB genre ids for Talk (10767) and News (10763): appearances as "Self" clutter filmographies.
    private val NOISE_GENRES = setOf(10767, 10763)

    suspend fun fetchPersonDetail(
        personId: String,
        client: OkHttpClient = DohDns.metadataClient,
        apiKey: String = TmdbBridge.DEFAULT_API_KEY
    ): PersonDetail? = withContext(Dispatchers.IO) {
        val id = personId.trim()
        if (id.isEmpty() || !id.all { it.isDigit() }) return@withContext null
        cache[id]?.let { return@withContext it }

        val url = buildString {
            append(TmdbBridge.BASE_URL).append("/person/").append(id)
            append("?append_to_response=combined_credits")
            if (apiKey.isNotBlank()) append("&api_key=").append(apiKey)
        }
        try {
            val req = Request.Builder().url(url).header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                parse(id, json.parseToJsonElement(body).jsonObject).also { cache[id] = it }
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parse(id: String, root: JsonObject): PersonDetail {
        val department = root.str("known_for_department")
        val credits = root["combined_credits"]?.jsonObject
        val cast = credits?.get("cast")?.jsonArray.orEmpty()
        val crew = credits?.get("crew")?.jsonArray.orEmpty()
        // Actors show acting credits; directors, writers and others show crew credits.
        val useCrew = department != null && department != "Acting" && crew.isNotEmpty()

        val entries = if (useCrew) crewCredits(crew) else castCredits(cast)
        val (movies, tv) = entries.partition { it.item.type == MediaType.MOVIE }
        return PersonDetail(
            id = id,
            name = root.str("name") ?: "",
            biography = root.str("biography")?.takeIf { it.isNotBlank() },
            birthday = root.str("birthday"),
            deathday = root.str("deathday"),
            placeOfBirth = root.str("place_of_birth"),
            profileUrl = root.str("profile_path")?.let { "https://image.tmdb.org/t/p/h632$it" },
            knownForDepartment = department,
            movieCredits = movies.sortedWith(CREDIT_ORDER),
            tvCredits = tv.sortedWith(CREDIT_ORDER)
        )
    }

    private val CREDIT_ORDER = compareByDescending<PersonCredit> { it.item.releaseDate.isNullOrBlank().not() }
        .thenByDescending { it.item.releaseDate.orEmpty() }

    private fun castCredits(arr: List<kotlinx.serialization.json.JsonElement>): List<PersonCredit> =
        arr.mapNotNull { e ->
            val o = e.jsonObject
            if (o.genreIds().any { it in NOISE_GENRES }) return@mapNotNull null
            toItem(o)?.let { PersonCredit(it, o.str("character")?.takeIf { c -> c.isNotBlank() }) }
        }.distinctBy { it.item.type to it.item.id }

    private fun crewCredits(arr: List<kotlinx.serialization.json.JsonElement>): List<PersonCredit> {
        val jobsById = LinkedHashMap<Pair<MediaType, String>, MutableList<String>>()
        val items = LinkedHashMap<Pair<MediaType, String>, MediaItem>()
        for (e in arr) {
            val o = e.jsonObject
            if (o.genreIds().any { it in NOISE_GENRES }) continue
            val item = toItem(o) ?: continue
            val key = item.type to item.id
            items.putIfAbsent(key, item)
            o.str("job")?.let { job -> jobsById.getOrPut(key) { mutableListOf() }.let { if (job !in it) it.add(job) } }
        }
        return items.map { (key, item) -> PersonCredit(item, jobsById[key]?.joinToString(", ")) }
    }

    private fun toItem(o: JsonObject): MediaItem? {
        val mediaType = o.str("media_type")
        val isTv = mediaType == "tv"
        if (!isTv && mediaType != "movie") return null
        val id = o.str("id") ?: return null
        val title = (if (isTv) o.str("name") else o.str("title")) ?: return null
        val date = (if (isTv) o.str("first_air_date") else o.str("release_date"))?.takeIf { it.isNotBlank() }
        val poster = o.str("poster_path")?.let { "https://image.tmdb.org/t/p/w780$it" }
        val backdrop = o.str("backdrop_path")?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: poster
        return MediaItem(
            id = id,
            title = title,
            url = "tmdb://$id",
            posterUrl = poster,
            backdropUrl = backdrop,
            type = if (isTv) MediaType.TV_SERIES else MediaType.MOVIE,
            year = date?.take(4)?.toIntOrNull(),
            rating = o["vote_average"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0 }
                ?.let { String.format(Locale.US, "%.1f", it) },
            provider = "tmdb",
            releaseDate = date
        )
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    private fun JsonObject.genreIds(): List<Int> =
        this["genre_ids"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull?.toIntOrNull() }.orEmpty()
}
