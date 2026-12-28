package com.euthopiar.ui.settings.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.euthopiar.R
import com.euthopiar.core.gifts.CheckoutBaseline
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.PaymentDetectionResult
import com.euthopiar.core.gifts.PaymentVerificationEngine
import com.euthopiar.core.gifts.SupportProviderCatalogClient
import com.euthopiar.core.gifts.SupportProviderSpec
import com.euthopiar.core.gifts.SupporterConfig
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.gifts.PaymentMethodTagRow
import com.euthopiar.ui.gifts.PixelBannerBitmapImage
import com.euthopiar.ui.gifts.PremiereSupportDialog
import com.euthopiar.ui.gifts.ProviderBrandIcon
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val SupportHeroScenes = listOf(
    "pixel.neon_skyline",
    "pixel.midnight_cinema",
    "pixel.ocean_observatory",
    "pixel.starlight_arcade",
    "pixel.alpine_station",
)

private data class SupportHubTier(
    val amount: String,
    val label: String,
    val perkSummary: String,
)

private val OneTimeTiers = listOf(
    SupportHubTier("$3+", "Supporter", "3 random cosmetics"),
    SupportHubTier("$10+", "Supporter Plus", "Pick 7 cosmetics"),
    SupportHubTier("$25+", "Legend", "All premium cosmetics"),
)

private val MonthlyTiers = listOf(
    SupportHubTier("$5/mo", "Member", "All cosmetics · Discord @Member"),
    SupportHubTier("$10/mo", "Member Plus", "Early access · Priority fixes"),
)

private enum class HubQrTab { GRAM, KOFI }

private sealed interface HubVerificationState {
    data object Idle : HubVerificationState
    data class Checking(
        val provider: SupportProviderSpec,
        val baseline: CheckoutBaseline,
        val startImmediately: Boolean,
        val attempt: Int,
    ) : HubVerificationState
    data class Confirmed(val grant: GiftGrantRecord) : HubVerificationState
    data class Pending(
        val provider: SupportProviderSpec,
        val baseline: CheckoutBaseline,
        val isGuest: Boolean,
        val networkError: Boolean,
    ) : HubVerificationState
}

/**
 * Full-screen Donations & Support Hub (Wave 2 promotion of SupportEuthopiarSheet + PremiereSupportDialog).
 *
 * Preserves the exact official donation vector marks (Patreon wave, Ko-fi mug, GitHub Sponsors heart,
 * GRAM / TON diamond), crisp payment badges, real QR drawables, live tier figures, and backend polling.
 */
