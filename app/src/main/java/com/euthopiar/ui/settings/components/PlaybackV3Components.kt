package com.euthopiar.ui.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.components.EuthopiarControlSurface
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSegmentOption
import com.euthopiar.ui.components.EuthopiarSegmentShape
import com.euthopiar.ui.components.EuthopiarSegmentSize
import com.euthopiar.ui.components.EuthopiarSegmentedControl
import com.euthopiar.ui.player.subtitles.AnimatedCaptionCue
import com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign
import com.euthopiar.ui.player.subtitles.CaptionStyleConfig
import com.euthopiar.ui.player.subtitles.CaptionVerticalPosition
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

/**
 * Shared single-select option model for Playback V3.1 picker dialogs.
 */
data class PlaybackV3Option<T>(
    val value: T,
    val title: String,
    val subtitle: String? = null,
)

/**
 * Redesigned 2.39:1 widescreen cinema Subtitle Preview shared by:
 * - PlaybackSettingsPage (inside the Subtitles & captions slab)
 * - SubtitleStudioPage (pinned above scrolling Style & Layout slabs)
 *
 * Includes a Dark / Bright scene toggle solely for checking outline, shadow,
 * and glass legibility across dark night shots and sunlit frames.
 */
@Composable
fun CinemaSubtitlePreviewBlock(
    captionStyle: CaptionStyleConfig,
    isBrightScene: Boolean,
    onToggleScene: (Boolean) -> Unit,
    replayKey: Int,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Live preview",
    compact: Boolean = false,
    presetSummaryLeft: String? = null,
    presetSummaryRight: String? = null,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val frameShape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val frameHeight = if (compact) 108.dp else 136.dp
    val barHeight = if (compact) 8.dp else 10.dp

    val previewLine = if (replayKey % 2 == 0) {
        "\"We'll always have Paris.\""
    } else {
        "\"Here's looking at you, kid.\""
    }

    val stageAlignment = when (captionStyle.verticalPosition) {
        CaptionVerticalPosition.TOP -> when (captionStyle.horizontalAlign) {
            CaptionHorizontalAlign.START -> Alignment.TopStart
            CaptionHorizontalAlign.CENTER -> Alignment.TopCenter
            CaptionHorizontalAlign.END -> Alignment.TopEnd
        }
        CaptionVerticalPosition.LOWER_THIRD,
        CaptionVerticalPosition.BOTTOM -> when (captionStyle.horizontalAlign) {
            CaptionHorizontalAlign.START -> Alignment.BottomStart
            CaptionHorizontalAlign.CENTER -> Alignment.BottomCenter
            CaptionHorizontalAlign.END -> Alignment.BottomEnd
        }
    }
    val isTop = captionStyle.verticalPosition == CaptionVerticalPosition.TOP

    Column(modifier = modifier.fillMaxWidth()) {
        // Utility row: Label | Dark/Bright scene toggle + Replay pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.WellAmoled)
                        .border(0.75.dp, SettingsV3Tokens.Hairline, CircleShape)
                        .padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SceneContrastChip(
                        text = "Dark",
                        selected = !isBrightScene,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onToggleScene(false)
                        }
                    )
                    SceneContrastChip(
                        text = "Bright",
                        selected = isBrightScene,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onToggleScene(true)
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A20))
                        .border(0.75.dp, SettingsV3Tokens.Hairline, CircleShape)
                        .pressable(scaleDown = 0.95f, role = Role.Button, onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onReplay()
                        })
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Replay",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 8.dp else 10.dp))

        // Clipped widescreen cinema frame (zero corner bleed)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(frameHeight)
                .clip(frameShape)
                .border(0.75.dp, SettingsV3Tokens.HairlineStrong, frameShape)
        ) {
            val frameHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val usableTopPx = with(density) { (barHeight + 4.dp).toPx() }
            val usableBottomPx = with(density) { (barHeight + if (compact) 4.dp else 18.dp).toPx() }

            // Painted cinema backdrop (Dark dusk vs Bright daylight)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val barPx = barHeight.toPx()

                if (isBrightScene) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color(0xFFBFC6CE),
                            0.46f to Color(0xFFDCE0E4),
                            0.68f to Color(0xFFC8C4BA),
                            0.74f to Color(0xFF686D74),
                            1.00f to Color(0xFF484C52)
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color.White.copy(alpha = 0.56f),
                            1.0f to Color.Transparent,
                            center = Offset(w * 0.28f, h * 0.34f),
                            radius = w * 0.45f
                        ),
                        radius = w * 0.45f,
                        center = Offset(w * 0.28f, h * 0.34f)
                    )
                } else {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color(0xFF0D121B),
                            0.46f to Color(0xFF222C3A),
                            0.68f to Color(0xFF3E3833),
                            0.74f to Color(0xFF14161A),
                            1.00f to Color(0xFF0D0F13)
                        )
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFFD8C3A5).copy(alpha = 0.34f),
                            0.55f to Color(0xFF8B7C6A).copy(alpha = 0.10f),
                            1.0f to Color.Transparent,
                            center = Offset(w * 0.68f, h * 0.62f),
                            radius = w * 0.42f
                        ),
                        radius = w * 0.42f,
                        center = Offset(w * 0.68f, h * 0.62f)
                    )
                }

                // Soft horizon ridge silhouette
                val ridgePath = Path().apply {
                    moveTo(0f, h * 0.72f)
                    quadraticTo(w * 0.28f, h * 0.60f, w * 0.56f, h * 0.68f)
                    quadraticTo(w * 0.80f, h * 0.74f, w, h * 0.65f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = ridgePath,
                    color = if (isBrightScene) Color(0xFF50545B).copy(alpha = 0.58f) else Color(0xFF090A0D).copy(alpha = 0.70f)
                )

                // Safe-area L-shaped corner brackets
                val bracketColor = if (isBrightScene) Color(0xFF0A0A0D).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.22f)
                val inset = 12.dp.toPx()
                val arm = 6.dp.toPx()
                val stroke = 1.dp.toPx()
                val topY = barPx + 6.dp.toPx()
                drawLine(bracketColor, Offset(inset, topY), Offset(inset + arm, topY), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(inset, topY), Offset(inset, topY + arm), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(w - inset, topY), Offset(w - inset - arm, topY), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(w - inset, topY), Offset(w - inset, topY + arm), stroke, StrokeCap.Round)

                // Crisp 2.39:1 letterbox bars (clipped cleanly by parent frameShape)
                drawRect(color = Color(0xFF040507), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(w, barPx))
                drawRect(color = Color(0xFF040507), topLeft = Offset(0f, h - barPx), size = androidx.compose.ui.geometry.Size(w, barPx))
            }

            // Live styled caption cue positioned identically to player output
            val baseFraction = captionStyle.safeVerticalOffsetPercent / 100f
            val lowerThirdBonus = if (captionStyle.verticalPosition == CaptionVerticalPosition.LOWER_THIRD) 0.14f else 0f
            val maxShift = (frameHeightPx - usableTopPx - usableBottomPx - with(density) { 28.dp.toPx() }).coerceAtLeast(0f)
            val shiftPx = (frameHeightPx * (baseFraction + lowerThirdBonus) * 0.72f).coerceIn(0f, maxShift)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = barHeight + 6.dp,
                        bottom = barHeight + if (compact) 6.dp else 20.dp
                    )
            ) {
                AnimatedCaptionCue(
                    text = previewLine,
                    config = captionStyle,
                    fontSizeOverrideSp = (captionStyle.safeFontSizeSp * if (compact) 0.74f else 0.80f).toInt().coerceIn(12, 22),
                    maxLines = 2,
                    replayKey = replayKey,
                    modifier = Modifier
                        .align(stageAlignment)
                        .graphicsLayer {
                            translationY = if (isTop) shiftPx else -shiftPx
                        }
                )
            }

            // Subtle cinema timeline scrubber (main Subtitles preview only)
            if (!compact) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = barHeight + 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.46f)
                                .height(2.dp)
                                .clip(CircleShape)
                                .background(SettingsV3Tokens.ActiveWhite.copy(alpha = 0.84f))
                        )
                    }
                    Text(
                        text = "01:14:22",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 9.5.sp,
                            color = if (isBrightScene) Color(0xFFEDEDF0) else SettingsV3Tokens.TextSecondary
                        ).tabularNumbers(),
                        maxLines = 1
                    )
                }
            }
        }

        if (!presetSummaryLeft.isNullOrBlank() || !presetSummaryRight.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preset",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.sp,
                            color = SettingsV3Tokens.TextMuted
                        )
                    )
                    Text(
                        text = presetSummaryLeft.orEmpty(),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1
                    )
                }
                Text(
                    text = presetSummaryRight.orEmpty(),
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 11.sp,
                        color = SettingsV3Tokens.IconTint
                    ).tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SceneContrastChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val bg by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.ActiveWhite else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = Motion.EaseOutQuint),
        label = "sceneBg"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.DarkInk else SettingsV3Tokens.IconTint,
        animationSpec = if (reduceMotion) snap() else tween(140, easing = Motion.EaseOutQuint),
        label = "sceneInk"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = ink
            ),
            maxLines = 1
        )
    }
}

