package com.euthopiar.ui.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.net.SocketException
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@UnstableApi
class AudioAndSeekSafetyFixesTest {

    private fun readAll(source: DataSource): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (true) {
            val n = source.read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT || n < 0) break
            if (n > 0) out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun buildTsPackets(packetCount: Int = 3): ByteArray {
        val bytes = ByteArray(packetCount * 188) { 0x11 }
        for (i in 0 until packetCount) {
            bytes[i * 188] = 0x47.toByte()
        }
        return bytes
    }

    @Test
    fun disguisedHls_doesNotStripRandomCiphertextWithFalseSyncBytes() {
        val ciphertext = ByteArray(512) { idx -> ((idx * 37 + 13) and 0xFF).toByte() }
        // Plant fake 0x47 sync bytes 188 bytes apart (simulating AES-128 ciphertext collision)
        ciphertext[40] = 0x47.toByte()
        ciphertext[228] = 0x47.toByte()
        ciphertext[416] = 0x47.toByte()

        val source = DisguisedHlsDataSource(ByteArrayDataSource(ciphertext))
        source.open(DataSpec(Uri.parse("https://cdn.example.com/seg_001.ts")))
        val actual = readAll(source)
        source.close()

        assertArrayEquals(ciphertext, actual)
    }

    @Test
    fun disguisedHls_skipsDecoyStrippingAfterEncryptedPlaylistDetectedAcrossChunks() {
        val padding = "#EXTINF:6.0,\nseg_0001.ts\n".repeat(120) // > 2048 bytes
        val playlistText = "#EXTM3U\n#EXT-X-VERSION:3\n$padding#EXT-X-KEY:METHOD=AES-128,URI=\"key.php\"\n#EXTINF:6.0,\nseg_0002.ts\n"
        val playlistBytes = playlistText.toByteArray(Charsets.US_ASCII)

        // BMP magic header followed by valid TS packets: must stay untouched once playlist uses AES-128
        val bmpPrefixedCipher = byteArrayOf(0x42, 0x4D, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00) + buildTsPackets(3)

        val chunkedPlaylistUpstream = object : BaseDataSource(false) {
            private var pos = 0
            private var activeUri: Uri? = null
            override fun open(dataSpec: DataSpec): Long {
                pos = 0
                activeUri = dataSpec.uri
                return playlistBytes.size.toLong()
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (pos >= playlistBytes.size) return C.RESULT_END_OF_INPUT
                val toCopy = minOf(length, 300, playlistBytes.size - pos)
                System.arraycopy(playlistBytes, pos, buffer, offset, toCopy)
                pos += toCopy
                return toCopy
            }
            override fun getUri(): Uri? = activeUri
            override fun close() {}
        }

        val factory = DisguisedHlsDataSource.Factory(
            upstreamFactory = { chunkedPlaylistUpstream }
        )
        val playlistSource = factory.createDataSource()
        playlistSource.open(DataSpec(Uri.parse("https://cdn.example.com/media.m3u8")))
        readAll(playlistSource)
        playlistSource.close()

        assertTrue("Expected #EXT-X-KEY:METHOD=AES-128 past 2KB to mark factory encrypted", factory.hasEncryptedKey)

        val segmentFactory = DisguisedHlsDataSource(ByteArrayDataSource(bmpPrefixedCipher), factory = factory)
        segmentFactory.open(DataSpec(Uri.parse("https://cdn.example.com/seg_0002.jpg")))
        val actualSegment = readAll(segmentFactory)
        segmentFactory.close()

        assertArrayEquals(bmpPrefixedCipher, actualSegment)
    }

