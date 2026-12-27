package com.euthopiar.ui.calendar

import com.euthopiar.core.addons.AddonMetaParser
import com.euthopiar.core.model.MediaType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarModelsTest {

    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun midnightUtcKeepsItsDateAndRealTimesUseTheLocalDay() {
        assertEquals(LocalDate.of(2027, 1, 5), parseReleaseDate("2027-01-05T00:00:00.000Z", newYork))
        assertEquals(LocalDate.of(2027, 1, 4), parseReleaseDate("2027-01-05T02:00:00Z", newYork))
        assertEquals(LocalDate.of(2027, 1, 5), parseReleaseDate("2027-01-05", newYork))
        assertNull(parseReleaseDate("soon", newYork))
        assertNull(parseReleaseDate(null, newYork))
    }

    @Test
    fun monthGridCoversWholeWeeks() {
        val grid = monthGrid(YearMonth.of(2027, 1), DayOfWeek.MONDAY)
        assertEquals(5, grid.size)
        assertEquals(LocalDate.of(2026, 12, 28), grid.first().first())
        assertEquals(LocalDate.of(2027, 1, 31), grid.last().last())
    }

    @Test
    fun groupByDayDropsEntriesOutsideTheWindow() {
        val show = CalendarShow("tt1", "Show", null, MediaType.TV_SERIES)
        val today = LocalDate.of(2027, 1, 15)
        fun entry(episode: Int, date: LocalDate) = CalendarEntry(show, 1, episode, "Ep", null, date)

        val days = groupByDay(
            listOf(entry(1, LocalDate.of(2026, 11, 30)), entry(2, today), entry(3, today.plusDays(121))),
            today
        )

        assertEquals(setOf(today), days.keys)
    }

    @Test
    fun addonMetaKeepsEpisodeReleaseDates() {
        val detail = AddonMetaParser.parseMeta(
            payload = """{"meta":{"id":"tt1","type":"series","name":"Show","videos":[
                {"id":"tt1:1:1","season":1,"episode":1,"released":"2027-01-05T00:00:00.000Z"}]}}""",
            addonName = "Test"
        )
        assertEquals("2027-01-05T00:00:00.000Z", detail?.episodes?.single()?.releaseDate)
    }
}
