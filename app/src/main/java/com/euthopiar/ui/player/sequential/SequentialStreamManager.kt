package com.euthopiar.ui.player.sequential

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.network.PlayerPlaybackNetworking
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@UnstableApi
object SequentialStreamManager {
    internal const val PINNED_URL_TTL_MS = 5 * 60_000L // 5 minutes TTL for signed/edge redirects
    internal const val SEQUENTIAL_READ_TIMEOUT_SECONDS = 30L

    private data class PinnedUrlEntry(
        val resolvedUrl: String,
        val pinnedAtMs: Long
    )

    @Volatile
    internal var clockMs: () -> Long = System::currentTimeMillis

    @Volatile
    private var activeSession: SequentialStreamSession? = null

    private val pinnedUrls = ConcurrentHashMap<String, PinnedUrlEntry>()

    /**
     * Builds an OkHttpClient sharing [PlayerPlaybackNetworking]'s SplitHorizonDns, ConnectionPool,
     * pre-signed URL header stripping, and UA fallback, with a 30s readTimeout tuned for sequential
     * progressive streams and Range seeks.
     */
    fun createSequentialHttpClient(cookieJar: CookieJar? = null): OkHttpClient {
        return PlayerPlaybackNetworking.createClient(cookieJar)
            .newBuilder()
            .readTimeout(SEQUENTIAL_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Returns true when an HTTP response indicates a pinned redirect target is stale, expired,
     * forbidden, out of range, or ignores Range requests and must be evicted so the original
     * gateway URL can be re-resolved.
     */
    fun shouldEvictPinnedUrlForHttpStatus(statusCode: Int, isRangeRequest: Boolean): Boolean {
        return statusCode == 403 ||
            statusCode == 404 ||
            statusCode == 410 ||
            statusCode == 416 ||
            (isRangeRequest && statusCode == 200)
    }

    /**
     * Routes progressive HTTP playback to SequentialStreamEngine strictly via
     * [com.euthopiar.ui.player.SmartStreamSelection.shouldUseSequentialEngine].
     */
    fun isSequentialStream(
        url: String,
        container: StreamContainer? = null,
        responseHeaders: Map<String, String> = emptyMap(),
        isLive: Boolean = false,
        probedSeekability: com.euthopiar.ui.player.SeekabilityStatus? = null
    ): Boolean {
        return com.euthopiar.ui.player.SmartStreamSelection.shouldUseSequentialEngine(
            url = url,
            container = container,
            responseHeaders = responseHeaders,
            probedSeekability = probedSeekability,
            isLive = isLive
        )
    }

    /**
     * Identifies known download-style non-seekable cloud hosts (e.g. Google CDN, HubCloud, workers.dev).
     * Intentionally allows R2 (`r2.cloudflarestorage.com`) and Pixeldrain when they support Range seeking.
     */
    fun isKnownSequentialCloudHost(url: String): Boolean =
        com.euthopiar.ui.player.SmartStreamSelection.isNonSeekableCloudHost(url)

    /**
     * Backward-compatible overload for callers passing (url, responseHeaders).
     */
    fun isSequentialStream(url: String, responseHeaders: Map<String, String>): Boolean =
        isSequentialStream(url, null, responseHeaders)

    /**
     * Pins the resolved redirect URL for a session/stream so subsequent requests (Range, cues, scrub)
     * hit the resolved CDN URL directly rather than repeatedly hitting the gateway redirector.
     */
    fun pinResolvedUrl(originalUrl: String, resolvedUrl: String) {
        if (originalUrl.isNotBlank() && resolvedUrl.isNotBlank() && originalUrl != resolvedUrl) {
            pinnedUrls[originalUrl] = PinnedUrlEntry(resolvedUrl, clockMs())
            val session = activeSession
            if (session != null && session.url == originalUrl) {
                session.resolvedUrl = resolvedUrl
            }
        }
    }

    fun getPinnedUrl(originalUrl: String): String? {
        val entry = pinnedUrls[originalUrl] ?: return null
        if (clockMs() - entry.pinnedAtMs >= PINNED_URL_TTL_MS) {
            pinnedUrls.remove(originalUrl, entry)
            val session = activeSession
            if (session != null && session.url == originalUrl && session.resolvedUrl == entry.resolvedUrl) {
                session.resolvedUrl = originalUrl
            }
            return null
        }
        return entry.resolvedUrl
    }

    fun evictPinnedUrl(originalUrl: String) {
        if (originalUrl.isNotBlank()) {
            clearPinnedUrls(originalUrl)
        }
    }

    fun clearPinnedUrls(streamUrl: String? = null) {
        if (streamUrl.isNullOrBlank()) {
            pinnedUrls.clear()
            activeSession?.let { it.resolvedUrl = it.url }
            return
        }
        val removed = pinnedUrls.remove(streamUrl)
        if (removed == null) {
            pinnedUrls.entries.removeIf { it.value.resolvedUrl == streamUrl }
        }
        val session = activeSession
        if (session != null && (session.url == streamUrl || session.resolvedUrl == streamUrl)) {
            session.resolvedUrl = session.url
        }
    }

    fun clearActiveSeekClamped() {
        activeSession?.clearSeekClamped()
    }

    /**
     * Proactively resolves any 301/302/307/308 redirects for an addon or progressive cloud stream URL
     * and pins the target CDN URL so ExoPlayer range requests don't hit redirect gateways repeatedly.
     */
    suspend fun preResolveAndPinUrl(
        okHttpClient: OkHttpClient,
        url: String,
        headers: Map<String, String> = emptyMap()
    ): String = withContext(Dispatchers.IO) {
        val pinned = getPinnedUrl(url)
        if (pinned != null) return@withContext pinned

        if (url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost") || url.startsWith("http://[::1]")) {
            return@withContext url
        }

        try {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-0")
            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            val req = reqBuilder.build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (shouldEvictPinnedUrlForHttpStatus(resp.code, isRangeRequest = false)) {
                    evictPinnedUrl(url)
                    return@withContext url
                }
                val redirectLoc = if (resp.isRedirect || resp.code in 300..399) {
                    resp.header("Location")?.let { loc ->
                        resp.request.url.resolve(loc)?.toString() ?: loc
                    }
                } else null

                val finalUrl = redirectLoc ?: resp.request.url.toString()
                if (finalUrl.isNotBlank() && finalUrl != url) {
                    pinResolvedUrl(url, finalUrl)
                    return@withContext finalUrl
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("SequentialStreamManager", "Failed to pre-resolve redirect for $url: ${e.message}")
        }
        url
    }

    @Synchronized
    fun getOrCreateSession(
        context: Context,
        url: String,
        headers: Map<String, String>,
        okHttpClient: OkHttpClient
    ): SequentialStreamSession {
        val current = activeSession
        if (current != null && current.url == url && !current.isClosed) {
            return current
        }
        releaseActiveSession()
        return SequentialStreamSession(
            context = context.applicationContext,
            url = url,
            headers = headers,
            okHttpClient = okHttpClient
        ).also {
            activeSession = it
        }
    }

    fun getActiveSession(): SequentialStreamSession? = activeSession

    fun getSession(url: String): SequentialStreamSession? {
        val current = activeSession
        return if (current != null && (current.url == url || current.resolvedUrl == url) && !current.isClosed) current else null
    }

    fun activeSessionDirName(): String? {
        val current = activeSession
        return if (current != null && !current.isClosed) current.getSessionDirectoryName() else null
    }

    @Synchronized
    fun releaseActiveSession() {
        try {
            activeSession?.release()
        } catch (_: Throwable) {}
        activeSession = null
    }

    fun cleanOrphanedCache(context: Context) {
        try {
            val activeDir = activeSessionDirName()
            val cacheDir = context.applicationContext.cacheDir
            cacheDir.listFiles()?.forEach { file ->
                if (file.isDirectory && file.name.startsWith("seq_stream_") && file.name != activeDir) {
                    file.deleteRecursively()
                }
            }
        } catch (_: Throwable) {}
    }
}
