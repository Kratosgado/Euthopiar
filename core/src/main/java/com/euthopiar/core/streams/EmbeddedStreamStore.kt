package com.euthopiar.core.streams

/**
 * Streams that a Stremio addon ships inside its own meta response (`videos[].streams`, or `streams`
 * on the meta itself). They come from the source that provided the title, so they are tried
 * before any other addon or plugin is asked.
 */
object EmbeddedStreamStore {
    private const val MAX_ENTRIES = 600

    private val entries = object : LinkedHashMap<String, List<StreamItem>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<StreamItem>>?): Boolean =
            size > MAX_ENTRIES
    }

    fun put(videoId: String, streams: List<StreamItem>) {
        if (videoId.isBlank() || streams.isEmpty()) return
        synchronized(entries) { entries[videoId.trim()] = streams }
    }

    fun find(videoId: String, season: Int? = null, episode: Int? = null): List<StreamItem> {
        val id = videoId.trim()
        if (id.isBlank()) return emptyList()
        val candidates = buildList {
            add(id)
            if (season != null && episode != null) add("$id:$season:$episode")
        }
        synchronized(entries) {
            for (key in candidates) entries[key]?.let { return it }
        }
        return emptyList()
    }

    fun clear() = synchronized(entries) { entries.clear() }
}
