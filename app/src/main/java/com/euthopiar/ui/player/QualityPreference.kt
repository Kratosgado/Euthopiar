package com.euthopiar.ui.player

private val HD_WORD = Regex("""\bhd\b""")
private val SD_WORD = Regex("""\bsd\b""")
private val HEIGHT_P = Regex("""(\d{3,4})p""")

/**
 * Maps the "Default stream quality" setting ("Auto", "1080p", "720p", "480p", ...) to a target height.
 * "Auto" and unknown values map to 1080, matching the scoring defaults.
 */
fun qualityPreferenceHeight(pref: String): Int = when {
    pref.contains("4K", ignoreCase = true) || pref.contains("2160", ignoreCase = true) -> 2160
    pref.contains("1440", ignoreCase = true) || pref.contains("2K", ignoreCase = true) -> 1440
    pref.contains("720", ignoreCase = true) -> 720
    pref.contains("480", ignoreCase = true) -> 480
    else -> 1080
}

/** The user's explicit height preference, or null when set to "Auto". */
fun explicitQualityPreferenceHeight(pref: String): Int? =
    if (pref.isBlank() || pref.equals("Auto", ignoreCase = true)) null else qualityPreferenceHeight(pref)

/**
 * Extracts a vertical resolution from a stream label such as "480p HDTV" or "4K HDR".
 *
 * Explicit numbers win over loose keywords. "HD"/"SD" only count as whole words, so
 * "HDR", "HDTV", "HDRip" and "SDR" no longer turn a 480p label into 720p.
 */
fun parseResolutionHeightLabel(label: String): Int {
    val clean = label.lowercase()
    return when {
        clean.contains("4k") || clean.contains("2160") || clean.contains("uhd") -> 2160
        clean.contains("1440") || clean.contains("2k") || clean.contains("qhd") -> 1440
        clean.contains("1080") || clean.contains("fhd") -> 1080
        clean.contains("720") -> 720
        clean.contains("480") -> 480
        clean.contains("360") -> 360
        HD_WORD.containsMatchIn(clean) -> 720
        SD_WORD.containsMatchIn(clean) -> 480
        else -> HEIGHT_P.find(clean)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }
}
