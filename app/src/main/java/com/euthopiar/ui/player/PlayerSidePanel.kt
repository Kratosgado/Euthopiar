package com.euthopiar.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.player.subtitles.SubtitlePreset
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.HairlineWidth
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.tabularNumbers

enum class PlayerSidePanelType {
    NONE,
    SPEED,
    AUDIO_SUBTITLES,
    AUDIO,
    SUBTITLES,
    SETTINGS,
    SLEEP_TIMER,
    SOURCES,
    VIDEO_QUALITY
}

enum class SidePanelTab(val label: String) {
    AUDIO_SUBTITLES("Audio & Subtitles"),
    VIDEO_QUALITY("Video Quality"),
    STREAM_SOURCES("Stream Sources"),
    SPEED("Speed"),
    SLEEP_TIMER("Sleep Timer")
}

/**
 * Landscape Side Panel (Section 4.1).
 *
 * - Right-edge drawer: 360 dp width (or 45% screen width if narrow), full height, respecting insets.
 * - Sheet glass from tokens, hairline on left edge, 28 dp corners on the two left corners.
 * - Video remains visible to the left with a 30% black scrim over it (tap scrim or back closes).
 * - Header: scrollable tab row (13 sp medium) with 2 dp white underline for selected tab.
 * - Content: hairline-divided rows (>= 56 dp height, 16 dp side padding), no boxed rows.
 * - Selected row shows a 20 dp solid white circle with dark check on the right.
 * - Section labels: 11 sp uppercase, wide spacing, white 45%.
 * - Motion: enter 40 dp slide in + fade (320 ms ease-out), scrim in 240 ms; exit 240 ms ease-in.
 * - Tab crossfade: 180 ms. Row stagger: 40 ms for first 6 rows.
 */
