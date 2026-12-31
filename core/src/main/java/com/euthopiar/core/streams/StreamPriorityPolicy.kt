package com.euthopiar.core.streams

import com.euthopiar.core.addons.ManagedAddon
import java.util.Locale

/**
 * Pure stream ranking helpers for installed addon ordering and "Debrid streams first" priority.
 * Free of Android framework dependencies so ordering contracts are directly unit-testable.
 */
object StreamPriorityPolicy {

    const val UNORDERED_PRIORITY: Int = Int.MAX_VALUE

    /**
     * Normalizes an addon identifier or display name into a comparison key.
     * Strips internal prefixes like `"addon:"` or `"plugin:"` and collapses whitespace.
     */
    fun normalizeKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .removePrefix("addon:")
            .removePrefix("plugin:")
            .trim()
            .lowercase(Locale.US)
    }

    /**
     * Normalizes an addon manifest URL while preserving query parameters so differently-configured
     * instances of the same addon (e.g. Torrentio RD vs Torrentio TB) remain distinct.
     */
    fun normalizeUrlKey(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        val trimmed = rawUrl.trim().lowercase(Locale.US)
        val query = trimmed.substringAfter('?', "")
        val path = trimmed.substringBefore('?').trimEnd('/')
        return if (query.isNotEmpty()) "$path?$query" else path
    }

    /**
     * Builds a lookup table mapping addon identifiers to 0-based priority index.
     * Full normalized `manifestUrl` keys take precedence over shared `manifest.id` / display names
     * so duplicate addon instances configured with different providers can be ordered independently.
     */
    fun buildAddonOrderIndex(orderedAddons: List<ManagedAddon>): Map<String, Int> {
        val map = LinkedHashMap<String, Int>()
        // Pass 1: exact full manifestUrl keys (never collide across differently-configured instances)
        orderedAddons.forEachIndexed { index, addon ->
            val fullUrlKey = normalizeUrlKey(addon.manifestUrl)
            if (fullUrlKey.isNotEmpty() && fullUrlKey !in map) {
                map[fullUrlKey] = index
            }
        }
        // Pass 2: fallback id / display-name keys for stream sources that only carry addonId/addonName
        orderedAddons.forEachIndexed { index, addon ->
            val fallbackKeys = listOf(
                addon.manifest?.id,
                addon.displayTitle,
                addon.manifest?.name,
                addon.userSetName,
                addon.manifestUrl.substringBefore('?').trimEnd('/')
            )
            for (raw in fallbackKeys) {
                val key = normalizeKey(raw)
                if (key.isNotEmpty() && key !in map) {
                    map[key] = index
                }
            }
        }
        return map
    }

    /**
     * Resolves the lowest (highest-priority) 0-based addon index matching a stream option.
     * Returns [UNORDERED_PRIORITY] if the stream does not come from any ordered addon (e.g., JS scraper).
     */
    fun resolveAddonPriorityIndex(
        addonId: String?,
        addonName: String?,
        addonNames: List<String>,
        orderIndex: Map<String, Int>
    ): Int {
        if (orderIndex.isEmpty()) return UNORDERED_PRIORITY

        // Prefer exact URL-style addonId first when present
        val idUrlKey = normalizeUrlKey(addonId)
        if (idUrlKey.isNotEmpty() && idUrlKey in orderIndex) {
            return orderIndex[idUrlKey]!!
        }

        var best = UNORDERED_PRIORITY
        val candidates = buildList {
            if (!addonId.isNullOrBlank()) add(addonId)
            if (!addonName.isNullOrBlank()) add(addonName)
            addAll(addonNames)
        }
        for (candidate in candidates) {
            val key = normalizeKey(candidate)
            if (key.isEmpty()) continue
            val idx = orderIndex[key]
            if (idx != null && idx < best) {
                best = idx
            }
        }
        return best
    }

    /**
     * Moves an item matching [targetUrl] (using [normalizeUrl]) by [delta] positions (-1 = up, +1 = down).
     * Returns the updated list, or null if no move occurred (not found or already at boundary).
     */
    fun moveAddonInList(
        addons: List<ManagedAddon>,
        targetUrl: String,
        delta: Int,
        normalizeUrl: (String) -> String
    ): List<ManagedAddon>? {
        val deduped = addons.distinctBy { normalizeUrl(it.manifestUrl) }
        if (delta == 0 || deduped.size < 2) return null
        val normTarget = normalizeUrl(targetUrl)
        val fromIndex = deduped.indexOfFirst {
            it.manifestUrl == targetUrl || normalizeUrl(it.manifestUrl) == normTarget
        }
        if (fromIndex < 0) return null
        val toIndex = (fromIndex + delta).coerceIn(0, deduped.lastIndex)
        if (toIndex == fromIndex) return null
        val mutable = deduped.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }

    /**
     * Reorders [addons] according to [orderedUrls] while preserving any addons absent from [orderedUrls]
     * in their previous relative order at the end (prevents accidental data loss).
     */
    fun reorderAddonsSafely(
        addons: List<ManagedAddon>,
        orderedUrls: List<String>,
        normalizeUrl: (String) -> String
    ): List<ManagedAddon> {
        val deduped = addons.distinctBy { normalizeUrl(it.manifestUrl) }
        if (deduped.size < 2 || orderedUrls.isEmpty()) return deduped
        val remaining = deduped.toMutableList()
        val result = ArrayList<ManagedAddon>(deduped.size)
        for (rawUrl in orderedUrls) {
            val norm = normalizeUrl(rawUrl)
            val matchIdx = remaining.indexOfFirst {
                it.manifestUrl == rawUrl || normalizeUrl(it.manifestUrl) == norm
            }
            if (matchIdx >= 0) {
                result.add(remaining.removeAt(matchIdx))
            }
        }
        result.addAll(remaining)
        return result
    }

    /**
     * Computes a deterministic priority bucket for Debrid-first sorting.
     * Lower bucket number ranks higher (0 = cached Debrid, 1 = standard/other).
     */
    fun debridPriorityBucket(
        isCached: Boolean,
        hasDebrid: Boolean,
        debridStreamsFirst: Boolean
    ): Int {
        return if (debridStreamsFirst && hasDebrid && isCached) 0 else 1
    }

    /**
     * Monotonic auto-play scoring boost aligned with user addon priority and Debrid-first setting.
     * Kept moderate (+100 for cached Debrid) so cached 1080p/720p wins over uncached equivalents
     * without letting a cached 480p beat a healthy uncached 1080p.
     */
    fun autoPlayPriorityBonus(
        isCached: Boolean,
        hasDebrid: Boolean,
        debridStreamsFirst: Boolean,
        addonPriorityIndex: Int
    ): Double {
        var bonus = 0.0
        if (debridStreamsFirst && hasDebrid && isCached) {
            bonus += 100.0
        }
        if (addonPriorityIndex != UNORDERED_PRIORITY && addonPriorityIndex >= 0) {
            // Smooth monotonic decay so addons beyond #8 still differentiate cleanly
            bonus += 60.0 / (1.0 + addonPriorityIndex * 0.25)
        }
        return bonus
    }
}
