package com.euthopiar.core.streams

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Pre-Playback Audio Language Discovery Engine (3 Tiers).
 *
 * Tier 1 (Zero-IO, 0ms): Parse Unicode flag emojis, scene tokens (DUAL, MULTI, HIN, LAT, TAM, TEL, VOSTFR),
 * and expand DUAL using TMDB original_language.
 * Tier 2 (HLS Master Playlist Probe): Fetch .m3u8 master playlist (<32KB text), parse #EXT-X-MEDIA:TYPE=AUDIO,
 * and cache in-memory for 60s.
 * Tier 3 (Range Probe): For direct progressive MP4/MKV streams, probe Range 0-65535 parsing MKV EBML tracks or MP4 moov/mdhd.
 */
object AudioLanguageDiscovery {

    private val hlsCache = ConcurrentHashMap<String, Pair<Long, List<String>>>()
    private const val HLS_CACHE_TTL_MS = 60_000L

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val flagEmojiMap = mapOf(
        "🇬🇧" to "ENG", "🇺🇸" to "ENG",
        "🇯🇵" to "JPN",
        "🇪🇸" to "SPA", "🇲🇽" to "LAT", "🇦🇷" to "LAT",
        "🇮🇳" to "HIN",
        "🇫🇷" to "FRA",
        "🇩🇪" to "GER",
        "🇮🇹" to "ITA",
        "🇰🇷" to "KOR",
        "🇷🇺" to "RUS",
        "🇧🇷" to "POR", "🇵🇹" to "POR",
        "🇨🇳" to "CHI", "🇹🇼" to "CHI",
        "🇹🇷" to "TUR",
        "🇵🇱" to "POL",
        "🇳🇱" to "DUT",
        "🇸🇪" to "SWE",
        "🇩🇰" to "DAN",
        "🇳🇴" to "NOR",
        "🇫🇮" to "FIN",
        "🇹🇭" to "THA",
        "🇻🇳" to "VIE",
        "🇮🇩" to "IND",
        "🇦🇪" to "ARA", "🇸🇦" to "ARA"
    )

    private val iso2ToIso3 = mapOf(
        "en" to "ENG", "eng" to "ENG", "english" to "ENG",
        "ja" to "JPN", "jpn" to "JPN", "jp" to "JPN", "japanese" to "JPN",
        "es" to "SPA", "spa" to "SPA", "esp" to "SPA", "spanish" to "SPA", "espanol" to "SPA", "español" to "SPA", "castellano" to "SPA",
        "lat" to "LAT", "latino" to "LAT", "latin" to "LAT",
        "hi" to "HIN", "hin" to "HIN", "hindi" to "HIN",
        "ta" to "TAM", "tam" to "TAM", "tamil" to "TAM",
        "te" to "TEL", "tel" to "TEL", "telugu" to "TEL",
        "ml" to "MAL", "mal" to "MAL", "malayalam" to "MAL",
        "kn" to "KAN", "kan" to "KAN", "kannada" to "KAN",
        "bn" to "BEN", "ben" to "BEN", "bengali" to "BEN", "bangla" to "BEN",
        "mr" to "MAR", "mar" to "MAR", "marathi" to "MAR",
        "pa" to "PAN", "pan" to "PAN", "pun" to "PAN", "punjabi" to "PAN", "panjabi" to "PAN",
        "gu" to "GUJ", "guj" to "GUJ", "gujarati" to "GUJ",
        "ur" to "URD", "urd" to "URD", "urdu" to "URD",
        "fr" to "FRA", "fra" to "FRA", "fre" to "FRA", "french" to "FRA", "francais" to "FRA", "français" to "FRA",
        "de" to "GER", "ger" to "GER", "deu" to "GER", "german" to "GER", "deutsch" to "GER",
        "it" to "ITA", "ita" to "ITA", "italian" to "ITA", "italiano" to "ITA",
        "ko" to "KOR", "kor" to "KOR", "korean" to "KOR",
        "ru" to "RUS", "rus" to "RUS", "russian" to "RUS",
        "pt" to "POR", "por" to "POR", "portuguese" to "POR", "portugues" to "POR", "português" to "POR", "pob" to "POR",
        "zh" to "CHI", "chi" to "CHI", "zho" to "CHI", "man" to "CHI", "cmn" to "CHI", "yue" to "CHI",
        "chinese" to "CHI", "mandarin" to "CHI", "cantonese" to "CHI",
        "tr" to "TUR", "tur" to "TUR", "turkish" to "TUR",
        "pl" to "POL", "pol" to "POL", "polish" to "POL",
        "nl" to "DUT", "dut" to "DUT", "nld" to "DUT", "dutch" to "DUT",
        "ar" to "ARA", "ara" to "ARA", "arabic" to "ARA",
        "id" to "IND", "ind" to "IND", "indonesian" to "IND", "bahasa" to "IND",
        "th" to "THA", "tha" to "THA", "thai" to "THA",
        "vi" to "VIE", "vie" to "VIE", "vietnamese" to "VIE",
        "sv" to "SWE", "swe" to "SWE", "swedish" to "SWE",
        "da" to "DAN", "dan" to "DAN", "danish" to "DAN",
        "no" to "NOR", "nor" to "NOR", "norwegian" to "NOR",
        "fi" to "FIN", "fin" to "FIN", "finnish" to "FIN",
        "multi" to "MULTI", "multi audio" to "MULTI", "multi-audio" to "MULTI",
        "dual" to "DUAL", "dual audio" to "DUAL", "dual-audio" to "DUAL"
    )

