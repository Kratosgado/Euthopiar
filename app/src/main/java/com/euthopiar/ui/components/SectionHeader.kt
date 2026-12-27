package com.euthopiar.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.max
import com.euthopiar.data.preferences.SectionLabelStyle
import com.euthopiar.ui.theme.Accent
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.ShapeXS
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.TextSecondary
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions

/**
 * Modern Multi-Style Section Header supporting AccentBar, Eyebrow, and RuleLine styles.
 * Dynamically adapts its vertical rhythm and typography across all 3 CardScaleMode sizes.
 */
@Composable
fun SectionHeader(
    title: String,
    style: SectionLabelStyle,
    subtitle: String? = null,
    eyebrow: String? = null,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    actionLabel: String = androidx.compose.ui.res.stringResource(com.euthopiar.R.string.action_see_all),
    showActionText: Boolean = false
) {
    val windowDimensions = rememberWindowDimensions()
    val scaleMode = LocalCardScaleMode.current

    val topSpacing = CardDimensions.railTopSpacing(scaleMode)
    val bottomSpacing = CardDimensions.headerToCardsSpacing(scaleMode)
    val titleFontSize = CardDimensions.sectionTitleFontSize(scaleMode)
    val subtitleFontSize = CardDimensions.sectionSubtitleFontSize(scaleMode)
    val hasSubtitle = !subtitle.isNullOrBlank()
    val accentBarHeight = CardDimensions.sectionAccentBarHeight(scaleMode, hasSubtitle)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .adaptiveHorizontalSafePadding(
                baseStart = windowDimensions.horizontalMargin,
                baseEnd = windowDimensions.horizontalMargin
            )
            .padding(top = topSpacing, bottom = bottomSpacing),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (style) {
            SectionLabelStyle.AccentBar -> {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(Dimens.spacing4)
                            .height(accentBarHeight)
                            .clip(ShapeXS)
                            .background(Accent)
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing12))
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onSeeAll != null && !showActionText) {
                                    Modifier
                                        .sizeIn(minHeight = Dimens.minTouchTarget)
                                        .tvFocusable(shape = RoundedCornerShape(8.dp))
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                            role = Role.Button,
                                            onClickLabel = "$actionLabel $title",
                                            onClick = onSeeAll
                                        )
                                        .padding(vertical = 2.dp)
                                } else {
                                    Modifier.padding(vertical = 2.dp)
                                }
                            )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = AppTypography.titleLarge.copy(
                                    fontSize = titleFontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.015).em
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .semantics { heading() }
                            )
                            if (onSeeAll != null && !showActionText) {
                                Spacer(modifier = Modifier.width(4.dp))
                                SectionHeaderChevron()
                            }
                        }
                        if (hasSubtitle) {
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Text(
                                text = subtitle.orEmpty(),
                                style = AppTypography.bodySmall.copy(fontSize = subtitleFontSize),
                                color = EuthopiarColors.TextWhite72,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (onSeeAll != null && showActionText) {
                    SectionHeaderTextActionButton(actionLabel = actionLabel, title = title, onSeeAll = onSeeAll)
                }
            }

            SectionLabelStyle.Eyebrow -> {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onSeeAll != null && !showActionText) {
                                    Modifier
                                        .sizeIn(minHeight = Dimens.minTouchTarget)
                                        .tvFocusable(shape = RoundedCornerShape(8.dp))
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                            role = Role.Button,
                                            onClickLabel = "$actionLabel $title",
                                            onClick = onSeeAll
                                        )
                                        .padding(vertical = 2.dp)
                                } else {
                                    Modifier.padding(vertical = 2.dp)
                                }
                            ),
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (!eyebrow.isNullOrBlank()) {
                            Text(
                                text = eyebrow,
                                style = AppTypography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = AppTypography.titleLarge.copy(
                                    fontSize = titleFontSize,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.015).em
                                ),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .semantics { heading() }
                            )
                            if (onSeeAll != null && !showActionText) {
                                Spacer(modifier = Modifier.width(4.dp))
                                SectionHeaderChevron()
                            }
                        }
                        if (hasSubtitle) {
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Text(
                                text = subtitle.orEmpty(),
                                style = AppTypography.bodySmall.copy(fontSize = subtitleFontSize),
                                color = EuthopiarColors.TextWhite72,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onSeeAll != null && showActionText) {
                        SectionHeaderTextActionButton(actionLabel = actionLabel, title = title, onSeeAll = onSeeAll)
                    }
                }
            }

            SectionLabelStyle.RuleLine -> {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (onSeeAll != null && !showActionText) {
                                    Modifier
                                        .sizeIn(minHeight = Dimens.minTouchTarget)
                                        .tvFocusable(shape = RoundedCornerShape(8.dp))
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                            role = Role.Button,
                                            onClickLabel = "$actionLabel $title",
                                            onClick = onSeeAll
                                        )
                                        .padding(vertical = 2.dp)
                                } else {
                                    Modifier.padding(vertical = 2.dp)
                                }
                            ),
                        verticalArrangement = Arrangement.Center
                    ) {
                        RuleLineHeaderRow(
                            title = title,
                            titleFontSize = titleFontSize,
                            hasChevron = onSeeAll != null && !showActionText
                        )
                        if (hasSubtitle) {
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Text(
                                text = subtitle.orEmpty(),
                                style = AppTypography.bodySmall.copy(fontSize = subtitleFontSize),
                                color = EuthopiarColors.TextWhite72,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onSeeAll != null && showActionText) {
                        Spacer(modifier = Modifier.width(Dimens.spacing8))
                        SectionHeaderTextActionButton(
                            actionLabel = actionLabel,
                            title = title,
                            onSeeAll = onSeeAll
                        )
                    }
                }
            }
        }
    }
}

