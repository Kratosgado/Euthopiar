package com.euthopiar.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionResumeGuardAndDurationFixesTest {

    private val fortyMinutesMs = 40 * 60_000L
    private val fortyFiveMinutesMs = 45 * 60_000L

    @Test
    fun onUserSeekRequestedInvokesClearCallbackAndIgnoresStaleSeekClampedUntilCommit() {
        val guard = SessionResumeGuard()
        guard.beginSession(
            savedPositionMs = 20 * 60_000L,
            savedDurationMs = fortyFiveMinutesMs,
            metadataDurationMs = fortyFiveMinutesMs
        )
        // Land initial resume
        guard.onPlaybackPositionObserved(
            actualPositionMs = 20 * 60_000L,
            actualDurationMs = fortyFiveMinutesMs,
            isPlaying = true,
            deltaWallMs = 500L,
            hasPassedReadySettle = false
        )
        assertEquals(ResumeGuardPhase.LANDED, guard.phase)

        // Stale SeekClamped while LANDED must be ignored
        guard.onSeekClampedByEngine(actualPositionMs = 5_000L, actualDurationMs = fortyFiveMinutesMs)
        assertEquals(ResumeGuardPhase.LANDED, guard.phase)

        var clearInvoked = false
        guard.onUserSeekRequested(targetMs = 30 * 60_000L) {
            clearInvoked = true
        }
        assertTrue(clearInvoked)
        assertEquals(ResumeGuardPhase.SEEKING_USER, guard.phase)
        assertTrue(guard.awaitingSeekCommit)

        // Stale SeekClamped before seek commits must NOT block the new user seek
        guard.onSeekClampedByEngine(actualPositionMs = 5_000L, actualDurationMs = fortyFiveMinutesMs)
        assertEquals(ResumeGuardPhase.SEEKING_USER, guard.phase)

        // After commit, a real clamp back to 0:05 blocks as unseekable
        guard.onSeekCommitted()
        assertFalse(guard.awaitingSeekCommit)
        guard.onSeekClampedByEngine(actualPositionMs = 5_000L, actualDurationMs = fortyFiveMinutesMs)
        assertEquals(ResumeGuardPhase.BLOCKED_UNSEEKABLE, guard.phase)
    }

    @Test
    fun onSeekClampedByEngineUsesMaxOfActualAndExpectedDurationForTolerance() {
        val guard = SessionResumeGuard()
        // expectedDurationMs = 0L (metadata not yet loaded)
        guard.beginSession(
            savedPositionMs = 0L,
            savedDurationMs = 0L,
            metadataDurationMs = 0L
        )
        guard.onUserSeekRequested(targetMs = 20 * 60_000L)
        guard.onSeekCommitted()

        // 45s undershoot on a 40m video is within 3% tolerance (60s cap) when actualDurationMs is supplied
        guard.onSeekClampedByEngine(
            actualPositionMs = 20 * 60_000L - 45_000L,
            actualDurationMs = fortyMinutesMs
        )
        assertEquals(ResumeGuardPhase.SEEKING_USER, guard.phase)

        // True clamp far behind target (e.g. 5s) still transitions to BLOCKED_UNSEEKABLE
        guard.onSeekClampedByEngine(
            actualPositionMs = 5_000L,
            actualDurationMs = fortyMinutesMs
        )
        assertEquals(ResumeGuardPhase.BLOCKED_UNSEEKABLE, guard.phase)
    }

    @Test
    fun advanceReadySettleGatesPreSeekReadyAndBufferingForSlowMkvUserSeeks() {
        val guard = SessionResumeGuard()
        guard.beginSession(
            savedPositionMs = 0L,
            savedDurationMs = fortyFiveMinutesMs,
            metadataDurationMs = fortyFiveMinutesMs
        )
        guard.onUserSeekRequested(targetMs = 15 * 60_000L)

        // Pre-seek STATE_READY ticks during commit grace must not flip SEEKING_USER -> BLOCKED_UNSEEKABLE
        assertFalse(guard.advanceReadySettle(deltaWallMs = 1_000L, isBuffering = false, isRemoteProgressive = true))
        assertFalse(guard.advanceReadySettle(deltaWallMs = 1_500L, isBuffering = false, isRemoteProgressive = true))
        assertTrue(guard.awaitingSeekCommit)
        assertEquals(0L, guard.readySettleElapsedMs)

        // Transitioning into buffering marks commit and resets timers
        assertFalse(guard.advanceReadySettle(deltaWallMs = 2_000L, isBuffering = true, isRemoteProgressive = true))
        assertFalse(guard.awaitingSeekCommit)
        assertEquals(0L, guard.readySettleElapsedMs)

        // Remote progressive user seek waits full 10s after STATE_READY resumes
        assertFalse(guard.advanceReadySettle(deltaWallMs = 5_000L, isBuffering = false, isRemoteProgressive = true))
        assertFalse(guard.advanceReadySettle(deltaWallMs = 4_999L, isBuffering = false, isRemoteProgressive = true))
        assertTrue(guard.advanceReadySettle(deltaWallMs = 1L, isBuffering = false, isRemoteProgressive = true))

        // Standard (non-remote-progressive) user seek uses 6s threshold
        guard.onUserSeekRequested(targetMs = 20 * 60_000L)
        guard.onSeekCommitted()
        assertFalse(guard.advanceReadySettle(deltaWallMs = 5_999L, isBuffering = false, isRemoteProgressive = false))
        assertTrue(guard.advanceReadySettle(deltaWallMs = 1L, isBuffering = false, isRemoteProgressive = false))

        // Cold resume preserves fast 2.5s settle detection
        guard.beginSession(
            savedPositionMs = 25 * 60_000L,
            savedDurationMs = fortyFiveMinutesMs,
            metadataDurationMs = fortyFiveMinutesMs
        )
        assertFalse(guard.advanceReadySettle(deltaWallMs = 2_499L, isBuffering = false, isRemoteProgressive = true))
        assertTrue(guard.advanceReadySettle(deltaWallMs = 1L, isBuffering = false, isRemoteProgressive = true))
    }

    @Test
    fun streamDurationGuardCatchesSubSecondHeadersAndZeroDurationOnlyWhenFeatureLengthExpected() {
        // Unknown or short expected durations (<= 3m) must not blacklist legit short clips/OVAs/recaps
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(1L, 0L, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(500L, 0L, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(999L, 0L, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(95_000L, 0L, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(95_000L, 2 * 60_000L, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(0L, 0L, isLiveOrOffline = false, isEnded = true))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(-1L, 0L, isLiveOrOffline = false, isEnded = true))

        // When feature/episode length (> 3m) is expected, <= 95s and 0ms/negative on STATE_ENDED are flagged
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(1L, fortyFiveMinutesMs, isLiveOrOffline = false))
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(500L, fortyFiveMinutesMs, isLiveOrOffline = false))
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(999L, fortyFiveMinutesMs, isLiveOrOffline = false))
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(95_000L, fortyFiveMinutesMs, isLiveOrOffline = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(95_001L, 0L, isLiveOrOffline = false))

        // Unknown/zero duration is tolerated before STATE_ENDED, flagged on STATE_ENDED when expected > 3m
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(0L, fortyFiveMinutesMs, isLiveOrOffline = false, isEnded = false))
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(0L, fortyFiveMinutesMs, isLiveOrOffline = false, isEnded = true))
        assertTrue(StreamDurationGuard.isSuspiciouslyShortDuration(-1L, fortyFiveMinutesMs, isLiveOrOffline = false, isEnded = true))

        // Live/offline streams are never flagged
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(500L, fortyFiveMinutesMs, isLiveOrOffline = true, isEnded = false))
        assertFalse(StreamDurationGuard.isSuspiciouslyShortDuration(0L, fortyFiveMinutesMs, isLiveOrOffline = true, isEnded = true))
    }

    @Test
    fun lateExpectedDurationUpdateReclassifiesMidSessionBogusClipAndRespectsLiveFlag() {
        val guard = SessionResumeGuard()
        guard.beginSession(
            savedPositionMs = 0L,
            savedDurationMs = 0L,
            metadataDurationMs = 0L
        )
        // 150s clip initially passes when expected duration is unknown
        val initialClass = guard.classifyActiveDuration(actualDurationMs = 150_000L, isLiveOrOffline = false)
        assertEquals(ClipDurationClass.NORMAL, initialClass)

        // TV episode metadata arrives late with 45m runtime -> re-classified as BOGUS_SHORT
        val updatedClass = guard.updateExpectedDurationAndReclassify(metadataDurationMs = fortyFiveMinutesMs)
        assertEquals(ClipDurationClass.BOGUS_SHORT, updatedClass)
        assertEquals(ResumeGuardPhase.BLOCKED_BOGUS_SHORT, guard.phase)
        assertFalse(guard.canPersistProgress(100_000L))

        // Live/offline stream stays NORMAL when metadata arrives late
        val liveGuard = SessionResumeGuard()
        liveGuard.beginSession(savedPositionMs = 0L, savedDurationMs = 0L, metadataDurationMs = 0L)
        assertEquals(ClipDurationClass.NORMAL, liveGuard.classifyActiveDuration(150_000L, isLiveOrOffline = true))
        assertEquals(ClipDurationClass.NORMAL, liveGuard.updateExpectedDurationAndReclassify(fortyFiveMinutesMs))
        assertEquals(ResumeGuardPhase.LANDED, liveGuard.phase)
    }

    @Test
    fun classifyOnEndedFlagsCorruptZeroDurationAsBogusShortAndPreservesColdResumeInvariants() {
        val guard = SessionResumeGuard()
        guard.beginSession(
            savedPositionMs = 20 * 60_000L,
            savedDurationMs = fortyFiveMinutesMs,
            metadataDurationMs = fortyFiveMinutesMs
        )
        val endedClass = guard.classifyOnEnded(actualDurationMs = 0L, isLiveOrOffline = false)
        assertEquals(ClipDurationClass.BOGUS_SHORT, endedClass)
        assertEquals(ResumeGuardPhase.BLOCKED_BOGUS_SHORT, guard.phase)
        assertEquals(20 * 60_000L, guard.canonicalProgressMs)
        assertFalse(guard.canPersistProgress(5_000L))
        assertFalse(guard.canTriggerUpNextOrAutoAdvance())
    }
}
