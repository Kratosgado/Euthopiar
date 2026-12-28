package com.euthopiar.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.data.profile.ProfileManager
import com.euthopiar.data.profile.ProfileType
import com.euthopiar.data.profile.UserProfile
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Screen 2: "Who's watching?" Profile Screen.
 * - Static subtle indigo radial wash (disabled in AMOLED, zero idle animation loops).
 * - GPU-only phased entrance (`EaseOutQuint`) honoring [LocalReduceMotion] and proper `dp.toPx()` conversion.
 */
@Composable
fun ProfileManagementSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val profileManager = remember { ProfileManager.getInstance(context) }
    val profiles by profileManager.profiles.collectAsState()
    val activeProfile by profileManager.activeProfile.collectAsState()
    val haptic = LocalHapticFeedback.current

    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    var editingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var pendingUnlockProfile by remember { mutableStateOf<UserProfile?>(null) }
    var profileToDelete by remember { mutableStateOf<UserProfile?>(null) }

    var enterTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        enterTriggered = true
    }

    val coroutineScope = rememberCoroutineScope()
    var isDismissing by remember { mutableStateOf(false) }

    fun animateDismiss() {
        if (isDismissing) return
        isDismissing = true
        coroutineScope.launch {
            if (!reduceMotion) {
                delay(Motion.DurationExit.toLong())
            }
            onDismiss()
        }
    }

    BackHandler {
        animateDismiss()
    }

    val exitAlpha by animateFloatAsState(
        targetValue = if (isDismissing) 0f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationExit, easing = Motion.EaseOutQuint),
        label = "sheetExitAlpha"
    )

    val headlineAlpha by animateFloatAsState(
        targetValue = if (enterTriggered || reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "headlineAlpha"
    )

    val heroProgress by animateFloatAsState(
        targetValue = if (enterTriggered || reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, delayMillis = 40, easing = Motion.EaseOutQuint),
        label = "heroProgress"
    )
    val heroScale = if (reduceMotion) 1f else (0.96f + 0.04f * heroProgress)

    val dockProgress by animateFloatAsState(
        targetValue = if (enterTriggered || reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, delayMillis = 80, easing = Motion.EaseOutQuint),
        label = "dockProgress"
    )
    val dockSlidePx = with(density) { Dimens.spacing16.toPx() }

    val backgroundColor = if (isAmoled) ProfileGlassTokens.AmoledBackground else ProfileGlassTokens.BaseDarkBackground
    val sheetHazeState = rememberHazeState()

    Dialog(
        onDismissRequest = ::animateDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.euthopiar.ui.components.RegisterSeparateOverlayWindow()
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer { alpha = exitAlpha }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(sheetHazeState)
                    .background(backgroundColor)
                    .then(
                        if (!isAmoled) {
                            Modifier.drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        0.00f to ProfileGlassTokens.HazeIndigoBlob.copy(alpha = 0.14f),
                                        0.35f to ProfileGlassTokens.HazeIndigoBlob.copy(alpha = 0.07f),
                                        0.70f to ProfileGlassTokens.HazeIndigoBlob.copy(alpha = 0.02f),
                                        1.00f to Color.Transparent,
                                        center = Offset(size.width * 0.50f, size.height * 0.40f),
                                        radius = size.width * 0.75f
                                    )
                                )
                            }
                        } else Modifier
                    )
            ) {
                val bgEntitlements = com.euthopiar.data.gifts.LocalEntitlements.current
                val activeBannerKey = activeProfile.equippedPixelBannerKey()
                val hasUnlockedBanner = !activeBannerKey.isNullOrBlank() &&
                    bgEntitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.PIXEL_BANNER, activeBannerKey)
                if (hasUnlockedBanner) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(230.dp)
                    ) {
                        com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                            bannerKey = activeBannerKey,
                            animate = true,
                            topScrimAlpha = 0.44f,
                            bottomScrimAlpha = 0.25f,
                            horizontalLeftScrimAlpha = 0.18f,
                            showBottomAccentHairline = false,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.48f to backgroundColor.copy(alpha = 0.32f),
                                        0.84f to backgroundColor.copy(alpha = 0.90f),
                                        1.0f to backgroundColor
                                    )
                                )
                        )
                    }
                }
            }
            val windowDims = rememberWindowDimensions()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // 1. Top Area: Centered headline "Who's watching?"
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false)
                        .padding(top = if (windowDims.isCompactHeight) Dimens.spacing12 else Dimens.spacing20),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = Dimens.maxContentWidth)
                            .fillMaxWidth()
                            .graphicsLayer { alpha = headlineAlpha },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Who's watching?",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = if (windowDims.isCompactHeight) 26.sp else 32.sp,
                                lineHeight = if (windowDims.isCompactHeight) 28.sp else 36.sp,
                                letterSpacing = (-0.02).sp,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing4))
                        Text(
                            text = "${profiles.size} of 5 profiles",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.5.sp,
                                color = EuthopiarColors.TextWhite54,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1
                        )
                    }
                }

                // 2. Center Focus Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing24, baseEnd = Dimens.spacing24, includeRailClearance = false),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = activeProfile,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None.togetherWith(ExitTransition.None)
                            } else {
                                (fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                                    scaleIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint), initialScale = 0.96f))
                                    .togetherWith(fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint)))
                            }
                        },
                        label = "HeroProfileCrossfade"
                    ) { currentProfile ->
                        if (windowDims.isCompactHeight) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing24),
                                modifier = Modifier.graphicsLayer {
                                    alpha = heroProgress
                                    scaleX = heroScale
                                    scaleY = heroScale
                                }
                            ) {
                                val sheetEntitlements = com.euthopiar.data.gifts.LocalEntitlements.current
                                val hasCompactCollectorStyle = (currentProfile.avatarId.startsWith("gift:") &&
                                    sheetEntitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.AVATAR_PRESET, currentProfile.avatarId)) ||
                                    (currentProfile.equippedPixelBannerKey()?.let { key ->
                                        sheetEntitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.PIXEL_BANNER, key)
                                    } == true)
                                Box(contentAlignment = Alignment.Center) {
                                    AvatarWithThinRing(
                                        avatarId = currentProfile.avatarId,
                                        avatarSize = 104.dp,
                                        ringGap = Dimens.spacing8,
                                        ringBorderWidth = if (hasCompactCollectorStyle) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                                        ringColor = if (hasCompactCollectorStyle) GoldAccent.copy(alpha = 0.55f) else EuthopiarGlassTokens.HairlineBorder,
                                        onClick = {
                                            editingProfile = currentProfile
                                            isCreatingNew = false
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 2.dp, bottom = 2.dp)
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF5F5F7))
                                            .border(2.5.dp, backgroundColor, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit profile",
                                            tint = Color(0xFF09090C),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = currentProfile.name,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 24.sp,
                                            lineHeight = 28.sp,
                                            letterSpacing = (-0.02).sp,
                                            color = Color.White
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(Dimens.spacing8))

                                    ProfileGlassChip(
                                        text = if (currentProfile.isKids) "Kids" else currentProfile.type.displayName,
                                        showLockIcon = currentProfile.isPinLocked
                                    )

                                    Spacer(modifier = Modifier.height(Dimens.spacing12))

                                    ProfileGlassPill(
                                        text = "Edit profile",
                                        icon = Icons.Outlined.Edit,
                                        visualHeight = Dimens.spacing40,
                                        horizontalPadding = Dimens.spacing20,
                                        fontSize = 13,
                                        onClick = {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            } catch (_: Exception) {}
                                            editingProfile = currentProfile
                                            isCreatingNew = false
                                        }
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.graphicsLayer {
                                    alpha = heroProgress
                                    scaleX = heroScale
                                    scaleY = heroScale
                                }
                            ) {
                                val sheetEntitlements = com.euthopiar.data.gifts.LocalEntitlements.current
                                val hasHeroCollectorStyle = (currentProfile.avatarId.startsWith("gift:") &&
                                    sheetEntitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.AVATAR_PRESET, currentProfile.avatarId)) ||
                                    (currentProfile.equippedPixelBannerKey()?.let { key ->
                                        sheetEntitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.PIXEL_BANNER, key)
                                    } == true)
                                Box(contentAlignment = Alignment.Center) {
                                    AvatarWithThinRing(
                                        avatarId = currentProfile.avatarId,
                                        avatarSize = 150.dp,
                                        ringGap = Dimens.spacing12,
                                        ringBorderWidth = if (hasHeroCollectorStyle) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                                        ringColor = if (hasHeroCollectorStyle) GoldAccent.copy(alpha = 0.55f) else EuthopiarGlassTokens.HairlineBorder,
                                        onClick = {
                                            editingProfile = currentProfile
                                            isCreatingNew = false
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 8.dp, bottom = 8.dp)
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF5F5F7))
                                            .border(3.dp, backgroundColor, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Edit profile",
                                            tint = Color(0xFF09090C),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(Dimens.spacing24))

                                Text(
                                    text = currentProfile.name,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 30.sp,
                                        lineHeight = 34.sp,
                                        letterSpacing = (-0.02).sp,
                                        color = Color.White
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(Dimens.spacing8))

                                ProfileGlassChip(
                                    text = if (currentProfile.isKids) "Kids" else currentProfile.type.displayName,
                                    showLockIcon = currentProfile.isPinLocked
                                )

                                Spacer(modifier = Modifier.height(Dimens.spacing20))

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProfileWhitePillButton(
                                        text = "Continue",
                                        onClick = {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            } catch (_: Exception) {}
                                            animateDismiss()
                                        }
                                    )
                                    ProfileGlassPill(
                                        text = "Edit profile",
                                        icon = Icons.Outlined.Edit,
                                        visualHeight = 44.dp,
                                        horizontalPadding = Dimens.spacing20,
                                        fontSize = 14,
                                        onClick = {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            } catch (_: Exception) {}
                                            editingProfile = currentProfile
                                            isCreatingNew = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Bottom Switcher Dock
                ProfileManagementBottomDock(
                    profiles = profiles,
                    activeProfile = activeProfile,
                    isAmoled = isAmoled,
                    reduceMotion = reduceMotion,
                    isCompactHeight = windowDims.isCompactHeight,
                    sheetHazeState = sheetHazeState,
                    dockProgress = dockProgress,
                    dockSlidePx = dockSlidePx,
                    onSelectProfile = { profile ->
                        if (profile.isPinLocked) {
                            pendingUnlockProfile = profile
                        } else {
                            profileManager.unlockProfile(profile.id)
                            profileManager.switchProfile(profile.id)
                        }
                    },
                    onAddProfile = {
                        editingProfile = null
                        isCreatingNew = true
                    },
                )
            }
        }
    }

    if (isCreatingNew || editingProfile != null) {
        ProfileStudioSheet(
            existingProfile = editingProfile,
            canDelete = editingProfile != null && profiles.size > 1 &&
                editingProfile?.type != ProfileType.ADMIN &&
                editingProfile?.id != "default_user" &&
                editingProfile?.id != "primary_profile",
            onDismiss = {
                editingProfile = null
                isCreatingNew = false
            },
            onSave = { name, avatarId, role, isKids, plainPin, pinHash, pixelBannerKey ->
                val baseCosmetics = editingProfile?.equippedCosmetics?.toMutableMap() ?: mutableMapOf()
                if (pixelBannerKey.isNullOrBlank()) {
                    baseCosmetics.remove("pixel_banner")
                } else {
                    baseCosmetics["pixel_banner"] = pixelBannerKey
                }
                if (editingProfile != null) {
                    val updated = editingProfile!!.copy(
                        name = name,
                        avatarId = avatarId,
                        avatarPresetId = avatarId,
                        type = role,
                        isKids = isKids,
                        pin = plainPin,
                        pinHash = pinHash,
                        isLocked = !pinHash.isNullOrBlank() || !plainPin.isNullOrBlank(),
                        equippedCosmetics = baseCosmetics
                    )
                    profileManager.updateProfile(updated)
                } else {
                    profileManager.addProfile(
                        name = name,
                        avatarPresetId = avatarId,
                        pin = plainPin,
                        pinHash = pinHash,
                        isKids = isKids,
                        type = role,
                        equippedCosmetics = baseCosmetics
                    )
                }
                editingProfile = null
                isCreatingNew = false
            },
            onDelete = {
                editingProfile?.let { prof ->
                    profileManager.deleteProfile(prof.id)
                }
                editingProfile = null
                isCreatingNew = false
            }
        )
    }

    pendingUnlockProfile?.let { targetProfile ->
        PinChallengeDialog(
            profile = targetProfile,
            onDismissRequest = { pendingUnlockProfile = null },
            onSuccess = {
                profileManager.unlockProfile(targetProfile.id)
                profileManager.switchProfile(targetProfile.id)
                pendingUnlockProfile = null
            }
        )
    }

    profileToDelete?.let { profile ->
        GlassConfirmDialog(
            title = "Delete this profile?",
            message = "Are you sure you want to delete profile \"${profile.name}\"? All history and watchlists associated with this profile will be permanently removed.",
            confirmText = "Delete",
            cancelText = "Keep",
            isDestructive = true,
            onConfirm = {
                profileManager.deleteProfile(profile.id)
                profileToDelete = null
            },
            onDismiss = { profileToDelete = null }
        )
    }
}

