package com.euthopiar.data.gifts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.GiftCategory
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import kotlin.math.abs

data class BundledPixelBanner(
    val key: String,
    val title: String,
    val subtitle: String,
    val accentColor: Color,
    val scrimTint: Color,
    val bitmap: ImageBitmap,
    val spriteSheetAssetPath: String? = null,
    val frameWidth: Int = bitmap.width,
    val frameHeight: Int = bitmap.height,
    val frameCount: Int = 1,
    val frameDurationMs: Int = 100,
)

data class BundledGiftedAvatar(
    val key: String,
    val title: String,
    val accentColor: Color,
    val bitmap: ImageBitmap,
)

/**
 * Generates crisp pixel-art sprites and scenes at integer grid resolution
 * so Compose can scale them with [androidx.compose.ui.graphics.FilterQuality.None].
 * Unknown future server keys fall back deterministically without code updates.
 */
object PixelArtCatalog {

    private val bannerCache = LinkedHashMap<String, BundledPixelBanner>()
    private val bannerFramesCache = LinkedHashMap<String, List<ImageBitmap>>()
    private val avatarCache = LinkedHashMap<String, BundledGiftedAvatar>()

    val bundledBannerKeys: List<String> = listOf(
        "pixel.neon_skyline",
        "pixel.midnight_cinema",
        "pixel.starlight_arcade",
        "pixel.sunset_overdrive",
        "pixel.midnight_tram",
        "pixel.rooftop_cinema",
        "pixel.ocean_observatory",
        "pixel.alpine_station",
        "pixel.zen_courtyard",
    )

    val bundledAvatarKeys: List<String> = listOf(
        "gift:neon_fox",
        "gift:astral_bot",
        "gift:crimson_oni",
        "gift:golden_koi",
    )

    private val bundledAvatarAssetUris: Map<String, String> = buildMap {
        put("gift:neon_fox", "file:///android_asset/profiles/gift_neon_fox.webp")
        put("gift:astral_bot", "file:///android_asset/profiles/gift_astral_bot.webp")
        put("gift:crimson_oni", "file:///android_asset/profiles/gift_crimson_oni.webp")
        put("gift:golden_koi", "file:///android_asset/profiles/gift_golden_koi.webp")
        for (index in 1..10) {
            put("gift:premium_avatar_$index", "file:///android_asset/profiles/gift_premium_avatar_${index}.webp")
        }
    }

    fun resolveBundledAvatarAssetUri(key: String?): String? {
        val cleanKey = key?.trim()?.lowercase().orEmpty()
        if (cleanKey.isEmpty()) return null
        return bundledAvatarAssetUris[cleanKey]
    }

    /**
     * Full client-known premium cosmetics catalog used when a verified Google VIP/Creator
     * receipt grants `"creator_all_access"`, ensuring new cosmetics unlock automatically.
     */
    fun allBundledCosmeticDescriptors(): Map<CosmeticSlot, List<UnlockedCosmeticItem>> {
        val seenKeys = LinkedHashSet<String>()
        val avatars = ArrayList<UnlockedCosmeticItem>(bundledAvatarAssetUris.size + bundledAvatarKeys.size)
        for (key in bundledAvatarKeys) {
            val resolved = resolveAvatar(key)
            if (seenKeys.add(resolved.key)) {
                avatars.add(
                    UnlockedCosmeticItem(
                        slot = CosmeticSlot.AVATAR_PRESET,
                        key = resolved.key,
                        label = resolved.title,
                        sourceTitle = "Creator Studio All-Access",
                        grantCategory = GiftCategory.GOODWILL,
                    )
                )
            }
        }
        for (key in bundledAvatarAssetUris.keys) {
            if (seenKeys.add(key)) {
                avatars.add(
                    UnlockedCosmeticItem(
                        slot = CosmeticSlot.AVATAR_PRESET,
                        key = key,
                        label = humanizeBundledAvatarLabel(key),
                        sourceTitle = "Creator Studio All-Access",
                        grantCategory = GiftCategory.GOODWILL,
                    )
                )
            }
        }

        val banners = bundledBannerKeys.map { key ->
            val resolved = resolveBanner(key)
            UnlockedCosmeticItem(
                slot = CosmeticSlot.PIXEL_BANNER,
                key = resolved.key,
                label = resolved.title,
                sourceTitle = "Creator Studio All-Access",
                grantCategory = GiftCategory.GOODWILL,
            )
        }

        return mapOf(
            CosmeticSlot.AVATAR_PRESET to avatars,
            CosmeticSlot.PIXEL_BANNER to banners,
        )
    }

