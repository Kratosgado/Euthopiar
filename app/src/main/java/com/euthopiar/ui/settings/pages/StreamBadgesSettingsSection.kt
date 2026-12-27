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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import com.euthopiar.ui.settings.components.SettingsTokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.pressable
import kotlinx.coroutines.launch

/**
 * Quiet 1.9.7-styled Stream Badges section inside Appearance Settings.
 * Supports Xperience, FR-Badges, and Nuvio/Fusion `.json` URLs or GitHub repo links.
 * Compiles & pre-matches badges off the main thread immediately when changed.
 */
@Composable
fun StreamBadgesSettingsSection() {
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Stream badges",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = SettingsTokens.TextWhite96
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (activeRuleset.isEmpty) {
                        "Paste an Xperience, FR-Badges, or Fusion JSON URL"
                    } else {
                        "${activeRuleset.packSummaries.size} pack${if (activeRuleset.packSummaries.size == 1) "" else "s"} · ${activeRuleset.rules.size} active badges"
                    },
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsTokens.TextWhite54
                    )
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            EuthopiarSwitch(
                checked = enabled,
                onCheckedChange = { next ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    scope.launch { manager.setEnabled(next) }
                },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Add URL input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 42.dp)
                    .clip(ShapeS)
                    .background(Color.White.copy(alpha = 0.055f))
                    .border(EuthopiarGlassTokens.HairlineWidth, SettingsTokens.HairlineBorder, ShapeS)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (urlInput.isBlank()) {
                        Text(
                            text = "https://.../badges.json or GitHub repo",
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 12.5.sp,
                                color = SettingsTokens.TextWhite42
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
                            fontSize = 12.5.sp,
                            color = Color.White,
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitUrl(urlInput) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (urlInput.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear",
                        tint = SettingsTokens.TextWhite54,
                        modifier = Modifier
                            .size(18.dp)
                            .pressable(role = Role.Button, onClick = { urlInput = "" })
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = "Paste URL",
                        tint = SettingsTokens.TextWhite54,
                        modifier = Modifier
                            .size(18.dp)
                            .pressable(role = Role.Button, onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotBlank()) urlInput = pasted
                            })
                    )
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 42.dp)
                    .clip(ShapeS)
                    .background(if (urlInput.isNotBlank()) Color.White else Color.White.copy(alpha = 0.08f))
                    .pressable(
                        enabled = urlInput.isNotBlank() && !isLoading,
                        role = Role.Button,
                        onClickLabel = "Add badge pack",
                        onClick = { submitUrl(urlInput) },
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = if (urlInput.isNotBlank()) Color.Black else Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add",
                        tint = if (urlInput.isNotBlank()) Color(0xFF0A0B0E) else SettingsTokens.TextWhite54,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Quick-add public preset buttons when empty
        if (installedUrls.isEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetBadgeChip(
                    label = "+ FR-Badges (Default)",
                    enabled = !isLoading,
                    onClick = { submitUrl(StreamBadgeManager.PRESET_FR_BADGES_URL) },
                )
                PresetBadgeChip(
                    label = "+ FR-Badges (Frost)",
                    enabled = !isLoading,
                    onClick = { submitUrl(StreamBadgeManager.PRESET_FR_BADGES_FROST_URL) },
                )
            }
        }

        if (!lastError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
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
            Spacer(modifier = Modifier.height(12.dp))
            MatchedStreamBadgesFlow(
                badges = previewSampleBadges,
                badgeHeight = 19.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (installedUrls.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                installedUrls.forEach { url ->
                    val summary = activeRuleset.packSummaries.firstOrNull { it.url.equals(url, ignoreCase = true) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(EuthopiarGlassTokens.HairlineWidth, SettingsTokens.HairlineDivider, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = summary?.title ?: url.substringAfterLast('/').ifBlank { "Badge Pack" },
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = Color.White,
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
                                    color = SettingsTokens.TextWhite54,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh pack",
                            tint = SettingsTokens.TextWhite54,
                            modifier = Modifier
                                .size(20.dp)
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
                        Spacer(modifier = Modifier.width(12.dp))
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Remove pack",
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier
                                .size(20.dp)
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

@Composable
private fun PresetBadgeChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(EuthopiarGlassTokens.HairlineWidth, SettingsTokens.HairlineBorder, RoundedCornerShape(999.dp))
            .pressable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                color = SettingsTokens.TextWhite82,
            ),
            maxLines = 1,
        )
    }
}
