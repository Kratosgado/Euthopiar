package com.euthopiar.ui.onboarding

import android.app.Activity
import android.content.Context
import com.euthopiar.ui.util.findActivity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.error
import coil3.request.fallback
import com.euthopiar.R
import com.euthopiar.core.model.ContentRegionPreset
import com.euthopiar.core.util.TmdbBridge
import com.euthopiar.data.preferences.CardScaleMode
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.preferences.NavbarStyle
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.profile.CustomAvatarRepository
import com.euthopiar.data.profile.ProfileManager
import com.euthopiar.data.profile.ProfileType
import com.euthopiar.data.profile.defaultAvatarPresets
import com.euthopiar.data.profile.hashPin
import com.euthopiar.ui.icons.EuthopiarIcons
import com.euthopiar.ui.profile.AvatarWithThinRing
import com.euthopiar.ui.profile.DashedCircleButton
import com.euthopiar.ui.profile.DetroitCircleCropDialog
import com.euthopiar.ui.profile.ImageCropUtils
import com.euthopiar.ui.profile.PinCreatorDialog
import com.euthopiar.ui.profile.ProfileGlassChip
import com.euthopiar.ui.profile.ProfileGlassPill
import com.euthopiar.ui.profile.ProfileGlassTokens
import com.euthopiar.ui.profile.ProfileGlassToggle
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarRadii
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal object OnboardingDefaults {
    const val TOTAL_STEPS: Int = 5
    val QUALITY_OPTIONS: List<String> = listOf("Auto", "4K", "1080p", "720p")

    fun normalizeQuality(raw: String?): String =
        raw?.trim()?.takeIf { it in QUALITY_OPTIONS } ?: "Auto"
}

private enum class OnboardingRegionTab {
    POPULAR,
    INDIA,
    ASIA,
    EUROPE,
    AMERICAS_MENA,
    ALL,
}

/**
 * 5-Page First-Launch Onboarding Flow for Euthopiar.
 *
 * Page 1: Welcome (Edge-to-edge drifting poster collage + manifesto + Google / Guest actions)
 * Page 2: Profile Creation (Avatar, Supporter cosmetics, Name, Role, Kids toggle, PIN lock)
 * Page 3: Content Regions (Focused regional feed selection with category tabs)
 * Page 4: Look & Feel (Live preview + Posters size, Theme, and Liquid/Frosted glass style)
 * Page 5: Playback & Ready (Streaming quality, Auto-play, Wi-Fi downloads, interactive summary)
 */
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = viewModel(),
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val postersState by viewModel.postersState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val isSystemAmoled = LocalAmoledMode.current

    val profileManager = remember { ProfileManager.getInstance(context) }
    val preferencesRepository = remember { PreferencesRepository.getInstance(context) }

    val initialCardScale by preferencesRepository.cardScaleMode.collectAsState(initial = CardScaleMode.FLAGSHIP)
    val preferenceAmoled by preferencesRepository.amoledMode.collectAsState(initial = isSystemAmoled)
    val initialGlassStyle by preferencesRepository.glassStyle.collectAsState(initial = GlassStyle.LIQUID)
    val initialRegionPresets by preferencesRepository.contentRegionPresets.collectAsState(initial = listOf(ContentRegionPreset.GLOBAL))
    val initialDefaultQuality by preferencesRepository.defaultQuality.collectAsState(initial = "Auto")
    val initialAutoPlayNext by preferencesRepository.autoPlayNextEpisode.collectAsState(initial = true)
    val initialWifiOnlyDownloads by preferencesRepository.wifiOnlyDownloads.collectAsState(initial = false)
    // Current page: 0 = Welcome, 1 = Profile, 2 = Regions, 3 = Look & Feel, 4 = Playback & Ready
    var currentPage by remember { mutableIntStateOf(0) }
    var previousPage by remember { mutableIntStateOf(0) }
    val defaultCinephileName = stringResource(R.string.onboarding_profile_default_name)

    // Page 2: Profile Creation State
    var profileName by remember { mutableStateOf("") }
    var profileAvatarId by remember { mutableStateOf(com.euthopiar.data.profile.DEFAULT_AVATAR_ID) }
    var profileBannerKey by remember { mutableStateOf<String?>(null) }
    var profileRole by remember { mutableStateOf(ProfileType.STANDARD) }
    var isKidsProfile by remember { mutableStateOf(false) }
    var profilePinHash by remember { mutableStateOf<String?>(null) }
    var profilePlainPin by remember { mutableStateOf<String?>(null) }
    val signedInEmail: String? = null
    // Page 3: Regions State
    var selectedRegionPresets by remember(initialRegionPresets) { mutableStateOf(initialRegionPresets) }

    // Page 4: Look & Feel State
    var selectedCardScale by remember(initialCardScale) { mutableStateOf(initialCardScale) }
    var isAmoledActive by remember(preferenceAmoled) { mutableStateOf(preferenceAmoled) }
    var selectedGlassStyle by remember(initialGlassStyle) { mutableStateOf(initialGlassStyle) }

    // Page 5: Playback & Downloads State
    var selectedQuality by remember(initialDefaultQuality) {
        mutableStateOf(OnboardingDefaults.normalizeQuality(initialDefaultQuality))
    }
    var autoPlayNext by remember(initialAutoPlayNext) { mutableStateOf(initialAutoPlayNext) }
    var wifiOnlyDownloads by remember(initialWifiOnlyDownloads) { mutableStateOf(initialWifiOnlyDownloads) }

    var isSubmitting by remember { mutableStateOf(false) }
    val hazeState = remember { HazeState() }

    // Debounced action runner to prevent rapid double-clicks
    var isActionInProgress by remember { mutableStateOf(false) }
    fun executeDebounced(action: () -> Unit) {
        if (isActionInProgress || isSubmitting) return
        isActionInProgress = true
        action()
        coroutineScope.launch {
            kotlinx.coroutines.delay(350)
            isActionInProgress = false
        }
    }

    // Persist and finish onboarding
    fun finishOnboarding() {
        if (isSubmitting) return
        isSubmitting = true
        coroutineScope.launch {
            profileManager.setInitialPrimaryProfile(
                name = profileName.trim().ifEmpty { defaultCinephileName },
                avatarId = profileAvatarId,
                type = if (isKidsProfile) ProfileType.KIDS else profileRole,
                isLocked = !profilePinHash.isNullOrBlank() || !profilePlainPin.isNullOrBlank(),
                pin = profilePlainPin,
                pinHash = profilePinHash,
                pixelBannerKey = profileBannerKey
            )

            preferencesRepository.setNavbarStyle(NavbarStyle.FLOATING)
            preferencesRepository.setCardScaleMode(selectedCardScale)
            preferencesRepository.setAmoledMode(isAmoledActive)
            preferencesRepository.setGlassStyle(selectedGlassStyle)
            preferencesRepository.setContentRegionPresets(selectedRegionPresets)
            TmdbBridge.activeRegionPresets = selectedRegionPresets
            com.euthopiar.core.addons.CatalogMetadataMediator.updateLocaleAndRegion(
                appLanguageTag = "en",
                regionPresets = selectedRegionPresets
            )
            preferencesRepository.setDefaultQuality(selectedQuality)
            preferencesRepository.setAutoPlayNextEpisode(autoPlayNext)
            preferencesRepository.setWifiOnlyDownloads(wifiOnlyDownloads)


            onComplete()
            if (!reduceMotion) {
                kotlinx.coroutines.delay(Motion.DurationExit.toLong())
            }
            preferencesRepository.setFirstRunCompleted(true)

            withContext(Dispatchers.IO) {
                context.getSharedPreferences("euthopiar_settings", Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("first_run_completed", true)
                    .commit()
            }
        }
    }

    fun navigateToPage(page: Int) {
        val clamped = page.coerceIn(0, OnboardingDefaults.TOTAL_STEPS - 1)
        if (clamped != currentPage) {
            previousPage = currentPage
            currentPage = clamped
        }
    }

    BackHandler(enabled = currentPage > 0) {
        if (currentPage > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            navigateToPage(currentPage - 1)
        }
    }

    CompositionLocalProvider(
        LocalAmoledMode provides isAmoledActive,
        LocalGlassStyle provides selectedGlassStyle,
    ) {
        Box(
            modifier = modifier.fillMaxSize(),
        ) {
            // Dedicated sibling background source so onboardingGlassSurface controls never self-nest inside their own hazeSource.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onboardingBackground(isAmoled = isAmoledActive)
                    .hazeSource(state = hazeState),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // SHARED SCAFFOLD TOP: Progress Bar (8 dp below inset, 12 dp above top row)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.spacing8, bottom = Dimens.spacing12)
                        .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.widthIn(max = 480.dp)) {
                        OnboardingProgressBar(
                            currentStep = currentPage + 1,
                            totalSteps = OnboardingDefaults.TOTAL_STEPS,
                        )
                    }
                }

                // SHARED SCAFFOLD TOP: Top Row (Back circle & Skip chip)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.widthIn(max = 480.dp)) {
                        OnboardingTopRow(
                            showBackButton = currentPage > 0,
                            onBack = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(currentPage - 1)
                                }
                            },
                            onSkip = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    finishOnboarding()
                                }
                            },
                            hazeState = hazeState,
                            isAmoled = isAmoledActive,
                        )
                    }
                }

                // PAGE CONTENT WITH GPU SLIDE & FADE TRANSITION
                val movingForward = currentPage >= previousPage
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(animationSpec = snap()) togetherWith fadeOut(animationSpec = snap())
                        } else {
                            if (movingForward) {
                                (fadeIn(animationSpec = tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                                    slideInHorizontally(animationSpec = EuthopiarMotionTokens.SpringSpatial) { it / 2 })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(Motion.DurationExit, easing = Motion.EaseOutQuint)) +
                                            slideOutHorizontally(animationSpec = EuthopiarMotionTokens.SpringSpatial) {
                                                -(it * EuthopiarMotionTokens.ExitParallaxFraction).toInt()
                                            }
                                    )
                            } else {
                                (fadeIn(animationSpec = tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                                    slideInHorizontally(animationSpec = EuthopiarMotionTokens.SpringSpatial) { -it / 2 })
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(Motion.DurationExit, easing = Motion.EaseOutQuint)) +
                                            slideOutHorizontally(animationSpec = EuthopiarMotionTokens.SpringSpatial) {
                                                (it * EuthopiarMotionTokens.ExitParallaxFraction).toInt()
                                            }
                                    )
                            }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "onboardingPageTransition",
                ) { targetPage ->
                    when (targetPage) {
                        0 -> OnboardingPage1Welcome(
                            isActive = currentPage == 0,
                            topRowPosters = postersState.topRowPosters,
                            bottomRowPosters = postersState.bottomRowPosters,
                            isLoading = postersState.isLoading,
                            onGetStarted = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(1)
                                }
                            },
                        )

                        1 -> OnboardingPage2Profile(
                            profileName = profileName,
                            onProfileNameChange = { profileName = it },
                            avatarId = profileAvatarId,
                            onAvatarIdChange = { profileAvatarId = it },
                            pixelBannerKey = profileBannerKey,
                            onPixelBannerKeyChange = { profileBannerKey = it },
                            signedInEmail = signedInEmail,
                            role = profileRole,
                            onRoleChange = { profileRole = it },
                            isKids = isKidsProfile,
                            onKidsChange = { isKidsProfile = it },
                            pinHash = profilePinHash,
                            plainPin = profilePlainPin,
                            onPinChange = { hash, plain ->
                                profilePinHash = hash
                                profilePlainPin = plain
                            },
                            onContinue = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(2)
                                }
                            },
                            hazeState = hazeState,
                            isAmoled = isAmoledActive,
                        )

                        2 -> OnboardingPage3Regions(
                            selectedRegionPresets = selectedRegionPresets,
                            onToggleRegionPreset = { preset ->
                                selectedRegionPresets = ContentRegionPreset.toggleSelection(selectedRegionPresets, preset)
                            },
                            isAmoled = isAmoledActive,
                            onContinue = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(3)
                                }
                            },
                        )

                        3 -> OnboardingPage4Appearance(
                            selectedCardScale = selectedCardScale,
                            onCardScaleChanged = { selectedCardScale = it },
                            isAmoled = isAmoledActive,
                            onAmoledChanged = { enabled ->
                                isAmoledActive = enabled
                                coroutineScope.launch {
                                    preferencesRepository.setAmoledMode(enabled)
                                }
                            },
                            selectedGlassStyle = selectedGlassStyle,
                            onGlassStyleChanged = { style ->
                                selectedGlassStyle = style
                                coroutineScope.launch {
                                    preferencesRepository.setGlassStyle(style)
                                }
                            },
                            selectedRegionPresets = selectedRegionPresets,
                            previewItems = postersState.previewPosters,
                            isLoadingPosters = postersState.isLoading,
                            onContinue = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(4)
                                }
                            },
                            hazeState = hazeState,
                        )

                        4 -> OnboardingPage5PlaybackReady(
                            profileName = profileName,
                            selectedRegionPresets = selectedRegionPresets,
                            selectedCardScale = selectedCardScale,
                            isAmoled = isAmoledActive,
                            selectedGlassStyle = selectedGlassStyle,
                            selectedQuality = selectedQuality,
                            onQualityChanged = { selectedQuality = it },
                            autoPlayNext = autoPlayNext,
                            onAutoPlayNextChanged = { autoPlayNext = it },
                            wifiOnlyDownloads = wifiOnlyDownloads,
                            onWifiOnlyDownloadsChanged = { wifiOnlyDownloads = it },
                            isSubmitting = isSubmitting,
                            onEditStep = { page ->
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    navigateToPage(page)
                                }
                            },
                            onEnterSanctuary = {
                                executeDebounced {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    finishOnboarding()
                                }
                            },
                            hazeState = hazeState,
                        )
                    }
                }
            }

        }
    }
}

