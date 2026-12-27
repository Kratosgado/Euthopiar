package com.euthopiar.core.p2p

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class P2pLoopbackDrainTest {

    @Test
    fun parseP2pContentRange_parsesPartialOpenAndUnsatisfied() {
        val full = parseP2pContentRange("bytes 200-499/500")
        assertNotNull(full)
        assertEquals(200L, full?.start)
        assertEquals(499L, full?.end)
        assertEquals(500L, full?.total)

        val open = parseP2pContentRange("bytes 10-19/*")
        assertNotNull(open)
        assertEquals(10L, open?.start)
        assertEquals(19L, open?.end)
        assertEquals(0L, open?.total)

        val unsatisfied = parseP2pContentRange("bytes */1024")
        assertNotNull(unsatisfied)
        assertNull(unsatisfied?.start)
        assertEquals(1024L, unsatisfied?.total)
    }

    @Test
    fun drainLoopbackStream_resetsBytesReadTotalOn200OkRetry() = runBlocking {
        val payload = ByteArray(500) { (it % 100).toByte() }
        val requestIndex = AtomicInteger(0)
        val seenRanges = CopyOnWriteArrayList<String>()

        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Range:", ignoreCase = true)) {
                                seenRanges.add(line.substringAfter(':').trim())
                            }
                        }
                        val out = sock.getOutputStream()
                        val idx = requestIndex.getAndIncrement()
                        if (idx == 0) {
                            // First response declares 500 bytes, drops after 200 bytes
                            val headers = "HTTP/1.1 200 OK\r\nContent-Length: 500\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload, 0, 200)
                            out.flush()
                        } else {
                            // Retry ignores Range header and replies 200 OK with full 500 bytes
                            val headers = "HTTP/1.1 200 OK\r\nContent-Length: 500\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload)
                            out.flush()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val url = "http://127.0.0.1:${server.localPort}/file.mkv"
            val client = OkHttpClient()
            val initialResp = client.newCall(Request.Builder().url(url).build()).execute()
            val maxPercent = mutableListOf<Float>()

            val result = drainLoopbackStream(
                client = client,
                streamUrl = url,
                initialResponse = initialResp,
                existingVerifiedBytes = 0L,
                streamFileSize = 500L,
                onProgress = { _, _, pct, _ -> maxPercent.add(pct) },
                isCancelled = { false },
                retryDelayBaseMs = 0L,
            )

            assertEquals("Expected Range header on retry", listOf("bytes=200-"), seenRanges)
            assertEquals("200 OK retry must reset bytesReadTotal instead of double-counting", 500L, result.bytesReadTotal)
            assertEquals(500L, result.totalBytes)
            assertTrue("Progress must stay within 0..100", maxPercent.all { it in 0f..100f })
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun drainLoopbackStream_continuesOnValid206Retry() = runBlocking {
        val payload = ByteArray(500) { (it % 100).toByte() }
        val requestIndex = AtomicInteger(0)

        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val out = sock.getOutputStream()
                        val idx = requestIndex.getAndIncrement()
                        if (idx == 0) {
                            val headers = "HTTP/1.1 200 OK\r\nContent-Length: 500\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload, 0, 200)
                            out.flush()
                        } else {
                            val headers = "HTTP/1.1 206 Partial Content\r\nContent-Range: bytes 200-499/500\r\nContent-Length: 300\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(payload, 200, 300)
                            out.flush()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val url = "http://127.0.0.1:${server.localPort}/file.mkv"
            val client = OkHttpClient()
            val initialResp = client.newCall(Request.Builder().url(url).build()).execute()

            val result = drainLoopbackStream(
                client = client,
                streamUrl = url,
                initialResponse = initialResp,
                existingVerifiedBytes = 0L,
                streamFileSize = 500L,
                onProgress = { _, _, _, _ -> },
                isCancelled = { false },
                retryDelayBaseMs = 0L,
            )

            assertEquals(500L, result.bytesReadTotal)
            assertEquals(500L, result.totalBytes)
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun drainLoopbackStream_rejectsMismatched206ContentRangeOnRetry() = runBlocking {
        val requestIndex = AtomicInteger(0)

        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            try {
                while (!server.isClosed) {
                    val socket = try { server.accept() } catch (_: Exception) { break }
                    socket.use { sock ->
                        val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val out = sock.getOutputStream()
                        val idx = requestIndex.getAndIncrement()
                        if (idx == 0) {
                            val headers = "HTTP/1.1 200 OK\r\nContent-Length: 500\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(ByteArray(200))
                            out.flush()
                        } else {
                            // Misaligned start byte (50 instead of 200)
                            val headers = "HTTP/1.1 206 Partial Content\r\nContent-Range: bytes 50-499/500\r\nContent-Length: 450\r\nConnection: close\r\n\r\n"
                            out.write(headers.toByteArray(Charsets.US_ASCII))
                            out.write(ByteArray(450))
                            out.flush()
                        }
                    }
                }
            } catch (_: Exception) {}
        }

        try {
            val url = "http://127.0.0.1:${server.localPort}/file.mkv"
            val client = OkHttpClient()
            val initialResp = client.newCall(Request.Builder().url(url).build()).execute()

            try {
                drainLoopbackStream(
                    client = client,
                    streamUrl = url,
                    initialResponse = initialResp,
                    existingVerifiedBytes = 0L,
                    streamFileSize = 500L,
                    onProgress = { _, _, _, _ -> },
                    isCancelled = { false },
                    retryDelayBaseMs = 0L,
                )
                fail("Expected IOException for misaligned Content-Range on 206 retry")
            } catch (expected: IOException) {
                assertTrue(expected.message.orEmpty().contains("Content-Range", ignoreCase = true))
            }
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }
}
