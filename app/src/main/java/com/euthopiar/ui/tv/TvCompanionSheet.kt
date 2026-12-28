package com.euthopiar.ui.tv

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forward10
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.data.local.PlaybackHistoryEntity
import com.euthopiar.data.tv.TvCompanionManager
import com.euthopiar.data.tv.TvCompanionProtocol
import com.euthopiar.data.tv.TvConnectionState
import com.euthopiar.data.tv.TvDevice
import com.euthopiar.data.tv.TvHandoffPayload
import com.euthopiar.data.tv.TvNowPlayingState
import com.euthopiar.data.tv.TvPairUriData
import com.euthopiar.data.tv.TvPairUriParser
import com.euthopiar.data.tv.TvRemoteCommand
import com.euthopiar.data.tv.TvRemoteMode
import com.euthopiar.ui.components.AppAsyncImage
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSlideUpSheet
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.player.formatTimecode
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.Warning
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.launch

@Composable
fun TvCompanionSheet(
    pendingHandoff: TvHandoffPayload? = null,
    availableEpisodes: List<EpisodeItem> = emptyList(),
    episodePlaybackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity> = emptyMap(),
    preselectedTv: TvDevice? = null,
    onHandoffSent: (() -> Unit)? = null,
    isOverVideo: Boolean = false,
    onDismiss: () -> Unit
) {
    val snackbarController = LocalSnackbarController.current

    EuthopiarSlideUpSheet(
        onDismiss = onDismiss,
        useSeparateWindow = true,
        isOverVideo = isOverVideo,
        paneTitleText = "Euthopiar TV"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.spacing20)
                .padding(bottom = Dimens.spacing24)
        ) {
            TvCompanionPanel(
                pendingHandoff = pendingHandoff,
                availableEpisodes = availableEpisodes,
                episodePlaybackMap = episodePlaybackMap,
                preselectedTv = preselectedTv,
                onHandoffSent = { onHandoffSent?.invoke() },
                onShowMessage = { msg -> snackbarController.show(msg) },
                showHeaderTitle = true
            )
        }
    }
}