/**
 * PAGE 1: WELCOME
 * Full-bleed poster collage + crisp manifesto + Google / Guest actions.
 */
@Composable
private fun OnboardingPage1Welcome(
    isActive: Boolean,
    topRowPosters: List<ShowcasePosterItem> = ShowcaseRowTop,
    bottomRowPosters: List<ShowcasePosterItem> = ShowcaseRowBottom,
    isLoading: Boolean = false,
    onGetStarted: () -> Unit,
) {
    val windowDims = rememberWindowDimensions()
    val headlineStyle = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = if (windowDims.isCompactHeight) 32.sp else 40.sp,
        lineHeight = if (windowDims.isCompactHeight) 34.sp else 40.sp,
        letterSpacing = (-0.03).em,
        color = Color.White,
    )

    if (windowDims.isWideViewport) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing24),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                OnboardingPosterMarquee(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(EuthopiarRadii.pill)),
                    topRowItems = topRowPosters,
                    bottomRowItems = bottomRowPosters,
                    isLoading = isLoading,
                    isActive = isActive,
                    compact = windowDims.isCompactHeight,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = Dimens.spacing12),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_welcome_headline),
                        style = headlineStyle,
                        modifier = Modifier.semantics { heading() },
                    )

                    Spacer(modifier = Modifier.height(if (windowDims.isCompactHeight) Dimens.spacing8 else Dimens.spacing12))

                    Text(
                        text = stringResource(R.string.onboarding_welcome_caption),
                        style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                        modifier = Modifier.widthIn(max = 320.dp),
                    )

                    Spacer(modifier = Modifier.height(if (windowDims.isCompactHeight) Dimens.spacing16 else Dimens.spacing24))

                    Spacer(modifier = Modifier.height(Dimens.spacing12))

                    OnboardingWhitePillButton(
                        text = "Get started",
                        onClick = onGetStarted,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Spacer(modifier = Modifier.height(Dimens.spacing16))

        OnboardingPosterMarquee(
            modifier = Modifier.fillMaxWidth(),
            topRowItems = topRowPosters,
            bottomRowItems = bottomRowPosters,
            isLoading = isLoading,
            isActive = isActive,
            compact = windowDims.heightDp < 740.dp,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(bottom = Dimens.spacing24),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_welcome_headline),
                    style = headlineStyle,
                    modifier = Modifier.semantics { heading() },
                )

                Spacer(modifier = Modifier.height(Dimens.spacing12))

                Text(
                    text = stringResource(R.string.onboarding_welcome_caption),
                    style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                    modifier = Modifier.widthIn(max = 280.dp),
                )

                Spacer(modifier = Modifier.height(Dimens.spacing24))

                Spacer(modifier = Modifier.height(Dimens.spacing12))

                OnboardingWhitePillButton(
                    text = "Get started",
                    onClick = onGetStarted,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * PAGE 2: PROFILE CREATION
 * Full-screen profile creator reusing the exact fields, styling, validation, and crop/PIN dialogs
 * from the Settings Profile Studio experience.
 */
@Composable
private fun OnboardingPage2Profile(
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    avatarId: String,
    onAvatarIdChange: (String) -> Unit,
    pixelBannerKey: String?,
    onPixelBannerKeyChange: (String?) -> Unit,
    signedInEmail: String?,
    role: ProfileType,
    onRoleChange: (ProfileType) -> Unit,
    isKids: Boolean,
    onKidsChange: (Boolean) -> Unit,
    pinHash: String?,
    plainPin: String?,
    onPinChange: (String?, String?) -> Unit,
    onContinue: () -> Unit,
    hazeState: HazeState,
    isAmoled: Boolean,
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val reduceMotion = LocalReduceMotion.current
    val windowDims = rememberWindowDimensions()
    val profileManager = remember { ProfileManager.getInstance(context) }
    val entitlements = com.euthopiar.data.gifts.LocalEntitlements.current
    val unlockedGiftAvatars = remember(entitlements) {
        entitlements.unlockedAvatars().distinctBy { it.key.trim().lowercase() }
    }
    val unlockedPixelBanners = remember(entitlements) {
        entitlements.unlockedPixelBanners().distinctBy { it.key.trim().lowercase() }
    }
    val hasUnlockedSupporterCosmetics = unlockedGiftAvatars.isNotEmpty() || unlockedPixelBanners.isNotEmpty()

    var validationError by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var isNameFocused by remember { mutableStateOf(false) }
    var showPinCreator by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var roleDropdownExpanded by remember { mutableStateOf(false) }

    val isPinSet = !pinHash.isNullOrBlank() || !plainPin.isNullOrBlank()
    val enterNameError = stringResource(R.string.onboarding_profile_name_error)
    val loadImageError = stringResource(R.string.onboarding_profile_upload_error)

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = ImageCropUtils.loadBitmapFromUri(context, uri)
            if (bitmap != null) {
                uploadError = null
                pendingCropBitmap = bitmap
            } else {
                uploadError = loadImageError
            }
        }
    }

    val shakeOffset = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    fun validateAndProceed() {
        val trimmed = profileName.trim()
        if (trimmed.isEmpty()) {
            validationError = enterNameError
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (!reduceMotion) {
                coroutineScope.launch {
                    shakeOffset.snapTo(0f)
                    shakeOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.32f, stiffness = 620f),
                        initialVelocity = 1600f
                    )
                }
            }
            return
        }
        validationError = null
        focusManager.clearFocus()
        keyboardController?.hide()
        onContinue()
    }

    val allAvatarItems = defaultAvatarPresets
    val isCustomAvatarSelected = avatarId.startsWith("custom:")
    val headlineStyle = TextStyle(
        fontFamily = AppFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = if (windowDims.isCompactHeight) 32.sp else 40.sp,
        lineHeight = if (windowDims.isCompactHeight) 34.sp else 40.sp,
        letterSpacing = (-0.03).em,
        color = Color.White,
    )

    val avatarSection: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Live Composed Profile Preview Card (matching ProfileStudioSheet)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 104.dp)
                    .clip(ShapeCard)
                    .background(EuthopiarColors.SurfaceLow)
                    .border(
                        width = EuthopiarGlassTokens.HairlineWidth,
                        color = if (!pixelBannerKey.isNullOrBlank()) {
                            GoldAccent.copy(alpha = 0.36f)
                        } else {
                            EuthopiarGlassTokens.HairlineBorder
                        },
                        shape = ShapeCard
                    ),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!pixelBannerKey.isNullOrBlank()) {
                    Crossfade(
                        targetState = pixelBannerKey,
                        animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
                        label = "onboardingPreviewBanner",
                        modifier = Modifier.matchParentSize()
                    ) { key ->
                        com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                            bannerKey = key,
                            animate = true,
                            topScrimAlpha = 0.24f,
                            bottomScrimAlpha = 0.74f,
                            horizontalLeftScrimAlpha = 0.68f,
                            showBottomAccentHairline = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarWithThinRing(
                        avatarId = avatarId,
                        avatarSize = 58.dp,
                        ringGap = 3.dp,
                        ringBorderWidth = if (avatarId.startsWith("gift:")) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                        ringColor = if (avatarId.startsWith("gift:")) {
                            GoldAccent.copy(alpha = 0.65f)
                        } else {
                            Color.White.copy(alpha = 0.45f)
                        },
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = if (profileName.isBlank()) {
                                stringResource(R.string.onboarding_profile_preview_default)
                            } else {
                                profileName.trim()
                            },
                            style = AppTypography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 19.sp,
                                lineHeight = 23.sp,
                                color = if (profileName.isBlank()) EuthopiarColors.TextWhite42 else Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileGlassChip(
                                text = if (isKids) {
                                    stringResource(R.string.onboarding_profile_kids_chip)
                                } else {
                                    role.displayName
                                },
                                showLockIcon = isPinSet,
                            )
                            val activeBannerTitle = remember(pixelBannerKey) {
                                pixelBannerKey?.takeIf { it.isNotBlank() }?.let { key ->
                                    com.euthopiar.data.gifts.PixelArtCatalog.resolveBanner(key).title
                                }
                            }
                            if (!activeBannerTitle.isNullOrBlank()) {
                                Text(
                                    text = activeBannerTitle,
                                    style = AppGlassTypography.caption.copy(
                                        fontSize = 11.sp,
                                        color = EuthopiarColors.TextWhite72
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (hasUnlockedSupporterCosmetics) {
                Spacer(modifier = Modifier.height(Dimens.spacing12))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeM)
                        .background(EuthopiarColors.SurfaceLow)
                        .border(Dimens.HairlineWidth, GoldAccent.copy(alpha = 0.34f), ShapeM)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(GoldAccent)
                    )
                    val supporterReadyPrefix = stringResource(R.string.onboarding_profile_supporter_ready)
                    Text(
                        text = buildString {
                            append(supporterReadyPrefix)
                            if (!signedInEmail.isNullOrBlank()) {
                                append(" · ")
                                append(signedInEmail)
                            }
                        },
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite88
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing20))

            // Standard Avatars Horizontal Rail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_profile_avatars),
                        style = AppGlassTypography.sectionLabel,
                    )
                    Text(
                        text = "${allAvatarItems.size}",
                        style = AppGlassTypography.caption.tabularNumbers().copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite45
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            Spacer(modifier = Modifier.height(14.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                item(key = "onboarding_custom_photo") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(62.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCustomAvatarSelected) {
                                AvatarWithThinRing(
                                    avatarId = avatarId,
                                    avatarSize = 50.dp,
                                    ringGap = 3.dp,
                                    isSelected = true,
                                    showSelectedCheck = true,
                                    isAvatarOption = true,
                                    onClick = { galleryLauncher.launch("image/*") }
                                )
                            } else {
                                DashedCircleButton(
                                    size = 52.dp,
                                    iconSize = Dimens.iconM,
                                    contentDescription = stringResource(R.string.onboarding_profile_upload_desc),
                                    onClick = { galleryLauncher.launch("image/*") }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (isCustomAvatarSelected) {
                                stringResource(R.string.onboarding_profile_photo_change)
                            } else {
                                stringResource(R.string.onboarding_profile_photo_add)
                            },
                            style = AppGlassTypography.caption.copy(
                                fontSize = 10.sp,
                                color = if (isCustomAvatarSelected) Color.White else EuthopiarColors.TextWhite54
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                items(allAvatarItems, key = { it.id }) { preset ->
                    val isSelected = avatarId == preset.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(62.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AvatarWithThinRing(
                                avatarId = preset.id,
                                avatarSize = 50.dp,
                                ringGap = 3.dp,
                                isSelected = isSelected,
                                showSelectedCheck = true,
                                isAvatarOption = true,
                                onClick = {
                                    onAvatarIdChange(preset.id)
                                    validationError = null
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = if (isSelected) "Active" else "",
                            style = AppGlassTypography.caption.copy(
                                fontSize = 10.sp,
                                color = Color.White
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Collector Avatars Horizontal Rail (immediately shown for signed-in supporters)
            if (unlockedGiftAvatars.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(GoldAccent.copy(alpha = 0.85f))
                        )
                        Text(
                            text = stringResource(R.string.onboarding_profile_collector_avatars),
                            style = AppGlassTypography.sectionLabel
                        )
                        Text(
                            text = "${unlockedGiftAvatars.size}",
                            style = AppGlassTypography.caption.tabularNumbers().copy(
                                fontSize = 11.sp,
                                color = GoldAccent.copy(alpha = 0.85f)
                            )
                        )
                    }
                    Text(
                        text = stringResource(R.string.onboarding_profile_one_per_profile),
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            color = EuthopiarColors.TextWhite45
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(unlockedGiftAvatars, key = { it.key }) { gifted ->
                        val isSelected = avatarId == gifted.key
                        val wornByOther = profileManager.findProfileWearingAvatar(
                            avatarKey = gifted.key,
                            excludeProfileId = "default_user"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(68.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(62.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                AvatarWithThinRing(
                                    avatarId = gifted.key,
                                    avatarSize = 54.dp,
                                    ringGap = 3.dp,
                                    ringBorderWidth = if (isSelected) 2.dp else 0.75.dp,
                                    ringColor = if (wornByOther != null) {
                                        EuthopiarGlassTokens.HairlineBorder
                                    } else {
                                        GoldAccent.copy(alpha = 0.45f)
                                    },
                                    isSelected = isSelected,
                                    showSelectedCheck = true,
                                    isAvatarOption = true,
                                    modifier = Modifier.graphicsLayer {
                                        alpha = if (wornByOther != null && !isSelected) 0.72f else 1f
                                    },
                                    onClick = {
                                        onAvatarIdChange(gifted.key)
                                        validationError = null
                                    }
                                )
                                if (wornByOther != null && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(EuthopiarColors.Background)
                                            .border(0.75.dp, GoldAccent.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SwapHoriz,
                                            contentDescription = stringResource(R.string.onboarding_profile_worn_by, wornByOther.name),
                                            tint = GoldAccent,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = if (wornByOther != null) {
                                    stringResource(R.string.onboarding_profile_worn_by, wornByOther.name)
                                } else {
                                    gifted.label.replace("Premium Avatar ", "Edition ")
                                },
                                style = AppGlassTypography.caption.copy(
                                    fontSize = 10.sp,
                                    color = when {
                                        wornByOther != null -> GoldAccent.copy(alpha = 0.90f)
                                        isSelected -> Color.White
                                        else -> EuthopiarColors.TextWhite54
                                    }
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Panoramic Pixel Scenes Rail (immediately shown for signed-in supporters)
            if (unlockedPixelBanners.isNotEmpty()) {
                Spacer(modifier = Modifier.height(Dimens.spacing20))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(GoldAccent.copy(alpha = 0.85f))
                        )
                        Text(
                            text = stringResource(R.string.onboarding_profile_pixel_scenes),
                            style = AppGlassTypography.sectionLabel
                        )
                        Text(
                            text = "${unlockedPixelBanners.size}",
                            style = AppGlassTypography.caption.tabularNumbers().copy(
                                fontSize = 11.sp,
                                color = GoldAccent.copy(alpha = 0.85f)
                            )
                        )
                    }
                    val selectedBannerLabel = pixelBannerKey?.let { key ->
                        unlockedPixelBanners.firstOrNull { it.key == key }?.label
                            ?: com.euthopiar.data.gifts.PixelArtCatalog.resolveBanner(key).title
                    }
                    Text(
                        text = selectedBannerLabel ?: stringResource(R.string.onboarding_profile_none),
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (pixelBannerKey.isNullOrBlank()) {
                                EuthopiarColors.TextWhite45
                            } else {
                                GoldAccent.copy(alpha = 0.92f)
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item(key = "onboarding_none_banner") {
                        val noneSelected = pixelBannerKey.isNullOrBlank()
                        Column(
                            modifier = Modifier
                                .width(104.dp)
                                .clip(ShapeL)
                                .background(Color(0xFF101117))
                                .border(
                                    width = if (noneSelected) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                    color = if (noneSelected) Color.White else EuthopiarGlassTokens.HairlineBorder,
                                    shape = ShapeL
                                )
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = { onPixelBannerKeyChange(null) }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                                    .background(EuthopiarColors.SurfaceLow),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_profile_minimal),
                                    style = AppGlassTypography.caption.copy(
                                        fontSize = 11.sp,
                                        color = EuthopiarColors.TextWhite45
                                    )
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_profile_none),
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = if (noneSelected) Color.White else EuthopiarColors.TextWhite82
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (noneSelected) {
                                        stringResource(R.string.onboarding_profile_active)
                                    } else {
                                        stringResource(R.string.onboarding_profile_dark_chrome)
                                    },
                                    style = AppGlassTypography.caption.copy(
                                        fontSize = 10.sp,
                                        color = if (noneSelected) GoldAccent else EuthopiarColors.TextWhite45
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    items(unlockedPixelBanners, key = { it.key }) { slotItem ->
                        val isBannerSelected = pixelBannerKey == slotItem.key
                        val bannerOwner = profileManager.findProfileWearingCosmetic(
                            slot = "pixel_banner",
                            key = slotItem.key,
                            excludeProfileId = "default_user"
                        )
                        val bannerInfo = remember(slotItem.key) {
                            com.euthopiar.data.gifts.PixelArtCatalog.resolveBanner(slotItem.key)
                        }
                        Column(
                            modifier = Modifier
                                .width(216.dp)
                                .clip(ShapeL)
                                .background(Color(0xFF101117))
                                .border(
                                    width = if (isBannerSelected) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                    color = if (isBannerSelected) GoldAccent else EuthopiarGlassTokens.HairlineBorder,
                                    shape = ShapeL
                                )
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = { onPixelBannerKeyChange(slotItem.key) }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                            ) {
                                com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                                    bannerKey = slotItem.key,
                                    animate = isBannerSelected,
                                    topScrimAlpha = 0.08f,
                                    bottomScrimAlpha = 0.45f,
                                    horizontalLeftScrimAlpha = 0f,
                                    showBottomAccentHairline = false,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isBannerSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(GoldAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = stringResource(R.string.onboarding_profile_selected_scene_desc),
                                            tint = Color.Black,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = bannerInfo.title,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = if (isBannerSelected) Color.White else EuthopiarColors.TextWhite88
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isBannerSelected -> stringResource(R.string.onboarding_profile_active)
                                        bannerOwner != null -> stringResource(R.string.onboarding_profile_worn_by, bannerOwner.name)
                                        else -> stringResource(R.string.onboarding_profile_backdrop)
                                    },
                                    style = AppGlassTypography.caption.copy(
                                        fontSize = 10.sp,
                                        color = when {
                                            isBannerSelected -> GoldAccent
                                            bannerOwner != null -> GoldAccent.copy(alpha = 0.85f)
                                            else -> EuthopiarColors.TextWhite45
                                        }
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (!uploadError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                Text(
                    text = uploadError.orEmpty(),
                    style = AppGlassTypography.caption.copy(color = EuthopiarColors.DestructiveText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    val fieldsSection: @Composable () -> Unit = {
        val toggleView = LocalView.current
        Column(modifier = Modifier.fillMaxWidth()) {
            // Profile Name Input Field
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_profile_name_label),
                    style = AppGlassTypography.sectionLabel,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(Dimens.spacing8))
                Text(
                    text = stringResource(R.string.onboarding_counter_limit, profileName.length, 20),
                    style = AppTypography.labelSmall.tabularNumbers().copy(
                        fontWeight = FontWeight.Normal,
                        color = EuthopiarColors.TextWhite45,
                    ),
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            val fieldBorderColor by animateColorAsState(
                targetValue = when {
                    validationError != null -> EuthopiarColors.TextWhite72
                    isNameFocused -> Color.White.copy(alpha = 0.40f)
                    else -> EuthopiarColors.HairlineBorder
                },
                animationSpec = if (reduceMotion) snap() else tween(Motion.DurationExit, easing = Motion.EaseOutQuint),
                label = "nameFieldBorder"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = shakeOffset.value }
                    .height(Dimens.minTouchTarget)
                    .clip(ShapeM)
                    .background(OnboardingTokens.GlassFill)
                    .border(Dimens.HairlineWidth, fieldBorderColor, ShapeM)
                    .padding(horizontal = Dimens.spacing12),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (profileName.isEmpty()) {
                            Text(
                                text = stringResource(R.string.onboarding_profile_name_hint),
                                style = AppTypography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    color = EuthopiarColors.TextWhite42,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = profileName,
                            onValueChange = {
                                if (it.length <= 20) {
                                    onProfileNameChange(it)
                                    if (validationError != null) validationError = null
                                }
                            },
                            singleLine = true,
                            textStyle = AppTypography.bodyLarge.copy(
                                fontSize = 15.sp,
                                color = Color.White,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isNameFocused = it.isFocused },
                        )
                    }

                    AnimatedVisibility(
                        visible = profileName.isNotEmpty(),
                        enter = if (reduceMotion) fadeIn(snap()) else {
                            scaleIn(initialScale = 0.92f, animationSpec = EuthopiarMotionTokens.SpringMicro) +
                                fadeIn(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                        },
                        exit = if (reduceMotion) fadeOut(snap()) else {
                            scaleOut(targetScale = 0.92f) + fadeOut(tween(Motion.DurationMicro))
                        }
                    ) {
                        val clearTextLabel = stringResource(R.string.onboarding_clear_text)
                        val clearDesc = stringResource(R.string.onboarding_clear_desc)
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .pressable(
                                    scaleDown = 0.92f,
                                    onClickLabel = clearTextLabel,
                                    onClick = {
                                        onProfileNameChange("")
                                        validationError = null
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.spacing24)
                                    .clip(CircleShape)
                                    .background(EuthopiarColors.SurfacePressed),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = clearDesc,
                                    tint = EuthopiarColors.TextWhite72,
                                    modifier = Modifier.size(Dimens.iconS),
                                )
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = validationError.orEmpty(),
                    style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite72),
                    modifier = Modifier.padding(start = Dimens.spacing4),
                )
            }

            Spacer(modifier = Modifier.height(Dimens.spacing24))

            // Role Selection Field
            Text(
                text = stringResource(R.string.onboarding_profile_role_label),
                style = AppGlassTypography.sectionLabel,
            )

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            val chevronRotation by animateFloatAsState(
                targetValue = if (roleDropdownExpanded) 180f else 0f,
                animationSpec = if (reduceMotion) snap() else tween(Motion.DurationEnter, easing = Motion.EaseOutQuint),
                label = "chevronRot",
            )

            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.spacing56)
                        .clip(ShapeM)
                        .background(OnboardingTokens.GlassFill)
                        .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM)
                        .pressable(
                            scaleDown = 0.98f,
                            onClick = {
                                focusManager.clearFocus()
                                roleDropdownExpanded = !roleDropdownExpanded
                            }
                        )
                        .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = role.displayName,
                            style = AppTypography.bodyLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                lineHeight = 18.sp,
                                color = Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing2))
                        Text(
                            text = role.description,
                            style = AppGlassTypography.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(Dimens.spacing8))

                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.onboarding_profile_select_role_desc),
                        tint = EuthopiarColors.TextWhite72,
                        modifier = Modifier
                            .size(Dimens.iconM)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }

                if (roleDropdownExpanded) {
                    val dropdownAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
                    LaunchedEffect(roleDropdownExpanded, reduceMotion) {
                        if (reduceMotion) {
                            dropdownAnim.snapTo(1f)
                        } else {
                            dropdownAnim.snapTo(0f)
                            dropdownAnim.animateTo(1f, animationSpec = EuthopiarMotionTokens.SpringDialogScale)
                        }
                    }

                    Popup(
                        alignment = Alignment.TopStart,
                        offset = IntOffset(0, with(LocalDensity.current) { 60.dp.roundToPx() }),
                        onDismissRequest = { roleDropdownExpanded = false },
                        properties = PopupProperties(focusable = true),
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 440.dp)
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val p = dropdownAnim.value
                                    val s = EuthopiarMotionTokens.PopoverInitialScale +
                                        (1f - EuthopiarMotionTokens.PopoverInitialScale) * p
                                    scaleX = s
                                    scaleY = s
                                    alpha = p
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                }
                                .euthopiarGlassCard(
                                    shape = ShapeM,
                                    useSpecularBrush = true
                                )
                                .padding(vertical = Dimens.spacing4),
                        ) {
                            Column {
                                ProfileType.entries.forEachIndexed { index, option ->
                                    val isSelected = role == option
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                            .pressable(
                                                scaleDown = 0.98f,
                                                onClick = {
                                                    onRoleChange(option)
                                                    onKidsChange(option == ProfileType.KIDS)
                                                    roleDropdownExpanded = false
                                                }
                                            )
                                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.displayName,
                                                style = AppTypography.bodyLarge.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 15.sp,
                                                    color = Color.White,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = option.description,
                                                style = AppGlassTypography.caption,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(Dimens.spacing12))
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = stringResource(R.string.onboarding_selected_desc),
                                                    tint = EuthopiarColors.TextDark,
                                                    modifier = Modifier.size(Dimens.iconXS),
                                                )
                                            }
                                        }
                                    }

                                    if (index < ProfileType.entries.size - 1) {
                                        HorizontalDivider(
                                            thickness = Dimens.HairlineWidth,
                                            color = EuthopiarColors.HairlineDivider,
                                            modifier = Modifier.padding(horizontal = Dimens.spacing12),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing24))

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            // Kids Profile Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .clip(ShapeM)
                    .pressable(
                        scaleDown = 0.98f,
                        onClick = {
                            toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            val next = !isKids
                            onKidsChange(next)
                            onRoleChange(if (next) ProfileType.KIDS else ProfileType.STANDARD)
                        }
                    )
                    .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.onboarding_profile_kids_title),
                        style = AppTypography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing2))
                    Text(
                        text = stringResource(R.string.onboarding_profile_kids_subtitle),
                        style = AppGlassTypography.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                ProfileGlassToggle(
                    checked = isKids,
                    onCheckedChange = { checked ->
                        toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        onKidsChange(checked)
                        onRoleChange(if (checked) ProfileType.KIDS else ProfileType.STANDARD)
                    },
                )
            }

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            // PIN Lock Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .clip(ShapeM)
                    .pressable(
                        scaleDown = 0.98f,
                        onClick = {
                            toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            if (!isPinSet) {
                                showPinCreator = true
                            } else {
                                onPinChange(null, null)
                            }
                        }
                    )
                    .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.onboarding_profile_pin_title),
                        style = AppTypography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            color = Color.White,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing2))
                    Text(
                        text = stringResource(R.string.onboarding_profile_pin_subtitle),
                        style = AppGlassTypography.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                ProfileGlassToggle(
                    checked = isPinSet,
                    onCheckedChange = { checked ->
                        toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        if (checked) {
                            showPinCreator = true
                        } else {
                            onPinChange(null, null)
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = isPinSet,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn() + expandVertically(),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut() + shrinkVertically(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Dimens.spacing12),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                ) {
                    ProfileGlassPill(
                        text = stringResource(R.string.onboarding_profile_change_pin),
                        onClick = { showPinCreator = true },
                        visualHeight = Dimens.spacing32,
                        fontSize = 12,
                    )

                    ProfileGlassPill(
                        text = stringResource(R.string.onboarding_profile_remove_pin),
                        onClick = { onPinChange(null, null) },
                        visualHeight = Dimens.spacing32,
                        fontSize = 12,
                    )
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        if (windowDims.isWideViewport) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing96),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = Dimens.maxWideContentWidth)
                        .fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing32),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        Text(
                            text = stringResource(R.string.onboarding_profile_headline),
                            style = headlineStyle,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = stringResource(R.string.onboarding_profile_caption),
                            style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                        avatarSection()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        fieldsSection()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                ) {
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Text(
                        text = stringResource(R.string.onboarding_profile_headline),
                        style = headlineStyle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.onboarding_profile_caption),
                        style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing24))
                    avatarSection()
                    Spacer(modifier = Modifier.height(Dimens.spacing24))
                    fieldsSection()
                    Spacer(modifier = Modifier.height(Dimens.spacing96))
                }
            }
        }

        // Pinned Bottom White Pill Button with background fade scrim
        OnboardingPinnedBottomBar(
            buttonText = stringResource(R.string.onboarding_continue),
            isAmoled = isAmoled,
            onClick = ::validateAndProceed,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showPinCreator) {
        PinCreatorDialog(
            onDismissRequest = { showPinCreator = false },
            onPinConfirmed = { confirmedPin ->
                onPinChange(hashPin(confirmedPin), confirmedPin)
                showPinCreator = false
            },
        )
    }

    pendingCropBitmap?.let { bmp ->
        DetroitCircleCropDialog(
            sourceBitmap = bmp,
            onDismissRequest = { pendingCropBitmap = null },
            onCropConfirmed = { cropped ->
                val savedId = CustomAvatarRepository.saveCroppedAvatar(context, cropped)
                onAvatarIdChange(savedId)
                pendingCropBitmap = null
            },
        )
    }
}

@Composable
private fun rememberOnboardingHeadlineStyle(compactHeight: Boolean): TextStyle = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = if (compactHeight) 32.sp else 40.sp,
    lineHeight = if (compactHeight) 34.sp else 40.sp,
    letterSpacing = (-0.03).em,
    color = Color.White,
)

@Composable
private fun cardScaleDisplayLabel(mode: CardScaleMode): String = when (mode) {
    CardScaleMode.FLAGSHIP -> stringResource(R.string.onboarding_posters_large)
    CardScaleMode.BALANCED -> stringResource(R.string.onboarding_posters_balanced)
    CardScaleMode.COMPACT -> stringResource(R.string.onboarding_posters_compact)
}

@Composable
private fun glassStyleDisplayLabel(style: GlassStyle): String = when (style) {
    GlassStyle.LIQUID -> stringResource(R.string.onboarding_glass_liquid)
    GlassStyle.FROSTED -> stringResource(R.string.onboarding_glass_frosted)
}

@Composable
private fun qualityDisplayLabel(quality: String): String = when (quality) {
    "4K" -> stringResource(R.string.onboarding_quality_4k)
    "1080p" -> stringResource(R.string.onboarding_quality_1080p)
    "720p" -> stringResource(R.string.onboarding_quality_720p)
    else -> stringResource(R.string.onboarding_quality_auto)
}

@Composable
private fun RegionSelectionBadges(
    selectedRegionPresets: List<ContentRegionPreset>,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(EuthopiarColors.SurfaceElevated)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, CircleShape)
                .padding(horizontal = 10.dp, vertical = Dimens.spacing4),
        ) {
            Text(
                text = ContentRegionPreset.formatSelectionSummary(selectedRegionPresets),
                style = AppTypography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(EuthopiarColors.SurfaceSubtle)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDivider, CircleShape)
                .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
        ) {
            Text(
                text = stringResource(
                    R.string.onboarding_counter_limit,
                    selectedRegionPresets.size,
                    ContentRegionPreset.MAX_SELECTED_REGIONS,
                ),
                style = AppTypography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = EuthopiarColors.TextWhite72,
                ).tabularNumbers(),
                maxLines = 1,
            )
        }
    }
}

/**
 * PAGE 3: CONTENT REGIONS
 * Dedicated step for regional feed curation with category tabs and clean hairline cards.
 */
@Composable
private fun OnboardingPage3Regions(
    selectedRegionPresets: List<ContentRegionPreset>,
    onToggleRegionPreset: (ContentRegionPreset) -> Unit,
    isAmoled: Boolean,
    onContinue: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val windowDims = rememberWindowDimensions()
    val headlineStyle = rememberOnboardingHeadlineStyle(windowDims.isCompactHeight)
    val selectedDesc = stringResource(R.string.onboarding_selected_desc)

    var activeTab by remember { mutableStateOf(OnboardingRegionTab.POPULAR) }
    val displayedPresets = remember(activeTab) {
        when (activeTab) {
            OnboardingRegionTab.POPULAR -> listOf(
                ContentRegionPreset.GLOBAL,
                ContentRegionPreset.INDIA_ALL,
                ContentRegionPreset.NORTH_INDIA_HINDI,
                ContentRegionPreset.SOUTH_INDIA_TELUGU,
                ContentRegionPreset.UNITED_STATES,
                ContentRegionPreset.UNITED_KINGDOM,
                ContentRegionPreset.SOUTH_KOREA,
                ContentRegionPreset.JAPAN,
            )
            OnboardingRegionTab.INDIA -> listOf(
                ContentRegionPreset.INDIA_ALL,
                ContentRegionPreset.NORTH_INDIA_HINDI,
                ContentRegionPreset.SOUTH_INDIA_ALL,
                ContentRegionPreset.SOUTH_INDIA_TELUGU,
                ContentRegionPreset.SOUTH_INDIA_TAMIL,
                ContentRegionPreset.SOUTH_INDIA_MALAYALAM,
                ContentRegionPreset.SOUTH_INDIA_KANNADA,
            )
            OnboardingRegionTab.ASIA -> listOf(
                ContentRegionPreset.SOUTH_KOREA,
                ContentRegionPreset.JAPAN,
                ContentRegionPreset.CHINESE,
                ContentRegionPreset.THAILAND,
                ContentRegionPreset.INDONESIA,
            )
            OnboardingRegionTab.EUROPE -> listOf(
                ContentRegionPreset.UNITED_KINGDOM,
                ContentRegionPreset.SPAIN,
                ContentRegionPreset.FRANCE,
                ContentRegionPreset.GERMANY,
                ContentRegionPreset.ITALY,
                ContentRegionPreset.NORDIC,
                ContentRegionPreset.TURKEY,
            )
            OnboardingRegionTab.AMERICAS_MENA -> listOf(
                ContentRegionPreset.UNITED_STATES,
                ContentRegionPreset.SPANISH_LATAM,
                ContentRegionPreset.BRAZIL,
                ContentRegionPreset.ARABIC_MENA,
            )
            OnboardingRegionTab.ALL -> ContentRegionPreset.entries.toList()
        }
    }

    val atMaxRegions = selectedRegionPresets.size >= ContentRegionPreset.MAX_SELECTED_REGIONS

    val regionBrowserColumn: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
            ) {
                OnboardingRegionTab.entries.forEach { tab ->
                    val isTabSelected = activeTab == tab
                    val tabBg by animateColorAsState(
                        targetValue = if (isTabSelected) Color.White else EuthopiarColors.SurfaceSubtle,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro),
                        label = "regionTabBg_${tab.name}",
                    )
                    val tabTextColor by animateColorAsState(
                        targetValue = if (isTabSelected) EuthopiarColors.TextDark else EuthopiarColors.TextWhite72,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro),
                        label = "regionTabText_${tab.name}",
                    )
                    val tabLabel = when (tab) {
                        OnboardingRegionTab.POPULAR -> stringResource(R.string.onboarding_region_tab_popular)
                        OnboardingRegionTab.INDIA -> stringResource(R.string.onboarding_region_tab_india)
                        OnboardingRegionTab.ASIA -> stringResource(R.string.onboarding_region_tab_asia)
                        OnboardingRegionTab.EUROPE -> stringResource(R.string.onboarding_region_tab_europe)
                        OnboardingRegionTab.AMERICAS_MENA -> stringResource(R.string.onboarding_region_tab_americas_mena)
                        OnboardingRegionTab.ALL -> stringResource(R.string.onboarding_region_tab_all)
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .pressable(
                                scaleDown = 0.96f,
                                onClick = { activeTab = tab },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = Dimens.chipHeight)
                                .clip(ShapeS)
                                .background(tabBg)
                                .border(
                                    Dimens.HairlineWidth,
                                    if (isTabSelected) Color.White else EuthopiarColors.HairlineDivider,
                                    ShapeS,
                                )
                                .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tabLabel,
                                style = AppTypography.labelMedium.copy(
                                    fontWeight = if (isTabSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = tabTextColor,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            Column(
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { base ->
                        if (reduceMotion) base
                        else base.animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f))
                    },
            ) {
                displayedPresets.forEach { preset ->
                    val isSelected = preset in selectedRegionPresets
                    val isDisabled = atMaxRegions && !isSelected
                    val cardBg by animateColorAsState(
                        targetValue = if (isSelected) EuthopiarColors.SurfacePressed else OnboardingTokens.GlassFill,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationExit, easing = Motion.EaseOutQuint),
                        label = "regionCardBg_${preset.id}",
                    )
                    val cardBorder by animateColorAsState(
                        targetValue = if (isSelected) Color.White.copy(alpha = 0.50f) else EuthopiarColors.HairlineBorder,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationExit, easing = Motion.EaseOutQuint),
                        label = "regionCardBorder_${preset.id}",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isDisabled) 0.45f else 1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeM)
                            .background(cardBg)
                            .border(Dimens.HairlineWidth, cardBorder, ShapeM)
                            .then(
                                if (!isDisabled) {
                                    Modifier.pressable(
                                        scaleDown = 0.98f,
                                        onClick = { onToggleRegionPreset(preset) },
                                    )
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.spacing32)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) EuthopiarColors.SurfaceSelected else EuthopiarColors.SurfaceSubtle,
                                    CircleShape,
                                )
                                .border(
                                    Dimens.HairlineWidth,
                                    if (isSelected) EuthopiarColors.HairlineBorderActive else EuthopiarColors.HairlineDivider,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ContentRegionPreset.shortCode(preset),
                                style = AppTypography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                            )
                        }

                        Spacer(modifier = Modifier.width(Dimens.spacing12))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = AppTypography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Text(
                                text = preset.subtitle,
                                style = AppGlassTypography.caption.copy(
                                    color = if (isSelected) EuthopiarColors.TextWhite72 else EuthopiarColors.TextWhite54,
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.width(Dimens.spacing12))

                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else Color.Transparent)
                                .border(
                                    width = if (isSelected) 0.dp else Dimens.StrokeWidth,
                                    color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.30f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = if (reduceMotion) fadeIn(snap()) else {
                                    scaleIn(initialScale = 0.90f, animationSpec = EuthopiarMotionTokens.SpringMicro) +
                                        fadeIn(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                                },
                                exit = if (reduceMotion) fadeOut(snap()) else {
                                    scaleOut(targetScale = 0.90f) + fadeOut(tween(Motion.DurationMicro))
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = selectedDesc,
                                    tint = EuthopiarColors.TextDark,
                                    modifier = Modifier.size(Dimens.iconXS),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (windowDims.isWideViewport) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing96),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = Dimens.maxWideContentWidth)
                        .fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing32),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        Text(
                            text = stringResource(R.string.onboarding_regions_headline),
                            style = headlineStyle,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = stringResource(R.string.onboarding_regions_caption, ContentRegionPreset.MAX_SELECTED_REGIONS),
                            style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeL)
                                .background(OnboardingTokens.GlassFill)
                                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
                                .padding(Dimens.spacing16),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_regions_selected_label),
                                    style = AppGlassTypography.sectionLabel,
                                )
                                RegionSelectionBadges(selectedRegionPresets = selectedRegionPresets)
                            }
                            selectedRegionPresets.forEachIndexed { idx, preset ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = Dimens.HairlineWidth,
                                        color = EuthopiarColors.HairlineDivider,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                                ) {
                                    Text(
                                        text = ContentRegionPreset.shortCode(preset),
                                        style = AppTypography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = EuthopiarColors.TextWhite72,
                                        ),
                                    )
                                    Text(
                                        text = preset.displayName,
                                        style = AppTypography.bodyMedium.copy(color = Color.White),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        regionBrowserColumn()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                ) {
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Text(
                        text = stringResource(R.string.onboarding_regions_headline),
                        style = headlineStyle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.onboarding_regions_caption, ContentRegionPreset.MAX_SELECTED_REGIONS),
                        style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_regions_selected_label),
                            style = AppGlassTypography.sectionLabel,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(Dimens.spacing8))
                        RegionSelectionBadges(selectedRegionPresets = selectedRegionPresets)
                    }
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    regionBrowserColumn()
                    Spacer(modifier = Modifier.height(Dimens.spacing96))
                }
            }
        }

        OnboardingPinnedBottomBar(
            buttonText = stringResource(R.string.onboarding_continue),
            isAmoled = isAmoled,
            onClick = onContinue,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * PAGE 4: LOOK & FEEL
 * Focused visual studio with live interactive preview card plus Posters size, Theme, and Glass style controls.
 */
@Composable
private fun OnboardingPage4Appearance(
    selectedCardScale: CardScaleMode,
    onCardScaleChanged: (CardScaleMode) -> Unit,
    isAmoled: Boolean,
    onAmoledChanged: (Boolean) -> Unit,
    selectedGlassStyle: GlassStyle,
    onGlassStyleChanged: (GlassStyle) -> Unit,
    selectedRegionPresets: List<ContentRegionPreset>,
    onContinue: () -> Unit,
    hazeState: HazeState,
    previewItems: List<ShowcasePosterItem> = ShowcaseRowTop.take(5),
    isLoadingPosters: Boolean = false,
) {
    val windowDims = rememberWindowDimensions()
    val headlineStyle = rememberOnboardingHeadlineStyle(windowDims.isCompactHeight)

    val posterDescription = when (selectedCardScale) {
        CardScaleMode.FLAGSHIP -> stringResource(R.string.onboarding_posters_desc_large)
        CardScaleMode.BALANCED -> stringResource(R.string.onboarding_posters_desc_balanced)
        CardScaleMode.COMPACT -> stringResource(R.string.onboarding_posters_desc_compact)
    }
    val appearanceDescription = if (isAmoled) {
        stringResource(R.string.onboarding_theme_desc_amoled)
    } else {
        stringResource(R.string.onboarding_theme_desc_dark)
    }
    val glassDescription = when (selectedGlassStyle) {
        GlassStyle.LIQUID -> stringResource(R.string.onboarding_glass_desc_liquid)
        GlassStyle.FROSTED -> stringResource(R.string.onboarding_glass_desc_frosted)
    }

    val controlsColumn: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Posters Choice Block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing12),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_posters_title),
                    style = AppTypography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = posterDescription,
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing12))
                val largeLabel = stringResource(R.string.onboarding_posters_large)
                val balancedLabel = stringResource(R.string.onboarding_posters_balanced)
                val compactLabel = stringResource(R.string.onboarding_posters_compact)
                OnboardingSegmentedControl(
                    options = listOf(CardScaleMode.FLAGSHIP, CardScaleMode.BALANCED, CardScaleMode.COMPACT),
                    selectedOption = selectedCardScale,
                    onOptionSelected = onCardScaleChanged,
                    labelProvider = { mode ->
                        when (mode) {
                            CardScaleMode.FLAGSHIP -> largeLabel
                            CardScaleMode.BALANCED -> balancedLabel
                            CardScaleMode.COMPACT -> compactLabel
                        }
                    },
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                )
            }

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            // Theme Choice Block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing16),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_theme_title),
                    style = AppTypography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = appearanceDescription,
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing12))
                val darkLabel = stringResource(R.string.onboarding_theme_dark)
                val amoledLabel = stringResource(R.string.onboarding_theme_amoled)
                OnboardingSegmentedControl(
                    options = listOf(false, true),
                    selectedOption = isAmoled,
                    onOptionSelected = onAmoledChanged,
                    labelProvider = { isAmoledSelected ->
                        if (isAmoledSelected) amoledLabel else darkLabel
                    },
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                )
            }

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            // Glass Style Choice Block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing16),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_glass_title),
                    style = AppTypography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = glassDescription,
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing12))
                val liquidLabel = stringResource(R.string.onboarding_glass_liquid)
                val frostedLabel = stringResource(R.string.onboarding_glass_frosted)
                OnboardingSegmentedControl(
                    options = listOf(GlassStyle.LIQUID, GlassStyle.FROSTED),
                    selectedOption = selectedGlassStyle,
                    onOptionSelected = onGlassStyleChanged,
                    labelProvider = { style ->
                        when (style) {
                            GlassStyle.LIQUID -> liquidLabel
                            GlassStyle.FROSTED -> frostedLabel
                        }
                    },
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (windowDims.isWideViewport) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing96),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = Dimens.maxWideContentWidth)
                        .fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing32),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        Text(
                            text = stringResource(R.string.onboarding_look_headline),
                            style = headlineStyle,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = stringResource(R.string.onboarding_look_caption),
                            style = AppGlassTypography.caption,
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing16))
                        OnboardingLivePreviewCard(
                            cardScale = selectedCardScale,
                            isAmoled = isAmoled,
                            glassStyle = selectedGlassStyle,
                            hazeState = hazeState,
                            selectedRegionPresets = selectedRegionPresets,
                            previewItems = previewItems,
                            isLoading = isLoadingPosters,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        controlsColumn()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                ) {
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Text(
                        text = stringResource(R.string.onboarding_look_headline),
                        style = headlineStyle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.onboarding_look_caption),
                        style = AppGlassTypography.caption,
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing20))
                    OnboardingLivePreviewCard(
                        cardScale = selectedCardScale,
                        isAmoled = isAmoled,
                        glassStyle = selectedGlassStyle,
                        hazeState = hazeState,
                        selectedRegionPresets = selectedRegionPresets,
                        previewItems = previewItems,
                        isLoading = isLoadingPosters,
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    controlsColumn()
                    Spacer(modifier = Modifier.height(Dimens.spacing96))
                }
            }
        }

        OnboardingPinnedBottomBar(
            buttonText = stringResource(R.string.onboarding_continue),
            isAmoled = isAmoled,
            onClick = onContinue,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * PAGE 5: PLAYBACK & READY
 * Focused playback/download defaults alongside an interactive 1-tap editable setup summary.
 */
@Composable
private fun OnboardingPage5PlaybackReady(
    profileName: String,
    selectedRegionPresets: List<ContentRegionPreset>,
    selectedCardScale: CardScaleMode,
    isAmoled: Boolean,
    selectedGlassStyle: GlassStyle,
    selectedQuality: String,
    onQualityChanged: (String) -> Unit,
    autoPlayNext: Boolean,
    onAutoPlayNextChanged: (Boolean) -> Unit,
    wifiOnlyDownloads: Boolean,
    onWifiOnlyDownloadsChanged: (Boolean) -> Unit,
    isSubmitting: Boolean,
    onEditStep: (Int) -> Unit,
    onEnterSanctuary: () -> Unit,
    hazeState: HazeState,
) {
    val windowDims = rememberWindowDimensions()
    val headlineStyle = rememberOnboardingHeadlineStyle(windowDims.isCompactHeight)

    val qualityHelperText = when (selectedQuality) {
        "4K" -> stringResource(R.string.onboarding_quality_desc_4k)
        "1080p" -> stringResource(R.string.onboarding_quality_desc_1080p)
        "720p" -> stringResource(R.string.onboarding_quality_desc_720p)
        else -> stringResource(R.string.onboarding_quality_desc_auto)
    }

    val scaleLabel = cardScaleDisplayLabel(selectedCardScale)
    val themeLabel = if (isAmoled) {
        stringResource(R.string.onboarding_theme_amoled_short)
    } else {
        stringResource(R.string.onboarding_theme_dark)
    }
    val glassLabel = glassStyleDisplayLabel(selectedGlassStyle)
    val lookSummary = stringResource(R.string.onboarding_preview_meta_format, scaleLabel, themeLabel, glassLabel)
    val profileSummary = profileName.trim().ifEmpty { stringResource(R.string.onboarding_profile_default_name) }
    val regionsSummary = ContentRegionPreset.formatSelectionSummary(selectedRegionPresets)
    val qualitySummary = qualityDisplayLabel(selectedQuality)

    val playbackControlsColumn: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Streaming Quality Segmented Choice
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing12),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_quality_title),
                    style = AppTypography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        color = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = qualityHelperText,
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing12))
                val labelAuto = stringResource(R.string.onboarding_quality_auto)
                val label4k = stringResource(R.string.onboarding_quality_4k)
                val label1080 = stringResource(R.string.onboarding_quality_1080p)
                val label720 = stringResource(R.string.onboarding_quality_720p)
                OnboardingSegmentedControl(
                    options = OnboardingDefaults.QUALITY_OPTIONS,
                    selectedOption = selectedQuality,
                    onOptionSelected = onQualityChanged,
                    labelProvider = { option ->
                        when (option) {
                            "4K" -> label4k
                            "1080p" -> label1080
                            "720p" -> label720
                            else -> labelAuto
                        }
                    },
                    hazeState = hazeState,
                    isAmoled = isAmoled,
                )
            }

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            OnboardingPlaybackToggleRow(
                title = stringResource(R.string.onboarding_autoplay_title),
                subtitle = stringResource(R.string.onboarding_autoplay_subtitle),
                checked = autoPlayNext,
                onCheckedChange = onAutoPlayNextChanged,
            )

            HorizontalDivider(
                thickness = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineDivider,
            )

            OnboardingPlaybackToggleRow(
                title = stringResource(R.string.onboarding_wifi_only_title),
                subtitle = stringResource(R.string.onboarding_wifi_only_subtitle),
                checked = wifiOnlyDownloads,
                onCheckedChange = onWifiOnlyDownloadsChanged,
            )
        }
    }

    val summaryCard: @Composable () -> Unit = {
        OnboardingSetupSummaryCard(
            profileSummary = profileSummary,
            regionsSummary = regionsSummary,
            lookSummary = lookSummary,
            qualitySummary = qualitySummary,
            onEditStep = onEditStep,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (windowDims.isWideViewport) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing96),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = Dimens.maxWideContentWidth)
                        .fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing32),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        Text(
                            text = stringResource(R.string.onboarding_playback_headline),
                            style = headlineStyle,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = stringResource(R.string.onboarding_playback_caption),
                            style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                        summaryCard()
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        playbackControlsColumn()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing20, baseEnd = Dimens.spacing20, includeRailClearance = false),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                ) {
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Text(
                        text = stringResource(R.string.onboarding_playback_headline),
                        style = headlineStyle,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.onboarding_playback_caption),
                        style = AppGlassTypography.body.copy(color = EuthopiarColors.TextWhite54),
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    playbackControlsColumn()
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    summaryCard()
                    Spacer(modifier = Modifier.height(Dimens.spacing96))
                }
            }
        }

        OnboardingPinnedBottomBar(
            buttonText = stringResource(R.string.onboarding_enter_app),
            isAmoled = isAmoled,
            isLoading = isSubmitting,
            onClick = onEnterSanctuary,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun OnboardingPlaybackToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val toggleView = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .clip(ShapeM)
            .pressable(
                scaleDown = 0.98f,
                onClick = {
                    toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    onCheckedChange(!checked)
                },
            )
            .padding(horizontal = Dimens.spacing4, vertical = Dimens.spacing12),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(Dimens.spacing2))
            Text(
                text = subtitle,
                style = AppGlassTypography.caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        ProfileGlassToggle(
            checked = checked,
            onCheckedChange = { next ->
                toggleView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(next)
            },
        )
    }
}

