package com.euthopiar.ui.settings.search

import com.euthopiar.ui.settings.models.SettingsPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchRankingTest {

    private val allEntries = getAllSettingsSearchEntries()

    @Test
    fun `short query sub ranks subtitles first and avoids description noise`() {
        val grouped = rankAndGroupSettingsSearchEntries(allEntries, "sub")
        val flatTitles = grouped.flatMap { it.second }.map { it.title }

        assertTrue(flatTitles.any { it.contains("Subtitles", ignoreCase = true) })
        assertTrue(flatTitles.any { it.contains("Subtitle", ignoreCase = true) })
        assertFalse(
            "Short query 'sub' must not match incidental 'submit' in descriptions",
            flatTitles.any { it.equals("Request a Feature", ignoreCase = true) }
        )
        assertEquals(SettingsPage.Playback, grouped.first().first)
    }

    @Test
    fun `keyword query finds codec and theme entries`() {
        val atmosTitles = rankAndGroupSettingsSearchEntries(allEntries, "atmos")
            .flatMap { it.second }
            .map { it.id }
        assertTrue(atmosTitles.contains("audio_passthrough"))

        val oledTitles = rankAndGroupSettingsSearchEntries(allEntries, "oled")
            .flatMap { it.second }
            .map { it.id }
        assertTrue(oledTitles.contains("amoled_black"))
    }

    @Test
    fun `groups matching results by parent settings page`() {
        val grouped = rankAndGroupSettingsSearchEntries(allEntries, "language")
        assertTrue(grouped.size >= 2)
        grouped.forEach { (page, entries) ->
            assertTrue(entries.all { it.page == page })
        }
        assertTrue(grouped.any { it.first == SettingsPage.Playback })
        assertTrue(grouped.any { it.first == SettingsPage.Appearance })
    }

    @Test
    fun `blank query returns empty list and highlight marks exact match`() {
        assertTrue(rankAndGroupSettingsSearchEntries(allEntries, "   ").isEmpty())

        val highlighted = buildHighlightedSearchText("Default Subtitle Language", "sub")
        assertEquals(1, highlighted.spanStyles.size)
        val span = highlighted.spanStyles.first()
        assertEquals("Sub", highlighted.text.substring(span.start, span.end))
    }
}
