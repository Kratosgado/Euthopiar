package com.euthopiar.core.addons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCatalogEligibilityTest {
    private fun definitions(catalogs: String) = buildHomeCatalogDefinitions(
        listOf(
            ManagedAddon(
                manifestUrl = "https://a.example/manifest.json",
                manifest = AddonManifestParser.parse(
                    "https://a.example/manifest.json",
                    """{"id":"a","name":"A","version":"1.0.0","types":["movie"],"resources":["catalog"],"catalogs":[$catalogs]}"""
                )
            )
        )
    )

    @Test
    fun honorsShowInHome() {
        val shown = definitions(
            """{"type":"movie","id":"hidden","showInHome":false},{"type":"movie","id":"plain"}"""
        )
        assertEquals(listOf("plain"), shown.map { it.catalogId })
    }

    @Test
    fun requiredGenreWithADefaultIsRequestedWithIt() {
        val shown = definitions(
            """{"type":"movie","id":"g","extra":[{"name":"genre","isRequired":true,"default":"Drama"}]}"""
        )
        assertTrue(shown.single().buildCatalogUrl().contains("genre=Drama"))
    }

    @Test
    fun searchOnlyAndUnfillableCatalogsStayOff() {
        val shown = definitions(
            """{"type":"movie","id":"s","showInHome":true,"extra":[{"name":"search","isRequired":true}]},
               {"type":"movie","id":"g","extra":[{"name":"genre","isRequired":true}]}"""
        )
        assertEquals(emptyList<String>(), shown.map { it.catalogId })
    }
}
