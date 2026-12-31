package com.euthopiar.ui.player.autosync

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal enum class AutoSyncState { IN_PROGRESS, SYNCED, PARTIAL, NOT_NEEDED, NO_FIT, NO_REFERENCE, FAILED, DISABLED }

internal enum class AutoSyncVia { EMBEDDED, AUDIO }

internal data class AutoSyncSegment(val fromMediaMs: Long, val scale: Double, val shiftMs: Double)

internal data class AutoSyncDetails(
    val url: String,
    val via: AutoSyncVia,
    val segments: List<AutoSyncSegment>,
    val applied: Boolean = true,
    val coveragePercent: Int? = null,
) {
    fun offsetMsAt(positionMs: Long): Long {
        val segment = segments.lastOrNull { it.fromMediaMs <= positionMs } ?: segments.first()
        val subtitleMs = (positionMs - segment.shiftMs) / segment.scale
        return (positionMs - subtitleMs).roundToLong()
    }

    fun scaleAt(positionMs: Long): Double =
        (segments.lastOrNull { it.fromMediaMs <= positionMs } ?: segments.first()).scale
}

internal fun AutoSyncTimelineRetimeResult.toAutoSyncDetails(url: String, applied: Boolean) = AutoSyncDetails(
    url = url,
    via = AutoSyncVia.EMBEDDED,
    segments = buildList {
        add(AutoSyncSegment(fromMediaMs = 0L, scale = alignmentScale, shiftMs = alignmentInterceptMs))
        for (edit in edits) {
            val totalShift = alignmentInterceptMs + edit.shiftMs
            val mediaMs = (edit.startMs.toDouble() * alignmentScale + totalShift)
                .roundToLong()
                .coerceAtLeast(0L)
            add(AutoSyncSegment(fromMediaMs = mediaMs, scale = alignmentScale, shiftMs = totalShift))
        }
    },
    applied = applied,
    coveragePercent = (targetCoverage * 100).roundToInt().coerceIn(0, 100),
)

internal fun AutoSyncFinalStatus.toAutoSyncState(): AutoSyncState =
    when (this) {
        AutoSyncFinalStatus.SYNCED -> AutoSyncState.SYNCED
        AutoSyncFinalStatus.PARTIAL -> AutoSyncState.PARTIAL
        AutoSyncFinalStatus.NOT_NEEDED -> AutoSyncState.NOT_NEEDED
        AutoSyncFinalStatus.NO_FIT -> AutoSyncState.NO_FIT
        AutoSyncFinalStatus.NO_REFERENCE -> AutoSyncState.NO_REFERENCE
        AutoSyncFinalStatus.FAILED -> AutoSyncState.FAILED
    }

internal fun AutoSyncAnalysisOutcome?.toFailureState(): AutoSyncState =
    when (this) {
        AutoSyncAnalysisOutcome.NO_FIT -> AutoSyncState.NO_FIT
        AutoSyncAnalysisOutcome.NO_SUBTITLE_TRACKS,
        AutoSyncAnalysisOutcome.NO_USABLE_REFERENCE,
        -> AutoSyncState.NO_REFERENCE
        AutoSyncAnalysisOutcome.SUBTITLE_UNAVAILABLE,
        AutoSyncAnalysisOutcome.INCONCLUSIVE,
        null,
        -> AutoSyncState.FAILED
    }

/**
 * Where AutoSync, or the audio sync after it, stands with the add-on subtitle it last handled.
 * Cleared whenever the sidecar starts or stops a subtitle, since that renders the original timing again.
 */
internal object AutoSyncSyncedSubtitle {
    class Status(val url: String, val state: AutoSyncState, val via: AutoSyncVia = AutoSyncVia.EMBEDDED)

    private val _status = MutableStateFlow<Status?>(null)
    val status: StateFlow<Status?> = _status.asStateFlow()

    private val _embeddedSyncedUrls = MutableStateFlow<Set<String>>(emptySet())
    val embeddedSyncedUrls: StateFlow<Set<String>> = _embeddedSyncedUrls.asStateFlow()

    private val _details = MutableStateFlow<AutoSyncDetails?>(null)
    val details: StateFlow<AutoSyncDetails?> = _details.asStateFlow()

    fun publish(details: AutoSyncDetails?) {
        _details.value = details
    }

    fun start(subtitleUrl: String, via: AutoSyncVia = AutoSyncVia.EMBEDDED): Status {
        _details.value = null
        return Status(subtitleUrl, AutoSyncState.IN_PROGRESS, via).also { _status.value = it }
    }

    fun mark(
        subtitleUrl: String,
        state: AutoSyncState = AutoSyncState.SYNCED,
        via: AutoSyncVia = AutoSyncVia.EMBEDDED,
    ): Status {
        val next = Status(subtitleUrl, state, via)
        _status.value = next
        if (
            via == AutoSyncVia.EMBEDDED &&
            (state == AutoSyncState.SYNCED || state == AutoSyncState.PARTIAL || state == AutoSyncState.NOT_NEEDED)
        ) {
            _embeddedSyncedUrls.value = _embeddedSyncedUrls.value + subtitleUrl
        }
        return next
    }

    fun fail(run: Status?) {
        if (run != null) _status.compareAndSet(run, Status(run.url, AutoSyncState.FAILED, run.via))
    }

    fun end(run: Status?) {
        if (run != null) _status.compareAndSet(run, null)
    }

    fun clear() {
        _status.value = null
        _details.value = null
    }
}

/** "Auto synced" chip for the selected add-on subtitle in the subtitle panel; empty otherwise. */
@Composable
fun AutoSyncedChip(subtitleUrl: String, selected: Boolean) {
    val status by AutoSyncSyncedSubtitle.status.collectAsState()
    val label = when (status?.takeIf { it.url == subtitleUrl }?.state) {
        AutoSyncState.SYNCED -> "Auto synced"
        AutoSyncState.PARTIAL -> "Partly synced"
        else -> null
    }
    if (!selected || label == null) return
    val contentColor = Color.White.copy(alpha = 0.9f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Sync, contentDescription = null, tint = contentColor, modifier = Modifier.size(12.dp))
        Text(label, color = contentColor, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
}
