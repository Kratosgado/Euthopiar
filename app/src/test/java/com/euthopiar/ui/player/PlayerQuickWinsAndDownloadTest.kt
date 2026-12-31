package com.euthopiar.ui.player

import com.euthopiar.download.DownloadEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerQuickWinsAndDownloadTest {

    @Test
    fun evaluatePinchHysteresis_transitionsFromFixed169AndStretch() {
        assertEquals(
            AspectRatioMode.ZOOM,
            PlayerMotionMath.evaluatePinchHysteresis(
                startMode = AspectRatioMode.FIXED_16_9,
                surfaceScale = 1.2f,
                pinchRatio = 1.2f,
                sFit = 1.0f,
                sFill = 1.33f
            )
        )
        assertEquals(
            AspectRatioMode.FIT,
            PlayerMotionMath.evaluatePinchHysteresis(
                startMode = AspectRatioMode.STRETCH,
                surfaceScale = 0.99f,
                pinchRatio = 0.80f,
                sFit = 1.0f,
                sFill = 1.33f
            )
        )
        assertEquals(
            AspectRatioMode.FIXED_16_9,
            PlayerMotionMath.evaluatePinchHysteresis(
                startMode = AspectRatioMode.FIXED_16_9,
                surfaceScale = 1.02f,
                pinchRatio = 1.02f,
                sFit = 1.0f,
                sFill = 1.33f
            )
        )
    }

    @Test
    fun computeFillScale_avoidsExtremeZoomInPortraitAndComputesExactLandscapeRatio() {
        val portraitScale = PlayerMotionMath.computeFillScale(
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080
        )
        assertEquals(1.35f, portraitScale, 0.01f)

        val landscapeScale = PlayerMotionMath.computeFillScale(
            screenWidthPx = 2400f,
            screenHeightPx = 1080f,
            videoWidth = 1920,
            videoHeight = 1080
        )
        assertEquals((2400f / 1080f) / (16f / 9f), landscapeScale, 0.02f)
    }

    @Test
    fun computeVerticalDragDistancePx_capsPortraitThrow() {
        val tallPhone = PlayerMotionMath.computeVerticalDragDistancePx(screenHeightPx = 2400f, maxTravelPx = 960f)
        assertEquals(960f, tallPhone, 0.01f)

        val compactLandscape = PlayerMotionMath.computeVerticalDragDistancePx(screenHeightPx = 1080f, maxTravelPx = 960f)
        assertEquals(777.6f, compactLandscape, 0.1f)
    }

    @Test
    fun downloadEngine_computeChunkRanges_coversExactBytesWithNoOverlapOrGap() {
        val total = 10_000_003L
        val chunks = DownloadEngine.computeChunkRanges(total, 4)
        assertEquals(4, chunks.size)
        assertEquals(0L, chunks.first().first)
        assertEquals(total - 1L, chunks.last().second)

        var covered = 0L
        for (i in chunks.indices) {
            val (start, end) = chunks[i]
            assertTrue(end >= start)
            if (i > 0) assertEquals(chunks[i - 1].second + 1L, start)
            covered += (end - start + 1L)
        }
        assertEquals(total, covered)
    }

    @Test
    fun downloadEngine_shouldUseSegmentedDownload_enforcesStrictGuards() {
        assertTrue(
            DownloadEngine.shouldUseSegmentedDownload(
                existingBytes = 0L,
                httpCode = 200,
                acceptRangesHeader = "bytes",
                totalBytes = 10L * 1024L * 1024L
            )
        )
        assertFalse(
            DownloadEngine.shouldUseSegmentedDownload(
                existingBytes = 1024L,
                httpCode = 200,
                acceptRangesHeader = "bytes",
                totalBytes = 10L * 1024L * 1024L
            )
        )
        assertFalse(
            DownloadEngine.shouldUseSegmentedDownload(
                existingBytes = 0L,
                httpCode = 206,
                acceptRangesHeader = "bytes",
                totalBytes = 10L * 1024L * 1024L
            )
        )
        assertFalse(
            DownloadEngine.shouldUseSegmentedDownload(
                existingBytes = 0L,
                httpCode = 200,
                acceptRangesHeader = "none",
                totalBytes = 10L * 1024L * 1024L
            )
        )
        assertFalse(
            DownloadEngine.shouldUseSegmentedDownload(
                existingBytes = 0L,
                httpCode = 200,
                acceptRangesHeader = "bytes",
                totalBytes = 1L * 1024L * 1024L
            )
        )
    }

    @Test
    fun downloadEngine_buildSegmentedMetaKey_preservesQueryStringAndEtag() {
        val keyA = DownloadEngine.buildSegmentedMetaKey("dl_1", 100L, "\"abc\"", "https://cdn.example/video?id=1&token=x")
        val keyB = DownloadEngine.buildSegmentedMetaKey("dl_1", 100L, "\"abc\"", "https://cdn.example/video?id=2&token=x")
        val keyC = DownloadEngine.buildSegmentedMetaKey("dl_1", 100L, "\"def\"", "https://cdn.example/video?id=1&token=x")
        assertTrue(keyA != keyB)
        assertTrue(keyA != keyC)
    }
}
