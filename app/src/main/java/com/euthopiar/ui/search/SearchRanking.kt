package com.euthopiar.ui.search

import com.euthopiar.core.model.MediaItem
import java.util.Locale

private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
private val MULTI_SPACE_REGEX = Regex("\\s+")

internal fun normalizeSearchText(input: String): String =
    input.trim()
        .lowercase(Locale.US)
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

internal fun matchesSearchTokens(title: String, query: String): Boolean {
    val rawQuery = query.trim().lowercase(Locale.US)
    val normQuery = normalizeSearchText(query)
    if (normQuery.length < 2 && rawQuery.length < 2) return false
    val rawTitle = title.trim().lowercase(Locale.US)
    val normTitle = normalizeSearchText(title)
    if (normQuery.isNotBlank() && normTitle.contains(normQuery)) return true
    if (rawQuery.isNotBlank() && rawTitle.contains(rawQuery)) return true
    val tokens = normQuery.split(' ').filter { it.isNotBlank() }
    return tokens.isNotEmpty() && tokens.all { normTitle.contains(it) }
}

private fun parseRecencyScore(item: MediaItem): Int {
    val date = item.releaseDate?.trim()
    if (!date.isNullOrBlank() && date.length >= 4) {
        val parts = date.split('-')
        val year = parts.getOrNull(0)?.toIntOrNull()
        if (year != null && year in 1800..2200) {
            val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 12) ?: 0
            val day = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 31) ?: 0
            return year * 10000 + month * 100 + day
        }
    }
    return (item.year ?: 0) * 10000
}

fun rankSearchResultsBestMatch(items: List<MediaItem>, query: String): List<MediaItem> {
    if (items.size <= 1) return items
    val rawQuery = query.trim().lowercase(Locale.US)
    val normQuery = normalizeSearchText(query)
    if (normQuery.isBlank()) {
        return items.sortedWith(
            compareByDescending<MediaItem> { if (!it.posterUrl.isNullOrBlank() && (it.rating?.toFloatOrNull() ?: 0f) > 0f) 1 else 0 }
                .thenByDescending { parseRecencyScore(it) }
                .thenByDescending { it.rating?.toFloatOrNull() ?: 0f }
                .thenBy { it.title.length }
        )
    }
    val queryTokens = normQuery.split(' ').filter { it.isNotBlank() }

    fun matchTier(item: MediaItem): Int {
        val rawTitle = item.title.trim().lowercase(Locale.US)
        val normTitle = normalizeSearchText(item.title)
        return when {
            normTitle == normQuery -> 4
            normTitle.startsWith("$normQuery ") -> 3
            normTitle.startsWith(normQuery) -> 2
            (queryTokens.isNotEmpty() && queryTokens.all { normTitle.contains(it) }) ||
                (rawQuery.isNotBlank() && rawTitle.contains(rawQuery)) -> 1
            else -> 0
        }
    }

    return items.sortedWith(
        compareByDescending<MediaItem> { matchTier(it) }
            .thenByDescending { if (!it.posterUrl.isNullOrBlank() && (it.rating?.toFloatOrNull() ?: 0f) > 0f) 1 else 0 }
            .thenByDescending { parseRecencyScore(it) }
            .thenByDescending { it.rating?.toFloatOrNull() ?: 0f }
            .thenBy { it.title.length }
    )
}