@Composable
fun TvCompanionPanel(
    pendingHandoff: TvHandoffPayload? = null,
    availableEpisodes: List<EpisodeItem> = emptyList(),
    episodePlaybackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity> = emptyMap(),
    preselectedTv: TvDevice? = null,
    onHandoffSent: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
    showHeaderTitle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val coroutineScope = rememberCoroutineScope()

    val tvManager = remember { TvCompanionManager.getInstance(context) }
    val connectionState by tvManager.connectionState.collectAsState()
    val discoveredTvs by tvManager.discoveredTvs.collectAsState()
    val connectedTv by tvManager.connectedTv.collectAsState()
    val savedTv by tvManager.savedTv.collectAsState()
    val nowPlaying by tvManager.nowPlaying.collectAsState()
    val isDiscovering by tvManager.isDiscovering.collectAsState()
    val lastError by tvManager.lastError.collectAsState()
    val remoteMode by tvManager.remoteMode.collectAsState()

    var selectedTv by remember(preselectedTv) { mutableStateOf(preselectedTv) }
    var hostInput by remember(preselectedTv) {
        mutableStateOf(preselectedTv?.let { "${it.host}:${it.port}" }.orEmpty())
    }
    var pinInput by remember { mutableStateOf("") }
    var showManualEntry by remember { mutableStateOf(false) }
    var showSwitchTvPairing by remember { mutableStateOf(false) }
    var forgetCandidateTv by remember { mutableStateOf<TvDevice?>(null) }
    var handoffDismissedKey by remember(pendingHandoff) { mutableStateOf<String?>(null) }

    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var isActionError by remember { mutableStateOf(false) }
    var isSendingHandoff by remember { mutableStateOf(false) }
    var isPushingAddons by remember { mutableStateOf(false) }
    var isPushingDebrid by remember { mutableStateOf(false) }

    val handoffKey = remember(pendingHandoff) {
        pendingHandoff?.let { "${it.mediaId}:${it.seasonNumber}:${it.episodeNumber}:${it.positionMs}" }
    }
    val visibleHandoff = pendingHandoff?.takeIf { handoffKey != handoffDismissedKey }

    val clearTransientError = {
        tvManager.clearLastError()
        if (isActionError) {
            actionFeedback = null
            isActionError = false
        }
    }

    LaunchedEffect(preselectedTv) {
        if (preselectedTv != null) {
            selectedTv = preselectedTv
            hostInput = "${preselectedTv.host}:${preselectedTv.port}"
            showSwitchTvPairing = true
        }
    }

    LaunchedEffect(savedTv) {
        savedTv?.let { tv ->
            if (hostInput.isBlank()) {
                hostInput = "${tv.host}:${tv.port}"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (savedTv != null && connectionState == TvConnectionState.DISCONNECTED && !tvManager.isManuallyDisconnected()) {
            tvManager.reconnectSavedTv()
        }
    }

    // Keep the streamlined remote visible while connected OR auto-reconnecting to a saved TV
    val activeRemoteTv = when {
        showSwitchTvPairing -> null
        connectionState == TvConnectionState.CONNECTED && connectedTv != null -> connectedTv
        connectionState == TvConnectionState.RECONNECTING && savedTv != null -> savedTv
        else -> null
    }

    // Secondary UI-side safety deduplication against savedTv / activeRemoteTv
    val nearbyTvs = remember(discoveredTvs, savedTv, activeRemoteTv) {
        val currentSaved = savedTv
        val currentActive = activeRemoteTv
        discoveredTvs.filterNot { candidate ->
            val matchesSaved = currentSaved != null && (
                (candidate.id.isNotBlank() && candidate.id == currentSaved.id) ||
                    (candidate.host == currentSaved.host && candidate.port == currentSaved.port) ||
                    (currentSaved.id.contains(':') && candidate.name.equals(currentSaved.name, ignoreCase = true))
                )
            val matchesActive = currentActive != null && (
                (candidate.id.isNotBlank() && candidate.id == currentActive.id) ||
                    (candidate.host == currentActive.host && candidate.port == currentActive.port)
                )
            matchesSaved || matchesActive
        }
    }

    DisposableEffect(activeRemoteTv == null) {
        if (activeRemoteTv == null) {
            tvManager.startContinuousDiscovery()
        }
        onDispose {
            tvManager.stopDiscovery()
        }
    }

    val performPair: (String, String) -> Unit = { targetHost, cleanPin ->
        coroutineScope.launch {
            clearTransientError()
            actionFeedback = null
            val pairRes = tvManager.pairWithTv(targetHost, cleanPin)
            pairRes.fold(
                onSuccess = { tv ->
                    pinInput = ""
                    showSwitchTvPairing = false
                    selectedTv = null
                    isActionError = false
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    if (visibleHandoff != null) {
                        val playRes = tvManager.playOnTv(visibleHandoff)
                        playRes.fold(
                            onSuccess = {
                                handoffDismissedKey = handoffKey
                                val msg = "Paired & playing on ${tv.name}"
                                actionFeedback = msg
                                onShowMessage?.invoke(msg)
                                onHandoffSent?.invoke()
                            },
                            onFailure = { err ->
                                isActionError = true
                                actionFeedback = err.message ?: "Unable to start playback on TV"
                            }
                        )
                    } else {
                        val msg = "Paired with ${tv.name}"
                        actionFeedback = msg
                        onShowMessage?.invoke(msg)
                    }
                },
                onFailure = { err ->
                    isActionError = true
                    actionFeedback = err.message ?: "Pairing failed"
                }
            )
        }
    }

    val performQrUriPair: (TvPairUriData) -> Unit = { qr ->
        hostInput = "${qr.host}:${qr.port}"
        pinInput = qr.pin
        clearTransientError()
        performPair(hostInput, qr.pin)
    }

    val performSendCommand: (TvRemoteCommand) -> Unit = { cmd ->
        coroutineScope.launch {
            tvManager.sendCommand(cmd).fold(
                onSuccess = {
                    if (lastError != null || isActionError) {
                        clearTransientError()
                    }
                },
                onFailure = { err ->
                    val msg = err.message?.takeIf { it.isNotBlank() }
                        ?: "Command failed — check TV connection"
                    isActionError = true
                    actionFeedback = msg
                }
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        AnimatedContent(
            targetState = activeRemoteTv,
            contentKey = { it != null },
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None.togetherWith(ExitTransition.None)
                } else {
                    fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
                        .togetherWith(fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint)))
                }
            },
            label = "tvCompanionViewMode"
        ) { targetTv ->
            if (targetTv == null) {
                TvPairingView(
                    showHeaderTitle = showHeaderTitle,
                    pendingHandoff = visibleHandoff,
                    discoveredTvs = nearbyTvs,
                    savedTv = savedTv,
                    selectedTv = selectedTv,
                    connectionState = connectionState,
                    isDiscovering = isDiscovering,
                    hostInput = hostInput,
                    pinInput = pinInput,
                    showManualEntry = showManualEntry,
                    showBackToRemote = showSwitchTvPairing && (connectedTv != null || savedTv != null),
                    onBackToRemote = {
                        clearTransientError()
                        showSwitchTvPairing = false
                    },
                    onRefreshDiscovery = {
                        clearTransientError()
                        tvManager.refreshDiscovery()
                    },
                    onSelectDiscoveredTv = { tv ->
                        clearTransientError()
                        selectedTv = tv
                        hostInput = "${tv.host}:${tv.port}"
                        showManualEntry = false
                        actionFeedback = null
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                    },
                    onClearSelectedTv = {
                        clearTransientError()
                        selectedTv = null
                        pinInput = ""
                    },
                    onHostInputChange = { next ->
                        clearTransientError()
                        val qr = TvPairUriParser.parse(next)
                        if (qr != null) {
                            performQrUriPair(qr)
                        } else {
                            hostInput = next
                        }
                    },
                    onPinInputChange = { next ->
                        clearTransientError()
                        pinInput = next
                    },
                    onPinComplete = { pin6 ->
                        clearTransientError()
                        val target = selectedTv?.let { "${it.host}:${it.port}" } ?: hostInput
                        if (target.isNotBlank()) performPair(target, pin6)
                    },
                    onQrUriPasted = performQrUriPair,
                    onToggleManualEntry = {
                        clearTransientError()
                        showManualEntry = !showManualEntry
                    },
                    onPairSubmit = {
                        val target = selectedTv?.let { "${it.host}:${it.port}" } ?: hostInput
                        performPair(target, pinInput)
                    },
                    onDismissHandoff = { handoffDismissedKey = handoffKey },
                    onReconnectSaved = {
                        coroutineScope.launch {
                            clearTransientError()
                            actionFeedback = null
                            val res = tvManager.reconnectSavedTv()
                            if (res.isSuccess) {
                                showSwitchTvPairing = false
                                if (visibleHandoff != null) {
                                    val playRes = tvManager.playOnTv(visibleHandoff)
                                    playRes.fold(
                                        onSuccess = {
                                            handoffDismissedKey = handoffKey
                                            isActionError = false
                                            val msg = "Playing \"${visibleHandoff.title}\" on ${savedTv?.name ?: "TV"}"
                                            actionFeedback = msg
                                            onShowMessage?.invoke(msg)
                                            onHandoffSent?.invoke()
                                        },
                                        onFailure = { err ->
                                            isActionError = true
                                            actionFeedback = err.message ?: "Unable to start playback on TV"
                                        }
                                    )
                                }
                            } else {
                                isActionError = true
                                actionFeedback = res.exceptionOrNull()?.message ?: "Could not reach TV on Wi-Fi"
                            }
                        }
                    },
                    onRequestForgetSaved = {
                        savedTv?.let { forgetCandidateTv = it }
                    }
                )
            } else {
                TvRemoteControlView(
                    tv = targetTv,
                    isReconnecting = connectionState == TvConnectionState.RECONNECTING,
                    nowPlaying = nowPlaying,
                    remoteMode = remoteMode,
                    pendingHandoff = visibleHandoff,
                    availableEpisodes = availableEpisodes,
                    episodePlaybackMap = episodePlaybackMap,
                    isSendingHandoff = isSendingHandoff,
                    isPushingAddons = isPushingAddons,
                    isPushingDebrid = isPushingDebrid,
                    onSendCommand = performSendCommand,
                    onSetRemoteMode = { tvManager.setRemoteMode(it) },
                    onDismissHandoff = { handoffDismissedKey = handoffKey },
                    onSendHandoff = { handoff ->
                        coroutineScope.launch {
                            clearTransientError()
                            isSendingHandoff = true
                            actionFeedback = null
                            val res = tvManager.playOnTv(handoff)
                            isSendingHandoff = false
                            res.fold(
                                onSuccess = {
                                    handoffDismissedKey = handoffKey
                                    isActionError = false
                                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                                    val epTag = TvCompanionProtocol.formatEpisodeTag(handoff.seasonNumber, handoff.episodeNumber)
                                    val msg = if (epTag != null) {
                                        "Playing $epTag on ${targetTv.name}"
                                    } else {
                                        "Playing \"${handoff.title}\" on ${targetTv.name}"
                                    }
                                    actionFeedback = msg
                                    onShowMessage?.invoke(msg)
                                    onHandoffSent?.invoke()
                                },
                                onFailure = { err ->
                                    isActionError = true
                                    actionFeedback = err.message ?: "Unable to start playback on TV"
                                }
                            )
                        }
                    },
                    onPushConfig = { addons, debrid ->
                        coroutineScope.launch {
                            clearTransientError()
                            if (addons) isPushingAddons = true
                            if (debrid) isPushingDebrid = true
                            try {
                                val res = tvManager.pushConfigToTv(includeAddons = addons, includeDebridKeys = debrid)
                                isActionError = res.isFailure
                                val msg = res.getOrElse { it.message ?: "Sync failed" }
                                actionFeedback = msg
                                onShowMessage?.invoke(msg)
                            } finally {
                                isPushingAddons = false
                                isPushingDebrid = false
                            }
                        }
                    },
                    onSwitchTv = {
                        clearTransientError()
                        showSwitchTvPairing = true
                    },
                    onDisconnect = {
                        val tvName = activeRemoteTv?.name ?: savedTv?.name ?: "TV"
                        tvManager.disconnect(forgetSaved = false)
                        showSwitchTvPairing = false
                        isActionError = false
                        val msg = "Disconnected from $tvName"
                        actionFeedback = msg
                        onShowMessage?.invoke(msg)
                    },
                    onRequestForgetTv = {
                        forgetCandidateTv = targetTv
                    }
                )
            }
        }

        val displayMessage = if (lastError != null && (actionFeedback == null || isActionError)) {
            lastError
        } else {
            actionFeedback
        }
        val isErrorBanner = lastError != null || isActionError

        AnimatedVisibility(
            visible = !displayMessage.isNullOrBlank(),
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(
                        if (isErrorBanner) EuthopiarColors.DestructiveSurface
                        else SettingsV3Tokens.slab(isAmoled)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isErrorBanner) EuthopiarColors.Error.copy(alpha = 0.35f)
                        else SettingsV3Tokens.HairlineStrong,
                        shape = SettingsV3Tokens.SlabShape
                    )
                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                if (isErrorBanner) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = EuthopiarColors.DestructiveText,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
                Text(
                    text = displayMessage.orEmpty(),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = if (isErrorBanner) EuthopiarColors.DestructiveText else SettingsV3Tokens.TextPrimary
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    forgetCandidateTv?.let { tvToForget ->
        EuthopiarGlassDialog(
            title = "Forget TV?",
            message = "Remove ${tvToForget.name} (${tvToForget.host}) from this device. You'll need to enter a new 6-digit PIN to pair it again.",
            confirmText = "Forget TV",
            dismissText = "Cancel",
            icon = Icons.Outlined.DeleteOutline,
            isDestructive = true,
            onConfirm = {
                val tvName = tvToForget.name
                forgetCandidateTv = null
                tvManager.disconnect(forgetSaved = true)
                showSwitchTvPairing = false
                selectedTv = null
                hostInput = ""
                pinInput = ""
                isActionError = false
                val msg = "Forgot $tvName"
                actionFeedback = msg
                onShowMessage?.invoke(msg)
            },
            onDismiss = {
                forgetCandidateTv = null
            }
        )
    }
}

@Composable
private fun TvPairingView(
    showHeaderTitle: Boolean,
    pendingHandoff: TvHandoffPayload?,
    discoveredTvs: List<TvDevice>,
    savedTv: TvDevice?,
    selectedTv: TvDevice?,
    connectionState: TvConnectionState,
    isDiscovering: Boolean,
    hostInput: String,
    pinInput: String,
    showManualEntry: Boolean,
    showBackToRemote: Boolean,
    onBackToRemote: () -> Unit,
    onRefreshDiscovery: () -> Unit,
    onSelectDiscoveredTv: (TvDevice) -> Unit,
    onClearSelectedTv: () -> Unit,
    onHostInputChange: (String) -> Unit,
    onPinInputChange: (String) -> Unit,
    onPinComplete: (String) -> Unit,
    onQrUriPasted: (TvPairUriData) -> Unit,
    onToggleManualEntry: () -> Unit,
    onPairSubmit: () -> Unit,
    onDismissHandoff: () -> Unit,
    onReconnectSaved: () -> Unit,
    onRequestForgetSaved: () -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    val isConnecting = connectionState == TvConnectionState.CONNECTING

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        // Header Row (only renders "Euthopiar TV" when hosted inside a sheet; SettingsPage already shows it)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = Dimens.spacing12)) {
                if (showHeaderTitle) {
                    Text(
                        text = "Euthopiar TV",
                        style = AppGlassTypography.sheetTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = if (isDiscovering) "Scanning Wi-Fi for Euthopiar TV…" else "Select your TV on Wi-Fi or enter its IP",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SettingsV3Tokens.TextSecondary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackToRemote) {
                    HeaderIconCircleButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Back to Remote",
                        onClick = onBackToRemote
                    )
                }
                HeaderIconCircleButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "Scan for Euthopiar TV",
                    isLoading = isDiscovering,
                    onClick = onRefreshDiscovery
                )
            }
        }

        // Contextual Handoff Badge when launched from Details or Player
        if (pendingHandoff != null) {
            val epTag = TvCompanionProtocol.formatEpisodeTag(pendingHandoff.seasonNumber, pendingHandoff.episodeNumber)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SlabShape)
                    .padding(start = Dimens.spacing12, end = Dimens.spacing4, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CastConnected,
                    contentDescription = null,
                    tint = SettingsV3Tokens.IconTint,
                    modifier = Modifier.size(Dimens.iconM)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(pendingHandoff.title)
                            if (epTag != null) append(" · $epTag")
                        },
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pair a TV below to start playing",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = SettingsV3Tokens.TextSecondary
                        ),
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = "Dismiss handoff",
                            onClick = onDismissHandoff
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss",
                        tint = SettingsV3Tokens.TextSecondary,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
            }
        }

        // Quick Reconnect Slab for Previously Paired TV
        if (savedTv != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape)
                    .padding(Dimens.spacing16),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(SettingsV3Tokens.well(isAmoled))
                            .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.ControlShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tv,
                            contentDescription = null,
                            tint = SettingsV3Tokens.IconTint,
                            modifier = Modifier.size(Dimens.iconM)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = savedTv.name,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = SettingsV3Tokens.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${savedTv.host}:${savedTv.port} · Paired",
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = SettingsV3Tokens.TextSecondary
                            ).tabularNumbers(),
                            maxLines = 1
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .pressable(
                                enabled = !isConnecting,
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onReconnectSaved
                            )
                            .clip(CircleShape)
                            .background(Color.White, CircleShape)
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = SettingsV3Tokens.DarkInk,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (pendingHandoff != null) "Reconnect & Play" else "Reconnect",
                                style = AppGlassTypography.primaryButton,
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onRequestForgetSaved
                            )
                            .clip(CircleShape)
                            .background(EuthopiarColors.DestructiveSurface, CircleShape)
                            .border(1.dp, EuthopiarColors.Error.copy(alpha = 0.28f), CircleShape)
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Forget",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = EuthopiarColors.DestructiveText
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Discovered Nearby TVs (deduplicated against savedTv)
        Text(
            text = "Nearby TVs on Wi-Fi",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = SettingsV3Tokens.TextSecondary
            ),
            modifier = Modifier.padding(top = Dimens.spacing4)
        )

        if (discoveredTvs.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape)
                    .padding(Dimens.spacing16),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                if (isDiscovering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.iconS),
                        color = SettingsV3Tokens.IconTint,
                        strokeWidth = 1.8.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Tv,
                        contentDescription = null,
                        tint = SettingsV3Tokens.IconTint,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                }
                Text(
                    text = when {
                        isDiscovering -> "Open Euthopiar TV on the same Wi-Fi network…"
                        savedTv != null -> "No other TV found on Wi-Fi. Tap Scan to refresh or enter an IP."
                        else -> "No TV found automatically. Tap Scan above or enter your TV IP manually."
                    },
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = SettingsV3Tokens.TextSecondary
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape)
            ) {
                discoveredTvs.forEachIndexed { idx, tv ->
                    if (idx > 0) {
                        SettingsV3Divider(startIndent = SettingsV3Tokens.DividerIndentWithIcon)
                    }
                    val isSelected = selectedTv?.let { it.host == tv.host && it.port == tv.port } == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .background(if (isSelected) Color.White.copy(alpha = 0.06f) else Color.Transparent)
                            .pressable(
                                scaleDown = 0.99f,
                                role = Role.Button,
                                onClick = { onSelectDiscoveredTv(tv) }
                            )
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tv,
                            contentDescription = null,
                            tint = SettingsV3Tokens.IconTint,
                            modifier = Modifier.size(Dimens.iconM)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tv.name,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.5.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tv.host}:${tv.port}",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = SettingsV3Tokens.TextSecondary
                                ).tabularNumbers(),
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else SettingsV3Tokens.well(isAmoled))
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                                    shape = CircleShape
                                )
                                .padding(horizontal = Dimens.spacing12, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isSelected) "Enter PIN" else "Pair",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Focused 6-Digit PIN Slab when a TV is chosen OR Manual IP is opened
        if (selectedTv != null || showManualEntry) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.slab(isAmoled))
                    .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SlabShape)
                    .padding(Dimens.spacing16),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedTv?.let { "Enter 6-digit PIN on ${it.name}" } ?: "Pair by TV IP & PIN",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedTv != null) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                .clip(SettingsV3Tokens.ControlShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Change selected TV",
                                    onClick = onClearSelectedTv
                                )
                                .padding(horizontal = Dimens.spacing8),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Change",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    color = SettingsV3Tokens.TextSecondary
                                )
                            )
                        }
                    }
                }

                if (showManualEntry || selectedTv == null) {
                    TvCompanionInputField(
                        value = hostInput,
                        onValueChange = onHostInputChange,
                        placeholder = "TV IP (e.g. 192.168.1.42)",
                        keyboardType = KeyboardType.Uri
                    )
                }

                TvPinOtpInput(
                    pin = pinInput,
                    onPinChange = onPinInputChange,
                    onComplete = onPinComplete,
                    onQrUriPasted = onQrUriPasted,
                    autoFocus = selectedTv != null || showManualEntry
                )

                val canPair = hostInput.isNotBlank() && pinInput.length == 6 && !isConnecting
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.buttonHeight)
                        .pressable(
                            enabled = canPair,
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = onPairSubmit
                        )
                        .clip(CircleShape)
                        .background(if (canPair) Color.White else SettingsV3Tokens.well(isAmoled), CircleShape)
                        .border(
                            width = 1.dp,
                            color = if (canPair) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                            shape = CircleShape
                        )
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                    contentAlignment = Alignment.Center
                ) {
                    if (isConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.iconS),
                            color = SettingsV3Tokens.DarkInk,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = if (pendingHandoff != null) "Pair & Play on TV" else "Pair TV",
                            style = AppGlassTypography.primaryButton.copy(
                                color = if (canPair) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextMuted
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Honest pairing tip + >=48dp "Enter IP" toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Open TV's pairing link or paste it into IP/PIN",
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.5.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = Dimens.spacing8)
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (showManualEntry) "Hide IP entry" else "Enter TV IP manually",
                        onClick = onToggleManualEntry
                    )
                    .padding(horizontal = Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (showManualEntry) "Hide IP" else "Enter IP",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = SettingsV3Tokens.TextPrimary
                    )
                )
                Icon(
                    imageVector = if (showManualEntry) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = SettingsV3Tokens.IconTint,
                    modifier = Modifier.size(Dimens.iconS)
                )
            }
        }
    }
}

