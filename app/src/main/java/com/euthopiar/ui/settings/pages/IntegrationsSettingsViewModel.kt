package com.euthopiar.ui.settings.pages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.sync.MediaSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IntegrationsSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository.getInstance(application)
    private val syncManager = MediaSyncManager.getInstance(application)
    private val nuvioManager = com.euthopiar.data.sync.NuvioSyncManager.getInstance(application)
    private val nuvioJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    private val _mdblistApiKey = MutableStateFlow("")
    val mdblistApiKey: StateFlow<String> = _mdblistApiKey.asStateFlow()

    private val _mdblistUsername = MutableStateFlow("")
    val mdblistUsername: StateFlow<String> = _mdblistUsername.asStateFlow()

    private val _mdblistScrobbleEnabled = MutableStateFlow(false)
    val mdblistScrobbleEnabled: StateFlow<Boolean> = _mdblistScrobbleEnabled.asStateFlow()

    private val _mdblistSyncWatchlist = MutableStateFlow(true)
    val mdblistSyncWatchlist: StateFlow<Boolean> = _mdblistSyncWatchlist.asStateFlow()

    private val _mdblistSyncPlayback = MutableStateFlow(true)
    val mdblistSyncPlayback: StateFlow<Boolean> = _mdblistSyncPlayback.asStateFlow()

    private val _mdblistSyncHistory = MutableStateFlow(true)
    val mdblistSyncHistory: StateFlow<Boolean> = _mdblistSyncHistory.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(0L)
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _mdblistLastSyncTimestamp = MutableStateFlow(0L)
    val mdblistLastSyncTimestamp: StateFlow<Long> = _mdblistLastSyncTimestamp.asStateFlow()

    private val _mdblistConnecting = MutableStateFlow(false)
    val mdblistConnecting: StateFlow<Boolean> = _mdblistConnecting.asStateFlow()

    private val _mdblistConnectError = MutableStateFlow<String?>(null)
    val mdblistConnectError: StateFlow<String?> = _mdblistConnectError.asStateFlow()

    val isSyncing: StateFlow<Boolean> = syncManager.isSyncing
    val syncStatusMessage: StateFlow<String?> = syncManager.syncStatusMessage
    val mdblistSyncError: StateFlow<String?> = syncManager.syncError

    // ----- Nuvio account sync -----

    private val _nuvioEmail = MutableStateFlow("")
    /** Email of the signed-in Nuvio account; blank when signed out. */
    val nuvioEmail: StateFlow<String> = _nuvioEmail.asStateFlow()

    private val _nuvioServerHost = MutableStateFlow("")
    val nuvioServerHost: StateFlow<String> = _nuvioServerHost.asStateFlow()

    private val profileManager = com.euthopiar.data.profile.ProfileManager.getInstance(application)
    val activeProfileName: StateFlow<String> = profileManager.activeProfile
        .map { it.name }
        .stateIn(viewModelScope, SharingStarted.Eagerly, profileManager.activeProfile.value.name)
    /** Nuvio profile matched (by name) to the active local profile on the last sync, if any. */
    val nuvioMatchedProfile: StateFlow<String?> = combine(profileManager.activeProfileId, nuvioManager.matchedNuvioProfiles) { id, map -> map[id] }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _nuvioSyncLibrary = MutableStateFlow(true)
    val nuvioSyncLibrary: StateFlow<Boolean> = _nuvioSyncLibrary.asStateFlow()

    private val _nuvioSyncProgress = MutableStateFlow(true)
    val nuvioSyncProgress: StateFlow<Boolean> = _nuvioSyncProgress.asStateFlow()

    private val _nuvioSyncWatched = MutableStateFlow(true)
    val nuvioSyncWatched: StateFlow<Boolean> = _nuvioSyncWatched.asStateFlow()

    private val _nuvioSyncAddons = MutableStateFlow(true)
    val nuvioSyncAddons: StateFlow<Boolean> = _nuvioSyncAddons.asStateFlow()

    private val _nuvioLastSync = MutableStateFlow(0L)
    val nuvioLastSync: StateFlow<Long> = _nuvioLastSync.asStateFlow()

    private val _nuvioSigningIn = MutableStateFlow(false)
    val nuvioSigningIn: StateFlow<Boolean> = _nuvioSigningIn.asStateFlow()

    private val _nuvioSignInError = MutableStateFlow<String?>(null)
    val nuvioSignInError: StateFlow<String?> = _nuvioSignInError.asStateFlow()

    val nuvioIsSyncing: StateFlow<Boolean> = nuvioManager.isSyncing
    val nuvioStatusMessage: StateFlow<String?> = nuvioManager.statusMessage
    val nuvioSyncError: StateFlow<String?> = nuvioManager.syncError

    private val _realDebridApiKey = MutableStateFlow("")
    val realDebridApiKey: StateFlow<String> = _realDebridApiKey.asStateFlow()

    private val _allDebridApiKey = MutableStateFlow("")
    val allDebridApiKey: StateFlow<String> = _allDebridApiKey.asStateFlow()

    private val _torBoxApiKey = MutableStateFlow("")
    val torBoxApiKey: StateFlow<String> = _torBoxApiKey.asStateFlow()

    private val _activeDebridProvider = MutableStateFlow("realdebrid")
    val activeDebridProvider: StateFlow<String> = _activeDebridProvider.asStateFlow()

    private val _debridEnabled = MutableStateFlow(false)
    val debridEnabled: StateFlow<Boolean> = _debridEnabled.asStateFlow()

    init {
        viewModelScope.launch { prefs.mdblistApiKey.collect { _mdblistApiKey.value = it } }
        viewModelScope.launch { prefs.mdblistUsername.collect { _mdblistUsername.value = it } }
        viewModelScope.launch { prefs.mdblistScrobbleEnabled.collect { _mdblistScrobbleEnabled.value = it } }
        viewModelScope.launch { prefs.mdblistSyncWatchlist.collect { _mdblistSyncWatchlist.value = it } }
        viewModelScope.launch { prefs.mdblistSyncPlayback.collect { _mdblistSyncPlayback.value = it } }
        viewModelScope.launch { prefs.mdblistSyncHistory.collect { _mdblistSyncHistory.value = it } }
        viewModelScope.launch { prefs.lastMediaSyncTimestamp.collect { _lastSyncTimestamp.value = it } }
        viewModelScope.launch { prefs.mdblistLastSyncTimestamp.collect { _mdblistLastSyncTimestamp.value = it } }

        viewModelScope.launch {
            prefs.nuvioSessionJson.collect { raw ->
                _nuvioEmail.value = runCatching {
                    nuvioJson.decodeFromString<com.euthopiar.core.sync.nuvio.NuvioSession>(raw).let { it.email ?: "Nuvio user" }
                }.getOrDefault("")
            }
        }
        viewModelScope.launch {
            prefs.nuvioServerJson.collect { raw ->
                _nuvioServerHost.value = runCatching {
                    java.net.URI(nuvioJson.decodeFromString<com.euthopiar.core.sync.nuvio.NuvioServer>(raw).backendUrl).host.orEmpty()
                }.getOrDefault("")
            }
        }
        viewModelScope.launch { prefs.nuvioSyncLibrary.collect { _nuvioSyncLibrary.value = it } }
        viewModelScope.launch { prefs.nuvioSyncProgress.collect { _nuvioSyncProgress.value = it } }
        viewModelScope.launch { prefs.nuvioSyncWatched.collect { _nuvioSyncWatched.value = it } }
        viewModelScope.launch { prefs.nuvioSyncAddons.collect { _nuvioSyncAddons.value = it } }
        viewModelScope.launch { prefs.nuvioLastSync.collect { _nuvioLastSync.value = it } }

        viewModelScope.launch { prefs.realDebridApiKey.collect { _realDebridApiKey.value = it } }
        viewModelScope.launch { prefs.allDebridApiKey.collect { _allDebridApiKey.value = it } }
        viewModelScope.launch { prefs.torBoxApiKey.collect { _torBoxApiKey.value = it } }
        viewModelScope.launch { prefs.activeDebridProvider.collect { _activeDebridProvider.value = it } }
        viewModelScope.launch { prefs.debridEnabled.collect { _debridEnabled.value = it } }
    }

    fun triggerSyncNow() {
        viewModelScope.launch {
            syncManager.syncAll(force = true)
        }
    }

    fun triggerMdblistSyncNow() {
        viewModelScope.launch {
            syncManager.syncMdblistNow()
        }
    }

    fun setMdblistScrobble(enabled: Boolean) {
        _mdblistScrobbleEnabled.value = enabled
        viewModelScope.launch { prefs.setMdblistScrobbleEnabled(enabled) }
    }

    fun setMdblistSyncWatchlist(enabled: Boolean) {
        _mdblistSyncWatchlist.value = enabled
        viewModelScope.launch { prefs.setMdblistSyncWatchlist(enabled) }
    }

    fun setMdblistSyncPlayback(enabled: Boolean) {
        _mdblistSyncPlayback.value = enabled
        viewModelScope.launch { prefs.setMdblistSyncPlayback(enabled) }
    }

    fun setMdblistSyncHistory(enabled: Boolean) {
        _mdblistSyncHistory.value = enabled
        viewModelScope.launch { prefs.setMdblistSyncHistory(enabled) }
    }

    fun setDebridEnabled(enabled: Boolean) {
        _debridEnabled.value = enabled
        viewModelScope.launch { prefs.setDebridEnabled(enabled) }
    }

    fun setActiveDebridProvider(provider: String) {
        _activeDebridProvider.value = provider
        viewModelScope.launch { prefs.setActiveDebridProvider(provider) }
    }

    fun setRealDebridKey(key: String) {
        _realDebridApiKey.value = key
        viewModelScope.launch { prefs.setRealDebridApiKey(key) }
    }

    fun setAllDebridKey(key: String) {
        _allDebridApiKey.value = key
        viewModelScope.launch { prefs.setAllDebridApiKey(key) }
    }

    fun setTorBoxKey(key: String) {
        _torBoxApiKey.value = key
        viewModelScope.launch { prefs.setTorBoxApiKey(key) }
    }

    /** Validates [apiKey] against MDBList, stores it on success and starts a first sync. */
    fun connectMdblist(apiKey: String, onDone: (Boolean) -> Unit = {}) {
        val key = apiKey.trim()
        if (key.isEmpty() || _mdblistConnecting.value) return
        _mdblistConnecting.value = true
        _mdblistConnectError.value = null
        viewModelScope.launch {
            val user = com.euthopiar.core.sync.mdblist.MdbListClient.getInstance().getUser(key)
            _mdblistConnecting.value = false
            user.fold(
                onSuccess = { u ->
                    val name = u.name?.ifBlank { null } ?: "MDBList User"
                    prefs.setMdblistAuth(key, name)
                    prefs.setMdblistScrobbleEnabled(true)
                    onDone(true)
                    syncManager.syncMdblistNow()
                },
                onFailure = { e ->
                    _mdblistConnectError.value =
                        if ((e as? com.euthopiar.core.sync.mdblist.MdbListApiException)?.status in listOf(401, 403)) {
                            "MDBList rejected this API key"
                        } else {
                            e.message ?: "Could not reach MDBList"
                        }
                    onDone(false)
                }
            )
        }
    }

    fun clearMdblistConnectError() {
        _mdblistConnectError.value = null
    }

    fun disconnectMdblist() {
        syncManager.notifyMdblistDisconnected()
        _mdblistApiKey.value = ""
        _mdblistUsername.value = ""
        _mdblistScrobbleEnabled.value = false
        viewModelScope.launch {
            prefs.clearMdblistAuth()
            prefs.setMdblistScrobbleEnabled(false)
        }
    }

    fun signInToNuvio(server: String, email: String, password: String) {
        if (_nuvioSigningIn.value) return
        _nuvioSigningIn.value = true
        _nuvioSignInError.value = null
        viewModelScope.launch {
            nuvioManager.signIn(server, email, password)
                .onSuccess { nuvioManager.sync() }
                .onFailure { _nuvioSignInError.value = it.message ?: "Could not sign in" }
            _nuvioSigningIn.value = false
        }
    }

    fun clearNuvioSignInError() {
        _nuvioSignInError.value = null
    }

    fun signOutOfNuvio() {
        viewModelScope.launch { nuvioManager.signOut() }
    }

    fun triggerNuvioSyncNow() {
        viewModelScope.launch { nuvioManager.sync() }
    }

    fun setNuvioSyncLibrary(enabled: Boolean) { _nuvioSyncLibrary.value = enabled; viewModelScope.launch { prefs.setNuvioSyncLibrary(enabled) } }
    fun setNuvioSyncProgress(enabled: Boolean) { _nuvioSyncProgress.value = enabled; viewModelScope.launch { prefs.setNuvioSyncProgress(enabled) } }
    fun setNuvioSyncWatched(enabled: Boolean) { _nuvioSyncWatched.value = enabled; viewModelScope.launch { prefs.setNuvioSyncWatched(enabled) } }
    fun setNuvioSyncAddons(enabled: Boolean) { _nuvioSyncAddons.value = enabled; viewModelScope.launch { prefs.setNuvioSyncAddons(enabled) } }
}
