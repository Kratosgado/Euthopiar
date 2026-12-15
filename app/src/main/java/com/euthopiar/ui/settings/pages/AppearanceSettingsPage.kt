package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.R
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.preferences.SectionLabelStyle
import com.euthopiar.data.preferences.Top10Style
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.longpress.LongPressSheetStyle
import com.euthopiar.ui.settings.components.*
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

/**
 * Redesigned "Appearance" Settings Screen (formerly "Appearance & Interface").
 *
 * Strict High-Fidelity Design Specifications:
 * - Editorial Top Bar with 40x40dp glass back button & crossfading collapsed title.
 * - Bold 32sp Medium headline ("Appearance").
 * - Upgraded "LIVE INTERFACE STAGE" preview card:
 *   - Architectural glass frame (20dp corners, 5% white glass fill, 18dp blur).
 *   - Live section title preview reacting to Accent bar / Eyebrow / Rule line (pure white accent bar, never yellow).
 *   - 3-Poster miniature row with live width/height resizing matching Flagship / Balanced / Compact.
 *   - Live Top 10 rank reactivity ("01", "02", "03" tabular numerals with white glow or glass corner badge).
 * - Section 1: HOME CATALOG & SCALING with 3 Monochrome Segmented Pill Rows (no red borders or fills).
 * - Section 2: CARDS & MICRO-INTERACTIONS with Frosted Glass Floating Popover for Long-Press style,
 *   and Custom Glass Toggles (48x28dp) for Reduce Motion and AMOLED True Black.
 * - Bottom "Reset interface defaults" glass pill wired to shared Glass Confirmation Dialog.
 * - 100% monochrome design language, 98% press scale on all interactive elements.
 */
