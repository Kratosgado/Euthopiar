package com.euthopiar.ui.gifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.euthopiar.R
import com.euthopiar.core.BuildConfig as CoreBuildConfig
import com.euthopiar.core.gifts.CosmeticSanitizer
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.EntitlementSnapshot
import com.euthopiar.core.gifts.GiftApiException
import com.euthopiar.core.gifts.GiftEntitlement
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.GiftStatus
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.GiftRedeemOutcome
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.profile.ProfileManager
import com.euthopiar.data.profile.ProfileRepository
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarStickyHeaderBar
import com.euthopiar.ui.components.HeaderGlassActionButton
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.components.PrimaryButton
import com.euthopiar.ui.profile.AvatarWithThinRing
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.settings.components.OpenSettingsSectionHeader
import com.euthopiar.ui.settings.components.SettingsTokens
import com.euthopiar.ui.settings.components.settingsGlass
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarHeaderTokens
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveGlassSurface
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.animateLiquidPressProgress
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.liquidBackdropSource
import com.euthopiar.ui.theme.liquidButtonIconMotion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberActiveScreenLiquidBackdropController
import com.euthopiar.ui.theme.rememberLiquidPressState
import com.euthopiar.ui.theme.rememberWindowDimensions
import com.euthopiar.ui.theme.tabularNumbers
import com.euthopiar.ui.util.findActivity
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftBoxScreen(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onOpenSupportersWall: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val profileManager = remember(context) { ProfileManager.getInstance(context) }

    val session by syncManager.sessionFlow.collectAsState()
    val entitlements = LocalEntitlements.current
    val grants by giftManager.grants.collectAsState()
    val pendingCode by giftManager.pendingGiftCode.collectAsState()
    val isSyncing by giftManager.isSyncing.collectAsState()
    val clockTampered by giftManager.clockTamperDetected.collectAsState()
    val supportersWall by giftManager.supportersWall.collectAsState()
    val activeProfile by profileManager.activeProfile.collectAsState()
    val profiles by ProfileRepository.profiles.collectAsState()

    var codeInput by remember { mutableStateOf("") }
    var codeStatusMessage by remember { mutableStateOf<String?>(null) }
    var codeIsError by remember { mutableStateOf(false) }
    var isRedeeming by remember { mutableStateOf(false) }
    var redeemCodeExpanded by remember { mutableStateOf(false) }
    var hadPendingCode by remember { mutableStateOf(!pendingCode.isNullOrBlank()) }

    var bmacEmailInput by remember { mutableStateOf("") }
    var bmacIdInput by remember { mutableStateOf("") }
    var bmacStatusMessage by remember { mutableStateOf<String?>(null) }
    var bmacIsError by remember { mutableStateOf(false) }
    var isClaimingBmac by remember { mutableStateOf(false) }

    var equipDialogGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var choicePickerGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var quickEquipCosmetic by remember { mutableStateOf<UnlockedCosmeticItem?>(null) }
    var showBmacClaimDialog by remember { mutableStateOf(false) }
    var showSupportChooser by remember { mutableStateOf(false) }
    var pendingTransferConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    var unwrappingGrantId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (CoreBuildConfig.IS_SIDELOAD_BUILD && supportersWall == null) {
            giftManager.refreshSupportersWall(syncManager.giftClient)
        }
    }

    LaunchedEffect(pendingCode) {
        val saved = pendingCode
        if (!saved.isNullOrBlank()) {
            hadPendingCode = true
            if (codeInput.isBlank()) {
                codeInput = saved
            }
            redeemCodeExpanded = true
        } else if (hadPendingCode) {
            hadPendingCode = false
            codeInput = ""
        }
    }

    LaunchedEffect(session?.userId) {
        val uid = session?.userId
        if (!uid.isNullOrBlank()) {
            giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = false)
        }
    }

    fun startGoogleSignIn() {
        val hostActivity = activity
        if (hostActivity != null) {
            coroutineScope.launch {
                val signRes = syncManager.signInWithGoogle(hostActivity)
                if (signRes.isFailure) {
                    onShowMessage(signRes.exceptionOrNull()?.message ?: "Google sign-in failed")
                }
            }
        } else {
            onShowMessage("Sign in from Settings -> Google Account")
        }
    }

    fun refreshGifts() {
        val uid = session?.userId ?: return
        coroutineScope.launch {
            val res = giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = true)
            res.exceptionOrNull()?.let { err ->
                val code = (err as? GiftApiException)?.code ?: ""
                onShowMessage(GiftManager.humanizeGiftError(code, err.message))
            }
        }
    }

    fun submitCodeRedemption() {
        if (codeInput.isBlank() || isRedeeming) return
        val normalized = CosmeticSanitizer.normalizeGiftCode(codeInput)
        isRedeeming = true
        coroutineScope.launch {
            val outcome = giftManager.redeemCodeOrStash(
                giftClient = if (session != null) syncManager.giftClient else null,
                rawCode = normalized,
                currentUserId = session?.userId,
                offerGlobalEquipPrompt = false,
            )
            isRedeeming = false
            when (outcome) {
                is GiftRedeemOutcome.Redeemed -> {
                    codeInput = ""
                    codeIsError = false
                    codeStatusMessage = "Unlocked ${outcome.grant.title}!"
                    if (outcome.grant.hasPendingChoices) {
                        choicePickerGrant = outcome.grant
                    } else if (outcome.grant.hasEquippableCosmetics()) {
                        equipDialogGrant = outcome.grant
                    }
                }
                is GiftRedeemOutcome.StashedPendingSignIn -> {
                    codeIsError = false
                    codeStatusMessage = "Saved code ${outcome.normalizedCode}. Sign in with Google to claim it."
                }
                is GiftRedeemOutcome.Failed -> {
                    codeIsError = true
                    codeStatusMessage = outcome.message
                }
            }
        }
    }

    val unopenedGrants = remember(grants) {
        grants.filter { it.statusEnum == GiftStatus.UNOPENED }
    }
    val nowMs = remember(grants, entitlements) {
        maxOf(System.currentTimeMillis(), entitlements.verifiedAtMs)
    }
    val activeGrants = remember(grants, nowMs) {
        grants.filter { it.isCurrentlyEffective(nowMs) }
    }
    val pastGrants = remember(grants, nowMs) {
        grants.filter { it.statusEnum == GiftStatus.REVOKED || (it.statusEnum == GiftStatus.ACTIVE && !it.isCurrentlyEffective(nowMs)) }
    }

    val unlockedBanners = remember(entitlements) {
        entitlements.unlockedPixelBanners().distinctBy {
            CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key.trim().lowercase()
        }
    }
    val unlockedAvatars = remember(entitlements) {
        entitlements.unlockedAvatars().distinctBy {
            CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key.trim().lowercase()
        }
    }
    val unlockedAppIcons = remember(entitlements) {
        entitlements.unlockedAppIcons().distinctBy {
            CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key.trim().lowercase()
        }
    }
    val isSupporterOrCollector = entitlements.hasAnyCosmetics || activeGrants.isNotEmpty()

    val supportersTotal = (supportersWall?.membersCount ?: 0) + (supportersWall?.donatorsCount ?: 0)
    val supportersSummary = remember(supportersTotal) {
        if (supportersTotal > 0) "Supporters wall · $supportersTotal credited" else null
    }
    val currentSession = session
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val windowDims = rememberWindowDimensions()
    val density = LocalDensity.current
    val hazeState = remember { HazeState() }
    val ambientHazeState = remember { HazeState() }
    val giftBackdropController = rememberActiveScreenLiquidBackdropController()
    val scrollState = rememberScrollState()
    val screenBg = if (isAmoled) Color.Black else Color(0xFF06070B)

    val allCatalogAvatars = remember {
        PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty()
    }
    val ownedBannerKeys = remember(unlockedBanners) {
        unlockedBanners.map { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }.toSet()
    }
    val ownedAvatarKeys = remember(unlockedAvatars) {
        unlockedAvatars.map { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }.toSet()
    }
    val initialEquippedBannerKey = activeProfile.equippedPixelBannerKey()
        ?.takeIf { entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, it) }
        ?: unlockedBanners.firstOrNull()?.key
        ?: PixelArtCatalog.bundledBannerKeys.firstOrNull()
    val initialEquippedAvatarKey = activeProfile.avatarId
        .takeIf { it.startsWith("gift:") && entitlements.hasCosmetic(CosmeticSlot.AVATAR_PRESET, it) }
        ?: unlockedAvatars.firstOrNull()?.key
        ?: allCatalogAvatars.firstOrNull()?.key

    var previewBannerKey by remember(activeProfile.id, initialEquippedBannerKey) {
        mutableStateOf(initialEquippedBannerKey)
    }
    var previewAvatarKey by remember(activeProfile.id, initialEquippedAvatarKey) {
        mutableStateOf(initialEquippedAvatarKey)
    }
    var previewContextTab by remember { mutableIntStateOf(0) }
    var iconAccentOverride by remember { mutableStateOf<Color?>(null) }
    var previewSceneAccent by remember { mutableStateOf(GoldAccent) }
    var iconRefreshTick by remember { mutableIntStateOf(0) }

    val ownedAccent = remember(previewBannerKey, iconAccentOverride) {
        iconAccentOverride
            ?: previewBannerKey?.let { PixelArtCatalog.resolveBanner(it).accentColor }
            ?: GoldAccent
    }
    val targetAmbientAccent = if (isSupporterOrCollector) ownedAccent else previewSceneAccent
    val ambientAccent by animateColorAsState(
        targetValue = targetAmbientAccent,
        animationSpec = if (reduceMotion) snap() else tween(420, easing = Motion.EaseOutQuint),
        label = "giftScreenAmbientAccent"
    )
    val tintedPrimaryPillFill = lerp(Color.White, ambientAccent, 0.22f)

    val topBarHeight = EuthopiarHeaderTokens.barHeight(windowDims.isCompactHeight)
    val headerScrollFadePx = with(density) { 88.dp.toPx() }
    val headerGlassFraction by remember {
        derivedStateOf {
            EuthopiarHeaderTokens.smootherStep(scrollState.value.toFloat() / headerScrollFadePx)
        }
    }
    val showStickyBuyDock = !isSupporterOrCollector && CoreBuildConfig.IS_SIDELOAD_BUILD

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
    ) {
        // Outer source captures BOTH ambient gradient and scrolling content for the sticky header
        // (Haze for Frosted + AGSL LiquidBackdropController for Liquid Glass).
        // Inner sibling Box captures ONLY the ambient gradient into ambientHazeState so in-page cards never self-nest.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .liquidBackdropSource(giftBackdropController, active = giftBackdropController != null)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!isAmoled) Modifier.hazeSource(state = ambientHazeState) else Modifier)
                    .drawBehind {
                        drawRect(screenBg)
                        val boost = if (isAmoled) 0.78f else 1f
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to ambientAccent.copy(alpha = 0.20f * boost),
                                0.36f to ambientAccent.copy(alpha = 0.09f * boost),
                                0.72f to ambientAccent.copy(alpha = 0.025f * boost),
                                1.0f to Color.Transparent,
                                startY = 0f,
                                endY = 560.dp.toPx(),
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                0.0f to ambientAccent.copy(alpha = 0.24f * boost),
                                0.55f to ambientAccent.copy(alpha = 0.06f * boost),
                                1.0f to Color.Transparent,
                                center = Offset(size.width * 0.52f, 118.dp.toPx()),
                                radius = size.width * 1.05f
                            )
                        )
                    }
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top)
                        )
                    )
                    .navigationBarsPadding()
                    .adaptiveHorizontalSafePadding(baseStart = 16.dp, baseEnd = 16.dp, includeRailClearance = false)
                    .padding(
                        top = topBarHeight + 8.dp,
                        bottom = if (showStickyBuyDock) 112.dp else 28.dp
                    )
            ) {
                // Unopened Direct Drops (Always First — Upgraded Press-and-Hold Wax Seal Card)
                if (unopenedGrants.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Waiting to unwrap (${unopenedGrants.size})")
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        unopenedGrants.forEach { grant ->
                            UnopenedDropRevealCard(
                                grant = grant,
                                isUnwrapping = unwrappingGrantId == grant.id,
                                hazeState = if (!isAmoled) ambientHazeState else null,
                                onChooseRewards = { choicePickerGrant = grant },
                                onRequestUnwrap = {
                                    val uid = currentSession?.userId
                                    if (uid == null) {
                                        onShowMessage("Sign in with Google to open this gift.")
                                        return@UnopenedDropRevealCard
                                    }
                                    if (unwrappingGrantId != null) return@UnopenedDropRevealCard
                                    unwrappingGrantId = grant.id
                                    coroutineScope.launch {
                                        val res = giftManager.unboxGift(
                                            giftClient = syncManager.giftClient,
                                            grantId = grant.id,
                                            currentUserId = uid,
                                            offerGlobalEquipPrompt = false,
                                        )
                                        unwrappingGrantId = null
                                        res.fold(
                                            onSuccess = { opened ->
                                                if (opened.hasPendingChoices) {
                                                    choicePickerGrant = opened
                                                } else if (opened.hasEquippableCosmetics()) {
                                                    equipDialogGrant = opened
                                                } else {
                                                    onShowMessage("Unwrapped ${opened.title}")
                                                }
                                            },
                                            onFailure = { err ->
                                                val c = (err as? GiftApiException)?.code ?: ""
                                                if (c == "CHOICES_REQUIRED") {
                                                    choicePickerGrant = grant
                                                } else {
                                                    onShowMessage(GiftManager.humanizeGiftError(c, err.message))
                                                }
                                            },
                                        )
                                    }
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

        if (isSupporterOrCollector) {
            // STATE A — Interactive Living Product Showcase (Partial & Full Unlock)
            val resolvedPreviewBanner = previewBannerKey ?: initialEquippedBannerKey
            val resolvedPreviewAvatar = previewAvatarKey
                ?.let { key -> allCatalogAvatars.firstOrNull { it.key == key } ?: unlockedAvatars.firstOrNull { it.key == key } }
                ?: unlockedAvatars.firstOrNull()
                ?: allCatalogAvatars.firstOrNull()
            val normPrevBanner = resolvedPreviewBanner?.let { (CosmeticSanitizer.sanitizeCosmeticKey(it) ?: it).lowercase() }
            val normPrevAvatar = resolvedPreviewAvatar?.key?.let { (CosmeticSanitizer.sanitizeCosmeticKey(it) ?: it).lowercase() }
            val isBannerOwned = entitlements.hasAllCosmeticsAccess || (normPrevBanner != null && normPrevBanner in ownedBannerKeys)
            val isAvatarOwned = entitlements.hasAllCosmeticsAccess || (normPrevAvatar != null && normPrevAvatar in ownedAvatarKeys)
            val isBannerOnActive = resolvedPreviewBanner != null && activeProfile.equippedPixelBannerKey() == resolvedPreviewBanner
            val isAvatarOnActive = resolvedPreviewAvatar != null && activeProfile.avatarId == resolvedPreviewAvatar.key
            val bannerOtherOwner = resolvedPreviewBanner?.let { key ->
                if (isBannerOwned) ProfileRepository.findProfileWearingCosmetic(CosmeticSlot.PIXEL_BANNER.wireName, key, activeProfile.id) else null
            }
            val avatarOtherOwner = resolvedPreviewAvatar?.key?.let { key ->
                if (isAvatarOwned) ProfileRepository.findProfileWearingCosmetic(CosmeticSlot.AVATAR_PRESET.wireName, key, activeProfile.id) else null
            }
            val activeEquippedBanner = activeProfile.equippedPixelBannerKey()
                ?.takeIf { entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, it) }

            SupporterShowcaseHeroCard(
                activeProfileName = activeProfile.name,
                activeProfileAvatarId = activeProfile.avatarId,
                previewBannerKey = resolvedPreviewBanner,
                previewAvatarItem = resolvedPreviewAvatar,
                allAvatarsCatalog = (unlockedAvatars + allCatalogAvatars).distinctBy { it.key },
                isBannerOwned = isBannerOwned,
                isAvatarOwned = isAvatarOwned,
                isBannerOnActive = isBannerOnActive,
                isAvatarOnActive = isAvatarOnActive,
                bannerOtherOwnerName = bannerOtherOwner?.name,
                avatarOtherOwnerName = avatarOtherOwner?.name,
                contextTabIndex = previewContextTab,
                onContextTabChange = { previewContextTab = it },
                unlockedBannersCount = unlockedBanners.size,
                unlockedAvatarsCount = unlockedAvatars.size,
                unlockedAppIconsCount = unlockedAppIcons.size,
                entitlements = entitlements,
                userEmail = currentSession?.email,
                isSignedIn = currentSession != null,
                isSyncing = isSyncing,
                clockTampered = clockTampered,
                ambientAccent = ambientAccent,
                primaryPillFill = tintedPrimaryPillFill,
                reduceMotion = reduceMotion,
                scrollPxProvider = { scrollState.value.toFloat() },
                onRefreshClick = {
                    if (currentSession != null) refreshGifts() else startGoogleSignIn()
                },
                onCycleScene = {
                    val pool = if (entitlements.hasAllCosmeticsAccess) {
                        unlockedBanners.map { it.key }.ifEmpty { PixelArtCatalog.bundledBannerKeys }
                    } else {
                        PixelArtCatalog.bundledBannerKeys
                    }
                    if (pool.size > 1) {
                        val cur = pool.indexOf(resolvedPreviewBanner).coerceAtLeast(0)
                        iconAccentOverride = null
                        previewBannerKey = pool[(cur + 1) % pool.size]
                    }
                },
                onStagePrimaryAction = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    when {
                        // Locked preview -> open Support chooser (never inline tier list)
                        (resolvedPreviewBanner != null && !isBannerOwned) || (resolvedPreviewAvatar != null && !isAvatarOwned) -> {
                            showSupportChooser = true
                        }
                        // Owned on another profile -> open transfer confirmation dialog
                        bannerOtherOwner != null && !isBannerOnActive -> {
                            unlockedBanners.firstOrNull { it.key == resolvedPreviewBanner }?.let { quickEquipCosmetic = it }
                        }
                        avatarOtherOwner != null && !isAvatarOnActive -> {
                            unlockedAvatars.firstOrNull { it.key == resolvedPreviewAvatar?.key }?.let { quickEquipCosmetic = it }
                        }
                        // Owned & free -> equip live onto active profile immediately
                        else -> {
                            val didEquipBanner = resolvedPreviewBanner != null && !isBannerOnActive
                            val didEquipAvatar = resolvedPreviewAvatar != null && !isAvatarOnActive
                            if (didEquipBanner) {
                                ProfileRepository.equipCosmeticExclusive(
                                    activeProfile.id,
                                    CosmeticSlot.PIXEL_BANNER.wireName,
                                    resolvedPreviewBanner!!,
                                )
                            }
                            if (didEquipAvatar) {
                                ProfileRepository.equipCosmeticExclusive(
                                    activeProfile.id,
                                    CosmeticSlot.AVATAR_PRESET.wireName,
                                    resolvedPreviewAvatar!!.key,
                                )
                            }
                            val msg = when {
                                didEquipBanner && didEquipAvatar -> "Equipped look on ${activeProfile.name}"
                                didEquipBanner -> "Equipped ${PixelArtCatalog.resolveBanner(resolvedPreviewBanner!!).title} on ${activeProfile.name}"
                                didEquipAvatar -> "Equipped ${shortAvatarLabel(resolvedPreviewAvatar!!.label)} on ${activeProfile.name}"
                                else -> "Already equipped on ${activeProfile.name}"
                            }
                            onShowMessage(msg)
                        }
                    }
                },
            )

            // A2. Kinetic Interactive Wardrobe (spring icon shelf, uncropped scenes w/ Owned/All toggle, swipeable companion deck, portraits)
            GiftBoxUnlockedWardrobeSection(
                unlockedBanners = unlockedBanners,
                unlockedAvatars = unlockedAvatars,
                unlockedAppIcons = unlockedAppIcons,
                entitlements = entitlements,
                profiles = profiles,
                activeProfile = activeProfile,
                activeEquippedBannerKey = activeEquippedBanner,
                previewBannerKey = resolvedPreviewBanner,
                previewAvatarKey = resolvedPreviewAvatar?.key,
                ambientAccent = ambientAccent,
                primaryPillFill = tintedPrimaryPillFill,
                reduceMotion = reduceMotion,
                iconRefreshTick = iconRefreshTick,
                onPreviewBanner = { key ->
                    iconAccentOverride = null
                    previewBannerKey = key
                    previewContextTab = 0
                },
                onPreviewAvatar = { key ->
                    previewAvatarKey = key
                    previewContextTab = 0
                },
                onPreviewIconAccent = { accent ->
                    iconAccentOverride = accent
                },
                onApplyIcon = { spec ->
                    val ok = com.euthopiar.data.icons.AppIconManager.applyAppIcon(context, spec.id)
                    if (ok) {
                        iconRefreshTick++
                        onShowMessage("Switched app icon to ${spec.label}")
                    } else {
                        onShowMessage("${spec.label} isn't available on this build")
                    }
                },
                onQuickEquip = { quickEquipCosmetic = it },
                onUpgradeClick = { showSupportChooser = true },
            )

            // A3. Quiet Upgrade Card
            if (CoreBuildConfig.IS_SIDELOAD_BUILD && !entitlements.hasAllCosmeticsAccess) {
                GiftBoxQuietUpgradeCard(
                    ambientHazeState = ambientHazeState,
                    ambientAccent = ambientAccent,
                    primaryPillFill = tintedPrimaryPillFill,
                    onUpgradeClick = { showSupportChooser = true },
                )
            }

            // A4. Active Passes
            if (activeGrants.isNotEmpty()) {
                GiftBoxActivePassesSection(
                    activeGrants = activeGrants,
                    unlockedBannersCount = unlockedBanners.size,
                    unlockedAvatarsCount = unlockedAvatars.size,
                    unlockedAppIconsCount = unlockedAppIcons.size,
                    ambientHazeState = ambientHazeState,
                    onEquipGrant = { equipDialogGrant = it },
                )
            }

            // A5. Unified Utilities & Community Card
            Spacer(modifier = Modifier.height(Dimens.spacing16))
            GiftBoxSupporterUtilitiesCard(
                ambientHazeState = ambientHazeState,
                redeemCodeExpanded = redeemCodeExpanded,
                onToggleRedeemExpanded = { redeemCodeExpanded = !redeemCodeExpanded },
                codeInput = codeInput,
                onCodeInputChange = {
                    codeInput = it.uppercase()
                    codeStatusMessage = null
                },
                codeStatusMessage = codeStatusMessage,
                codeIsError = codeIsError,
                isRedeeming = isRedeeming,
                onRedeemClick = ::submitCodeRedemption,
                supportersTotal = supportersTotal,
                onOpenClaimDialog = { showBmacClaimDialog = true },
                onOpenSupportersWall = onOpenSupportersWall,
                onOpenSupportChooser = { showSupportChooser = true },
            )
        } else {
            // STATE B — Non-Supporter Mode

            // B1. Pending Code Callout
            val activePendingCode = pendingCode
            if (currentSession == null && !activePendingCode.isNullOrBlank()) {
                GiftBoxPendingCodeCallout(
                    pendingCode = activePendingCode,
                    ambientHazeState = ambientHazeState,
                    ambientAccent = ambientAccent,
                    onSignInClick = ::startGoogleSignIn,
                )
                Spacer(modifier = Modifier.height(Dimens.spacing16))
            }

            // B2. Flagship Compact V2-A Obsidian Keynote Stage
            if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
                SupporterCosmeticsPreviewCard(
                    previewProfileName = activeProfile.name,
                    supportersSummary = supportersSummary,
                    onSupportClick = { showSupportChooser = true },
                    userEmail = currentSession?.email,
                    onViewSupportersClick = onOpenSupportersWall,
                    onClaimOrTransferClick = { showBmacClaimDialog = true },
                    hazeState = if (!isAmoled) ambientHazeState else null,
                    showEmbeddedCta = false,
                    onActiveSceneAccentChange = { previewSceneAccent = it },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // B3. Single Unified Account & Claim Card
            GiftBoxNonSupporterAccountCard(
                userEmail = currentSession?.email,
                isSignedIn = currentSession != null,
                clockTampered = clockTampered,
                ambientHazeState = ambientHazeState,
                ambientAccent = ambientAccent,
                onSignInClick = ::startGoogleSignIn,
                redeemCodeExpanded = redeemCodeExpanded,
                onToggleRedeemExpanded = { redeemCodeExpanded = !redeemCodeExpanded },
                codeInput = codeInput,
                onCodeInputChange = {
                    codeInput = it.uppercase()
                    codeStatusMessage = null
                },
                codeStatusMessage = codeStatusMessage,
                codeIsError = codeIsError,
                isRedeeming = isRedeeming,
                onRedeemClick = ::submitCodeRedemption,
                onOpenClaimDialog = { showBmacClaimDialog = true },
            )
        }

        // Past & Ended (Both States)
        if (pastGrants.isNotEmpty()) {
            GiftBoxPastGrantsSection(pastGrants = pastGrants)
        }
        }
        }

        GiftBoxStickyTopBar(
            headerGlassFraction = headerGlassFraction,
            hazeState = hazeState,
            giftBackdropController = giftBackdropController,
            isSignedIn = currentSession != null,
            isSyncing = isSyncing,
            reduceMotion = reduceMotion,
            onBack = onBack,
            onRefresh = ::refreshGifts,
        )

        GiftBoxStickyUnlockDock(
            visible = showStickyBuyDock,
            reduceMotion = reduceMotion,
            screenBg = screenBg,
            ambientAccent = ambientAccent,
            onSupportClick = { showSupportChooser = true },
        )
    }

    equipDialogGrant?.let { grant ->
        PostUnboxEquipDialog(
            grant = grant,
            onDismiss = { equipDialogGrant = null },
            onEquippedFeedback = onShowMessage,
        )
    }

    val activeUid = session?.userId
    choicePickerGrant?.let { grant ->
        if (!activeUid.isNullOrBlank()) {
            TierChoicePickerDialog(
                grant = grant,
                userId = activeUid,
                onDismiss = { choicePickerGrant = null },
                onFinalized = { unlockedGrant ->
                    choicePickerGrant = null
                    equipDialogGrant = unlockedGrant
                },
            )
        }
    }

    quickEquipCosmetic?.let { item ->
        QuickCosmeticEquipDialog(
            cosmetic = item,
            onDismiss = {
                quickEquipCosmetic = null
                iconRefreshTick++
            },
            onEquippedFeedback = onShowMessage,
        )
    }

    if (showSupportChooser) {
        SupportProviderChooserDialog(
            userEmail = session?.email,
            onDismiss = { showSupportChooser = false },
            onShowMessage = onShowMessage,
        )
    }

    if (showBmacClaimDialog) {
        BmacReceiptClaimDialog(
            isSignedIn = currentSession != null,
            userEmail = currentSession?.email,
            emailInput = bmacEmailInput,
            idInput = bmacIdInput,
            statusMessage = bmacStatusMessage,
            isError = bmacIsError,
            isClaiming = isClaimingBmac,
            onEmailChange = {
                bmacEmailInput = it
                bmacStatusMessage = null
            },
            onIdChange = {
                bmacIdInput = it
                bmacStatusMessage = null
            },
            onSignInClick = ::startGoogleSignIn,
            onSubmitClaim = {
                val uid = currentSession?.userId ?: return@BmacReceiptClaimDialog
                if (bmacEmailInput.isBlank() || bmacIdInput.isBlank() || isClaimingBmac) return@BmacReceiptClaimDialog
                val emailToSubmit = bmacEmailInput
                val idToSubmit = bmacIdInput
                isClaimingBmac = true
                bmacStatusMessage = null
                coroutineScope.launch {
                    val res = giftManager.claimBmacSupport(
                        giftClient = syncManager.giftClient,
                        bmacEmail = emailToSubmit,
                        supportId = idToSubmit,
                        currentUserId = uid,
                        offerGlobalEquipPrompt = false,
                    )
                    isClaimingBmac = false
                    res.fold(
                        onSuccess = { grant ->
                            bmacEmailInput = ""
                            bmacIdInput = ""
                            bmacIsError = false
                            bmacStatusMessage = null
                            showBmacClaimDialog = false
                            onShowMessage("Linked ${grant.title}!")
                            if (grant.hasPendingChoices) {
                                choicePickerGrant = grant
                            } else if (grant.hasEquippableCosmetics()) {
                                equipDialogGrant = grant
                            }
                        },
                        onFailure = { err ->
                            val c = (err as? GiftApiException)?.code ?: ""
                            if (c == "CLAIM_OWNED_BY_OTHER_ACCOUNT") {
                                bmacStatusMessage = null
                                showBmacClaimDialog = false
                                pendingTransferConfirm = emailToSubmit to idToSubmit
                            } else {
                                bmacIsError = true
                                bmacStatusMessage = GiftManager.humanizeGiftError(c, err.message)
                            }
                        },
                    )
                }
            },
            onDismiss = {
                if (!isClaimingBmac) {
                    showBmacClaimDialog = false
                }
            },
        )
    }

    pendingTransferConfirm?.let { (transferEmail, transferId) ->
        EuthopiarGlassDialog(
            title = "Shift Supporter Perks Here?",
            message = "This supporter membership or donation is currently active on another Google account. Shifting it to this account will immediately move those perks and supporter cosmetics here (7-day transfer cooldown applies).",
            confirmText = if (isClaimingBmac) "Transferring..." else "Move Perks Here",
            dismissText = "Cancel",
            isDestructive = false,
            onConfirm = {
                val uid = session?.userId ?: return@EuthopiarGlassDialog
                pendingTransferConfirm = null
                isClaimingBmac = true
                coroutineScope.launch {
                    val res = giftManager.claimBmacSupport(
                        giftClient = syncManager.giftClient,
                        bmacEmail = transferEmail,
                        supportId = transferId,
                        currentUserId = uid,
                        confirmTransfer = true,
                        offerGlobalEquipPrompt = false,
                    )
                    isClaimingBmac = false
                    res.fold(
                        onSuccess = { shiftedGrant ->
                            bmacEmailInput = ""
                            bmacIdInput = ""
                            bmacIsError = false
                            bmacStatusMessage = null
                            onShowMessage("Moved ${shiftedGrant.title} to this account!")
                            if (shiftedGrant.hasPendingChoices) {
                                choicePickerGrant = shiftedGrant
                            } else if (shiftedGrant.hasEquippableCosmetics()) {
                                equipDialogGrant = shiftedGrant
                            }
                        },
                        onFailure = { err ->
                            val c = (err as? GiftApiException)?.code ?: ""
                            onShowMessage(GiftManager.humanizeGiftError(c, err.message))
                        },
                    )
                }
            },
            onDismiss = { pendingTransferConfirm = null },
        )
    }
}

