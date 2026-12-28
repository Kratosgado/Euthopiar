package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers

private data class CatalogRegionGroup(
    val title: String,
    val presets: List<ContentRegionPreset>
)

private val CatalogRegionGroups = listOf(
    CatalogRegionGroup(
        title = "Worldwide",
        presets = listOf(ContentRegionPreset.GLOBAL)
    ),
    CatalogRegionGroup(
        title = "India",
        presets = listOf(
            ContentRegionPreset.INDIA_ALL,
            ContentRegionPreset.NORTH_INDIA_HINDI,
            ContentRegionPreset.SOUTH_INDIA_ALL,
            ContentRegionPreset.SOUTH_INDIA_TELUGU,
            ContentRegionPreset.SOUTH_INDIA_TAMIL,
            ContentRegionPreset.SOUTH_INDIA_MALAYALAM,
            ContentRegionPreset.SOUTH_INDIA_KANNADA
        )
    ),
    CatalogRegionGroup(
        title = "East & Southeast Asia",
        presets = listOf(
            ContentRegionPreset.SOUTH_KOREA,
            ContentRegionPreset.JAPAN,
            ContentRegionPreset.CHINESE,
            ContentRegionPreset.THAILAND,
            ContentRegionPreset.INDONESIA
        )
    ),
    CatalogRegionGroup(
        title = "Americas & Middle East",
        presets = listOf(
            ContentRegionPreset.UNITED_STATES,
            ContentRegionPreset.SPANISH_LATAM,
            ContentRegionPreset.BRAZIL,
            ContentRegionPreset.ARABIC_MENA
        )
    ),
    CatalogRegionGroup(
        title = "Europe & Turkey",
        presets = listOf(
            ContentRegionPreset.UNITED_KINGDOM,
            ContentRegionPreset.SPAIN,
            ContentRegionPreset.FRANCE,
            ContentRegionPreset.GERMANY,
            ContentRegionPreset.ITALY,
            ContentRegionPreset.NORDIC,
            ContentRegionPreset.TURKEY
        )
    )
)

/**
 * Option A V3.1 Catalog Regions subpage — grouped 20dp tonal slabs, solid white removable blend pills,
 * 44dp search bar, 28dp code rail, and crisp white check circles.
 */
