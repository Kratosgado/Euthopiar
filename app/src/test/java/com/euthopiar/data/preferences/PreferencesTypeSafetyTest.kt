package com.euthopiar.data.preferences

import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesTypeSafetyTest {

    @Test
    fun getLongSafeCoercesCorruptedIntValueWithoutClassCastException() {
        val prefs = mutablePreferencesOf(
            intPreferencesKey("last_cache_reclaimed_bytes") to 42,
            intPreferencesKey("last_cache_cleanup_timestamp") to 0,
            longPreferencesKey("trakt_last_sync_timestamp") to 1_700_000_000_000L
        )

        assertEquals(42L, prefs.getLongSafe(longPreferencesKey("last_cache_reclaimed_bytes"), -1L))
        assertEquals(0L, prefs.getLongSafe(longPreferencesKey("last_cache_cleanup_timestamp"), -1L))
        assertEquals(1_700_000_000_000L, prefs.getLongSafe(longPreferencesKey("trakt_last_sync_timestamp"), -1L))
        assertEquals(99L, prefs.getLongSafe(longPreferencesKey("missing_key"), 99L))
    }

    @Test
    fun getFloatSafeCoercesIntOrDoubleWithoutClassCastException() {
        val prefs = mutablePreferencesOf(
            intPreferencesKey("player_brightness_override") to 1
        )
        assertEquals(1f, prefs.getFloatSafe(floatPreferencesKey("player_brightness_override"), -1f), 0.001f)
        assertEquals(-1f, prefs.getFloatSafe(floatPreferencesKey("missing_float"), -1f), 0.001f)
    }
}
