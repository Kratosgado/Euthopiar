package com.euthopiar.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline as ComposeOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Clean-room continuous-curvature squircle [CornerBasedShape] for large optical glass surfaces
 * (dialogs, sheets, feature cards, popovers). Subclasses [CornerBasedShape] so AGSL refraction
 * shaders read corner radii natively via `resolveCornerRadiiPx`.
 *
 * Note: Pair animated scaling with a sibling plain `RoundedCornerShape` shadow (`glassElevationShadow`)
 * to avoid CPU path-mask shadow rasterization.
 */
class SquircleCornerShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    private val smoothing: Float = 0.60f
) : CornerBasedShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart
) {
    constructor(
        radius: Dp,
        smoothing: Float = 0.60f
    ) : this(
        topStart = CornerSize(radius),
        topEnd = CornerSize(radius),
        bottomEnd = CornerSize(radius),
        bottomStart = CornerSize(radius),
        smoothing = smoothing
    )

    override fun copy(
        topStart: CornerSize,
        topEnd: CornerSize,
        bottomEnd: CornerSize,
        bottomStart: CornerSize
    ): CornerBasedShape = SquircleCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
        smoothing = smoothing
    )

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection
    ): ComposeOutline {
        if (topStart + topEnd + bottomEnd + bottomStart == 0f) {
            return ComposeOutline.Rectangle(size.toRect())
        }
        val tl = if (layoutDirection == LayoutDirection.Ltr) topStart else topEnd
        val tr = if (layoutDirection == LayoutDirection.Ltr) topEnd else topStart
        val br = if (layoutDirection == LayoutDirection.Ltr) bottomEnd else bottomStart
        val bl = if (layoutDirection == LayoutDirection.Ltr) bottomStart else bottomEnd
        val w = size.width
        val h = size.height
        val s = smoothing.coerceIn(0f, 1f)
        if (s <= 0.01f) {
            return ComposeOutline.Rounded(
                RoundRect(
                    rect = size.toRect(),
                    topLeft = CornerRadius(tl),
                    topRight = CornerRadius(tr),
                    bottomRight = CornerRadius(br),
                    bottomLeft = CornerRadius(bl)
                )
            )
        }
        // Smooth superellipse-inspired cubic shoulder blending straight edges into corner arcs
        val maxEdge = minOf(w, h) * 0.5f
        val ext = 1f + s * 0.30f
        val k = 0.55228475f + 0.16f * s
        val ctrlFactor = (1f - k).coerceIn(0.15f, 0.45f)
        val eTL = (tl.coerceIn(0f, maxEdge) * ext).coerceAtMost(maxEdge)
        val eTR = (tr.coerceIn(0f, maxEdge) * ext).coerceAtMost(maxEdge)
        val eBR = (br.coerceIn(0f, maxEdge) * ext).coerceAtMost(maxEdge)
        val eBL = (bl.coerceIn(0f, maxEdge) * ext).coerceAtMost(maxEdge)
        val path = Path().apply {
            moveTo(eTL, 0f)
            lineTo(w - eTR, 0f)
            if (eTR > 0f) {
                val c = eTR * ctrlFactor
                cubicTo(w - c, 0f, w, c, w, eTR)
            }
            lineTo(w, h - eBR)
            if (eBR > 0f) {
                val c = eBR * ctrlFactor
                cubicTo(w, h - c, w - c, h, w - eBR, h)
            }
            lineTo(eBL, h)
            if (eBL > 0f) {
                val c = eBL * ctrlFactor
                cubicTo(c, h, 0f, h - c, 0f, h - eBL)
            }
            lineTo(0f, eTL)
            if (eTL > 0f) {
                val c = eTL * ctrlFactor
                cubicTo(0f, c, c, 0f, eTL, 0f)
            }
            close()
        }
        return ComposeOutline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleCornerShape) return false
        return topStart == other.topStart &&
            topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd &&
            bottomStart == other.bottomStart &&
            smoothing == other.smoothing
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + smoothing.hashCode()
        return result
    }
}

// ============================================================================
// Shape Tokens (Canonical Concentric 4dp-Grid System)
// ============================================================================
object EuthopiarRadii {
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val card: Dp = 16.dp
    val l: Dp = 20.dp
    val pill: Dp = 24.dp
    val dialog: Dp = 28.dp
    val sheet: Dp = 28.dp

    /**
     * Enforces optical nested radius math: R_inner = max(4.dp, R_outer - inset).
     */
    fun concentric(outerRadius: Dp, inset: Dp): Dp = (outerRadius - inset).coerceAtLeast(xs)

    fun concentricShape(outerRadius: Dp, inset: Dp): RoundedCornerShape =
        RoundedCornerShape(concentric(outerRadius, inset))
}

val ShapeXS = RoundedCornerShape(EuthopiarRadii.xs)
val ShapeS = RoundedCornerShape(EuthopiarRadii.s)        // Posters, thumbnails, chip inners
val ShapeM = RoundedCornerShape(EuthopiarRadii.m)        // Cards, dropdowns, inputs
val ShapeCard = SquircleCornerShape(EuthopiarRadii.card) // Continuous-curve feature/detail cards
val ShapeL = SquircleCornerShape(EuthopiarRadii.l)       // Continuous-curve popovers & large containers
val ShapeDialog = SquircleCornerShape(EuthopiarRadii.dialog)
val ShapeSheet = SquircleCornerShape(
    topStart = CornerSize(EuthopiarRadii.sheet),
    topEnd = CornerSize(EuthopiarRadii.sheet),
    bottomEnd = ZeroCornerSize,
    bottomStart = ZeroCornerSize
)
val ShapeFull = CircleShape                              // Pills, circular buttons
val ShapeCurvedEdgeStart = RoundedCornerShape(topStart = 110.dp, bottomStart = 110.dp)
val ShapeCurvedEdgeEnd = RoundedCornerShape(topEnd = 110.dp, bottomEnd = 110.dp)

val AppShapes = Shapes(
    small = ShapeS,
    medium = ShapeM,
    large = ShapeL
)