@Composable
fun AppearanceSettingsPage(
    onBack: () -> Unit,
    onOpenCatalogRegions: () -> Unit = {},
    viewModel: AppearanceSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    val contentRegionPresets by viewModel.contentRegionPresets.collectAsState()
    val cardScale by viewModel.cardScaleMode.collectAsState()
    val top10Style by viewModel.top10Style.collectAsState()
    val sectionLabelStyle by viewModel.sectionLabelStyle.collectAsState()
    val longPressStyle by viewModel.longPressStyle.collectAsState()
    val reduceMotion by viewModel.reduceMotion.collectAsState()
    val amoledMode by viewModel.amoledMode.collectAsState()
    val uiBlurEnabled by viewModel.uiBlurEnabled.collectAsState()
    val glassStyle by viewModel.glassStyle.collectAsState()

    var showResetDialog by remember { mutableStateOf(false) }

    SettingsScaffold(
        title = stringResource(R.string.settings_appearance_title),
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Upgraded Top Preview Card — "LIVE INTERFACE STAGE"
        LiveInterfaceStageCard(
            cardScale = cardScale,
            top10Style = top10Style,
            sectionLabelStyle = sectionLabelStyle,
            hazeState = hazeState
        )

        // Section 1: Home Catalog & Scaling
        OpenSettingsSectionHeader(title = stringResource(R.string.settings_appearance_section_catalog))

        val regionSummary = remember(contentRegionPresets) {
            ContentRegionPreset.formatSelectionSummary(contentRegionPresets)
        }
        val regionSubtitle = remember(contentRegionPresets) {
            if (contentRegionPresets.size <= 1) {
                contentRegionPresets.firstOrNull()?.subtitle ?: ContentRegionPreset.GLOBAL.subtitle
            } else {
                "Blending ${contentRegionPresets.size} regions into one Home feed"
            }
        }

        OpenSettingsRow(
            title = "Catalog regions",
            subtitle = regionSubtitle,
            onClick = onOpenCatalogRegions,
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = regionSummary,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = SettingsTokens.TextWhite72
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 148.dp)
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = SettingsTokens.TextWhite42,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        )

        // 1. Poster Card Scale Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = stringResource(R.string.settings_card_scale_title),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            color = SettingsTokens.TextWhite96
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = cardScale.description,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SettingsTokens.TextWhite54
                        )
                    )
                }

                SettingsMetadataChip(
                    text = "${cardScale.verticalFactor}x",
                    hazeState = hazeState
                )
            }

            MonochromeSegmentedPillRow(
                options = CardScaleMode.entries,
                selected = cardScale,
                onSelected = { viewModel.setCardScaleMode(it) },
                hazeState = hazeState,
                labelProvider = { it.name.lowercase().replaceFirstChar { char -> char.uppercase() } }
            )
        }

        // 2. Section Header Style Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_section_header_style_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = SettingsTokens.TextWhite96
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_section_header_style_subtitle),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite54
                    )
                )
            }

            MonochromeSegmentedPillRow(
                options = SectionLabelStyle.entries,
                selected = sectionLabelStyle,
                onSelected = { viewModel.setSectionLabelStyle(it) },
                hazeState = hazeState,
                labelProvider = { it.label }
            )
        }

        // 3. Top 10 Row Styling Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_top10_style_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = SettingsTokens.TextWhite96
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = top10Style.description,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite54
                    )
                )
            }

            MonochromeSegmentedPillRow(
                options = Top10Style.entries,
                selected = top10Style,
                onSelected = { viewModel.setTop10Style(it) },
                hazeState = hazeState,
                labelProvider = { it.label }
            )
        }

        // Section 2: Cards & Micro-Interactions
        OpenSettingsSectionHeader(title = stringResource(R.string.settings_appearance_section_cards))

        // Glass material selector: Classic Frosted vs Apple Liquid Glass
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.settings_glass_material_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = SettingsTokens.TextWhite96
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (!uiBlurEnabled) {
                        stringResource(R.string.settings_glass_blur_off_hint)
                    } else {
                        glassStyle.description
                    },
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite54
                    )
                )
            }

            MonochromeSegmentedPillRow(
                options = GlassStyle.entries,
                selected = glassStyle,
                onSelected = { viewModel.setGlassStyle(it) },
                hazeState = hazeState,
                labelProvider = { it.label }
            )
        }

        // Long-press preview style selector: Glass menu vs Trailer card (1-tap inline segmented pill)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Long-press preview",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = SettingsTokens.TextWhite96
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = longPressStyle.description,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite54
                    )
                )
            }

            MonochromeSegmentedPillRow(
                options = LongPressSheetStyle.entries,
                selected = longPressStyle,
                onSelected = { viewModel.setLongPressStyle(it) },
                hazeState = hazeState,
                labelProvider = { it.displayName }
            )
        }

        OpenSettingsToggleRow(
            title = stringResource(R.string.settings_reduce_motion_title),
            subtitle = stringResource(R.string.settings_reduce_motion_appearance_subtitle),
            checked = reduceMotion,
            onCheckedChange = { viewModel.setReduceMotion(it) },
            hazeState = hazeState
        )

        OpenSettingsToggleRow(
            title = stringResource(R.string.settings_glass_blur_title),
            subtitle = stringResource(R.string.settings_glass_blur_subtitle),
            checked = uiBlurEnabled,
            onCheckedChange = { viewModel.setUiBlurEnabled(it) },
            hazeState = hazeState
        )

        OpenSettingsToggleRow(
            title = stringResource(R.string.settings_amoled_title),
            subtitle = stringResource(R.string.settings_amoled_subtitle),
            checked = amoledMode,
            onCheckedChange = { viewModel.setAmoledMode(it) },
            hazeState = hazeState
        )

        // Bottom "Reset interface defaults" pill
        SettingsResetPill(
            text = stringResource(R.string.settings_appearance_reset_pill),
            onClick = { showResetDialog = true },
            hazeState = hazeState
        )

        // Shared Glass Confirmation Dialog
        if (showResetDialog) {
            EuthopiarGlassDialog(
                title = stringResource(R.string.settings_appearance_reset_title),
                message = stringResource(R.string.settings_appearance_reset_message),
                confirmText = stringResource(R.string.settings_appearance_reset_confirm),
                dismissText = stringResource(R.string.action_cancel),
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.resetDefaults()
                    showResetDialog = false
                },
                onDismiss = { showResetDialog = false }
            )
        }
    }
}

/**
 * Architectural Glass Stage Card — "LIVE INTERFACE STAGE"
 */