    @Test
    fun disguisedHls_methodNonePlaylistStillAllowsUnencryptedDecoyStripping() {
        val playlistBytes = "#EXTM3U\n#EXT-X-KEY:METHOD=NONE\n#EXTINF:4.0,\nseg.png\n".toByteArray(Charsets.US_ASCII)
        val factory = DisguisedHlsDataSource.Factory(upstreamFactory = { ByteArrayDataSource(playlistBytes) })
        val playlistDs = factory.createDataSource()
        playlistDs.open(DataSpec(Uri.parse("https://cdn.example.com/plain.m3u8")))
        readAll(playlistDs)
        playlistDs.close()

        assertFalse(factory.hasEncryptedKey)

        val pngDecoy = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val tsPayload = buildTsPackets(3)
        val segDs = DisguisedHlsDataSource(ByteArrayDataSource(pngDecoy + tsPayload), factory = factory)
        segDs.open(DataSpec(Uri.parse("https://cdn.example.com/seg.png")))
        val actual = readAll(segDs)
        segDs.close()

        assertArrayEquals(tsPayload, actual)
    }

    @Test
    fun disguisedHls_stripsKnownImageAndHtmlDecoysForRealDisguisedTsStreams() {
        val tsPayload = buildTsPackets(3)
        val decoys = listOf(
            "png" to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            "jpg" to byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10),
            "gif" to "GIF89a\u0001\u0000\u0001\u0000".toByteArray(Charsets.US_ASCII),
            "webp" to "RIFF\u0020\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.US_ASCII),
            "bmp" to byteArrayOf(0x42, 0x4D, 0x00, 0x00, 0x00, 0x00),
            "html" to "  <!DOCTYPE html><html></html>".toByteArray(Charsets.US_ASCII)
        )

