package com.euthopiar.data.badges

import android.content.Context
import com.euthopiar.core.network.DohDns
import com.euthopiar.core.streams.CompiledStreamBadgeRuleset
import com.euthopiar.core.streams.StreamBadgeEngine
import com.euthopiar.core.streams.StreamBadgePackJson
import com.euthopiar.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages user-configured Xperience / FR-Badges / Fusion stream badge JSON packs.
 *
 * Performance & anti-lag guarantee:
 * - Manifests are downloaded, validated (capped at 2 MB), cached on disk, and compiled into
 *   [CompiledStreamBadgeRuleset] ONCE on a background thread whenever the user adds/removes/toggles
 *   a pack (either from Appearance Settings or via Addon installation).
 * - Stream lists pre-compute matched badges whenever streams load or [activeRuleset] updates;
 *   Compose rows never execute regexes during scrolling.
 */
class StreamBadgeManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = PreferencesRepository.getInstance(appContext)
    private val cacheDir = File(appContext.filesDir, "stream_badges")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val versionCounter = AtomicInteger(0)

    private val _installedUrls = MutableStateFlow<List<String>>(emptyList())
    val installedUrls: StateFlow<List<String>> = _installedUrls.asStateFlow()

    private val _isEnabled = MutableStateFlow(true)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _activeRuleset = MutableStateFlow(CompiledStreamBadgeRuleset.EMPTY)
    val activeRuleset: StateFlow<CompiledStreamBadgeRuleset> = _activeRuleset.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    @Volatile
    private var warmedUp = false

    fun warmUp() {
        if (warmedUp) return
        warmedUp = true
        scope.launch {
            reloadFromDiskAndPreferences()
        }
    }

    suspend fun reloadFromDiskAndPreferences() = mutex.withLock {
        val enabled = runCatching { prefs.streamBadgesEnabled.first() }.getOrDefault(true)
        val urls = runCatching { prefs.streamBadgeUrls.first() }.getOrDefault(emptyList())
        _isEnabled.value = enabled
        _installedUrls.value = urls

        if (!enabled || urls.isEmpty()) {
            _activeRuleset.value = CompiledStreamBadgeRuleset.EMPTY
            return@withLock
        }

        val parsed = ArrayList<Pair<String, StreamBadgePackJson>>(urls.size)
        val missingNetwork = ArrayList<String>()
        for (url in urls) {
            val cached = readCachedJson(url)
            val pack = cached?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }
            if (pack != null) {
                parsed.add(url to pack)
            } else {
                missingNetwork.add(url)
            }
        }

        if (parsed.isNotEmpty()) {
            compileAndPublish(parsed)
        }
        if (missingNetwork.isNotEmpty()) {
            for (url in missingNetwork) {
                val fetched = fetchManifestJson(url).getOrNull() ?: continue
                val pack = StreamBadgeEngine.parsePackJson(fetched.second).getOrNull() ?: continue
                writeCachedJson(url, fetched.second)
                parsed.add(url to pack)
            }
            compileAndPublish(parsed)
        }
    }

    suspend fun setEnabled(enabled: Boolean) {
        prefs.setStreamBadgesEnabled(enabled)
        _isEnabled.value = enabled
        reloadFromDiskAndPreferences()
    }

    /**
     * Installs or updates a stream badge pack URL (supports direct `.json`, GitHub repo `.git`,
     * or GitHub `/blob/` links) and immediately compiles it off the main thread.
     */
    suspend fun addOrUpdatePack(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanInput = rawUrl.trim()
        val candidates = StreamBadgeEngine.normalizeBadgeManifestUrls(cleanInput)
        if (candidates.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http(s) badge JSON or GitHub URL."))
        }

        _isLoading.value = true
        _lastError.value = null
        try {
            val fetchRes = fetchManifestJson(cleanInput)
            if (fetchRes.isFailure) {
                val msg = fetchRes.exceptionOrNull()?.message ?: "Failed to download badge pack."
                _lastError.value = msg
                return@withContext Result.failure(IllegalStateException(msg))
            }
            val (resolvedUrl, rawJson) = fetchRes.getOrThrow()
            val pack = StreamBadgeEngine.parsePackJson(rawJson).getOrElse { err ->
                val msg = err.message ?: "Invalid badge pack JSON format."
                _lastError.value = msg
                return@withContext Result.failure(IllegalArgumentException(msg))
            }

            writeCachedJson(resolvedUrl, rawJson)

            val updatedUrls = mutex.withLock {
                val current = prefs.streamBadgeUrls.first().toMutableList()
                val existingIdx = current.indexOfFirst { it.equals(resolvedUrl, ignoreCase = true) || it.equals(cleanInput, ignoreCase = true) }
                if (existingIdx >= 0) current[existingIdx] = resolvedUrl else current.add(resolvedUrl)
                prefs.setStreamBadgeUrls(current)
                prefs.setStreamBadgesEnabled(true)
                _installedUrls.value = current
                _isEnabled.value = true
                current
            }

            val parsed = updatedUrls.mapNotNull { u ->
                if (u.equals(resolvedUrl, ignoreCase = true)) {
                    u to pack
                } else {
                    readCachedJson(u)?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }?.let { u to it }
                }
            }
            compileAndPublish(parsed)
            val title = StreamBadgeEngine.derivePackTitle(resolvedUrl, pack)
            Result.success("Added $title (${pack.allRules.count { it.isEnabled }} badges)")
        } finally {
            _isLoading.value = false
        }
    }

    /**
     * Installs an already-downloaded raw badge JSON detected during Stremio addon installation,
     * avoiding a second network fetch.
     */
    suspend fun installPreFetchedPack(url: String, rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        val pack = StreamBadgeEngine.parsePackJson(rawJson).getOrElse { err ->
            return@withContext Result.failure(err)
        }
        val cleanUrl = StreamBadgeEngine.normalizeBadgeManifestUrls(url).firstOrNull() ?: url.trim()
        writeCachedJson(cleanUrl, rawJson)
        val updatedUrls = mutex.withLock {
            val current = prefs.streamBadgeUrls.first().toMutableList()
            if (current.none { it.equals(cleanUrl, ignoreCase = true) }) {
                current.add(cleanUrl)
            }
            prefs.setStreamBadgeUrls(current)
            prefs.setStreamBadgesEnabled(true)
            _installedUrls.value = current
            _isEnabled.value = true
            current
        }
        val parsed = updatedUrls.mapNotNull { u ->
            if (u.equals(cleanUrl, ignoreCase = true)) u to pack
            else readCachedJson(u)?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }?.let { u to it }
        }
        compileAndPublish(parsed)
        val title = StreamBadgeEngine.derivePackTitle(cleanUrl, pack)
        Result.success("Installed stream badge pack: $title (${pack.allRules.count { it.isEnabled }} badges)")
    }

    suspend fun removePack(url: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = prefs.streamBadgeUrls.first().filterNot { it.equals(url, ignoreCase = true) }
            prefs.setStreamBadgeUrls(updated)
            _installedUrls.value = updated
            runCatching { cacheFileFor(url).delete() }
            if (!_isEnabled.value || updated.isEmpty()) {
                _activeRuleset.value = CompiledStreamBadgeRuleset.EMPTY
                return@withLock
            }
            val parsed = updated.mapNotNull { u ->
                readCachedJson(u)?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }?.let { u to it }
            }
            compileAndPublish(parsed)
        }
    }

    suspend fun refreshAllPacks(): Result<String> = withContext(Dispatchers.IO) {
        val urls = mutex.withLock { prefs.streamBadgeUrls.first() }
        if (urls.isEmpty()) return@withContext Result.success("No badge packs installed.")
        _isLoading.value = true
        _lastError.value = null
        try {
            val parsed = ArrayList<Pair<String, StreamBadgePackJson>>(urls.size)
            var refreshedCount = 0
            for (url in urls) {
                val res = fetchManifestJson(url)
                val body = res.getOrNull()?.second
                val pack = body?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }
                if (pack != null && body != null) {
                    writeCachedJson(url, body)
                    parsed.add(url to pack)
                    refreshedCount++
                } else {
                    readCachedJson(url)?.let { StreamBadgeEngine.parsePackJson(it).getOrNull() }?.let { parsed.add(url to it) }
                }
            }
            if (_isEnabled.value) {
                compileAndPublish(parsed)
            }
            if (refreshedCount == 0) {
                val err = "Could not refresh badge packs right now."
                _lastError.value = err
                Result.failure(IllegalStateException(err))
            } else {
                Result.success("Refreshed $refreshedCount badge pack${if (refreshedCount == 1) "" else "s"}")
            }
        } finally {
            _isLoading.value = false
        }
    }

    private suspend fun compileAndPublish(parsed: List<Pair<String, StreamBadgePackJson>>) {
        val compiled = withContext(Dispatchers.Default) {
            StreamBadgeEngine.compilePacks(parsed, version = versionCounter.incrementAndGet())
        }
        _activeRuleset.value = compiled
    }

    private fun fetchManifestJson(rawUrl: String): Result<Pair<String, String>> {
        val candidates = StreamBadgeEngine.normalizeBadgeManifestUrls(rawUrl)
        var lastErr: Throwable? = null
        for (url in candidates) {
            val attempt = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "Euthopiar/1.9.8")
                    .build()
                DohDns.metadataClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} while loading badge pack.")
                    }
                    val body = resp.body ?: throw IllegalStateException("Empty badge pack response.")
                    val contentLen = body.contentLength()
                    if (contentLen > StreamBadgeEngine.MAX_MANIFEST_BYTES) {
                        throw IllegalStateException("Badge pack exceeds 2 MB safety limit.")
                    }
                    val bytes = readUpToBytes(body.byteStream(), StreamBadgeEngine.MAX_MANIFEST_BYTES + 1)
                    if (bytes.size > StreamBadgeEngine.MAX_MANIFEST_BYTES) {
                        throw IllegalStateException("Badge pack exceeds 2 MB safety limit.")
                    }
                    url to bytes.toString(Charsets.UTF_8)
                }
            }
            if (attempt.isSuccess) return attempt
            lastErr = attempt.exceptionOrNull()
        }
        return Result.failure(lastErr ?: IllegalStateException("Could not download badge pack."))
    }

    private fun readUpToBytes(stream: java.io.InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < limit) {
            val n = stream.read(buf, 0, minOf(buf.size, limit - total))
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    private fun cacheFileFor(url: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.trim().lowercase().toByteArray(Charsets.UTF_8))
            .take(8)
            .joinToString("") { "%02x".format(it) }
        return File(cacheDir, "pack_$digest.json")
    }

    private fun readCachedJson(url: String): String? = runCatching {
        val file = cacheFileFor(url)
        if (!file.isFile || file.length() == 0L || file.length() > StreamBadgeEngine.MAX_MANIFEST_BYTES) null
        else file.readText(Charsets.UTF_8)
    }.getOrNull()

    private fun writeCachedJson(url: String, content: String) {
        runCatching {
            if (!cacheDir.exists()) cacheDir.mkdirs()
            cacheFileFor(url).writeText(content, Charsets.UTF_8)
        }
    }

    companion object {
        const val PRESET_FR_BADGES_URL = "https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/badges.json"
        const val PRESET_FR_BADGES_FROST_URL = "https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/badges-frost.json"

        @Volatile
        private var instance: StreamBadgeManager? = null

        fun getInstance(context: Context): StreamBadgeManager {
            return instance ?: synchronized(this) {
                instance ?: StreamBadgeManager(context).also { instance = it }
            }
        }
    }
}
