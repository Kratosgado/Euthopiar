package com.euthopiar.data.preferences

import android.app.ActivityManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.ui.longpress.LongPressSheetStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rawPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "euthopiar_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val scopedStoreLock = Any()
@Volatile private var scopedStore: ProfileScopedDataStore? = null

/** Per-profile view of the settings store. See [ProfileScopedDataStore]. */
val Context.preferencesDataStore: DataStore<Preferences>
    get() = scopedStore ?: synchronized(scopedStoreLock) {
        scopedStore ?: ProfileScopedDataStore(applicationContext.rawPreferencesDataStore).also { scopedStore = it }
    }

internal fun Preferences.getLongSafe(key: Preferences.Key<Long>, default: Long = 0L): Long {
    val raw = asMap()[key] ?: asMap().entries.firstOrNull { it.key.name == key.name }?.value
    return when (raw) {
        is Long -> raw
        is Number -> raw.toLong()
        is String -> raw.toLongOrNull() ?: default
        else -> default
    }
}

internal fun Preferences.getFloatSafe(key: Preferences.Key<Float>, default: Float = 0f): Float {
    val raw = asMap()[key] ?: asMap().entries.firstOrNull { it.key.name == key.name }?.value
    return when (raw) {
        is Float -> raw
        is Number -> raw.toFloat()
        is String -> raw.toFloatOrNull() ?: default
        else -> default
    }
}

enum class CardScaleMode(
    val id: String,
    val label: String,
    val description: String,
    val verticalFactor: Float,
    val horizontalFactor: Float
) {
    FLAGSHIP("flagship", "Large (Default)", "1.74x Vertical, 1.38x Horizontal cards", 1.74f, 1.38f),
    BALANCED("balanced", "Balanced", "1.5x Vertical, 1.25x Horizontal cards", 1.5f, 1.25f),
    COMPACT("compact", "Compact (Original)", "1.0x Vertical, 1.0x Horizontal cards", 1.0f, 1.0f);

    companion object {
        fun fromId(id: String?): CardScaleMode = entries.firstOrNull { it.id == id } ?: FLAGSHIP
    }
}

enum class NavbarStyle(
    val id: String,
    val label: String,
    val description: String
) {
    FLOATING("floating", "Floating glass pill", "Rounded floating pill above the navigation bar"),
    @Deprecated("Docked style is removed; silently falls back to FLOATING")
    DOCKED("docked", "Edge-to-edge bar", "Full width docked at the bottom of the screen");

    companion object {
        fun fromId(id: String?): NavbarStyle = FLOATING
    }
}

enum class Top10Style(
    val id: String,
    val label: String,
    val description: String = ""
) {
    PosterTinted("poster_tinted", "Poster-tinted", "Dynamic poster color bleed and glowing numerals"),
    CinemaOutline("cinema_outline", "Cinema outline", "Architectural etched monochrome numerals with clean OLED contrast");

    companion object {
        fun fromId(id: String?): Top10Style = when (id) {
            CinemaOutline.id, "glass_tab" -> CinemaOutline
            else -> PosterTinted
        }
    }
}

enum class SectionLabelStyle(
    val id: String,
    val label: String,
    val description: String = ""
) {
    AccentBar("accent_bar", "Accent bar", "3dp accent colored bar beside header"),
    Eyebrow("eyebrow", "Eyebrow", "Uppercase tracking label above title"),
    RuleLine("rule_line", "Rule line", "Subtle horizontal divider extending right");

    companion object {
        fun fromId(id: String?): SectionLabelStyle = entries.firstOrNull { it.id == id } ?: AccentBar
    }
}

enum class GlassStyle(
    val id: String,
    val label: String,
    val description: String
) {
    FROSTED("frosted", "Frosted glass", "Subtle 24dp frosted acrylic backdrop blur"),
    LIQUID("liquid", "Liquid glass", "Optical light bending, edge refraction, and fluid lens morphing");

    companion object {
        fun fromId(id: String?): GlassStyle = entries.firstOrNull { it.id == id } ?: LIQUID
    }
}

enum class SettingsAmbienceSource(
    val id: String,
    val label: String,
    val description: String
) {
    BANNER("banner", "Banner", "Ambient glow follows your active pixel banner"),
    PROFILE("profile", "Profile", "Ambient glow follows your active profile avatar");

    companion object {
        fun fromId(id: String?): SettingsAmbienceSource =
            entries.firstOrNull { it.id == id } ?: BANNER
    }
}

enum class MediaDetailsLayoutStyle(
    val id: String,
    val label: String,
    val description: String
) {
    CLASSIC("classic", "Classic", "Current title header, metadata chips, and 5 action tiles"),
    MONOGRAPH("monograph", "Monograph", "Centered editorial serif rhythm with open ghost actions"),
    POSTER_LEDGER("poster_ledger", "Poster", "Flush 2:3 key art beside the title with a quiet utility strip"),
    SCREENING_ROOM("screening_room", "Screening", "Synopsis hook above Play with tonal Save and bare utility row"),
    KEY_ART_STAGE("key_art_stage", "Key-Art", "Full-bleed key-art backdrop that transitions to trailers, plus 3-fact credits");

    companion object {
        fun fromId(id: String?): MediaDetailsLayoutStyle = when (id) {
            "centered_cinema" -> MONOGRAPH
            "poster_lockup" -> POSTER_LEDGER
            "glass_rail" -> SCREENING_ROOM
            else -> entries.firstOrNull { it.id == id } ?: MONOGRAPH
        }
    }
}

enum class EpisodeLayoutStyle(
    val id: String,
    val label: String,
    val description: String
) {
    HORIZONTAL("horizontal", "Horizontal", "Wide cards with liquid inline See all transition"),
    VERTICAL("vertical", "Vertical", "Classic stacked episode rows with descriptions");

    companion object {
        fun fromId(id: String?): EpisodeLayoutStyle =
            entries.firstOrNull { it.id == id } ?: HORIZONTAL
    }
}

/**
 * Thread-safe preferences repository backed by Jetpack DataStore Preferences.
 */
class PreferencesRepository private constructor(private val context: Context) {

