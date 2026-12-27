package com.euthopiar.ui.gifts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.euthopiar.R
import com.euthopiar.core.gifts.CheckoutBaseline
import com.euthopiar.core.gifts.GiftApiException
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.PaymentDetectionResult
import com.euthopiar.core.gifts.PaymentVerificationEngine
import com.euthopiar.core.gifts.SupportProviderCatalogClient
import com.euthopiar.core.gifts.SupportProviderSpec
import com.euthopiar.core.gifts.SupporterConfig
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import com.euthopiar.ui.util.findActivity
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PremiereEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ControlShape = RoundedCornerShape(12.dp)
private val PillShape = RoundedCornerShape(8.dp)
private val FocusInk = Color(0xFF0B0B0F)
private val FocusInkSecondary = Color(0x9E0B0B0F)
private val InnerFill = Color.White.copy(alpha = 0.06f)
private val InnerFillHover = Color.White.copy(alpha = 0.10f)
private val InnerFillDeep = Color.Black.copy(alpha = 0.24f)
private val OkGreen = Color(0xFF34C759)
private val OkSoft = Color(0xFF34C759).copy(alpha = 0.15f)
private val OkLine = Color(0xFF34C759).copy(alpha = 0.34f)
private val WarnAmber = Color(0xFFE5A93C)
private val KofiCoral = Color(0xFFCC3654)      // 4.97:1 contrast with #FFFFFF
private val PatreonOrange = Color(0xFFC93B22)  // 5.08:1 contrast with #FFFFFF
private val GithubDark = Color(0xFF1A1F2B)     // 16.47:1 contrast with #FFFFFF
private val GithubHeartPink = Color(0xFFF472B6)
private val TonBlue = Color(0xFF0070B8)        // 5.24:1 contrast with #FFFFFF
private val TonCardBlue = Color(0xFF0070B8)

private enum class QrOverlayTab { KOFI, GRAM }

private val PreviewSceneKeys = listOf(
    "pixel.alpine_station",
    "pixel.neon_skyline",
    "pixel.zen_courtyard",
)

private data class SupportTierUi(
    val key: String,
    val priceLabel: String,
    val title: String,
    val meta: String,
    val pillLabel: String,
)

private val OneTimeTiers = listOf(
    SupportTierUi("3", "\$3+", "Supporter", "3 random cosmetics", "\$3–\$9.99 · Supporter"),
    SupportTierUi("10", "\$10+", "Supporter Plus", "Pick 7 cosmetics", "\$10–\$24.99 · Supporter Plus"),
    SupportTierUi("25", "\$25+", "Legend", "All Premium Cosmetics", "\$25+ · Legend"),
)

private val MonthlyTiers = listOf(
    SupportTierUi("member", "\$5/mo", "Member", "All cosmetics + Glow + Discord", "\$5/mo · Member"),
    SupportTierUi("member_plus", "\$10/mo", "Member Plus", "+ Early Access + Priority", "\$10/mo · Member Plus"),
)

private sealed interface DonationFlowState {
    data object Selecting : DonationFlowState
    data class Verifying(
        val provider: SupportProviderSpec,
        val baseline: CheckoutBaseline,
        val startPollingImmediately: Boolean,
        val attemptToken: Int,
    ) : DonationFlowState
    data class Success(
        val provider: SupportProviderSpec,
        val grant: GiftGrantRecord,
    ) : DonationFlowState
    data class Unsuccessful(
        val provider: SupportProviderSpec,
        val baseline: CheckoutBaseline,
        val isGuest: Boolean,
        val networkError: Boolean,
    ) : DonationFlowState
}

/**
 * Standalone Window-backed Premiere Support dialog used by Gift Box, Supporter Tease,
 * Supporters Wall, and Support Sheet entry points.
 */
@Composable
fun PremiereSupportDialog(
    isReminderMode: Boolean = false,
    userEmailOverride: String? = null,
    onDismiss: () -> Unit,
    onProviderOpened: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(dismissing = false)
            PremiereSupportOverlayContent(
                isReminderMode = isReminderMode,
                hazeState = null,
                userEmailOverride = userEmailOverride,
                onDismiss = onDismiss,
                onProviderOpened = onProviderOpened,
                onShowMessage = onShowMessage,
            )
        }
    }
}

/**
 * Unified Glass V2 Premiere Support overlay (fixed height across all 4 states).
 * Inherits live [hazeState] when hosted inside Home's in-window glass overlay host.
 */
