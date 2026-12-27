package com.euthopiar.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EuthopiarSegmentedGestureTest {

    // 3x density phone with standard 8dp touchSlop (24px):
    // verticalCancelSlop = min(15.6px, 24px) = 15.6px
    // directionCheckThreshold = 12px
    // horizontalDragSlop = 32.4px
    private val phoneThresholds = SegmentGestureThresholds.from(
        touchSlopPx = 24f,
        density = 3f,
    )

    // 3x density device with higher OEM/accessibility 16dp touchSlop (48px):
    // verticalCancelSlop = min(31.2px, 24px) = 24px (capped at 8dp)
    private val highSlopThresholds = SegmentGestureThresholds.from(
        touchSlopPx = 48f,
        density = 3f,
    )

    @Test
    fun thresholdsCapVerticalCancelAtEightDp() {
        assertEquals(15.6f, phoneThresholds.verticalCancelSlopPx, 0.01f)
        assertEquals(12f, phoneThresholds.directionCheckThresholdPx, 0.01f)
        assertEquals(32.4f, phoneThresholds.horizontalDragSlopPx, 0.01f)

        assertEquals(24f, highSlopThresholds.verticalCancelSlopPx, 0.01f)
        assertEquals(64.8f, highSlopThresholds.horizontalDragSlopPx, 0.01f)
    }

    @Test
    fun verticalScrollCancelsImmediatelyWithoutStealing() {
        val result = classifySegmentGestureMove(
            netDx = 2f,
            netDy = 13f,
            totalHorizontalTravel = 2f,
            totalVerticalTravel = 13f,
            isConsumed = false,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.CANCEL_TO_SCROLL, result)
    }

    @Test
    fun diagonalThumbScrollCancelsBeforeHorizontalDragClaims() {
        // Horizontal moved past normal touchSlop (24px), but vertical exceeded cancel slop (15.6px).
        val result = classifySegmentGestureMove(
            netDx = 36f,
            netDy = 18f,
            totalHorizontalTravel = 36f,
            totalVerticalTravel = 18f,
            isConsumed = false,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.CANCEL_TO_SCROLL, result)

        // Small diagonal scroll under vertical cancel slop still cancels via vertical dominance (> 1.1x dx).
        val earlyDiagonal = classifySegmentGestureMove(
            netDx = 10f,
            netDy = 12f,
            totalHorizontalTravel = 10f,
            totalVerticalTravel = 12f,
            isConsumed = false,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.CANCEL_TO_SCROLL, earlyDiagonal)
    }

    @Test
    fun consumedEventAlwaysCancelsToScroll() {
        val result = classifySegmentGestureMove(
            netDx = 40f,
            netDy = 0f,
            totalHorizontalTravel = 40f,
            totalVerticalTravel = 0f,
            isConsumed = true,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.CANCEL_TO_SCROLL, result)
    }

    @Test
    fun deliberateHorizontalDragStartsOnlyAfterSlopAndDominance() {
        // Just over standard touchSlop (24px) is not enough; needs 1.35x (32.4px).
        val tooShort = classifySegmentGestureMove(
            netDx = 28f,
            netDy = 0f,
            totalHorizontalTravel = 28f,
            totalVerticalTravel = 0f,
            isConsumed = false,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.PENDING, tooShort)

        // Clear horizontal scrub starts drag cleanly.
        val deliberate = classifySegmentGestureMove(
            netDx = 36f,
            netDy = 8f,
            totalHorizontalTravel = 36f,
            totalVerticalTravel = 8f,
            isConsumed = false,
            thresholds = phoneThresholds,
        )
        assertEquals(SegmentGestureAction.START_HORIZONTAL_DRAG, deliberate)

        // High-slop device with 15px vertical wobble and 70px horizontal drag.
        val highSlopDrag = classifySegmentGestureMove(
            netDx = 70f,
            netDy = 15f,
            totalHorizontalTravel = 70f,
            totalVerticalTravel = 15f,
            isConsumed = false,
            thresholds = highSlopThresholds,
        )
        assertEquals(SegmentGestureAction.START_HORIZONTAL_DRAG, highSlopDrag)

        // Overflow horizontalScroll mode suppresses segment drag claim.
        val suppressed = classifySegmentGestureMove(
            netDx = 40f,
            netDy = 0f,
            totalHorizontalTravel = 40f,
            totalVerticalTravel = 0f,
            isConsumed = false,
            thresholds = phoneThresholds,
            allowHorizontalDrag = false,
        )
        assertEquals(SegmentGestureAction.PENDING, suppressed)
    }

    @Test
    fun tapCommitsOnlyForCleanStationaryUnconsumedPress() {
        // Crisp tap with slight thumb wobble commits.
        assertTrue(
            canCommitSegmentTap(
                netDx = 4f,
                netDy = 6f,
                totalHorizontalTravel = 4f,
                totalVerticalTravel = 6f,
                upIsConsumed = false,
                withinBounds = true,
                thresholds = phoneThresholds,
            )
        )

        // Vertical twitch returning near origin is still rejected via cumulative vertical travel.
        assertFalse(
            canCommitSegmentTap(
                netDx = 0f,
                netDy = 1f,
                totalHorizontalTravel = 0f,
                totalVerticalTravel = 17f,
                upIsConsumed = false,
                withinBounds = true,
                thresholds = phoneThresholds,
            )
        )

        // Horizontal overshoot beyond touchSlop rejects tap.
        assertFalse(
            canCommitSegmentTap(
                netDx = 25f,
                netDy = 0f,
                totalHorizontalTravel = 25f,
                totalVerticalTravel = 0f,
                upIsConsumed = false,
                withinBounds = true,
                thresholds = phoneThresholds,
            )
        )

        // Consumed up event or release outside bounds rejects tap.
        assertFalse(
            canCommitSegmentTap(
                netDx = 0f,
                netDy = 0f,
                totalHorizontalTravel = 0f,
                totalVerticalTravel = 0f,
                upIsConsumed = true,
                withinBounds = true,
                thresholds = phoneThresholds,
            )
        )
        assertFalse(
            canCommitSegmentTap(
                netDx = 0f,
                netDy = 0f,
                totalHorizontalTravel = 0f,
                totalVerticalTravel = 0f,
                upIsConsumed = false,
                withinBounds = false,
                thresholds = phoneThresholds,
            )
        )
    }

    @Test
    fun tapSlotResolutionHandlesBoundsAndEdgePadding() {
        val lefts = floatArrayOf(0f, 100f, 200f)
        val widths = floatArrayOf(100f, 100f, 100f)

        assertEquals(0, resolveSegmentTapIndex(10f, lefts, widths, 3, edgePaddingPx = 12f))
        assertEquals(1, resolveSegmentTapIndex(150f, lefts, widths, 3, edgePaddingPx = 12f))
        assertEquals(2, resolveSegmentTapIndex(299f, lefts, widths, 3, edgePaddingPx = 12f))
        // Track inset padding maps to edge slot.
        assertEquals(0, resolveSegmentTapIndex(-8f, lefts, widths, 3, edgePaddingPx = 12f))
        assertEquals(2, resolveSegmentTapIndex(310f, lefts, widths, 3, edgePaddingPx = 12f))
        // Empty trailing track space past edge padding does not select anything.
        assertEquals(-1, resolveSegmentTapIndex(340f, lefts, widths, 3, edgePaddingPx = 12f))
        // Pre-layout zero-width slots never falsely select index 0.
        assertEquals(-1, resolveSegmentTapIndex(0f, floatArrayOf(0f, 0f), floatArrayOf(0f, 0f), 2, edgePaddingPx = 12f))
    }

    @Test
    fun allocateBoundedSegmentWidthsExpandsAndShrinksWithoutOverflow() {
        // Expands evenly with remainder to earlier slots.
        val expanded = allocateBoundedSegmentWidths(intArrayOf(60, 100, 140), maxWidth = 362)
        assertEquals(362, expanded.sum())
        assertEquals(81, expanded[0])
        assertEquals(121, expanded[1])
        assertEquals(160, expanded[2])

        // Exact fit returns unchanged widths.
        val exact = allocateBoundedSegmentWidths(intArrayOf(60, 100, 140), maxWidth = 300)
        assertEquals(300, exact.sum())
        assertEquals(60, exact[0])
        assertEquals(100, exact[1])
        assertEquals(140, exact[2])

        // Overflowing natural widths shrink proportionally to exactly maxWidth (zero overflow).
        val shrunk = allocateBoundedSegmentWidths(intArrayOf(100, 200, 300), maxWidth = 299)
        assertEquals(299, shrunk.sum())
        assertEquals(50, shrunk[0])
        assertEquals(100, shrunk[1])
        assertEquals(149, shrunk[2])

        // Tiny maxWidth never goes negative or exceeds maxWidth.
        val tiny = allocateBoundedSegmentWidths(intArrayOf(100, 100, 100), maxWidth = 2)
        assertEquals(2, tiny.sum())
        assertTrue(tiny.all { it >= 0 })
    }
}
