package com.euthopiar.ui.settings.pages

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.data.preferences.AppFontManager
import com.euthopiar.data.preferences.AppFontPreset
import com.euthopiar.data.preferences.AppTextScale
import com.euthopiar.data.preferences.CustomFontRecord
import com.euthopiar.data.preferences.CustomFontScope
import com.euthopiar.data.preferences.FontImportResult
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.preferences.TypographyPreferencesState
import com.euthopiar.ui.components.EuthopiarControlSurface
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSegmentOption
import com.euthopiar.ui.components.EuthopiarSegmentShape
import com.euthopiar.ui.components.EuthopiarSegmentSize
import com.euthopiar.ui.components.EuthopiarSegmentedControl
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3ResetPill
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppHeadingFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Option A V3.1 Typography Settings — quiet Live preview (sentence case),
 * 5 built-in fonts without uppercase pills, white-active segmented controls,
 * and calm monochrome .ttf/.otf import slab.
 */
@Composable
fun TypographySettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesRepository.getInstance(context) }

    val initial = remember(context) { AppFontManager.readSyncState(context) }
    val state by prefs.typographyState.collectAsState(initial = initial)

    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var fallbackAlertShown by remember { mutableStateOf(false) }

    fun updateState(next: TypographyPreferencesState) {
        scope.launch { prefs.setTypographyState(next) }
    }

    LaunchedEffect(state.selectedFontId, state.customFonts.size) {
        if (state.activeCustomFont != null && !fallbackAlertShown) {
            val fellBack = AppFontManager.resolveAndApplyTypography(context, state)
            if (fellBack) {
                fallbackAlertShown = true
                importError = "Saved custom font could not be loaded. Reverted safely to Device System."
                prefs.updateTypographyState { current ->
                    current.copy(selectedFontId = AppFontPreset.DEVICE_SYSTEM.id, useCondensedMetadata = false)
                }
            }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importError = null
        isImporting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                AppFontManager.importCustomFont(context, uri)
            }
            isImporting = false
            when (result) {
                is FontImportResult.Success -> {
                    val updatedList = listOf(result.record) + state.customFonts.filterNot { it.id == result.record.id }
                    updateState(
                        state.copy(
                            selectedFontId = result.record.id,
                            customFonts = updatedList
                        )
                    )
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                }
                is FontImportResult.Failure -> {
                    importError = result.message
                }
            }
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.settings_typography_title),
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        TypographyLiveStageCard(state = state, isAmoled = isAmoled)

        // ==================== SLAB 1: BUILT-IN LIBRARY ====================
        SettingsV3SectionLabel(title = "Built-in library")
        SettingsV3Slab(isAmoled = isAmoled) {
            AppFontPreset.entries.forEachIndexed { index, preset ->
                if (index > 0) SettingsV3Divider()
                FontLibraryRow(
                    title = preset.label,
                    description = "${preset.description} · ${preset.tag}",
                    previewFamily = preset.toFontFamily(),
                    selected = state.selectedFontId == preset.id,
                    onClick = {
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                        importError = null
                        updateState(
                            state.copy(
                                selectedFontId = preset.id,
                                useCondensedMetadata = preset.defaultUseOswald
                            )
                        )
                    }
                )
            }
        }

        // ==================== SLAB 2: PAIRING & SCALE ====================
        SettingsV3SectionLabel(title = "Pairing & scale")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Condensed metadata font",
                subtitle = "Oswald for ratings, badges & times",
                checked = state.useCondensedMetadata,
                onCheckedChange = { enabled ->
                    updateState(state.copy(useCondensedMetadata = enabled))
                }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Normalize phone scaling",
                subtitle = "Consistent sizing across devices",
                checked = state.displayNormalizeEnabled,
                onCheckedChange = { enabled ->
                    updateState(state.copy(displayNormalizeEnabled = enabled))
                }
            )

            SettingsV3Divider()

            TypographySegmentedRow(
                title = "App text size",
                subtitle = "Independent of Android defaults",
                options = AppTextScale.entries,
                selected = state.textScale,
                labelOf = { it.label },
                onSelect = { scale ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    updateState(state.copy(textScale = scale))
                }
            )

            SettingsV3Divider()

            TypographySegmentedRow(
                title = "Apply custom font to",
                subtitle = null,
                options = CustomFontScope.entries,
                selected = state.customFontScope,
                labelOf = { it.label },
                onSelect = { scopeOpt ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    updateState(state.copy(customFontScope = scopeOpt))
                }
            )
        }

        // ==================== SLAB 3: CUSTOM FONT FILE ====================
        SettingsV3SectionLabel(title = "Custom font file")
        SettingsV3Slab(isAmoled = isAmoled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(
                        scaleDown = 0.99f,
                        role = Role.Button,
                        onClick = {
                            if (!isImporting) {
                                fontPicker.launch(
                                    arrayOf(
                                        "font/ttf",
                                        "font/otf",
                                        "application/x-font-ttf",
                                        "application/x-font-opentype",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            }
                        }
                    )
                    .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(Color(0xFF1A1A20))
                            .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.ControlShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(
                                color = SettingsV3Tokens.ActiveWhite,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = null,
                                tint = SettingsV3Tokens.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isImporting) "Validating font file…" else "Import .ttf or .otf",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = SettingsV3Tokens.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Stored locally · 8 MB max",
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 11.sp,
                                color = SettingsV3Tokens.TextMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.ActiveWhite)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Choose",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = SettingsV3Tokens.DarkInk
                        )
                    )
                }
            }

            if (state.customFonts.isNotEmpty()) {
                state.customFonts.forEach { record ->
                    SettingsV3Divider()
                    SavedCustomFontRow(
                        record = record,
                        isActive = state.selectedFontId == record.id,
                        onActivate = {
                            importError = null
                            updateState(state.copy(selectedFontId = record.id))
                        },
                        onDelete = {
                            scope.launch {
                                val deleted = withContext(Dispatchers.IO) {
                                    AppFontManager.deleteCustomFontFile(context, record)
                                }
                                if (!deleted) {
                                    importError = "Could not remove this font file from storage. Please try again."
                                    return@launch
                                }
                                prefs.updateTypographyState { current ->
                                    val remaining = current.customFonts.filterNot { it.id == record.id }
                                    val wasActive = current.selectedFontId == record.id
                                    current.copy(
                                        selectedFontId = if (wasActive) AppFontPreset.DEVICE_SYSTEM.id else current.selectedFontId,
                                        useCondensedMetadata = if (wasActive) false else current.useCondensedMetadata,
                                        customFonts = remaining
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        if (!importError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SearchShape)
                    .background(EuthopiarColors.Error.copy(alpha = 0.12f))
                    .border(0.75.dp, EuthopiarColors.Error.copy(alpha = 0.28f), SettingsV3Tokens.SearchShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFFF8F88),
                    modifier = Modifier.size(16.dp).padding(top = 1.dp)
                )
                Text(
                    text = importError.orEmpty(),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFFFB0AA)
                    )
                )
            }
        }

        val activeCustom = state.activeCustomFont
        if (activeCustom != null && activeCustom.isSingleWeight) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SearchShape)
                    .background(EuthopiarColors.Warning.copy(alpha = 0.11f))
                    .border(0.75.dp, EuthopiarColors.Warning.copy(alpha = 0.26f), SettingsV3Tokens.SearchShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = Color(0xFFFFC96B),
                    modifier = Modifier.size(16.dp).padding(top = 1.dp)
                )
                Text(
                    text = "Single static weight detected. Variable TTF/OTF files render bold weights most cleanly.",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFFFDA95)
                    )
                )
            }
        }

        Text(
            text = "Missing files safely fall back to Device System.",
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.5.sp,
                color = SettingsV3Tokens.TextMuted
            ),
            modifier = Modifier.padding(start = Dimens.spacing16, top = 10.dp, end = Dimens.spacing16)
        )

        SettingsV3ResetPill(
            text = "Reset typography defaults",
            isAmoled = isAmoled,
            onClick = { showResetDialog = true }
        )

        if (showResetDialog) {
            EuthopiarGlassDialog(
                title = "Reset typography?",
                message = "Restores Device System font, phone scale normalization, and Standard text size. Imported font files stay saved until deleted.",
                confirmText = "Reset",
                dismissText = "Cancel",
                hazeState = hazeState,
                onConfirm = {
                    showResetDialog = false
                    importError = null
                    updateState(
                        TypographyPreferencesState(
                            selectedFontId = AppFontPreset.DEVICE_SYSTEM.id,
                            useCondensedMetadata = false,
                            textScale = AppTextScale.STANDARD,
                            customFontScope = CustomFontScope.WHOLE_APP,
                            customFonts = state.customFonts,
                            displayNormalizeEnabled = true
                        )
                    )
                },
                onDismiss = { showResetDialog = false }
            )
        }
    }
}

