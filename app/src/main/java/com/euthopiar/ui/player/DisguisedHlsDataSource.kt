package com.euthopiar.ui.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.util.Locale
import java.util.TreeMap

/**
 * Decorating DataSource for HLS media playback that inspects incoming segment data and:
 * 1. Strips prepended fake image bytes (e.g. PNG/JPEG/GIF decoy headers) before the 0x47 MPEG-TS sync byte.
 * 2. Normalizes disguised Content-Type headers (image, text, .png, .jpg, .txt, .js) to video/mp2t.
 */
@OptIn(UnstableApi::class)
class DisguisedHlsDataSource(
    private val upstream: DataSource,
    private val factory: Factory? = null,
    initialMasterQuery: String? = null,
    initialMasterHeaders: Map<String, String> = emptyMap()
) : DataSource {

    var masterQuery: String? = initialMasterQuery
    var masterHeaders: Map<String, String> = initialMasterHeaders

    private var currentDataSpec: DataSpec? = null
    private var headerInspected = false
    private var isCurrentPlaylist = false
    private var hasEncryptedKey = false
    private var playlistScanTail = ""
    private var prefixBuffer: ByteArray? = null
    private var prefixOffset = 0
    private var prefixLimit = 0

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        currentDataSpec = dataSpec
        headerInspected = false
        isCurrentPlaylist = false
        playlistScanTail = ""
        prefixBuffer = null
        prefixOffset = 0
        prefixLimit = 0

        // Inspect and record master playlist query and headers
        val uri = dataSpec.uri
        val path = uri.path?.lowercase(Locale.US) ?: ""
        val uriStr = uri.toString().lowercase(Locale.US)
        if (isLocalUri(uri, uriStr)) {
            return upstream.open(dataSpec)
        }
        val isPlaylist = isPlaylistUri(path, uriStr)
        isCurrentPlaylist = isPlaylist
        val currentEncodedQuery = uri.encodedQuery
        if (isPlaylist && !currentEncodedQuery.isNullOrBlank()) {
            val existingShared = factory?.sharedMasterQuery ?: this.masterQuery
            if (existingShared.isNullOrBlank() || (!isTokenQuery(existingShared) && isTokenQuery(currentEncodedQuery))) {
                factory?.sharedMasterQuery = currentEncodedQuery
                this.masterQuery = currentEncodedQuery
            }
            if (dataSpec.httpRequestHeaders.isNotEmpty()) {
                val existingHeaders = factory?.sharedMasterHeaders ?: this.masterHeaders
                if (existingHeaders.isEmpty() || !existingShared.isNullOrBlank()) {
                    factory?.sharedMasterHeaders = dataSpec.httpRequestHeaders
                    this.masterHeaders = dataSpec.httpRequestHeaders
                }
            }
        }

        val openResult = try {
            upstream.open(dataSpec)
        } catch (e: Throwable) {
            val queryToInherit = factory?.sharedMasterQuery ?: this.masterQuery
            val headersToInherit = factory?.sharedMasterHeaders ?: this.masterHeaders
            if (isHttp403(e) && !queryToInherit.isNullOrBlank()) {
                try { upstream.close() } catch (_: Throwable) {}
                val retriedUri = appendQueryParameters(dataSpec.uri, queryToInherit)
                if (retriedUri != dataSpec.uri) {
                    val mergedHeaders = TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)
                    mergedHeaders.putAll(headersToInherit)
                    mergedHeaders.putAll(dataSpec.httpRequestHeaders)
                    val retryDataSpec = dataSpec.buildUpon()
                        .setUri(retriedUri)
                        .setHttpRequestHeaders(mergedHeaders)
                        .build()
                    currentDataSpec = retryDataSpec
                    upstream.open(retryDataSpec)
                } else {
                    throw e
                }
            } else {
                throw e
            }
        }

        // If master playlist was redirected to a CDN URL with query tokens, record the resolved query
        val resolvedUri = upstream.uri
        if (isPlaylist && resolvedUri != null && !resolvedUri.encodedQuery.isNullOrBlank()) {
            val resEncodedQuery = resolvedUri.encodedQuery
            val existingShared = factory?.sharedMasterQuery ?: this.masterQuery
            if (existingShared.isNullOrBlank() || (!isTokenQuery(existingShared) && isTokenQuery(resEncodedQuery))) {
                factory?.sharedMasterQuery = resEncodedQuery
                this.masterQuery = resEncodedQuery
            }
        }

        return openResult
    }

    private fun isTokenQuery(query: String?): Boolean {
        if (query.isNullOrBlank()) return false
        val tokenKeys = setOf(
            "token", "sig", "signature", "hdnts", "policy",
            "key-pair-id", "auth", "expires", "h", "wmsauthsign"
        )
        return query.split('&').any { param ->
            val key = param.substringBefore('=', "").trim().lowercase()
            key in tokenKeys
        }
    }

    private fun isHttp403(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                if (current.responseCode == 403 || current.responseCode == 401) return true
            }
            val msg = current.message?.lowercase() ?: ""
            if (msg.contains("403") || msg.contains("forbidden") || msg.contains("response code: 403") ||
                msg.contains("401") || msg.contains("unauthorized") || msg.contains("response code: 401")
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun appendQueryParameters(targetUri: Uri, masterQuery: String): Uri {
        val targetEncodedQuery = targetUri.encodedQuery ?: ""
        val existingKeys = targetEncodedQuery.split('&').mapNotNull {
            val idx = it.indexOf('=')
            val key = if (idx > 0) it.substring(0, idx).trim() else it.trim()
            key.ifEmpty { null }
        }.toSet()

        val paramsToAppend = mutableListOf<String>()
        masterQuery.split('&').forEach { param ->
            val trimmedParam = param.trim()
            if (trimmedParam.isNotEmpty()) {
                val idx = trimmedParam.indexOf('=')
                val key = if (idx > 0) trimmedParam.substring(0, idx).trim() else trimmedParam
                if (key.isNotEmpty() && !existingKeys.contains(key)) {
                    paramsToAppend.add(trimmedParam)
                }
            }
        }

        if (paramsToAppend.isEmpty()) {
            return targetUri
        }

        val combinedQuery = if (targetEncodedQuery.isEmpty()) {
            paramsToAppend.joinToString("&")
        } else {
            targetEncodedQuery + "&" + paramsToAppend.joinToString("&")
        }

        return targetUri.buildUpon().encodedQuery(combinedQuery).build()
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!headerInspected) {
            headerInspected = true
            val uri = currentDataSpec?.uri ?: upstream.uri
            val uriStr = uri?.toString()?.lowercase(Locale.US) ?: ""
            val path = uri?.path?.lowercase(Locale.US) ?: ""
            val isLocal = isLocalUri(uri, uriStr)
            val isNonTsExt = isNonTsExtension(path, uriStr)

            // Never probe or strip local files or explicit non-TS media/key assets.
            if (isLocal || (isNonTsExt && !isCurrentPlaylist)) {
                return upstream.read(buffer, offset, length)
            }

            // Read initial probe chunk to inspect for playlist encryption tags or decoy header bytes
            val probeBuf = ByteArray(2048)
            val bytesRead = upstream.read(probeBuf, 0, probeBuf.size)
            if (bytesRead > 0) {
                val startsWithExtM3u = bytesRead >= 7 && String(probeBuf, 0, 7, Charsets.US_ASCII).startsWith("#EXTM3U")
                if (startsWithExtM3u) {
                    isCurrentPlaylist = true
                }
                if (isCurrentPlaylist) {
                    scanPlaylistChunkForEncryptionKey(probeBuf, 0, bytesRead, isEof = false)
                }

                val fourcc = if (bytesRead >= 8) String(probeBuf, 4, 4, Charsets.US_ASCII) else ""
                val isEncrypted = factory?.hasEncryptedKey == true || hasEncryptedKey
                val rawContentType = upstream.responseHeaders.entries
                    .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
                    ?.value?.firstOrNull()?.lowercase(Locale.US) ?: ""
                val isAudioMime = rawContentType.startsWith("audio/")
                val isRawAudio = isRawAudioHeader(probeBuf, bytesRead)
                val isGif = isGifHeader(probeBuf, bytesRead)
                // If it starts with 0x47 (and is not a GIF decoy "GIF8"), it's already standard MPEG-TS.
                val isStandardTs = probeBuf[0] == 0x47.toByte() && !isGif
                val isPlaylistOrFmp4OrAudio = isCurrentPlaylist ||
                        startsWithExtM3u ||
                        isNonTsExt ||
                        isAudioMime ||
                        isRawAudio ||
                        (fourcc in setOf("ftyp", "styp", "moof", "moov", "sidx", "emsg", "prft"))

                var syncOffset = 0
                if (!isEncrypted &&
                    !isStandardTs &&
                    !isPlaylistOrFmp4OrAudio &&
                    bytesRead >= 188 * 2 &&
                    hasKnownDecoyHeader(probeBuf, bytesRead)
                ) {
                    for (i in 0 until (bytesRead - 188)) {
                        if (probeBuf[i] == 0x47.toByte() &&
                            probeBuf[i + 188] == 0x47.toByte() &&
                            (i + 376 >= bytesRead || probeBuf[i + 376] == 0x47.toByte())
                        ) {
                            syncOffset = i
                            break
                        }
                    }
                }

                prefixBuffer = probeBuf
                prefixOffset = syncOffset
                prefixLimit = bytesRead
            } else if (bytesRead == C.RESULT_END_OF_INPUT && isCurrentPlaylist) {
                scanPlaylistChunkForEncryptionKey(ByteArray(0), 0, 0, isEof = true)
            }
        }

        // Deliver from prefix buffer if available
        val pBuf = prefixBuffer
        if (pBuf != null && prefixOffset < prefixLimit) {
            val available = prefixLimit - prefixOffset
            val bytesToCopy = minOf(length, available)
            System.arraycopy(pBuf, prefixOffset, buffer, offset, bytesToCopy)
            prefixOffset += bytesToCopy
            if (prefixOffset >= prefixLimit) {
                prefixBuffer = null
            }
            return bytesToCopy
        }

        val read = upstream.read(buffer, offset, length)
        if (isCurrentPlaylist && !(factory?.hasEncryptedKey == true || hasEncryptedKey)) {
            if (read > 0) {
                scanPlaylistChunkForEncryptionKey(buffer, offset, read, isEof = false)
            } else if (read == C.RESULT_END_OF_INPUT) {
                scanPlaylistChunkForEncryptionKey(ByteArray(0), 0, 0, isEof = true)
            }
        }
        return read
    }

    override fun getUri(): Uri? = upstream.uri ?: currentDataSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> {
        val original = upstream.responseHeaders
        val headers = TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER)
        headers.putAll(original)

        val uri = currentDataSpec?.uri ?: upstream.uri
        val uriStr = uri?.toString()?.lowercase(Locale.US) ?: ""
        val path = uri?.path?.lowercase(Locale.US) ?: ""

        val isLocal = isLocalUri(uri, uriStr)
        val isPlaylist = isPlaylistUri(path, uriStr)
        val isNonTsExt = isNonTsExtension(path, uriStr)
        if (!isLocal && !isPlaylist && !isNonTsExt) {
            val rawContentType = headers["Content-Type"]?.firstOrNull()?.lowercase(Locale.US) ?: ""
            val isDisguisedExt = path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                    path.endsWith(".gif") || path.endsWith(".bmp") ||
                    path.endsWith(".txt") || path.endsWith(".js") || path.endsWith(".css") || path.endsWith(".webp") ||
                    uriStr.contains(".png?") || uriStr.contains(".jpg?") || uriStr.contains(".jpeg?") ||
                    uriStr.contains(".gif?") || uriStr.contains(".bmp?") || uriStr.contains(".webp?") ||
                    uriStr.contains(".txt?") || uriStr.contains(".js?")
            val isDisguisedMime = rawContentType.startsWith("image/") ||
                    rawContentType.startsWith("text/plain") ||
                    rawContentType.startsWith("text/javascript") ||
                    rawContentType.startsWith("application/javascript")

            if (isDisguisedExt || isDisguisedMime) {
                headers["Content-Type"] = listOf("video/mp2t")
            }
        }

        return headers
    }

    override fun close() {
        prefixBuffer = null
        currentDataSpec = null
        isCurrentPlaylist = false
        playlistScanTail = ""
        upstream.close()
    }

    private fun scanPlaylistChunkForEncryptionKey(bytes: ByteArray, offset: Int, count: Int, isEof: Boolean) {
        if (hasEncryptedKey || factory?.hasEncryptedKey == true) return
        val chunk = if (count > 0) String(bytes, offset, count, Charsets.ISO_8859_1) else ""
        val combined = playlistScanTail + chunk
        val textToScan: String
        if (isEof) {
            textToScan = combined
            playlistScanTail = ""
        } else {
            val lastNewline = combined.lastIndexOf('\n')
            if (lastNewline < 0) {
                playlistScanTail = combined.takeLast(512)
                return
            }
            textToScan = combined.substring(0, lastNewline)
            playlistScanTail = combined.substring(lastNewline + 1).takeLast(512)
        }
        for (line in textToScan.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.startsWith("#EXT-X-KEY:", ignoreCase = true)) {
                val method = ENCRYPTED_KEY_METHOD_REGEX.find(trimmed)?.groupValues?.get(1)?.uppercase(Locale.US)
                if (method != null && method != "NONE") {
                    hasEncryptedKey = true
                    factory?.hasEncryptedKey = true
                    playlistScanTail = ""
                    return
                }
            }
        }
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private var initialMasterUrl: String? = null,
        private var initialMasterHeaders: Map<String, String> = emptyMap()
    ) : DataSource.Factory {
        @Volatile
        var sharedMasterQuery: String? = initialMasterUrl?.let { try { Uri.parse(it).encodedQuery } catch (_: Throwable) { null } }
        @Volatile
        var sharedMasterHeaders: Map<String, String> = initialMasterHeaders
        @Volatile
        var hasEncryptedKey: Boolean = false

        override fun createDataSource(): DataSource {
            return DisguisedHlsDataSource(
                upstream = upstreamFactory.createDataSource(),
                factory = this,
                initialMasterQuery = sharedMasterQuery,
                initialMasterHeaders = sharedMasterHeaders
            )
        }
    }

    internal companion object {
        private val ENCRYPTED_KEY_METHOD_REGEX = Regex("""METHOD\s*=\s*([A-Za-z0-9-]+)""", RegexOption.IGNORE_CASE)
        private val HTML_OR_TEXT_DECOY_PREFIXES = listOf(
            "<!doctype",
            "<html",
            "<?xml",
            "<!--",
            "<script",
            "<head",
            "<body",
            "<svg"
        )

        internal fun isLocalUri(uri: Uri?, uriStr: String): Boolean {
            val scheme = uri?.scheme?.lowercase(Locale.US)
            return scheme == "file" ||
                scheme == "content" ||
                scheme == "asset" ||
                uriStr.startsWith("file://") ||
                (scheme.isNullOrEmpty() && uriStr.startsWith("/"))
        }

        internal fun isPlaylistUri(path: String, uriStr: String): Boolean =
            path.endsWith(".m3u8") || path.endsWith(".m3u") || uriStr.contains("format=m3u8")

        internal fun isNonTsExtension(path: String, uriStr: String): Boolean =
            path.endsWith(".m4s") || path.endsWith(".mp4") || path.endsWith(".m4a") ||
                path.endsWith(".aac") || path.endsWith(".mp3") || path.endsWith(".key") ||
                uriStr.contains(".m4s?") || uriStr.contains(".mp4?") || uriStr.contains(".m4a?") ||
                uriStr.contains(".aac?") || uriStr.contains(".mp3?") || uriStr.contains(".key?")

        internal fun isGifHeader(buf: ByteArray, len: Int): Boolean =
            len >= 4 &&
                buf[0] == 0x47.toByte() &&
                buf[1] == 0x49.toByte() &&
                buf[2] == 0x46.toByte() &&
                buf[3] == 0x38.toByte()

        internal fun isRawAudioHeader(buf: ByteArray, len: Int): Boolean {
            if (len < 2) return false
            val b0 = buf[0].toInt() and 0xFF
            val b1 = buf[1].toInt() and 0xFF
            // ADTS AAC frame sync (0xFFF0/F1/F8/F9) or MPEG audio Layer I-III frame sync (0xFFE0+)
            if (b0 == 0xFF && ((b1 and 0xF6) == 0xF0 || (b1 and 0xE0) == 0xE0)) return true
            // ID3v2 tag prefix commonly used on raw MP3 / ADTS AAC segments
            return len >= 3 &&
                buf[0] == 'I'.code.toByte() &&
                buf[1] == 'D'.code.toByte() &&
                buf[2] == '3'.code.toByte()
        }

        internal fun hasKnownDecoyHeader(buf: ByteArray, len: Int): Boolean {
            if (len < 2) return false
            val b0 = buf[0].toInt() and 0xFF
            val b1 = buf[1].toInt() and 0xFF
            // PNG: 89 50 4E 47
            if (len >= 4 && b0 == 0x89 && b1 == 0x50 &&
                (buf[2].toInt() and 0xFF) == 0x4E && (buf[3].toInt() and 0xFF) == 0x47
            ) return true
            // JPEG: FF D8 FF
            if (len >= 3 && b0 == 0xFF && b1 == 0xD8 && (buf[2].toInt() and 0xFF) == 0xFF) return true
            // GIF: 47 49 46 38 ("GIF8")
            if (isGifHeader(buf, len)) return true
            // WEBP: "RIFF"...."WEBP"
            if (len >= 12 &&
                String(buf, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                String(buf, 8, 4, Charsets.US_ASCII) == "WEBP"
            ) return true
            // BMP: 42 4D ("BM")
            if (b0 == 0x42 && b1 == 0x4D) return true
            // HTML / XML / SVG text decoy (skipping up to 32 bytes of leading ASCII whitespace)
            var ws = 0
            val wsLimit = minOf(len, 32)
            while (ws < wsLimit) {
                val c = buf[ws].toInt() and 0xFF
                if (c == 0x20 || c == 0x09 || c == 0x0A || c == 0x0D) ws++ else break
            }
            if (len - ws >= 4) {
                val prefixLen = minOf(16, len - ws)
                val prefix = String(buf, ws, prefixLen, Charsets.US_ASCII).lowercase(Locale.US)
                if (HTML_OR_TEXT_DECOY_PREFIXES.any { prefix.startsWith(it) }) return true
            }
            // Repeated uniform decoy padding (e.g. stubbed 0x89/0x00/0xFF fill headers); collision risk on ciphertext is 2^-120.
            return len >= 16 && (1 until 16).all { buf[it] == buf[0] }
        }
    }
}