    private fun humanizeBundledAvatarLabel(key: String): String {
        val suffix = key.substringAfter("gift:premium_avatar_", "")
        return if (suffix.isNotEmpty()) {
            "Premium Avatar $suffix"
        } else {
            key.substringAfter(':').replace('_', ' ').split(' ').joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        }
    }

    fun resolveBanner(key: String, titleOverride: String? = null): BundledPixelBanner {
        val cleanKey = key.trim().lowercase()
        val cached = bannerCache[cleanKey]
        if (cached != null) {
            return if (titleOverride.isNullOrBlank()) cached else cached.copy(title = titleOverride)
        }
        val built = animatedBannerSpecs[cleanKey]?.let { buildAnimatedSpriteBanner(cleanKey, it) }
            ?: buildProceduralFallbackBanner(cleanKey, titleOverride ?: cleanKey)
        bannerCache[cleanKey] = built
        return if (titleOverride.isNullOrBlank()) built else built.copy(title = titleOverride)
    }

    /**
     * Decodes and slices horizontal pixel sprite sheets from assets on first access.
     * Falls back cleanly to single-frame [BundledPixelBanner.bitmap] if unavailable.
     */
    @Synchronized
    fun resolveBannerFrames(context: Context, key: String): List<ImageBitmap> {
        val cleanKey = key.trim().lowercase()
        bannerFramesCache[cleanKey]?.let { return it }

        val banner = resolveBanner(cleanKey)
        val assetPath = banner.spriteSheetAssetPath
        if (assetPath.isNullOrBlank() || banner.frameCount <= 1) {
            val single = listOf(banner.bitmap)
            bannerFramesCache[cleanKey] = single
            return single
        }

        val decoded = runCatching {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sheet = context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null

            try {
                val fw = banner.frameWidth.coerceAtLeast(1)
                val fh = banner.frameHeight.coerceAtLeast(1)
                val maxFrames = (sheet.width / fw).coerceAtMost(banner.frameCount)
                if (maxFrames <= 0 || sheet.height < fh) return@runCatching null

                ArrayList<ImageBitmap>(maxFrames).apply {
                    for (i in 0 until maxFrames) {
                        val frameBmp = Bitmap.createBitmap(sheet, i * fw, 0, fw, fh)
                        add(frameBmp.asImageBitmap())
                    }
                }
            } finally {
                if (!sheet.isRecycled) sheet.recycle()
            }
        }.getOrNull()

        val result = if (!decoded.isNullOrEmpty()) decoded else listOf(banner.bitmap)
        bannerFramesCache[cleanKey] = result
        return result
    }

    fun resolveAvatar(key: String, titleOverride: String? = null): BundledGiftedAvatar {
        val cleanKey = key.trim().lowercase()
        val cached = avatarCache[cleanKey]
        if (cached != null) {
            return if (titleOverride.isNullOrBlank()) cached else cached.copy(title = titleOverride)
        }
        val built = when (cleanKey) {
            "gift:neon_fox" -> buildNeonFoxAvatar()
            "gift:astral_bot" -> buildAstralBotAvatar()
            "gift:crimson_oni" -> buildCrimsonOniAvatar()
            "gift:golden_koi" -> buildGoldenKoiAvatar()
            else -> buildFallbackPixelAvatar(cleanKey, titleOverride ?: cleanKey)
        }
        avatarCache[cleanKey] = built
        return if (titleOverride.isNullOrBlank()) built else built.copy(title = titleOverride)
    }

