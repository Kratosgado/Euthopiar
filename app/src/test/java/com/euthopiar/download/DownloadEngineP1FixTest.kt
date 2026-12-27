package com.euthopiar.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.data.preferences.PreferencesRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadEngineP1FixTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var prefs: PreferencesRepository
    private lateinit var engine: DownloadEngine
    private lateinit var downloadDir: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNet = cm.activeNetwork
        if (activeNet != null) {
            val caps = ShadowNetworkCapabilities.newInstance()
            Shadows.shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            Shadows.shadowOf(cm).setNetworkCapabilities(activeNet, caps)
        }
        prefs = PreferencesRepository.getInstance(context)
        downloadDir = tempFolder.newFolder("downloads")
        runBlocking { prefs.setCustomDownloadDir(downloadDir.absolutePath) }
        engine = DownloadEngine(context)
    }

    @After
    fun tearDown() {
        runBlocking { prefs.setCustomDownloadDir(null) }
    }

    @Test
    fun resolveHlsUri_handlesSpacesBracketsAndIpv6WithoutCrashing() {
        assertEquals(
            "https://cdn.example.com/show/audio/en%20%5B2%5D.m3u8",
            DownloadEngine.resolveHlsUri(
                "https://cdn.example.com/show/master [1].m3u8?token=abc",
                "audio/en [2].m3u8"
            )
        )
        assertEquals(
            "https://cdn.example.com/abs/seg%20%5B0%5D.m4s",
            DownloadEngine.resolveHlsUri(
                "https://cdn.example.com/show/master.m3u8",
                "/abs/seg [0].m4s"
            )
        )
        assertEquals(
            "https://[::1]:8443/v1/sub/seg%201.ts",
            DownloadEngine.resolveHlsUri(
                "https://[::1]:8443/v1/master.m3u8",
                "sub/seg 1.ts"
            )
        )
        assertEquals(
            "https://other.cdn.example/video%20%5B1080p%5D.m4s",
            DownloadEngine.resolveHlsUri(
                "https://cdn.example.com/master.m3u8",
                "https://other.cdn.example/video [1080p].m4s"
            )
        )
    }

    @Test
    fun inheritQueryParams_appendsMissingParamsSameOriginOnlyAndSkipsPresigned() {
        // Missing token/exp inherited onto same-origin child preserving existing params & fragment
        assertEquals(
            "https://cdn.example.com/audio/en.m3u8?lang=en&token=a+b/c==&exp=999#frag",
            DownloadEngine.inheritQueryParams(
                targetUrl = "https://cdn.example.com/audio/en.m3u8?lang=en#frag",
                parentUrl = "https://cdn.example.com/master.m3u8?token=a+b/c==&exp=999"
            )
        )
        // Cross-origin host must not receive parent tokens
        assertEquals(
            "https://thirdparty.example.net/seg.ts",
            DownloadEngine.inheritQueryParams(
                targetUrl = "https://thirdparty.example.net/seg.ts",
                parentUrl = "https://cdn.example.com/master.m3u8?token=secret"
            )
        )
        // HTTPS -> HTTP downgrade must not leak token
        assertEquals(
            "http://cdn.example.com/seg.ts",
            DownloadEngine.inheritQueryParams(
                targetUrl = "http://cdn.example.com/seg.ts",
                parentUrl = "https://cdn.example.com/master.m3u8?token=secret"
            )
        )
        // Already pre-signed S3/GCS URLs must stay untouched
        val presigned = "https://cdn.example.com/seg.ts?X-Amz-Signature=abc123"
        assertEquals(
            presigned,
            DownloadEngine.inheritQueryParams(
                targetUrl = presigned,
                parentUrl = "https://cdn.example.com/master.m3u8?token=secret"
            )
        )
        // Trailing '?' does not produce '??'
        assertEquals(
            "https://cdn.example.com/seg.ts?token=abc",
            DownloadEngine.inheritQueryParams(
                targetUrl = "https://cdn.example.com/seg.ts?",
                parentUrl = "https://cdn.example.com/master.m3u8?token=abc"
            )
        )
    }

    @Test
    fun downloadHlsMasterPlaylist_picksHighestBitrateMatchingResInheritsTokenAndForcesIdentity() {
        val initBytes = "INIT_MAP".toByteArray()
        val combinedVideo = "0123456789ABCDEF".toByteArray()
        val audioBytes = "AUDIO_SEG".toByteArray()
        val requestedPaths = CopyOnWriteArrayList<String>()
        val byterangeAcceptEncodings = CopyOnWriteArrayList<String>()

        val masterPlaylist = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="English",LANGUAGE="en",DEFAULT=YES,AUTOSELECT=YES,URI="audio/en [1].m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=2000000,RESOLUTION=1920x1080,AUDIO="aud"
            video/1080_low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,AUDIO="aud"
            video/1080 [hi].m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=12000000,RESOLUTION=3840x2160,AUDIO="aud"
            video/4k.m3u8
        """.trimIndent()

        val videoPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXT-X-MAP:URI="init [0].mp4"
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:16@0
            combined [0].m4s
            #EXT-X-ENDLIST
        """.trimIndent()

        val audioPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.0,
            en 0 [track].aac
            #EXT-X-ENDLIST
        """.trimIndent()

        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val fullPath = requestLine.split(" ").getOrNull(1).orEmpty()
                        requestedPaths.add(fullPath)
                        val path = fullPath.substringBefore('?')
                        val query = fullPath.substringAfter('?', "")
                        var acceptEncoding = ""
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Accept-Encoding:", ignoreCase = true)) {
                                acceptEncoding = line.substringAfter(':').trim()
                            } else if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeHeader = line.substringAfter(':').trim()
                            }
                        }

                        val out = sock.getOutputStream()
                        if (!query.contains("token=sig123")) {
                            writeHttpBytes(out, 403, "text/plain", "forbidden".toByteArray())
                            return@use
                        }

                        when (path) {
                            "/master%20%5B1%5D.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", masterPlaylist.toByteArray())
                            "/video/1080%20%5Bhi%5D.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", videoPlaylist.toByteArray())
                            "/audio/en%20%5B1%5D.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", audioPlaylist.toByteArray())
                            "/video/init%20%5B0%5D.mp4" -> {
                                byterangeAcceptEncodings.add(acceptEncoding)
                                writeHttpBytes(out, 200, "video/mp4", initBytes)
                            }
                            "/video/combined%20%5B0%5D.m4s" -> {
                                byterangeAcceptEncodings.add(acceptEncoding)
                                if (rangeHeader == "bytes=0-15") {
                                    writeHttpBytes(
                                        out,
                                        206,
                                        "video/mp4",
                                        combinedVideo,
                                        listOf("Content-Range: bytes 0-15/${combinedVideo.size}")
                                    )
                                } else {
                                    writeHttpBytes(out, 200, "video/mp4", combinedVideo)
                                }
                            }
                            "/audio/en%200%20%5Btrack%5D.aac" -> writeHttpBytes(out, 200, "audio/aac", audioBytes)
                            else -> writeHttpBytes(out, 404, "text/plain", "not found".toByteArray())
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val item = DownloadItem(
                id = "hls_p1_6_test",
                mediaId = "m_hls_p1_6",
                title = "HLS P1 6",
                streamUrl = "http://127.0.0.1:${server.localPort}/master [1].m3u8?token=sig123",
                qualityLabel = "1080p",
                isM3u8 = true,
                headers = mapOf("Accept-Encoding" to "gzip"),
                state = DownloadState.DOWNLOADING
            )
            val result = runDownload(item)
            assertNull("HLS download should succeed: ${result.error}", result.error)
            assertNotNull(result.completedPath)

            // Highest-bitrate 1080p selected, not low 1080p and not 4k
            assertTrue(requestedPaths.any { it.startsWith("/video/1080%20%5Bhi%5D.m3u8") })
            assertFalse(requestedPaths.any { it.startsWith("/video/1080_low.m3u8") })
            assertFalse(requestedPaths.any { it.startsWith("/video/4k.m3u8") })

            // Caller gzip header overridden with identity on HLS asset/segment requests
            assertTrue(byterangeAcceptEncodings.isNotEmpty())
            assertTrue(byterangeAcceptEncodings.all { it.equals("identity", ignoreCase = true) })

            val itemDir = File(downloadDir, "hls_p1_6_test")
            assertArrayEquals(initBytes, File(itemDir, "init_0.mp4").readBytes())
            assertArrayEquals(combinedVideo, File(itemDir, "seg_00000.m4s").readBytes())
            assertArrayEquals(audioBytes, File(itemDir, "audio_0/seg_00000.aac").readBytes())
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun downloadDirectFile_resetsRetryCountAfterForwardProgress() {
        val totalSize = 450 * 1024
        val chunkSize = 75 * 1024 // 6 chunks -> 5 drops > maxRetries(4)
        val payload = ByteArray(totalSize) { (it % 241).toByte() }
        val requestCount = AtomicInteger(0)

        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        var rangeStart = 0
                        var hasRange = false
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                hasRange = true
                                rangeStart = Regex("""bytes=(\d+)-""").find(line)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                            }
                        }
                        requestCount.incrementAndGet()
                        val endExclusive = (rangeStart + chunkSize).coerceAtMost(totalSize)
                        val sendLen = endExclusive - rangeStart
                        val out = sock.getOutputStream()
                        val headers = if (!hasRange) {
                            "HTTP/1.1 200 OK\r\nContent-Type: video/mp4\r\nContent-Length: $totalSize\r\nConnection: close\r\n\r\n"
                        } else {
                            "HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\n" +
                                "Content-Range: bytes $rangeStart-${totalSize - 1}/$totalSize\r\n" +
                                "Content-Length: ${totalSize - rangeStart}\r\nConnection: close\r\n\r\n"
                        }
                        out.write(headers.toByteArray(Charsets.US_ASCII))
                        out.write(payload, rangeStart, sendLen)
                        out.flush()
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val result = runDownload(
                DownloadItem(
                    id = "forward_progress_reset_test",
                    mediaId = "m_fp",
                    title = "Forward Progress",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = totalSize.toLong(),
                    state = DownloadState.DOWNLOADING
                ),
                timeoutSeconds = 25
            )
            assertNull("Download should survive >4 drops with forward progress: ${result.error}", result.error)
            assertEquals(totalSize.toLong(), result.completedBytes)
            assertTrue("Expected 6 chunked requests, got ${requestCount.get()}", requestCount.get() >= 6)
            assertArrayEquals(payload, File(result.completedPath!!).readBytes())
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun downloadDirectFile_preservesPartFileOnSingleMalformedContentRange() {
        val totalSize = 200 * 1024
        val existingSize = 128 * 1024
        val payload = ByteArray(totalSize) { (it % 211).toByte() }
        File(downloadDir, "malformed_once_test.part").writeBytes(payload.copyOfRange(0, existingSize))

        val attempt = AtomicInteger(0)
        val seenRanges = CopyOnWriteArrayList<String>()

        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeHeader = line.substringAfter(':').trim()
                            }
                        }
                        val out = sock.getOutputStream()
                        // Handle isHlsStream()'s initial sniff probe without disturbing resume tracking.
                        if (rangeHeader == "bytes=0-511") {
                            val probeEnd = 511.coerceAtMost(totalSize - 1)
                            writeHttpBytes(
                                out,
                                206,
                                "video/mp4",
                                payload.copyOfRange(0, probeEnd + 1),
                                listOf("Content-Range: bytes 0-$probeEnd/$totalSize")
                            )
                            return@use
                        }
                        seenRanges.add(rangeHeader ?: "<none>")
                        if (attempt.incrementAndGet() == 1) {
                            writeHttpBytes(
                                out,
                                206,
                                "video/mp4",
                                ByteArray(0),
                                listOf("Content-Range: bytes invalid")
                            )
                        } else if (rangeHeader == "bytes=$existingSize-") {
                            writeHttpBytes(
                                out,
                                206,
                                "video/mp4",
                                payload.copyOfRange(existingSize, totalSize),
                                listOf("Content-Range: bytes $existingSize-${totalSize - 1}/$totalSize")
                            )
                        } else {
                            writeHttpBytes(out, 200, "video/mp4", payload)
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val result = runDownload(
                DownloadItem(
                    id = "malformed_once_test",
                    mediaId = "m_mo",
                    title = "Malformed Once",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = totalSize.toLong(),
                    state = DownloadState.DOWNLOADING
                ),
                timeoutSeconds = 15
            )
            assertNull("Retry after single malformed Content-Range must succeed: ${result.error}", result.error)
            assertEquals(listOf("bytes=$existingSize-", "bytes=$existingSize-"), seenRanges)
            assertEquals(totalSize.toLong(), result.completedBytes)
            assertArrayEquals(payload, File(result.completedPath!!).readBytes())
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    private data class DownloadOutcome(
        val completedPath: String?,
        val completedBytes: Long,
        val error: String?
    )

    private fun runDownload(item: DownloadItem, timeoutSeconds: Long = 15): DownloadOutcome {
        val latch = CountDownLatch(1)
        var completedPath: String? = null
        var completedBytes = -1L
        var capturedError: String? = null

        engine.startOrResumeDownload(
            item = item,
            onProgress = { _, _, _, _ -> },
            onCompleted = { path, total ->
                completedPath = path
                completedBytes = total
                latch.countDown()
            },
            onError = { err ->
                capturedError = err
                latch.countDown()
            }
        )

        assertTrue("Download timed out for ${item.id}", latch.await(timeoutSeconds, TimeUnit.SECONDS))
        return DownloadOutcome(completedPath, completedBytes, capturedError)
    }

    private fun writeHttpBytes(
        out: java.io.OutputStream,
        code: Int,
        contentType: String,
        body: ByteArray,
        extraHeaders: List<String> = emptyList()
    ) {
        val reason = when (code) {
            200 -> "OK"
            206 -> "Partial Content"
            403 -> "Forbidden"
            404 -> "Not Found"
            else -> "Status"
        }
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            extraHeaders.forEach { append("$it\r\n") }
            append("Content-Length: ${body.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }
}