    private val structuredAudioLineRegex = Regex(
        """(?i)\baudio\s*:\s*([^\n|•·]+)"""
    )

    /**
     * Normalizes an explicit ISO code or language name token (e.g., "hi", "Hindi", "ml", "MAL", "Multi")
     * into a canonical 3-letter uppercase code or "MULTI"/"DUAL". Returns null if unrecognized.
     */
    fun normalizeLanguageCode(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .trim()
            .removePrefix("[").removeSuffix("]")
            .removePrefix("(").removeSuffix(")")
            .substringBefore('-').substringBefore('_')
            .trim()
            .lowercase()
        if (cleaned.isBlank() || cleaned == "und" || cleaned == "unknown" || cleaned == "auto") return null
        iso2ToIso3[cleaned]?.let { return it }
        // Handle phrases like "Multi Audio", "Hindi Dub", "English (Original)"
        val strippedParen = raw.trim().lowercase()
        iso2ToIso3[strippedParen]?.let { return it }
        if (strippedParen.contains("multi")) return "MULTI"
        if (strippedParen.contains("dual")) return "DUAL"
        val firstWord = strippedParen.split(Regex("""[\s(\[,/]+""")).firstOrNull()?.trim().orEmpty()
        return iso2ToIso3[firstWord]
    }

