package com.euthopiar.ui.gifts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.theme.AppFontFamily
import java.util.Locale

private val TagShape = RoundedCornerShape(5.dp)

/**
 * Adds crisp dark-mode depth elevation beneath pure white active/focused controls.
 */
fun Modifier.whiteFocusElevation(
    shape: Shape,
    elevation: Dp = 8.dp,
): Modifier = this.shadow(
    elevation = elevation,
    shape = shape,
    ambientColor = Color.Black.copy(alpha = 0.48f),
    spotColor = Color.Black.copy(alpha = 0.56f),
)

/**
 * Provider mark rendered inside donation option boxes (handles known and future providers).
 */
@Composable
fun ProviderBrandIcon(
    brandStyle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    when (brandStyle.trim().lowercase(Locale.US)) {
        "kofi" -> {
            Canvas(modifier = modifier.size(size)) {
                val k = minOf(this.size.width, this.size.height) / 24f
                val ox = (this.size.width - 24f * k) / 2f
                val oy = (this.size.height - 24f * k) / 2f
                // Seamless rounded cafe-mug D-handle tucked into the right wall
                val handle = Path().apply {
                    moveTo(ox + 15.6f * k, oy + 8.4f * k)
                    lineTo(ox + 17.6f * k, oy + 8.4f * k)
                    cubicTo(
                        ox + 21.4f * k, oy + 8.4f * k,
                        ox + 21.4f * k, oy + 14.0f * k,
                        ox + 17.6f * k, oy + 14.0f * k,
                    )
                    lineTo(ox + 15.6f * k, oy + 14.0f * k)
                }
                drawPath(
                    path = handle,
                    color = tint,
                    style = Stroke(width = 2.0f * k, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // Cup body with even-odd heart cutout so heart always matches the exact surface behind it
                val cup = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRoundRect(
                        RoundRect(
                            left = ox + 2.0f * k,
                            top = oy + 5.6f * k,
                            right = ox + 16.4f * k,
                            bottom = oy + 18.8f * k,
                            topLeftCornerRadius = CornerRadius(1.8f * k, 1.8f * k),
                            topRightCornerRadius = CornerRadius(1.8f * k, 1.8f * k),
                            bottomRightCornerRadius = CornerRadius(4.2f * k, 4.2f * k),
                            bottomLeftCornerRadius = CornerRadius(4.2f * k, 4.2f * k),
                        )
                    )
                    moveTo(ox + 9.2f * k, oy + 15.8f * k)
                    cubicTo(
                        ox + 5.2f * k, oy + 13.3f * k,
                        ox + 5.2f * k, oy + 9.5f * k,
                        ox + 7.45f * k, oy + 9.5f * k,
                    )
                    cubicTo(
                        ox + 8.4f * k, oy + 9.5f * k,
                        ox + 8.95f * k, oy + 10.1f * k,
                        ox + 9.2f * k, oy + 10.75f * k,
                    )
                    cubicTo(
                        ox + 9.45f * k, oy + 10.1f * k,
                        ox + 10.0f * k, oy + 9.5f * k,
                        ox + 10.95f * k, oy + 9.5f * k,
                    )
                    cubicTo(
                        ox + 13.2f * k, oy + 9.5f * k,
                        ox + 13.2f * k, oy + 13.3f * k,
                        ox + 9.2f * k, oy + 15.8f * k,
                    )
                    close()
                }
                drawPath(path = cup, color = tint)
            }
        }
        "patreon" -> {
            Canvas(modifier = modifier.size(size)) {
                drawPath(
                    path = buildPatreonWavePath(this.size.width, this.size.height),
                    color = tint,
                )
            }
        }
        "github" -> Icon(
            imageVector = Icons.Outlined.Favorite,
            contentDescription = null,
            tint = if (tint == Color.Unspecified) Color(0xFFF472B6) else tint,
            modifier = modifier.size(size),
        )
        "gram", "ton" -> {
            Canvas(modifier = modifier.size(size)) {
                drawPath(
                    path = buildTonDiamondPath(this.size.width, this.size.height),
                    color = tint,
                )
            }
        }
        else -> Icon(
            imageVector = Icons.Outlined.OpenInNew,
            contentDescription = null,
            tint = tint,
            modifier = modifier.size(size),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentMethodTagRow(
    methods: List<String>,
    brandStyle: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (methods.isEmpty()) return

    val styleKey = brandStyle.trim().lowercase(Locale.US)
    val chipBg: Color
    val chipInk: Color
    val chipBorder: Color
    when (styleKey) {
        "kofi" -> {
            chipBg = Color.White.copy(alpha = 0.96f)
            chipInk = Color(0xFF141720)
            chipBorder = Color.Transparent
        }
        "patreon" -> {
            chipBg = Color.White.copy(alpha = 0.96f)
            chipInk = Color(0xFF141720)
            chipBorder = Color.Transparent
        }
        "gram", "ton" -> {
            chipBg = Color.White.copy(alpha = 0.96f)
            chipInk = Color(0xFF0A2233)
            chipBorder = Color.Transparent
        }
        "github" -> {
            chipBg = Color.White.copy(alpha = 0.96f)
            chipInk = Color(0xFF141720)
            chipBorder = Color.Transparent
        }
        else -> {
            chipBg = Color.White.copy(alpha = 0.08f)
            chipInk = Color.White.copy(alpha = 0.92f)
            chipBorder = Color.White.copy(alpha = 0.11f)
        }
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
    ) {
        methods.forEach { rawKey ->
            PaymentMethodTagChip(
                methodKey = rawKey,
                bgColor = chipBg,
                inkColor = chipInk,
                borderColor = chipBorder,
                compact = compact,
            )
        }
    }
}

@Composable
private fun PaymentMethodTagChip(
    methodKey: String,
    bgColor: Color,
    inkColor: Color,
    borderColor: Color,
    compact: Boolean = false,
) {
    val clean = methodKey.trim().lowercase(Locale.US)
    val label = when (clean) {
        "paypal" -> "PayPal"
        "visa" -> "Visa"
        "mastercard", "mc" -> "Mastercard"
        "amex" -> "Amex"
        "discover" -> "Discover"
        "link" -> "Link"
        "upi" -> "UPI"
        "rupay" -> "RuPay"
        "gram" -> "GRAM"
        "ton" -> "TON"
        "usdt" -> "USDT"
        else -> clean.replace('_', ' ').replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }

    Row(
        modifier = Modifier
            .height(if (compact) 18.dp else 20.dp)
            .clip(TagShape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(0.6.dp, borderColor, TagShape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = if (compact) 4.5.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
    ) {
        PaymentMethodMiniMark(methodKey = clean, inkColor = inkColor)
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (compact) 9.5.sp else 10.sp,
                lineHeight = if (compact) 9.5.sp else 10.sp,
                color = inkColor,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PaymentMethodMiniMark(
    methodKey: String,
    inkColor: Color,
) {
    when (methodKey) {
        "visa" -> {
            Canvas(modifier = Modifier.size(width = 11.dp, height = 8.dp)) {
                val w = size.width
                val h = size.height
                val wing = Path().apply {
                    moveTo(w * 0.04f, h * 0.14f)
                    lineTo(w * 0.30f, h * 0.14f)
                    lineTo(w * 0.38f, h * 0.42f)
                    lineTo(w * 0.18f, h * 0.34f)
                    close()
                }
                drawPath(wing, color = Color(0xFFF7B600))
                val vStroke = Path().apply {
                    moveTo(w * 0.24f, h * 0.14f)
                    lineTo(w * 0.47f, h * 0.88f)
                    lineTo(w * 0.62f, h * 0.88f)
                    lineTo(w * 0.94f, h * 0.14f)
                    lineTo(w * 0.77f, h * 0.14f)
                    lineTo(w * 0.55f, h * 0.69f)
                    lineTo(w * 0.40f, h * 0.14f)
                    close()
                }
                drawPath(vStroke, color = Color(0xFF1A1F71))
            }
        }
        "paypal" -> {
            Canvas(modifier = Modifier.size(width = 8.dp, height = 10.dp)) {
                val w = size.width
                val h = size.height
                val p1 = Path().apply {
                    moveTo(w * 0.16f, h * 0.92f)
                    lineTo(w * 0.34f, h * 0.14f)
                    lineTo(w * 0.68f, h * 0.14f)
                    cubicTo(w * 0.90f, h * 0.14f, w * 0.96f, h * 0.30f, w * 0.88f, h * 0.48f)
                    cubicTo(w * 0.80f, h * 0.64f, w * 0.62f, h * 0.66f, w * 0.42f, h * 0.66f)
                    lineTo(w * 0.34f, h * 0.92f)
                    close()
                }
                drawPath(p1, color = Color(0xFF0070BA))
            }
        }
        "mastercard", "mc" -> {
            Canvas(modifier = Modifier.size(width = 13.dp, height = 8.dp)) {
                val r = size.height * 0.46f
                val cy = size.height * 0.5f
                drawCircle(color = Color(0xFFEB001B), radius = r, center = Offset(size.width * 0.34f, cy))
                drawCircle(color = Color(0xFFF79E1B).copy(alpha = 0.92f), radius = r, center = Offset(size.width * 0.66f, cy))
            }
        }
        "amex" -> {
            Canvas(modifier = Modifier.size(width = 9.dp, height = 8.dp)) {
                drawRoundRect(
                    color = Color(0xFF006FCF),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                )
                drawLine(
                    color = Color.White,
                    start = Offset(size.width * 0.22f, size.height * 0.5f),
                    end = Offset(size.width * 0.78f, size.height * 0.5f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        "discover" -> {
            Canvas(modifier = Modifier.size(8.dp)) {
                drawCircle(color = Color(0xFFFF6000), radius = size.minDimension * 0.46f)
            }
        }
        "link" -> {
            Canvas(modifier = Modifier.size(9.dp)) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    color = Color(0xFF00D66F),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(2.4.dp.toPx(), 2.4.dp.toPx()),
                )
                val stroke = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                drawLine(Color(0xFF08140E), Offset(w * 0.34f, h * 0.24f), Offset(w * 0.34f, h * 0.76f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                val chev = Path().apply {
                    moveTo(w * 0.66f, h * 0.27f)
                    lineTo(w * 0.38f, h * 0.50f)
                    lineTo(w * 0.68f, h * 0.75f)
                }
                drawPath(chev, color = Color(0xFF08140E), style = stroke)
            }
        }
        "upi" -> {
            Canvas(modifier = Modifier.size(width = 10.dp, height = 8.dp)) {
                val w = size.width
                val h = size.height
                val p1 = Path().apply {
                    moveTo(0f, h * 0.1f)
                    lineTo(w * 0.58f, h * 0.5f)
                    lineTo(0f, h * 0.9f)
                    close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.40f, h * 0.1f)
                    lineTo(w, h * 0.5f)
                    lineTo(w * 0.40f, h * 0.9f)
                    close()
                }
                drawPath(p1, color = Color(0xFF34C759))
                drawPath(p2, color = Color(0xFFE5A93C).copy(alpha = 0.92f))
            }
        }
        "rupay" -> {
            Canvas(modifier = Modifier.size(width = 6.dp, height = 8.dp)) {
                val path = Path().apply {
                    moveTo(0f, size.height * 0.1f)
                    lineTo(size.width, size.height * 0.5f)
                    lineTo(0f, size.height * 0.9f)
                    close()
                }
                drawPath(path, color = inkColor)
            }
        }
        "gram", "ton" -> {
            Canvas(modifier = Modifier.size(10.dp)) {
                drawPath(
                    path = buildTonDiamondPath(size.width, size.height),
                    color = Color(0xFF0077BA),
                )
            }
        }
        "usdt" -> {
            Canvas(modifier = Modifier.size(9.dp)) {
                val w = size.width
                val h = size.height
                drawCircle(color = Color(0xFF26A17B), radius = size.minDimension * 0.48f)
                val bar = 1.05.dp.toPx()
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.25f, h * 0.34f),
                    end = Offset(w * 0.75f, h * 0.34f),
                    strokeWidth = bar,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White,
                    start = Offset(w * 0.50f, h * 0.34f),
                    end = Offset(w * 0.50f, h * 0.76f),
                    strokeWidth = bar,
                    cap = StrokeCap.Round,
                )
            }
        }
        else -> Unit
    }
}

/**
 * Official modern Patreon organic P-wave emblem normalized inside a 24x24 virtual grid.
 */
private fun buildPatreonWavePath(width: Float, height: Float): Path {
    val k = minOf(width, height) / 24f
    val ox = (width - 24f * k) / 2f
    val oy = (height - 24f * k) / 2f
    return Path().apply {
        moveTo(ox + 21.68f * k, oy + 7.77f * k)
        cubicTo(
            ox + 21.68f * k, oy + 5.06f * k,
            ox + 19.57f * k, oy + 2.84f * k,
            ox + 17.09f * k, oy + 2.04f * k,
        )
        cubicTo(
            ox + 14.02f * k, oy + 1.05f * k,
            ox + 9.97f * k, oy + 1.19f * k,
            ox + 7.04f * k, oy + 2.58f * k,
        )
        cubicTo(
            ox + 3.48f * k, oy + 4.25f * k,
            ox + 2.36f * k, oy + 7.93f * k,
            ox + 2.32f * k, oy + 11.59f * k,
        )
        cubicTo(
            ox + 2.29f * k, oy + 14.61f * k,
            ox + 2.59f * k, oy + 22.54f * k,
            ox + 7.07f * k, oy + 22.60f * k,
        )
        cubicTo(
            ox + 10.39f * k, oy + 22.64f * k,
            ox + 10.89f * k, oy + 18.36f * k,
            ox + 12.43f * k, oy + 16.29f * k,
        )
        cubicTo(
            ox + 13.52f * k, oy + 14.82f * k,
            ox + 14.93f * k, oy + 14.41f * k,
            ox + 16.67f * k, oy + 13.98f * k,
        )
        cubicTo(
            ox + 19.65f * k, oy + 13.24f * k,
            ox + 21.68f * k, oy + 10.89f * k,
            ox + 21.68f * k, oy + 7.77f * k,
        )
        close()
    }
}

/**
 * Official TON/GRAM faceted crystal diamond emblem normalized inside a 24x24 virtual grid.
 * Uses [PathFillType.EvenOdd] so the twin inner facets remain transparent on any surface.
 */
private fun buildTonDiamondPath(width: Float, height: Float): Path {
    val k = minOf(width, height) / 24f
    val ox = (width - 24f * k) / 2f
    val oy = (height - 24f * k) / 2f
    val tScale = 21.2f / 28.315f
    fun tx(x: Float): Float = ox + (12f + (x - 28f) * tScale) * k
    fun ty(y: Float): Float = oy + (12f + (y - 29.785f) * tScale) * k

    return Path().apply {
        fillType = PathFillType.EvenOdd
        // Outer symmetric rounded crystal contour
        moveTo(tx(37.5603f), ty(15.6277f))
        lineTo(tx(18.4386f), ty(15.6277f))
        cubicTo(
            tx(14.9228f), ty(15.6277f),
            tx(12.6944f), ty(19.4202f),
            tx(14.4632f), ty(22.4861f),
        )
        lineTo(tx(26.2644f), ty(42.9409f))
        cubicTo(
            tx(27.0345f), ty(44.2765f),
            tx(28.9644f), ty(44.2765f),
            tx(29.7345f), ty(42.9409f),
        )
        lineTo(tx(41.5381f), ty(22.4861f))
        cubicTo(
            tx(43.3045f), ty(19.4251f),
            tx(41.0761f), ty(15.6277f),
            tx(37.5603f), ty(15.6277f),
        )
        close()
        // Left facet cutout
        moveTo(tx(26.2548f), ty(36.8068f))
        lineTo(tx(23.6847f), ty(31.8327f))
        lineTo(tx(17.4833f), ty(20.7414f))
        cubicTo(
            tx(17.0742f), ty(20.0315f),
            tx(17.5795f), ty(19.1218f),
            tx(18.4362f), ty(19.1218f),
        )
        lineTo(tx(26.2524f), ty(19.1218f))
        lineTo(tx(26.2524f), ty(36.8068f))
        close()
        // Right facet cutout
        moveTo(tx(38.5108f), ty(20.7390f))
        lineTo(tx(32.3118f), ty(31.8351f))
        lineTo(tx(29.7417f), ty(36.8068f))
        lineTo(tx(29.7417f), ty(19.1194f))
        lineTo(tx(37.5579f), ty(19.1194f))
        cubicTo(
            tx(38.4146f), ty(19.1194f),
            tx(38.9199f), ty(20.0291f),
            tx(38.5108f), ty(20.7390f),
        )
        close()
    }
}
