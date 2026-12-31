package com.euthopiar.core.streams

import com.euthopiar.core.addons.AddonManifest
import com.euthopiar.core.addons.AddonRepository
import com.euthopiar.core.addons.ManagedAddon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamPriorityPolicyTest {

    private fun addon(id: String, name: String, url: String) = ManagedAddon(
        manifestUrl = url,
        manifest = AddonManifest(id = id, name = name),
        userSetName = name,
        enabled = true
    )

    @Test
    fun moveAddonInList_movesUpDownAndRespectsBounds() {
        val list = listOf(
            addon("a", "Torrentio", "https://a.example/manifest.json"),
            addon("b", "MediaFusion", "https://b.example/manifest.json"),
            addon("c", "Comet", "https://c.example/manifest.json")
        )

        assertNull(StreamPriorityPolicy.moveAddonInList(list, list[0].manifestUrl, -1, AddonRepository::normalizeAddonUrl))
        assertNull(StreamPriorityPolicy.moveAddonInList(list, list[2].manifestUrl, 1, AddonRepository::normalizeAddonUrl))

        val movedUp = StreamPriorityPolicy.moveAddonInList(list, list[2].manifestUrl, -1, AddonRepository::normalizeAddonUrl)!!
        assertEquals(listOf("a", "c", "b"), movedUp.map { it.manifest?.id })

        val movedDown = StreamPriorityPolicy.moveAddonInList(list, list[0].manifestUrl, 1, AddonRepository::normalizeAddonUrl)!!
        assertEquals(listOf("b", "a", "c"), movedDown.map { it.manifest?.id })
    }

    @Test
    fun reorderAddonsSafely_preservesUnlistedAddonsAtEnd() {
        val list = listOf(
            addon("a", "One", "https://a.example/manifest.json"),
            addon("b", "Two", "https://b.example/manifest.json"),
            addon("c", "Three", "https://c.example/manifest.json")
        )
        val reordered = StreamPriorityPolicy.reorderAddonsSafely(
            addons = list,
            orderedUrls = listOf("https://c.example/manifest.json"),
            normalizeUrl = AddonRepository::normalizeAddonUrl
        )
        assertEquals(listOf("c", "a", "b"), reordered.map { it.manifest?.id })
    }

    @Test
    fun resolveAddonPriorityIndex_matchesIdPrefixAndDisplayNameAndFallsBackToUnordered() {
        val list = listOf(
            addon("com.torrentio", "Torrentio RD", "https://t.example/manifest.json"),
            addon("com.comet", "Comet", "https://c.example/manifest.json")
        )
        val order = StreamPriorityPolicy.buildAddonOrderIndex(list)

        assertEquals(
            0,
            StreamPriorityPolicy.resolveAddonPriorityIndex("addon:com.torrentio", null, emptyList(), order)
        )
        assertEquals(
            1,
            StreamPriorityPolicy.resolveAddonPriorityIndex(null, null, listOf("Comet"), order)
        )
        assertEquals(
            StreamPriorityPolicy.UNORDERED_PRIORITY,
            StreamPriorityPolicy.resolveAddonPriorityIndex("plugin:hdhub4u", "HDHub4u", listOf("HDHub4u"), order)
        )
    }

    @Test
    fun debridPriorityBucket_andAutoPlayBonus_followToggleAndAddonOrder() {
        assertEquals(0, StreamPriorityPolicy.debridPriorityBucket(isCached = true, hasDebrid = true, debridStreamsFirst = true))
        assertEquals(1, StreamPriorityPolicy.debridPriorityBucket(isCached = false, hasDebrid = true, debridStreamsFirst = true))
        assertEquals(1, StreamPriorityPolicy.debridPriorityBucket(isCached = true, hasDebrid = false, debridStreamsFirst = true))
        assertEquals(1, StreamPriorityPolicy.debridPriorityBucket(isCached = true, hasDebrid = true, debridStreamsFirst = false))

        val firstAddonCached = StreamPriorityPolicy.autoPlayPriorityBonus(
            isCached = true, hasDebrid = true, debridStreamsFirst = true, addonPriorityIndex = 0
        )
        val secondAddonCached = StreamPriorityPolicy.autoPlayPriorityBonus(
            isCached = true, hasDebrid = true, debridStreamsFirst = true, addonPriorityIndex = 1
        )
        val uncachedFirst = StreamPriorityPolicy.autoPlayPriorityBonus(
            isCached = false, hasDebrid = true, debridStreamsFirst = true, addonPriorityIndex = 0
        )
        assertTrue(firstAddonCached > secondAddonCached)
        assertTrue(secondAddonCached > uncachedFirst)
    }

    @Test
    fun buildAddonOrderIndex_keepsDuplicateAddonIdsDistinctByFullUrl() {
        val list = listOf(
            addon("com.torrentio", "Torrentio", "https://torrentio.strem.fun/realdebrid=key1/manifest.json"),
            addon("com.torrentio", "Torrentio", "https://torrentio.strem.fun/torbox=key2/manifest.json")
        )
        val order = StreamPriorityPolicy.buildAddonOrderIndex(list)

        assertEquals(
            0,
            StreamPriorityPolicy.resolveAddonPriorityIndex(
                "https://torrentio.strem.fun/realdebrid=key1/manifest.json", null, emptyList(), order
            )
        )
        assertEquals(
            1,
            StreamPriorityPolicy.resolveAddonPriorityIndex(
                "https://torrentio.strem.fun/torbox=key2/manifest.json", null, emptyList(), order
            )
        )
    }

    @Test
    fun autoPlayPriorityBonus_decaysMonotonicallyBeyondEightAddons() {
        val idx8 = StreamPriorityPolicy.autoPlayPriorityBonus(false, false, false, 8)
        val idx9 = StreamPriorityPolicy.autoPlayPriorityBonus(false, false, false, 9)
        val idx15 = StreamPriorityPolicy.autoPlayPriorityBonus(false, false, false, 15)
        assertTrue(idx8 > idx9)
        assertTrue(idx9 > idx15)
        assertTrue(idx15 > 0.0)
    }
}
