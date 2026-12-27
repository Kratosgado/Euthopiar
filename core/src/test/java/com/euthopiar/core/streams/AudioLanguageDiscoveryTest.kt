package com.euthopiar.core.streams

import com.euthopiar.core.js.PluginRuntime
import com.euthopiar.core.js.PluginScraper
import com.euthopiar.core.model.StreamContainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLanguageDiscoveryTest {

    private val dummyScraper = PluginScraper(
        id = "repo_euth:sample",
        name = "SampleProvider",
        repoId = "repo_euth"
    )

    @Test
    fun `parses structured Audio line from addon descriptions`() {
        val penguSample = "PenguPlay • HLS • 1080p\n🎧 Audio: English, Portuguese\n💾 1.8 GB"
        val langs = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(penguSample)
        assertTrue(langs.contains("ENG"))
        assertTrue(langs.contains("POR"))

        val cncSample = "VegaMovies\n🎧 Audio: Hindi, English\n1080p WEB-DL"
        val cncLangs = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(cncSample)
        assertTrue(cncLangs.contains("HIN"))
        assertTrue(cncLangs.contains("ENG"))

        val multiSample = "PenguPlay • HLS • 1080p\n🎧 Audio: Multi"
        val multiLangs = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(multiSample)
        assertTrue(multiLangs.contains("MULTI"))
    }

    @Test
    fun `parses regional Indian and global languages without title false positives`() {
        val indianText = "Movie.2025.1080p.Hindi.Tamil.Telugu.Malayalam.Kannada.Bengali.Marathi.Punjabi.Gujarati.Urdu"
        val found = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(indianText)
        assertTrue(found.containsAll(listOf("HIN", "TAM", "TEL", "MAL", "KAN", "BEN", "MAR", "PAN", "GUJ", "URD")))

        val globalText = "Show.2025.Audio: Arabic, Turkish, Indonesian, Thai, Vietnamese, Chinese"
        val globalFound = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(globalText)
        assertTrue(globalFound.containsAll(listOf("ARA", "TUR", "IND", "THA", "VIE", "CHI")))

        // Avoid matching Ben Affleck / Mar 2024 / bare IND / frying pan in free-form titles
        val noisyTitle = "Ben Affleck - Mar 2024 [IND-edition] Pan Crisis 1080p"
        val noisyFound = AudioLanguageDiscovery.parseAudioLanguagesFromMetadata(noisyTitle)
        assertFalse(noisyFound.contains("BEN"))
        assertFalse(noisyFound.contains("MAR"))
        assertFalse(noisyFound.contains("PAN"))
        assertFalse(noisyFound.contains("IND"))
    }

    @Test
    fun `StreamParser detects proxy-hidden HLS and DASH containers without file extension`() {
        val payload = """
            {
              "streams": [
                {
                  "name": "AddonA\n1080p",
                  "description": "Server • HLS • 1080p\n🎧 Audio: English, Portuguese",
                  "url": "https://proxy.example.com/stream/opaque-id",
                  "behaviorHints": { "filename": "Title • HLS • 1080p" }
                },
                {
                  "name": "AddonA\n720p",
                  "description": "Server • DASH • 720p\n🎧 Audio: Multi",
                  "url": "https://proxy.example.com/stream/opaque-dash-id"
                },
                {
                  "name": "AddonB\n1080p",
                  "description": "VegaMovies • MKV • 1080p\n🎧 Audio: Hindi, English",
                  "url": "https://storage.example.com/file-without-ext"
                }
              ]
            }
        """.trimIndent()

        val items = StreamParser.parse(payload, "TestAddon", "test.addon")
        assertEquals(3, items.size)
        assertEquals(StreamContainer.HLS, items[0].container)
        assertEquals("m3u8", items[0].streamType)
        assertTrue(items[0].audioLanguages.containsAll(listOf("ENG", "POR")))
        assertTrue(items[0].isMultiAudio)

        assertEquals(StreamContainer.DASH, items[1].container)
        assertTrue(items[1].isMultiAudio)

        assertEquals(StreamContainer.MKV, items[2].container)
        assertTrue(items[2].audioLanguages.containsAll(listOf("HIN", "ENG")))
    }

    @Test
    fun `PluginRuntime parses structured audio object and isSequential boolean`() {
        val raw = """
            [
              {
                "name": "TamilMV",
                "title": "Movie 2025 1080p",
                "url": "https://hubcloud.example.com/movie.mkv",
                "quality": "1080p",
                "isSequential": true,
                "audio": {
                  "isMulti": true,
                  "primary": "Multi",
                  "tag": "MULTI",
                  "badge": "[TAM · HIN · ENG]",
                  "languages": ["TAM", "HIN", "ENG"]
                }
              }
            ]
        """.trimIndent()

        val parsed = PluginRuntime.parseJsonResults(raw, scraperId = "tamilmv")
        assertEquals(1, parsed.size)
        val res = parsed[0]
        assertTrue(res.isSequential)
        assertEquals(true, res.isMultiAudio)
        assertEquals("[TAM · HIN · ENG]", res.audioBadge)
        assertTrue(res.audioLanguages.orEmpty().containsAll(listOf("TAM", "HIN", "ENG")))

        val streamItem = res.toStreamItem(dummyScraper)
        assertTrue(streamItem.isSequential)
        assertTrue(streamItem.isMultiAudio)
        assertTrue(streamItem.audioLanguages.containsAll(listOf("TAM", "HIN", "ENG")))

        val source = res.toStreamSource()
        assertTrue(source.isSequential)
        assertTrue(source.isMultiAudio)
        assertTrue(source.audioLanguages.containsAll(listOf("TAM", "HIN", "ENG")))
    }
}
