package com.euthopiar.ui.player

import com.euthopiar.core.streams.StreamItem
import com.euthopiar.ui.details.downloads.BatchPreferredQuality
import com.euthopiar.ui.details.downloads.DownloadTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityPreferenceTest {
    @Test
    fun preferenceMapsToHeight() {
        assertEquals(480, qualityPreferenceHeight("480p"))
        assertEquals(720, qualityPreferenceHeight("720p"))
        assertEquals(1080, qualityPreferenceHeight("1080p"))
        assertEquals(1080, qualityPreferenceHeight("Auto"))
        assertNull(explicitQualityPreferenceHeight("Auto"))
        assertEquals(480, explicitQualityPreferenceHeight("480p"))
    }

    @Test
    fun hdSdKeywordsDoNotOverrideExplicitNumbers() {
        assertEquals(480, parseResolutionHeightLabel("480p HDTV"))
        assertEquals(480, parseResolutionHeightLabel("480p HDRip"))
        assertEquals(480, parseResolutionHeightLabel("480p HDR"))
        assertEquals(1080, parseResolutionHeightLabel("1080p SDR"))
        assertEquals(720, parseResolutionHeightLabel("HD"))
        assertEquals(480, parseResolutionHeightLabel("SD"))
        assertEquals(2160, parseResolutionHeightLabel("4K HDR"))
    }

    @Test
    fun batchQualityStartsOnDefault() {
        assertEquals(BatchPreferredQuality.Q_480P, BatchPreferredQuality.fromDefaultQuality("480p"))
        assertEquals(BatchPreferredQuality.BEST, BatchPreferredQuality.fromDefaultQuality("Auto"))
    }

    private fun torrent(name: String, quality: String, seeds: Int) = StreamItem(
        name = name, quality = quality, seeders = seeds, sourceName = "t", addonName = "t",
        addonId = "t$name", magnetUrl = "magnet:?xt=urn:btih:$name"
    )

    @Test
    fun downloadHeroPrefersDefaultQuality() {
        val hd = torrent("a.1080p", "1080p", 500)
        val sd = torrent("b.480p", "480p", 20)
        val sd2 = torrent("c.480p", "480p", 90)
        val ranked = DownloadTokens.rankAndPartitionStreams(listOf(hd, sd, sd2), preferredHeight = 480)
        assertEquals(sd2, ranked.hero)
        assertEquals(setOf(hd, sd), ranked.remaining.toSet())
    }

    @Test
    fun downloadHeroFallsBackWhenNoStreamMatches() {
        val hd = torrent("a.1080p", "1080p", 500)
        val hd2 = torrent("b.720p", "720p", 20)
        val ranked = DownloadTokens.rankAndPartitionStreams(listOf(hd2, hd), preferredHeight = 480)
        assertEquals(hd, ranked.hero)
    }
}