@Composable
fun PlayerSidePanel(
    activePanel: PlayerSidePanelType,
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    audioTracks: List<AudioTrackOption>,
    selectedAudioTrack: AudioTrackOption,
    onSelectAudioTrack: (AudioTrackOption) -> Unit,
    dialogueBoostLevel: DialogueBoostLevel = DialogueBoostLevel.OFF,
    onSelectDialogueBoost: (DialogueBoostLevel) -> Unit = {},
    isNightModeDrcEnabled: Boolean = false,
    onToggleNightModeDrc: (Boolean) -> Unit = {},
    selectedSleepTimer: SleepTimerOption = SleepTimerOption.OFF,
    sleepTimerRemainingSeconds: Int? = null,
    onSelectSleepTimer: (SleepTimerOption) -> Unit = {},
    subtitles: List<SubtitleOption>,
    selectedSubtitle: SubtitleOption,
    onSelectSubtitle: (SubtitleOption) -> Unit,
    subtitleOffsetMs: Long = 0L,
    onAdjustSubtitleOffset: (Long) -> Unit = {},
    onResetSubtitleOffset: () -> Unit = {},
    isSearchingExternalSubtitles: Boolean = false,
    onSearchExternalSubtitles: () -> Unit = {},
    subtitleSizeSp: Int = 18,
    subtitleColor: String = "WHITE",
    subtitleBackgroundEnabled: Boolean = false,
    subtitleOutline: Boolean = true,
    onApplySubtitlePreset: (SubtitlePreset) -> Unit = {},
    isSearchingStreams: Boolean = false,
    servers: List<ServerSourceOption>,
    selectedServer: ServerSourceOption?,
    onSelectServer: (ServerSourceOption) -> Unit,
    onDownloadServer: ((ServerSourceOption) -> Unit)? = null,
    qualities: List<VideoQualityOption>,
    selectedQuality: VideoQualityOption? = null,
    onSelectQuality: (VideoQualityOption) -> Unit,
    aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    onSelectAspectRatio: (AspectRatioMode) -> Unit = {},
    videoDecoderMode: VideoDecoderMode = VideoDecoderMode.AUTO,
    activeVideoDecoderName: String? = null,
    onSelectVideoDecoderMode: (VideoDecoderMode) -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    isPipSupported: Boolean = false,
    onEnterPip: () -> Unit = {},
    onLockScreen: () -> Unit = {},
    seekIntervalSeconds: Int = 10,
    onSelectSeekInterval: (Int) -> Unit = {},
    smartFailoverEnabled: Boolean = false,
    onToggleSmartFailover: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (activePanel == PlayerSidePanelType.NONE) return

    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.toFloat()
    val drawerWidth = PlayerMotionMath.calculateDrawerWidth(screenWidthDp).dp

    val activeTitle = when (activePanel) {
        PlayerSidePanelType.AUDIO -> "Audio Tracks"
        PlayerSidePanelType.SUBTITLES -> "Subtitles"
        PlayerSidePanelType.AUDIO_SUBTITLES -> "Audio & Subtitles"
        PlayerSidePanelType.SOURCES -> "Sources"
        PlayerSidePanelType.SPEED -> "Playback Speed"
        PlayerSidePanelType.SETTINGS -> "Player Settings"
        PlayerSidePanelType.SLEEP_TIMER -> "Sleep Timer"
        PlayerSidePanelType.VIDEO_QUALITY -> "Video Quality"
        else -> "Options"
    }

    val activeIconRes = when (activePanel) {
        PlayerSidePanelType.AUDIO -> R.drawable.ic_player_audio
        PlayerSidePanelType.SUBTITLES -> R.drawable.ic_player_subtitles
        PlayerSidePanelType.AUDIO_SUBTITLES -> R.drawable.ic_player_audio
        PlayerSidePanelType.SOURCES -> R.drawable.ic_player_sources
        PlayerSidePanelType.SPEED -> R.drawable.ic_player_speed
        PlayerSidePanelType.SETTINGS -> R.drawable.ic_player_tuning
        PlayerSidePanelType.SLEEP_TIMER -> R.drawable.ic_player_tuning
        PlayerSidePanelType.VIDEO_QUALITY -> R.drawable.ic_quality_fhd
        else -> R.drawable.ic_player_tuning
    }

    BackHandler { onDismiss() }

    Box(modifier = modifier.fillMaxSize()) {
        // Scrim over video (30% black). Tapping scrim dismisses panel.
        AnimatedVisibility(
            visible = activePanel != PlayerSidePanelType.NONE,
            enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else PlayerTokens.SidePanelScrimFadeMs)),
            exit = fadeOut(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeOutMs else PlayerTokens.SidePanelScrimFadeMs))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayerTokens.SidePanelScrim)
                    .pointerInput(Unit) {
                        detectTapGestures { onDismiss() }
                    }
            )
        }

        // Right-Edge Drawer
        AnimatedVisibility(
            visible = activePanel != PlayerSidePanelType.NONE,
            enter = if (reduceMotion) {
                fadeIn(tween(PlayerTokens.ReduceMotionFadeInMs))
            } else {
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = tween(PlayerTokens.SidePanelEnterMs, easing = PlayerTokens.EaseOut)
                ) + fadeIn(tween(PlayerTokens.SidePanelEnterMs, easing = PlayerTokens.EaseOut))
            },
            exit = if (reduceMotion) {
                fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
            } else {
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(PlayerTokens.SidePanelExitMs, easing = PlayerTokens.EaseIn)
                ) + fadeOut(tween(PlayerTokens.SidePanelExitMs, easing = PlayerTokens.EaseIn))
            },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .sheetGlass(shape = PlayerTokens.RadiusSidePanel, border = false)
                    .sheetLeftHairline()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = Dimens.spacing16,
                                start = Dimens.spacing20,
                                end = Dimens.spacing12,
                                bottom = Dimens.spacing12
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                            modifier = Modifier.weight(1f).padding(end = Dimens.spacing8)
                        ) {
                            Icon(
                                painter = painterResource(id = activeIconRes),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Text(
                                text = activeTitle,
                                style = PlayerTokens.SheetHeadline.copy(fontSize = 20.sp, lineHeight = 24.sp),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val closePanelPressState = rememberLiquidPressState()
                        val closePanelPressProgress = animateLiquidPressProgress(closePanelPressState.isPressed)
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .playerPressable(
                                    pressState = closePanelPressState,
                                    liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                                    role = Role.Button,
                                    onClickLabel = "Close",
                                    onClick = onDismiss
                                )
                                .tvFocusable(shape = PlayerTokens.RadiusCircle),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.chipHeight)
                                    .videoOverlayGlass(
                                        shape = PlayerTokens.RadiusCircle,
                                        pressState = closePanelPressState,
                                        pressProgress = closePanelPressProgress
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                    modifier = Modifier.size(Dimens.iconM)
                                )
                            }
                        }
                    }

                    // Hairline under header
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HairlineWidth)
                            .background(EuthopiarColors.HairlineDivider)
                    )

                    // Dedicated panel content (NO global multi-tab strip!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        when (activePanel) {
                            PlayerSidePanelType.AUDIO -> {
                                AudioOnlyTabContent(
                                    audioTracks = audioTracks,
                                    selectedAudioTrack = selectedAudioTrack,
                                    onSelectAudioTrack = onSelectAudioTrack,
                                    dialogueBoostLevel = dialogueBoostLevel,
                                    onSelectDialogueBoost = onSelectDialogueBoost,
                                    isNightModeDrcEnabled = isNightModeDrcEnabled,
                                    onToggleNightModeDrc = onToggleNightModeDrc
                                )
                            }
                            PlayerSidePanelType.SUBTITLES -> {
                                SubtitlesOnlyTabContent(
                                    subtitles = subtitles,
                                    selectedSubtitle = selectedSubtitle,
                                    onSelectSubtitle = onSelectSubtitle,
                                    subtitleOffsetMs = subtitleOffsetMs,
                                    onAdjustSubtitleOffset = onAdjustSubtitleOffset,
                                    onResetSubtitleOffset = onResetSubtitleOffset,
                                    isSearchingExternalSubtitles = isSearchingExternalSubtitles,
                                    onSearchExternalSubtitles = onSearchExternalSubtitles
                                )
                            }
                            PlayerSidePanelType.AUDIO_SUBTITLES -> {
                                AudioSubtitlesTabContent(
                                    audioTracks = audioTracks,
                                    selectedAudioTrack = selectedAudioTrack,
                                    onSelectAudioTrack = onSelectAudioTrack,
                                    subtitles = subtitles,
                                    selectedSubtitle = selectedSubtitle,
                                    onSelectSubtitle = onSelectSubtitle,
                                    subtitleOffsetMs = subtitleOffsetMs,
                                    onAdjustSubtitleOffset = onAdjustSubtitleOffset,
                                    onResetSubtitleOffset = onResetSubtitleOffset
                                )
                            }
                            PlayerSidePanelType.SOURCES -> {
                                SourcesListContent(
                                    servers = servers,
                                    selectedServer = selectedServer,
                                    isSearching = isSearchingStreams,
                                    onSelectServer = { server ->
                                        onSelectServer(server)
                                        onDismiss()
                                    },
                                    onDownloadServer = onDownloadServer
                                )
                            }
                            PlayerSidePanelType.SPEED -> {
                                SpeedTabContent(
                                    playbackSpeed = playbackSpeed,
                                    onSelectSpeed = onSelectSpeed
                                )
                            }
                            PlayerSidePanelType.SETTINGS -> {
                                PlayerSettingsPanelContent(
                                    aspectRatioMode = aspectRatioMode,
                                    onSelectAspectRatio = onSelectAspectRatio,
                                    videoDecoderMode = videoDecoderMode,
                                    activeVideoDecoderName = activeVideoDecoderName,
                                    onSelectVideoDecoderMode = onSelectVideoDecoderMode,
                                    onOpenSleepTimer = onOpenSleepTimer,
                                    isPipSupported = isPipSupported,
                                    onEnterPip = onEnterPip,
                                    onLockScreen = onLockScreen,
                                    seekIntervalSeconds = seekIntervalSeconds,
                                    onSelectSeekInterval = onSelectSeekInterval,
                                    smartFailoverEnabled = smartFailoverEnabled,
                                    onToggleSmartFailover = onToggleSmartFailover,
                                    dialogueBoostLevel = dialogueBoostLevel,
                                    onSelectDialogueBoost = onSelectDialogueBoost,
                                    isNightModeDrcEnabled = isNightModeDrcEnabled,
                                    onToggleNightModeDrc = onToggleNightModeDrc
                                )
                            }
                            PlayerSidePanelType.SLEEP_TIMER -> {
                                SleepTimerTabContent(
                                    selectedSleepTimer = selectedSleepTimer,
                                    sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
                                    onSelectSleepTimer = onSelectSleepTimer
                                )
                            }
                            PlayerSidePanelType.VIDEO_QUALITY -> {
                                QualityTabContent(
                                    qualities = qualities,
                                    selectedQuality = selectedQuality ?: VideoQualityOption("auto", "Auto (Adaptive)", isAuto = true),
                                    onSelectQuality = onSelectQuality
                                )
                            }
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Audio Only Tab Content with generous breathing room.
 * Minimum row height 62dp, 20dp padding, Dialogue Boost & Night Mode DRC sections.
 */
