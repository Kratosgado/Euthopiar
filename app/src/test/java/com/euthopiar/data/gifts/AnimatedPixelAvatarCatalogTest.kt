package com.euthopiar.data.gifts

import com.euthopiar.core.gifts.CosmeticSanitizer
import com.euthopiar.core.gifts.CosmeticSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedPixelAvatarCatalogTest {

    @Test
    fun allFourAnimatedPixelAvatarsAreRegisteredAndSanitizerValid() {
        val expectedKeys = listOf(
            "gift:pixel_cyber_cat",
            "gift:pixel_cinema_bot",
            "gift:pixel_sky_owl",
            "gift:pixel_mint_shiba",
        )
        assertEquals(expectedKeys, PixelArtCatalog.bundledAnimatedAvatarKeys)

        for (key in expectedKeys) {
            assertTrue("Expected animated avatar: $key", PixelArtCatalog.isAnimatedAvatar(key))
            assertEquals(key, CosmeticSanitizer.sanitizeCosmeticKey(key))
        }
        assertFalse(PixelArtCatalog.isAnimatedAvatar("gift:neon_fox"))
    }

    @Test
    fun allBundledCosmeticDescriptorsIncludeAnimatedAvatarsFirstWithUniqueKeys() {
        val descriptors = PixelArtCatalog.allBundledCosmeticDescriptors()
        val avatars = descriptors[CosmeticSlot.AVATAR_PRESET].orEmpty()
        val keys = avatars.map { it.key }

        assertEquals(keys.size, keys.distinct().size)
        assertEquals(
            listOf(
                "gift:pixel_cyber_cat",
                "gift:pixel_cinema_bot",
                "gift:pixel_sky_owl",
                "gift:pixel_mint_shiba",
            ),
            keys.take(4),
        )
        for (item in avatars.take(4)) {
            assertNotNull(item.label)
            assertTrue(item.label.isNotBlank())
        }
    }
}
