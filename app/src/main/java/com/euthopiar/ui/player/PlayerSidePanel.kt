package com.euthopiar.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.euthopiar.R
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.player.subtitles.AnimatedCaptionCue
import com.euthopiar.ui.player.subtitles.CaptionAnimationStyle
import com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle
import com.euthopiar.ui.player.subtitles.CaptionEdgeStyle
import com.euthopiar.ui.player.subtitles.CaptionFontStyle
import com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign
import com.euthopiar.ui.player.subtitles.CaptionStyleConfig
import com.euthopiar.ui.player.subtitles.CaptionVerticalPosition
import com.euthopiar.ui.player.subtitles.SubtitlePreset
import com.euthopiar.ui.theme.SubtitleColors
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.HairlineWidth
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.originPopoverReveal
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
    captionStyle: CaptionStyleConfig = CaptionStyleConfig(
        fontSizeSp = subtitleSizeSp,
        color = subtitleColor
    ),
    onApplySubtitlePreset: (SubtitlePreset) -> Unit = {},
    onSubtitleSizeChange: (Int) -> Unit = {},
    onSubtitleColorChange: (String) -> Unit = {},
    onCaptionFontStyleChange: (CaptionFontStyle) -> Unit = {},
    onCaptionBoldChange: (Boolean) -> Unit = {},
    onCaptionEdgeStyleChange: (CaptionEdgeStyle) -> Unit = {},
    onCaptionBackgroundStyleChange: (CaptionBackgroundStyle) -> Unit = {},
    onCaptionBackgroundOpacityChange: (Int) -> Unit = {},
    onCaptionAnimationStyleChange: (CaptionAnimationStyle) -> Unit = {},
    onCaptionVerticalPositionChange: (CaptionVerticalPosition) -> Unit = {},
    onCaptionHorizontalAlignChange: (CaptionHorizontalAlign) -> Unit = {},
    onCaptionVerticalOffsetChange: (Int) -> Unit = {},
    onResetCaptionStyle: () -> Unit = {},
    isSearchingStreams: Boolean = false,
    canSearchAudioSources: Boolean = false,
    isSearchingAudioSources: Boolean = false,
    audioSourceSearchMessage: String? = null,
    onSearchAudioSources: (() -> Unit)? = null,
    servers: List<ServerSourceOption>,
    selectedServer: ServerSourceOption?,
    onSelectServer: (ServerSourceOption) -> Unit,
    onDownloadServer: ((ServerSourceOption) -> Unit)? = null,
    preferredAudioLanguage: String = "en",
    preferredQualityLabel: String = "Auto",
    onlyCloudStreamsFound: Boolean = false,
    qualities: List<VideoQualityOption>,
    selectedQuality: VideoQualityOption? = null,
    onSelectQuality: (VideoQualityOption) -> Unit,
    aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    onSelectAspectRatio: (AspectRatioMode) -> Unit = {},
    videoDecoderMode: VideoDecoderMode = VideoDecoderMode.AUTO,
    activeVideoDecoderName: String? = null,
    onSelectVideoDecoderMode: (VideoDecoderMode) -> Unit = {},
    audioDecoderMode: AudioDecoderMode = AudioDecoderMode.AUTO,
    activeAudioDecoderName: String? = null,
    onSelectAudioDecoderMode: (AudioDecoderMode) -> Unit = {},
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

    // Per-session Sources filter state hoisted here so count + Clear sit neatly in the existing header (0dp extra height)
    var sourcesCategory by remember { mutableStateOf(StreamCategoryFilter.ALL) }
    var sourcesAudioChip by remember { mutableStateOf("ALL") }
    var sourcesQualityChip by remember { mutableStateOf("ALL") }
    var sourcesSort by remember { mutableStateOf(SourceSortOption.BEST_MATCH) }
    val hasActiveDebrid = remember { com.euthopiar.core.debrid.DebridManager.hasActiveDebrid() }
    val sourcesAudioChips = remember(servers, preferredAudioLanguage) {
        SmartStreamSelection.buildAudioFilterChips(
            options = servers.map { it.audioLanguages to it.isMultiAudio },
            preferredAudioCode = preferredAudioLanguage
        )
    }
    val sourcesQualityChips = remember(servers) {
        SmartStreamSelection.buildQualityFilterChips(servers.map { it.resolutionLabel })
    }
    val effectiveSourcesAudio = if (sourcesAudioChip == "ALL" || sourcesAudioChip in sourcesAudioChips) sourcesAudioChip else "ALL"
    val effectiveSourcesQuality = if (sourcesQualityChip == "ALL" || sourcesQualityChip in sourcesQualityChips) sourcesQualityChip else "ALL"
    val sourcesHasActiveFilters = sourcesCategory != StreamCategoryFilter.ALL ||
        effectiveSourcesAudio != "ALL" ||
        effectiveSourcesQuality != "ALL"
    val filteredSourcesForHeader = remember(servers, sourcesCategory, effectiveSourcesAudio, effectiveSourcesQuality, hasActiveDebrid) {
        servers.filter { opt ->
            matchesCategory(opt, sourcesCategory, hasActiveDebrid) &&
                SmartStreamSelection.matchesAudioChipFilter(opt.audioLanguages, opt.isMultiAudio, effectiveSourcesAudio) &&
                SmartStreamSelection.matchesQualityChipFilter(opt.resolutionLabel, effectiveSourcesQuality)
        }
    }
    val headerRegularCount = remember(filteredSourcesForHeader) { filteredSourcesForHeader.count { !it.isCloudStream } }
    val headerCloudCount = remember(filteredSourcesForHeader) { filteredSourcesForHeader.count { it.isCloudStream } }
    val sourcesHeaderSubtitle = if (activePanel == PlayerSidePanelType.SOURCES) {
        val baseCount = if (headerRegularCount == 1) "1 source" else "$headerRegularCount sources"
        if (headerCloudCount > 0) "$baseCount · $headerCloudCount cloud" else baseCount
    } else null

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
                    .pointerInput(Unit) {
                        // Absorb taps on empty drawer space so they never fall through to the dismiss scrim
                        detectTapGestures { onInteraction() }
                    }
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
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = activeTitle,
                                    style = PlayerTokens.SheetHeadline.copy(fontSize = 20.sp, lineHeight = 24.sp),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!sourcesHeaderSubtitle.isNullOrBlank()) {
                                    Text(
                                        text = sourcesHeaderSubtitle,
                                        style = PlayerTokens.RowMeta.copy(fontSize = 11.sp, lineHeight = 14.sp).tabularNumbers(),
                                        color = EuthopiarColors.TextWhite54,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedVisibility(
                                visible = activePanel == PlayerSidePanelType.SOURCES && sourcesHasActiveFilters,
                                enter = fadeIn(tween(if (reduceMotion) 120 else 150, easing = Motion.EaseOutQuint)),
                                exit = fadeOut(tween(100, easing = Motion.EaseOutQuint))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = Dimens.minTouchTarget)
                                        .playerPressable(
                                            role = Role.Button,
                                            onClickLabel = "Clear filters",
                                            onClick = {
                                                sourcesCategory = StreamCategoryFilter.ALL
                                                sourcesAudioChip = "ALL"
                                                sourcesQualityChip = "ALL"
                                            }
                                        )
                                        .padding(horizontal = Dimens.spacing8),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Clear",
                                        style = PlayerTokens.PillText,
                                        color = EuthopiarColors.TextWhite82,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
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
                                        .panelInnerChip(shape = PlayerTokens.RadiusCircle),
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
                                    onSearchExternalSubtitles = onSearchExternalSubtitles,
                                    captionStyle = captionStyle,
                                    onApplySubtitlePreset = onApplySubtitlePreset,
                                    onSubtitleSizeChange = onSubtitleSizeChange,
                                    onSubtitleColorChange = onSubtitleColorChange,
                                    onCaptionFontStyleChange = onCaptionFontStyleChange,
                                    onCaptionBoldChange = onCaptionBoldChange,
                                    onCaptionEdgeStyleChange = onCaptionEdgeStyleChange,
                                    onCaptionBackgroundStyleChange = onCaptionBackgroundStyleChange,
                                    onCaptionBackgroundOpacityChange = onCaptionBackgroundOpacityChange,
                                    onCaptionAnimationStyleChange = onCaptionAnimationStyleChange,
                                    onCaptionVerticalPositionChange = onCaptionVerticalPositionChange,
                                    onCaptionHorizontalAlignChange = onCaptionHorizontalAlignChange,
                                    onCaptionVerticalOffsetChange = onCaptionVerticalOffsetChange,
                                    onResetCaptionStyle = onResetCaptionStyle,
                                    onInteraction = onInteraction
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
                                SmartSourcesPanelContent(
                                    servers = servers,
                                    selectedServer = selectedServer,
                                    isSearching = isSearchingStreams,
                                    isSearchingAudioSources = isSearchingAudioSources,
                                    audioSourceSearchMessage = audioSourceSearchMessage,
                                    preferredAudioLanguage = preferredAudioLanguage,
                                    preferredQualityLabel = preferredQualityLabel,
                                    onlyCloudStreamsFound = onlyCloudStreamsFound,
                                    selectedCategory = sourcesCategory,
                                    onSelectCategory = { sourcesCategory = it },
                                    selectedAudioChip = effectiveSourcesAudio,
                                    onSelectAudioChip = { sourcesAudioChip = it },
                                    selectedQualityChip = effectiveSourcesQuality,
                                    onSelectQualityChip = { sourcesQualityChip = it },
                                    selectedSort = sourcesSort,
                                    onSelectSort = { sourcesSort = it },
                                    audioChips = sourcesAudioChips,
                                    qualityChips = sourcesQualityChips,
                                    hasActiveDebrid = hasActiveDebrid,
                                    onSelectServer = { server ->
                                        onSelectServer(server)
                                        if (!server.isCloudStream) {
                                            onDismiss()
                                        }
                                    },
                                    onDownloadServer = onDownloadServer,
                                    onSearchAudioSources = onSearchAudioSources.takeIf { canSearchAudioSources }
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
                                    audioDecoderMode = audioDecoderMode,
                                    activeAudioDecoderName = activeAudioDecoderName,
                                    onSelectAudioDecoderMode = onSelectAudioDecoderMode,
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
 * Dedicated Subtitles Only Tab Content with clean Tracks | Style & Place switcher.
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
    onSearchExternalSubtitles: () -> Unit,
    captionStyle: CaptionStyleConfig,
    onApplySubtitlePreset: (SubtitlePreset) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleColorChange: (String) -> Unit,
    onCaptionFontStyleChange: (CaptionFontStyle) -> Unit,
    onCaptionBoldChange: (Boolean) -> Unit,
    onCaptionEdgeStyleChange: (CaptionEdgeStyle) -> Unit,
    onCaptionBackgroundStyleChange: (CaptionBackgroundStyle) -> Unit,
    onCaptionBackgroundOpacityChange: (Int) -> Unit,
    onCaptionAnimationStyleChange: (CaptionAnimationStyle) -> Unit,
    onCaptionVerticalPositionChange: (CaptionVerticalPosition) -> Unit,
    onCaptionHorizontalAlignChange: (CaptionHorizontalAlign) -> Unit,
    onCaptionVerticalOffsetChange: (Int) -> Unit,
    onResetCaptionStyle: () -> Unit,
    onInteraction: () -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Tracks, 1 = Style & Place
    var previewReplayKey by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek 2-segment switcher: Tracks | Style & Place
        val subTabOptions = remember {
            listOf(
                com.euthopiar.ui.components.EuthopiarSegmentOption(value = 0, label = "Tracks"),
                com.euthopiar.ui.components.EuthopiarSegmentOption(value = 1, label = "Style & Place")
            )
        }
        com.euthopiar.ui.components.EuthopiarSegmentedControl(
            options = subTabOptions,
            selectedValue = activeSubTab,
            onSelect = { idx ->
                activeSubTab = idx
                onInteraction()
            },
            modifier = Modifier.padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8),
            shape = com.euthopiar.ui.components.EuthopiarSegmentShape.ROUNDED,
            size = com.euthopiar.ui.components.EuthopiarSegmentSize.COMPACT,
            equalWidth = true,
            selectionRole = Role.Tab
        )

        if (activeSubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                contentPadding = PaddingValues(bottom = Dimens.spacing24)
            ) {
                item {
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
                        meta = "Disable subtitles",
                        isSelected = isOffSelected,
                        onClick = { onSelectSubtitle(SubtitleOption("off", "Off")) }
                    )
                }

                val displaySubs = subtitles.filter { it.id != "off" && !it.label.equals("Off", ignoreCase = true) }
                itemsIndexed(displaySubs) { _, sub ->
                    val isSelected = sub.id == selectedSubtitle.id
                    DrawerSelectionRow(
                        title = sub.label,
                        meta = sub.language ?: "Subtitles",
                        isSelected = isSelected,
                        leadingIcon = sub.url?.let { subUrl ->
                            { com.euthopiar.ui.player.autosync.AutoSyncedChip(subUrl, isSelected) }
                        },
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
                                .panelInnerChip(shape = PlayerTokens.RadiusPill),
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
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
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
                                            .panelInnerChip(shape = PlayerTokens.RadiusPill),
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
        } else {
            val activePreset = remember(captionStyle) { SubtitlePreset.matchingPreset(captionStyle) }
            val sampleLine = if (previewReplayKey % 2 == 0) {
                "We'll always have Paris."
            } else {
                "Here's looking at you, kid."
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                contentPadding = PaddingValues(start = Dimens.spacing20, end = Dimens.spacing20, bottom = 28.dp)
            ) {
                // Live Compact Preview Stage
                item {
                    val stageShape = RoundedCornerShape(12.dp)
                    val previewAlignment = when (captionStyle.verticalPosition) {
                        CaptionVerticalPosition.TOP -> when (captionStyle.horizontalAlign) {
                            CaptionHorizontalAlign.START -> Alignment.TopStart
                            CaptionHorizontalAlign.CENTER -> Alignment.TopCenter
                            CaptionHorizontalAlign.END -> Alignment.TopEnd
                        }
                        CaptionVerticalPosition.LOWER_THIRD -> when (captionStyle.horizontalAlign) {
                            CaptionHorizontalAlign.START -> Alignment.CenterStart
                            CaptionHorizontalAlign.CENTER -> Alignment.Center
                            CaptionHorizontalAlign.END -> Alignment.CenterEnd
                        }
                        CaptionVerticalPosition.BOTTOM -> when (captionStyle.horizontalAlign) {
                            CaptionHorizontalAlign.START -> Alignment.BottomStart
                            CaptionHorizontalAlign.CENTER -> Alignment.BottomCenter
                            CaptionHorizontalAlign.END -> Alignment.BottomEnd
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .clip(stageShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF141822), Color(0xFF0A0C12), Color(0xFF12151E))
                                )
                            )
                            .border(HairlineWidth, Color.White.copy(alpha = 0.14f), stageShape)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        AnimatedCaptionCue(
                            text = sampleLine,
                            config = captionStyle,
                            fontSizeOverrideSp = (captionStyle.safeFontSizeSp * 0.78f).toInt().coerceIn(12, 22),
                            maxLines = 2,
                            replayKey = previewReplayKey,
                            modifier = Modifier.align(previewAlignment)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(HairlineWidth, Color.White.copy(alpha = 0.16f), CircleShape)
                                .playerPressable(
                                    role = Role.Button,
                                    onClickLabel = "Replay caption animation",
                                    onClick = {
                                        previewReplayKey++
                                        onInteraction()
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Replay",
                                tint = EuthopiarColors.TextWhite82,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // 1-Tap Cinema Presets
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Presets", style = PlayerTokens.SectionLabel)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SubtitlePreset.entries.forEach { preset ->
                                val selected = activePreset == preset
                                DrawerCaptionOptionChip(
                                    label = preset.label,
                                    selected = selected,
                                    onClick = {
                                        onApplySubtitlePreset(preset)
                                        previewReplayKey++
                                        onInteraction()
                                    }
                                )
                            }
                        }
                    }
                }

                // Size & Bold
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Text size", style = PlayerTokens.RowTitle)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DrawerCaptionOptionChip(
                                label = "−",
                                selected = false,
                                onClick = {
                                    onSubtitleSizeChange((captionStyle.safeFontSizeSp - 2).coerceAtLeast(CaptionStyleConfig.MIN_FONT_SIZE_SP))
                                    onInteraction()
                                }
                            )
                            Text(
                                text = "${captionStyle.safeFontSizeSp}sp",
                                style = PlayerTokens.Timecode.tabularNumbers(),
                                color = Color.White
                            )
                            DrawerCaptionOptionChip(
                                label = "+",
                                selected = false,
                                onClick = {
                                    onSubtitleSizeChange((captionStyle.safeFontSizeSp + 2).coerceAtMost(CaptionStyleConfig.MAX_FONT_SIZE_SP))
                                    onInteraction()
                                }
                            )
                        }
                    }
                }

                // 6 Cinema Text Colors
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Text color", style = PlayerTokens.SectionLabel)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SubtitleColors.allPresets.forEach { (key, color) ->
                                val selected = captionStyle.color.equals(key, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .playerPressable(
                                            role = Role.RadioButton,
                                            onClickLabel = SubtitleColors.displayLabel(key),
                                            onClick = {
                                                onSubtitleColorChange(key)
                                                onInteraction()
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 30.dp else 24.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (selected) 2.dp else 0.75.dp,
                                                color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }
                        }
                    }
                }

                // Font Style + Bold
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Font", style = PlayerTokens.SectionLabel)
                            DrawerCaptionOptionChip(
                                label = if (captionStyle.isBold) "Bold · On" else "Bold · Off",
                                selected = captionStyle.isBold,
                                onClick = {
                                    onCaptionBoldChange(!captionStyle.isBold)
                                    onInteraction()
                                }
                            )
                        }
                        DrawerCaptionSegmentedRow(
                            options = CaptionFontStyle.entries,
                            selected = captionStyle.fontStyle,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionFontStyleChange(it)
                                onInteraction()
                            }
                        )
                    }
                }

                // Edge / Outline Style
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Text edge", style = PlayerTokens.SectionLabel)
                        DrawerCaptionSegmentedRow(
                            options = CaptionEdgeStyle.entries,
                            selected = captionStyle.edgeStyle,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionEdgeStyleChange(it)
                                onInteraction()
                            }
                        )
                    }
                }

                // Background Style + Opacity
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Background", style = PlayerTokens.SectionLabel)
                        DrawerCaptionSegmentedRow(
                            options = CaptionBackgroundStyle.entries,
                            selected = captionStyle.backgroundStyle,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionBackgroundStyleChange(it)
                                onInteraction()
                            }
                        )
                        AnimatedVisibility(visible = captionStyle.backgroundStyle != CaptionBackgroundStyle.NONE) {
                            Column(modifier = Modifier.padding(top = 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Backdrop opacity",
                                        style = PlayerTokens.SheetSubtitle,
                                        color = EuthopiarColors.TextWhite72
                                    )
                                    Text(
                                        text = "${captionStyle.safeBackgroundOpacityPercent}%",
                                        style = PlayerTokens.Timecode.tabularNumbers(),
                                        color = Color.White
                                    )
                                }
                                Slider(
                                    value = captionStyle.safeBackgroundOpacityPercent.toFloat(),
                                    onValueChange = {
                                        onCaptionBackgroundOpacityChange(it.toInt().coerceIn(15, 95))
                                        onInteraction()
                                    },
                                    valueRange = 15f..95f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White.copy(alpha = 0.78f),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(28.dp)
                                )
                            }
                        }
                    }
                }

                // Caption Animations (2 clean rows of 3)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "Animation", style = PlayerTokens.SectionLabel)
                        val row1 = CaptionAnimationStyle.entries.take(3)
                        val row2 = CaptionAnimationStyle.entries.drop(3)
                        DrawerCaptionSegmentedRow(
                            options = row1,
                            selected = captionStyle.animationStyle,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionAnimationStyleChange(it)
                                previewReplayKey++
                                onInteraction()
                            }
                        )
                        DrawerCaptionSegmentedRow(
                            options = row2,
                            selected = captionStyle.animationStyle,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionAnimationStyleChange(it)
                                previewReplayKey++
                                onInteraction()
                            }
                        )
                    }
                }

                // Placement: Vertical Position + Horizontal Align + Height Offset
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(text = "Placement", style = PlayerTokens.SectionLabel)
                        DrawerCaptionSegmentedRow(
                            options = CaptionVerticalPosition.entries,
                            selected = captionStyle.verticalPosition,
                            labelFor = { it.shortLabel },
                            onSelect = {
                                onCaptionVerticalPositionChange(it)
                                onInteraction()
                            }
                        )
                        DrawerCaptionSegmentedRow(
                            options = CaptionHorizontalAlign.entries,
                            selected = captionStyle.horizontalAlign,
                            labelFor = { it.label },
                            onSelect = {
                                onCaptionHorizontalAlignChange(it)
                                onInteraction()
                            }
                        )
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (captionStyle.verticalPosition == CaptionVerticalPosition.TOP) {
                                        "Top distance"
                                    } else {
                                        "Height from bottom"
                                    },
                                    style = PlayerTokens.SheetSubtitle,
                                    color = EuthopiarColors.TextWhite72
                                )
                                Text(
                                    text = "${captionStyle.safeVerticalOffsetPercent}%",
                                    style = PlayerTokens.Timecode.tabularNumbers(),
                                    color = Color.White
                                )
                            }
                            Slider(
                                value = captionStyle.safeVerticalOffsetPercent.toFloat(),
                                onValueChange = {
                                    onCaptionVerticalOffsetChange(
                                        (it / 2f).toInt() * 2
                                    )
                                    onInteraction()
                                },
                                valueRange = 0f..CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White.copy(alpha = 0.78f),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.fillMaxWidth().height(28.dp)
                            )
                        }
                    }
                }

                // Reset Caption Style
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(HairlineWidth, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .playerPressable(
                                role = Role.Button,
                                onClickLabel = "Reset caption style",
                                onClick = {
                                    onResetCaptionStyle()
                                    previewReplayKey++
                                    onInteraction()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset caption style",
                            style = PlayerTokens.PillText.copy(fontSize = 12.sp),
                            color = EuthopiarColors.TextWhite82
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerCaptionOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.07f))
            .border(
                HairlineWidth,
                if (selected) Color.White else Color.White.copy(alpha = 0.14f),
                shape
            )
            .playerPressable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PlayerTokens.PillText.copy(
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) Color(0xFF0A0B0E) else EuthopiarColors.TextWhite88,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun <T> DrawerCaptionSegmentedRow(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val mapped = remember(options) {
        options.map { opt ->
            com.euthopiar.ui.components.EuthopiarSegmentOption(
                value = opt,
                label = labelFor(opt)
            )
        }
    }
    com.euthopiar.ui.components.EuthopiarSegmentedControl(
        options = mapped,
        selectedValue = selected,
        onSelect = onSelect,
        shape = com.euthopiar.ui.components.EuthopiarSegmentShape.ROUNDED,
        size = com.euthopiar.ui.components.EuthopiarSegmentSize.COMPACT,
        equalWidth = true,
        selectionRole = Role.RadioButton
    )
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
                                .panelInnerChip(shape = PlayerTokens.RadiusPill)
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
                                .panelInnerChip(shape = PlayerTokens.RadiusPill)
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
    audioDecoderMode: AudioDecoderMode,
    activeAudioDecoderName: String?,
    onSelectAudioDecoderMode: (AudioDecoderMode) -> Unit,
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
                val aspectOptions = remember {
                    listOf(
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AspectRatioMode.FIT, "Fit"),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AspectRatioMode.ZOOM, "Fill"),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AspectRatioMode.FIXED_16_9, "16:9"),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AspectRatioMode.STRETCH, "Stretch"),
                    )
                }
                com.euthopiar.ui.components.EuthopiarSegmentedControl(
                    options = aspectOptions,
                    selectedValue = aspectRatioMode,
                    onSelect = onSelectAspectRatio,
                    shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
                    size = com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR,
                    equalWidth = true,
                    selectionRole = Role.RadioButton,
                )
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
                val decoderOptions = remember {
                    listOf(
                        com.euthopiar.ui.components.EuthopiarSegmentOption(VideoDecoderMode.AUTO, "Auto", contentDescription = VideoDecoderMode.AUTO.label),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(VideoDecoderMode.HARDWARE, "HW", contentDescription = VideoDecoderMode.HARDWARE.label),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(VideoDecoderMode.SOFTWARE, "SW", contentDescription = VideoDecoderMode.SOFTWARE.label),
                    )
                }
                com.euthopiar.ui.components.EuthopiarSegmentedControl(
                    options = decoderOptions,
                    selectedValue = videoDecoderMode,
                    onSelect = onSelectVideoDecoderMode,
                    shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
                    size = com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR,
                    equalWidth = true,
                    selectionRole = Role.RadioButton,
                )
            }
        }

        // Audio Decoder Mode (Auto / System / FFmpeg)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing8)
            ) {
                Text(
                    text = "Audio Decoder",
                    style = PlayerTokens.RowTitle
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                val audioHint = when {
                    !activeAudioDecoderName.isNullOrBlank() -> "Active: $activeAudioDecoderName"
                    audioDecoderMode == AudioDecoderMode.FFMPEG -> "FFmpeg software audio (AC3, EAC3, DTS, TrueHD)"
                    audioDecoderMode == AudioDecoderMode.SYSTEM -> "System MediaCodec audio only"
                    else -> "System preferred with automatic FFmpeg fallback"
                }
                Text(
                    text = audioHint,
                    style = PlayerTokens.RowMeta,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                val audioOptions = remember {
                    listOf(
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AudioDecoderMode.AUTO, "Auto", contentDescription = AudioDecoderMode.AUTO.label),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AudioDecoderMode.SYSTEM, "System", contentDescription = AudioDecoderMode.SYSTEM.label),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(AudioDecoderMode.FFMPEG, "FFmpeg", contentDescription = AudioDecoderMode.FFMPEG.label),
                    )
                }
                com.euthopiar.ui.components.EuthopiarSegmentedControl(
                    options = audioOptions,
                    selectedValue = audioDecoderMode,
                    onSelect = onSelectAudioDecoderMode,
                    shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
                    size = com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR,
                    equalWidth = true,
                    selectionRole = Role.RadioButton,
                )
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
                val seekOptions = remember {
                    listOf(5, 10, 15, 30).map { sec ->
                        com.euthopiar.ui.components.EuthopiarSegmentOption(sec, "${sec}s")
                    }
                }
                com.euthopiar.ui.components.EuthopiarSegmentedControl(
                    options = seekOptions,
                    selectedValue = seekIntervalSeconds,
                    onSelect = onSelectSeekInterval,
                    shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
                    size = com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR,
                    equalWidth = true,
                    selectionRole = Role.RadioButton,
                )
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
            com.euthopiar.ui.components.EuthopiarSwitch(
                checked = checked,
                onCheckedChange = null,
                size = com.euthopiar.ui.components.EuthopiarSwitchSize.STANDARD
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

        val boostOptions = remember(tier) {
            DialogueBoostLevel.entries.map { level ->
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
                com.euthopiar.ui.components.EuthopiarSegmentOption(
                    value = level,
                    label = line1,
                    subLabel = line2,
                    contentDescription = level.label
                )
            }
        }
        com.euthopiar.ui.components.EuthopiarSegmentedControl(
            options = boostOptions,
            selectedValue = selectedLevel,
            onSelect = onSelectLevel,
            shape = com.euthopiar.ui.components.EuthopiarSegmentShape.ROUNDED,
            size = if (tier == PlayerMotionMath.SegmentedControlTier.TIER_1_TWO_LINE_STACK) {
                com.euthopiar.ui.components.EuthopiarSegmentSize.PROMINENT
            } else {
                com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR
            },
            equalWidth = true,
            selectionRole = Role.RadioButton
        )
    }
}