@Composable
fun CatalogRegionsSettingsPage(
    onBack: () -> Unit,
    viewModel: AppearanceSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val selectedPresets by viewModel.contentRegionPresets.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    val atMax = selectedPresets.size >= ContentRegionPreset.MAX_SELECTED_REGIONS
    val isCustomized = selectedPresets != listOf(ContentRegionPreset.GLOBAL)
    val trimmedQuery = searchQuery.trim()

    val filteredPresets = remember(trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            val q = trimmedQuery.lowercase()
            ContentRegionPreset.entries.filter { preset ->
                preset.displayName.lowercase().contains(q) ||
                    preset.cleanName.lowercase().contains(q) ||
                    preset.subtitle.lowercase().contains(q) ||
                    preset.countryGroup.lowercase().contains(q) ||
                    ContentRegionPreset.shortCode(preset).lowercase().contains(q)
            }
        }
    }

    SettingsScaffold(
        title = "Catalog regions",
        onBack = onBack,
        modifier = modifier
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Blend up to ${ContentRegionPreset.MAX_SELECTED_REGIONS} regions on Home",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 12.5.sp,
                    color = SettingsV3Tokens.IconTint
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            )
            Text(
                text = "${selectedPresets.size}/${ContentRegionPreset.MAX_SELECTED_REGIONS}",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = if (atMax) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.TextPrimary
                ).tabularNumbers()
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active blend strip (solid white removable capsules)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro, easing = Motion.EaseOutQuint)
                )
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            selectedPresets.forEach { preset ->
                val canRemove = selectedPresets.size > 1
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.ActiveWhite)
                        .then(
                            if (canRemove) {
                                Modifier.pressable(
                                    scaleDown = 0.96f,
                                    role = Role.Button,
                                    onClickLabel = "Remove ${preset.cleanName}",
                                    onClick = {
                                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                        viewModel.toggleContentRegionPreset(preset)
                                    }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.cleanName,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = SettingsV3Tokens.DarkInk
                        ),
                        maxLines = 1
                    )
                    if (canRemove) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove ${preset.cleanName}",
                            tint = SettingsV3Tokens.DarkInk,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isCustomized,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationMicro)),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationMicro))
            ) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .pressable(
                            scaleDown = 0.96f,
                            role = Role.Button,
                            onClickLabel = "Reset to Global",
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                                viewModel.setContentRegionPresets(listOf(ContentRegionPreset.GLOBAL))
                            }
                        )
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = SettingsV3Tokens.IconTint
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(SettingsV3Tokens.SearchShape)
                .background(SettingsV3Tokens.slab(isAmoled))
                .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SearchShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = SettingsV3Tokens.IconTint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Search countries or languages",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    cursorBrush = SolidColor(SettingsV3Tokens.ActiveWhite),
                    textStyle = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = SettingsV3Tokens.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .pressable(
                            scaleDown = 0.94f,
                            role = Role.Button,
                            onClickLabel = "Clear search",
                            onClick = { searchQuery = "" }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = SettingsV3Tokens.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (trimmedQuery.isNotEmpty()) {
            if (filteredPresets.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No regions match \"$trimmedQuery\"",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(SettingsV3Tokens.slab(isAmoled))
                            .border(1.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                            .pressable(scaleDown = 0.96f, role = Role.Button, onClick = { searchQuery = "" })
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Clear filter",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = SettingsV3Tokens.TextPrimary
                            )
                        )
                    }
                }
            } else {
                SettingsV3SectionLabel(title = "Matches (${filteredPresets.size})", topSpacing = 20.dp)
                SettingsV3Slab(isAmoled = isAmoled) {
                    filteredPresets.forEachIndexed { index, preset ->
                        if (index > 0) SettingsV3Divider(startIndent = SettingsV3Tokens.DividerIndentWithIcon)
                        CatalogRegionRow(
                            preset = preset,
                            isSelected = preset in selectedPresets,
                            atMax = atMax,
                            reduceMotion = reduceMotion,
                            onToggle = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                viewModel.toggleContentRegionPreset(preset)
                            }
                        )
                    }
                }
            }
        } else {
            CatalogRegionGroups.forEachIndexed { groupIdx, group ->
                SettingsV3SectionLabel(
                    title = group.title,
                    topSpacing = if (groupIdx == 0) 20.dp else SettingsV3Tokens.SectionTopGap
                )
                SettingsV3Slab(isAmoled = isAmoled) {
                    group.presets.forEachIndexed { index, preset ->
                        if (index > 0) SettingsV3Divider(startIndent = SettingsV3Tokens.DividerIndentWithIcon)
                        CatalogRegionRow(
                            preset = preset,
                            isSelected = preset in selectedPresets,
                            atMax = atMax,
                            reduceMotion = reduceMotion,
                            onToggle = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                viewModel.toggleContentRegionPreset(preset)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogRegionRow(
    preset: ContentRegionPreset,
    isSelected: Boolean,
    atMax: Boolean,
    reduceMotion: Boolean,
    onToggle: () -> Unit
) {
    val isDisabled = atMax && !isSelected
    val checkBg by animateColorAsState(
        targetValue = if (isSelected) SettingsV3Tokens.ActiveWhite else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro, easing = Motion.EaseOutQuint),
        label = "regionCheckBg_${preset.id}"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (isSelected) SettingsV3Tokens.ActiveWhite else Color.White.copy(alpha = 0.28f),
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro, easing = Motion.EaseOutQuint),
        label = "regionCheckBorder_${preset.id}"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .alpha(if (isDisabled) 0.38f else 1f)
            .then(
                if (!isDisabled) {
                    Modifier.pressable(
                        scaleDown = 0.99f,
                        role = Role.Checkbox,
                        onClickLabel = preset.displayName,
                        onClick = onToggle
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = ContentRegionPreset.shortCode(preset),
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                color = if (isSelected) SettingsV3Tokens.TextPrimary else SettingsV3Tokens.TextMuted
            ).tabularNumbers(),
            modifier = Modifier.width(26.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preset.displayName,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = preset.subtitle,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = if (isSelected) SettingsV3Tokens.TextSecondary else SettingsV3Tokens.TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(checkBg)
                .border(
                    width = if (isSelected) 0.dp else 1.dp,
                    color = checkBorder,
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
}
