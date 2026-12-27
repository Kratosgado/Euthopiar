package com.euthopiar.ui.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.components.EuthopiarBackButton
import com.euthopiar.ui.components.EuthopiarSwitch
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import dev.chrisbanes.haze.HazeState

/**
 * Single source of truth for the bright-edged Settings card system used across
 * the Settings Hub, Playback, Plugins & Scrapers, and remaining Settings pages.
 * Honors AMOLED true-black polarity, Obsidian atmospheric depth, pure-white
 * selected states, and WCAG AA muted ink floors (`#8E94A4`).
 */
object SettingsCardTokens {
    val CardRadius = 22.dp
    val CardShape = RoundedCornerShape(22.dp)
    val InnerPanelShape = RoundedCornerShape(16.dp)
    val PillShape = RoundedCornerShape(999.dp)
    val TileShape = RoundedCornerShape(14.dp)
    val StageShape = RoundedCornerShape(18.dp)

    val BgAmoled = Color(0xFF000000)
    val BgObsidian = Color(0xFF0E1016)
    val CardFillAmoled = Color(0xFF1A1B20)
    val CardFillObsidian = Color(0xFF20232D)
    val WellFillAmoled = Color(0xFF121318)
    val WellFillObsidian = Color(0xFF171A23)
    val DiscFill = Color(0xFF202228)

    val CardBorder = Color.White.copy(alpha = 0.15f)
    val DiscBorder = Color.White.copy(alpha = 0.18f)
    val Divider = Color.White.copy(alpha = 0.11f)
    val ControlBorder = Color.White.copy(alpha = 0.16f)
    val FocusBorder = Color.White.copy(alpha = 0.34f)
    val DisabledButtonAmoled = Color(0xFF121318)
    val DisabledButtonObsidian = Color(0xFF171A23)

    val InkPrimary = Color(0xFFF6F7FA)
    val InkSecondary = Color(0xFFB3B8C4)
    val InkMuted = Color(0xFF8E94A4)
    val InkSheetBody = Color(0xFFC6CBD6)
    val IconTint = Color.White.copy(alpha = 0.90f)
    val InkDark = Color(0xFF0A0B0E)
    val AmberCap = Color(0xFFFACC15)
    val AmberCapBg = Color(0xFFFACC15).copy(alpha = 0.14f)
    val AmberCapBorder = Color(0xFFFACC15).copy(alpha = 0.36f)
    val DangerMutedBg = Color(0xFFE26468).copy(alpha = 0.20f)
    val DangerMutedInk = Color(0xFFF6A2A5)

    val EnterEase = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val PushEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    fun cardFill(isAmoled: Boolean): Color = if (isAmoled) CardFillAmoled else CardFillObsidian
    fun wellFill(isAmoled: Boolean): Color = if (isAmoled) WellFillAmoled else WellFillObsidian
    fun bgFill(isAmoled: Boolean): Color = if (isAmoled) BgAmoled else BgObsidian
    fun disabledButtonFill(isAmoled: Boolean): Color = if (isAmoled) DisabledButtonAmoled else DisabledButtonObsidian
}

/**
 * Matches `SettingsRootScreen.kt` atmospheric top-right glow on Obsidian mode while
 * keeping AMOLED true-black flat and pure. Cached via `drawWithCache` (zero per-frame allocations).
 */
fun Modifier.settingsPageBackdrop(isAmoled: Boolean): Modifier = this
    .background(SettingsCardTokens.bgFill(isAmoled))
    .then(
        if (!isAmoled) {
            Modifier.drawWithCache {
                val maxDim = maxOf(size.width, size.height)
                val glowBrush = Brush.radialGradient(
                    0.00f to Color(0xFF5C76AC).copy(alpha = 0.12f),
                    0.48f to Color(0xFF5C76AC).copy(alpha = 0.04f),
                    0.85f to Color.Transparent,
                    center = Offset(size.width * 0.85f, -size.height * 0.08f),
                    radius = maxDim * 0.85f
                )
                onDrawBehind { drawRect(glowBrush) }
            }
        } else Modifier
    )

/**
 * Pinned header matching `SettingsRootScreen.kt` & `PlaybackSettingsPage.kt`:
 * `33.sp Bold` title on start (left, stepping down gracefully for long names so titles
 * never awkwardly clip mid-word), canonical [EuthopiarBackButton] at top-right (end),
 * and horizontal display-cutout safe padding for landscape phones.
 */
