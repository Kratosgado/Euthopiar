package com.euthopiar.core.util

import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.model.StreamingProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingProviderAndDiscoveryTest {

    @Test
    fun indiaRegionReturnsIndianServicesAndPrime119() {
        val list = StreamingProvider.forPresets(listOf(ContentRegionPreset.INDIA_ALL))
        assertTrue(StreamingProvider.ALL in list)
        assertTrue(StreamingProvider.NETFLIX in list)
        assertTrue(StreamingProvider.PRIME_VIDEO in list)
        assertTrue(StreamingProvider.JIOHOTSTAR in list)
        assertTrue(StreamingProvider.SONYLIV in list)
        assertTrue(StreamingProvider.ZEE5 in list)
        assertFalse(StreamingProvider.DISNEY_PLUS in list)
        assertFalse(StreamingProvider.HBO_MAX in list)
        assertFalse(StreamingProvider.HULU in list)
        assertFalse(StreamingProvider.PEACOCK in list)
        assertEquals("119", StreamingProvider.PRIME_VIDEO.tmdbProviderIdsFor("IN"))
        assertEquals("2336", StreamingProvider.JIOHOTSTAR.tmdbProviderIdsFor("IN"))
    }

    @Test
    fun usRegionReturnsUsServicesAndPrime9() {
        val list = StreamingProvider.forPresets(listOf(ContentRegionPreset.UNITED_STATES))
        assertTrue(StreamingProvider.NETFLIX in list)
        assertTrue(StreamingProvider.PRIME_VIDEO in list)
        assertTrue(StreamingProvider.DISNEY_PLUS in list)
        assertTrue(StreamingProvider.HBO_MAX in list)
        assertTrue(StreamingProvider.HULU in list)
        assertTrue(StreamingProvider.PARAMOUNT_PLUS in list)
        assertTrue(StreamingProvider.PEACOCK in list)
        assertFalse(StreamingProvider.JIOHOTSTAR in list)
        assertFalse(StreamingProvider.SONYLIV in list)
        assertFalse(StreamingProvider.ZEE5 in list)
        assertEquals("9", StreamingProvider.PRIME_VIDEO.tmdbProviderIdsFor("US"))
        assertEquals("2303|531|2616", StreamingProvider.PARAMOUNT_PLUS.tmdbProviderIdsFor("US"))
    }

    @Test
    fun providerSpecsEncodePipesAndExcludeSoapsOnTv() {
        val specs = TmdbHomeDiscoveryClient.buildProviderRowSpecs(
            provider = StreamingProvider.PARAMOUNT_PLUS,
            watchRegion = "US"
        )
        assertEquals(6, specs.size)
        assertTrue(specs.all { it.url.contains("with_watch_providers=2303%7C531%7C2616") })
        assertTrue(specs.all { it.url.contains("watch_region=US") })
        assertTrue(specs.all { it.url.contains("with_watch_monetization_types=flatrate") })
        assertTrue(specs.filter { it.forcedType == MediaType.TV_SERIES }.all { it.url.contains("without_genres=10766") })
        val actionSpec = specs.first { it.title.startsWith("Action & Thrillers") }
        assertTrue(actionSpec.url.contains("with_genres=28%7C53"))
        val scifiSpec = specs.first { it.title.startsWith("Sci-Fi & Fantasy") }
        assertTrue(scifiSpec.url.contains("with_genres=878%7C14"))
        val crimeTvSpec = specs.first { it.title.startsWith("Crime & Mystery TV") }
        assertTrue(crimeTvSpec.url.contains("with_genres=80%7C9648"))
    }

    @Test
    fun resolveDiscoverUrlCoversCoreProgressiveAnimeRegionalAndProviderRows() {
        val presets = listOf(ContentRegionPreset.GLOBAL)
        assertNotNull(TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Trending Today", StreamingProvider.ALL, presets))
        assertNotNull(TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Popular Movies", StreamingProvider.ALL, presets))
        assertNotNull(TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Popular TV Shows", StreamingProvider.ALL, presets))
        assertNotNull(TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Action & Adventure", StreamingProvider.ALL, presets))
        val animeHit = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Trending Anime Series", StreamingProvider.ALL, presets)
        assertNotNull(animeHit)
        assertEquals(MediaType.ANIME, animeHit!!.second)
        val crimeSeriesHit = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Top Rated Crime Series", StreamingProvider.ALL, presets)
        assertNotNull(crimeSeriesHit)
        assertEquals(MediaType.TV_SERIES, crimeSeriesHit!!.second)
        assertTrue(crimeSeriesHit.first.contains("/discover/tv"))
        assertEquals(null, TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow("Custom Stremio Community Picks", StreamingProvider.ALL, presets))
        assertNotNull(
            TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow(
                "Telugu Blockbusters",
                StreamingProvider.ALL,
                listOf(ContentRegionPreset.INDIA_ALL)
            )
        )
        val netflixHit = TmdbHomeDiscoveryClient.resolveDiscoverUrlForRow(
            "Trending Movies on Netflix",
            StreamingProvider.NETFLIX,
            listOf(ContentRegionPreset.UNITED_STATES)
        )
        assertNotNull(netflixHit)
        assertTrue(netflixHit!!.first.contains("with_watch_providers=8"))
        assertEquals(MediaType.MOVIE, netflixHit.second)
    }
}
