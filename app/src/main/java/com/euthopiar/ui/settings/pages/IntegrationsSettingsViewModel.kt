package com.euthopiar.ui.settings.pages

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.euthopiar.R
import com.euthopiar.core.sync.simkl.SimklClient
import com.euthopiar.core.sync.trakt.TraktClient
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.recommender.GeminiApiClient
import com.euthopiar.data.recommender.GeminiKeyVault
import com.euthopiar.data.recommender.GeminiVaultSnapshot
import com.euthopiar.data.recommender.KeyVerificationResult
import com.euthopiar.data.sync.MediaSyncManager
import com.euthopiar.ui.settings.components.extractOAuthCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IntegrationsSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = PreferencesRepository.getInstance(application)
    private val syncManager = MediaSyncManager.getInstance(application)
    private val geminiVault = GeminiKeyVault.getInstance(application)
    private val geminiApi = GeminiApiClient()

    val geminiVaultState: StateFlow<GeminiVaultSnapshot> = geminiVault.vaultState

    private val _isGeminiVerifying = MutableStateFlow(false)
    val isGeminiVerifying: StateFlow<Boolean> = _isGeminiVerifying.asStateFlow()

    private val _isGeminiRefreshing = MutableStateFlow(false)
    val isGeminiRefreshing: StateFlow<Boolean> = _isGeminiRefreshing.asStateFlow()

    private val _geminiError = MutableStateFlow<String?>(null)
    val geminiError: StateFlow<String?> = _geminiError.asStateFlow()

    private val _geminiBanner = MutableStateFlow<String?>(null)
    val geminiBanner: StateFlow<String?> = _geminiBanner.asStateFlow()

    private val _traktAccessToken = MutableStateFlow("")
    val traktAccessToken: StateFlow<String> = _traktAccessToken.asStateFlow()

    private val _traktUsername = MutableStateFlow("")
    val traktUsername: StateFlow<String> = _traktUsername.asStateFlow()

    private val _traktScrobbleEnabled = MutableStateFlow(false)
    val traktScrobbleEnabled: StateFlow<Boolean> = _traktScrobbleEnabled.asStateFlow()

    private val _traktSyncWatchlist = MutableStateFlow(true)
    val traktSyncWatchlist: StateFlow<Boolean> = _traktSyncWatchlist.asStateFlow()

    private val _traktSyncPlayback = MutableStateFlow(true)
    val traktSyncPlayback: StateFlow<Boolean> = _traktSyncPlayback.asStateFlow()

    private val _traktSyncHistory = MutableStateFlow(true)
    val traktSyncHistory: StateFlow<Boolean> = _traktSyncHistory.asStateFlow()

    private val _traktSyncLists = MutableStateFlow(true)
    val traktSyncLists: StateFlow<Boolean> = _traktSyncLists.asStateFlow()

    private val _isTraktValidating = MutableStateFlow(false)
    val isTraktValidating: StateFlow<Boolean> = _isTraktValidating.asStateFlow()

    private val _traktAuthError = MutableStateFlow<String?>(null)
    val traktAuthError: StateFlow<String?> = _traktAuthError.asStateFlow()

    private val _simklAccessToken = MutableStateFlow("")
    val simklAccessToken: StateFlow<String> = _simklAccessToken.asStateFlow()

    private val _simklScrobbleEnabled = MutableStateFlow(false)
    val simklScrobbleEnabled: StateFlow<Boolean> = _simklScrobbleEnabled.asStateFlow()

    private val _simklSyncWatchlist = MutableStateFlow(true)
    val simklSyncWatchlist: StateFlow<Boolean> = _simklSyncWatchlist.asStateFlow()

    private val _simklSyncHistory = MutableStateFlow(true)
    val simklSyncHistory: StateFlow<Boolean> = _simklSyncHistory.asStateFlow()

    private val _isSimklValidating = MutableStateFlow(false)
    val isSimklValidating: StateFlow<Boolean> = _isSimklValidating.asStateFlow()

    private val _simklAuthError = MutableStateFlow<String?>(null)
    val simklAuthError: StateFlow<String?> = _simklAuthError.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(0L)
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _traktLastSyncTimestamp = MutableStateFlow(0L)
    val traktLastSyncTimestamp: StateFlow<Long> = _traktLastSyncTimestamp.asStateFlow()

    private val _simklLastSyncTimestamp = MutableStateFlow(0L)
    val simklLastSyncTimestamp: StateFlow<Long> = _simklLastSyncTimestamp.asStateFlow()

    val isSyncing: StateFlow<Boolean> = syncManager.isSyncing
    val isTraktSyncing: StateFlow<Boolean> = syncManager.isTraktSyncing
    val isSimklSyncing: StateFlow<Boolean> = syncManager.isSimklSyncing
    val syncStatusMessage: StateFlow<String?> = syncManager.syncStatusMessage
    val traktStatusMessage: StateFlow<String?> = syncManager.traktStatusMessage
    val simklStatusMessage: StateFlow<String?> = syncManager.simklStatusMessage
    val traktSyncError: StateFlow<String?> = syncManager.traktSyncError
    val simklSyncError: StateFlow<String?> = syncManager.simklSyncError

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
        viewModelScope.launch { prefs.traktAccessToken.collect { _traktAccessToken.value = it } }
        viewModelScope.launch { prefs.traktUsername.collect { _traktUsername.value = it } }
        viewModelScope.launch { prefs.traktScrobbleEnabled.collect { _traktScrobbleEnabled.value = it } }
        viewModelScope.launch { prefs.traktSyncWatchlist.collect { _traktSyncWatchlist.value = it } }
        viewModelScope.launch { prefs.traktSyncPlayback.collect { _traktSyncPlayback.value = it } }
        viewModelScope.launch { prefs.traktSyncHistory.collect { _traktSyncHistory.value = it } }
        viewModelScope.launch { prefs.traktSyncLists.collect { _traktSyncLists.value = it } }

        viewModelScope.launch { prefs.simklAccessToken.collect { _simklAccessToken.value = it } }
        viewModelScope.launch { prefs.simklScrobbleEnabled.collect { _simklScrobbleEnabled.value = it } }
        viewModelScope.launch { prefs.simklSyncWatchlist.collect { _simklSyncWatchlist.value = it } }
        viewModelScope.launch { prefs.simklSyncHistory.collect { _simklSyncHistory.value = it } }

        viewModelScope.launch { prefs.lastMediaSyncTimestamp.collect { _lastSyncTimestamp.value = it } }
        viewModelScope.launch { prefs.traktLastSyncTimestamp.collect { _traktLastSyncTimestamp.value = it } }
        viewModelScope.launch { prefs.simklLastSyncTimestamp.collect { _simklLastSyncTimestamp.value = it } }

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

    fun triggerTraktSyncNow() {
        viewModelScope.launch {
            syncManager.syncTraktNow()
        }
    }

    fun triggerSimklSyncNow() {
        viewModelScope.launch {
            syncManager.syncSimklNow()
        }
    }

    fun clearTraktAuthError() {
        _traktAuthError.value = null
    }

    fun setTraktAuthError(message: String) {
        _traktAuthError.value = message
    }

    fun clearSimklAuthError() {
        _simklAuthError.value = null
    }

    fun setSimklAuthError(message: String) {
        _simklAuthError.value = message
    }

    fun persistTraktCodeVerifier(verifier: String) {
        if (verifier.isBlank()) return
        appContext.getSharedPreferences(TRAKT_AUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_CODE_VERIFIER, verifier)
            .apply()
        viewModelScope.launch {
            prefs.setTraktCodeVerifier(verifier)
        }
    }

    fun persistSimklCodeVerifier(verifier: String) {
        if (verifier.isBlank()) return
        appContext.getSharedPreferences(SIMKL_AUTH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PENDING_CODE_VERIFIER, verifier)
            .apply()
        viewModelScope.launch {
            prefs.setSimklCodeVerifier(verifier)
        }
    }

    fun connectTraktWithCode(rawCodeOrUrl: String) {
        if (_isTraktValidating.value) return
        val extractedCode = extractOAuthCode(rawCodeOrUrl)
        if (extractedCode.isBlank()) {
            _traktAuthError.value = "Paste a valid Trakt redirect URL or authorization code."
            return
        }
        _isTraktValidating.value = true
        _traktAuthError.value = null
        viewModelScope.launch {
            try {
                val traktClient = TraktClient.getInstance()
                val syncVerifier = withContext(Dispatchers.IO) {
                    appContext.getSharedPreferences(TRAKT_AUTH_PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_PENDING_CODE_VERIFIER, null)
                        ?.ifBlank { null }
                }
                val storedVerifier = prefs.traktCodeVerifier.firstOrNull()?.ifBlank { null }
                val verifier = syncVerifier ?: storedVerifier ?: traktClient.pendingCodeVerifier

                val exchangeRes = traktClient.exchangeCodeForToken(extractedCode, codeVerifier = verifier)
                if (exchangeRes.isFailure) {
                    _traktAuthError.value = exchangeRes.exceptionOrNull()?.message
                        ?: "Unable to verify Trakt authorization code."
                    return@launch
                }

                val tokenResp = exchangeRes.getOrThrow()
                if (tokenResp.accessToken.isBlank()) {
                    _traktAuthError.value = "Trakt returned an empty access token. Please try connecting again."
                    return@launch
                }

                val profile = traktClient.getUserProfile(tokenResp.accessToken).getOrNull()
                val username = profile?.username?.ifBlank { "Trakt User" } ?: "Trakt User"
                prefs.setTraktAuth(tokenResp.accessToken, tokenResp.refreshToken, username)
                prefs.setTraktScrobbleEnabled(true)
                prefs.clearTraktCodeVerifier()
                withContext(Dispatchers.IO) {
                    appContext.getSharedPreferences(TRAKT_AUTH_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .apply()
                }
                _traktAccessToken.value = tokenResp.accessToken
                _traktUsername.value = username
                _traktScrobbleEnabled.value = true
                syncManager.syncTraktNow()
            } catch (e: Exception) {
                _traktAuthError.value = e.message ?: "Unable to verify Trakt authorization code."
            } finally {
                _isTraktValidating.value = false
            }
        }
    }

    fun connectSimklWithCode(rawCodeOrUrl: String) {
        if (_isSimklValidating.value) return
        val extractedCode = extractOAuthCode(rawCodeOrUrl)
        if (extractedCode.isBlank()) {
            _simklAuthError.value = "Paste a valid Simkl redirect URL or authorization code."
            return
        }
        _isSimklValidating.value = true
        _simklAuthError.value = null
        viewModelScope.launch {
            try {
                val simklClient = SimklClient.getInstance()
                val syncVerifier = withContext(Dispatchers.IO) {
                    appContext.getSharedPreferences(SIMKL_AUTH_PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_PENDING_CODE_VERIFIER, null)
                        ?.ifBlank { null }
                }
                val storedVerifier = prefs.simklCodeVerifier.firstOrNull()?.ifBlank { null }
                val verifier = syncVerifier ?: storedVerifier ?: simklClient.pendingCodeVerifier

                val exchangeRes = simklClient.exchangeCodeForToken(extractedCode, codeVerifier = verifier)
                if (exchangeRes.isFailure) {
                    _simklAuthError.value = exchangeRes.exceptionOrNull()?.message
                        ?: "Simkl token exchange failed. Please restart sign-in in your browser."
                    return@launch
                }

                val accessToken = exchangeRes.getOrThrow().accessToken
                if (accessToken.isBlank()) {
                    _simklAuthError.value = "Simkl returned an empty access token. Please try connecting again."
                    return@launch
                }

                val profileRes = simklClient.getUserProfile(accessToken)
                if (profileRes.isFailure) {
                    _simklAuthError.value = profileRes.exceptionOrNull()?.message
                        ?: "Unable to verify your Simkl account after sign-in."
                    return@launch
                }

                prefs.setSimklAuth(accessToken)
                prefs.setSimklScrobbleEnabled(true)
                prefs.clearSimklCodeVerifier()
                withContext(Dispatchers.IO) {
                    appContext.getSharedPreferences(SIMKL_AUTH_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .clear()
                        .apply()
                }
                _simklAccessToken.value = accessToken
                _simklScrobbleEnabled.value = true
                syncManager.syncSimklNow()
            } catch (e: Exception) {
                _simklAuthError.value = e.message ?: "Unable to verify Simkl authorization code."
            } finally {
                _isSimklValidating.value = false
            }
        }
    }

    fun setTraktScrobble(enabled: Boolean) {
        _traktScrobbleEnabled.value = enabled
        viewModelScope.launch { prefs.setTraktScrobbleEnabled(enabled) }
    }

    fun setTraktSyncWatchlist(enabled: Boolean) {
        _traktSyncWatchlist.value = enabled
        viewModelScope.launch { prefs.setTraktSyncWatchlist(enabled) }
    }

    fun setTraktSyncPlayback(enabled: Boolean) {
        _traktSyncPlayback.value = enabled
        viewModelScope.launch { prefs.setTraktSyncPlayback(enabled) }
    }

    fun setTraktSyncHistory(enabled: Boolean) {
        _traktSyncHistory.value = enabled
        viewModelScope.launch { prefs.setTraktSyncHistory(enabled) }
    }

    fun setTraktSyncLists(enabled: Boolean) {
        _traktSyncLists.value = enabled
        viewModelScope.launch { prefs.setTraktSyncLists(enabled) }
    }

    fun setSimklScrobble(enabled: Boolean) {
        _simklScrobbleEnabled.value = enabled
        viewModelScope.launch { prefs.setSimklScrobbleEnabled(enabled) }
    }

    fun setSimklSyncWatchlist(enabled: Boolean) {
        _simklSyncWatchlist.value = enabled
        viewModelScope.launch { prefs.setSimklSyncWatchlist(enabled) }
    }

    fun setSimklSyncHistory(enabled: Boolean) {
        _simklSyncHistory.value = enabled
        viewModelScope.launch { prefs.setSimklSyncHistory(enabled) }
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

    fun setTraktAuth(accessToken: String, refreshToken: String, username: String) {
        _traktAccessToken.value = accessToken
        _traktUsername.value = username
        _traktScrobbleEnabled.value = true
        viewModelScope.launch {
            prefs.setTraktAuth(accessToken, refreshToken, username)
            prefs.setTraktScrobbleEnabled(true)
            syncManager.syncTraktNow()
        }
    }

    fun setSimklAuth(token: String) {
        _simklAccessToken.value = token
        _simklScrobbleEnabled.value = true
        viewModelScope.launch {
            prefs.setSimklAuth(token)
            prefs.setSimklScrobbleEnabled(true)
            syncManager.syncSimklNow()
        }
    }

    fun disconnectTrakt() {
        syncManager.notifyTraktDisconnected()
        _traktAccessToken.value = ""
        _traktUsername.value = ""
        _traktScrobbleEnabled.value = false
        _traktAuthError.value = null
        viewModelScope.launch {
            prefs.clearTraktAuth()
            prefs.clearTraktCodeVerifier()
            prefs.setTraktScrobbleEnabled(false)
            withContext(Dispatchers.IO) {
                appContext.getSharedPreferences(TRAKT_AUTH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            }
        }
    }

    fun disconnectSimkl() {
        syncManager.notifySimklDisconnected()
        _simklAccessToken.value = ""
        _simklScrobbleEnabled.value = false
        _simklAuthError.value = null
        viewModelScope.launch {
            prefs.clearSimklAuth()
            prefs.clearSimklCodeVerifier()
            prefs.setSimklScrobbleEnabled(false)
            withContext(Dispatchers.IO) {
                appContext.getSharedPreferences(SIMKL_AUTH_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            }
        }
    }

    fun verifyAndSaveGeminiKey(rawKey: String) {
        if (_isGeminiVerifying.value) return
        _isGeminiVerifying.value = true
        _geminiError.value = null
        _geminiBanner.value = null
        viewModelScope.launch {
            try {
                when (val res = geminiApi.verifyKeyAndDiscoverModels(rawKey)) {
                    is KeyVerificationResult.Success -> {
                        geminiVault.saveVerifiedConnection(rawKey.trim(), res.models)
                        val hiddenNote = if (res.filteredOutPaidCount > 0) {
                            appContext.getString(R.string.gemini_paid_only_hidden)
                        } else ""
                        _geminiBanner.value = if (res.models.size == 1) {
                            appContext.getString(R.string.gemini_connected_one, hiddenNote)
                        } else {
                            appContext.getString(R.string.gemini_connected_many, res.models.size, hiddenNote)
                        }
                    }
                    is KeyVerificationResult.Failure -> {
                        _geminiError.value = res.message
                    }
                }
            } finally {
                _isGeminiVerifying.value = false
            }
        }
    }

    fun refreshGeminiModels() {
        if (_isGeminiRefreshing.value) return
        _isGeminiRefreshing.value = true
        _geminiError.value = null
        viewModelScope.launch {
            try {
                val key = geminiVault.getDecryptedApiKey()
                if (key.isNullOrBlank()) {
                    _geminiError.value = appContext.getString(R.string.gemini_no_saved_key)
                } else {
                    geminiApi.fetchVerifiedWorkingModels(key)
                        .onSuccess { models ->
                            geminiVault.updateDiscoveredModels(models)
                            _geminiBanner.value = if (models.size == 1) {
                                appContext.getString(R.string.gemini_updated_one)
                            } else {
                                appContext.getString(R.string.gemini_updated_many, models.size)
                            }
                        }
                        .onFailure { err ->
                            _geminiError.value = err.message ?: appContext.getString(R.string.gemini_refresh_err)
                        }
                }
            } finally {
                _isGeminiRefreshing.value = false
            }
        }
    }

    fun selectGeminiModel(modelId: String) {
        viewModelScope.launch { geminiVault.setPreferredModelId(modelId) }
    }

    fun clearGeminiKey() {
        viewModelScope.launch {
            geminiVault.clearKey()
            _geminiError.value = null
            _geminiBanner.value = null
        }
    }

    fun clearGeminiFeedback() {
        _geminiError.value = null
        _geminiBanner.value = null
    }

    private companion object {
        const val TRAKT_AUTH_PREFS = "trakt_auth_prefs"
        const val SIMKL_AUTH_PREFS = "simkl_auth_prefs"
        const val KEY_PENDING_CODE_VERIFIER = "pending_code_verifier"
    }
}
