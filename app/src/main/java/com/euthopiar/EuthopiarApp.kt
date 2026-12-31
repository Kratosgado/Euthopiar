package com.euthopiar

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.request.crossfade
import com.euthopiar.app.plugin.PluginRepositoryService
import com.euthopiar.core.network.DohDns
import com.euthopiar.core.registry.PluginRegistry
import com.euthopiar.core.util.AppSessionManager
import com.euthopiar.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import java.util.concurrent.TimeUnit

class EuthopiarApp : Application(), SingletonImageLoader.Factory {
    @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
    override fun onCreate() {
        super.onCreate()
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull()
            ?.let { com.euthopiar.core.sync.mdblist.MdbListClient.appVersion = it }
        // Publish the active profile first so per-profile settings, addons and plugins load for the right one.
        com.euthopiar.data.profile.ProfileManager.getInstance(this)
        // Disable Compose Foundation 1.10.0 experimental ToolbarRequester context-menu path
        // to prevent IllegalStateException("ToolbarRequester is not initialized.") during
        // BasicTextField gesture cancellation / disposal (uses stable legacy TextToolbar).
        try {
            androidx.compose.foundation.ComposeFoundationFlags.isNewContextMenuEnabled = false
        } catch (_: Throwable) {}
        val isDebuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggable) {
            com.euthopiar.core.network.VaultCallTelemetry.enabled = true
            try {
                val filter = android.content.IntentFilter().apply {
                    addAction("com.euthopiar.DEBUG_DUMP_CF_SPIKES")
                    addAction("com.euthopiar.DEBUG_RESET_CF_SPIKES")
                }
                val receiver = object : android.content.BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: android.content.Intent?) {
                        when (intent?.action) {
                            "com.euthopiar.DEBUG_DUMP_CF_SPIKES" ->
                                com.euthopiar.core.network.VaultCallTelemetry.dumpSummary(
                                    intent.getStringExtra("label") ?: "manual"
                                )
                            "com.euthopiar.DEBUG_RESET_CF_SPIKES" ->
                                com.euthopiar.core.network.VaultCallTelemetry.reset(
                                    intent.getStringExtra("label") ?: "manual"
                                )
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    registerReceiver(receiver, filter)
                }
            } catch (_: Throwable) {}
        }
        com.euthopiar.data.preferences.AppFontManager.restoreSync(this)
        com.euthopiar.data.gifts.OfficialVaultBootstrap.registerIfPresent(this)
        // Lightweight non-blocking reference wiring on main thread
        com.euthopiar.core.util.TmdbBridge.initDiskCache(cacheDir)
        com.euthopiar.core.util.TmdbMediaExtrasClient.initDiskCache(cacheDir)
        com.euthopiar.core.util.TmdbBridge.configureStaticCatalog(com.euthopiar.core.BuildConfig.STATIC_CATALOG_BASE_URL)
        com.euthopiar.core.util.CatalogV2Client.configure(com.euthopiar.core.BuildConfig.STATIC_CATALOG_BASE_URL, cacheDir)
        com.euthopiar.core.js.JsPluginStorage.getInstance(this)
        com.euthopiar.core.addons.AddonRepository.getInstance(this)
        com.euthopiar.core.p2p.P2pStreamingEngine.initialize(this)
        com.euthopiar.core.browser.HeadlessWebResolver.getInstance(this)

        val appScope = CoroutineScope(Dispatchers.IO)

        // TMDB source (worker vs. direct + personal key). Apply the saved value before any
        // request fires, then follow changes.
        try {
            val prefsRepo = PreferencesRepository.getInstance(this)
            val initial = kotlinx.coroutines.runBlocking {
                prefsRepo.tmdbDirectEnabled.first() to prefsRepo.tmdbApiKey.first()
            }
            com.euthopiar.core.util.TmdbBridge.configureSource(initial.first, initial.second)
            appScope.launch {
                kotlinx.coroutines.flow.combine(prefsRepo.tmdbDirectEnabled, prefsRepo.tmdbApiKey) { d, k -> d to k }
                    .collect { (d, k) -> com.euthopiar.core.util.TmdbBridge.configureSource(d, k) }
            }
        } catch (_: Exception) {}
        // Offload blocking SharedPreferences, 50MB OkHttp disk cache creation, DNS prefetch,
        // and companion network callback registration off the cold-start UI thread
        appScope.launch {
            try {
                val prefs = getSharedPreferences("euthopiar_session", Context.MODE_PRIVATE)
                val nextIndex = prefs.getInt("launch_session_index", 0) + 1
                prefs.edit().putInt("launch_session_index", nextIndex).apply()
                AppSessionManager.initialize(nextIndex)
            } catch (_: Exception) {}

            try {
                DohDns.initHttpCache(cacheDir)
                DohDns.DEFAULT.prefetch(
                    "thearcreactorguy.github.io",
                    "image.tmdb.org",
                    "euthopiar-vault.sehgalvansh716.workers.dev",
                    "v3.sg.media-imdb.com",
                    "graphql.anilist.co"
                )
            } catch (_: Exception) {}

            try {
                com.euthopiar.core.util.CatalogV2Client.prefetchImdbMappings()
            } catch (_: Exception) {}

            try {
                com.euthopiar.core.p2p.P2pSettingsRepository.initialize(this@EuthopiarApp)
            } catch (_: Exception) {}

            try {
                com.euthopiar.data.tv.TvCompanionManager.getInstance(this@EuthopiarApp)
            } catch (_: Exception) {}

            try {
                com.euthopiar.data.badges.StreamBadgeManager.getInstance(this@EuthopiarApp).warmUp()
            } catch (_: Exception) {}
        }

