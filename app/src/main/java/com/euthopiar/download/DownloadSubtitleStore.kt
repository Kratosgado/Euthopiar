package com.euthopiar.download

import android.content.Context
import com.euthopiar.core.util.CharsetNormalizer
import com.euthopiar.ui.player.ExternalSubtitleEngine
import okhttp3.Request
import java.io.File

/**
 * Keeps one English subtitle per download in app-private storage, so offline playback
 * has subtitles without a network. Kept outside the download directory on purpose, because
 * the download code matches files there by id.
 */
object DownloadSubtitleStore {

    fun file(context: Context, downloadId: String): File =
        File(File(context.filesDir, "download_subs"), "${DownloadEngine.sanitizeFileId(downloadId)}.en.srt")

    /** Returns the stored subtitle if it exists and is non-empty. */
    fun existing(context: Context, downloadId: String): File? =
        file(context, downloadId).takeIf { it.exists() && it.length() > 0L }

    fun delete(context: Context, downloadId: String) {
        try { file(context, downloadId).delete() } catch (_: Exception) {}
    }

    /**
     * Finds and stores an English subtitle for [downloadId]. Blocking; call from an IO dispatcher.
     * Returns the stored file, or null if none was found (or the device is offline).
     */
    suspend fun ensureEnglish(
        context: Context,
        downloadId: String,
        title: String,
        season: Int?,
        episode: Int?,
        year: Int?,
        imdbId: String?
    ): File? {
        existing(context, downloadId)?.let { return it }
        return try {
            val found = ExternalSubtitleEngine.searchSubtitles(
                title = title,
                season = season,
                episode = episode,
                year = year,
                imdbId = imdbId
            )
            val english = found.filter { it.language.trim().startsWith("English", ignoreCase = true) }
            for (track in english) {
                val text = downloadText(track.url, track.headers) ?: continue
                if (text.isBlank()) continue
                val out = file(context, downloadId)
                out.parentFile?.mkdirs()
                out.writeText(text, Charsets.UTF_8)
                return out
            }
            null
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            android.util.Log.w("DownloadSubtitleStore", "English subtitle fetch failed for $downloadId: ${t.message}")
            null
        }
    }

    private fun downloadText(url: String, headers: Map<String, String>): String? {
        return try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            headers.forEach { (k, v) -> builder.header(k, v) }
            com.euthopiar.core.network.PlayerPlaybackNetworking.playbackHttpClient
                .newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return null
                    val raw = resp.body?.bytes() ?: return null
                    val bytes = if (raw.size >= 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()) {
                        try {
                            java.util.zip.GZIPInputStream(java.io.ByteArrayInputStream(raw)).readBytes()
                        } catch (_: Exception) { raw }
                    } else raw
                    CharsetNormalizer.decodeBytes(bytes, "English")
                }
        } catch (_: Exception) {
            null
        }
    }
}
