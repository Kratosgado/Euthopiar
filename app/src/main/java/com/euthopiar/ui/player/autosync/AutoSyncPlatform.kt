package com.euthopiar.ui.player.autosync

import kotlin.time.TimeSource
import com.euthopiar.core.network.PlayerPlaybackNetworking
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/*
 * The few platform services AutoSync needs. Everything else in the AutoSync engine is shared,
 * so Android, iOS and desktop run the same analysis.
 */

private val autoSyncClockOrigin = TimeSource.Monotonic.markNow()

/** Monotonic milliseconds, the shared stand-in for Android's SystemClock.elapsedRealtime(). */
internal fun autoSyncElapsedRealtimeMs(): Long = autoSyncClockOrigin.elapsedNow().inWholeMilliseconds

/** Monotonic nanoseconds, the shared stand-in for System.nanoTime(). */
internal fun autoSyncNanoTime(): Long = autoSyncClockOrigin.elapsedNow().inWholeNanoseconds

/**
 * Track selection and role flags, with the same values as Media3's `C` constants so flags read
 * from Media3 formats and from container indexes compare equally.
 */
internal object AutoSyncTrackFlags {
    const val SELECTION_FLAG_DEFAULT = 1
    const val SELECTION_FLAG_FORCED = 2
    const val ROLE_FLAG_COMMENTARY = 8
    const val ROLE_FLAG_SUBTITLE = 128
    const val ROLE_FLAG_DESCRIBES_VIDEO = 512
    const val ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND = 1024
    const val ROLE_FLAG_TRANSCRIBES_DIALOG = 4096
}

/** Small access-ordered LRU map. Not thread-safe: callers hold their own lock. */
internal class AutoSyncLruCache<K, V>(private val maxEntries: Int) {
    private val map = LinkedHashMap<K, V>()

    operator fun get(key: K): V? {
        val value = map.remove(key) ?: return null
        map[key] = value
        return value
    }

    operator fun set(key: K, value: V) {
        map.remove(key)
        map[key] = value
        while (map.size > maxEntries) {
            map.remove(map.keys.first())
        }
    }

    fun remove(key: K): V? = map.remove(key)

    fun clear() {
        map.clear()
    }
}

/** `MutableMap.putIfAbsent` for common code: returns the previous value, or null after inserting. */
internal fun <K, V> MutableMap<K, V>.autoSyncPutIfAbsent(key: K, value: V): V? {
    val existing = this[key]
    if (existing == null) this[key] = value
    return existing
}

/** Which HTTP client a request uses; Android keeps a dedicated client for container indexes. */
internal enum class AutoSyncHttpClientKind {
    /** Range requests into the video container: short timeouts, follows redirects. */
    CONTAINER_INDEX,

    /** Subtitle file downloads: Nuvio's shared addon client. */
    SUBTITLE,
}

/** Streaming response body. [read] returns the number of bytes read, or -1 at the end. */
internal interface AutoSyncHttpBody {
    suspend fun read(buffer: ByteArray, offset: Int, length: Int): Int
}

internal class AutoSyncHttpResponse(
    val status: Int,
    val statusText: String,
    val finalUrl: String,
    /** Header names in lower case; repeated headers joined with ",". */
    val headers: Map<String, String>,
    val body: AutoSyncHttpBody,
) {
    fun header(name: String): String? = headers[name.lowercase()]
}

private val containerIndexHttpClient: OkHttpClient by lazy {
    PlayerPlaybackNetworking.playbackHttpClient.newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
}

internal suspend fun <T> autoSyncHttpGet(
    url: String,
    headers: Map<String, String>,
    kind: AutoSyncHttpClientKind,
    timeoutMs: Long?,
    block: suspend (AutoSyncHttpResponse) -> T,
): T {
    val requestBuilder = Request.Builder().url(url).get()
    headers.forEach { (name, value) -> requestBuilder.header(name, value) }

    val client = when (kind) {
        AutoSyncHttpClientKind.CONTAINER_INDEX -> containerIndexHttpClient
        AutoSyncHttpClientKind.SUBTITLE -> PlayerPlaybackNetworking.playbackHttpClient
    }
    val call = client.newCall(requestBuilder.build())
    if (timeoutMs != null) call.timeout().timeout(timeoutMs, TimeUnit.MILLISECONDS)

    // OkHttp's async API lets coroutine cancellation interrupt DNS/connect/headers immediately
    // instead of waiting for a blocking execute() to return.
    val response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(cancellationIfCanceled(call, e)))
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.success(response))
                    } else {
                        response.close()
                    }
                }
            },
        )
    }

    // Cancelling the caller while the body is read cancels the call, which aborts the read.
    val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
        if (cause != null) call.cancel()
    }
    return try {
        response.use { current ->
            val stream: InputStream? = current.body?.byteStream()
            val wrapped = AutoSyncHttpResponse(
                status = current.code,
                statusText = current.message,
                finalUrl = current.request.url.toString(),
                headers = current.headers
                    .toMultimap()
                    .mapValues { (_, values) -> values.joinToString(",") }
                    .mapKeys { (name, _) -> name.lowercase() },
                body = object : AutoSyncHttpBody {
                    override suspend fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                        stream?.read(buffer, offset, length) ?: -1
                },
            )
            withContext(Dispatchers.IO) { block(wrapped) }
        }
    } catch (error: IOException) {
        throw cancellationIfCanceled(call, error)
    } finally {
        cancelHandle.dispose()
    }
}

private fun cancellationIfCanceled(call: Call, error: Throwable): Throwable =
    if (call.isCanceled() && error !is CancellationException) {
        CancellationException("Cancelled AutoSync HTTP request").also { it.initCause(error) }
    } else {
        error
    }

internal fun autoSyncIsCharsetSupported(charsetName: String): Boolean =
    try {
        Charset.isSupported(charsetName)
    } catch (_: Exception) {
        false
    }

internal fun autoSyncDecodeBytes(
    bytes: ByteArray,
    offset: Int,
    length: Int,
    charsetName: String,
    strict: Boolean,
): String? {
    val charset = try {
        Charset.forName(charsetName)
    } catch (_: Exception) {
        return null
    }
    if (!strict) return String(bytes, offset, length, charset)
    return try {
        charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, length))
            .toString()
    } catch (_: Exception) {
        null
    }
}