@Composable
private fun AudioOnlyTabContent(
    audioTracks: List<AudioTrackOption>,
    selectedAudioTrack: AudioTrackOption,
    onSelectAudioTrack: (AudioTrackOption) -> Unit,
    dialogueBoostLevel: DialogueBoostLevel,
    onSelectDialogueBoost: (DialogueBoostLevel) -> Unit,
    isNightModeDrcEnabled: Boolean,
    onToggleNightModeDrc: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Section: Audio tracks
        item {
            Text(
                text = "Audio tracks",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }
        val displayTracks = audioTracks.filter { it.displayName.isNotBlank() && !it.displayName.contains("Track -1", ignoreCase = true) }
        if (displayTracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing24),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No additional audio tracks found",
                        style = PlayerTokens.SheetSubtitle,
                        color = EuthopiarColors.TextWhite72
                    )
                }
            }
        } else {
            itemsIndexed(displayTracks) { idx, track ->
                val isSelected = track.id == selectedAudioTrack.id
                DrawerSelectionRow(
                    title = track.displayName,
                    meta = if (track.isAuto) "Default Track" else null,
                    isSelected = isSelected,
                    onClick = { onSelectAudioTrack(track) }
                )
            }
        }

        // Section: Audio enhancements
        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Audio enhancements",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing12, bottom = Dimens.spacing8)
            )
        }

        // Dialogue Boost Selection Row (Section 3.5)
        item {
            ResponsiveDialogueBoostControl(
                selectedLevel = dialogueBoostLevel,
                onSelectLevel = onSelectDialogueBoost
            )
        }

        // Night Mode DRC Row
        item {
            DrawerActionToggleRow(
                title = "Night Mode DRC",
                subtitle = "Compresses dynamic range so loud sounds are tempered",
                checked = isNightModeDrcEnabled,
                onCheckedChange = onToggleNightModeDrc
            )
        }
    }
}

