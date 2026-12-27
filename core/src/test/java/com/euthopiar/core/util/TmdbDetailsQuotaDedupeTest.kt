package com.euthopiar.core.util

import com.euthopiar.core.model.MediaType
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class TmdbDetailsQuotaDedupeTest {

    @Before
    fun setUp() {
        TmdbBridge.clearCachesForTesting()
    }

    private fun mockJsonClient(
        calls: AtomicInteger,
        capturedUrls: MutableList<String>,
        bodyForUrl: (String) -> String
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            val url = chain.request().url.toString()
            calls.incrementAndGet()
            capturedUrls.add(url)
            val body = bodyForUrl(url)
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        })
        .build()

    private fun failIfCalledClient(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            throw AssertionError("Unexpected network call: ${chain.request().url}")
        })
        .build()

    @Test
    fun fetchEnrichedDetails_appendsWatchProvidersAndSeedsBrandingCache() = runBlocking {
        val calls = AtomicInteger(0)
        val urls = mutableListOf<String>()
        val region = Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 } ?: "US"
        val mockDetailsJson = """
            {
              "id": 999001,
              "title": "Test Movie",
              "release_date": "2025-05-01",
              "poster_path": "/p.jpg",
              "backdrop_path": "/b.jpg",
              "overview": "Test overview",
              "vote_average": 8.0,
              "genres": [{"id": 18, "name": "Drama"}],
              "production_companies": [{"id": 1, "name": "Studio One", "logo_path": "/s1.png"}],
              "watch/providers": {
                "results": {
                  "$region": {
                    "flatrate": [{"provider_id": 8, "provider_name": "Netflix", "logo_path": "/nf.png", "display_priority": 1}]
                  }
                }
              },
              "images": {"logos": []},
              "videos": {"results": []},
              "recommendations": {"results": []},
              "credits": {"cast": [], "crew": []},
              "external_ids": {"imdb_id": "tt9990001"}
            }
        """.trimIndent()

        val client = mockJsonClient(calls, urls) { mockDetailsJson }
        val details = TmdbBridge.fetchEnrichedDetails(
            client = client,
            tmdbId = "999001",
            isTv = false,
            providerName = "tmdb",
            apiKey = ""
        )

        assertNotNull(details)
        assertTrue(
            "Expected watch/providers in append_to_response URL, got: $urls",
            urls.any { it.contains("watch/providers") || it.contains("watch%2Fproviders") }
        )

        val cachedBranding = TmdbMediaExtrasClient.loadCachedMediaBranding(
            mediaId = "999001",
            imdbId = "tt9990001",
            type = MediaType.MOVIE,
            region = region
        )
        assertNotNull("Expected branding cache to be seeded by fetchEnrichedDetails", cachedBranding)
        assertEquals("Studio One", cachedBranding!!.studios.first().name)
        assertEquals("Netflix", cachedBranding.watchProviders.first().name)
    }

    @Test
    fun fetchTmdbSeasons_keepsEpisodeRatingAndSeedsSeasonExtrasWithoutSecondCall() = runBlocking {
        val calls = AtomicInteger(0)
        val urls = mutableListOf<String>()
        val mockSeasonJson = """
            {
              "season_number": 1,
              "poster_path": "/season1.jpg",
              "episodes": [
                {
                  "episode_number": 1,
                  "name": "Pilot",
                  "overview": "First episode",
                  "still_path": "/ep1.jpg",
                  "runtime": 52,
                  "vote_average": 8.74,
                  "vote_count": 120
                }
              ]
            }
        """.trimIndent()

        val client = mockJsonClient(calls, urls) { mockSeasonJson }
        val seasons = TmdbBridge.fetchTmdbSeasons(
            client = client,
            tmdbId = "999002",
            seasons = listOf(1),
            apiKey = ""
        )

        val ep1 = seasons[1]?.get(1)
        assertNotNull(ep1)
        assertEquals("8.7", ep1!!.rating)
        assertEquals(1, calls.get())

        val extras = TmdbMediaExtrasClient.fetchSeasonExtras(
            mediaId = "999002",
            imdbId = null,
            seasonNumber = 1,
            client = failIfCalledClient()
        )
        assertNotNull(extras)
        assertEquals("https://image.tmdb.org/t/p/w342/season1.jpg", extras!!.seasonPosterUrl)
        assertEquals("8.7", extras.episodeRatings[1])
    }
}
