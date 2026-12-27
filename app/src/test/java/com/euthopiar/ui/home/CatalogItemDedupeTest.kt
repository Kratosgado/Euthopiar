package com.euthopiar.ui.home

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogItemDedupeTest {

    @Test
    fun deduplicateRowItems_collapsesSameTypeAndNormalizedId_butKeepsDistinctMediaTypes() {
        val items = listOf(
            MediaItem(
                id = "83121",
                title = "Movie 83121",
                url = "tmdb://83121",
                posterUrl = null,
                type = MediaType.MOVIE,
                provider = "tmdb"
            ),
            MediaItem(
                id = "tmdb:83121",
                title = "Movie 83121 Duplicate",
                url = "tmdb://83121",
                posterUrl = null,
                type = MediaType.MOVIE,
                provider = "tmdb"
            ),
            MediaItem(
                id = "83121",
                title = "Series 83121",
                url = "tmdb://83121",
                posterUrl = null,
                type = MediaType.TV_SERIES,
                provider = "tmdb"
            ),
            MediaItem(
                id = "tt2824920",
                title = "Nuvio Movie",
                url = "stremio_type:movie",
                posterUrl = null,
                type = MediaType.MOVIE,
                provider = "Nuvio Catalog"
            ),
            MediaItem(
                id = "tt2824920",
                title = "Nuvio Series",
                url = "stremio_type:series",
                posterUrl = null,
                type = MediaType.TV_SERIES,
                provider = "Nuvio Catalog"
            ),
            MediaItem(
                id = "TT2824920",
                title = "Nuvio Series Duplicate",
                url = "stremio_type:series",
                posterUrl = null,
                type = MediaType.TV_SERIES,
                provider = "Nuvio Catalog"
            )
        )

        val deduped = deduplicateRowItems(items)
        assertEquals(4, deduped.size)
        val composeKeys = deduped.map { "${it.type.name}_${it.id}_${it.provider ?: ""}" }
        assertEquals(composeKeys.size, composeKeys.toSet().size)
    }
}
