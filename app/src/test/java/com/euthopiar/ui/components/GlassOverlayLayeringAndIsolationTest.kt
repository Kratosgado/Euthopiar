package com.euthopiar.ui.components

import android.app.Application
import android.content.Context
import android.view.View
import android.view.Window
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalLiquidBackdropController
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.isHostedInSeparateWindow
import com.euthopiar.ui.theme.rememberLiquidBackdropController
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlassOverlayLayeringAndIsolationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeDialogRoot(context: Context) : FrameLayout(context), DialogWindowProvider {
        override val window: Window
            get() = throw UnsupportedOperationException("Not needed for parent-chain detection")
    }

    private class FakePopupRoot(context: Context) : FrameLayout(context)

    @Test
    fun `isHostedInSeparateWindow detects normal Activity views vs DialogWindowProvider and Popup ancestors`() {
        val appContext = ApplicationProvider.getApplicationContext<Application>()

        val activityContainer = FrameLayout(appContext)
        val activityChild = View(appContext)
        activityContainer.addView(activityChild)
        assertFalse(isHostedInSeparateWindow(activityChild))

        val dialogRoot = FakeDialogRoot(appContext)
        val dialogInner = FrameLayout(appContext)
        val dialogLeaf = View(appContext)
        dialogInner.addView(dialogLeaf)
        dialogRoot.addView(dialogInner)
        assertTrue(isHostedInSeparateWindow(dialogRoot))
        assertTrue(isHostedInSeparateWindow(dialogLeaf))

        val popupRoot = FakePopupRoot(appContext)
        val popupLeaf = View(appContext)
        popupRoot.addView(popupLeaf)
        assertTrue(isHostedInSeparateWindow(popupRoot))
        assertTrue(isHostedInSeparateWindow(popupLeaf))
    }

    @Test
    fun `GlassOverlayHostLayer assigns strictly increasing Haze zIndex bounds for stacked overlays`() {
        val overlayHost = GlassOverlayHostState()
        val recordedMaxZ = mutableMapOf<String, Float?>()
        val recordedActiveHazeNonNull = mutableMapOf<String, Boolean>()

        composeTestRule.setContent {
            val sharedHaze = rememberHazeState()
            RegisterInWindowGlassOverlay(host = overlayHost, key = "base_dialog", visible = true) { _ ->
                recordedMaxZ["base_dialog"] = LocalHazeMaxSourceZIndex.current
                recordedActiveHazeNonNull["base_dialog"] = LocalActiveHazeState.current != null
                Text("Base dialog")
            }
            RegisterInWindowGlassOverlay(host = overlayHost, key = "confirm_dialog", visible = true) { _ ->
                recordedMaxZ["confirm_dialog"] = LocalHazeMaxSourceZIndex.current
                recordedActiveHazeNonNull["confirm_dialog"] = LocalActiveHazeState.current != null
                Text("Confirm dialog")
            }

            GlassOverlayHostLayer(
                hostState = overlayHost,
                hazeState = sharedHaze
            )
        }

        composeTestRule.waitForIdle()
        assertEquals(10f, recordedMaxZ["base_dialog"])
        assertEquals(20f, recordedMaxZ["confirm_dialog"])
        assertTrue(recordedMaxZ["confirm_dialog"]!! > recordedMaxZ["base_dialog"]!!)
        assertEquals(true, recordedActiveHazeNonNull["base_dialog"])
        assertEquals(true, recordedActiveHazeNonNull["confirm_dialog"])
    }

    @Test
    fun `IsolateSeparateWindowOverlayLocals clears inherited locals and promotes sibling dialogs above OS sheets`() {
        val overlayHost = GlassOverlayHostState()
        var showSeparateSheet by mutableStateOf(true)
        var observedSafeHostForSibling: GlassOverlayHostState? = null
        var observedInsideChildHost: GlassOverlayHostState? = overlayHost
        var observedInsideActiveHaze: Any? = Any()
        var observedInsideMaxZ: Float? = 99f

        composeTestRule.setContent {
            val sharedHaze = rememberHazeState()
            CompositionLocalProvider(
                LocalGlassOverlayHost provides overlayHost,
                LocalActiveHazeState provides sharedHaze,
                LocalHazeMaxSourceZIndex provides 10f
            ) {
                if (showSeparateSheet) {
                    IsolateSeparateWindowOverlayLocals {
                        observedInsideChildHost = LocalGlassOverlayHost.current
                        observedInsideActiveHaze = LocalActiveHazeState.current
                        observedInsideMaxZ = LocalHazeMaxSourceZIndex.current
                    }
                }
                observedSafeHostForSibling = rememberWindowSafeGlassOverlayHost()
            }
        }

        composeTestRule.waitForIdle()
        assertNull(observedInsideChildHost)
        assertNull(observedInsideActiveHaze)
        assertNull(observedInsideMaxZ)
        assertTrue(overlayHost.hasActiveSeparateWindow)
        assertNull(
            "Sibling dialog must promote to OS Dialog while a separate sheet/dialog window is open",
            observedSafeHostForSibling
        )

        showSeparateSheet = false
        composeTestRule.waitForIdle()
        assertFalse(overlayHost.hasActiveSeparateWindow)
        assertNotNull(observedSafeHostForSibling)
        assertEquals(overlayHost, observedSafeHostForSibling)
    }

    @Test
    fun `AppSnackbar renders with explicit overlay haze state and max source zIndex and dispatches Undo`() {
        var undoTriggered = false
        val snackbarHostState = AppSnackbarHostState()
        val snackbarController = AppSnackbarController(
            hostState = snackbarHostState,
            coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        )
        snackbarController.show(
            message = "Removed from watchlist",
            actionLabel = "Undo"
        ) {
            undoTriggered = true
        }

        composeTestRule.setContent {
            val overlayHaze = rememberHazeState()
            CompositionLocalProvider(LocalHazeMaxSourceZIndex provides 1000f) {
                AppSnackbarHost(
                    hostState = snackbarHostState,
                    hazeState = overlayHaze
                )
            }
        }

        composeTestRule.onNodeWithText("Removed from watchlist").assertExists()
        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.waitForIdle()
        assertTrue(undoTriggered)
    }

    @Test
    fun `euthopiarGlassCard and AppSnackbar compose across stacked Haze sources even with LiquidBackdropController present`() {
        val overlayHost = GlassOverlayHostState()
        val snackbarHostState = AppSnackbarHostState()
        val snackbarController = AppSnackbarController(
            hostState = snackbarHostState,
            coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        )
        snackbarController.show(
            message = "Updated watchlist",
            actionLabel = "Undo"
        )

        composeTestRule.setContent {
            val sharedHaze = rememberHazeState()
            val liquidController = rememberLiquidBackdropController()
            CompositionLocalProvider(
                LocalGlassStyle provides GlassStyle.LIQUID,
                LocalLiquidBackdropController provides liquidController,
                LocalGlassOverlayHost provides overlayHost,
                LocalActiveHazeState provides sharedHaze
            ) {
                Box(modifier = Modifier.size(360.dp, 640.dp)) {
                    Box(modifier = Modifier.size(360.dp, 640.dp).hazeSource(sharedHaze, zIndex = 0f)) {
                        Text("Base route content")
                    }
                    RegisterInWindowGlassOverlay(host = overlayHost, key = "dlg1", visible = true) { hostHaze ->
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .euthopiarGlassCard(shape = ShapeDialog, hazeState = hostHaze)
                        ) {
                            Text("Dialog One")
                        }
                    }
                    RegisterInWindowGlassOverlay(host = overlayHost, key = "dlg2", visible = true) { hostHaze ->
                        Box(
                            modifier = Modifier
                                .size(200.dp)
                                .euthopiarGlassCard(shape = ShapeDialog, hazeState = hostHaze)
                        ) {
                            Text("Dialog Two")
                        }
                    }
                    GlassOverlayHostLayer(hostState = overlayHost, hazeState = sharedHaze)
                    CompositionLocalProvider(LocalHazeMaxSourceZIndex provides 1000f) {
                        AppSnackbarHost(hostState = snackbarHostState, hazeState = sharedHaze)
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Dialog One").assertExists()
        composeTestRule.onNodeWithText("Dialog Two").assertExists()
        composeTestRule.onNodeWithText("Updated watchlist").assertExists()
    }
}
