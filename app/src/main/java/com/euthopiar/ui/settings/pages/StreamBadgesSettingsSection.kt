package com.euthopiar.ui.settings.pages

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.streams.StreamBadgeEngine
import com.euthopiar.data.badges.StreamBadgeManager
import com.euthopiar.ui.badges.MatchedStreamBadgesFlow
import com.euthopiar.ui.components.EuthopiarSwitch
import com.euthopiar.ui.components.EuthopiarSwitchSize
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3DrawerHeaderRow
import com.euthopiar.ui.settings.components.SettingsV3DrawerWell
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.pressable
import kotlinx.coroutines.launch

/**
 * Minimal Option A V3.1 Stream Badges inline drawer inside Home & catalog.
 * Collapsed by default until tapped or enabled so the page stays calm.
 */
@Composable
fun StreamBadgesSettingsSection(
    isAmoled: Boolean = LocalAmoledMode.current,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { StreamBadgeManager.getInstance(context) }

    val enabled by manager.isEnabled.collectAsState()
    val installedUrls by manager.installedUrls.collectAsState()
    val activeRuleset by manager.activeRuleset.collectAsState()
    val isLoading by manager.isLoading.collectAsState()
    val lastError by manager.lastError.collectAsState()

    var expanded by rememberSaveable { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    val submitUrl: (String) -> Unit = { raw ->
        val clean = raw.trim()
        if (clean.isNotBlank() && !isLoading) {
            scope.launch {
                val res = manager.addOrUpdatePack(clean)
                res.fold(
                    onSuccess = { msg ->
                        urlInput = ""
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                    onFailure = { err ->
                        Toast.makeText(context, err.message ?: "Failed to load badge pack", Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }

    val previewSampleBadges = remember(activeRuleset.version) {
        if (activeRuleset.isEmpty) {
            emptyList()
        } else {
            StreamBadgeEngine.matchText(
                "Sample 2160p 4K UHD Remux BluRay Dolby Vision HDR10+ TrueHD Atmos 7.1 HEVC x265 IMAX Enhanced Crunchyroll",
                activeRuleset,
                maxBadges = 6,
            )
        }
    }

    val statusSubtitle = when {
        activeRuleset.isEmpty && !enabled -> "Off · Tap to add pack"
        activeRuleset.isEmpty -> "No packs added"
        else -> {
            val packCount = activeRuleset.packSummaries.size
            "$packCount pack${if (packCount == 1) "" else "s"} · ${activeRuleset.rules.size} active badges"
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsV3DrawerHeaderRow(
            title = "Stream badges",
            subtitle = statusSubtitle,
            expanded = expanded,
            onToggleExpand = {
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                expanded = !expanded
            },
            trailingControl = {
                EuthopiarSwitch(
                    checked = enabled,
                    onCheckedChange = { next ->
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                        scope.launch { manager.setEnabled(next) }
                        if (next && activeRuleset.isEmpty) expanded = true
                    },
                    size = EuthopiarSwitchSize.STANDARD
                )
            }
        )

        SettingsV3DrawerWell(
            isAmoled = isAmoled,
            expanded = expanded
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Minimal URL input + Add button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(SettingsV3Tokens.ControlFill)
                            .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.ControlShape)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (urlInput.isBlank()) {
                                Text(
                                    text = "Badge pack URL or GitHub repo",
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 12.sp,
                                        color = SettingsV3Tokens.TextMuted
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 12.sp,
                                    color = SettingsV3Tokens.TextPrimary,
                                ),
                                cursorBrush = SolidColor(SettingsV3Tokens.ActiveWhite),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Uri,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitUrl(urlInput) }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        if (urlInput.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear",
                                tint = SettingsV3Tokens.IconTint,
                                modifier = Modifier
                                    .size(16.dp)
                                    .pressable(role = Role.Button, onClick = { urlInput = "" })
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = "Paste URL",
                                tint = SettingsV3Tokens.IconTint,
                                modifier = Modifier
                                    .size(16.dp)
                                    .pressable(role = Role.Button, onClick = {
                                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotBlank()) urlInput = pasted
                                    })
                            )
                        }
                    }

                    val hasInput = urlInput.isNotBlank()
                    Box(
                        modifier = Modifier
                            .size(width = 42.dp, height = 40.dp)
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(if (hasInput) SettingsV3Tokens.ActiveWhite else Color(0xFF1C1C22))
                            .border(
                                1.dp,
                                if (hasInput) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.Hairline,
                                SettingsV3Tokens.ControlShape
                            )
                            .pressable(
                                enabled = hasInput && !isLoading,
                                role = Role.Button,
                                onClickLabel = "Add badge pack",
                                onClick = { submitUrl(urlInput) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = if (hasInput) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(15.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Add",
                                tint = if (hasInput) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Minimal quick-add preset capsules
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MinimalPresetBadgeChip(
                        label = "FR-Badges",
                        enabled = !isLoading,
                        onClick = { submitUrl(StreamBadgeManager.PRESET_FR_BADGES_URL) },
                    )
                    MinimalPresetBadgeChip(
                        label = "FR-Badges Frost",
                        enabled = !isLoading,
                        onClick = { submitUrl(StreamBadgeManager.PRESET_FR_BADGES_FROST_URL) },
                    )
                }

                if (!lastError.isNullOrBlank()) {
                    Text(
                        text = lastError.orEmpty(),
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = Color(0xFFFF7A85),
                        ),
                    )
                }

                if (previewSampleBadges.isNotEmpty() && enabled) {
                    MatchedStreamBadgesFlow(
                        badges = previewSampleBadges,
                        badgeHeight = 19.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (installedUrls.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        installedUrls.forEachIndexed { index, url ->
                            SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)
                            val summary = activeRuleset.packSummaries.firstOrNull { it.url.equals(url, ignoreCase = true) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (index == 0) 10.dp else 8.dp, bottom = if (index == installedUrls.lastIndex) 0.dp else 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = summary?.title ?: url.substringAfterLast('/').ifBlank { "Badge Pack" },
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = SettingsV3Tokens.TextPrimary,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (summary != null) {
                                            "${summary.enabledRuleCount} badges · ${summary.imageBadgeCount} images"
                                        } else {
                                            url
                                        },
                                        style = TextStyle(
                                            fontFamily = AppSmallFontFamily,
                                            fontSize = 11.sp,
                                            color = SettingsV3Tokens.TextMuted,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh pack",
                                    tint = SettingsV3Tokens.IconTint,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .pressable(enabled = !isLoading, role = Role.Button, onClick = {
                                            scope.launch {
                                                val res = manager.refreshAllPacks()
                                                Toast.makeText(
                                                    context,
                                                    res.getOrElse { it.message ?: "Refresh failed" },
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        })
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove pack",
                                    tint = SettingsV3Tokens.IconTint,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .pressable(role = Role.Button, onClick = {
                                            scope.launch { manager.removePack(url) }
                                        })
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalPresetBadgeChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(SettingsV3Tokens.ControlFill)
            .border(1.dp, SettingsV3Tokens.Hairline, CircleShape)
            .pressable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            tint = SettingsV3Tokens.IconTint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = SettingsV3Tokens.TextPrimary,
            ),
            maxLines = 1,
        )
    }
}
