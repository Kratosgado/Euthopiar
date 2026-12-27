package com.euthopiar.ui.details

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.ui.components.EuthopiarSlideUpSheet
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.TextPrimary
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

/**
 * Approved Frosted Glass Season Sheet:
 * - Obsidian dark 85% alpha (92% AMOLED)
 * - 24dp Haze background blur
 * - 0.5dp hairline border @ 16% white alpha
 * - 28dp top corners, 36x4dp drag handle
 * - Full-screen black scrim @ 65% opacity
 * - Pinned header: "Select season" (20sp Bold, 96% white), series name & season count (13sp Normal, 54% white)
 * - Subtle hairline divider: 0.5dp @ 10% white alpha
 * - Rows: 48dp tall with 0.5dp hairline separators
 * - Pop selection animation with 200ms close delay
 */
@Composable
fun SeasonSheet(
    seriesTitle: String,
    availableSeasons: List<Int>,
    selectedSeason: Int,
    episodes: List<EpisodeItem>,
    onSelectSeason: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val density = LocalDensity.current

    val contentProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var locallySelectedSeason by remember { mutableIntStateOf(selectedSeason) }
    val headerOffsetPx = with(density) { Dimens.spacing8.toPx() }

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            contentProgress.snapTo(1f)
        } else {
            contentProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint)
            )
        }
    }

    val listState = rememberLazyListState()

    // Center selected season when sheet opens
    LaunchedEffect(availableSeasons, selectedSeason) {
        val selectedIdx = availableSeasons.indexOf(selectedSeason)
        if (selectedIdx >= 0) {
            val targetIdx = (selectedIdx - 2).coerceAtLeast(0)
            listState.scrollToItem(targetIdx)
        }
    }

    val sheetFadeColor = EuthopiarSlideUpTokens.frostedWindowFill(isAmoled)

    EuthopiarSlideUpSheet(
        onDismiss = onDismiss,
        modifier = modifier,
        heightRatio = 0.70f,
        hazeState = hazeState,
        paneTitleText = "Select season"
    ) { sheetScope ->
        // Fixed Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = contentProgress.value
                    alpha = if (reduceMotion) 1f else p.coerceIn(0f, 1f)
                    translationY = if (reduceMotion) 0f else (1f - p) * headerOffsetPx
                }
                .padding(horizontal = Dimens.spacing24)
                .padding(bottom = Dimens.spacing12)
        ) {
            Text(
                text = "Select season",
                style = EuthopiarGlassTokens.HeaderTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(Dimens.spacing4))

            val seasonsCountText = when {
                availableSeasons.isEmpty() -> "0 seasons"
                availableSeasons.size == 1 -> "1 season"
                else -> "${availableSeasons.size} seasons"
            }
            val displayTitle = seriesTitle.ifBlank { "Series" }
            Text(
                text = "$displayTitle — $seasonsCountText",
                style = EuthopiarGlassTokens.HeaderSubtitle.tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Subtle Hairline Divider below header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(EuthopiarGlassTokens.HairlineWidth)
                .background(EuthopiarGlassTokens.HairlineDivider)
        )

        // Scrollable Season Rows with bottom edge fade
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = EuthopiarSlideUpTokens.BottomContentPadding)
            ) {
                itemsIndexed(availableSeasons, key = { _, s -> s }) { index, seasonNum ->
                    val isSelected = seasonNum == locallySelectedSeason
                    val epCount = episodes.count { it.seasonNumber == seasonNum }

                    SeasonRow(
                        seasonNumber = seasonNum,
                        episodeCount = epCount,
                        isSelected = isSelected,
                        staggerIndex = index,
                        animProgressProvider = { contentProgress.value },
                        reduceMotion = reduceMotion,
                        onSelect = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            locallySelectedSeason = seasonNum
                            sheetScope.dismiss {
                                onSelectSeason(seasonNum)
                                onDismiss()
                            }
                        }
                    )

                    // 0.5dp hairline divider between rows
                    if (index < availableSeasons.size - 1) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(EuthopiarGlassTokens.HairlineWidth)
                                .background(EuthopiarGlassTokens.HairlineDivider)
                        )
                    }
                }
            }

            // Soft fade at bottom edge of list (70dp) showing more rows are below
            if (listState.canScrollForward) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(70.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, sheetFadeColor.copy(alpha = 0.85f))
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun SeasonRow(
    seasonNumber: Int,
    episodeCount: Int,
    isSelected: Boolean,
    staggerIndex: Int,
    animProgressProvider: () -> Float,
    reduceMotion: Boolean,
    onSelect: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleAnim by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) EuthopiarMotionTokens.PressScaleLarge else 1f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "rowScale"
    )

    val checkScale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.92f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringMicro,
        label = "checkScale"
    )

    // Staggered enter: first 6 rows fade & rise 10dp with 40ms stagger
    val staggerDelay = (staggerIndex.coerceAtMost(6) * 0.06f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.minTouchTarget)
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
                val rowProgress = ((animProgressProvider() - staggerDelay) / (1f - staggerDelay)).coerceIn(0f, 1f)
                alpha = if (reduceMotion) 1f else rowProgress
                translationY = if (reduceMotion) 0f else (1f - rowProgress) * 10f
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onSelect
            )
            .background(if (isPressed) Color.White.copy(alpha = 0.06f) else Color.Transparent)
            .padding(horizontal = Dimens.spacing24),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // "Season X" on the left (15.5sp, semi-bold if selected)
            Text(
                text = "Season $seasonNumber",
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
                style = AppTypography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) TextPrimary else EuthopiarGlassTokens.TextWhite82
                ).tabularNumbers()
            )

            Spacer(modifier = Modifier.width(Dimens.spacing12))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                // Episode count in 12sp muted
                Text(
                    text = "$episodeCount ${if (episodeCount == 1) "episode" else "episodes"}",
                    maxLines = 1,
                    style = AppTypography.bodySmall.copy(
                        fontWeight = FontWeight.Normal,
                        color = EuthopiarGlassTokens.TextWhite54
                    ).tabularNumbers()
                )

                // Fixed 22dp slot: solid white circle with dark check for selected, empty reserved for unselected
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = checkScale
                                    scaleY = checkScale
                                }
                                .clip(ShapeFull)
                                .background(TextPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = EuthopiarGlassTokens.TextDark,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