@Composable
fun SettingsPageHeader(
    title: String,
    onBack: () -> Unit,
    hazeState: HazeState?,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false,
    maxContentWidth: Dp = 600.dp,
    transparentBackground: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val bgColor = if (transparentBackground) Color.Transparent else SettingsCardTokens.bgFill(isAmoled)
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isLongTitle = title.length > 16
    val titleFontSize = when {
        compactHeight && isLongTitle -> 21.sp
        compactHeight -> 24.sp
        isLongTitle -> 25.sp
        else -> 33.sp
    }
    val titleLineHeight = when {
        compactHeight && isLongTitle -> 25.sp
        compactHeight -> 28.sp
        isLongTitle -> 29.sp
        else -> 36.sp
    }
    val titleTracking = when {
        compactHeight || isLongTitle -> (-0.5).sp
        else -> (-0.9).sp
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor)
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .padding(top = statusTop)
            .padding(horizontal = 18.dp)
            .padding(
                top = if (compactHeight) 6.dp else 12.dp,
                bottom = if (compactHeight) 4.dp else 8.dp
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = titleFontSize,
                    lineHeight = titleLineHeight,
                    letterSpacing = titleTracking,
                    color = SettingsCardTokens.InkPrimary
                ),
                maxLines = if (isLongTitle && !compactHeight) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
                    .semantics { heading() }
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (trailingContent != null) {
                    trailingContent()
                }
                EuthopiarBackButton(
                    onClick = onBack,
                    hazeState = hazeState,
                    isOverArtwork = false,
                    isAmoled = isAmoled,
                    reduceMotion = reduceMotion
                )
            }
        }
    }
}

@Composable
fun SettingsSectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .padding(top = 6.dp, bottom = if (trailing != null) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = AppTypography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = SettingsCardTokens.InkMuted,
                letterSpacing = 0.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun SettingsSlabCard(
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardTokens.CardShape)
            .background(SettingsCardTokens.cardFill(isAmoled))
            .border(1.dp, SettingsCardTokens.CardBorder, SettingsCardTokens.CardShape),
        content = content
    )
}

@Composable
fun SettingsCardDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 16.dp,
    endInset: Dp = 1.dp
) {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = SettingsCardTokens.Divider,
        modifier = modifier.padding(start = startInset, end = endInset)
    )
}

/**
 * Virtualized grouped-card item modifier for `LazyColumn.itemsIndexed(...)`:
 * renders a seamless bright-edged `22.dp` slab across multiple lazy rows with zero
 * double inner borders, cached `Path`/`Stroke` via `drawWithCache`, and zero `saveLayer`
 * overhead (locked 60fps+ on Android 10).
 */
fun Modifier.settingsGroupedCardSlice(
    isAmoled: Boolean,
    isFirst: Boolean,
    isLast: Boolean
): Modifier {
    val r = SettingsCardTokens.CardRadius
    val shape = RoundedCornerShape(
        topStart = if (isFirst) r else 0.dp,
        topEnd = if (isFirst) r else 0.dp,
        bottomStart = if (isLast) r else 0.dp,
        bottomEnd = if (isLast) r else 0.dp
    )
    val fill = SettingsCardTokens.cardFill(isAmoled)
    val borderColor = SettingsCardTokens.CardBorder

    return this
        .clip(shape)
        .background(fill)
        .drawWithCache {
            val strokePx = 1.dp.toPx()
            val stroke = Stroke(width = strokePx)
            val half = strokePx / 2f
            val w = size.width
            val h = size.height
            val rPx = r.toPx().coerceAtMost(minOf(w, h) / 2f)
            val edgePath = when {
                isFirst && isLast -> null
                isFirst -> Path().apply {
                    moveTo(half, h)
                    lineTo(half, rPx)
                    quadraticTo(half, half, rPx, half)
                    lineTo(w - rPx, half)
                    quadraticTo(w - half, half, w - half, rPx)
                    lineTo(w - half, h)
                }
                isLast -> Path().apply {
                    moveTo(half, 0f)
                    lineTo(half, h - rPx)
                    quadraticTo(half, h - half, rPx, h - half)
                    lineTo(w - rPx, h - half)
                    quadraticTo(w - half, h - half, w - half, h - rPx)
                    lineTo(w - half, 0f)
                }
                else -> null
            }

            onDrawBehind {
                when {
                    isFirst && isLast -> {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = Offset(half, half),
                            size = Size((w - strokePx).coerceAtLeast(0f), (h - strokePx).coerceAtLeast(0f)),
                            cornerRadius = CornerRadius((rPx - half).coerceAtLeast(0f)),
                            style = stroke
                        )
                    }
                    edgePath != null -> {
                        drawPath(edgePath, color = borderColor, style = stroke)
                    }
                    else -> {
                        drawLine(borderColor, Offset(half, 0f), Offset(half, h), strokeWidth = strokePx)
                        drawLine(borderColor, Offset(w - half, 0f), Offset(w - half, h), strokeWidth = strokePx)
                    }
                }
            }
        }
}

