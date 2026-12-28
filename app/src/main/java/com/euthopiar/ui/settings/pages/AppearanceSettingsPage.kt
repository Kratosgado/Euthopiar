package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.R
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.icons.AppIconManager
import com.euthopiar.data.preferences.AppFontManager
import com.euthopiar.data.preferences.AppLanguage
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.data.preferences.EpisodeLayoutStyle
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.preferences.MediaDetailsLayoutStyle
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.preferences.SectionLabelStyle
import com.euthopiar.data.preferences.SettingsAmbienceSource
import com.euthopiar.data.preferences.Top10Style
import com.euthopiar.ui.components.EuthopiarControlSurface
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSegmentOption
import com.euthopiar.ui.components.EuthopiarSegmentShape
import com.euthopiar.ui.components.EuthopiarSegmentSize
import com.euthopiar.ui.components.EuthopiarSegmentedControl
import com.euthopiar.ui.icons.AppIconArtwork
import com.euthopiar.ui.longpress.LongPressSheetStyle
import com.euthopiar.ui.settings.components.AppLanguagePickerDialog
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3DrawerHeaderRow
import com.euthopiar.ui.settings.components.SettingsV3DrawerWell
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3ResetPill
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable

/**
 * Option A V3.1 Appearance Settings — resectioned from 2 overloaded walls into 5 calm tonal slabs:
 * 1. Theme & glass (AMOLED promoted first, Glass material, collapsed Blur & effects drawer, App icon)
 * 2. Home & catalog (Catalog regions, Poster size, Section header style, Top 10, minimal Stream badges drawer)
 * 3. Details & cards (5 Media details wireframes, 2-up Episodes layout, Long-press preview)
 * 4. Language & typography (App language picker dialog, Typography subpage)
 * 5. Motion & display (Reduce motion, Haptic feedback; refresh rate is automatic via system adaptive mode)
 *
 * Every segmented selector uses `EuthopiarControlSurface.AMOLED` for crisp white active thumbs.
 */
