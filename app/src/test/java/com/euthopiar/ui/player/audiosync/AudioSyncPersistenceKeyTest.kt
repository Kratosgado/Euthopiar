package com.euthopiar.ui.player.audiosync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AudioSyncPersistenceKeyTest {
    private fun key(url: String, episode: Int = 1, size: String? = null) =
        audioSyncPersistenceKey("tt1", 1, episode, url, "Server", size)

    @Test
    fun sameFileWithANewTokenKeepsItsKey() {
        val name = "Show.S01E01.1080p.WEB.mkv"
        assertEquals(key("https://a.example/x1/$name?token=1"), key("https://b.example/x2/$name?token=2"))
    }

    @Test
    fun otherEpisodesAndReleasesDiffer() {
        val url = "https://a.example/Show.S01.1080p.WEB.mkv"
        assertNotEquals(key(url), key(url, episode = 2))
        assertNotEquals(key(url), key("https://a.example/Show.S01.720p.HDTV.mkv"))
    }

    @Test
    fun serverAndSizeIdentifyAnUnnamedStream() {
        assertEquals(key("https://a.example/play?t=1", size = "2 GB"), key("https://a.example/play?t=2", size = "2 GB"))
    }

    @Test
    fun genericNamesWithoutASizeFallBackToTheLink() {
        val url = "https://a.example/video.mp4?t=1"
        assertEquals(url, key(url))
    }
}
