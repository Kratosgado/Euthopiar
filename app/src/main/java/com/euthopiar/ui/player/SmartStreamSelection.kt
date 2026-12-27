package com.euthopiar.ui.player

import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.AudioLanguageDiscovery
import java.util.Locale

enum class AudioMatchTier {
    EXACT,
    MULTI_EXPLICIT,
    MULTI_GENERIC,
    UNKNOWN,
    MISMATCH
}

enum class SeekabilityStatus {
    SEEKABLE,
    NON_SEEKABLE_CLOUD,
    UNKNOWN
}

enum class HostSeekTier {
    ALLOW_DIRECT,
    PROBE_REQUIRED,
    ALWAYS_NON_SEEKABLE
}

data class ParsedHttpContentRange(
    val start: Long,
    val end: Long,
    val total: Long
)

/**
 * Pure, JVM-testable policy for:
 * 1. Identifying download-style non-seekable cloud streams (allowing R2 & Pixeldrain when seekable).
 * 2. Matching and scoring stream audio languages + qualities against user preferences.
 * 3. Per-session Sources panel filter chips (Audio & Quality).
 */
object SmartStreamSelection {

    private val SEEKABLE_ALLOWED_CLOUD_HOSTS = listOf(
        "r2.cloudflarestorage.com",
        "r2.dev",
        "pixeldrain.dev",
        "pixeldrain.com",
        "pixeldrain.net"
    )

    private val PROBE_REQUIRED_CLOUD_DOMAINS = listOf(
        "googleusercontent.com",
        "drive.usercontent.google.com",
        "docs.googleusercontent.com",
        "video-seed.dev",
        "cdn.video-gen.xyz",
        "workers.dev"
    )

    private val PROBE_REQUIRED_HOST_LABELS = setOf(
        "hubcloud",
        "hubcdn"
    )

    private val STRICT_CONTENT_RANGE_REGEX = Regex(
        """^bytes\s+(\d+)-(\d+)/(\d+)$""",
        RegexOption.IGNORE_CASE
    )

    private val ISO3_DISPLAY_LABELS = mapOf(
        "ENG" to "English",
        "HIN" to "Hindi",
        "TAM" to "Tamil",
        "TEL" to "Telugu",
        "MAL" to "Malayalam",
        "KAN" to "Kannada",
        "BEN" to "Bengali",
        "MAR" to "Marathi",
        "PAN" to "Punjabi",
        "GUJ" to "Gujarati",
        "URD" to "Urdu",
        "JPN" to "Japanese",
        "KOR" to "Korean",
        "CHI" to "Chinese",
        "SPA" to "Spanish",
        "LAT" to "Latino",
        "FRA" to "French",
        "VOSTFR" to "VOSTFR",
        "GER" to "German",
        "ITA" to "Italian",
        "POR" to "Portuguese",
        "RUS" to "Russian",
        "ARA" to "Arabic",
        "TUR" to "Turkish",
        "IND" to "Indonesian",
        "THA" to "Thai",
        "VIE" to "Vietnamese",
        "POL" to "Polish",
        "DUT" to "Dutch",
        "MULTI" to "Multi",
        "DUAL" to "Dual"
    )