/**
 * Dedicated Subtitles Only Tab Content.
 */
@Composable
private fun SubtitlesOnlyTabContent(
    subtitles: List<SubtitleOption>,
    selectedSubtitle: SubtitleOption,
    onSelectSubtitle: (SubtitleOption) -> Unit,
    subtitleOffsetMs: Long,
    onAdjustSubtitleOffset: (Long) -> Unit,
    onResetSubtitleOffset: () -> Unit,
    isSearchingExternalSubtitles: Boolean,
    onSearchExternalSubtitles: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Subtitles",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }

        val isOffSelected = selectedSubtitle.id == "off" || selectedSubtitle.label.equals("Off", ignoreCase = true)
        item {
            DrawerSelectionRow(
                title = "Off",
                meta = "Disable subtitles",
                isSelected = isOffSelected,
                onClick = { onSelectSubtitle(SubtitleOption("off", "Off")) }
            )
        }

        val displaySubs = subtitles.filter { it.id != "off" && !it.label.equals("Off", ignoreCase = true) }
        itemsIndexed(displaySubs) { idx, sub ->
            val isSelected = sub.id == selectedSubtitle.id
            DrawerSelectionRow(
                title = sub.label,
                meta = sub.language ?: "Subtitles",
                isSelected = isSelected,
                onClick = { onSelectSubtitle(sub) }
            )
        }

        // Online Subtitle Search Button (48dp touch height)
        item {
            val searchSubPressState = rememberLiquidPressState()
            val searchSubPressProgress = animateLiquidPressProgress(searchSubPressState.isPressed)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing12)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(Dimens.buttonHeight)
                        .playerPressable(
                            pressState = searchSubPressState,
                            role = Role.Button,
                            onClickLabel = "Search Online Subtitles",
                            onClick = onSearchExternalSubtitles
                        )
                        .tvFocusable(shape = PlayerTokens.RadiusPill)
                        .videoOverlayGlass(
                            shape = PlayerTokens.RadiusPill,
                            pressState = searchSubPressState,
                            pressProgress = searchSubPressProgress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSearchingExternalSubtitles) {
                        BufferingSpinnerArc(modifier = Modifier.size(Dimens.iconM))
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_player_subtitles),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Text(
                                text = "Search Online Subtitles",
                                style = PlayerTokens.PillText,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Subtitle Sync / Delay Adjustment
        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Subtitle synchronization",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing8, bottom = Dimens.spacing8)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Offset",
                        style = PlayerTokens.RowTitle
                    )
                    Text(
                        text = if (subtitleOffsetMs == 0L) "0 ms" else "${subtitleOffsetMs} ms",
                        style = PlayerTokens.Timecode,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    listOf(
                        "-250ms" to { onAdjustSubtitleOffset(-250L) },
                        "-50ms" to { onAdjustSubtitleOffset(-50L) },
                        "Reset" to onResetSubtitleOffset,
                        "+50ms" to { onAdjustSubtitleOffset(50L) },
                        "+250ms" to { onAdjustSubtitleOffset(250L) }
                    ).forEach { (label, action) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(Dimens.minTouchTarget)
                                .playerPressable(role = Role.Button, onClickLabel = label, onClick = action),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.chipHeight)
                                    .videoOverlayGlass(shape = PlayerTokens.RadiusPill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = PlayerTokens.PillText.copy(fontSize = 11.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20)
                    .height(HairlineWidth)
                    .background(EuthopiarColors.HairlineDivider)
            )
        }
    }
}

/**
 * Audio & Subtitles Tab Content.
 */
