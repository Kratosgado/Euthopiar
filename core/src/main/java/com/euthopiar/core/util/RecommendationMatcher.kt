package com.euthopiar.core.util

import com.euthopiar.core.model.MediaItem
import com.euthopiar.core.model.MediaType
import com.euthopiar.core.repository.normalizeSearchTitle
import java.util.Locale
import kotlin.math.abs

/**
 * Shared genre canonicalization, media-type/anime isolation, tone-conflict filtering,
 * self-exclusion, and similarity ranking used by both [CatalogMetadataMediator]
 * and [TmdbBridge] for "More Like This" recommendations.
 */
internal object RecommendationMatcher {

    private val TMDB_GENRE_ID_MAP: Map<Int, String> = mapOf(
        // Movie + shared genres
        28 to "Action",
        12 to "Adventure",
        16 to "Animation",
        35 to "Comedy",
        80 to "Crime",
        99 to "Documentary",
        18 to "Drama",
        10751 to "Family",
        14 to "Fantasy",
        36 to "History",
        27 to "Horror",
        10402 to "Music",
        9648 to "Mystery",
        10749 to "Romance",
        878 to "Science Fiction",
        10770 to "TV Movie",
        53 to "Thriller",
        10752 to "War",
        37 to "Western",
        // TV-specific genres
        10759 to "Action & Adventure",
        10762 to "Kids",
        10763 to "News",
        10764 to "Reality",
        10765 to "Sci-Fi & Fantasy",
        10766 to "Soap",
        10767 to "Talk",
        10768 to "War & Politics"
    )

    private val FAMILY_OR_KIDS_GENRES: Set<String> = setOf("family", "kids")
    private val NON_SCRIPTED_OR_KIDS_GENRES: Set<String> = setOf("kids", "family", "reality", "talk", "news")
    private val SPECULATIVE_GENRES: Set<String> = setOf("science fiction", "fantasy", "horror", "animation")
    private val GENERIC_OVERLAP_GENRES: Set<String> = setOf("drama")
    private val GENERIC_GROUNDED_OVERLAP_GENRES: Set<String> = setOf("drama", "mystery", "romance", "thriller")
    private val KNOWN_ANIME_PREFIXES: List<String> = listOf("mal:", "anilist:", "jikan:")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    data class RankedCandidate(
        val item: MediaItem,
        val originalLanguage: String? = null,
        val originCountry: List<String> = emptyList(),
        val originalIndex: Int = 0
    )

    private data class ScoredCandidate(
        val item: MediaItem,
        val hasStrongOverlap: Boolean,
        val jaccard: Double,
        val overlapRatio: Double,
        val ratingValue: Double,
        val yearDistance: Int,
        val yearValue: Int,
        val originalIndex: Int
    )

    fun resolveTmdbGenreNames(genreIds: Iterable<Int>): List<String> {
        val resolved = LinkedHashSet<String>()
        for (id in genreIds) {
            TMDB_GENRE_ID_MAP[id]?.let { resolved.add(it) }
        }
        return resolved.toList()
    }

    fun canonicalizeGenres(rawGenres: Iterable<String>): Set<String> {
        val result = LinkedHashSet<String>()
        for (raw in rawGenres) {
            val cleaned = raw.trim().lowercase(Locale.US)
            if (cleaned.isBlank()) continue
            val parts = cleaned.split('&', '/')
            for (rawPart in parts) {
                val part = rawPart.replace(MULTI_SPACE_REGEX, " ").trim()
                if (part.isBlank()) continue
                when (part) {
                    "sci-fi", "sci fi", "scifi", "science-fiction", "science fiction" ->
                        result.add("science fiction")
                    "tv movie", "tv film", "television", "television movie" ->
                        result.add("tv movie")
                    "rom-com", "rom com", "romantic comedy" -> {
                        result.add("romance")
                        result.add("comedy")
                    }
                    "musical" -> result.add("music")
                    "biographical", "biopic" -> result.add("biography")
                    "children", "childrens", "children's", "kids" -> result.add("kids")
                    "doc", "docs", "documentaries", "documentary" -> result.add("documentary")
                    "anime", "japanese animation" -> result.add("animation")
                    "dramas" -> result.add("drama")
                    "comedies" -> result.add("comedy")
                    "thrillers" -> result.add("thriller")
                    "mysteries" -> result.add("mystery")
                    "adventures" -> result.add("adventure")
                    else -> result.add(part)
                }
            }
        }
        return result
    }

