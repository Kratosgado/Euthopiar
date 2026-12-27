package com.euthopiar.core.streams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamBadgeEngineTest {

    @Test
    fun normalizeBadgeManifestUrlsHandlesDirectGithubRepoAndBlob() {
        assertEquals(
            listOf("https://xperience-app.com/badges/7e2dd228.json"),
            StreamBadgeEngine.normalizeBadgeManifestUrls("https://xperience-app.com/badges/7e2dd228.json"),
        )
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/badges.json",
                "https://raw.githubusercontent.com/farizmohd70/FR-Badges/master/badges.json",
            ),
            StreamBadgeEngine.normalizeBadgeManifestUrls("https://github.com/farizmohd70/FR-Badges.git"),
        )
        assertEquals(
            listOf("https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/badges-frost.json"),
            StreamBadgeEngine.normalizeBadgeManifestUrls("https://github.com/farizmohd70/FR-Badges/blob/main/badges-frost.json"),
        )
    }

    @Test
    fun detectsBadgeJsonVsStremioManifest() {
        val badgeJson = """{"groups":[],"filters":[{"id":"r-4k","name":"4K","pattern":"(?i)4k","isEnabled":true}]}"""
        val stremioJson = """{"id":"org.example","name":"Example","version":"1.0.0","resources":["stream"]}"""
        assertTrue(StreamBadgeEngine.looksLikeBadgePackJson(badgeJson))
        assertFalse(StreamBadgeEngine.looksLikeBadgePackJson(stremioJson))
    }

    @Test
    fun compilesXperienceAndFrBadgesAndMatchesCleanlyWithoutDuplicates() {
        val xperienceJson = """
            {
              "groups": [
                {"id":"gr","name":"Resolution"},
                {"id":"gv","name":"Visual"},
                {"id":"gp","name":"Provider"}
              ],
              "filters": [
                {
                  "type":"filter","id":"r-4k","name":"4K","groupId":"gr",
                  "pattern":"(?i)^(?=.*(?:2160[pi]?|4k|uhd))(?!.*(?:1080[pi]?|720[pi]?))",
                  "imageURL":"https://cdn.xperience-app.com/badges/xp_prism/r-4k.webp?v=13",
                  "tagColor":"#00000000","borderColor":"#00000000","textColor":"#FFFFFF","tagStyle":"bordered","isEnabled":true
                },
                {
                  "type":"filter","id":"r-1080","name":"1080p","groupId":"gr",
                  "pattern":"(?i)\\b1080[pi]?\\b",
                  "imageURL":"https://cdn.xperience-app.com/badges/xp_prism/r-1080.webp?v=13",
                  "isEnabled":true
                },
                {
                  "type":"filter","id":"dv-bad","name":"Broken","groupId":"gv",
                  "pattern":"(?i)([unclosed",
                  "isEnabled":true
                },
                {
                  "type":"filter","id":"disabled-tag","name":"Disabled","groupId":"gp",
                  "pattern":"(?i)crunchyroll",
                  "isEnabled":false
                },
                {
                  "type":"filter","id":"p-crunchyroll","name":"Crunchyroll","groupId":"gp",
                  "pattern":"(?i)\\b(?:cr|crunchyroll)\\b",
                  "imageURL":"https://cdn.xperience-app.com/badges/xp_prism/p-crunchyroll.webp?v=13",
                  "isEnabled":true
                }
              ]
            }
        """.trimIndent()

        val frJson = """
            {
              "groups": [{"id":"editions","name":"Editions & Cuts"}],
              "filters": [
                {
                  "id":"edition-imax-enhanced","groupId":"editions","name":"IMAX Enhanced",
                  "pattern":"(?i)\\b(imax[\\s._-]*enhanced)\\b",
                  "imageURL":"https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/Badges/imax-enhanced.png",
                  "tagColor":"#00000000","borderColor":"#00000000","textColor":"#00000000",
                  "tagStyle":"filled and bordered","isEnabled":true,"type":"filter"
                }
              ]
            }
        """.trimIndent()

        val xp = StreamBadgeEngine.parsePackJson(xperienceJson).getOrThrow()
        val fr = StreamBadgeEngine.parsePackJson(frJson).getOrThrow()
        val ruleset = StreamBadgeEngine.compilePacks(
            listOf(
                "https://xperience-app.com/badges/demo.json" to xp,
                "https://raw.githubusercontent.com/farizmohd70/FR-Badges/main/badges.json" to fr,
            ),
            version = 1,
        )

        assertEquals(4, ruleset.rules.size) // r-4k, r-1080, p-crunchyroll, imax-enhanced (broken regex & disabled excluded)
        assertTrue(StreamBadgeSlot.RESOLUTION in ruleset.coveredSlots)
        assertTrue(StreamBadgeSlot.PROVIDER in ruleset.coveredSlots)
        assertTrue(StreamBadgeSlot.EDITION in ruleset.coveredSlots)
        assertFalse(StreamBadgeSlot.CODEC in ruleset.coveredSlots)

        val matched = StreamBadgeEngine.matchText(
            "Dune 2024 2160p UHD IMAX Enhanced Crunchyroll WEB-DL",
            ruleset,
        )
        assertEquals(listOf("4K", "Crunchyroll", "IMAX Enhanced"), matched.map { it.name })
        assertTrue(matched.all { it.imageUrl != null })
    }

    @Test
    fun parseVisibleColorArgbTreatsTransparentAsNull() {
        assertNull(StreamBadgeEngine.parseVisibleColorArgb("#00000000"))
        assertNull(StreamBadgeEngine.parseVisibleColorArgb("bad"))
        assertNotNull(StreamBadgeEngine.parseVisibleColorArgb("#FF4D6D"))
        assertEquals(0xFFFF4D6D.toInt(), StreamBadgeEngine.parseVisibleColorArgb("#FF4D6D"))
    }
}
