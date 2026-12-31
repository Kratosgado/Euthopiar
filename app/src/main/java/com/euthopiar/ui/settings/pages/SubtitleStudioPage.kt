package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.ui.components.EuthopiarBackButton
import com.euthopiar.ui.player.subtitles.CaptionAnimationStyle
import com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle
import com.euthopiar.ui.player.subtitles.CaptionEdgeStyle
import com.euthopiar.ui.player.subtitles.CaptionFontStyle
import com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign
import com.euthopiar.ui.player.subtitles.CaptionStyleConfig
import com.euthopiar.ui.player.subtitles.CaptionVerticalPosition
import com.euthopiar.ui.player.subtitles.SubtitlePreset
import com.euthopiar.ui.settings.components.CinemaSubtitlePreviewBlock
import com.euthopiar.ui.settings.components.PlaybackV3Option
import com.euthopiar.ui.settings.components.PlaybackV3PickerDialog
import com.euthopiar.ui.settings.components.PlaybackV3SegmentedRow
import com.euthopiar.ui.settings.components.PlaybackV3StepperRow
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.SubtitleColors
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers

/**
 * Option A V3.1 Subtitle Studio subpage.
 *
 * Keeps the redesigned 2.39:1 Dark/Bright cinema preview PINNED right below
 * the header so every preset, font, color, edge, opacity, position, and animation
 * adjustment stays visible live above the user's thumb.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleStudioPage(
    onBack: () -> Unit,
    viewModel: PlaybackSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current

    val subtitleSize by viewModel.subtitleSize.collectAsState()
    val captionStyle by viewModel.captionStyle.collectAsState()

    var isBrightScene by rememberSaveable { mutableStateOf(false) }
    var captionReplayKey by remember { mutableIntStateOf(0) }
    var showAnimationDialog by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val animationOptions = remember {
        listOf(
            PlaybackV3Option(CaptionAnimationStyle.NONE, "Off", "Instant swap with no transition"),
            PlaybackV3Option(CaptionAnimationStyle.FADE, "Fade", "Gentle cinema crossfade"),
            PlaybackV3Option(CaptionAnimationStyle.SLIDE_UP, "Slide Up", "Smooth upward glide into view"),
            PlaybackV3Option(CaptionAnimationStyle.SCALE_POP, "Soft Pop", "Subtle focus-in lift"),
            PlaybackV3Option(CaptionAnimationStyle.OPTICAL_FOCUS, "Cinema Focus", "Gentle settle from slightly larger"),
            PlaybackV3Option(CaptionAnimationStyle.SMOOTH_WIPE, "Smooth Wipe", "Clean left-to-right reveal")
        )
    }

    val activeAnimationLabel = remember(captionStyle.animationStyle) {
        animationOptions.firstOrNull { it.value == captionStyle.animationStyle }?.title ?: "Slide Up"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SettingsV3Tokens.canvas(isAmoled))
    ) {
        // Pinned header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusBarTop + 8.dp, start = Dimens.spacing16, end = Dimens.spacing16, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EuthopiarBackButton(onClick = onBack)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Subtitle studio",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 20.sp,
                    letterSpacing = (-0.3).sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Pinned Live Cinema Preview (stays anchored for BOTH Style & Layout!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing20, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                CinemaSubtitlePreviewBlock(
                    captionStyle = captionStyle,
                    isBrightScene = isBrightScene,
                    onToggleScene = { isBrightScene = it },
                    replayKey = captionReplayKey,
                    onReplay = { captionReplayKey++ },
                    label = if (scrollState.value > 24) "Pinned preview" else "Live preview",
                    compact = true
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 0.75.dp, color = SettingsV3Tokens.Divider)

        // Scrolling control slabs beneath pinned stage
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = Dimens.spacing20)
                .padding(bottom = navBarBottom + 32.dp)
        ) {
            // Slab 1: Quick presets (all 5 visible)
            val matchedPreset = remember(captionStyle) { SubtitlePreset.matchingPreset(captionStyle) }
            SettingsV3SectionLabel(title = "Quick presets", topSpacing = 18.dp)
            SettingsV3Slab(isAmoled = isAmoled) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubtitlePreset.entries.forEach { preset ->
                        val active = matchedPreset == preset
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(if (active) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.ControlFill)
                                .border(
                                    width = if (active) 0.dp else 0.75.dp,
                                    color = if (active) Color.Transparent else SettingsV3Tokens.Hairline,
                                    shape = CircleShape
                                )
                                .pressable(
                                    scaleDown = 0.96f,
                                    role = Role.RadioButton,
                                    onClick = {
                                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                        viewModel.applyCaptionPreset(preset)
                                        captionReplayKey++
                                    }
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = preset.label,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = if (active) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextSecondary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Slab 2: Typography
            SettingsV3SectionLabel(title = "Typography")
            SettingsV3Slab(isAmoled = isAmoled) {
                PlaybackV3StepperRow(
                    title = "Font size",
                    value = subtitleSize,
                    unit = "sp",
                    onValueChange = { viewModel.setSubtitleSize(it) },
                    min = CaptionStyleConfig.MIN_FONT_SIZE_SP,
                    max = CaptionStyleConfig.MAX_FONT_SIZE_SP,
                    step = 2
                )

                SettingsV3Divider()

                PlaybackV3SegmentedRow(
                    title = "Caption font",
                    options = CaptionFontStyle.entries,
                    selected = captionStyle.fontStyle,
                    onSelected = { viewModel.setCaptionFontStyle(it) },
                    labelProvider = { style ->
                        when (style) {
                            CaptionFontStyle.SANS -> "Sans"
                            CaptionFontStyle.SERIF -> "Serif"
                            CaptionFontStyle.CONDENSED -> "Cond."
                            CaptionFontStyle.MONO -> "Mono"
                        }
                    }
                )

                SettingsV3Divider()

                SettingsV3ToggleRow(
                    title = "Bold caption text",
                    checked = captionStyle.isBold,
                    onCheckedChange = { viewModel.setCaptionBold(it) }
                )

                SettingsV3Divider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Text color",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 15.sp,
                                color = SettingsV3Tokens.TextPrimary
                            )
                        )
                        Text(
                            text = SubtitleColors.displayLabel(captionStyle.color),
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 12.sp,
                                color = SettingsV3Tokens.IconTint
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubtitleColors.allPresets.forEach { (key, color) ->
                            val selected = captionStyle.color.equals(key, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        role = Role.RadioButton,
                                        onClickLabel = SubtitleColors.displayLabel(key),
                                        onClick = {
                                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                            viewModel.setSubtitleColor(key)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 30.dp else 24.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.dp else 0.75.dp,
                                            color = if (selected) SettingsV3Tokens.ActiveWhite else Color.White.copy(alpha = 0.22f),
                                            shape = CircleShape
                                        )
                                        .padding(if (selected) 2.5.dp else 0.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            }
                        }
                    }
                }
            }

            // Slab 3: Appearance (Edge, Background, Opacity)
            SettingsV3SectionLabel(title = "Appearance")
            SettingsV3Slab(isAmoled = isAmoled) {
                PlaybackV3SegmentedRow(
                    title = "Text edge & outline",
                    options = CaptionEdgeStyle.entries,
                    selected = captionStyle.edgeStyle,
                    onSelected = { viewModel.setCaptionEdgeStyle(it) },
                    labelProvider = { edge ->
                        when (edge) {
                            CaptionEdgeStyle.NONE -> "None"
                            CaptionEdgeStyle.DROP_SHADOW -> "Shadow"
                            CaptionEdgeStyle.CRISP_OUTLINE -> "Outline"
                            CaptionEdgeStyle.SOFT_GLOW -> "Glow"
                        }
                    }
                )

                SettingsV3Divider()

                PlaybackV3SegmentedRow(
                    title = "Caption background",
                    options = CaptionBackgroundStyle.entries,
                    selected = captionStyle.backgroundStyle,
                    onSelected = { viewModel.setCaptionBackgroundStyle(it) },
                    labelProvider = { bg ->
                        when (bg) {
                            CaptionBackgroundStyle.NONE -> "None"
                            CaptionBackgroundStyle.SOFT_PILL -> "Dark"
                            CaptionBackgroundStyle.GLASS_PILL -> "Glass"
                            CaptionBackgroundStyle.SOLID_BOX -> "Solid"
                        }
                    }
                )

                AnimatedVisibility(
                    visible = captionStyle.backgroundStyle != CaptionBackgroundStyle.NONE,
                    enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(240, easing = Motion.EaseOutQuint)) + fadeIn(tween(180)),
                    exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(180, easing = Motion.EaseOutQuint)) + fadeOut(tween(120))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsV3Divider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Background opacity",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 15.sp,
                                        color = SettingsV3Tokens.TextPrimary
                                    )
                                )
                                Text(
                                    text = "${captionStyle.safeBackgroundOpacityPercent}%",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = SettingsV3Tokens.TextSecondary
                                    ).tabularNumbers()
                                )
                            }
                            Slider(
                                value = captionStyle.safeBackgroundOpacityPercent.toFloat(),
                                onValueChange = { viewModel.setCaptionBackgroundOpacity(it.toInt().coerceIn(15, 95)) },
                                valueRange = 15f..95f,
                                colors = SliderDefaults.colors(
                                    thumbColor = SettingsV3Tokens.ActiveWhite,
                                    activeTrackColor = SettingsV3Tokens.ActiveWhite,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Slab 4: Placement & motion
            SettingsV3SectionLabel(title = "Placement & motion")
            SettingsV3Slab(isAmoled = isAmoled) {
                PlaybackV3SegmentedRow(
                    title = "Vertical position",
                    options = CaptionVerticalPosition.entries,
                    selected = captionStyle.verticalPosition,
                    onSelected = { viewModel.setCaptionVerticalPosition(it) },
                    labelProvider = { pos ->
                        when (pos) {
                            CaptionVerticalPosition.BOTTOM -> "Bottom"
                            CaptionVerticalPosition.LOWER_THIRD -> "Lower 3rd"
                            CaptionVerticalPosition.TOP -> "Top"
                        }
                    }
                )

                SettingsV3Divider()

                PlaybackV3SegmentedRow(
                    title = "Horizontal alignment",
                    options = CaptionHorizontalAlign.entries,
                    selected = captionStyle.horizontalAlign,
                    onSelected = { viewModel.setCaptionHorizontalAlign(it) },
                    labelProvider = { align ->
                        when (align) {
                            CaptionHorizontalAlign.START -> "Start"
                            CaptionHorizontalAlign.CENTER -> "Center"
                            CaptionHorizontalAlign.END -> "End"
                        }
                    }
                )

                SettingsV3Divider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (captionStyle.verticalPosition == CaptionVerticalPosition.TOP) {
                                "Distance from top"
                            } else {
                                "Height from bottom"
                            },
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 15.sp,
                                color = SettingsV3Tokens.TextPrimary
                            )
                        )
                        Text(
                            text = "${captionStyle.safeVerticalOffsetPercent}%",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = SettingsV3Tokens.TextSecondary
                            ).tabularNumbers()
                        )
                    }
                    Slider(
                        value = captionStyle.safeVerticalOffsetPercent.toFloat(),
                        onValueChange = { viewModel.setCaptionVerticalOffsetPercent((it / 2f).toInt() * 2) },
                        valueRange = 0f..CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = SettingsV3Tokens.ActiveWhite,
                            activeTrackColor = SettingsV3Tokens.ActiveWhite,
                            inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SettingsV3Divider()

                // Inline 3×2 caption animation selector (replaces overflowing dialog — replays pinned preview live)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Caption animation",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 15.sp,
                                color = SettingsV3Tokens.TextPrimary
                            )
                        )
                        Text(
                            text = activeAnimationLabel,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = SettingsV3Tokens.TextSecondary
                            )
                        )
                    }
                    animationOptions.chunked(3).forEach { rowOpts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowOpts.forEach { opt ->
                                val selected = captionStyle.animationStyle == opt.value
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) SettingsV3Tokens.ActiveWhite
                                            else SettingsV3Tokens.well(isAmoled)
                                        )
                                        .border(
                                            width = 0.75.dp,
                                            color = if (selected) Color.Transparent else SettingsV3Tokens.Hairline,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                            viewModel.setCaptionAnimationStyle(opt.value)
                                            captionReplayKey++
                                        }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (opt.value) {
                                            CaptionAnimationStyle.OPTICAL_FOCUS -> "Focus"
                                            CaptionAnimationStyle.SMOOTH_WIPE -> "Wipe"
                                            else -> opt.title
                                        },
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (selected) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextSecondary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