    fun hasExplicitAnimeGenre(rawGenres: Iterable<String>): Boolean =
        rawGenres.any { raw ->
            val lower = raw.trim().lowercase(Locale.US)
            lower == "anime" || lower == "japanese animation"
        }

    fun isAnimeSignal(
        rawGenres: Iterable<String>,
        originalLanguage: String? = null,
        originCountry: Iterable<String> = emptyList()
    ): Boolean {
        if (hasExplicitAnimeGenre(rawGenres)) return true
        if (!canonicalizeGenres(rawGenres).contains("animation")) return false
        val isJpLang = originalLanguage?.trim()?.equals("ja", ignoreCase = true) == true
        val isJpCountry = originCountry.any { it.trim().equals("JP", ignoreCase = true) }
        return isJpLang || isJpCountry
    }

    fun resolveEffectiveType(
        type: MediaType,
        rawGenres: Iterable<String>,
        originalLanguage: String? = null,
        originCountry: Iterable<String> = emptyList()
    ): MediaType = if (type == MediaType.TV_SERIES && isAnimeSignal(rawGenres, originalLanguage, originCountry)) {
        MediaType.ANIME
    } else {
        type
    }

    fun isCompatibleMediaType(targetType: MediaType, candidateType: MediaType): Boolean =
        when (targetType) {
            MediaType.MOVIE -> candidateType == MediaType.MOVIE
            MediaType.TV_SERIES -> candidateType == MediaType.TV_SERIES
            MediaType.ANIME -> candidateType == MediaType.ANIME
            MediaType.LIVE_TV -> candidateType == MediaType.LIVE_TV
        }

    /**
     * Prevents Japanese anime movies from leaking into live-action movie recommendations
     * (and vice versa), while still allowing animation-to-animation movie matches.
     */
    fun isMovieAnimeMismatch(
        sourceType: MediaType,
        sourceIsAnime: Boolean,
        sourceCanonicalGenres: Set<String>,
        candidateType: MediaType,
        candidateIsAnime: Boolean,
        candidateCanonicalGenres: Set<String>
    ): Boolean {
        if (sourceType != MediaType.MOVIE || candidateType != MediaType.MOVIE) return false
        if (sourceIsAnime == candidateIsAnime) return false
        return "animation" !in sourceCanonicalGenres || "animation" !in candidateCanonicalGenres
    }

    fun hasToneConflict(
        sourceGenres: Set<String>,
        candidateGenres: Set<String>,
        intersection: Set<String>
    ): Boolean {
        val overlap = intersection.size
        val sourceIsDoc = "documentary" in sourceGenres
        val candIsDoc = "documentary" in candidateGenres
        if (sourceIsDoc != candIsDoc && overlap < 2) return true

        val onlyGenericOverlap = overlap == 1 && intersection.all { it in GENERIC_OVERLAP_GENRES }
        if (onlyGenericOverlap) {
            val sourceIsHorror = "horror" in sourceGenres && sourceGenres.none { it in FAMILY_OR_KIDS_GENRES }
            val candIsHorror = "horror" in candidateGenres && candidateGenres.none { it in FAMILY_OR_KIDS_GENRES }
            val sourceIsFamilyOrKids = sourceGenres.any { it in FAMILY_OR_KIDS_GENRES } && "horror" !in sourceGenres
            val candIsFamilyOrKids = candidateGenres.any { it in FAMILY_OR_KIDS_GENRES } && "horror" !in candidateGenres
            if ((sourceIsHorror && candIsFamilyOrKids) || (candIsHorror && sourceIsFamilyOrKids)) {
                return true
            }
        }

        val onlyGenericGroundedOverlap = overlap >= 1 && intersection.all { it in GENERIC_GROUNDED_OVERLAP_GENRES }
        if (onlyGenericGroundedOverlap) {
            // Never leak Kids/Family/Reality/Talk/News onto grounded scripted Drama/Mystery/Thriller titles.
            if (sourceGenres.none { it in NON_SCRIPTED_OR_KIDS_GENRES } &&
                candidateGenres.any { it in NON_SCRIPTED_OR_KIDS_GENRES }
            ) {
                return true
            }
            // Reject unshared supernatural/sci-fi/fantasy/horror/animation candidates (e.g. From)
            // when the source is a grounded Drama/Mystery/Romance/Thriller.
            if (sourceGenres.none { it in SPECULATIVE_GENRES } &&
                candidateGenres.any { it in SPECULATIVE_GENRES }
            ) {
                return true
            }
            // Reject unshared TV Action & Adventure shows (e.g. Squid Game) when the source is
            // a grounded non-action Drama/Mystery/Romance/Thriller.
            val sourceHasHighEnergy = sourceGenres.any {
                it == "action" || it == "adventure" || it == "war" || it == "crime" || it in SPECULATIVE_GENRES
            }
            if (!sourceHasHighEnergy && "action" in candidateGenres && "adventure" in candidateGenres) {
                return true
            }
        }
        return false
    }

