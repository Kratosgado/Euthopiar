package com.euthopiar.core.util

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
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
import java.io.File
import java.nio.file.Files
import java.util.Collections

class TmdbRecommendationsAndCacheIsolationTest {

    private var tempDir: File? = null

    @Before
    fun setUp() {
        TmdbBridge.clearCachesForTesting()
        TmdbMediaExtrasClient.clearRecommendationsCacheForTesting()
        tempDir = Files.createTempDirectory("tmdb_cache_iso_test").toFile()
        TmdbBridge.initDiskCache(tempDir!!)
        TmdbMediaExtrasClient.initDiskCache(tempDir!!)
    }

    @After
    fun tearDown() {
        TmdbBridge.clearCachesForTesting()
        tempDir?.deleteRecursively()
        tempDir = null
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
    fun numericIdCache_doesNotCollideBetweenMovieAndTv() = runBlocking {
        val tmdbPaths = Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                val path = url.encodedPath
                if (path.startsWith("/3/")) {
                    tmdbPaths.add(path)
                } else {
                    assertTrue(
                        "Unexpected non-TMDB request: $url",
                        url.host == "www.omdbapi.com" || url.host == "www.rottentomatoes.com"
                    )
                }
                when (path) {
                    "/3/movie/550" -> jsonResponse(
                        chain,
                        200,
                        """
                        {
                          "id": 550,
                          "title": "Fight Club Movie",
                          "release_date": "1999-10-15",
                          "poster_path": "/fc.jpg",
                          "backdrop_path": "/fc_bg.jpg",
                          "vote_average": 8.4,
                          "genres": [{"id": 18, "name": "Drama"}],
                          "external_ids": {"imdb_id": "tt0137523"},
                          "credits": {"cast": [], "crew": []},
                          "videos": {"results": []},
                          "images": {"logos": []},
                          "recommendations": {"results": []}
                        }
                        """.trimIndent()
                    )
                    "/3/tv/550" -> jsonResponse(
                        chain,
                        200,
                        """
                        {
                          "id": 550,
                          "name": "Unrelated TV 550",
                          "first_air_date": "2010-01-01",
                          "poster_path": "/tv550.jpg",
                          "backdrop_path": "/tv550_bg.jpg",
                          "vote_average": 7.1,
                          "genres": [{"id": 35, "name": "Comedy"}],
                          "external_ids": {"imdb_id": "tt0000550"},
                          "credits": {"cast": [], "crew": []},
                          "videos": {"results": []},
                          "images": {"logos": []},
                          "recommendations": {"results": []}
                        }
                        """.trimIndent()
                    )
                    else -> jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        val movieMeta = TmdbBridge.fetchEnrichedDetails(client, "550", isTv = false, providerName = "tmdb", apiKey = "")
        assertNotNull(movieMeta)
        assertEquals("Fight Club Movie", movieMeta!!.title)

        assertNotNull(TmdbBridge.getCachedEnrichedDetails("550", isTv = false))
        assertNull("movie:550 cache must NOT leak into tv:550 memory lookup", TmdbBridge.getCachedEnrichedDetails("550", isTv = true))
        assertNull("movie:550 cache must NOT leak into tv:550 disk lookup", TmdbBridge.loadCachedEnrichedDetails("550", isTv = true))

        val tvMeta = TmdbBridge.fetchEnrichedDetails(client, "550", isTv = true, providerName = "tmdb", apiKey = "")
        assertNotNull(tvMeta)
        assertEquals("Unrelated TV 550", tvMeta!!.title)
        assertEquals(listOf("/3/movie/550", "/3/tv/550"), tmdbPaths)
        assertEquals("Fight Club Movie", TmdbBridge.getCachedEnrichedDetails("550", isTv = false)?.title)
        assertEquals("Unrelated TV 550", TmdbBridge.getCachedEnrichedDetails("550", isTv = true)?.title)
    }

    @Test
    fun fetchEnrichedDetails_404FallbackTvToMovie_parsesAsMovieAndDoesNotPoisonTvCache() = runBlocking {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val path = chain.request().url.encodedPath
                when (path) {
                    "/3/tv/999550" -> jsonResponse(chain, 404, "{}")
                    "/3/movie/999550" -> jsonResponse(
                        chain,
                        200,
                        """
                        {
                          "id": 999550,
                          "title": "Actually A Movie",
                          "release_date": "2022-07-01",
                          "poster_path": "/m.jpg",
                          "backdrop_path": "/mb.jpg",
                          "vote_average": 7.9,
                          "genres": [{"id": 28, "name": "Action"}, {"id": 878, "name": "Science Fiction"}],
                          "release_dates": {
                            "results": [
                              {
                                "iso_3166_1": "US",
                                "release_dates": [{"certification": "PG-13"}]
                              }
                            ]
                          },
                          "external_ids": {"imdb_id": "tt9995500"},
                          "credits": {"cast": [], "crew": []},
                          "videos": {"results": []},
                          "images": {"logos": []},
                          "recommendations": {
                            "results": [
                              {
                                "id": 999551,
                                "title": "Matching Action SciFi",
                                "release_date": "2023-03-01",
                                "poster_path": "/r1.jpg",
                                "vote_average": 7.8,
                                "vote_count": 120,
                                "genre_ids": [28, 878]
                              }
                            ]
                          }
                        }
                        """.trimIndent()
                    )
                    else -> jsonResponse(chain, 404, "{}")
                }
            }
            .build()

        val result = TmdbBridge.fetchEnrichedDetails(client, "999550", isTv = true, providerName = "tmdb", apiKey = "")
        assertNotNull(result)
        assertEquals("Actually A Movie", result!!.title)
        assertEquals("PG-13", result.contentRating)
        assertEquals(MediaType.MOVIE, result.recommendations.first().type)
        assertEquals(listOf("Action", "Science Fiction"), result.recommendations.first().genres)

        assertNotNull(TmdbBridge.getCachedEnrichedDetails("999550", isTv = false))
        assertNull("404 fallback tv->movie must NOT poison tv:999550 cache", TmdbBridge.getCachedEnrichedDetails("999550", isTv = true))
        assertNull("404 fallback tv->movie must NOT poison tv:999550 disk cache", TmdbBridge.loadCachedEnrichedDetails("999550", isTv = true))
    }

    @Test
    fun parseAndRankRecommendations_filtersAdultSelfZeroVoteZeroOverlapAndSeparatesAnime() {
        val recsJson = """
            [
              {
                "id": 100,
                "media_type": "tv",
                "name": "Self Show",
                "first_air_date": "2023-01-01",
                "vote_average": 9.0,
                "vote_count": 500,
                "genre_ids": [18, 80]
              },
              {
                "id": 101,
                "media_type": "tv",
                "name": "Adult Junk",
                "adult": true,
                "first_air_date": "2023-01-01",
                "vote_average": 9.5,
                "vote_count": 400,
                "genre_ids": [18, 80]
              },
              {
                "id": 102,
                "media_type": "tv",
                "name": "Zero Vote Junk",
                "first_air_date": "2024-01-01",
                "vote_average": 10.0,
                "vote_count": 0,
                "genre_ids": [18, 80]
              },
              {
                "id": 103,
                "media_type": "tv",
                "name": "Opposite Comedy Show",
                "first_air_date": "2024-01-01",
                "vote_average": 9.2,
                "vote_count": 300,
                "genre_ids": [35]
              },
              {
                "id": 104,
                "media_type": "tv",
                "name": "Anime Crime Show",
                "first_air_date": "2022-04-01",
                "original_language": "ja",
                "origin_country": ["JP"],
                "vote_average": 8.9,
                "vote_count": 250,
                "genre_ids": [16, 18, 80]
              },
              {
                "id": 105,
                "media_type": "tv",
                "name": "Live Action Crime Drama",
                "first_air_date": "2023-06-01",
                "original_language": "en",
                "origin_country": ["US"],
                "vote_average": 8.2,
                "vote_count": 180,
                "genre_ids": [18, 80]
              },
              {
                "id": 106,
                "media_type": "movie",
                "title": "Movie Crime Drama",
                "release_date": "2023-08-01",
                "vote_average": 8.5,
                "vote_count": 210,
                "genre_ids": [18, 80]
              }
            ]
        """.trimIndent()

        val recsArr = Json.parseToJsonElement(recsJson).jsonArray

        val liveTvRecs = TmdbBridge.parseAndRankRecommendations(
            recsArr = recsArr,
            sourceTmdbId = "100",
            sourceTitle = "Self Show",
            sourceGenres = listOf("Drama", "Crime"),
            sourceYear = 2023,
            sourceIsTv = true,
            sourceIsAnime = false,
            providerName = "tmdb"
        )
        assertEquals(listOf("105"), liveTvRecs.map { it.id })
        assertEquals(MediaType.TV_SERIES, liveTvRecs.first().type)
        assertEquals(listOf("Drama", "Crime"), liveTvRecs.first().genres)
        assertFalse(liveTvRecs.any { it.id == "104" || it.id == "106" })

        val animeRecs = TmdbBridge.parseAndRankRecommendations(
            recsArr = recsArr,
            sourceTmdbId = "200",
            sourceTitle = "Source Anime",
            sourceGenres = listOf("Animation", "Drama", "Crime"),
            sourceYear = 2023,
            sourceIsTv = true,
            sourceIsAnime = true,
            providerName = "tmdb"
        )
        assertEquals(listOf("104"), animeRecs.map { it.id })
        assertEquals(MediaType.ANIME, animeRecs.first().type)
        assertTrue(animeRecs.first().genres.contains("Animation"))
        assertTrue(animeRecs.first().genres.contains("Crime"))
    }

    @Test
    fun darkDesireGroundedDramaMystery_rejectsSciFiFromAndActionSquidGameAndKids() {
        val candidates = listOf(
            RecommendationMatcher.RankedCandidate(
                item = MediaItem(
                    id = "124364",
                    title = "From",
                    url = "tmdb://124364",
                    posterUrl = null,
                    type = MediaType.TV_SERIES,
                    year = 2022,
                    rating = "8.1",
                    genres = listOf("Sci-Fi & Fantasy", "Mystery", "Drama")
                ),
                originalIndex = 0
            ),
            RecommendationMatcher.RankedCandidate(
                item = MediaItem(
                    id = "93405",
                    title = "Squid Game",
                    url = "tmdb://93405",
                    posterUrl = null,
                    type = MediaType.TV_SERIES,
                    year = 2021,
                    rating = "7.9",
                    genres = listOf("Action & Adventure", "Mystery", "Drama")
                ),
                originalIndex = 1
            ),
            RecommendationMatcher.RankedCandidate(
                item = MediaItem(
                    id = "999111",
                    title = "Mystery Reality",
                    url = "tmdb://999111",
                    posterUrl = null,
                    type = MediaType.TV_SERIES,
                    year = 2023,
                    rating = "8.0",
                    genres = listOf("Reality", "Mystery")
                ),
                originalIndex = 2
            ),
            RecommendationMatcher.RankedCandidate(
                item = MediaItem(
                    id = "213985",
                    title = "Fake Profile",
                    url = "tmdb://213985",
                    posterUrl = null,
                    type = MediaType.TV_SERIES,
                    year = 2023,
                    rating = "6.8",
                    genres = listOf("Drama", "Mystery")
                ),
                originalIndex = 3
            ),
            RecommendationMatcher.RankedCandidate(
                item = MediaItem(
                    id = "70523",
                    title = "Dark",
                    url = "tmdb://70523",
                    posterUrl = null,
                    type = MediaType.TV_SERIES,
                    year = 2017,
                    rating = "8.4",
                    genres = listOf("Sci-Fi & Fantasy", "Mystery", "Drama")
                ),
                originalIndex = 4
            )
        )

        val darkDesireRanked = RecommendationMatcher.rankCandidates(
            sourceId = "105214",
            sourceTitle = "Dark Desire",
            sourceType = MediaType.TV_SERIES,
            sourceGenres = listOf("Drama", "Mystery"),
            sourceYear = 2020,
            candidates = candidates,
            limit = 12,
            allowZeroOverlapWhenSourceEmpty = false
        )
        assertEquals(listOf("213985"), darkDesireRanked.map { it.id })

        // Sci-Fi/Mystery source (e.g., From) still keeps Dark!
        val fromRanked = RecommendationMatcher.rankCandidates(
            sourceId = "124364",
            sourceTitle = "From",
            sourceType = MediaType.TV_SERIES,
            sourceGenres = listOf("Sci-Fi & Fantasy", "Mystery", "Drama"),
            sourceYear = 2022,
            candidates = candidates,
            limit = 12,
            allowZeroOverlapWhenSourceEmpty = false
        )
        assertTrue(fromRanked.any { it.id == "70523" })
    }

    @Test
    fun fetchMediaBranding_seedsRecommendationsInSingleCall_andEmptyEndpointCaches() = runBlocking {
        val urls = Collections.synchronizedList(mutableListOf<String>())
        val brandingPayload = """
            {
              "id": 105214,
              "name": "Dark Desire",
              "first_air_date": "2020-07-15",
              "original_language": "es",
              "origin_country": ["MX"],
              "genres": [{"id": 18, "name": "Drama"}, {"id": 9648, "name": "Mystery"}],
              "networks": [{"id": 213, "name": "Netflix", "logo_path": "/nf.png"}],
              "watch/providers": {"results": {}},
              "recommendations": {
                "results": [
                  {
                    "id": 213985,
                    "media_type": "tv",
                    "name": "Fake Profile",
                    "first_air_date": "2023-05-31",
                    "vote_average": 6.8,
                    "vote_count": 210,
                    "genre_ids": [18, 9648]
                  },
                  {
                    "id": 124364,
                    "media_type": "tv",
                    "name": "From",
                    "first_air_date": "2022-02-20",
                    "vote_average": 8.1,
                    "vote_count": 900,
                    "genre_ids": [10765, 9648, 18]
                  }
                ]
              }
            }
        """.trimIndent()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                urls.add(url)
                val body = when {
                    url.contains("/tv/105214?") -> brandingPayload
                    url.contains("/tv/888888/recommendations") -> """{"page":1,"results":[]}"""
                    else -> "{}"
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val branding = TmdbMediaExtrasClient.fetchMediaBranding(
            mediaId = "105214",
            imdbId = null,
            type = MediaType.TV_SERIES,
            region = "US",
            client = client
        )
        assertNotNull(branding)
        assertEquals(1, urls.size)
        assertTrue(urls.first().contains("append_to_response=watch/providers,recommendations"))

        val cached = TmdbMediaExtrasClient.loadCachedRecommendations("105214", null, MediaType.TV_SERIES)
        assertNotNull(cached)
        assertEquals(listOf("213985", "124364"), cached!!.map { it.id })

        // Calling fetchRecommendations afterward performs 0 extra HTTP requests.
        val fetchedAgain = TmdbMediaExtrasClient.fetchRecommendations(
            mediaId = "105214",
            imdbId = null,
            type = MediaType.TV_SERIES,
            sourceTitle = "Dark Desire",
            sourceGenres = listOf("Drama", "Mystery"),
            sourceYear = 2020,
            client = client
        )
        assertEquals(listOf("213985", "124364"), fetchedAgain?.map { it.id })
        assertEquals(1, urls.size)

        // Empty HTTP 200 /recommendations response is negative-cached on disk.
        val empty1 = TmdbMediaExtrasClient.fetchRecommendations(
            mediaId = "888888",
            imdbId = null,
            type = MediaType.TV_SERIES,
            sourceTitle = "Obscure Title",
            sourceGenres = listOf("Drama"),
            sourceYear = 2024,
            client = client
        )
        val empty2 = TmdbMediaExtrasClient.fetchRecommendations(
            mediaId = "888888",
            imdbId = null,
            type = MediaType.TV_SERIES,
            sourceTitle = "Obscure Title",
            sourceGenres = listOf("Drama"),
            sourceYear = 2024,
            client = client
        )
        assertEquals(emptyList<MediaItem>(), empty1)
        assertEquals(emptyList<MediaItem>(), empty2)
        assertEquals(2, urls.size)
    }

    @Test
    fun filterTmdbRecommendations_preservesNativeOrderAndDropsUnsafeOrIncompatibleItems() {
        val recsJson = """
            [
              {"id": 227975, "media_type": "tv", "name": "Fatal Seduction", "first_air_date": "2023-07-07", "vote_average": 6.5, "vote_count": 95, "genre_ids": [80, 9648, 18]},
              {"id": 61463, "media_type": "tv", "name": "The Affair", "first_air_date": "2014-10-12", "vote_average": 6.7, "vote_count": 440, "genre_ids": [18]},
              {"id": 105214, "media_type": "tv", "name": "Dark Desire", "first_air_date": "2020-07-15", "vote_average": 7.3, "vote_count": 4200, "genre_ids": [9648, 18]},
              {"id": 999001, "media_type": "tv", "name": "Kids Mystery Club", "first_air_date": "2023-01-01", "vote_average": 8.0, "vote_count": 100, "genre_ids": [10762, 9648]},
              {"id": 999002, "media_type": "tv", "name": "Docu Crime", "first_air_date": "2023-01-01", "vote_average": 8.2, "vote_count": 120, "genre_ids": [99, 80]},
              {"id": 999003, "media_type": "tv", "name": "Reality Secrets", "first_air_date": "2023-01-01", "vote_average": 7.9, "vote_count": 50, "genre_ids": [10764, 18]},
              {"id": 999004, "media_type": "tv", "name": "Adult Trash", "adult": true, "first_air_date": "2023-01-01", "vote_average": 9.0, "vote_count": 50, "genre_ids": [18]},
              {"id": 999005, "media_type": "movie", "title": "Wrong Format Movie", "release_date": "2023-01-01", "vote_average": 8.5, "vote_count": 500, "genre_ids": [18, 9648]},
              {"id": 999006, "media_type": "tv", "name": "Anime Show", "original_language": "ja", "origin_country": ["JP"], "first_air_date": "2023-01-01", "vote_average": 8.9, "vote_count": 400, "genre_ids": [16, 18, 9648]},
              {"id": 156933, "media_type": "tv", "name": "Presumed Innocent", "first_air_date": "2024-06-11", "vote_average": 7.8, "vote_count": 754, "genre_ids": [18, 9648]},
              {"id": 78191, "media_type": "tv", "name": "You", "first_air_date": "2018-09-09", "vote_average": 8.0, "vote_count": 4230, "genre_ids": [9648, 80, 18]}
            ]
        """.trimIndent()
        val arr = Json.parseToJsonElement(recsJson).jsonArray
        val filtered = TmdbMediaExtrasClient.filterTmdbRecommendations(
            recsArr = arr,
            sourceTmdbId = "105214",
            sourceTitle = "Dark Desire",
            sourceGenres = listOf("Mystery", "Drama"),
            sourceIsTv = true,
            sourceIsAnime = false
        )
        assertEquals(listOf("227975", "61463", "156933", "78191"), filtered.map { it.id })
        assertEquals(95, filtered.first().voteCount)
    }

    @Test
    fun recommendationsCache_ignoresSchemaV1AndStaleTmdbBridgeDetails_andNegativeCachesEmptyBranding() = runBlocking {
        // 1. Pre-populate a legacy schema v1 disk recommendations file (no schemaVersion field)
        val recsDir = File(File(tempDir!!, TmdbBridge.DISK_CACHE_DIR_NAME), "extras/recommendations").apply { mkdirs() }
        File(recsDir, "tv_105214.json").writeText(
            """{"savedAtMs":${System.currentTimeMillis()},"items":[{"id":"124364","title":"FROM","url":"tmdb://124364","posterUrl":null,"type":"TV_SERIES"}]}"""
        )
        assertNull(TmdbMediaExtrasClient.loadCachedRecommendations("105214", null, MediaType.TV_SERIES))

        // 2. Empty branding payload must be negative-cached (1 HTTP call across 2 invocations)
        val emptyBrandCalls = Collections.synchronizedList(mutableListOf<String>())
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                emptyBrandCalls.add(url)
                val body = """{"id":555111,"name":"No Brand Show","production_companies":[],"networks":[],"watch/providers":{"results":{}},"recommendations":{"results":[]}}"""
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        assertNull(TmdbMediaExtrasClient.fetchMediaBranding("555111", null, MediaType.TV_SERIES, "US", client))
        assertNull(TmdbMediaExtrasClient.fetchMediaBranding("555111", null, MediaType.TV_SERIES, "US", client))
        assertEquals(1, emptyBrandCalls.size)
        // And empty recommendations from that single call are cached as emptyList() (schema v2)
        assertEquals(emptyList<MediaItem>(), TmdbMediaExtrasClient.loadCachedRecommendations("555111", null, MediaType.TV_SERIES))

        // 3. Stale TmdbBridge enriched details cache must NOT shadow loadCachedRecommendations
        val bridgeDir = File(File(tempDir!!, TmdbBridge.DISK_CACHE_DIR_NAME), "details").apply { mkdirs() }
        File(bridgeDir, "tv_999888.json").writeText(
            """{"savedAtMs":${System.currentTimeMillis()},"metadata":{"tmdbId":"999888","title":"Stale","year":2020,"genres":["Drama"],"recommendations":[{"id":"124364","title":"FROM","url":"tmdb://124364","posterUrl":null,"type":"TV_SERIES"}]}}"""
        )
        assertNull(TmdbMediaExtrasClient.loadCachedRecommendations("999888", null, MediaType.TV_SERIES))
    }

    @Test
    fun nuvioParsers_keepCountryLanguageAndRatingsVotes_andDedupeCrossYearTitles() {
        val metaJson = """
            {
              "meta": {
                "id": "tt22248376",
                "type": "series",
                "name": "Frieren",
                "genres": ["Animation", "Drama"],
                "country": "JP",
                "language": "ja",
                "app_extras": {
                  "ratings": {
                    "tmdb": {"rating": "8.8", "votes": 1067},
                    "imdb": {"rating": "8.9", "votes": 88994}
                  }
                }
              }
            }
        """.trimIndent()
        val detail = com.euthopiar.core.addons.AddonMetaParser.parseMeta(metaJson, "Nuvio Catalog")
        assertNotNull(detail)
        assertEquals("ja", detail!!.originalLanguage)
        assertEquals(listOf("JP"), detail.originCountry)
        assertEquals("8.9", detail.rating)
        assertEquals("8.8", detail.tmdbRating)
        assertEquals(88994, detail.voteCount)

        val catalogJson = """
            {
              "metas": [
                {
                  "id": "tt13918446",
                  "type": "series",
                  "name": "Harry Potter",
                  "genres": ["Sci-Fi & Fantasy", "Action & Adventure"],
                  "app_extras": {
                    "ratings": {
                      "tmdb": {"rating": "7.7", "votes": 246}
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val items = com.euthopiar.core.addons.HomeCatalogParser.parseCatalog(catalogJson, "Nuvio Catalog")
        assertEquals(1, items.size)
        assertEquals("7.7", items.first().rating)
        assertEquals("7.7", items.first().tmdbRating)
        assertEquals(246, items.first().voteCount)

        val deduped = RecommendationMatcher.rankCandidates(
            sourceId = "105214",
            sourceTitle = "Dark Desire",
            sourceType = MediaType.TV_SERIES,
            sourceGenres = listOf("Mystery", "Drama"),
            sourceYear = 2020,
            candidates = listOf(
                RecommendationMatcher.RankedCandidate(
                    MediaItem(id = "tt11041332", title = "Yellowjackets", url = "stremio_type:series", posterUrl = null, type = MediaType.TV_SERIES, year = 2021, rating = "7.6", genres = listOf("Drama", "Mystery")),
                    originalIndex = 0
                ),
                RecommendationMatcher.RankedCandidate(
                    MediaItem(id = "117488", title = "Yellowjackets", url = "tmdb://117488", posterUrl = null, type = MediaType.TV_SERIES, year = 2022, rating = "7.4", genres = listOf("Drama", "Mystery")),
                    originalIndex = 1
                )
            )
        )
        assertEquals(1, deduped.size)
    }
}
