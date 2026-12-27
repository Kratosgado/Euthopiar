package com.euthopiar.ui.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.ui.player.sequential.SequentialStreamDataSource
import com.euthopiar.ui.player.sequential.SequentialStreamManager
import com.euthopiar.ui.player.sequential.SequentialStreamSession
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@UnstableApi
class OptionCSeekPolicyTest {

    @Test
    fun parseStrictContentRange_rejectsMalformedAndMismatchedRanges() {
        assertNull(SmartStreamSelection.parseStrictContentRange(null))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes */*"))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes 0-1/*"))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes 5-2/100"))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes 0-0/1"))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes 0-100/100"))
        assertNull(SmartStreamSelection.parseStrictContentRange("bytes 10-20/1000", expectedStart = 0L))

        val valid = SmartStreamSelection.parseStrictContentRange("bytes 0-0/100000", expectedStart = 0L)
        assertNotNull(valid)
        assertEquals(0L, valid!!.start)
        assertEquals(0L, valid.end)
        assertEquals(100_000L, valid.total)
    }

    @Test
    fun evaluateHttpSeekability_handlesTailFailuresAndDoesNotPoison429() {
        // Malformed 206 -> NON_SEEKABLE_CLOUD
        assertEquals(
            SeekabilityStatus.NON_SEEKABLE_CLOUD,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 206,
                acceptRangesHeader = "bytes",
                contentRangeHeader = "bytes 0-1/*",
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://hubcdn.example.com/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 0L
            )
        )
        // Tail 200 -> NON_SEEKABLE_CLOUD; tail 416 -> UNKNOWN (stale-length CDN must not be poisoned)
        assertEquals(
            SeekabilityStatus.NON_SEEKABLE_CLOUD,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 200,
                acceptRangesHeader = null,
                contentRangeHeader = null,
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://my-proxy.workers.dev/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 98_976L
            )
        )
        assertEquals(
            SeekabilityStatus.UNKNOWN,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 416,
                acceptRangesHeader = "bytes",
                contentRangeHeader = "bytes */100000",
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://my-proxy.workers.dev/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 98_976L
            )
        )
        // 429 or 500 -> UNKNOWN (never poisons host)
        assertEquals(
            SeekabilityStatus.UNKNOWN,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 429,
                acceptRangesHeader = null,
                contentRangeHeader = null,
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://video-downloads.googleusercontent.com/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 98_976L
            )
        )
        assertEquals(
            SeekabilityStatus.UNKNOWN,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 500,
                acceptRangesHeader = null,
                contentRangeHeader = null,
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://video-downloads.googleusercontent.com/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 0L
            )
        )
        // Valid tail 206 -> SEEKABLE
        assertEquals(
            SeekabilityStatus.SEEKABLE,
            SmartStreamSelection.evaluateHttpSeekability(
                statusCode = 206,
                acceptRangesHeader = "bytes",
                contentRangeHeader = "bytes 98976-99999/100000",
                contentTypeHeader = "video/x-matroska",
                finalUrl = "https://my-proxy.workers.dev/movie.mkv",
                wasRangeGet = true,
                expectedRangeStart = 98_976L
            )
        )
    }

    @Test
    fun shouldUseSequentialEngine_singleSourceOfTruth() {
        val url = "https://pixel.hubcloud.club/file.mkv"
        assertFalse(SmartStreamSelection.shouldUseSequentialEngine(url, StreamContainer.MKV, emptyMap(), SeekabilityStatus.SEEKABLE))
        assertFalse(SmartStreamSelection.shouldUseSequentialEngine(url, StreamContainer.MKV, emptyMap(), SeekabilityStatus.UNKNOWN))
        assertTrue(SmartStreamSelection.shouldUseSequentialEngine(url, StreamContainer.MKV, emptyMap(), SeekabilityStatus.NON_SEEKABLE_CLOUD))
        assertTrue(SmartStreamSelection.shouldUseSequentialEngine(url, StreamContainer.MKV, mapOf("Accept-Ranges" to "none"), SeekabilityStatus.SEEKABLE))
        assertFalse(SmartStreamSelection.shouldUseSequentialEngine(url, StreamContainer.HLS, mapOf("Accept-Ranges" to "none"), SeekabilityStatus.NON_SEEKABLE_CLOUD))
    }

    @Test
    fun responseHeaderOverridingDataSource_evictsStalePinOn403AndMissingContentRange() {
        SequentialStreamManager.clearPinnedUrls()
        val gateway = "https://gateway.example.com/stream"
        val stalePin = "https://cdn-old.example.com/file.mkv"
        SequentialStreamManager.pinResolvedUrl(gateway, stalePin)

        val openedUris = mutableListOf<String>()
        val fake403Then206 = object : DataSource {
            private var lastUri: Uri? = null
            private var headers: Map<String, List<String>> = emptyMap()
            override fun addTransferListener(transferListener: TransferListener) {}
            override fun open(dataSpec: DataSpec): Long {
                openedUris.add(dataSpec.uri.toString())
                lastUri = dataSpec.uri
                if (dataSpec.uri.toString() == stalePin) {
                    throw HttpDataSource.InvalidResponseCodeException(
                        403, "Forbidden", null, emptyMap(), dataSpec, ByteArray(0)
                    )
                }
                headers = mapOf("Content-Range" to listOf("bytes 100-199/1000"))
                return 100L
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
            override fun getUri(): Uri? = lastUri
            override fun getResponseHeaders(): Map<String, List<String>> = headers
            override fun close() {}
        }

        val ds = ResponseHeaderOverridingDataSource(fake403Then206)
        ds.open(DataSpec.Builder().setUri(Uri.parse(gateway)).setPosition(100L).build())
        assertEquals(listOf(stalePin, gateway), openedUris)
        assertNull(SequentialStreamManager.getPinnedUrl(gateway))

        // 200 OK (no Content-Range) on non-zero Range request against pinned URL also evicts & retries
        SequentialStreamManager.pinResolvedUrl(gateway, stalePin)
        openedUris.clear()
        val fake200Then206 = object : DataSource {
            private var lastUri: Uri? = null
            private var headers: Map<String, List<String>> = emptyMap()
            override fun addTransferListener(transferListener: TransferListener) {}
            override fun open(dataSpec: DataSpec): Long {
                openedUris.add(dataSpec.uri.toString())
                lastUri = dataSpec.uri
                headers = if (dataSpec.uri.toString() == stalePin) emptyMap()
                else mapOf("Content-Range" to listOf("bytes 200-299/1000"))
                return 100L
            }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = -1
            override fun getUri(): Uri? = lastUri
            override fun getResponseHeaders(): Map<String, List<String>> = headers
            override fun close() {}
        }
        val ds2 = ResponseHeaderOverridingDataSource(fake200Then206)
        ds2.open(DataSpec.Builder().setUri(Uri.parse(gateway)).setPosition(200L).build())
        assertEquals(listOf(stalePin, gateway), openedUris)
        assertNull(SequentialStreamManager.getPinnedUrl(gateway))
    }

    @Test
    fun sequentialStreamDataSource_rangeOpenClearsPendingTargetTimeUs() {
        val url = "https://cdn.example.com/movie.mkv"
        val bodyBytes = ByteArray(64) { 'x'.code.toByte() }
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(206)
                    .message("Partial Content")
                    .header("Content-Range", "bytes 1000000-1000063/2000000")
                    .header("Accept-Ranges", "bytes")
                    .body(bodyBytes.toResponseBody("video/x-matroska".toMediaType()))
                    .build()
            }
            .build()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val session = SequentialStreamSession(
            context = context,
            url = url,
            headers = emptyMap(),
            okHttpClient = client
        )
        try {
            session.pendingTargetTimeUs = 123_456_000L
            session.pendingTargetByteOffset = 1_000_000L
            val ds = SequentialStreamDataSource(session)
            ds.open(DataSpec.Builder().setUri(Uri.parse(url)).setPosition(1_000_000L).setLength(64L).build())
            assertEquals(-1L, session.pendingTargetTimeUs)
            assertEquals(-1L, session.pendingTargetByteOffset)
            ds.close()
        } finally {
            session.release()
        }
    }
}