@Composable
private fun LiveInterfaceStageCard(
    cardScale: CardScaleMode,
    top10Style: Top10Style,
    sectionLabelStyle: SectionLabelStyle,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current

    // Animated poster dimensions based on scale mode
    val targetWidth = when (cardScale) {
        CardScaleMode.FLAGSHIP -> 64.dp
        CardScaleMode.BALANCED -> 56.dp
        CardScaleMode.COMPACT -> 48.dp
    }
    val targetHeight = when (cardScale) {
        CardScaleMode.FLAGSHIP -> 90.dp
        CardScaleMode.BALANCED -> 78.dp
        CardScaleMode.COMPACT -> 68.dp
    }

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "posterWidth"
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "posterHeight"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(EuthopiarColors.SurfaceLow)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
            .padding(Dimens.spacing16)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            // Header Row: Preview label + Active Scale Preset Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_live_preview),
                    style = AppGlassTypography.sectionLabel.copy(color = EuthopiarColors.TextWhite45)
                )

                SettingsMetadataChip(
                    text = "${cardScale.name.lowercase().replaceFirstChar { it.uppercase() }} (${cardScale.verticalFactor}x)",
                    hazeState = hazeState
                )
            }

            // Live Section Title Preview ("Trending movies")
            AnimatedContent(
                targetState = sectionLabelStyle,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        fadeIn(tween(Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint)) togetherWith
                            fadeOut(tween(Motion.DurationPopoverExit))
                    }
                },
                label = "sectionLabelPreview"
            ) { style ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    when (style) {
                        SectionLabelStyle.AccentBar -> {
                            // 2dp wide by 12dp tall pure white vertical pill bar (#FFFFFF, never yellow)
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Text(
                                text = stringResource(R.string.settings_preview_trending_movies),
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    color = Color.White.copy(alpha = 0.95f)
                                )
                            )
                        }
                        SectionLabelStyle.Eyebrow -> {
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_preview_trending_movies_upper),
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        letterSpacing = (10 * 0.09).sp,
                                        color = Color.White.copy(alpha = 0.60f)
                                    )
                                )
                            }
                        }
                        SectionLabelStyle.RuleLine -> {
                            Text(
                                text = stringResource(R.string.settings_preview_trending_movies),
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    color = Color.White.copy(alpha = 0.95f)
                                )
                            )
                            HorizontalDivider(
                                thickness = SettingsTokens.HairlineWidth,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Live 3-Poster Miniature Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val rankAlphas = listOf(0.92f, 0.60f, 0.35f)
                val rankLabels = listOf("01", "02", "03")

                for (i in 0 until 3) {
                    Box(
                        modifier = Modifier
                            .width(animatedWidth)
                            .height(animatedHeight)
                            .clip(ShapeM)
                            .drawWithCache {
                                val posterGradient = Brush.linearGradient(
                                    0.0f to Color.White.copy(alpha = 0.11f),
                                    1.0f to Color.White.copy(alpha = 0.03f),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height)
                                )
                                onDrawBehind {
                                    drawRect(brush = posterGradient)
                                }
                            }
                            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        if (top10Style == Top10Style.PosterTinted) {
                            val density = LocalDensity.current
                            val glowRadiusPx = with(density) { 36.dp.toPx() }
                            val glowCenterX = with(density) { 16.dp.toPx() }
                            val glowCenterYOffset = with(density) { 14.dp.toPx() }
                            // Radial white/silver ambient glow behind numeral at bottom-left
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                0.0f to Color.White.copy(alpha = 0.20f),
                                                1.0f to Color.Transparent,
                                                center = Offset(glowCenterX, size.height - glowCenterYOffset),
                                                radius = glowRadiusPx
                                            )
                                        )
                                    }
                            )
                            Text(
                                text = rankLabels[i],
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 18.sp,
                                    lineHeight = 20.sp,
                                    fontFeatureSettings = "tnum",
                                    color = Color.White.copy(alpha = rankAlphas[i])
                                ),
                                modifier = Modifier.padding(start = 5.dp, bottom = 3.dp)
                            )
                        } else {
                            // Architectural etched monochrome outline numeral preview
                            val density = LocalDensity.current
                            val miniStrokePx = with(density) { 1.35.dp.toPx() }
                            val outlineBrush = Brush.verticalGradient(
                                0.0f to Color.White.copy(alpha = 0.90f),
                                0.65f to Color(0xFFC8D2E3).copy(alpha = 0.48f),
                                1.0f to Color(0xFF7B859A).copy(alpha = 0.22f)
                            )
                            Box(modifier = Modifier.padding(start = 5.dp, bottom = 3.dp)) {
                                Text(
                                    text = rankLabels[i],
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        lineHeight = 22.sp,
                                        fontFeatureSettings = "tnum",
                                        drawStyle = Stroke(width = miniStrokePx * 2f, join = StrokeJoin.Round),
                                        brush = outlineBrush
                                    )
                                )
                                Text(
                                    text = rankLabels[i],
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        lineHeight = 22.sp,
                                        fontFeatureSettings = "tnum",
                                        color = Color(0xFF0A0C12).copy(alpha = 0.85f)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