@Composable
fun SettingsAccordion(
    visible: Boolean,
    reduceMotion: Boolean,
    isLegacy: Boolean,
    content: @Composable () -> Unit
) {
    val instantOrFade = reduceMotion || isLegacy
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) fadeIn(snap()) else if (instantOrFade) fadeIn(tween(150)) else {
            expandVertically(tween(240, easing = SettingsCardTokens.EnterEase)) +
                fadeIn(tween(220, easing = SettingsCardTokens.EnterEase))
        },
        exit = if (reduceMotion) fadeOut(snap()) else if (instantOrFade) fadeOut(tween(120)) else {
            shrinkVertically(tween(190, easing = SettingsCardTokens.EnterEase)) +
                fadeOut(tween(140, easing = SettingsCardTokens.EnterEase))
        }
    ) {
        Column(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    alignIconTop: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val reduceMotion = LocalReduceMotion.current
    val fontScale = LocalDensity.current.fontScale
    val topAlign = alignIconTop || fontScale > 1.3f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .alpha(if (enabled) 1f else 0.60f)
            .then(
                if (onClick != null && enabled) {
                    Modifier.settingsPressable(
                        scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCard,
                        role = Role.Button,
                        onClick = {
                            onClick()
                        }
                    )
                } else Modifier
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = if (topAlign) Alignment.Top else Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .padding(top = if (topAlign) 2.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SettingsCardTokens.IconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 12.dp else 0.dp)
        ) {
            Text(
                text = title,
                style = AppTypography.bodyLarge.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 19.sp,
                    color = SettingsCardTokens.InkPrimary
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = AppTypography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingsCardTokens.InkMuted
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Box(contentAlignment = Alignment.CenterEnd) {
                trailing()
            }
        }
    }
}

/**
 * Full-row switch item using a single `Modifier.toggleable(role = Role.Switch)` so TalkBack
 * announces checked/unchecked state cleanly once, while the visual [EuthopiarSwitch] stays
 * purely decorative (`onCheckedChange = null`).
 */
@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val fontScale = LocalDensity.current.fontScale
    val topAlign = fontScale > 1.3f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .alpha(if (enabled) 1f else 0.60f)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { next ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                    onCheckedChange(next)
                }
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = if (topAlign) Alignment.Top else Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .padding(top = if (topAlign) 2.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SettingsCardTokens.IconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = AppTypography.bodyLarge.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 19.sp,
                    color = SettingsCardTokens.InkPrimary
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = AppTypography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = SettingsCardTokens.InkMuted
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        EuthopiarSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
fun SettingsResetCard(
    title: String,
    subtitle: String,
    isAmoled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SettingsSlabCard(isAmoled = isAmoled, modifier = modifier) {
        SettingsRow(
            icon = Icons.Outlined.RestartAlt,
            title = title,
            subtitle = subtitle,
            onClick = onClick,
            trailing = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SettingsCardTokens.InkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        )
    }
}

/**
 * Compact action pill inside a guaranteed `48.dp` touch target.
 * Uses `heightIn(min = ...)` so text scales cleanly up to `fontScale >= 1.65x` without clipping.
 */
@Composable
fun SettingsActionPill(
    text: String,
    onClick: () -> Unit,
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    visualHeight: Dp = 34.dp,
    horizontalPadding: Dp = 14.dp,
    leadingIcon: ImageVector? = null
) {
    val reduceMotion = LocalReduceMotion.current
    val bg = when {
        isPrimary && enabled -> Color.White
        isPrimary -> SettingsCardTokens.disabledButtonFill(isAmoled)
        else -> SettingsCardTokens.wellFill(isAmoled)
    }
    val fg = when {
        isPrimary && enabled -> SettingsCardTokens.InkDark
        isPrimary -> SettingsCardTokens.InkMuted
        enabled -> SettingsCardTokens.InkPrimary
        else -> SettingsCardTokens.InkMuted
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .settingsPressable(
                enabled = enabled && !isLoading,
                scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClick = {
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = visualHeight)
                .clip(CircleShape)
                .background(bg)
                .then(
                    if (!isPrimary) {
                        Modifier.border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                    } else if (!enabled) {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    } else Modifier
                )
                .padding(horizontal = horizontalPadding, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp,
                        color = fg
                    )
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = text,
                    style = AppTypography.labelMedium.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        letterSpacing = 0.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SettingsEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    SettingsSlabCard(isAmoled = isAmoled, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(SettingsCardTokens.TileShape)
                    .background(SettingsCardTokens.wellFill(isAmoled))
                    .border(1.dp, SettingsCardTokens.ControlBorder, SettingsCardTokens.TileShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SettingsCardTokens.IconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = AppTypography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsCardTokens.InkPrimary
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = SettingsCardTokens.InkMuted
                ),
                textAlign = TextAlign.Center
            )
            if (action != null) {
                Spacer(Modifier.height(2.dp))
                action()
            }
        }
    }
}