/**
 * Per-session Audio + Quality filtered Sources panel that separates download-style
 * cloud streams (non-seekable, excluded from auto-play) from normal seekable streams.
 * Filter selections stay local to the current video session and never mutate Settings.
 */
@Composable
private fun SmartSourcesPanelContent(
    servers: List<ServerSourceOption>,
    selectedServer: ServerSourceOption?,
    isSearching: Boolean,
    preferredAudioLanguage: String,
    preferredQualityLabel: String,
    onlyCloudStreamsFound: Boolean,
    selectedCategory: StreamCategoryFilter,
    onSelectCategory: (StreamCategoryFilter) -> Unit,
    selectedAudioChip: String,
    onSelectAudioChip: (String) -> Unit,
    selectedQualityChip: String,
    onSelectQualityChip: (String) -> Unit,
    selectedSort: SourceSortOption,
    onSelectSort: (SourceSortOption) -> Unit,
    audioChips: List<String>,
    qualityChips: List<String>,
    hasActiveDebrid: Boolean,
    onSelectServer: (ServerSourceOption) -> Unit,
    isSearchingAudioSources: Boolean = false,
    audioSourceSearchMessage: String? = null,
    onDownloadServer: ((ServerSourceOption) -> Unit)? = null,
    onSearchAudioSources: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val filteredServers = remember(servers, selectedCategory, selectedAudioChip, selectedQualityChip, hasActiveDebrid) {
        servers.filter { opt ->
            matchesCategory(opt, selectedCategory, hasActiveDebrid) &&
                SmartStreamSelection.matchesAudioChipFilter(opt.audioLanguages, opt.isMultiAudio, selectedAudioChip) &&
                SmartStreamSelection.matchesQualityChipFilter(opt.resolutionLabel, selectedQualityChip)
        }
    }

    // Cross-filtered counts per dimension so users see live results before tapping into a dead end
    val availableTransportOptions = remember(servers, hasActiveDebrid, selectedAudioChip, selectedQualityChip) {
        val candidates = buildList {
            add(StreamCategoryFilter.ALL)
            if (hasActiveDebrid) add(StreamCategoryFilter.DEBRID)
            add(StreamCategoryFilter.P2P)
        }
        val counts = candidates.associateWith { filter ->
            servers.count { opt ->
                matchesCategory(opt, filter, hasActiveDebrid) &&
                    SmartStreamSelection.matchesAudioChipFilter(opt.audioLanguages, opt.isMultiAudio, selectedAudioChip) &&
                    SmartStreamSelection.matchesQualityChipFilter(opt.resolutionLabel, selectedQualityChip)
            }
        }
        val nonAllPresent = candidates.filter { it != StreamCategoryFilter.ALL && (counts[it] ?: 0) > 0 }
        if (nonAllPresent.isEmpty() && selectedCategory == StreamCategoryFilter.ALL) {
            emptyList()
        } else {
            candidates.filter { it == StreamCategoryFilter.ALL || (counts[it] ?: 0) > 0 || it == selectedCategory }
                .map { filter -> SourcesDropdownItem(filter, filter.label, counts[filter] ?: 0) }
        }
    }

    val audioDropdownItems = remember(servers, audioChips, selectedCategory, selectedQualityChip, hasActiveDebrid) {
        if (audioChips.size <= 1) emptyList()
        else audioChips.map { code ->
            val count = servers.count { opt ->
                matchesCategory(opt, selectedCategory, hasActiveDebrid) &&
                    SmartStreamSelection.matchesQualityChipFilter(opt.resolutionLabel, selectedQualityChip) &&
                    SmartStreamSelection.matchesAudioChipFilter(opt.audioLanguages, opt.isMultiAudio, code)
            }
            SourcesDropdownItem(code, SmartStreamSelection.audioChipLabel(code), count)
        }
    }

    val qualityDropdownItems = remember(servers, qualityChips, selectedCategory, selectedAudioChip, hasActiveDebrid) {
        if (qualityChips.size <= 1) emptyList()
        else qualityChips.map { qChip ->
            val count = servers.count { opt ->
                matchesCategory(opt, selectedCategory, hasActiveDebrid) &&
                    SmartStreamSelection.matchesAudioChipFilter(opt.audioLanguages, opt.isMultiAudio, selectedAudioChip) &&
                    SmartStreamSelection.matchesQualityChipFilter(opt.resolutionLabel, qChip)
            }
            val label = if (qChip == "ALL") "All qualities" else qChip
            SourcesDropdownItem(qChip, label, count)
        }
    }

    val sortedServers = remember(filteredServers, selectedSort) {
        when (selectedSort) {
            SourceSortOption.BEST_MATCH -> filteredServers
            SourceSortOption.SIZE_DESC -> filteredServers.sortedWith(
                compareBy<ServerSourceOption> { if (it.isCloudStream) 1 else 0 }
                    .thenByDescending { parseSizeToBytes(it.size) }
            )
            SourceSortOption.SIZE_ASC -> filteredServers.sortedWith(
                compareBy<ServerSourceOption> { if (it.isCloudStream) 1 else 0 }
                    .thenBy {
                        val b = parseSizeToBytes(it.size)
                        if (b <= 0L) Long.MAX_VALUE else b
                    }
            )
            SourceSortOption.SEEDERS -> filteredServers.sortedWith(
                compareBy<ServerSourceOption> { if (it.isCloudStream) 1 else 0 }
                    .thenByDescending { it.seeders ?: it.streamSource.seeders ?: 0 }
                    .thenByDescending { parseSizeToBytes(it.size) }
            )
            SourceSortOption.LATENCY -> filteredServers.sortedWith(
                compareBy<ServerSourceOption> { if (it.isCloudStream) 1 else 0 }
                    .thenBy {
                        val lat = it.latencyMs
                        if (lat != null && lat > 0L) lat else Long.MAX_VALUE
                    }.thenByDescending { it.seeders ?: it.streamSource.seeders ?: 0 }
            )
        }
    }

    val regularServers = remember(sortedServers) { sortedServers.filterNot { it.isCloudStream } }
    val cloudServers = remember(sortedServers) { sortedServers.filter { it.isCloudStream }.distinctBy { it.id } }
    val heroServer = regularServers.firstOrNull()
    val remainingRegularServers = remember(regularServers, heroServer?.id) {
        if (regularServers.size > 1) {
            regularServers.drop(1).filterNot { it.id == heroServer?.id }.distinctBy { it.id }
        } else emptyList()
    }
    val sourcesListState = rememberLazyListState()

    val reduceMotion = LocalReduceMotion.current
    val fontScale = LocalDensity.current.fontScale
    val showBar = availableTransportOptions.isNotEmpty() || audioDropdownItems.isNotEmpty() ||
        qualityDropdownItems.isNotEmpty() || servers.size > 1
    val audioFooterHint = remember(preferredAudioLanguage, preferredQualityLabel) {
        if (preferredAudioLanguage.isNotBlank() && preferredAudioLanguage != "auto") {
            val prefLabel = PlaybackLanguageOptions.labelForAudio(preferredAudioLanguage)
            val qHint = if (preferredQualityLabel.isNotBlank() && !preferredQualityLabel.equals("Auto", ignoreCase = true)) {
                " · $preferredQualityLabel"
            } else ""
            "Auto-play prefers $prefLabel$qHint"
        } else null
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned single-row quiet filter & sort bar (48dp total — reclaims ~176dp on landscape phones)
        if (showBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
            ) {
                val filterRowMod = if (fontScale >= 1.4f) {
                    Modifier.weight(1f).horizontalScroll(rememberScrollState())
                } else {
                    Modifier.weight(1f)
                }
                Row(
                    modifier = filterRowMod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                ) {
                    if (availableTransportOptions.isNotEmpty()) {
                        SourcesFilterDropdown(
                            label = if (selectedCategory == StreamCategoryFilter.ALL) "All" else selectedCategory.label,
                            isActive = selectedCategory != StreamCategoryFilter.ALL,
                            items = availableTransportOptions,
                            selectedValue = selectedCategory,
                            onSelect = onSelectCategory,
                            alignEnd = false
                        )
                    }
                    if (audioDropdownItems.isNotEmpty()) {
                        SourcesFilterDropdown(
                            label = if (selectedAudioChip == "ALL") "Audio" else SmartStreamSelection.audioChipLabel(selectedAudioChip),
                            isActive = selectedAudioChip != "ALL",
                            items = audioDropdownItems,
                            selectedValue = selectedAudioChip,
                            onSelect = onSelectAudioChip,
                            alignEnd = false,
                            footerHint = audioFooterHint,
                            modifier = Modifier.widthIn(max = 108.dp)
                        )
                    }
                    if (qualityDropdownItems.isNotEmpty()) {
                        val alignQualityEnd = availableTransportOptions.isEmpty() && audioDropdownItems.isEmpty()
                        SourcesFilterDropdown(
                            label = if (selectedQualityChip == "ALL") "Quality" else selectedQualityChip,
                            isActive = selectedQualityChip != "ALL",
                            items = qualityDropdownItems,
                            selectedValue = selectedQualityChip,
                            onSelect = onSelectQualityChip,
                            alignEnd = alignQualityEnd
                        )
                    }
                }

                if (servers.size > 1) {
                    SourceSortDropdown(
                        selectedSort = selectedSort,
                        onSelectSort = onSelectSort,
                        compactIconOnly = true
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HairlineWidth)
                    .background(EuthopiarColors.HairlineDivider)
            )
        }

        LazyColumn(
            state = sourcesListState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
            contentPadding = PaddingValues(top = Dimens.spacing8, bottom = Dimens.spacing24)
        ) {
            if (onSearchAudioSources != null) {
                item(key = "audio_source_search") {
                    AudioSourceSearchButton(isSearchingAudioSources, audioSourceSearchMessage, onSearchAudioSources)
                }
            }

            // Only-cloud notice banner
            if (onlyCloudStreamsFound || (regularServers.isEmpty() && cloudServers.isNotEmpty())) {
                item(key = "only_cloud_banner", contentType = "only_cloud_banner") {
                    val bannerShape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing4)
                            .clip(bannerShape)
                            .background(Color(0xFFFFB74D).copy(alpha = 0.12f))
                            .border(HairlineWidth, Color(0xFFFFB74D).copy(alpha = 0.36f), bannerShape)
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = Color(0xFFFFCC80),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Only cloud download streams found. Tap one below to play (seeking may be limited).",
                            style = PlayerTokens.RowMeta.copy(color = Color(0xFFFFE0B2)),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Empty state
            if (regularServers.isEmpty() && cloudServers.isEmpty()) {
                item(key = "empty_sources_state", contentType = "empty_sources_state") {
                    val activeSummary = buildList {
                        if (selectedQualityChip != "ALL") add(selectedQualityChip)
                        if (selectedAudioChip != "ALL") add(SmartStreamSelection.audioChipLabel(selectedAudioChip))
                        if (selectedCategory != StreamCategoryFilter.ALL) add(selectedCategory.label)
                    }.joinToString(" · ")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Dimens.spacing40, horizontal = Dimens.spacing24),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        Text(
                            text = "No matching sources",
                            style = PlayerTokens.SheetSubtitle,
                            color = EuthopiarColors.TextWhite82
                        )
                        if (activeSummary.isNotBlank()) {
                            Text(
                                text = activeSummary,
                                style = PlayerTokens.RowMeta.copy(fontSize = 12.sp),
                                color = EuthopiarColors.TextWhite54
                            )
                        }
                        if (activeSummary.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = Dimens.minTouchTarget)
                                    .playerPressable(
                                        isWhiteElement = true,
                                        role = Role.Button,
                                        onClickLabel = "Clear filters",
                                        onClick = {
                                            onSelectCategory(StreamCategoryFilter.ALL)
                                            onSelectAudioChip("ALL")
                                            onSelectQualityChip("ALL")
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(PlayerTokens.RadiusSmall)
                                        .background(Color.White)
                                        .tvFocusable(shape = PlayerTokens.RadiusSmall)
                                        .padding(horizontal = Dimens.spacing16),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Clear filters",
                                        style = PlayerTokens.PillText,
                                        color = PlayerTokens.LabelDark,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Hero / Recommended seekable stream
                if (heroServer != null) {
                    item(key = "hero_stream_${heroServer.id}", contentType = "hero_stream") {
                        val isSelected = heroServer.id == selectedServer?.id
                        Box(modifier = Modifier.padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing4)) {
                            StreamHeroCard(
                                server = heroServer,
                                isSelected = isSelected,
                                badgeLabel = if (selectedSort == SourceSortOption.BEST_MATCH) "Recommended" else "Top match",
                                onClick = { onSelectServer(heroServer) },
                                onDownload = onDownloadServer?.let { download -> { download(heroServer) } }
                            )
                        }
                    }
                }

                // Remaining seekable streams
                items(remainingRegularServers, key = { it.id }, contentType = { "regular_stream" }) { server ->
                    val isSelected = server.id == selectedServer?.id
                    SourceItemRow(
                        server = server,
                        isSelected = isSelected,
                        onClick = { onSelectServer(server) },
                        onDownload = onDownloadServer?.let { download -> { download(server) } }
                    )
                }

                // Separated Cloud Download Streams section (never auto-played; tap shows warning dialog)
                if (cloudServers.isNotEmpty()) {
                    item(key = "cloud_streams_header", contentType = "cloud_streams_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = Dimens.spacing12, end = Dimens.spacing12, top = Dimens.spacing16, bottom = Dimens.spacing4)
                        ) {
                            Text(
                                text = "Cloud streams · limited seek",
                                style = PlayerTokens.SectionLabel.copy(color = Color(0xFFFFCC80)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Download-style servers · excluded from auto-play",
                                style = PlayerTokens.RowMeta.copy(fontSize = 11.sp),
                                color = Color.White.copy(alpha = 0.60f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    items(cloudServers, key = { "cloud_${it.id}" }, contentType = { "cloud_stream" }) { server ->
                        val isSelected = server.id == selectedServer?.id
                        val cardShape = RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.spacing12, vertical = 2.dp)
                                .clip(cardShape)
                                .border(HairlineWidth, Color(0xFFFFB74D).copy(alpha = 0.24f), cardShape)
                                .background(Color(0xFFFFB74D).copy(alpha = 0.04f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = Dimens.spacing12, end = Dimens.spacing12, top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = null,
                                    tint = Color(0xFFFFCC80),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Cloud · limited seek",
                                    style = PlayerTokens.PillText.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                                    color = Color(0xFFFFCC80),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            SourceItemRow(
                                server = server,
                                isSelected = isSelected,
                                onClick = { onSelectServer(server) },
                                onDownload = onDownloadServer?.let { download -> { download(server) } }
                            )
                        }
                    }
                }
            }

            // STILL SEARCHING Footer
            item(key = "searching_footer", contentType = "searching_footer") {
                AnimatedVisibility(
                    visible = isSearching,
                    enter = fadeIn(tween(if (reduceMotion) PlayerTokens.ReduceMotionFadeInMs else 150)),
                    exit = if (reduceMotion) {
                        fadeOut(tween(PlayerTokens.ReduceMotionFadeOutMs))
                    } else {
                        fadeOut(tween(PlayerTokens.SourcesFooterFadeMs)) +
                            androidx.compose.animation.shrinkVertically(tween(PlayerTokens.SourcesFooterCollapseMs, easing = PlayerTokens.EaseIn))
                    }
                ) {
                    SearchingFooter(count = servers.size)
                }
            }
        }
    }
}

private fun Modifier.panelInnerChip(shape: androidx.compose.ui.graphics.Shape): Modifier =
    this
        .clip(shape)
        .background(Color.White.copy(alpha = 0.08f), shape)
        .border(HairlineWidth, Color.White.copy(alpha = 0.14f), shape)

private data class SourcesDropdownItem<T>(
    val value: T,
    val label: String,
    val count: Int
)

@Composable
private fun <T> SourcesFilterDropdown(
    label: String,
    isActive: Boolean,
    items: List<SourcesDropdownItem<T>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    alignEnd: Boolean,
    footerHint: String? = null,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    var keepPopupMounted by remember { mutableStateOf(false) }
    var popupRevealed by remember { mutableStateOf(false) }
    val reduceMotion = LocalReduceMotion.current

    DisposableEffect(Unit) {
        onDispose {
            isExpanded = false
            keepPopupMounted = false
            popupRevealed = false
        }
    }

    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            keepPopupMounted = true
            popupRevealed = true
        } else {
            popupRevealed = false
            if (keepPopupMounted) {
                kotlinx.coroutines.delay(if (reduceMotion) 100L else Motion.DurationPopoverExit.toLong())
                keepPopupMounted = false
            }
        }
    }

    val chevronAngle by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint),
        label = "filterChevronAngle"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isActive -> Color.White
            isExpanded -> EuthopiarColors.SurfacePressed
            else -> EuthopiarColors.SurfaceSubtle
        },
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "filterBgColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) Color.White else EuthopiarColors.HairlineBorder,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "filterBorderColor"
    )
    val textColor by animateColorAsState(
        targetValue = if (isActive) PlayerTokens.LabelDark else EuthopiarColors.TextWhite82,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "filterTextColor"
    )
    val chevronColor by animateColorAsState(
        targetValue = if (isActive) PlayerTokens.LabelDark else EuthopiarColors.TextWhite54,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "filterChevronColor"
    )

    Box(modifier = modifier.wrapContentSize()) {
        Box(
            modifier = Modifier
                .wrapContentWidth()
                .heightIn(min = Dimens.minTouchTarget)
                .playerPressable(
                    isWhiteElement = isActive,
                    role = Role.DropdownList,
                    onClickLabel = label,
                    onClick = { isExpanded = !isExpanded }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .wrapContentWidth()
                    .height(32.dp)
                    .clip(PlayerTokens.RadiusSmall)
                    .background(bgColor)
                    .border(HairlineWidth, borderColor, PlayerTokens.RadiusSmall)
                    .tvFocusable(shape = PlayerTokens.RadiusSmall)
                    .padding(horizontal = Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
            ) {
                Text(
                    text = label,
                    style = PlayerTokens.PillText.tabularNumbers(),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = chevronColor,
                    modifier = Modifier
                        .size(Dimens.iconS)
                        .graphicsLayer { rotationZ = chevronAngle }
                )
            }
        }

        if (keepPopupMounted) {
            val density = LocalDensity.current
            Popup(
                alignment = if (alignEnd) Alignment.TopEnd else Alignment.TopStart,
                offset = IntOffset(0, with(density) { 44.dp.roundToPx() }),
                onDismissRequest = { isExpanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Box(
                    modifier = Modifier
                        .originPopoverReveal(
                            visible = popupRevealed,
                            pivotFractionX = if (alignEnd) 1f else 0f,
                            pivotFractionY = 0f
                        )
                        .widthIn(min = 176.dp, max = 240.dp)
                        .heightIn(max = 264.dp)
                        .sheetGlass(PlayerTokens.RadiusMedium)
                        .padding(Dimens.spacing4)
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                    ) {
                        items.forEach { item ->
                            val isSelected = item.value == selectedValue
                            val isZero = item.count == 0 && !isSelected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.minTouchTarget)
                                    .clip(PlayerTokens.RadiusSmall)
                                    .background(if (isSelected) EuthopiarColors.SurfacePressed else Color.Transparent)
                                    .tvFocusable(shape = PlayerTokens.RadiusSmall)
                                    .playerPressable(
                                        role = Role.Button,
                                        onClickLabel = "${item.label} (${item.count})"
                                    ) {
                                        onSelect(item.value)
                                        isExpanded = false
                                    }
                                    .padding(horizontal = Dimens.spacing12),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.label,
                                    color = if (isZero) EuthopiarColors.TextWhite38 else Color.White,
                                    style = PlayerTokens.RowTitle.copy(fontSize = 13.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(Dimens.spacing8))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    Text(
                                        text = "${item.count}",
                                        style = PlayerTokens.RowMeta.copy(fontSize = 12.sp).tabularNumbers(),
                                        color = if (isZero) EuthopiarColors.TextWhite38 else EuthopiarColors.TextWhite54,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .size(Dimens.iconS)
                                                .clip(PlayerTokens.RadiusCircle)
                                                .background(Color.White),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = PlayerTokens.LabelDark,
                                                modifier = Modifier.size(Dimens.iconXS)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!footerHint.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.spacing8)
                                    .height(HairlineWidth)
                                    .background(EuthopiarColors.HairlineDivider)
                            )
                            Text(
                                text = footerHint,
                                style = PlayerTokens.RowMeta.copy(fontSize = 11.sp),
                                color = EuthopiarColors.TextWhite54,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8)
                            )
                        }
                    }
                }
            }
        }
    }
}