    /**
     * Tier 1 (Zero-IO, 0ms): Parses metadata (name, title, description) for language cues.
     */
    fun parseAudioLanguagesFromMetadata(
        text: String,
        originalLanguage: String? = null
    ): List<String> {
        if (text.isBlank()) return emptyList()
        val found = linkedSetOf<String>()

        // 0. Structured "Audio: English, Portuguese" / "🎧 Audio: Hindi, English" / "Audio: Multi" lines
        structuredAudioLineRegex.findAll(text).forEach { match ->
            val segment = match.groupValues.getOrNull(1).orEmpty()
            segment.split(Regex("""[,/+\u00b7]+|\s+&\s+|\s+and\s+""", RegexOption.IGNORE_CASE)).forEach { part ->
                val norm = normalizeLanguageCode(part)
                if (norm != null) {
                    found.add(norm)
                }
            }
        }

        // 1. Unicode Regional Flag Emojis
        flagEmojiMap.forEach { (emoji, lang) ->
            if (text.contains(emoji)) {
                found.add(lang)
            }
        }

        val upper = text.uppercase()

        // 2. Scene Tokens (avoid ambiguous 3-letter words like BEN/MAR/IND/PAN in free-form titles)
        if (Regex("""\bMULTI(?:\s*[- ]?\s*AUDIO)?\b""").containsMatchIn(upper)) {
            found.add("MULTI")
        }
        if (Regex("""\bVOSTFR\b""").containsMatchIn(upper)) {
            found.add("VOSTFR")
        }
        if (Regex("""\b(?:LAT|LATINO)\b""").containsMatchIn(upper)) {
            found.add("LAT")
        }
        if (Regex("""\b(?:HIN|HINDI)\b""").containsMatchIn(upper)) {
            found.add("HIN")
        }
        if (Regex("""\b(?:TAM|TAMIL)\b""").containsMatchIn(upper)) {
            found.add("TAM")
        }
        if (Regex("""\b(?:TEL|TELUGU)\b""").containsMatchIn(upper)) {
            found.add("TEL")
        }
        if (Regex("""\b(?:MAL|MALAYALAM)\b""").containsMatchIn(upper)) {
            found.add("MAL")
        }
        if (Regex("""\b(?:KAN|KANNADA)\b""").containsMatchIn(upper)) {
            found.add("KAN")
        }
        if (Regex("""\b(?:BENGALI|BANGLA)\b|[\[\(]BEN[\]\)]""").containsMatchIn(upper)) {
            found.add("BEN")
        }
        if (Regex("""\bMARATHI\b|[\[\(]MAR[\]\)]""").containsMatchIn(upper)) {
            found.add("MAR")
        }
        if (Regex("""\b(?:PUN|PUNJABI|PANJABI)\b|[\[\(]PAN[\]\)]""").containsMatchIn(upper)) {
            found.add("PAN")
        }
        if (Regex("""\b(?:GUJ|GUJARATI)\b""").containsMatchIn(upper)) {
            found.add("GUJ")
        }
        if (Regex("""\b(?:URD|URDU)\b""").containsMatchIn(upper)) {
            found.add("URD")
        }
        if (Regex("""\b(?:ENG|ENGLISH)\b""").containsMatchIn(upper)) {
            found.add("ENG")
        }
        if (Regex("""\b(?:JPN|JAPANESE)\b""").containsMatchIn(upper)) {
            found.add("JPN")
        }
        if (Regex("""\b(?:SPA|SPANISH|ESP|CASTELLANO)\b""").containsMatchIn(upper)) {
            found.add("SPA")
        }
        if (Regex("""\b(?:FRA|FRE|FRENCH|FRANCAIS|FRANÇAIS)\b""").containsMatchIn(upper)) {
            found.add("FRA")
        }
        if (Regex("""\b(?:GER|GERMAN|DEU|DEUTSCH)\b""").containsMatchIn(upper)) {
            found.add("GER")
        }
        if (Regex("""\b(?:ITA|ITALIAN|ITALIANO)\b""").containsMatchIn(upper)) {
            found.add("ITA")
        }
        if (Regex("""\b(?:KOR|KOREAN)\b""").containsMatchIn(upper)) {
            found.add("KOR")
        }
        if (Regex("""\b(?:RUS|RUSSIAN)\b""").containsMatchIn(upper)) {
            found.add("RUS")
        }
        if (Regex("""\b(?:POR|PORTUGUESE|PORTUGUES|PORTUGUÊS)\b""").containsMatchIn(upper)) {
            found.add("POR")
        }
        if (Regex("""\b(?:CHI|ZHO|CHINESE|MANDARIN|CANTONESE)\b""").containsMatchIn(upper)) {
            found.add("CHI")
        }
        if (Regex("""\b(?:ARA|ARABIC)\b""").containsMatchIn(upper)) {
            found.add("ARA")
        }
        if (Regex("""\b(?:TUR|TURKISH)\b""").containsMatchIn(upper)) {
            found.add("TUR")
        }
        if (Regex("""\b(?:INDONESIAN|BAHASA)\b|[\[\(]IND[\]\)]""").containsMatchIn(upper)) {
            found.add("IND")
        }
        if (Regex("""\b(?:THA|THAI)\b""").containsMatchIn(upper)) {
            found.add("THA")
        }
        if (Regex("""\b(?:VIE|VIETNAMESE)\b""").containsMatchIn(upper)) {
            found.add("VIE")
        }
        if (Regex("""\b(?:POL|POLISH)\b""").containsMatchIn(upper)) {
            found.add("POL")
        }
        if (Regex("""\b(?:DUT|NLD|DUTCH)\b""").containsMatchIn(upper)) {
            found.add("DUT")
        }

        // 3. DUAL Token expansion using TMDB original_language
        if (Regex("""\bDUAL(?:\s*[- ]?\s*AUDIO)?\b""").containsMatchIn(upper)) {
            val orig = originalLanguage?.lowercase()?.trim()
            val mappedOrig = orig?.let { iso2ToIso3[it] ?: it.uppercase() }
            if (mappedOrig != null && mappedOrig != "ENG") {
                found.add(mappedOrig)
                found.add("ENG")
            } else if (!found.contains("DUAL") && !found.contains("MULTI")) {
                found.add("DUAL")
            }
        }

        return found.toList()
    }

