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
}
