package com.euthopiar.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/**
 * Video decoder engine preference for the Euthopiar player.
 * - [AUTO]: Hardware acceleration preferred with automatic live fallback to software on codec failure.
 * - [HARDWARE]: Hardware-accelerated MediaCodec prioritized (lower battery and thermals).
 * - [SOFTWARE]: Software MediaCodec (`c2.android.*` / `OMX.google.*`) prioritized for maximum
 *   compatibility with downloaded MKV/MP4/10-bit/high-profile videos on picky hardware HALs.
 */
enum class VideoDecoderMode(
    val prefValue: String,
    val shortLabel: String,
    val label: String
) {
    AUTO("AUTO", "Auto", "Auto"),
    HARDWARE("HARDWARE", "HW", "Hardware (HW)"),
    SOFTWARE("SOFTWARE", "SW", "Software (SW)");

    companion object {
        fun fromPreference(value: String?, hardwareAccelFallback: Boolean = true): VideoDecoderMode {
            return when (value?.trim()?.uppercase()) {
                "SOFTWARE", "SW" -> SOFTWARE
                "HARDWARE", "HW" -> HARDWARE
                "AUTO" -> AUTO
                else -> if (hardwareAccelFallback) AUTO else SOFTWARE
            }
        }
    }
}

/**
 * Audio decoder engine preference decoupled from video acceleration.
 * - [AUTO]: System MediaCodec audio preferred with bundled FFmpeg extension fallback.
 * - [SYSTEM]: System audio decoders only (disables extension renderer fallback).
 * - [FFMPEG]: Bundled FFmpeg software audio decoder preferred (AC3, EAC3, DTS, TrueHD, Opus, FLAC).
 */
enum class AudioDecoderMode(
    val prefValue: String,
    val shortLabel: String,
    val label: String
) {
    AUTO("AUTO", "Auto", "Auto"),
    SYSTEM("SYSTEM", "Sys", "System"),
    FFMPEG("FFMPEG", "FFmpeg", "FFmpeg (SW)");

    companion object {
        fun fromPreference(value: String?): AudioDecoderMode {
            return when (value?.trim()?.uppercase()) {
                "FFMPEG", "SOFTWARE", "SW" -> FFMPEG
                "SYSTEM", "HARDWARE", "HW" -> SYSTEM
                else -> AUTO
            }
        }
    }
}

/**
 * Shared language options and ISO-639 normalization helpers for audio/subtitle defaults.
 */
object PlaybackLanguageOptions {
    val audioLanguages: List<Pair<String, String>> = listOf(
        "en" to "English",
        "auto" to "Stream default",
        "hi" to "Hindi",
        "ta" to "Tamil",
        "te" to "Telugu",
        "ml" to "Malayalam",
        "kn" to "Kannada",
        "bn" to "Bengali",
        "mr" to "Marathi",
        "pa" to "Punjabi",
        "gu" to "Gujarati",
        "ur" to "Urdu",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "ja" to "Japanese",
        "ko" to "Korean",
        "zh" to "Chinese",
        "pt" to "Portuguese",
        "it" to "Italian",
        "ru" to "Russian",
        "ar" to "Arabic",
        "tr" to "Turkish",
        "id" to "Indonesian",
        "th" to "Thai",
        "vi" to "Vietnamese"
    )

    val subtitleLanguages: List<Pair<String, String>> = listOf(
        "en" to "English",
        "off" to "Off",
        "auto" to "Stream default",
        "hi" to "Hindi",
        "ta" to "Tamil",
        "te" to "Telugu",
        "ml" to "Malayalam",
        "kn" to "Kannada",
        "bn" to "Bengali",
        "mr" to "Marathi",
        "pa" to "Punjabi",
        "gu" to "Gujarati",
        "ur" to "Urdu",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "ja" to "Japanese",
        "ko" to "Korean",
        "zh" to "Chinese",
        "pt" to "Portuguese",
        "it" to "Italian",
        "ru" to "Russian",
        "ar" to "Arabic",
        "tr" to "Turkish",
        "id" to "Indonesian",
        "th" to "Thai",
        "vi" to "Vietnamese"
    )

    private val isoAliases: Map<String, Set<String>> = mapOf(
        "en" to setOf("en", "eng", "english"),
        "hi" to setOf("hi", "hin", "hindi"),
        "ta" to setOf("ta", "tam", "tamil"),
        "te" to setOf("te", "tel", "telugu"),
        "ml" to setOf("ml", "mal", "malayalam"),
        "kn" to setOf("kn", "kan", "kannada"),
        "bn" to setOf("bn", "ben", "bengali", "bangla"),
        "mr" to setOf("mr", "mar", "marathi"),
        "pa" to setOf("pa", "pan", "pun", "punjabi", "panjabi"),
        "gu" to setOf("gu", "guj", "gujarati"),
        "ur" to setOf("ur", "urd", "urdu"),
        "es" to setOf("es", "spa", "esp", "spanish", "espanol", "español", "castellano", "lat", "latino"),
        "fr" to setOf("fr", "fre", "fra", "french", "francais", "français"),
        "de" to setOf("de", "ger", "deu", "german", "deutsch"),
        "ja" to setOf("ja", "jp", "jpn", "japanese"),
        "ko" to setOf("ko", "kor", "korean"),
        "zh" to setOf("zh", "chi", "zho", "man", "cmn", "yue", "chinese", "mandarin", "cantonese", "chs", "cht"),
        "pt" to setOf("pt", "por", "portuguese", "portugues", "português", "pt-br", "pob"),
        "it" to setOf("it", "ita", "italian", "italiano"),
        "ru" to setOf("ru", "rus", "russian"),
        "ar" to setOf("ar", "ara", "arabic"),
        "tr" to setOf("tr", "tur", "turkish"),
        "id" to setOf("id", "ind", "indonesian", "bahasa"),
        "th" to setOf("th", "tha", "thai"),
        "vi" to setOf("vi", "vie", "vietnamese")
    )

