package com.euthopiar.core.gifts

enum class CosmeticSlot {
    AVATAR_PRESET,
    PIXEL_BANNER,
}

data class UnlockedCosmeticItem(
    val slot: CosmeticSlot,
    val key: String,
    val label: String,
    val artUrl: String? = null,
    val thumbnailUrl: String? = null,
    val exclusivePerProfile: Boolean = true,
    val sourceTitle: String = "",
)

/** The set of cosmetics (avatars and pixel-art banners) a profile may pick from. */
data class EntitlementSnapshot(
    val cosmeticsBySlot: Map<CosmeticSlot, List<UnlockedCosmeticItem>> = emptyMap(),
) {
    val hasAnyCosmetics: Boolean
        get() = cosmeticsBySlot.values.any { it.isNotEmpty() }

    fun unlockedCosmetics(slot: CosmeticSlot): List<UnlockedCosmeticItem> =
        cosmeticsBySlot[slot].orEmpty()

    fun unlockedAvatars(): List<UnlockedCosmeticItem> = unlockedCosmetics(CosmeticSlot.AVATAR_PRESET)

    fun unlockedPixelBanners(): List<UnlockedCosmeticItem> = unlockedCosmetics(CosmeticSlot.PIXEL_BANNER)

    fun hasCosmetic(slot: CosmeticSlot, key: String): Boolean =
        unlockedCosmetics(slot).any { it.key == key }

    fun findCosmetic(slot: CosmeticSlot, key: String?): UnlockedCosmeticItem? =
        if (key.isNullOrBlank()) null else unlockedCosmetics(slot).firstOrNull { it.key == key }

    companion object {
        const val FREE_STARTER_BANNER_KEY = "scene.summer_meadow"
        val EMPTY = EntitlementSnapshot()
    }
}

object CosmeticSanitizer {
    private val KEY_REGEX = Regex("^[a-z0-9][a-z0-9._:-]{1,62}[a-z0-9]$")

    fun sanitizeCosmeticKey(raw: String?): String? {
        val clean = raw?.trim()?.lowercase().orEmpty()
        return if (KEY_REGEX.matches(clean)) clean else null
    }
}
