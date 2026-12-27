package com.euthopiar.ui.util

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

/**
 * Load-time 3-pass box blur transformation executed once on Coil's background decoder thread
 * (downscaled to ~48px wide first). Useful for static poster cards or footers that need a
 * smooth ambient blurred artwork extension with zero per-frame GPU blur cost.
 */
class PosterBlurTransformation(
    private val targetWidthPx: Int = 48,
    private val radius: Int = 4,
    private val passes: Int = 3
) : Transformation() {

    override val cacheKey: String = "${javaClass.name}_w${targetWidthPx}_r${radius}_p${passes}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val safeW = targetWidthPx.coerceIn(16, 128)
        if (input.width <= 0 || input.height <= 0) return input
        val scale = safeW.toFloat() / input.width.toFloat()
        val smallW = safeW
        val smallH = (input.height * scale).toInt().coerceIn(16, 256)
        // Convert HARDWARE bitmaps to software before scaling, and guarantee a private mutable ARGB_8888 buffer
        val softwareInput = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            input.config == Bitmap.Config.HARDWARE
        ) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        } else {
            input
        }
        val scaled = Bitmap.createScaledBitmap(softwareInput, smallW, smallH, true)
        if (softwareInput !== input && softwareInput !== scaled) {
            softwareInput.recycle()
        }
        val working = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable && scaled !== input) {
            scaled
        } else {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true) ?: return input
            if (scaled !== input) scaled.recycle()
            copy
        }

        val pixels = IntArray(smallW * smallH)
        val scratch = IntArray(smallW * smallH)
        working.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)

        val r = radius.coerceIn(1, 12)
        repeat(passes.coerceIn(1, 4)) {
            boxBlurPass(pixels, scratch, smallW, smallH, r, horizontal = true)
            boxBlurPass(scratch, pixels, smallW, smallH, r, horizontal = false)
        }
        working.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        return working
    }

    private fun boxBlurPass(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean
    ) {
        val window = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val row = y * width
                var sumA = 0
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -radius..radius) {
                    val c = src[row + i.coerceIn(0, width - 1)]
                    sumA += (c ushr 24) and 0xFF
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (x in 0 until width) {
                    dst[row + x] = ((sumA / window) shl 24) or
                        ((sumR / window) shl 16) or
                        ((sumG / window) shl 8) or
                        (sumB / window)
                    val outIdx = row + (x - radius).coerceIn(0, width - 1)
                    val inIdx = row + (x + radius + 1).coerceIn(0, width - 1)
                    val outC = src[outIdx]
                    val inC = src[inIdx]
                    sumA += ((inC ushr 24) and 0xFF) - ((outC ushr 24) and 0xFF)
                    sumR += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                    sumG += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                    sumB += (inC and 0xFF) - (outC and 0xFF)
                }
            }
        } else {
            for (x in 0 until width) {
                var sumA = 0
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -radius..radius) {
                    val c = src[i.coerceIn(0, height - 1) * width + x]
                    sumA += (c ushr 24) and 0xFF
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (y in 0 until height) {
                    dst[y * width + x] = ((sumA / window) shl 24) or
                        ((sumR / window) shl 16) or
                        ((sumG / window) shl 8) or
                        (sumB / window)
                    val outIdx = (y - radius).coerceIn(0, height - 1) * width + x
                    val inIdx = (y + radius + 1).coerceIn(0, height - 1) * width + x
                    val outC = src[outIdx]
                    val inC = src[inIdx]
                    sumA += ((inC ushr 24) and 0xFF) - ((outC ushr 24) and 0xFF)
                    sumR += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                    sumG += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                    sumB += (inC and 0xFF) - (outC and 0xFF)
                }
            }
        }
    }
}
