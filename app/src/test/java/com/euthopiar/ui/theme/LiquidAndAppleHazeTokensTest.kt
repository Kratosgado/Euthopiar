package com.euthopiar.ui.theme

import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidAndAppleHazeTokensTest {

    @Test
    fun `liquid glass presets scale cleanly from floating chrome to compact pill`() {
        val chrome = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.FLOATING_CHROME)
        val rail = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.RAIL)
        val pill = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.COMPACT_PILL)

        assertTrue(chrome.refractionHeight > pill.refractionHeight)
        assertTrue(chrome.refractionAmount > pill.refractionAmount)
        assertTrue(rail.refractionHeight > pill.refractionHeight)
        assertEquals(22f, chrome.refractionHeight.value, 0.01f)
        assertTrue(chrome.opticalBlurRadius >= 10.dp && chrome.opticalBlurRadius > pill.opticalBlurRadius)
        assertTrue(EuthopiarLiquidGlassTokens.CounterLightScale > 0f)
        assertTrue(EuthopiarLiquidGlassTokens.AmbientPerimeterRim > 0f)
    }

    @Test
    fun `liquid glass highlight alpha respects press clamp and single overhead key light`() {
        assertTrue(EuthopiarLiquidGlassTokens.KeyLightDirX < 0f)
        assertTrue(EuthopiarLiquidGlassTokens.KeyLightDirY < 0f)
        val maxPressed = EuthopiarLiquidGlassTokens.highlightAlpha(isAmoled = false, pressProgress = 2f)
        assertEquals(
            EuthopiarLiquidGlassTokens.HighlightAlphaBaseDark + EuthopiarLiquidGlassTokens.HighlightAlphaPressBoost,
            maxPressed,
            0.0001f
        )
        assertTrue(maxPressed <= EuthopiarLiquidGlassTokens.HighlightAlphaMax)
        assertTrue(
            EuthopiarLiquidGlassTokens.highlightAlpha(isAmoled = true, pressProgress = 0f) <
                EuthopiarLiquidGlassTokens.highlightAlpha(isAmoled = false, pressProgress = 0f)
        )
    }

    @Test
    fun `apple dark haze tints pair overlay vibrancy lift with monotonic thickness alpha`() {
        val darkTiers = listOf(
            EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
            EuthopiarGlassTokens.AppleHazeMaterial.THIN,
            EuthopiarGlassTokens.AppleHazeMaterial.REGULAR,
            EuthopiarGlassTokens.AppleHazeMaterial.THICK
        ).map { EuthopiarGlassTokens.appleDarkTints(it, isAmoled = false) }

        darkTiers.forEach { tints ->
            assertEquals(2, tints.size)
            assertEquals(BlendMode.Overlay, tints[0].blendMode)
            assertTrue("Overlay tint must stay partial-alpha so dark backdrop hues remain vibrant", tints[0].color.alpha in 0.15f..0.40f)
            assertEquals(BlendMode.SrcOver, tints[1].blendMode)
        }
        assertTrue(EuthopiarGlassTokens.AppleFrostBlurRadius >= 32.dp)

        val alphas = darkTiers.map { it[1].color.alpha }
        for (i in 0 until alphas.lastIndex) {
            assertTrue("Expected fill alpha to increase with thickness", alphas[i] < alphas[i + 1])
        }

        val amoledThin = EuthopiarGlassTokens.appleDarkTints(
            EuthopiarGlassTokens.AppleHazeMaterial.THIN,
            isAmoled = true
        )
        assertEquals(amoledThin, GlassDefaults.appleNavbarTints(isAmoled = true))
    }

    @Test
    fun `navbar show hide and liquid slide springs preserve physics ordering`() {
        assertTrue(EuthopiarMotionTokens.SpringNavbarExit.dampingRatio >= 0.9f)
        assertTrue(EuthopiarMotionTokens.SpringNavbarEnter.stiffness > EuthopiarMotionTokens.SpringNavbarExit.stiffness)
        assertTrue(EuthopiarMotionTokens.SpringNavbarLiquidSlide.stiffness < EuthopiarMotionTokens.SpringSpatial.stiffness)
        assertEquals(Color(0xFF0F1219), EuthopiarGlassTokens.BaseDark)
    }

    @Test
    fun `dedicated header liquid and haze tokens stay separate with greyish tint and bottom focus`() {
        val headerSpec = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.HEADER_BAR)
        assertTrue(headerSpec.refractionHeight >= 18.dp)
        assertTrue(headerSpec.refractionAmount >= 20.dp)
        assertEquals(0f, headerSpec.pressRefractionBoost.value, 0.01f)
        assertTrue(EuthopiarHeaderHazeTokens.BlurRadius == EuthopiarGlassTokens.AppleFrostBlurRadius)
        assertTrue(EuthopiarHeaderLiquidTokens.RimColor != Color.White)
        assertTrue(EuthopiarHeaderHazeTokens.BottomGlowColor != Color.White)
        assertEquals(2, EuthopiarHeaderHazeTokens.tints(isAmoled = false).size)
        assertTrue(EuthopiarMotionTokens.LiquidButtonSwellScaleCircle > EuthopiarMotionTokens.LiquidButtonSwellScalePill)
        assertTrue(EuthopiarMotionTokens.LiquidButtonSwellScalePill >= 1.06f)
        assertTrue(EuthopiarMotionTokens.SpringLiquidButtonRelease.dampingRatio < EuthopiarMotionTokens.SpringLiquidButtonPress.dampingRatio)
        assertTrue(EuthopiarMotionTokens.SpringLiquidIllumination.stiffness >= 1000f)
        assertTrue(EuthopiarMotionTokens.SpringLiquidIllumination.dampingRatio >= 0.9f)
        assertTrue(EuthopiarMotionTokens.SpringLiquidGlowDecay.stiffness < EuthopiarMotionTokens.SpringLiquidIllumination.stiffness)
        assertEquals(2, EuthopiarHeaderHazeTokens.progressiveTints(isAmoled = false).size)
    }

    @Test
    fun `canonical header design tokens define frosted and liquid geometry and appear disappear motion`() {
        assertEquals(56.dp, EuthopiarHeaderTokens.BarHeightRegular)
        assertEquals(48.dp, EuthopiarHeaderTokens.BarHeightCompact)
        assertEquals(48.dp, EuthopiarHeaderTokens.barHeight(isCompactHeight = true))
        assertEquals(56.dp, EuthopiarHeaderTokens.barHeight(isCompactHeight = false))
        assertEquals(140.dp, EuthopiarHeaderTokens.ScrollTransitionDistance)

        // Smootherstep curve endpoints & monotonic transition
        assertEquals(0f, EuthopiarHeaderTokens.smootherStep(-0.2f), 0.0001f)
        assertEquals(0.5f, EuthopiarHeaderTokens.smootherStep(0.5f), 0.0001f)
        assertEquals(1f, EuthopiarHeaderTokens.smootherStep(1.4f), 0.0001f)
        assertTrue(EuthopiarHeaderTokens.smootherStep(0.25f) < EuthopiarHeaderTokens.smootherStep(0.75f))

        // Frosted vs Liquid header appearance/disappear physics remain cleanly calibrated
        val frostedMotion = EuthopiarHeaderHazeTokens.Motion
        val liquidMotion = EuthopiarHeaderLiquidTokens.Motion
        assertEquals(EuthopiarHeaderTokens.FrostedMotion, frostedMotion)
        assertEquals(EuthopiarHeaderTokens.LiquidMotion, liquidMotion)
        assertTrue(liquidMotion.enterSpec.dampingRatio < frostedMotion.enterSpec.dampingRatio)
        assertTrue(frostedMotion.exitSpec.dampingRatio >= 0.9f)
        assertTrue(liquidMotion.exitSpec.dampingRatio >= 0.9f)
        assertTrue(
            kotlin.math.abs(liquidMotion.enterTranslationDp.value) >
                kotlin.math.abs(frostedMotion.enterTranslationDp.value)
        )
        assertTrue(liquidMotion.minScaleY < frostedMotion.minScaleY)
        assertTrue(liquidMotion.scrollRevealParallaxDp > frostedMotion.scrollRevealParallaxDp)

        // ReduceMotion keeps toggle opacity strictly linear 0..1 while standard Liquid applies delayed clear reveal
        assertEquals(0.05f, EuthopiarHeaderTokens.computeToggleAlpha(0.05f, com.euthopiar.data.preferences.GlassStyle.LIQUID, reduceMotion = true), 0.0001f)
        assertEquals(0f, EuthopiarHeaderTokens.computeToggleAlpha(0.05f, com.euthopiar.data.preferences.GlassStyle.LIQUID, reduceMotion = false), 0.0001f)
        assertTrue(
            EuthopiarHeaderTokens.computeToggleAlpha(0.5f, com.euthopiar.data.preferences.GlassStyle.FROSTED, reduceMotion = false) >
                EuthopiarHeaderTokens.computeToggleAlpha(0.5f, com.euthopiar.data.preferences.GlassStyle.LIQUID, reduceMotion = false)
        )
    }

    @Test
    fun `navbar tab transitions define 12 distinct directional specs across all ordered pairs`() {
        val pairs = buildList {
            for (from in NavbarTabId.entries) {
                for (to in NavbarTabId.entries) {
                    if (from != to) add(from to to)
                }
            }
        }
        assertEquals(12, pairs.size)

        val specs = pairs.map { (from, to) -> EuthopiarNavTransitions.tabTransitionFor(from, to) }
        assertEquals("All 12 directed navbar tab pairs should have unique transition specs", 12, specs.toSet().size)

        pairs.forEach { (from, to) ->
            val spec = EuthopiarNavTransitions.tabTransitionFor(from, to)
            if (to.index > from.index) {
                assertTrue("Forward hop $from->$to enterX must be positive", spec.enterOffsetXFraction > 0f)
                assertTrue("Forward hop $from->$to exitX must be negative", spec.exitOffsetXFraction < 0f)
            } else {
                assertTrue("Backward hop $from->$to enterX must be negative", spec.enterOffsetXFraction < 0f)
                assertTrue("Backward hop $from->$to exitX must be positive", spec.exitOffsetXFraction > 0f)
            }
            assertTrue(spec.enterInitialScale in 0.90f..0.995f)
            assertTrue(spec.exitTargetScale in 0.90f..0.995f)
            assertTrue(spec.enterDampingRatio in 0.72f..0.95f)
            assertTrue(spec.exitDampingRatio in 0.76f..0.95f)
            assertTrue(spec.enterFadeDurationMs > spec.exitFadeDurationMs)
        }

        // Horizon span (Home <-> Profile) sweeps wider laterally than adjacent Home <-> Search
        val horizon = EuthopiarNavTransitions.tabTransitionFor(NavbarTabId.HOME, NavbarTabId.PROFILE)
        val adjacent = EuthopiarNavTransitions.tabTransitionFor(NavbarTabId.HOME, NavbarTabId.SEARCH)
        assertTrue(horizon.enterOffsetXFraction > adjacent.enterOffsetXFraction)
    }

    @Test
    fun `settings root and subpages use matched lateral push and pop transitions`() {
        assertTrue(EuthopiarNavTransitions.isLateralChildRoute("settings/playback"))
        assertTrue(EuthopiarNavTransitions.isLateralChildRoute("settings/gifts"))
        assertFalse(EuthopiarNavTransitions.isLateralChildRoute("profile"))

        val pushExit = EuthopiarNavTransitions.tabExit("profile", "settings/appearance", reduceMotion = false)
        assertEquals(EuthopiarNavTransitions.lateralPushExit(false).toString(), pushExit.toString())
        assertNotEquals(EuthopiarNavTransitions.fadeThroughExit(false).toString(), pushExit.toString())

        val popEnter = EuthopiarNavTransitions.tabEnter("settings/appearance", "profile", reduceMotion = false)
        assertEquals(EuthopiarNavTransitions.lateralPopEnter(false).toString(), popEnter.toString())
        assertNotEquals(EuthopiarNavTransitions.fadeThroughEnter(false).toString(), popEnter.toString())

        assertEquals(fadeOut(snap()), EuthopiarNavTransitions.tabExit("profile", "settings/appearance", reduceMotion = true))
        assertEquals(fadeIn(snap()), EuthopiarNavTransitions.tabEnter("settings/appearance", "profile", reduceMotion = true))
    }

    @Test
    fun `navbar route mapping and reduce motion tab enter exit resolution behave deterministically`() {
        assertEquals(NavbarTabId.HOME, navbarTabIdForRoute("home"))
        assertEquals(NavbarTabId.SEARCH, navbarTabIdForRoute("search"))
        assertEquals(NavbarTabId.LIBRARY, navbarTabIdForRoute("library"))
        assertEquals(NavbarTabId.LIBRARY, navbarTabIdForRoute("library?filter=watchlist"))
        assertEquals(NavbarTabId.PROFILE, navbarTabIdForRoute("profile"))
        assertEquals(NavbarTabId.PROFILE, navbarTabIdForRoute("settings"))
        assertNull(navbarTabIdForRoute("details/123"))
        assertNull(navbarTabIdForRoute(null))

        val routes = listOf("home", "search", "library?filter=watchlist", "profile")
        for (fromRoute in routes) {
            for (toRoute in routes) {
                if (fromRoute == toRoute) continue
                val reducedEnter = EuthopiarNavTransitions.tabEnter(
                    fromRoute = fromRoute,
                    toRoute = toRoute,
                    reduceMotion = true,
                    isLiquidGlass = true,
                    isRtl = true
                )
                val reducedExit = EuthopiarNavTransitions.tabExit(
                    fromRoute = fromRoute,
                    toRoute = toRoute,
                    reduceMotion = true,
                    isLiquidGlass = true,
                    isRtl = true
                )
                assertEquals(fadeIn(snap()), reducedEnter)
                assertEquals(fadeOut(snap()), reducedExit)

                val fullEnter = EuthopiarNavTransitions.tabEnter(
                    fromRoute = fromRoute,
                    toRoute = toRoute,
                    reduceMotion = false,
                    isLiquidGlass = true,
                    isRtl = false
                )
                assertNotEquals(reducedEnter, fullEnter)
            }
        }
    }

    @Test
    fun `tilted light direction preserves unit length and clamps extreme angles`() {
        val rest = EuthopiarLiquidGlassTokens.computeTiltedLightDirection(0f, 0f)
        val baseLen = kotlin.math.hypot(EuthopiarLiquidGlassTokens.KeyLightDirX, EuthopiarLiquidGlassTokens.KeyLightDirY)
        assertEquals(EuthopiarLiquidGlassTokens.KeyLightDirX / baseLen, rest.x, 0.0005f)
        assertEquals(EuthopiarLiquidGlassTokens.KeyLightDirY / baseLen, rest.y, 0.0005f)

        val extremePos = EuthopiarLiquidGlassTokens.computeTiltedLightDirection(5f, 5f)
        val clampedPos = EuthopiarLiquidGlassTokens.computeTiltedLightDirection(1.0f, 1.0f)
        assertEquals(clampedPos.x, extremePos.x, 0.0001f)
        assertEquals(clampedPos.y, extremePos.y, 0.0001f)
        assertEquals(1f, kotlin.math.hypot(extremePos.x, extremePos.y), 0.0005f)

        val extremeNeg = EuthopiarLiquidGlassTokens.computeTiltedLightDirection(-5f, -5f)
        assertEquals(1f, kotlin.math.hypot(extremeNeg.x, extremeNeg.y), 0.0005f)
        assertNotEquals(extremePos.x, extremeNeg.x)

        val chrome = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.FLOATING_CHROME)
        val pill = EuthopiarLiquidGlassTokens.specFor(LiquidGlassPreset.COMPACT_PILL)
        assertTrue(chrome.dispersion > pill.dispersion)
        assertTrue(chrome.pressRefractionBoost > pill.pressRefractionBoost)
    }

    @Test
    fun `backdrop source registry promotes latest source and falls back cleanly on detach`() {
        val registry = BackdropSourceRegistry<String>()
        assertNull(registry.activeSource)

        assertTrue(registry.register("home"))
        assertEquals("home", registry.activeSource)
        assertTrue(registry.isActive("home"))

        assertTrue(registry.register("navHost"))
        assertEquals("navHost", registry.activeSource)
        assertTrue(registry.isActive("navHost"))
        assertEquals(2, registry.size())

        // Unregistering inactive Home source leaves NavHost active
        assertEquals(false, registry.unregister("home"))
        assertEquals("navHost", registry.activeSource)

        // Switching back to Home and then detaching NavHost promotes Home back cleanly
        assertTrue(registry.register("home"))
        assertEquals(false, registry.unregister("navHost"))
        assertEquals("home", registry.activeSource)

        assertTrue(registry.unregister("home"))
        assertNull(registry.activeSource)
    }

    @Test
    fun `dialog liquid glass tokens use deeper crystal diffusion and restrained rims compared to pills`() {
        assertTrue(EuthopiarLiquidGlassTokens.DialogCrystalBlurRadius >= 24.dp)
        assertTrue(EuthopiarLiquidGlassTokens.DialogCrystalBlurRadius > EuthopiarLiquidGlassTokens.OverlayCrystalBlurRadius)
        assertTrue(EuthopiarLiquidGlassTokens.DialogRimTopLeftDark < EuthopiarLiquidGlassTokens.HighlightAlphaBaseDark)
        assertTrue(EuthopiarLiquidGlassTokens.DialogScrimAlpha < EuthopiarGlassTokens.ScrimAlpha)

        val darkDialogTints = EuthopiarLiquidGlassTokens.dialogHazeTints(isAmoled = false)
        val amoledDialogTints = EuthopiarLiquidGlassTokens.dialogHazeTints(isAmoled = true)
        assertEquals(2, darkDialogTints.size)
        assertEquals(BlendMode.Overlay, darkDialogTints[0].blendMode)
        assertTrue(amoledDialogTints[1].color.alpha > darkDialogTints[1].color.alpha)
    }

    @Test
    fun `liquid glass v2_5 prismatic caustic and ripple constants stay within subtle bounds`() {
        assertTrue(EuthopiarLiquidGlassTokens.PrismaticCausticChrome in 0.08f..0.30f)
        assertTrue(EuthopiarLiquidGlassTokens.PrismaticCausticPill <= EuthopiarLiquidGlassTokens.PrismaticCausticChrome)
        assertTrue(EuthopiarLiquidGlassTokens.TapRippleDurationMs in 200..450)
    }
}