/**
 * Backward-compatible SectionHeader overload.
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    actionLabel: String = androidx.compose.ui.res.stringResource(com.euthopiar.R.string.action_see_all)
) {
    SectionHeader(
        title = title,
        style = SectionLabelStyle.AccentBar,
        subtitle = null,
        eyebrow = null,
        modifier = modifier,
        onSeeAll = onSeeAll,
        actionLabel = actionLabel
    )
}

@Composable
private fun SectionHeaderTextActionButton(
    actionLabel: String,
    title: String,
    onSeeAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .clip(CircleShape)
            .tvFocusable(shape = CircleShape)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = "$actionLabel $title",
                onClick = onSeeAll
            )
            .padding(start = Dimens.spacing8),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            text = actionLabel,
            style = AppTypography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Measures the trailing action first, then gives the title all remaining width before reserving
 * a clean minimum gap + hairline rule — eliminating the 50/50 Compose Row weight split that cut
 * off long titles in RuleLine headers.
 */
@Composable
private fun RuleLineHeaderRow(
    title: String,
    titleFontSize: androidx.compose.ui.unit.TextUnit,
    hasChevron: Boolean
) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Text(
                text = title,
                style = AppTypography.titleLarge.copy(
                    fontSize = titleFontSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.015).em
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            Box(
                modifier = Modifier
                    .height(Dimens.StrokeWidth)
                    .clip(ShapeXS)
                    .background(EuthopiarColors.HairlineDivider)
            )
            if (hasChevron) {
                SectionHeaderChevron()
            }
        }
    ) { measurables, constraints ->
        val unconstrained = constraints.copy(minWidth = 0, minHeight = 0)
        val hasBounded = constraints.hasBoundedWidth
        val totalW = if (hasBounded) constraints.maxWidth else 10_000
        val gapPx = Dimens.spacing12.roundToPx()
        val actionGapPx = if (hasChevron) Dimens.spacing8.roundToPx() else 0
        val minRulePx = 16.dp.roundToPx()

        val actionPlaceable = if (measurables.size > 2) {
            val actionMax = if (hasBounded) (totalW / 2).coerceAtLeast(1) else Constraints.Infinity
            measurables[2].measure(unconstrained.copy(maxWidth = actionMax))
        } else {
            null
        }
        val actionW = actionPlaceable?.width ?: 0
        val maxTitleW = if (hasBounded) {
            (totalW - actionW - actionGapPx - gapPx - minRulePx).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val titlePlaceable = measurables[0].measure(
            unconstrained.copy(maxWidth = maxTitleW)
        )
        val resolvedTotalW = if (hasBounded) {
            totalW
        } else {
            titlePlaceable.width + gapPx + minRulePx + actionGapPx + actionW
        }
        val ruleW = (resolvedTotalW - titlePlaceable.width - gapPx - actionW - actionGapPx).coerceAtLeast(0)
        val rulePlaceable = if (ruleW > 4) {
            measurables[1].measure(
                Constraints.fixed(width = ruleW, height = Dimens.StrokeWidth.roundToPx().coerceAtLeast(1))
            )
        } else {
            null
        }

        val rowHeight = max(
            titlePlaceable.height,
            max(actionPlaceable?.height ?: 0, rulePlaceable?.height ?: 0)
        ).coerceAtLeast(constraints.minHeight)

        layout(resolvedTotalW, rowHeight) {
            titlePlaceable.placeRelative(
                x = 0,
                y = (rowHeight - titlePlaceable.height) / 2
            )
            rulePlaceable?.placeRelative(
                x = titlePlaceable.width + gapPx,
                y = (rowHeight - rulePlaceable.height) / 2
            )
            actionPlaceable?.placeRelative(
                x = resolvedTotalW - actionPlaceable.width,
                y = (rowHeight - actionPlaceable.height) / 2
            )
        }
    }
}

@Composable
private fun SectionHeaderChevron() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(21.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.56f),
            modifier = Modifier.size(21.dp)
        )
    }
}
