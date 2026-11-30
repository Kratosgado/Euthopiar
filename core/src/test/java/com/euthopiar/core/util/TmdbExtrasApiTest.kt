package com.euthopiar.core.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbExtrasApiTest {
    private fun video(json: String, season: Int? = null) =
        TmdbExtrasApi.parseVideo(Json.parseToJsonElement(json), season)

    @Test
    fun nonYouTubeVideosAreDropped() {
        assertNull(video("""{"site":"Vimeo","key":"abc","type":"Trailer"}"""))
    }

    @Test
    fun videosAreGroupedByTypeOrder_dedupedAndNewestSeasonFirst() {
        val vids = listOfNotNull(
            video("""{"site":"YouTube","key":"b1","name":"BTS","type":"Behind the Scenes"}"""),
            video("""{"site":"YouTube","key":"t1","name":"Teaser","type":"Teaser"}"""),
            video("""{"site":"YouTube","key":"tr2","name":"S1","type":"Trailer"}""", season = 1),
            video("""{"site":"YouTube","key":"tr3","name":"S2","type":"Trailer"}""", season = 2),
            video("""{"site":"YouTube","key":"tr1","name":"Main","type":"Trailer"}"""),
            video("""{"site":"YouTube","key":"tr1","name":"Dup","type":"Trailer"}""")
        )
        val sorted = TmdbExtrasApi.sortVideos(vids).map { it.key }
        assertEquals(listOf("tr1", "tr3", "tr2", "t1", "b1"), sorted)
    }

    @Test
    fun parsesMovieExtras() {
        val root = Json.parseToJsonElement(
            """{"tagline":"Hi","status":"Released","release_date":"2020-01-02","original_language":"en",
            "budget":0,"revenue":1000,"homepage":"https://x.test",
            "production_companies":[{"id":1,"name":"Acme","logo_path":"/l.png"}],
            "spoken_languages":[{"english_name":"English"}],
            "production_countries":[{"name":"United States of America"}]}"""
        ).jsonObject
        val e = TmdbExtrasApi.parseExtras("5", false, root, emptyList(), null)
        assertEquals("Hi", e.tagline)
        assertNull(e.budget)
        assertEquals(1000L, e.revenue)
        assertEquals("English", e.originalLanguage)
        assertEquals(listOf("United States of America"), e.originCountries)
        assertEquals("https://image.tmdb.org/t/p/w185/l.png", e.companies.single().logoUrl)
    }
}