@Composable
fun PremiereSupportOverlayContent(
    isReminderMode: Boolean,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    userEmailOverride: String? = null,
    onProviderOpened: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID

    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val session by syncManager.sessionFlow.collectAsState()
    val grants by giftManager.grants.collectAsState()

    val resolvedEmail = userEmailOverride?.takeIf { it.isNotBlank() } ?: session?.email
    val notifyMessage: (String) -> Unit = remember(context, onShowMessage) {
        onShowMessage ?: { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
    }

    var providers by remember { mutableStateOf(SupporterConfig.activeDefaultProviders()) }
    var sceneIdx by remember { mutableIntStateOf(0) }
    var isMonthly by remember { mutableStateOf(false) }
    var selectedOneTimeIndex by remember { mutableIntStateOf(1) } // Default: $10+ Supporter Plus
    var selectedMonthlyIndex by remember { mutableIntStateOf(0) } // Default: $5/mo Member
    var qrExpanded by remember { mutableStateOf(false) }
    var activeQrTab by remember { mutableStateOf(QrOverlayTab.KOFI) }
    var copiedEmail by remember { mutableStateOf(false) }
    var copiedGramAddress by remember { mutableStateOf(false) }
    var flowState by remember { mutableStateOf<DonationFlowState>(DonationFlowState.Selecting) }
    var awaitingExternalReturn by remember { mutableStateOf(false) }
    var pollCheckIndex by remember { mutableIntStateOf(0) }
    var attemptCounter by remember { mutableIntStateOf(0) }

    val selectedTier = if (isMonthly) MonthlyTiers[selectedMonthlyIndex] else OneTimeTiers[selectedOneTimeIndex]

    // Refresh remote extensible provider catalog without blocking initial frame
    LaunchedEffect(Unit) {
        providers = SupportProviderCatalogClient.fetchProviders()
    }

    LaunchedEffect(copiedEmail) {
        if (copiedEmail) {
            delay(1600L)
            copiedEmail = false
        }
    }

    LaunchedEffect(copiedGramAddress) {
        if (copiedGramAddress) {
            delay(1600L)
            copiedGramAddress = false
        }
    }

    val startCheckout: (SupportProviderSpec, Boolean) -> Unit = { provider, launchExternalUrl ->
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        val baseline = PaymentVerificationEngine.captureBaseline(
            grants = giftManager.grants.value,
            providerId = provider.id,
            providerName = provider.name,
            nowMs = System.currentTimeMillis(),
        )
        if (launchExternalUrl) {
            val checkoutUrl = SupporterConfig.buildCheckoutUrl(provider, resolvedEmail)
            if (checkoutUrl.isNotEmpty()) {
                openSupportUrlWithClipboardFallback(
                    context = context,
                    url = checkoutUrl,
                    clipboardLabel = provider.name,
                    onMessage = notifyMessage,
                )
            }
            onProviderOpened?.invoke()
        }

        if (session?.userId.isNullOrBlank()) {
            awaitingExternalReturn = false
            flowState = DonationFlowState.Unsuccessful(
                provider = provider,
                baseline = baseline,
                isGuest = true,
                networkError = false,
            )
        } else {
            attemptCounter++
            pollCheckIndex = 0
            awaitingExternalReturn = launchExternalUrl
            flowState = DonationFlowState.Verifying(
                provider = provider,
                baseline = baseline,
                startPollingImmediately = !launchExternalUrl,
                attemptToken = attemptCounter,
            )
        }
    }

    // Trigger verification immediately when user switches back from external browser/app
    DisposableEffect(lifecycleOwner, flowState) {
        val observer = LifecycleEventObserver { _, event ->
            val current = flowState
            if (event == Lifecycle.Event.ON_RESUME && awaitingExternalReturn && current is DonationFlowState.Verifying) {
                awaitingExternalReturn = false
                attemptCounter++
                flowState = current.copy(startPollingImmediately = true, attemptToken = attemptCounter)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Cancellable real backend polling loop (zero faking)
    LaunchedEffect(flowState) {
        val current = flowState as? DonationFlowState.Verifying ?: return@LaunchedEffect
        if (!current.startPollingImmediately) return@LaunchedEffect
        val uid = session?.userId
        if (uid.isNullOrBlank()) {
            flowState = DonationFlowState.Unsuccessful(current.provider, current.baseline, isGuest = true, networkError = false)
            return@LaunchedEffect
        }

        var anySyncSucceeded = false
        val delays = PaymentVerificationEngine.VERIFICATION_BACKOFF_DELAYS_MS
        for ((idx, waitMs) in delays.withIndex()) {
            pollCheckIndex = idx + 1
            if (waitMs > 0L) delay(waitMs)
            val syncRes = giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = true)
            if (syncRes.isSuccess) {
                anySyncSucceeded = true
                when (val detection = PaymentVerificationEngine.detectConfirmation(current.baseline, giftManager.grants.value)) {
                    is PaymentDetectionResult.ConfirmedNewGrant -> {
                        coroutineScope.launch { giftManager.refreshSupportersWall(syncManager.giftClient) }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        flowState = DonationFlowState.Success(current.provider, detection.grant)
                        return@LaunchedEffect
                    }
                    is PaymentDetectionResult.ConfirmedRenewal -> {
                        coroutineScope.launch { giftManager.refreshSupportersWall(syncManager.giftClient) }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        flowState = DonationFlowState.Success(current.provider, detection.grant)
                        return@LaunchedEffect
                    }
                    PaymentDetectionResult.Pending -> Unit
                }
            }
        }

        flowState = DonationFlowState.Unsuccessful(
            provider = current.provider,
            baseline = current.baseline,
            isGuest = false,
            networkError = !anySyncSucceeded,
        )
    }

    BackHandler {
        when {
            flowState is DonationFlowState.Selecting && qrExpanded -> qrExpanded = false
            flowState is DonationFlowState.Selecting -> onDismiss()
            else -> {
                awaitingExternalReturn = false
                flowState = DonationFlowState.Selecting
            }
        }
    }

    val glassStyle = LocalGlassStyle.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val overlayDepth = if (hazeState == null) 0 else com.euthopiar.ui.components.LocalOverlayDepth.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .zIndex(100f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
        val spotlightBrush = remember(glassStyle, spotlightRadiusPx, overlayDepth) {
            EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = overlayDepth)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(spotlightBrush)
        )
        val reservedVertical = if (isReminderMode) 112.dp else 48.dp
        val dialogHeight = EuthopiarDialogTokens.maxDialogHeight(
            availableHeight = (maxHeight - reservedVertical + 48.dp).coerceAtLeast(320.dp),
            isCuratedHero = true,
            imeVisible = false,
        ).coerceAtMost(584.dp)

        Column(
            modifier = Modifier
                .widthIn(max = 396.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Single unified fixed-height Euthopiar Glass Dialog container across all 4 states
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dialogHeight)
                    .glassElevationShadow(
                        cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                        elevationAlpha = if (isLiquidGlass) 0.38f else 0.24f,
                        ambientBlur = 22.dp,
                        ambientDrop = 10.dp,
                    )
                    .euthopiarGlassCard(
                        shape = ShapeDialog,
                        hazeState = hazeState,
                        isAmoled = isAmoled,
                        useSpecularBrush = true,
                        scrimBacked = true,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                AnimatedContent(
                    targetState = flowState,
                    contentKey = { state -> state::class },
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(240, delayMillis = 40, easing = PremiereEase)) +
                                scaleIn(initialScale = 0.988f, animationSpec = tween(280, easing = PremiereEase))) togetherWith
                                (fadeOut(tween(160, easing = PremiereEase)) +
                                    scaleOut(targetScale = 0.988f, animationSpec = tween(180, easing = PremiereEase)))
                        }
                    },
                    label = "premiereSupportFlow",
                    modifier = Modifier.fillMaxSize(),
                ) { state ->
                    when (state) {
                        DonationFlowState.Selecting -> SelectingStateContent(
                            sceneIdx = sceneIdx,
                            onCycleScene = { sceneIdx = (sceneIdx + 1) % PreviewSceneKeys.size },
                            selectedTier = selectedTier,
                            isMonthly = isMonthly,
                            onSelectMonthly = { isMonthly = it },
                            selectedOneTimeIndex = selectedOneTimeIndex,
                            onSelectOneTime = { selectedOneTimeIndex = it },
                            selectedMonthlyIndex = selectedMonthlyIndex,
                            onSelectMonthlyTier = { selectedMonthlyIndex = it },
                            providers = providers,
                            onProviderClick = { provider ->
                                if (!provider.supportsAutoVerify && provider.id.equals("gram", ignoreCase = true)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    activeQrTab = QrOverlayTab.GRAM
                                    qrExpanded = true
                                } else {
                                    startCheckout(provider, true)
                                }
                            },
                            qrExpanded = qrExpanded,
                            activeQrTab = activeQrTab,
                            onSelectQrTab = { activeQrTab = it },
                            onToggleQr = { qrExpanded = !qrExpanded },
                            onDismissQr = { qrExpanded = false },
                            onQrPaidClick = {
                                val kofi = providers.firstOrNull { it.id.equals("kofi", ignoreCase = true) }
                                    ?: providers.firstOrNull { it.supportsAutoVerify }
                                    ?: SupporterConfig.activeDefaultProviders().first()
                                qrExpanded = false
                                startCheckout(kofi, false)
                            },
                            copiedGramAddress = copiedGramAddress,
                            onCopyGramAddress = {
                                runCatching {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Euthopiar GRAM / TON Address", SupporterConfig.GRAM_TON_ADDRESS),
                                    )
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    copiedGramAddress = true
                                    notifyMessage("Address copied")
                                }.onFailure {
                                    notifyMessage("Unable to copy address")
                                }
                            },
                            onOpenGramWallet = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                val gramUrl = providers.firstOrNull { it.id.equals("gram", ignoreCase = true) }?.url
                                    ?.takeIf { it.startsWith("https://", ignoreCase = true) }
                                    ?: SupporterConfig.GRAM_TON_URL
                                openSupportUrlWithClipboardFallback(
                                    context = context,
                                    url = gramUrl,
                                    clipboardLabel = "GRAM / TON",
                                    onMessage = notifyMessage,
                                )
                                onProviderOpened?.invoke()
                            },
                            userEmail = resolvedEmail,
                            copiedEmail = copiedEmail,
                            onCopyEmail = {
                                val email = resolvedEmail ?: return@SelectingStateContent
                                runCatching {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Euthopiar Account Email", email))
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    copiedEmail = true
                                    notifyMessage("Email copied")
                                }
                            },
                            onClose = onDismiss,
                            reduceMotion = reduceMotion,
                        )

                        is DonationFlowState.Verifying -> VerifyingStateContent(
                            provider = state.provider,
                            tierPill = selectedTier.pillLabel,
                            userEmail = resolvedEmail,
                            checkIndex = pollCheckIndex,
                            totalChecks = PaymentVerificationEngine.VERIFICATION_BACKOFF_DELAYS_MS.size,
                            awaitingReturn = awaitingExternalReturn,
                            onCancel = {
                                awaitingExternalReturn = false
                                flowState = DonationFlowState.Selecting
                            },
                            onCheckNow = if (awaitingExternalReturn) {
                                {
                                    awaitingExternalReturn = false
                                    attemptCounter++
                                    flowState = state.copy(startPollingImmediately = true, attemptToken = attemptCounter)
                                }
                            } else {
                                null
                            },
                            reduceMotion = reduceMotion,
                        )

                        is DonationFlowState.Success -> SuccessStateContent(
                            sceneKey = PreviewSceneKeys[sceneIdx],
                            provider = state.provider,
                            grant = state.grant,
                            fallbackTier = selectedTier,
                            userEmail = resolvedEmail,
                            onOpenGiftBox = {
                                onDismiss()
                                giftManager.requestOpenGiftBox(null)
                            },
                            onDone = onDismiss,
                            reduceMotion = reduceMotion,
                        )

                        is DonationFlowState.Unsuccessful -> UnsuccessfulStateContent(
                            provider = state.provider,
                            isGuest = state.isGuest,
                            networkError = state.networkError,
                            userEmail = resolvedEmail,
                            onPrimaryAction = {
                                if (state.isGuest) {
                                    if (activity != null) {
                                        coroutineScope.launch {
                                            val signRes = syncManager.signInWithGoogle(activity)
                                            if (signRes.isSuccess) {
                                                attemptCounter++
                                                pollCheckIndex = 0
                                                flowState = DonationFlowState.Verifying(
                                                    provider = state.provider,
                                                    baseline = state.baseline,
                                                    startPollingImmediately = true,
                                                    attemptToken = attemptCounter,
                                                )
                                            } else {
                                                notifyMessage(signRes.exceptionOrNull()?.message ?: "Google sign-in failed")
                                            }
                                        }
                                    } else {
                                        notifyMessage("Sign in from Settings → Google Account")
                                    }
                                } else {
                                    attemptCounter++
                                    pollCheckIndex = 0
                                    flowState = DonationFlowState.Verifying(
                                        provider = state.provider,
                                        baseline = state.baseline,
                                        startPollingImmediately = true,
                                        attemptToken = attemptCounter,
                                    )
                                }
                            },
                            onLinkReceipt = { receiptEmail, receiptId, onResult ->
                                val uid = session?.userId
                                if (uid.isNullOrBlank()) {
                                    onResult("Sign in with Google first to link your receipt")
                                    return@UnsuccessfulStateContent
                                }
                                coroutineScope.launch {
                                    val res = giftManager.claimBmacSupport(
                                        giftClient = syncManager.giftClient,
                                        bmacEmail = receiptEmail,
                                        supportId = receiptId,
                                        currentUserId = uid,
                                        offerGlobalEquipPrompt = false,
                                    )
                                    res.fold(
                                        onSuccess = { claimed ->
                                            onResult(null)
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            flowState = DonationFlowState.Success(state.provider, claimed)
                                        },
                                        onFailure = { err ->
                                            val code = (err as? GiftApiException)?.code ?: ""
                                            onResult(GiftManager.humanizeGiftError(code, err.message))
                                        },
                                    )
                                }
                            },
                            onBackToOptions = { flowState = DonationFlowState.Selecting },
                            reduceMotion = reduceMotion,
                        )
                    }
                }
            }

            // Quiet 6-hour reminder exit shown only in reminder mode while selecting
            AnimatedVisibility(
                visible = isReminderMode && flowState is DonationFlowState.Selecting,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180, easing = PremiereEase)),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140, easing = PremiereEase)),
            ) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(Color(0xFF0F1219).copy(alpha = 0.62f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Not now",
                                onClick = onDismiss,
                            )
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Not now",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = EuthopiarColors.TextWhite72,
                            ),
                        )
                    }
                    Text(
                        text = "Hidden for 6 hours, never shown to supporters",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 11.5.sp,
                            color = EuthopiarColors.TextWhite54,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectingStateContent(
    sceneIdx: Int,
    onCycleScene: () -> Unit,
    selectedTier: SupportTierUi,
    isMonthly: Boolean,
    onSelectMonthly: (Boolean) -> Unit,
    selectedOneTimeIndex: Int,
    onSelectOneTime: (Int) -> Unit,
    selectedMonthlyIndex: Int,
    onSelectMonthlyTier: (Int) -> Unit,
    providers: List<SupportProviderSpec>,
    onProviderClick: (SupportProviderSpec) -> Unit,
    qrExpanded: Boolean,
    activeQrTab: QrOverlayTab,
    onSelectQrTab: (QrOverlayTab) -> Unit,
    onToggleQr: () -> Unit,
    onDismissQr: () -> Unit,
    onQrPaidClick: () -> Unit,
    copiedGramAddress: Boolean,
    onCopyGramAddress: () -> Unit,
    onOpenGramWallet: () -> Unit,
    userEmail: String?,
    copiedEmail: Boolean,
    onCopyEmail: () -> Unit,
    onClose: () -> Unit,
    reduceMotion: Boolean,
) {
    val activeBanner = remember(sceneIdx) { PixelArtCatalog.resolveBanner(PreviewSceneKeys[sceneIdx]) }
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Hero Artwork Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCycleScene,
                ),
        ) {
            PixelBannerBitmapImage(
                bundled = activeBanner,
                animate = false,
                usePreviewTeaser = true,
                contentDescription = "Profile backdrop preview",
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF04060B).copy(alpha = 0.32f),
                            0.42f to Color(0xFF04060B).copy(alpha = 0.08f),
                            0.86f to Color(0xFF0A0D14).copy(alpha = 0.72f),
                            1.0f to Color(0xFF0A0D14).copy(alpha = 0.90f),
                        )
                    ),
            )

            // Brand lockup + close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = null,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(6.dp)),
                    )
                    Text(
                        text = "Euthopiar",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = EuthopiarColors.TextWhite96,
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = "Close",
                            onClick = onClose,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0B0D14).copy(alpha = 0.64f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.20f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = EuthopiarColors.TextWhite96,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Bottom title + scene dots
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Support Euthopiar",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 19.sp,
                            letterSpacing = (-0.3).sp,
                            color = EuthopiarColors.TextWhite96,
                        ),
                    )
                    Text(
                        text = "Free and open source on Mobile and TV",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontSize = 12.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0B0D14).copy(alpha = 0.56f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PreviewSceneKeys.indices.forEach { idx ->
                        val active = idx == sceneIdx
                        val dotW by animateDpAsState(
                            targetValue = if (active) 12.dp else 4.dp,
                            animationSpec = if (reduceMotion) snap() else tween(180, easing = PremiereEase),
                            label = "sceneDotW",
                        )
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.36f)),
                        )
                    }
                }
            }
        }

        // 2. Nameless Tier Summary Row
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.03f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GiftedAvatarThumbnail(
                avatarKey = "gift:pixel_cyber_cat",
                label = "",
                contentDescription = "Profile avatar preview",
                animate = false,
                usePreviewTeaser = true,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .border(0.8.dp, EuthopiarColors.HairlineBorder, CircleShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedTier.title,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = EuthopiarColors.TextWhite96,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap the artwork above to preview",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.5.sp,
                        color = EuthopiarColors.TextWhite45,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text = selectedTier.meta,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontSize = 11.5.sp,
                    color = EuthopiarColors.TextWhite72,
                ).tabularNumbers(),
                maxLines = 1,
            )
        }

        // 3. Body Stage + Animated QR Overlay Layer (never buried below the scroll fold!)
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        val bodyScale by animateFloatAsState(
            targetValue = if (qrExpanded && !reduceMotion) 0.965f else 1f,
            animationSpec = if (reduceMotion) snap() else tween(220, easing = PremiereEase),
            label = "supportBodyScale",
        )
        val bodyAlpha by animateFloatAsState(
            targetValue = if (qrExpanded) 0.30f else 1f,
            animationSpec = tween(if (qrExpanded) 220 else 160, easing = PremiereEase),
            label = "supportBodyAlpha",
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = bodyScale
                        scaleY = bodyScale
                        alpha = bodyAlpha
                    }
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // One-time / Monthly concentric Pill segmented control (48dp touch, zero relayout offset!)
                val billingOptions = remember {
                    listOf(
                        com.euthopiar.ui.components.EuthopiarSegmentOption(value = false, label = "One-time"),
                        com.euthopiar.ui.components.EuthopiarSegmentOption(value = true, label = "Monthly"),
                    )
                }
                com.euthopiar.ui.components.EuthopiarSegmentedControl(
                    options = billingOptions,
                    selectedValue = isMonthly,
                    onSelect = onSelectMonthly,
                    shape = com.euthopiar.ui.components.EuthopiarSegmentShape.PILL,
                    size = com.euthopiar.ui.components.EuthopiarSegmentSize.REGULAR,
                    equalWidth = true,
                    selectionRole = Role.Tab,
                )

                // Tier selector (pure white + depth shadow on active selection)
                if (!isMonthly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OneTimeTiers.forEachIndexed { idx, tier ->
                            val active = idx == selectedOneTimeIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (active) Modifier.whiteFocusElevation(ControlShape, 8.dp) else Modifier)
                                    .clip(ControlShape)
                                    .background(if (active) Color.White else InnerFill)
                                    .border(
                                        width = if (active) 0.dp else 0.6.dp,
                                        color = if (active) Color.Transparent else EuthopiarColors.HairlineDivider,
                                        shape = ControlShape,
                                    )
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.RadioButton,
                                        onClickLabel = "${tier.priceLabel} ${tier.title}",
                                        onClick = { onSelectOneTime(idx) },
                                    )
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = tier.priceLabel,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.5.sp,
                                            color = if (active) FocusInk else EuthopiarColors.TextWhite96,
                                        ).tabularNumbers(),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = tier.title,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                            fontSize = 11.5.sp,
                                            color = if (active) FocusInkSecondary else EuthopiarColors.TextWhite54,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MonthlyTiers.forEachIndexed { idx, tier ->
                            val active = idx == selectedMonthlyIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (active) Modifier.whiteFocusElevation(ControlShape, 8.dp) else Modifier)
                                    .clip(ControlShape)
                                    .background(if (active) Color.White else InnerFill)
                                    .border(
                                        width = if (active) 0.dp else 0.6.dp,
                                        color = if (active) Color.Transparent else EuthopiarColors.HairlineDivider,
                                        shape = ControlShape,
                                    )
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.RadioButton,
                                        onClickLabel = "${tier.priceLabel} ${tier.title}",
                                        onClick = { onSelectMonthlyTier(idx) },
                                    )
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = tier.priceLabel,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.5.sp,
                                            color = if (active) FocusInk else EuthopiarColors.TextWhite96,
                                        ).tabularNumbers(),
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = tier.title,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                            fontSize = 11.5.sp,
                                            color = if (active) FocusInkSecondary else EuthopiarColors.TextWhite54,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Internal ticket perforation line inside unified glass body
                TicketPerforationLine()

                // Dynamic extensible 2-column provider grid (fetches from /support/config)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    providers.chunked(2).forEach { rowProviders ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowProviders.forEach { provider ->
                                ProviderOptionCard(
                                    provider = provider,
                                    onClick = { onProviderClick(provider) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                            if (rowProviders.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Rebuilt in-dialog animated QR overlay above the pinned footer
            QrOverlayLayer(
                visible = qrExpanded,
                activeTab = activeQrTab,
                onSelectTab = onSelectQrTab,
                onDismiss = onDismissQr,
                onQrPaidClick = onQrPaidClick,
                copiedGramAddress = copiedGramAddress,
                onCopyGramAddress = onCopyGramAddress,
                onOpenGramWallet = onOpenGramWallet,
                reduceMotion = reduceMotion,
                modifier = Modifier.matchParentSize(),
            )
        }

        // 4. Pinned Footer (Email Copy + Pure White Active QR Toggle)
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.16f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (!userEmail.isNullOrBlank()) {
                            Modifier.pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Copy account email",
                                onClick = onCopyEmail,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (!userEmail.isNullOrBlank()) OkGreen else Color.White.copy(alpha = 0.28f)),
                )
                Text(
                    text = when {
                        copiedEmail -> "Copied email"
                        !userEmail.isNullOrBlank() -> userEmail
                        else -> "Sign in with Google later to link"
                    },
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 12.sp,
                        color = if (copiedEmail) OkGreen else EuthopiarColors.TextWhite72,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!userEmail.isNullOrBlank()) {
                    Icon(
                        imageVector = if (copiedEmail) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = if (copiedEmail) OkGreen else EuthopiarColors.TextWhite45,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .height(32.dp)
                    .then(if (qrExpanded) Modifier.whiteFocusElevation(PillShape, 4.dp) else Modifier)
                    .clip(PillShape)
                    .background(if (qrExpanded) Color.White else InnerFill)
                    .border(
                        width = if (qrExpanded) 0.dp else 0.6.dp,
                        color = if (qrExpanded) Color.Transparent else EuthopiarColors.HairlineBorder,
                        shape = PillShape,
                    )
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClickLabel = if (qrExpanded) "Hide QR" else "Show QR",
                        onClick = onToggleQr,
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCode2,
                    contentDescription = null,
                    tint = if (qrExpanded) FocusInk else EuthopiarColors.TextWhite72,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = if (qrExpanded) "Hide" else "QR",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = if (qrExpanded) FocusInk else EuthopiarColors.TextWhite72,
                    ),
                )
            }
        }
    }
}

