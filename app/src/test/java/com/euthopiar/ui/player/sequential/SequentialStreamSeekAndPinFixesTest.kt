package com.euthopiar.ui.player.sequential

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.core.network.PlayerPlaybackNetworking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.buffer
import okio.source
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@UnstableApi
class SequentialStreamSeekAndPinFixesTest {

    private var fakeNowMs = 1_000_000L

    @Before
    fun setUp() {
        fakeNowMs = 1_000_000L
        SequentialStreamManager.clockMs = { fakeNowMs }
        SequentialStreamManager.clearPinnedUrls()
    }

    @After
    fun tearDown() {
        SequentialStreamManager.releaseActiveSession()
        SequentialStreamManager.clearPinnedUrls()
        SequentialStreamManager.clockMs = System::currentTimeMillis
    }

    @Test
    fun clearPinnedUrls_scopedClearLeavesUnrelatedEntriesAndFullClearEmptiesAll() {
        val urlA = "https://gw.example.com/a"
        val cdnA = "https://cdn.example.com/a-signed"
        val urlB = "https://gw.example.com/b"
        val cdnB = "https://cdn.example.com/b-signed"

        SequentialStreamManager.pinResolvedUrl(urlA, cdnA)
        SequentialStreamManager.pinResolvedUrl(urlB, cdnB)

        SequentialStreamManager.clearPinnedUrls(urlA)
        assertNull(SequentialStreamManager.getPinnedUrl(urlA))
        assertEquals(cdnB, SequentialStreamManager.getPinnedUrl(urlB))

        // Clearing by resolved URL also removes its pin
        SequentialStreamManager.clearPinnedUrls(cdnB)
        assertNull(SequentialStreamManager.getPinnedUrl(urlB))

        SequentialStreamManager.pinResolvedUrl(urlA, cdnA)
        SequentialStreamManager.pinResolvedUrl(urlB, cdnB)
        SequentialStreamManager.clearPinnedUrls()
        assertNull(SequentialStreamManager.getPinnedUrl(urlA))
        assertNull(SequentialStreamManager.getPinnedUrl(urlB))
    }

    @Test
    fun pinnedUrls_expireAfterTtl() {
        val gw = "https://gw.example.com/video"
        val cdn = "https://cdn.example.com/video?sig=1"

        SequentialStreamManager.pinResolvedUrl(gw, cdn)
        assertEquals(cdn, SequentialStreamManager.getPinnedUrl(gw))

        fakeNowMs += SequentialStreamManager.PINNED_URL_TTL_MS - 1L
        assertEquals(cdn, SequentialStreamManager.getPinnedUrl(gw))

        fakeNowMs += 1L
        assertNull(SequentialStreamManager.getPinnedUrl(gw))
    }

    @Test
    fun shouldEvictPinnedUrlForHttpStatus_matchesExpectedCodes() {
        assertTrue(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(403, isRangeRequest = false))
        assertTrue(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(404, isRangeRequest = false))
        assertTrue(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(410, isRangeRequest = false))
        assertTrue(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(416, isRangeRequest = true))
        assertTrue(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(200, isRangeRequest = true))
        assertFalse(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(200, isRangeRequest = false))
        assertFalse(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(206, isRangeRequest = true))
        assertFalse(SequentialStreamManager.shouldEvictPinnedUrlForHttpStatus(500, isRangeRequest = true))
    }

    @Test
    fun createSequentialHttpClient_sharesPlayerPlaybackNetworkingWith30sReadTimeout() {
        val client = SequentialStreamManager.createSequentialHttpClient()
        assertEquals(30_000, client.readTimeoutMillis)
        assertSame(PlayerPlaybackNetworking.sharedConnectionPool, client.connectionPool)
        assertSame(PlayerPlaybackNetworking.playbackDns, client.dns)
    }

    @Test
    fun rangeRequest_evictsStalePinOn403_416_and200AndRetriesGatewayWithoutPoisoningAcceptsRanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gatewayUrl = "https://gw.example.com/stream.mkv"
        val expiredPin = "https://old-edge.example.com/stream.mkv?sig=expired"
        val freshPin = "https://fresh-edge.example.com/stream.mkv?sig=fresh"
        val payload = "0123456789ABCDEF".toByteArray()