@Composable
fun SupportHubPage(
    onBack: () -> Unit,
    onOpenSupportersWall: (() -> Unit)? = null,
    onOpenGiftBox: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbarController.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val session by syncManager.sessionFlow.collectAsState()
    val resolvedEmail = session?.email?.trim()?.takeIf { it.isNotEmpty() }

    var providers by remember { mutableStateOf(SupporterConfig.activeDefaultProviders()) }
    var isMonthly by remember { mutableStateOf(false) }
    var selectedOneTimeIdx by remember { mutableIntStateOf(1) }
    var selectedMonthlyIdx by remember { mutableIntStateOf(0) }
    var sceneIdx by remember { mutableIntStateOf(0) }

    var qrExpanded by remember { mutableStateOf(false) }
    var activeQrTab by remember { mutableStateOf(HubQrTab.GRAM) }
    var copiedEmail by remember { mutableStateOf(false) }
    var copiedAddress by remember { mutableStateOf(false) }
    var showReceiptDialog by remember { mutableStateOf(false) }

    var verification by remember { mutableStateOf<HubVerificationState>(HubVerificationState.Idle) }
    var awaitingExternalReturn by remember { mutableStateOf(false) }
    var pollCheckIndex by remember { mutableIntStateOf(0) }
    var attemptCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        runCatching { SupportProviderCatalogClient.fetchProviders() }
            .onSuccess { if (it.isNotEmpty()) providers = it }
    }

    LaunchedEffect(copiedEmail) {
        if (copiedEmail) {
            delay(1800L)
            copiedEmail = false
        }
    }
    LaunchedEffect(copiedAddress) {
        if (copiedAddress) {
            delay(1800L)
            copiedAddress = false
        }
    }

    fun copyToClipboard(label: String, text: String, onDone: () -> Unit = {}) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            onDone()
            snackbar.show("$label copied")
        }.onFailure {
            snackbar.show("Unable to copy")
        }
    }

    fun openExternalSupportUrl(url: String, label: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(clean)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            copyToClipboard(label, clean)
        }
    }

    fun startCheckout(provider: SupportProviderSpec, launchUrl: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        val baseline = PaymentVerificationEngine.captureBaseline(
            grants = giftManager.grants.value,
            providerId = provider.id,
            providerName = provider.name,
            nowMs = System.currentTimeMillis(),
        )
        if (launchUrl) {
            val url = SupporterConfig.buildCheckoutUrl(provider, resolvedEmail)
            if (url.isNotEmpty()) openExternalSupportUrl(url, provider.name)
        }
        if (session?.userId.isNullOrBlank()) {
            awaitingExternalReturn = false
            verification = HubVerificationState.Pending(provider, baseline, isGuest = true, networkError = false)
        } else {
            attemptCounter++
            pollCheckIndex = 0
            awaitingExternalReturn = launchUrl
            verification = HubVerificationState.Checking(
                provider = provider,
                baseline = baseline,
                startImmediately = !launchUrl,
                attempt = attemptCounter,
            )
        }
    }

    // Resume polling as soon as user returns from external checkout browser or wallet app
    DisposableEffect(lifecycleOwner, verification) {
        val obs = LifecycleEventObserver { _, event ->
            val curr = verification
            if (event == Lifecycle.Event.ON_RESUME && awaitingExternalReturn && curr is HubVerificationState.Checking) {
                awaitingExternalReturn = false
                attemptCounter++
                verification = curr.copy(startImmediately = true, attempt = attemptCounter)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(verification) {
        val curr = verification as? HubVerificationState.Checking ?: return@LaunchedEffect
        if (!curr.startImmediately) return@LaunchedEffect
        val uid = session?.userId
        if (uid.isNullOrBlank()) {
            verification = HubVerificationState.Pending(curr.provider, curr.baseline, isGuest = true, networkError = false)
            return@LaunchedEffect
        }
        var anySyncOk = false
        val delays = PaymentVerificationEngine.VERIFICATION_BACKOFF_DELAYS_MS
        for ((idx, waitMs) in delays.withIndex()) {
            pollCheckIndex = idx + 1
            if (waitMs > 0L) delay(waitMs)
            val res = giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = true)
            if (res.isSuccess) {
                anySyncOk = true
                when (val detection = PaymentVerificationEngine.detectConfirmation(curr.baseline, giftManager.grants.value)) {
                    is PaymentDetectionResult.ConfirmedNewGrant -> {
                        scope.launch { giftManager.refreshSupportersWall(syncManager.giftClient) }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        verification = HubVerificationState.Confirmed(detection.grant)
                        return@LaunchedEffect
                    }
                    is PaymentDetectionResult.ConfirmedRenewal -> {
                        scope.launch { giftManager.refreshSupportersWall(syncManager.giftClient) }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        verification = HubVerificationState.Confirmed(detection.grant)
                        return@LaunchedEffect
                    }
                    PaymentDetectionResult.Pending -> Unit
                }
            }
        }
        verification = HubVerificationState.Pending(
            provider = curr.provider,
            baseline = curr.baseline,
            isGuest = false,
            networkError = !anySyncOk,
        )
    }

    val filteredProviders = remember(providers, isMonthly) {
        providers
            .filter { it.enabled && (if (isMonthly) it.supportsMembership else it.supportsOneTime) }
            .sortedBy { it.displayOrder }
    }
    val activeBanner = remember(sceneIdx) {
        PixelArtCatalog.resolveBanner(SupportHeroScenes[sceneIdx])
    }
    val activeTier = if (isMonthly) MonthlyTiers[selectedMonthlyIdx] else OneTimeTiers[selectedOneTimeIdx]

    SettingsScaffold(
        title = "Support Euthopiar",
        onBack = onBack,
        modifier = modifier,
        overlay = { _ ->
            if (showReceiptDialog) {
                PremiereSupportDialog(
                    isReminderMode = false,
                    userEmailOverride = resolvedEmail,
                    onDismiss = { showReceiptDialog = false },
                    onShowMessage = { snackbar.show(it) },
                )
            }
        },
    ) { _ ->
        Spacer(modifier = Modifier.height(4.dp))

        // 1 · Live Pixel-Scene Hero Stage (inspired directly by PremiereSupportDialog)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        sceneIdx = (sceneIdx + 1) % SupportHeroScenes.size
                    },
                ),
        ) {
            AnimatedContent(
                targetState = activeBanner,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn(tween(240, easing = Motion.EaseOutQuint)) togetherWith
                        fadeOut(tween(180, easing = Motion.EaseOutQuint))
                },
                label = "supportHeroScene",
                modifier = Modifier.fillMaxSize(),
            ) { bundled ->
                PixelBannerBitmapImage(
                    bundled = bundled,
                    animate = !reduceMotion,
                    usePreviewTeaser = false,
                    contentDescription = "Preview pixel banner",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.14f),
                            0.46f to Color.Black.copy(alpha = 0.28f),
                            1.0f to Color.Black.copy(alpha = 0.84f),
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GiftedAvatarThumbnail(
                        avatarKey = "gift:pixel_cyber_cat",
                        label = "",
                        contentDescription = "Collector avatar preview",
                        animate = false,
                        usePreviewTeaser = false,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Keep Euthopiar independent",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.5.sp,
                                letterSpacing = (-0.2).sp,
                                color = Color.White,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Free and open source on Mobile & TV",
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.76f),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SupportHeroScenes.indices.forEach { idx ->
                        val active = idx == sceneIdx
                        val dotW by animateDpAsState(
                            targetValue = if (active) 12.dp else 4.dp,
                            animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
                            label = "hubSceneDot",
                        )
                        Box(
                            modifier = Modifier
                                .height(4.dp)
                                .width(dotW)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.36f))
                        )
                    }
                }
            }
        }

        // 2 · One-time / Monthly Toggle
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(SettingsV3Tokens.slab(isAmoled))
                .border(0.75.dp, SettingsV3Tokens.Hairline, CircleShape)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf(false to "One-time", true to "Monthly").forEach { (monthlyFlag, label) ->
                val active = isMonthly == monthlyFlag
                val bg by animateColorAsState(
                    targetValue = if (active) Color.White else Color.Transparent,
                    animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
                    label = "hubCadenceBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (active) Color(0xFF0A0A0D) else SettingsV3Tokens.TextSecondary,
                    animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
                    label = "hubCadenceFg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(bg)
                        .pressable(
                            scaleDown = 0.97f,
                            role = Role.Tab,
                            onClick = {
                                if (!active) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isMonthly = monthlyFlag
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = fg,
                        ),
                    )
                }
            }
        }

        // 3 · Live Tier Selector Pills (synced to live Supporter tiers)
        Spacer(modifier = Modifier.height(10.dp))
        val tierList = if (isMonthly) MonthlyTiers else OneTimeTiers
        val selectedTierIdx = if (isMonthly) selectedMonthlyIdx else selectedOneTimeIdx
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tierList.forEachIndexed { idx, tier ->
                val active = idx == selectedTierIdx
                val cardBg by animateColorAsState(
                    targetValue = if (active) Color.White else SettingsV3Tokens.slab(isAmoled),
                    animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
                    label = "hubTierBg",
                )
                val ink = if (active) Color(0xFF0A0A0D) else SettingsV3Tokens.TextPrimary
                val subInk = if (active) Color(0xFF0A0A0D).copy(alpha = 0.68f) else SettingsV3Tokens.TextMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(
                            width = 0.75.dp,
                            color = if (active) Color.White else SettingsV3Tokens.Hairline,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .pressable(
                            scaleDown = 0.96f,
                            role = Role.Tab,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isMonthly) selectedMonthlyIdx = idx else selectedOneTimeIdx = idx
                            },
                        )
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = tier.amount,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = ink,
                        ).tabularNumbers(),
                        maxLines = 1,
                    )
                    Text(
                        text = tier.label,
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.sp,
                            color = subInk,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Text(
            text = "${activeTier.label} · ${activeTier.perkSummary}",
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 11.5.sp,
                color = SettingsV3Tokens.TextMuted,
            ),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
        )

        // 4 · Inline Live Verification State Banner (zero interrupting popups)
        AnimatedVisibility(
            visible = verification !is HubVerificationState.Idle,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.86f, stiffness = 420f)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(160)),
        ) {
            Column {
                when (val st = verification) {
                    is HubVerificationState.Checking -> SettingsV3Slab(isAmoled = isAmoled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (awaitingExternalReturn) "Complete payment on ${st.provider.shortName}" else "Checking payment",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = SettingsV3Tokens.TextPrimary,
                                    ),
                                )
                                Text(
                                    text = if (awaitingExternalReturn) "Return here when done to verify"
                                    else "Check $pollCheckIndex of ${PaymentVerificationEngine.VERIFICATION_BACKOFF_DELAYS_MS.size}",
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.5.sp,
                                        color = SettingsV3Tokens.TextMuted,
                                    ).tabularNumbers(),
                                )
                            }
                            Text(
                                text = if (awaitingExternalReturn) "Check" else "Stop",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = SettingsV3Tokens.TextPrimary,
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .pressable(scaleDown = 0.95f) {
                                        if (awaitingExternalReturn) {
                                            awaitingExternalReturn = false
                                            attemptCounter++
                                            verification = st.copy(startImmediately = true, attempt = attemptCounter)
                                        } else {
                                            verification = HubVerificationState.Idle
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    is HubVerificationState.Confirmed -> SettingsV3Slab(isAmoled = isAmoled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(EuthopiarColors.Success.copy(alpha = 0.18f))
                                    .border(0.8.dp, EuthopiarColors.Success.copy(alpha = 0.44f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = EuthopiarColors.Success,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gift unlocked",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = SettingsV3Tokens.TextPrimary,
                                    ),
                                )
                                Text(
                                    text = "Ready to unwrap in your Gift Box",
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.5.sp,
                                        color = SettingsV3Tokens.TextMuted,
                                    ),
                                )
                            }
                            Text(
                                text = "Open",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = Color(0xFF0A0A0D),
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .pressable(scaleDown = 0.95f) {
                                        verification = HubVerificationState.Idle
                                        if (onOpenGiftBox != null) onOpenGiftBox()
                                        else giftManager.requestOpenGiftBox(st.grant.id)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                    is HubVerificationState.Pending -> SettingsV3Slab(isAmoled = isAmoled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        st.isGuest -> "Sign in to auto-verify perks"
                                        st.networkError -> "Connection interrupted"
                                        else -> "Not confirmed yet"
                                    },
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = SettingsV3Tokens.TextPrimary,
                                    ),
                                )
                                Text(
                                    text = when {
                                        st.isGuest -> "Sign in with Google or link receipt below"
                                        else -> "Retry check or link receipt manually"
                                    },
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.5.sp,
                                        color = SettingsV3Tokens.TextMuted,
                                    ),
                                )
                            }
                            Text(
                                text = if (st.isGuest) "Link" else "Retry",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .pressable(scaleDown = 0.95f) {
                                        if (st.isGuest) {
                                            showReceiptDialog = true
                                        } else {
                                            attemptCounter++
                                            pollCheckIndex = 0
                                            verification = HubVerificationState.Checking(
                                                provider = st.provider,
                                                baseline = st.baseline,
                                                startImmediately = true,
                                                attempt = attemptCounter,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                    HubVerificationState.Idle -> Unit
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 5 · Official Donation Platform Cards (exact vector marks + payment chips)
        SettingsV3SectionLabel(title = "Choose platform")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            filteredProviders.forEach { provider ->
                val key = provider.brandStyle.trim().lowercase(Locale.US)
                val (badgeBg, badgeTint, cardBrush, cardBorder) = when (key) {
                    "patreon" -> Quad(
                        Color.White.copy(alpha = 0.18f), Color.White,
                        Brush.linearGradient(listOf(Color(0xFFC93B22), Color(0xFFB3321B))),
                        Color.White.copy(alpha = 0.18f),
                    )
                    "kofi" -> Quad(
                        Color.White.copy(alpha = 0.18f), Color.White,
                        Brush.linearGradient(listOf(Color(0xFFCC3654), Color(0xFFB32D48))),
                        Color.White.copy(alpha = 0.18f),
                    )
                    "github" -> Quad(
                        Color(0xFFF472B6).copy(alpha = 0.16f), Color(0xFFF472B6),
                        Brush.linearGradient(listOf(Color(0xFF1A1F2B), Color(0xFF151923))),
                        Color(0xFFF472B6).copy(alpha = 0.36f),
                    )
                    "gram", "ton" -> Quad(
                        Color.White.copy(alpha = 0.18f), Color.White,
                        Brush.linearGradient(listOf(Color(0xFF0070B8), Color(0xFF005F9E))),
                        Color.White.copy(alpha = 0.20f),
                    )
                    else -> Quad(
                        Color.White.copy(alpha = 0.14f), Color.White,
                        Brush.linearGradient(listOf(Color(0xFF1C1C1E), Color(0xFF161618))),
                        SettingsV3Tokens.Hairline,
                    )
                }
                val isCrypto = !provider.supportsAutoVerify && provider.id.equals("gram", ignoreCase = true)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBrush)
                        .border(0.85.dp, cardBorder, RoundedCornerShape(14.dp))
                        .pressable(
                            scaleDown = 0.985f,
                            role = Role.Button,
                            onClick = {
                                if (isCrypto) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    activeQrTab = HubQrTab.GRAM
                                    qrExpanded = !qrExpanded
                                } else {
                                    startCheckout(provider, launchUrl = true)
                                }
                            },
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeBg)
                                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            ProviderBrandIcon(brandStyle = provider.brandStyle, tint = badgeTint, size = 20.dp)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = provider.name,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = provider.feeNote?.takeIf { it.isNotBlank() } ?: when {
                                    isCrypto -> "Auto-detected on TON · every 2 min"
                                    provider.zeroFee -> "0% platform fee · auto-verified"
                                    else -> "Cards & PayPal · auto-verified"
                                },
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isCrypto) Icons.Outlined.QrCode2 else Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    if (provider.paymentMethods.isNotEmpty()) {
                        PaymentMethodTagRow(
                            methods = provider.paymentMethods,
                            brandStyle = provider.brandStyle,
                        )
                    }
                }
            }
        }

        // 6 · Inline Expandable QR Drawer (real GRAM / Ko-fi drawables!)
        AnimatedVisibility(
            visible = qrExpanded,
            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.85f, stiffness = 400f)),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(150)) + shrinkVertically(tween(180)),
        ) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                SettingsV3Slab(isAmoled = isAmoled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            listOf(HubQrTab.GRAM to "GRAM / TON", HubQrTab.KOFI to "Ko-fi QR").forEach { (tab, label) ->
                                val active = activeQrTab == tab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color.Transparent)
                                        .pressable(scaleDown = 0.96f, role = Role.Tab) { activeQrTab = tab },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (active) Color(0xFF0A0A0D) else SettingsV3Tokens.TextSecondary,
                                        ),
                                    )
                                }
                            }
                        }

                        Image(
                            painter = painterResource(
                                id = if (activeQrTab == HubQrTab.GRAM) R.drawable.qr_gram else R.drawable.qr_kofi
                            ),
                            contentDescription = if (activeQrTab == HubQrTab.GRAM) "GRAM / TON QR code" else "Ko-fi QR code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(176.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp),
                        )

                        Text(
                            text = if (activeQrTab == HubQrTab.GRAM) {
                                "Include your Google email in the transfer memo so perks arrive automatically."
                            } else {
                                "Scan with another device using your Google account email at checkout."
                            },
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = SettingsV3Tokens.TextSecondary,
                            ),
                            textAlign = TextAlign.Center,
                        )

                        if (activeQrTab == HubQrTab.GRAM) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .pressable(scaleDown = 0.98f) {
                                        copyToClipboard("TON address", SupporterConfig.GRAM_TON_ADDRESS) {
                                            copiedAddress = true
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val addr = SupporterConfig.GRAM_TON_ADDRESS
                                Text(
                                    text = "${addr.take(10)}…${addr.takeLast(8)}",
                                    style = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        color = SettingsV3Tokens.TextPrimary,
                                    ),
                                )
                                Icon(
                                    imageVector = if (copiedAddress) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy address",
                                    tint = if (copiedAddress) EuthopiarColors.Success else SettingsV3Tokens.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.09f))
                                        .pressable(scaleDown = 0.97f) {
                                            val kofi = providers.firstOrNull { it.supportsAutoVerify }
                                                ?: SupporterConfig.activeDefaultProviders().first()
                                            startCheckout(kofi, launchUrl = false)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Check now",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            color = Color.White,
                                        ),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .pressable(scaleDown = 0.97f) {
                                            val gramUrl = providers.firstOrNull { it.id.equals("gram", ignoreCase = true) }
                                                ?.url?.takeIf { it.startsWith("https://", ignoreCase = true) }
                                                ?: SupporterConfig.GRAM_TON_URL
                                            openExternalSupportUrl(gramUrl, "GRAM / TON")
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Open wallet",
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF0A0A0D),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7 · Email Match & Manual Receipt Fallback
        SettingsV3SectionLabel(title = "Verification & receipts")
        SettingsV3Slab(isAmoled = isAmoled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .pressable(scaleDown = 0.985f, enabled = resolvedEmail != null) {
                        resolvedEmail?.let { email ->
                            copyToClipboard("Account email", email) { copiedEmail = true }
                        }
                    }
                    .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = resolvedEmail ?: "No Google account linked",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (resolvedEmail != null) "Use this email at checkout for instant perks" else "Sign in from Settings to auto-match",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = SettingsV3Tokens.TextMuted,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (resolvedEmail != null) {
                    Icon(
                        imageVector = if (copiedEmail) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "Copy email",
                        tint = if (copiedEmail) EuthopiarColors.Success else SettingsV3Tokens.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            SettingsV3Divider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .pressable(scaleDown = 0.985f) { showReceiptDialog = true }
                    .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Have a receipt ID?",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextPrimary,
                        ),
                    )
                    Text(
                        text = "Link Patreon, Ko-fi, or legacy receipt",
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 11.5.sp,
                            color = SettingsV3Tokens.TextMuted,
                        ),
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = SettingsV3Tokens.ChevronTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (onOpenSupportersWall != null) {
                SettingsV3Divider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .pressable(scaleDown = 0.985f) { onOpenSupportersWall() }
                        .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Supporters wall",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = SettingsV3Tokens.TextPrimary,
                        ),
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = SettingsV3Tokens.ChevronTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
