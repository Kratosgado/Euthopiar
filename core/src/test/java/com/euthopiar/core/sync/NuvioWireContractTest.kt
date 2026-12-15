package com.euthopiar.core.sync

import com.euthopiar.core.sync.nuvio.NuvioApiException
import com.euthopiar.core.sync.nuvio.NuvioLibraryItem
import com.euthopiar.core.sync.nuvio.NuvioProgress
import com.euthopiar.core.sync.nuvio.NuvioWatched
import com.euthopiar.core.sync.nuvio.NuvioWatchedKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the snake_case field names the Nuvio RPCs expect. */
class NuvioWireContractTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun progressUsesServerFieldNames() {
        val encoded = json.encodeToString(
            NuvioProgress("tt0903747", "series", "tt0903747:1:2", 1, 2, 120_000, 2_700_000, 1_700_000_000_000, "tt0903747_s1e2")
        )
        listOf("content_id", "content_type", "video_id", "last_watched", "progress_key").forEach {
            assertTrue("missing $it in $encoded", encoded.contains("\"$it\""))
        }
    }

    @Test
    fun serverRowDecodesWithMissingOptionalFields() {
        val item = json.decodeFromString<NuvioLibraryItem>(
            """{"content_id":"tt1","content_type":"movie","name":"X","extra":"ignored"}"""
        )
        assertEquals("POSTER", item.posterShape)
        assertNull(item.poster)
        assertTrue(item.genres.isEmpty())
        val watched = json.decodeFromString<NuvioWatched>("""{"content_id":"tt1","content_type":"movie"}""")
        assertEquals(0L, watched.watchedAt)
    }

    @Test
    fun deleteKeyOmitsNothingAndKeepsNullEpisodes() {
        val encoded = json.encodeToString(NuvioWatchedKey("tt1", null, null))
        assertTrue(encoded.contains("\"content_id\":\"tt1\""))
        assertTrue(encoded.contains("\"season\":null"))
    }

    @Test
    fun unauthorizedDetectionCoversBackendSessionErrors() {
        assertTrue(NuvioApiException(401, "x").isUnauthorized)
        assertTrue(NuvioApiException(403, "Unauthorized: valid session required for sync.").isUnauthorized)
        assertTrue(NuvioApiException(400, "JWT expired").isUnauthorized)
        assertFalse(NuvioApiException(500, "boom").isUnauthorized)
    }
}