        for ((ext, decoy) in decoys) {
            val source = DisguisedHlsDataSource(ByteArrayDataSource(decoy + tsPayload))
            source.open(DataSpec(Uri.parse("https://cdn.example.com/seg.$ext")))
            val actual = readAll(source)
            source.close()
            assertArrayEquals("Decoy header '$ext' must be stripped cleanly", tsPayload, actual)
        }
    }

    @Test
    fun disguisedHls_bypassesLocalFilesAndAudioExtensionsAndRawAudioHeaders() {
        val pngDecoyPlusTs = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + buildTsPackets(3)
        val bypassUris = listOf(
            "file:///storage/emulated/0/Download/movie/seg_0001.ts",
            "/storage/emulated/0/Download/movie/seg_0001.ts",
            "https://cdn.example.com/audio/seg_0001.aac",
            "https://cdn.example.com/audio/seg_0001.mp3",
            "https://cdn.example.com/hls/enc.key"
        )
        for (rawUri in bypassUris) {
            val source = DisguisedHlsDataSource(ByteArrayDataSource(pngDecoyPlusTs))
            source.open(DataSpec(Uri.parse(rawUri)))
            val actual = readAll(source)
            source.close()
            assertArrayEquals("URI '$rawUri' must never have bytes stripped", pngDecoyPlusTs, actual)
        }

        val adtsPayload = byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, 0x80.toByte()) + buildTsPackets(2)
        val id3Payload = "ID3\u0004\u0000\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII) + buildTsPackets(2)
        for (audioPayload in listOf(adtsPayload, id3Payload)) {
            val source = DisguisedHlsDataSource(ByteArrayDataSource(audioPayload))
            source.open(DataSpec(Uri.parse("https://cdn.example.com/chunk.ts")))
            val actual = readAll(source)
            source.close()
            assertArrayEquals(audioPayload, actual)
        }
    }

    @Test
    fun disguisedHls_responseHeadersPreserveAudioAndLocalAndRewriteDisguisedImages() {
        fun headersFor(uriStr: String, originalMime: String): String? {
            val uri = Uri.parse(uriStr)
            val upstream = object : BaseDataSource(false) {
                override fun open(dataSpec: DataSpec): Long = 0L
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT
                override fun getUri(): Uri? = uri
                override fun getResponseHeaders(): Map<String, List<String>> = mapOf("Content-Type" to listOf(originalMime))
                override fun close() {}
            }
            val ds = DisguisedHlsDataSource(upstream)
            ds.open(DataSpec(uri))
            val mime = ds.responseHeaders["Content-Type"]?.firstOrNull()
            ds.close()
            return mime
        }

        assertEquals("video/mp2t", headersFor("https://cdn.example.com/seg.webp", "image/webp"))
        assertEquals("video/mp2t", headersFor("https://cdn.example.com/seg.gif", "image/gif"))
        assertNotEquals("video/mp2t", headersFor("https://cdn.example.com/seg.aac", "image/jpeg"))
        assertNotEquals("video/mp2t", headersFor("https://cdn.example.com/seg.mp3", "text/plain"))
        assertNotEquals("video/mp2t", headersFor("https://cdn.example.com/enc.key", "text/plain"))
        assertNotEquals("video/mp2t", headersFor("file:///tmp/seg.png", "image/png"))
    }

    @Test
    fun selectPreferredAudioTrack_skipsUnsupportedAndFailedTracks() {
        val auto = AudioTrackOption(id = "auto", label = "Auto", isAuto = true)
        val enTrueHd = AudioTrackOption(id = "audio_0_0", label = "English (TrueHD)", language = "en", groupIndex = 0, trackIndex = 0)
        val esStereo = AudioTrackOption(id = "audio_0_1", label = "Spanish (AAC)", language = "es", groupIndex = 0, trackIndex = 1)
        val enAc3 = AudioTrackOption(id = "audio_0_2", label = "English (AC3)", language = "en", groupIndex = 0, trackIndex = 2)

        val picked = selectPreferredAudioTrack(
            detectedAudio = listOf(auto, enTrueHd, esStereo, enAc3),
            preferredLanguage = "en",
            failedTrackIds = emptySet(),
            isSupported = { g, t -> !(g == 0 && t == 0) }
        )
        assertEquals("audio_0_2", picked?.id)

        val skippedFailed = selectPreferredAudioTrack(
            detectedAudio = listOf(auto, enTrueHd, esStereo, enAc3),
            preferredLanguage = "en",
            failedTrackIds = setOf("audio_0_2"),
            isSupported = { g, t -> !(g == 0 && t == 0) }
        )
        assertNull(skippedFailed)
    }

    @Test
    fun optionCSeekDowngradeTrigger_ignoresTransientDropsAndPastEof416() {
        assertTrue(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpErrorCode = 405,
                isSeekingPhase = true,
                isParserException = false,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertTrue(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpErrorCode = 501,
                isSeekingPhase = false,
                isParserException = false,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertFalse(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                httpErrorCode = 416,
                isSeekingPhase = true,
                isParserException = false,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertTrue(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                httpErrorCode = null,
                isSeekingPhase = true,
                isParserException = false,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertFalse(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                httpErrorCode = null,
                isSeekingPhase = true,
                isParserException = false,
                isTransientNetworkCause = false,
                seekTargetMs = 119_500L,
                durationMs = 120_000L
            )
        )
        assertFalse(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                httpErrorCode = null,
                isSeekingPhase = true,
                isParserException = true,
                isTransientNetworkCause = true,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertTrue(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                httpErrorCode = null,
                isSeekingPhase = true,
                isParserException = true,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )
        assertFalse(
            isOptionCSeekDowngradeTrigger(
                errorCode = PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                httpErrorCode = null,
                isSeekingPhase = false,
                isParserException = true,
                isTransientNetworkCause = false,
                seekTargetMs = 60_000L,
                durationMs = 120_000L
            )
        )

        assertTrue(
            isTransientNetworkPlaybackError(
                PlaybackException("timeout", SocketTimeoutException("read timed out"), PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
            )
        )
        assertTrue(
            isTransientNetworkPlaybackError(
                PlaybackException("eof", IllegalStateException("wrap", EOFException()), PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
            )
        )
        assertTrue(
            isTransientNetworkPlaybackError(
                PlaybackException("reset", SocketException("Connection reset"), PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
            )
        )
        assertTrue(
            isTransientNetworkPlaybackError(
                PlaybackException("conn failed", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
            )
        )
        assertFalse(
            isTransientNetworkPlaybackError(
                PlaybackException("malformed", null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
            )
        )
    }
}