@Composable
private fun BillingSegmentTab(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor by animateColorAsState(
        targetValue = if (active) FocusInk else EuthopiarColors.TextWhite72,
        animationSpec = tween(160, easing = PremiereEase),
        label = "billingTabInk",
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(PillShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 12.5.sp,
                color = textColor,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun TicketPerforationLine() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp),
    ) {
        val y = size.height / 2f
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
        )
    }
}

@Composable
private fun ProviderOptionCard(
    provider: SupportProviderSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val styleKey = provider.brandStyle.trim().lowercase()
    val cardBg: Color
    val cardBorder: Color
    val cardBorderWidth: androidx.compose.ui.unit.Dp
    val iconTint: Color
    val isBrandedTile: Boolean
    when (styleKey) {
        "kofi" -> {
            cardBg = KofiCoral
            cardBorder = Color.White.copy(alpha = 0.12f)
            cardBorderWidth = 0.6.dp
            iconTint = Color.White
            isBrandedTile = true
        }
        "patreon" -> {
            cardBg = PatreonOrange
            cardBorder = Color.White.copy(alpha = 0.12f)
            cardBorderWidth = 0.6.dp
            iconTint = Color.White
            isBrandedTile = true
        }
        "github" -> {
            cardBg = GithubDark
            cardBorder = Color.White.copy(alpha = 0.16f)
            cardBorderWidth = 0.7.dp
            iconTint = GithubHeartPink
            isBrandedTile = true
        }
        "gram", "ton" -> {
            cardBg = TonCardBlue
            cardBorder = Color.White.copy(alpha = 0.12f)
            cardBorderWidth = 0.6.dp
            iconTint = Color.White
            isBrandedTile = true
        }
        else -> {
            cardBg = InnerFill
            cardBorder = EuthopiarColors.HairlineBorder
            cardBorderWidth = 0.6.dp
            iconTint = EuthopiarColors.TextWhite72
            isBrandedTile = false
        }
    }
    val titleInk = if (isBrandedTile) Color.White else EuthopiarColors.TextWhite96
    val metaInk = if (isBrandedTile) Color.White.copy(alpha = 0.86f) else EuthopiarColors.TextWhite54
    val chevronInk = if (isBrandedTile) Color.White.copy(alpha = 0.72f) else EuthopiarColors.TextWhite45

    val displayTitle = when (styleKey) {
        "github" -> "GitHub"
        "gram", "ton" -> "GRAM"
        else -> provider.shortName.ifBlank { provider.name }
    }
    val feeTag = remember(provider.id, provider.feeNote, provider.zeroFee) {
        when {
            provider.zeroFee -> "0% fee"
            !provider.feeNote.isNullOrBlank() && provider.feeNote!!.equals("0% tip fee", ignoreCase = true) -> "0% fee"
            !provider.feeNote.isNullOrBlank() && provider.feeNote!!.equals("0% fees", ignoreCase = true) -> "0% fee"
            else -> null
        }
    }

    Column(
        modifier = modifier
            .heightIn(min = 80.dp)
            .adaptiveGlassPressable(
                liquidSwellScale = 1.012f,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleCard,
                role = Role.Button,
                onClickLabel = provider.name,
                onClick = onClick,
            )
            .clip(ControlShape)
            .background(cardBg)
            .border(cardBorderWidth, cardBorder, ControlShape)
            .then(
                if (isBrandedTile) {
                    Modifier.drawWithContent {
                        drawContent()
                        val strokePx = 1.dp.toPx()
                        val y = strokePx * 0.5f
                        drawLine(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Transparent,
                                0.14f to Color.White.copy(alpha = 0.16f),
                                0.86f to Color.White.copy(alpha = 0.16f),
                                1.0f to Color.Transparent,
                            ),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx,
                        )
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                ProviderBrandIcon(brandStyle = styleKey, tint = iconTint, size = 17.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        lineHeight = 16.sp,
                        color = titleInk,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!feeTag.isNullOrBlank()) {
                    Text(
                        text = feeTag,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            color = metaInk,
                        ).tabularNumbers(),
                        maxLines = 1,
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = chevronInk,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        PaymentMethodTagRow(
            methods = provider.paymentMethods,
            brandStyle = styleKey,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QrOverlayLayer(
    visible: Boolean,
    activeTab: QrOverlayTab,
    onSelectTab: (QrOverlayTab) -> Unit,
    onDismiss: () -> Unit,
    onQrPaidClick: () -> Unit,
    copiedGramAddress: Boolean,
    onCopyGramAddress: () -> Unit,
    onOpenGramWallet: () -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val transition = updateTransition(targetState = visible, label = "qrOverlayTransition")
    val scrimProgress by transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(220, easing = PremiereEase)
            } else {
                tween(160, easing = PremiereEase)
            }
        },
        label = "qrScrimAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val cardAlpha by transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(190, easing = PremiereEase)
            } else {
                tween(160, easing = PremiereEase)
            }
        },
        label = "qrCardAlpha",
    ) { shown -> if (shown) 1f else 0f }

    val cardScale by transition.animateFloat(
        transitionSpec = {
            when {
                reduceMotion -> snap()
                targetState -> spring(dampingRatio = 0.86f, stiffness = 420f)
                else -> tween(160, easing = PremiereEase)
            }
        },
        label = "qrCardScale",
    ) { shown ->
        when {
            reduceMotion -> 1f
            shown -> 1f
            else -> if (transition.currentState) 0.96f else 0.94f
        }
    }

    val cardTranslationYPx by transition.animateFloat(
        transitionSpec = {
            when {
                reduceMotion -> snap()
                targetState -> spring(dampingRatio = 0.86f, stiffness = 420f)
                else -> tween(160, easing = PremiereEase)
            }
        },
        label = "qrCardOffsetY",
    ) { shown ->
        when {
            reduceMotion -> 0f
            shown -> 0f
            else -> with(density) { (if (transition.currentState) 20.dp else 28.dp).toPx() }
        }
    }

    if (!visible && cardAlpha <= 0.004f && scrimProgress <= 0.004f) return

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Dim scrim (tap outside to dismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimProgress }
                .background(Color.Black.copy(alpha = 0.38f))
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        )
                    } else {
                        Modifier
                    }
                ),
        )

        val qrBoxSize = (maxHeight - 154.dp).coerceIn(112.dp, 148.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .graphicsLayer {
                    alpha = cardAlpha
                    scaleX = cardScale
                    scaleY = cardScale
                    translationY = cardTranslationYPx
                }
                .glassElevationShadow(
                    cornerRadius = 16.dp,
                    elevationAlpha = 0.34f,
                    ambientBlur = 18.dp,
                    ambientDrop = 8.dp,
                )
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0E1118).copy(alpha = 0.94f))
                .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QrTabSwitcher(
                activeTab = activeTab,
                onSelectTab = onSelectTab,
                reduceMotion = reduceMotion,
            )

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(tween(190, easing = PremiereEase)) +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(210, easing = PremiereEase))) togetherWith
                            (fadeOut(tween(120, easing = PremiereEase)) +
                                scaleOut(targetScale = 0.97f, animationSpec = tween(120, easing = PremiereEase)))
                    }
                },
                label = "qrOverlayTabContent",
                modifier = Modifier.fillMaxWidth(),
            ) { tab ->
                when (tab) {
                    QrOverlayTab.KOFI -> Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QrTile(resId = R.drawable.qr_kofi, label = "Ko-fi", size = qrBoxSize)
                        Text(
                            text = "Scan from another device using your Google email",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 15.5.sp,
                                color = EuthopiarColors.TextWhite72,
                            ),
                            textAlign = TextAlign.Center,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .whiteFocusElevation(PillShape, 4.dp)
                                .clip(PillShape)
                                .background(Color.White)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = "I've paid — check now",
                                    onClick = onQrPaidClick,
                                )
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "I've paid — check now",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = FocusInk,
                                ),
                                maxLines = 1,
                            )
                        }
                    }

                    QrOverlayTab.GRAM -> Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QrTile(resId = R.drawable.qr_gram, label = "GRAM / TON", size = qrBoxSize)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Add your Gmail or Discord name in the memo",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = EuthopiarColors.TextWhite72,
                                ),
                                textAlign = TextAlign.Center,
                            )
                            val addr = SupporterConfig.GRAM_TON_ADDRESS
                            Text(
                                text = "${addr.take(6)}…${addr.takeLast(6)}",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 10.5.sp,
                                    color = EuthopiarColors.TextWhite45,
                                ).tabularNumbers(),
                                maxLines = 1,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(PillShape)
                                    .background(if (copiedGramAddress) OkSoft else InnerFillHover)
                                    .border(
                                        width = 0.6.dp,
                                        color = if (copiedGramAddress) OkLine else EuthopiarColors.HairlineBorder,
                                        shape = PillShape,
                                    )
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClickLabel = "Copy GRAM address",
                                        onClick = onCopyGramAddress,
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = if (copiedGramAddress) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    tint = if (copiedGramAddress) OkGreen else EuthopiarColors.TextWhite96,
                                    modifier = Modifier.size(13.5.dp),
                                )
                                Text(
                                    text = if (copiedGramAddress) "Copied" else "Copy address",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.sp,
                                        color = if (copiedGramAddress) OkGreen else EuthopiarColors.TextWhite96,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .whiteFocusElevation(PillShape, 4.dp)
                                    .clip(PillShape)
                                    .background(Color.White)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClickLabel = "Open wallet",
                                        onClick = onOpenGramWallet,
                                    )
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = FocusInk,
                                    modifier = Modifier.size(13.5.dp),
                                )
                                Text(
                                    text = "Open wallet",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = FocusInk,
                                    ),
                                    maxLines = 1,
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

