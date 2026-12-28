package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.ui.components.EuthopiarControlSurface
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSegmentOption
import com.euthopiar.ui.components.EuthopiarSegmentShape
import com.euthopiar.ui.components.EuthopiarSegmentSize
import com.euthopiar.ui.components.EuthopiarSegmentedControl
import com.euthopiar.ui.recommender.GeminiKeySetupSheet
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3DrawerHeaderRow
import com.euthopiar.ui.settings.components.SettingsV3DrawerWell
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.settings.components.SimklConnectDialog
import com.euthopiar.ui.settings.components.SimklGradientWordmark
import com.euthopiar.ui.settings.components.TraktBrandEmblem
import com.euthopiar.ui.settings.components.TraktBrandWordmark
import com.euthopiar.ui.settings.components.TraktConnectDialog
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.destructiveDialogPill
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Integrations V3:
 * 1. Watch trackers — Elevated crimson-obsidian Trakt.tv and electric-cyan-obsidian SIMKL™ hero
 *    cards featuring their real logos, clipped corner watermarks, mini sync status bars, and
 *    translucent expandable drawers for sync toggles & disconnect.
 * 2. Debrid cloud — `#1C1C1E` / `12dp` `SettingsV3Slab` with white-active
 *    `EuthopiarSegmentedControl` provider switcher and recessed `#121214` key editor drawer
 *    featuring `Clear key`, dirty-checked `Save`, unsaved-changes switch guard, and `ImeAction.Done`.
 * 3. AI recommendations — `#1C1C1E` / `12dp` `SettingsV3Slab` opening the V3 `GeminiKeySetupSheet`.
 */
