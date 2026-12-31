package com.euthopiar.ui.settings.pages

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.player.AudioDecoderMode
import com.euthopiar.ui.player.AvailableLanguageChoices
import com.euthopiar.ui.player.subtitles.CaptionAnimationStyle
import com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle
import com.euthopiar.ui.player.subtitles.SubtitlePreset
import com.euthopiar.ui.settings.components.CinemaSubtitlePreviewBlock
import com.euthopiar.ui.settings.components.PlaybackV3Option
import com.euthopiar.ui.settings.components.PlaybackV3PickerDialog
import com.euthopiar.ui.settings.components.PlaybackV3SegmentedRow
import com.euthopiar.ui.settings.components.PlaybackV3StepperRow
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3DrawerWell
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3ResetPill
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalAmoledMode
import dev.chrisbanes.haze.HazeState

/**
 * Option A V3.1 Playback Settings — reorganized into 4 honest categories:
 * 1. Video & streaming (Quality, Buffer, Failover, Source choice, Hardware acceleration)
 * 2. Audio (Preferred languages, Passthrough, Audio decoder)
 * 3. Controls & automations (Seek interval, Auto-play + recessed Countdown, Auto-skip + recessed Intro/Outro)
 * 4. Subtitles & captions (Redesigned 2.39:1 Dark/Bright preview right beside controls, Subtitle studio subpage, Languages, Online lookup, Sync)
 */
