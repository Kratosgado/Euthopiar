package com.euthopiar.core.model

import androidx.compose.runtime.Immutable

/** A YouTube video attached to a TMDB title: trailer, teaser, clip, featurette, behind the scenes... */
@Immutable
data class TmdbVideo(
    val id: String,
    val key: String,
    val name: String,
    val type: String,
    val official: Boolean = false,
    val publishedAt: String? = null,
    /** Set when the video belongs to a specific TV season. */
    val seasonNumber: Int? = null
) {
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$key"
    val thumbnailUrl: String get() = "https://img.youtube.com/vi/$key/hqdefault.jpg"
}

@Immutable
data class TmdbCompany(
    val id: String,
    val name: String,
    val logoUrl: String? = null,
    val isNetwork: Boolean = false
)

@Immutable
data class TmdbCollection(
    val id: String,
    val name: String,
    val items: List<MediaItem>
)

/** Extra TMDB title data shown on the details screen, beyond what [com.euthopiar.core.util.TmdbBridge.EnrichedMetadata] carries. */
@Immutable
data class TmdbExtras(
    val tmdbId: String,
    val tagline: String? = null,
    val status: String? = null,
    val releaseDate: String? = null,
    val lastAirDate: String? = null,
    val originalLanguage: String? = null,
    val spokenLanguages: List<String> = emptyList(),
    val originCountries: List<String> = emptyList(),
    val homepage: String? = null,
    val budget: Long? = null,
    val revenue: Long? = null,
    val seasonCount: Int? = null,
    val episodeCount: Int? = null,
    val videos: List<TmdbVideo> = emptyList(),
    val companies: List<TmdbCompany> = emptyList(),
    val collection: TmdbCollection? = null
)
