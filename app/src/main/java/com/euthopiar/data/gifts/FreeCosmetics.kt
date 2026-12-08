package com.euthopiar.data.gifts

import androidx.compose.runtime.staticCompositionLocalOf
import com.euthopiar.core.gifts.EntitlementSnapshot

/**
 * Every bundled avatar and pixel-art banner is available to everyone. There is no
 * entitlement server: this snapshot is built once from [PixelArtCatalog].
 */
object FreeCosmetics {
    val snapshot: EntitlementSnapshot by lazy {
        EntitlementSnapshot(cosmeticsBySlot = PixelArtCatalog.allBundledCosmeticDescriptors())
    }
}

val LocalEntitlements = staticCompositionLocalOf { FreeCosmetics.snapshot }
