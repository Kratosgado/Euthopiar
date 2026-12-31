package com.euthopiar.ui.settings.plugins

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.model.PluginManifest
import com.euthopiar.ui.components.AppBottomSheet
import com.euthopiar.ui.settings.PluginManagerViewModel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.tabularNumbers

/**
 * Screen 3: Provider Detail Bottom Sheet.
 * Uses shared [AppBottomSheet] and calm monochrome Settings V3 tokens (#1C1C1E slabs, #121214 wells, 12dp radius).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderDetailSheet(
    plugin: PluginManifest,
    isInstalled: Boolean,
    isInstalling: Boolean,
    isTesting: Boolean,
    health: PluginManagerViewModel.PluginHealth?,
    onTest: () -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    var isDescriptionExpanded by remember { mutableStateOf(false) }
    var showUninstallConfirm by remember { mutableStateOf(false) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals {
            com.euthopiar.ui.settings.components.SettingsScaffold(
                title = plugin.name,
                onBack = onDismiss
            ) { _ ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.spacing4, bottom = Dimens.spacing24),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                ) {
                    // Header: 52dp V3 tile (#1C1C1E, 12dp), Name 24sp medium, Meta line
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(SettingsV3Tokens.SlabShape)
                            .background(SettingsV3Tokens.slab(isAmoled))
                            .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = SettingsV3Tokens.IconTint,
                            modifier = Modifier.size(Dimens.iconL)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                    ) {
                        Text(
                            text = plugin.name,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                color = SettingsV3Tokens.TextPrimary,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val versionLabel = "v${plugin.versionName.ifBlank { plugin.version.toString() }}"
                        val authorStr = if (plugin.author.isNotBlank()) " · ${plugin.author}" else ""
                        Text(
                            text = "$versionLabel$authorStr",
                            style = AppGlassTypography.caption.tabularNumbers().copy(
                                color = SettingsV3Tokens.TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Description (Clamped to 6 lines with More/Less expander)
                if (plugin.description.isNotBlank()) {
                    Column(
                        modifier = Modifier.animateContentSize(
                            animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 400f)
                        ),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                    ) {
                        Text(
                            text = plugin.description,
                            style = AppGlassTypography.body.copy(color = SettingsV3Tokens.TextSecondary),
                            maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 6,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (plugin.description.length > 200) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .pluginsPressable(scaleDown = 0.98f) {
                                        isDescriptionExpanded = !isDescriptionExpanded
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = if (isDescriptionExpanded) "Show less" else "More",
                                    style = AppTypography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SettingsV3Tokens.TextPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                // Supports Section
                if (plugin.supportedTypes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                        Text(
                            text = "Supports",
                            style = AppGlassTypography.sectionLabel.copy(color = SettingsV3Tokens.TextSecondary)
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            plugin.supportedTypes.forEach { type ->
                                Box(
                                    modifier = Modifier
                                        .height(28.dp)
                                        .clip(SettingsV3Tokens.ControlShape)
                                        .background(SettingsV3Tokens.well(isAmoled))
                                        .border(
                                            1.dp,
                                            SettingsV3Tokens.Hairline,
                                            SettingsV3Tokens.ControlShape
                                        )
                                        .padding(horizontal = Dimens.spacing12),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = type,
                                        style = AppTypography.labelMedium.copy(color = SettingsV3Tokens.TextPrimary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Provider Health Latency Probe Slab (#1C1C1E, 12dp)
                SettingsV3Slab(isAmoled = isAmoled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = Dimens.spacing12),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                tint = SettingsV3Tokens.IconTint,
                                modifier = Modifier.size(Dimens.iconM)
                            )

                            if (health != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    if (health.isWorking) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = SettingsV3Tokens.IconTint,
                                            modifier = Modifier.size(Dimens.iconS)
                                        )
                                        Text(
                                            text = health.message,
                                            style = AppTypography.bodySmall.tabularNumbers().copy(
                                                fontWeight = FontWeight.Normal,
                                                color = SettingsV3Tokens.TextPrimary
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = SettingsV3Tokens.TextSecondary,
                                            modifier = Modifier.size(Dimens.iconS)
                                        )
                                        Text(
                                            text = "Not responding",
                                            style = AppTypography.bodySmall.copy(
                                                fontWeight = FontWeight.Normal,
                                                color = SettingsV3Tokens.TextSecondary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Diagnostic probe",
                                    style = AppTypography.bodySmall.copy(
                                        fontWeight = FontWeight.Normal,
                                        color = SettingsV3Tokens.TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Test / Retest Button (48dp touch wrapper)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .pluginsPressable(enabled = !isTesting, scaleDown = 0.98f) {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    onTest()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(CircleShape)
                                    .background(SettingsV3Tokens.well(isAmoled))
                                    .border(
                                        1.dp,
                                        SettingsV3Tokens.HairlineStrong,
                                        CircleShape
                                    )
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(Dimens.iconXS),
                                        strokeWidth = 2.dp,
                                        color = SettingsV3Tokens.IconTint
                                    )
                                } else {
                                    Text(
                                        text = if (health != null) "Retest" else "Test",
                                        style = AppTypography.labelMedium.copy(color = SettingsV3Tokens.TextPrimary),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.spacing4))
            }

            // Pinned Bottom Action Button
            Crossfade(
                targetState = isInstalled,
                animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint),
                label = "providerActionCrossfade",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing12)
            ) { installed ->
                if (installed) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(CircleShape)
                            .background(SettingsV3Tokens.slab(isAmoled))
                            .border(
                                1.dp,
                                SettingsV3Tokens.HairlineStrong,
                                CircleShape
                            )
                            .pluginsPressable(scaleDown = 0.98f, onClick = { showUninstallConfirm = true }),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = SettingsV3Tokens.IconTint,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Text(
                                text = "Uninstall provider",
                                style = AppGlassTypography.secondaryButton.copy(color = SettingsV3Tokens.TextPrimary),
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(CircleShape)
                            .background(SettingsV3Tokens.ActiveWhite)
                            .pluginsPressable(enabled = !isInstalling, scaleDown = 0.98f, onClick = onInstall),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isInstalling) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dimens.iconS),
                                    strokeWidth = 2.dp,
                                    color = SettingsV3Tokens.DarkInk
                                )
                                Text(
                                    text = "Installing...",
                                    style = AppGlassTypography.primaryButton.copy(color = SettingsV3Tokens.DarkInk),
                                    maxLines = 1
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = SettingsV3Tokens.DarkInk,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                                Text(
                                    text = "Install provider",
                                    style = AppGlassTypography.primaryButton.copy(color = SettingsV3Tokens.DarkInk),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showUninstallConfirm) {
        PluginsSharedGlassDialog(
            title = "Uninstall ${plugin.name}?",
            message = "This provider will be removed from your stream aggregator and will no longer query for links.",
            confirmText = "Uninstall",
            dismissText = "Cancel",
            isDestructive = true,
            onConfirm = {
                showUninstallConfirm = false
                onUninstall()
            },
            onDismiss = { showUninstallConfirm = false },
            itemPreview = {
                PluginsConfirmItemPreview(
                    icon = Icons.Outlined.Extension,
                    title = plugin.name,
                    subtitle = "v${plugin.versionName.ifBlank { plugin.version.toString() }}"
                )
            }
        )
    }
}