@Composable
private fun TvRemoteControlView(
    tv: TvDevice,
    isReconnecting: Boolean,
    nowPlaying: TvNowPlayingState?,
    remoteMode: TvRemoteMode,
    pendingHandoff: TvHandoffPayload?,
    availableEpisodes: List<EpisodeItem>,
    episodePlaybackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity>,
    isSendingHandoff: Boolean,
    isPushingAddons: Boolean,
    isPushingDebrid: Boolean,
    onSendCommand: (TvRemoteCommand) -> Unit,
    onSetRemoteMode: (TvRemoteMode) -> Unit,
    onDismissHandoff: () -> Unit,
    onSendHandoff: (TvHandoffPayload) -> Unit,
    onPushConfig: (Boolean, Boolean) -> Unit,
    onSwitchTv: () -> Unit,
    onDisconnect: () -> Unit,
    onRequestForgetTv: () -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val inputFocusedOnTv = nowPlaying?.activeInputFocused == true

    var showKeyboardBar by remember { mutableStateOf(false) }
    var autoShownForInput by remember { mutableStateOf(false) }
    var showSetupDrawer by remember { mutableStateOf(false) }
    var keyboardText by remember { mutableStateOf("") }

    LaunchedEffect(inputFocusedOnTv) {
        if (inputFocusedOnTv && !autoShownForInput) {
            showKeyboardBar = true
            autoShownForInput = true
        } else if (!inputFocusedOnTv) {
            autoShownForInput = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        // 1. Compact Header Row (Status + Name + Keyboard & TV Settings toggle — single Disconnect lives in Connection group)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
        ) {
            TvConnectionStatusDot(isReconnecting = isReconnecting)
            Spacer(modifier = Modifier.width(Dimens.spacing4))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tv.name,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.5.sp,
                        color = SettingsV3Tokens.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isReconnecting) "Reconnecting…" else "${tv.host} · Connected",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = if (isReconnecting) Warning else SettingsV3Tokens.TextSecondary
                    ).tabularNumbers(),
                    maxLines = 1
                )
            }

            Box {
                HeaderIconCircleButton(
                    icon = Icons.Outlined.Keyboard,
                    contentDescription = "TV Keyboard",
                    isActive = showKeyboardBar,
                    onClick = {
                        showKeyboardBar = !showKeyboardBar
                        if (showKeyboardBar) showSetupDrawer = false
                    }
                )
                if (inputFocusedOnTv && !showKeyboardBar) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }
            }

            HeaderIconCircleButton(
                icon = Icons.Outlined.Tune,
                contentDescription = "TV Options",
                isActive = showSetupDrawer,
                onClick = {
                    showSetupDrawer = !showSetupDrawer
                    if (showSetupDrawer) showKeyboardBar = false
                }
            )
        }

        // 2a. Collapsible Phone Keyboard Input
        AnimatedVisibility(
            visible = showKeyboardBar,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter)) + expandVertically(),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit)) + shrinkVertically()
        ) {
            val sendText = {
                val text = keyboardText
                if (text.isNotEmpty()) {
                    onSendCommand(TvRemoteCommand("text_input", text = text))
                    keyboardText = ""
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .clip(SettingsV3Tokens.SlabShape)
                    .background(SettingsV3Tokens.well(isAmoled))
                    .border(
                        width = 1.dp,
                        color = if (inputFocusedOnTv) Color.White.copy(alpha = 0.55f)
                        else SettingsV3Tokens.HairlineStrong,
                        shape = SettingsV3Tokens.SlabShape
                    )
                    .padding(start = Dimens.spacing12, end = Dimens.spacing4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (keyboardText.isEmpty()) {
                        Text(
                            text = nowPlaying?.currentInputHint?.ifBlank { null } ?: "Type text to send to TV…",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 13.5.sp,
                                color = SettingsV3Tokens.TextMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = keyboardText,
                        onValueChange = { keyboardText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendText() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .pressable(
                            enabled = keyboardText.isNotEmpty(),
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = "Send text to TV",
                            onClick = sendText
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(SettingsV3Tokens.ControlShape)
                            .background(
                                if (keyboardText.isNotEmpty()) Color.White
                                else SettingsV3Tokens.slab(isAmoled)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Send text to TV",
                            tint = if (keyboardText.isNotEmpty()) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextMuted,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                    }
                }
            }
        }

        // 2b. Clean V3 Options Drawer: Sync / Connection / Danger (single Disconnect, safe Forget TV? confirm)
        AnimatedVisibility(
            visible = showSetupDrawer,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter)) + expandVertically(),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit)) + shrinkVertically()
        ) {
            val busy = isPushingAddons || isPushingDebrid
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                // Sync group
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TvOptionsGroupLabel("Sync")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        RemoteActionPill(
                            icon = Icons.Outlined.Extension,
                            label = "Push addons",
                            enabled = !busy,
                            isLoading = isPushingAddons,
                            onClick = { onPushConfig(true, false) },
                            modifier = Modifier.weight(1f)
                        )
                        RemoteActionPill(
                            icon = Icons.Outlined.Key,
                            label = "Push Debrid",
                            enabled = !busy,
                            isLoading = isPushingDebrid,
                            onClick = { onPushConfig(false, true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Connection group
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TvOptionsGroupLabel("Connection")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        CompactTextPill(
                            label = "Switch TV",
                            icon = Icons.Outlined.SwapHoriz,
                            onClick = onSwitchTv,
                            modifier = Modifier.weight(1f)
                        )
                        CompactTextPill(
                            label = "Disconnect",
                            icon = Icons.Outlined.LinkOff,
                            onClick = onDisconnect,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Danger group
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TvOptionsGroupLabel("Danger")
                    CompactTextPill(
                        label = "Forget TV",
                        icon = Icons.Outlined.DeleteOutline,
                        isDestructive = true,
                        onClick = onRequestForgetTv,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Episode / Media Handoff Card (auto-hides on send or dismiss)
        AnimatedVisibility(
            visible = pendingHandoff != null,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + expandVertically(),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint)) + shrinkVertically()
        ) {
            if (pendingHandoff != null) {
                TvHandoffSelectorCard(
                    tvName = tv.name,
                    initialHandoff = pendingHandoff,
                    availableEpisodes = availableEpisodes,
                    episodePlaybackMap = episodePlaybackMap,
                    isSending = isSendingHandoff,
                    onDismiss = onDismissHandoff,
                    onSendHandoff = onSendHandoff
                )
            }
        }

        // 4. Architectural Now Playing Artwork Card (when TV is playing)
        val activeTitle = nowPlaying?.title?.takeIf { it.isNotBlank() }
        var lastNowPlaying by remember { mutableStateOf<TvNowPlayingState?>(null) }
        if (activeTitle != null && nowPlaying != null) {
            lastNowPlaying = nowPlaying
        }

        AnimatedVisibility(
            visible = activeTitle != null && nowPlaying != null,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + expandVertically(),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint)) + shrinkVertically()
        ) {
            val np = lastNowPlaying
            val npTitle = np?.title?.takeIf { it.isNotBlank() }
            if (np != null && npTitle != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SettingsV3Tokens.SlabShape)
                        .background(SettingsV3Tokens.slab(isAmoled))
                        .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SlabShape)
                        .padding(Dimens.spacing12),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 48.dp, height = 68.dp)
                                .clip(SettingsV3Tokens.ControlShape)
                                .background(SettingsV3Tokens.well(isAmoled))
                                .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.ControlShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!np.posterUrl.isNullOrBlank()) {
                                AppAsyncImage(
                                    model = np.posterUrl,
                                    contentDescription = npTitle,
                                    titleForFallback = npTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Tv,
                                    contentDescription = null,
                                    tint = SettingsV3Tokens.TextMuted,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = npTitle,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    lineHeight = 19.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val epLine = TvCompanionProtocol.formatEpisodeTag(np.seasonNumber, np.episodeNumber)
                            if (epLine != null || !np.episodeTitle.isNullOrBlank()) {
                                Text(
                                    text = listOfNotNull(epLine, np.episodeTitle?.takeIf { it.isNotBlank() }).joinToString(" · "),
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 12.sp,
                                        color = SettingsV3Tokens.TextSecondary
                                    ).tabularNumbers(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (np.durationMs > 0L) {
                                val fraction = (np.positionMs.toFloat() / np.durationMs.toFloat()).coerceIn(0f, 1f)
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                ) {
                                    if (fraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .graphicsLayer {
                                                    scaleX = fraction
                                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                                }
                                                .clip(CircleShape)
                                                .background(Color.White)
                                        )
                                    }
                                }
                                Text(
                                    text = "${formatTimecode(np.positionMs)} / ${formatTimecode(np.durationMs)}",
                                    style = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = SettingsV3Tokens.TextMuted
                                    ).tabularNumbers(),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val hasEp = np.seasonNumber != null && np.episodeNumber != null
                        if (hasEp) {
                            MiniTransportButton(
                                icon = Icons.Outlined.SkipPrevious,
                                contentDescription = "Previous episode",
                                onClick = { onSendCommand(TvRemoteCommand("prev_episode")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        MiniTransportButton(
                            icon = Icons.Outlined.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            onClick = { onSendCommand(TvRemoteCommand("seek_relative", valueMs = -10_000L)) },
                            modifier = Modifier.weight(1f)
                        )
                        MiniTransportButton(
                            icon = Icons.Outlined.Stop,
                            contentDescription = "Stop",
                            onClick = { onSendCommand(TvRemoteCommand("stop")) },
                            modifier = Modifier.weight(1f)
                        )
                        MiniTransportButton(
                            icon = Icons.Outlined.Forward10,
                            contentDescription = "Forward 10 seconds",
                            onClick = { onSendCommand(TvRemoteCommand("seek_relative", valueMs = 10_000L)) },
                            modifier = Modifier.weight(1f)
                        )
                        if (hasEp) {
                            MiniTransportButton(
                                icon = Icons.Outlined.SkipNext,
                                contentDescription = "Next episode",
                                onClick = { onSendCommand(TvRemoteCommand("next_episode")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 5. Center Hero Navigation Area: Mode Toggle + Sculpted Circular D-Pad OR Touchpad (exact 228dp match)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            TvRemoteModeToggle(
                mode = remoteMode,
                onModeSelected = onSetRemoteMode
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = remoteMode,
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        if (reduceMotion) EnterTransition.None.togetherWith(ExitTransition.None)
                        else fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
                            .togetherWith(fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint)))
                    },
                    label = "navSurfaceSwitch"
                ) { mode ->
                    if (mode == TvRemoteMode.DPAD) {
                        SculptedCircularDPad(
                            onDirection = { cmd -> onSendCommand(TvRemoteCommand(cmd)) },
                            onSelect = { onSendCommand(TvRemoteCommand("dpad_center")) }
                        )
                    } else {
                        GestureTrackpadSurface(
                            onDirection = { cmd -> onSendCommand(TvRemoteCommand(cmd)) },
                            onSelect = { onSendCommand(TvRemoteCommand("dpad_center")) }
                        )
                    }
                }
            }
        }

        // 6. Primary Thumb Row: Back · Play/Pause · Home
        val isTvPlaying = nowPlaying?.isPlaying == true
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteCircleButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                size = 56.dp,
                onClick = { onSendCommand(TvRemoteCommand("back")) }
            )

            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(56.dp)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = if (isTvPlaying) "Pause TV" else "Play TV",
                        onClick = { onSendCommand(TvRemoteCommand(if (isTvPlaying) "pause" else "play")) }
                    )
                    .clip(CircleShape)
                    .background(Color.White, CircleShape)
                    .border(1.dp, Color.Black.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTvPlaying) LucideIcons.Pause else LucideIcons.Play,
                    contentDescription = if (isTvPlaying) "Pause TV" else "Play TV",
                    tint = SettingsV3Tokens.DarkInk,
                    modifier = Modifier.size(Dimens.iconL)
                )
            }

            RemoteCircleButton(
                icon = Icons.Outlined.Home,
                contentDescription = "Home",
                size = 56.dp,
                onClick = { onSendCommand(TvRemoteCommand("home")) }
            )
        }

        // 7. Volume Rocker + Menu Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            TvVolumeRockerBar(
                onCommand = { cmd -> onSendCommand(TvRemoteCommand(cmd)) },
                modifier = Modifier.weight(1f)
            )
            RemoteCircleButton(
                icon = Icons.Outlined.MoreHoriz,
                contentDescription = "TV Menu",
                size = 52.dp,
                onClick = { onSendCommand(TvRemoteCommand("menu")) }
            )
        }
    }
}