    fun labelForAudio(code: String): String {
        val norm = code.trim().lowercase()
        return audioLanguages.firstOrNull { it.first == norm }?.second ?: norm.uppercase()
    }

    fun labelForSubtitle(code: String): String {
        val norm = code.trim().lowercase()
        return subtitleLanguages.firstOrNull { it.first == norm }?.second ?: norm.uppercase()
    }

    fun matchesLanguage(candidate: String?, preferredCode: String?): Boolean {
        val pref = preferredCode?.trim()?.lowercase().orEmpty()
        if (pref.isBlank() || pref == "auto" || pref == "off") return false
        val raw = candidate?.trim()?.lowercase().orEmpty()
        if (raw.isBlank()) return false
        val base = raw.substringBefore('-').substringBefore('_').substringBefore('(').trim()
        val aliases = isoAliases[pref] ?: setOf(pref)
        return raw == pref ||
            base in aliases ||
            aliases.any { alias -> alias.length >= 3 && raw.contains(alias) }
    }
}

/**
 * Pure runtime sanity checks to detect placeholder, promo, or discontinuation clips
 * (such as short 22-second notices returned instead of a full episode or movie).
 */
object StreamDurationGuard {
    fun parseDurationTextToMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val lower = raw.trim().lowercase()
        val hours = Regex("""(\d+)\s*h""").find(lower)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val mins = Regex("""(\d+)\s*m""").find(lower)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val totalMins = (hours * 60L) + mins
        if (totalMins > 0L) return totalMins * 60_000L
        val bareMins = Regex("""^(\d{1,3})$""").find(lower)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return bareMins * 60_000L
    }

    fun isSuspiciouslyShortDuration(
        actualDurationMs: Long,
        expectedDurationMs: Long,
        isLiveOrOffline: Boolean,
        isEnded: Boolean = false
    ): Boolean {
        if (isLiveOrOffline) return false
        val expectsFeatureLength = expectedDurationMs > 3 * 60_000L
        if (actualDurationMs <= 0L) return isEnded && expectsFeatureLength
        if (!expectsFeatureLength) return false
        if (actualDurationMs in 1L..95_000L) return true
        return actualDurationMs < (expectedDurationMs * 0.50).toLong()
    }
}

/**
 * Pure codec classification and ordering policy used by [VideoDecoderMediaCodecSelector].
 */
object VideoDecoderSelectorPolicy {
    fun isSoftwareCodecName(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower.startsWith("c2.android.") ||
            lower.startsWith("omx.google.") ||
            lower.startsWith("c2.ffmpeg.") ||
            lower.contains(".sw.") ||
            lower.endsWith(".sw")
    }

    fun isSoftwareCodec(
        name: String,
        softwareOnlyFlag: Boolean,
        hardwareAcceleratedFlag: Boolean
    ): Boolean {
        if (softwareOnlyFlag) return true
        if (isSoftwareCodecName(name)) return true
        return !hardwareAcceleratedFlag
    }

    /**
     * Reorders candidate video decoders according to [mode] while preserving the remaining
     * decoders at the tail so playback never fails if a device exposes only one implementation.
     */
    fun <T> orderVideoCodecs(
        candidates: List<T>,
        mode: VideoDecoderMode,
        isSoftware: (T) -> Boolean
    ): List<T> {
        if (candidates.size <= 1) return candidates
        val (sw, hw) = candidates.partition(isSoftware)
        return when (mode) {
            VideoDecoderMode.SOFTWARE -> sw + hw
            VideoDecoderMode.HARDWARE, VideoDecoderMode.AUTO -> hw + sw
        }
    }

    fun describeActiveDecoder(decoderName: String?): String? {
        val clean = decoderName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val tag = if (isSoftwareCodecName(clean)) "SW" else "HW"
        return "$tag · $clean"
    }
}

/**
 * Video-aware [MediaCodecSelector] that prioritizes software or hardware video decoders
 * according to [VideoDecoderMode], leaving audio codec selection untouched.
 */
@OptIn(UnstableApi::class)
class VideoDecoderMediaCodecSelector(
    private val mode: VideoDecoderMode,
    private val delegate: MediaCodecSelector = MediaCodecSelector.DEFAULT
) : MediaCodecSelector {

    override fun getDecoderInfos(
        mimeType: String,
        requiresSecureDecoder: Boolean,
        requiresTunnelingDecoder: Boolean
    ): MutableList<MediaCodecInfo> {
        if (!MimeTypes.isVideo(mimeType)) {
            return ArrayList(delegate.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder))
        }

        val effectiveTunneling = if (mode == VideoDecoderMode.SOFTWARE && !requiresSecureDecoder) {
            false
        } else {
            requiresTunnelingDecoder
        }

        val candidates = delegate.getDecoderInfos(mimeType, requiresSecureDecoder, effectiveTunneling)
        val ordered = VideoDecoderSelectorPolicy.orderVideoCodecs(
            candidates = candidates,
            mode = mode,
            isSoftware = { info ->
                VideoDecoderSelectorPolicy.isSoftwareCodec(
                    name = info.name,
                    softwareOnlyFlag = info.softwareOnly,
                    hardwareAcceleratedFlag = info.hardwareAccelerated
                )
            }
        )
        return ArrayList(ordered)
    }
}
