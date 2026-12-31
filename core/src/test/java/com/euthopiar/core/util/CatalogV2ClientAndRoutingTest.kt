package com.euthopiar.core.util

import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.ReleaseStatus
import com.euthopiar.core.model.StreamingProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogV2ClientAndRoutingTest {

    @After
    fun tearDown() {
        CatalogV2Client.resetForTesting()
    }

    @Test
    fun slugifyRailMatchesGeneratorContract() {
        assertEquals("action_and_adventure", CatalogV2Client.slugifyRail("Action & Adventure"))
        assertEquals("sci_fi_and_fantasy_tv", CatalogV2Client.slugifyRail("Sci-Fi & Fantasy TV"))
        assertEquals("binge_worthy_tv_series", CatalogV2Client.slugifyRail("Binge-Worthy TV Series"))
        assertEquals("trending_today", CatalogV2Client.slugifyRail("Trending Today"))
    }

    @Test
    fun decodeCompactItemExpandsPathsAndPreservesFullMetahubLogos() {
        val raw = CatalogV2Client.V2CompactItem(
            id = "1399",
            t = "Sample Series",
            ty = "T",
            p = "/poster.jpg",
            b = null,
            y = 2024,
            r = 8.4,
            vc = 2400,
            rd = "2024-03-01",
            rs = "C",
            ep = 16,
            g = listOf("Drama", "Crime"),
            lang = "en",
            oc = listOf("US", "GB"),
            l = "https://images.metahub.space/logo/medium/tt0944947/img.png",
            cr = "TV-MA",
            rt = "88%"
        )
        val item = CatalogV2Client.decodeCompactItem(raw)
        assertNotNull(item)
        assertEquals(MediaType.TV_SERIES, item!!.type)
        assertEquals("https://image.tmdb.org/t/p/w780/poster.jpg", item.posterUrl)
        assertEquals(item.posterUrl, item.backdropUrl)
        assertEquals("https://images.metahub.space/logo/medium/tt0944947/img.png", item.logoUrl)
        assertEquals(ReleaseStatus.IN_CINEMAS, item.releaseStatus)
        assertEquals("8.4", item.rating)
        assertEquals(2400, item.voteCount)
        assertEquals(16, item.episodeCount)
        assertEquals("en", item.originalLanguage)
        assertEquals(listOf("US", "GB"), item.originCountry)
        assertEquals("tmdb://1399", item.url)
    }

    @Test
    fun parseImdbToTmdbMappingsAndSeedPreserveLiveEntries() {
        val parsed = CatalogV2Client.parseImdbToTmdbMappings(
            """{"tt0944947":"t:1399","tt0133093":"m:603","bad":"x:1","tt999":"m:abc"}"""
        )
        assertEquals(2, parsed.size)
        assertEquals("1399" to true, parsed["tt0944947"])
        assertEquals("603" to false, parsed["tt0133093"])

        TmdbBridge.recordIdMapping(tmdbId = "777", imdbId = "tt0133093", isTv = false)
        TmdbBridge.seedImdbMappings(parsed)
        assertEquals("1399", TmdbBridge.getCachedTmdbIdByImdb("tt0944947"))
        // Must NOT overwrite existing live mapping
        assertEquals("777", TmdbBridge.getCachedTmdbIdByImdb("tt0133093"))
    }

    @Test
    fun staticV2ProviderAndPagedShardsServeWithoutHittingWorker() = runBlocking {
        val now = System.currentTimeMillis()
        val tempDir = File(System.getProperty("java.io.tmpdir"), "euth_catv2_${System.nanoTime()}").apply { mkdirs() }
        try {
            val manifestJson = """
                {
                  "schemaVersion": 2,
                  "generatedAtMs": $now,
                  "imgBase": {
                    "poster": "https://image.tmdb.org/t/p/w780",
                    "backdrop": "https://image.tmdb.org/t/p/w1280",
                    "logo": "https://image.tmdb.org/t/p/w500"
                  },
                  "availableProviderRegions": ["IN"],
                  "pagedProviderRegions": ["IN"],
                  "providerFiles": { "IN": ["netflix"] },
                  "railIndex": {
                    "action_and_adventure": {
                      "path": "v2/pages/global/action_and_adventure.json",
                      "title": "Action & Adventure",
                      "maxPage": 5,
                      "totalItems": 100
                    }
                  }
                }
            """.trimIndent()
            val providerJson = """
                {
                  "generatedAtMs": $now,
                  "region": "IN",
                  "provider": "netflix",
                  "displayName": "Netflix",
                  "rows": [{
                    "slug": "trending_movies",
                    "title": "Trending Movies on Netflix",
                    "eyebrow": "NETFLIX",
                    "subtitle": "Popular films streaming now",
                    "type": "M",
                    "items": [
                      {"id":"1","t":"One","ty":"M","p":"/1.jpg","b":"/b1.jpg","l":"/l1.png"},
                      {"id":"2","t":"Two","ty":"M","p":"/2.jpg","b":"/b2.jpg","l":"/l2.png"},
                      {"id":"3","t":"Three","ty":"M","p":"/3.jpg","b":"/b3.jpg","l":"/l3.png"}
                    ]
                  }]
                }
            """.trimIndent()
            val pageJson = """
                {
                  "generatedAtMs": $now,
                  "slug": "action_and_adventure",
                  "title": "Action & Adventure",
                  "maxPage": 5,
                  "totalItems": 100,
                  "pages": {
                    "2": [
                      {"id":"21","t":"Twenty One","ty":"M","p":"/21.jpg","lang":"en","oc":["US"]}
                    ]
                  }
                }
            """.trimIndent()
            val provPageJson = """
                {
                  "generatedAtMs": $now,
                  "region": "IN",
                  "provider": "netflix",
                  "slug": "trending_movies",
                  "maxPage": 5,
                  "totalItems": 100,
                  "pages": {
                    "3": [
                      {"id":"31","t":"Thirty One","ty":"M","p":"/31.jpg"}
                    ]
                  }
                }
            """.trimIndent()

            val fakeClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val path = chain.request().url.encodedPath
                    val bodyStr = when {
                        path.endsWith("/v2/manifest.json") -> manifestJson
                        path.endsWith("/v2/providers/IN/netflix.json") -> providerJson
                        path.endsWith("/v2/pages/global/action_and_adventure.json") -> pageJson
                        path.endsWith("/v2/pages/prov/IN/netflix_trending_movies.json") -> provPageJson
                        else -> return@addInterceptor Response.Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(404)
                            .message("Not Found")
                            .body("{}".toResponseBody("application/json".toMediaType()))
                            .build()
                    }
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(bodyStr.toResponseBody("application/json".toMediaType()))
                        .build()
                }
                .build()

            CatalogV2Client.configure("https://example.test/Euthopiar-Catalogs", tempDir)

            val rows = CatalogV2Client.fetchProviderHomeRows(StreamingProvider.NETFLIX, "IN", fakeClient, now)
            assertNotNull(rows)
            assertEquals(1, rows!!.size)
            assertEquals("https://image.tmdb.org/t/p/w500/l1.png", rows[0].items[0].logoUrl)

            val globalPage2 = CatalogV2Client.fetchPagedItems("Action & Adventure", StreamingProvider.ALL, "IN", 2, fakeClient, now)
            assertNotNull(globalPage2)
            assertEquals("21", globalPage2!![0].id)
            assertEquals("en", globalPage2[0].originalLanguage)

            val provPage3 = CatalogV2Client.fetchPagedItems("Trending Movies on Netflix", StreamingProvider.NETFLIX, "IN", 3, fakeClient, now)
            assertNotNull(provPage3)
            assertEquals("31", provPage3!![0].id)

            // Uncovered region gracefully returns null so caller falls back to live Worker
            assertNull(CatalogV2Client.fetchProviderHomeRows(StreamingProvider.NETFLIX, "CA", fakeClient, now))
            assertNull(CatalogV2Client.fetchPagedItems("Action & Adventure", StreamingProvider.ALL, "IN", 6, fakeClient, now))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun resolveDiscoverUrlForRowFixesAllPhaseBRoutingBugs() {
        val us = listOf(ContentRegionPreset.UNITED_STATES)
        val southIn = listOf(ContentRegionPreset.SOUTH_INDIA_ALL)

        val familyDrama = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Indian Family Drama", StreamingProvider.ALL, southIn)
        assertNotNull(familyDrama)
        assertTrue(familyDrama!!.first.contains("/discover/movie"))
        assertEquals(MediaType.MOVIE, familyDrama.second)

        for (title in listOf("Action & Shonen Anime", "Fantasy & Sci-Fi Anime", "Comedy & Slice of Life Anime")) {
            val r = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow(title, StreamingProvider.ALL, us)
            assertNotNull("Expected non-null route for $title", r)
            assertTrue("Expected /discover/tv for $title", r!!.first.contains("/discover/tv"))
            assertEquals(MediaType.ANIME, r.second)
        }

        val animeFilms = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Critically Acclaimed Anime Films", StreamingProvider.ALL, us)
        assertNotNull(animeFilms)
        assertTrue(animeFilms!!.first.contains("/discover/movie"))
        assertEquals(MediaType.MOVIE, animeFilms.second)

        val popAnimeMovies = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Popular Anime Movies", StreamingProvider.ALL, us)
        assertEquals(MediaType.MOVIE, popAnimeMovies!!.second)

        val southCrime = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("South Indian Crime & Mystery", StreamingProvider.ALL, southIn)
        assertTrue(southCrime!!.first.contains("/discover/tv"))
        assertEquals(MediaType.TV_SERIES, southCrime.second)

        val usDrama = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("United States Drama", StreamingProvider.ALL, us)
        assertTrue(usDrama!!.first.contains("/discover/movie"))
        assertEquals(MediaType.MOVIE, usDrama.second)

        val usClassics = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("All-Time United States Classics", StreamingProvider.ALL, us)
        assertNotNull(usClassics)
        assertEquals(MediaType.MOVIE, usClassics!!.second)

        val usPopMovies = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Popular United States Movies", StreamingProvider.ALL, us)
        assertNotNull(usPopMovies)
        assertEquals(MediaType.MOVIE, usPopMovies!!.second)

        val usAdv = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("United States Adventure & Epic Stories", StreamingProvider.ALL, us)
        assertNotNull(usAdv)
        assertEquals(MediaType.MOVIE, usAdv!!.second)

        val tvSpecs = TmdbHomeDiscoveryClient.buildProviderRowSpecs(StreamingProvider.NETFLIX, "IN")
            .filter { it.forcedType == MediaType.TV_SERIES }
        assertTrue(tvSpecs.all { it.url.contains("10764") })
    }
}
