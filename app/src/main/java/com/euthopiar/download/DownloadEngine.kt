package com.euthopiar.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import com.euthopiar.core.network.DohDns
import com.euthopiar.data.preferences.PreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DownloadStorageVolume(
    val label: String,
    val directory: File,
    val availableBytes: Long,
    val isRemovable: Boolean,
    val isDefault: Boolean
)

/**
 * Resumable download engine supporting both direct progressive video files (MKV, MP4)
 * and HLS segmented video streams (M3U8).
 */
class DownloadEngine(private val context: Context) {

    private val downloadDispatcher = okhttp3.Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 12
    }

    private val client = com.euthopiar.core.network.PlayerPlaybackNetworking.playbackHttpClient.newBuilder()
        .dispatcher(downloadDispatcher)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .cookieJar(com.euthopiar.core.network.WebViewCookieJar())
        .addInterceptor { chain ->
            val req = chain.request()
            val b = req.newBuilder()
            if (req.header("User-Agent").isNullOrBlank()) {
                b.header("User-Agent", com.euthopiar.core.network.AppUserAgent.get(context))
            }
            if (req.header("Accept-Encoding").isNullOrBlank()) {
                b.header("Accept-Encoding", "identity")
            }
            chain.proceed(b.build())
        }
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val p2pDownloadSemaphore = kotlinx.coroutines.sync.Semaphore(1)
    private val directDownloadSemaphore = kotlinx.coroutines.sync.Semaphore(2)

    private fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val activeNet = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNet) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun getDownloadDirectory(): File {
        val customPath = runBlocking {
            try {
                PreferencesRepository.getInstance(context).customDownloadDir.first()
            } catch (_: Exception) { null }
        }
        if (!customPath.isNullOrBlank()) {
            val resolvedPath = resolveCustomDownloadPath(customPath)
            val customDir = File(resolvedPath)
            if (isDirectoryWritable(customDir)) {
                return customDir
            }
            android.util.Log.w(
                "DownloadEngine",
                "Configured download directory is not writable ($resolvedPath); falling back to app storage"
            )
        }
        return resolveDefaultWritableDirectory()
    }

    /**
     * Verifies actual POSIX file creation access rather than trusting `exists()` or `canWrite()`,
     * which report false positives on Android 11+ Scoped Storage paths.
     */
    fun isDirectoryWritable(dir: File): Boolean {
        var probe: File? = null
        return try {
            if (!dir.exists() && !dir.mkdirs()) return false
            if (!dir.isDirectory) return false
            probe = File(dir, ".euthopiar_write_probe_${Thread.currentThread().id}_${System.nanoTime()}")
            FileOutputStream(probe).use { it.write(0) }
            probe.exists()
        } catch (_: Exception) {
            false
        } finally {
            try {
                probe?.delete()
            } catch (_: Exception) {}
        }
    }

    fun isAppManagedDirectory(dir: File): Boolean {
        val targetPath = try { dir.canonicalPath } catch (_: Exception) { dir.absolutePath }
        val appRoots = mutableListOf<File>()
        try { appRoots.add(context.filesDir) } catch (_: Exception) {}
        try { context.getExternalFilesDir(null)?.let { appRoots.add(it) } } catch (_: Exception) {}
        try { context.getExternalFilesDirs(null)?.filterNotNull()?.forEach { appRoots.add(it) } } catch (_: Exception) {}
        return appRoots.any { root ->
            val rootPath = try { root.canonicalPath } catch (_: Exception) { root.absolutePath }
            targetPath == rootPath || targetPath.startsWith("$rootPath${File.separator}")
        }
    }

    fun resolveWritableCustomPath(rawPath: String): String = resolveCustomDownloadPath(rawPath)

    fun getAvailableWritableVolumes(): List<DownloadStorageVolume> {
        val seenPaths = HashSet<String>()
        val volumes = mutableListOf<DownloadStorageVolume>()
        val defaultExternal = try { context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) } catch (_: Exception) { null }
        val defaultCanonical = defaultExternal?.let { try { it.canonicalPath } catch (_: Exception) { it.absolutePath } }

        val candidates = mutableListOf<File>()
        if (defaultExternal != null) candidates.add(defaultExternal)
        try {
            context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)?.filterNotNull()?.forEach {
                candidates.add(it)
            }
        } catch (_: Exception) {}
        try {
            candidates.add(File(context.filesDir, "downloads"))
        } catch (_: Exception) {}

        var sdIndex = 1
        for (dir in candidates) {
            val canonical = try { dir.canonicalPath } catch (_: Exception) { dir.absolutePath }
            if (!seenPaths.add(canonical)) continue
            if (!isDirectoryWritable(dir)) continue

            val isRemovable = try {
                Environment.isExternalStorageRemovable(dir)
            } catch (_: Exception) {
                false
            }
            val isPrivate = try {
                val filesCanonical = context.filesDir.canonicalPath
                canonical == filesCanonical || canonical.startsWith("$filesCanonical${File.separator}")
            } catch (_: Exception) {
                false
            }
            val label = when {
                isRemovable -> if (sdIndex == 1) "SD Card (App Storage)" else "SD Card $sdIndex (App Storage)"
                isPrivate -> "Private App Storage"
                else -> "Internal Storage (App Folder)"
            }
            if (isRemovable) sdIndex++

            val available = try { StatFs(dir.path).availableBytes } catch (_: Exception) { 0L }
            volumes.add(
                DownloadStorageVolume(
                    label = label,
                    directory = dir,
                    availableBytes = available,
                    isRemovable = isRemovable,
                    isDefault = (defaultCanonical != null && canonical == defaultCanonical) || (defaultCanonical == null && isPrivate)
                )
            )
        }
        return volumes
    }

    private fun resolveDefaultWritableDirectory(): File {
        try {
            val primary = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            if (primary != null && isDirectoryWritable(primary)) {
                return primary
            }
        } catch (_: Exception) {}

        try {
            val externalDirs = context.getExternalFilesDirs(Environment.DIRECTORY_DOWNLOADS)
            if (externalDirs != null) {
                for (candidate in externalDirs) {
                    if (candidate != null && isDirectoryWritable(candidate)) {
                        return candidate
                    }
                }
            }
        } catch (_: Exception) {}

        val internalFallback = File(context.filesDir, "downloads")
        if (!internalFallback.exists()) {
            internalFallback.mkdirs()
        }
        return internalFallback
    }

    companion object {
        fun sanitizeFileId(id: String): String {
            return id.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        }

        fun resolveTreeUriToPath(uri: android.net.Uri): String {
            return try {
                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                val split = docId.split(":", limit = 2)
                val type = split.getOrNull(0).orEmpty()
                val relativePath = split.getOrNull(1).orEmpty().trim('/')
                if (type.equals("primary", ignoreCase = true)) {
                    val base = Environment.getExternalStorageDirectory().absolutePath
                    if (relativePath.isNotEmpty()) "$base/$relativePath" else base
                } else if (type.isNotBlank()) {
                    if (relativePath.isNotEmpty()) "/storage/$type/$relativePath" else "/storage/$type"
                } else {
                    uri.path ?: uri.toString()
                }
            } catch (_: Exception) {
                uri.path ?: uri.toString()
            }
        }

        internal data class ContentRangeInfo(
            val start: Long?,
            val end: Long?,
            val total: Long
        )

        private data class ByteRangeSpec(
            val start: Long,
            val end: Long
        ) {
            val length: Long get() = (end - start + 1L).coerceAtLeast(0L)
        }

        private data class HlsAssetEntry(
            val url: String,
            val localName: String,
            val byteRange: ByteRangeSpec? = null
        )

        private data class HlsAudioRendition(
            val url: String,
            val groupId: String,
            val name: String,
            val language: String?,
            val channels: String?,
            val isDefault: Boolean,
            val autoSelect: Boolean,
            val subDirName: String
        )

        private data class HlsParsedPlaylist(
            val rewrittenText: String,
            val initMaps: List<HlsAssetEntry>,
            val keys: List<HlsAssetEntry>,
            val segments: List<HlsAssetEntry>
        )

        private data class HlsSegmentTask(
            val targetDir: File,
            val entry: HlsAssetEntry,
            val globalIndex: Int,
            val parentPlaylistUrl: String
        )

        private const val FORWARD_PROGRESS_RETRY_RESET_BYTES = 64 * 1024L
        internal const val SEGMENTED_MIN_BYTES = 8L * 1024L * 1024L
        internal const val SEGMENTED_CHUNK_COUNT = 4
        internal const val HLS_CONCURRENCY = 6
        private const val SEGMENTED_DISK_HEADROOM_BYTES = 64L * 1024L * 1024L

        internal fun buildSegmentedMetaKey(
            itemId: String,
            totalBytes: Long,
            etagOrLastModified: String?,
            fullUrl: String
        ): String {
            return "$itemId|$totalBytes|${etagOrLastModified.orEmpty().trim()}|$fullUrl"
        }

        internal fun hasEnoughDiskSpaceForSegmented(dir: File, totalBytes: Long): Boolean {
            return try {
                val available = StatFs(dir.path).availableBytes
                val required = totalBytes.saturatingMultiply2() + SEGMENTED_DISK_HEADROOM_BYTES
                available >= required
            } catch (_: Exception) {
                false
            }
        }

        private fun Long.saturatingMultiply2(): Long {
            return if (this > Long.MAX_VALUE / 2L) Long.MAX_VALUE else this * 2L
        }

        /**
         * Splits [totalBytes] into contiguous, non-overlapping inclusive byte ranges `[start, end]`.
         */
        internal fun computeChunkRanges(totalBytes: Long, chunkCount: Int): List<Pair<Long, Long>> {
            if (totalBytes <= 0L || chunkCount <= 1) return emptyList()
            val effectiveChunks = chunkCount.coerceAtMost(totalBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val baseSize = totalBytes / effectiveChunks
            val ranges = ArrayList<Pair<Long, Long>>(effectiveChunks)
            var cursor = 0L
            for (i in 0 until effectiveChunks) {
                val end = if (i == effectiveChunks - 1) totalBytes - 1L else (cursor + baseSize - 1L)
                ranges.add(cursor to end)
                cursor = end + 1L
            }
            return ranges
        }

        internal fun shouldUseSegmentedDownload(
            existingBytes: Long,
            httpCode: Int,
            acceptRangesHeader: String?,
            totalBytes: Long
        ): Boolean {
            if (existingBytes != 0L || httpCode != 200) return false
            if (totalBytes < SEGMENTED_MIN_BYTES) return false
            val rangesVal = acceptRangesHeader?.trim()?.lowercase(java.util.Locale.US) ?: return false
            return rangesVal.contains("bytes") && !rangesVal.contains("none")
        }

        private val CONTENT_RANGE_REGEX =
            Regex("""bytes\s+(\d+)\s*-\s*(\d+)\s*/\s*(\d+|\*)""", RegexOption.IGNORE_CASE)
        private val CONTENT_RANGE_UNSATISFIED_REGEX =
            Regex("""bytes\s+\*/\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val HLS_ATTR_REGEX =
            Regex("""([A-Z0-9-]+)=("([^"]*)"|[^,]*)""", RegexOption.IGNORE_CASE)
        private val HLS_URI_ATTR_REGEX =
            Regex("""URI=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val HLS_BYTERANGE_ATTR_REGEX =
            Regex("""(?:,\s*BYTERANGE=["'][^"']+["']|BYTERANGE=["'][^"']+["']\s*,?)""", RegexOption.IGNORE_CASE)
        private val HLS_BANDWIDTH_REGEX =
            Regex("""(?:^|[:,])BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
        private val HLS_RESOLUTION_HEIGHT_REGEX =
            Regex("""RESOLUTION=\d+x(\d+)""", RegexOption.IGNORE_CASE)

        private val NEGATIVE_HLS_START_REGEX =
            Regex("^#EXT-X-START:.*TIME-OFFSET\\s*=\\s*-", RegexOption.IGNORE_CASE)

        internal fun parseContentRange(headerValue: String?): ContentRangeInfo? {
            if (headerValue.isNullOrBlank()) return null
            CONTENT_RANGE_REGEX.find(headerValue)?.let { match ->
                val start = match.groupValues[1].toLongOrNull() ?: return null
                val end = match.groupValues[2].toLongOrNull() ?: return null
                val totalRaw = match.groupValues[3]
                val total = if (totalRaw == "*") 0L else (totalRaw.toLongOrNull() ?: 0L)
                return ContentRangeInfo(start = start, end = end, total = total)
            }
            CONTENT_RANGE_UNSATISFIED_REGEX.find(headerValue)?.let { match ->
                val total = match.groupValues[1].toLongOrNull() ?: return null
                return ContentRangeInfo(start = null, end = null, total = total)
            }
            return null
        }

        private fun parseHlsAttributes(attrList: String): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            HLS_ATTR_REGEX.findAll(attrList).forEach { match ->
                val key = match.groupValues[1].uppercase(java.util.Locale.US)
                val value = if (match.groups[3] != null) match.groupValues[3] else match.groupValues[2].trim()
                result[key] = value
            }
            return result
        }

        private fun parseHlsByteRange(rawValue: String, defaultOffset: Long): ByteRangeSpec? {
            val cleaned = rawValue.trim().trim('"', '\'')
            val parts = cleaned.split('@', limit = 2)
            val length = parts[0].toLongOrNull()?.takeIf { it > 0L } ?: return null
            val start = if (parts.size == 2) {
                parts[1].toLongOrNull()?.takeIf { it >= 0L } ?: return null
            } else {
                defaultOffset
            }
            return ByteRangeSpec(start = start, end = start + length - 1L)
        }

        /**
         * Ensures a local HLS media playlist uses VOD semantics with `#EXT-X-ENDLIST` and without
         * negative live-edge `#EXT-X-START` offsets so downloaded HLS videos seek freely.
         * Leaves multivariant master playlists (`#EXT-X-STREAM-INF`) untouched (minus negative
         * `#EXT-X-START` tags) to preserve RFC 8216 compliance.
         */
        private val JSON_URL_KEYS = listOf("url", "streamUrl", "stream_url", "downloadUrl", "download_url", "link", "file", "src")
        private val JSON_WRAPPER_KEYS = listOf("data", "result", "stream", "streams", "source", "sources")

        /** The first http(s) media URL inside a JSON reply, or null if it carries none. */
        internal fun extractMediaUrlFromJson(text: String): String? {
            fun find(element: JsonElement?, depth: Int): String? = when {
                element == null || depth > 4 -> null
                element is JsonArray -> element.firstNotNullOfOrNull { find(it, depth + 1) }
                element is JsonObject -> JSON_URL_KEYS.firstNotNullOfOrNull { key ->
                    (element[key] as? JsonPrimitive)?.contentOrNull?.trim()
                        ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                } ?: (JSON_URL_KEYS + JSON_WRAPPER_KEYS).firstNotNullOfOrNull { find(element[it], depth + 1) }
                element is JsonPrimitive && element.isString ->
                    element.content.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                else -> null
            }
            return find(runCatching { Json.parseToJsonElement(text) }.getOrNull(), 0)
        }

        internal fun describeJsonError(text: String): String {
            val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            val reason = listOf("error", "message", "msg", "detail").firstNotNullOfOrNull { key ->
                (root?.get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
            } ?: text.replace(Regex("\\s+"), " ")
            return "Source returned JSON instead of video: ${reason.take(120)}"
        }

        internal fun normalizeDownloadedHlsPlaylistToVod(rawContent: String): String {
            val normalizedRaw = rawContent.replace("\r\n", "\n").replace("\r", "\n")
            val isMasterPlaylist = normalizedRaw.lineSequence().any { line ->
                line.trim().startsWith("#EXT-X-STREAM-INF", ignoreCase = true)
            }
            if (isMasterPlaylist) {
                val hasNegativeStart = normalizedRaw.lineSequence().any { line ->
                    NEGATIVE_HLS_START_REGEX.containsMatchIn(line.trim())
                }
                return if (!hasNegativeStart) {
                    rawContent
                } else {
                    normalizedRaw.split("\n")
                        .filterNot { NEGATIVE_HLS_START_REGEX.containsMatchIn(it.trim()) }
                        .joinToString("\n")
                }
            }

            val normalizedLines = mutableListOf<String>()
            var seenHeader = false
            var hasPlaylistType = false
            var hasEndList = false

            normalizedRaw.split("\n").forEach { rawLine ->
                val trimmed = rawLine.trim()
                when {
                    trimmed.equals("#EXTM3U", ignoreCase = true) -> {
                        if (!seenHeader) {
                            normalizedLines.add("#EXTM3U")
                            seenHeader = true
                        }
                    }
                    trimmed.startsWith("#EXT-X-PLAYLIST-TYPE", ignoreCase = true) -> {
                        if (!hasPlaylistType) {
                            normalizedLines.add("#EXT-X-PLAYLIST-TYPE:VOD")
                            hasPlaylistType = true
                        }
                    }
                    trimmed.equals("#EXT-X-ENDLIST", ignoreCase = true) -> {
                        if (!hasEndList) {
                            normalizedLines.add("#EXT-X-ENDLIST")
                            hasEndList = true
                        }
                    }
                    NEGATIVE_HLS_START_REGEX.containsMatchIn(trimmed) -> {
                        // Omit negative live-edge offset tags on downloaded VOD playlists
                    }
                    else -> {
                        normalizedLines.add(rawLine)
                    }
                }
            }

            while (normalizedLines.isNotEmpty() && normalizedLines.last().isEmpty()) {
                normalizedLines.removeAt(normalizedLines.lastIndex)
            }

            if (!seenHeader) {
                normalizedLines.add(0, "#EXTM3U")
            }
            if (!hasPlaylistType) {
                val headerIdx = normalizedLines.indexOfFirst { it.equals("#EXTM3U", ignoreCase = true) }
                normalizedLines.add(if (headerIdx >= 0) headerIdx + 1 else 0, "#EXT-X-PLAYLIST-TYPE:VOD")
            }
            if (!hasEndList) {
                normalizedLines.add("#EXT-X-ENDLIST")
            }

            return normalizedLines.joinToString("\n") + "\n"
        }

        private fun encodeUnsafeUriChars(value: String): String {
            return value
                .replace(" ", "%20")
                .replace("[", "%5B")
                .replace("]", "%5D")
                .replace("{", "%7B")
                .replace("}", "%7D")
                .replace("|", "%7C")
                .replace("^", "%5E")
                .replace("`", "%60")
        }

        internal fun sanitizeUrl(url: String): String {
            if (!url.any { it in " []{}|^`" }) {
                return url
            }
            val schemeEnd = url.indexOf("://")
            return if (schemeEnd != -1) {
                val scheme = url.substring(0, schemeEnd + 3)
                val rest = url.substring(schemeEnd + 3)
                val splitIdx = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
                if (splitIdx != -1) {
                    val authority = rest.substring(0, splitIdx)
                    val pathAndQuery = rest.substring(splitIdx)
                    scheme + authority + encodeUnsafeUriChars(pathAndQuery)
                } else {
                    url.replace(" ", "%20")
                }
            } else {
                encodeUnsafeUriChars(url)
            }
        }

        internal fun resolveHlsUri(baseUrl: String, rawRef: String): String {
            val trimmedBase = baseUrl.trim()
            val trimmedRef = rawRef.trim()
            if (trimmedRef.isEmpty()) return sanitizeUrl(trimmedBase)
            val cleanBase = sanitizeUrl(trimmedBase)
            val cleanRef = sanitizeUrl(trimmedRef)
            if (cleanRef.startsWith("http://", ignoreCase = true) ||
                cleanRef.startsWith("https://", ignoreCase = true)
            ) {
                return cleanRef
            }
            try {
                val httpResolved = cleanBase.toHttpUrlOrNull()?.resolve(cleanRef)?.toString()
                if (!httpResolved.isNullOrBlank()) {
                    return sanitizeUrl(httpResolved)
                }
            } catch (_: Exception) {
                // Fall through to java.net.URI resolution
            }
            try {
                return sanitizeUrl(URI(cleanBase).resolve(URI(cleanRef)).toString())
            } catch (_: Exception) {
                // Fall through to sanitized ref
            }
            return cleanRef
        }

        internal fun inheritQueryParams(targetUrl: String, parentUrl: String): String {
            val cleanTarget = sanitizeUrl(targetUrl.trim())
            val cleanParent = sanitizeUrl(parentUrl.trim())
            val parentQuery = cleanParent.substringAfter('?', "").substringBefore('#')
            if (parentQuery.isBlank()) return targetUrl

            val targetUri = try { URI(cleanTarget) } catch (_: Exception) { return targetUrl }
            val parentUri = try { URI(cleanParent) } catch (_: Exception) { return targetUrl }
            if (!targetUri.scheme.equals(parentUri.scheme, ignoreCase = true)) return targetUrl
            val targetHost = targetUri.host?.lowercase(java.util.Locale.US) ?: return targetUrl
            val parentHost = parentUri.host?.lowercase(java.util.Locale.US) ?: return targetUrl
            if (targetHost != parentHost || targetUri.port != parentUri.port) return targetUrl

            val targetWithoutFragment = cleanTarget.substringBefore('#')
            val fragment = if (cleanTarget.contains('#')) "#${cleanTarget.substringAfter('#')}" else ""
            val targetQuery = targetWithoutFragment.substringAfter('?', "")
            val lowerQuery = targetQuery.lowercase(java.util.Locale.US)
            if (lowerQuery.contains("x-amz-signature=") ||
                lowerQuery.contains("x-goog-signature=") ||
                lowerQuery.contains("googleaccessid=")
            ) {
                return targetUrl
            }

            val existingKeys = HashSet<String>()
            if (targetQuery.isNotBlank()) {
                for (pair in targetQuery.split('&')) {
                    if (pair.isBlank()) continue
                    existingKeys.add(pair.substringBefore('=').lowercase(java.util.Locale.US))
                }
            }

            val missingPairs = ArrayList<String>()
            for (pair in parentQuery.split('&')) {
                if (pair.isBlank()) continue
                val key = pair.substringBefore('=').lowercase(java.util.Locale.US)
                if (key.isNotBlank() && key !in existingKeys) {
                    existingKeys.add(key)
                    missingPairs.add(pair)
                }
            }
            if (missingPairs.isEmpty()) return targetUrl

            val basePart = if (targetQuery.isBlank()) targetWithoutFragment.removeSuffix("?") else targetWithoutFragment
            val separator = if (targetQuery.isBlank()) "?" else "&"
            return basePart + separator + missingPairs.joinToString("&") + fragment
        }
    }

    private fun resolveCustomDownloadPath(rawPath: String): String {
        val trimmed = rawPath.trim()
        if (trimmed.startsWith("content://")) {
            return try {
                val uri = android.net.Uri.parse(trimmed)
                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                resolveTreeDocId(docId) ?: trimmed
            } catch (_: Exception) {
                trimmed
            }
        }
        if (trimmed.startsWith("/tree/")) {
            val docId = trimmed.removePrefix("/tree/").substringBefore("/document/")
            resolveTreeDocId(docId)?.let { return it }
        }
        return trimmed
    }

    private fun resolveTreeDocId(docId: String): String? {
        if (!docId.contains(":")) return null
        val split = docId.split(":", limit = 2)
        val type = split.getOrNull(0).orEmpty()
        val relativePath = split.getOrNull(1).orEmpty().trim('/')
        return if (type.equals("primary", ignoreCase = true)) {
            val base = Environment.getExternalStorageDirectory().absolutePath
            if (relativePath.isNotEmpty()) "$base/$relativePath" else base
        } else if (type.isNotBlank()) {
            if (relativePath.isNotEmpty()) "/storage/$type/$relativePath" else "/storage/$type"
        } else null
    }

    fun startOrResumeDownload(
        item: DownloadItem,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) {
        val existing = activeJobs[item.id]
        if (existing != null && existing.isActive) {
            return
        }
        activeJobs[item.id]?.cancel()

        val job = scope.launch {
            try {
                val (extractedUrl, extractedHeaders) = com.euthopiar.core.network.PlayerPlaybackNetworking.extractUrlAndInlineHeaders(
                    item.streamUrl,
                    item.headers
                )
                val cleanUrl = sanitizeUrl(extractedUrl)
                val effectiveItem = if (cleanUrl != item.streamUrl || extractedHeaders != item.headers) {
                    item.copy(streamUrl = cleanUrl, headers = extractedHeaders)
                } else item

                val urlWithoutQuery = cleanUrl.substringBefore('?').trim()
                val isTorrent = cleanUrl.startsWith("magnet:", ignoreCase = true) ||
                        cleanUrl.startsWith("torrent://", ignoreCase = true) ||
                        cleanUrl.startsWith("torrent:", ignoreCase = true) ||
                        ((urlWithoutQuery.length == 40 || urlWithoutQuery.length == 64) && urlWithoutQuery.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) ||
                        (urlWithoutQuery.length == 32 && urlWithoutQuery.all { it.uppercaseChar() in 'A'..'Z' || it in '2'..'7' }) ||
                        com.euthopiar.core.p2p.extractP2pStreamRequest(cleanUrl) != null
                val isHls = !isTorrent && (
                    effectiveItem.container == com.euthopiar.core.model.StreamContainer.HLS ||
                    effectiveItem.isM3u8 ||
                    isHlsStream(cleanUrl, effectiveItem.headers)
                )

                val transport = when {
                    isTorrent -> "p2p"
                    isHls -> "hls"
                    else -> "direct"
                }
                runCatching {
                    android.util.Log.i(
                        "DownloadDiag",
                        "engine start id=${effectiveItem.id} transport=$transport host=${safeDiagHost(cleanUrl)} " +
                            "provider=${effectiveItem.provider.orEmpty()} container=${effectiveItem.container} " +
                            "trackers=${effectiveItem.trackers.size} headerKeys=${effectiveItem.headers.keys.sorted()}"
                    )
                }

                when {
                    isTorrent -> downloadTorrentViaP2p(effectiveItem, cleanUrl, onProgress, onCompleted, onError)
                    isHls -> downloadHlsStream(effectiveItem, cleanUrl, onProgress, onCompleted, onError)
                    else -> downloadDirectFile(effectiveItem, cleanUrl, onProgress, onCompleted, onError)
                }
            } catch (e: CancellationException) {
                // User paused or canceled
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Download failed: connection interrupted")
            } finally {
                activeJobs.remove(item.id)
            }
        }

        activeJobs[item.id] = job
    }

    private suspend fun downloadDirectFile(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val queuedTotal = item.totalBytes.takeIf { it > 0L } ?: 0L
        if (directDownloadSemaphore.availablePermits <= 0) {
            onProgress(0L, queuedTotal, 0f, "Queued...")
        } else {
            onProgress(0L, queuedTotal, 0f, "Connecting...")
        }
        directDownloadSemaphore.withPermit {
            onProgress(0L, queuedTotal, 0f, "Connecting...")
            val dir = getDownloadDirectory()
            if (!isDirectoryWritable(dir)) {
                onError("Download folder is not writable")
                return@withPermit
            }
            val safeId = sanitizeFileId(item.id)
            val ext = inferExtension(cleanUrl)
            val safeFilename = sanitizeFilename(item.title)
            val partFile = File(dir, "$safeId.part")
            if (!partFile.exists() && safeId != item.id) {
                val legacyPart = File(dir, "${item.id}.part")
                if (legacyPart.exists()) {
                    try { legacyPart.renameTo(partFile) } catch (_: Exception) {}
                }
            }
            val finalFile = File(dir, "$safeFilename-$safeId.$ext")

            var currentUrl = cleanUrl
            var retryCount = 0
            val maxRetries = 4
            var totalBytes = item.totalBytes.takeIf { it > 0 } ?: 0L
            // Only server-provided Content-Length / Content-Range is valid for premature-EOF detection;
            // UI fallback estimates (e.g. "~2.0 GB") must not falsely reject shorter completed streams.
            var authoritativeTotalBytes = 0L
            var skipRangeOnNextRequest = false
            var disableSegmentedFallback = false
            var isDownloadComplete = false
            var jsonHops = 0
            var highWaterBytes = if (partFile.exists()) partFile.length() else 0L

            var lastProgressUpdateMs = System.currentTimeMillis()
            var bytesReadSinceLastUpdate = 0L

            while (!isDownloadComplete && coroutineContext.isActive) {
                var existingBytes = if (partFile.exists()) partFile.length() else 0L

                if (authoritativeTotalBytes > 0L && existingBytes == authoritativeTotalBytes) {
                    isDownloadComplete = true
                    break
                }

                val requestBuilder = Request.Builder()
                    .url(currentUrl)
                    .header("Accept-Encoding", "identity")

                applyHeaders(requestBuilder, currentUrl, item.headers)

                if (existingBytes > 0L && !skipRangeOnNextRequest) {
                    requestBuilder.header("Range", "bytes=$existingBytes-")
                }
                skipRangeOnNextRequest = false

                var response: Response? = null
                try {
                    response = client.newCall(requestBuilder.build()).execute()
                } catch (e: Exception) {
                    if (!coroutineContext.isActive) {
                        return@withPermit
                    }
                    if (!isNetworkAvailable()) {
                        onError("Waiting for network")
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        val backoffMs = (1000L * (1L shl (retryCount - 1))).coerceAtMost(8000L)
                        delay(backoffMs)
                        continue
                    } else {
                        onError("Download interrupted: connection lost")
                        return@withPermit
                    }
                }

                val resp = response
                val code = resp.code
                val isPartial = code == 206
                val isOk = resp.isSuccessful

                if (code == 416 && existingBytes > 0L) {
                    val rangeTotal = parseContentRangeTotal(resp.header("Content-Range"))
                    resp.close()
                    val knownTotal = rangeTotal.takeIf { it > 0L } ?: authoritativeTotalBytes
                    if (knownTotal > 0L && existingBytes == knownTotal) {
                        isDownloadComplete = true
                        break
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        if (rangeTotal > 0L && existingBytes > rangeTotal) {
                            partFile.delete()
                            existingBytes = 0L
                        } else {
                            skipRangeOnNextRequest = true
                        }
                        continue
                    }
                    val totalDesc = if (knownTotal > 0L) "$knownTotal" else "unknown"
                    onError("Download incomplete: HTTP 416 (received $existingBytes of $totalDesc bytes)")
                    return@withPermit
                }

                if (!isOk && !isPartial) {
                    val errStatusMsg = resp.message
                    resp.close()
                    if ((code == 401 || code == 403 || code == 410) && retryCount < maxRetries) {
                        retryCount++
                        val refreshedUrl = tryRefreshToken(item, currentUrl)
                        if (refreshedUrl != null) {
                            currentUrl = refreshedUrl
                            delay(1000L * retryCount)
                            continue
                        }
                    }
                    val errorMsg = when (code) {
                        402 -> "Payment required or traffic limit reached (HTTP 402)"
                        403 -> "Stream access forbidden or signature expired (HTTP 403)"
                        401 -> "Stream unauthorized (HTTP 401)"
                        404 -> "Video stream not found (HTTP 404)"
                        410 -> "Video stream expired or gone (HTTP 410)"
                        else -> "HTTP Error $code: $errStatusMsg"
                    }
                    if (code == 404 || code == 410 || code == 402) {
                        onError(errorMsg)
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L * retryCount)
                        continue
                    }
                    onError(errorMsg)
                    return@withPermit
                }

                val body = resp.body
                if (body == null) {
                    resp.close()
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L)
                        continue
                    }
                    onError("Empty response body from server")
                    return@withPermit
                }

                val contentType = resp.header("Content-Type")?.lowercase() ?: ""

                // Some sources answer with JSON that points at the video (or explains why there is none).
                val jsonText = try {
                    val head = resp.peekBody(64 * 1024L).string().trimStart()
                    head.takeIf { contentType.contains("json") || it.startsWith("{") }
                } catch (_: Exception) { null }

                if (jsonText != null) {
                    resp.close()
                    val nextUrl = extractMediaUrlFromJson(jsonText)?.let { sanitizeUrl(it) }
                    if (nextUrl == null || nextUrl == currentUrl || jsonHops >= 3) {
                        onError(describeJsonError(jsonText))
                        return@withPermit
                    }
                    jsonHops++
                    currentUrl = nextUrl
                    if (isHlsStream(nextUrl, item.headers)) {
                        downloadHlsStream(item, nextUrl, onProgress, onCompleted, onError)
                        return@withPermit
                    }
                    continue
                }

                // Safety check: If server responded with an HLS playlist instead of direct media
                val isPlaylistResponse = contentType.contains("mpegurl") ||
                        contentType.contains("application/x-mpegurl") ||
                        try {
                            resp.peekBody(512).string().contains("#EXTM3U")
                        } catch (_: Exception) { false }

                if (isPlaylistResponse) {
                    resp.close()
                    downloadHlsStream(item, currentUrl, onProgress, onCompleted, onError)
                    return@withPermit
                }

                // Safety check: Reject web pages (HTML) masquerading as direct video files
                if (contentType.contains("text/html") || contentType.contains("text/plain")) {
                    resp.close()
                    partFile.delete()
                    onError("Source returned a web page instead of a direct video stream.")
                    return@withPermit
                }

                val contentLength = body.contentLength()
                val contentRangeHeader = resp.header("Content-Range")
                val rangeInfo = if (isPartial) parseContentRange(contentRangeHeader) else null
                val contentRangeTotal = rangeInfo?.total ?: 0L

                // Validate Range response:
                // If 206 Partial Content was returned with matching Content-Range start, append to partFile.
                // If 200 OK (or 206 starting at 0) was returned, reset partFile and stream from byte 0.
                // Reject malformed/misaligned Content-Range headers so partFile is never corrupted.
                val appendMode: Boolean
                if (isPartial && existingBytes > 0L) {
                    when {
                        rangeInfo?.start == existingBytes -> {
                            appendMode = true
                        }
                        rangeInfo?.start == 0L -> {
                            partFile.delete()
                            existingBytes = 0L
                            appendMode = false
                        }
                        else -> {
                            resp.close()
                            runCatching {
                                android.util.Log.w(
                                    "DownloadDiag",
                                    "malformed Content-Range id=${item.id} expectedStart=$existingBytes header=${contentRangeHeader ?: "missing"} retry=${retryCount + 1}/$maxRetries"
                                )
                            }
                            if (retryCount < maxRetries) {
                                retryCount++
                                delay(1000L * retryCount)
                                continue
                            }
                            onError("Download failed: invalid Content-Range header (${contentRangeHeader ?: "missing"})")
                            return@withPermit
                        }
                    }
                } else {
                    if (isPartial && existingBytes == 0L && rangeInfo?.start != null && rangeInfo.start > 0L) {
                        resp.close()
                        if (retryCount < maxRetries) {
                            retryCount++
                            skipRangeOnNextRequest = true
                            delay(1000L * retryCount)
                            continue
                        }
                        onError("Download failed: unexpected Content-Range start (${contentRangeHeader ?: "missing"})")
                        return@withPermit
                    }
                    appendMode = false
                    if (existingBytes > 0L) {
                        // Server sent 200 OK instead of 206! Reset partFile to avoid silent data duplication
                        partFile.delete()
                        existingBytes = 0L
                    }
                }

                val serverReportedTotal = when {
                    contentRangeTotal > 0L -> contentRangeTotal
                    isPartial && contentLength > 0L -> existingBytes + contentLength
                    contentLength > 0L -> contentLength
                    else -> 0L
                }
                if (serverReportedTotal > 0L) {
                    val conflictsWithExisting = existingBytes > 0L && serverReportedTotal < existingBytes
                    val shrinksAuthoritative = authoritativeTotalBytes > 0L && serverReportedTotal < authoritativeTotalBytes
                    if (!conflictsWithExisting && !shrinksAuthoritative) {
                        authoritativeTotalBytes = serverReportedTotal
                        totalBytes = serverReportedTotal
                    }
                    val effectiveTotal = authoritativeTotalBytes.takeIf { it > 0L } ?: totalBytes
                    // Fast parallel Range download for large direct files whose server explicitly advertises Accept-Ranges: bytes.
                    // Defer initial 0% progress emit until after checking segmented resume so resuming never flashes 0%.
                    val acceptRangesHeader = resp.header("Accept-Ranges")
                    val etagOrLastMod = resp.header("ETag")?.takeIf { it.isNotBlank() }
                        ?: resp.header("Last-Modified")?.takeIf { it.isNotBlank() }
                    val canTrySegmented = !disableSegmentedFallback &&
                        shouldUseSegmentedDownload(existingBytes, code, acceptRangesHeader, serverReportedTotal) &&
                        hasEnoughDiskSpaceForSegmented(dir, serverReportedTotal)
                    if (canTrySegmented) {
                        val segUrl = resp.request.url.toString()
                        resp.close()
                        val segSuccess = downloadDirectFileSegmented(
                            item = item,
                            initialTargetUrl = segUrl,
                            etagOrLastModified = etagOrLastMod,
                            dir = dir,
                            safeId = safeId,
                            partFile = partFile,
                            totalBytes = serverReportedTotal,
                            onProgress = onProgress,
                            onError = onError
                        )
                        when (segSuccess) {
                            SegmentedDownloadOutcome.COMPLETED -> {
                                isDownloadComplete = true
                                break
                            }
                            SegmentedDownloadOutcome.ABORTED -> {
                                return@withPermit
                            }
                            SegmentedDownloadOutcome.FALLBACK_SINGLE -> {
                                disableSegmentedFallback = true
                                skipRangeOnNextRequest = true
                                continue
                            }
                        }
                    }

                    val initialPct = if (effectiveTotal > 0L) {
                        (existingBytes.toFloat() / effectiveTotal * 100f).coerceIn(0f, 100f)
                    } else 0f
                    onProgress(existingBytes, effectiveTotal, initialPct, "Downloading...")
                }
                runCatching {
                    android.util.Log.i(
                        "DownloadDiag",
                        "http open id=${item.id} code=$code finalHost=${safeDiagHost(resp.request.url.toString())} " +
                            "type=${contentType.ifBlank { "unknown" }} len=$contentLength rangeTotal=$contentRangeTotal append=$appendMode"
                    )
                }

                var bytesReadTotal = existingBytes
                var readError: Exception? = null
                var storageErrorMsg: String? = null

                try {
                    resp.use {
                        body.byteStream().use { input ->
                            java.io.BufferedOutputStream(FileOutputStream(partFile, appendMode), 512 * 1024).use { output ->
                                val buffer = ByteArray(256 * 1024)
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    if (!coroutineContext.isActive) {
                                        output.flush()
                                        return@withPermit
                                    }

                                    output.write(buffer, 0, read)
                                    bytesReadTotal += read
                                    bytesReadSinceLastUpdate += read
                                    if (authoritativeTotalBytes > 0L && bytesReadTotal > authoritativeTotalBytes) {
                                        // Server delivered more bytes than declared (e.g. 32-bit wrapped Content-Length).
                                        authoritativeTotalBytes = 0L
                                    }
                                    if (bytesReadTotal > totalBytes) {
                                        totalBytes = bytesReadTotal
                                    }

                                    val now = System.currentTimeMillis()
                                    val elapsed = now - lastProgressUpdateMs

                                    if (elapsed >= 500L) {
                                        val speedBytesPerSec = if (elapsed > 0) {
                                            (bytesReadSinceLastUpdate * 1000L) / elapsed
                                        } else 0L

                                        val speedStr = formatSpeed(speedBytesPerSec)
                                        val effectiveTotal = authoritativeTotalBytes.takeIf { it > 0L } ?: totalBytes
                                        val percent = if (effectiveTotal > 0L) {
                                            (bytesReadTotal.toFloat() / effectiveTotal * 100f).coerceIn(0f, 100f)
                                        } else 0f

                                        onProgress(bytesReadTotal, effectiveTotal, percent, speedStr)

                                        lastProgressUpdateMs = now
                                        bytesReadSinceLastUpdate = 0L
                                    }
                                }
                                output.flush()
                            }
                        }
                    }
                } catch (ioe: Exception) {
                    if (!coroutineContext.isActive) {
                        return@withPermit
                    }
                    storageErrorMsg = classifyStorageException(ioe)
                    readError = ioe
                }

                if (storageErrorMsg != null) {
                    onError(storageErrorMsg)
                    return@withPermit
                }

                // Check stream result after draining socket:
                val currentFileLength = if (partFile.exists()) partFile.length() else 0L
                if (currentFileLength - highWaterBytes >= FORWARD_PROGRESS_RETRY_RESET_BYTES) {
                    highWaterBytes = currentFileLength
                    retryCount = 0
                }

                if (readError != null) {
                    // Socket read error (e.g. timeout, connection reset, cellular drop)
                    if (!isNetworkAvailable()) {
                        onError("Waiting for network")
                        return@withPermit
                    }
                    if (retryCount < maxRetries) {
                        retryCount++
                        val backoffMs = (1000L * (1L shl (retryCount - 1))).coerceAtMost(8000L)
                        delay(backoffMs)
                        continue
                    } else {
                        onError("Download interrupted: ${readError.localizedMessage ?: "connection lost"}")
                        return@withPermit
                    }
                }

                // Premature EOF detection (only against server-authoritative length, never fallback estimates):
                if (authoritativeTotalBytes > 0L && currentFileLength < authoritativeTotalBytes) {
                    if (retryCount < maxRetries) {
                        retryCount++
                        delay(1000L * retryCount)
                        continue
                    } else {
                        val msg = if (!isNetworkAvailable()) {
                            "Waiting for network"
                        } else {
                            "Download incomplete: connection interrupted ($currentFileLength/$authoritativeTotalBytes bytes)"
                        }
                        onError(msg)
                        return@withPermit
                    }
                }

                isDownloadComplete = true
            }

            if (!isDownloadComplete) {
                return@withPermit
            }

            if (finalFile.exists()) {
                finalFile.delete()
            }
            val targetFile = relocateOrRenamePartFile(partFile, finalFile)

            // Safety check: Ensure downloaded file is valid and non-empty
            if (targetFile.length() < 100 * 1024L) {
                targetFile.delete()
                onError("Download failed: incomplete data received (${targetFile.length()} bytes)")
                return@withPermit
            }

            onCompleted(targetFile.absolutePath, targetFile.length())
        }
    }

    private enum class SegmentedDownloadOutcome {
        COMPLETED,
        FALLBACK_SINGLE,
        ABORTED
    }

    /**
     * Downloads a large direct progressive file using [SEGMENTED_CHUNK_COUNT] concurrent HTTP Range streams.
     * Each chunk is written to its own `.seg.$i.part` file, verified for exact byte length and Content-Range,
     * and merged sequentially only after every chunk succeeds.
     */
    private suspend fun downloadDirectFileSegmented(
        item: DownloadItem,
        initialTargetUrl: String,
        etagOrLastModified: String?,
        dir: File,
        safeId: String,
        partFile: File,
        totalBytes: Long,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onError: (errorMessage: String) -> Unit
    ): SegmentedDownloadOutcome {
        val ranges = computeChunkRanges(totalBytes, SEGMENTED_CHUNK_COUNT)
        if (ranges.size < 2) return SegmentedDownloadOutcome.FALLBACK_SINGLE

        val metaFile = File(dir, "$safeId.seg.meta")
        val chunkFiles = ranges.indices.map { File(dir, "$safeId.seg.$it.part") }
        val activeUrlRef = java.util.concurrent.atomic.AtomicReference(initialTargetUrl)
        val expectedMeta = buildSegmentedMetaKey(item.id, totalBytes, etagOrLastModified, initialTargetUrl)
        val canReuse = metaFile.exists() && runCatching { metaFile.readText() }.getOrNull() == expectedMeta

        fun cleanupChunks() {
            chunkFiles.forEach { runCatching { it.delete() } }
            runCatching { metaFile.delete() }
        }

        if (!canReuse) {
            chunkFiles.forEach { f ->
                if (f.exists() && !runCatching { f.delete() }.getOrDefault(false)) {
                    cleanupChunks()
                    return SegmentedDownloadOutcome.FALLBACK_SINGLE
                }
            }
            runCatching { metaFile.writeText(expectedMeta) }
        }

        // Normalize oversized/corrupt chunk files BEFORE computing initialCompletedBytes so counters never go negative.
        for (idx in ranges.indices) {
            val expectedLen = ranges[idx].second - ranges[idx].first + 1L
            val f = chunkFiles[idx]
            if (f.exists() && f.length() > expectedLen) {
                if (!runCatching { f.delete() }.getOrDefault(false)) {
                    cleanupChunks()
                    return SegmentedDownloadOutcome.FALLBACK_SINGLE
                }
            }
        }

        val initialCompletedBytes = ranges.indices.sumOf { idx ->
            val f = chunkFiles[idx]
            if (f.exists()) f.length() else 0L
        }
        val initialPct = (initialCompletedBytes.toFloat() / totalBytes * 100f).coerceIn(0f, 100f)
        onProgress(initialCompletedBytes, totalBytes, initialPct, "Downloading...")

        val bytesDownloadedAtomic = java.util.concurrent.atomic.AtomicLong(initialCompletedBytes)
        val bytesSinceUpdateAtomic = java.util.concurrent.atomic.AtomicLong(0L)
        val progressLock = Any()
        var lastProgressMs = System.currentTimeMillis()
        val fallbackSignal = java.util.concurrent.atomic.AtomicBoolean(false)
        val storageErrorSignal = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val tokenRefreshLock = kotlinx.coroutines.sync.Mutex()
        var tokenRefreshed = false

        runCatching {
            android.util.Log.i(
                "DownloadDiag",
                "segmented start id=${item.id} chunks=${ranges.size} total=$totalBytes reused=$canReuse host=${safeDiagHost(initialTargetUrl)}"
            )
        }

        coroutineScope {
            val jobs = ranges.mapIndexed { idx, (chunkStart, chunkEnd) ->
                launch(Dispatchers.IO) {
                    val expectedLen = chunkEnd - chunkStart + 1L
                    val chunkFile = chunkFiles[idx]
                    if (chunkFile.exists() && chunkFile.length() == expectedLen) {
                        return@launch
                    }

                    var attempts = 0
                    val maxAttempts = 4
                    var done = false
                    while (!done && attempts < maxAttempts && isActive && !fallbackSignal.get() && storageErrorSignal.get() == null) {
                        attempts++
                        val existingChunkBytes = if (chunkFile.exists()) chunkFile.length() else 0L
                        if (existingChunkBytes == expectedLen) {
                            done = true
                            break
                        }
                        if (existingChunkBytes > expectedLen) {
                            fallbackSignal.set(true)
                            return@launch
                        }
                        val reqStart = chunkStart + existingChunkBytes
                        val reqUrl = activeUrlRef.get()
                        val reqBuilder = Request.Builder()
                            .url(reqUrl)
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                        applyHeaders(reqBuilder, reqUrl, item.headers)
                        // Force raw identity bytes & explicit Range AFTER caller headers so upstream gzip cannot corrupt offsets.
                        reqBuilder.header("Accept-Encoding", "identity")
                        reqBuilder.header("Range", "bytes=$reqStart-$chunkEnd")

                        try {
                            client.newCall(reqBuilder.build()).execute().use { resp ->
                                val code = resp.code
                                if (code == 401 || code == 403 || code == 410) {
                                    val refreshed = tokenRefreshLock.withLock {
                                        if (!tokenRefreshed) {
                                            val candidate = tryRefreshToken(item, reqUrl)
                                            if (candidate != null) {
                                                tokenRefreshed = true
                                                activeUrlRef.set(candidate)
                                                runCatching {
                                                    metaFile.writeText(buildSegmentedMetaKey(item.id, totalBytes, etagOrLastModified, candidate))
                                                }
                                                true
                                            } else false
                                        } else {
                                            activeUrlRef.get() != reqUrl
                                        }
                                    }
                                    if (refreshed && attempts < maxAttempts) {
                                        delay(300L)
                                        return@use
                                    }
                                    fallbackSignal.set(true)
                                    return@launch
                                }
                                if (code == 429 || code == 503) {
                                    if (attempts < maxAttempts) {
                                        val retryAfterSec = resp.header("Retry-After")?.trim()?.toLongOrNull() ?: 1L
                                        delay((retryAfterSec * 1000L).coerceIn(500L, 5000L))
                                        return@use
                                    }
                                    fallbackSignal.set(true)
                                    return@launch
                                }
                                if (code != 206) {
                                    fallbackSignal.set(true)
                                    return@launch
                                }
                                val rangeInfo = parseContentRange(resp.header("Content-Range"))
                                val endValid = rangeInfo?.end != null && rangeInfo.end >= chunkEnd
                                val totalValid = rangeInfo?.total == 0L || rangeInfo?.total == totalBytes
                                if (rangeInfo?.start != reqStart || !endValid || !totalValid) {
                                    fallbackSignal.set(true)
                                    return@launch
                                }
                                val body = resp.body ?: throw IOException("Empty chunk body")
                                val append = existingChunkBytes > 0L
                                java.io.BufferedOutputStream(FileOutputStream(chunkFile, append), 256 * 1024).use { out ->
                                    body.byteStream().use { input ->
                                        val buf = ByteArray(128 * 1024)
                                        var writtenTotal = existingChunkBytes
                                        var read: Int
                                        while (input.read(buf).also { read = it } != -1) {
                                            if (!isActive || fallbackSignal.get() || storageErrorSignal.get() != null) {
                                                out.flush()
                                                return@launch
                                            }
                                            val remaining = expectedLen - writtenTotal
                                            if (remaining <= 0L) break
                                            val toWrite = minOf(read.toLong(), remaining).toInt()
                                            out.write(buf, 0, toWrite)
                                            writtenTotal += toWrite
                                            val totalNow = bytesDownloadedAtomic.addAndGet(toWrite.toLong())
                                            bytesSinceUpdateAtomic.addAndGet(toWrite.toLong())
                                            val now = System.currentTimeMillis()
                                            val shouldEmit = synchronized(progressLock) {
                                                if (now - lastProgressMs >= 450L) {
                                                    val elapsed = (now - lastProgressMs).coerceAtLeast(1L)
                                                    val delta = bytesSinceUpdateAtomic.getAndSet(0L)
                                                    lastProgressMs = now
                                                    elapsed to delta
                                                } else null
                                            }
                                            if (shouldEmit != null) {
                                                val (elapsed, delta) = shouldEmit
                                                val speedBps = (delta * 1000L) / elapsed
                                                val pct = (totalNow.toFloat() / totalBytes * 100f).coerceIn(0f, 100f)
                                                onProgress(totalNow, totalBytes, pct, formatSpeed(speedBps))
                                            }
                                        }
                                        out.flush()
                                    }
                                }
                                if (chunkFile.length() == expectedLen) {
                                    done = true
                                } else if (attempts >= maxAttempts) {
                                    fallbackSignal.set(true)
                                }
                            }
                        } catch (e: Exception) {
                            if (!isActive) return@launch
                            val storageErr = classifyStorageException(e)
                            if (storageErr != null) {
                                storageErrorSignal.compareAndSet(null, storageErr)
                                return@launch
                            }
                            if (attempts >= maxAttempts || !isNetworkAvailable()) {
                                fallbackSignal.set(true)
                                return@launch
                            }
                            delay(400L * attempts)
                        }
                    }
                    if (!done && isActive && storageErrorSignal.get() == null) {
                        fallbackSignal.set(true)
                    }
                }
            }
            jobs.forEach { it.join() }
        }

        storageErrorSignal.get()?.let { msg ->
            onError(msg)
            return SegmentedDownloadOutcome.ABORTED
        }
        if (!currentCoroutineContext().isActive) {
            return SegmentedDownloadOutcome.ABORTED
        }
        if (fallbackSignal.get()) {
            cleanupChunks()
            return SegmentedDownloadOutcome.FALLBACK_SINGLE
        }

        val allValid = ranges.indices.all { idx ->
            val expectedLen = ranges[idx].second - ranges[idx].first + 1L
            chunkFiles[idx].exists() && chunkFiles[idx].length() == expectedLen
        }
        if (!allValid) {
            cleanupChunks()
            return SegmentedDownloadOutcome.FALLBACK_SINGLE
        }

        onProgress(totalBytes, totalBytes, 100f, "Merging...")
        return try {
            java.io.BufferedOutputStream(FileOutputStream(partFile, false), 512 * 1024).use { out ->
                val mergeBuf = ByteArray(256 * 1024)
                for (chunkFile in chunkFiles) {
                    chunkFile.inputStream().use { input ->
                        var read: Int
                        while (input.read(mergeBuf).also { read = it } != -1) {
                            if (!currentCoroutineContext().isActive) {
                                out.flush()
                                runCatching { partFile.delete() }
                                return SegmentedDownloadOutcome.ABORTED
                            }
                            out.write(mergeBuf, 0, read)
                        }
                    }
                }
                out.flush()
            }
            if (partFile.length() != totalBytes) {
                runCatching { partFile.delete() }
                cleanupChunks()
                SegmentedDownloadOutcome.FALLBACK_SINGLE
            } else {
                cleanupChunks()
                SegmentedDownloadOutcome.COMPLETED
            }
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            cleanupChunks()
            val storageErr = classifyStorageException(e)
            if (storageErr != null) {
                onError(storageErr)
                SegmentedDownloadOutcome.ABORTED
            } else {
                SegmentedDownloadOutcome.FALLBACK_SINGLE
            }
        }
    }

    private suspend fun isHlsStream(cleanUrl: String, headers: Map<String, String>): Boolean = withContext(Dispatchers.IO) {
        val lower = cleanUrl.lowercase()
        if (lower.contains(".m3u8") ||
            (lower.contains("workers.dev") && lower.contains("payload=")) ||
            lower.contains("playlist")
        ) {
            return@withContext true
        }

        // Fast probe via range GET to detect #EXTM3U
        try {
            val req = Request.Builder().url(cleanUrl)
            applyHeaders(req, cleanUrl, headers)
            req.header("Range", "bytes=0-511")
            client.newCall(req.build()).execute().use { resp ->
                val contentType = resp.header("Content-Type")?.lowercase() ?: ""
                if (contentType.contains("mpegurl") || contentType.contains("application/x-mpegurl")) {
                    return@withContext true
                }
                val peek = resp.peekBody(512).string()
                if (peek.contains("#EXTM3U")) {
                    return@withContext true
                }
            }
        } catch (_: Exception) {}
        false
    }

    private suspend fun downloadHlsStream(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val dir = getDownloadDirectory()
        if (!isDirectoryWritable(dir)) {
            onError("Download folder is not writable")
            return@withContext
        }
        val safeId = sanitizeFileId(item.id)

        // Initial progress notification
        val initialTotal = if (item.totalBytes > 0L) item.totalBytes else 0L
        onProgress(0L, initialTotal, 0f, "Connecting...")

        // 1. Fetch playlist with transient retry & token refresh support
        val primaryPlaylistFetch = fetchTextWithRetry(item, cleanUrl)
        if (primaryPlaylistFetch == null) {
            onError(if (!isNetworkAvailable()) "Waiting for network" else "Download interrupted: connection lost")
            return@withContext
        }
        val (resolvedPlaylistUrl, playlistText) = primaryPlaylistFetch

        if (playlistText.startsWith("HTTP_ERR:")) {
            val parts = playlistText.removePrefix("HTTP_ERR:").split(":", limit = 2)
            val code = parts.getOrNull(0)?.toIntOrNull() ?: 0
            onError(
                when (code) {
                    401 -> "Stream unauthorized (HTTP 401)"
                    402 -> "Payment required or traffic limit reached (HTTP 402)"
                    403 -> "Stream access forbidden or signature expired (HTTP 403)"
                    404 -> "Video stream not found (HTTP 404)"
                    410 -> "Video stream expired or gone (HTTP 410)"
                    else -> "HTTP Error $code fetching HLS stream"
                }
            )
            return@withContext
        }

        if (playlistText.isBlank() || !playlistText.contains("#EXTM3U")) {
            onError("Invalid HLS playlist response")
            return@withContext
        }

        // 2. If master playlist, resolve video variant and matching demuxed audio renditions
        var selectedStreamInfLine: String? = null
        val audioRenditions = mutableListOf<HlsAudioRendition>()
        var masterVersionLine: String? = null
        var masterHasIndependentSegments = false

        val isMasterPlaylist = playlistText.lineSequence().any {
            it.trim().startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)
        }
        val (mediaPlaylistUrl, subPlaylistText) = if (isMasterPlaylist) {
            val lines = playlistText.lines()
            var selectedSubUrl: String? = null
            var bestBandwidth = -1L
            var matchedExactTarget = false
            val target1080 = item.qualityLabel.contains("1080", ignoreCase = true)
            val target720 = item.qualityLabel.contains("720", ignoreCase = true)
            val target480 = item.qualityLabel.contains("480", ignoreCase = true)

            for (i in lines.indices) {
                val line = lines[i].trim()
                if (line.startsWith("#EXT-X-VERSION:", ignoreCase = true) && masterVersionLine == null) {
                    masterVersionLine = line
                } else if (line.equals("#EXT-X-INDEPENDENT-SEGMENTS", ignoreCase = true)) {
                    masterHasIndependentSegments = true
                }
                if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                    val bw = HLS_BANDWIDTH_REGEX.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val resHeight = HLS_RESOLUTION_HEIGHT_REGEX.find(line)?.groupValues?.get(1)?.toIntOrNull()
                    val is1080 = resHeight == 1080
                    val is720 = resHeight == 720
                    val is480 = resHeight == 480

                    var subLineUrl: String? = null
                    for (j in (i + 1) until lines.size) {
                        val subLine = lines[j].trim()
                        if (subLine.isNotBlank() && !subLine.startsWith("#")) {
                            subLineUrl = resolveHlsUri(resolvedPlaylistUrl, subLine)
                            break
                        }
                    }

                    if (subLineUrl != null) {
                        val exactTargetMatch = (target1080 && is1080) || (target720 && is720) || (target480 && is480)
                        val shouldSelect = when {
                            exactTargetMatch && !matchedExactTarget -> true
                            exactTargetMatch && matchedExactTarget -> bw > bestBandwidth
                            matchedExactTarget -> false
                            selectedSubUrl == null -> true
                            else -> bw > bestBandwidth && !target480
                        }
                        if (shouldSelect) {
                            selectedSubUrl = subLineUrl
                            selectedStreamInfLine = line
                            bestBandwidth = bw
                            if (exactTargetMatch) {
                                matchedExactTarget = true
                            }
                        }
                    }
                }
            }

            // Collect #EXT-X-MEDIA:TYPE=AUDIO renditions matching the selected variant's AUDIO group
            val selectedAudioGroupId = selectedStreamInfLine
                ?.substringAfter(':', "")
                ?.let { parseHlsAttributes(it)["AUDIO"] }
                ?.takeIf { it.isNotBlank() }

            if (selectedAudioGroupId != null) {
                val seenAudioUrls = HashSet<String>()
                var audioIdx = 0
                for (rawLine in lines) {
                    val trimmed = rawLine.trim()
                    if (!trimmed.startsWith("#EXT-X-MEDIA:", ignoreCase = true)) continue
                    val attrs = parseHlsAttributes(trimmed.substringAfter(':', ""))
                    if (!attrs["TYPE"].equals("AUDIO", ignoreCase = true)) continue
                    if (attrs["GROUP-ID"] != selectedAudioGroupId) continue
                    val rawAudioUri = attrs["URI"]?.takeIf { it.isNotBlank() } ?: continue
                    val resolvedAudioUrl = resolveHlsUri(resolvedPlaylistUrl, rawAudioUri)
                    if (!seenAudioUrls.add(resolvedAudioUrl)) continue
                    val name = attrs["NAME"].orEmpty().ifBlank { "Audio ${audioIdx + 1}" }
                    audioRenditions.add(
                        HlsAudioRendition(
                            url = resolvedAudioUrl,
                            groupId = selectedAudioGroupId,
                            name = name,
                            language = attrs["LANGUAGE"]?.takeIf { it.isNotBlank() },
                            channels = attrs["CHANNELS"]?.takeIf { it.isNotBlank() },
                            isDefault = attrs["DEFAULT"].equals("YES", ignoreCase = true),
                            autoSelect = attrs["AUTOSELECT"].equals("YES", ignoreCase = true),
                            subDirName = "audio_$audioIdx"
                        )
                    )
                    audioIdx++
                }
            }

            val targetSubUrl = selectedSubUrl ?: resolvedPlaylistUrl
            val subPlaylistFetch = fetchTextWithRetry(
                item = item,
                initialUrl = targetSubUrl,
                parentQuerySourceUrl = resolvedPlaylistUrl
            )
            if (subPlaylistFetch == null) {
                onError(if (!isNetworkAvailable()) "Waiting for network" else "Download interrupted: connection lost")
                return@withContext
            }
            val (subResolved, text) = subPlaylistFetch
            if (text.startsWith("HTTP_ERR:")) {
                val code = text.removePrefix("HTTP_ERR:").substringBefore(':').toIntOrNull() ?: 0
                onError("HTTP Error $code fetching media segments")
                return@withContext
            }
            subResolved to text
        } else {
            resolvedPlaylistUrl to playlistText
        }

        // Fetch matching demuxed audio playlists before creating/committing media
        val fetchedAudioPlaylists = mutableListOf<Pair<HlsAudioRendition, Pair<String, String>>>()
        for (rendition in audioRenditions) {
            val audioFetch = fetchTextWithRetry(
                item = item,
                initialUrl = rendition.url,
                parentQuerySourceUrl = resolvedPlaylistUrl
            )
            if (audioFetch == null) {
                onError(if (!isNetworkAvailable()) "Waiting for network" else "Download interrupted fetching audio track: ${rendition.name}")
                return@withContext
            }
            val (audioResolvedUrl, audioText) = audioFetch
            if (audioText.startsWith("HTTP_ERR:")) {
                val code = audioText.removePrefix("HTTP_ERR:").substringBefore(':').toIntOrNull() ?: 0
                onError("HTTP Error $code fetching HLS audio track (${rendition.name})")
                return@withContext
            }
            if (audioText.isBlank() || !audioText.contains("#EXTM3U")) {
                onError("Invalid HLS audio playlist response (${rendition.name})")
                return@withContext
            }
            fetchedAudioPlaylists.add(rendition to (audioResolvedUrl to audioText))
        }

        val itemDir = File(dir, safeId)
        if (!itemDir.exists() && safeId != item.id) {
            val legacyDir = File(dir, item.id)
            if (legacyDir.exists()) {
                try { legacyDir.renameTo(itemDir) } catch (_: Exception) {}
            }
        }
        if (!itemDir.exists() && !itemDir.mkdirs()) {
            onError("Unable to create download folder")
            return@withContext
        }

        // 3. Parse and rewrite video + audio media playlists
        val videoParsed = parseHlsMediaPlaylist(subPlaylistText, mediaPlaylistUrl)
        if (videoParsed.segments.isEmpty()) {
            onError("No video segments found in HLS stream")
            return@withContext
        }

        val parsedAudioTracks = mutableListOf<Pair<HlsAudioRendition, HlsParsedPlaylist>>()
        val audioPlaylistUrlBySubDir = HashMap<String, String>()
        for ((rendition, fetched) in fetchedAudioPlaylists) {
            val (audioResolvedUrl, audioText) = fetched
            val parsedAudio = parseHlsMediaPlaylist(audioText, audioResolvedUrl)
            if (parsedAudio.segments.isEmpty()) {
                onError("No audio segments found in HLS audio track (${rendition.name})")
                return@withContext
            }
            val audioDir = File(itemDir, rendition.subDirName)
            if (!audioDir.exists() && !audioDir.mkdirs()) {
                onError("Unable to create audio download folder")
                return@withContext
            }
            audioPlaylistUrlBySubDir[rendition.subDirName] = audioResolvedUrl
            parsedAudioTracks.add(rendition to parsedAudio)
        }

        // Download all init maps and encryption keys (fail loudly if any is missing)
        for (initEntry in videoParsed.initMaps) {
            val err = downloadHlsAssetWithRetry(
                item, initEntry, File(itemDir, initEntry.localName), "init map ${initEntry.localName}",
                parentPlaylistUrl = mediaPlaylistUrl,
                masterPlaylistUrl = resolvedPlaylistUrl
            )
            if (err != null) {
                onError(err)
                return@withContext
            }
        }
        for (keyEntry in videoParsed.keys) {
            val err = downloadHlsAssetWithRetry(
                item, keyEntry, File(itemDir, keyEntry.localName), "encryption key ${keyEntry.localName}",
                parentPlaylistUrl = mediaPlaylistUrl,
                masterPlaylistUrl = resolvedPlaylistUrl
            )
            if (err != null) {
                onError(err)
                return@withContext
            }
        }
        for ((rendition, parsedAudio) in parsedAudioTracks) {
            val audioDir = File(itemDir, rendition.subDirName)
            val audioParentUrl = audioPlaylistUrlBySubDir[rendition.subDirName]
            for (initEntry in parsedAudio.initMaps) {
                val err = downloadHlsAssetWithRetry(
                    item, initEntry, File(audioDir, initEntry.localName),
                    "audio init map ${rendition.subDirName}/${initEntry.localName}",
                    parentPlaylistUrl = audioParentUrl,
                    masterPlaylistUrl = resolvedPlaylistUrl
                )
                if (err != null) {
                    onError(err)
                    return@withContext
                }
            }
            for (keyEntry in parsedAudio.keys) {
                val err = downloadHlsAssetWithRetry(
                    item, keyEntry, File(audioDir, keyEntry.localName),
                    "audio encryption key ${rendition.subDirName}/${keyEntry.localName}",
                    parentPlaylistUrl = audioParentUrl,
                    masterPlaylistUrl = resolvedPlaylistUrl
                )
                if (err != null) {
                    onError(err)
                    return@withContext
                }
            }
        }

        val segmentTasks = mutableListOf<HlsSegmentTask>()
        var taskIdx = 0
        for (seg in videoParsed.segments) {
            segmentTasks.add(HlsSegmentTask(itemDir, seg, taskIdx++, mediaPlaylistUrl))
        }
        for ((rendition, parsedAudio) in parsedAudioTracks) {
            val audioDir = File(itemDir, rendition.subDirName)
            val audioParentUrl = audioPlaylistUrlBySubDir[rendition.subDirName] ?: resolvedPlaylistUrl
            for (seg in parsedAudio.segments) {
                segmentTasks.add(HlsSegmentTask(audioDir, seg, taskIdx++, audioParentUrl))
            }
        }

        val totalSegments = segmentTasks.size
        var totalBytesDownloaded = 0L

        // Pre-count already downloaded assets & segments for resume
        videoParsed.initMaps.forEach { totalBytesDownloaded += File(itemDir, it.localName).takeIf { f -> f.exists() }?.length() ?: 0L }
        videoParsed.keys.forEach { totalBytesDownloaded += File(itemDir, it.localName).takeIf { f -> f.exists() }?.length() ?: 0L }
        for ((rendition, parsedAudio) in parsedAudioTracks) {
            val audioDir = File(itemDir, rendition.subDirName)
            parsedAudio.initMaps.forEach { totalBytesDownloaded += File(audioDir, it.localName).takeIf { f -> f.exists() }?.length() ?: 0L }
            parsedAudio.keys.forEach { totalBytesDownloaded += File(audioDir, it.localName).takeIf { f -> f.exists() }?.length() ?: 0L }
        }
        for (task in segmentTasks) {
            val segFile = File(task.targetDir, task.entry.localName)
            if (segFile.exists()) {
                totalBytesDownloaded += segFile.length()
            }
        }

        val completedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val downloadedBytesAtomic = java.util.concurrent.atomic.AtomicLong(totalBytesDownloaded)
        val bytesSinceUpdateAtomic = java.util.concurrent.atomic.AtomicLong(0L)
        val progressLock = Any()
        var lastProgressMs = System.currentTimeMillis()
        val errorSignal = java.util.concurrent.atomic.AtomicReference<String?>(null)

        val semaphore = kotlinx.coroutines.sync.Semaphore(HLS_CONCURRENCY)

        coroutineScope {
            val jobs = segmentTasks.map { task ->
                launch(Dispatchers.IO) {
                    if (!isActive || errorSignal.get() != null) return@launch

                    val localSegName = task.entry.localName
                    val byteRange = task.entry.byteRange
                    val segFile = File(task.targetDir, localSegName)
                    val existingValid = segFile.exists() && segFile.length() > 0L &&
                        (byteRange == null || segFile.length() == byteRange.length)
                    if (existingValid) {
                        completedCount.incrementAndGet()
                        return@launch
                    }

                    semaphore.withPermit {
                        if (!isActive || errorSignal.get() != null) return@withPermit

                        var segUrl = sanitizeUrl(task.entry.url)
                        var triedInheritedQuery = false
                        var attempts = 0
                        var success = false

                        while (attempts < 3 && !success && isActive && errorSignal.get() == null) {
                            attempts++
                            try {
                                val segReq = Request.Builder().url(segUrl)
                                applyHeaders(segReq, segUrl, item.headers)
                                segReq.header("Accept-Encoding", "identity")
                                if (byteRange != null) {
                                    segReq.header("Range", "bytes=${byteRange.start}-${byteRange.end}")
                                }

                                client.newCall(segReq.build()).execute().use { segResp ->
                                    if (segResp.code == 403 && !triedInheritedQuery && attempts < 3) {
                                        val inherited = inheritQueryParams(segUrl, task.parentPlaylistUrl)
                                            .takeIf { it != segUrl }
                                            ?: inheritQueryParams(segUrl, resolvedPlaylistUrl)
                                                .takeIf { it != segUrl }
                                        if (inherited != null) {
                                            segUrl = inherited
                                            triedInheritedQuery = true
                                            throw java.io.IOException("HTTP 403 fetching segment ${task.globalIndex}; retrying with inherited query params")
                                        }
                                    }
                                    if (!segResp.isSuccessful && segResp.code != 206) {
                                        throw java.io.IOException("HTTP ${segResp.code} fetching segment ${task.globalIndex} from $segUrl")
                                    }
                                    val body = segResp.body ?: throw java.io.IOException("Empty segment body")
                                    val partSeg = File(task.targetDir, "$localSegName.part")
                                    partSeg.outputStream().use { fos ->
                                        if (byteRange != null) {
                                            if (segResp.code == 206) {
                                                val segRange = parseContentRange(segResp.header("Content-Range"))
                                                if (segRange?.start != null && segRange.start != byteRange.start) {
                                                    throw java.io.IOException(
                                                        "Segment byte-range mismatch: expected ${byteRange.start}, got ${segRange.start}"
                                                    )
                                                }
                                                body.byteStream().copyTo(fos)
                                            } else {
                                                val copied = copyByteRangeFromStream(
                                                    input = body.byteStream(),
                                                    output = fos,
                                                    start = byteRange.start,
                                                    length = byteRange.length
                                                )
                                                if (copied != byteRange.length) {
                                                    throw java.io.IOException(
                                                        "Short byte-range segment read: got $copied of ${byteRange.length} bytes"
                                                    )
                                                }
                                            }
                                        } else {
                                            body.byteStream().copyTo(fos)
                                        }
                                    }
                                    val validPart = partSeg.length() > 0L &&
                                        (byteRange == null || partSeg.length() == byteRange.length)
                                    if (validPart) {
                                        if (!partSeg.renameTo(segFile)) {
                                            partSeg.copyTo(segFile, overwrite = true)
                                            partSeg.delete()
                                        }
                                        val downloadedSize = segFile.length()
                                        downloadedBytesAtomic.addAndGet(downloadedSize)
                                        bytesSinceUpdateAtomic.addAndGet(downloadedSize)
                                        success = true
                                    } else {
                                        partSeg.delete()
                                        throw java.io.IOException("Empty or incomplete segment file")
                                    }
                                }
                            } catch (e: Exception) {
                                val storageErr = classifyStorageException(e)
                                if (storageErr != null) {
                                    errorSignal.compareAndSet(null, storageErr)
                                    return@withPermit
                                }
                                if (attempts >= 3) {
                                    val msg = if (!isNetworkAvailable()) {
                                        "Waiting for network"
                                    } else {
                                        "Failed to download segment ${task.globalIndex + 1}/$totalSegments: ${e.localizedMessage ?: "connection interrupted"}"
                                    }
                                    errorSignal.compareAndSet(null, msg)
                                    return@withPermit
                                }
                                delay(400L * attempts)
                            }
                        }

                        val done = completedCount.incrementAndGet()
                        val now = System.currentTimeMillis()
                        synchronized(progressLock) {
                            val elapsed = now - lastProgressMs
                            if (elapsed >= 300L || done == totalSegments) {
                                val bytesSince = bytesSinceUpdateAtomic.getAndSet(0L)
                                val speedBytesPerSec = if (elapsed > 0) (bytesSince * 1000L) / elapsed else 0L
                                val speedStr = formatSpeed(speedBytesPerSec)
                                val currentTotal = downloadedBytesAtomic.get()
                                val percent = ((done.toFloat() / totalSegments) * 100f).coerceIn(0f, 100f)
                                val estimatedTotal = if (done > 0) {
                                    ((currentTotal.toDouble() / done) * totalSegments).toLong().coerceAtLeast(currentTotal)
                                } else if (item.totalBytes > 0L) {
                                    item.totalBytes
                                } else {
                                    currentTotal
                                }

                                onProgress(currentTotal, estimatedTotal, percent, speedStr)
                                lastProgressMs = now
                            }
                        }
                    }
                }
            }
            jobs.joinAll()
        }

        val finalError = errorSignal.get()
        if (finalError != null) {
            onError(finalError)
            return@withContext
        }
        totalBytesDownloaded = downloadedBytesAtomic.get()

        val playlistFile = File(itemDir, "index.m3u8")
        if (parsedAudioTracks.isEmpty()) {
            // Single-playlist output when variant has no separate #EXT-X-MEDIA:TYPE=AUDIO
            val finalPlaylistContent = normalizeDownloadedHlsPlaylistToVod(videoParsed.rewrittenText)
            writeTextAtomically(playlistFile, finalPlaylistContent)
        } else {
            // Multivariant offline layout: index.m3u8 -> video.m3u8 + audio_<idx>/index.m3u8
            val videoPlaylistFile = File(itemDir, "video.m3u8")
            writeTextAtomically(videoPlaylistFile, normalizeDownloadedHlsPlaylistToVod(videoParsed.rewrittenText))

            for ((rendition, parsedAudio) in parsedAudioTracks) {
                val audioPlaylistFile = File(File(itemDir, rendition.subDirName), "index.m3u8")
                writeTextAtomically(audioPlaylistFile, normalizeDownloadedHlsPlaylistToVod(parsedAudio.rewrittenText))
            }

            val masterContent = buildLocalMasterPlaylist(
                versionLine = masterVersionLine,
                hasIndependentSegments = masterHasIndependentSegments,
                selectedStreamInfLine = selectedStreamInfLine,
                audioRenditions = parsedAudioTracks.map { it.first }
            )
            writeTextAtomically(playlistFile, normalizeDownloadedHlsPlaylistToVod(masterContent))
        }

        onCompleted(playlistFile.absolutePath, totalBytesDownloaded)
    }

    private fun parseHlsMediaPlaylist(playlistText: String, mediaPlaylistUrl: String): HlsParsedPlaylist {
        val isFmp4 = playlistText.contains("#EXT-X-MAP:", ignoreCase = true) ||
            playlistText.contains(".m4s", ignoreCase = true) ||
            playlistText.contains(".mp4", ignoreCase = true)
        val segExt = when {
            isFmp4 -> "m4s"
            playlistText.contains(".aac", ignoreCase = true) -> "aac"
            playlistText.contains(".mp3", ignoreCase = true) -> "mp3"
            else -> "ts"
        }

        val outPlaylist = StringBuilder()
        val initMaps = mutableListOf<HlsAssetEntry>()
        val initMapIndex = HashMap<Pair<String, ByteRangeSpec?>, String>()
        val keys = mutableListOf<HlsAssetEntry>()
        val keyIndex = HashMap<String, String>()
        val segments = mutableListOf<HlsAssetEntry>()
        val nextOffsetByUrl = HashMap<String, Long>()

        var segCounter = 0
        var keyCounter = 0
        var mapCounter = 0
        var pendingByteRangeRaw: String? = null

        for (line in playlistText.lines()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("#EXT-X-KEY", ignoreCase = true) && !trimmed.contains("METHOD=NONE", ignoreCase = true) -> {
                    val match = HLS_URI_ATTR_REGEX.find(trimmed)
                    val uriGroup = match?.groups?.get(1)
                    if (uriGroup != null) {
                        val rawKeyUri = uriGroup.value
                        val resolvedKeyUrl = resolveHlsUri(mediaPlaylistUrl, rawKeyUri)
                        val localKeyName = keyIndex.getOrPut(resolvedKeyUrl) {
                            val name = "key_${keyCounter++}.bin"
                            keys.add(HlsAssetEntry(url = resolvedKeyUrl, localName = name))
                            name
                        }
                        outPlaylist.appendLine(trimmed.replaceRange(uriGroup.range, localKeyName))
                    } else {
                        outPlaylist.appendLine(trimmed)
                    }
                }
                trimmed.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val match = HLS_URI_ATTR_REGEX.find(trimmed)
                    val uriGroup = match?.groups?.get(1)
                    if (uriGroup != null) {
                        val rawMapUri = uriGroup.value
                        val resolvedMapUrl = resolveHlsUri(mediaPlaylistUrl, rawMapUri)
                        val mapAttrs = parseHlsAttributes(trimmed.substringAfter(':', ""))
                        val mapByteRange = mapAttrs["BYTERANGE"]?.let { parseHlsByteRange(it, 0L) }
                        val localMapName = initMapIndex.getOrPut(resolvedMapUrl to mapByteRange) {
                            val name = "init_${mapCounter++}.mp4"
                            initMaps.add(HlsAssetEntry(url = resolvedMapUrl, localName = name, byteRange = mapByteRange))
                            name
                        }
                        var rewritten = trimmed.replaceRange(uriGroup.range, localMapName)
                        if (mapByteRange != null) {
                            rewritten = rewritten.replace(HLS_BYTERANGE_ATTR_REGEX, "")
                        }
                        outPlaylist.appendLine(rewritten)
                    } else {
                        outPlaylist.appendLine(trimmed)
                    }
                }
                trimmed.startsWith("#EXT-X-BYTERANGE:", ignoreCase = true) -> {
                    pendingByteRangeRaw = trimmed.substringAfter(':', "")
                }
                trimmed.startsWith("#EXT-X-PLAYLIST-TYPE", ignoreCase = true) ||
                    trimmed.startsWith("#EXT-X-ENDLIST", ignoreCase = true) -> {
                    // Handled at finalize
                }
                trimmed.isBlank() -> {
                    // skip blank lines
                }
                trimmed.startsWith("#") -> {
                    outPlaylist.appendLine(trimmed)
                }
                else -> {
                    val resolvedSegUrl = resolveHlsUri(mediaPlaylistUrl, trimmed)
                    val byteRange = pendingByteRangeRaw?.let { raw ->
                        val nextOffset = nextOffsetByUrl[resolvedSegUrl] ?: 0L
                        parseHlsByteRange(raw, nextOffset)?.also { parsed ->
                            nextOffsetByUrl[resolvedSegUrl] = parsed.end + 1L
                        }
                    }
                    pendingByteRangeRaw = null
                    val localSegName = "seg_%05d.$segExt".format(segCounter++)
                    segments.add(HlsAssetEntry(url = resolvedSegUrl, localName = localSegName, byteRange = byteRange))
                    outPlaylist.appendLine(localSegName)
                }
            }
        }

        return HlsParsedPlaylist(
            rewrittenText = outPlaylist.toString(),
            initMaps = initMaps,
            keys = keys,
            segments = segments
        )
    }

    private suspend fun downloadHlsAssetWithRetry(
        item: DownloadItem,
        asset: HlsAssetEntry,
        targetFile: File,
        label: String,
        parentPlaylistUrl: String? = null,
        masterPlaylistUrl: String? = null
    ): String? {
        val byteRange = asset.byteRange
        val existingValid = targetFile.exists() && targetFile.length() > 0L &&
            (byteRange == null || targetFile.length() == byteRange.length)
        if (existingValid) return null

        var assetUrl = sanitizeUrl(asset.url)
        var triedInheritedQuery = false
        var lastError: Exception? = null
        for (attempt in 1..3) {
            try {
                val req = Request.Builder().url(assetUrl)
                applyHeaders(req, assetUrl, item.headers)
                req.header("Accept-Encoding", "identity")
                if (byteRange != null) {
                    req.header("Range", "bytes=${byteRange.start}-${byteRange.end}")
                }
                client.newCall(req.build()).execute().use { resp ->
                    if (resp.code == 403 && !triedInheritedQuery && attempt < 3) {
                        val inherited = parentPlaylistUrl?.let { inheritQueryParams(assetUrl, it) }?.takeIf { it != assetUrl }
                            ?: masterPlaylistUrl?.let { inheritQueryParams(assetUrl, it) }?.takeIf { it != assetUrl }
                        if (inherited != null) {
                            assetUrl = inherited
                            triedInheritedQuery = true
                            throw IOException("HTTP 403 fetching HLS $label; retrying with inherited query params")
                        }
                    }
                    if (!resp.isSuccessful && resp.code != 206) {
                        throw IOException("HTTP ${resp.code} fetching HLS $label")
                    }
                    val body = resp.body ?: throw IOException("Empty body fetching HLS $label")
                    val partFile = File(targetFile.parentFile, "${targetFile.name}.part")
                    partFile.outputStream().use { fos ->
                        if (byteRange != null) {
                            if (resp.code == 206) {
                                val rangeInfo = parseContentRange(resp.header("Content-Range"))
                                if (rangeInfo?.start != null && rangeInfo.start != byteRange.start) {
                                    throw IOException("HLS $label byte-range mismatch: expected ${byteRange.start}, got ${rangeInfo.start}")
                                }
                                body.byteStream().copyTo(fos)
                            } else {
                                val copied = copyByteRangeFromStream(body.byteStream(), fos, byteRange.start, byteRange.length)
                                if (copied != byteRange.length) {
                                    throw IOException("Short HLS $label byte-range read: got $copied of ${byteRange.length} bytes")
                                }
                            }
                        } else {
                            body.byteStream().copyTo(fos)
                        }
                    }
                    val valid = partFile.length() > 0L && (byteRange == null || partFile.length() == byteRange.length)
                    if (!valid) {
                        partFile.delete()
                        throw IOException("Empty or incomplete HLS $label")
                    }
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    return null
                }
            } catch (e: Exception) {
                val storageErr = classifyStorageException(e)
                if (storageErr != null) return storageErr
                lastError = e
                if (attempt < 3) {
                    delay(400L * attempt)
                }
            }
        }
        return if (!isNetworkAvailable()) {
            "Waiting for network"
        } else {
            "Failed to download HLS $label: ${lastError?.localizedMessage ?: "connection interrupted"}"
        }
    }

    private fun copyByteRangeFromStream(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        start: Long,
        length: Long
    ): Long {
        var remainingToSkip = start
        val skipBuf = ByteArray(16 * 1024)
        while (remainingToSkip > 0L) {
            val toRead = minOf(skipBuf.size.toLong(), remainingToSkip).toInt()
            val skipped = input.read(skipBuf, 0, toRead)
            if (skipped == -1) return 0L
            remainingToSkip -= skipped
        }
        var remainingToCopy = length
        var totalCopied = 0L
        val copyBuf = ByteArray(64 * 1024)
        while (remainingToCopy > 0L) {
            val toRead = minOf(copyBuf.size.toLong(), remainingToCopy).toInt()
            val read = input.read(copyBuf, 0, toRead)
            if (read == -1) break
            output.write(copyBuf, 0, read)
            totalCopied += read
            remainingToCopy -= read
        }
        return totalCopied
    }

    private fun buildLocalMasterPlaylist(
        versionLine: String?,
        hasIndependentSegments: Boolean,
        selectedStreamInfLine: String?,
        audioRenditions: List<HlsAudioRendition>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        if (!versionLine.isNullOrBlank()) {
            sb.appendLine(versionLine)
        }
        if (hasIndependentSegments) {
            sb.appendLine("#EXT-X-INDEPENDENT-SEGMENTS")
        }

        val primaryIdx = audioRenditions.indexOfFirst { it.isDefault }.takeIf { it >= 0 }
            ?: audioRenditions.indexOfFirst { it.autoSelect }.takeIf { it >= 0 }
            ?: 0
        val groupId = audioRenditions.first().groupId

        audioRenditions.forEachIndexed { idx, r ->
            val attrs = mutableListOf(
                "TYPE=AUDIO",
                """GROUP-ID="${r.groupId.replace("\"", "")}"""",
                """NAME="${r.name.replace("\"", "")}"""",
                "DEFAULT=${if (idx == primaryIdx) "YES" else "NO"}",
                "AUTOSELECT=${if (idx == primaryIdx || r.autoSelect) "YES" else "NO"}"
            )
            r.language?.let { attrs.add("""LANGUAGE="${it.replace("\"", "")}"""") }
            r.channels?.let { attrs.add("""CHANNELS="${it.replace("\"", "")}"""") }
            attrs.add("""URI="${r.subDirName}/index.m3u8"""")
            sb.appendLine("#EXT-X-MEDIA:${attrs.joinToString(",")}")
        }

        val origAttrs = selectedStreamInfLine
            ?.substringAfter(':', "")
            ?.let { parseHlsAttributes(it) }
            .orEmpty()
        val streamAttrs = mutableListOf<String>()
        origAttrs["BANDWIDTH"]?.let { streamAttrs.add("BANDWIDTH=$it") }
        origAttrs["AVERAGE-BANDWIDTH"]?.let { streamAttrs.add("AVERAGE-BANDWIDTH=$it") }
        origAttrs["RESOLUTION"]?.let { streamAttrs.add("RESOLUTION=$it") }
        origAttrs["FRAME-RATE"]?.let { streamAttrs.add("FRAME-RATE=$it") }
        origAttrs["CODECS"]?.let { streamAttrs.add("""CODECS="$it"""") }
        streamAttrs.add("""AUDIO="${groupId.replace("\"", "")}"""")

        sb.appendLine("#EXT-X-STREAM-INF:${streamAttrs.joinToString(",")}")
        sb.appendLine("video.m3u8")
        return sb.toString()
    }

    private fun writeTextAtomically(targetFile: File, content: String) {
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        tmpFile.writeText(content)
        if (!tmpFile.renameTo(targetFile)) {
            targetFile.writeText(content)
            tmpFile.delete()
        }
    }

    private fun applyHeaders(builder: Request.Builder, url: String, itemHeaders: Map<String, String>) {
        val lower = url.lowercase()
        val isPreSignedCloud = lower.contains("r2.cloudflarestorage.com") ||
                lower.contains(".r2.dev") ||
                lower.contains("googleusercontent.com") ||
                lower.contains("storage.googleapis.com") ||
                lower.contains(".amazonaws.com")
        val stripAuth = com.euthopiar.core.network.PlayerPlaybackNetworking.shouldStripAuthorization(url)

        // Ensure default User-Agent
        builder.header("User-Agent", itemHeaders["User-Agent"] ?: com.euthopiar.core.network.AppUserAgent.get(context))

        if (isPreSignedCloud || stripAuth) {
            // Cloudflare R2, AWS S3, and GCS pre-signed URLs break with HTTP 403/400 when unsolicited Referer, Origin, or Authorization headers are attached
            itemHeaders.forEach { (k, v) ->
                val isExcluded = k.equals("Referer", ignoreCase = true) ||
                        k.equals("Origin", ignoreCase = true) ||
                        (stripAuth && k.equals("Authorization", ignoreCase = true))
                if (!isExcluded) {
                    builder.header(k, v)
                }
            }
            return
        }

        // Apply all headers passed from the plugin/stream source
        itemHeaders.forEach { (k, v) -> builder.header(k, v) }
    }

    private suspend fun tryRefreshToken(item: DownloadItem, staleUrl: String): String? {
        val scraperId = item.scraperId ?: item.provider ?: return null
        return try {
            val refreshable = com.euthopiar.core.streams.RefreshableSource(
                scraperId = scraperId,
                mediaType = item.mediaType ?: if (item.isTvSeries) "tv" else "movie",
                videoId = item.mediaId,
                season = item.seasonNumber,
                episode = item.episodeNumber,
                quality = item.qualityLabel,
                initialUrl = staleUrl,
                initialHeaders = item.headers
            )
            val newUrl = refreshable.refreshOnExpiredToken(staleUrl)
            if (newUrl != null && newUrl != staleUrl) {
                DownloadRepository.getInstance(context).updateDownloadUrl(item.id, newUrl, refreshable.currentHeaders)
                newUrl
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.w("DownloadEngine", "Token refresh error: ${e.message}")
            null
        }
    }

    private suspend fun downloadTorrentViaP2p(
        item: DownloadItem,
        cleanUrl: String,
        onProgress: (bytesDownloaded: Long, totalBytes: Long, percent: Float, speed: String) -> Unit,
        onCompleted: (finalFilePath: String, totalBytes: Long) -> Unit,
        onError: (errorMessage: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val p2pRequest = com.euthopiar.core.p2p.extractP2pStreamRequest(
            rawUrl = cleanUrl,
            defaultFileIdx = null,
            defaultSeason = item.seasonNumber,
            defaultEpisode = item.episodeNumber,
            trackers = item.trackers
        ) ?: run {
            onError("Invalid torrent magnet or info hash")
            return@withContext
        }

        com.euthopiar.core.p2p.P2pStreamingEngine.initialize(context)

        val dir = getDownloadDirectory()
        if (!isDirectoryWritable(dir)) {
            onError("Download folder is not writable")
            return@withContext
        }
        val safeId = sanitizeFileId(item.id)
        val safeFilename = sanitizeFilename(item.title)
        val ext = inferExtension(p2pRequest.filename ?: item.title)
        val finalFile = File(dir, "$safeFilename-$safeId.$ext")

        onProgress(0L, 0L, 0f, "Queued...")

        p2pDownloadSemaphore.withPermit {
            try {
                onProgress(0L, 0L, 0f, "Connecting peers...")
                val downloadedFile = com.euthopiar.core.p2p.P2pStreamingEngine.downloadFileDirect(
                    request = p2pRequest,
                    destinationFile = finalFile,
                    onProgress = onProgress,
                    isCancelled = { !coroutineContext.isActive }
                )
                if (downloadedFile.exists() && downloadedFile.length() > 0L) {
                    onCompleted(downloadedFile.absolutePath, downloadedFile.length())
                } else {
                    onError("P2P download incomplete or empty")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val storageErr = classifyStorageException(e)
                when {
                    storageErr != null -> onError(storageErr)
                    !isNetworkAvailable() -> onError("Waiting for network")
                    else -> onError("P2P download interrupted: ${e.message}")
                }
            }
        }
    }

    fun pauseDownload(id: String) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)
    }

    suspend fun downloadCompanionAudio(
        downloadId: String,
        url: String,
        headers: Map<String, String>
    ): File = withContext(Dispatchers.IO) {
        require(url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            "Audio source must be a direct HTTP stream"
        }
        require(!url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)) {
            "Audio playlists are not supported as companion downloads"
        }

        val (resolvedUrl, inlineHeaders) =
            com.euthopiar.core.network.PlayerPlaybackNetworking.extractUrlAndInlineHeaders(url, headers)
        val request = Request.Builder()
            .url(resolvedUrl)
            .apply {
                com.euthopiar.core.network.PlayerPlaybackNetworking.sanitizeHeaders(inlineHeaders)
                    .forEach { (name, value) -> header(name, value) }
            }
            .build()
        val dir = getDownloadDirectory()
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Unable to create download directory")
        val safeId = sanitizeFileId(downloadId)
        val partialFile = File(dir, "${safeId}_audio.part")
        val audioFile = File(dir, "${safeId}_audio.audio")
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Audio source returned HTTP ${response.code}")
                val body = response.body ?: throw IOException("Audio source returned an empty response")
                val contentType = body.contentType()?.toString()?.lowercase().orEmpty()
                if (contentType.startsWith("video/") ||
                    contentType.contains("mpegurl") ||
                    contentType.contains("dash+xml")
                ) {
                    throw IOException("Provider returned a video stream instead of audio-only audio")
                }
                body.byteStream().use { input ->
                    FileOutputStream(partialFile).use { output ->
                        input.copyTo(output, 256 * 1024)
                        output.fd.sync()
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            if (partialFile.length() <= 0L) throw IOException("Audio source returned an empty file")
            if (audioFile.exists() && !audioFile.delete()) throw IOException("Unable to replace companion audio")
            if (!partialFile.renameTo(audioFile)) throw IOException("Unable to save companion audio")
            audioFile
        } catch (error: Throwable) {
            partialFile.delete()
            throw error
        }
    }

    fun removeDownload(id: String, streamUrl: String? = null) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)

        try {
            val dir = getDownloadDirectory()
            val safeId = sanitizeFileId(id)
            val files = dir.listFiles() ?: return
            for (file in files) {
                val name = file.name
                val matchesSafe = name == safeId || name.startsWith("$safeId.") || name.endsWith("-$safeId") || name.contains("-$safeId.")
                val matchesRaw = name == id || name.startsWith("$id.") || name.endsWith("-$id") || name.contains("-$id.")
                if (matchesSafe || matchesRaw) {
                    if (file.isDirectory) file.deleteRecursively() else file.delete()
                }
            }

            // Clean up corresponding P2P workdir if stream was a torrent
            val p2pRequest = streamUrl?.let { com.euthopiar.core.p2p.extractP2pStreamRequest(it) }
            val canonicalHash = p2pRequest?.infoHash?.let { com.euthopiar.core.p2p.canonicalP2pInfoHash(it) }
            if (canonicalHash != null) {
                val workDir = File(dir, ".p2p_work_$canonicalHash")
                if (workDir.exists()) {
                    workDir.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            // Ignore file deletion errors
        }
    }

    fun cleanupOrphanedP2pWorkDirs(activeCanonicalHashes: Set<String>, targetDir: File? = null): Int {
        var deletedCount = 0
        try {
            val dir = targetDir ?: getDownloadDirectory()
            val files = dir.listFiles() ?: return 0
            for (file in files) {
                if (file.isDirectory && file.name.startsWith(".p2p_work_")) {
                    val hash = file.name.removePrefix(".p2p_work_")
                    if (hash !in activeCanonicalHashes) {
                        if (file.deleteRecursively()) {
                            deletedCount++
                        }
                    }
                }
            }
        } catch (_: Exception) {}
        return deletedCount
    }

    fun isDownloading(id: String): Boolean {
        return activeJobs[id]?.isActive == true
    }

    private fun sanitizeUrl(url: String): String = Companion.sanitizeUrl(url)

    private fun inferExtension(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains(".mkv") -> "mkv"
            lower.contains(".mp4") -> "mp4"
            lower.contains(".webm") -> "webm"
            lower.contains(".ts") -> "ts"
            else -> "mkv"
        }
    }

    private fun sanitizeFilename(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9.-]"), "_").take(40)
    }

    private suspend fun fetchTextWithRetry(
        item: DownloadItem,
        initialUrl: String,
        maxRetries: Int = 3,
        parentQuerySourceUrl: String? = null
    ): Pair<String, String>? {
        var currentUrl = sanitizeUrl(initialUrl)
        var attempts = 0
        var lastHttpError: Pair<Int, String>? = null
        var triedInheritedQuery = false
        while (attempts < maxRetries && currentCoroutineContext().isActive) {
            attempts++
            var retryWithRefresh = false
            try {
                val req = Request.Builder().url(currentUrl)
                applyHeaders(req, currentUrl, item.headers)
                client.newCall(req.build()).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string() ?: ""
                        return resp.request.url.toString() to body
                    }
                    val code = resp.code
                    lastHttpError = code to resp.message
                    if (code == 403 && !triedInheritedQuery && !parentQuerySourceUrl.isNullOrBlank() && attempts < maxRetries) {
                        val inherited = inheritQueryParams(currentUrl, parentQuerySourceUrl)
                        if (inherited != currentUrl) {
                            currentUrl = inherited
                            triedInheritedQuery = true
                            retryWithRefresh = true
                        }
                    }
                    if (!retryWithRefresh && (code == 401 || code == 403 || code == 410) && attempts < maxRetries) {
                        val refreshed = tryRefreshToken(item, currentUrl)
                        if (refreshed != null) {
                            currentUrl = sanitizeUrl(refreshed)
                            retryWithRefresh = true
                        }
                    }
                    if (!retryWithRefresh && code in listOf(401, 402, 403, 404, 410)) {
                        return currentUrl to "HTTP_ERR:$code:${resp.message}"
                    }
                }
            } catch (_: Exception) {
                if (!isNetworkAvailable()) {
                    return null
                }
            }
            if (attempts < maxRetries) {
                delay(if (retryWithRefresh) 400L * attempts else 600L * attempts)
            }
        }
        return lastHttpError?.let { (code, msg) -> currentUrl to "HTTP_ERR:$code:$msg" }
    }

    private fun parseContentRangeTotal(headerValue: String?): Long {
        return parseContentRange(headerValue)?.total ?: 0L
    }

    private fun classifyStorageException(error: Throwable): String? {
        if (error is SecurityException) {
            return "Storage permission denied: ${error.localizedMessage ?: "cannot write file"}"
        }
        if (error is FileNotFoundException || error is IOException) {
            val msg = error.message?.lowercase().orEmpty()
            return when {
                msg.contains("enospc") || msg.contains("no space left") ->
                    "Insufficient storage space on device"
                msg.contains("eacces") || msg.contains("eperm") || msg.contains("permission denied") || msg.contains("operation not permitted") || msg.contains("erofs") || msg.contains("read-only") ->
                    "Storage write denied (${error.localizedMessage ?: "unwritable folder"})"
                else -> null
            }
        }
        return null
    }

    private fun relocateOrRenamePartFile(partFile: File, finalFile: File): File {
        if (partFile.renameTo(finalFile)) {
            return finalFile
        }
        return try {
            partFile.copyTo(finalFile, overwrite = true)
            partFile.delete()
            finalFile
        } catch (_: Exception) {
            partFile
        }
    }

    private fun safeDiagHost(url: String): String {
        if (url.startsWith("magnet:", ignoreCase = true)) return "magnet"
        if (url.startsWith("torrent:", ignoreCase = true)) return "torrent"
        return runCatching { URI(url).host?.lowercase().orEmpty().ifBlank { "unknown" } }.getOrDefault("invalid")
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val mb = bytesPerSec / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format("%.1f MB/s", mb)
        } else {
            val kb = bytesPerSec / 1024.0
            String.format("%.0f KB/s", kb)
        }
    }
}
