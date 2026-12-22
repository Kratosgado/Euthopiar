package com.euthopiar.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.euthopiar.core.profile.ActiveProfileScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileScopedDataStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val quality = stringPreferencesKey("default_quality")          // profile-scoped
    private val wifiOnly = booleanPreferencesKey("wifi_only_downloads")    // device-wide
    private val autoPlay = booleanPreferencesKey("auto_play_next_episode") // scoped, name extends another scoped-looking prefix
    private lateinit var store: ProfileScopedDataStore

    @Before fun setUp() {
        ActiveProfileScope.set("default_user")
        store = ProfileScopedDataStore(PreferenceDataStoreFactory.create { File(tmp.root, "t.preferences_pb") })
    }

    @After fun tearDown() = ActiveProfileScope.set("default_user")

    @Test fun scopedSettingsAreIsolatedPerProfile() = runBlocking {
        store.edit { it[quality] = "4k" }
        ActiveProfileScope.set("cinema_user")
        assertNull(store.data.first()[quality])
        store.edit { it[quality] = "720p" }
        assertEquals("720p", store.data.first()[quality])
        ActiveProfileScope.set("default_user")
        assertEquals("4k", store.data.first()[quality])
    }

    @Test fun deviceSettingsAreShared() = runBlocking {
        store.edit { it[wifiOnly] = true }
        ActiveProfileScope.set("cinema_user")
        assertEquals(true, store.data.first()[wifiOnly])
    }

    @Test fun clearOnlyAffectsActiveProfileAndKeepsOthers() = runBlocking {
        store.edit { it[quality] = "4k"; it[autoPlay] = true }
        ActiveProfileScope.set("cinema_user")
        store.edit { it[quality] = "720p" }
        store.edit { it.clear() }
        assertNull(store.data.first()[quality])
        ActiveProfileScope.set("default_user")
        assertEquals("4k", store.data.first()[quality])
        assertEquals(true, store.data.first()[autoPlay])
    }

    @Test fun removalIsHonoured() = runBlocking {
        ActiveProfileScope.set("cinema_user")
        store.edit { it[quality] = "720p" }
        store.edit { it.remove(quality) }
        assertNull(store.data.first()[quality])
    }
}