@Composable
fun AppearanceSettingsPage(
    onBack: () -> Unit,
    onOpenCatalogRegions: () -> Unit = {},
    onOpenTypography: () -> Unit = {},
    onOpenAppLanguage: () -> Unit = {},
    onOpenGiftBox: () -> Unit = {},
    viewModel: AppearanceSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val entitlements = LocalEntitlements.current

    val contentRegionPresets by viewModel.contentRegionPresets.collectAsState()
    val cardScale by viewModel.cardScaleMode.collectAsState()
    val top10Style by viewModel.top10Style.collectAsState()
    val sectionLabelStyle by viewModel.sectionLabelStyle.collectAsState()
    val longPressStyle by viewModel.longPressStyle.collectAsState()
    val reduceMotionPref by viewModel.reduceMotion.collectAsState()
    val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsState()
    val amoledMode by viewModel.amoledMode.collectAsState()
    val uiBlurEnabled by viewModel.uiBlurEnabled.collectAsState()
    val glassStyle by viewModel.glassStyle.collectAsState()
    val settingsAmbienceSource by viewModel.settingsAmbienceSource.collectAsState()
    val glassPerformanceMode by viewModel.glassPerformanceMode.collectAsState()
    val progressiveTopBlur by viewModel.progressiveTopBlur.collectAsState()
    val mediaDetailsLayoutStyle by viewModel.mediaDetailsLayoutStyle.collectAsState()
    val episodeLayoutStyle by viewModel.episodeLayoutStyle.collectAsState()
    val appLanguageTag by viewModel.appLanguageTag.collectAsState()
    val activeAppIconId by viewModel.appIconId.collectAsState()

    var showResetDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var blurDrawerExpanded by rememberSaveable { mutableStateOf(false) }

    val activeLanguage = AppLanguage.fromTag(appLanguageTag)
    val languageSummary = if (activeLanguage == AppLanguage.SYSTEM) {
        stringResource(R.string.language_system_default)
    } else {
        activeLanguage.nativeName
    }

    val regionSummary = remember(contentRegionPresets) {
        ContentRegionPreset.formatSelectionSummary(contentRegionPresets)
    }

    val typoPrefs = remember(context) { PreferencesRepository.getInstance(context) }
    val typoSync = remember(context) { AppFontManager.readSyncState(context) }
    val typoState by typoPrefs.typographyState.collectAsState(initial = typoSync)

    SettingsScaffold(
        title = stringResource(R.string.settings_appearance_title),
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Top Hero — Live preview
        LivePreviewStageCard(
            cardScale = cardScale,
            top10Style = top10Style,
            sectionLabelStyle = sectionLabelStyle,
            isAmoled = isAmoled,
            reduceMotion = reduceMotion,
        )

        // ==================== SLAB 1: THEME & GLASS ====================
        SettingsV3SectionLabel(title = "Theme & glass")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = stringResource(R.string.settings_amoled_title),
                subtitle = "Pure black OLED surface",
                checked = amoledMode,
                onCheckedChange = { viewModel.setAmoledMode(it) }
            )

            SettingsV3Divider()

            V3SegmentedRow(
                title = stringResource(R.string.settings_glass_material_title),
                subtitle = if (!uiBlurEnabled) {
                    "Enable blur below to preview optics"
                } else if (glassStyle == GlassStyle.LIQUID) {
                    "Lens refraction and edge blur"
                } else {
                    "24dp frosted acrylic blur"
                },
                options = GlassStyle.entries,
                selected = glassStyle,
                onSelected = { viewModel.setGlassStyle(it) },
                labelProvider = { it.label }
            )

            SettingsV3Divider()

            V3SegmentedRow(
                title = "Settings ambience",
                subtitle = settingsAmbienceSource.description,
                options = SettingsAmbienceSource.entries,
                selected = settingsAmbienceSource,
                onSelected = { viewModel.setSettingsAmbienceSource(it) },
                labelProvider = { it.label }
            )

            SettingsV3Divider()

            val blurSummary = buildString {
                append(if (uiBlurEnabled) "Blur on" else "Blur off")
                append(" · ")
                append(if (glassPerformanceMode) "Perf on" else "Perf off")
                append(" · ")
                append(if (progressiveTopBlur) "Header on" else "Header off")
            }
            SettingsV3DrawerHeaderRow(
                title = "Blur & effects",
                subtitle = blurSummary,
                expanded = blurDrawerExpanded,
                onToggleExpand = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    blurDrawerExpanded = !blurDrawerExpanded
                }
            )
            SettingsV3DrawerWell(
                isAmoled = isAmoled,
                expanded = blurDrawerExpanded
            ) {
                SettingsV3ToggleRow(
                    title = stringResource(R.string.settings_glass_blur_title),
                    subtitle = "Blur behind menus and dialogs",
                    checked = uiBlurEnabled,
                    onCheckedChange = { viewModel.setUiBlurEnabled(it) }
                )
                SettingsV3Divider()
                SettingsV3ToggleRow(
                    title = stringResource(R.string.settings_glass_perf_title),
                    subtitle = "Lighter blur for smoother scroll",
                    checked = glassPerformanceMode,
                    onCheckedChange = { viewModel.setGlassPerformanceMode(it) }
                )
                SettingsV3Divider()
                SettingsV3ToggleRow(
                    title = stringResource(R.string.settings_progressive_blur_title),
                    subtitle = "Feathers top edge on scroll",
                    checked = progressiveTopBlur,
                    onCheckedChange = { viewModel.setProgressiveTopBlur(it) }
                )
            }

            SettingsV3Divider()

            // App Icon Picker (quiet monochrome chrome; artwork carries color)
            val activeIcon = AppIconManager.findById(activeAppIconId)
            val visibleIcons = remember(context) { AppIconManager.availableIcons(context) }
            val freeCount = remember(visibleIcons) { visibleIcons.count { it.isFree } }
            val vaultCount = remember(visibleIcons, freeCount) { visibleIcons.size - freeCount }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "App icon",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                    Text(
                        text = "${activeIcon?.label ?: "Obsidian"} · $freeCount free, $vaultCount Vault",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = SettingsV3Tokens.IconTint
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleIcons, key = { it.id }) { icon ->
                        val unlocked = AppIconManager.isUnlocked(icon, entitlements)
                        val selected = icon.id == activeAppIconId
                        val tileShape = SettingsV3Tokens.TileShape
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(58.dp)
                                .pressable(
                                    scaleDown = 0.94f,
                                    role = Role.RadioButton,
                                    onClickLabel = if (unlocked) icon.label else "${icon.label} (Supporter Vault)",
                                    onClick = {
                                        if (unlocked) {
                                            if (!selected) {
                                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                                val ok = viewModel.selectAppIcon(icon.id, entitlements)
                                                if (ok) {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "Switched icon to ${icon.label}",
                                                        android.widget.Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        } else {
                                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                            onOpenGiftBox()
                                        }
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(tileShape)
                                    .background(SettingsV3Tokens.WellAmoled)
                                    .border(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) Color.White else SettingsV3Tokens.HairlineStrong,
                                        shape = tileShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AppIconArtwork(
                                    icon = icon,
                                    contentDescription = icon.label,
                                    usePreviewTeaser = !unlocked,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = if (unlocked) 1f else 0.80f }
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(SettingsV3Tokens.ActiveWhite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Selected",
                                            tint = SettingsV3Tokens.DarkInk,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                } else if (!unlocked) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.82f))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Locked",
                                            tint = SettingsV3Tokens.TextPrimary,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = icon.label.substringBefore(" "),
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                    color = if (selected) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.IconTint
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // ==================== SLAB 2: HOME & CATALOG ====================
        SettingsV3SectionLabel(title = "Home & catalog")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = stringResource(R.string.settings_catalog_regions_title),
                value = regionSummary,
                onClick = onOpenCatalogRegions
            )

            SettingsV3Divider()

            V3SegmentedRow(
                title = stringResource(R.string.settings_card_scale_title),
                subtitle = "${cardScale.verticalFactor}x vertical · ${cardScale.horizontalFactor}x horizontal",
                trailingMeta = "${cardScale.verticalFactor}x",
                options = CardScaleMode.entries,
                selected = cardScale,
                onSelected = { viewModel.setCardScaleMode(it) },
                labelProvider = {
                    when (it) {
                        CardScaleMode.FLAGSHIP -> "Large"
                        CardScaleMode.BALANCED -> "Balanced"
                        CardScaleMode.COMPACT -> "Compact"
                    }
                }
            )

            SettingsV3Divider()

            V3SegmentedRow(
                title = stringResource(R.string.settings_section_header_style_title),
                subtitle = "Catalog row title marker",
                options = SectionLabelStyle.entries,
                selected = sectionLabelStyle,
                onSelected = { viewModel.setSectionLabelStyle(it) },
                labelProvider = { it.label }
            )

            SettingsV3Divider()

            V3SegmentedRow(
                title = stringResource(R.string.settings_top10_style_title),
                subtitle = if (top10Style == Top10Style.PosterTinted) "Color bleed numerals" else "Etched OLED outline numerals",
                options = Top10Style.entries,
                selected = top10Style,
                onSelected = { viewModel.setTop10Style(it) },
                labelProvider = { it.label }
            )

            SettingsV3Divider()

            StreamBadgesSettingsSection(isAmoled = isAmoled)
        }

        // ==================== SLAB 3: DETAILS & CARDS ====================
        SettingsV3SectionLabel(title = "Details & cards")
        SettingsV3Slab(isAmoled = isAmoled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_details_layout_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        color = SettingsV3Tokens.TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${mediaDetailsLayoutStyle.label} · ${mediaDetailsLayoutStyle.description}",
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = SettingsV3Tokens.TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MediaDetailsLayoutStyle.entries, key = { it.id }) { option ->
                        DetailsPresetWireframeCard(
                            style = option,
                            selected = option == mediaDetailsLayoutStyle,
                            isAmoled = isAmoled,
                            reduceMotion = reduceMotion,
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                viewModel.setMediaDetailsLayoutStyle(option)
                            }
                        )
                    }
                }
            }

            SettingsV3Divider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.details_episodes_layout_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        color = SettingsV3Tokens.TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (episodeLayoutStyle == EpisodeLayoutStyle.HORIZONTAL) {
                        "Wide shelf with inline See all"
                    } else {
                        "Stacked rows with descriptions"
                    },
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 11.5.sp,
                        color = SettingsV3Tokens.TextMuted
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EpisodeLayoutStyle.entries.forEach { option ->
                        EpisodeLayoutWireframeCard(
                            style = option,
                            selected = option == episodeLayoutStyle,
                            isAmoled = isAmoled,
                            reduceMotion = reduceMotion,
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                viewModel.setEpisodeLayoutStyle(option)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SettingsV3Divider()

            V3SegmentedRow(
                title = stringResource(R.string.settings_long_press_preview_title),
                subtitle = if (longPressStyle == LongPressSheetStyle.GLASS_MENU) {
                    "Poster fly-out with glass menu"
                } else {
                    "Inline 16:9 trailer preview sheet"
                },
                options = LongPressSheetStyle.entries,
                selected = longPressStyle,
                onSelected = { viewModel.setLongPressStyle(it) },
                labelProvider = { it.displayName }
            )
        }

        // ==================== SLAB 4: LANGUAGE & TYPOGRAPHY ====================
        SettingsV3SectionLabel(title = "Language & typography")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = stringResource(R.string.settings_app_language_title),
                value = languageSummary,
                leadingIcon = Icons.Outlined.Language,
                onClick = onOpenAppLanguage
            )
            SettingsV3Divider(startIndent = SettingsV3Tokens.DividerIndentWithIcon)
            SettingsV3NavRow(
                title = stringResource(R.string.settings_typography_title),
                value = typoState.activeSummaryLabel(),
                leadingGlyph = {
                    Text(
                        text = "Aa",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = SettingsV3Tokens.IconTint
                        )
                    )
                },
                onClick = onOpenTypography
            )
        }

        // ==================== SLAB 5: MOTION & DISPLAY ====================
        SettingsV3SectionLabel(title = "Motion & display")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = stringResource(R.string.settings_reduce_motion_title),
                subtitle = "Disables spring animations",
                checked = reduceMotionPref,
                onCheckedChange = { viewModel.setReduceMotion(it) }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = stringResource(R.string.settings_haptic_feedback_title),
                subtitle = "Vibration on taps and toggles",
                checked = hapticFeedbackEnabled,
                onCheckedChange = { viewModel.setHapticFeedbackEnabled(it) }
            )
        }

        // Quiet Reset Pill
        SettingsV3ResetPill(
            text = stringResource(R.string.settings_appearance_reset_pill),
            isAmoled = isAmoled,
            onClick = { showResetDialog = true }
        )

        if (showResetDialog) {
            EuthopiarGlassDialog(
                title = stringResource(R.string.settings_appearance_reset_title),
                message = stringResource(R.string.settings_appearance_reset_message),
                confirmText = stringResource(R.string.settings_appearance_reset_confirm),
                dismissText = stringResource(R.string.action_cancel),
                hazeState = hazeState,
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

@Composable
private fun <T> V3SegmentedRow(
    title: String,
    subtitle: String,
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    labelProvider: (T) -> String,
    trailingMeta: String? = null,
    equalWidth: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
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
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingMeta.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trailingMeta,
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                        color = SettingsV3Tokens.TextSecondary
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.5.sp,
                color = SettingsV3Tokens.TextMuted
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        EuthopiarSegmentedControl(
            options = options.map { EuthopiarSegmentOption(value = it, label = labelProvider(it)) },
            selectedValue = selected,
            onSelect = onSelected,
            shape = EuthopiarSegmentShape.ROUNDED,
            size = EuthopiarSegmentSize.REGULAR,
            equalWidth = equalWidth,
            surface = EuthopiarControlSurface.AMOLED,
            selectionRole = Role.RadioButton,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LivePreviewStageCard(
    cardScale: CardScaleMode,
    top10Style: Top10Style,
    sectionLabelStyle: SectionLabelStyle,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val targetWidth = when (cardScale) {
        CardScaleMode.FLAGSHIP -> 60.dp
        CardScaleMode.BALANCED -> 54.dp
        CardScaleMode.COMPACT -> 48.dp
    }
    val targetHeight = when (cardScale) {
        CardScaleMode.FLAGSHIP -> 84.dp
        CardScaleMode.BALANCED -> 74.dp
        CardScaleMode.COMPACT -> 66.dp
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
    val scaleName = when (cardScale) {
        CardScaleMode.FLAGSHIP -> "Large"
        CardScaleMode.BALANCED -> "Balanced"
        CardScaleMode.COMPACT -> "Compact"
    }

    SettingsV3Slab(isAmoled = isAmoled, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.spacing16),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_live_preview),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = SettingsV3Tokens.TextSecondary
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A20))
                        .border(1.dp, SettingsV3Tokens.Hairline, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$scaleName · ${cardScale.verticalFactor}x",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum",
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                }
            }

            AnimatedContent(
                targetState = sectionLabelStyle,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint)) togetherWith
                        fadeOut(tween(Motion.DurationPopoverExit))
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
                                    color = SettingsV3Tokens.TextPrimary
                                )
                            )
                        }
                        SectionLabelStyle.Eyebrow -> {
                            Text(
                                text = stringResource(R.string.settings_preview_trending_movies_upper),
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.9.sp,
                                    color = Color.White.copy(alpha = 0.62f)
                                )
                            )
                        }
                        SectionLabelStyle.RuleLine -> {
                            Text(
                                text = stringResource(R.string.settings_preview_trending_movies),
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                )
                            )
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                LivePreviewMiniPosterRow(
                    animatedWidth = animatedWidth,
                    animatedHeight = animatedHeight,
                    top10Style = top10Style
                )
                Spacer(modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Surface",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.sp,
                            color = SettingsV3Tokens.TextMuted
                        )
                    )
                    Text(
                        text = if (isAmoled) "AMOLED black" else "Obsidian slate",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Top 10",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.sp,
                            color = SettingsV3Tokens.TextMuted
                        )
                    )
                    Text(
                        text = top10Style.label,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePreviewMiniPosterRow(
    animatedWidth: Dp,
    animatedHeight: Dp,
    top10Style: Top10Style,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val rankAlphas = listOf(0.92f, 0.62f, 0.38f)
        val rankLabels = listOf("01", "02", "03")
        val density = LocalDensity.current

        for (i in 0 until 3) {
            Box(
                modifier = Modifier
                    .width(animatedWidth)
                    .height(animatedHeight)
                    .clip(SettingsV3Tokens.ControlShape)
                    .drawWithCache {
                        val posterGradient = Brush.linearGradient(
                            0.0f to Color.White.copy(alpha = 0.14f),
                            1.0f to Color.White.copy(alpha = 0.03f),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                        onDrawBehind { drawRect(brush = posterGradient) }
                    }
                    .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.ControlShape),
                contentAlignment = Alignment.BottomStart
            ) {
                if (top10Style == Top10Style.PosterTinted) {
                    val glowRadiusPx = with(density) { 34.dp.toPx() }
                    val glowCenterX = with(density) { 15.dp.toPx() }
                    val glowCenterYOffset = with(density) { 14.dp.toPx() }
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
                            fontSize = 17.sp,
                            lineHeight = 19.sp,
                            fontFeatureSettings = "tnum",
                            color = Color.White.copy(alpha = rankAlphas[i])
                        ),
                        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)
                    )
                } else {
                    val miniStrokePx = with(density) { 1.3.dp.toPx() }
                    val outlineBrush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.92f),
                        0.58f to Color(0xFFCBD5E1).copy(alpha = 0.54f),
                        1.0f to Color(0xFF8D99AE).copy(alpha = 0.28f)
                    )
                    Box(modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)) {
                        Text(
                            text = rankLabels[i],
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 19.sp,
                                lineHeight = 21.sp,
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
                                fontSize = 19.sp,
                                lineHeight = 21.sp,
                                fontFeatureSettings = "tnum",
                                color = Color(0xFF0A0C12)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsPresetWireframeCard(
    style: MediaDetailsLayoutStyle,
    selected: Boolean,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.HairlineStrong,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "presetBorder"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.72f,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "presetAlpha"
    )
    val shape = SettingsV3Tokens.ControlShape

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .graphicsLayer { alpha = cardAlpha }
            .pressable(scaleDown = 0.95f, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(shape)
                .background(SettingsV3Tokens.well(isAmoled))
                .border(if (selected) 1.4.dp else 1.dp, borderColor, shape)
                .padding(5.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val heroH = if (style == MediaDetailsLayoutStyle.KEY_ART_STAGE) 40.dp else 26.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroH)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
                            )
                        )
                ) {
                    if (style == MediaDetailsLayoutStyle.KEY_ART_STAGE) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                                .width(32.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                    }
                }

                when (style) {
                    MediaDetailsLayoutStyle.CLASSIC -> {
                        Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.78f)))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(2) { Box(Modifier.width(14.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f))) }
                        }
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.82f)))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            repeat(5) { Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.26f))) }
                        }
                    }
                    MediaDetailsLayoutStyle.MONOGRAPH -> {
                        Box(Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.92f)))
                        Box(Modifier.align(Alignment.CenterHorizontally).width(22.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.40f)))
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(SettingsV3Tokens.ActiveWhite))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            repeat(5) { Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.36f))) }
                        }
                    }
                    MediaDetailsLayoutStyle.POSTER_LEDGER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(14.dp).height(21.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.32f)))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.width(28.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.78f)))
                                Box(Modifier.width(18.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.32f)))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.80f)))
                            Box(Modifier.size(width = 11.dp, height = 7.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.22f)))
                        }
                    }
                    MediaDetailsLayoutStyle.SCREENING_ROOM -> {
                        Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.78f)))
                        Box(Modifier.fillMaxWidth(0.92f).height(2.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)))
                        Box(Modifier.fillMaxWidth(0.68f).height(2.5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f)))
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.80f)))
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)))
                        }
                    }
                    MediaDetailsLayoutStyle.KEY_ART_STAGE -> {
                        Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.82f)))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            repeat(3) {
                                Box(Modifier.width(10.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.50f)))
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = style.label,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 10.5.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = if (selected) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.IconTint
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EpisodeLayoutWireframeCard(
    style: EpisodeLayoutStyle,
    selected: Boolean,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.HairlineStrong,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "epCardBorder"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.72f,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "epCardAlpha"
    )
    val shape = SettingsV3Tokens.SearchShape

    Column(
        modifier = modifier
            .graphicsLayer { alpha = cardAlpha }
            .clip(shape)
            .background(SettingsV3Tokens.well(isAmoled))
            .border(if (selected) 1.4.dp else 1.dp, borderColor, shape)
            .pressable(scaleDown = 0.96f, role = Role.RadioButton, onClick = onClick)
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(32.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.72f)))
            if (style == EpisodeLayoutStyle.HORIZONTAL) {
                Box(Modifier.width(20.dp).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)))
            }
        }

        if (style == EpisodeLayoutStyle.HORIZONTAL) {
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                repeat(2) { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White.copy(alpha = if (idx == 0) 0.20f else 0.12f))
                    ) {
                        if (idx == 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth(0.58f)
                                    .height(2.dp)
                                    .background(SettingsV3Tokens.ActiveWhite)
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                repeat(3) { idx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 22.dp, height = 9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = if (idx == 0) 0.20f else 0.12f))
                        )
                        Box(
                            modifier = Modifier
                                .width(if (idx == 0) 44.dp else 36.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (idx == 0) 0.48f else 0.28f))
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(
                if (style == EpisodeLayoutStyle.HORIZONTAL) {
                    R.string.details_episodes_layout_horizontal
                } else {
                    R.string.details_episodes_layout_vertical
                }
            ),
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = if (selected) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.IconTint
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
