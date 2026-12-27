package com.euthopiar.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val PlayerTopScrim = Brush.verticalGradient(
    colorStops = arrayOf(
        0.00f to Color.Black.copy(alpha = 0.64f),
        0.40f to Color.Black.copy(alpha = 0.38f),
        0.70f to Color.Black.copy(alpha = 0.14f),
        1.00f to Color.Transparent
    )
)

val PlayerBottomScrim = Brush.verticalGradient(
    colorStops = arrayOf(
        0.00f to Color.Transparent,
        0.30f to Color.Black.copy(alpha = 0.20f),
        0.65f to Color.Black.copy(alpha = 0.60f),
        1.00f to Color.Black.copy(alpha = 0.88f)
    )
)

/**
 * 16-stop cubic ease-in vertical floor scrim behind floating bottom navigation bars
 * so bright scrolling posters melt smoothly without visible 8-bit gradient banding.
 */
fun floatingBarFloorScrimBrush(
    baseColor: Color,
    maxAlpha: Float = 0.72f
): Brush {
    val stops = Array(16) { idx ->
        val t = idx / 15f
        val eased = t * t * t
        t to baseColor.copy(alpha = maxAlpha * eased)
    }
    return Brush.verticalGradient(colorStops = stops)
}
