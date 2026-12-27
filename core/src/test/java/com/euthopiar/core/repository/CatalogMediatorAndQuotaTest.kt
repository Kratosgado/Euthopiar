package com.euthopiar.core.repository

import com.euthopiar.core.addons.AddonHttpResult
import com.euthopiar.core.addons.CatalogMetadataMediator
import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.model.MediaDetail
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.registry.PluginRegistry
import com.euthopiar.core.util.TmdbBridge
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CatalogMediatorAndQuotaTest {

    @Before
    fun setUp() {
        TmdbBridge.clearCachesForTesting()
        TmdbBridge.activeRegionPresets = listOf(ContentRegionPreset.GLOBAL)
        CatalogMetadataMediator.resetStateForTesting()
    }

    @After
    fun tearDown() {
        TmdbBridge.clearCachesForTesting()
        TmdbBridge.activeRegionPresets = listOf(ContentRegionPreset.GLOBAL)
        CatalogMetadataMediator.resetStateForTesting()
    }

    private fun jsonResponse(chain: okhttp3.Interceptor.Chain, code: Int, body: String): Response =
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()

    @Test
    fun searchGlobalProgressive_alwaysQueriesPrimaryAddonEvenWithLocalHits_withZeroCloudflareCalls() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val staticHomePayload = """
            {
              "generatedAtMs": ${System.currentTimeMillis()},
              "soapIds": [],
              "rows": [
                {
                  "title": "Trending Today",
                  "items": [
                    {
                      "id": "438631",
                      "title": "Dune",
                      "url": "tmdb://438631",
                      "posterUrl": "https://image.tmdb.org/t/p/w780/dune2021.jpg",
                      "type": "MOVIE",
                      "year": 2021,
                      "rating": "7.8"
                    },
                    {
                      "id": "693134",
                      "title": "Dune: Part Two",
                      "url": "tmdb://693134",
                      "posterUrl": "https://image.tmdb.org/t/p/w780/dune2.jpg",
                      "type": "MOVIE",
                      "year": 2024,
                      "rating": "8.3"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                when {
                    url.host == "thearcreactorguy.github.io" -> jsonResponse(chain, 200, staticHomePayload)
                    url.host.contains("euthopiar-vault") -> {
                        vaultCalls.incrementAndGet()
                        jsonResponse(chain, 500, "{}")
                    }
                    else -> jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        TmdbBridge.configureStaticCatalog("https://thearcreactorguy.github.io/Euthopiar-Catalogs")
        val seededRows = TmdbBridge.fetchHomeCatalog(mockClient, ContentRegionPreset.GLOBAL, apiKey = "")
        assertTrue(seededRows.isNotEmpty())
        assertEquals(0, vaultCalls.get())

        val nuvioMoviePayload = """
            {
              "metas": [
                {
                  "id": "tt0087182",
                  "type": "movie",
                  "name": "Dune",
                  "releaseInfo": "1984",
                  "imdbRating": "6.3",
                  "poster": "https://images.metahub.space/poster/small/tt0087182/img",
                  "genres": ["Sci-Fi", "Adventure"]
                },
                {
                  "id": "tt1160419",
                  "type": "movie",
                  "name": "Dune",
                  "releaseInfo": "2021",
                  "imdbRating": "8.0",
                  "poster": "https://images.metahub.space/poster/small/tt1160419/img",
                  "logo": "https://images.metahub.space/logo/medium/tt1160419/img",
                  "genres": ["Sci-Fi", "Drama"]
                },
                {
                  "id": "tt15239678",
                  "type": "movie",
                  "name": "Dune: Part Two",
                  "releaseInfo": "2024",
                  "imdbRating": "8.5",
                  "poster": "https://images.metahub.space/poster/small/tt15239678/img",
                  "genres": ["Sci-Fi", "Action"]
                },
                {
                  "id": "tt1935156",
                  "type": "movie",
                  "name": "Jodorowsky's Dune",
                  "releaseInfo": "2013",
                  "imdbRating": "8.0",
                  "poster": "https://images.metahub.space/poster/small/tt1935156/img",
                  "genres": ["Documentary"]
                }
              ]
            }
        """.trimIndent()

        val nuvioSeriesPayload = """
            {
              "metas": [
                {
                  "id": "tt0142032",
                  "type": "series",
                  "name": "Frank Herbert's Dune",
                  "releaseInfo": "2000",
                  "imdbRating": "7.0",
                  "poster": "https://images.metahub.space/poster/small/tt0142032/img",
                  "genres": ["Sci-Fi"]
                }
              ]
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                when {
                    url.contains("/catalog/movie/") -> AddonHttpResult(200, nuvioMoviePayload)
                    url.contains("/catalog/series/") -> AddonHttpResult(200, nuvioSeriesPayload)
                    else -> AddonHttpResult(404, "")
                }
            }
        }

        val snapshots = repo.searchGlobalProgressive("Dune").toList()
        assertTrue(snapshots.size >= 2)
        assertTrue(snapshots.first().isRefining)

        val finalSnapshot = snapshots.last()
        assertFalse(finalSnapshot.isRefining)
        assertFalse(finalSnapshot.usedDeepCatalog)
        assertEquals(0, vaultCalls.get())

        val items = finalSnapshot.items
        assertTrue(items.any { it.id == "438631" && it.year == 2021 })
        assertTrue(items.any { it.id == "693134" && it.year == 2024 })
        assertTrue(items.any { it.id == "tt0087182" && it.year == 1984 && it.genres.contains("Sci-Fi") })
        assertTrue(items.any { it.id == "tt1935156" && it.genres == listOf("Documentary") })
        assertTrue(items.any { it.id == "tt0142032" && it.type == MediaType.TV_SERIES })

        val enrichedDune2021 = items.first { it.id == "438631" }
        assertTrue(enrichedDune2021.genres.contains("Sci-Fi"))
        assertEquals("https://images.metahub.space/logo/medium/tt1160419/img", enrichedDune2021.logoUrl)
    }

    @Test
    fun searchGlobalProgressive_sequentialZeroOverlapFailoverToCloudflare_whenPrimaryFails() = runBlocking {
        val callTrace = CopyOnWriteArrayList<String>()
        val primaryCalls = AtomicInteger(0)
        val vaultCalls = AtomicInteger(0)

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                if (url.host.contains("euthopiar-vault")) {
                    callTrace.add("cloudflare")
                    vaultCalls.incrementAndGet()
                    val title = if ((url.queryParameter("query") ?: "").contains("Interstellar", ignoreCase = true)) {
                        "Interstellar"
                    } else {
                        "Oppenheimer"
                    }
                    val id = if (title == "Interstellar") 157336 else 872585
                    val body = """
                        {
                          "page": 1,
                          "results": [
                            {
                              "id": $id,
                              "media_type": "movie",
                              "title": "$title",
                              "poster_path": "/p.jpg",
                              "backdrop_path": "/b.jpg",
                              "vote_average": 8.5,
                              "release_date": "2023-07-19"
                            }
                          ]
                        }
                    """.trimIndent()
                    jsonResponse(chain, 200, body)
                } else {
                    jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { _ ->
                callTrace.add("primary")
                primaryCalls.incrementAndGet()
                AddonHttpResult(503, "Service Unavailable")
            }
        }

        val firstSnapshots = repo.searchGlobalProgressive("Oppenheimer").toList()
        val firstFinal = firstSnapshots.last()
        assertFalse(firstFinal.isRefining)
        assertTrue(firstFinal.usedDeepCatalog)
        assertTrue(firstFinal.items.any { it.title == "Oppenheimer" })
        assertTrue(CatalogMetadataMediator.isPrimaryCircuitOpen())

        val firstPrimaryIdx = callTrace.indexOfFirst { it == "primary" }
        val firstCloudflareIdx = callTrace.indexOfFirst { it == "cloudflare" }
        assertTrue(firstPrimaryIdx >= 0)
        assertTrue(firstCloudflareIdx > firstPrimaryIdx)
        assertEquals(2, primaryCalls.get())
        assertEquals(1, vaultCalls.get())

        val secondSnapshots = repo.searchGlobalProgressive("Interstellar").toList()
        val secondFinal = secondSnapshots.last()
        assertTrue(secondFinal.usedDeepCatalog)
        assertTrue(secondFinal.items.any { it.title == "Interstellar" })
        assertEquals("Circuit breaker must skip primary completely on next query", 2, primaryCalls.get())
        assertEquals(2, vaultCalls.get())
    }

    @Test
    fun searchGlobalProgressive_normalizesPunctuationAndCachesByLocaleRegion() = runBlocking {
        val requestedUrls = CopyOnWriteArrayList<String>()
        val vaultCalls = AtomicInteger(0)

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                }
                jsonResponse(chain, 404, "{}")
            }
            .build()

        val spiderManPayload = """
            {
              "metas": [
                {
                  "id": "tt0145487",
                  "type": "movie",
                  "name": "Spider-Man",
                  "releaseInfo": "2002",
                  "imdbRating": "7.4",
                  "poster": "https://images.metahub.space/poster/small/tt0145487/img",
                  "genres": ["Action", "Sci-Fi"]
                }
              ]
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                requestedUrls.add(url)
                if (url.contains("/catalog/movie/")) {
                    AddonHttpResult(200, spiderManPayload)
                } else {
                    AddonHttpResult(200, """{"metas":[]}""")
                }
            }
        }

        val first = repo.searchGlobalProgressive("Spider-Man").toList().last()
        assertFalse(first.usedDeepCatalog)
        assertEquals(2, requestedUrls.size)
        assertEquals(0, vaultCalls.get())

        val second = repo.searchGlobalProgressive("  spider   man  ").toList().last()
        assertEquals("Normalized query must hit 24h search cache with 0 primary calls", 2, requestedUrls.size)
        assertEquals(first.items.map { it.id }, second.items.map { it.id })
        assertEquals(0, vaultCalls.get())

        CatalogMetadataMediator.updateLocaleAndRegion("hi", listOf(ContentRegionPreset.INDIA_ALL))
        assertEquals("hi-IN", CatalogMetadataMediator.activeLanguageTag)
        assertEquals("IN", CatalogMetadataMediator.activeRegionCode)

        requestedUrls.clear()
        val localized = repo.searchGlobalProgressive("Spider-Man").toList().last()
        assertFalse(localized.usedDeepCatalog)
        assertEquals(2, requestedUrls.size)
        assertTrue(
            requestedUrls.all { url ->
                url.contains("%7B%22language%22%3A%22hi-IN%22%2C%22region%22%3A%22IN%22%7D")
            }
        )
        assertEquals(0, vaultCalls.get())
    }

    @Test
    fun getDetails_servesNumericTmdbAndImdbFromPrimaryAddonWithCastPhotosAndZeroCloudflareCalls() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val requestedMetaUrls = CopyOnWriteArrayList<String>()

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                }
                jsonResponse(chain, 404, "{}")
            }
            .build()

        val dune2MetaPayload = """
            {
              "meta": {
                "id": "tt15239678",
                "imdb_id": "tt15239678",
                "type": "movie",
                "name": "Dune: Part Two",
                "poster": "https://images.metahub.space/poster/small/tt15239678/img",
                "background": "https://images.metahub.space/background/medium/tt15239678/img",
                "logo": "https://images.metahub.space/logo/medium/tt15239678/img",
                "description": "Paul Atreides unites with Chani and the Fremen while seeking revenge.",
                "releaseInfo": "2024",
                "imdbRating": "8.5",
                "ageRating": "UA",
                "genres": ["Science Fiction", "Adventure"],
                "runtime": "166 min",
                "app_extras": {
                  "cast": [
                    {
                      "name": "Timothée Chalamet",
                      "character": "Paul Atreides",
                      "photo": "https://image.tmdb.org/t/p/w276_and_h350_face/timothee.jpg"
                    },
                    {
                      "name": "Zendaya",
                      "character": "Chani",
                      "photo": "https://image.tmdb.org/t/p/w276_and_h350_face/zendaya.jpg"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                requestedMetaUrls.add(url)
                if (url.endsWith("/meta/movie/tmdb:693134.json") || url.endsWith("/meta/movie/tt15239678.json")) {
                    AddonHttpResult(200, dune2MetaPayload)
                } else {
                    AddonHttpResult(404, "")
                }
            }
        }

        CatalogMetadataMediator.registerCatalogItems(
            listOf(
                CatalogRow(
                    title = "Sci-Fi Picks",
                    items = listOf(
                        MediaItem(
                            id = "157336",
                            title = "Interstellar",
                            url = "tmdb://157336",
                            posterUrl = "https://image.tmdb.org/t/p/w780/int.jpg",
                            type = MediaType.MOVIE,
                            year = 2014,
                            rating = "8.7",
                            genres = listOf("Science Fiction", "Adventure")
                        ),
                        MediaItem(
                            id = "353081",
                            title = "Comedy Special",
                            url = "tmdb://353081",
                            posterUrl = "https://image.tmdb.org/t/p/w780/com.jpg",
                            type = MediaType.MOVIE,
                            year = 2020,
                            rating = "6.5",
                            genres = listOf("Comedy")
                        )
                    )
                )
            )
        )

        val numericDetail = repo.getDetails(mediaId = "693134", type = MediaType.MOVIE, providerName = "tmdb")
        assertEquals("693134", numericDetail.id)
        assertEquals("tt15239678", numericDetail.imdbId)
        assertEquals("UA", numericDetail.contentRating)
        assertEquals("Timothée Chalamet", numericDetail.cast.first().name)
        assertEquals("Paul Atreides", numericDetail.cast.first().character)
        assertNotNull(numericDetail.cast.first().profileUrl)
        assertTrue("Online Nuvio details must not be poisoned by local pool fallback", numericDetail.recommendations.isEmpty())
        assertEquals(0, vaultCalls.get())
        assertTrue(requestedMetaUrls.any { it.endsWith("/meta/movie/tmdb:693134.json") })

        val imdbDetail = repo.getDetails(mediaId = "tt15239678", type = MediaType.MOVIE)
        assertEquals("tt15239678", imdbDetail.id)
        assertEquals("tt15239678", imdbDetail.imdbId)
        assertEquals("UA", imdbDetail.contentRating)
        assertNotNull(imdbDetail.cast.first().profileUrl)
        assertTrue(imdbDetail.recommendations.isEmpty())
        assertEquals(0, vaultCalls.get())
        val localRelated = CatalogMetadataMediator.buildLocalRelatedItems(numericDetail, limit = 12)
        assertEquals("157336", localRelated.first().id)
    }

    @Test
    fun searchGlobalDeep_explicitlyQueriesCloudflareAndMergesResults() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                if (url.host.contains("euthopiar-vault") && url.encodedPath == "/3/search/multi") {
                    vaultCalls.incrementAndGet()
                    val body = """
                        {
                          "page": 1,
                          "results": [
                            {
                              "id": 78,
                              "media_type": "movie",
                              "title": "Blade Runner",
                              "poster_path": "/br.jpg",
                              "backdrop_path": "/br_b.jpg",
                              "vote_average": 8.1,
                              "release_date": "1982-06-25"
                            },
                            {
                              "id": 335984,
                              "media_type": "movie",
                              "title": "Blade Runner 2049",
                              "poster_path": "/br2049.jpg",
                              "backdrop_path": "/br2049_b.jpg",
                              "vote_average": 8.0,
                              "release_date": "2017-10-04"
                            }
                          ]
                        }
                    """.trimIndent()
                    jsonResponse(chain, 200, body)
                } else {
                    jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        val nuvioPayload = """
            {
              "metas": [
                {
                  "id": "tt0083658",
                  "type": "movie",
                  "name": "Blade Runner",
                  "releaseInfo": "1982",
                  "imdbRating": "8.1",
                  "poster": "https://images.metahub.space/poster/small/tt0083658/img",
                  "genres": ["Sci-Fi", "Thriller"]
                }
              ]
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                if (url.contains("/catalog/movie/")) {
                    AddonHttpResult(200, nuvioPayload)
                } else {
                    AddonHttpResult(200, """{"metas":[]}""")
                }
            }
        }

        val initialFinal = repo.searchGlobalProgressive("Blade Runner").toList().last()
        assertFalse(initialFinal.usedDeepCatalog)
        assertEquals(0, vaultCalls.get())
        assertEquals(1, initialFinal.items.size)

        val deepSnapshots = repo.searchGlobalDeep("Blade Runner").toList()
        val deepFinal = deepSnapshots.last()
        assertFalse(deepFinal.isRefining)
        assertTrue(deepFinal.usedDeepCatalog)
        assertEquals(1, vaultCalls.get())
        assertTrue(deepFinal.items.any { it.id == "335984" })
        assertTrue(deepFinal.items.any { it.id == "78" && it.genres.contains("Sci-Fi") })
    }

    @Test
    fun resolveLogoUrlZeroCloudflare_usesMediatorAndNeverFallsBackToCloudflare() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val addonCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                }
                jsonResponse(chain, 500, "{}")
            }
            .build()

        val nuvioMetaPayload = """
            {
              "meta": {
                "id": "tt0137523",
                "type": "movie",
                "name": "Fight Club",
                "poster": "https://image.tmdb.org/t/p/w780/fc_poster.jpg",
                "background": "https://image.tmdb.org/t/p/w1280/fc_bg.jpg",
                "logo": "https://image.tmdb.org/t/p/w500/fc_logo.png"
              }
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                addonCalls.incrementAndGet()
                if (url.contains("tmdb%3A550.json") || url.contains("tmdb:550.json")) {
                    AddonHttpResult(200, nuvioMetaPayload)
                } else {
                    AddonHttpResult(404, "{}")
                }
            }
        }

        // Cache hit via primary addon meta populates both numeric ID and imdbId logo lookup
        val resolved = repo.resolveLogoUrlZeroCloudflare(mediaId = "tmdb:550", isTv = false)
        assertEquals("https://image.tmdb.org/t/p/w500/fc_logo.png", resolved)
        assertEquals(1, addonCalls.get())
        assertEquals(0, vaultCalls.get())
        assertEquals(resolved, CatalogMetadataMediator.getCachedLogoUrl("550"))
        assertEquals(resolved, CatalogMetadataMediator.getCachedLogoUrl("tt0137523"))

        // Second lookup is served synchronously from cache with zero additional calls
        val cachedSecond = repo.resolveLogoUrlZeroCloudflare(mediaId = "tt0137523", isTv = false)
        assertEquals(resolved, cachedSecond)
        assertEquals(1, addonCalls.get())
        assertEquals(0, vaultCalls.get())

        // Missing logo on 404 must return null cleanly without invoking Cloudflare Worker
        val missing = repo.resolveLogoUrlZeroCloudflare(mediaId = "9999999", isTv = false)
        assertNull(missing)
        assertEquals(0, vaultCalls.get())
    }

    @Test
    fun searchGlobalProgressive_autoCorrectsMisspelledQueryViaImdbAndNuvio_withZeroCloudflareCalls() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                }
                jsonResponse(chain, 404, "{}")
            }
            .build()

        val nuvioBreakingBadSeries = """
            {
              "metas": [
                {
                  "id": "tt0903747",
                  "type": "series",
                  "name": "Breaking Bad",
                  "releaseInfo": "2008",
                  "imdbRating": "9.5",
                  "poster": "https://image.tmdb.org/t/p/w500/bb.jpg",
                  "genres": ["Drama", "Crime"]
                }
              ]
            }
        """.trimIndent()

        val imdbSuggestionPayload = """
            {
              "d": [
                {
                  "id": "tt0903747",
                  "l": "Breaking Bad",
                  "qid": "tvSeries",
                  "y": 2008,
                  "i": { "imageUrl": "https://m.media-amazon.com/images/M/bb._V1_.jpg" }
                }
              ]
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                when {
                    url.contains("search=braking", ignoreCase = true) -> AddonHttpResult(200, """{"metas":[]}""")
                    url.contains("/catalog/series/") && url.contains("Breaking%20Bad", ignoreCase = true) ->
                        AddonHttpResult(200, nuvioBreakingBadSeries)
                    else -> AddonHttpResult(200, """{"metas":[]}""")
                }
            }
            suggestionHttpGet = { _ -> AddonHttpResult(200, imdbSuggestionPayload) }
        }

        val finalSnapshot = repo.searchGlobalProgressive("braking bad").toList().last()
        assertFalse(finalSnapshot.isRefining)
        assertFalse(finalSnapshot.usedDeepCatalog)
        assertEquals("Breaking Bad", finalSnapshot.correctedQuery)
        assertTrue(finalSnapshot.items.any { it.id == "tt0903747" && it.rating == "9.5" })
        assertEquals("Typo search must resolve via IMDb + Nuvio with 0 Cloudflare calls", 0, vaultCalls.get())
    }

    @Test
    fun nuvioSeriesMeta_extractsSeasonPostersRuntimesAndTmdbLink_andMarksSeasonLoaded() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                }
                jsonResponse(chain, 404, "{}")
            }
            .build()

        val esrefNuvioPayload = """
            {
              "meta": {
                "id": "tt47723123",
                "type": "series",
                "name": "Eshref Tek",
                "poster": "https://image.tmdb.org/t/p/w500/esref.jpg",
                "background": "https://image.tmdb.org/t/p/w1280/esref_bg.jpg",
                "description": "Crime drama.",
                "links": [
                  { "name": "TMDB", "category": "source", "url": "https://www.themoviedb.org/tv/337372" }
                ],
                "app_extras": {
                  "seasonPosters": [
                    "https://image.tmdb.org/t/p/w500/esref_s1.jpg"
                  ]
                },
                "videos": [
                  {
                    "id": "tt47723123:1:1",
                    "title": "Episode 1",
                    "season": 1,
                    "episode": 1,
                    "rating": "9.6",
                    "runtime": "1h53min",
                    "thumbnail": "https://image.tmdb.org/t/p/w500/ep1.jpg",
                    "seasonPoster": "https://image.tmdb.org/t/p/w500/esref_s1.jpg"
                  }
                ]
              }
            }
        """.trimIndent()

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { url ->
                if (url.endsWith("/meta/series/tmdb:337372.json")) {
                    AddonHttpResult(200, esrefNuvioPayload)
                } else {
                    AddonHttpResult(404, "")
                }
            }
        }

        val detail = repo.getDetails(mediaId = "337372", type = MediaType.TV_SERIES, providerName = "tmdb")
        assertEquals("https://image.tmdb.org/t/p/w500/esref_s1.jpg", detail.seasonPosters[1])
        assertEquals("9.6", detail.episodes.first().rating)
        assertEquals("1h53min", detail.episodes.first().duration)
        assertEquals("337372", TmdbBridge.getCachedTmdbIdByImdb("tt47723123"))
        assertTrue("Addon-delivered episodes with ratings/stills must count as loaded", repo.isSeasonLoaded(detail, 1))
        assertEquals(0, vaultCalls.get())
    }

    @Test
    fun buildLocalRelatedItems_returnsEmptyWhenCandidatesHaveNoGenreOverlapOrEmptyGenres() {
        CatalogMetadataMediator.registerMediaItems(
            listOf(
                MediaItem(
                    id = "101",
                    title = "Top Rated RomCom",
                    url = "tmdb://101",
                    posterUrl = "https://image.tmdb.org/t/p/w780/romcom.jpg",
                    type = MediaType.MOVIE,
                    year = 2024,
                    rating = "9.4",
                    genres = listOf("Romance", "Comedy")
                ),
                MediaItem(
                    id = "102",
                    title = "Genreless Classic",
                    url = "tmdb://102",
                    posterUrl = "https://image.tmdb.org/t/p/w780/classic.jpg",
                    type = MediaType.MOVIE,
                    year = 2023,
                    rating = "9.8",
                    genres = emptyList()
                )
            )
        )

        val horrorDetail = MediaDetail(
            id = "900",
            title = "Night Terror",
            url = "tmdb://900",
            posterUrl = "https://image.tmdb.org/t/p/w780/horror.jpg",
            backdropUrl = null,
            type = MediaType.MOVIE,
            year = 2024,
            synopsis = "A haunted house horror.",
            genres = listOf("Horror", "Thriller")
        )

        assertTrue(CatalogMetadataMediator.buildLocalRelatedItems(horrorDetail, limit = 12).isEmpty())

        val genrelessDetail = horrorDetail.copy(genres = emptyList())
        assertTrue(CatalogMetadataMediator.buildLocalRelatedItems(genrelessDetail, limit = 12).isEmpty())
    }

    @Test
    fun buildLocalRelatedItems_normalizesSciFiSynonymsAndCompoundGenres() {
        CatalogMetadataMediator.registerMediaItems(
            listOf(
                MediaItem(
                    id = "201",
                    title = "Star Voyage",
                    url = "tmdb://201",
                    posterUrl = "https://image.tmdb.org/t/p/w780/sv.jpg",
                    type = MediaType.TV_SERIES,
                    year = 2023,
                    rating = "8.1",
                    genres = listOf("Sci-Fi & Fantasy", "Action & Adventure")
                ),
                MediaItem(
                    id = "202",
                    title = "City Courtroom",
                    url = "tmdb://202",
                    posterUrl = "https://image.tmdb.org/t/p/w780/court.jpg",
                    type = MediaType.TV_SERIES,
                    year = 2024,
                    rating = "9.5",
                    genres = listOf("Drama", "Crime")
                )
            )
        )

        val detail = MediaDetail(
            id = "200",
            title = "Galaxy Bound",
            url = "tmdb://200",
            posterUrl = "https://image.tmdb.org/t/p/w780/gb.jpg",
            backdropUrl = null,
            type = MediaType.TV_SERIES,
            year = 2024,
            synopsis = "Space exploration.",
            genres = listOf("Science Fiction", "Adventure")
        )

        val recs = CatalogMetadataMediator.buildLocalRelatedItems(detail, limit = 12)
        assertEquals(listOf("201"), recs.map { it.id })
    }

    @Test
    fun buildLocalRelatedItems_separatesAnimeFromLiveActionTvSeries() {
        CatalogMetadataMediator.registerMediaItems(
            listOf(
                MediaItem(
                    id = "301",
                    title = "Shonen Blade",
                    url = "tmdb://301",
                    posterUrl = "https://image.tmdb.org/t/p/w780/anime1.jpg",
                    type = MediaType.ANIME,
                    year = 2023,
                    rating = "9.1",
                    genres = listOf("Animation", "Action", "Drama")
                ),
                MediaItem(
                    id = "302",
                    title = "Live Action Precinct",
                    url = "tmdb://302",
                    posterUrl = "https://image.tmdb.org/t/p/w780/tv1.jpg",
                    type = MediaType.TV_SERIES,
                    year = 2024,
                    rating = "8.7",
                    genres = listOf("Action", "Drama")
                )
            )
        )

        val liveTv = MediaDetail(
            id = "300",
            title = "Wire Unit",
            url = "tmdb://300",
            posterUrl = "https://image.tmdb.org/t/p/w780/wire.jpg",
            backdropUrl = null,
            type = MediaType.TV_SERIES,
            year = 2024,
            synopsis = "Police series.",
            genres = listOf("Action", "Drama")
        )
        assertEquals(listOf("302"), CatalogMetadataMediator.buildLocalRelatedItems(liveTv).map { it.id })

        val animeDetail = MediaDetail(
            id = "303",
            title = "Spirit Quest",
            url = "tmdb://303",
            posterUrl = "https://image.tmdb.org/t/p/w780/sq.jpg",
            backdropUrl = null,
            type = MediaType.ANIME,
            year = 2024,
            synopsis = "Anime quest.",
            genres = listOf("Animation", "Action")
        )
        assertEquals(listOf("301"), CatalogMetadataMediator.buildLocalRelatedItems(animeDetail).map { it.id })
    }

    @Test
    fun buildLocalRelatedItems_rejectsToneConflictsAndRanksJaccardAboveHighRatedSingleOverlap() {
        CatalogMetadataMediator.registerMediaItems(
            listOf(
                MediaItem(
                    id = "401",
                    title = "Puppy Adventure",
                    url = "tmdb://401",
                    posterUrl = "https://image.tmdb.org/t/p/w780/puppy.jpg",
                    type = MediaType.MOVIE,
                    year = 2024,
                    rating = "9.3",
                    genres = listOf("Family", "Drama")
                ),
                MediaItem(
                    id = "402",
                    title = "Bloated Drama Hit",
                    url = "tmdb://402",
                    posterUrl = "https://image.tmdb.org/t/p/w780/bloated.jpg",
                    type = MediaType.MOVIE,
                    year = 2024,
                    rating = "9.8",
                    genres = listOf("Drama", "Comedy", "Romance", "Music")
                ),
                MediaItem(
                    id = "403",
                    title = "True Crime Doc",
                    url = "tmdb://403",
                    posterUrl = "https://image.tmdb.org/t/p/w780/doc.jpg",
                    type = MediaType.MOVIE,
                    year = 2023,
                    rating = "8.9",
                    genres = listOf("Documentary", "Horror")
                ),
                MediaItem(
                    id = "404",
                    title = "Haunted Cabin",
                    url = "tmdb://404",
                    posterUrl = "https://image.tmdb.org/t/p/w780/cabin.jpg",
                    type = MediaType.MOVIE,
                    year = 2022,
                    rating = "7.4",
                    genres = listOf("Horror", "Drama")
                ),
                MediaItem(
                    id = "405",
                    title = "Midnight Asylum",
                    url = "tmdb://405",
                    posterUrl = "https://image.tmdb.org/t/p/w780/asylum.jpg",
                    type = MediaType.MOVIE,
                    year = 2023,
                    rating = "7.1",
                    genres = listOf("Horror")
                )
            )
        )

        val horrorDetail = MediaDetail(
            id = "400",
            title = "Quiet Dread",
            url = "tmdb://400",
            posterUrl = "https://image.tmdb.org/t/p/w780/dread.jpg",
            backdropUrl = null,
            type = MediaType.MOVIE,
            year = 2024,
            synopsis = "Psychological horror drama.",
            genres = listOf("Horror", "Drama")
        )

        val recs = CatalogMetadataMediator.buildLocalRelatedItems(horrorDetail, limit = 12)
        val ids = recs.map { it.id }
        assertFalse("Family + Drama must not match Horror + Drama on lone Drama", ids.contains("401"))
        assertFalse("Documentary must not match fiction on overlap < 2", ids.contains("403"))
        assertEquals("404", ids.first())
        assertTrue("Focused single-genre Horror match must beat bloated high-rated Drama mismatch", ids.indexOf("405") < ids.indexOf("402"))
    }

    @Test
    fun fetchPrimaryAddonMeta_leavesRecommendationsEmptySoCachedTmdbRecommendationsWin() = runBlocking {
        val vaultCalls = AtomicInteger(0)
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (chain.request().url.host.contains("euthopiar-vault")) {
                    vaultCalls.incrementAndGet()
                    val body = """
                        {
                          "id": 777001,
                          "name": "Interstellar Echoes",
                          "first_air_date": "2024-01-01",
                          "poster_path": "/p.jpg",
                          "backdrop_path": "/b.jpg",
                          "overview": "Sci-fi journey.",
                          "vote_average": 8.4,
                          "genres": [{"id": 10765, "name": "Sci-Fi & Fantasy"}],
                          "seasons": [{"season_number": 1, "episode_count": 8, "name": "Season 1"}],
                          "external_ids": {"imdb_id": "tt7770001"},
                          "credits": {"cast": [], "crew": []},
                          "videos": {"results": []},
                          "images": {"logos": []},
                          "recommendations": {
                            "results": [
                              {
                                "id": 888001,
                                "media_type": "tv",
                                "name": "TMDB Curated Pick",
                                "poster_path": "/rec.jpg",
                                "first_air_date": "2023-05-01",
                                "vote_average": 8.0,
                                "vote_count": 200,
                                "genre_ids": [10765]
                              }
                            ]
                          }
                        }
                    """.trimIndent()
                    jsonResponse(chain, 200, body)
                } else {
                    jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        // Seed TMDB enriched cache without caching Season 1 so ProviderRepository falls through
        // to CatalogMetadataMediator.fetchPrimaryAddonMeta + mergeAddonWithEnriched(primaryDetail, cachedSupp).
        val seeded = TmdbBridge.fetchEnrichedDetails(mockClient, "777001", isTv = true, providerName = "tmdb", apiKey = "")
        assertNotNull(seeded)
        assertEquals(listOf("888001"), seeded!!.recommendations.map { it.id })
        assertEquals(1, vaultCalls.get())

        // Register a local pool item that would have previously poisoned metaCache before mergeAddonWithEnriched
        CatalogMetadataMediator.registerMediaItems(
            listOf(
                MediaItem(
                    id = "999111",
                    title = "Local Pool Filler",
                    url = "tmdb://999111",
                    posterUrl = "https://image.tmdb.org/t/p/w780/local.jpg",
                    type = MediaType.TV_SERIES,
                    year = 2024,
                    rating = "9.0",
                    genres = listOf("Sci-Fi & Fantasy")
                )
            )
        )

        val addonPayload = """
            {
              "meta": {
                "id": "tt7770001",
                "imdb_id": "tt7770001",
                "type": "series",
                "name": "Interstellar Echoes",
                "poster": "https://images.metahub.space/poster/small/tt7770001/img",
                "background": "https://images.metahub.space/background/medium/tt7770001/img",
                "description": "Sci-fi journey.",
                "releaseInfo": "2024",
                "genres": ["Sci-Fi & Fantasy"],
                "videos": [
                  {
                    "id": "tt7770001:1:1",
                    "title": "Pilot",
                    "season": 1,
                    "episode": 1
                  }
                ]
              }
            }
        """.trimIndent()

        val pureAddonMeta = CatalogMetadataMediator.fetchPrimaryAddonMeta(
            baseId = "777001",
            isTv = true,
            enabledAddons = emptyList(),
            httpGet = { AddonHttpResult(200, addonPayload) }
        )
        assertNotNull(pureAddonMeta)
        assertTrue("fetchPrimaryAddonMeta must store pure addon metadata with empty recommendations", pureAddonMeta!!.recommendations.isEmpty())

        val repo = ProviderRepository(PluginRegistry()).apply {
            clearSearchAndMetaCachesForTesting()
            metadataClientFactory = { mockClient }
            addonHttpGet = { AddonHttpResult(200, addonPayload) }
        }
        val merged = repo.getDetails(mediaId = "777001", type = MediaType.TV_SERIES, providerName = "tmdb")
        assertTrue("ProviderRepository must not inject unversioned TmdbBridge or local-pool recs onto addon details", merged.recommendations.isEmpty())
        assertEquals("No extra Cloudflare calls allowed", 1, vaultCalls.get())
    }
}