@Composable
private fun AudioSubtitlesTabContent(
    audioTracks: List<AudioTrackOption>,
    selectedAudioTrack: AudioTrackOption,
    onSelectAudioTrack: (AudioTrackOption) -> Unit,
    subtitles: List<SubtitleOption>,
    selectedSubtitle: SubtitleOption,
    onSelectSubtitle: (SubtitleOption) -> Unit,
    subtitleOffsetMs: Long,
    onAdjustSubtitleOffset: (Long) -> Unit,
    onResetSubtitleOffset: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Audio",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }
        val displayTracks = audioTracks.filter { it.displayName.isNotBlank() && !it.displayName.contains("Track -1", ignoreCase = true) }
        itemsIndexed(displayTracks) { idx, track ->
            val isSelected = track.id == selectedAudioTrack.id
            DrawerSelectionRow(
                title = track.displayName,
                meta = if (track.isAuto) "Default" else null,
                isSelected = isSelected,
                onClick = { onSelectAudioTrack(track) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Subtitles",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing8, bottom = Dimens.spacing8)
            )
        }

        val isOffSelected = selectedSubtitle.id == "off" || selectedSubtitle.label.equals("Off", ignoreCase = true)
        item {
            DrawerSelectionRow(
                title = "Off",
                meta = null,
                isSelected = isOffSelected,
                onClick = { onSelectSubtitle(SubtitleOption("off", "Off")) }
            )
        }

        val displaySubs = subtitles.filter { it.id != "off" && !it.label.equals("Off", ignoreCase = true) }
        itemsIndexed(displaySubs) { idx, sub ->
            val isSelected = sub.id == selectedSubtitle.id
            DrawerSelectionRow(
                title = sub.label,
                meta = sub.language,
                isSelected = isSelected,
                onClick = { onSelectSubtitle(sub) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Subtitle timing",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing8, bottom = Dimens.spacing8)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = Dimens.spacing20),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Delay: ${subtitleOffsetMs}ms",
                    style = PlayerTokens.RowTitle.tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .playerPressable(role = Role.Button, onClickLabel = "-50ms", onClick = { onAdjustSubtitleOffset(-50L) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(Dimens.chipHeight)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                .padding(horizontal = Dimens.spacing12),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "-50ms", style = PlayerTokens.PillText, maxLines = 1, softWrap = false)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = Dimens.minTouchTarget)
                            .playerPressable(role = Role.Button, onClickLabel = "+50ms", onClick = { onAdjustSubtitleOffset(50L) }),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(Dimens.chipHeight)
                                .videoOverlayGlass(shape = PlayerTokens.RadiusPill)
                                .padding(horizontal = Dimens.spacing12),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "+50ms", style = PlayerTokens.PillText, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20)
                    .height(HairlineWidth)
                    .background(EuthopiarColors.HairlineDivider)
            )
        }
    }
}

/**
 * Video Quality Tab Content.
 */
@Composable
private fun QualityTabContent(
    qualities: List<VideoQualityOption>,
    selectedQuality: VideoQualityOption,
    onSelectQuality: (VideoQualityOption) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Resolution",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }
        itemsIndexed(qualities) { idx, q ->
            val isSelected = q.id == selectedQuality.id
            val (iconRes, cleanTitle) = resolveQualityFullTitle(q)
            val metaText = when {
                (q.id == "auto" || q.isAuto) && (q.height ?: 0) <= 0 -> "Dynamically adapts to bandwidth"
                q.bitrate != null && q.bitrate > 0 -> "${q.bitrate / 1000} kbps"
                q.height != null -> "${q.height}p video stream"
                else -> null
            }
            DrawerSelectionRow(
                title = cleanTitle,
                meta = metaText,
                isSelected = isSelected,
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = if (isSelected) Color.White else EuthopiarColors.TextWhite72,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                },
                onClick = { onSelectQuality(q) }
            )
        }
    }
}

/**
 * Playback Speed Tab Content.
 */
@Composable
private fun SpeedTabContent(
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit
) {
    val speeds = listOf(
        0.5f to "0.5x",
        0.75f to "0.75x",
        1.0f to "1.0x (Normal)",
        1.25f to "1.25x",
        1.5f to "1.5x",
        2.0f to "2.0x"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Playback speed",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }
        itemsIndexed(speeds) { idx, (spd, label) ->
            val isSelected = playbackSpeed == spd
            DrawerSelectionRow(
                title = label,
                meta = null,
                isSelected = isSelected,
                onClick = { onSelectSpeed(spd) }
            )
        }
    }
}

/**
 * Sleep Timer Tab Content.
 */
