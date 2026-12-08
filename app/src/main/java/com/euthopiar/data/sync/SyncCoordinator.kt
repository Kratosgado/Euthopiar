package com.euthopiar.data.sync

import kotlinx.coroutines.sync.Mutex

/**
 * Shared coordination primitives for the third-party trackers (Trakt.tv / Simkl).
 *
 * Lock ordering (strict 2-level DAG, deadlock-free):
 *   engine-private syncMutex -> SyncCoordinator.dataMutex
 *
 * Never call another engine's suspending sync entry point while holding [dataMutex];
 * schedule async follow-up syncs only after releasing [dataMutex].
 */
object SyncCoordinator {
    val dataMutex = Mutex()
}