@Composable
private fun OnboardingSetupSummaryCard(
    profileSummary: String,
    regionsSummary: String,
    lookSummary: String,
    qualitySummary: String,
    onEditStep: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(OnboardingTokens.GlassFill)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
            .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_summary_title),
            style = AppGlassTypography.sectionLabel,
        )
        Spacer(modifier = Modifier.height(Dimens.spacing8))

        OnboardingSetupSummaryRow(
            label = stringResource(R.string.onboarding_summary_profile),
            value = profileSummary,
            onClick = { onEditStep(1) },
        )
        HorizontalDivider(
            thickness = Dimens.HairlineWidth,
            color = EuthopiarColors.HairlineDivider,
        )
        OnboardingSetupSummaryRow(
            label = stringResource(R.string.onboarding_summary_regions),
            value = regionsSummary,
            onClick = { onEditStep(2) },
        )
        HorizontalDivider(
            thickness = Dimens.HairlineWidth,
            color = EuthopiarColors.HairlineDivider,
        )
        OnboardingSetupSummaryRow(
            label = stringResource(R.string.onboarding_summary_look),
            value = lookSummary,
            onClick = { onEditStep(3) },
        )
        HorizontalDivider(
            thickness = Dimens.HairlineWidth,
            color = EuthopiarColors.HairlineDivider,
        )
        OnboardingSetupSummaryRow(
            label = stringResource(R.string.onboarding_summary_quality),
            value = qualitySummary,
            onClick = null,
        )
    }
}