@Composable
private fun SleepTimerTabContent(
    selectedSleepTimer: SleepTimerOption,
    sleepTimerRemainingSeconds: Int?,
    onSelectSleepTimer: (SleepTimerOption) -> Unit
) {
    val options: List<Pair<SleepTimerOption, String>> = listOf(
        SleepTimerOption.OFF to "Off",
        SleepTimerOption.MIN_15 to "15 minutes",
        SleepTimerOption.MIN_30 to "30 minutes",
        SleepTimerOption.MIN_45 to "45 minutes",
        SleepTimerOption.MIN_60 to "60 minutes",
        SleepTimerOption.END_OF_EPISODE to "End of episode"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Sleep timer",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }
        itemsIndexed(options) { idx, (opt, label) ->
            val isSelected = selectedSleepTimer == opt
            val meta = if (isSelected && sleepTimerRemainingSeconds != null && sleepTimerRemainingSeconds > 0) {
                "${sleepTimerRemainingSeconds / 60}m remaining"
            } else null

            DrawerSelectionRow(
                title = label,
                meta = meta,
                isSelected = isSelected,
                onClick = { onSelectSleepTimer(opt) }
            )
        }
    }
}

/**
 * Player Settings Panel Content.
 */
@Composable
private fun PlayerSettingsPanelContent(
    aspectRatioMode: AspectRatioMode,
    onSelectAspectRatio: (AspectRatioMode) -> Unit,
    videoDecoderMode: VideoDecoderMode,
    activeVideoDecoderName: String?,
    onSelectVideoDecoderMode: (VideoDecoderMode) -> Unit,
    onOpenSleepTimer: () -> Unit,
    isPipSupported: Boolean,
    onEnterPip: () -> Unit,
    onLockScreen: () -> Unit,
    seekIntervalSeconds: Int,
    onSelectSeekInterval: (Int) -> Unit,
    smartFailoverEnabled: Boolean,
    onToggleSmartFailover: (Boolean) -> Unit,
    dialogueBoostLevel: DialogueBoostLevel,
    onSelectDialogueBoost: (DialogueBoostLevel) -> Unit,
    isNightModeDrcEnabled: Boolean,
    onToggleNightModeDrc: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
        contentPadding = PaddingValues(bottom = Dimens.spacing24)
    ) {
        item {
            Text(
                text = "Playback preferences",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing16, bottom = Dimens.spacing8)
            )
        }

        // Aspect Ratio Mode Segmented Row
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
            ) {
                Text(
                    text = "Aspect Ratio",
                    style = PlayerTokens.RowTitle
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = "Adjust video frame scaling and crop",
                    style = PlayerTokens.RowMeta
                )
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlayerMotionMath.BUTTON_GAP_DP.dp)
                ) {
                    val modes = listOf(
                        AspectRatioMode.FIT to "Fit",
                        AspectRatioMode.ZOOM to "Fill",
                        AspectRatioMode.FIXED_16_9 to "16:9",
                        AspectRatioMode.STRETCH to "Stretch"
                    )
                    modes.forEach { (mode, label) ->
                        val isSelected = aspectRatioMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Dimens.minTouchTarget)
                                .tvFocusable(shape = PlayerTokens.RadiusPill)
                                .playerPressable(
                                    isWhiteElement = isSelected,
                                    onClick = { onSelectAspectRatio(mode) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.spacing40)
                                    .clip(PlayerTokens.RadiusPill)
                                    .background(if (isSelected) Color.White else PlayerTokens.VideoOverlayGlassBase)
                                    .border(HairlineWidth, PlayerTokens.VideoOverlayGlassBorder, PlayerTokens.RadiusPill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = PlayerTokens.PillText,
                                    color = if (isSelected) PlayerTokens.LabelDark else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Video Decoder Mode (Auto / HW / SW)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
            ) {
                Text(
                    text = "Video Decoder",
                    style = PlayerTokens.RowTitle
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                val activeCodecLabel = VideoDecoderSelectorPolicy.describeActiveDecoder(activeVideoDecoderName)
                val decoderHint = when {
                    activeCodecLabel != null -> "Active: $activeCodecLabel"
                    videoDecoderMode == VideoDecoderMode.SOFTWARE -> "Software decoding (best compatibility for downloads)"
                    videoDecoderMode == VideoDecoderMode.HARDWARE -> "Hardware acceleration (lower battery usage)"
                    else -> "Hardware preferred with automatic SW fallback"
                }
                Text(
                    text = decoderHint,
                    style = PlayerTokens.RowMeta,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlayerMotionMath.BUTTON_GAP_DP.dp)
                ) {
                    val decoderOptions = listOf(
                        VideoDecoderMode.AUTO to "Auto",
                        VideoDecoderMode.HARDWARE to "HW",
                        VideoDecoderMode.SOFTWARE to "SW"
                    )
                    decoderOptions.forEach { (mode, label) ->
                        val isSelected = videoDecoderMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Dimens.minTouchTarget)
                                .playerPressable(
                                    isWhiteElement = isSelected,
                                    role = Role.Button,
                                    onClickLabel = mode.label,
                                    onClick = { onSelectVideoDecoderMode(mode) }
                                )
                                .tvFocusable(shape = PlayerTokens.RadiusPill),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.spacing40)
                                    .clip(PlayerTokens.RadiusPill)
                                    .background(if (isSelected) Color.White else PlayerTokens.VideoOverlayGlassBase)
                                    .border(HairlineWidth, PlayerTokens.VideoOverlayGlassBorder, PlayerTokens.RadiusPill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = PlayerTokens.PillText,
                                    color = if (isSelected) PlayerTokens.LabelDark else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Seek Interval
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
            ) {
                Text(
                    text = "Double Tap Seek Interval",
                    style = PlayerTokens.RowTitle
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = "Number of seconds to skip on double tap",
                    style = PlayerTokens.RowMeta
                )
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PlayerMotionMath.BUTTON_GAP_DP.dp)
                ) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                        val isSelected = seekIntervalSeconds == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = Dimens.minTouchTarget)
                                .tvFocusable(shape = PlayerTokens.RadiusPill)
                                .playerPressable(
                                    isWhiteElement = isSelected,
                                    onClick = { onSelectSeekInterval(sec) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.spacing40)
                                    .clip(PlayerTokens.RadiusPill)
                                    .background(if (isSelected) Color.White else PlayerTokens.VideoOverlayGlassBase)
                                    .border(HairlineWidth, PlayerTokens.VideoOverlayGlassBorder, PlayerTokens.RadiusPill),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${sec}s",
                                    style = PlayerTokens.PillText,
                                    color = if (isSelected) PlayerTokens.LabelDark else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart Failover Toggle
        item {
            DrawerActionToggleRow(
                title = "Smart Source Failover",
                subtitle = "Automatically switches to backup server if current stream stalls",
                checked = smartFailoverEnabled,
                onCheckedChange = onToggleSmartFailover
            )
        }

        // Section: Controls & display
        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Controls & display",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing12, bottom = Dimens.spacing8)
            )
        }

        item {
            DrawerSelectionRow(
                title = "Lock Screen Gestures",
                meta = "Disables on-screen taps and gestures",
                isSelected = false,
                onClick = onLockScreen
            )
        }

        item {
            DrawerSelectionRow(
                title = "Sleep Timer",
                meta = "Schedule playback shutdown",
                isSelected = false,
                onClick = onOpenSleepTimer
            )
        }

        if (isPipSupported) {
            item {
                DrawerSelectionRow(
                    title = "Picture-in-Picture",
                    meta = "Continue watching in a floating window",
                    isSelected = false,
                    onClick = onEnterPip
                )
            }
        }

        // Section: Audio enhancements
        item {
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            Text(
                text = "Audio enhancements",
                style = PlayerTokens.SectionLabel,
                modifier = Modifier.padding(start = Dimens.spacing20, top = Dimens.spacing12, bottom = Dimens.spacing8)
            )
        }

        item {
            ResponsiveDialogueBoostControl(
                selectedLevel = dialogueBoostLevel,
                onSelectLevel = onSelectDialogueBoost
            )
        }

        item {
            DrawerActionToggleRow(
                title = "Night Mode DRC",
                subtitle = "Normalizes sudden loud sound effects",
                checked = isNightModeDrcEnabled,
                onCheckedChange = onToggleNightModeDrc
            )
        }
    }
}

