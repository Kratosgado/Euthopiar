package com.euthopiar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.core.model.CatalogRow
import com.euthopiar.core.model.MediaItem
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.SurfaceLow
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextTertiary
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberAdaptiveHorizontalPadding
import com.euthopiar.ui.theme.rememberWindowDimensions

/**
 * Clean horizontal Apple TV / Cinejoy-inspired Content Row.
 * Tapping the header (`Title ›`) or the trailing `View more` card navigates smoothly
 * to the dedicated full-screen [CatalogRailScreen] sub-page, keeping Home fast and flash-free.
 */
@Composable
fun ContentRow(
    row: CatalogRow,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    sectionLabelStyle: com.euthopiar.data.preferences.SectionLabelStyle = com.euthopiar.data.preferences.SectionLabelStyle.AccentBar,
    onItemLongClick: ((MediaItem) -> Unit)? = null,
    onSeeAllClick: (() -> Unit)? = null,
    scrollStateKey: String = row.title
) {
    if (row.items.isEmpty()) return

    val windowDimensions = rememberWindowDimensions()
    val scaleMode = LocalCardScaleMode.current
    val horizontalGap = CardDimensions.posterGap(scaleMode)
    val bottomPadding = CardDimensions.railBottomSpacing(scaleMode)

    val rowListState = androidx.compose.runtime.saveable.rememberSaveable(
        scrollStateKey,
        saver = androidx.compose.foundation.lazy.LazyListState.Saver
    ) {
        androidx.compose.foundation.lazy.LazyListState()
    }

    val localizedHeader = com.euthopiar.ui.home.rememberLocalizedCatalogHeader(row)
    val displayItems = remember(row.items) {
        row.items.distinctBy { item ->
            val normId = item.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US)
            "${item.type.name}|$normId"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
    ) {
        SectionHeader(
            title = localizedHeader.title,
            style = sectionLabelStyle,
            subtitle = localizedHeader.subtitle,
            eyebrow = localizedHeader.eyebrow,
            onSeeAll = onSeeAllClick,
            actionLabel = stringResource(R.string.home_view_more)
        )

        LazyRow(
            state = rowListState,
            contentPadding = rememberAdaptiveHorizontalPadding(
                baseStart = windowDimensions.horizontalMargin,
                baseEnd = windowDimensions.horizontalMargin
            ),
            horizontalArrangement = Arrangement.spacedBy(horizontalGap),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = displayItems,
                key = { _, item ->
                    val normId = item.id.trim().removePrefix("tmdb:").removePrefix("tmdb/").lowercase(java.util.Locale.US)
                    "${item.type.name}_$normId"
                },
                contentType = { _, _ -> "media_card" }
            ) { _, item ->
                MediaCard(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = onItemLongClick?.let { { it(item) } }
                )
            }

            if (onSeeAllClick != null) {
                item(key = "${scrollStateKey}_view_more_endcap", contentType = "view_more_card") {
                    ViewMoreEndCapCard(
                        scaleMode = scaleMode,
                        onClick = onSeeAllClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewMoreEndCapCard(
    scaleMode: CardScaleMode,
    onClick: () -> Unit
) {
    val windowDimensions = rememberWindowDimensions()
    val cardWidth = CardDimensions.verticalWidth(scaleMode, windowDimensions.widthDp)
    val cardShape = RoundedCornerShape(CardDimensions.posterCornerRadius(scaleMode))
    val titleTopGap = CardDimensions.titleTopSpacing(scaleMode)
    val captionReserve = (CardDimensions.titleLineHeight(scaleMode).value * 2f).dp

    Column(
        modifier = Modifier
            .width(cardWidth)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCard,
                role = Role.Button,
                onClickLabel = stringResource(R.string.home_view_more),
                onClick = onClick
            )
            .tvFocusable(shape = cardShape)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.posterAspectRatio)
                .clip(cardShape)
                .background(SurfaceLow)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDivider, cardShape)
                .padding(horizontal = 10.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDivider, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.home_view_more),
                    fontFamily = AppSmallFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
        // Matches MediaCard bottom caption height so card baseline aligns across the rail
        Spacer(modifier = Modifier.height(titleTopGap + captionReserve))
    }
}