/**
 * Option A V3.1 segmented selector with crisp white active thumb (#F5F5F7).
 */
@Composable
fun <T> PlaybackV3SegmentedRow(
    title: String,
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    labelProvider: (T) -> String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    readout: String? = null,
    enabledProvider: (T) -> Boolean = { true },
    onDisabledClick: ((T) -> Unit)? = null,
) {
    val segmentOptions = remember(options, labelProvider) {
        options.map { opt ->
            EuthopiarSegmentOption(
                value = opt,
                label = labelProvider(opt),
                enabled = enabledProvider(opt)
            )
        }
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!readout.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = readout,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = SettingsV3Tokens.TextSecondary
                    ).tabularNumbers(),
                    maxLines = 1
                )
            }
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        EuthopiarSegmentedControl(
            options = segmentOptions,
            selectedValue = selected,
            onSelect = onSelected,
            shape = EuthopiarSegmentShape.ROUNDED,
            size = EuthopiarSegmentSize.COMPACT,
            equalWidth = true,
            scrollableWhenOverflow = false,
            surface = EuthopiarControlSurface.AMOLED,
            onDisabledOptionClick = onDisabledClick
        )
    }
}

/**
 * Calm Option A V3.1 capsule stepper row used inside recessed automation wells
 * and Subtitle studio Typography.
 */
