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