@Composable
private fun TvOptionsGroupLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = AppFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = SettingsV3Tokens.TextSecondary
        ),
        modifier = Modifier.padding(horizontal = Dimens.spacing4)
    )
}

@Composable
private fun TvConnectionStatusDot(isReconnecting: Boolean) {
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (isReconnecting && !reduceMotion) {
        val pulseTransition = rememberInfiniteTransition(label = "tvStatusPulse")
        val animatedAlpha by pulseTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "pulseAlpha"
        )
        animatedAlpha
    } else {
        1f
    }
    Box(
        modifier = Modifier
            .size(Dimens.spacing8)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(if (isReconnecting) Warning else EuthopiarColors.Success)
    )
}

@Composable
private fun TvHandoffSelectorCard(
    tvName: String,
    initialHandoff: TvHandoffPayload,
    availableEpisodes: List<EpisodeItem>,
    episodePlaybackMap: Map<Pair<Int, Int>, PlaybackHistoryEntity>,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSendHandoff: (TvHandoffPayload) -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    val seasons = remember(availableEpisodes) {
        availableEpisodes.map { it.seasonNumber }.distinct().sorted()
    }
    var selectedSeason by remember(initialHandoff.mediaId, initialHandoff.seasonNumber) {
        mutableIntStateOf(initialHandoff.seasonNumber ?: seasons.firstOrNull() ?: 1)
    }
    val seasonEpisodes = remember(availableEpisodes, selectedSeason) {
        availableEpisodes.filter { it.seasonNumber == selectedSeason }
    }
    var selectedEpisode by remember(initialHandoff.mediaId, initialHandoff.seasonNumber, initialHandoff.episodeNumber) {
        mutableStateOf(
            availableEpisodes.firstOrNull {
                it.seasonNumber == initialHandoff.seasonNumber && it.episodeNumber == initialHandoff.episodeNumber
            } ?: seasonEpisodes.firstOrNull()
        )
    }

    val effectivePayload = remember(initialHandoff, selectedEpisode, episodePlaybackMap) {
        val ep = selectedEpisode
        if (ep != null) {
            val savedProg = episodePlaybackMap[ep.seasonNumber to ep.episodeNumber]
            val useInitialPos = ep.seasonNumber == initialHandoff.seasonNumber &&
                ep.episodeNumber == initialHandoff.episodeNumber &&
                initialHandoff.positionMs > 0L
            initialHandoff.copy(
                episodeData = ep.data,
                episodeTitle = ep.title,
                seasonNumber = ep.seasonNumber,
                episodeNumber = ep.episodeNumber,
                positionMs = if (useInitialPos) initialHandoff.positionMs else (savedProg?.currentPositionMs ?: 0L),
                durationMs = if (useInitialPos) initialHandoff.durationMs else (savedProg?.durationMs ?: 0L),
                // Clear phone-resolved single-episode URL if user switched to another episode inside the sheet
                streamUrl = if (ep.seasonNumber == initialHandoff.seasonNumber && ep.episodeNumber == initialHandoff.episodeNumber) {
                    initialHandoff.streamUrl
                } else null
            )
        } else {
            initialHandoff
        }
    }

    val epTag = TvCompanionProtocol.formatEpisodeTag(effectivePayload.seasonNumber, effectivePayload.episodeNumber)
    val resumeLabel = if (effectivePayload.positionMs > 5_000L) {
        " · Resumes ${formatTimecode(effectivePayload.positionMs)}"
    } else ""

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsV3Tokens.SlabShape)
            .background(SettingsV3Tokens.slab(isAmoled))
            .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SlabShape)
            .padding(Dimens.spacing12),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(effectivePayload.title)
                        if (epTag != null) append(" · $epTag")
                        append(resumeLabel)
                    },
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        color = SettingsV3Tokens.TextPrimary
                    ).tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                effectivePayload.episodeTitle?.takeIf { it.isNotBlank() }?.let { epTitle ->
                    Text(
                        text = epTitle,
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = SettingsV3Tokens.TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(Dimens.minTouchTarget)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = "Dismiss handoff card",
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = SettingsV3Tokens.TextSecondary,
                    modifier = Modifier.size(Dimens.iconS)
                )
            }
        }

        if (availableEpisodes.isNotEmpty()) {
            if (seasons.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(seasons) { s ->
                        val active = s == selectedSeason
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                .clickable(
                                    role = Role.Tab,
                                    onClickLabel = "Season $s",
                                    onClick = {
                                        selectedSeason = s
                                        selectedEpisode = availableEpisodes.firstOrNull { it.seasonNumber == s }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) Color.White else SettingsV3Tokens.well(isAmoled))
                                    .border(
                                        width = 1.dp,
                                        color = if (active) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Season $s",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = if (active) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary
                                    ).tabularNumbers()
                                )
                            }
                        }
                    }
                }
            }

            if (seasonEpisodes.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val active = selectedEpisode?.id == ep.id ||
                            (selectedEpisode?.seasonNumber == ep.seasonNumber && selectedEpisode?.episodeNumber == ep.episodeNumber)
                        val history = episodePlaybackMap[ep.seasonNumber to ep.episodeNumber]
                        val isCompleted = history?.isCompleted == true
                        val hasProgress = !isCompleted && (history?.currentPositionMs ?: 0L) > 5_000L
                        val a11ySuffix = when {
                            isCompleted -> ", watched"
                            hasProgress -> ", in progress"
                            else -> ""
                        }

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                .semantics {
                                    contentDescription = "Episode ${ep.episodeNumber}$a11ySuffix"
                                }
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { selectedEpisode = ep }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 44.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color.White else SettingsV3Tokens.well(isAmoled))
                                    .border(
                                        width = 1.dp,
                                        color = if (active) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "E${ep.episodeNumber}",
                                        style = TextStyle(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (active) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary
                                        ).tabularNumbers()
                                    )
                                    if (isCompleted || hasProgress) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isCompleted && active -> SettingsV3Tokens.DarkInk
                                                        isCompleted -> EuthopiarColors.Success
                                                        active -> SettingsV3Tokens.DarkInk.copy(alpha = 0.55f)
                                                        else -> Color.White.copy(alpha = 0.65f)
                                                    }
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.buttonHeight)
                .pressable(
                    enabled = !isSending,
                    scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                    role = Role.Button,
                    onClick = { onSendHandoff(effectivePayload) }
                )
                .clip(CircleShape)
                .background(Color.White, CircleShape)
                .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
            contentAlignment = Alignment.Center
        ) {
            if (isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconS),
                    color = SettingsV3Tokens.DarkInk,
                    strokeWidth = 2.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CastConnected,
                        contentDescription = null,
                        tint = SettingsV3Tokens.DarkInk,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                    Text(
                        text = if (epTag != null) "Play $epTag on $tvName" else "Play on $tvName",
                        style = AppGlassTypography.primaryButton,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderIconCircleButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean = false,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    Box(
        modifier = Modifier
            .size(Dimens.minTouchTarget)
            .pressable(
                enabled = !isLoading,
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (isActive) Color.White else SettingsV3Tokens.slab(isAmoled))
                .border(
                    width = 1.dp,
                    color = if (isActive) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconS),
                    color = SettingsV3Tokens.IconTint,
                    strokeWidth = 1.8.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isActive) SettingsV3Tokens.DarkInk else SettingsV3Tokens.IconTint,
                    modifier = Modifier.size(Dimens.iconS)
                )
            }
        }
    }
}

