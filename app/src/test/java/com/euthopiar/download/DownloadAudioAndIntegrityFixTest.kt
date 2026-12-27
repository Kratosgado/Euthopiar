package com.euthopiar.download

import android.app.Notification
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
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadAudioAndIntegrityFixTest {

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
    fun normalizeDownloadedHlsPlaylistToVod_leavesMasterPlaylistUntouched() {
        val master = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="English",DEFAULT=YES,AUTOSELECT=YES,URI="audio_0/index.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,AUDIO="aud"
            video.m3u8
        """.trimIndent() + "\n"

        val result = DownloadEngine.normalizeDownloadedHlsPlaylistToVod(master)
        assertEquals(master, result)
        assertFalse(result.contains("#EXT-X-PLAYLIST-TYPE:VOD"))
        assertFalse(result.contains("#EXT-X-ENDLIST"))
    }

    @Test
    fun normalizeDownloadedHlsPlaylistToVod_stripsNegativeStartFromMasterWithoutAddingVodOrEndlist() {
        val masterWithNegStart = """
            #EXTM3U
            #EXT-X-START:TIME-OFFSET=-10.0
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720
            video.m3u8
        """.trimIndent() + "\n"

        val result = DownloadEngine.normalizeDownloadedHlsPlaylistToVod(masterWithNegStart)
        assertFalse(result.contains("#EXT-X-START"))
        assertFalse(result.contains("#EXT-X-PLAYLIST-TYPE:VOD"))
        assertFalse(result.contains("#EXT-X-ENDLIST"))
        assertTrue(result.contains("#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720"))
    }

    @Test
    fun parseContentRange_parsesStartEndTotalAndUnsatisfied() {
        val full = DownloadEngine.parseContentRange("bytes 100-199/500")
        assertNotNull(full)
        assertEquals(100L, full?.start)
        assertEquals(199L, full?.end)
        assertEquals(500L, full?.total)

        val unknown = DownloadEngine.parseContentRange("bytes 0-99/*")
        assertNotNull(unknown)
        assertEquals(0L, unknown?.start)
        assertEquals(99L, unknown?.end)
        assertEquals(0L, unknown?.total)

        val unsatisfied = DownloadEngine.parseContentRange("bytes */200000")
        assertNotNull(unsatisfied)
        assertNull(unsatisfied?.start)
        assertEquals(200000L, unsatisfied?.total)

        assertNull(DownloadEngine.parseContentRange("invalid"))
    }

    @Test
    fun downloadHlsMasterPlaylistWithDemuxedAudio_downloadsVideoAudioInitMapsKeysAndByteRanges() {
        val init0Bytes = "INIT0_DATA".toByteArray()
        val init1Bytes = "INIT1_DATA".toByteArray()
        val keyBytes = ByteArray(16) { (it + 1).toByte() }
        val combinedVideo = "0123456789ABCDEFGH".toByteArray() // seg0: 0..9 (10B), seg1: 10..17 (8B)
        val audioEnBytes = "ENGLISH_AUDIO_SEG".toByteArray()
        val audioEsBytes = "SPANISH_AUDIO_SEG".toByteArray()
        val seenRangeHeaders = CopyOnWriteArrayList<String>()

        val masterPlaylist = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-INDEPENDENT-SEGMENTS
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="English",LANGUAGE="en",CHANNELS="2",DEFAULT=YES,AUTOSELECT=YES,URI="audio/en.m3u8"
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Spanish",LANGUAGE="es",CHANNELS="2",DEFAULT=NO,AUTOSELECT=NO,URI="audio/es.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=800x450,AUDIO="aud"
            video/low.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2",AUDIO="aud"
            video/1080.m3u8
        """.trimIndent()

        val videoPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXT-X-KEY:METHOD=AES-128,KEYFORMAT="k1",URI="k1",IV=0x00000000000000000000000000000001
            #EXT-X-MAP:URI="init0.mp4"
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:10@0
            combined.m4s
            #EXT-X-DISCONTINUITY
            #EXT-X-MAP:URI="init1.mp4"
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:8
            combined.m4s
            #EXT-X-ENDLIST
        """.trimIndent()

        val audioEnPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.0,
            en_0.aac
            #EXT-X-ENDLIST
        """.trimIndent()

        val audioEsPlaylist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.0,
            es_0.aac
            #EXT-X-ENDLIST
        """.trimIndent()

        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val requestedPaths = CopyOnWriteArrayList<String>()
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        requestedPaths.add(path)
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeHeader = line.substringAfter(':').trim()
                                seenRangeHeaders.add(rangeHeader)
                            }
                        }

                        val out = sock.getOutputStream()
                        when (path) {
                            "/master.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", masterPlaylist.toByteArray())
                            "/video/1080.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", videoPlaylist.toByteArray())
                            "/video/k1" -> writeHttpBytes(out, 200, "application/octet-stream", keyBytes)
                            "/video/init0.mp4" -> writeHttpBytes(out, 200, "video/mp4", init0Bytes)
                            "/video/init1.mp4" -> writeHttpBytes(out, 200, "video/mp4", init1Bytes)
                            "/video/combined.m4s" -> {
                                val match = rangeHeader?.let { Regex("""bytes=(\d+)-(\d+)""").find(it) }
                                if (match != null) {
                                    val start = match.groupValues[1].toInt()
                                    val end = match.groupValues[2].toInt().coerceAtMost(combinedVideo.lastIndex)
                                    val slice = combinedVideo.copyOfRange(start, end + 1)
                                    writeHttpBytes(
                                        out,
                                        206,
                                        "video/mp4",
                                        slice,
                                        extraHeaders = listOf("Content-Range: bytes $start-$end/${combinedVideo.size}")
                                    )
                                } else {
                                    writeHttpBytes(out, 200, "video/mp4", combinedVideo)
                                }
                            }
                            "/audio/en.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", audioEnPlaylist.toByteArray())
                            "/audio/en_0.aac" -> writeHttpBytes(out, 200, "audio/aac", audioEnBytes)
                            "/audio/es.m3u8" -> writeHttpBytes(out, 200, "application/vnd.apple.mpegurl", audioEsPlaylist.toByteArray())
                            "/audio/es_0.aac" -> writeHttpBytes(out, 200, "audio/aac", audioEsBytes)
                            else -> writeHttpBytes(out, 404, "text/plain", "not found".toByteArray())
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val item = DownloadItem(
                id = "hls_audio_test",
                mediaId = "hls_media_1",
                title = "Multi Audio Test",
                streamUrl = "http://127.0.0.1:${server.localPort}/master.m3u8",
                qualityLabel = "1080p",
                isM3u8 = true,
                state = DownloadState.DOWNLOADING
            )
            val result = runDownload(item)
            assertNull("HLS download should succeed: ${result.error}", result.error)
            assertNotNull(result.completedPath)

            // Exact height matching must skip 800x450 and select 1920x1080
            assertTrue("Expected 1080p variant", requestedPaths.contains("/video/1080.m3u8"))
            assertFalse("Must not mis-match 800x450 as 1080p", requestedPaths.contains("/video/low.m3u8"))

            val itemDir = File(downloadDir, "hls_audio_test")
            val masterFile = File(itemDir, "index.m3u8")
            val videoFile = File(itemDir, "video.m3u8")
            val audio0File = File(itemDir, "audio_0/index.m3u8")
            val audio1File = File(itemDir, "audio_1/index.m3u8")

            assertTrue(masterFile.exists())
            assertTrue(videoFile.exists())
            assertTrue(audio0File.exists())
            assertTrue(audio1File.exists())

            val masterText = masterFile.readText()
            assertTrue(masterText.contains("#EXT-X-STREAM-INF:"))
            assertTrue(masterText.contains("video.m3u8"))
            assertTrue(masterText.contains("""URI="audio_0/index.m3u8""""))
            assertTrue(masterText.contains("""URI="audio_1/index.m3u8""""))
            assertTrue(masterText.contains("DEFAULT=YES,AUTOSELECT=YES"))
            assertFalse("Master playlist must not have VOD tag", masterText.contains("#EXT-X-PLAYLIST-TYPE:VOD"))
            assertFalse("Master playlist must not have ENDLIST tag", masterText.contains("#EXT-X-ENDLIST"))

            val videoText = videoFile.readText()
            assertTrue(videoText.contains("#EXT-X-PLAYLIST-TYPE:VOD"))
            assertTrue(videoText.contains("#EXT-X-ENDLIST"))
            assertTrue("Regex group replacement must preserve KEYFORMAT", videoText.contains("""KEYFORMAT="k1",URI="key_0.bin""""))
            assertTrue(videoText.contains("""URI="init_0.mp4""""))
            assertTrue(videoText.contains("""URI="init_1.mp4""""))
            assertFalse("Local standalone segments must not retain #EXT-X-BYTERANGE", videoText.contains("#EXT-X-BYTERANGE"))

            assertArrayEquals(keyBytes, File(itemDir, "key_0.bin").readBytes())
            assertArrayEquals(init0Bytes, File(itemDir, "init_0.mp4").readBytes())
            assertArrayEquals(init1Bytes, File(itemDir, "init_1.mp4").readBytes())
            assertArrayEquals(combinedVideo.copyOfRange(0, 10), File(itemDir, "seg_00000.m4s").readBytes())
            assertArrayEquals(combinedVideo.copyOfRange(10, 18), File(itemDir, "seg_00001.m4s").readBytes())
            assertTrue(seenRangeHeaders.contains("bytes=0-9"))
            assertTrue(seenRangeHeaders.contains("bytes=10-17"))

            assertArrayEquals(audioEnBytes, File(itemDir, "audio_0/seg_00000.aac").readBytes())
            assertArrayEquals(audioEsBytes, File(itemDir, "audio_1/seg_00000.aac").readBytes())
            assertTrue(audio0File.readText().contains("#EXT-X-ENDLIST"))
            assertTrue(audio1File.readText().contains("#EXT-X-ENDLIST"))
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun downloadHlsStream_failsLoudlyWhenInitMapMissing() {
        val playlist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:4
            #EXT-X-MAP:URI="missing_init.mp4"
            #EXTINF:4.0,
            seg0.m4s
            #EXT-X-ENDLIST
        """.trimIndent()

        val server = startSimpleServer { path, _ ->
            when (path) {
                "/stream.m3u8" -> HttpReply(200, "application/vnd.apple.mpegurl", playlist.toByteArray())
                "/seg0.m4s" -> HttpReply(200, "video/mp4", "SEG".toByteArray())
                else -> HttpReply(404, "text/plain", "missing".toByteArray())
            }
        }
        try {
            val result = runDownload(
                DownloadItem(
                    id = "hls_missing_init",
                    mediaId = "m1",
                    title = "Missing Init",
                    streamUrl = "http://127.0.0.1:${server.localPort}/stream.m3u8",
                    isM3u8 = true,
                    state = DownloadState.DOWNLOADING
                )
            )
            assertNull("Must not complete when init map is missing", result.completedPath)
            assertNotNull("Must report error when init map is missing", result.error)
            assertTrue(result.error!!.contains("init map", ignoreCase = true))
        } finally {
            server.close()
        }
    }

    @Test
    fun downloadHlsStream_failsLoudlyWhenEncryptionKeyMissing() {
        val playlist = """
            #EXTM3U
            #EXT-X-TARGETDURATION:4
            #EXT-X-KEY:METHOD=AES-128,URI="missing.key"
            #EXTINF:4.0,
            seg0.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val server = startSimpleServer { path, _ ->
            when (path) {
                "/enc.m3u8" -> HttpReply(200, "application/vnd.apple.mpegurl", playlist.toByteArray())
                "/seg0.ts" -> HttpReply(200, "video/mp2t", "SEG".toByteArray())
                else -> HttpReply(404, "text/plain", "missing".toByteArray())
            }
        }
        try {
            val result = runDownload(
                DownloadItem(
                    id = "hls_missing_key",
                    mediaId = "m2",
                    title = "Missing Key",
                    streamUrl = "http://127.0.0.1:${server.localPort}/enc.m3u8",
                    isM3u8 = true,
                    state = DownloadState.DOWNLOADING
                )
            )
            assertNull("Must not complete when encryption key is missing", result.completedPath)
            assertNotNull("Must report error when encryption key is missing", result.error)
            assertTrue(result.error!!.contains("encryption key", ignoreCase = true))
        } finally {
            server.close()
        }
    }

    @Test
    fun downloadDirectFile_rejects98PercentTruncatedEof() {
        val declaredTotal = 200_000
        val truncatedSize = 196_000 // exactly 98%
        val payload = ByteArray(truncatedSize) { (it % 127).toByte() }

        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        var rangeStart: Int? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeStart = Regex("""bytes=(\d+)-""").find(line)?.groupValues?.get(1)?.toIntOrNull()
                            }
                        }
                        val out = sock.getOutputStream()
                        if (rangeStart == null) {
                            val headers = "HTTP/1.1 200 OK\r\nContent-Type: video/mp4\r\nContent-Length: $declaredTotal\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload)
                            out.flush()
                        } else {
                            // Claim remaining 4000 bytes exist, then immediately close at 98%
                            val remaining = declaredTotal - rangeStart
                            val headers = "HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\n" +
                                "Content-Range: bytes $rangeStart-${declaredTotal - 1}/$declaredTotal\r\n" +
                                "Content-Length: $remaining\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.flush()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val result = runDownload(
                DownloadItem(
                    id = "trunc_98_test",
                    mediaId = "m_98",
                    title = "Truncated 98",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = declaredTotal.toLong(),
                    state = DownloadState.DOWNLOADING
                ),
                timeoutSeconds = 25
            )
            assertNull("98% truncated file must NOT be marked complete", result.completedPath)
            assertNotNull("98% truncated file must report error", result.error)
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun downloadDirectFile_rejectsHttp416At95Percent() {
        val totalSize = 200_000
        val partialSize = 190_000 // exactly 95%
        File(downloadDir, "trunc_416_95.part").writeBytes(ByteArray(partialSize) { 1 })

        val server = startSimpleServer { _, _ ->
            HttpReply(
                code = 416,
                contentType = "text/plain",
                body = ByteArray(0),
                extraHeaders = listOf("Content-Range: bytes */$totalSize")
            )
        }
        try {
            val result = runDownload(
                DownloadItem(
                    id = "trunc_416_95",
                    mediaId = "m_95",
                    title = "Truncated 95",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = totalSize.toLong(),
                    state = DownloadState.DOWNLOADING
                )
            )
            assertNull("HTTP 416 at 95% must NOT be marked complete", result.completedPath)
            assertNotNull("HTTP 416 at 95% must report error", result.error)
            assertTrue(result.error!!.contains("416"))
        } finally {
            server.close()
        }
    }

    @Test
    fun downloadDirectFile_rejectsMisalignedContentRangeStart() {
        val totalSize = 200_000
        val existingSize = 128_000
        File(downloadDir, "bad_range_test.part").writeBytes(ByteArray(existingSize) { 7 })

        val server = startSimpleServer { _, _ ->
            HttpReply(
                code = 206,
                contentType = "video/mp4",
                body = ByteArray(totalSize - 65_536) { 9 },
                extraHeaders = listOf("Content-Range: bytes 65536-${totalSize - 1}/$totalSize")
            )
        }
        try {
            val result = runDownload(
                DownloadItem(
                    id = "bad_range_test",
                    mediaId = "m_bad_range",
                    title = "Bad Range",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = totalSize.toLong(),
                    state = DownloadState.DOWNLOADING
                ),
                timeoutSeconds = 25
            )
            assertNull("Misaligned Content-Range must NOT complete or corrupt partFile", result.completedPath)
            assertNotNull(result.error)
            assertTrue(result.error!!.contains("Content-Range", ignoreCase = true))
        } finally {
            server.close()
        }
    }

    @Test
    fun downloadDirectFile_ignoresShrinkingWrappedContentLengthOnRetry() {
        val totalSize = 256_000
        val splitPoint = 128_000
        val payload = ByteArray(totalSize) { (it % 233).toByte() }

        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        var rangeStart: Int? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeStart = Regex("""bytes=(\d+)-""").find(line)?.groupValues?.get(1)?.toIntOrNull()
                            }
                        }
                        val out = sock.getOutputStream()
                        if (rangeStart == null) {
                            val headers = "HTTP/1.1 200 OK\r\nContent-Type: video/mp4\r\nContent-Length: $totalSize\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload, 0, splitPoint)
                            out.flush()
                        } else {
                            // Bogus smaller total in Content-Range (< existingBytes)
                            val remaining = totalSize - rangeStart
                            val headers = "HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\n" +
                                "Content-Range: bytes $rangeStart-${totalSize - 1}/100000\r\n" +
                                "Content-Length: $remaining\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload, rangeStart, remaining)
                            out.flush()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val result = runDownload(
                DownloadItem(
                    id = "wrapped_len_test",
                    mediaId = "m_wrap",
                    title = "Wrapped Len",
                    streamUrl = "http://127.0.0.1:${server.localPort}/movie.mp4",
                    totalBytes = totalSize.toLong(),
                    state = DownloadState.DOWNLOADING
                )
            )
            assertNull("Retry with smaller bogus total should still finish cleanly: ${result.error}", result.error)
            assertEquals(totalSize.toLong(), result.completedBytes)
            assertArrayEquals(payload, File(result.completedPath!!).readBytes())
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun notificationBuild_clampsProgressTo0Through100() {
        val low = EuthopiarDownloadService.buildNotification(context, "T", "S", progress = -25, indeterminate = false)
        val mid = EuthopiarDownloadService.buildNotification(context, "T", "S", progress = 73, indeterminate = false)
        val high150 = EuthopiarDownloadService.buildNotification(context, "T", "S", progress = 150, indeterminate = false)
        val high190 = EuthopiarDownloadService.buildNotification(context, "T", "S", progress = 190, indeterminate = false)

        assertEquals(0, low.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(73, mid.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(100, high150.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(100, high190.extras.getInt(Notification.EXTRA_PROGRESS))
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

    private data class HttpReply(
        val code: Int,
        val contentType: String,
        val body: ByteArray,
        val extraHeaders: List<String> = emptyList()
    )

    private fun startSimpleServer(handler: (path: String, rangeHeader: String?) -> HttpReply): ServerSocket {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        var rangeHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                rangeHeader = line.substringAfter(':').trim()
                            }
                        }
                        val reply = handler(path, rangeHeader)
                        writeHttpBytes(sock.getOutputStream(), reply.code, reply.contentType, reply.body, reply.extraHeaders)
                    }
                }
            } catch (_: Exception) {}
        }
        return server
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
            404 -> "Not Found"
            416 -> "Range Not Satisfiable"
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
        if (body.isNotEmpty()) {
            out.write(body)
        }
        out.flush()
    }
}