@Composable
private fun OnboardingSetupSummaryRow(
    label: String,
    value: String,
    onClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .clip(ShapeS)
            .then(
                if (onClick != null) {
                    Modifier.pressable(scaleDown = 0.98f, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = Dimens.spacing8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppGlassTypography.caption.copy(
                color = EuthopiarColors.TextWhite54,
            ),
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(Dimens.spacing12))
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = value,
                style = AppTypography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
            )
            if (onClick != null) {
                Text(
                    text = stringResource(R.string.onboarding_summary_edit),
                    style = AppTypography.labelSmall.copy(
                        color = EuthopiarColors.TextWhite45,
                    ),
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite45,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

/**
 * LIVE PREVIEW CARD
 * - Concentric geometry: `ShapeL` (20 dp) outer card, `12 dp` padding, `ShapeS` (8 dp) tiles & `ShapeM` (12 dp) mini navbar.
 * - GPU-only `graphicsLayer` scale transform on the poster strip (zero layout thrashing when switching sizes).
 * - GPU `graphicsLayer` sliding lens on the interactive mini navbar reflecting Liquid vs Frosted glass style live.
 */
@Composable
private fun OnboardingLivePreviewCard(
    cardScale: CardScaleMode,
    isAmoled: Boolean,
    glassStyle: GlassStyle,
    hazeState: HazeState,
    selectedRegionPresets: List<ContentRegionPreset> = listOf(ContentRegionPreset.GLOBAL),
    previewItems: List<ShowcasePosterItem> = ShowcaseRowTop.take(5),
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID

    val targetScaleFactor = when (cardScale) {
        CardScaleMode.FLAGSHIP -> 1.0f
        CardScaleMode.BALANCED -> 0.72f
        CardScaleMode.COMPACT -> 0.54f
    }
    val animatedScaleFactor by animateFloatAsState(
        targetValue = targetScaleFactor,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringSnappy,
        label = "miniPosterScaleFactor",
    )

    val scaleLabel = cardScaleDisplayLabel(cardScale)
    val themeLabel = if (isAmoled) {
        stringResource(R.string.onboarding_theme_amoled_short)
    } else {
        stringResource(R.string.onboarding_theme_dark)
    }
    val glassLabel = glassStyleDisplayLabel(glassStyle)

    val allPosters = if (previewItems.isNotEmpty()) previewItems else (ShowcaseRowTop + ShowcaseRowBottom)
    val offsetIndex = selectedRegionPresets.hashCode().and(0x7FFFFFFF) % allPosters.size.coerceAtLeast(1)
    val itemsToRender = remember(allPosters, offsetIndex) {
        if (allPosters.isEmpty()) emptyList()
        else (allPosters.drop(offsetIndex) + allPosters.take(offsetIndex)).take(5)
    }
    val previewAccessibilityDesc = stringResource(R.string.onboarding_preview_accessibility)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onboardingGlassSurface(
                shape = ShapeL,
                hazeState = hazeState,
                isAmoled = isAmoled,
                customFill = OnboardingTokens.GlassFill,
                fallbackFill = EuthopiarGlassTokens.fallbackFill(isAmoled),
                borderAlpha = 0.16f,
            )
            .padding(Dimens.spacing12)
            .clearAndSetSemantics { contentDescription = previewAccessibilityDesc },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_preview_title),
                        style = AppTypography.labelMedium.copy(
                            color = EuthopiarColors.TextWhite45,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            strokeWidth = Dimens.spacing2,
                            color = EuthopiarColors.TextWhite45,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(Dimens.spacing8))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ShapeS)
                            .background(EuthopiarColors.SurfaceElevated)
                            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS)
                            .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing2),
                    ) {
                        Text(
                            text = ContentRegionPreset.formatSelectionSummary(selectedRegionPresets),
                            style = AppTypography.labelSmall.copy(
                                color = EuthopiarColors.TextWhite88,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 116.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.onboarding_preview_meta_format, scaleLabel, themeLabel, glassLabel),
                        style = AppTypography.labelSmall.copy(
                            fontWeight = FontWeight.Normal,
                            color = EuthopiarColors.TextWhite54,
                        ).tabularNumbers(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))

            // Fixed 160 dp stage; GPU scales the poster row smoothly with zero relayout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(ShapeS),
                contentAlignment = Alignment.TopStart,
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .graphicsLayer {
                            scaleX = animatedScaleFactor
                            scaleY = animatedScaleFactor
                            transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0f)
                        },
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                    verticalAlignment = Alignment.Top,
                ) {
                    val previewPlaceholderBrush = remember {
                        Brush.verticalGradient(
                            0.0f to Color(0xFF1A1D26),
                            0.55f to Color(0xFF12141C),
                            1.0f to Color(0xFF0C0E14),
                        )
                    }
                    itemsToRender.forEach { item ->
                        Box(
                            modifier = Modifier
                                .size(width = 104.dp, height = 156.dp)
                                .clip(ShapeS)
                                .background(previewPlaceholderBrush)
                                .border(
                                    width = Dimens.HairlineWidth,
                                    color = EuthopiarColors.HairlineBorder,
                                    shape = ShapeS,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.posterUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.posterUrl)
                                        .crossfade(Motion.DurationEnter)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))

            // Interactive Mini Bottom Navigation Bar reflecting Liquid vs Frosted styling
            var activePreviewTab by remember { mutableIntStateOf(0) }
            val miniNavView = LocalView.current
            val previewTabs = listOf(
                EuthopiarIcons.Home.outlined to stringResource(R.string.onboarding_preview_tab_home),
                EuthopiarIcons.Search.outlined to stringResource(R.string.onboarding_preview_tab_search),
                EuthopiarIcons.Library.outlined to stringResource(R.string.onboarding_preview_tab_library),
                EuthopiarIcons.Profile.outlined to stringResource(R.string.onboarding_preview_tab_profile),
            )
            var miniTrackWidthPx by remember { mutableIntStateOf(0) }
            val miniLensIndex by animateFloatAsState(
                targetValue = activePreviewTab.toFloat(),
                animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringSnappy,
                label = "miniNavLensIndex",
            )
            val miniNavContainerBg = Color.White.copy(alpha = if (isLiquidGlass) 0.11f else 0.06f)
            val liquidSpecularBorderBrush = remember {
                Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = 0.36f),
                    0.5f to Color.White.copy(alpha = 0.14f),
                    1.0f to Color.White.copy(alpha = 0.24f),
                )
            }
            val liquidLensBrush = remember {
                Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.94f),
                    1.0f to Color.White.copy(alpha = 0.72f),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.spacing56)
                    .clip(ShapeM)
                    .background(miniNavContainerBg)
                    .then(
                        if (isLiquidGlass) {
                            Modifier.border(
                                width = Dimens.HairlineWidth,
                                brush = liquidSpecularBorderBrush,
                                shape = ShapeM,
                            )
                        } else {
                            Modifier.border(
                                width = Dimens.HairlineWidth,
                                color = EuthopiarColors.HairlineBorder,
                                shape = ShapeM,
                            )
                        },
                    )
                    .padding(Dimens.spacing4),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { miniTrackWidthPx = it.width },
                ) {
                    if (miniTrackWidthPx > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(1f / previewTabs.size)
                                .fillMaxHeight()
                                .graphicsLayer {
                                    val segW = miniTrackWidthPx.toFloat() / previewTabs.size
                                    translationX = if (isRtl) -(miniLensIndex * segW) else (miniLensIndex * segW)
                                }
                                .clip(ShapeS)
                                .then(
                                    if (isLiquidGlass) {
                                        Modifier
                                            .background(liquidLensBrush)
                                            .border(
                                                width = Dimens.HairlineWidth,
                                                color = Color.White.copy(alpha = 0.95f),
                                                shape = ShapeS,
                                            )
                                    } else {
                                        Modifier.background(Color.White.copy(alpha = 0.78f))
                                    },
                                ),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        previewTabs.forEachIndexed { index, (icon, label) ->
                            val isActive = activePreviewTab == index
                            val tabTextColor by animateColorAsState(
                                targetValue = if (isActive) EuthopiarColors.TextDark else EuthopiarColors.TextWhite72,
                                animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro),
                                label = "miniTabTextColor_$index",
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(Dimens.minTouchTarget)
                                    .clip(ShapeS)
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                    ) {
                                        miniNavView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                        activePreviewTab = index
                                    }
                                    .padding(horizontal = Dimens.spacing4),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing2),
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = tabTextColor,
                                        modifier = Modifier.size(Dimens.iconM),
                                    )
                                    Text(
                                        text = label,
                                        style = AppTypography.labelSmall.copy(
                                            fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                            color = tabTextColor,
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