@Composable
private fun QrTabSwitcher(
    activeTab: QrOverlayTab,
    onSelectTab: (QrOverlayTab) -> Unit,
    reduceMotion: Boolean,
) {
    val activeIndex = if (activeTab == QrOverlayTab.KOFI) 0f else 1f
    val slideFraction by animateFloatAsState(
        targetValue = activeIndex,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 420f),
        label = "qrTabSlide",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(PillShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.6.dp, EuthopiarColors.HairlineDivider, PillShape)
            .padding(3.dp),
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val segmentWidth = maxWidth / 2f
        val segmentWidthPx = with(density) { segmentWidth.toPx() }
        Box(
            modifier = Modifier
                .width(segmentWidth)
                .fillMaxHeight()
                .graphicsLayer { translationX = segmentWidthPx * slideFraction }
                .whiteFocusElevation(RoundedCornerShape(6.dp), 4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            QrTabOption(
                label = "Ko-fi QR",
                brandStyle = "kofi",
                selected = activeTab == QrOverlayTab.KOFI,
                onClick = { onSelectTab(QrOverlayTab.KOFI) },
                modifier = Modifier.weight(1f),
            )
            QrTabOption(
                label = "GRAM / TON",
                brandStyle = "gram",
                selected = activeTab == QrOverlayTab.GRAM,
                onClick = { onSelectTab(QrOverlayTab.GRAM) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QrTabOption(
    label: String,
    brandStyle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inkColor by animateColorAsState(
        targetValue = if (selected) FocusInk else EuthopiarColors.TextWhite72,
        animationSpec = tween(160, easing = PremiereEase),
        label = "qrTabInk",
    )
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        if (brandStyle == "gram") {
            ProviderBrandIcon(
                brandStyle = "gram",
                tint = if (selected) TonCardBlue else EuthopiarColors.TextWhite72,
                size = 12.5.dp,
            )
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 12.sp,
                color = inkColor,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun QrTile(resId: Int, label: String, size: androidx.compose.ui.unit.Dp = 144.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(ControlShape)
            .background(Color.White)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = "$label QR code",
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp)),
        )
    }
}

@Composable
private fun VerifyingStateContent(
    provider: SupportProviderSpec,
    tierPill: String,
    userEmail: String?,
    checkIndex: Int,
    totalChecks: Int,
    awaitingReturn: Boolean,
    onCancel: () -> Unit,
    onCheckNow: (() -> Unit)?,
    reduceMotion: Boolean,
) {
    val swatchColor = when (provider.brandStyle.lowercase()) {
        "kofi" -> KofiCoral
        "patreon" -> PatreonOrange
        "github" -> GithubHeartPink
        "gram", "ton" -> TonBlue
        else -> Color.White
    }
    val activeStep = when {
        awaitingReturn -> 0
        checkIndex <= 1 -> 1
        checkIndex < totalChecks -> 1
        else -> 2
    }

    val spinAngle = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "verifyArcSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(720, easing = LinearEasing)),
            label = "verifyAngle",
        ).value
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(PillShape)
                        .background(InnerFill)
                        .border(0.6.dp, EuthopiarColors.HairlineBorder, PillShape)
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(swatchColor))
                    Text(
                        text = provider.shortName,
                        style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = EuthopiarColors.TextWhite96),
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .height(26.dp)
                        .clip(PillShape)
                        .background(InnerFill)
                        .border(0.6.dp, EuthopiarColors.HairlineDivider, PillShape)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tierPill,
                        style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, color = EuthopiarColors.TextWhite72).tabularNumbers(),
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .pressable(scaleDown = EuthopiarMotionTokens.PressScaleCompact, role = Role.Button, onClick = onCancel)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Cancel",
                    style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = EuthopiarColors.TextWhite72),
                )
            }
        }

        // Centered spinner & 3-step checklist
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(color = Color.White.copy(alpha = 0.14f), style = stroke)
                    drawArc(
                        color = Color.White,
                        startAngle = spinAngle - 90f,
                        sweepAngle = 82f,
                        useCenter = false,
                        style = stroke,
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.app_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = when {
                    awaitingReturn -> "Waiting for ${provider.name} checkout"
                    checkIndex >= totalChecks -> "Syncing your Gift Box"
                    else -> "Checking payment confirmation"
                },
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp,
                    letterSpacing = (-0.3).sp,
                    color = EuthopiarColors.TextWhite96,
                ),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (awaitingReturn) {
                    "We automatically check your Gift Box the moment you return"
                } else {
                    "Looking up verified supporter grants for your account"
                },
                style = TextStyle(fontFamily = AppFontFamily, fontSize = 13.sp, lineHeight = 19.sp, color = EuthopiarColors.TextWhite72),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ControlShape)
                    .background(InnerFill)
                    .border(0.6.dp, EuthopiarColors.HairlineDivider, ControlShape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VerifyChecklistRow(1, "Opening ${provider.name} checkout", isDone = activeStep > 0, isActive = activeStep == 0)
                VerifyChecklistRow(2, "Checking payment confirmation", isDone = activeStep > 1, isActive = activeStep == 1)
                VerifyChecklistRow(3, "Syncing Creator Gift Box", isDone = activeStep > 2, isActive = activeStep == 2)
            }
        }

        // Pinned footer with 3-segment progress rail & optional immediate check button
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.16f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onCheckNow != null) {
                WhitePrimaryCta(text = "I've paid — check now", onClick = onCheckNow)
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val segProgress = when {
                        checkIndex <= 1 -> 1
                        checkIndex < totalChecks -> 2
                        else -> 3
                    }
                    repeat(3) { idx ->
                        val filled = idx < segProgress
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(if (filled) Color.White else Color.White.copy(alpha = 0.12f)),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Check ${checkIndex.coerceAtLeast(1)} of $totalChecks",
                        style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite54).tabularNumbers(),
                    )
                    Text(
                        text = "Auto-sync active",
                        style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite54),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ControlShape)
                    .background(InnerFillDeep)
                    .border(0.5.dp, EuthopiarColors.HairlineDivider, ControlShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(OkGreen))
                Text(
                    text = if (!userEmail.isNullOrBlank()) "Matching $userEmail" else "Sign in with Google to auto-match",
                    style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite72),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun VerifyChecklistRow(stepNumber: Int, label: String, isDone: Boolean, isActive: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .then(if (isActive) Modifier.whiteFocusElevation(CircleShape, 4.dp) else Modifier)
                .clip(CircleShape)
                .background(
                    when {
                        isActive -> Color.White
                        isDone -> OkSoft
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (isActive) 0.dp else 0.8.dp,
                    color = when {
                        isActive -> Color.Transparent
                        isDone -> OkLine
                        else -> Color.White.copy(alpha = 0.20f)
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isDone) {
                Icon(imageVector = Icons.Outlined.Check, contentDescription = null, tint = OkGreen, modifier = Modifier.size(11.dp))
            } else {
                Text(
                    text = stepNumber.toString(),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = if (isActive) FocusInk else EuthopiarColors.TextWhite45,
                    ).tabularNumbers(),
                )
            }
        }
        Text(
            text = label,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                fontSize = 12.5.sp,
                color = when {
                    isActive -> EuthopiarColors.TextWhite96
                    isDone -> EuthopiarColors.TextWhite72
                    else -> EuthopiarColors.TextWhite45
                },
            ),
        )
    }
}

