package com.euthopiar.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import kotlinx.coroutines.delay
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.settings.components.*
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.firstOrNull

/**
 * Redesigned "Integrations" Settings Screen (formerly "External Integrations").
 *
 * Strict High-Fidelity Design Specifications:
 * - Editorial Top Bar with 40x40dp glass back button & crossfading collapsed title.
 * - Bold 32sp Medium headline ("Integrations").
 * - Removed top "CLOUD & SYNC RADAR" summary box completely; services appear in dedicated sections below.
 * - Section 1: DEBRID CLOUD SERVICES with Custom Glass Toggle (48x28dp).
 *   When ON: smooth 220ms expand of Active Provider popover dropdown and masked API key rows.
 *   Glass inline key editor with Paste, Visibility toggle, and white Save Key pill.
 * - Section 2: MDBLIST tracking & ratings (API key), with scrobble/watchlist/resume/history toggles.
 * - 100% monochrome design language, 98% press scale on all interactive elements.
 */
@Composable
fun IntegrationsSettingsPage(
    onBack: () -> Unit,
    viewModel: IntegrationsSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val reduceMotion = LocalReduceMotion.current

    val mdblistKey by viewModel.mdblistApiKey.collectAsState()
    val mdblistUsername by viewModel.mdblistUsername.collectAsState()
    val mdblistScrobble by viewModel.mdblistScrobbleEnabled.collectAsState()
    val mdblistSyncWatchlist by viewModel.mdblistSyncWatchlist.collectAsState()
    val mdblistSyncPlayback by viewModel.mdblistSyncPlayback.collectAsState()
    val mdblistSyncHistory by viewModel.mdblistSyncHistory.collectAsState()
    val mdblistLastSyncTimestamp by viewModel.mdblistLastSyncTimestamp.collectAsState()
    val mdblistConnecting by viewModel.mdblistConnecting.collectAsState()
    val mdblistConnectError by viewModel.mdblistConnectError.collectAsState()
    val nuvioEmail by viewModel.nuvioEmail.collectAsState()
    val nuvioServerHost by viewModel.nuvioServerHost.collectAsState()
    val nuvioProfileIndex by viewModel.nuvioProfileIndex.collectAsState()
    val nuvioSyncLibrary by viewModel.nuvioSyncLibrary.collectAsState()
    val nuvioSyncProgress by viewModel.nuvioSyncProgress.collectAsState()
    val nuvioSyncWatched by viewModel.nuvioSyncWatched.collectAsState()
    val nuvioSyncAddons by viewModel.nuvioSyncAddons.collectAsState()
    val nuvioLastSync by viewModel.nuvioLastSync.collectAsState()
    val nuvioSigningIn by viewModel.nuvioSigningIn.collectAsState()
    val nuvioSignInError by viewModel.nuvioSignInError.collectAsState()
    val nuvioIsSyncing by viewModel.nuvioIsSyncing.collectAsState()
    val nuvioStatusMessage by viewModel.nuvioStatusMessage.collectAsState()
    val nuvioSyncError by viewModel.nuvioSyncError.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val syncStatusMessage by viewModel.syncStatusMessage.collectAsState()
    val mdblistSyncError by viewModel.mdblistSyncError.collectAsState()
    val debridEnabled by viewModel.debridEnabled.collectAsState()
    val activeDebridProvider by viewModel.activeDebridProvider.collectAsState()
    val rdKey by viewModel.realDebridApiKey.collectAsState()
    val adKey by viewModel.allDebridApiKey.collectAsState()
    val tbKey by viewModel.torBoxApiKey.collectAsState()

    var activeKeyEditor by remember { mutableStateOf<String?>(null) }
    var tempKeyInput by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }

    var showDisconnectMdblistDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    var showMdblistConnectDialog by remember { mutableStateOf(false) }
    var showNuvioSignInDialog by remember { mutableStateOf(false) }
    var showNuvioSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(nuvioEmail) {
        if (nuvioEmail.isNotBlank()) showNuvioSignInDialog = false
    }

    LaunchedEffect(mdblistKey) {
        if (mdblistKey.isNotBlank()) showMdblistConnectDialog = false
    }

    val debridOptions = remember {
        listOf(
            PopoverOption("realdebrid", "Real-Debrid", "High-speed multi-hoster & cloud cache"),
            PopoverOption("alldebrid", "AllDebrid", "European premium cloud multi-downloader"),
            PopoverOption("torbox", "TorBox", "Direct cloud seeding & Usenet caching")
        )
    }

    SettingsScaffold(
        title = "Integrations",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Section 1: Debrid Cloud Services
        OpenSettingsSectionHeader(title = "Debrid Cloud Services")

        OpenSettingsToggleRow(
            title = "Enable Debrid services",
            subtitle = "Stream high-bitrate torrents directly from cloud caches",
            checked = debridEnabled,
            onCheckedChange = { viewModel.setDebridEnabled(it) },
            hazeState = hazeState
        )

        // Conditional Child Rows when Debrid is enabled (smooth GPU ease-out expand/collapse)
        AnimatedVisibility(
            visible = debridEnabled,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Active Debrid Provider Selector
                OpenSettingsRow(
                    title = "Active Debrid provider",
                    subtitle = "Primary engine used to resolve cloud torrent streams",
                    trailingContent = {
                        FrostedGlassDropdown(
                            options = debridOptions,
                            selected = activeDebridProvider,
                            onSelected = { viewModel.setActiveDebridProvider(it) },
                            hazeState = hazeState,
                            popoverWidth = 270.dp
                        )
                    }
                )

                // Real-Debrid API Key Row
                OpenSettingsRow(
                    title = "Real-Debrid API key",
                    subtitle = if (rdKey.isNotBlank()) "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022${rdKey.takeLast(4)}" else "Not configured",
                    trailingContent = {
                        SettingsPillButton(
                            text = if (activeKeyEditor == "Real-Debrid") "Close" else if (rdKey.isNotBlank()) "Edit" else "Set key",
                            onClick = {
                                if (activeKeyEditor == "Real-Debrid") {
                                    activeKeyEditor = null
                                } else {
                                    activeKeyEditor = "Real-Debrid"
                                    tempKeyInput = rdKey
                                    keyVisible = false
                                }
                            },
                            hazeState = hazeState
                        )
                    }
                )

                // AllDebrid API Key Row
                OpenSettingsRow(
                    title = "AllDebrid API key",
                    subtitle = if (adKey.isNotBlank()) "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022${adKey.takeLast(4)}" else "Not configured",
                    trailingContent = {
                        SettingsPillButton(
                            text = if (activeKeyEditor == "AllDebrid") "Close" else if (adKey.isNotBlank()) "Edit" else "Set key",
                            onClick = {
                                if (activeKeyEditor == "AllDebrid") {
                                    activeKeyEditor = null
                                } else {
                                    activeKeyEditor = "AllDebrid"
                                    tempKeyInput = adKey
                                    keyVisible = false
                                }
                            },
                            hazeState = hazeState
                        )
                    }
                )

                // TorBox API Key Row
                OpenSettingsRow(
                    title = "TorBox API key",
                    subtitle = if (tbKey.isNotBlank()) "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022${tbKey.takeLast(4)}" else "Not configured",
                    trailingContent = {
                        SettingsPillButton(
                            text = if (activeKeyEditor == "TorBox") "Close" else if (tbKey.isNotBlank()) "Edit" else "Set key",
                            onClick = {
                                if (activeKeyEditor == "TorBox") {
                                    activeKeyEditor = null
                                } else {
                                    activeKeyEditor = "TorBox"
                                    tempKeyInput = tbKey
                                    keyVisible = false
                                }
                            },
                            hazeState = hazeState
                        )
                    }
                )
            }
        }

        // Inline Key Editor Card
        AnimatedVisibility(
            visible = activeKeyEditor != null,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            activeKeyEditor?.let { provider ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeL)
                            .background(EuthopiarColors.SurfaceLow)
                            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
                            .padding(Dimens.spacing16)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)) {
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
                                        tint = EuthopiarColors.TextWhite96,
                                        modifier = Modifier.size(Dimens.iconM)
                                    )
                                    Text(
                                        text = "Configure $provider token",
                                        style = AppGlassTypography.sectionTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Paste Button
                                    IconButton(
                                        onClick = {
                                            val text = clipboardManager.getText()?.text
                                            if (!text.isNullOrBlank()) {
                                                tempKeyInput = text.trim()
                                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                            }
                                        },
                                        modifier = Modifier.size(Dimens.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste from clipboard",
                                            tint = EuthopiarColors.TextWhite82,
                                            modifier = Modifier.size(Dimens.iconM)
                                        )
                                    }

                                    // Visibility Toggle
                                    IconButton(
                                        onClick = { keyVisible = !keyVisible },
                                        modifier = Modifier.size(Dimens.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Toggle visibility",
                                            tint = EuthopiarColors.TextWhite82,
                                            modifier = Modifier.size(Dimens.iconM)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Stored locally in encrypted DataStore for $provider.",
                                style = AppGlassTypography.caption
                            )

                            // Text Input Field
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .clip(ShapeM)
                                    .background(EuthopiarColors.SurfaceMid)
                                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM)
                                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (tempKeyInput.isEmpty()) {
                                    Text(
                                        text = "Paste secret API key here...",
                                        style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite38)
                                    )
                                }
                                BasicTextField(
                                    value = tempKeyInput,
                                    onValueChange = { tempKeyInput = it },
                                    singleLine = true,
                                    visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    textStyle = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite96),
                                    cursorBrush = SolidColor(Color.White),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Bottom Action Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsPillButton(
                                    text = "Cancel",
                                    onClick = { activeKeyEditor = null },
                                    hazeState = hazeState
                                )

                                SettingsPillButton(
                                    text = "Save key",
                                    isSolidWhite = true,
                                    onClick = {
                                        val clean = tempKeyInput.trim()
                                        when (provider) {
                                            "Real-Debrid" -> viewModel.setRealDebridKey(clean)
                                            "AllDebrid" -> viewModel.setAllDebridKey(clean)
                                            "TorBox" -> viewModel.setTorBoxKey(clean)
                                        }
                                        try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                                        activeKeyEditor = null
                                    }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                }
            }
        }

        // Section 2: MDBList tracking, ratings and resume points
        OpenSettingsSectionHeader(title = "MDBList Tracking & Ratings")

        val isMdblistConnected = mdblistKey.isNotBlank()
        val mdblistTelemetry = remember(isMdblistConnected, isSyncing, syncStatusMessage, mdblistLastSyncTimestamp, mdblistUsername) {
            when {
                !isMdblistConnected -> "Scrobbling, watchlist, resume points, watch history and your own 1\u201310 ratings."
                isSyncing -> syncStatusMessage ?: "Syncing with MDBList\u2026"
                mdblistLastSyncTimestamp > 0L ->
                    "$mdblistUsername \u2014 last synced ${formatRelativeSyncTime(mdblistLastSyncTimestamp)}."
                else -> "$mdblistUsername \u2014 ready to sync."
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        TrackerSyncSectionCard(
            palette = MdbListCardPalette,
            wordmark = { MdbListWordmark(fontSize = 20.sp) },
            isConnected = isMdblistConnected,
            isValidating = mdblistConnecting,
            isSyncing = isSyncing,
            capabilitySummary = "Watchlist, progress, history & ratings",
            statusConnectedLabel = "Linked",
            telemetryText = mdblistTelemetry,
            syncError = if (isMdblistConnected) mdblistSyncError else null,
            hazeState = hazeState,
            onConnectClick = {
                viewModel.clearMdblistConnectError()
                showMdblistConnectDialog = true
            },
            onSyncNowClick = {
                viewModel.triggerMdblistSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onDisconnectClick = { showDisconnectMdblistDialog = true }
        )

        AnimatedVisibility(
            visible = isMdblistConnected,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OpenSettingsToggleRow(
                    title = "Live scrobbling",
                    subtitle = "Report playback to MDBList and save resume points while you watch",
                    checked = mdblistScrobble,
                    onCheckedChange = { viewModel.setMdblistScrobble(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Watchlist",
                    subtitle = "Two-way sync between your Euthopiar watchlist and MDBList",
                    checked = mdblistSyncWatchlist,
                    onCheckedChange = { viewModel.setMdblistSyncWatchlist(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Resume points",
                    subtitle = "Continue Watching follows you across devices",
                    checked = mdblistSyncPlayback,
                    onCheckedChange = { viewModel.setMdblistSyncPlayback(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Watch history",
                    subtitle = "Import and export completed movies and episodes",
                    checked = mdblistSyncHistory,
                    onCheckedChange = { viewModel.setMdblistSyncHistory(it) },
                    hazeState = hazeState
                )
            }
        }

        // Section 3: Nuvio account sync
        OpenSettingsSectionHeader(title = "Nuvio Sync")

        val isNuvioConnected = nuvioEmail.isNotBlank()
        val nuvioTelemetry = remember(isNuvioConnected, nuvioIsSyncing, nuvioStatusMessage, nuvioLastSync, nuvioEmail, nuvioServerHost) {
            when {
                !isNuvioConnected -> "Sync your library, progress, watched items and addons with a Nuvio account on the official or a self-hosted server."
                nuvioIsSyncing -> nuvioStatusMessage ?: "Syncing with Nuvio\u2026"
                nuvioLastSync > 0L -> "$nuvioEmail on $nuvioServerHost \u2014 last synced ${formatRelativeSyncTime(nuvioLastSync)}."
                else -> "$nuvioEmail on $nuvioServerHost \u2014 ready to sync."
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        TrackerSyncSectionCard(
            palette = NuvioCardPalette,
            wordmark = { Text("Nuvio", color = NuvioAccent, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
            isConnected = isNuvioConnected,
            isValidating = nuvioSigningIn,
            isSyncing = nuvioIsSyncing,
            capabilitySummary = "Library, progress, watched & addons",
            statusConnectedLabel = "Signed in",
            telemetryText = nuvioTelemetry,
            syncError = if (isNuvioConnected) nuvioSyncError else null,
            hazeState = hazeState,
            onConnectClick = {
                viewModel.clearNuvioSignInError()
                showNuvioSignInDialog = true
            },
            onSyncNowClick = {
                viewModel.triggerNuvioSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onDisconnectClick = { showNuvioSignOutDialog = true }
        )

        AnimatedVisibility(
            visible = isNuvioConnected,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OpenSettingsRow(
                    title = "Nuvio profile",
                    subtitle = "Profile $nuvioProfileIndex of your Nuvio account",
                    trailingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                            SettingsPillButton(text = "\u2212", onClick = { viewModel.setNuvioProfileIndex(nuvioProfileIndex - 1) }, hazeState = hazeState)
                            SettingsPillButton(text = "+", onClick = { viewModel.setNuvioProfileIndex(nuvioProfileIndex + 1) }, hazeState = hazeState)
                        }
                    }
                )
                OpenSettingsToggleRow(
                    title = "Library",
                    subtitle = "Your saved titles, in both directions",
                    checked = nuvioSyncLibrary,
                    onCheckedChange = { viewModel.setNuvioSyncLibrary(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Continue Watching",
                    subtitle = "Resume positions across your devices",
                    checked = nuvioSyncProgress,
                    onCheckedChange = { viewModel.setNuvioSyncProgress(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Watched items",
                    subtitle = "Completed movies and episodes",
                    checked = nuvioSyncWatched,
                    onCheckedChange = { viewModel.setNuvioSyncWatched(it) },
                    hazeState = hazeState
                )
                OpenSettingsToggleRow(
                    title = "Addons",
                    subtitle = "Installed addons, their order and enabled state",
                    checked = nuvioSyncAddons,
                    onCheckedChange = { viewModel.setNuvioSyncAddons(it) },
                    hazeState = hazeState
                )
            }
        }

        // Section 4: Movie Recommendations · Google AI Studio (Bring Your Own Key)
        val geminiVault = remember(context) { com.euthopiar.data.recommender.GeminiKeyVault.getInstance(context) }
        val geminiApi = remember { com.euthopiar.data.recommender.GeminiApiClient() }
        val geminiVaultState by geminiVault.vaultState.collectAsState()
        var showGeminiKeySheet by remember { mutableStateOf(false) }
        var isGeminiVerifying by remember { mutableStateOf(false) }
        var isGeminiRefreshing by remember { mutableStateOf(false) }
        var geminiError by remember { mutableStateOf<String?>(null) }
        var geminiBanner by remember { mutableStateOf<String?>(null) }

        OpenSettingsSectionHeader(title = "Google AI Studio")

        OpenSettingsRow(
            title = "API key for recommendations",
            subtitle = if (geminiVaultState.hasKey) {
                "${geminiVaultState.maskedKey} · ${geminiVaultState.activeModelLabel}"
            } else {
                "Bring your free Google AI Studio key (stored on-device only)"
            },
            trailingContent = {
                SettingsPillButton(
                    text = if (geminiVaultState.hasKey) "Manage" else "Set up",
                    onClick = {
                        geminiError = null
                        geminiBanner = null
                        showGeminiKeySheet = true
                    },
                    hazeState = hazeState
                )
            }
        )

        if (showGeminiKeySheet) {
            com.euthopiar.ui.recommender.GeminiKeySetupSheet(
                vaultState = geminiVaultState,
                isVerifying = isGeminiVerifying,
                isRefreshingModels = isGeminiRefreshing,
                errorMessage = geminiError,
                statusBanner = geminiBanner,
                onVerifyAndSave = { rawKey ->
                    if (!isGeminiVerifying) {
                        isGeminiVerifying = true
                        geminiError = null
                        geminiBanner = null
                        coroutineScope.launch {
                            when (val res = geminiApi.verifyKeyAndDiscoverModels(rawKey)) {
                                is com.euthopiar.data.recommender.KeyVerificationResult.Success -> {
                                    geminiVault.saveVerifiedConnection(rawKey.trim(), res.models)
                                    isGeminiVerifying = false
                                    val hiddenNote = if (res.filteredOutPaidCount > 0) " · paid-only hidden" else ""
                                    geminiBanner = "Connected · ${res.models.size} working model${if (res.models.size == 1) "" else "s"}$hiddenNote"
                                }
                                is com.euthopiar.data.recommender.KeyVerificationResult.Failure -> {
                                    isGeminiVerifying = false
                                    geminiError = res.message
                                }
                            }
                        }
                    }
                },
                onRefreshModels = {
                    if (!isGeminiRefreshing) {
                        isGeminiRefreshing = true
                        geminiError = null
                        coroutineScope.launch {
                            val key = geminiVault.getDecryptedApiKey()
                            if (key.isNullOrBlank()) {
                                isGeminiRefreshing = false
                                geminiError = "No saved API key found."
                            } else {
                                geminiApi.fetchVerifiedWorkingModels(key)
                                    .onSuccess { models ->
                                        geminiVault.updateDiscoveredModels(models)
                                        geminiBanner = "Updated · ${models.size} working model${if (models.size == 1) "" else "s"} verified"
                                    }
                                    .onFailure { err ->
                                        geminiError = err.message ?: "Couldn't refresh models."
                                    }
                                isGeminiRefreshing = false
                            }
                        }
                    }
                },
                onSelectModel = { modelId ->
                    coroutineScope.launch { geminiVault.setPreferredModelId(modelId) }
                },
                onClearKey = {
                    coroutineScope.launch {
                        geminiVault.clearKey()
                        geminiError = null
                        geminiBanner = null
                    }
                },
                onClearFeedback = {
                    geminiError = null
                    geminiBanner = null
                },
                onDismiss = { showGeminiKeySheet = false }
            )
        }

        if (showNuvioSignInDialog) {
            NuvioSignInDialog(
                isSigningIn = nuvioSigningIn,
                errorMessage = nuvioSignInError,
                onSignIn = { server, email, password -> viewModel.signInToNuvio(server, email, password) },
                onDismiss = { showNuvioSignInDialog = false },
                onClearError = { viewModel.clearNuvioSignInError() }
            )
        }

        if (showNuvioSignOutDialog) {
            EuthopiarGlassDialog(
                title = "Sign out of Nuvio?",
                message = "Syncing with $nuvioEmail will stop. Data already on this device stays, and nothing is deleted from your account.",
                confirmText = "Sign out",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.signOutOfNuvio()
                    showNuvioSignOutDialog = false
                },
                onDismiss = { showNuvioSignOutDialog = false }
            )
        }

        if (showMdblistConnectDialog) {
            MdbListConnectDialog(
                hazeState = hazeState,
                isValidating = mdblistConnecting,
                authError = mdblistConnectError,
                onDismiss = { showMdblistConnectDialog = false },
                onConnect = { viewModel.connectMdblist(it) },
                onClearError = { viewModel.clearMdblistConnectError() }
            )
        }

        if (showDisconnectMdblistDialog) {
            EuthopiarGlassDialog(
                title = "Disconnect MDBList?",
                message = "Scrobbling, resume points, watchlist sync and ratings with $mdblistUsername will stop until you add an API key again.",
                confirmText = "Disconnect",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectMdblist()
                    showDisconnectMdblistDialog = false
                },
                onDismiss = { showDisconnectMdblistDialog = false }
            )
        }
    }
}

private fun formatRelativeSyncTime(timestamp: Long): String {
    val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val mins = diff / 60_000L
    return when {
        mins < 1L -> "just now"
        mins < 60L -> "$mins min${if (mins == 1L) "" else "s"} ago"
        else -> {
            val hours = mins / 60L
            "$hours hr${if (hours == 1L) "" else "s"} ago"
        }
    }
}

private data class TrackerCardPalette(
    val amoledFill: Color,
    val lcdFill: Color,
    val borderHighlight: Color,
    val borderAccent: Color,
    val glowPrimary: Color,
    val statusActiveColor: Color,
    val statusSyncingColor: Color,
    val statusBgTint: Color,
    val statusBorderTint: Color,
    val statusLabelConnected: Color,
    val telemetryColor: Color,
    val dividerColor: Color,
    val connectLabel: String
)

private val NuvioCardPalette = TrackerCardPalette(
    amoledFill = Color(0xFF05060D).copy(alpha = 0.94f),
    lcdFill = Color(0xFF0C0E1C).copy(alpha = 0.80f),
    borderHighlight = Color(0xFFB4BEFF),
    borderAccent = Color(0xFF7C8CFF),
    glowPrimary = Color(0xFF7C8CFF),
    statusActiveColor = Color(0xFF7C8CFF),
    statusSyncingColor = Color(0xFFB4BEFF),
    statusBgTint = Color(0xFF7C8CFF).copy(alpha = 0.13f),
    statusBorderTint = Color(0xFFB4BEFF).copy(alpha = 0.30f),
    statusLabelConnected = Color(0xFFE6E9FF),
    telemetryColor = Color(0xFFE4E7FB).copy(alpha = 0.78f),
    dividerColor = Color(0xFFC7CEFF).copy(alpha = 0.11f),
    connectLabel = "Sign in to Nuvio"
)

private val MdbListCardPalette = TrackerCardPalette(
    amoledFill = Color(0xFF0B0904).copy(alpha = 0.94f),
    lcdFill = Color(0xFF17130A).copy(alpha = 0.80f),
    borderHighlight = Color(0xFFFFE08A),
    borderAccent = Color(0xFFF5C84B),
    glowPrimary = Color(0xFFF5C84B),
    statusActiveColor = Color(0xFFF5C84B),
    statusSyncingColor = Color(0xFFFFE08A),
    statusBgTint = Color(0xFFF5C84B).copy(alpha = 0.13f),
    statusBorderTint = Color(0xFFFFE08A).copy(alpha = 0.30f),
    statusLabelConnected = Color(0xFFFFF4D1),
    telemetryColor = Color(0xFFFBF1D4).copy(alpha = 0.78f),
    dividerColor = Color(0xFFFFE9A8).copy(alpha = 0.11f),
    connectLabel = "Connect MDBList"
)

/**
 * Frosted-glass tracker card (used for MDBList).
 * Keeps unlinked surfaces neutral and reserves brand color for active/syncing status.
 */
@Composable
private fun TrackerSyncSectionCard(
    palette: TrackerCardPalette,
    wordmark: @Composable () -> Unit,
    isConnected: Boolean,
    isValidating: Boolean,
    isSyncing: Boolean,
    capabilitySummary: String,
    statusConnectedLabel: String,
    telemetryText: String,
    syncError: String? = null,
    hazeState: dev.chrisbanes.haze.HazeState?,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val haptic = LocalHapticFeedback.current
    val cardShape = ShapeL
    val isActiveSurface = isConnected || isSyncing

    val baseFill = if (isActiveSurface) {
        if (isAmoled) palette.amoledFill else palette.lcdFill
    } else {
        if (isAmoled) EuthopiarColors.GlassFallbackAmoled else EuthopiarColors.GlassFallbackDark
    }

    val specularBorderBrush = remember(isActiveSurface, palette) {
        if (isActiveSurface) {
            Brush.linearGradient(
                0.00f to palette.borderHighlight.copy(alpha = 0.34f),
                0.50f to Color.White.copy(alpha = 0.14f),
                1.00f to palette.borderAccent.copy(alpha = 0.20f)
            )
        } else {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.18f),
                1.00f to Color.White.copy(alpha = 0.08f)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(baseFill)
            .then(
                if (isActiveSurface) {
                    Modifier.drawBehind {
                        val glowRadius = size.width * 0.65f
                        drawRect(
                            brush = Brush.radialGradient(
                                0.00f to palette.glowPrimary.copy(alpha = 0.11f),
                                0.65f to palette.glowPrimary.copy(alpha = 0.02f),
                                1.00f to Color.Transparent,
                                center = Offset(size.width * 0.16f, size.height * 0.14f),
                                radius = glowRadius.coerceAtLeast(1f)
                            )
                        )
                    }
                } else {
                    Modifier
                }
            )
            .border(
                width = Dimens.HairlineWidth,
                brush = specularBorderBrush,
                shape = cardShape
            )
            .padding(Dimens.spacing20)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
                    wordmark()
                }

                val statusLabel = when {
                    isSyncing -> "Syncing"
                    isConnected -> statusConnectedLabel
                    else -> "Not linked"
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 172.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActiveSurface) palette.statusBgTint else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = SettingsTokens.HairlineWidth,
                            color = if (isActiveSurface) palette.statusBorderTint else SettingsTokens.HairlineBorder,
                            shape = CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when {
                        isSyncing -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = palette.statusSyncingColor,
                                strokeWidth = 1.6.dp
                            )
                        }
                        isConnected -> {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(palette.statusActiveColor)
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .border(
                                        width = 1.2.dp,
                                        color = Color.White.copy(alpha = 0.42f),
                                        shape = CircleShape
                                    )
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
                            color = if (isActiveSurface) {
                                palette.statusLabelConnected
                            } else {
                                Color.White.copy(alpha = 0.62f)
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isConnected) {
                    Text(
                        text = capabilitySummary,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    )
                    Text(
                        text = telemetryText,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                            color = Color.White.copy(alpha = 0.54f)
                        )
                    )
                } else {
                    Text(
                        text = telemetryText,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            lineHeight = 18.5.sp,
                            fontFeatureSettings = "tnum",
                            color = palette.telemetryColor
                        )
                    )
                    if (!syncError.isNullOrBlank()) {
                        Text(
                            text = syncError,
                            style = AppTypography.labelMedium.copy(
                                color = EuthopiarColors.DestructiveText
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = capabilitySummary,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp,
                            color = Color.White.copy(alpha = 0.46f)
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SettingsTokens.HairlineWidth)
                    .background(
                        if (isActiveSurface) palette.dividerColor else SettingsTokens.HairlineDivider
                    )
            )

            if (!isConnected) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .settingsPressable(
                            enabled = !isValidating,
                            scaleDown = 0.97f,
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
                            .height(Dimens.buttonHeight)
                            .clip(ShapeFull)
                            .background(Color.White, ShapeFull)
                            .padding(horizontal = Dimens.spacing16),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = EuthopiarColors.TextDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = palette.connectLabel,
                                style = AppGlassTypography.primaryButton,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .settingsPressable(
                                enabled = !isSyncing,
                                scaleDown = 0.97f,
                                onClick = onSyncNowClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(Color.White, ShapeFull)
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSyncing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(Dimens.iconS),
                                        color = EuthopiarColors.TextDark,
                                        strokeWidth = 1.8.dp
                                    )
                                    Text(
                                        text = "Syncing…",
                                        style = AppGlassTypography.primaryButton,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = EuthopiarColors.TextDark,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Text(
                                        text = "Sync now",
                                        style = AppGlassTypography.primaryButton,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .settingsPressable(
                                scaleDown = 0.97f,
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    onDisconnectClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(EuthopiarColors.SurfaceLow, ShapeFull)
                                .border(
                                    Dimens.HairlineWidth,
                                    EuthopiarColors.HairlineBorder,
                                    ShapeFull
                                )
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Disconnect",
                                style = AppGlassTypography.secondaryButton,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