        // Critical startup path: initialize plugins & restore active provider immediately
        appScope.launch {
            try {
                com.euthopiar.core.js.JsPluginStorage.getInstance(this@EuthopiarApp).initialize()
                com.euthopiar.core.addons.AddonRepository.getInstance(this@EuthopiarApp).initialize()
            } catch (_: Exception) {}

            try {
                val savedProvider = PreferencesRepository.getInstance(this@EuthopiarApp).activeProvider.first()
                if (savedProvider.isNotBlank()) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                }
            } catch (_: Exception) {}

            try {
                PluginRepositoryService.getInstance(this@EuthopiarApp).initializePlugins()
            } catch (_: Exception) {}

            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                val savedProvider = prefsRepo.activeProvider.first()
                if (savedProvider.isNotBlank() && PluginRegistry.Default.getPlugin(savedProvider) != null) {
                    PluginRegistry.Default.setActivePlugin(savedProvider)
                } else {
                    val firstPublic = PluginRepositoryService.getInstance(this@EuthopiarApp)
                        .getInstalledPublicPlugins()
                        .firstOrNull { it.isEnabled }
                    if (firstPublic != null) {
                        PluginRegistry.Default.setActivePlugin(firstPublic.name)
                        prefsRepo.setActiveProvider(firstPublic.name)
                    }
                }
            } catch (_: Exception) {}

            // Non-blocking plugin auto-update check after startup settles
            launch {
                delay(6_000L)
                try {
                    val updated = PluginRepositoryService.getInstance(this@EuthopiarApp)
                        .checkAndAutoUpdatePlugins(installNewFromRepos = false)
                    if (updated > 0) {
                        android.util.Log.i("EuthopiarApp", "Auto-updated $updated provider plugin(s) on launch")
                    }
                } catch (e: Exception) {
                    android.util.Log.w("EuthopiarApp", "Startup plugin auto-update error: ${e.message}")
                }
            }
        }

        // Independent preference observers (P2P policy & Debrid) — never block plugin init
        appScope.launch {
            try {
                val prefsRepo = PreferencesRepository.getInstance(this@EuthopiarApp)
                launch {
                    kotlinx.coroutines.flow.combine(
                        prefsRepo.debridEnabled,
                        prefsRepo.activeDebridProvider,
                        prefsRepo.realDebridApiKey,
                        prefsRepo.allDebridApiKey,
                        prefsRepo.torBoxApiKey
                    ) { enabled, provider, rdKey, adKey, tbKey ->
                        if (!enabled) {
                            com.euthopiar.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                            return@combine
                        }
                        val pType = com.euthopiar.core.debrid.DebridProviderType.fromId(provider)
                        val key = when (pType) {
                            com.euthopiar.core.debrid.DebridProviderType.REAL_DEBRID -> rdKey
                            com.euthopiar.core.debrid.DebridProviderType.ALL_DEBRID -> adKey
                            com.euthopiar.core.debrid.DebridProviderType.TORBOX -> tbKey
                            com.euthopiar.core.debrid.DebridProviderType.NONE -> ""
                        }
                        if (pType != com.euthopiar.core.debrid.DebridProviderType.NONE && key.isNotBlank()) {
                            com.euthopiar.core.debrid.DebridManager.getInstance().setActiveProviders(
                                listOf(com.euthopiar.core.debrid.DebridManager.ActiveDebridProvider(pType, true))
                            )
                        } else {
                            com.euthopiar.core.debrid.DebridManager.getInstance().setActiveProviders(emptyList())
                        }
                    }.collect { }
                }
            } catch (_: Exception) {}
        }

        // Deferred pre-warm for Discover Sakura/Winter botanical atlas after startup completes
        CoroutineScope(Dispatchers.Default).launch {
            delay(2_500L)
            try {
                com.euthopiar.ui.recommender.SeasonalBotanicalAtlas.preloadAsync()
            } catch (_: Exception) {}
        }

        // Deferred smart cache maintenance: runs well after Home catalog & posters finish hydrating
        // so it NEVER competes with startup disk I/O or network fetches.
        appScope.launch {
            delay(20_000L)
            try {
                com.euthopiar.data.cache.AppCacheManager.runAutomaticMaintenance(this@EuthopiarApp)
            } catch (_: Exception) {}
        }
    }

    private val imageHttpClient by lazy {
        DohDns.sharedBaseClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .dispatcher(
                okhttp3.Dispatcher().apply {
                    maxRequests = 64
                    maxRequestsPerHost = 20
                }
            )
            .addInterceptor { chain ->
                val orig = chain.request()
                val req = if (orig.header("User-Agent") == null) {
                    orig.newBuilder()
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                        )
                        .build()
                } else {
                    orig
                }
                try {
                    val response = chain.proceed(req)
                    if (!response.isSuccessful && (response.code == 429 || response.code in 500..599)) {
                        response.close()
                        chain.proceed(req)
                    } else {
                        response
                    }
                } catch (e: java.io.IOException) {
                    if (chain.call().isCanceled()) throw e
                    chain.proceed(req)
                }
            }
            .build()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { imageHttpClient }
                    )
                )
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(com.euthopiar.data.cache.AppCacheManager.getCoilDiskCacheCapBytes(this))
                    .build()
            }
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    allowHardware(true)
                } else {
                    bitmapConfig(Bitmap.Config.ARGB_8888)
                    allowHardware(false)
                }
            }
            .crossfade(220)
            .build()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Coil 3 trims memory proportionally on routine trim events.
        // Only clear the entire bitmap cache under extreme background eviction pressure
        // so browsing between Home, Details, Search, and Library never forces poster reloads.
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            runCatching {
                coil3.SingletonImageLoader.get(this).memoryCache?.clear()
            }
        }
    }
}