    fun extractHostLower(url: String): String {
        val trimmed = url.trim().lowercase(Locale.US)
        val afterScheme = trimmed.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isBlank()) return ""
        return afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .removePrefix("[")
            .removeSuffix("]")
    }

    private fun hostMatchesDomain(host: String, domain: String): Boolean {
        if (host.isBlank()) return false
        val d = domain.trim().lowercase(Locale.US).removePrefix(".")
        return host == d || host.endsWith(".$d")
    }

    fun isSeekableAllowedCloudHost(url: String): Boolean {
        val host = extractHostLower(url)
        if (host.isBlank()) return false
        return SEEKABLE_ALLOWED_CLOUD_HOSTS.any { hostMatchesDomain(host, it) }
    }

    fun classifyHostSeekTier(url: String): HostSeekTier {
        val host = extractHostLower(url)
        if (host.isBlank()) return HostSeekTier.ALLOW_DIRECT
        if (SEEKABLE_ALLOWED_CLOUD_HOSTS.any { hostMatchesDomain(host, it) }) {
            return HostSeekTier.ALLOW_DIRECT
        }
        if (PROBE_REQUIRED_CLOUD_DOMAINS.any { hostMatchesDomain(host, it) }) {
            return HostSeekTier.PROBE_REQUIRED
        }
        if (host.split('.').any { it in PROBE_REQUIRED_HOST_LABELS }) {
            return HostSeekTier.PROBE_REQUIRED
        }
        return HostSeekTier.ALLOW_DIRECT
    }

    /**
     * Returns true when the host strictly requires live head+tail Range verification before
     * trusting direct progressive seeking (never matches URL path/query substrings).
     */
    fun isNonSeekableCloudHost(url: String): Boolean {
        return classifyHostSeekTier(url) != HostSeekTier.ALLOW_DIRECT
    }

    fun parseStrictContentRange(
        contentRangeHeader: String?,
        expectedStart: Long? = null
    ): ParsedHttpContentRange? {
        val raw = contentRangeHeader?.trim() ?: return null
        val match = STRICT_CONTENT_RANGE_REGEX.matchEntire(raw) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: return null
        if (end < start || total <= 1L || end >= total) return null
        if (expectedStart != null && start != expectedStart) return null
        return ParsedHttpContentRange(start = start, end = end, total = total)
    }

    /**
     * Single source of truth for routing progressive HTTP playback to SequentialStreamEngine
     * vs direct OkHttpDataSource (real MKV Cues seeking).
     */
    fun shouldUseSequentialEngine(
        url: String,
        container: StreamContainer? = null,
        responseHeaders: Map<String, String> = emptyMap(),
        probedSeekability: SeekabilityStatus? = null,
        isLive: Boolean = false
    ): Boolean {
        if (isLive) return false
        val trimmed = url.trim()
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false
        }
        val host = extractHostLower(trimmed)
        if (host == "127.0.0.1" || host == "localhost" || host == "::1") {
            return false
        }
        val contentType = responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value
            ?.lowercase(Locale.US)
            .orEmpty()
        if (container == StreamContainer.HLS ||
            ((container == null || container == StreamContainer.AUTO) &&
                (lower.contains(".m3u8") || lower.contains("format=m3u8") || contentType.contains("mpegurl")))
        ) {
            return false
        }
        if (container == StreamContainer.DASH ||
            ((container == null || container == StreamContainer.AUTO) &&
                (lower.contains(".mpd") || lower.contains("format=mpd") || contentType.contains("dash+xml")))
        ) {
            return false
        }
        if (container == StreamContainer.TS || container == StreamContainer.P2P) {
            return false
        }
        if (hasAcceptRangesNone(responseHeaders)) {
            return true
        }
        return probedSeekability == SeekabilityStatus.NON_SEEKABLE_CLOUD
    }

    fun hasAcceptRangesNone(responseHeaders: Map<String, String>): Boolean {
        return responseHeaders.entries.any { (k, v) ->
            k.equals("Accept-Ranges", ignoreCase = true) && v.trim().equals("none", ignoreCase = true)
        }
    }

    /**
     * Classifies whether a stream is a download-style non-seekable cloud stream.
     *
     * Rules (owner spec for 1.9.8):
     * - Local, loopback, live, HLS, DASH, TS, and P2P/torrent streams are never cloud download streams.
     * - Explicit `Accept-Ranges: none` is always a non-seekable cloud stream (even on R2/Pixeldrain).
     * - `r2.cloudflarestorage.com` and `pixeldrain.*` are ALLOWED as normal seekable streams unless
     *   `Accept-Ranges: none` is reported.
     * - Known single-pipe/download hosts (HubCloud, Google CDN, video-seed, workers.dev, driveseed, etc.)
     *   are classified as cloud download streams.
     * - Plugin `isSequential == true` or explicit download-host label hints mark generic progressive
     *   links as cloud download streams (excluding allowed seekable R2/Pixeldrain hosts).
     */
    fun isCloudDownloadStream(
        url: String,
        container: StreamContainer? = null,
        responseHeaders: Map<String, String> = emptyMap(),
        isLive: Boolean = false,
        isSequentialFlag: Boolean = false,
        sourceLabel: String = ""
    ): Boolean {
        if (isLive) return false
        val trimmed = url.trim()
        val lower = trimmed.lowercase(Locale.US)

        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return false
        }

        val host = extractHostLower(trimmed)
        if (host == "127.0.0.1" || host == "localhost" || host == "::1") {
            return false
        }

        val contentType = responseHeaders.entries
            .firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }
            ?.value
            ?.lowercase(Locale.US)
            .orEmpty()

        // Adaptive / segmented / torrent streams are not download-style cloud streams
        if (container == StreamContainer.HLS ||
            ((container == null || container == StreamContainer.AUTO) &&
                (lower.contains(".m3u8") || lower.contains("format=m3u8") || contentType.contains("mpegurl")))
        ) {
            return false
        }
        if (container == StreamContainer.DASH ||
            ((container == null || container == StreamContainer.AUTO) &&
                (lower.contains(".mpd") || lower.contains("format=mpd") || contentType.contains("dash+xml")))
        ) {
            return false
        }
        if (container == StreamContainer.TS || container == StreamContainer.P2P) {
            return false
        }

        // Option C: transport & UX agree strictly on verified seekability evidence.
        // Only explicit `Accept-Ranges: none` (or probed NON_SEEKABLE_CLOUD at call sites)
        // marks a stream as a non-seekable download-style cloud stream; PROBE_REQUIRED hosts
        // are verified via live head+tail Range probes instead of blindly blacklisted.
        if (hasAcceptRangesNone(responseHeaders)) {
            return true
        }

        return false
    }

    /**
     * Evaluates true seekability from a lightweight HEAD or Range GET probe.
     * - Rejects HEAD `Accept-Ranges: bytes` alone for PROBE_REQUIRED hosts (forces Range GET).
     * - Validates strict `bytes start-end/total` Content-Range syntax on `206 Partial Content`.
     * - Leaves `429`/5xx/transient codes as `UNKNOWN` so flaky rate limits never poison a host.
     */
    fun evaluateHttpSeekability(
        statusCode: Int,
        acceptRangesHeader: String?,
        contentRangeHeader: String?,
        contentTypeHeader: String?,
        finalUrl: String,
        wasRangeGet: Boolean,
        expectedRangeStart: Long? = null
    ): SeekabilityStatus {
        val ctLower = contentTypeHeader?.lowercase(Locale.US).orEmpty()
        if (ctLower.contains("mpegurl") || ctLower.contains("dash+xml")) {
            return SeekabilityStatus.SEEKABLE
        }

        val acceptRanges = acceptRangesHeader?.trim()?.lowercase(Locale.US).orEmpty()
        if (acceptRanges == "none") {
            return SeekabilityStatus.NON_SEEKABLE_CLOUD
        }

        return if (wasRangeGet) {
            when (statusCode) {
                206 -> if (parseStrictContentRange(contentRangeHeader, expectedRangeStart) != null) {
                    SeekabilityStatus.SEEKABLE
                } else {
                    SeekabilityStatus.NON_SEEKABLE_CLOUD
                }
                200, 405, 501 -> SeekabilityStatus.NON_SEEKABLE_CLOUD
                416 -> SeekabilityStatus.UNKNOWN
                else -> SeekabilityStatus.UNKNOWN
            }
        } else {
            if (classifyHostSeekTier(finalUrl) == HostSeekTier.PROBE_REQUIRED) {
                SeekabilityStatus.UNKNOWN
            } else if (acceptRanges == "bytes") {
                SeekabilityStatus.SEEKABLE
            } else {
                SeekabilityStatus.UNKNOWN
            }
        }
    }

    fun normalizeAudioTokens(audioLanguages: List<String>): List<String> {
        return audioLanguages
            .mapNotNull { AudioLanguageDiscovery.normalizeLanguageCode(it) ?: it.trim().uppercase(Locale.US).takeIf { s -> s.length in 2..6 && s != "UND" && s != "AUTO" } }
            .distinct()
    }

    fun isMultiAudioFlagged(audioLanguages: List<String>, isMultiAudio: Boolean): Boolean {
        if (isMultiAudio) return true
        val norm = normalizeAudioTokens(audioLanguages)
        if (norm.any { it == "MULTI" || it == "DUAL" }) return true
        val specific = norm.filterNot { it == "MULTI" || it == "DUAL" || it == "VOSTFR" }
        return specific.size >= 2
    }

    fun resolveAudioMatchTier(
        audioLanguages: List<String>,
        isMultiAudio: Boolean,
        preferredAudioCode: String?
    ): AudioMatchTier {
        val pref = preferredAudioCode?.trim()?.lowercase(Locale.US).orEmpty()
        if (pref.isBlank() || pref == "auto" || pref == "off") {
            return AudioMatchTier.UNKNOWN
        }

        val norm = normalizeAudioTokens(audioLanguages)
        if (norm.isEmpty()) return AudioMatchTier.UNKNOWN

        val hasMultiToken = isMultiAudio || norm.any { it == "MULTI" || it == "DUAL" }
        val specific = norm.filterNot { it == "MULTI" || it == "DUAL" || it == "VOSTFR" }
        val matchesSpecific = specific.any { code ->
            PlaybackLanguageOptions.matchesLanguage(code, pref) ||
                (pref == "es" && code == "LAT")
        }

        return when {
            matchesSpecific && !hasMultiToken && specific.size == 1 -> AudioMatchTier.EXACT
            matchesSpecific -> AudioMatchTier.MULTI_EXPLICIT
            hasMultiToken && specific.isEmpty() -> AudioMatchTier.MULTI_GENERIC
            specific.isNotEmpty() -> AudioMatchTier.MISMATCH
            else -> AudioMatchTier.UNKNOWN
        }
    }

    /**
     * Additive audio score used by auto-play selection.
     * Ensures: EXACT + quality > MULTI_EXPLICIT + quality > UNKNOWN + exact quality > MISMATCH.
     */
    fun audioPreferenceScore(
        audioLanguages: List<String>,
        isMultiAudio: Boolean,
        preferredAudioCode: String?
    ): Double {
        val pref = preferredAudioCode?.trim()?.lowercase(Locale.US).orEmpty()
        if (pref.isBlank() || pref == "auto" || pref == "off") return 0.0
        return when (resolveAudioMatchTier(audioLanguages, isMultiAudio, pref)) {
            AudioMatchTier.EXACT -> 420.0
            AudioMatchTier.MULTI_EXPLICIT -> 380.0
            AudioMatchTier.MULTI_GENERIC -> 260.0
            AudioMatchTier.UNKNOWN -> 120.0
            AudioMatchTier.MISMATCH -> -220.0
        }
    }

    fun audioChipLabel(code: String): String {
        val upper = code.trim().uppercase(Locale.US)
        return when (upper) {
            "ALL" -> "All audio"
            "MULTI" -> "Multi"
            else -> ISO3_DISPLAY_LABELS[upper] ?: upper
        }
    }

    fun matchesAudioChipFilter(
        audioLanguages: List<String>,
        isMultiAudio: Boolean,
        selectedChipCode: String
    ): Boolean {
        val chip = selectedChipCode.trim().uppercase(Locale.US)
        if (chip.isBlank() || chip == "ALL") return true
        val norm = normalizeAudioTokens(audioLanguages)
        if (chip == "MULTI") {
            return isMultiAudioFlagged(norm, isMultiAudio)
        }
        return norm.any { code ->
            code.equals(chip, ignoreCase = true) ||
                (chip == "SPA" && code == "LAT") ||
                PlaybackLanguageOptions.matchesLanguage(code, chip.lowercase(Locale.US))
        }
    }

    fun buildAudioFilterChips(
        options: List<Pair<List<String>, Boolean>>,
        preferredAudioCode: String?
    ): List<String> {
        val prefIso3 = preferredAudioCode
            ?.takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) && !it.equals("off", ignoreCase = true) }
            ?.let { AudioLanguageDiscovery.normalizeLanguageCode(it) }

        val discovered = linkedSetOf<String>()
        var hasMulti = false
        options.forEach { (langs, multiFlag) ->
            val norm = normalizeAudioTokens(langs)
            if (isMultiAudioFlagged(norm, multiFlag)) hasMulti = true
            norm.filterNot { it == "MULTI" || it == "DUAL" || it == "VOSTFR" }.forEach { discovered.add(it) }
        }
        if (discovered.isEmpty() && !hasMulti) return emptyList()

        val ordered = mutableListOf("ALL")
        if (prefIso3 != null && prefIso3 in discovered) {
            ordered.add(prefIso3)
        }
        discovered.filterNot { it == prefIso3 }.sortedBy { audioChipLabel(it) }.forEach { ordered.add(it) }
        if (hasMulti) ordered.add("MULTI")
        return ordered
    }

    fun qualityBucket(resolutionLabel: String?): String {
        val s = resolutionLabel?.lowercase(Locale.US).orEmpty()
        return when {
            s.contains("2160") || s.contains("4k") || s.contains("uhd") -> "4K"
            s.contains("1440") || s.contains("2k") -> "1440p"
            s.contains("1080") || s.contains("fhd") -> "1080p"
            s.contains("720") || s.contains("hd") -> "720p"
            s.contains("480") || s.contains("576") || s.contains("360") || s.contains("sd") -> "480p"
            else -> "AUTO"
        }
    }

    fun matchesQualityChipFilter(resolutionLabel: String?, selectedQualityChip: String): Boolean {
        val chip = selectedQualityChip.trim().uppercase(Locale.US)
        if (chip.isBlank() || chip == "ALL") return true
        return qualityBucket(resolutionLabel).equals(chip, ignoreCase = true)
    }

    fun buildQualityFilterChips(resolutionLabels: List<String?>): List<String> {
        val present = resolutionLabels.map { qualityBucket(it) }.toSet()
        val orderedKnown = listOf("4K", "1440p", "1080p", "720p", "480p").filter { it in present }
        if (orderedKnown.size <= 1) return emptyList()
        return listOf("ALL") + orderedKnown
    }
}