@Composable
fun PlaybackV3StepperRow(
    title: String,
    value: Int,
    unit: String,
    onValueChange: (Int) -> Unit,
    min: Int,
    max: Int,
    step: Int,
    modifier: Modifier = Modifier,
    inRecessedWell: Boolean = false,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val pillBg = if (inRecessedWell) SettingsV3Tokens.ControlFill else SettingsV3Tokens.WellAmoled
    val canDec = enabled && value > min
    val canInc = enabled && value < max

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (inRecessedWell) 48.dp else 52.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = Dimens.spacing16, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = if (inRecessedWell) 13.5.sp else 15.sp,
                lineHeight = 20.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )

        Row(
            modifier = Modifier
                .width(104.dp)
                .height(32.dp)
                .clip(CircleShape)
                .background(pillBg)
                .border(0.75.dp, SettingsV3Tokens.Hairline, CircleShape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .pressable(
                        scaleDown = 0.90f,
                        enabled = canDec,
                        role = Role.Button,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onValueChange((value - step).coerceIn(min, max))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 16.sp,
                        color = if (canDec) SettingsV3Tokens.TextSecondary else SettingsV3Tokens.TextMuted
                    ),
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = "$value$unit",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = SettingsV3Tokens.TextPrimary
                ).tabularNumbers(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .pressable(
                        scaleDown = 0.90f,
                        enabled = canInc,
                        role = Role.Button,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                            onValueChange((value + step).coerceIn(min, max))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 16.sp,
                        color = if (canInc) SettingsV3Tokens.TextSecondary else SettingsV3Tokens.TextMuted
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Shared single-select dialog built strictly on `EuthopiarGlassDialog` and `EuthopiarDialogTokens`.
 */
@Composable
fun <T> PlaybackV3PickerDialog(
    title: String,
    subtitle: String,
    options: List<PlaybackV3Option<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector? = null,
    hazeState: HazeState? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val listShape = RoundedCornerShape(EuthopiarDialogTokens.RadiusInput)

    EuthopiarGlassDialog(
        title = title,
        message = subtitle,
        confirmText = "Done",
        dismissText = null,
        icon = icon,
        hazeState = hazeState,
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        itemPreview = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(listShape)
                    .background(EuthopiarColors.SurfaceSubtle)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, listShape)
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = option.value == selected
                    val rowBg by animateColorAsState(
                        targetValue = if (isSelected) EuthopiarColors.SurfaceSelected else Color.Transparent,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro),
                        label = "pbOptBg_$index"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = EuthopiarDialogTokens.MinTouchTarget)
                            .background(rowBg)
                            .pressable(
                                scaleDown = 0.98f,
                                role = Role.RadioButton,
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                    onSelect(option.value)
                                }
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = option.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                    fontSize = 14.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!option.subtitle.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = option.subtitle,
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.5.sp,
                                        color = SettingsV3Tokens.TextMuted
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) SettingsV3Tokens.ActiveWhite else Color.Transparent)
                                .border(
                                    width = if (isSelected) 0.dp else 1.25.dp,
                                    color = if (isSelected) Color.Transparent else Color(0xFFEDEDF0).copy(alpha = 0.28f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = SettingsV3Tokens.DarkInk,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }

                    if (index < options.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = SettingsV3Tokens.Divider,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    )
}