@Composable
fun IntegrationsSettingsPage(
    onBack: () -> Unit,
    viewModel: IntegrationsSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    val traktToken by viewModel.traktAccessToken.collectAsState()
    val traktUsername by viewModel.traktUsername.collectAsState()
    val traktScrobble by viewModel.traktScrobbleEnabled.collectAsState()
    val traktSyncWatchlist by viewModel.traktSyncWatchlist.collectAsState()
    val traktSyncPlayback by viewModel.traktSyncPlayback.collectAsState()
    val traktSyncHistory by viewModel.traktSyncHistory.collectAsState()
    val traktSyncLists by viewModel.traktSyncLists.collectAsState()
    val isTraktValidating by viewModel.isTraktValidating.collectAsState()
    val traktAuthError by viewModel.traktAuthError.collectAsState()

    val simklToken by viewModel.simklAccessToken.collectAsState()
    val simklScrobble by viewModel.simklScrobbleEnabled.collectAsState()
    val simklSyncWatchlist by viewModel.simklSyncWatchlist.collectAsState()
    val simklSyncHistory by viewModel.simklSyncHistory.collectAsState()
    val isSimklValidating by viewModel.isSimklValidating.collectAsState()
    val simklAuthError by viewModel.simklAuthError.collectAsState()

    val traktLastSyncTimestamp by viewModel.traktLastSyncTimestamp.collectAsState()
    val simklLastSyncTimestamp by viewModel.simklLastSyncTimestamp.collectAsState()
    val isTraktSyncing by viewModel.isTraktSyncing.collectAsState()
    val isSimklSyncing by viewModel.isSimklSyncing.collectAsState()
    val traktStatusMessage by viewModel.traktStatusMessage.collectAsState()
    val simklStatusMessage by viewModel.simklStatusMessage.collectAsState()
    val traktSyncError by viewModel.traktSyncError.collectAsState()
    val simklSyncError by viewModel.simklSyncError.collectAsState()

    val debridEnabled by viewModel.debridEnabled.collectAsState()
    val activeDebridProvider by viewModel.activeDebridProvider.collectAsState()
    val rdKey by viewModel.realDebridApiKey.collectAsState()
    val adKey by viewModel.allDebridApiKey.collectAsState()
    val tbKey by viewModel.torBoxApiKey.collectAsState()

    val geminiVaultState by viewModel.geminiVaultState.collectAsState()
    val isGeminiVerifying by viewModel.isGeminiVerifying.collectAsState()
    val isGeminiRefreshing by viewModel.isGeminiRefreshing.collectAsState()
    val geminiError by viewModel.geminiError.collectAsState()
    val geminiBanner by viewModel.geminiBanner.collectAsState()

    var showTraktConnectDialog by rememberSaveable { mutableStateOf(false) }
    var showSimklConnectDialog by rememberSaveable { mutableStateOf(false) }
    var showDisconnectTraktDialog by rememberSaveable { mutableStateOf(false) }
    var showDisconnectSimklDialog by rememberSaveable { mutableStateOf(false) }
    var showGeminiKeySheet by rememberSaveable { mutableStateOf(false) }
    var showClearDebridDialog by rememberSaveable { mutableStateOf(false) }
    var pendingProviderSwitch by rememberSaveable { mutableStateOf<String?>(null) }

    var traktDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var simklDrawerExpanded by rememberSaveable { mutableStateOf(false) }
    var debridEditorExpanded by rememberSaveable { mutableStateOf(false) }

    val isTraktConnected = traktToken.isNotBlank() || traktUsername.isNotBlank()
    val isSimklConnected = simklToken.isNotBlank()
    val displayTraktUsername = traktUsername.ifBlank { "Trakt User" }

    // Close connect dialogs automatically once auth state settles (manual paste or deep-link return).
    LaunchedEffect(isTraktConnected) {
        if (isTraktConnected && showTraktConnectDialog) {
            showTraktConnectDialog = false
            viewModel.clearTraktAuthError()
            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
        }
    }
    LaunchedEffect(isSimklConnected) {
        if (isSimklConnected && showSimklConnectDialog) {
            showSimklConnectDialog = false
            viewModel.clearSimklAuthError()
            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
        }
    }

    // Tick every 60s so relative last-sync labels stay accurate while the screen stays open.
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(traktLastSyncTimestamp, simklLastSyncTimestamp) {
        nowMillis = System.currentTimeMillis()
        while (isActive) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val debridProviderOptions = remember {
        listOf(
            EuthopiarSegmentOption(value = "realdebrid", label = "Real-Debrid"),
            EuthopiarSegmentOption(value = "alldebrid", label = "AllDebrid"),
            EuthopiarSegmentOption(value = "torbox", label = "TorBox")
        )
    }

    val activeProviderLabel = debridProviderLabel(activeDebridProvider)
    val activeSavedKey = when (activeDebridProvider) {
        "alldebrid" -> adKey
        "torbox" -> tbKey
        else -> rdKey
    }

    var debridDraftKey by rememberSaveable(activeDebridProvider) { mutableStateOf(activeSavedKey) }
    var debridDraftTouched by rememberSaveable(activeDebridProvider) { mutableStateOf(false) }
    var debridKeyVisible by rememberSaveable(activeDebridProvider) { mutableStateOf(false) }
    var isDebridInputFocused by remember { mutableStateOf(false) }

    LaunchedEffect(activeDebridProvider, activeSavedKey) {
        if (!debridDraftTouched) {
            debridDraftKey = activeSavedKey
        }
    }

    val isDebridDirty = debridDraftKey.trim() != activeSavedKey.trim()
    val configuredDebridLabels = remember(rdKey, adKey, tbKey) {
        buildList {
            if (rdKey.isNotBlank()) add("Real-Debrid")
            if (adKey.isNotBlank()) add("AllDebrid")
            if (tbKey.isNotBlank()) add("TorBox")
        }
    }

    val saveDebridKey: () -> Unit = {
        if (isDebridDirty) {
            val clean = debridDraftKey.trim()
            when (activeDebridProvider) {
                "alldebrid" -> viewModel.setAllDebridKey(clean)
                "torbox" -> viewModel.setTorBoxKey(clean)
                else -> viewModel.setRealDebridKey(clean)
            }
            debridDraftKey = clean
            debridDraftTouched = false
            focusManager.clearFocus()
            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
        }
    }

    val clearActiveDebridKey: () -> Unit = {
        when (activeDebridProvider) {
            "alldebrid" -> viewModel.setAllDebridKey("")
            "torbox" -> viewModel.setTorBoxKey("")
            else -> viewModel.setRealDebridKey("")
        }
        debridDraftKey = ""
        debridDraftTouched = false
        debridKeyVisible = false
        focusManager.clearFocus()
        try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
    }

    val traktSyncTelemetry = remember(
        isTraktConnected,
        isTraktSyncing,
        traktStatusMessage,
        traktLastSyncTimestamp,
        nowMillis
    ) {
        val status = traktStatusMessage?.takeIf { it.isNotBlank() }
        when {
            !isTraktConnected -> "Automatic scrobbling, watchlist, resume points, history & custom lists."
            isTraktSyncing -> status ?: "Syncing watchlist, resume points & history…"
            status != null -> status
            traktLastSyncTimestamp > 0L -> "Last synced ${formatRelativeSyncTime(traktLastSyncTimestamp, nowMillis)}"
            else -> "Ready to sync"
        }
    }

    val simklSyncTelemetry = remember(
        isSimklConnected,
        isSimklSyncing,
        simklStatusMessage,
        simklLastSyncTimestamp,
        nowMillis
    ) {
        val status = simklStatusMessage?.takeIf { it.isNotBlank() }
        when {
            !isSimklConnected -> "Automatic scrobbling, Plan to Watch & watch history for anime, series & movies."
            isSimklSyncing -> status ?: "Syncing watchlist & episode history…"
            status != null -> status
            simklLastSyncTimestamp > 0L -> "Last synced ${formatRelativeSyncTime(simklLastSyncTimestamp, nowMillis)}"
            else -> "Ready to sync"
        }
    }

    val traktActiveCount = remember(
        traktScrobble,
        traktSyncWatchlist,
        traktSyncPlayback,
        traktSyncHistory,
        traktSyncLists
    ) {
        listOf(
            traktScrobble,
            traktSyncWatchlist,
            traktSyncPlayback,
            traktSyncHistory,
            traktSyncLists
        ).count { it }
    }

    val simklActiveCount = remember(
        simklScrobble,
        simklSyncWatchlist,
        simklSyncHistory
    ) {
        listOf(simklScrobble, simklSyncWatchlist, simklSyncHistory).count { it }
    }

    SettingsScaffold(
        title = "Integrations",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // ==================== SECTION 1: WATCH TRACKERS ====================
        SettingsV3SectionLabel(title = "Watch trackers", topSpacing = 4.dp)

        TrackerHeroCard(
            palette = TraktHeroPalette,
            isAmoled = isAmoled,
            reduceMotion = reduceMotion,
            isConnected = isTraktConnected,
            isValidating = isTraktValidating,
            isSyncing = isTraktSyncing,
            statusLabel = when {
                isTraktSyncing -> "Syncing"
                isTraktConnected -> "@$displayTraktUsername"
                else -> "Not linked"
            },
            telemetryText = traktSyncTelemetry,
            syncError = if (isTraktConnected) traktSyncError else null,
            activeToggleSummary = "$traktActiveCount/5 active",
            drawerExpanded = isTraktConnected && traktDrawerExpanded,
            brandWordmark = { TraktBrandWordmark(emblemSize = 26.dp) },
            watermark = {
                TraktBrandEmblem(
                    size = 116.dp,
                    modifier = Modifier
                        .offset(x = 28.dp, y = (-20).dp)
                        .rotate(-12f)
                        .alpha(if (isTraktConnected) 0.11f else 0.07f)
                )
            },
            onConnectClick = {
                viewModel.clearTraktAuthError()
                showTraktConnectDialog = true
            },
            onSyncNowClick = {
                viewModel.triggerTraktSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onToggleDrawer = {
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                traktDrawerExpanded = !traktDrawerExpanded
            },
            onDisconnectClick = { showDisconnectTraktDialog = true }
        ) {
            SettingsV3ToggleRow(
                title = "Live scrobbling",
                subtitle = "Send playback progress & mark watched automatically",
                checked = traktScrobble,
                onCheckedChange = { viewModel.setTraktScrobble(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Watchlist two-way sync",
                subtitle = "Keep bookmarks synchronized between Euthopiar and Trakt",
                checked = traktSyncWatchlist,
                onCheckedChange = { viewModel.setTraktSyncWatchlist(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Resume points sync",
                subtitle = "Synchronize Continue Watching progress with Trakt playback",
                checked = traktSyncPlayback,
                onCheckedChange = { viewModel.setTraktSyncPlayback(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Watch history sync",
                subtitle = "Sync completed watch history and badges with your profile",
                checked = traktSyncHistory,
                onCheckedChange = { viewModel.setTraktSyncHistory(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Custom lists & playlists",
                subtitle = "Sync personal Trakt lists as in-app playlists",
                checked = traktSyncLists,
                onCheckedChange = { viewModel.setTraktSyncLists(it) }
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        TrackerHeroCard(
            palette = SimklHeroPalette,
            isAmoled = isAmoled,
            reduceMotion = reduceMotion,
            isConnected = isSimklConnected,
            isValidating = isSimklValidating,
            isSyncing = isSimklSyncing,
            statusLabel = when {
                isSimklSyncing -> "Syncing"
                isSimklConnected -> "Linked"
                else -> "Not linked"
            },
            telemetryText = simklSyncTelemetry,
            syncError = if (isSimklConnected) simklSyncError else null,
            activeToggleSummary = "$simklActiveCount/3 active",
            drawerExpanded = isSimklConnected && simklDrawerExpanded,
            brandWordmark = { SimklGradientWordmark(height = 22.dp) },
            watermark = {
                SimklGradientWordmark(
                    height = 52.dp,
                    tint = Color(0xFF22D3EE),
                    modifier = Modifier
                        .offset(x = 34.dp, y = (-4).dp)
                        .rotate(-10f)
                        .alpha(if (isSimklConnected) 0.11f else 0.065f)
                )
            },
            onConnectClick = {
                viewModel.clearSimklAuthError()
                showSimklConnectDialog = true
            },
            onSyncNowClick = {
                viewModel.triggerSimklSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onToggleDrawer = {
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                simklDrawerExpanded = !simklDrawerExpanded
            },
            onDisconnectClick = { showDisconnectSimklDialog = true }
        ) {
            SettingsV3ToggleRow(
                title = "Live scrobbling",
                subtitle = "Mark episodes and movies watched automatically at 80% playback",
                checked = simklScrobble,
                onCheckedChange = { viewModel.setSimklScrobble(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Plan to Watch",
                subtitle = "Two-way sync between your Euthopiar watchlist and SIMKL",
                checked = simklSyncWatchlist,
                onCheckedChange = { viewModel.setSimklSyncWatchlist(it) }
            )
            SettingsV3Divider()
            SettingsV3ToggleRow(
                title = "Watch history",
                subtitle = "Import and export completed series, anime, and movie records",
                checked = simklSyncHistory,
                onCheckedChange = { viewModel.setSimklSyncHistory(it) }
            )
        }

        // ==================== SECTION 2: DEBRID CLOUD ====================
        SettingsV3SectionLabel(title = "Debrid cloud")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Enable Debrid services",
                subtitle = "Stream high-bitrate cached torrents directly from cloud servers",
                checked = debridEnabled,
                onCheckedChange = { viewModel.setDebridEnabled(it) }
            )

            AnimatedVisibility(
                visible = debridEnabled,
                enter = if (reduceMotion) {
                    fadeIn(snap())
                } else {
                    expandVertically(
                        animationSpec = tween(SettingsV3Tokens.DrawerEnterMs, easing = Motion.EaseOutQuint),
                        expandFrom = Alignment.Top
                    ) + fadeIn(tween(180, easing = Motion.EaseOutQuint))
                },
                exit = if (reduceMotion) {
                    fadeOut(snap())
                } else {
                    shrinkVertically(
                        animationSpec = tween(SettingsV3Tokens.DrawerExitMs, easing = Motion.EaseOutQuint),
                        shrinkTowards = Alignment.Top
                    ) + fadeOut(tween(120))
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsV3Divider()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Active provider",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                )
                            )
                            Text(
                                text = if (configuredDebridLabels.isEmpty()) {
                                    "No keys saved"
                                } else {
                                    "${configuredDebridLabels.size}/3 saved"
                                },
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.5.sp,
                                    color = SettingsV3Tokens.TextSecondary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        EuthopiarSegmentedControl(
                            options = debridProviderOptions,
                            selectedValue = activeDebridProvider,
                            onSelect = { nextProvider ->
                                if (nextProvider != activeDebridProvider) {
                                    if (isDebridDirty) {
                                        pendingProviderSwitch = nextProvider
                                    } else {
                                        viewModel.setActiveDebridProvider(nextProvider)
                                    }
                                }
                            },
                            shape = EuthopiarSegmentShape.ROUNDED,
                            size = EuthopiarSegmentSize.REGULAR,
                            equalWidth = true,
                            surface = EuthopiarControlSurface.AMOLED,
                            selectionRole = Role.RadioButton,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SettingsV3Divider()

                    val keySubtitle = when {
                        isDebridDirty -> "Unsaved changes · Tap to finish editing"
                        activeSavedKey.isNotBlank() -> maskDebridKey(activeSavedKey)
                        else -> "Not configured · Tap to add key"
                    }

                    SettingsV3DrawerHeaderRow(
                        title = "$activeProviderLabel API key",
                        subtitle = keySubtitle,
                        expanded = debridEditorExpanded,
                        onToggleExpand = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                            debridEditorExpanded = !debridEditorExpanded
                        },
                        trailingControl = if (isDebridDirty) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        } else null
                    )

                    SettingsV3DrawerWell(
                        isAmoled = isAmoled,
                        expanded = debridEditorExpanded
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Dimens.spacing16),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = SettingsV3Tokens.IconTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Stored on-device in encrypted DataStore",
                                        style = TextStyle(
                                            fontFamily = AppSmallFontFamily,
                                            fontSize = 11.5.sp,
                                            color = SettingsV3Tokens.TextMuted
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            val pasted = clipboardManager.getText()?.text?.trim()
                                            if (!pasted.isNullOrBlank()) {
                                                debridDraftKey = pasted
                                                debridDraftTouched = true
                                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                            }
                                        },
                                        modifier = Modifier.size(Dimens.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste API key",
                                            tint = SettingsV3Tokens.IconTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { debridKeyVisible = !debridKeyVisible },
                                        modifier = Modifier.size(Dimens.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = if (debridKeyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (debridKeyVisible) "Hide API key" else "Show API key",
                                            tint = SettingsV3Tokens.IconTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .clip(SettingsV3Tokens.ControlShape)
                                    .background(SettingsV3Tokens.slab(isAmoled))
                                    .border(
                                        width = if (isDebridInputFocused) Dimens.StrokeWidth else 0.75.dp,
                                        color = if (isDebridInputFocused) {
                                            EuthopiarColors.HairlineBorderActive
                                        } else {
                                            SettingsV3Tokens.HairlineStrong
                                        },
                                        shape = SettingsV3Tokens.ControlShape
                                    )
                                    .padding(horizontal = 14.dp, vertical = Dimens.spacing12),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (debridDraftKey.isEmpty()) {
                                    Text(
                                        text = "Paste $activeProviderLabel API key…",
                                        style = AppTypography.bodySmall.copy(
                                            color = SettingsV3Tokens.TextMuted
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = debridDraftKey,
                                    onValueChange = { updated ->
                                        debridDraftKey = updated
                                        debridDraftTouched = true
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { saveDebridKey() }
                                    ),
                                    visualTransformation = if (debridKeyVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp,
                                        color = SettingsV3Tokens.TextPrimary
                                    ),
                                    cursorBrush = SolidColor(Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isDebridInputFocused = it.isFocused }
                                )
                            }

                            val canClear = debridDraftKey.isNotEmpty() || activeSavedKey.isNotBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                        .pressable(
                                            enabled = canClear,
                                            scaleDown = 0.97f,
                                            role = Role.Button,
                                            onClick = {
                                                if (activeSavedKey.isNotBlank()) {
                                                    showClearDebridDialog = true
                                                } else {
                                                    debridDraftKey = ""
                                                    debridDraftTouched = false
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Clear key",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = if (canClear) {
                                                EuthopiarDialogTokens.DestructiveTextColor
                                            } else {
                                                SettingsV3Tokens.TextMuted
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(ShapeFull)
                                            .then(
                                                if (canClear) {
                                                    Modifier.destructiveDialogPill(ShapeFull)
                                                } else {
                                                    Modifier
                                                        .background(SettingsV3Tokens.slab(isAmoled))
                                                        .border(0.75.dp, SettingsV3Tokens.Hairline, ShapeFull)
                                                }
                                            )
                                            .padding(horizontal = Dimens.spacing16, vertical = 9.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                        .pressable(
                                            enabled = isDebridDirty,
                                            scaleDown = 0.97f,
                                            role = Role.Button,
                                            onClick = saveDebridKey
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Save",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = if (isDebridDirty) {
                                                SettingsV3Tokens.DarkInk
                                            } else {
                                                SettingsV3Tokens.TextMuted
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(ShapeFull)
                                            .background(
                                                if (isDebridDirty) {
                                                    Color.White
                                                } else {
                                                    SettingsV3Tokens.ElevatedThumb
                                                }
                                            )
                                            .then(
                                                if (!isDebridDirty) {
                                                    Modifier.border(0.75.dp, SettingsV3Tokens.HairlineStrong, ShapeFull)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(horizontal = 22.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==================== SECTION 3: AI RECOMMENDATIONS ====================
        SettingsV3SectionLabel(title = "AI recommendations")
        SettingsV3Slab(isAmoled = isAmoled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            viewModel.clearGeminiFeedback()
                            showGeminiKeySheet = true
                        }
                    )
                    .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = SettingsV3Tokens.IconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.spacing12))
                Column(modifier = Modifier.weight(1f).padding(end = Dimens.spacing12)) {
                    Text(
                        text = "Google AI Studio key",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (geminiVaultState.hasKey) {
                            "${geminiVaultState.maskedKey} · ${geminiVaultState.activeModelLabel}"
                        } else {
                            "Bring your free Google AI Studio key (on-device only)"
                        },
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = SettingsV3Tokens.TextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (geminiVaultState.hasKey) "Manage" else "Set up",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        color = SettingsV3Tokens.IconTint
                    ),
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = SettingsV3Tokens.ChevronTint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // ==================== MODALS & SHEETS ====================
        if (showGeminiKeySheet) {
            GeminiKeySetupSheet(
                vaultState = geminiVaultState,
                isVerifying = isGeminiVerifying,
                isRefreshingModels = isGeminiRefreshing,
                errorMessage = geminiError,
                statusBanner = geminiBanner,
                onVerifyAndSave = { rawKey -> viewModel.verifyAndSaveGeminiKey(rawKey) },
                onRefreshModels = { viewModel.refreshGeminiModels() },
                onSelectModel = { modelId -> viewModel.selectGeminiModel(modelId) },
                onClearKey = { viewModel.clearGeminiKey() },
                onClearFeedback = { viewModel.clearGeminiFeedback() },
                onDismiss = { showGeminiKeySheet = false },
                inlineHazeState = null,
                useInlineOverlay = false
            )
        }

        if (showTraktConnectDialog) {
            TraktConnectDialog(
                hazeState = null,
                isTraktValidating = isTraktValidating,
                traktAuthError = traktAuthError,
                onDismiss = {
                    if (!isTraktValidating) {
                        showTraktConnectDialog = false
                        viewModel.clearTraktAuthError()
                    }
                },
                onClearError = { viewModel.clearTraktAuthError() },
                onAuthError = { viewModel.setTraktAuthError(it) },
                onPersistVerifier = { viewModel.persistTraktCodeVerifier(it) },
                onConnect = { codeOrUrl -> viewModel.connectTraktWithCode(codeOrUrl) }
            )
        }

        if (showSimklConnectDialog) {
            SimklConnectDialog(
                hazeState = null,
                isSimklValidating = isSimklValidating,
                simklAuthError = simklAuthError,
                onDismiss = {
                    if (!isSimklValidating) {
                        showSimklConnectDialog = false
                        viewModel.clearSimklAuthError()
                    }
                },
                onClearError = { viewModel.clearSimklAuthError() },
                onAuthError = { viewModel.setSimklAuthError(it) },
                onPersistVerifier = { viewModel.persistSimklCodeVerifier(it) },
                onConnect = { codeOrUrl -> viewModel.connectSimklWithCode(codeOrUrl) }
            )
        }

        if (showDisconnectTraktDialog) {
            EuthopiarGlassDialog(
                title = "Disconnect Trakt.tv?",
                message = "Your scrobbling and playback history syncing with @$displayTraktUsername will be paused until you sign in again.",
                confirmText = "Disconnect",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectTrakt()
                    traktDrawerExpanded = false
                    showDisconnectTraktDialog = false
                },
                onDismiss = { showDisconnectTraktDialog = false }
            )
        }

        if (showDisconnectSimklDialog) {
            EuthopiarGlassDialog(
                title = "Disconnect SIMKL?",
                message = "Your automated watchlist and episode progress sync with SIMKL will be unlinked.",
                confirmText = "Disconnect",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectSimkl()
                    simklDrawerExpanded = false
                    showDisconnectSimklDialog = false
                },
                onDismiss = { showDisconnectSimklDialog = false }
            )
        }

        if (showClearDebridDialog) {
            EuthopiarGlassDialog(
                title = "Clear $activeProviderLabel key?",
                message = "Removes your saved $activeProviderLabel API key from this device. You can add it back at any time.",
                confirmText = "Clear key",
                dismissText = "Cancel",
                icon = Icons.Outlined.Key,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    showClearDebridDialog = false
                    clearActiveDebridKey()
                },
                onDismiss = { showClearDebridDialog = false }
            )
        }

        pendingProviderSwitch?.let { targetProvider ->
            val targetLabel = debridProviderLabel(targetProvider)
            EuthopiarGlassDialog(
                title = "Unsaved API key changes",
                message = "You have unsaved edits for $activeProviderLabel. Discard them and switch to $targetLabel?",
                confirmText = "Discard & switch",
                dismissText = "Keep editing",
                icon = Icons.Outlined.Key,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    debridDraftTouched = false
                    debridKeyVisible = false
                    pendingProviderSwitch = null
                    viewModel.setActiveDebridProvider(targetProvider)
                },
                onDismiss = { pendingProviderSwitch = null }
            )
        }
    }
}

private fun debridProviderLabel(providerId: String): String = when (providerId) {
    "alldebrid" -> "AllDebrid"
    "torbox" -> "TorBox"
    else -> "Real-Debrid"
}

private fun maskDebridKey(key: String): String =
    if (key.length <= 4) "••••" else "••••••••${key.takeLast(4)}"

private fun formatRelativeSyncTime(timestamp: Long, nowMillis: Long): String {
    val diff = (nowMillis - timestamp).coerceAtLeast(0L)
    val mins = diff / 60_000L
    return when {
        mins < 1L -> "just now"
        mins < 60L -> "$mins min${if (mins == 1L) "" else "s"} ago"
        mins < 1_440L -> {
            val hours = mins / 60L
            "$hours hr${if (hours == 1L) "" else "s"} ago"
        }
        else -> {
            val days = mins / 1_440L
            "$days day${if (days == 1L) "" else "s"} ago"
        }
    }
}

private data class TrackerHeroPalette(
    val amoledTop: Color,
    val amoledBottom: Color,
    val obsidianTop: Color,
    val obsidianBottom: Color,
    val rimHighlight: Color,
    val rimAccent: Color,
    val bloomColor: Color,
    val bloomSecondary: Color,
    val dotActive: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val pillText: Color,
    val statusWellBorder: Color,
    val dividerColor: Color,
    val connectLabel: String,
    val capabilitySummary: String
)

private val TraktHeroPalette = TrackerHeroPalette(
    amoledTop = Color(0xFF1A070A),
    amoledBottom = Color(0xFF0A0506),
    obsidianTop = Color(0xFF230A0E),
    obsidianBottom = Color(0xFF110A0C),
    rimHighlight = Color(0xFFFF6B71),
    rimAccent = Color(0xFFED1C24),
    bloomColor = Color(0xFFED1C24),
    bloomSecondary = Color(0xFF8C0D14),
    dotActive = Color(0xFFFF4D54),
    pillBg = Color(0xFFED1C24).copy(alpha = 0.16f),
    pillBorder = Color(0xFFFF8A8E).copy(alpha = 0.38f),
    pillText = Color(0xFFFFECEE),
    statusWellBorder = Color(0xFFFF8A8E).copy(alpha = 0.16f),
    dividerColor = Color(0xFFFF8A8E).copy(alpha = 0.12f),
    connectLabel = "Connect Trakt",
    capabilitySummary = "Scrobbling · Watchlist · Resume points · Lists"
)

private val SimklHeroPalette = TrackerHeroPalette(
    amoledTop = Color(0xFF05131B),
    amoledBottom = Color(0xFF04080C),
    obsidianTop = Color(0xFF071A26),
    obsidianBottom = Color(0xFF090E14),
    rimHighlight = Color(0xFF22D3EE),
    rimAccent = Color(0xFF00A9E0),
    bloomColor = Color(0xFF00A9E0),
    bloomSecondary = Color(0xFF22D3EE),
    dotActive = Color(0xFF22D3EE),
    pillBg = Color(0xFF00A9E0).copy(alpha = 0.16f),
    pillBorder = Color(0xFF22D3EE).copy(alpha = 0.38f),
    pillText = Color(0xFFE0F7FF),
    statusWellBorder = Color(0xFF22D3EE).copy(alpha = 0.16f),
    dividerColor = Color(0xFF22D3EE).copy(alpha = 0.12f),
    connectLabel = "Connect SIMKL",
    capabilitySummary = "Scrobbling · Plan to Watch · Anime & History"
)

@Composable
private fun TrackerHeroCard(
    palette: TrackerHeroPalette,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    isConnected: Boolean,
    isValidating: Boolean,
    isSyncing: Boolean,
    statusLabel: String,
    telemetryText: String,
    syncError: String?,
    activeToggleSummary: String,
    drawerExpanded: Boolean,
    brandWordmark: @Composable () -> Unit,
    watermark: @Composable () -> Unit,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onToggleDrawer: () -> Unit,
    onDisconnectClick: () -> Unit,
    drawerContent: @Composable ColumnScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(16.dp)
    val baseGradient = remember(isAmoled, palette) {
        Brush.linearGradient(
            colors = if (isAmoled) {
                listOf(palette.amoledTop, palette.amoledBottom)
            } else {
                listOf(palette.obsidianTop, palette.obsidianBottom)
            }
        )
    }
    val rimBrush = remember(isConnected, isSyncing, palette) {
        val active = isConnected || isSyncing
        Brush.linearGradient(
            0.00f to palette.rimHighlight.copy(alpha = if (active) 0.50f else 0.32f),
            0.48f to Color.White.copy(alpha = 0.10f),
            1.00f to palette.rimAccent.copy(alpha = if (active) 0.32f else 0.18f)
        )
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (drawerExpanded) 90f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
        label = "trackerDrawerChevron"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(baseGradient)
            .drawBehind {
                val primaryAlpha = if (isConnected || isSyncing) 0.24f else 0.15f
                drawRect(
                    brush = Brush.radialGradient(
                        0.00f to palette.bloomColor.copy(alpha = primaryAlpha),
                        0.60f to palette.bloomColor.copy(alpha = primaryAlpha * 0.22f),
                        1.00f to Color.Transparent,
                        center = Offset(size.width * 0.16f, 0f),
                        radius = (size.width * 0.85f).coerceAtLeast(1f)
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        0.00f to palette.bloomSecondary.copy(alpha = if (isConnected) 0.10f else 0.05f),
                        1.00f to Color.Transparent,
                        center = Offset(size.width * 0.92f, size.height * 0.18f),
                        radius = (size.width * 0.55f).coerceAtLeast(1f)
                    )
                )
            }
            .border(1.dp, rimBrush, cardShape)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle clipped brand watermark anchored to the upper-right corner.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .matchParentSize(),
                contentAlignment = Alignment.TopEnd
            ) {
                watermark()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Dimens.spacing16),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = Dimens.spacing12)
                    ) {
                        brandWordmark()
                    }

                    Row(
                        modifier = Modifier
                            .widthIn(max = 172.dp)
                            .clip(CircleShape)
                            .background(
                                if (isConnected || isSyncing) palette.pillBg else Color.White.copy(alpha = 0.07f)
                            )
                            .border(
                                width = 0.75.dp,
                                color = if (isConnected || isSyncing) palette.pillBorder else SettingsV3Tokens.HairlineStrong,
                                shape = CircleShape
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            isSyncing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(10.dp),
                                    color = palette.rimHighlight,
                                    strokeWidth = 1.6.dp
                                )
                            }
                            isConnected -> {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(palette.dotActive)
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                )
                            }
                        }

                        Text(
                            text = statusLabel,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                color = if (isConnected || isSyncing) {
                                    palette.pillText
                                } else {
                                    Color.White.copy(alpha = 0.68f)
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Mini status / sync bar
                if (isConnected) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(Color.Black.copy(alpha = 0.30f))
                            .border(0.75.dp, palette.statusWellBorder, SettingsV3Tokens.ControlShape)
                            .padding(horizontal = Dimens.spacing12, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (syncError.isNullOrBlank()) palette.dotActive else EuthopiarDialogTokens.DestructiveTextColor
                                    )
                            )
                            Text(
                                text = telemetryText,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    color = palette.pillText.copy(alpha = 0.90f)
                                ).tabularNumbers(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = palette.capabilitySummary,
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = Color.White.copy(alpha = 0.56f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!syncError.isNullOrBlank()) {
                            Text(
                                text = syncError,
                                style = AppTypography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    color = EuthopiarDialogTokens.DestructiveTextColor
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .pressable(
                                    enabled = !isSyncing,
                                    scaleDown = 0.97f,
                                    role = Role.Button,
                                    onClick = onSyncNowClick
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(ShapeFull)
                                    .background(Color.White)
                                    .padding(horizontal = Dimens.spacing16),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8, Alignment.CenterHorizontally)
                            ) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = SettingsV3Tokens.DarkInk,
                                        strokeWidth = 1.8.dp
                                    )
                                    Text(
                                        text = "Syncing…",
                                        style = AppGlassTypography.primaryButton.copy(
                                            fontSize = 13.sp,
                                            color = SettingsV3Tokens.DarkInk
                                        ),
                                        maxLines = 1
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = SettingsV3Tokens.DarkInk,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Sync now",
                                        style = AppGlassTypography.primaryButton.copy(
                                            fontSize = 13.sp,
                                            color = SettingsV3Tokens.DarkInk
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .pressable(
                                    scaleDown = 0.97f,
                                    role = Role.Button,
                                    onClick = onToggleDrawer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .clip(ShapeFull)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.75.dp, palette.pillBorder.copy(alpha = 0.65f), ShapeFull)
                                    .padding(horizontal = Dimens.spacing12),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = activeToggleSummary,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        color = palette.pillText
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = if (drawerExpanded) "Hide sync options" else "Show sync options",
                                    tint = palette.pillText,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = chevronRotation }
                                )
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = palette.capabilitySummary,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = palette.pillText.copy(alpha = 0.88f)
                            )
                        )
                        Text(
                            text = telemetryText,
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.5.sp,
                                color = Color.White.copy(alpha = 0.58f)
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .pressable(
                                enabled = !isValidating,
                                scaleDown = 0.97f,
                                role = Role.Button,
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    onConnectClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(ShapeFull)
                                .background(Color.White)
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isValidating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = SettingsV3Tokens.DarkInk,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = palette.connectLabel,
                                    style = AppGlassTypography.primaryButton.copy(
                                        color = SettingsV3Tokens.DarkInk
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Translucent expandable sync-options drawer
        AnimatedVisibility(
            visible = drawerExpanded,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                expandVertically(
                    animationSpec = tween(SettingsV3Tokens.DrawerEnterMs, easing = Motion.EaseOutQuint),
                    expandFrom = Alignment.Top
                ) + fadeIn(tween(180, easing = Motion.EaseOutQuint))
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                shrinkVertically(
                    animationSpec = tween(SettingsV3Tokens.DrawerExitMs, easing = Motion.EaseOutQuint),
                    shrinkTowards = Alignment.Top
                ) + fadeOut(tween(120))
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.34f))
            ) {
                HorizontalDivider(thickness = 0.75.dp, color = palette.dividerColor)
                drawerContent()
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = palette.dividerColor,
                    modifier = Modifier.padding(horizontal = Dimens.spacing16)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing16, vertical = 12.dp)
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .pressable(
                            scaleDown = 0.98f,
                            role = Role.Button,
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                onDisconnectClick()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(ShapeFull)
                            .destructiveDialogPill(ShapeFull),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LinkOff,
                            contentDescription = null,
                            tint = EuthopiarDialogTokens.DestructiveTextColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Disconnect",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = EuthopiarDialogTokens.DestructiveTextColor
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