@Composable
private fun GiftBoxUnlockedWardrobeSection(
    unlockedBanners: List<UnlockedCosmeticItem>,
    unlockedAvatars: List<UnlockedCosmeticItem>,
    unlockedAppIcons: List<UnlockedCosmeticItem> = emptyList(),
    entitlements: EntitlementSnapshot,
    profiles: List<com.euthopiar.data.profile.UserProfile>,
    activeProfile: com.euthopiar.data.profile.UserProfile,
    activeEquippedBannerKey: String?,
    previewBannerKey: String?,
    previewAvatarKey: String?,
    ambientAccent: Color,
    primaryPillFill: Color,
    reduceMotion: Boolean,
    iconRefreshTick: Int = 0,
    onPreviewBanner: (String) -> Unit,
    onPreviewAvatar: (String) -> Unit,
    onPreviewIconAccent: (Color) -> Unit,
    onApplyIcon: (com.euthopiar.data.icons.AppIconOption) -> Unit,
    @Suppress("UNUSED_PARAMETER") onQuickEquip: (UnlockedCosmeticItem) -> Unit,
    onUpgradeClick: () -> Unit = {},
) {
    val iconCtx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val allCatalogBanners = remember { PixelArtCatalog.bundledBannerKeys }
    val allCatalogAvatars = remember {
        PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty()
    }
    val ownedBannerKeys = remember(unlockedBanners) {
        unlockedBanners.map { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }.toSet()
    }
    val ownedAvatarKeys = remember(unlockedAvatars) {
        unlockedAvatars.map { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }.toSet()
    }
    val ownedIconKeys = remember(unlockedAppIcons) {
        unlockedAppIcons.map { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }.toSet()
    }
    val isFullLibrary = entitlements.hasAllCosmeticsAccess ||
        (allCatalogBanners.isNotEmpty() && unlockedBanners.size >= allCatalogBanners.size)
    val slabShape = RoundedCornerShape(12.dp)
    val slabBorder = lerp(Color.White, ambientAccent, 0.16f).copy(alpha = 0.08f)

    // 1. Launcher Icons — spring-elevated interactive shelf with inline Apply/Unlock action bar
    val premiumIcons = remember { com.euthopiar.data.icons.AppIconManager.premiumIcons }
    if (premiumIcons.isNotEmpty()) {
        val currentIconId = remember(unlockedAppIcons, iconRefreshTick) {
            com.euthopiar.data.icons.AppIconManager.getActiveIconId(iconCtx)
        }
        var selectedIconId by remember(currentIconId) {
            mutableStateOf(
                premiumIcons.firstOrNull { it.id == currentIconId }?.id
                    ?: unlockedAppIcons.firstOrNull()?.let { com.euthopiar.data.icons.AppIconManager.findByCosmeticKey(it.key)?.id }
            )
        }
        val selectedIconSpec = remember(selectedIconId, premiumIcons) {
            premiumIcons.firstOrNull { it.id == selectedIconId }
        }
        val selectedIconOwned = selectedIconSpec?.let { spec ->
            com.euthopiar.data.icons.AppIconManager.isUnlocked(spec, entitlements) ||
                spec.cosmeticKey?.lowercase()?.let { it in ownedIconKeys } == true
        } ?: false
        val selectedIconApplied = selectedIconSpec?.id == currentIconId
        val activeIconLabel = remember(premiumIcons, currentIconId) {
            premiumIcons.firstOrNull { it.id == currentIconId }?.label
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Launcher icons",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            Text(
                text = activeIconLabel?.let { "$it active" } ?: "${unlockedAppIcons.size}/${premiumIcons.size} unlocked",
                style = AppGlassTypography.caption.tabularNumbers().copy(
                    fontSize = 11.5.sp,
                    color = EuthopiarColors.TextWhite54,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            premiumIcons.take(5).forEach { spec ->
                val isOwned = com.euthopiar.data.icons.AppIconManager.isUnlocked(spec, entitlements) ||
                    spec.cosmeticKey?.lowercase()?.let { it in ownedIconKeys } == true
                val isApplied = spec.id == currentIconId
                val isSelected = spec.id == selectedIconId
                val liftDp by animateFloatAsState(
                    targetValue = if (isSelected && !reduceMotion) -4f else 0f,
                    animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 380f),
                    label = "iconLift_${spec.id}",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected && !reduceMotion) 1.07f else 1f,
                    animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 380f),
                    label = "iconScale_${spec.id}",
                )
                val sqShape = RoundedCornerShape(14.dp)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            translationY = liftDp * density
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = spec.label,
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                                selectedIconId = spec.id
                                onPreviewIconAccent(spec.accentColor)
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = if (isOwned) 1f else 0.42f }
                                .clip(sqShape)
                                .background(Color(0xFF0E1015))
                                .border(
                                    width = when {
                                        isSelected -> 1.8.dp
                                        isApplied -> 1.2.dp
                                        else -> 0.75.dp
                                    },
                                    color = when {
                                        isSelected -> spec.accentColor
                                        isApplied -> Color.White.copy(alpha = 0.78f)
                                        else -> Color.White.copy(alpha = 0.14f)
                                    },
                                    shape = sqShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            com.euthopiar.ui.icons.AppIconArtwork(
                                icon = spec,
                                contentDescription = spec.label,
                                usePreviewTeaser = !isOwned,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (isApplied) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(2.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF34D399))
                                    .border(1.dp, Color.Black, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Active",
                                    tint = Color(0xFF062116),
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        } else if (!isOwned) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(2.dp)
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0D0D12))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Locked",
                                    tint = Color.White,
                                    modifier = Modifier.size(9.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = spec.label.substringBefore(" "),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (isSelected || isApplied) FontWeight.Medium else FontWeight.Normal,
                            fontSize = 10.5.sp,
                            color = if (isSelected || isApplied) Color.White else EuthopiarColors.TextWhite54,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = selectedIconSpec != null,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(160, easing = Motion.EaseOutQuint)) + expandVertically(tween(200, easing = Motion.EaseOutQuint)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(110)) + shrinkVertically(tween(160, easing = Motion.DrawerCurve)),
        ) {
            selectedIconSpec?.let { spec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(slabShape)
                        .background(lerp(Color(0xFF1C1C1E), spec.accentColor, 0.08f))
                        .border(0.75.dp, slabBorder, slabShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spec.label,
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp,
                                color = Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                selectedIconApplied -> "Active on home screen"
                                selectedIconOwned -> "Unlocked · ready to apply"
                                else -> "Included in Legend"
                            },
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.5.sp,
                                color = if (selectedIconApplied) Color(0xFF34D399) else EuthopiarColors.TextWhite54,
                            ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (!selectedIconApplied) {
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(ShapeFull)
                                .background(if (selectedIconOwned) primaryPillFill else Color.White.copy(alpha = 0.12f))
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = {
                                        if (selectedIconOwned) onApplyIcon(spec) else onUpgradeClick()
                                    },
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (selectedIconOwned) "Apply" else "Unlock",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = if (selectedIconOwned) Color(0xFF0A0A0D) else Color.White,
                                ),
                                maxLines = 1,
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Active",
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    // 2. Pixel Scenes — interactive lookbook (`Owned` / `All` toggle when Partial; editorial lead + 2-col grid when Full)
    if (allCatalogBanners.isNotEmpty()) {
        var sceneFilterMode by remember(isFullLibrary) { mutableIntStateOf(0) } // 0 = Owned, 1 = All
        val shownSceneKeys = remember(sceneFilterMode, isFullLibrary, unlockedBanners, allCatalogBanners) {
            if (isFullLibrary || sceneFilterMode == 1) {
                (unlockedBanners.map { it.key } + allCatalogBanners).distinctBy {
                    (CosmeticSanitizer.sanitizeCosmeticKey(it) ?: it).lowercase()
                }
            } else {
                unlockedBanners.map { it.key }
            }
        }
        val unlockedByNorm = remember(unlockedBanners) {
            unlockedBanners.associateBy { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Scenes",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            if (!isFullLibrary && allCatalogBanners.size > unlockedBanners.size) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf("Owned (${unlockedBanners.size})", "All (${allCatalogBanners.size})").forEachIndexed { idx, label ->
                        val active = sceneFilterMode == idx
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(IntrinsicSize.Max)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Tab,
                                    onClick = { sceneFilterMode = idx },
                                )
                                .padding(vertical = 2.dp),
                        ) {
                            Text(
                                text = label,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = if (active) Color.White else EuthopiarColors.TextWhite42,
                                ).tabularNumbers(),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .clip(ShapeFull)
                                    .background(if (active) primaryPillFill else Color.Transparent),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "${shownSceneKeys.size} scenes",
                    style = AppGlassTypography.caption.tabularNumbers().copy(
                        fontSize = 11.5.sp,
                        color = EuthopiarColors.TextWhite54,
                    ),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // Staggered diagonal 3-card fan showcase (inspired by editorial print stacks)
        if (shownSceneKeys.size >= 3) {
            val fanKeys = remember(shownSceneKeys, previewBannerKey) {
                val lead = previewBannerKey?.takeIf { it in shownSceneKeys } ?: shownSceneKeys.first()
                (listOf(lead) + shownSceneKeys.filter { it != lead }).take(3)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                listOf(
                    Triple(2, -4.5f, (-18).dp to (-28).dp),
                    Triple(1, 3.0f, 16.dp to 2.dp),
                    Triple(0, -1.5f, (-2).dp to 32.dp),
                ).forEach { (idx, rot, offsetPair) ->
                    val fk = fanKeys.getOrNull(idx) ?: return@forEach
                    val norm = (CosmeticSanitizer.sanitizeCosmeticKey(fk) ?: fk).lowercase()
                    val owned = entitlements.hasAllCosmeticsAccess || norm in ownedBannerKeys
                    val isFront = idx == 0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(92.dp)
                            .offset(x = offsetPair.first, y = offsetPair.second)
                            .graphicsLayer {
                                rotationZ = rot
                                shadowElevation = if (isFront) 28f else 14f
                                shape = RoundedCornerShape(14.dp)
                                clip = true
                            }
                            .border(
                                width = if (isFront) 1.5.dp else 0.75.dp,
                                color = if (isFront) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(14.dp),
                            )
                            .pressable(scaleDown = 0.96f) { onPreviewBanner(fk) },
                    ) {
                        PixelArtBannerBackdrop(
                            bannerKey = fk,
                            animate = isFront && !reduceMotion,
                            usePreviewTeaser = !owned,
                            topScrimAlpha = 0.08f,
                            bottomScrimAlpha = 0.24f,
                            horizontalLeftScrimAlpha = 0.08f,
                            showBottomAccentHairline = isFront,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        AnimatedContent(
            targetState = sceneFilterMode to shownSceneKeys,
            transitionSpec = {
                if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith fadeOut(tween(120))
            },
            label = "wardrobeScenesMode",
        ) { (_, sceneKeys) ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val leadKey = sceneKeys.firstOrNull()
                if (leadKey != null) {
                    val normLead = (CosmeticSanitizer.sanitizeCosmeticKey(leadKey) ?: leadKey).lowercase()
                    val leadItem = unlockedByNorm[normLead]
                    val leadOwned = entitlements.hasAllCosmeticsAccess || normLead in ownedBannerKeys
                    val leadEquipped = activeEquippedBannerKey == leadKey
                    val leadOtherOwner = if (leadOwned && !leadEquipped) {
                        profiles.firstOrNull { it.id != activeProfile.id && it.equippedPixelBannerKey() == leadKey }
                    } else null
                    SceneLookbookTile(
                        bannerKey = leadKey,
                        remoteArtUrl = leadItem?.artUrl,
                        isSelected = previewBannerKey == leadKey,
                        isLead = true,
                        animate = previewBannerKey == leadKey || leadEquipped,
                        usePreviewTeaser = !leadOwned,
                        isEquipped = leadEquipped,
                        isLocked = !leadOwned,
                        trailingMeta = when {
                            leadEquipped -> "Equipped"
                            leadOtherOwner != null -> leadOtherOwner.name
                            !leadOwned -> "Preview"
                            else -> null
                        },
                        onClick = { onPreviewBanner(leadKey) },
                    )
                }
                val rest = sceneKeys.drop(1)
                rest.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { key ->
                            val norm = (CosmeticSanitizer.sanitizeCosmeticKey(key) ?: key).lowercase()
                            val item = unlockedByNorm[norm]
                            val owned = entitlements.hasAllCosmeticsAccess || norm in ownedBannerKeys
                            val equipped = activeEquippedBannerKey == key
                            val otherOwner = if (owned && !equipped) {
                                profiles.firstOrNull { it.id != activeProfile.id && it.equippedPixelBannerKey() == key }
                            } else null
                            SceneLookbookTile(
                                bannerKey = key,
                                remoteArtUrl = item?.artUrl,
                                isSelected = previewBannerKey == key,
                                isLead = false,
                                animate = previewBannerKey == key || equipped,
                                usePreviewTeaser = !owned,
                                isEquipped = equipped,
                                isLocked = !owned,
                                trailingMeta = when {
                                    equipped -> "Active"
                                    otherOwner != null -> otherOwner.name
                                    !owned -> "Locked"
                                    else -> null
                                },
                                onClick = { onPreviewBanner(key) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // 3. Interactive Fanned Companion Deck (4 animated 16f mascots — swipe/flick OR tap!)
    val allAnimatedCompanions = remember(allCatalogAvatars, unlockedAvatars) {
        val merged = (unlockedAvatars + allCatalogAvatars).distinctBy {
            (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase()
        }
        merged.filter { PixelArtCatalog.isAnimatedAvatar(it.key) }
    }
    val allStaticPortraits = remember(allCatalogAvatars, unlockedAvatars) {
        val merged = (unlockedAvatars + allCatalogAvatars).distinctBy {
            (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase()
        }
        merged.filterNot { PixelArtCatalog.isAnimatedAvatar(it.key) }
    }
    val companionOwnedSet = if (entitlements.hasAllCosmeticsAccess) null else ownedAvatarKeys

    if (allAnimatedCompanions.isNotEmpty()) {
        var activeCompIdx by remember(allAnimatedCompanions) {
            val match = allAnimatedCompanions.indexOfFirst { it.key == previewAvatarKey || it.key == activeProfile.avatarId }
            mutableIntStateOf(if (match >= 0) match else if (allAnimatedCompanions.size > 1) 1 else 0)
        }
        Spacer(modifier = Modifier.height(22.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Companions",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            Text(
                text = shortAvatarLabel(
                    allAnimatedCompanions.getOrElse(activeCompIdx) { allAnimatedCompanions.first() }.label,
                ),
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 12.sp,
                    color = EuthopiarColors.TextWhite54,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        CompanionFanDeck(
            companions = allAnimatedCompanions,
            activeIndex = activeCompIdx,
            selectedKey = previewAvatarKey,
            ownedKeys = companionOwnedSet,
            equippedKey = activeProfile.avatarId,
            usePreviewTeaser = false,
            accentColor = ambientAccent,
            reduceMotion = reduceMotion,
            onActiveIndexChange = { activeCompIdx = it },
            onSelect = { comp -> onPreviewAvatar(comp.key) },
        )
    }

    // 4. Illustrated Portraits — clean 5-col grid (owned crisp, locked muted preview for Partial)
    if (allStaticPortraits.isNotEmpty()) {
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Portraits",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                ),
            )
            val ownedPortraitsCount = if (entitlements.hasAllCosmeticsAccess) allStaticPortraits.size else {
                allStaticPortraits.count { (CosmeticSanitizer.sanitizeCosmeticKey(it.key) ?: it.key).lowercase() in ownedAvatarKeys }
            }
            Text(
                text = "$ownedPortraitsCount/${allStaticPortraits.size} owned",
                style = AppGlassTypography.caption.tabularNumbers().copy(
                    fontSize = 11.5.sp,
                    color = EuthopiarColors.TextWhite54,
                ),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        // Playful asymmetric bubble cluster preview (featured portraits)
        if (allStaticPortraits.size >= 4) {
            val cluster = remember(allStaticPortraits) { allStaticPortraits.take(4) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                contentAlignment = Alignment.Center,
            ) {
                listOf(
                    Triple(0, 92.dp, (-62).dp to (-28).dp),
                    Triple(1, 74.dp, 54.dp to (-26).dp),
                    Triple(2, 64.dp, (-58).dp to 42.dp),
                    Triple(3, 98.dp, 38.dp to 28.dp),
                ).forEach { (idx, sizeDp, pos) ->
                    val item = cluster.getOrNull(idx) ?: return@forEach
                    val norm = (CosmeticSanitizer.sanitizeCosmeticKey(item.key) ?: item.key).lowercase()
                    val owned = entitlements.hasAllCosmeticsAccess || norm in ownedAvatarKeys
                    val selected = previewAvatarKey == item.key
                    Box(
                        modifier = Modifier
                            .offset(x = pos.first, y = pos.second)
                            .size(sizeDp)
                            .clip(CircleShape)
                            .background(Color(0xFF16161B))
                            .border(
                                width = if (selected) 2.5.dp else 1.5.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.80f),
                                shape = CircleShape,
                            )
                            .pressable(scaleDown = 0.93f) { onPreviewAvatar(item.key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        com.euthopiar.ui.profile.GiftedAvatarThumbnail(
                            avatarKey = item.key,
                            label = item.label,
                            animate = false,
                            usePreviewTeaser = !owned,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            allStaticPortraits.chunked(5).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEach { item ->
                        val normKey = (CosmeticSanitizer.sanitizeCosmeticKey(item.key) ?: item.key).lowercase()
                        val isOwned = entitlements.hasAllCosmeticsAccess || normKey in ownedAvatarKeys
                        val wornBy = if (isOwned) {
                            profiles.firstOrNull { it.avatarId == item.key || it.avatarPresetId == item.key }
                        } else null
                        val isOnActive = wornBy?.id == activeProfile.id
                        val isPreviewed = previewAvatarKey == item.key
                        val scale by animateFloatAsState(
                            targetValue = if (isPreviewed && !reduceMotion) 1.07f else 1f,
                            animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
                            label = "portScale_${item.key}",
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = item.label,
                                    onClick = { onPreviewAvatar(item.key) },
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = if (isOwned) 1f else 0.40f }
                                        .clip(CircleShape)
                                        .border(
                                            width = if (isPreviewed || isOnActive) 2.dp else 0.75.dp,
                                            color = when {
                                                isPreviewed -> primaryPillFill
                                                isOnActive -> Color(0xFF34D399)
                                                wornBy != null -> GoldAccent.copy(alpha = 0.60f)
                                                else -> Color.White.copy(alpha = 0.14f)
                                            },
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GiftedAvatarThumbnail(
                                        avatarKey = item.key,
                                        label = item.label,
                                        artUrl = item.artUrl,
                                        usePreviewTeaser = !isOwned,
                                        contentDescription = item.label,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape),
                                    )
                                }
                                if (isOnActive) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF34D399))
                                            .border(1.dp, Color.Black, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = "Equipped",
                                            tint = Color(0xFF062116),
                                            modifier = Modifier.size(9.dp),
                                        )
                                    }
                                } else if (!isOwned) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xCC0D0D12))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = "Locked",
                                            tint = Color.White,
                                            modifier = Modifier.size(9.dp),
                                        )
                                    }
                                } else if (wornBy != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(15.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF141418))
                                            .border(0.75.dp, GoldAccent.copy(alpha = 0.6f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SwapHoriz,
                                            contentDescription = "On ${wornBy.name}",
                                            tint = GoldAccent,
                                            modifier = Modifier.size(9.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat((5 - rowItems.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GiftBoxQuietUpgradeCard(
    @Suppress("UNUSED_PARAMETER") ambientHazeState: HazeState,
    ambientAccent: Color,
    primaryPillFill: Color,
    onUpgradeClick: () -> Unit,
) {
    val slabShape = RoundedCornerShape(12.dp)
    Spacer(modifier = Modifier.height(Dimens.spacing20))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(slabShape)
            .background(lerp(Color(0xFF1C1C1E), ambientAccent, 0.08f))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), slabShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Unlock remaining items",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = Color.White,
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Upgrade to Legend · Forever",
                style = AppGlassTypography.caption.copy(
                    fontSize = 11.5.sp,
                    color = EuthopiarColors.TextWhite54,
                ),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .clip(ShapeFull)
                .background(primaryPillFill)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClick = onUpgradeClick,
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Upgrade",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color(0xFF0A0A0D),
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GiftBoxActivePassesSection(
    activeGrants: List<GiftGrantRecord>,
    unlockedBannersCount: Int,
    unlockedAvatarsCount: Int,
    unlockedAppIconsCount: Int,
    ambientHazeState: HazeState,
    onEquipGrant: (GiftGrantRecord) -> Unit,
) {
    OpenSettingsSectionHeader(title = "Active passes (${activeGrants.size})")
    Spacer(modifier = Modifier.height(Dimens.spacing8))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        activeGrants.forEach { grant ->
            val accent = categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
            val hasAllAccessFeature = grant.entitlements.any {
                it is GiftEntitlement.FeatureUnlock &&
                    (it.key == EntitlementSnapshot.ALL_COSMETICS_ACCESS_FEATURE ||
                        it.key == EntitlementSnapshot.CREATOR_ALL_ACCESS_FEATURE)
            }
            val explicitCount = grant.entitlements.count { it is GiftEntitlement.CosmeticUnlock }
            val nonCosmeticSummary = remember(grant) {
                grant.entitlements.mapNotNull { ent ->
                    when (ent) {
                        is GiftEntitlement.BadgeGrant -> ent.label.ifBlank { ent.key }
                        is GiftEntitlement.FeatureUnlock -> ent.label.ifBlank { ent.key }
                        is GiftEntitlement.QuotaOverride -> ent.label.ifBlank { "${ent.key}: ${ent.limit}" }
                        is GiftEntitlement.CustomFlag -> ent.label.ifBlank { ent.key }
                        else -> null
                    }
                }.joinToString(" · ")
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1C1C1E))
                    .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(Dimens.spacing16),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText),
                        style = AppGlassTypography.caption.copy(
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = formatGiftExpirySummary(grant.expiresAtMs),
                        style = AppGlassTypography.caption,
                    )
                }
                Spacer(modifier = Modifier.height(Dimens.spacing4))
                Text(
                    text = grant.title,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = Color.White,
                    ),
                )
                if (hasAllAccessFeature || grant.hasEquippableCosmetics()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (hasAllAccessFeature) {
                                buildString {
                                    append("All ")
                                    append(formatCountNoun(unlockedBannersCount, "scene", "scenes"))
                                    append(", ")
                                    append(formatCountNoun(unlockedAvatarsCount, "avatar", "avatars"))
                                    if (unlockedAppIconsCount > 0) {
                                        append(", ")
                                        append(formatCountNoun(unlockedAppIconsCount, "icon", "icons"))
                                    }
                                    append(" & future drops")
                                }
                            } else if (explicitCount == 1) {
                                "1 cosmetic unlocked"
                            } else {
                                "$explicitCount cosmetics unlocked"
                            },
                            style = AppGlassTypography.caption.tabularNumbers().copy(
                                fontSize = 12.sp,
                                color = if (hasAllAccessFeature) GoldAccent.copy(alpha = 0.88f) else EuthopiarColors.TextWhite72,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(EuthopiarColors.SurfaceElevated)
                                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = { onEquipGrant(grant) },
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Equip",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                } else if (nonCosmeticSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = nonCosmeticSummary,
                        style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite72),
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftBoxSupporterUtilitiesCard(
    ambientHazeState: HazeState,
    redeemCodeExpanded: Boolean,
    onToggleRedeemExpanded: () -> Unit,
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    codeStatusMessage: String?,
    codeIsError: Boolean,
    isRedeeming: Boolean,
    onRedeemClick: () -> Unit,
    supportersTotal: Int,
    onOpenClaimDialog: () -> Unit,
    onOpenSupportersWall: (() -> Unit)?,
    onOpenSupportChooser: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1C1C1E))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(Dimens.spacing16),
    ) {
        RedeemCodeExpanderBlock(
            rowTitle = "Redeem a gift code",
            expanded = redeemCodeExpanded,
            onToggleExpanded = onToggleRedeemExpanded,
            codeInput = codeInput,
            onCodeInputChange = onCodeInputChange,
            codeStatusMessage = codeStatusMessage,
            codeIsError = codeIsError,
            isRedeeming = isRedeeming,
            onRedeemClick = onRedeemClick,
        )

        if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
            Spacer(modifier = Modifier.height(4.dp))
            HairlineDivider()
            UtilityActionRow(
                title = "Link or shift a supporter receipt",
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite54,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onOpenClaimDialog,
            )
            if (onOpenSupportersWall != null) {
                HairlineDivider()
                UtilityActionRow(
                    title = "Supporters Wall",
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (supportersTotal > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(ShapeFull)
                                        .background(GoldAccent.copy(alpha = 0.14f))
                                        .border(
                                            EuthopiarGlassTokens.HairlineWidth,
                                            GoldAccent.copy(alpha = 0.40f),
                                            ShapeFull,
                                        )
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "$supportersTotal",
                                        style = AppGlassTypography.caption.tabularNumbers().copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = GoldAccent,
                                        ),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    onClick = onOpenSupportersWall,
                )
            }
            HairlineDivider()
            UtilityActionRow(
                title = "Support Euthopiar",
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite54,
                        modifier = Modifier.size(16.dp),
                    )
                },
                onClick = onOpenSupportChooser,
            )
        }
    }
}

@Composable
private fun GiftBoxPendingCodeCallout(
    pendingCode: String,
    ambientHazeState: HazeState,
    ambientAccent: Color,
    onSignInClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeCard)
            .settingsGlass(shape = ShapeCard, hazeState = ambientHazeState)
            .border(EuthopiarGlassTokens.HairlineWidth, GoldAccent.copy(alpha = 0.45f), ShapeCard)
            .padding(Dimens.spacing16),
    ) {
        Text(
            text = "Gift code $pendingCode is saved",
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Color.White,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Sign in with Google to claim it automatically.",
            style = AppGlassTypography.caption.copy(
                fontSize = 12.sp,
                color = EuthopiarColors.TextWhite72,
            ),
        )
        Spacer(modifier = Modifier.height(12.dp))
        PrimaryButton(
            text = "Sign in with Google",
            onClick = onSignInClick,
            ambientGlowColor = ambientAccent,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GiftBoxNonSupporterAccountCard(
    userEmail: String?,
    isSignedIn: Boolean,
    clockTampered: Boolean,
    ambientHazeState: HazeState,
    ambientAccent: Color,
    onSignInClick: () -> Unit,
    redeemCodeExpanded: Boolean,
    onToggleRedeemExpanded: () -> Unit,
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    codeStatusMessage: String?,
    codeIsError: Boolean,
    isRedeeming: Boolean,
    onRedeemClick: () -> Unit,
    onOpenClaimDialog: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1C1C1E))
            .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .padding(Dimens.spacing16),
    ) {
        if (!isSignedIn) {
            Text(
                text = "Google account",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color.White,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sign in so unlocked cosmetics stay synced across reinstalls and devices.",
                style = AppGlassTypography.caption.copy(
                    fontSize = 12.sp,
                    color = EuthopiarColors.TextWhite72,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))
            PrimaryButton(
                text = "Sign in with Google",
                onClick = onSignInClick,
                ambientGlowColor = ambientAccent,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = userEmail ?: "Signed in with Google",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (clockTampered) {
                        "Device clock out of sync — tap Refresh above to verify"
                    } else {
                        "Ready for gifts & automatic supporter delivery"
                    },
                    style = AppGlassTypography.caption.copy(
                        color = if (clockTampered) EuthopiarColors.Warning else EuthopiarColors.TextWhite54,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HairlineDivider()

        RedeemCodeExpanderBlock(
            rowTitle = "Have a gift code?",
            expanded = redeemCodeExpanded,
            onToggleExpanded = onToggleRedeemExpanded,
            codeInput = codeInput,
            onCodeInputChange = onCodeInputChange,
            codeStatusMessage = codeStatusMessage,
            codeIsError = codeIsError,
            isRedeeming = isRedeeming,
            onRedeemClick = onRedeemClick,
        )

        if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
            HairlineDivider()
            UtilityActionRow(
                title = "Already supported? Link or shift receipt",
                trailing = {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite54,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = onOpenClaimDialog,
            )
        }
    }
}

@Composable
private fun GiftBoxPastGrantsSection(
    pastGrants: List<GiftGrantRecord>,
) {
    OpenSettingsSectionHeader(title = "Past & ended (${pastGrants.size})")
    Spacer(modifier = Modifier.height(Dimens.spacing8))
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
        pastGrants.forEach { grant ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeM)
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(EuthopiarGlassTokens.HairlineWidth, SettingsTokens.HairlineDivider, ShapeM)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite42,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = grant.title,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = EuthopiarColors.TextWhite54,
                        ),
                    )
                    Text(
                        text = grant.revokeReason ?: if (grant.statusEnum == GiftStatus.REVOKED) "Revoked" else "Expired",
                        style = AppGlassTypography.caption,
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.GiftBoxStickyTopBar(
    headerGlassFraction: Float,
    hazeState: HazeState,
    giftBackdropController: com.euthopiar.ui.theme.LiquidBackdropController?,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    EuthopiarStickyHeaderBar(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(20f)
            .then(
                if (headerGlassFraction > 0.25f) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Absorb header taps while scrolled */ }
                } else {
                    Modifier
                }
            ),
        visible = true,
        glassFraction = { headerGlassFraction },
        hazeState = hazeState,
        liquidBackdropController = giftBackdropController,
        showArtworkScrim = false,
        horizontalBasePadding = Dimens.spacing16,
        includeRailClearance = false,
    ) { isFloatingOverArtwork ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeaderGlassActionButton(
                onClickLabel = stringResource(R.string.onboarding_back),
                onClick = onBack,
                floatingOverArtwork = isFloatingOverArtwork,
                hazeState = hazeState,
                scrollDockFraction = headerGlassFraction,
            ) { pressProgress ->
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.onboarding_back),
                    tint = Color.White.copy(alpha = 0.96f),
                    modifier = Modifier
                        .size(20.dp)
                        .liquidButtonIconMotion(
                            pressProgress = pressProgress,
                            nudgeX = (-2).dp,
                            scaleBoost = 0.16f,
                            reduceMotion = reduceMotion,
                        ),
                )
            }
            Text(
                text = "Creator Gift Box",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = (-0.25).sp,
                    color = Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = (0.86f + 0.14f * headerGlassFraction).coerceIn(0f, 1f) },
            )
            if (isSignedIn) {
                HeaderGlassActionButton(
                    onClickLabel = "Refresh Gift Box",
                    onClick = onRefresh,
                    floatingOverArtwork = isFloatingOverArtwork,
                    hazeState = hazeState,
                    scrollDockFraction = headerGlassFraction,
                ) { pressProgress ->
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = Color.White,
                            modifier = Modifier
                                .size(18.dp)
                                .liquidButtonIconMotion(
                                    pressProgress = pressProgress,
                                    scaleBoost = 0.16f,
                                    reduceMotion = reduceMotion,
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.GiftBoxStickyUnlockDock(
    visible: Boolean,
    reduceMotion: Boolean,
    screenBg: Color,
    ambientAccent: Color,
    onSupportClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(220, easing = Motion.EaseOutQuint)) + slideInVertically(tween(260, easing = Motion.EaseOutQuint)) { it / 2 },
        exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(180)) + slideOutVertically(tween(220, easing = Motion.DrawerCurve)) { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .zIndex(24f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* Block taps behind the dock */ }
                .background(screenBg)
                .drawBehind {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, 0f),
                        strokeWidth = 0.75.dp.toPx(),
                    )
                }
                .navigationBarsPadding()
                .adaptiveHorizontalSafePadding(baseStart = 16.dp, baseEnd = 16.dp, includeRailClearance = false)
                .padding(top = 12.dp, bottom = 10.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PrimaryButton(
                    text = "Support Euthopiar",
                    icon = Icons.Outlined.Coffee,
                    ambientGlowColor = ambientAccent,
                    onClick = onSupportClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "One-time or monthly · One Google account",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        color = EuthopiarColors.TextWhite42,
                    ).tabularNumbers(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupporterShowcaseHeroCard(
    activeProfileName: String,
    activeProfileAvatarId: String,
    previewBannerKey: String?,
    previewAvatarItem: UnlockedCosmeticItem?,
    allAvatarsCatalog: List<UnlockedCosmeticItem>,
    isBannerOwned: Boolean,
    isAvatarOwned: Boolean,
    isBannerOnActive: Boolean,
    isAvatarOnActive: Boolean,
    bannerOtherOwnerName: String?,
    avatarOtherOwnerName: String?,
    contextTabIndex: Int,
    onContextTabChange: (Int) -> Unit,
    unlockedBannersCount: Int,
    unlockedAvatarsCount: Int,
    unlockedAppIconsCount: Int,
    entitlements: EntitlementSnapshot,
    userEmail: String?,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    clockTampered: Boolean,
    ambientAccent: Color,
    primaryPillFill: Color,
    reduceMotion: Boolean,
    scrollPxProvider: () -> Float,
    onRefreshClick: () -> Unit,
    onCycleScene: () -> Unit,
    onStagePrimaryAction: () -> Unit,
) {
    val bannerMeta = remember(previewBannerKey) {
        previewBannerKey?.let { PixelArtCatalog.resolveBanner(it) }
    }
    val statusTitle = remember(entitlements) {
        when {
            entitlements.hasCreatorAllAccess -> "Creator Studio"
            entitlements.hasBadge("member_plus") || entitlements.hasFeature("member_plus_access") -> "Member Plus"
            entitlements.hasBadge("bmac_member") -> "Member"
            entitlements.hasAllCosmeticsAccess -> "Legend Pass"
            entitlements.unlockedBadges.isNotEmpty() -> entitlements.unlockedBadges.first().label.ifBlank { "Supporter Vault" }
            else -> "Supporter Vault"
        }
    }
    val stageShape = RoundedCornerShape(18.dp)
    val needsUnlock = (previewBannerKey != null && !isBannerOwned) || (previewAvatarItem != null && !isAvatarOwned)
    val needsMove = (bannerOtherOwnerName != null && !isBannerOnActive) || (avatarOtherOwnerName != null && !isAvatarOnActive)
    val allPreviewedActive = (previewBannerKey == null || isBannerOnActive) && (previewAvatarItem == null || isAvatarOnActive)
    val actionLabel = when {
        needsUnlock -> "Unlock"
        needsMove -> "Move here"
        allPreviewedActive -> "Equipped"
        else -> "Equip"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Scroll-coupled GPU parallax live stage (zero recomposition per scroll pixel)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (!reduceMotion) {
                        val sp = scrollPxProvider()
                        translationY = (sp * 0.14f).coerceAtMost(28.dp.toPx())
                        val sc = 1f - (sp / 920f).coerceIn(0f, 0.04f)
                        scaleX = sc
                        scaleY = sc
                    }
                }
                .clip(stageShape)
                .background(Color(0xFF0D0D10))
                .border(0.75.dp, lerp(Color.White, ambientAccent, 0.22f).copy(alpha = 0.14f), stageShape)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                    role = Role.Button,
                    onClickLabel = "Next scene",
                    onClick = onCycleScene,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = contextTabIndex,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(180, easing = Motion.EaseOutQuint)) togetherWith fadeOut(tween(120, easing = Motion.DrawerCurve))
                },
                contentAlignment = Alignment.Center,
                label = "ownedContextStage",
            ) { tab ->
                when (tab) {
                    0 -> Column(modifier = Modifier.fillMaxWidth()) {
                        if (previewBannerKey != null) {
                            Crossfade(
                                targetState = previewBannerKey,
                                animationSpec = if (reduceMotion) snap() else tween(220, easing = Motion.EaseOutQuint),
                                label = "ownedHeroBanner",
                            ) { sceneKey ->
                                PixelBannerBitmapImage(
                                    bundled = remember(sceneKey) { PixelArtCatalog.resolveBanner(sceneKey) },
                                    animate = true,
                                    usePreviewTeaser = !isBannerOwned,
                                    contentDescription = bannerMeta?.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(180f / 40f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0D0D10))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.offset(y = if (previewBannerKey != null) (-20).dp else 0.dp),
                            ) {
                                if (previewAvatarItem != null) {
                                    Crossfade(
                                        targetState = previewAvatarItem.key,
                                        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
                                        label = "ownedHeroAvatar",
                                    ) { key ->
                                        val av = allAvatarsCatalog.firstOrNull { it.key == key } ?: previewAvatarItem
                                        GiftedAvatarThumbnail(
                                            avatarKey = av.key,
                                            label = av.label,
                                            artUrl = av.artUrl,
                                            usePreviewTeaser = !isAvatarOwned,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF0D0D10))
                                                .border(2.dp, primaryPillFill, CircleShape),
                                        )
                                    }
                                } else {
                                    AvatarWithThinRing(
                                        avatarId = activeProfileAvatarId,
                                        avatarSize = 50.dp,
                                        ringGap = 2.dp,
                                        ringBorderWidth = 1.5.dp,
                                        ringColor = primaryPillFill.copy(alpha = 0.72f),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeProfileName,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp,
                                        letterSpacing = (-0.25).sp,
                                        color = Color.White,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(bannerMeta?.title ?: "Select a scene")
                                        if (previewAvatarItem != null) {
                                            append(" · ")
                                            append(shortAvatarLabel(previewAvatarItem.label))
                                        }
                                    },
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 12.sp,
                                        color = EuthopiarColors.TextWhite72,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clip(ShapeFull)
                                    .background(
                                        when {
                                            allPreviewedActive -> Color(0xFF34D399).copy(alpha = 0.14f)
                                            needsUnlock -> ambientAccent.copy(alpha = 0.22f)
                                            needsMove -> Color.White.copy(alpha = 0.12f)
                                            else -> primaryPillFill
                                        },
                                    )
                                    .then(
                                        if (allPreviewedActive) Modifier
                                        else Modifier.pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                            role = Role.Button,
                                            onClick = onStagePrimaryAction,
                                        )
                                    )
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = actionLabel,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        color = when {
                                            allPreviewedActive -> Color(0xFF34D399)
                                            needsUnlock || needsMove -> Color.White
                                            else -> Color(0xFF0A0A0D)
                                        },
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    1 -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                if (previewAvatarItem != null) {
                                    GiftedAvatarThumbnail(
                                        avatarKey = previewAvatarItem.key,
                                        label = previewAvatarItem.label,
                                        artUrl = previewAvatarItem.artUrl,
                                        usePreviewTeaser = !isAvatarOwned,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, primaryPillFill, CircleShape),
                                    )
                                } else {
                                    AvatarWithThinRing(
                                        avatarId = activeProfileAvatarId,
                                        avatarSize = 56.dp,
                                        ringGap = 2.dp,
                                        ringBorderWidth = 1.5.dp,
                                        ringColor = primaryPillFill,
                                    )
                                }
                                Text(
                                    text = activeProfileName,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = Color.White,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "G",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 17.sp,
                                            color = EuthopiarColors.TextWhite42,
                                        ),
                                    )
                                }
                                Text(
                                    text = "Guest",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 12.sp,
                                        color = EuthopiarColors.TextWhite42,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(ShapeFull)
                                .border(0.6.dp, Color.White.copy(alpha = 0.18f), ShapeFull),
                        ) {
                            if (previewBannerKey != null) {
                                PixelArtBannerBackdrop(
                                    bannerKey = previewBannerKey,
                                    requireEntitlementCheck = false,
                                    animate = false,
                                    usePreviewTeaser = !isBannerOwned,
                                    topScrimAlpha = 0.25f,
                                    bottomScrimAlpha = 0.62f,
                                    horizontalLeftScrimAlpha = 0.78f,
                                    showBottomAccentHairline = false,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "EUTHOPIAR",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        letterSpacing = 1.1.sp,
                                        color = Color.White,
                                    ),
                                )
                                if (previewAvatarItem != null) {
                                    GiftedAvatarThumbnail(
                                        avatarKey = previewAvatarItem.key,
                                        label = previewAvatarItem.label,
                                        artUrl = previewAvatarItem.artUrl,
                                        usePreviewTeaser = !isAvatarOwned,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, primaryPillFill, CircleShape),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Top bar on your home screen",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.5.sp,
                                color = EuthopiarColors.TextWhite42,
                            ),
                        )
                    }
                }
            }
        }

        // Calm underline context switcher matching Zero-Unlock showcase
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
        ) {
            listOf("Profile", "Switcher", "Header").forEachIndexed { idx, label ->
                val active = idx == contextTabIndex
                val textColor by animateColorAsState(
                    targetValue = if (active) Color.White else EuthopiarColors.TextWhite42,
                    animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
                    label = "ownedCtxInk_$idx",
                )
                val lineScale by animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
                    label = "ownedCtxLine_$idx",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Tab,
                            onClick = { onContextTabChange(idx) },
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = textColor,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .graphicsLayer {
                                scaleX = lineScale
                                alpha = lineScale
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                            }
                            .clip(ShapeFull)
                            .background(primaryPillFill),
                    )
                }
            }
        }

        // Calm Collection Status Strip (ambient-washed, zero heavy border glow)
        val totalScenes = PixelArtCatalog.bundledBannerKeys.size.coerceAtLeast(1)
        val totalAvatars = remember {
            PixelArtCatalog.allBundledCosmeticDescriptors()[CosmeticSlot.AVATAR_PRESET].orEmpty().size.coerceAtLeast(1)
        }
        val totalIcons = com.euthopiar.data.icons.AppIconManager.premiumIcons.size.coerceAtLeast(1)
        val slabShape = RoundedCornerShape(12.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(slabShape)
                .background(lerp(Color(0xFF1C1C1E), ambientAccent, 0.08f))
                .border(0.75.dp, Color.White.copy(alpha = 0.07f), slabShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusTitle,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = if (entitlements.hasAllCosmeticsAccess) primaryPillFill else Color.White,
                    ),
                )
                if (!isSignedIn) {
                    Text(
                        text = if (isSyncing) "Signing in..." else "Sign in",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = primaryPillFill,
                        ),
                        modifier = Modifier
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = onRefreshClick,
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                } else if (entitlements.hasAllCosmeticsAccess) {
                    Text(
                        text = "All unlocked",
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF34D399),
                        ),
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$unlockedBannersCount/$totalScenes scenes · $unlockedAvatarsCount/$totalAvatars avatars · $unlockedAppIconsCount/$totalIcons icons",
                style = AppGlassTypography.caption.tabularNumbers().copy(
                    fontSize = 12.sp,
                    color = EuthopiarColors.TextWhite72,
                ),
            )
            if (!entitlements.hasAllCosmeticsAccess) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        unlockedBannersCount.toFloat() / totalScenes,
                        unlockedAvatarsCount.toFloat() / totalAvatars,
                        unlockedAppIconsCount.toFloat() / totalIcons,
                    ).forEachIndexed { i, rawFrac ->
                        val frac by animateFloatAsState(
                            targetValue = rawFrac.coerceIn(0f, 1f),
                            animationSpec = if (reduceMotion) snap() else tween(420, delayMillis = i * 40, easing = Motion.EaseOutQuint),
                            label = "colProg_$i",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(ShapeFull)
                                .background(Color.White.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(frac)
                                    .height(3.dp)
                                    .clip(ShapeFull)
                                    .background(primaryPillFill),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    clockTampered -> "Device clock out of sync — tap Refresh above"
                    isSignedIn -> userEmail ?: "Synced with Google"
                    else -> "Sign in with Google to keep gifts synced"
                },
                style = AppGlassTypography.caption.copy(
                    fontSize = 11.sp,
                    color = if (clockTampered) EuthopiarColors.Warning else EuthopiarColors.TextWhite42,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entitlements.unlockedBadges.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entitlements.unlockedBadges.forEach { badge ->
                        Text(
                            text = badge.label.ifBlank { badge.key },
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                color = lerp(Color.White, ambientAccent, 0.25f),
                            ),
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(ambientAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RedeemCodeExpanderBlock(
    rowTitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    codeInput: String,
    onCodeInputChange: (String) -> Unit,
    codeStatusMessage: String?,
    codeIsError: Boolean,
    isRedeeming: Boolean,
    onRedeemClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                .pressable(
                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClick = onToggleExpanded,
                )
                .padding(vertical = Dimens.spacing8),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ConfirmationNumber,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite72,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = rowTitle,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = EuthopiarColors.TextWhite54,
                modifier = Modifier.size(18.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.spacing8),
            ) {
                Text(
                    text = "Enter a gift or drop code (e.g. EUTH-7K9P-M2XQ-4VTR).",
                    style = AppGlassTypography.caption,
                )
                Spacer(modifier = Modifier.height(10.dp))
                GiftMonochromeInputBox(
                    value = codeInput,
                    onValueChange = onCodeInputChange,
                    placeholder = "EUTH-XXXX-XXXX-XXXX",
                    monospace = true,
                )
                AnimatedVisibility(visible = !codeStatusMessage.isNullOrBlank()) {
                    Column {
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = codeStatusMessage.orEmpty(),
                            style = AppGlassTypography.caption.copy(
                                color = if (codeIsError) Color(0xFFFF7A7A) else GoldAccent.copy(alpha = 0.92f),
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                PrimaryButton(
                    text = if (isRedeeming) "Redeeming..." else "Redeem Code",
                    enabled = codeInput.isNotBlank() && !isRedeeming,
                    isFaded = codeInput.isBlank(),
                    onClick = onRedeemClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun UtilityActionRow(
    title: String,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(vertical = Dimens.spacing8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = EuthopiarColors.TextWhite88,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        )
        trailing()
    }
}

@Composable
private fun BmacReceiptClaimDialog(
    isSignedIn: Boolean,
    userEmail: String?,
    emailInput: String,
    idInput: String,
    statusMessage: String?,
    isError: Boolean,
    isClaiming: Boolean,
    onEmailChange: (String) -> Unit,
    onIdChange: (String) -> Unit,
    onSignInClick: () -> Unit,
    onSubmitClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val scrimTint = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimTint else Color.Black
    val scrimAlpha = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimAlpha else EuthopiarGlassTokens.ScrimAlpha

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(
                blurRadiusPx = com.euthopiar.ui.theme.EuthopiarDialogTokens.DefaultWindowBlurPx,
                dismissing = false,
            )
            Box(modifier = Modifier.fillMaxSize()) {
                com.euthopiar.ui.components.EuthopiarDialogSpotlightScrim(
                    onClick = onDismiss,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(Dimens.spacing20),
                    contentAlignment = Alignment.Center,
                ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .glassElevationShadow(
                            cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                            elevationAlpha = if (isLiquidGlass) 0.36f else 0.24f,
                            ambientBlur = 20.dp,
                            ambientDrop = 10.dp,
                        )
                        .euthopiarGlassCard(
                            shape = ShapeDialog,
                            isAmoled = isAmoled,
                            useSpecularBrush = true,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.spacing20),
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Link supporter receipt",
                            style = AppGlassTypography.sheetTitle.copy(fontSize = 18.sp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Close",
                                onClick = onDismiss,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(Dimens.iconM),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HairlineDivider()
                Spacer(modifier = Modifier.height(14.dp))

                if (!isSignedIn) {
                    Text(
                        text = "Sign in with Google first to link your supporter receipt (Ko-fi, Patreon, or GitHub Sponsors) and keep supporter perks tied safely to your account.",
                        style = AppGlassTypography.body.copy(
                            color = EuthopiarColors.TextWhite88,
                            fontSize = 13.sp,
                        ),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onSignInClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Sign in with Google",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                } else {
                    Text(
                        text = buildString {
                            append("Enter the email and ID from your receipt")
                            if (!userEmail.isNullOrBlank()) {
                                append(" to link or move perks onto $userEmail")
                            }
                            append(". Transfers are available once every 7 days.")
                        },
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GiftMonochromeInputBox(
                        value = emailInput,
                        onValueChange = onEmailChange,
                        placeholder = "Receipt email",
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    GiftMonochromeInputBox(
                        value = idInput,
                        onValueChange = onIdChange,
                        placeholder = stringResource(R.string.support_claim_id_hint),
                    )
                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Text(
                            text = statusMessage,
                            style = AppGlassTypography.caption.copy(
                                color = if (isError) Color(0xFFFF7A7A) else GoldAccent.copy(alpha = 0.92f),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    val canSubmit = emailInput.isNotBlank() && idInput.isNotBlank() && !isClaiming
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .adaptiveGlassPressable(
                                enabled = canSubmit,
                                liquidSwellScale = 1.03f,
                                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onSubmitClaim,
                            )
                            .clip(ShapeFull)
                            .background(if (canSubmit) Color.White else Color.White.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isClaiming) "Verifying..." else "Link Supporter Receipt",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark,
                            ),
                        )
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun GiftMonochromeInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    monospace: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.buttonHeight)
            .clip(ShapeM)
            .background(EuthopiarColors.SurfaceSubtle)
            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
            .padding(horizontal = 14.dp, vertical = Dimens.spacing12),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(
                    fontFamily = if (monospace) FontFamily.Monospace else AppFontFamily,
                    fontSize = 14.sp,
                    color = EuthopiarColors.TextWhite42,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(Color.White),
            textStyle = TextStyle(
                fontFamily = if (monospace) FontFamily.Monospace else AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = Color.White,
                letterSpacing = if (monospace) 0.8.sp else 0.sp,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun formatCountNoun(count: Int, singular: String, plural: String): String =
    if (count == 1) "$count $singular" else "$count $plural"
