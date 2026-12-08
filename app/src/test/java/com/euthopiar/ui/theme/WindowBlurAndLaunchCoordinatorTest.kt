package com.euthopiar.ui.theme

import com.euthopiar.ui.splash.AppLaunchCoordinator
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowBlurAndLaunchCoordinatorTest {

    @After
    fun tearDown() {
        AppLaunchCoordinator.notifyIgnitionFinished()
    }

    @Test
    fun resolveWindowBlurRadiusPxClearsImmediatelyOnDismiss() {
        assertEquals(0, resolveWindowBlurRadiusPx(enabled = true, dismissing = true, requestedBlurPx = 76, isLiquidGlass = false))
        assertEquals(0, resolveWindowBlurRadiusPx(enabled = true, dismissing = true, requestedBlurPx = 76, isLiquidGlass = true))
        assertEquals(0, resolveWindowBlurRadiusPx(enabled = false, dismissing = false, requestedBlurPx = 76, isLiquidGlass = false))
        assertEquals(0, resolveWindowBlurRadiusPx(enabled = true, dismissing = false, requestedBlurPx = 0, isLiquidGlass = false))
        assertEquals(76, resolveWindowBlurRadiusPx(enabled = true, dismissing = false, requestedBlurPx = 76, isLiquidGlass = false))
        assertEquals(51, resolveWindowBlurRadiusPx(enabled = true, dismissing = false, requestedBlurPx = 76, isLiquidGlass = true))
        assertEquals(32, resolveWindowBlurRadiusPx(enabled = true, dismissing = false, requestedBlurPx = 48, isLiquidGlass = true))
        assertEquals(30, resolveWindowBlurRadiusPx(enabled = true, dismissing = false, requestedBlurPx = 36, isLiquidGlass = true))
    }

    @Test
    fun appLaunchCoordinatorUnblocksRevealWhenWarmRestoreSkipsSplash() {
        AppLaunchCoordinator.reset()
        assertTrue(AppLaunchCoordinator.isIgnitionActive.value)
        assertEquals(0f, AppLaunchCoordinator.homeRevealFraction.floatValue, 0.0001f)

        AppLaunchCoordinator.notifyIgnitionFinished()
        assertFalse(AppLaunchCoordinator.isIgnitionActive.value)
        assertEquals(1f, AppLaunchCoordinator.homeRevealFraction.floatValue, 0.0001f)
    }
}
