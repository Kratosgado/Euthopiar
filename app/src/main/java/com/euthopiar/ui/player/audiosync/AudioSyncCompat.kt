package com.euthopiar.ui.player.audiosync

import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlin.time.TimeSource

internal fun Double.toFixed(digits: Int): String {
    if (isNaN() || isInfinite()) return toString()
    var scale = 1L
    repeat(digits) { scale *= 10L }
    val scaled = round(this * scale).toLong()
    val magnitude = abs(scaled)
    val whole = magnitude / scale
    val sign = if (scaled < 0) "-" else ""
    if (digits <= 0) return "$sign$whole"
    val fraction = (magnitude % scale).toString().padStart(digits, '0')
    return "$sign$whole.$fraction"
}

internal fun LongArray.binarySearchCompat(key: Long): Int {
    var low = 0
    var high = size - 1
    while (low <= high) {
        val mid = (low + high) ushr 1
        val value = this[mid]
        when {
            value < key -> low = mid + 1
            value > key -> high = mid - 1
            else -> return mid
        }
    }
    return -(low + 1)
}

private val monotonicOrigin = TimeSource.Monotonic.markNow()

internal fun audioSyncNanoTime(): Long = monotonicOrigin.elapsedNow().inWholeNanoseconds




private val audioSyncLanguageNames: Map<String, String> by lazy {
    Locale.getISOLanguages().associateBy(
        { Locale(it).getDisplayLanguage(Locale.ENGLISH).lowercase() },
        { runCatching { Locale(it).isO3Language }.getOrDefault(it) },
    )
}

internal fun startAudioSyncThread(name: String, body: () -> Unit) {
    Thread(body, name).apply {
        isDaemon = true
        priority = Thread.MIN_PRIORITY
        start()
    }
}

internal fun audioSyncIso3Language(value: String, code: String): String? {
    if (code.length == 2 || code.length == 3) {
        val iso3 = runCatching { Locale(code).isO3Language }.getOrNull()
        if (!iso3.isNullOrEmpty()) return iso3
    }
    val name = value.substringBefore('(').trim()
    return audioSyncLanguageNames[name]
        ?: audioSyncLanguageNames.entries.firstOrNull { it.key.length >= 4 && name.startsWith(it.key) }?.value
}
