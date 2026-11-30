package com.euthopiar.core.util

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/** Browse TMDB titles by production company or TV network (TMDB `discover`). */
object TmdbBrowseApi {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    data class Page(val items: List<MediaItem>, val page: Int, val totalPages: Int) {
        val hasMore: Boolean get() = page < totalPages
    }

    /**
     * @param isNetwork networks only exist for TV; a network never returns movies.
     */
    suspend fun discover(
        companyId: String,
        isNetwork: Boolean,
        tv: Boolean,
        page: Int,
        client: OkHttpClient = DohDns.metadataClient,
        apiKey: String = TmdbBridge.DEFAULT_API_KEY
    ): Page? = withContext(Dispatchers.IO) {
        if (companyId.isEmpty() || !companyId.all { it.isDigit() }) return@withContext null
        if (isNetwork && !tv) return@withContext Page(emptyList(), 1, 1)
        val filter = if (isNetwork) "with_networks" else "with_companies"
        val url = buildString {
            append(TmdbBridge.BASE_URL).append("/discover/").append(if (tv) "tv" else "movie")
            append("?").append(filter).append("=").append(companyId)
            append("&sort_by=popularity.desc&page=").append(page)
            if (apiKey.isNotBlank()) append("&api_key=").append(apiKey)
        }
        try {
            val req = Request.Builder().url(url).header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                parse(json.parseToJsonElement(resp.body?.string() ?: return@withContext null).jsonObject, tv)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parse(root: JsonObject, tv: Boolean): Page {
        val items = root["results"]?.jsonArray?.mapNotNull { e ->
            val o = e.jsonObject
            val id = o.str("id") ?: return@mapNotNull null
            val title = (if (tv) o.str("name") else o.str("title")) ?: return@mapNotNull null
            val date = (if (tv) o.str("first_air_date") else o.str("release_date"))?.takeIf { it.isNotBlank() }
            val poster = o.str("poster_path")?.let { "https://image.tmdb.org/t/p/w780$it" }
            MediaItem(
                id = id,
                title = title,
                url = "tmdb://$id",
                posterUrl = poster,
                backdropUrl = o.str("backdrop_path")?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: poster,
                type = if (tv) MediaType.TV_SERIES else MediaType.MOVIE,
                year = date?.take(4)?.toIntOrNull(),
                rating = (o["vote_average"] as? JsonPrimitive)?.doubleOrNull?.takeIf { it > 0 }
                    ?.let { String.format(Locale.US, "%.1f", it) },
                provider = "tmdb",
                releaseDate = date
            )
        }.orEmpty()
        return Page(
            items = items,
            page = (root["page"] as? JsonPrimitive)?.intOrNull ?: 1,
            totalPages = (root["total_pages"] as? JsonPrimitive)?.intOrNull ?: 1
        )
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
}