    private fun newPixelCanvas(w: Int, h: Int): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return bmp to Canvas(bmp)
    }

    private fun Paint.pixelAt(canvas: Canvas, x: Int, y: Int, color: Int, w: Int = 1, h: Int = 1) {
        this.color = color
        canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), this)
    }

    private data class FallbackBlock(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val argb: Int,
    )

    private data class AnimatedBannerSpec(
        val title: String,
        val subtitle: String,
        val accentArgb: Long,
        val scrimArgb: Long,
        val midSkyArgb: Int,
        val groundArgb: Int,
        val assetPath: String,
        val accentBlocks: List<FallbackBlock>,
    )

    private val animatedBannerSpecs: Map<String, AnimatedBannerSpec> = mapOf(
        "pixel.neon_skyline" to AnimatedBannerSpec(
            title = "Neon Skyline",
            subtitle = "Animated Cyber Harbor Rain",
            accentArgb = 0xFF00F0FF,
            scrimArgb = 0xFF040B14,
            midSkyArgb = 0xFF0A202E.toInt(),
            groundArgb = 0xFF050E19.toInt(),
            assetPath = "banners/pixel_neon_skyline_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(91, 4, 22, 29, 0xFF050D16.toInt()),
                FallbackBlock(94, 7, 16, 7, 0xFF00F0FF.toInt()),
                FallbackBlock(119, 11, 5, 13, 0xFFFF2A85.toInt()),
                FallbackBlock(58, 24, 122, 2, 0xFF183446.toInt()),
                FallbackBlock(92, 22, 24, 2, 0xFF00F0FF.toInt()),
            ),
        ),
        "pixel.midnight_cinema" to AnimatedBannerSpec(
            title = "Midnight Cinema",
            subtitle = "Animated Velvet Premiere Palace",
            accentArgb = 0xFFFFB84D,
            scrimArgb = 0xFF0B0510,
            midSkyArgb = 0xFF200E26.toInt(),
            groundArgb = 0xFF09060E.toInt(),
            assetPath = "banners/pixel_midnight_cinema_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(72, 13, 76, 21, 0xFF26162A.toInt()),
                FallbackBlock(107, 2, 6, 16, 0xFF901834.toInt()),
                FallbackBlock(82, 18, 56, 6, 0xFFFFB84D.toInt()),
                FallbackBlock(100, 25, 20, 9, 0xFFD92B4B.toInt()),
                FallbackBlock(108, 27, 4, 6, 0xFFFFEEB8.toInt()),
            ),
        ),
        "pixel.starlight_arcade" to AnimatedBannerSpec(
            title = "Starlight Arcade",
            subtitle = "Animated Cosmic CRT Parlor",
            accentArgb = 0xFF36F5FF,
            scrimArgb = 0xFF0D061F,
            midSkyArgb = 0xFF27114E.toInt(),
            groundArgb = 0xFF0B0718.toInt(),
            assetPath = "banners/pixel_starlight_arcade_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(84, 8, 44, 6, 0xFFFFD84D.toInt()),
                FallbackBlock(70, 16, 80, 2, 0xFFFF4FD8.toInt()),
                FallbackBlock(76, 22, 10, 10, 0xFF36F5FF.toInt()),
                FallbackBlock(90, 22, 10, 10, 0xFFFF4FD8.toInt()),
                FallbackBlock(104, 22, 10, 10, 0xFF4DFF88.toInt()),
            ),
        ),
        "pixel.sunset_overdrive" to AnimatedBannerSpec(
            title = "Sunset Overdrive",
            subtitle = "Animated Outrun Coastal Highway",
            accentArgb = 0xFFFFB938,
            scrimArgb = 0xFF16071A,
            midSkyArgb = 0xFFB23034.toInt(),
            groundArgb = 0xFF0E0714.toInt(),
            assetPath = "banners/pixel_sunset_overdrive_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(116, 8, 24, 16, 0xFFFFB938.toInt()),
                FallbackBlock(0, 26, 180, 6, 0xFF4E162E.toInt()),
                FallbackBlock(82, 31, 24, 5, 0xFFA43456.toInt()),
                FallbackBlock(106, 35, 16, 1, 0xFFFFF099.toInt()),
                FallbackBlock(74, 15, 2, 18, 0xFF0F0614.toInt()),
            ),
        ),
        "pixel.midnight_tram" to AnimatedBannerSpec(
            title = "Midnight Tram",
            subtitle = "Animated Neo-Noir Skyline",
            accentArgb = 0xFF46D2FF,
            scrimArgb = 0xFF070B19,
            midSkyArgb = 0xFF0C1328.toInt(),
            groundArgb = 0xFF060A16.toInt(),
            assetPath = "banners/pixel_midnight_tram_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(92, 24, 28, 1, 0xFF203458.toInt()),
                FallbackBlock(98, 22, 12, 1, 0xFFFFB84D.toInt()),
                FallbackBlock(98, 23, 12, 1, 0xFF46D2FF.toInt()),
                FallbackBlock(120, 11, 16, 21, 0xFF101A34.toInt()),
                FallbackBlock(119, 12, 1, 7, 0xFF46D2FF.toInt()),
                FallbackBlock(125, 14, 8, 2, 0xFFFFB84D.toInt()),
            ),
        ),
        "pixel.rooftop_cinema" to AnimatedBannerSpec(
            title = "Rooftop Cinema",
            subtitle = "Animated Sunset Terrace",
            accentArgb = 0xFFFFB84D,
            scrimArgb = 0xFF160C20,
            midSkyArgb = 0xFF401C2E.toInt(),
            groundArgb = 0xFF120C16.toInt(),
            assetPath = "banners/pixel_rooftop_cinema_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(74, 15, 15, 14, 0xFF26161E.toInt()),
                FallbackBlock(80, 21, 4, 3, 0xFFFFB84D.toInt()),
                FallbackBlock(117, 13, 28, 14, 0xFF8462C4.toInt()),
                FallbackBlock(120, 15, 22, 9, 0xFFFFB84D.toInt()),
                FallbackBlock(102, 13, 2, 1, 0xFFFFE8AE.toInt()),
            ),
        ),
        "pixel.ocean_observatory" to AnimatedBannerSpec(
            title = "Ocean Observatory",
            subtitle = "Animated Abyssal Reef",
            accentArgb = 0xFF46D2FF,
            scrimArgb = 0xFF041216,
            midSkyArgb = 0xFF092C32.toInt(),
            groundArgb = 0xFF030D10.toInt(),
            assetPath = "banners/pixel_ocean_observatory_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(82, 15, 32, 17, 0xFF1C2A2E.toInt()),
                FallbackBlock(85, 18, 26, 11, 0xFF123844.toInt()),
                FallbackBlock(92, 26, 12, 2, 0xFFFFB84D.toInt()),
                FallbackBlock(128, 12, 8, 5, 0xFF46D2FF.toInt()),
                FallbackBlock(136, 19, 7, 4, 0xFF6EF2B7.toInt()),
            ),
        ),
        "pixel.alpine_station" to AnimatedBannerSpec(
            title = "Alpine Station",
            subtitle = "Animated Aurora Valley",
            accentArgb = 0xFFFFB84D,
            scrimArgb = 0xFF080F12,
            midSkyArgb = 0xFF0F1F23.toInt(),
            groundArgb = 0xFF070E12.toInt(),
            assetPath = "banners/pixel_alpine_station_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(64, 5, 62, 3, 0xFF36B276.toInt()),
                FallbackBlock(86, 15, 38, 4, 0xFFA4CEDE.toInt()),
                FallbackBlock(88, 19, 34, 12, 0xFF2A1A1C.toInt()),
                FallbackBlock(92, 22, 7, 5, 0xFFFFB84D.toInt()),
                FallbackBlock(106, 22, 7, 5, 0xFFFFB84D.toInt()),
            ),
        ),
        "pixel.zen_courtyard" to AnimatedBannerSpec(
            title = "Zen Courtyard",
            subtitle = "Animated Misty Bamboo Garden",
            accentArgb = 0xFFFFB84D,
            scrimArgb = 0xFF140C12,
            midSkyArgb = 0xFF321C26.toInt(),
            groundArgb = 0xFF081212.toInt(),
            assetPath = "banners/pixel_zen_courtyard_180x40_24f.png",
            accentBlocks = listOf(
                FallbackBlock(74, 11, 18, 4, 0xFF38A07E.toInt()),
                FallbackBlock(77, 15, 12, 13, 0xFF36161A.toInt()),
                FallbackBlock(90, 23, 38, 3, 0xFF602424.toInt()),
                FallbackBlock(103, 18, 4, 4, 0xFFFFB84D.toInt()),
                FallbackBlock(124, 9, 14, 4, 0xFFFF6B9D.toInt()),
            ),
        ),
    )

    private fun buildAnimatedSpriteBanner(
        key: String,
        spec: AnimatedBannerSpec,
    ): BundledPixelBanner {
        val w = 180
        val h = 40
        val (bmp, c) = newPixelCanvas(w, h)
        val p = Paint().apply { isAntiAlias = false }

        // Fallback frame matching palette & 180x40 safe-zone geometry if asset unavailable
        p.pixelAt(c, 0, 0, spec.scrimArgb.toInt(), w, 14)
        p.pixelAt(c, 0, 14, spec.midSkyArgb, w, 18)
        for (block in spec.accentBlocks) {
            p.pixelAt(c, block.x, block.y, block.argb, block.w, block.h)
        }
        p.pixelAt(c, 0, 32, spec.groundArgb, w, 8)

        return BundledPixelBanner(
            key = key,
            title = spec.title,
            subtitle = spec.subtitle,
            accentColor = Color(spec.accentArgb),
            scrimTint = Color(spec.scrimArgb),
            bitmap = bmp.asImageBitmap(),
            spriteSheetAssetPath = spec.assetPath,
            frameWidth = w,
            frameHeight = h,
            frameCount = 24,
            frameDurationMs = 100,
        )
    }

    private fun buildProceduralFallbackBanner(key: String, title: String): BundledPixelBanner {
        val w = 64
        val h = 24
        val (bmp, c) = newPixelCanvas(w, h)
        val p = Paint().apply { isAntiAlias = false }
        val seed = abs(key.hashCode())
        val hues = intArrayOf(0xFF46D2FF.toInt(), 0xFF6EF2B7.toInt(), 0xFFB388FF.toInt(), 0xFFFFB84D.toInt())
        val accent = hues[seed % hues.size]
        p.pixelAt(c, 0, 0, 0xFF0A0F1E.toInt(), w, h)
        for (i in 0 until 24) {
            val px = (seed + i * 17) % w
            val py = (seed + i * 7) % (h - 4)
            p.pixelAt(c, px, py, if (i % 3 == 0) accent else (0x55FFFFFF).toInt())
        }
        p.pixelAt(c, 0, h - 3, (accent and 0x00FFFFFF) or 0x55000000, w, 1)
        return BundledPixelBanner(
            key = key,
            title = title,
            subtitle = "Creator Pixel Backdrop",
            accentColor = Color(accent),
            scrimTint = Color(0xFF090D18),
            bitmap = bmp.asImageBitmap(),
        )
    }

    private fun buildNeonFoxAvatar(): BundledGiftedAvatar {
        val (bmp, c) = newPixelCanvas(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        p.pixelAt(c, 0, 0, 0xFF0C1528.toInt(), 16, 16)
        // Fox ears & head silhouette
        p.pixelAt(c, 3, 2, 0xFFFF7A3D.toInt(), 2, 4)
        p.pixelAt(c, 11, 2, 0xFFFF7A3D.toInt(), 2, 4)
        p.pixelAt(c, 4, 5, 0xFFFF7A3D.toInt(), 8, 7)
        p.pixelAt(c, 5, 9, 0xFFF7EFE5.toInt(), 6, 4)
        p.pixelAt(c, 5, 7, 0xFF46D2FF.toInt(), 2, 2) // cyan visor eye
        p.pixelAt(c, 9, 7, 0xFF46D2FF.toInt(), 2, 2)
        p.pixelAt(c, 7, 11, 0xFF0C1528.toInt(), 2, 1)
        return BundledGiftedAvatar("gift:neon_fox", "Neon Fox", Color(0xFF46D2FF), bmp.asImageBitmap())
    }

    private fun buildAstralBotAvatar(): BundledGiftedAvatar {
        val (bmp, c) = newPixelCanvas(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        p.pixelAt(c, 0, 0, 0xFF100E24.toInt(), 16, 16)
        p.pixelAt(c, 7, 1, 0xFFB388FF.toInt(), 2, 3)
        p.pixelAt(c, 4, 4, 0xFF28244A.toInt(), 8, 8)
        p.pixelAt(c, 5, 6, 0xFF6EF2FF.toInt(), 6, 3)
        p.pixelAt(c, 6, 7, 0xFFFFFFFF.toInt(), 1, 1)
        p.pixelAt(c, 9, 7, 0xFFFFFFFF.toInt(), 1, 1)
        p.pixelAt(c, 6, 10, 0xFFB388FF.toInt(), 4, 1)
        return BundledGiftedAvatar("gift:astral_bot", "Astral Bot", Color(0xFFB388FF), bmp.asImageBitmap())
    }

    private fun buildCrimsonOniAvatar(): BundledGiftedAvatar {
        val (bmp, c) = newPixelCanvas(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        p.pixelAt(c, 0, 0, 0xFF1C0910.toInt(), 16, 16)
        p.pixelAt(c, 4, 2, 0xFFF5ECE0.toInt(), 2, 3) // left horn
        p.pixelAt(c, 10, 2, 0xFFF5ECE0.toInt(), 2, 3) // right horn
        p.pixelAt(c, 3, 5, 0xFFD93848.toInt(), 10, 8)
        p.pixelAt(c, 5, 7, 0xFFFFD166.toInt(), 2, 2)
        p.pixelAt(c, 9, 7, 0xFFFFD166.toInt(), 2, 2)
        p.pixelAt(c, 5, 11, 0xFFF5ECE0.toInt(), 1, 2)
        p.pixelAt(c, 10, 11, 0xFFF5ECE0.toInt(), 1, 2)
        return BundledGiftedAvatar("gift:crimson_oni", "Crimson Oni", Color(0xFFD93848), bmp.asImageBitmap())
    }

    private fun buildGoldenKoiAvatar(): BundledGiftedAvatar {
        val (bmp, c) = newPixelCanvas(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        p.pixelAt(c, 0, 0, 0xFF0A1B2E.toInt(), 16, 16)
        p.pixelAt(c, 3, 11, (0x3346D2FF).toInt(), 10, 2)
        p.pixelAt(c, 4, 6, 0xFFFFB84D.toInt(), 8, 5)
        p.pixelAt(c, 6, 4, 0xFFFF7A45.toInt(), 4, 3)
        p.pixelAt(c, 5, 7, 0xFFFFFFFF.toInt(), 2, 2)
        p.pixelAt(c, 11, 5, 0xFFFFD166.toInt(), 3, 5)
        return BundledGiftedAvatar("gift:golden_koi", "Golden Koi", Color(0xFFFFB84D), bmp.asImageBitmap())
    }

    private fun buildFallbackPixelAvatar(key: String, title: String): BundledGiftedAvatar {
        val (bmp, c) = newPixelCanvas(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        val seed = abs(key.hashCode())
        val accent = intArrayOf(0xFF46D2FF.toInt(), 0xFFFFB84D.toInt(), 0xFF6EF2B7.toInt(), 0xFFB388FF.toInt())[seed % 4]
        p.pixelAt(c, 0, 0, 0xFF0E1324.toInt(), 16, 16)
        p.pixelAt(c, 4, 4, accent, 8, 8)
        p.pixelAt(c, 6, 6, 0xFF0E1324.toInt(), 4, 4)
        return BundledGiftedAvatar(key, title, Color(accent), bmp.asImageBitmap())
    }
}