    fun normalizeComparableId(rawId: String): String {
        var clean = rawId.trim().lowercase(Locale.US)
        clean = clean.removePrefix("tmdb:").removePrefix("tmdb/").removePrefix("imdb:")
        val isAnimeNamespaced = KNOWN_ANIME_PREFIXES.any { clean.startsWith(it) }
        return if (isAnimeNamespaced) {
            val prefix = clean.substringBefore(':')
            val rest = clean.substringAfter(':').substringBefore(':').substringBefore('/')
            if (rest.isBlank()) "" else "$prefix:$rest"
        } else {
            clean.substringBefore(':').substringBefore('/').trim()
        }
    }

    fun isSelfMatch(
        sourceId: String,
        sourceImdbId: String?,
        sourceTitle: String,
        candidateId: String,
        candidateTitle: String,
        extraSourceIds: Set<String> = emptySet(),
        extraCandidateIds: Set<String> = emptySet()
    ): Boolean {
        val normCandTitle = normalizeSearchTitle(candidateTitle)
        if (normCandTitle.isBlank()) return true
        val normSourceTitle = normalizeSearchTitle(sourceTitle)
        if (normSourceTitle.isNotBlank() && normCandTitle == normSourceTitle) return true

        val normSourceId = normalizeComparableId(sourceId)
        val normCandId = normalizeComparableId(candidateId)
        if (normSourceId.isNotBlank() && normCandId == normSourceId) return true

        val normSourceImdb = sourceImdbId?.let { normalizeComparableId(it) }?.takeIf { it.isNotBlank() }
        if (normSourceImdb != null && normCandId == normSourceImdb) return true

        if (extraSourceIds.isNotEmpty() && normCandId in extraSourceIds) return true
        if (extraCandidateIds.isNotEmpty()) {
            if (normSourceId.isNotBlank() && normSourceId in extraCandidateIds) return true
            if (normSourceImdb != null && normSourceImdb in extraCandidateIds) return true
            if (extraSourceIds.any { it in extraCandidateIds }) return true
        }
        return false
    }