@Composable
private fun SuccessStateContent(
    sceneKey: String,
    provider: SupportProviderSpec,
    grant: GiftGrantRecord,
    fallbackTier: SupportTierUi,
    userEmail: String?,
    onOpenGiftBox: () -> Unit,
    onDone: () -> Unit,
    reduceMotion: Boolean,
) {
    val banner = remember(sceneKey) { PixelArtCatalog.resolveBanner(sceneKey) }
    val ringProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val checkProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val pulseProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            launch { pulseProgress.animateTo(1f, tween(520, easing = PremiereEase)) }
            launch { ringProgress.animateTo(1f, tween(380, delayMillis = 40, easing = PremiereEase)) }
            launch { checkProgress.animateTo(1f, tween(260, delayMillis = 190, easing = PremiereEase)) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(Color.Black.copy(alpha = 0.36f)),
        ) {
            PixelBannerBitmapImage(
                bundled = banner,
                animate = false,
                usePreviewTeaser = true,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xFF04060B).copy(alpha = 0.24f),
                            0.72f to Color(0xFF0A0D14).copy(alpha = 0.62f),
                            1.0f to Color(0xFF0A0D14).copy(alpha = 0.90f),
                        )
                    ),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Overlapping single-shot emerald ring + checkmark stroke draw
            Box(
                modifier = Modifier
                    .offset(y = (-30).dp)
                    .size(68.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.40f
                    if (pulseProgress.value in 0.01f..0.99f) {
                        val expandR = baseR * (0.95f + 0.50f * pulseProgress.value)
                        drawCircle(
                            color = OkGreen.copy(alpha = (1f - pulseProgress.value) * 0.55f),
                            radius = expandR,
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }
                    drawCircle(color = Color(0xFF0C0F16).copy(alpha = 0.90f), radius = baseR + 2.dp.toPx(), center = center)
                    drawArc(
                        color = OkGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * ringProgress.value,
                        useCenter = false,
                        topLeft = Offset(center.x - baseR, center.y - baseR),
                        size = Size(baseR * 2f, baseR * 2f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    val fullCheck = Path().apply {
                        moveTo(size.width * 0.33f, size.height * 0.52f)
                        lineTo(size.width * 0.44f, size.height * 0.63f)
                        lineTo(size.width * 0.67f, size.height * 0.38f)
                    }
                    val drawnCheck = Path()
                    val pm = PathMeasure().apply { setPath(fullCheck, false) }
                    pm.getSegment(0f, pm.length * checkProgress.value, drawnCheck, true)
                    drawPath(
                        path = drawnCheck,
                        color = Color.White,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }

            Column(
                modifier = Modifier.offset(y = (-18).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Thank you for supporting Euthopiar",
                        style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp, letterSpacing = (-0.3).sp, color = EuthopiarColors.TextWhite96),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Verified via ${provider.name} — ready in your Gift Box",
                        style = TextStyle(fontFamily = AppFontFamily, fontSize = 13.sp, color = EuthopiarColors.TextWhite72),
                        textAlign = TextAlign.Center,
                    )
                }

                // Unlocked summary row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(InnerFill)
                        .border(0.6.dp, EuthopiarColors.HairlineBorder, ControlShape)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GiftedAvatarThumbnail(
                        avatarKey = "gift:pixel_cyber_cat",
                        label = "",
                        contentDescription = null,
                        animate = false,
                        usePreviewTeaser = true,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, EuthopiarColors.HairlineBorder, CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = grant.title.ifBlank { fallbackTier.title },
                            style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, color = EuthopiarColors.TextWhite96),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = fallbackTier.meta,
                            style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite72).tabularNumbers(),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .height(24.dp)
                            .clip(PillShape)
                            .background(OkSoft)
                            .border(0.6.dp, OkLine, PillShape)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(imageVector = Icons.Outlined.Check, contentDescription = null, tint = OkGreen, modifier = Modifier.size(12.dp))
                        Text(text = "Unlocked", style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, color = OkGreen))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(InnerFillDeep)
                        .border(0.5.dp, EuthopiarColors.HairlineDivider, ControlShape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    ReceiptKvRow("Method", provider.name)
                    ReceiptKvRow("Account", userEmail ?: "Linked account")
                    ReceiptKvRow("Status", "Synced to Gift Box")
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.16f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WhitePrimaryCta(text = "Open Gift Box", onClick = onOpenGiftBox)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(PillShape)
                    .pressable(scaleDown = EuthopiarMotionTokens.PressScaleCompact, role = Role.Button, onClick = onDone),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Done",
                    style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = EuthopiarColors.TextWhite72),
                )
            }
        }
    }
}

