package com.euthopiar.ui.settings.pages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.ui.player.subtitles.CaptionAnimationStyle
import com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle
import com.euthopiar.ui.player.subtitles.CaptionEdgeStyle
import com.euthopiar.ui.player.subtitles.CaptionFontStyle
import com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign
import com.euthopiar.ui.player.subtitles.CaptionStyleConfig
import com.euthopiar.ui.player.subtitles.CaptionVerticalPosition
import com.euthopiar.ui.player.subtitles.SubtitlePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlaybackSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository.getInstance(application)

    val maxSupportedBufferSizeMb: Int = PreferencesRepository.getMaxSupportedBufferSizeMb(application)

    private val _defaultQuality = MutableStateFlow("Auto")
    val defaultQuality: StateFlow<String> = _defaultQuality.asStateFlow()

    private val _askSourceBeforePlay = MutableStateFlow(false)
    val askSourceBeforePlay: StateFlow<Boolean> = _askSourceBeforePlay.asStateFlow()

    private val _autoPlayNext = MutableStateFlow(true)
    val autoPlayNext: StateFlow<Boolean> = _autoPlayNext.asStateFlow()

    private val _autoSkipIntro = MutableStateFlow(false)
    val autoSkipIntro: StateFlow<Boolean> = _autoSkipIntro.asStateFlow()

    private val _skipIntroDuration = MutableStateFlow(85)
    val skipIntroDuration: StateFlow<Int> = _skipIntroDuration.asStateFlow()

    private val _skipOutroDuration = MutableStateFlow(90)
    val skipOutroDuration: StateFlow<Int> = _skipOutroDuration.asStateFlow()

    private val _countdownDuration = MutableStateFlow(10)
    val countdownDuration: StateFlow<Int> = _countdownDuration.asStateFlow()

    private val _seekInterval = MutableStateFlow(10)
    val seekInterval: StateFlow<Int> = _seekInterval.asStateFlow()

    private val _subtitleSize = MutableStateFlow(18)
    val subtitleSize: StateFlow<Int> = _subtitleSize.asStateFlow()

    private val _subtitleBgEnabled = MutableStateFlow(true)
    val subtitleBgEnabled: StateFlow<Boolean> = _subtitleBgEnabled.asStateFlow()

    private val _subtitleColor = MutableStateFlow("WHITE")
    val subtitleColor: StateFlow<String> = _subtitleColor.asStateFlow()

    private val _subtitleOutline = MutableStateFlow(true)
    val subtitleOutline: StateFlow<Boolean> = _subtitleOutline.asStateFlow()

    private val _captionStyle = MutableStateFlow(CaptionStyleConfig())
    val captionStyle: StateFlow<CaptionStyleConfig> = _captionStyle.asStateFlow()

    private val _externalSubtitlesEnabled = MutableStateFlow(true)
    val externalSubtitlesEnabled: StateFlow<Boolean> = _externalSubtitlesEnabled.asStateFlow()

    private val _bufferSizeMb = MutableStateFlow(50)
    val bufferSizeMb: StateFlow<Int> = _bufferSizeMb.asStateFlow()

    private val _hardwareAcceleration = MutableStateFlow(true)
    val hardwareAcceleration: StateFlow<Boolean> = _hardwareAcceleration.asStateFlow()

    private val _smartFailover = MutableStateFlow(false)
    val smartFailover: StateFlow<Boolean> = _smartFailover.asStateFlow()

    private val _audioPassthrough = MutableStateFlow(false)
    val audioPassthrough: StateFlow<Boolean> = _audioPassthrough.asStateFlow()


    private fun <T> kotlinx.coroutines.flow.Flow<T>.eager(initial: T) =
        stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, initial)

    val preferredAudioLanguage: StateFlow<String> = prefs.preferredAudioLanguage.eager("default")
    val secondaryAudioLanguage: StateFlow<String?> = prefs.secondaryAudioLanguage.eager(null)
    val preferredSubtitleLanguage: StateFlow<String> = prefs.preferredSubtitleLanguage.eager("en")
    val secondarySubtitleLanguage: StateFlow<String?> = prefs.secondarySubtitleLanguage.eager(null)
    val showOnlyPreferredSubtitles: StateFlow<Boolean> = prefs.showOnlyPreferredSubtitles.eager(false)

    val autoSyncOnStart: StateFlow<Boolean> = prefs.autoSyncOnStart.eager(false)
    val autoSyncAggressive: StateFlow<Boolean> = prefs.autoSyncAggressive.eager(true)
    val autoSyncToleranceMs: StateFlow<Int> = prefs.autoSyncToleranceMs.eager(300)
    fun setAutoSyncOnStart(v: Boolean) { viewModelScope.launch { prefs.setAutoSyncOnStart(v) } }
    fun setAutoSyncAggressive(v: Boolean) { viewModelScope.launch { prefs.setAutoSyncAggressive(v) } }
    fun setAutoSyncToleranceMs(v: Int) { viewModelScope.launch { prefs.setAutoSyncToleranceMs(v) } }

    val audioSyncFallback: StateFlow<Boolean> = prefs.audioSyncFallback.eager(false)
    val audioSyncSampling: StateFlow<String> = prefs.audioSyncSampling.eager("LOW")
    fun setAudioSyncFallback(v: Boolean) { viewModelScope.launch { prefs.setAudioSyncFallback(v) } }
    fun setAudioSyncSampling(v: String) { viewModelScope.launch { prefs.setAudioSyncSampling(v) } }

    val speechModel: StateFlow<com.euthopiar.ui.player.audiosync.SpeechModelState> =
        com.euthopiar.ui.player.audiosync.SubtitleSyncStatus.speechModel
    init { com.euthopiar.ui.player.audiosync.AudioSyncRuntime.initialize(application) }
    fun downloadSpeechModel() { com.euthopiar.ui.player.audiosync.SubtitleSyncStatus.modelActions?.download() }
    fun deleteSpeechModel() { com.euthopiar.ui.player.audiosync.SubtitleSyncStatus.modelActions?.delete() }

    fun setPreferredAudioLanguage(v: String) { viewModelScope.launch { prefs.setPreferredAudioLanguage(v) } }
    fun setSecondaryAudioLanguage(v: String?) { viewModelScope.launch { prefs.setSecondaryAudioLanguage(v) } }
    fun setPreferredSubtitleLanguage(v: String) { viewModelScope.launch { prefs.setPreferredSubtitleLanguage(v) } }
    fun setSecondarySubtitleLanguage(v: String?) { viewModelScope.launch { prefs.setSecondarySubtitleLanguage(v) } }
    fun setShowOnlyPreferredSubtitles(v: Boolean) { viewModelScope.launch { prefs.setShowOnlyPreferredSubtitles(v) } }

    private val _audioDecoderMode = MutableStateFlow(com.euthopiar.ui.player.AudioDecoderMode.AUTO)
    val audioDecoderMode: StateFlow<com.euthopiar.ui.player.AudioDecoderMode> = _audioDecoderMode.asStateFlow()

    init {
        viewModelScope.launch { prefs.defaultQuality.collect { _defaultQuality.value = it } }
        viewModelScope.launch { prefs.askSourceBeforePlay.collect { _askSourceBeforePlay.value = it } }
        viewModelScope.launch { prefs.autoPlayNextEpisode.collect { _autoPlayNext.value = it } }
        viewModelScope.launch { prefs.autoSkipIntro.collect { _autoSkipIntro.value = it } }
        viewModelScope.launch { prefs.skipIntroDurationSeconds.collect { _skipIntroDuration.value = it } }
        viewModelScope.launch { prefs.skipOutroDurationSeconds.collect { _skipOutroDuration.value = it } }
        viewModelScope.launch { prefs.countdownNextEpisodeSeconds.collect { _countdownDuration.value = it } }
        viewModelScope.launch { prefs.seekIntervalSeconds.collect { _seekInterval.value = it } }
        viewModelScope.launch {
            prefs.captionStyleConfig.collect { config ->
                _captionStyle.value = config
                _subtitleSize.value = config.safeFontSizeSp
                _subtitleBgEnabled.value = config.backgroundEnabled
                _subtitleColor.value = config.color
                _subtitleOutline.value = config.outlineEnabled
            }
        }
        viewModelScope.launch { prefs.externalSubtitlesEnabled.collect { _externalSubtitlesEnabled.value = it } }
        viewModelScope.launch { prefs.playbackBufferSizeMb.collect { _bufferSizeMb.value = it } }
        viewModelScope.launch { prefs.hardwareAccelerationEnabled.collect { _hardwareAcceleration.value = it } }
        viewModelScope.launch { prefs.smartFailoverEnabled.collect { _smartFailover.value = it } }
        viewModelScope.launch { prefs.audioPassthroughEnabled.collect { _audioPassthrough.value = it } }
        viewModelScope.launch {
            prefs.audioDecoderMode.collect {
                _audioDecoderMode.value = com.euthopiar.ui.player.AudioDecoderMode.fromPreference(it)
            }
        }
    }

    fun setDefaultQuality(quality: String) {
        _defaultQuality.value = quality
        viewModelScope.launch { prefs.setDefaultQuality(quality) }
    }

    fun setAskSourceBeforePlay(enabled: Boolean) {
        _askSourceBeforePlay.value = enabled
        viewModelScope.launch { prefs.setAskSourceBeforePlay(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        _autoPlayNext.value = enabled
        viewModelScope.launch { prefs.setAutoPlayNextEpisode(enabled) }
    }

    fun setAutoSkipIntro(enabled: Boolean) {
        _autoSkipIntro.value = enabled
        viewModelScope.launch { prefs.setAutoSkipIntro(enabled) }
    }

    fun setSkipIntroDuration(seconds: Int) {
        _skipIntroDuration.value = seconds
        viewModelScope.launch { prefs.setSkipIntroDurationSeconds(seconds) }
    }

    fun setSkipOutroDuration(seconds: Int) {
        _skipOutroDuration.value = seconds
        viewModelScope.launch { prefs.setSkipOutroDurationSeconds(seconds) }
    }

    fun setCountdownDuration(seconds: Int) {
        _countdownDuration.value = seconds
        viewModelScope.launch { prefs.setCountdownNextEpisodeSeconds(seconds) }
    }

    fun setSeekInterval(seconds: Int) {
        _seekInterval.value = seconds
        viewModelScope.launch { prefs.setSeekIntervalSeconds(seconds) }
    }

    fun setSubtitleSize(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(CaptionStyleConfig.MIN_FONT_SIZE_SP, CaptionStyleConfig.MAX_FONT_SIZE_SP)
        _subtitleSize.value = clamped
        _captionStyle.value = _captionStyle.value.copy(fontSizeSp = clamped)
        viewModelScope.launch { prefs.setSubtitleSizeSp(clamped) }
    }

    fun setSubtitleBgEnabled(enabled: Boolean) {
        _subtitleBgEnabled.value = enabled
        val nextBg = if (enabled) {
            if (_captionStyle.value.backgroundStyle == CaptionBackgroundStyle.NONE) CaptionBackgroundStyle.SOFT_PILL
            else _captionStyle.value.backgroundStyle
        } else {
            CaptionBackgroundStyle.NONE
        }
        _captionStyle.value = _captionStyle.value.copy(backgroundStyle = nextBg)
        viewModelScope.launch { prefs.setSubtitleBackgroundEnabled(enabled) }
    }

    fun setSubtitleColor(color: String) {
        val clean = color.trim().uppercase()
        _subtitleColor.value = clean
        _captionStyle.value = _captionStyle.value.copy(color = clean)
        viewModelScope.launch { prefs.setSubtitleColor(clean) }
    }

    fun setSubtitleOutline(enabled: Boolean) {
        _subtitleOutline.value = enabled
        val nextEdge = if (enabled) {
            if (_captionStyle.value.edgeStyle == CaptionEdgeStyle.NONE) CaptionEdgeStyle.DROP_SHADOW
            else _captionStyle.value.edgeStyle
        } else {
            CaptionEdgeStyle.NONE
        }
        _captionStyle.value = _captionStyle.value.copy(edgeStyle = nextEdge)
        viewModelScope.launch { prefs.setSubtitleOutline(enabled) }
    }

    fun applyCaptionPreset(preset: SubtitlePreset) {
        val updated = preset.toConfigPreservingPlacement(_captionStyle.value)
        _captionStyle.value = updated
        _subtitleSize.value = updated.safeFontSizeSp
        _subtitleColor.value = updated.color
        _subtitleBgEnabled.value = updated.backgroundEnabled
        _subtitleOutline.value = updated.outlineEnabled
        viewModelScope.launch { prefs.applyCaptionPreset(preset) }
    }

    fun setCaptionFontStyle(style: CaptionFontStyle) {
        _captionStyle.value = _captionStyle.value.copy(fontStyle = style)
        viewModelScope.launch { prefs.setCaptionFontStyle(style) }
    }

    fun setCaptionBold(bold: Boolean) {
        _captionStyle.value = _captionStyle.value.copy(isBold = bold)
        viewModelScope.launch { prefs.setCaptionBold(bold) }
    }

    fun setCaptionEdgeStyle(style: CaptionEdgeStyle) {
        _captionStyle.value = _captionStyle.value.copy(edgeStyle = style)
        _subtitleOutline.value = style != CaptionEdgeStyle.NONE
        viewModelScope.launch { prefs.setCaptionEdgeStyle(style) }
    }

    fun setCaptionBackgroundStyle(style: CaptionBackgroundStyle) {
        _captionStyle.value = _captionStyle.value.copy(backgroundStyle = style)
        _subtitleBgEnabled.value = style != CaptionBackgroundStyle.NONE
        viewModelScope.launch { prefs.setCaptionBackgroundStyle(style) }
    }

    fun setCaptionBackgroundOpacity(opacityPercent: Int) {
        val clamped = opacityPercent.coerceIn(0, 100)
        _captionStyle.value = _captionStyle.value.copy(backgroundOpacityPercent = clamped)
        viewModelScope.launch { prefs.setCaptionBackgroundOpacity(clamped) }
    }

    fun setCaptionAnimationStyle(style: CaptionAnimationStyle) {
        _captionStyle.value = _captionStyle.value.copy(animationStyle = style)
        viewModelScope.launch { prefs.setCaptionAnimationStyle(style) }
    }

    fun setCaptionVerticalPosition(position: CaptionVerticalPosition) {
        _captionStyle.value = _captionStyle.value.copy(verticalPosition = position)
        viewModelScope.launch { prefs.setCaptionVerticalPosition(position) }
    }

    fun setCaptionHorizontalAlign(align: CaptionHorizontalAlign) {
        _captionStyle.value = _captionStyle.value.copy(horizontalAlign = align)
        viewModelScope.launch { prefs.setCaptionHorizontalAlign(align) }
    }

    fun setCaptionVerticalOffsetPercent(offsetPercent: Int) {
        val clamped = offsetPercent.coerceIn(0, CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT)
        _captionStyle.value = _captionStyle.value.copy(verticalOffsetPercent = clamped)
        viewModelScope.launch { prefs.setCaptionVerticalOffsetPercent(clamped) }
    }

    fun setExternalSubtitlesEnabled(enabled: Boolean) {
        _externalSubtitlesEnabled.value = enabled
        viewModelScope.launch { prefs.setExternalSubtitlesEnabled(enabled) }
    }

    fun setBufferSizeMb(sizeMb: Int) {
        _bufferSizeMb.value = sizeMb
        viewModelScope.launch { prefs.setPlaybackBufferSizeMb(sizeMb) }
    }

    fun setHardwareAcceleration(enabled: Boolean) {
        _hardwareAcceleration.value = enabled
        viewModelScope.launch { prefs.setHardwareAccelerationEnabled(enabled) }
    }

    fun setSmartFailover(enabled: Boolean) {
        _smartFailover.value = enabled
        viewModelScope.launch { prefs.setSmartFailoverEnabled(enabled) }
    }

    fun setAudioPassthrough(enabled: Boolean) {
        _audioPassthrough.value = enabled
        viewModelScope.launch { prefs.setAudioPassthroughEnabled(enabled) }
    }

    fun setAudioDecoderMode(mode: com.euthopiar.ui.player.AudioDecoderMode) {
        _audioDecoderMode.value = mode
        viewModelScope.launch { prefs.setAudioDecoderMode(mode.prefValue) }
    }

    data class PlaybackSettingsSnapshot(
        val defaultQuality: String,
        val bufferSizeMb: Int,
        val hardwareAcceleration: Boolean,
        val smartFailover: Boolean,
        val audioPassthrough: Boolean,
        val audioDecoderMode: com.euthopiar.ui.player.AudioDecoderMode,
        val preferredAudioLanguage: String,
        val preferredSubtitleLanguage: String,
        val seekInterval: Int,
        val autoPlayNext: Boolean,
        val autoSkipIntro: Boolean,
        val skipIntroDuration: Int,
        val skipOutroDuration: Int,
        val countdownDuration: Int,
        val captionStyle: CaptionStyleConfig,
        val externalSubtitlesEnabled: Boolean
    )

    fun captureSnapshot(): PlaybackSettingsSnapshot = PlaybackSettingsSnapshot(
        defaultQuality = _defaultQuality.value,
        bufferSizeMb = _bufferSizeMb.value,
        hardwareAcceleration = _hardwareAcceleration.value,
        smartFailover = _smartFailover.value,
        audioPassthrough = _audioPassthrough.value,
        audioDecoderMode = _audioDecoderMode.value,
        preferredAudioLanguage = preferredAudioLanguage.value,
        preferredSubtitleLanguage = preferredSubtitleLanguage.value,
        seekInterval = _seekInterval.value,
        autoPlayNext = _autoPlayNext.value,
        autoSkipIntro = _autoSkipIntro.value,
        skipIntroDuration = _skipIntroDuration.value,
        skipOutroDuration = _skipOutroDuration.value,
        countdownDuration = _countdownDuration.value,
        captionStyle = _captionStyle.value,
        externalSubtitlesEnabled = _externalSubtitlesEnabled.value
    )

    fun restoreSnapshot(snapshot: PlaybackSettingsSnapshot) {
        setDefaultQuality(snapshot.defaultQuality)
        setBufferSizeMb(snapshot.bufferSizeMb)
        setHardwareAcceleration(snapshot.hardwareAcceleration)
        setSmartFailover(snapshot.smartFailover)
        setAudioPassthrough(snapshot.audioPassthrough)
        setAudioDecoderMode(snapshot.audioDecoderMode)
        setPreferredAudioLanguage(snapshot.preferredAudioLanguage)
        setPreferredSubtitleLanguage(snapshot.preferredSubtitleLanguage)
        setSeekInterval(snapshot.seekInterval)
        setAutoPlayNext(snapshot.autoPlayNext)
        setAutoSkipIntro(snapshot.autoSkipIntro)
        setSkipIntroDuration(snapshot.skipIntroDuration)
        setSkipOutroDuration(snapshot.skipOutroDuration)
        setCountdownDuration(snapshot.countdownDuration)
        setSubtitleSize(snapshot.captionStyle.safeFontSizeSp)
        setSubtitleColor(snapshot.captionStyle.color)
        setCaptionFontStyle(snapshot.captionStyle.fontStyle)
        setCaptionBold(snapshot.captionStyle.isBold)
        setCaptionEdgeStyle(snapshot.captionStyle.edgeStyle)
        setCaptionBackgroundStyle(snapshot.captionStyle.backgroundStyle)
        setCaptionBackgroundOpacity(snapshot.captionStyle.safeBackgroundOpacityPercent)
        setCaptionAnimationStyle(snapshot.captionStyle.animationStyle)
        setCaptionVerticalPosition(snapshot.captionStyle.verticalPosition)
        setCaptionHorizontalAlign(snapshot.captionStyle.horizontalAlign)
        setCaptionVerticalOffsetPercent(snapshot.captionStyle.safeVerticalOffsetPercent)
        setExternalSubtitlesEnabled(snapshot.externalSubtitlesEnabled)
    }

    fun resetDefaults() {
        setDefaultQuality("Auto")
        setBufferSizeMb(50)
        setHardwareAcceleration(true)
        setSmartFailover(false)
        setAudioPassthrough(false)
        setAudioDecoderMode(com.euthopiar.ui.player.AudioDecoderMode.AUTO)
        setSeekInterval(10)
        setAutoPlayNext(true)
        setAutoSkipIntro(false)
        setSkipIntroDuration(85)
        setSkipOutroDuration(90)
        setCountdownDuration(10)
        val def = CaptionStyleConfig()
        _captionStyle.value = def
        _subtitleSize.value = def.safeFontSizeSp
        _subtitleColor.value = def.color
        _subtitleBgEnabled.value = def.backgroundEnabled
        _subtitleOutline.value = def.outlineEnabled
        viewModelScope.launch { prefs.resetCaptionStyleDefaults() }
        setExternalSubtitlesEnabled(true)
    }
}
