package com.euthopiar.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadJsonResponseTest {

    @Test
    fun findsMediaUrlInTopLevelOrWrappedJson() {
        val url = "https://cdn.example.com/movie.mkv"
        assertEquals(url, DownloadEngine.extractMediaUrlFromJson("""{"url":"$url"}"""))
        assertEquals(url, DownloadEngine.extractMediaUrlFromJson("""{"data":{"link":"$url"}}"""))
        assertEquals(url, DownloadEngine.extractMediaUrlFromJson("""{"streams":[{"url":"$url"}]}"""))
    }

    @Test
    fun reportsServerMessageWhenJsonHasNoMediaUrl() {
        val body = """{"error":"Link expired"}"""
        assertNull(DownloadEngine.extractMediaUrlFromJson(body))
        assertEquals("Source returned JSON instead of video: Link expired", DownloadEngine.describeJsonError(body))
        assertNull(DownloadEngine.extractMediaUrlFromJson("""{"url":"/relative/path"}"""))
    }

    @Test
    fun resolvesPlaylistEntriesAgainstThePlaylistThatServedThem() {
        val playlist = "https://cdn.example.com/v/abc/index.m3u8?token=1"
        assertEquals("https://cdn.example.com/v/abc/seg%201.ts", DownloadEngine.resolveHlsUrl(playlist, "seg 1.ts"))
        assertEquals("https://cdn.example.com/seg.ts", DownloadEngine.resolveHlsUrl(playlist, "/seg.ts"))
    }

    @Test
    fun inheritsOnlyMissingPlaylistQueryParameters() {
        val playlist = "https://cdn.example.com/index.m3u8?token=1&q=hd"
        assertEquals(
            "https://cdn.example.com/seg.ts?q=sd&token=1",
            DownloadEngine.withInheritedQuery("https://cdn.example.com/seg.ts?q=sd", playlist)
        )
    }
}
