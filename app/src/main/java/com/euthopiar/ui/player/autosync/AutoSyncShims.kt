package com.euthopiar.ui.player.autosync

/** A subtitle cue as used by the sync engines. */
data class SubtitleSyncCue(
    val startTimeMs: Long,
    val endTimeMs: Long = startTimeMs + 5_000L,
    val text: String,
)

/** Subtitle download result; [bodyBytes] is the body before charset decoding. */
data class RawHttpResponse(
    val status: Int,
    val statusText: String,
    val url: String,
    val body: String,
    val headers: Map<String, String>,
    val bodyBytes: ByteArray = body.encodeToByteArray(),
)

/** JVM-only stand-in for kotlinx.atomicfu's lock, so the shared code compiles unchanged. */
internal class SynchronizedObject

internal inline fun <T> synchronized(lock: SynchronizedObject, block: () -> T): T =
    kotlin.synchronized(lock, block)