    private val safeData: Flow<Preferences> = context.preferencesDataStore.data
        .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }

    private object PreferencesKeys {
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val AUTO_PLAY_NEXT_EPISODE = booleanPreferencesKey("auto_play_next_episode")
        val SEEK_INTERVAL_SECONDS = intPreferencesKey("seek_interval_seconds")
        val ASK_SOURCE_BEFORE_PLAY = booleanPreferencesKey("ask_source_before_play")
        val PLAYER_ASPECT_RATIO = stringPreferencesKey("player_aspect_ratio")
        val PLAYER_BRIGHTNESS_OVERRIDE = floatPreferencesKey("player_brightness_override")
        val PLAYER_BRIGHTNESS_UPDATED_AT_MS = longPreferencesKey("player_brightness_updated_at_ms")
        val SUBTITLE_SIZE_SP = intPreferencesKey("subtitle_size_sp")
        val PREFERRED_AUDIO_LANGUAGE = stringPreferencesKey("preferred_audio_language")
        val SECONDARY_AUDIO_LANGUAGE = stringPreferencesKey("secondary_audio_language")
        val PREFERRED_SUBTITLE_LANGUAGE = stringPreferencesKey("preferred_subtitle_language")
        val SECONDARY_SUBTITLE_LANGUAGE = stringPreferencesKey("secondary_subtitle_language")
        val AUTOSYNC_ON_START = booleanPreferencesKey("subtitle_autosync_on_start")
        val AUTOSYNC_AGGRESSIVE = booleanPreferencesKey("subtitle_autosync_aggressive")
        val AUTOSYNC_TOLERANCE_MS = intPreferencesKey("subtitle_autosync_tolerance_ms")
        val AUDIO_SYNC_FALLBACK = booleanPreferencesKey("audio_sync_fallback_enabled")
        val AUDIO_SYNC_SAMPLING = stringPreferencesKey("audio_sync_sampling_mode")
        val SHOW_ONLY_PREFERRED_SUBTITLES = booleanPreferencesKey("show_only_preferred_subtitles")
        val SUBTITLE_BACKGROUND_ENABLED = booleanPreferencesKey("subtitle_background_enabled")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val SUBTITLE_OUTLINE = booleanPreferencesKey("subtitle_outline")
        // 1.9 Caption Style, Animation & Placement Studio
        val SUBTITLE_FONT_STYLE = stringPreferencesKey("subtitle_font_style")
        val SUBTITLE_BOLD = booleanPreferencesKey("subtitle_bold")
        val SUBTITLE_EDGE_STYLE = stringPreferencesKey("subtitle_edge_style")
        val SUBTITLE_BG_STYLE = stringPreferencesKey("subtitle_bg_style")
        val SUBTITLE_BG_OPACITY = intPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_ANIMATION_STYLE = stringPreferencesKey("subtitle_animation_style")
        val SUBTITLE_VERTICAL_POSITION = stringPreferencesKey("subtitle_vertical_position")
        val SUBTITLE_HORIZONTAL_ALIGN = stringPreferencesKey("subtitle_horizontal_align")
        val SUBTITLE_VERTICAL_OFFSET_PCT = intPreferencesKey("subtitle_vertical_offset_pct")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val CUSTOM_DOWNLOAD_DIR = stringPreferencesKey("custom_download_dir")
        val FIRST_DOWNLOAD_ALERT_DISMISSED = booleanPreferencesKey("first_download_alert_dismissed")
        val REPOSITORY_URLS = stringSetPreferencesKey("repository_urls")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val DISABLED_PLUGINS = stringSetPreferencesKey("disabled_plugins")
        val EXTRA_CONTENT_ENABLED = booleanPreferencesKey("extra_content_enabled")
        val INCLUDE_ADULT_RESULTS = booleanPreferencesKey("include_adult_results")
        val TMDB_DIRECT_ENABLED = booleanPreferencesKey("tmdb_direct_enabled")
        val TMDB_API_KEY = stringPreferencesKey("tmdb_api_key")
        val CONTENT_REGION_PRESET = stringPreferencesKey("content_region_preset")
        val CARD_SCALE_MODE = stringPreferencesKey("card_scale_mode")
        val NAVBAR_STYLE = stringPreferencesKey("navbar_style")
        val FIRST_RUN_COMPLETED = booleanPreferencesKey("first_run_completed")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_csv")
        val DOH_PROVIDER = stringPreferencesKey("doh_provider")
        val FAVORITE_MEDIA_IDS = stringPreferencesKey("favorite_media_ids")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val CRASH_REPORTING_ENABLED = booleanPreferencesKey("crash_reporting_enabled")
        val HIDDEN_DEFAULT_AVATAR_IDS = stringSetPreferencesKey("hidden_default_avatar_ids")
        val LIBRARY_LAST_TAB = intPreferencesKey("library_last_tab")
        val LIBRARY_OFFLINE_ONLY = booleanPreferencesKey("library_offline_only")

        // 1.1 Ecosystem & External Sync
        val MDBLIST_API_KEY = stringPreferencesKey("mdblist_api_key")
        val MDBLIST_USERNAME = stringPreferencesKey("mdblist_username")
        val MDBLIST_SCROBBLE_ENABLED = booleanPreferencesKey("mdblist_scrobble_enabled")
        val MDBLIST_SYNC_WATCHLIST = booleanPreferencesKey("mdblist_sync_watchlist")
        val MDBLIST_SYNC_PLAYBACK = booleanPreferencesKey("mdblist_sync_playback")
        val MDBLIST_SYNC_HISTORY = booleanPreferencesKey("mdblist_sync_history")
        val LAST_MEDIA_SYNC_TIMESTAMP = longPreferencesKey("last_media_sync_timestamp")
        val MDBLIST_LAST_SYNC_TIMESTAMP = longPreferencesKey("mdblist_last_sync_timestamp")
        val NUVIO_SERVER = stringPreferencesKey("nuvio_server")
        val NUVIO_SESSION = stringPreferencesKey("nuvio_session")
        val NUVIO_SYNC_STATE = stringPreferencesKey("nuvio_sync_state")
        val NUVIO_ORIGIN_ID = stringPreferencesKey("nuvio_origin_id")
        val NUVIO_PROFILE_INDEX = intPreferencesKey("nuvio_profile_index")
        val NUVIO_SYNC_LIBRARY = booleanPreferencesKey("nuvio_sync_library")
        val NUVIO_SYNC_PROGRESS = booleanPreferencesKey("nuvio_sync_progress")
        val NUVIO_SYNC_WATCHED = booleanPreferencesKey("nuvio_sync_watched")
        val NUVIO_SYNC_ADDONS = booleanPreferencesKey("nuvio_sync_addons")
        val NUVIO_LAST_SYNC = longPreferencesKey("nuvio_last_sync")
        val REAL_DEBRID_API_KEY = stringPreferencesKey("real_debrid_api_key")
        val ALL_DEBRID_API_KEY = stringPreferencesKey("all_debrid_api_key")
        val TORBOX_API_KEY = stringPreferencesKey("torbox_api_key")
        val ACTIVE_DEBRID_PROVIDER = stringPreferencesKey("active_debrid_provider")
        val DEBRID_ENABLED = booleanPreferencesKey("debrid_enabled")
        val DEBRID_STREAMS_FIRST = booleanPreferencesKey("debrid_streams_first")

        // 1.3 Player Automations & External Subtitles
        val AUTO_SKIP_INTRO = booleanPreferencesKey("auto_skip_intro")
        val SKIP_INTRO_DURATION_SECONDS = intPreferencesKey("skip_intro_duration_seconds")
        val SKIP_OUTRO_DURATION_SECONDS = intPreferencesKey("skip_outro_duration_seconds")
        val COUNTDOWN_NEXT_EPISODE_SECONDS = intPreferencesKey("countdown_next_episode_seconds")
        val EXTERNAL_SUBTITLES_ENABLED = booleanPreferencesKey("external_subtitles_enabled")
        val TOP_10_STYLE = stringPreferencesKey("top_10_style")
        val SECTION_LABEL_STYLE = stringPreferencesKey("section_label_style")
        val LONG_PRESS_STYLE = stringPreferencesKey("long_press_style")
        val SELECTED_STREAMING_PROVIDER = stringPreferencesKey("selected_streaming_provider_id")
        val MEDIA_REACTIONS = stringPreferencesKey("media_reactions")
        val PLAYBACK_BUFFER_SIZE_MB = intPreferencesKey("playback_buffer_size_mb")
        val HARDWARE_ACCELERATION_ENABLED = booleanPreferencesKey("hardware_acceleration_enabled")
        val PLAYER_DECODER_MODE = stringPreferencesKey("player_decoder_mode")
        val AUDIO_DECODER_MODE = stringPreferencesKey("audio_decoder_mode")
        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val APP_FONT_ID = stringPreferencesKey("app_font_id")
        val USE_CONDENSED_METADATA = booleanPreferencesKey("use_condensed_metadata")
        val APP_TEXT_SCALE = stringPreferencesKey("app_text_scale")
        val CUSTOM_FONT_SCOPE = stringPreferencesKey("custom_font_scope")
        val CUSTOM_FONTS_JSON = stringPreferencesKey("custom_fonts_json")
        val DISPLAY_NORMALIZE_ENABLED = booleanPreferencesKey("display_normalize_enabled")
        val UI_BLUR_ENABLED = booleanPreferencesKey("ui_blur_enabled")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val SETTINGS_AMBIENCE_SOURCE = stringPreferencesKey("settings_ambience_source")
        val GLASS_PERFORMANCE_MODE = booleanPreferencesKey("glass_performance_mode")
        val PROGRESSIVE_TOP_BLUR = booleanPreferencesKey("progressive_top_blur")
        val PREFERRED_REFRESH_RATE_HZ = intPreferencesKey("preferred_refresh_rate_hz")
        val MEDIA_DETAILS_LAYOUT_STYLE = stringPreferencesKey("media_details_layout_style")
        val EPISODE_LAYOUT_STYLE = stringPreferencesKey("episode_layout_style")
        val APP_ICON_ID = stringPreferencesKey("app_icon_id")
        val LIQUID_GLASS_DEFAULT_V170_MIGRATED = booleanPreferencesKey("liquid_glass_default_v170_migrated")
        val SMART_FAILOVER_ENABLED = booleanPreferencesKey("smart_failover_enabled")
        val AUDIO_PASSTHROUGH_ENABLED = booleanPreferencesKey("audio_passthrough_enabled")

        // 1.4 Application Update Preferences
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        val INCLUDE_PRERELEASES = booleanPreferencesKey("include_prereleases")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
        val LAST_UPDATE_CHECK_TIMESTAMP = longPreferencesKey("last_update_check_timestamp")

        // 1.5 Support & Donation Preferences
        val LAST_DONATION_PROMPT_TIMESTAMP = longPreferencesKey("last_donation_prompt_timestamp")
        val LAST_APP_VERSION = stringPreferencesKey("last_app_version")
        val LAST_APP_VERSION_CODE = intPreferencesKey("last_app_version_code")
        val WALKTHROUGH_COMPLETED_VERSION = stringPreferencesKey("walkthrough_completed_version")
        val STREAM_BADGES_ENABLED = booleanPreferencesKey("stream_badges_enabled")
        val STREAM_BADGE_URLS_JSON = stringPreferencesKey("stream_badge_urls_json")

        // 1.7 Stream Source Policy & Smart Cache Management
        val P2P_STREAMS_ENABLED = booleanPreferencesKey("p2p_streams_enabled")
        val AUTO_CACHE_CLEANUP_ENABLED = booleanPreferencesKey("auto_cache_cleanup_enabled")
        val MAX_CACHE_LIMIT_MB = intPreferencesKey("max_cache_limit_mb")
        val CACHE_RETENTION_DAYS = intPreferencesKey("cache_retention_days")
        val AUTO_CLEAR_P2P_ON_EXIT = booleanPreferencesKey("auto_clear_p2p_on_exit")
        val LAST_CACHE_CLEANUP_TIMESTAMP = longPreferencesKey("last_cache_cleanup_timestamp")
        val LAST_CACHE_RECLAIMED_BYTES = longPreferencesKey("last_cache_reclaimed_bytes")
        val CONTENT_REGION_PRESETS = stringPreferencesKey("content_region_presets")
    }
    val dohProvider: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.DOH_PROVIDER] ?: "CLOUDFLARE"
        }
        .distinctUntilChanged()

    suspend fun setDohProvider(provider: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.DOH_PROVIDER] = provider
        }
    }

    /** P2P streaming is always on. */
    val p2pStreamsEnabled: Flow<Boolean> = kotlinx.coroutines.flow.flowOf(true)

    /** When true, TMDB search is queried with `include_adult=true`. Off by default. */
    val includeAdultResults: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.INCLUDE_ADULT_RESULTS] ?: false
        }
        .distinctUntilChanged()

    suspend fun setIncludeAdultResults(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.INCLUDE_ADULT_RESULTS] = enabled
        }
    }

    /** When true, TMDB requests go straight to api.themoviedb.org instead of the Euthopiar worker. */
    val tmdbDirectEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { it[PreferencesKeys.TMDB_DIRECT_ENABLED] ?: false }
        .distinctUntilChanged()

    suspend fun setTmdbDirectEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.TMDB_DIRECT_ENABLED] = enabled }
    }

    /** User's personal TMDB API key. Device-local: excluded from settings sync and backups. */
    val tmdbApiKey: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { it[PreferencesKeys.TMDB_API_KEY] ?: "" }
        .distinctUntilChanged()

    suspend fun setTmdbApiKey(key: String) {
        context.preferencesDataStore.edit { prefs ->
            val trimmed = key.trim()
            if (trimmed.isEmpty()) prefs.remove(PreferencesKeys.TMDB_API_KEY)
            else prefs[PreferencesKeys.TMDB_API_KEY] = trimmed
        }
    }

    val autoCacheCleanupEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AUTO_CACHE_CLEANUP_ENABLED] ?: true
        }
        .distinctUntilChanged()

    suspend fun setAutoCacheCleanupEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_CACHE_CLEANUP_ENABLED] = enabled
        }
    }

    val maxCacheLimitMb: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            (preferences[PreferencesKeys.MAX_CACHE_LIMIT_MB] ?: 500).coerceIn(250, 2048)
        }
        .distinctUntilChanged()

    suspend fun setMaxCacheLimitMb(limitMb: Int) {
        val clamped = limitMb.coerceIn(250, 2048)
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.MAX_CACHE_LIMIT_MB] = clamped
        }
    }

    val cacheRetentionDays: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            (preferences[PreferencesKeys.CACHE_RETENTION_DAYS] ?: 7).coerceIn(1, 90)
        }
        .distinctUntilChanged()

    suspend fun setCacheRetentionDays(days: Int) {
        val clamped = days.coerceIn(1, 90)
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.CACHE_RETENTION_DAYS] = clamped
        }
    }

    val autoClearP2pOnExit: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AUTO_CLEAR_P2P_ON_EXIT] ?: true
        }
        .distinctUntilChanged()

    suspend fun setAutoClearP2pOnExit(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_CLEAR_P2P_ON_EXIT] = enabled
        }
    }

    val lastCacheCleanupTimestamp: Flow<Long> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences.getLongSafe(PreferencesKeys.LAST_CACHE_CLEANUP_TIMESTAMP, 0L)
        }
        .distinctUntilChanged()

    val lastCacheReclaimedBytes: Flow<Long> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences.getLongSafe(PreferencesKeys.LAST_CACHE_RECLAIMED_BYTES, 0L)
        }
        .distinctUntilChanged()

    suspend fun recordCacheCleanupResult(timestampMs: Long, reclaimedBytes: Long) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_CACHE_CLEANUP_TIMESTAMP] = timestampMs
            if (reclaimedBytes >= 0L) {
                preferences[PreferencesKeys.LAST_CACHE_RECLAIMED_BYTES] = reclaimedBytes
            }
        }
    }

    val defaultQuality: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.DEFAULT_QUALITY] ?: "Auto"
        }

    val autoPlayNextEpisode: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AUTO_PLAY_NEXT_EPISODE] ?: true
        }

    /** When true, the player waits for the user to pick a source instead of auto-starting the best one. */
    val askSourceBeforePlay: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.ASK_SOURCE_BEFORE_PLAY] ?: false
        }

    val seekIntervalSeconds: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SEEK_INTERVAL_SECONDS] ?: 10
        }

    val playerAspectRatio: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.PLAYER_ASPECT_RATIO] ?: "FIT"
        }

    val subtitleSizeSp: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SUBTITLE_SIZE_SP] ?: 18
        }

    val subtitleBackgroundEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] ?: true
        }

    val wifiOnlyDownloads: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.WIFI_ONLY_DOWNLOADS] ?: false
        }

    val customDownloadDir: Flow<String?> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.CUSTOM_DOWNLOAD_DIR]
        }

    val firstDownloadAlertDismissed: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.FIRST_DOWNLOAD_ALERT_DISMISSED] ?: false
        }

    val repositoryUrls: Flow<Set<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.REPOSITORY_URLS] ?: emptySet()
        }

    val activeProvider: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.ACTIVE_PROVIDER] ?: ""
        }

    val disabledPlugins: Flow<Set<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.DISABLED_PLUGINS] ?: emptySet()
        }

    val extraContentEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.EXTRA_CONTENT_ENABLED] ?: false
        }

    val contentRegionPresets: Flow<List<ContentRegionPreset>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            ContentRegionPreset.parseList(
                rawCsv = preferences[PreferencesKeys.CONTENT_REGION_PRESETS],
                fallbackSingleId = preferences[PreferencesKeys.CONTENT_REGION_PRESET]
            )
        }
        .distinctUntilChanged()

    val contentRegionPreset: Flow<ContentRegionPreset> = contentRegionPresets
        .map { it.firstOrNull() ?: ContentRegionPreset.GLOBAL }
        .distinctUntilChanged()

    suspend fun setContentRegionPreset(preset: ContentRegionPreset) {
        setContentRegionPresets(listOf(preset))
    }

    suspend fun setContentRegionPresets(presets: List<ContentRegionPreset>) {
        val normalized = presets.distinct()
            .take(ContentRegionPreset.MAX_SELECTED_REGIONS)
            .ifEmpty { listOf(ContentRegionPreset.GLOBAL) }
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.CONTENT_REGION_PRESET] = normalized.first().id
            preferences[PreferencesKeys.CONTENT_REGION_PRESETS] = ContentRegionPreset.encodeList(normalized)
        }
        com.euthopiar.core.util.TmdbBridge.activeRegionPresets = normalized
        com.euthopiar.core.addons.CatalogMetadataMediator.updateLocaleAndRegion(
            appLanguageTag = "en",
            regionPresets = normalized
        )
    }

    val cardScaleMode: Flow<CardScaleMode> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            CardScaleMode.fromId(preferences[PreferencesKeys.CARD_SCALE_MODE])
        }

    val subtitleColor: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SUBTITLE_COLOR] ?: "WHITE"
        }

    val subtitleOutline: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SUBTITLE_OUTLINE] ?: true
        }

    val captionStyleConfig: Flow<com.euthopiar.ui.player.subtitles.CaptionStyleConfig> =
        context.preferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .map { preferences ->
                val legacyBgEnabled = preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] ?: false
                val legacyOutline = preferences[PreferencesKeys.SUBTITLE_OUTLINE] ?: true
                val edgeStyle = preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE]
                    ?.let { com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.fromId(it) }
                    ?: if (legacyOutline) {
                        com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.DROP_SHADOW
                    } else {
                        com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.NONE
                    }
                val bgStyle = preferences[PreferencesKeys.SUBTITLE_BG_STYLE]
                    ?.let { com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.fromId(it) }
                    ?: if (legacyBgEnabled) {
                        com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.SOFT_PILL
                    } else {
                        com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.NONE
                    }
                com.euthopiar.ui.player.subtitles.CaptionStyleConfig(
                    fontSizeSp = (preferences[PreferencesKeys.SUBTITLE_SIZE_SP] ?: 18)
                        .coerceIn(
                            com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MIN_FONT_SIZE_SP,
                            com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MAX_FONT_SIZE_SP
                        ),
                    color = preferences[PreferencesKeys.SUBTITLE_COLOR] ?: "WHITE",
                    fontStyle = com.euthopiar.ui.player.subtitles.CaptionFontStyle.fromId(
                        preferences[PreferencesKeys.SUBTITLE_FONT_STYLE]
                    ),
                    isBold = preferences[PreferencesKeys.SUBTITLE_BOLD] ?: true,
                    edgeStyle = edgeStyle,
                    backgroundStyle = bgStyle,
                    backgroundOpacityPercent = (preferences[PreferencesKeys.SUBTITLE_BG_OPACITY] ?: 60)
                        .coerceIn(0, 100),
                    animationStyle = com.euthopiar.ui.player.subtitles.CaptionAnimationStyle.fromId(
                        preferences[PreferencesKeys.SUBTITLE_ANIMATION_STYLE]
                    ),
                    verticalPosition = com.euthopiar.ui.player.subtitles.CaptionVerticalPosition.fromId(
                        preferences[PreferencesKeys.SUBTITLE_VERTICAL_POSITION]
                    ),
                    horizontalAlign = com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign.fromId(
                        preferences[PreferencesKeys.SUBTITLE_HORIZONTAL_ALIGN]
                    ),
                    verticalOffsetPercent = (preferences[PreferencesKeys.SUBTITLE_VERTICAL_OFFSET_PCT] ?: 6)
                        .coerceIn(0, com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT)
                )
            }
            .distinctUntilChanged()

    val recentSearches: Flow<List<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val raw = preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            if (raw.isBlank()) emptyList()
            else raw.split("\u001F").filter { it.isNotBlank() }
        }

    suspend fun setCardScaleMode(mode: CardScaleMode) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.CARD_SCALE_MODE] = mode.id
        }
    }

    suspend fun setSubtitleColor(colorName: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_COLOR] = colorName.trim().uppercase()
        }
    }

    suspend fun setSubtitleOutline(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_OUTLINE] = enabled
            val currentEdge = preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE]
                ?.let { com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.fromId(it) }
            preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE] = if (enabled) {
                if (currentEdge == null || currentEdge == com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.NONE) {
                    com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.DROP_SHADOW.id
                } else {
                    currentEdge.id
                }
            } else {
                com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.NONE.id
            }
        }
    }

    suspend fun setCaptionFontStyle(style: com.euthopiar.ui.player.subtitles.CaptionFontStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_FONT_STYLE] = style.id
        }
    }

    suspend fun setCaptionBold(bold: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_BOLD] = bold
        }
    }

    suspend fun setCaptionEdgeStyle(style: com.euthopiar.ui.player.subtitles.CaptionEdgeStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE] = style.id
            preferences[PreferencesKeys.SUBTITLE_OUTLINE] =
                style != com.euthopiar.ui.player.subtitles.CaptionEdgeStyle.NONE
        }
    }

    suspend fun setCaptionBackgroundStyle(style: com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_BG_STYLE] = style.id
            preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] =
                style != com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.NONE
        }
    }

    suspend fun setCaptionBackgroundOpacity(opacityPercent: Int) {
        val clamped = opacityPercent.coerceIn(0, 100)
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_BG_OPACITY] = clamped
        }
    }

    suspend fun setCaptionAnimationStyle(style: com.euthopiar.ui.player.subtitles.CaptionAnimationStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_ANIMATION_STYLE] = style.id
        }
    }

    suspend fun setCaptionVerticalPosition(position: com.euthopiar.ui.player.subtitles.CaptionVerticalPosition) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_VERTICAL_POSITION] = position.id
        }
    }

    suspend fun setCaptionHorizontalAlign(align: com.euthopiar.ui.player.subtitles.CaptionHorizontalAlign) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_HORIZONTAL_ALIGN] = align.id
        }
    }

    suspend fun setCaptionVerticalOffsetPercent(offsetPercent: Int) {
        val clamped = offsetPercent.coerceIn(
            0,
            com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT
        )
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_VERTICAL_OFFSET_PCT] = clamped
        }
    }

    suspend fun applyCaptionPreset(preset: com.euthopiar.ui.player.subtitles.SubtitlePreset) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_SIZE_SP] = preset.sizeSp
            preferences[PreferencesKeys.SUBTITLE_COLOR] = preset.color
            preferences[PreferencesKeys.SUBTITLE_FONT_STYLE] = preset.fontStyle.id
            preferences[PreferencesKeys.SUBTITLE_BOLD] = preset.isBold
            preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE] = preset.edgeStyle.id
            preferences[PreferencesKeys.SUBTITLE_OUTLINE] = preset.outline
            preferences[PreferencesKeys.SUBTITLE_BG_STYLE] = preset.backgroundStyle.id
            preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] = preset.backgroundEnabled
            preferences[PreferencesKeys.SUBTITLE_BG_OPACITY] = preset.backgroundOpacityPercent
            preferences[PreferencesKeys.SUBTITLE_ANIMATION_STYLE] = preset.animationStyle.id
        }
    }

    suspend fun resetCaptionStyleDefaults() {
        val def = com.euthopiar.ui.player.subtitles.CaptionStyleConfig()
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_SIZE_SP] = def.fontSizeSp
            preferences[PreferencesKeys.SUBTITLE_COLOR] = def.color
            preferences[PreferencesKeys.SUBTITLE_FONT_STYLE] = def.fontStyle.id
            preferences[PreferencesKeys.SUBTITLE_BOLD] = def.isBold
            preferences[PreferencesKeys.SUBTITLE_EDGE_STYLE] = def.edgeStyle.id
            preferences[PreferencesKeys.SUBTITLE_OUTLINE] = def.outlineEnabled
            preferences[PreferencesKeys.SUBTITLE_BG_STYLE] = def.backgroundStyle.id
            preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] = def.backgroundEnabled
            preferences[PreferencesKeys.SUBTITLE_BG_OPACITY] = def.backgroundOpacityPercent
            preferences[PreferencesKeys.SUBTITLE_ANIMATION_STYLE] = def.animationStyle.id
            preferences[PreferencesKeys.SUBTITLE_VERTICAL_POSITION] = def.verticalPosition.id
            preferences[PreferencesKeys.SUBTITLE_HORIZONTAL_ALIGN] = def.horizontalAlign.id
            preferences[PreferencesKeys.SUBTITLE_VERTICAL_OFFSET_PCT] = def.verticalOffsetPercent
        }
    }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            val current = raw.split("\u001F").filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            val updated = listOf(trimmed) + current.take(9)
            preferences[PreferencesKeys.RECENT_SEARCHES] = updated.joinToString("\u001F")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            val current = raw.split("\u001F").filter { it.isNotBlank() && !it.equals(query.trim(), ignoreCase = true) }
            preferences[PreferencesKeys.RECENT_SEARCHES] = current.joinToString("\u001F")
        }
    }

    suspend fun clearRecentSearches() {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.RECENT_SEARCHES] = ""
        }
    }

    suspend fun restoreRecentSearches(items: List<String>) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.RECENT_SEARCHES] = items.joinToString("\u001F")
        }
    }

    /**
     * Profile-aware recent searches stream.
     * Falls back to default recent searches if profile-specific recents do not exist yet.
     */
    fun recentSearchesForProfile(profileId: String): Flow<List<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val profileKey = stringPreferencesKey("recent_searches_csv_$profileId")
            val raw = preferences[profileKey] ?: preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            if (raw.isBlank()) emptyList()
            else raw.split("\u001F").filter { it.isNotBlank() }
        }

    suspend fun addRecentSearchForProfile(profileId: String, query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        context.preferencesDataStore.edit { preferences ->
            val profileKey = stringPreferencesKey("recent_searches_csv_$profileId")
            val raw = preferences[profileKey] ?: preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            val current = raw.split("\u001F").filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            val updated = listOf(trimmed) + current.take(9)
            val joined = updated.joinToString("\u001F")
            preferences[profileKey] = joined
            preferences[PreferencesKeys.RECENT_SEARCHES] = joined
        }
    }

    suspend fun removeRecentSearchForProfile(profileId: String, query: String) {
        context.preferencesDataStore.edit { preferences ->
            val profileKey = stringPreferencesKey("recent_searches_csv_$profileId")
            val raw = preferences[profileKey] ?: preferences[PreferencesKeys.RECENT_SEARCHES] ?: ""
            val current = raw.split("\u001F").filter { it.isNotBlank() && !it.equals(query.trim(), ignoreCase = true) }
            val joined = current.joinToString("\u001F")
            preferences[profileKey] = joined
            preferences[PreferencesKeys.RECENT_SEARCHES] = joined
        }
    }

    suspend fun clearRecentSearchesForProfile(profileId: String) {
        context.preferencesDataStore.edit { preferences ->
            val profileKey = stringPreferencesKey("recent_searches_csv_$profileId")
            preferences[profileKey] = ""
            preferences[PreferencesKeys.RECENT_SEARCHES] = ""
        }
    }

    suspend fun restoreRecentSearchesForProfile(profileId: String, items: List<String>) {
        context.preferencesDataStore.edit { preferences ->
            val profileKey = stringPreferencesKey("recent_searches_csv_$profileId")
            val joined = items.joinToString("\u001F")
            preferences[profileKey] = joined
            preferences[PreferencesKeys.RECENT_SEARCHES] = joined
        }
    }

    suspend fun setDefaultQuality(quality: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.DEFAULT_QUALITY] = quality
        }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_PLAY_NEXT_EPISODE] = enabled
        }
    }

    suspend fun setAskSourceBeforePlay(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.ASK_SOURCE_BEFORE_PLAY] = enabled
        }
    }

    suspend fun setSeekIntervalSeconds(seconds: Int) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SEEK_INTERVAL_SECONDS] = seconds
        }
    }

    suspend fun setPlayerAspectRatio(modeName: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.PLAYER_ASPECT_RATIO] = modeName
        }
    }

    suspend fun setSubtitleSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(
            com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MIN_FONT_SIZE_SP,
            com.euthopiar.ui.player.subtitles.CaptionStyleConfig.MAX_FONT_SIZE_SP
        )
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_SIZE_SP] = clamped
        }
    }

    suspend fun setSubtitleBackgroundEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SUBTITLE_BACKGROUND_ENABLED] = enabled
            val currentBg = preferences[PreferencesKeys.SUBTITLE_BG_STYLE]
                ?.let { com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.fromId(it) }
            preferences[PreferencesKeys.SUBTITLE_BG_STYLE] = if (enabled) {
                if (currentBg == null || currentBg == com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.NONE) {
                    com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.SOFT_PILL.id
                } else {
                    currentBg.id
                }
            } else {
                com.euthopiar.ui.player.subtitles.CaptionBackgroundStyle.NONE.id
            }
        }
    }

    suspend fun setWifiOnlyDownloads(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.WIFI_ONLY_DOWNLOADS] = enabled
        }
    }

    suspend fun setCustomDownloadDir(path: String?) {
        context.preferencesDataStore.edit { preferences ->
            if (path.isNullOrBlank()) {
                preferences.remove(PreferencesKeys.CUSTOM_DOWNLOAD_DIR)
            } else {
                preferences[PreferencesKeys.CUSTOM_DOWNLOAD_DIR] = path
            }
        }
    }

    suspend fun setFirstDownloadAlertDismissed(dismissed: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.FIRST_DOWNLOAD_ALERT_DISMISSED] = dismissed
        }
    }

    suspend fun addRepositoryUrl(url: String) {
        context.preferencesDataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.REPOSITORY_URLS] ?: emptySet()
            preferences[PreferencesKeys.REPOSITORY_URLS] = current + url
        }
    }

    suspend fun removeRepositoryUrl(url: String) {
        context.preferencesDataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.REPOSITORY_URLS] ?: emptySet()
            preferences[PreferencesKeys.REPOSITORY_URLS] = current - url
        }
    }

    suspend fun setRepositoryUrls(urls: Set<String>) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.REPOSITORY_URLS] = urls
        }
    }

    suspend fun setActiveProvider(provider: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.ACTIVE_PROVIDER] = provider
        }
    }

    suspend fun setPluginDisabled(pluginName: String, disabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            val current = (preferences[PreferencesKeys.DISABLED_PLUGINS] ?: emptySet()).toMutableSet()
            if (disabled) {
                current.add(pluginName)
            } else {
                current.removeAll { it.equals(pluginName, ignoreCase = true) }
            }
            preferences[PreferencesKeys.DISABLED_PLUGINS] = current
        }
    }

    suspend fun setExtraContentEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.EXTRA_CONTENT_ENABLED] = enabled
        }
    }

    // MDBList Preferences
    val mdblistApiKey: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.MDBLIST_API_KEY] ?: "" }.distinctUntilChanged()
    val mdblistUsername: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.MDBLIST_USERNAME] ?: "" }.distinctUntilChanged()
    val mdblistScrobbleEnabled: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.MDBLIST_SCROBBLE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setMdblistAuth(apiKey: String, username: String) {
        context.preferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.MDBLIST_API_KEY] = apiKey
            prefs[PreferencesKeys.MDBLIST_USERNAME] = username
        }
    }

    suspend fun clearMdblistAuth() {
        context.preferencesDataStore.edit { prefs ->
            prefs.remove(PreferencesKeys.MDBLIST_API_KEY)
            prefs.remove(PreferencesKeys.MDBLIST_USERNAME)
            prefs[PreferencesKeys.MDBLIST_LAST_SYNC_TIMESTAMP] = 0L
        }
    }

    suspend fun setMdblistScrobbleEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.MDBLIST_SCROBBLE_ENABLED] = enabled }
    }

    val mdblistSyncWatchlist: Flow<Boolean> = context.preferencesDataStore.data.map {
        it[PreferencesKeys.MDBLIST_SYNC_WATCHLIST] ?: true
    }.distinctUntilChanged()

    suspend fun setMdblistSyncWatchlist(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.MDBLIST_SYNC_WATCHLIST] = enabled }
    }

    val mdblistSyncPlayback: Flow<Boolean> = context.preferencesDataStore.data.map {
        it[PreferencesKeys.MDBLIST_SYNC_PLAYBACK] ?: true
    }.distinctUntilChanged()

    suspend fun setMdblistSyncPlayback(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.MDBLIST_SYNC_PLAYBACK] = enabled }
    }

    val mdblistSyncHistory: Flow<Boolean> = context.preferencesDataStore.data.map {
        it[PreferencesKeys.MDBLIST_SYNC_HISTORY] ?: true
    }.distinctUntilChanged()

    suspend fun setMdblistSyncHistory(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.MDBLIST_SYNC_HISTORY] = enabled }
    }

    val lastMediaSyncTimestamp: Flow<Long> = context.preferencesDataStore.data.map {
        it[PreferencesKeys.LAST_MEDIA_SYNC_TIMESTAMP] ?: 0L
    }.distinctUntilChanged()

    suspend fun setLastMediaSyncTimestamp(timestamp: Long) {
        context.preferencesDataStore.edit { it[PreferencesKeys.LAST_MEDIA_SYNC_TIMESTAMP] = timestamp }
    }

    val mdblistLastSyncTimestamp: Flow<Long> = context.preferencesDataStore.data.map {
        it[PreferencesKeys.MDBLIST_LAST_SYNC_TIMESTAMP] ?: 0L
    }.distinctUntilChanged()

    suspend fun setMdblistLastSyncTimestamp(timestamp: Long) {
        context.preferencesDataStore.edit { it[PreferencesKeys.MDBLIST_LAST_SYNC_TIMESTAMP] = timestamp }
    }

    // Nuvio Sync Preferences (server and session are JSON blobs owned by NuvioSyncManager)
    val nuvioServerJson: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SERVER] ?: "" }.distinctUntilChanged()
    val nuvioSessionJson: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SESSION] ?: "" }.distinctUntilChanged()
    val nuvioSyncStateJson: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SYNC_STATE] ?: "" }.distinctUntilChanged()
    val nuvioProfileIndex: Flow<Int> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_PROFILE_INDEX] ?: 1 }.distinctUntilChanged()
    val nuvioSyncLibrary: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SYNC_LIBRARY] ?: true }.distinctUntilChanged()
    val nuvioSyncProgress: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SYNC_PROGRESS] ?: true }.distinctUntilChanged()
    val nuvioSyncWatched: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SYNC_WATCHED] ?: true }.distinctUntilChanged()
    val nuvioSyncAddons: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_SYNC_ADDONS] ?: true }.distinctUntilChanged()
    val nuvioLastSync: Flow<Long> = context.preferencesDataStore.data.map { it[PreferencesKeys.NUVIO_LAST_SYNC] ?: 0L }.distinctUntilChanged()

    suspend fun setNuvioAccount(serverJson: String, sessionJson: String) {
        context.preferencesDataStore.edit {
            it[PreferencesKeys.NUVIO_SERVER] = serverJson
            it[PreferencesKeys.NUVIO_SESSION] = sessionJson
        }
    }

    suspend fun setNuvioSessionJson(sessionJson: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SESSION] = sessionJson }
    }

    suspend fun setNuvioSyncStateJson(stateJson: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SYNC_STATE] = stateJson }
    }

    suspend fun clearNuvioAccount() {
        context.preferencesDataStore.edit {
            it.remove(PreferencesKeys.NUVIO_SERVER)
            it.remove(PreferencesKeys.NUVIO_SESSION)
            it.remove(PreferencesKeys.NUVIO_SYNC_STATE)
            it.remove(PreferencesKeys.NUVIO_LAST_SYNC)
        }
    }

    /** Stable per-install id sent as `p_origin_client_id`; created on first use. */
    suspend fun nuvioOriginClientId(generate: () -> String): String {
        var id = ""
        context.preferencesDataStore.edit { prefs ->
            id = prefs[PreferencesKeys.NUVIO_ORIGIN_ID].orEmpty().ifBlank { generate().also { prefs[PreferencesKeys.NUVIO_ORIGIN_ID] = it } }
        }
        return id
    }

    suspend fun setNuvioProfileIndex(index: Int) {
        context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_PROFILE_INDEX] = index.coerceIn(1, 8) }
    }

    suspend fun setNuvioSyncLibrary(enabled: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SYNC_LIBRARY] = enabled } }
    suspend fun setNuvioSyncProgress(enabled: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SYNC_PROGRESS] = enabled } }
    suspend fun setNuvioSyncWatched(enabled: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SYNC_WATCHED] = enabled } }
    suspend fun setNuvioSyncAddons(enabled: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_SYNC_ADDONS] = enabled } }
    suspend fun setNuvioLastSync(timestamp: Long) { context.preferencesDataStore.edit { it[PreferencesKeys.NUVIO_LAST_SYNC] = timestamp } }

    // Debrid Preferences
    val realDebridApiKey: Flow<String> = safeData.map { it[PreferencesKeys.REAL_DEBRID_API_KEY] ?: "" }.distinctUntilChanged()
    val allDebridApiKey: Flow<String> = safeData.map { it[PreferencesKeys.ALL_DEBRID_API_KEY] ?: "" }.distinctUntilChanged()
    val torBoxApiKey: Flow<String> = safeData.map { it[PreferencesKeys.TORBOX_API_KEY] ?: "" }.distinctUntilChanged()
    val activeDebridProvider: Flow<String> = safeData.map { it[PreferencesKeys.ACTIVE_DEBRID_PROVIDER] ?: "NONE" }.distinctUntilChanged()
    val debridEnabled: Flow<Boolean> = safeData.map { it[PreferencesKeys.DEBRID_ENABLED] ?: false }.distinctUntilChanged()
    val debridStreamsFirst: Flow<Boolean> = safeData.map { it[PreferencesKeys.DEBRID_STREAMS_FIRST] ?: true }.distinctUntilChanged()

    suspend fun setRealDebridApiKey(key: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.REAL_DEBRID_API_KEY] = key }
    }

    suspend fun setAllDebridApiKey(key: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.ALL_DEBRID_API_KEY] = key }
    }

    suspend fun setTorBoxApiKey(key: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.TORBOX_API_KEY] = key }
    }

    suspend fun setActiveDebridProvider(provider: String) {
        context.preferencesDataStore.edit { it[PreferencesKeys.ACTIVE_DEBRID_PROVIDER] = provider }
    }

    suspend fun setDebridEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.DEBRID_ENABLED] = enabled }
    }


    suspend fun setDebridStreamsFirst(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.DEBRID_STREAMS_FIRST] = enabled }
    }

    // Player Automations Preferences
    val autoSkipIntro: Flow<Boolean> = safeData.map { it[PreferencesKeys.AUTO_SKIP_INTRO] ?: false }.distinctUntilChanged()
    val skipIntroDurationSeconds: Flow<Int> = safeData.map { it[PreferencesKeys.SKIP_INTRO_DURATION_SECONDS] ?: 85 }.distinctUntilChanged()
    val skipOutroDurationSeconds: Flow<Int> = safeData.map { it[PreferencesKeys.SKIP_OUTRO_DURATION_SECONDS] ?: 90 }.distinctUntilChanged()
    val countdownNextEpisodeSeconds: Flow<Int> = safeData.map { it[PreferencesKeys.COUNTDOWN_NEXT_EPISODE_SECONDS] ?: 10 }.distinctUntilChanged()
    val externalSubtitlesEnabled: Flow<Boolean> = safeData.map { it[PreferencesKeys.EXTERNAL_SUBTITLES_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setAutoSkipIntro(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.AUTO_SKIP_INTRO] = enabled }
    }

    suspend fun setSkipIntroDurationSeconds(seconds: Int) {
        context.preferencesDataStore.edit { it[PreferencesKeys.SKIP_INTRO_DURATION_SECONDS] = seconds }
    }

    suspend fun setSkipOutroDurationSeconds(seconds: Int) {
        context.preferencesDataStore.edit { it[PreferencesKeys.SKIP_OUTRO_DURATION_SECONDS] = seconds }
    }

    suspend fun setCountdownNextEpisodeSeconds(seconds: Int) {
        context.preferencesDataStore.edit { it[PreferencesKeys.COUNTDOWN_NEXT_EPISODE_SECONDS] = seconds }
    }

    // Language preferences. Blank/absent secondary means "not set".
    val preferredAudioLanguage: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.PREFERRED_AUDIO_LANGUAGE] ?: "default" }.distinctUntilChanged()
    val secondaryAudioLanguage: Flow<String?> = context.preferencesDataStore.data.map { it[PreferencesKeys.SECONDARY_AUDIO_LANGUAGE]?.takeIf { v -> v.isNotBlank() } }.distinctUntilChanged()
    val preferredSubtitleLanguage: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.PREFERRED_SUBTITLE_LANGUAGE] ?: "en" }.distinctUntilChanged()
    val secondarySubtitleLanguage: Flow<String?> = context.preferencesDataStore.data.map { it[PreferencesKeys.SECONDARY_SUBTITLE_LANGUAGE]?.takeIf { v -> v.isNotBlank() } }.distinctUntilChanged()
    val showOnlyPreferredSubtitles: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.SHOW_ONLY_PREFERRED_SUBTITLES] ?: false }.distinctUntilChanged()

    val autoSyncOnStart: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.AUTOSYNC_ON_START] ?: false }.distinctUntilChanged()
    val autoSyncAggressive: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.AUTOSYNC_AGGRESSIVE] ?: true }.distinctUntilChanged()
    val autoSyncToleranceMs: Flow<Int> = context.preferencesDataStore.data.map { it[PreferencesKeys.AUTOSYNC_TOLERANCE_MS] ?: 300 }.distinctUntilChanged()
    suspend fun setAutoSyncOnStart(v: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.AUTOSYNC_ON_START] = v } }
    suspend fun setAutoSyncAggressive(v: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.AUTOSYNC_AGGRESSIVE] = v } }
    suspend fun setAutoSyncToleranceMs(v: Int) { context.preferencesDataStore.edit { it[PreferencesKeys.AUTOSYNC_TOLERANCE_MS] = v } }

    val audioSyncFallback: Flow<Boolean> = context.preferencesDataStore.data.map { it[PreferencesKeys.AUDIO_SYNC_FALLBACK] ?: false }.distinctUntilChanged()
    val audioSyncSampling: Flow<String> = context.preferencesDataStore.data.map { it[PreferencesKeys.AUDIO_SYNC_SAMPLING] ?: "LOW" }.distinctUntilChanged()
    suspend fun setAudioSyncFallback(v: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.AUDIO_SYNC_FALLBACK] = v } }
    suspend fun setAudioSyncSampling(v: String) { context.preferencesDataStore.edit { it[PreferencesKeys.AUDIO_SYNC_SAMPLING] = v } }

    suspend fun setPreferredAudioLanguage(value: String) { context.preferencesDataStore.edit { it[PreferencesKeys.PREFERRED_AUDIO_LANGUAGE] = value } }
    suspend fun setSecondaryAudioLanguage(value: String?) { context.preferencesDataStore.edit { if (value == null) it.remove(PreferencesKeys.SECONDARY_AUDIO_LANGUAGE) else it[PreferencesKeys.SECONDARY_AUDIO_LANGUAGE] = value } }
    suspend fun setPreferredSubtitleLanguage(value: String) { context.preferencesDataStore.edit { it[PreferencesKeys.PREFERRED_SUBTITLE_LANGUAGE] = value } }
    suspend fun setSecondarySubtitleLanguage(value: String?) { context.preferencesDataStore.edit { if (value == null) it.remove(PreferencesKeys.SECONDARY_SUBTITLE_LANGUAGE) else it[PreferencesKeys.SECONDARY_SUBTITLE_LANGUAGE] = value } }
    suspend fun setShowOnlyPreferredSubtitles(value: Boolean) { context.preferencesDataStore.edit { it[PreferencesKeys.SHOW_ONLY_PREFERRED_SUBTITLES] = value } }

    suspend fun setExternalSubtitlesEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { it[PreferencesKeys.EXTERNAL_SUBTITLES_ENABLED] = enabled }
    }

    val navbarStyle: Flow<NavbarStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            NavbarStyle.fromId(preferences[PreferencesKeys.NAVBAR_STYLE])
        }
        .distinctUntilChanged()

    suspend fun setNavbarStyle(style: NavbarStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.NAVBAR_STYLE] = style.id
        }
    }

    val top10Style: Flow<Top10Style> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            Top10Style.fromId(preferences[PreferencesKeys.TOP_10_STYLE])
        }
        .distinctUntilChanged()

    suspend fun setTop10Style(style: Top10Style) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.TOP_10_STYLE] = style.id
        }
    }

    val sectionLabelStyle: Flow<SectionLabelStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            SectionLabelStyle.fromId(preferences[PreferencesKeys.SECTION_LABEL_STYLE])
        }
        .distinctUntilChanged()

    suspend fun setSectionLabelStyle(style: SectionLabelStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SECTION_LABEL_STYLE] = style.id
        }
    }

    val selectedStreamingProviderId: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SELECTED_STREAMING_PROVIDER] ?: "all"
        }
        .distinctUntilChanged()

    suspend fun setSelectedStreamingProviderId(providerId: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SELECTED_STREAMING_PROVIDER] = providerId.trim().lowercase().ifEmpty { "all" }
        }
    }

    val settingsAmbienceSource: Flow<SettingsAmbienceSource> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            SettingsAmbienceSource.fromId(preferences[PreferencesKeys.SETTINGS_AMBIENCE_SOURCE])
        }
        .distinctUntilChanged()

    suspend fun setSettingsAmbienceSource(source: SettingsAmbienceSource) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SETTINGS_AMBIENCE_SOURCE] = source.id
        }
    }

    val longPressStyle: Flow<LongPressSheetStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            LongPressSheetStyle.fromId(preferences[PreferencesKeys.LONG_PRESS_STYLE])
        }
        .distinctUntilChanged()

    suspend fun setLongPressStyle(style: LongPressSheetStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LONG_PRESS_STYLE] = style.id
        }
    }

    val mediaReactions: Flow<Map<String, String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val raw = preferences[PreferencesKeys.MEDIA_REACTIONS] ?: ""
            if (raw.isBlank()) {
                emptyMap()
            } else {
                raw.split(";").mapNotNull { entry ->
                    val parts = entry.split("=")
                    if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
                }.toMap()
            }
        }
        .distinctUntilChanged()

    suspend fun setMediaReaction(mediaId: String, reaction: String?) {
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.MEDIA_REACTIONS] ?: ""
            val current = if (raw.isBlank()) {
                mutableMapOf()
            } else {
                raw.split(";").mapNotNull { entry ->
                    val parts = entry.split("=")
                    if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
                }.toMap().toMutableMap()
            }
            if (reaction != null && reaction != "none") {
                current[mediaId] = reaction
            } else {
                current.remove(mediaId)
            }
            preferences[PreferencesKeys.MEDIA_REACTIONS] = current.entries.joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    val reduceMotion: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val value = preferences[PreferencesKeys.REDUCE_MOTION] ?: false
            cacheReduceMotionSync(context, value)
            value
        }
        .distinctUntilChanged()

    suspend fun setReduceMotion(enabled: Boolean) {
        cacheReduceMotionSync(context, enabled)
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.REDUCE_MOTION] = enabled
        }
    }

    val hapticFeedbackEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.HAPTIC_FEEDBACK_ENABLED] ?: true
        }
        .distinctUntilChanged()

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    val crashReportingEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.CRASH_REPORTING_ENABLED] ?: true
        }

    suspend fun setCrashReportingEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.CRASH_REPORTING_ENABLED] = enabled
        }
    }

    val hiddenDefaultAvatarIds: Flow<Set<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.HIDDEN_DEFAULT_AVATAR_IDS] ?: emptySet()
        }
        .distinctUntilChanged()

    suspend fun setDefaultAvatarHidden(avatarId: String, hidden: Boolean) {
        val clean = avatarId.trim()
        if (clean.isBlank()) return
        context.preferencesDataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.HIDDEN_DEFAULT_AVATAR_IDS] ?: emptySet()
            preferences[PreferencesKeys.HIDDEN_DEFAULT_AVATAR_IDS] = if (hidden) current + clean else current - clean
        }
    }

    suspend fun resetHiddenDefaultAvatars() {
        context.preferencesDataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.HIDDEN_DEFAULT_AVATAR_IDS)
        }
    }

    val uiBlurEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            resolveUiBlurEnabledPreference(
                storedBlurEnabled = preferences[PreferencesKeys.UI_BLUR_ENABLED],
                migratedToV170Default = preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] == true
            )
        }
        .distinctUntilChanged()

    suspend fun setUiBlurEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.UI_BLUR_ENABLED] = enabled
            preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] = true
        }
    }

    val glassStyle: Flow<GlassStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            resolveGlassStylePreference(
                storedStyleId = preferences[PreferencesKeys.GLASS_STYLE],
                migratedToV170Default = preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] == true
            )
        }
        .distinctUntilChanged()

    suspend fun setGlassStyle(style: GlassStyle) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.GLASS_STYLE] = style.id
            preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] = true
        }
    }

    val glassPerformanceMode: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.GLASS_PERFORMANCE_MODE] ?: false
        }
        .distinctUntilChanged()

    suspend fun setGlassPerformanceMode(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.GLASS_PERFORMANCE_MODE] = enabled
        }
    }

    val progressiveTopBlur: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.PROGRESSIVE_TOP_BLUR] ?: false
        }
        .distinctUntilChanged()

    suspend fun setProgressiveTopBlur(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.PROGRESSIVE_TOP_BLUR] = enabled
        }
    }

    val preferredRefreshRateHz: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            (preferences[PreferencesKeys.PREFERRED_REFRESH_RATE_HZ] ?: 0).coerceAtLeast(0)
        }
        .distinctUntilChanged()

    suspend fun setPreferredRefreshRateHz(hz: Int) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.PREFERRED_REFRESH_RATE_HZ] = hz.coerceAtLeast(0)
        }
    }

    @Volatile
    var cachedMediaDetailsLayoutStyle: MediaDetailsLayoutStyle = MediaDetailsLayoutStyle.MONOGRAPH
        private set

    val mediaDetailsLayoutStyle: Flow<MediaDetailsLayoutStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            MediaDetailsLayoutStyle.fromId(preferences[PreferencesKeys.MEDIA_DETAILS_LAYOUT_STYLE]).also {
                cachedMediaDetailsLayoutStyle = it
            }
        }
        .distinctUntilChanged()

    suspend fun setMediaDetailsLayoutStyle(style: MediaDetailsLayoutStyle) {
        cachedMediaDetailsLayoutStyle = style
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.MEDIA_DETAILS_LAYOUT_STYLE] = style.id
        }
    }

    @Volatile
    var cachedEpisodeLayoutStyle: EpisodeLayoutStyle = EpisodeLayoutStyle.HORIZONTAL
        private set

    val episodeLayoutStyle: Flow<EpisodeLayoutStyle> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            EpisodeLayoutStyle.fromId(preferences[PreferencesKeys.EPISODE_LAYOUT_STYLE]).also {
                cachedEpisodeLayoutStyle = it
            }
        }

    suspend fun setEpisodeLayoutStyle(style: EpisodeLayoutStyle) {
        cachedEpisodeLayoutStyle = style
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.EPISODE_LAYOUT_STYLE] = style.id
        }
    }

    val appIconId: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.APP_ICON_ID]?.takeIf { it.isNotBlank() }
                ?: com.euthopiar.data.icons.AppIconManager.DEFAULT_ICON_ID
        }
        .distinctUntilChanged()

    suspend fun setAppIconId(iconId: String) {
        val clean = com.euthopiar.data.icons.AppIconManager.findById(iconId)?.id
            ?: com.euthopiar.data.icons.AppIconManager.DEFAULT_ICON_ID
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.APP_ICON_ID] = clean
        }
    }

    val streamBadgesEnabled: Flow<Boolean> = safeData
        .map { it[PreferencesKeys.STREAM_BADGES_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setStreamBadgesEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.STREAM_BADGES_ENABLED] = enabled
        }
    }

    val streamBadgeUrls: Flow<List<String>> = safeData
        .map { prefs ->
            val raw = prefs[PreferencesKeys.STREAM_BADGE_URLS_JSON].orEmpty().trim()
            if (raw.isBlank()) {
                emptyList()
            } else {
                raw.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
            }
        }
        .distinctUntilChanged()

    suspend fun setStreamBadgeUrls(urls: List<String>) {
        val clean = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.STREAM_BADGE_URLS_JSON] = clean.joinToString("\n")
        }
    }

    /**
     * One-time upgrade migration for v1.7.0: sets [GlassStyle.LIQUID] and [uiBlurEnabled] = true
     * as the active appearance defaults even for existing users upgrading from <= 1.6.0 whose
     * DataStore previously stored "frosted" or blur disabled. Subsequent user changes are preserved.
     */
    suspend fun ensureLiquidGlassDefaultV170(): Boolean {
        var didMigrate = false
        context.preferencesDataStore.edit { preferences ->
            if (preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] != true) {
                preferences[PreferencesKeys.GLASS_STYLE] = GlassStyle.LIQUID.id
                preferences[PreferencesKeys.UI_BLUR_ENABLED] = true
                preferences[PreferencesKeys.LIQUID_GLASS_DEFAULT_V170_MIGRATED] = true
                didMigrate = true
            }
        }
        return didMigrate
    }

    val firstRunCompleted: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.FIRST_RUN_COMPLETED] ?: false
        }
        .distinctUntilChanged()

    suspend fun setFirstRunCompleted(completed: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.FIRST_RUN_COMPLETED] = completed
        }
    }

    val favoriteMediaIds: Flow<Set<String>> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val raw = preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] ?: ""
            if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()
        }
        .distinctUntilChanged()

    suspend fun toggleFavorite(mediaId: String) {
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] ?: ""
            val current = if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()
            val updated = if (mediaId in current) current - mediaId else current + mediaId
            preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] = updated.joinToString(",")
        }
    }

    suspend fun setFavorite(mediaId: String, isFavorite: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] ?: ""
            val current = if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()
            val updated = if (isFavorite) current + mediaId else current - mediaId
            preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] = updated.joinToString(",")
        }
    }

    suspend fun setFavoritesBatch(mediaIds: Collection<String>, isFavorite: Boolean) {
        if (mediaIds.isEmpty()) return
        context.preferencesDataStore.edit { preferences ->
            val raw = preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] ?: ""
            val current = if (raw.isBlank()) emptySet() else raw.split(",").filter { it.isNotBlank() }.toSet()
            val updated = if (isFavorite) current + mediaIds else current - mediaIds
            preferences[PreferencesKeys.FAVORITE_MEDIA_IDS] = updated.joinToString(",")
        }
    }

    val playbackBufferSizeMb: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.PLAYBACK_BUFFER_SIZE_MB] ?: 50
        }
        .distinctUntilChanged()

    suspend fun setPlaybackBufferSizeMb(sizeMb: Int) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.PLAYBACK_BUFFER_SIZE_MB] = sizeMb
        }
    }

    val hardwareAccelerationEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.HARDWARE_ACCELERATION_ENABLED] ?: true
        }
        .distinctUntilChanged()

    suspend fun setHardwareAccelerationEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.HARDWARE_ACCELERATION_ENABLED] = enabled
            preferences[PreferencesKeys.PLAYER_DECODER_MODE] = if (enabled) "AUTO" else "SOFTWARE"
        }
    }

    val playerDecoderMode: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val explicit = preferences[PreferencesKeys.PLAYER_DECODER_MODE]
            val hwEnabled = preferences[PreferencesKeys.HARDWARE_ACCELERATION_ENABLED] ?: true
            com.euthopiar.ui.player.VideoDecoderMode.fromPreference(explicit, hwEnabled).prefValue
        }
        .distinctUntilChanged()

    suspend fun setPlayerDecoderMode(mode: String) {
        val normalized = com.euthopiar.ui.player.VideoDecoderMode.fromPreference(mode).prefValue
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.PLAYER_DECODER_MODE] = normalized
            preferences[PreferencesKeys.HARDWARE_ACCELERATION_ENABLED] = normalized != "SOFTWARE"
        }
    }

    val audioDecoderMode: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            com.euthopiar.ui.player.AudioDecoderMode.fromPreference(
                preferences[PreferencesKeys.AUDIO_DECODER_MODE]
            ).prefValue
        }
        .distinctUntilChanged()

    suspend fun setAudioDecoderMode(mode: String) {
        val normalized = com.euthopiar.ui.player.AudioDecoderMode.fromPreference(mode).prefValue
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUDIO_DECODER_MODE] = normalized
        }
    }

    val libraryLastTab: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.LIBRARY_LAST_TAB] ?: 1
        }
        .distinctUntilChanged()

    suspend fun setLibraryLastTab(tabIndex: Int) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LIBRARY_LAST_TAB] = tabIndex.coerceIn(0, 2)
        }
    }

    val libraryOfflineOnly: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.LIBRARY_OFFLINE_ONLY] ?: false
        }
        .distinctUntilChanged()

    suspend fun setLibraryOfflineOnly(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LIBRARY_OFFLINE_ONLY] = enabled
        }
    }

    val amoledMode: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AMOLED_MODE] ?: true
        }
        .distinctUntilChanged()

    suspend fun setAmoledMode(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AMOLED_MODE] = enabled
        }
    }

    val typographyState: Flow<TypographyPreferencesState> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val sync = AppFontManager.readSyncState(context)
            TypographyPreferencesState(
                selectedFontId = preferences[PreferencesKeys.APP_FONT_ID] ?: sync.selectedFontId,
                useCondensedMetadata = preferences[PreferencesKeys.USE_CONDENSED_METADATA] ?: sync.useCondensedMetadata,
                textScale = AppTextScale.fromId(preferences[PreferencesKeys.APP_TEXT_SCALE] ?: sync.textScale.id),
                customFontScope = CustomFontScope.fromId(preferences[PreferencesKeys.CUSTOM_FONT_SCOPE] ?: sync.customFontScope.id),
                customFonts = AppFontManager.decodeRecords(preferences[PreferencesKeys.CUSTOM_FONTS_JSON] ?: AppFontManager.encodeRecords(sync.customFonts)),
                displayNormalizeEnabled = preferences[PreferencesKeys.DISPLAY_NORMALIZE_ENABLED] ?: sync.displayNormalizeEnabled
            )
        }
        .distinctUntilChanged()

    suspend fun setTypographyState(state: TypographyPreferencesState) {
        AppFontManager.saveSyncState(context, state)
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.APP_FONT_ID] = state.selectedFontId
            preferences[PreferencesKeys.USE_CONDENSED_METADATA] = state.useCondensedMetadata
            preferences[PreferencesKeys.APP_TEXT_SCALE] = state.textScale.id
            preferences[PreferencesKeys.CUSTOM_FONT_SCOPE] = state.customFontScope.id
            preferences[PreferencesKeys.CUSTOM_FONTS_JSON] = AppFontManager.encodeRecords(state.customFonts)
            preferences[PreferencesKeys.DISPLAY_NORMALIZE_ENABLED] = state.displayNormalizeEnabled
        }
        AppFontManager.resolveAndApplyTypography(context, state)
    }

    suspend fun updateTypographyState(
        transform: (TypographyPreferencesState) -> TypographyPreferencesState
    ): TypographyPreferencesState {
        var resolved: TypographyPreferencesState? = null
        context.preferencesDataStore.edit { preferences ->
            val sync = AppFontManager.readSyncState(context)
            val current = TypographyPreferencesState(
                selectedFontId = preferences[PreferencesKeys.APP_FONT_ID] ?: sync.selectedFontId,
                useCondensedMetadata = preferences[PreferencesKeys.USE_CONDENSED_METADATA] ?: sync.useCondensedMetadata,
                textScale = AppTextScale.fromId(preferences[PreferencesKeys.APP_TEXT_SCALE] ?: sync.textScale.id),
                customFontScope = CustomFontScope.fromId(preferences[PreferencesKeys.CUSTOM_FONT_SCOPE] ?: sync.customFontScope.id),
                customFonts = AppFontManager.decodeRecords(
                    preferences[PreferencesKeys.CUSTOM_FONTS_JSON] ?: AppFontManager.encodeRecords(sync.customFonts)
                ),
                displayNormalizeEnabled = preferences[PreferencesKeys.DISPLAY_NORMALIZE_ENABLED] ?: sync.displayNormalizeEnabled
            )
            val next = transform(current)
            preferences[PreferencesKeys.APP_FONT_ID] = next.selectedFontId
            preferences[PreferencesKeys.USE_CONDENSED_METADATA] = next.useCondensedMetadata
            preferences[PreferencesKeys.APP_TEXT_SCALE] = next.textScale.id
            preferences[PreferencesKeys.CUSTOM_FONT_SCOPE] = next.customFontScope.id
            preferences[PreferencesKeys.CUSTOM_FONTS_JSON] = AppFontManager.encodeRecords(next.customFonts)
            preferences[PreferencesKeys.DISPLAY_NORMALIZE_ENABLED] = next.displayNormalizeEnabled
            resolved = next
        }
        val finalState = resolved ?: AppFontManager.readSyncState(context)
        AppFontManager.saveSyncState(context, finalState)
        AppFontManager.resolveAndApplyTypography(context, finalState)
        return finalState
    }

    val smartFailoverEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SMART_FAILOVER_ENABLED] ?: false
        }
        .distinctUntilChanged()

    suspend fun setSmartFailoverEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SMART_FAILOVER_ENABLED] = enabled
        }
    }

    val audioPassthroughEnabled: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AUDIO_PASSTHROUGH_ENABLED] ?: false
        }
        .distinctUntilChanged()

    suspend fun setAudioPassthroughEnabled(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUDIO_PASSTHROUGH_ENABLED] = enabled
        }
    }

    val autoCheckUpdates: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.AUTO_CHECK_UPDATES] ?: true
        }
        .distinctUntilChanged()

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_CHECK_UPDATES] = enabled
        }
    }

    val includePrereleases: Flow<Boolean> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.INCLUDE_PRERELEASES] ?: false
        }
        .distinctUntilChanged()

    suspend fun setIncludePrereleases(enabled: Boolean) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.INCLUDE_PRERELEASES] = enabled
        }
    }

    val skippedUpdateVersion: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.SKIPPED_UPDATE_VERSION] ?: ""
        }
        .distinctUntilChanged()

    suspend fun setSkippedUpdateVersion(version: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.SKIPPED_UPDATE_VERSION] = version
        }
    }

    val lastUpdateCheckTimestamp: Flow<Long> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences.getLongSafe(PreferencesKeys.LAST_UPDATE_CHECK_TIMESTAMP, 0L)
        }
        .distinctUntilChanged()

    suspend fun setLastUpdateCheckTimestamp(timestampMs: Long) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_UPDATE_CHECK_TIMESTAMP] = timestampMs
        }
    }

    val lastDonationPromptTimestamp: Flow<Long> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences.getLongSafe(PreferencesKeys.LAST_DONATION_PROMPT_TIMESTAMP, 0L)
        }
        .distinctUntilChanged()

    suspend fun setLastDonationPromptTimestamp(timestampMs: Long) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_DONATION_PROMPT_TIMESTAMP] = timestampMs
        }
    }

    val lastAppVersion: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.LAST_APP_VERSION] ?: ""
        }
        .distinctUntilChanged()

    suspend fun setLastAppVersion(version: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_APP_VERSION] = version
        }
    }

    val lastAppVersionCode: Flow<Int> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.LAST_APP_VERSION_CODE] ?: 0
        }
        .distinctUntilChanged()

    suspend fun setLastAppVersionCode(versionCode: Int) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_APP_VERSION_CODE] = versionCode
        }
    }

    val walkthroughCompletedVersion: Flow<String> = context.preferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.WALKTHROUGH_COMPLETED_VERSION] ?: ""
        }
        .distinctUntilChanged()

    suspend fun setWalkthroughCompletedVersion(version: String) {
        context.preferencesDataStore.edit { preferences ->
            preferences[PreferencesKeys.WALKTHROUGH_COMPLETED_VERSION] = version
        }
    }

    suspend fun getSavedPlayerBrightness(): Pair<Float, Long> {
        val prefs = context.preferencesDataStore.data
            .catch { exception ->
                if (exception is IOException) emit(emptyPreferences()) else throw exception
            }
            .first()
        val level = prefs.getFloatSafe(PreferencesKeys.PLAYER_BRIGHTNESS_OVERRIDE, -1f)
        val updatedAtMs = prefs.getLongSafe(PreferencesKeys.PLAYER_BRIGHTNESS_UPDATED_AT_MS, 0L)
        return level to updatedAtMs
    }

    suspend fun setSavedPlayerBrightness(
        brightness: Float,
        updatedAtMs: Long = System.currentTimeMillis()
    ) {
        context.preferencesDataStore.edit { prefs ->
            prefs[PreferencesKeys.PLAYER_BRIGHTNESS_OVERRIDE] = brightness.coerceIn(0.01f, 1f)
            prefs[PreferencesKeys.PLAYER_BRIGHTNESS_UPDATED_AT_MS] = updatedAtMs
        }
    }

    suspend fun clearSavedPlayerBrightness() {
        context.preferencesDataStore.edit { prefs ->
            prefs.remove(PreferencesKeys.PLAYER_BRIGHTNESS_OVERRIDE)
            prefs.remove(PreferencesKeys.PLAYER_BRIGHTNESS_UPDATED_AT_MS)
        }
    }

    companion object {
        private const val REDUCE_MOTION_SYNC_PREFS = "euthopiar_sync_ui_prefs"
        private const val REDUCE_MOTION_SYNC_KEY = "reduce_motion"

        fun readReduceMotionSync(context: Context): Boolean = try {
            context.applicationContext
                .getSharedPreferences(REDUCE_MOTION_SYNC_PREFS, Context.MODE_PRIVATE)
                .getBoolean(REDUCE_MOTION_SYNC_KEY, false)
        } catch (_: Throwable) {
            false
        }

        internal fun cacheReduceMotionSync(context: Context, enabled: Boolean) {
            try {
                context.applicationContext
                    .getSharedPreferences(REDUCE_MOTION_SYNC_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(REDUCE_MOTION_SYNC_KEY, enabled)
                    .apply()
            } catch (_: Throwable) {}
        }

        internal const val LIQUID_GLASS_DEFAULT_EPOCH = "1.7.0"

        internal fun resolveGlassStylePreference(
            storedStyleId: String?,
            migratedToV170Default: Boolean
        ): GlassStyle = if (!migratedToV170Default) {
            GlassStyle.LIQUID
        } else {
            GlassStyle.fromId(storedStyleId)
        }

        internal fun resolveUiBlurEnabledPreference(
            storedBlurEnabled: Boolean?,
            migratedToV170Default: Boolean
        ): Boolean = if (!migratedToV170Default) {
            true
        } else {
            storedBlurEnabled ?: true
        }

        internal fun resolveSyncableGlassStyle(
            incomingStyleId: String?,
            incomingEpoch: String?
        ): GlassStyle? {
            if (incomingStyleId.isNullOrBlank()) return null
            return if (incomingEpoch == LIQUID_GLASS_DEFAULT_EPOCH) {
                GlassStyle.fromId(incomingStyleId)
            } else {
                // Pre-1.7.0 cloud backups defaulted to Frosted; promote to Liquid Glass on 1.7.0+
                GlassStyle.LIQUID
            }
        }

        internal fun resolveSyncableUiBlurEnabled(
            incomingBlurEnabled: Boolean?,
            incomingEpoch: String?
        ): Boolean? {
            return if (incomingEpoch == LIQUID_GLASS_DEFAULT_EPOCH) {
                incomingBlurEnabled
            } else {
                // Pre-1.7.0 upgrades promote glass blur ON by default alongside Liquid Glass
                true
            }
        }

        @Volatile
        private var instance: PreferencesRepository? = null

        fun getInstance(context: Context): PreferencesRepository {
            return instance ?: synchronized(this) {
                instance ?: PreferencesRepository(context.applicationContext).also { instance = it }
            }
        }

        fun getMaxSupportedBufferSizeMb(context: Context): Int {
            val actMan = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            actMan?.getMemoryInfo(memInfo)
            val totalRamGb = memInfo.totalMem / (1024L * 1024L * 1024L)
            return when {
                totalRamGb <= 2 -> 25
                totalRamGb <= 4 -> 50
                else -> 100
            }
        }
    }
}
