package com.euthopiar.ui.player.audiosync

import android.content.Context
import com.euthopiar.ui.player.autosync.SynchronizedObject
import com.euthopiar.ui.player.autosync.synchronized

/** Silero VAD v5 (MIT) weights bundled in assets/. */
internal object SileroVadBundle {
    private const val PATH = "silero_vad_v5_16k.bin"

    @Volatile
    private var cached: SileroVadWeights? = null
    private val lock = SynchronizedObject()

    /** Set once at startup so common code can load the bundled weights. */
    @Volatile var appContext: Context? = null

    /** Tests inject weights here, since they have no application assets. */
    @Volatile internal var weightsOverride: SileroVadWeights? = null

    fun load(): SileroVadWeights {
        weightsOverride?.let { return it }
        val context = checkNotNull(appContext) { "SileroVadBundle.appContext not set" }
        cached?.let { return it }
        return synchronized(lock) {
            cached ?: SileroVadWeights.read(
                context.applicationContext.assets.open(PATH).use { it.readBytes() },
            ).also { cached = it }
        }
    }
}
