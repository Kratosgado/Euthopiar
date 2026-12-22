package com.euthopiar.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.euthopiar.core.profile.ActiveProfileScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Presents one DataStore as a per-profile settings store.
 *
 * Callers keep using the plain key names. For the active profile, a profile-scoped setting is read
 * from and written to its own physical key (`<name>_<profileId>`; the primary profile keeps the
 * legacy `<name>`), so other profiles' values are invisible and untouched. Device-level settings
 * (see [SCOPED_SETTINGS], everything not listed) pass through unchanged.
 */
internal class ProfileScopedDataStore(private val delegate: DataStore<Preferences>) : DataStore<Preferences> {

    @OptIn(ExperimentalCoroutinesApi::class)
    override val data: Flow<Preferences> = ActiveProfileScope.id.flatMapLatest { profileId ->
        delegate.data.map { project(it, profileId) }
    }.distinctUntilChanged()

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val profileId = ActiveProfileScope.id.value
        val result = delegate.updateData { raw ->
            merge(raw, transform(project(raw, profileId)), profileId)
        }
        return project(result, profileId)
    }

    private sealed interface Owner {
        data object Device : Owner
        data class Profile(val id: String) : Owner
    }

    /** Longest matching scoped base wins so `auto_play` cannot swallow `auto_play_next_episode`. */
    private fun ownerOf(physicalName: String): Pair<String, Owner> {
        if (physicalName in SCOPED_SETTINGS) return physicalName to Owner.Profile(ActiveProfileScope.PRIMARY_ID)
        val base = SCOPED_SETTINGS.filter { physicalName.startsWith("${it}_") }.maxByOrNull { it.length }
            ?: return physicalName to Owner.Device
        return base to Owner.Profile(physicalName.removePrefix("${base}_"))
    }

    private fun project(raw: Preferences, profileId: String): Preferences {
        val out = mutablePreferencesOf()
        for ((key, value) in raw.asMap()) {
            val (base, owner) = ownerOf(key.name)
            when {
                owner is Owner.Device -> out.putAny(key.name, value)
                owner is Owner.Profile && sameProfile(owner.id, profileId) -> out.putAny(base, value)
            }
        }
        return out
    }

    private fun merge(raw: Preferences, view: Preferences, profileId: String): Preferences {
        val out = mutablePreferencesOf()
        // Other profiles' values are carried over untouched.
        for ((key, value) in raw.asMap()) {
            val (_, owner) = ownerOf(key.name)
            if (owner is Owner.Profile && !sameProfile(owner.id, profileId)) out.putAny(key.name, value)
        }
        // Everything else comes from the edited view, so removals and clear() are honoured.
        for ((key, value) in view.asMap()) {
            val physical = if (key.name in SCOPED_SETTINGS) {
                ActiveProfileScope.scopedName(key.name, profileId)
            } else key.name
            out.putAny(physical, value)
        }
        return out
    }

    private fun sameProfile(ownerId: String, profileId: String) = ownerId == ActiveProfileScope.fileSafeId(profileId)

    @Suppress("UNCHECKED_CAST")
    private fun androidx.datastore.preferences.core.MutablePreferences.putAny(name: String, value: Any) {
        when (value) {
            is Boolean -> this[booleanPreferencesKey(name)] = value
            is Int -> this[intPreferencesKey(name)] = value
            is Long -> this[longPreferencesKey(name)] = value
            is Float -> this[floatPreferencesKey(name)] = value
            is Double -> this[doublePreferencesKey(name)] = value
            is String -> this[stringPreferencesKey(name)] = value
            is ByteArray -> this[byteArrayPreferencesKey(name)] = value
            is Set<*> -> this[stringSetPreferencesKey(name)] = value as Set<String>
        }
    }

    companion object {
        /** Settings owned by a profile. Anything not listed here is device-wide. */
        val SCOPED_SETTINGS: Set<String> = setOf(
        "default_quality",
        "auto_play_next_episode",
        "seek_interval_seconds",
        "ask_source_before_play",
        "player_aspect_ratio",
        "player_brightness_override",
        "player_brightness_updated_at_ms",
        "subtitle_size_sp",
        "preferred_audio_language",
        "secondary_audio_language",
        "preferred_subtitle_language",
        "secondary_subtitle_language",
        "subtitle_autosync_on_start",
        "subtitle_autosync_aggressive",
        "subtitle_autosync_tolerance_ms",
        "audio_sync_fallback_enabled",
        "audio_sync_sampling_mode",
        "show_only_preferred_subtitles",
        "subtitle_background_enabled",
        "subtitle_color",
        "subtitle_outline",
        "subtitle_font_style",
        "subtitle_bold",
        "subtitle_edge_style",
        "subtitle_bg_style",
        "subtitle_bg_opacity",
        "subtitle_animation_style",
        "subtitle_vertical_position",
        "subtitle_horizontal_align",
        "subtitle_vertical_offset_pct",
        "repository_urls",
        "active_provider",
        "disabled_plugins",
        "extra_content_enabled",
        "search_plugins_and_addons",
        "include_adult_results",
        "tmdb_direct_enabled",
        "tmdb_api_key",
        "content_region_preset",
        "card_scale_mode",
        "navbar_style",
        "favorite_media_ids",
        "library_last_tab",
        "library_offline_only",
        "mdblist_api_key",
        "mdblist_username",
        "mdblist_scrobble_enabled",
        "mdblist_sync_watchlist",
        "mdblist_sync_playback",
        "mdblist_sync_history",
        "last_media_sync_timestamp",
        "mdblist_last_sync_timestamp",
        "real_debrid_api_key",
        "all_debrid_api_key",
        "torbox_api_key",
        "active_debrid_provider",
        "debrid_enabled",
        "auto_skip_intro",
        "skip_intro_duration_seconds",
        "skip_outro_duration_seconds",
        "countdown_next_episode_seconds",
        "external_subtitles_enabled",
        "top_10_style",
        "section_label_style",
        "long_press_style",
        "media_reactions",
        "amoled_mode",
        "ui_blur_enabled",
        "glass_style",
        "smart_failover_enabled",
        "content_region_presets",
        )
    }
}
