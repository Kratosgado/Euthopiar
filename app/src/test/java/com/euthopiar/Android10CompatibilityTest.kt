package com.euthopiar

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import com.euthopiar.core.model.EpisodeItem
import com.euthopiar.data.update.ApkDownloadState
import com.euthopiar.data.update.ReleaseInfo
import com.euthopiar.ui.components.UpdateInfoDialog
import com.euthopiar.ui.onboarding.OnboardingPosterMarquee
import com.euthopiar.ui.onboarding.ShowcaseRowBottom
import com.euthopiar.ui.onboarding.ShowcaseRowTop
import com.euthopiar.ui.player.EpisodeSelectorPanel
import com.euthopiar.ui.player.PlayerCenterCluster
import com.euthopiar.ui.splash.AppIgnitionSequence
import com.euthopiar.ui.theme.EuthopiarTheme
import com.euthopiar.ui.theme.LiquidGlassBackdropLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w411dp-h891dp")
class Android10CompatibilityTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun newImageLoaderOnApi29UsesSoftwareArgb8888AndDisablesHardwareBitmaps() {
        assertEquals(Build.VERSION_CODES.Q, Build.VERSION.SDK_INT)
        val app = ApplicationProvider.getApplicationContext<EuthopiarApp>()
        val loader = app.newImageLoader(app)
        val request = ImageRequest.Builder(app)
            .data("https://image.tmdb.org/t/p/w500/sample.jpg")
            .defaults(loader.defaults)
            .build()

        assertFalse("API 29 must disable HARDWARE bitmaps", request.allowHardware)
        assertEquals(Bitmap.Config.ARGB_8888, request.bitmapConfig)
    }

    @Test
    fun liquidGlassBackdropLayerAndAppIgnitionComposeCleanlyOnApi29() {
        composeTestRule.setContent {
            EuthopiarTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    LiquidGlassBackdropLayer(
                        shape = RoundedCornerShape(20.dp),
                        cornerRadius = 20.dp,
                        hazeState = null,
                        modifier = Modifier.size(160.dp)
                    )
                    AppIgnitionSequence(onIgnitionFinished = {})
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun updateInfoDialogComposesIdleAndDownloadingStatesOnApi29() {
        val sampleRelease = ReleaseInfo(
            tagName = "v9.9.9",
            versionName = "9.9.9",
            releaseTitle = "Euthopiar v9.9.9",
            changelog = (1..12).joinToString("\n") { "- Improvement item #$it with full release notes detail." },
            publishedAt = "2026-12-08T00:00:00Z",
            htmlUrl = "https://github.com/TheARCreactorGUY/Euthopiar/releases/tag/v9.9.9",
            apkDownloadUrl = "https://github.com/TheARCreactorGUY/Euthopiar/releases/download/v9.9.9/app.apk",
            apkSizeBytes = 28L * 1024 * 1024
        )

        composeTestRule.setContent {
            EuthopiarTheme {
                UpdateInfoDialog(
                    release = sampleRelease,
                    currentVersion = "1.7.1",
                    downloadState = ApkDownloadState.Idle,
                    onDismiss = {},
                    onDownloadAndInstall = {},
                    onTriggerInstall = { _, _ -> },
                    onSkipVersion = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Download Now").assertIsDisplayed()
        composeTestRule.onNodeWithText("Remind Me Later").assertIsDisplayed()
        composeTestRule.onNodeWithText("Skip Version").assertIsDisplayed()
    }

    @Test
    fun playerCenterClusterAndUnreleasedEpisodePanelComposeCleanlyOnApi29() {
        val episodes = listOf(
            EpisodeItem(
                id = "ep_4",
                title = "Season Finale",
                seasonNumber = 1,
                episodeNumber = 4,
                data = "s1e4",
                thumbnail = null,
                description = "Upcoming episode without TMDB still."
            ),
            EpisodeItem(
                id = "ep_5",
                title = "Episode 5: Epilogue",
                seasonNumber = 1,
                episodeNumber = 5,
                data = "s1e5",
                thumbnail = null,
                description = "Already numbered episode title."
            )
        )

        composeTestRule.setContent {
            EuthopiarTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    PlayerCenterCluster(
                        visible = true,
                        isScrubbing = false,
                        isPlaying = false,
                        isLoading = false,
                        isBuffering = false,
                        seekIntervalSeconds = 10,
                        hasPreviousEpisode = false,
                        hasNextEpisode = true,
                        onTogglePlayPause = {},
                        onSeekRelative = {}
                    )
                    EpisodeSelectorPanel(
                        isOpen = true,
                        currentSeason = 1,
                        currentEpisode = 1,
                        selectedSeasonInPanel = 1,
                        availableSeasons = listOf(1),
                        episodes = episodes,
                        playbackMap = emptyMap(),
                        fallbackBackdropUrl = "https://image.tmdb.org/t/p/w780/show_banner.jpg",
                        isLoading = false,
                        onSeasonSelect = {},
                        onEpisodeSelect = {},
                        onDismiss = {},
                        onInteraction = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Play").assertIsDisplayed()
        composeTestRule.onNodeWithText("E4").assertIsDisplayed()
        composeTestRule.onNodeWithText("4. Season Finale").assertIsDisplayed()
        composeTestRule.onNodeWithText("E5").assertIsDisplayed()
        composeTestRule.onNodeWithText("Episode 5: Epilogue").assertIsDisplayed()
    }

    @Test
    fun onboardingPosterMarqueeRemainsCleanWhenPausedOnApi29() {
        assertTrue(ShowcaseRowTop.all { it.fallbackDrawableRes == null })
        assertTrue(ShowcaseRowBottom.all { it.fallbackDrawableRes == null })

        composeTestRule.setContent {
            EuthopiarTheme {
                OnboardingPosterMarquee(
                    topRowItems = ShowcaseRowTop,
                    bottomRowItems = ShowcaseRowBottom,
                    isLoading = false,
                    isActive = false
                )
            }
        }
        composeTestRule.waitForIdle()
    }
}