/**
 * Toggle Row for Side Panel settings.
 */
@Composable
private fun DrawerActionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .playerPressable(
                    role = Role.Switch,
                    onClickLabel = title,
                    onClick = { onCheckedChange(!checked) }
                )
                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = PlayerTokens.RowTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = subtitle,
                    style = PlayerTokens.RowMeta,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(Dimens.spacing16))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PlayerTokens.LabelDark,
                    checkedTrackColor = Color.White,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.60f),
                    uncheckedTrackColor = PlayerTokens.VideoOverlayGlassBase,
                    uncheckedBorderColor = Color.White.copy(alpha = 0.20f)
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing20)
                .height(HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
    }
}

/**
 * Hairline-divided row with 20 dp solid white circle with dark check for active items.
 */
@Composable
private fun DrawerSelectionRow(
    title: String,
    meta: String?,
    isSelected: Boolean,
    leadingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .playerPressable(
                role = Role.Button,
                onClickLabel = title,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(Dimens.spacing16))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = PlayerTokens.RowTitle.tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!meta.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    Text(
                        text = meta,
                        style = PlayerTokens.RowMeta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(Dimens.spacing16))

            // Reserved 20 dp slot
            Box(
                modifier = Modifier.size(PlayerTokens.SizeCheckCircle),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(PlayerTokens.SizeCheckCircle)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = PlayerTokens.LabelDark,
                            modifier = Modifier.size(PlayerTokens.IconCheck)
                        )
                    }
                }
            }
        }

        // 0.5 dp hairline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing20)
                .height(HairlineWidth)
                .background(EuthopiarColors.HairlineDivider)
        )
    }
}

