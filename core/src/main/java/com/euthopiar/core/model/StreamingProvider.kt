package com.euthopiar.core.model

import androidx.compose.runtime.Immutable
import java.util.Locale

/**
 * Curated streaming provider catalog filters mapped to live-verified TMDB Watch Provider IDs.
 * Kept resource-free in `:core`; `:app` maps [id] to bundled original logo drawables.
 */
@Immutable
enum class StreamingProvider(
    val id: String,
    val displayName: String,
    val shortName: String,
    val accentColorHex: Long,
    private val defaultProviderIds: String,
    private val indiaProviderIds: String? = null,
    private val regionMode: RegionMode = RegionMode.GLOBAL
) {
    ALL(
        id = "all",
        displayName = "All",
        shortName = "All",
        accentColorHex = 0xFFE50914,
        defaultProviderIds = "",
        regionMode = RegionMode.GLOBAL
    ),
    NETFLIX(
        id = "netflix",
        displayName = "Netflix",
        shortName = "Netflix",
        accentColorHex = 0xFFE50914,
        defaultProviderIds = "8",
        regionMode = RegionMode.GLOBAL
    ),
    PRIME_VIDEO(
        id = "prime",
        displayName = "Prime Video",
        shortName = "Prime",
        accentColorHex = 0xFF00A8E1,
        defaultProviderIds = "9",
        indiaProviderIds = "119",
        regionMode = RegionMode.GLOBAL
    ),
    JIOHOTSTAR(
        id = "jiohotstar",
        displayName = "JioHotstar",
        shortName = "JioHotstar",
        accentColorHex = 0xFF3B82F6,
        defaultProviderIds = "2336",
        regionMode = RegionMode.INDIA_ONLY
    ),
    DISNEY_PLUS(
        id = "disney",
        displayName = "Disney+",
        shortName = "Disney+",
        accentColorHex = 0xFF2B6BFF,
        defaultProviderIds = "337",
        regionMode = RegionMode.NON_INDIA
    ),
    HBO_MAX(
        id = "hbomax",
        displayName = "HBO Max",
        shortName = "HBO Max",
        accentColorHex = 0xFF7B8CFF,
        defaultProviderIds = "1899",
        regionMode = RegionMode.NON_INDIA
    ),
    APPLE_TV(
        id = "appletv",
        displayName = "Apple TV+",
        shortName = "Apple TV+",
        accentColorHex = 0xFFD1D5DB,
        defaultProviderIds = "350",
        regionMode = RegionMode.GLOBAL
    ),
    CRUNCHYROLL(
        id = "crunchyroll",
        displayName = "Crunchyroll",
        shortName = "Crunchyroll",
        accentColorHex = 0xFFF47521,
        defaultProviderIds = "283",
        regionMode = RegionMode.GLOBAL
    ),
    HULU(
        id = "hulu",
        displayName = "Hulu",
        shortName = "Hulu",
        accentColorHex = 0xFF1CE783,
        defaultProviderIds = "15",
        regionMode = RegionMode.US_ONLY
    ),
    PARAMOUNT_PLUS(
        id = "paramount",
        displayName = "Paramount+",
        shortName = "Paramount+",
        accentColorHex = 0xFF3B82F6,
        defaultProviderIds = "2303|531|2616",
        regionMode = RegionMode.PARAMOUNT_REGIONS
    ),
    PEACOCK(
        id = "peacock",
        displayName = "Peacock",
        shortName = "Peacock",
        accentColorHex = 0xFFF5C518,
        defaultProviderIds = "386",
        regionMode = RegionMode.US_ONLY
    ),
    ZEE5(
        id = "zee5",
        displayName = "ZEE5",
        shortName = "ZEE5",
        accentColorHex = 0xFFA855F7,
        defaultProviderIds = "232",
        regionMode = RegionMode.INDIA_ONLY
    ),
    SONYLIV(
        id = "sonyliv",
        displayName = "SonyLIV",
        shortName = "SonyLIV",
        accentColorHex = 0xFF818CF8,
        defaultProviderIds = "237|2792",
        regionMode = RegionMode.INDIA_ONLY
    ),
    MUBI(
        id = "mubi",
        displayName = "MUBI",
        shortName = "MUBI",
        accentColorHex = 0xFF60A5FA,
        defaultProviderIds = "11",
        regionMode = RegionMode.GLOBAL
    );

    enum class RegionMode {
        GLOBAL,
        INDIA_ONLY,
        NON_INDIA,
        US_ONLY,
        PARAMOUNT_REGIONS
    }

    /** Returns TMDB `with_watch_providers` ID expression for [watchRegion]. */
    fun tmdbProviderIdsFor(watchRegion: String): String =
        if (watchRegion.equals("IN", ignoreCase = true) && !indiaProviderIds.isNullOrBlank()) {
            indiaProviderIds
        } else {
            defaultProviderIds
        }

    fun isAvailableInRegion(watchRegion: String): Boolean {
        val code = watchRegion.uppercase(Locale.US)
        return when (regionMode) {
            RegionMode.GLOBAL -> true
            RegionMode.INDIA_ONLY -> code == "IN"
            RegionMode.NON_INDIA -> code != "IN"
            RegionMode.US_ONLY -> code == "US"
            RegionMode.PARAMOUNT_REGIONS -> code in PARAMOUNT_SUPPORTED_CODES
        }
    }

    companion object {
        private val PARAMOUNT_SUPPORTED_CODES = setOf("US", "GB", "CA", "AU", "MX", "BR", "DE", "FR", "IT")

        /**
         * Resolves the ISO-3166-1 watch region code used with TMDB `watch_region`.
         * Defaults `GLOBAL` to `"US"` (or the device locale country when India/GB/etc. is set).
         */
        fun resolveWatchRegion(presets: List<ContentRegionPreset>): String {
            val explicit = presets.firstNotNullOfOrNull { it.regionCode?.uppercase(Locale.US)?.takeIf { c -> c.length == 2 } }
            if (explicit != null) return explicit
            val deviceCountry = Locale.getDefault().country.uppercase(Locale.US).takeIf { it.length == 2 }
            return if (deviceCountry != null && deviceCountry != "ZZ") deviceCountry else "US"
        }

        /** Ordered streaming providers available for [presets], always starting with [ALL]. */
        fun forPresets(presets: List<ContentRegionPreset>): List<StreamingProvider> {
            val region = resolveWatchRegion(presets)
            val isIndia = region == "IN"
            val ordered = if (isIndia) {
                listOf(ALL, NETFLIX, PRIME_VIDEO, JIOHOTSTAR, SONYLIV, ZEE5, APPLE_TV, CRUNCHYROLL, MUBI)
            } else {
                listOf(ALL, NETFLIX, PRIME_VIDEO, DISNEY_PLUS, HBO_MAX, APPLE_TV, CRUNCHYROLL, HULU, PARAMOUNT_PLUS, PEACOCK, MUBI)
            }
            return ordered.filter { it == ALL || it.isAvailableInRegion(region) }
        }
    }
}
