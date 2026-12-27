package com.euthopiar.ui.home

import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowDedupeTest {

    private fun item(id: String, title: String, type: MediaType = MediaType.MOVIE) =
        MediaItem(id = id, title = title, url = "tmdb://$id", posterUrl = null, type = type)

    @Test
    fun dropsDuplicateDefaultNuvioRowsWhileKeepingDistinctAndCustomAddonRows() {
        val rows = listOf(
            CatalogRow("Trending Movies", listOf(item("1", "Dune")), subtitle = "Most popular movies this week"),
            CatalogRow("Popular Movies", listOf(item("2", "Inception")), subtitle = "Global box office hits"),
            CatalogRow("Christmas Is Here (Movies)", listOf(item("3", "Home Alone")), subtitle = "Nuvio Catalog"),
            CatalogRow("Christmas Is Here (Series)", listOf(item("4", "Holiday Show", MediaType.TV_SERIES)), subtitle = "Nuvio Catalog"),
            CatalogRow("Trending Movies", listOf(item("5", "Dup Nuvio Movie")), subtitle = "Nuvio Catalog"),
            CatalogRow("Popular Movies", listOf(item("6", "Dup Nuvio Popular")), subtitle = "Nuvio Catalog"),
            CatalogRow("Trending Series", listOf(item("7", "Severance", MediaType.TV_SERIES)), subtitle = "Nuvio Catalog"),
            CatalogRow("Popular Movies", listOf(item("8", "Custom Addon Movie")), subtitle = "My Custom Addon")
        )

        val result = deduplicateHomeRowHeaders(rows)

        assertEquals(6, result.size)
        assertEquals("Most popular movies this week", result[0].subtitle)
        assertEquals("Global box office hits", result[1].subtitle)
        assertEquals("Christmas Is Here (Movies)", result[2].title)
        assertEquals("Christmas Is Here (Series)", result[3].title)
        assertEquals("Trending Series", result[4].title)
        assertEquals("My Custom Addon", result[5].subtitle)
    }

    @Test
    fun keepsNuvioRowsWhenPrimaryGithubRowsAreAbsent() {
        val rows = listOf(
            CatalogRow("Trending Movies", listOf(item("1", "Dune")), subtitle = "Nuvio Catalog"),
            CatalogRow("Popular Movies", listOf(item("2", "Inception")), subtitle = "Nuvio Catalog")
        )

        val result = deduplicateHomeRowHeaders(rows)

        assertEquals(2, result.size)
    }
}