        for (staleStatus in listOf(403, 416, 200)) {
            SequentialStreamManager.clearPinnedUrls()
            SequentialStreamManager.pinResolvedUrl(gatewayUrl, expiredPin)

            val requestedUrls = CopyOnWriteArrayList<String>()
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    val urlStr = req.url.toString()
                    val isRange = req.header("Range")?.startsWith("bytes=0-") == false
                    if (!isRange) {
                        // Background initial pipe request: return empty EOF stream immediately
                        // Use gatewayUrl as final request URL so pinResolvedUrl() ignores it
                        // and cannot race with the range eviction/re-pin assertions below.
                        return@addInterceptor Response.Builder()
                            .request(req.newBuilder().url(gatewayUrl).build())
                            .protocol(Protocol.HTTP_1_1)
                            .code(206)
                            .message("Partial Content")
                            .header("Accept-Ranges", "bytes")
                            .header("Content-Range", "bytes 0-0/${payload.size}")
                            .body(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))
                            .build()
                    }
                    requestedUrls.add(urlStr)
                    if (urlStr == expiredPin) {
                        Response.Builder()
                            .request(req)
                            .protocol(Protocol.HTTP_1_1)
                            .code(staleStatus)
                            .message("Stale")
                            .body(ByteArray(0).toResponseBody("text/plain".toMediaType()))
                            .build()
                    } else {
                        val finalReq = req.newBuilder().url(freshPin).build()
                        val slice = payload.copyOfRange(4, 12)
                        Response.Builder()
                            .request(finalReq)
                            .protocol(Protocol.HTTP_1_1)
                            .code(206)
                            .message("Partial Content")
                            .header("Accept-Ranges", "bytes")
                            .header("Content-Range", "bytes 4-11/${payload.size}")
                            .body(slice.toResponseBody("application/octet-stream".toMediaType()))
                            .build()
                    }
                }
                .build()

            val session = SequentialStreamSession(context, gatewayUrl, emptyMap(), client)
            try {
                // Force offset 4 to hit the Range branch
                val ds = SequentialStreamDataSource(session)
                val opened = ds.open(
                    DataSpec.Builder()
                        .setUri(Uri.parse(gatewayUrl))
                        .setPosition(4L)
                        .setLength(8L)
                        .build()
                )
                assertEquals("HTTP $staleStatus should retry gateway and open 8 bytes", 8L, opened)
                val out = ByteArray(8)
                val n = ds.read(out, 0, 8)
                assertEquals(8, n)
                assertArrayEquals(payload.copyOfRange(4, 12), out)
                assertEquals(listOf(expiredPin, gatewayUrl), requestedUrls)
                assertEquals(freshPin, SequentialStreamManager.getPinnedUrl(gatewayUrl))
                assertTrue("acceptsRanges must stay true after gateway 206 retry", session.acceptsRanges)
                ds.close()
            } finally {
                session.release()
            }
        }
    }

    @Test
    fun transientRangeTimeoutDoesNotPermanentlyPoisonAcceptsRanges() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gatewayUrl = "https://gw.example.com/timeout-test.mkv"
        val rangeAttempts = AtomicInteger(0)

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val rangeHeader = req.header("Range")
                if (rangeHeader == "bytes=0-") {
                    return@addInterceptor Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(206)
                        .message("Partial Content")
                        .header("Accept-Ranges", "bytes")
                        .header("Content-Range", "bytes 0-0/1000")
                        .body(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
                if (rangeAttempts.incrementAndGet() == 1) {
                    throw SocketTimeoutException("transient read timeout")
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(206)
                    .message("Partial Content")
                    .header("Accept-Ranges", "bytes")
                    .header("Content-Range", "bytes 500-507/1000")
                    .body("ABCDEFGH".toByteArray().toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

        val session = SequentialStreamSession(context, gatewayUrl, emptyMap(), client)
        try {
            session.acceptsRanges = true
            val first = session.openRangeResponse(targetOffset = 500L, length = 8L)
            assertTrue(first is RangeOpenResult.TransientFailure)
            assertTrue("Transient timeout must NOT poison acceptsRanges=false", session.acceptsRanges)

            val second = session.openRangeResponse(targetOffset = 500L, length = 8L)
            assertTrue(second is RangeOpenResult.Opened)
            (second as RangeOpenResult.Opened).response.close()
            assertTrue(session.acceptsRanges)
        } finally {
            session.release()
        }
    }

    @Test
    fun evictedBackwardSeekReopensViaRangeInOpenAndAcrossChunkBoundaryInRead() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gatewayUrl = "https://gw.example.com/evict-test.mkv"
        val chunkSize = SequentialStreamSession.CHUNK_SIZE
        val tailOfChunk0 = "0123".toByteArray()
        val startOfChunk1 = "WXYZ".toByteArray()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val rangeHeader = req.header("Range") ?: ""
                if (rangeHeader == "bytes=0-") {
                    return@addInterceptor Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(206)
                        .message("Partial Content")
                        .header("Accept-Ranges", "bytes")
                        .header("Content-Range", "bytes 0-0/${chunkSize + 64L}")
                        .body(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
                val startOffset = rangeHeader.removePrefix("bytes=").substringBefore('-').toLongOrNull() ?: 0L
                assertEquals(chunkSize, startOffset)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(206)
                    .message("Partial Content")
                    .header("Accept-Ranges", "bytes")
                    .header("Content-Range", "bytes $chunkSize-${chunkSize + startOfChunk1.size - 1}/${chunkSize + 64L}")
                    .body(startOfChunk1.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

        val session = SequentialStreamSession(context, gatewayUrl, emptyMap(), client)
        try {
            // Seed last 4 bytes of chunk 0 and start of chunk 1, then evict chunk 1
            session.writeTestChunk(chunkSize - 4L, tailOfChunk0)
            session.writeTestChunk(chunkSize, startOfChunk1)
            session.markChunkEvictedForTesting(chunkSize)

            assertFalse(session.isOffsetBuffered(chunkSize))
            assertTrue(session.isOffsetEvicted(chunkSize))

            // Case 1: direct open() at evicted offset succeeds via Range instead of throwing
            val dsDirect = SequentialStreamDataSource(session)
            assertEquals(
                4L,
                dsDirect.open(
                    DataSpec.Builder()
                        .setUri(Uri.parse(gatewayUrl))
                        .setPosition(chunkSize)
                        .setLength(4L)
                        .build()
                )
            )
            val directBuf = ByteArray(4)
            assertEquals(4, dsDirect.read(directBuf, 0, 4))
            assertArrayEquals(startOfChunk1, directBuf)
            dsDirect.close()

            // Case 2: sequential read crossing from buffered chunk 0 into evicted chunk 1 upgrades to Range
            val dsCross = SequentialStreamDataSource(session)
            assertEquals(
                8L,
                dsCross.open(
                    DataSpec.Builder()
                        .setUri(Uri.parse(gatewayUrl))
                        .setPosition(chunkSize - 4L)
                        .setLength(8L)
                        .build()
                )
            )
            val buf0 = ByteArray(4)
            assertEquals(4, dsCross.read(buf0, 0, 4))
            assertArrayEquals(tailOfChunk0, buf0)

            val buf1 = ByteArray(4)
            val readFromEvicted = dsCross.read(buf1, 0, 4)
            assertEquals(4, readFromEvicted)
            assertArrayEquals(startOfChunk1, buf1)
            dsCross.close()
        } finally {
            session.release()
        }
    }

    @Test
    fun singlePipeResume_fastSkipsOn200InsteadOfHardKillingSession() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gatewayUrl = "https://gw.example.com/resume-200.mkv"
        val part1 = "HELLO_".toByteArray()
        val part2 = "WORLD!".toByteArray()
        val full = part1 + part2
        val attempts = AtomicInteger(0)

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val attempt = attempts.incrementAndGet()
                if (attempt == 1) {
                    // Deliver part1 then simulate a transient reset
                    val body = object : okhttp3.ResponseBody() {
                        override fun contentType() = "application/octet-stream".toMediaType()
                        override fun contentLength() = full.size.toLong()
                        override fun source(): okio.BufferedSource {
                            val delegate = object : java.io.InputStream() {
                                private var idx = 0
                                override fun read(): Int {
                                    if (idx >= part1.size) throw java.net.SocketException("connection reset")
                                    return part1[idx++].toInt() and 0xFF
                                }
                            }
                            return delegate.source().buffer()
                        }
                    }
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(body)
                        .build()
                } else {
                    // Ignore Range header and respond 200 OK with full payload
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(full.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val session = SequentialStreamSession(context, gatewayUrl, emptyMap(), client)
        try {
            val deadline = System.currentTimeMillis() + 5_000L
            while (!session.isEof && session.streamError == null && System.currentTimeMillis() < deadline) {
                Thread.sleep(25L)
            }
            assertNull("Session must not hard-fail on 200 resume: ${session.streamError}", session.streamError)
            assertTrue("Session should reach EOF cleanly", session.isEof)
            assertEquals(full.size.toLong(), session.highWaterMark)
            assertFalse("Server ignoring Range on resume should clear acceptsRanges", session.acceptsRanges)

            val out = ByteArray(full.size)
            val n = session.readAt(0L, out, 0, full.size)
            assertEquals(full.size, n)
            assertArrayEquals(full, out)
        } finally {
            session.release()
        }
    }
}
