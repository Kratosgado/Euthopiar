package com.euthopiar.ui.player

import com.euthopiar.core.model.StreamContainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartStreamSelectionTest {

    @Test
    fun `option C separates strict host tiers from non-seekable evidence`() {
        val probeRequiredUrls = listOf(
            "https://video-downloads.googleusercontent.com/video.mp4",
            "https://drive.usercontent.google.com/download?id=abc",
            "https://video-seed.dev/file.mkv",
            "https://pixel.hubcloud.club/file",
            "https://my-proxy.workers.dev/direct/movie.mkv",
            "https://hubcdn.example.com/file.mkv"
        )
        probeRequiredUrls.forEach { url ->
            assertEquals(
                "Expected PROBE_REQUIRED tier for $url",
                HostSeekTier.PROBE_REQUIRED,
                SmartStreamSelection.classifyHostSeekTier(url)
            )
            // Unprobed PROBE_REQUIRED hosts are NOT falsely labeled download-only cloud streams
            assertFalse(
                "Unprobed PROBE_REQUIRED host should not be pre-labeled non-seekable: $url",
                SmartStreamSelection.isCloudDownloadStream(url = url, container = StreamContainer.MKV)
            )
        }

        // Strict host matching ignores path/query substrings and gateway labels
        val innocentUrls = listOf(
            "https://cdn.example.com/vcloud/movie.mkv?ref=hubcloud",
            "https://cdn.example.com/messycloud-mirror/video.mp4",
            "https://driveseed.example.com/file.mkv"
        )
        innocentUrls.forEach { url ->
            assertEquals(
                "Path/query/gateway must not trigger transport blacklist: $url",
                HostSeekTier.ALLOW_DIRECT,
                SmartStreamSelection.classifyHostSeekTier(url)
            )
            assertFalse(
                SmartStreamSelection.isCloudDownloadStream(
                    url = url,
                    container = StreamContainer.MKV,
                    sourceLabel = "HubCloud V-Cloud MessyCloud"
                )
            )
        }

        // Owner decision: allow R2 (cloudflarestorage + r2.dev) and Pixeldrain as ALLOW_DIRECT
        val allowedHosts = listOf(
            "https://bucket.r2.cloudflarestorage.com/movie.mkv",
            "https://pub-12345.r2.dev/movie.mkv",
            "https://r2.dev/movie.mkv",
            "https://pixeldrain.dev/api/file/abc123",
            "https://pixeldrain.com/api/file/xyz789"
        )
        allowedHosts.forEach { url ->
            assertEquals(HostSeekTier.ALLOW_DIRECT, SmartStreamSelection.classifyHostSeekTier(url))
            assertFalse(
                "Expected seekable allowed host for $url",
                SmartStreamSelection.isCloudDownloadStream(
                    url = url,
                    container = StreamContainer.MKV,
                    isSequentialFlag = true,
                    sourceLabel = "HubCloud V-Cloud"
                )
            )
            // ...unless server explicitly reports Accept-Ranges: none
            assertTrue(
                "Expected cloud classification when Accept-Ranges: none on $url",
                SmartStreamSelection.isCloudDownloadStream(
                    url = url,
                    container = StreamContainer.MKV,
                    responseHeaders = mapOf("accept-ranges" to "none")
                )
            )
        }

        // Blanket plugin isSequential=true (e.g. Freekz StreamHub Direct) must NOT falsely block upfront
        assertFalse(
            SmartStreamSelection.isCloudDownloadStream(
                url = "https://cdn.example.com/file.mp4",
                container = StreamContainer.MP4,
                isSequentialFlag = true,
                sourceLabel = "Freekz | StreamHub › Direct MP4"
            )
        )

        // Strict Range probe distinguishes verified 206 (even on hubcdn) from 200 / malformed Content-Range
        assertEquals(
            SeekabilityStatus.SEEKABLE,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 206,
                acceptRangesHeader = "bytes",
                contentRangeHeader = "bytes 0-1/100000",
                contentTypeHeader = "video/mp4",
                finalUrl = "https://cdn.example.com/streamhub.mp4",
                wasRangeGet = true,
                expectedRangeStart = 0L
            )
        )
        assertEquals(
            SeekabilityStatus.SEEKABLE,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 206,
                acceptRangesHeader = "bytes",
                contentRangeHeader = "bytes 0-0/100000",
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://hubcdn.example.com/file.mkv",
                wasRangeGet = true,
                expectedRangeStart = 0L
            )
        )
        assertEquals(
            SeekabilityStatus.NON_SEEKABLE_CLOUD,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 200,
                acceptRangesHeader = null,
                contentRangeHeader = null,
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://movies4u-proxy.example.com/stream",
                wasRangeGet = true,
                expectedRangeStart = 0L
            )
        )
        // HEAD Accept-Ranges: bytes is NOT trusted on PROBE_REQUIRED hosts
        assertEquals(
            SeekabilityStatus.UNKNOWN,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 200,
                acceptRangesHeader = "bytes",
                contentRangeHeader = null,
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://my-proxy.workers.dev/movie.mkv",
                wasRangeGet = false
            )
        )

        // Proxy-hidden HLS stream is NEVER cloud
        assertFalse(
            SmartStreamSelection.isCloudDownloadStream(
                url = "https://proxy.example.com/stream/opaque",
                container = StreamContainer.HLS,
                isSequentialFlag = true
            )
        )
    }

    @Test
    fun `audio scoring follows exact then multi-explicit then unknown then mismatch hierarchy`() {
        val exactHi = SmartStreamSelection.audioPreferenceScore(listOf("HIN"), false, "hi")
        val multiHi = SmartStreamSelection.audioPreferenceScore(listOf("HIN", "ENG"), true, "hi")
        val multiGeneric = SmartStreamSelection.audioPreferenceScore(listOf("MULTI"), true, "hi")
        val unknown = SmartStreamSelection.audioPreferenceScore(emptyList(), false, "hi")
        val wrongEn = SmartStreamSelection.audioPreferenceScore(listOf("ENG"), false, "hi")

        assertTrue(exactHi > multiHi)
        assertTrue(multiHi > multiGeneric)
        assertTrue(multiGeneric > unknown)
        assertTrue(unknown > wrongEn)

        // Exact Hindi at lower resolution (+40) still beats Unknown at 1080p (+220)
        assertTrue(exactHi + 40.0 > unknown + 220.0)
        // Multi explicit Hindi at 480p (+40) still beats Unknown at 1080p (+220)
        assertTrue(multiHi + 40.0 > unknown + 220.0)

        // Spanish preference matches Latino (LAT)
        assertEquals(
            AudioMatchTier.EXACT,
            SmartStreamSelection.resolveAudioMatchTier(listOf("LAT"), false, "es")
        )

        // "auto" preference adds zero bias
        assertEquals(0.0, SmartStreamSelection.audioPreferenceScore(listOf("ENG"), false, "auto"), 0.0)
    }

    @Test
    fun `filter chips prioritize preferred language and PlaybackLanguageOptions supports regional codes`() {
        val chips = SmartStreamSelection.buildAudioFilterChips(
            options = listOf(
                listOf("ENG") to false,
                listOf("HIN", "TAM") to true,
                listOf("POR") to false
            ),
            preferredAudioCode = "hi"
        )
        assertEquals("ALL", chips[0])
        assertEquals("HIN", chips[1])
        assertTrue("MULTI" in chips)

        val qualityChips = SmartStreamSelection.buildQualityFilterChips(listOf("1080p FHD", "4K 2160p", "720p HD"))
        assertEquals(listOf("ALL", "4K", "1080p", "720p"), qualityChips)

        val supportedCodes = PlaybackLanguageOptions.audioLanguages.map { it.first }.toSet()
        assertTrue(supportedCodes.containsAll(listOf("ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "ur", "th", "vi")))
        assertTrue(PlaybackLanguageOptions.matchesLanguage("MAL", "ml"))
        assertTrue(PlaybackLanguageOptions.matchesLanguage("KAN", "kn"))
        assertTrue(PlaybackLanguageOptions.matchesLanguage("LAT", "es"))
    }
}
