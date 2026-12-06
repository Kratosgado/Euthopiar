package com.euthopiar.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemRemovalMotionTest {

    @Test
    fun `tokens satisfy ultra-calm optical and non-overshoot bounds`() {
        assertEquals(60L, QuietRecedeMotionTokens.DialogHandoffMs)
        assertEquals(260, QuietRecedeMotionTokens.ExitDurationMs)
        assertTrue(QuietRecedeMotionTokens.ReflowCommitOffsetMs < QuietRecedeMotionTokens.ExitDurationMs)
        assertTrue(QuietRecedeMotionTokens.MaxOpticalBlurDp in 4f..7f)
        assertTrue(QuietRecedeMotionTokens.RecedeScale in 0.90f..0.98f)
        assertTrue(QuietRecedeMotionTokens.CalmLuma in 0.70f..0.85f)
        assertTrue(QuietRecedeMotionTokens.CalmSaturation in 0.70f..0.88f)
        assertTrue(QuietRecedeMotionTokens.RowPlacementSpring.dampingRatio >= 0.94f)
        assertTrue(QuietRecedeMotionTokens.GridPlacementSpring.dampingRatio >= 0.94f)
        assertEquals(1.0f, QuietRecedeMotionTokens.ShelfCollapseSpring.dampingRatio, 0.0001f)
        assertEquals(1.0f, QuietRecedeMotionTokens.ShelfExpandSpring.dampingRatio, 0.0001f)
    }

    @Test
    fun `computeBatchExitStaggers handles empty single visible and offscreen targets within budget`() {
        assertTrue(computeBatchExitStaggers(emptySet(), listOf("a", "b")).isEmpty())

        val single = computeBatchExitStaggers(setOf("b"), listOf("a", "b", "c"))
        assertEquals(mapOf("b" to 0L), single)

        val threeVisible = computeBatchExitStaggers(
            targetIds = setOf("c", "a", "b", "offscreen"),
            visibleIdsInOrder = listOf("a", "x", "b", "c")
        )
        assertEquals(0L, threeVisible["a"])
        assertEquals(18L, threeVisible["b"])
        assertEquals(36L, threeVisible["c"])
        assertEquals(0L, threeVisible["offscreen"])
        assertEquals(36L, maxVisibleExitStaggerMs(threeVisible))

        val tenVisible = (1..10).map { "id_$it" }
        val capped = computeBatchExitStaggers(tenVisible.toSet(), tenVisible)
        assertTrue(maxVisibleExitStaggerMs(capped) <= QuietRecedeMotionTokens.BatchMaxStaggerBudgetMs)
        for (idx in 1 until tenVisible.size) {
            assertTrue((capped[tenVisible[idx]] ?: 0L) >= (capped[tenVisible[idx - 1]] ?: 0L))
        }
    }

    @Test
    fun `computeClearAllExitStaggers sweeps visible cards and leaves offscreen un-staggered`() {
        val allIds = listOf("1", "2", "3", "4", "5", "6")
        val visible = listOf("1", "2", "3")
        val staggers = computeClearAllExitStaggers(allIds, visible)

        assertEquals(0L, staggers["1"])
        assertEquals(32L, staggers["2"])
        assertEquals(64L, staggers["3"])
        assertEquals(0L, staggers["4"])
        assertEquals(0L, staggers["5"])
        assertEquals(0L, staggers["6"])
    }

    @Test
    fun `evaluateQuietRecedeExit releases hairline pill and metadata before artwork finishes receding`() {
        val start = evaluateQuietRecedeExit(0f)
        assertFalse(start.isActive)
        assertEquals(QuietRecedeFrame.Idle, start)

        val hairlineReleased = evaluateQuietRecedeExit(QuietRecedeMotionTokens.HairlineEndFraction)
        assertEquals(0f, hairlineReleased.hairlineAlpha, 0.001f)
        assertTrue(hairlineReleased.artworkAlpha > 0.5f)
        assertTrue(hairlineReleased.artworkScale > QuietRecedeMotionTokens.RecedeScale)

        val badgeReleased = evaluateQuietRecedeExit(QuietRecedeMotionTokens.BadgeEndFraction)
        assertEquals(0f, badgeReleased.badgeAlpha, 0.001f)
        assertTrue(badgeReleased.artworkAlpha > 0.35f)

        val metadataReleased = evaluateQuietRecedeExit(QuietRecedeMotionTokens.MetadataEndFraction)
        assertEquals(0f, metadataReleased.metadataAlpha, 0.001f)
        assertEquals(QuietRecedeMotionTokens.MetadataDriftDp, metadataReleased.metadataOffsetYDpx, 0.001f)
        assertTrue(metadataReleased.artworkAlpha > 0.25f)

        val end = evaluateQuietRecedeExit(1f)
        assertEquals(QuietRecedeMotionTokens.RecedeScale, end.artworkScale, 0.001f)
        assertEquals(0f, end.artworkAlpha, 0.001f)
        assertEquals(QuietRecedeMotionTokens.MaxOpticalBlurDp, end.artworkBlurDp, 0.001f)
        assertEquals(1f, end.calmFraction, 0.001f)
    }

    @Test
    fun `evaluateQuietRecedeRestore holds artwork for neighbor open headstart and never overshoots scale`() {
        val initial = evaluateQuietRecedeRestore(0f)
        assertTrue(initial.isActive)
        assertEquals(0f, initial.artworkAlpha, 0.001f)
        assertEquals(QuietRecedeMotionTokens.RestoreStartScale, initial.artworkScale, 0.001f)
        assertEquals(QuietRecedeMotionTokens.MaxOpticalBlurDp, initial.artworkBlurDp, 0.001f)

        val holdBoundary = evaluateQuietRecedeRestore(QuietRecedeMotionTokens.RestoreHoldFraction)
        assertEquals(0f, holdBoundary.artworkAlpha, 0.001f)
        assertEquals(QuietRecedeMotionTokens.RestoreStartScale, holdBoundary.artworkScale, 0.001f)

        for (step in 0..100) {
            val frame = evaluateQuietRecedeRestore(step / 100f)
            assertTrue("Scale exceeded 1.0f at step $step", frame.artworkScale <= 1.0001f)
            assertTrue(frame.artworkBlurDp in 0f..QuietRecedeMotionTokens.MaxOpticalBlurDp)
        }

        val completed = evaluateQuietRecedeRestore(1f)
        assertFalse(completed.isActive)
        assertEquals(QuietRecedeFrame.Idle, completed)
    }

    @Test
    fun `reduceMotion disables scale blur calm and translation while keeping clean opacity fade`() {
        for (step in 1 until 100) {
            val exitFrame = evaluateQuietRecedeExit(step / 100f, reduceMotion = true)
            assertEquals(1f, exitFrame.artworkScale, 0.0001f)
            assertEquals(0f, exitFrame.artworkBlurDp, 0.0001f)
            assertEquals(0f, exitFrame.calmFraction, 0.0001f)
            assertEquals(0f, exitFrame.metadataOffsetYDpx, 0.0001f)
            assertEquals(exitFrame.artworkAlpha, exitFrame.hairlineAlpha, 0.0001f)
            assertEquals(exitFrame.artworkAlpha, exitFrame.metadataAlpha, 0.0001f)

            val restoreFrame = evaluateQuietRecedeRestore(step / 100f, reduceMotion = true)
            assertEquals(1f, restoreFrame.artworkScale, 0.0001f)
            assertEquals(0f, restoreFrame.artworkBlurDp, 0.0001f)
            assertEquals(0f, restoreFrame.calmFraction, 0.0001f)
            assertEquals(0f, restoreFrame.metadataOffsetYDpx, 0.0001f)
            assertEquals(restoreFrame.artworkAlpha, restoreFrame.hairlineAlpha, 0.0001f)
        }
    }
}