@Composable
fun PlaybackSettingsPage(
    onBack: () -> Unit,
    onOpenSubtitleStudio: () -> Unit = {},
    viewModel: PlaybackSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current

    val defaultQuality by viewModel.defaultQuality.collectAsState()
    val askSourceBeforePlay by viewModel.askSourceBeforePlay.collectAsState()
    val autoPlayNext by viewModel.autoPlayNext.collectAsState()
    val autoSkipIntro by viewModel.autoSkipIntro.collectAsState()
    val skipIntroDuration by viewModel.skipIntroDuration.collectAsState()
    val skipOutroDuration by viewModel.skipOutroDuration.collectAsState()
    val countdownDuration by viewModel.countdownDuration.collectAsState()
    val seekInterval by viewModel.seekInterval.collectAsState()
    val subtitleSize by viewModel.subtitleSize.collectAsState()
    val captionStyle by viewModel.captionStyle.collectAsState()
    val externalSubtitlesEnabled by viewModel.externalSubtitlesEnabled.collectAsState()
    val bufferSizeMb by viewModel.bufferSizeMb.collectAsState()
    val hardwareAccel by viewModel.hardwareAcceleration.collectAsState()
    val smartFailover by viewModel.smartFailover.collectAsState()
    val audioPassthrough by viewModel.audioPassthrough.collectAsState()
    val audioDecoderMode by viewModel.audioDecoderMode.collectAsState()
    val prefAudio by viewModel.preferredAudioLanguage.collectAsState()
    val prefAudio2 by viewModel.secondaryAudioLanguage.collectAsState()
    val prefSub by viewModel.preferredSubtitleLanguage.collectAsState()
    val prefSub2 by viewModel.secondarySubtitleLanguage.collectAsState()
    val showOnlyPreferred by viewModel.showOnlyPreferredSubtitles.collectAsState()
    val autoSyncOn by viewModel.autoSyncOnStart.collectAsState()
    val autoSyncThorough by viewModel.autoSyncAggressive.collectAsState()
    val autoSyncTolerance by viewModel.autoSyncToleranceMs.collectAsState()
    val audioSyncOn by viewModel.audioSyncFallback.collectAsState()
    val audioSyncSampling by viewModel.audioSyncSampling.collectAsState()
    val speechModel by viewModel.speechModel.collectAsState()

    var showResetDialog by remember { mutableStateOf(false) }
    var isBrightScene by rememberSaveable { mutableStateOf(false) }
    var captionReplayKey by remember { mutableIntStateOf(0) }

    val qualityOptions = remember { listOf("Auto", "1080p", "720p", "480p") }
    val bufferOptions = remember { listOf(25, 50, 75, 100) }
    val seekOptions = remember { listOf(5, 10, 15, 30) }
    val audioDecoderOptions = remember { AudioDecoderMode.entries }

    val langOptions = remember {
        AvailableLanguageChoices.map { PlaybackV3Option(it.code, it.label) }
    }
    val audioPrimaryOptions = remember {
        listOf(
            PlaybackV3Option("default", "Original (default)", "Original language, never a dub"),
            PlaybackV3Option("device", "Device language")
        ) + langOptions
    }
    val subPrimaryOptions = remember {
        listOf(
            PlaybackV3Option("none", "None", "Don't pick a subtitle automatically"),
            PlaybackV3Option("device", "Device language")
        ) + langOptions
    }
    val secondaryOptions = remember { listOf(PlaybackV3Option("", "None")) + langOptions }
    val toleranceOptions = remember {
        listOf(PlaybackV3Option(0, "Off", "Always retime when a better fit exists")) +
            listOf(100, 200, 300, 400, 500).map { PlaybackV3Option(it, "$it ms") }
    }
    val samplingOptions = remember {
        listOf(
            PlaybackV3Option("OFF", "Off", "Listen during playback only"),
            PlaybackV3Option("LOW", "Low", "Few spots, one connection, small data cap"),
            PlaybackV3Option("HIGH", "High", "More spots, several connections")
        )
    }

    val matchedPreset = remember(captionStyle) { SubtitlePreset.matchingPreset(captionStyle) }
    val presetSummaryLeft = matchedPreset?.label ?: "Custom"
    val bgLabel = when (captionStyle.backgroundStyle) {
        CaptionBackgroundStyle.NONE -> "Clear"
        CaptionBackgroundStyle.SOFT_PILL -> "Dark"
        CaptionBackgroundStyle.GLASS_PILL -> "Glass"
        CaptionBackgroundStyle.SOLID_BOX -> "Solid"
    }
    val animLabel = when (captionStyle.animationStyle) {
        CaptionAnimationStyle.NONE -> "Static"
        CaptionAnimationStyle.FADE -> "Fade"
        CaptionAnimationStyle.SLIDE_UP -> "Slide Up"
        CaptionAnimationStyle.SCALE_POP -> "Soft Pop"
        CaptionAnimationStyle.OPTICAL_FOCUS -> "Focus"
        CaptionAnimationStyle.SMOOTH_WIPE -> "Wipe"
    }
    val presetSummaryRight = "${subtitleSize}sp · $bgLabel · $animLabel"

    SettingsScaffold(
        title = "Playback",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // 1 · Video & streaming
        SettingsV3SectionLabel(title = "Video & streaming", topSpacing = 4.dp)
        SettingsV3Slab(isAmoled = isAmoled) {
            PlaybackV3SegmentedRow(
                title = "Default stream quality",
                subtitle = "Adaptive resolution on playback start",
                options = qualityOptions,
                selected = defaultQuality,
                onSelected = { viewModel.setDefaultQuality(it) },
                labelProvider = { it }
            )

            SettingsV3Divider()

            PlaybackV3SegmentedRow(
                title = "Video buffer size",
                readout = "$bufferSizeMb MB",
                options = bufferOptions,
                selected = bufferSizeMb,
                onSelected = { viewModel.setBufferSizeMb(it) },
                labelProvider = { "${it}M" },
                enabledProvider = { it <= viewModel.maxSupportedBufferSizeMb }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Smart stream failover",
                subtitle = "Switch backup links on stall",
                checked = smartFailover,
                onCheckedChange = { viewModel.setSmartFailover(it) }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Choose source before playing",
                subtitle = "Pick a stream instead of auto-starting one",
                checked = askSourceBeforePlay,
                onCheckedChange = { viewModel.setAskSourceBeforePlay(it) }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Hardware acceleration",
                subtitle = "GPU decode for 4K & HEVC · Restart required",
                checked = hardwareAccel,
                onCheckedChange = { viewModel.setHardwareAcceleration(it) }
            )
        }

        // 2 · Audio (dedicated category)
        SettingsV3SectionLabel(title = "Audio")
        SettingsV3Slab(isAmoled = isAmoled) {
            PlaybackLanguageRow(
                title = "Preferred audio language",
                subtitle = "Picked when the stream has several tracks",
                options = audioPrimaryOptions,
                selected = prefAudio,
                onSelect = { viewModel.setPreferredAudioLanguage(it) },
                hazeState = hazeState
            )

            SettingsV3Divider()

            PlaybackLanguageRow(
                title = "Secondary audio language",
                subtitle = "Fallback when the preferred one is missing",
                options = secondaryOptions,
                selected = prefAudio2 ?: "",
                onSelect = { viewModel.setSecondaryAudioLanguage(it.ifBlank { null }) },
                hazeState = hazeState
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Audio passthrough",
                subtitle = "Send Dolby & DTS direct to receiver",
                checked = audioPassthrough,
                onCheckedChange = { viewModel.setAudioPassthrough(it) }
            )

            SettingsV3Divider()

            PlaybackV3SegmentedRow(
                title = "Audio decoder",
                subtitle = "FFmpeg handles AC3, DTS & TrueHD",
                options = audioDecoderOptions,
                selected = audioDecoderMode,
                onSelected = { viewModel.setAudioDecoderMode(it) },
                labelProvider = { it.label }
            )
        }

        // 3 · Controls & automations (matching recessed wells for both automations)
        SettingsV3SectionLabel(title = "Controls & automations")
        SettingsV3Slab(isAmoled = isAmoled) {
            PlaybackV3SegmentedRow(
                title = "Seek interval",
                subtitle = "Double-tap jump length",
                options = seekOptions,
                selected = seekInterval,
                onSelected = { viewModel.setSeekInterval(it) },
                labelProvider = { "${it}s" }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Auto-play next episode",
                subtitle = "Starts the next episode automatically",
                checked = autoPlayNext,
                onCheckedChange = { viewModel.setAutoPlayNext(it) }
            )
            SettingsV3DrawerWell(
                isAmoled = isAmoled,
                expanded = autoPlayNext
            ) {
                PlaybackV3StepperRow(
                    title = "Countdown duration",
                    value = countdownDuration,
                    unit = "s",
                    onValueChange = { viewModel.setCountdownDuration(it) },
                    min = 3,
                    max = 30,
                    step = 1,
                    inRecessedWell = true
                )
            }

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Auto-skip intro",
                subtitle = "Skips opening & outro credits",
                checked = autoSkipIntro,
                onCheckedChange = { viewModel.setAutoSkipIntro(it) }
            )
            SettingsV3DrawerWell(
                isAmoled = isAmoled,
                expanded = autoSkipIntro
            ) {
                PlaybackV3StepperRow(
                    title = "Intro duration",
                    value = skipIntroDuration,
                    unit = "s",
                    onValueChange = { viewModel.setSkipIntroDuration(it) },
                    min = 10,
                    max = 180,
                    step = 5,
                    inRecessedWell = true
                )
                SettingsV3Divider()
                PlaybackV3StepperRow(
                    title = "Outro duration",
                    value = skipOutroDuration,
                    unit = "s",
                    onValueChange = { viewModel.setSkipOutroDuration(it) },
                    min = 10,
                    max = 180,
                    step = 5,
                    inRecessedWell = true
                )
            }
        }

        // 4 · Subtitles & captions (redesigned preview sits right beside subtitle config!)
        SettingsV3SectionLabel(title = "Subtitles & captions")
        SettingsV3Slab(isAmoled = isAmoled) {
            CinemaSubtitlePreviewBlock(
                captionStyle = captionStyle,
                isBrightScene = isBrightScene,
                onToggleScene = { isBrightScene = it },
                replayKey = captionReplayKey,
                onReplay = { captionReplayKey++ },
                label = "Live preview",
                compact = false,
                presetSummaryLeft = presetSummaryLeft,
                presetSummaryRight = presetSummaryRight,
                modifier = Modifier.padding(horizontal = Dimens.spacing16, vertical = 14.dp)
            )

            SettingsV3Divider()

            SettingsV3NavRow(
                title = "Subtitle studio",
                onClick = onOpenSubtitleStudio
            )

            SettingsV3Divider()

            PlaybackLanguageRow(
                title = "Preferred subtitle language",
                subtitle = "Selected automatically when available",
                options = subPrimaryOptions,
                selected = prefSub,
                onSelect = { viewModel.setPreferredSubtitleLanguage(it) },
                hazeState = hazeState
            )

            SettingsV3Divider()

            PlaybackLanguageRow(
                title = "Secondary subtitle language",
                subtitle = "Fallback when the preferred one is missing",
                options = secondaryOptions,
                selected = prefSub2 ?: "",
                onSelect = { viewModel.setSecondarySubtitleLanguage(it.ifBlank { null }) },
                hazeState = hazeState
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Show only preferred languages",
                subtitle = "Hide other languages in the subtitle picker",
                checked = showOnlyPreferred,
                onCheckedChange = { viewModel.setShowOnlyPreferredSubtitles(it) }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "External online subtitles",
                subtitle = "OpenSubtitles & SubDL lookup",
                checked = externalSubtitlesEnabled,
                onCheckedChange = { viewModel.setExternalSubtitlesEnabled(it) }
            )

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Auto-sync online subtitles",
                subtitle = "Match embedded subtitle timing (HTTP streams)",
                checked = autoSyncOn,
                onCheckedChange = { viewModel.setAutoSyncOnStart(it) }
            )
            SettingsV3DrawerWell(isAmoled = isAmoled, expanded = autoSyncOn) {
                PlaybackLanguageRow(
                    title = "Sync tolerance",
                    subtitle = "Ignore fixes smaller than this",
                    options = toleranceOptions,
                    selected = autoSyncTolerance,
                    onSelect = { viewModel.setAutoSyncToleranceMs(it) },
                    hazeState = hazeState
                )
                SettingsV3Divider()
                SettingsV3ToggleRow(
                    title = "Thorough search",
                    subtitle = "Slower, but fewer wrong syncs",
                    checked = autoSyncThorough,
                    onCheckedChange = { viewModel.setAutoSyncAggressive(it) }
                )
            }

            SettingsV3Divider()

            SettingsV3ToggleRow(
                title = "Sync subtitles to audio",
                subtitle = "Align to dialogue when nothing else to compare",
                checked = audioSyncOn,
                onCheckedChange = { viewModel.setAudioSyncFallback(it) }
            )
            SettingsV3DrawerWell(isAmoled = isAmoled, expanded = audioSyncOn) {
                PlaybackLanguageRow(
                    title = "Audio sampling",
                    subtitle = "How far the stream is read ahead",
                    options = samplingOptions,
                    selected = audioSyncSampling,
                    onSelect = { viewModel.setAudioSyncSampling(it) },
                    hazeState = hazeState
                )
                if (speechModel.supported) {
                    SettingsV3Divider()
                    SettingsV3NavRow(
                        title = "Speech model (${speechModel.sizeMb} MB)",
                        value = when {
                            speechModel.downloading -> "Downloading… ${(speechModel.progress * 100).toInt()}%"
                            speechModel.downloaded -> "Delete"
                            speechModel.error != null -> "Failed, retry"
                            else -> "Download"
                        },
                        onClick = {
                            if (!speechModel.downloading) {
                                if (speechModel.downloaded) viewModel.deleteSpeechModel() else viewModel.downloadSpeechModel()
                            }
                        }
                    )
                }
            }
        }

        SettingsV3ResetPill(
            text = "Reset playback defaults",
            isAmoled = isAmoled,
            onClick = { showResetDialog = true }
        )

        if (showResetDialog) {
            EuthopiarGlassDialog(
                title = "Reset playback defaults?",
                message = "Restores stream quality, buffer size, audio tracks, automations, and caption styles to defaults.",
                confirmText = "Reset defaults",
                dismissText = "Cancel",
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Throwable) {}
                    viewModel.resetDefaults()
                    showResetDialog = false
                },
                onDismiss = { showResetDialog = false }
            )
        }
    }
}

@Composable
private fun <T> PlaybackLanguageRow(
    title: String,
    subtitle: String,
    options: List<PlaybackV3Option<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    hazeState: HazeState
) {
    var open by remember { mutableStateOf(false) }
    SettingsV3NavRow(
        title = title,
        value = options.firstOrNull { it.value == selected }?.title ?: selected.toString(),
        onClick = { open = true }
    )
    if (open) {
        PlaybackV3PickerDialog(
            title = title,
            subtitle = subtitle,
            options = options,
            selected = selected,
            onSelect = {
                onSelect(it)
                open = false
            },
            onDismiss = { open = false },
            hazeState = hazeState
        )
    }
}
