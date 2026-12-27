package com.euthopiar.core.js

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JsPluginStoragePersistenceTest {

    private lateinit var context: Context
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "plugins").deleteRecursively()
        File(context.filesDir, "js_plugins").deleteRecursively()
    }

    @Test
    fun initialize_migratesInlineCodeToDiskAndRewritesCompactMetadataOnly() = runBlocking {
        val pluginsRoot = File(context.filesDir, "plugins").apply { mkdirs() }
        val repoUrl = "https://example.com/manifest.json"
        val repoId = computeCanonicalRepoId(repoUrl)
        val inlineMarker = "INLINE_LEGACY_JS_PAYLOAD_MARKER_" + "x".repeat(4096)
        val diskMarker = "DISK_SCRIPT_PAYLOAD_MARKER_" + "y".repeat(4096)

        val repoDir = File(pluginsRoot, repoId).apply { mkdirs() }
        File(repoDir, "alpha.js").writeText("function getStreams() { return '$diskMarker'; }")

        val legacyScrapers = listOf(
            PluginScraper(
                id = "$repoId:alpha",
                repositoryUrl = repoUrl,
                repoId = repoId,
                name = "Alpha",
                version = "1.0.0",
                filename = "alpha.js",
                code = inlineMarker
            ),
            PluginScraper(
                id = "$repoId:alpha",
                repositoryUrl = repoUrl,
                repoId = repoId,
                name = "Alpha Duplicate",
                version = "1.0.0",
                filename = "alpha.js",
                code = inlineMarker
            ),
            PluginScraper(
                id = "$repoId:beta",
                repositoryUrl = repoUrl,
                repoId = repoId,
                name = "Beta",
                version = "1.0.0",
                filename = "beta.js",
                code = "function getStreams() { return '$inlineMarker'; }"
            )
        )
        val scrapersFile = File(pluginsRoot, "scrapers.json")
        scrapersFile.writeText(json.encodeToString(legacyScrapers))

        val storage = JsPluginStorage(context)
        storage.initialize()

        // Both distinct scrapers loaded with full script code in memory
        val loaded = storage.scrapersFlow.value
        assertEquals(2, loaded.size)
        assertTrue(loaded.first { it.id == "$repoId:alpha" }.code.contains(diskMarker))
        assertTrue(loaded.first { it.id == "$repoId:beta" }.code.contains(inlineMarker))

        // Inline-only script was migrated to its .js file on disk
        val betaScript = File(repoDir, "beta.js")
        assertTrue(betaScript.exists())
        assertTrue(betaScript.readText().contains(inlineMarker))

        // scrapers.json was rewritten compact and metadata-only (no JS payload embedded)
        val persistedJson = scrapersFile.readText()
        assertFalse("scrapers.json must not embed inline JS code", persistedJson.contains(inlineMarker))
        assertFalse("scrapers.json must not embed disk JS code", persistedJson.contains(diskMarker))
        assertFalse("scrapers.json must be compact (not pretty-printed)", persistedJson.contains("\n"))

        // Toggling a scraper must preserve the script on disk and keep scrapers.json metadata-only
        storage.toggleScraper("$repoId:beta", enabled = false)
        assertFalse(storage.scrapersFlow.value.first { it.id == "$repoId:beta" }.enabled)
        assertFalse(scrapersFile.readText().contains(inlineMarker))
        assertTrue(betaScript.readText().contains(inlineMarker))
    }
}