@Composable
private fun ProfileManagementBottomDock(
    profiles: List<UserProfile>,
    activeProfile: UserProfile,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    isCompactHeight: Boolean,
    sheetHazeState: dev.chrisbanes.haze.HazeState,
    dockProgress: Float,
    dockSlidePx: Float,
    onSelectProfile: (UserProfile) -> Unit,
    onAddProfile: () -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing16, baseEnd = Dimens.spacing16, includeRailClearance = false)
            .padding(bottom = if (isCompactHeight) Dimens.spacing12 else Dimens.spacing40)
            .graphicsLayer {
                translationY = (1f - dockProgress) * dockSlidePx
                alpha = dockProgress
            },
        contentAlignment = Alignment.Center
    ) {
        val dockScrollState = rememberScrollState()

        LaunchedEffect(activeProfile.id, profiles) {
            val selectedIndex = profiles.indexOfFirst { it.id == activeProfile.id }
            if (selectedIndex >= 0 && dockScrollState.maxValue > 0) {
                val itemPx = with(density) { 70.dp.toPx() }
                val targetScroll = (selectedIndex * itemPx - itemPx).coerceIn(0f, dockScrollState.maxValue.toFloat()).toInt()
                if (reduceMotion) {
                    dockScrollState.scrollTo(targetScroll)
                } else {
                    dockScrollState.animateScrollTo(targetScroll)
                }
            }
        }

        val fadeBgColor = if (isAmoled) ProfileGlassTokens.AmoledBackground else ProfileGlassTokens.BaseDarkBackground
        Box(
            modifier = Modifier
                .height(82.dp)
                .euthopiarGlassCard(
                    shape = RoundedCornerShape(41.dp),
                    hazeState = sheetHazeState,
                    useSpecularBrush = true
                )
                .drawWithContent {
                    drawContent()
                    if (dockScrollState.maxValue > 0) {
                        val fadeW = Dimens.spacing20.toPx()
                        if (dockScrollState.value > 0) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to fadeBgColor.copy(alpha = 0.80f),
                                    1f to Color.Transparent,
                                    startX = 0f,
                                    endX = fadeW
                                )
                            )
                        }
                        if (dockScrollState.value < dockScrollState.maxValue) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    1f to fadeBgColor.copy(alpha = 0.80f),
                                    startX = size.width - fadeW,
                                    endX = size.width
                                )
                            )
                        }
                    }
                }
                .padding(horizontal = Dimens.spacing16),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.horizontalScroll(dockScrollState),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                profiles.forEach { profile ->
                    val isSelected = profile.id == activeProfile.id

                    val avatarOpacity by animateFloatAsState(
                        targetValue = if (isSelected) 1.0f else 0.66f,
                        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationExit, easing = Motion.EaseOutQuint),
                        label = "dockAvatarOpacity_${profile.id}"
                    )
                    val avatarScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 0.96f,
                        animationSpec = if (reduceMotion) snap() else androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f),
                        label = "dockAvatarScale_${profile.id}"
                    )

                    Box(
                        modifier = Modifier
                            .size(Dimens.spacing56)
                            .semantics {
                                this.role = Role.Tab
                                this.selected = isSelected
                                this.contentDescription = "${profile.name}, ${if (isSelected) "selected" else "not selected"}"
                            }
                            .pressable(
                                scaleDown = 0.92f,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) {
                                        try {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        } catch (_: Exception) {}
                                        onSelectProfile(profile)
                                    }
                                }
                            )
                            .tvFocusable(shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.graphicsLayer {
                                alpha = avatarOpacity
                                scaleX = avatarScale
                                scaleY = avatarScale
                            },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AvatarWithThinRing(
                                    avatarId = profile.avatarId,
                                    avatarSize = 46.dp,
                                    ringGap = Dimens.spacing2,
                                    ringBorderWidth = if (isSelected) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                    ringColor = if (isSelected) Color.White else Color.Transparent,
                                    isSelected = isSelected
                                )

                                if (profile.isPinLocked) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(Dimens.spacing16)
                                            .clip(CircleShape)
                                            .background(ProfileGlassTokens.BaseDarkBackground)
                                            .border(ProfileGlassTokens.HairlineWidthDp, Color.White.copy(alpha = 0.25f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Locked",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .height(3.dp)
                                    .width(if (isSelected) 12.dp else 0.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }

                if (profiles.size < 5) {
                    DashedCircleButton(
                        size = Dimens.spacing56,
                        iconSize = Dimens.iconM,
                        contentDescription = "Add Profile",
                        onClick = {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } catch (_: Exception) {}
                            onAddProfile()
                        }
                    )
                }
            }
        }
    }
}
