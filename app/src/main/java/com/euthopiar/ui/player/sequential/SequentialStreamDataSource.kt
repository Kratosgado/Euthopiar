package com.euthopiar.ui.player.sequential

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import okhttp3.Response
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException

@UnstableApi
class SequentialStreamDataSource(
    private val session: SequentialStreamSession,
    listener: androidx.media3.datasource.TransferListener? = null
) : BaseDataSource(/* isNetwork = */ true) {

    init {
        listener?.let { addTransferListener(it) }
    }

    private var uri: Uri? = null
    private var readPosition: Long = 0L
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var opened = false

    private var useRangeRequest: Boolean = false
    private var rangeResponse: Response? = null
    private var rangeInputStream: InputStream? = null

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        this.uri = dataSpec.uri

        val targetOffset = dataSpec.position
        val isAvailableInSession = (targetOffset == 0L) || session.isOffsetBuffered(targetOffset)

        if (isAvailableInSession) {
            useRangeRequest = false
            cleanupRangeStream()
            try {
                this.readPosition = session.awaitOffsetOrCluster(targetOffset)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Interrupted while bridging sequential seek")
            }

            val totalLen = session.totalContentLength
            this.bytesRemaining = when {
                dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
                totalLen != -1L -> (totalLen - readPosition).coerceAtLeast(0L)
                else -> C.LENGTH_UNSET.toLong()
            }
        } else {
            // Offset is outside local sequential buffer (e.g. EOF Cues fetch, forward scrubbing,
            // or evicted backward seek). Clear any queued cluster-wait target before taking the
            // Range branch so download backpressure and eviction anchors stay healthy.
            session.clearPendingSeekTarget()
            // Hit the pinned CDN URL directly with HTTP Range and
            // auto-evict + re-resolve the original gateway URL if the pin is stale.
            val rangeOpened = tryOpenRangeStream(targetOffset, dataSpec.length)

            if (!rangeOpened) {
                if (session.isOffsetEvicted(targetOffset)) {
                    throw EvictedOffsetException(targetOffset, session.evictionFloorOffset)
                }
                // Server doesn't support Range requests; fallback to sequential session await
                useRangeRequest = false
                cleanupRangeStream()
                try {
                    this.readPosition = session.awaitOffsetOrCluster(targetOffset)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw InterruptedIOException("Interrupted while bridging sequential seek")
                }

                val totalLen = session.totalContentLength
                this.bytesRemaining = when {
                    dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
                    totalLen != -1L -> (totalLen - readPosition).coerceAtLeast(0L)
                    else -> C.LENGTH_UNSET.toLong()
                }
            }
        }

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val toRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
            length
        } else {
            minOf(length.toLong(), bytesRemaining).toInt()
        }

        val bytesRead = if (useRangeRequest) {
            val stream = rangeInputStream ?: return C.RESULT_END_OF_INPUT
            try {
                val read = stream.read(buffer, offset, toRead)
                if (read == -1) C.RESULT_END_OF_INPUT else read
            } catch (e: InterruptedIOException) {
                Thread.currentThread().interrupt()
                throw e
            } catch (e: IOException) {
                throw e
            }
        } else {
            try {
                session.readAt(readPosition, buffer, offset, toRead)
            } catch (evicted: EvictedOffsetException) {
                val totalLen = session.totalContentLength
                if (totalLen in 1L..readPosition) return C.RESULT_END_OF_INPUT
                if (!tryOpenRangeStream(readPosition, bytesRemaining)) {
                    throw evicted
                }
                val stream = rangeInputStream ?: return C.RESULT_END_OF_INPUT
                val upgradedToRead = if (bytesRemaining == C.LENGTH_UNSET.toLong()) {
                    length
                } else {
                    minOf(length.toLong(), bytesRemaining).toInt()
                }
                val read = stream.read(buffer, offset, upgradedToRead)
                if (read == -1) C.RESULT_END_OF_INPUT else read
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Read interrupted")
            }
        }

        if (bytesRead == -1 || bytesRead == C.RESULT_END_OF_INPUT) return C.RESULT_END_OF_INPUT

        readPosition += bytesRead
        if (bytesRemaining != C.LENGTH_UNSET.toLong()) {
            bytesRemaining -= bytesRead
        }
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        cleanupRangeStream()
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    private fun tryOpenRangeStream(targetOffset: Long, requestedLength: Long): Boolean {
        cleanupRangeStream()
        val result = session.openRangeResponse(targetOffset, requestedLength)
        if (result is RangeOpenResult.Opened) {
            val body = result.response.body
            if (body == null) {
                result.response.close()
                return false
            }
            session.clearPendingSeekTarget()
            this.rangeResponse = result.response
            this.rangeInputStream = body.byteStream()
            this.readPosition = targetOffset
            val cl = body.contentLength()
            this.bytesRemaining = when {
                requestedLength != C.LENGTH_UNSET.toLong() && cl >= 0L -> minOf(requestedLength, cl)
                requestedLength != C.LENGTH_UNSET.toLong() -> requestedLength
                cl >= 0L -> cl
                else -> C.LENGTH_UNSET.toLong()
            }
            this.useRangeRequest = true
            return true
        }
        return false
    }

    private fun cleanupRangeStream() {
        try { rangeInputStream?.close() } catch (_: Throwable) {}
        try { rangeResponse?.close() } catch (_: Throwable) {}
        rangeInputStream = null
        rangeResponse = null
        useRangeRequest = false
    }

    class Factory(
        private val session: SequentialStreamSession,
        private val listener: androidx.media3.datasource.TransferListener? = null
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = SequentialStreamDataSource(session, listener)
    }
}
