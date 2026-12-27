package com.euthopiar.ui.badges

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.euthopiar.core.streams.MatchedStreamBadge
import com.euthopiar.core.streams.StreamBadgeEngine
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.ShapeXS

/**
 * Pure O(1) renderer for pre-matched stream badges (image badges from Xperience / FR-Badges /
 * Fusion packs, with styled text fallback). Zero regexes run during Compose composition/scroll.
 */
@Composable
fun StreamBadgeItem(
    badge: MatchedStreamBadge,
    height: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    var imageFailed by remember(badge.imageUrl) { mutableStateOf(false) }
    val imgUrl = badge.imageUrl?.takeIf { it.isNotBlank() && !imageFailed }

    if (imgUrl != null) {
        AsyncImage(
            model = imgUrl,
            contentDescription = badge.name,
            contentScale = ContentScale.Fit,
            onError = { imageFailed = true },
            modifier = modifier
                .height(height)
                .widthIn(min = height, max = 92.dp),
        )
    } else {
        val tagBg = remember(badge.tagColorHex, badge.tagStyle) {
            val parsed = StreamBadgeEngine.parseVisibleColorArgb(badge.tagColorHex)?.let { Color(it) }
            when {
                parsed != null && badge.tagStyle.contains("filled") -> parsed
                badge.tagStyle.contains("filled") -> EuthopiarColors.SurfaceElevated
                else -> Color.White.copy(alpha = 0.06f)
            }
        }
        val borderCol = remember(badge.borderColorHex, badge.tagStyle) {
            val parsed = StreamBadgeEngine.parseVisibleColorArgb(badge.borderColorHex)?.let { Color(it) }
            when {
                parsed != null -> parsed
                badge.tagStyle.contains("border") -> EuthopiarColors.HairlineBorder
                else -> Color.Transparent
            }
        }
        val textCol = remember(badge.textColorHex) {
            StreamBadgeEngine.parseVisibleColorArgb(badge.textColorHex)?.let { Color(it) }
                ?: EuthopiarColors.TextWhite88
        }
        Box(
            modifier = modifier
                .height(height)
                .clip(ShapeXS)
                .background(tagBg)
                .then(
                    if (borderCol != Color.Transparent) {
                        Modifier.border(EuthopiarGlassTokens.HairlineWidth, borderCol, ShapeXS)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badge.name,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.sp,
                    color = textCol,
                ),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchedStreamBadgesFlow(
    badges: List<MatchedStreamBadge>,
    badgeHeight: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    if (badges.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        modifier = modifier,
    ) {
        badges.forEach { badge ->
            StreamBadgeItem(
                badge = badge,
                height = badgeHeight,
            )
        }
    }
}
