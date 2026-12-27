package com.euthopiar.ui.player.sequential

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.test.core.app.ApplicationProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@UnstableApi
class SequentialStreamDataSourceEvictionAccountingTest {

    @Test
    fun evictedOffsetRecovery_updatesPositionRemainingAndTransferListenerExactlyOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val url = "https://gw.example.com/evict-accounting.mkv"
        val chunkSize = SequentialStreamSession.CHUNK_SIZE
        val tailOfChunk0 = "0123".toByteArray()
        val evictedBytes = "ABCDEFGH".toByteArray()
        val totalLen = chunkSize + 64L

        val requestedRangeStarts = CopyOnWriteArrayList<Long>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val rangeHeader = req.header("Range").orEmpty()
                if (rangeHeader == "bytes=0-") {
                    return@addInterceptor Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(206)
                        .message("Partial Content")
                        .header("Accept-Ranges", "bytes")
                        .header("Content-Range", "bytes 0-0/$totalLen")
                        .body(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
                val start = rangeHeader.removePrefix("bytes=").substringBefore('-').toLong()
                requestedRangeStarts.add(start)
                val end = (start + evictedBytes.size - 1L).coerceAtMost(totalLen - 1L)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(206)
                    .message("Partial Content")
                    .header("Accept-Ranges", "bytes")
                    .header("Content-Range", "bytes $start-$end/$totalLen")
                    .body(evictedBytes.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
            }
            .build()

        val transferredChunks = mutableListOf<Int>()
        val listener = object : TransferListener {
            override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
            override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
            override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
                transferredChunks.add(bytesTransferred)
            }
            override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}
        }

        val session = SequentialStreamSession(context, url, emptyMap(), client)
        try {
            session.writeTestChunk(chunkSize - 4L, tailOfChunk0)
            session.writeTestChunk(chunkSize, evictedBytes)
            session.markChunkEvictedForTesting(chunkSize)

            val ds = SequentialStreamDataSource(session, listener)
            // Bounded DataSpec: 4 bytes from chunk 0 + 8 bytes from evicted chunk 1 = 12 bytes
            assertEquals(
                12L,
                ds.open(
                    DataSpec.Builder()
                        .setUri(Uri.parse(url))
                        .setPosition(chunkSize - 4L)
                        .setLength(12L)
                        .build()
                )
            )

            val part0 = ByteArray(4)
            assertEquals(4, ds.read(part0, 0, 4))
            assertArrayEquals(tailOfChunk0, part0)

            // First read after EvictedOffsetException reads 3 bytes (must advance readPosition by 3 and decrement remaining from 8 to 5)
            val part1 = ByteArray(3)
            assertEquals(3, ds.read(part1, 0, 3))
            assertArrayEquals("ABC".toByteArray(), part1)

            // Next read asks for up to 10 bytes, must be clamped to remaining 5 bytes ("DEFGH")
            val part2 = ByteArray(10)
            assertEquals(5, ds.read(part2, 0, 10))
            assertArrayEquals("DEFGH".toByteArray(), part2.copyOf(5))

            // Bounded DataSpec is exhausted; next read must return RESULT_END_OF_INPUT
            assertEquals(C.RESULT_END_OF_INPUT, ds.read(ByteArray(4), 0, 4))
            ds.close()

            assertEquals(listOf(chunkSize), requestedRangeStarts)
            assertEquals(listOf(4, 3, 5), transferredChunks)
            assertEquals(12, transferredChunks.sum())
        } finally {
            session.release()
        }
    }
}