@Composable
private fun TypographyLiveStageCard(
    state: TypographyPreferencesState,
    isAmoled: Boolean,
) {
    val specimens = remember {
        listOf(
            Triple("The Last Meridian", "8.7", listOf(Color(0xFF473322), Color(0xFF15100C))),
            Triple("Dusk Ferry", "8.2", listOf(Color(0xFF233240), Color(0xFF0E1218))),
            Triple("Red Maple Keep", "9.1", listOf(Color(0xFF3E2225), Color(0xFF121014)))
        )
    }

    SettingsV3Slab(isAmoled = isAmoled) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.spacing16)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live preview",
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
                        text = state.activeSummaryLabel(),
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                specimens.forEach { (title, score, tones) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(Dimens.posterAspectRatio)
                                .clip(SettingsV3Tokens.ControlShape)
                                .background(Brush.verticalGradient(tones))
                                .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.ControlShape)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = title,
                                style = TextStyle(
                                    fontFamily = AppHeadingFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.5.sp,
                                    color = SettingsV3Tokens.TextPrimary,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                minLines = 2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(0.5.dp)
                                    .fillMaxHeight()
                                    .background(SettingsV3Tokens.Divider)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_imdb_logo_badge),
                                    contentDescription = "IMDb",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .height(7.5.dp)
                                        .aspectRatio(256f / 129f)
                                        .clip(RoundedCornerShape(1.5.dp))
                                )
                                Spacer(modifier = Modifier.height(1.5.dp))
                                Text(
                                    text = score,
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 9.5.sp,
                                        lineHeight = 10.sp,
                                        color = SettingsV3Tokens.TextSecondary,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.75.dp, color = SettingsV3Tokens.Divider)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "The Architecture of Silence",
                    style = TextStyle(
                        fontFamily = AppHeadingFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.5.sp,
                        letterSpacing = (-0.015).em,
                        color = SettingsV3Tokens.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("4K", "HDR").forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF1A1A20))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = tag,
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 9.5.sp,
                                    color = SettingsV3Tokens.TextSecondary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "An archivist reconstructs a lost wing from cassette logs, uncovering who erased the final floor.",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.IconTint
                )
            )
        }
    }
}

