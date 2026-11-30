package com.euthopiar.core.util

import com.euthopiar.core.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbPeopleTest {
    private fun parse(json: String) = TmdbPeople.parse("1", Json.parseToJsonElement(json).jsonObject)

    @Test
    fun actorShowsCastCredits_splitByType_sortedNewestFirst_andSkipsTalkShows() {
        val p = parse(
            """{"name":"A","known_for_department":"Acting","biography":"","profile_path":"/x.jpg",
            "combined_credits":{"cast":[
              {"id":1,"media_type":"movie","title":"Old","release_date":"2001-01-01","character":"Bob","genre_ids":[18]},
              {"id":2,"media_type":"movie","title":"New","release_date":"2020-05-05","character":"Al","genre_ids":[18]},
              {"id":3,"media_type":"tv","name":"Show","first_air_date":"2010-01-01","character":"Cy","genre_ids":[18]},
              {"id":4,"media_type":"tv","name":"Late Night","first_air_date":"2012-01-01","character":"Self","genre_ids":[10767]}
            ],"crew":[]}}"""
        )
        assertNull(p.biography)
        assertEquals("https://image.tmdb.org/t/p/h632/x.jpg", p.profileUrl)
        assertEquals(listOf("New", "Old"), p.movieCredits.map { it.item.title })
        assertEquals(listOf("Show"), p.tvCredits.map { it.item.title })
        assertEquals(MediaType.TV_SERIES, p.tvCredits.single().item.type)
        assertEquals("Al", p.movieCredits.first().role)
    }

    @Test
    fun directorShowsCrewCredits_withJobsMerged() {
        val p = parse(
            """{"name":"D","known_for_department":"Directing",
            "combined_credits":{"cast":[{"id":9,"media_type":"movie","title":"Cameo","release_date":"2000-01-01"}],
            "crew":[
              {"id":5,"media_type":"movie","title":"Film","release_date":"2015-01-01","job":"Director"},
              {"id":5,"media_type":"movie","title":"Film","release_date":"2015-01-01","job":"Writer"}
            ]}}"""
        )
        assertEquals(1, p.movieCredits.size)
        assertEquals("Director, Writer", p.movieCredits.single().role)
    }
}
