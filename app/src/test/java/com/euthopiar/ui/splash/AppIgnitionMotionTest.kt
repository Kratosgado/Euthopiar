package com.euthopiar.ui.splash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIgnitionMotionTest {

    @Test
    fun `tokens enforce calm pacing, silver ray and flute dominance, and dark-room luminance limits`() {
        assertTrue(AppIgnitionTokens.AwakenFloorMs in 500L..900L)
        assertTrue(AppIgnitionTokens.NonHomeHoldFloorMs >= 440L)
        assertTrue(AppIgnitionTokens.PortalZoomDurationMs in 320..520)
        assertTrue(AppIgnitionTokens.PortalHeaderRevealMs in 60L..120L)
        assertTrue(AppIgnitionTokens.SlowNetworkIndicatorDelayMs >= 2000L)
        assertTrue(AppIgnitionTokens.HomeRevealInitialScale in 0.95f..0.985f)
        assertTrue(AppIgnitionTokens.MaxPortalZoomScale >= 15f)
        assertTrue(AppIgnitionTokens.FlutePeakAlpha <= 0.25f)
        assertTrue(AppIgnitionTokens.FluteSettledAlpha < AppIgnitionTokens.FlutePeakAlpha)
        assertTrue(AppIgnitionTokens.RayPeakAlpha <= 0.25f)
        assertTrue(AppIgnitionTokens.RaySettledAlpha < AppIgnitionTokens.RayPeakAlpha)

        val bars = AppIgnitionTokens.FlutedBars
        assertTrue(bars.size >= 9)
        assertTrue(bars.any { kotlin.math.abs(it.centerFraction - 0.50f) < 0.001f })
        assertTrue("Expected majority pure silver flutes", bars.count { it.tintKind == FluteTintKind.SILVER_PURE } > bars.size / 2)
        assertTrue(bars.any { it.tintKind == FluteTintKind.SILVER_SAPPHIRE })
        assertTrue(bars.any { it.tintKind == FluteTintKind.SILVER_CRIMSON })

        val rays = AppIgnitionTokens.VolumetricRays
        assertTrue(rays.size >= 5)
        assertTrue(rays.any { it.tintKind == FluteTintKind.SILVER_PURE })
        assertTrue(rays.any { it.tintKind == FluteTintKind.SILVER_SAPPHIRE })
        assertTrue(rays.any { it.tintKind == FluteTintKind.SILVER_CRIMSON })
    }

    @Test
    fun `evaluatePortalZoomScale starts at unity and expands cleanly without overshoot`() {
        assertEquals(1f, evaluatePortalZoomScale(0f), 0.0001f)
        var prev = 1f
        for (step in 1..100) {
            val scale = evaluatePortalZoomScale(step / 100f)
            assertTrue("Scale must not overshoot MaxPortalZoomScale", scale <= AppIgnitionTokens.MaxPortalZoomScale + 0.001f)
            assertTrue("Scale must be monotonic non-decreasing", scale >= prev - 0.0001f)
            prev = scale
        }
        assertEquals(AppIgnitionTokens.MaxPortalZoomScale, evaluatePortalZoomScale(1f), 0.001f)
    }

    @Test
    fun `evaluatePortalZoomVelocity peaks mid-flight for smooth directional blur`() {
        assertEquals(0f, evaluatePortalZoomVelocity(0f), 0.0001f)
        assertEquals(0f, evaluatePortalZoomVelocity(1f), 0.0001f)
        var maxV = 0f
        for (step in 1 until 100) {
            val v = evaluatePortalZoomVelocity(step / 100f)
            assertTrue(v in 0f..1f)
            if (v > maxV) maxV = v
        }
        assertTrue("Mid-flight zoom velocity should drive non-zero blur", maxV > 0.25f)
    }

    @Test
    fun `evaluatePortalHoleCoverage opens cleanly from closed black to transparent iris`() {
        assertEquals(0f, evaluatePortalHoleCoverage(0f), 0.0001f)
        assertEquals(1f, evaluatePortalHoleCoverage(0.32f), 0.001f)
        assertEquals(1f, evaluatePortalHoleCoverage(1f), 0.001f)

        var prev = 0f
        for (step in 1..100) {
            val cov = evaluatePortalHoleCoverage(step / 100f)
            assertTrue(cov in prev..1.0001f)
            prev = cov
        }
    }

    @Test
    fun `evaluateFluteEnvelope and ray curves remain calm during hold and exit cleanly`() {
        assertEquals(0f, evaluateFluteEnvelope(0f, 0f), 0.0001f)
        assertEquals(0f, evaluateRayEnvelope(0f, 0f), 0.0001f)
        for (step in 0..100) {
            assertTrue(evaluateFluteEnvelope(step / 100f, 0f) <= AppIgnitionTokens.FlutePeakAlpha + 0.0001f)
            assertTrue(evaluateRayEnvelope(step / 100f, 0f) <= AppIgnitionTokens.RayPeakAlpha + 0.0001f)
        }
        assertEquals(AppIgnitionTokens.FluteSettledAlpha, evaluateFluteEnvelope(1f, 0f), 0.001f)
        assertEquals(AppIgnitionTokens.RaySettledAlpha, evaluateRayEnvelope(1f, 0f), 0.001f)
        assertEquals(0f, evaluateFluteEnvelope(1f, 0.45f), 0.0001f)
        assertEquals(0f, evaluateRayEnvelope(1f, 0.45f), 0.0001f)

        val centerRay = evaluateRayFieldAt(0.56f, 0.4f)
        assertTrue("Center vertical ribs should sample crossing caustic light rays", centerRay > 0.1f)
        assertTrue(centerRay <= 1f)
    }

    @Test
    fun `computeTargetPortalZoomScale covers tall viewport corners safely`() {
        val phoneZoom = computeTargetPortalZoomScale(1080f, 2400f, 32f)
        assertTrue("Must exceed corner clearance for O aperture", phoneZoom >= AppIgnitionTokens.MaxPortalZoomScale)
        assertTrue(phoneZoom * 32f > 1320f)
    }

    @Test
    fun `computeHomeRevealProgress waits for initial portal opening then settles at unity`() {
        assertEquals(0f, computeHomeRevealProgress(0.05f), 0.0001f)
        assertTrue(computeHomeRevealProgress(0.35f) > 0.25f)
        assertEquals(1f, computeHomeRevealProgress(1f), 0.0001f)

        var prev = 0f
        for (step in 7..100) {
            val p = computeHomeRevealProgress(step / 100f)
            assertTrue(p in prev..1.0001f)
            prev = p
        }
    }

    @Test
    fun `AppLaunchCoordinator snapshot reveal fractions stay synchronized without stale state`() {
        AppLaunchCoordinator.reset()
        assertTrue(AppLaunchCoordinator.isIgnitionActive.value)
        assertFalse(AppLaunchCoordinator.isHeaderRevealReady.value)
        assertEquals(0f, AppLaunchCoordinator.homeRevealProgress.value, 0.0001f)
        assertEquals(0f, AppLaunchCoordinator.homeRevealFraction.floatValue, 0.0001f)
        assertEquals(0f, AppLaunchCoordinator.headerRevealFraction.floatValue, 0.0001f)

        AppLaunchCoordinator.updateHomeRevealProgress(0.55f)
        assertEquals(0.55f, AppLaunchCoordinator.homeRevealProgress.value, 0.0001f)
        assertEquals(0.55f, AppLaunchCoordinator.homeRevealFraction.floatValue, 0.0001f)

        AppLaunchCoordinator.notifyHeaderRevealReady()
        assertTrue(AppLaunchCoordinator.isHeaderRevealReady.value)
        assertEquals(1f, AppLaunchCoordinator.headerRevealFraction.floatValue, 0.0001f)

        AppLaunchCoordinator.notifyIgnitionFinished()
        assertFalse(AppLaunchCoordinator.isIgnitionActive.value)
        assertTrue(AppLaunchCoordinator.isHeaderRevealReady.value)
        assertEquals(1f, AppLaunchCoordinator.homeRevealProgress.value, 0.0001f)
        assertEquals(1f, AppLaunchCoordinator.homeRevealFraction.floatValue, 0.0001f)
        assertTrue(AppLaunchCoordinator.hasCompletedInitialLaunch)
    }
}