    fun rankCandidates(
        sourceId: String,
        sourceImdbId: String? = null,
        sourceTitle: String,
        sourceType: MediaType,
        sourceGenres: Iterable<String>,
        sourceYear: Int?,
        sourceOriginalLanguage: String? = null,
        sourceOriginCountry: Iterable<String> = emptyList(),
        sourceIsAnimeOverride: Boolean? = null,
        candidates: List<RankedCandidate>,
        limit: Int = 12,
        allowZeroOverlapWhenSourceEmpty: Boolean = false,
        extraSourceIds: Set<String> = emptySet(),
        extraCandidateIdsProvider: ((MediaItem) -> Set<String>)? = null
    ): List<MediaItem> {
        if (limit <= 0 || candidates.isEmpty()) return emptyList()

        val sourceCanonGenres = canonicalizeGenres(sourceGenres)
        if (sourceCanonGenres.isEmpty() && !allowZeroOverlapWhenSourceEmpty) {
            return emptyList()
        }

        val sourceIsAnime = sourceIsAnimeOverride
            ?: (sourceType == MediaType.ANIME || isAnimeSignal(sourceGenres, sourceOriginalLanguage, sourceOriginCountry))
        val effectiveSourceType = resolveEffectiveType(
            type = sourceType,
            rawGenres = sourceGenres,
            originalLanguage = sourceOriginalLanguage,
            originCountry = sourceOriginCountry
        )
        val seenTitleYears = HashSet<String>(limit * 2)
        val scored = ArrayList<ScoredCandidate>(candidates.size)

        for (candidate in candidates) {
            val item = candidate.item
            val candCanonGenres = canonicalizeGenres(item.genres)
            val candIsAnime = item.type == MediaType.ANIME ||
                isAnimeSignal(item.genres, candidate.originalLanguage, candidate.originCountry)
            val effectiveCandType = resolveEffectiveType(
                type = item.type,
                rawGenres = item.genres,
                originalLanguage = candidate.originalLanguage,
                originCountry = candidate.originCountry
            )

            if (!isCompatibleMediaType(effectiveSourceType, effectiveCandType)) continue
            if (isMovieAnimeMismatch(effectiveSourceType, sourceIsAnime, sourceCanonGenres, effectiveCandType, candIsAnime, candCanonGenres)) {
                continue
            }

            val extraCandIds = extraCandidateIdsProvider?.invoke(item) ?: emptySet()
            if (isSelfMatch(sourceId, sourceImdbId, sourceTitle, item.id, item.title, extraSourceIds, extraCandIds)) {
                continue
            }

            val normCandTitle = normalizeSearchTitle(item.title)
            val dedupKey = "${effectiveCandType.name}|$normCandTitle"
            if (!seenTitleYears.add(dedupKey)) continue

            val intersection = if (sourceCanonGenres.isEmpty() || candCanonGenres.isEmpty()) {
                emptySet()
            } else {
                sourceCanonGenres.intersect(candCanonGenres)
            }
            val overlap = intersection.size

            if (sourceCanonGenres.isNotEmpty()) {
                if (overlap < 1) continue
                if (hasToneConflict(sourceCanonGenres, candCanonGenres, intersection)) continue
            } else if (!allowZeroOverlapWhenSourceEmpty) {
                continue
            }

            val hasStrongOverlap = sourceCanonGenres.size >= 2 && overlap >= 2
            val unionSize = sourceCanonGenres.size + candCanonGenres.size - overlap
            val jaccard = if (unionSize > 0) overlap.toDouble() / unionSize.toDouble() else 0.0
            val overlapRatio = if (sourceCanonGenres.isNotEmpty()) {
                overlap.toDouble() / sourceCanonGenres.size.toDouble()
            } else 0.0
            val ratingNum = item.rating?.toDoubleOrNull()?.coerceIn(0.0, 10.0) ?: 0.0
            val yearNum = item.year?.takeIf { it > 0 } ?: 0
            val yearDistance = if (sourceYear != null && sourceYear > 0 && yearNum > 0) {
                abs(sourceYear - yearNum)
            } else {
                Int.MAX_VALUE
            }

            scored.add(
                ScoredCandidate(
                    item = item,
                    hasStrongOverlap = hasStrongOverlap,
                    jaccard = jaccard,
                    overlapRatio = overlapRatio,
                    ratingValue = ratingNum,
                    yearDistance = yearDistance,
                    yearValue = yearNum,
                    originalIndex = candidate.originalIndex
                )
            )
        }

        val comparator = if (sourceCanonGenres.isEmpty()) {
            compareBy<ScoredCandidate> { it.originalIndex }
                .thenByDescending { it.ratingValue }
                .thenBy { it.yearDistance }
        } else {
            compareByDescending<ScoredCandidate> { it.hasStrongOverlap }
                .thenByDescending { it.jaccard }
                .thenByDescending { it.overlapRatio }
                .thenByDescending { it.ratingValue }
                .thenBy { it.yearDistance }
                .thenByDescending { it.yearValue }
                .thenBy { it.originalIndex }
        }

        return scored
            .sortedWith(comparator)
            .take(limit)
            .map { it.item }
    }
}