@Composable
private fun FontLibraryRow(
    title: String,
    description: String,
    previewFamily: FontFamily,
    selected: Boolean,
    onClick: () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val dotColor by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.ActiveWhite else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "fontRadioFill"
    )
    val ringColor by animateColorAsState(
        targetValue = if (selected) SettingsV3Tokens.ActiveWhite else Color.White.copy(alpha = 0.28f),
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "fontRadioRing"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = previewFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.5.sp,
                    color = if (selected) SettingsV3Tokens.TextSecondary else SettingsV3Tokens.TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(19.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.4.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.DarkInk)
                )
            }
        }
    }
}

@Composable
private fun <T> TypographySegmentedRow(
    title: String,
    subtitle: String?,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                color = SettingsV3Tokens.TextPrimary
            )
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.5.sp,
                    color = SettingsV3Tokens.TextMuted
                )
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        EuthopiarSegmentedControl(
            options = options.map { EuthopiarSegmentOption(value = it, label = labelOf(it)) },
            selectedValue = selected,
            onSelect = onSelect,
            shape = EuthopiarSegmentShape.ROUNDED,
            size = EuthopiarSegmentSize.REGULAR,
            equalWidth = true,
            surface = EuthopiarControlSurface.AMOLED,
            selectionRole = Role.RadioButton,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SavedCustomFontRow(
    record: CustomFontRecord,
    isActive: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = record.displayName,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = record.summaryLine,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.sp,
                    color = SettingsV3Tokens.TextMuted,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(if (isActive) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.ElevatedThumb)
                    .border(
                        1.dp,
                        if (isActive) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.HairlineStrong,
                        CircleShape
                    )
                    .pressable(scaleDown = 0.96f, role = Role.Button, onClick = onActivate)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isActive) "Active" else "Use",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (isActive) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary
                    )
                )
            }

            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Delete font",
                tint = SettingsV3Tokens.IconTint,
                modifier = Modifier
                    .size(18.dp)
                    .pressable(scaleDown = 0.92f, role = Role.Button, onClick = onDelete)
            )
        }
    }
}
