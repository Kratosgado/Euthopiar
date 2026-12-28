package com.euthopiar.ui.settings.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.euthopiar.data.preferences.AppLanguage
import com.euthopiar.ui.player.PlaybackLanguageOptions
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.tabularNumbers

enum class LanguagePickerKind {
    AUDIO,
    SUBTITLE,
    APP,
}

private data class LanguageChoiceRow(
    val code: String,
    val title: String,
    val subtitle: String,
    val badge: String? = null,
    val isDefault: Boolean = false,
)

/**
 * Full-screen searchable language picker replacing overflowing `PlaybackV3PickerDialog`
 * (26 audio / 27 subtitle options) and `AppLanguagePickerDialog` (9 options).
 * Strict Settings V3 tokens: `#000000`/`#0A0A0D` canvas, `#1C1C1E`/`12dp` slabs, crisp white check.
 */
@Composable
fun SettingsLanguagePickerPage(
    kind: LanguagePickerKind,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = LocalAmoledMode.current
    val haptic = LocalHapticFeedback.current
    var query by rememberSaveable { mutableStateOf("") }

    val pageTitle = when (kind) {
        LanguagePickerKind.AUDIO -> "Default audio language"
        LanguagePickerKind.SUBTITLE -> "Default subtitle language"
        LanguagePickerKind.APP -> "App language"
    }

    when (kind) {
        LanguagePickerKind.AUDIO -> {
            val vm: PlaybackSettingsViewModel = viewModel()
            val selected by vm.preferredAudioLanguage.collectAsState()
            val allRows = remember {
                PlaybackLanguageOptions.audioLanguages.map { (code, label) ->
                    LanguageChoiceRow(
                        code = code,
                        title = label,
                        subtitle = when (code) {
                            "auto" -> "Follow the stream or device default"
                            else -> "ISO code · $code"
                        },
                        isDefault = code == "auto",
                    )
                }
            }
            LanguagePickerBody(
                title = pageTitle,
                rows = allRows,
                selectedCode = selected,
                query = query,
                onQueryChange = { query = it },
                isAmoled = isAmoled,
                onBack = onBack,
                onPick = { code ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    vm.setPreferredAudioLanguage(code)
                    onBack()
                },
                modifier = modifier,
            )
        }

        LanguagePickerKind.SUBTITLE -> {
            val vm: PlaybackSettingsViewModel = viewModel()
            val selected by vm.preferredSubtitleLanguage.collectAsState()
            val allRows = remember {
                PlaybackLanguageOptions.subtitleLanguages.map { (code, label) ->
                    LanguageChoiceRow(
                        code = code,
                        title = label,
                        subtitle = when (code) {
                            "off" -> "Keep subtitles off unless turned on manually"
                            "auto" -> "Match device or audio language"
                            else -> "ISO code · $code"
                        },
                        isDefault = code == "off" || code == "auto",
                    )
                }
            }
            LanguagePickerBody(
                title = pageTitle,
                rows = allRows,
                selectedCode = selected,
                query = query,
                onQueryChange = { query = it },
                isAmoled = isAmoled,
                onBack = onBack,
                onPick = { code ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    vm.setPreferredSubtitleLanguage(code)
                    onBack()
                },
                modifier = modifier,
            )
        }

        LanguagePickerKind.APP -> {
            val vm: AppearanceSettingsViewModel = viewModel()
            val selectedTag by vm.appLanguageTag.collectAsState()
            val activeLang = AppLanguage.fromTag(selectedTag)
            val allRows = remember {
                AppLanguage.entries.map { lang ->
                    LanguageChoiceRow(
                        code = lang.tag,
                        title = if (lang == AppLanguage.SYSTEM) "System default" else lang.nativeName,
                        subtitle = if (lang == AppLanguage.SYSTEM) {
                            "Follow your Android system language"
                        } else {
                            lang.englishName
                        },
                        badge = if (lang.tag.equals("ar", ignoreCase = true)) "RTL" else null,
                        isDefault = lang == AppLanguage.SYSTEM,
                    )
                }
            }
            LanguagePickerBody(
                title = pageTitle,
                rows = allRows,
                selectedCode = activeLang.tag,
                query = query,
                onQueryChange = { query = it },
                isAmoled = isAmoled,
                onBack = onBack,
                onPick = { tag ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    vm.setAppLanguageTag(tag)
                    onBack()
                },
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun LanguagePickerBody(
    title: String,
    rows: List<LanguageChoiceRow>,
    selectedCode: String,
    query: String,
    onQueryChange: (String) -> Unit,
    isAmoled: Boolean,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cleanQuery = query.trim().lowercase()
    val filtered = remember(rows, cleanQuery) {
        if (cleanQuery.isEmpty()) rows
        else rows.filter {
            it.title.lowercase().contains(cleanQuery) ||
                it.subtitle.lowercase().contains(cleanQuery) ||
                it.code.lowercase().contains(cleanQuery)
        }
    }
    val defaultRows = remember(filtered, cleanQuery) {
        if (cleanQuery.isNotEmpty()) emptyList() else filtered.filter { it.isDefault }
    }
    val languageRows = remember(filtered, cleanQuery) {
        if (cleanQuery.isNotEmpty()) filtered else filtered.filterNot { it.isDefault }
    }

    SettingsScaffold(
        title = title,
        onBack = onBack,
        modifier = modifier,
    ) { _ ->
        // Search box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SettingsV3Tokens.slab(isAmoled))
                .border(1.dp, SettingsV3Tokens.Hairline, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = SettingsV3Tokens.TextMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search ${rows.size} options",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextMuted,
                        ).tabularNumbers(),
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 14.sp,
                        color = SettingsV3Tokens.TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search",
                    tint = SettingsV3Tokens.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") },
                )
            }
        }

        if (defaultRows.isNotEmpty()) {
            SettingsV3SectionLabel(title = "Default")
            SettingsV3Slab(isAmoled = isAmoled) {
                defaultRows.forEachIndexed { idx, row ->
                    if (idx > 0) SettingsV3Divider()
                    LanguageRowItem(
                        row = row,
                        selected = row.code == selectedCode,
                        onClick = { onPick(row.code) },
                    )
                }
            }
        }

        if (languageRows.isNotEmpty()) {
            SettingsV3SectionLabel(
                title = if (cleanQuery.isNotEmpty()) "Matches (${languageRows.size})" else "All languages",
            )
            SettingsV3Slab(isAmoled = isAmoled) {
                languageRows.forEachIndexed { idx, row ->
                    if (idx > 0) SettingsV3Divider()
                    LanguageRowItem(
                        row = row,
                        selected = row.code == selectedCode,
                        onClick = { onPick(row.code) },
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(Dimens.spacing20))
            SettingsV3Slab(isAmoled = isAmoled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing24),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No languages match \"$query\"",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 13.5.sp,
                            color = SettingsV3Tokens.TextSecondary,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))
    }
}

@Composable
private fun LanguageRowItem(
    row: LanguageChoiceRow,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 14.5.sp,
                    color = SettingsV3Tokens.TextPrimary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = row.subtitle,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 12.sp,
                    color = SettingsV3Tokens.TextSecondary,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (row.badge != null) {
            Text(
                text = row.badge,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    color = SettingsV3Tokens.TextSecondary,
                ),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(SettingsV3Tokens.ActiveWhite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = SettingsV3Tokens.DarkInk,
                    modifier = Modifier.size(13.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .border(1.25.dp, SettingsV3Tokens.ChevronTint, CircleShape),
            )
        }
    }
}
