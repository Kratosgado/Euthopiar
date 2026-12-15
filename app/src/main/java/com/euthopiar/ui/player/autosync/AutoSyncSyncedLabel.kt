package com.euthopiar.ui.player.autosync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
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


internal enum class AutoSyncState { IN_PROGRESS, SYNCED, NOT_NEEDED, NO_FIT, NO_REFERENCE, FAILED }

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
    class Status(val url: String, val state: AutoSyncState)

    private val _status = MutableStateFlow<Status?>(null)
    val status: StateFlow<Status?> = _status.asStateFlow()

    fun start(subtitleUrl: String): Status =
        Status(subtitleUrl, AutoSyncState.IN_PROGRESS).also { _status.value = it }

    fun mark(subtitleUrl: String, state: AutoSyncState = AutoSyncState.SYNCED) {
        _status.value = Status(subtitleUrl, state)
    }

    fun fail(run: Status?) {
        if (run != null) _status.compareAndSet(run, Status(run.url, AutoSyncState.FAILED))
    }

    fun end(run: Status?) {
        if (run != null) _status.compareAndSet(run, null)
    }

    fun clear() {
        _status.value = null
    }
}

/** "Auto synced" chip for the selected add-on subtitle in the subtitle panel; empty otherwise. */
@Composable
fun AutoSyncedChip(subtitleUrl: String, selected: Boolean) {
    val status by AutoSyncSyncedSubtitle.status.collectAsState()
    val synced = status?.takeIf { it.url == subtitleUrl }?.state == AutoSyncState.SYNCED
    if (!selected || !synced) return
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
        Text("Auto synced", color = contentColor, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
    }
}
