package com.euthopiar.ui.player

import java.util.Locale

/** Special values for the preferred audio language setting. */
object AudioLanguageOption {
    /** Keep the existing behaviour: original-language track, never a dub. */
    const val DEFAULT = "default"
    const val DEVICE = "device"
    const val ORIGINAL = "original"
}

/** Special values for the preferred subtitle language setting. */
object SubtitleLanguageOption {
    const val NONE = "none"
    const val DEVICE = "device"
    const val FORCED = "forced"
}

data class LanguageChoice(val code: String, val label: String)

/** Language list for the settings pickers, sorted by display name. */
val AvailableLanguageChoices: List<LanguageChoice> by lazy {
    listOf(
        "af", "sq", "am", "ar", "hy", "az", "eu", "be", "bn", "bs", "bg", "my", "ca", "zh", "hr", "cs",
        "da", "nl", "en", "et", "tl", "fi", "fr", "gl", "ka", "de", "el", "gu", "he", "hi", "hu", "is",
        "id", "ga", "it", "ja", "kn", "kk", "km", "ko", "lo", "lv", "lt", "mk", "ms", "ml", "mt", "mr",
        "mn", "ne", "no", "fa", "pl", "pt", "pa", "ro", "ru", "sr", "si", "sk", "sl", "es", "sw", "sv",
        "ta", "te", "th", "tr", "uk", "ur", "uz", "vi", "cy", "zu"
    ).map { LanguageChoice(it, Locale(it).getDisplayLanguage(Locale.ENGLISH).ifBlank { it }) }
        .sortedBy { it.label }
}

fun languageLabel(code: String?, special: Map<String, String> = emptyMap()): String {
    if (code == null) return "None"
    special[code]?.let { return it }
    return Locale(code.substringBefore('-')).getDisplayLanguage(Locale.ENGLISH).ifBlank { code }
}

object LanguagePreferences {
    /** Two-letter code of the current device language. */
    fun deviceLanguage(): String = Locale.getDefault().language.lowercase().ifBlank { "en" }

    /**
     * Resolve the ordered list of ISO 639-1 targets for audio. Empty means "no preference",
     * which keeps the original-language default behaviour.
     */
    fun audioTargets(primary: String, secondary: String?, original: String?): List<String> =
        listOfNotNull(primary, secondary).mapNotNull { resolve(it, original) }.distinct()

    /** Targets for subtitles. [SubtitleLanguageOption.NONE] and FORCED resolve to nothing. */
    fun subtitleTargets(primary: String, secondary: String?): List<String> =
        listOfNotNull(primary, secondary).mapNotNull { resolve(it, null) }.distinct()

    private fun resolve(value: String, original: String?): String? = when (value) {
        AudioLanguageOption.DEFAULT, SubtitleLanguageOption.NONE, SubtitleLanguageOption.FORCED -> null
        AudioLanguageOption.DEVICE -> deviceLanguage()
        AudioLanguageOption.ORIGINAL -> original
        else -> value.lowercase()
    }

    /** Position of [trackLanguage] in [targets] (lower is better) or -1. */
    fun rank(trackLanguage: String?, targets: List<String>): Int {
        val lang = normalize(trackLanguage) ?: return -1
        return targets.indexOfFirst { it == lang || it.substringBefore('-') == lang }
    }

    fun matches(trackLanguage: String?, targets: List<String>): Boolean = rank(trackLanguage, targets) >= 0

    /** Normalizes ISO 639-1/-2, BCP-47 and English names to a lowercase two-letter code. */
    fun normalize(raw: String?): String? {
        val s = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != "und" } ?: return null
        val base = s.substringBefore('-').substringBefore('_')
        if (base.length == 2) return base
        if (base.length == 3) {
            ISO3_ALIASES[base]?.let { return it }
            ISO3_TO_ISO2[base]?.let { return it }
        }
        return Locale.getISOLanguages().firstOrNull {
            Locale(it).getDisplayLanguage(Locale.ENGLISH).equals(base, ignoreCase = true)
        }
    }

    private val ISO3_TO_ISO2: Map<String, String> by lazy {
        Locale.getISOLanguages().associateBy { runCatching { Locale(it).isO3Language }.getOrDefault("") }
    }

    /** Terminologic/bibliographic ISO 639-2 codes that Locale cannot map directly. */
    private val ISO3_ALIASES = mapOf(
        "fre" to "fr", "ger" to "de", "dut" to "nl", "gre" to "el", "chi" to "zh", "cze" to "cs",
        "per" to "fa", "rum" to "ro", "slo" to "sk", "arm" to "hy", "baq" to "eu", "geo" to "ka",
        "ice" to "is", "mac" to "mk", "mao" to "mi", "may" to "ms", "bur" to "my", "wel" to "cy",
        "alb" to "sq", "tib" to "bo"
    )
}