/**
 * Responsive 3-Tier Segmented Control for Dialogue Clarity Boost (Section 3.5).
 */
@Composable
fun ResponsiveDialogueBoostControl(
    selectedLevel: DialogueBoostLevel,
    onSelectLevel: (DialogueBoostLevel) -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthDp = configuration.screenWidthDp.toFloat()
    val drawerWidthDp = PlayerMotionMath.calculateDrawerWidth(screenWidthDp)
    val fontScale = density.fontScale.coerceIn(0.85f, 2.0f)
    val buttonWidthDp = PlayerMotionMath.calculateButtonWidth(drawerWidthDp, numButtons = 4)
    val tier = PlayerMotionMath.determineSegmentedControlTier(buttonWidthDp, fontScale)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dialogue Clarity Boost",
                style = PlayerTokens.RowTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = Dimens.spacing8)
            )
            if (tier == PlayerMotionMath.SegmentedControlTier.TIER_3_NUMERIC_BADGE) {
                Text(
                    text = selectedLevel.label,
                    style = PlayerTokens.RowMeta.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.spacing4))
        Text(
            text = "Enhances vocal frequencies for clearer speech",
            style = PlayerTokens.RowMeta
        )
        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PlayerMotionMath.BUTTON_GAP_DP.dp)
        ) {
            val levels = DialogueBoostLevel.values()
            levels.forEach { level ->
                val isSelected = selectedLevel == level
                val (line1, line2) = when (tier) {
                    PlayerMotionMath.SegmentedControlTier.TIER_1_TWO_LINE_STACK -> when (level) {
                        DialogueBoostLevel.OFF -> "Off" to "0 dB"
                        DialogueBoostLevel.LOW -> "Low" to "+3 dB"
                        DialogueBoostLevel.MEDIUM -> "Medium" to "+6 dB"
                        DialogueBoostLevel.HIGH -> "High" to "+8 dB"
                    }
                    PlayerMotionMath.SegmentedControlTier.TIER_2_COMPACT_MICRO -> when (level) {
                        DialogueBoostLevel.OFF -> "Off" to "—"
                        DialogueBoostLevel.LOW -> "Low" to "+3dB"
                        DialogueBoostLevel.MEDIUM -> "Med" to "+6dB"
                        DialogueBoostLevel.HIGH -> "High" to "+8dB"
                    }
                    PlayerMotionMath.SegmentedControlTier.TIER_3_NUMERIC_BADGE -> when (level) {
                        DialogueBoostLevel.OFF -> "Off" to null
                        DialogueBoostLevel.LOW -> "1" to null
                        DialogueBoostLevel.MEDIUM -> "2" to null
                        DialogueBoostLevel.HIGH -> "3" to null
                    }
                }

                val buttonHeight = if (tier == PlayerMotionMath.SegmentedControlTier.TIER_1_TWO_LINE_STACK) 44.dp else Dimens.spacing40

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Dimens.minTouchTarget)
                        .tvFocusable(shape = PlayerTokens.RadiusPill)
                        .playerPressable(
                            isWhiteElement = isSelected,
                            onClick = { onSelectLevel(level) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(buttonHeight)
                            .clip(PlayerTokens.RadiusPill)
                            .background(if (isSelected) Color.White else PlayerTokens.VideoOverlayGlassBase)
                            .border(HairlineWidth, PlayerTokens.VideoOverlayGlassBorder, PlayerTokens.RadiusPill),
                        contentAlignment = Alignment.Center
                    ) {
                        if (line2 != null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = line1,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (tier == PlayerMotionMath.SegmentedControlTier.TIER_1_TWO_LINE_STACK) 12.sp else 11.sp,
                                        lineHeight = if (tier == PlayerMotionMath.SegmentedControlTier.TIER_1_TWO_LINE_STACK) 14.sp else 13.sp,
                                        fontFeatureSettings = "tnum",
                                        color = if (isSelected) PlayerTokens.LabelDark else Color.White
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = line2,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontFeatureSettings = "tnum",
                                        color = if (isSelected) PlayerTokens.LabelDark.copy(alpha = 0.75f) else EuthopiarColors.TextWhite72
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        } else {
                            Text(
                                text = line1,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum",
                                    color = if (isSelected) PlayerTokens.LabelDark else Color.White
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