    private const val MAX_HLS_PROBE_BYTES = 65_536
    private const val MAX_HLS_CONTENT_LENGTH = 262_144L
    private const val MAX_CONTAINER_PROBE_BYTES = 65_536

    private fun readUpToBytes(source: okio.BufferedSource, maxBytes: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buf = ByteArray(4096)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val read = source.read(buf, 0, toRead)
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    /**
     * Tier 2 (HLS Master Playlist Probe): Fetches master playlist (strictly capped at 64KB) in background,
     * parses #EXT-X-MEDIA:TYPE=AUDIO, and caches for 60s.
     * Never calls body.string() unbounded so mislabeled proxy/binary video streams can never cause OOM.
     */
    suspend fun probeHlsAudioTracks(
        m3u8Url: String,
        headers: Map<String, String> = emptyMap()
    ): List<String> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = hlsCache[m3u8Url]
        if (cached != null && now - cached.first < HLS_CACHE_TTL_MS) {
            return@withContext cached.second
        }

        val call = try {
            val reqBuilder = Request.Builder().url(m3u8Url)
            headers.forEach { (k, v) -> if (!k.equals("Range", ignoreCase = true)) reqBuilder.header(k, v) }
            httpClient.newCall(reqBuilder.build())
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext emptyList()
                }
                val contentType = response.header("Content-Type")?.lowercase().orEmpty()
                if (contentType.startsWith("video/") ||
                    contentType.startsWith("audio/") ||
                    contentType.startsWith("image/") ||
                    contentType.contains("octet-stream")
                ) {
                    call.cancel()
                    hlsCache[m3u8Url] = now to emptyList()
                    return@withContext emptyList()
                }
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                if (contentLength > MAX_HLS_CONTENT_LENGTH) {
                    call.cancel()
                    hlsCache[m3u8Url] = now to emptyList()
                    return@withContext emptyList()
                }

                val body = response.body ?: return@withContext emptyList()
                val bytes = readUpToBytes(body.source(), MAX_HLS_PROBE_BYTES)
                call.cancel()
                val text = String(bytes, Charsets.UTF_8)
                if (!text.contains("#EXTM3U")) {
                    hlsCache[m3u8Url] = now to emptyList()
                    return@withContext emptyList()
                }

                val languages = linkedSetOf<String>()
                val regex = Regex("""#EXT-X-MEDIA:TYPE=AUDIO.*?LANGUAGE="([^"]+)"""", RegexOption.IGNORE_CASE)
                regex.findAll(text).forEach { match ->
                    val rawLang = match.groupValues.getOrNull(1)?.lowercase()?.trim()
                    if (!rawLang.isNullOrBlank()) {
                        val norm = iso2ToIso3[rawLang] ?: rawLang.uppercase()
                        languages.add(norm)
                    }
                }

                val list = languages.toList()
                hlsCache[m3u8Url] = now to list
                list
            }
        } catch (_: Exception) {
            call.cancel()
            emptyList()
        }
    }

    /**
     * Tier 3 (Range Probe): For direct progressive MP4/MKV streams.
     * Executes Range: bytes=0-65535 probe parsing MKV EBML tracks or MP4 moov -> trak -> mdhd.
     * Never probes unresolved torrent magnets or Debrid links.
     */
    suspend fun probeContainerAudioTracks(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): List<String> = withContext(Dispatchers.IO) {
        val urlLower = url.lowercase()
        // Safety guard: Never probe unresolved torrent magnets or Debrid unrestrict links
        if (urlLower.startsWith("magnet:") || urlLower.startsWith("torrent:") ||
            urlLower.contains("real-debrid.com") || urlLower.contains("alldebrid.com") ||
            urlLower.contains("torbox.app") || urlLower.contains("127.0.0.1") || urlLower.contains("localhost")
        ) {
            return@withContext emptyList()
        }

        val isMp4 = urlLower.endsWith(".mp4") || urlLower.contains(".mp4?")
        val isMkv = urlLower.endsWith(".mkv") || urlLower.contains(".mkv?") || urlLower.contains("matroska")
        if (!isMp4 && !isMkv) {
            return@withContext emptyList()
        }

        try {
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Range", "bytes=0-65535")
            headers.forEach { (k, v) -> if (!k.equals("Range", ignoreCase = true)) reqBuilder.header(k, v) }

            val call = httpClient.newCall(reqBuilder.build())
            call.execute().use { resp ->
                if (resp.isSuccessful || resp.code == 206) {
                    val body = resp.body ?: return@withContext emptyList()
                    val bytes = readUpToBytes(body.source(), MAX_CONTAINER_PROBE_BYTES)
                    call.cancel()
                    if (isMkv) {
                        return@withContext parseMkvAudioLanguages(bytes)
                    } else if (isMp4) {
                        return@withContext parseMp4AudioLanguages(bytes)
                    }
                }
            }
        } catch (_: Exception) {}

        emptyList()
    }

    private fun parseMkvAudioLanguages(data: ByteArray): List<String> {
        val found = linkedSetOf<String>()
        // Search for Matroska Track Language EBML tag 0x22 0xB5 0x9C
        for (i in 0 until data.size - 6) {
            if (data[i] == 0x22.toByte() && data[i + 1] == 0xB5.toByte() && data[i + 2] == 0x9C.toByte()) {
                val len = data[i + 3].toInt() and 0x7F
                if (len in 2..4 && i + 4 + len <= data.size) {
                    val langStr = String(data, i + 4, len, Charsets.US_ASCII).trim().lowercase()
                    val norm = iso2ToIso3[langStr] ?: langStr.uppercase()
                    if (norm.length == 3 && norm.all { it in 'A'..'Z' }) {
                        found.add(norm)
                    }
                }
            }
        }
        return found.toList()
    }

    private fun parseMp4AudioLanguages(data: ByteArray): List<String> {
        val found = linkedSetOf<String>()
        // Search for 'mdhd' box
        for (i in 0 until data.size - 32) {
            if (data[i] == 'm'.code.toByte() && data[i + 1] == 'd'.code.toByte() &&
                data[i + 2] == 'h'.code.toByte() && data[i + 3] == 'd'.code.toByte()
            ) {
                val version = data[i + 4].toInt() and 0xFF
                val langOffset = if (version == 1) i + 28 else i + 20
                if (langOffset + 2 <= data.size) {
                    val b1 = data[langOffset].toInt() and 0xFF
                    val b2 = data[langOffset + 1].toInt() and 0xFF
                    val packed = (b1 shl 8) or b2
                    val c1 = ((packed shr 10) and 0x1F) + 0x60
                    val c2 = ((packed shr 5) and 0x1F) + 0x60
                    val c3 = (packed and 0x1F) + 0x60
                    if (c1 in 'a'.code..'z'.code && c2 in 'a'.code..'z'.code && c3 in 'a'.code..'z'.code) {
                        val langCode = "${c1.toChar()}${c2.toChar()}${c3.toChar()}"
                        val norm = iso2ToIso3[langCode] ?: langCode.uppercase()
                        if (norm != "UND") {
                            found.add(norm)
                        }
                    }
                }
            }
        }
        return found.toList()
    }

    /**
     * Formats discovered languages into clean text badge notation:
     * e.g. [ENG · JPN] or [MULTI] or [ENG] • [MULTI]
     */
    fun formatLanguageBadges(languages: List<String>): String? {
        if (languages.isEmpty()) return null
        val distinct = languages.distinct()
        val hasMulti = distinct.contains("MULTI")
        val cleanLangs = distinct.filterNot { it == "MULTI" || it == "DUAL" }

        val parts = mutableListOf<String>()
        if (cleanLangs.isNotEmpty()) {
            parts.add("[${cleanLangs.joinToString(" · ")}]")
        }
        if (hasMulti || (distinct.contains("DUAL") && cleanLangs.isEmpty())) {
            parts.add(if (hasMulti) "[MULTI]" else "[DUAL]")
        }
        return if (parts.isNotEmpty()) parts.joinToString(" • ") else null
    }

    fun buildFullBadge(resolutionLabel: String, languages: List<String>): String {
        val langBadge = formatLanguageBadges(languages)
        return if (langBadge != null) {
            "$resolutionLabel • $langBadge"
        } else {
            resolutionLabel
        }
    }
}