@Composable
private fun UnsuccessfulStateContent(
    provider: SupportProviderSpec,
    isGuest: Boolean,
    networkError: Boolean,
    userEmail: String?,
    onPrimaryAction: () -> Unit,
    onLinkReceipt: (email: String, receiptId: String, onResult: (String?) -> Unit) -> Unit,
    onBackToOptions: () -> Unit,
    reduceMotion: Boolean,
) {
    val ringProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val markProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var showReceiptDrawer by remember { mutableStateOf(false) }
    var receiptEmail by remember(userEmail) { mutableStateOf(userEmail.orEmpty()) }
    var receiptId by remember { mutableStateOf("") }
    var receiptError by remember { mutableStateOf<String?>(null) }
    var isLinking by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            launch { ringProgress.animateTo(1f, tween(380, delayMillis = 40, easing = PremiereEase)) }
            launch { markProgress.animateTo(1f, tween(240, delayMillis = 180, easing = PremiereEase)) }
        }
    }

    val scrollState = rememberScrollState()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseR = size.minDimension * 0.40f
                    drawCircle(color = WarnAmber.copy(alpha = 0.12f), radius = baseR + 2.dp.toPx(), center = center)
                    drawArc(
                        color = WarnAmber,
                        startAngle = -90f,
                        sweepAngle = 360f * ringProgress.value,
                        useCenter = false,
                        topLeft = Offset(center.x - baseR, center.y - baseR),
                        size = Size(baseR * 2f, baseR * 2f),
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    if (markProgress.value > 0.05f) {
                        val cx = size.width * 0.5f
                        drawLine(
                            color = Color.White,
                            start = Offset(cx, size.height * 0.32f),
                            end = Offset(cx, size.height * (0.32f + 0.22f * markProgress.value)),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        if (markProgress.value > 0.7f) {
                            drawCircle(color = Color.White, radius = 1.9.dp.toPx(), center = Offset(cx, size.height * 0.65f))
                        }
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = when {
                        isGuest -> "Sign in to confirm payment"
                        networkError -> "Couldn't reach Euthopiar servers"
                        else -> "Payment not confirmed"
                    },
                    style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 20.sp, letterSpacing = (-0.3).sp, color = EuthopiarColors.TextWhite96),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        isGuest -> "We opened ${provider.name}. Sign in with your Google account or link your receipt ID once checkout finishes"
                        networkError -> "Check your internet connection and tap Check again to verify your ${provider.name} payment"
                        else -> "We haven't heard back from ${provider.name} yet. If you completed checkout, wait a moment or link your receipt ID"
                    },
                    style = TextStyle(fontFamily = AppFontFamily, fontSize = 13.sp, lineHeight = 19.sp, color = EuthopiarColors.TextWhite72),
                    textAlign = TextAlign.Center,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ControlShape)
                    .background(InnerFill)
                    .border(0.6.dp, EuthopiarColors.HairlineBorder, ControlShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isGuest) Color.White.copy(alpha = 0.34f) else WarnAmber),
                    )
                    Text(
                        text = if (isGuest) "Not signed in yet" else "Checked ${userEmail ?: "your account"}",
                        style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = EuthopiarColors.TextWhite96),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (isGuest) "Automatic confirmation requires your Google account" else "Used a different email? Link your receipt below",
                    style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite72),
                )
            }

            AnimatedVisibility(
                visible = showReceiptDrawer,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180, easing = PremiereEase)) + expandVertically(tween(220, easing = PremiereEase)),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140, easing = PremiereEase)) + shrinkVertically(tween(180, easing = PremiereEase)),
            ) {
                val submitClaim = {
                    if (!isLinking && receiptId.isNotBlank()) {
                        isLinking = true
                        receiptError = null
                        onLinkReceipt(receiptEmail.trim(), receiptId.trim()) { err ->
                            isLinking = false
                            receiptError = err
                        }
                    } else if (receiptId.isBlank()) {
                        receiptError = "Enter your receipt or transaction ID first"
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ControlShape)
                        .background(InnerFillDeep)
                        .border(0.6.dp, EuthopiarColors.HairlineBorder, ControlShape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Email used at checkout",
                        style = TextStyle(fontFamily = AppFontFamily, fontSize = 11.5.sp, color = EuthopiarColors.TextWhite72),
                    )
                    GlassInlineField(
                        value = receiptEmail,
                        onValueChange = { receiptEmail = it; receiptError = null },
                        placeholder = "you@gmail.com",
                        imeAction = ImeAction.Next,
                        onDone = {},
                    )
                    Text(
                        text = "Receipt or transaction ID",
                        style = TextStyle(fontFamily = AppFontFamily, fontSize = 11.5.sp, color = EuthopiarColors.TextWhite72),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassInlineField(
                            value = receiptId,
                            onValueChange = { receiptId = it; receiptError = null },
                            placeholder = "e.g. tx_9F24A8",
                            imeAction = ImeAction.Done,
                            onDone = submitClaim,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .whiteFocusElevation(PillShape, 4.dp)
                                .clip(PillShape)
                                .background(Color.White)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = submitClaim,
                                )
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (isLinking) "Linking" else "Link",
                                style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = FocusInk),
                            )
                        }
                    }
                    if (!receiptError.isNullOrBlank()) {
                        Text(
                            text = receiptError!!,
                            style = TextStyle(fontFamily = AppFontFamily, fontSize = 11.5.sp, color = EuthopiarColors.DestructiveText),
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(EuthopiarColors.HairlineDividerSubtle))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.16f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WhitePrimaryCta(
                text = if (isGuest) "Sign in with Google" else "Check again",
                onClick = onPrimaryAction,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryGlassButton(
                    text = "Link receipt ID",
                    onClick = { showReceiptDrawer = !showReceiptDrawer },
                    modifier = Modifier.weight(1f),
                )
                SecondaryGlassButton(
                    text = if (isGuest) "Back to options" else "Try another option",
                    onClick = onBackToOptions,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GlassInlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    imeAction: ImeAction,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(PillShape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.6.dp, EuthopiarColors.HairlineBorder, PillShape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.5.sp, color = EuthopiarColors.TextWhite54),
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            cursorBrush = SolidColor(Color.White),
            textStyle = TextStyle(fontFamily = AppFontFamily, fontSize = 12.5.sp, color = EuthopiarColors.TextWhite96),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun WhitePrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .whiteFocusElevation(ControlShape, 8.dp)
            .clip(ControlShape)
            .background(Color.White)
            .pressable(
                scaleDown = 0.98f,
                role = Role.Button,
                onClickLabel = text,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = FocusInk,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SecondaryGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(ControlShape)
            .background(InnerFill)
            .border(0.6.dp, EuthopiarColors.HairlineBorder, ControlShape)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Button,
                onClickLabel = text,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                color = EuthopiarColors.TextWhite96,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReceiptKvRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = TextStyle(fontFamily = AppFontFamily, fontSize = 12.sp, color = EuthopiarColors.TextWhite45))
        Text(
            text = value,
            style = TextStyle(fontFamily = AppFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = EuthopiarColors.TextWhite96),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