@Composable
private fun RemoteCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    Box(
        modifier = Modifier
            .size(size)
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .clip(CircleShape)
            .background(SettingsV3Tokens.slab(isAmoled), CircleShape)
            .border(1.dp, SettingsV3Tokens.HairlineStrong, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = SettingsV3Tokens.IconTint,
            modifier = Modifier.size(Dimens.iconL)
        )
    }
}

@Composable
private fun MiniTransportButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .clip(CircleShape)
            .background(SettingsV3Tokens.well(isAmoled), CircleShape)
            .border(1.dp, SettingsV3Tokens.HairlineStrong, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = SettingsV3Tokens.IconTint,
            modifier = Modifier.size(Dimens.iconM)
        )
    }
}

@Composable
private fun CompactTextPill(
    label: String,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .clip(SettingsV3Tokens.ControlShape)
            .background(
                if (isDestructive) EuthopiarColors.DestructiveSurface
                else SettingsV3Tokens.slab(isAmoled),
                SettingsV3Tokens.ControlShape
            )
            .border(
                width = 1.dp,
                color = if (isDestructive) EuthopiarColors.Error.copy(alpha = 0.28f)
                else SettingsV3Tokens.HairlineStrong,
                shape = SettingsV3Tokens.ControlShape
            )
            .padding(horizontal = Dimens.spacing12),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) EuthopiarColors.DestructiveText else SettingsV3Tokens.IconTint,
                modifier = Modifier.size(Dimens.iconS)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = if (isDestructive) EuthopiarColors.DestructiveText else SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvCompanionInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val isAmoled = LocalAmoledMode.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .clip(SettingsV3Tokens.SearchShape)
            .background(SettingsV3Tokens.well(isAmoled))
            .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SearchShape)
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 13.5.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                color = SettingsV3Tokens.TextPrimary
            ).tabularNumbers(),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RemoteActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val isAmoled = LocalAmoledMode.current
    Row(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pressable(
                enabled = enabled && !isLoading,
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .clip(SettingsV3Tokens.ControlShape)
            .background(SettingsV3Tokens.slab(isAmoled), SettingsV3Tokens.ControlShape)
            .border(1.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.ControlShape)
            .padding(horizontal = Dimens.spacing12, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.iconS),
                color = SettingsV3Tokens.IconTint,
                strokeWidth = 1.8.dp
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SettingsV3Tokens.IconTint,
                modifier = Modifier.size(Dimens.iconS)
            )
        }
        Spacer(modifier = Modifier.width(Dimens.spacing8))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
