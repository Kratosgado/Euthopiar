package com.euthopiar.ui.settings.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.data.update.AppUpdateConfig
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import com.euthopiar.ui.theme.tabularNumbers

/**
 * System Category V3 — About.
 *
 * - Hero brand slab with E monogram tile, tagline, and "v<version> · Build 2026.12".
 * - Project & support slab with Support Euthopiar, Supporters wall, GitHub repository
 *   (removed duplicate Help & feedback and App updates rows that already sit beside About).
 * - Legal & privacy slab with honest opt-out crash log disclosure.
 * - Quiet Build stack key-value rows (zero chevrons, zero pills).
 */
@Composable
fun AboutSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") onNavigateToUpdates: (() -> Unit)? = null,
    onNavigateToSupporters: (() -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") onNavigateToHelpFeedback: (() -> Unit)? = null,
    onOpenLicenses: (() -> Unit)? = null,
    onOpenSupport: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val versionTag = remember(context) {
        try {
            val name = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
            "v$name"
        } catch (_: Exception) {
            "v1.0.0"
        }
    }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {}
    }

    SettingsScaffold(
        title = "About",
        onBack = onBack,
        modifier = modifier
    ) { _ ->
        Spacer(modifier = Modifier.height(4.dp))

        // Hero Brand Slab (3 clean lines)
        SettingsV3Slab(isAmoled = isAmoled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.spacing16),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SettingsV3Tokens.well(isAmoled))
                        .border(0.75.dp, SettingsV3Tokens.HairlineStrong, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "E",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 22.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Euthopiar",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Streaming, streamlined",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = SettingsV3Tokens.TextSecondary
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = "$versionTag · Build 2026.12",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = SettingsV3Tokens.TextMuted
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 1 · Project & support
        SettingsV3SectionLabel(title = "Project & support")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = "Support Euthopiar",
                onClick = { onOpenSupport?.invoke() }
            )
            if (onNavigateToSupporters != null) {
                SettingsV3Divider()
                SettingsV3NavRow(
                    title = "Supporters wall",
                    onClick = onNavigateToSupporters
                )
            }
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "GitHub repository",
                onClick = { openUrl(AppUpdateConfig.GITHUB_REPO_URL) }
            )
        }

        // 2 · Legal & privacy
        SettingsV3SectionLabel(title = "Legal & privacy")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = "Privacy architecture",
                onClick = { showPrivacyDialog = true }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "Open-source licenses",
                onClick = {
                    if (onOpenLicenses != null) onOpenLicenses()
                    else showLicensesDialog = true
                }
            )
        }

        // 3 · Build stack
        SettingsV3SectionLabel(title = "Build stack")
        SettingsV3Slab(isAmoled = isAmoled) {
            AboutKeyValueRow(label = "Media engine", value = "Media3 ExoPlayer 1.5")
            SettingsV3Divider()
            AboutKeyValueRow(label = "UI toolkit", value = "Jetpack Compose")
            SettingsV3Divider()
            AboutKeyValueRow(label = "Platforms", value = "Phone · Tablet · TV")
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))

        // Open-source licenses dialog (unified EuthopiarGlassDialog)
        if (showLicensesDialog) {
            EuthopiarGlassDialog(
                title = "Open-source licenses",
                message = "Third-party libraries and notices",
                confirmText = "Close",
                dismissText = "GitHub",
                itemPreview = {
                    AboutInfoListPreview(
                        items = listOf(
                            "Jetpack Compose & Material 3" to "Google LLC · Apache License 2.0",
                            "Media3 ExoPlayer 1.5" to "Google LLC · Apache License 2.0",
                            "Haze Glass Blur" to "Chris Banes · Apache License 2.0",
                            "Coil 3 Image Loader" to "Coil Contributors · Apache License 2.0",
                            "KotlinX Coroutines & Serialization" to "JetBrains s.r.o. · Apache License 2.0",
                            "OkHttp HTTP/3 Client" to "Square, Inc. · Apache License 2.0"
                        )
                    )
                },
                onConfirm = { showLicensesDialog = false },
                onDismiss = {
                    showLicensesDialog = false
                    openUrl("${AppUpdateConfig.GITHUB_REPO_URL}/blob/main/LICENSE")
                },
                onDismissRequest = { showLicensesDialog = false }
            )
        }

        // Honest Privacy architecture dialog (unified EuthopiarGlassDialog)
        if (showPrivacyDialog) {
            EuthopiarGlassDialog(
                title = "Privacy architecture",
                message = "Zero ads or analytics · local-first data",
                confirmText = "Got it",
                dismissText = "PRIVACY.md",
                itemPreview = {
                    AboutInfoListPreview(
                        items = listOf(
                            "Zero ads or analytics" to "No tracking SDKs or behavioral telemetry.",
                            "Anonymous crash logs (opt-out)" to "Toggle anytime inside Help & feedback.",
                            "Local-first database" to "History, bookmarks, playlists & preferences stay on device.",
                            "Direct encrypted auth" to "Trakt, Simkl & Debrid connect directly over HTTPS."
                        )
                    )
                },
                onConfirm = { showPrivacyDialog = false },
                onDismiss = {
                    showPrivacyDialog = false
                    openUrl("${AppUpdateConfig.GITHUB_REPO_URL}/blob/main/PRIVACY.md")
                },
                onDismissRequest = { showPrivacyDialog = false }
            )
        }
    }
}

@Composable
private fun AboutKeyValueRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsV3Tokens.RowMinHeight)
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 14.5.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 12.5.sp,
                color = SettingsV3Tokens.TextMuted
            ).tabularNumbers(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AboutInfoListPreview(
    items: List<Pair<String, String>>
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEachIndexed { index, (heading, desc) ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = heading,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = SettingsV3Tokens.TextPrimary
                    ).tabularNumbers()
                )
                Text(
                    text = desc,
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = SettingsV3Tokens.TextMuted
                    )
                )
            }
            if (index < items.lastIndex) {
                SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)
            }
        }
    }
}
