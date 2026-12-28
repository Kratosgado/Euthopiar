package com.euthopiar.ui.settings.pages

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdateAlt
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.update.AppUpdateConfig
import com.euthopiar.data.update.AppUpdateManager
import com.euthopiar.data.update.ReleaseInfo
import com.euthopiar.data.update.UpdateCheckState
import com.euthopiar.ui.components.UpdateInfoDialog
import com.euthopiar.ui.settings.components.PlaybackV3SegmentedRow
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * System Category V3 — App updates.
 *
 * - Deduped Hero Status slab (single version/channel/checked line, full-width white CTA).
 * - Preferences slab with Automatic checks toggle and Stable / Pre-release white segment.
 * - Release details slab with 2 clean rows (no duplicate release/APK/changelog links).
 * - Setup walkthrough moved to Help & feedback.
 */
@Composable
fun UpdateSettingsPage(
    onBack: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNavigateHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    val updateManager = remember(context) { AppUpdateManager.getInstance(context) }
    val updateState by updateManager.updateState.collectAsState()
    val downloadState by updateManager.downloadState.collectAsState()

    val preferencesRepository = remember(context) { PreferencesRepository.getInstance(context) }
    val autoCheckUpdates by preferencesRepository.autoCheckUpdates.collectAsState(initial = true)
    val includePrereleases by preferencesRepository.includePrereleases.collectAsState(initial = false)
    val lastUpdateCheckTimestamp by preferencesRepository.lastUpdateCheckTimestamp.collectAsState(initial = 0L)

    val currentVersion = remember(context) { updateManager.getCurrentVersionName() }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var activeDialogRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    val isChecking = updateState is UpdateCheckState.Checking
    val formattedLastCheckTime = remember(lastUpdateCheckTimestamp) {
        if (lastUpdateCheckTimestamp <= 0L) {
            "Never"
        } else {
            try {
                SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(lastUpdateCheckTimestamp))
            } catch (_: Exception) {
                "Recent"
            }
        }
    }

    val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
    val upToDateRelease = (updateState as? UpdateCheckState.UpToDate)?.latestRelease
    val displayRelease = availableRelease ?: upToDateRelease
    val dialogRelease = activeDialogRelease ?: availableRelease ?: upToDateRelease

    val channelOptions = remember { listOf(false, true) }

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    SettingsScaffold(
        title = "App updates",
        onBack = onBack,
        modifier = modifier,
        overlay = { _ ->
            if (showUpdateDialog && dialogRelease != null) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showUpdateDialog = false },
                    properties = androidx.compose.ui.window.DialogProperties(
                        usePlatformDefaultWidth = false,
                        decorFitsSystemWindows = false
                    )
                ) {
                    com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals {
                        SettingsScaffold(
                            title = "Release notes",
                            onBack = { showUpdateDialog = false }
                        ) { _ ->
                            Spacer(modifier = Modifier.height(4.dp))
                            SettingsV3Slab(isAmoled = isAmoled) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Dimens.spacing16),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Euthopiar v${dialogRelease.versionName}",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 18.sp,
                                                color = SettingsV3Tokens.TextPrimary
                                            ).tabularNumbers()
                                        )
                                        val sizeMb = if (dialogRelease.apkSizeBytes > 0L) {
                                            " · %.1f MB".format(Locale.US, dialogRelease.apkSizeBytes / 1048576f)
                                        } else ""
                                        Text(
                                            text = "Installed v$currentVersion$sizeMb",
                                            style = TextStyle(
                                                fontFamily = AppSmallFontFamily,
                                                fontSize = 12.sp,
                                                color = SettingsV3Tokens.TextMuted
                                            ).tabularNumbers()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.10f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (dialogRelease.isPrerelease) "Pre-release" else "Stable",
                                            style = TextStyle(
                                                fontFamily = AppSmallFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 11.sp,
                                                color = SettingsV3Tokens.TextPrimary
                                            )
                                        )
                                    }
                                }
                            }
                            SettingsV3SectionLabel(title = "What's new")
                            SettingsV3Slab(isAmoled = isAmoled) {
                                Text(
                                    text = dialogRelease.changelog.ifBlank { dialogRelease.releaseTitle }.trim(),
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 13.5.sp,
                                        lineHeight = 20.sp,
                                        color = SettingsV3Tokens.TextSecondary
                                    ),
                                    modifier = Modifier.padding(Dimens.spacing16)
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing16))
                            when (val dl = downloadState) {
                                is com.euthopiar.data.update.ApkDownloadState.Downloading -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(Dimens.buttonHeight)
                                            .clip(CircleShape)
                                            .background(SettingsV3Tokens.slab(isAmoled)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Downloading ${(dl.progressFraction * 100).toInt()}%",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 14.sp,
                                                color = SettingsV3Tokens.TextPrimary
                                            ).tabularNumbers()
                                        )
                                    }
                                }
                                is com.euthopiar.data.update.ApkDownloadState.ReadyToInstall -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(Dimens.buttonHeight)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .pressable(scaleDown = 0.97f, role = Role.Button) {
                                                updateManager.triggerInstallApk(dl.apkFile, dialogRelease.apkDownloadUrl ?: dialogRelease.htmlUrl)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Install update",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = Color(0xFF0A0A0D)
                                            )
                                        )
                                    }
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(Dimens.buttonHeight)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .pressable(scaleDown = 0.97f, role = Role.Button) {
                                                updateManager.downloadAndInstallUpdate(dialogRelease)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Download APK",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp,
                                                color = Color(0xFF0A0A0D)
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(CircleShape)
                                    .pressable(scaleDown = 0.97f, role = Role.Button) {
                                        updateManager.skipVersion(dialogRelease.versionName)
                                        showUpdateDialog = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Skip this version",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = SettingsV3Tokens.TextMuted
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing20))
                        }
                    }
                }
            }
        }
    ) { _ ->
        Spacer(modifier = Modifier.height(4.dp))

        // Deduped Hero Status Slab
        SettingsV3Slab(isAmoled = isAmoled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.spacing16),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SettingsV3Tokens.well(isAmoled))
                            .border(0.75.dp, SettingsV3Tokens.HairlineStrong, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdateAlt,
                            contentDescription = null,
                            tint = SettingsV3Tokens.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val statusHeadline = when (val state = updateState) {
                            is UpdateCheckState.Checking -> "Checking for updates…"
                            is UpdateCheckState.UpdateAvailable -> "Update v${state.release.versionName} available"
                            is UpdateCheckState.UpToDate -> "Euthopiar is up to date"
                            is UpdateCheckState.Error -> "Update check failed"
                            is UpdateCheckState.Idle -> "Ready to check"
                        }
                        val errorMessage = (updateState as? UpdateCheckState.Error)?.message
                        val channelLabel = if (includePrereleases) "Pre-release" else "Stable"

                        Text(
                            text = statusHeadline,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.5.sp,
                                lineHeight = 20.sp,
                                color = if (errorMessage != null) EuthopiarColors.DestructiveText else SettingsV3Tokens.TextPrimary
                            ).tabularNumbers(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = errorMessage ?: "v$currentVersion · $channelLabel · Checked $formattedLastCheckTime",
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = if (errorMessage != null) EuthopiarColors.DestructiveText.copy(alpha = 0.85f) else SettingsV3Tokens.TextMuted
                            ).tabularNumbers(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UpdateActionPill(
                        text = when {
                            isChecking -> "Checking…"
                            availableRelease != null -> "Refresh"
                            else -> "Check for updates"
                        },
                        isPrimary = availableRelease == null,
                        isLoading = isChecking,
                        enabled = !isChecking,
                        isAmoled = isAmoled,
                        modifier = Modifier.weight(if (availableRelease != null) 0.85f else 1f),
                        onClick = {
                            scope.launch {
                                updateManager.checkForUpdates(forceManual = true)
                            }
                        }
                    )

                    if (availableRelease != null) {
                        UpdateActionPill(
                            text = "Install v${availableRelease.versionName}",
                            isPrimary = true,
                            isLoading = false,
                            enabled = true,
                            isAmoled = isAmoled,
                            modifier = Modifier.weight(1.15f),
                            onClick = {
                                activeDialogRelease = availableRelease
                                showUpdateDialog = true
                            }
                        )
                    }
                }
            }
        }

        // 1 · Preferences
        SettingsV3SectionLabel(title = "Preferences")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Automatic checks",
                subtitle = "Checks GitHub Releases on launch",
                checked = autoCheckUpdates,
                onCheckedChange = { enabled ->
                    scope.launch { preferencesRepository.setAutoCheckUpdates(enabled) }
                }
            )

            SettingsV3Divider()

            PlaybackV3SegmentedRow(
                title = "Update channel",
                subtitle = "Pre-release includes beta builds",
                options = channelOptions,
                selected = includePrereleases,
                onSelected = { isPre ->
                    if (isPre != includePrereleases) {
                        scope.launch {
                            preferencesRepository.setIncludePrereleases(isPre)
                            updateManager.checkForUpdates(forceManual = true)
                        }
                    }
                },
                labelProvider = { isPre -> if (isPre) "Pre-release" else "Stable" }
            )
        }

        // 2 · Release details
        SettingsV3SectionLabel(title = "Release details")
        SettingsV3Slab(isAmoled = isAmoled) {
            if (displayRelease != null) {
                SettingsV3NavRow(
                    title = "Latest release notes",
                    value = displayRelease.tagName,
                    onClick = {
                        activeDialogRelease = displayRelease
                        showUpdateDialog = true
                    }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = SettingsV3Tokens.RowMinHeight)
                        .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Release feed",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 15.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                    Text(
                        text = "Check above",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 12.5.sp,
                            color = SettingsV3Tokens.TextMuted
                        )
                    )
                }
            }

            SettingsV3Divider()

            SettingsV3NavRow(
                title = "All releases on GitHub",
                onClick = { openUrl(AppUpdateConfig.GITHUB_RELEASES_URL) }
            )
        }

        // Subtle note pointing to the moved setup walkthrough
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Replay setup walkthrough is now in Help & feedback",
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = SettingsV3Tokens.TextMuted
            ),
            modifier = Modifier.padding(horizontal = Dimens.spacing16)
        )

        Spacer(modifier = Modifier.height(Dimens.spacing20))
    }
}

@Composable
private fun UpdateActionPill(
    text: String,
    isPrimary: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    isAmoled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (isPrimary) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.ControlFill
    val fg = if (isPrimary) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary

    Box(
        modifier = modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (isPrimary) 0.dp else 0.75.dp,
                color = if (isPrimary) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                shape = CircleShape
            )
            .pressable(
                scaleDown = 0.97f,
                enabled = enabled && !isLoading,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = fg,
                strokeWidth = 1.8.dp
            )
        } else {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = fg
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
