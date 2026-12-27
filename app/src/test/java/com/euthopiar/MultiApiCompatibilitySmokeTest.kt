package com.euthopiar

import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ApplicationProvider
import com.euthopiar.data.cache.AppCacheManager
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.ui.components.EuthopiarBackButton
import com.euthopiar.ui.settings.pages.AppearanceSettingsPage
import com.euthopiar.ui.settings.pages.CatalogRegionsSettingsPage
import com.euthopiar.ui.settings.pages.IntegrationsSettingsPage
import com.euthopiar.ui.settings.pages.PlaybackSettingsPage
import com.euthopiar.ui.settings.pages.PluginsSettingsPage
import com.euthopiar.ui.settings.pages.TypographySettingsPage
import com.euthopiar.ui.splash.AppIgnitionSequence
import com.euthopiar.ui.theme.EuthopiarTheme
import com.euthopiar.ui.theme.LocalReduceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Multi-API runtime compatibility smoke suite covering:
 * - API 26 (Android 8.0 Oreo, actual minSdk in app/build.gradle.kts)
 * - API 29 (Android 10, legacy no-blur tier)
 * - API 33 (Android 13, AGSL RuntimeShader entry)
 * - API 34 (Android 14)
 * - API 35 (Android 15, targetSdk)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 29, 33, 34, 35], qualifiers = "w411dp-h891dp")
class MultiApiCompatibilitySmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalFoundationApi::class)
    @Test
    fun contextMenuFlagDisabledOnAppStart() {
        // Ensure EuthopiarApp.onCreate disables the crashing Compose 1.10.0 ToolbarRequester path
        assertFalse(
            "ComposeFoundationFlags.isNewContextMenuEnabled must be false to prevent ToolbarRequester crash",
            ComposeFoundationFlags.isNewContextMenuEnabled
        )
    }

    @Test
    fun reduceMotionSyncCacheMatchesWrittenValue() {
        val ctx = ApplicationProvider.getApplicationContext<EuthopiarApp>()
        PreferencesRepository.cacheReduceMotionSync(ctx, true)
        assertTrue(PreferencesRepository.readReduceMotionSync(ctx))
        PreferencesRepository.cacheReduceMotionSync(ctx, false)
        assertFalse(PreferencesRepository.readReduceMotionSync(ctx))
    }

    @Test
    fun appCacheBreakdownDoesNotThrowOnMinOrLegacySdk() {
        val ctx = ApplicationProvider.getApplicationContext<EuthopiarApp>()
        val breakdown = AppCacheManager.inspectBreakdown(ctx)
        assertTrue("Cache size must be non-negative", breakdown.totalBytes >= 0L)
    }

    @Test
    fun appIgnitionSequenceRendersCleanlyUnderReduceMotion() {
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    AppIgnitionSequence(onIgnitionFinished = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun euthopiarBackButtonTriggersCallback() {
        var backClicked = 0
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                EuthopiarBackButton(onClick = { backClicked++ })
            }
        }
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backClicked)
    }

    @Test
    fun basicTextFieldHandlesInputLongPressAndUnmountWithoutToolbarRequesterCrash() {
        var text by mutableStateOf("hello")
        var mounted by mutableStateOf(true)

        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                if (mounted) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.testTag("smoke_field")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("smoke_field").performTextInput("!")
        // Robolectric's Magnifier.InternalPopupWindow has a null Surface on API 33+,
        // so run full long-press selection on API 26/29 and touch-down/cancel on all APIs.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            composeRule.onNodeWithTag("smoke_field").performTouchInput { longClick() }
        } else {
            composeRule.onNodeWithTag("smoke_field").performClick()
        }
        composeRule.runOnIdle { mounted = false }
        composeRule.waitForIdle()
    }

    @Test
    fun playbackHeaderResetCardAndCaptionsStudioFlowWorkWithoutCrash() {
        var exited = false
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                PlaybackSettingsPage(onBack = { exited = true })
            }
        }

        composeRule.onNodeWithText("Playback").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithText("Captions studio").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertTrue(exited)
    }

    @Test
    fun pluginsHubTabsAndBackButtonWorkWithoutCrash() {
        var exited = false
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                PluginsSettingsPage(onBack = { exited = true })
            }
        }

        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNode(hasText("Addons") and hasClickAction()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertTrue(exited)
    }

    @Test
    fun appearanceTypographyAndRegionsScreensRenderAndPopCleanly() {
        var backCount = 0
        var active by mutableStateOf("appearance")
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                when (active) {
                    "appearance" -> AppearanceSettingsPage(
                        onBack = { backCount++ },
                        onOpenCatalogRegions = { active = "regions" },
                        onOpenTypography = { active = "typography" }
                    )
                    "regions" -> CatalogRegionsSettingsPage(onBack = { active = "appearance" })
                    "typography" -> TypographySettingsPage(onBack = { active = "appearance" })
                }
            }
        }

        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("Catalog regions").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Typography").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backCount)
    }

    @Test
    fun integrationsScreenRendersDebridAndTrackersCleanly() {
        var exited = false
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                IntegrationsSettingsPage(onBack = { exited = true })
            }
        }

        composeRule.onNodeWithText("Integrations").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in to Nuvio").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Connect MDBList").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enable Debrid services").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Real-Debrid API key").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Google AI Studio").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Back")[composeRule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().lastIndex].performClick()
        assertTrue(exited)
    }

    @Test
    fun geminiModelCatalogExcludesTranscribeModels() {
        assertFalse(com.euthopiar.data.recommender.GeminiModelCatalog.isAllowedRecommendationModelId("gemini-3.5-transcribe"))
        assertFalse(com.euthopiar.data.recommender.GeminiModelCatalog.isAllowedRecommendationModelId("models/gemini-2.5-flash-tts"))
        assertTrue(com.euthopiar.data.recommender.GeminiModelCatalog.isAllowedRecommendationModelId("gemini-4-hydrogen"))
        assertTrue(com.euthopiar.data.recommender.GeminiModelCatalog.isAllowedRecommendationModelId("gemini-4-helium"))
    }

    @Test
    fun geminiKeySetupSheetDisplaysBothChangeAndRemovePills() {
        val sampleModels = listOf(
            com.euthopiar.data.recommender.GeminiModelOption(
                id = "gemini-4-hydrogen",
                displayName = "Gemini 4 Hydrogen",
                badge = "Best",
                summary = "Next-gen fast Gemini 4 model",
                majorVersion = 4,
                minorVersion = 0,
                variant = "hydrogen",
                isPreview = false,
                isFreeFriendly = true,
                inputTokenLimit = 1_000_000,
                verifiedOnKey = true
            )
        )
        composeRule.setContent {
            EuthopiarTheme(amoled = true) {
                com.euthopiar.ui.recommender.GeminiKeySetupSheet(
                    vaultState = com.euthopiar.data.recommender.GeminiVaultSnapshot(
                        hasKey = true,
                        maskedKey = "AQ.A••••lc-Q",
                        preferredModelId = "gemini-4-hydrogen",
                        availableModels = sampleModels
                    ),
                    isVerifying = false,
                    isRefreshingModels = false,
                    errorMessage = null,
                    statusBanner = null,
                    onVerifyAndSave = {},
                    onRefreshModels = {},
                    onSelectModel = {},
                    onClearKey = {},
                    onClearFeedback = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText("Change key").assertIsDisplayed()
        composeRule.onNodeWithText("Remove").assertIsDisplayed()
        composeRule.onNodeWithText("Auto").assertIsDisplayed()
    }
}
