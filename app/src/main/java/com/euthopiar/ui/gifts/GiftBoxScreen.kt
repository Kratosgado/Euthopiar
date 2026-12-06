package com.euthopiar.ui.gifts

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.BuildConfig as CoreBuildConfig
import com.euthopiar.core.gifts.CosmeticSanitizer
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.GiftApiException
import com.euthopiar.core.gifts.GiftEntitlement
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.GiftStatus
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.GiftRedeemOutcome
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.profile.ProfileRepository
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.settings.components.OpenSettingsSectionHeader
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsTokens
import com.euthopiar.ui.settings.components.settingsGlass
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.util.findActivity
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

    val session by syncManager.sessionFlow.collectAsState()
    val entitlements = LocalEntitlements.current
    val grants by giftManager.grants.collectAsState()
    val pendingCode by giftManager.pendingGiftCode.collectAsState()
    val isSyncing by giftManager.isSyncing.collectAsState()
    val clockTampered by giftManager.clockTamperDetected.collectAsState()
    val profiles by ProfileRepository.profiles.collectAsState()

    var codeInput by remember { mutableStateOf("") }
    var codeStatusMessage by remember { mutableStateOf<String?>(null) }
    var codeIsError by remember { mutableStateOf(false) }
    var isRedeeming by remember { mutableStateOf(false) }

    var bmacClaimExpanded by remember { mutableStateOf(false) }
    var bmacEmailInput by remember { mutableStateOf("") }
    var bmacIdInput by remember { mutableStateOf("") }
    var bmacStatusMessage by remember { mutableStateOf<String?>(null) }
    var bmacIsError by remember { mutableStateOf(false) }
    var isClaimingBmac by remember { mutableStateOf(false) }

    var equipDialogGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var choicePickerGrant by remember { mutableStateOf<GiftGrantRecord?>(null) }
    var pendingTransferConfirm by remember { mutableStateOf<Pair<String, String>?>(null) }
    var unwrappingGrantId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingCode) {
        if (!pendingCode.isNullOrBlank() && codeInput.isBlank()) {
            codeInput = pendingCode.orEmpty()
        }
    }

    LaunchedEffect(session?.userId) {
        val uid = session?.userId
        if (!uid.isNullOrBlank()) {
            giftManager.syncWithServer(syncManager.giftClient, uid, forceRefresh = false)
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

    SettingsScaffold(
        title = "Creator Gift Box",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->
        // 1. Verified Google Identity Status Card
        val currentSession = session
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeCard)
                .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                .padding(Dimens.spacing16)
        ) {
            if (currentSession == null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF46D2FF).copy(alpha = 0.14f))
                                .border(EuthopiarGlassTokens.HairlineWidth, Color(0xFF46D2FF).copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = Color(0xFF46D2FF),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(Dimens.spacing12))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Sign-In Required",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            )
                            Text(
                                text = "Only your Google account can unwrap creator gifts and keep unlocked items synced across installs.",
                                style = AppGlassTypography.caption
                            )
                        }
                    }

                    if (!pendingCode.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Code $pendingCode is saved and will claim automatically when you sign in.",
                            style = AppGlassTypography.caption.copy(color = Color(0xFF6EF2B7))
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = {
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
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Sign in with Google to Unlock",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = EuthopiarColors.TextDark
                            )
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSession.email ?: "Verified Google Account",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (clockTampered) {
                                    "Device clock mismatch detected — tap Refresh to verify"
                                } else {
                                    "Verified vault · Rev v${entitlements.entitlementVersion}"
                                },
                                style = AppGlassTypography.caption.copy(
                                    color = if (clockTampered) Color(0xFFFFB84D) else EuthopiarColors.TextWhite54
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .clip(CircleShape)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = "Refresh Gift Box",
                                    onClick = {
                                        coroutineScope.launch {
                                            val res = giftManager.syncWithServer(
                                                syncManager.giftClient,
                                                currentSession.userId,
                                                forceRefresh = true
                                            )
                                            res.exceptionOrNull()?.let { err ->
                                                val code = (err as? GiftApiException)?.code ?: ""
                                                onShowMessage(GiftManager.humanizeGiftError(code, err.message))
                                            }
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (entitlements.unlockedBadges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            entitlements.unlockedBadges.forEach { badge ->
                                Row(
                                    modifier = Modifier
                                        .clip(ShapeFull)
                                        .background(Color(0xFF6EF2B7).copy(alpha = 0.14f))
                                        .border(EuthopiarGlassTokens.HairlineWidth, Color(0xFF6EF2B7).copy(alpha = 0.45f), ShapeFull)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color(0xFF6EF2B7),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = badge.label.ifBlank { badge.key },
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))

        // 2. Waiting to Unwrap Direct Drops
        if (unopenedGrants.isNotEmpty()) {
            OpenSettingsSectionHeader(title = "Waiting to unwrap (${unopenedGrants.size})")
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                unopenedGrants.forEach { grant ->
                    val accent = categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeCard)
                            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                            .border(EuthopiarGlassTokens.HairlineWidth, accent.copy(alpha = 0.55f), ShapeCard)
                            .padding(Dimens.spacing16)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText).uppercase(),
                                style = AppGlassTypography.caption.copy(
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(Dimens.spacing4))
                            Text(
                                text = grant.title,
                                style = AppGlassTypography.sheetTitle.copy(fontSize = 16.sp)
                            )
                            if (!grant.creatorNote.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(Dimens.spacing4))
                                Text(
                                    text = "\"${grant.creatorNote}\"",
                                    style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite88)
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing12))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .clip(ShapeFull)
                                    .background(Color.White)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                        role = Role.Button,
                                        onClick = {
                                            if (grant.hasPendingChoices) {
                                                choicePickerGrant = grant
                                                return@pressable
                                            }
                                            val uid = session?.userId ?: return@pressable
                                            if (unwrappingGrantId != null) return@pressable
                                            unwrappingGrantId = grant.id
                                            coroutineScope.launch {
                                                val res = giftManager.unboxGift(syncManager.giftClient, grant.id, uid)
                                                unwrappingGrantId = null
                                                res.fold(
                                                    onSuccess = { opened ->
                                                        if (opened.entitlements.any { it is GiftEntitlement.CosmeticUnlock }) {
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
                                                    }
                                                )
                                            }
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        grant.hasPendingChoices -> "Choose Rewards"
                                        unwrappingGrantId == grant.id -> "Unwrapping..."
                                        else -> "Unwrap Gift"
                                    },
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = EuthopiarColors.TextDark
                                    )
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(Dimens.spacing20))
        }

        // 3. Redeem Gift Code
        OpenSettingsSectionHeader(title = "Redeem secret code")
        Spacer(modifier = Modifier.height(Dimens.spacing8))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShapeCard)
                .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                .padding(Dimens.spacing16)
        ) {
            Text(
                text = "Enter a Creator or Community drop code (e.g. EUTH-7K9P-M2XQ-4VTR).",
                style = AppGlassTypography.caption
            )
            Spacer(modifier = Modifier.height(10.dp))
            GiftMonochromeInputBox(
                value = codeInput,
                onValueChange = {
                    codeInput = it.uppercase()
                    codeStatusMessage = null
                },
                placeholder = "EUTH-XXXX-XXXX-XXXX",
                monospace = true
            )

            AnimatedVisibility(visible = !codeStatusMessage.isNullOrBlank()) {
                Column {
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = codeStatusMessage.orEmpty(),
                        style = AppGlassTypography.caption.copy(
                            color = if (codeIsError) Color(0xFFFF7A7A) else Color(0xFF6EF2B7)
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .clip(ShapeFull)
                    .background(if (codeInput.isBlank()) Color.White.copy(alpha = 0.25f) else Color.White)
                    .pressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                        role = Role.Button,
                        onClick = {
                            if (codeInput.isBlank() || isRedeeming) return@pressable
                            val normalized = CosmeticSanitizer.normalizeGiftCode(codeInput)
                            isRedeeming = true
                            coroutineScope.launch {
                                val outcome = giftManager.redeemCodeOrStash(
                                    giftClient = if (session != null) syncManager.giftClient else null,
                                    rawCode = normalized,
                                    currentUserId = session?.userId,
                                )
                                isRedeeming = false
                                when (outcome) {
                                    is GiftRedeemOutcome.Redeemed -> {
                                        codeInput = ""
                                        codeIsError = false
                                        codeStatusMessage = "Unlocked ${outcome.grant.title}!"
                                        if (outcome.grant.entitlements.any { it is GiftEntitlement.CosmeticUnlock }) {
                                            equipDialogGrant = outcome.grant
                                        }
                                    }
                                    is GiftRedeemOutcome.StashedPendingSignIn -> {
                                        codeIsError = false
                                        codeStatusMessage = "Saved code ${outcome.normalizedCode}. Sign in with Google above to claim it."
                                    }
                                    is GiftRedeemOutcome.Failed -> {
                                        codeIsError = true
                                        codeStatusMessage = outcome.message
                                    }
                                }
                            }
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.ConfirmationNumber,
                        contentDescription = null,
                        tint = EuthopiarColors.TextDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRedeeming) "Redeeming..." else "Redeem Code",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = EuthopiarColors.TextDark
                        )
                    )
                }
            }
        }

        // 4. Sideload-Only Preview Tease & Buy Me a Coffee Support / Receipt Claim & Shift
        if (CoreBuildConfig.IS_SIDELOAD_BUILD) {
            if (!entitlements.hasAnyCosmetics) {
                val activeProfileName = remember(profiles) {
                    profiles.firstOrNull()?.name ?: "Your Profile"
                }
                Spacer(modifier = Modifier.height(Dimens.spacing20))
                OpenSettingsSectionHeader(title = "Creator wardrobe")
                Spacer(modifier = Modifier.height(Dimens.spacing8))
                SupporterCosmeticsPreviewCard(
                    claimButtonLabel = "Claim / Shift",
                    onClaimOrTransferClick = { bmacClaimExpanded = true },
                    onViewSupportersClick = onOpenSupportersWall,
                    previewProfileName = activeProfileName,
                    hazeState = hazeState,
                )
            }
            Spacer(modifier = Modifier.height(Dimens.spacing20))
            OpenSettingsSectionHeader(title = "Creator support")
            Spacer(modifier = Modifier.height(Dimens.spacing8))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeCard)
                    .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                    .padding(Dimens.spacing16)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(EuthopiarColors.SurfaceSubtle)
                                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Coffee,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite96,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Buy Me a Coffee Perks",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                            )
                            Text(
                                text = "Creator thank-you perks synced to one account.",
                                style = AppGlassTypography.caption
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://buymeacoffee.com/TheARCreactorGUY"))
                                        )
                                    }
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Support",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite88,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                if (onOpenSupportersWall != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HairlineDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = onOpenSupportersWall
                            )
                            .padding(vertical = Dimens.spacing8),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "View BMAC Members & Donators Wall",
                            style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite88)
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HairlineDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { bmacClaimExpanded = !bmacClaimExpanded }
                        )
                        .padding(vertical = Dimens.spacing8),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Claim receipt or shift perks to this account?",
                        style = AppGlassTypography.caption.copy(color = EuthopiarColors.TextWhite88)
                    )
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite54,
                        modifier = Modifier.size(18.dp)
                    )
                }

                AnimatedVisibility(visible = bmacClaimExpanded) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GiftMonochromeInputBox(
                            value = bmacEmailInput,
                            onValueChange = { bmacEmailInput = it; bmacStatusMessage = null },
                            placeholder = "Email on your BMAC receipt (e.g. bob@yahoo.com)"
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        GiftMonochromeInputBox(
                            value = bmacIdInput,
                            onValueChange = { bmacIdInput = it; bmacStatusMessage = null },
                            placeholder = "Transaction or Membership ID on receipt"
                        )
                        if (!bmacStatusMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(Dimens.spacing8))
                            Text(
                                text = bmacStatusMessage.orEmpty(),
                                style = AppGlassTypography.caption.copy(
                                    color = if (bmacIsError) Color(0xFFFF7A7A) else Color(0xFF6EF2B7)
                                )
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .clip(ShapeFull)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                    role = Role.Button,
                                    onClick = {
                                        val uid = session?.userId
                                        if (uid == null) {
                                            bmacIsError = true
                                            bmacStatusMessage = "Sign in with Google above before linking a receipt."
                                            return@pressable
                                        }
                                        if (bmacEmailInput.isBlank() || bmacIdInput.isBlank() || isClaimingBmac) return@pressable
                                        isClaimingBmac = true
                                        coroutineScope.launch {
                                            val res = giftManager.claimBmacSupport(
                                                syncManager.giftClient,
                                                bmacEmailInput,
                                                bmacIdInput,
                                                uid
                                            )
                                            isClaimingBmac = false
                                            res.fold(
                                                onSuccess = { grant ->
                                                    bmacEmailInput = ""
                                                    bmacIdInput = ""
                                                    bmacIsError = false
                                                    bmacStatusMessage = "Linked ${grant.title} to your Google account!"
                                                    if (grant.hasPendingChoices) {
                                                        choicePickerGrant = grant
                                                    } else if (grant.entitlements.any { it is GiftEntitlement.CosmeticUnlock }) {
                                                        equipDialogGrant = grant
                                                    }
                                                },
                                                onFailure = { err ->
                                                    val c = (err as? GiftApiException)?.code ?: ""
                                                    if (c == "CLAIM_OWNED_BY_OTHER_ACCOUNT") {
                                                        pendingTransferConfirm = bmacEmailInput to bmacIdInput
                                                    } else {
                                                        bmacIsError = true
                                                        bmacStatusMessage = GiftManager.humanizeGiftError(c, err.message)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isClaimingBmac) "Verifying..." else "Link Supporter Receipt",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        // 5. Unlocked Vault & Active Items
        Spacer(modifier = Modifier.height(Dimens.spacing20))
        OpenSettingsSectionHeader(title = "Your unlocked vault (${activeGrants.size})")
        Spacer(modifier = Modifier.height(Dimens.spacing8))

        if (activeGrants.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ShapeCard)
                    .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                    .padding(Dimens.spacing16)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CardGiftcard,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite45,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing12))
                    Text(
                        text = if (session == null) {
                            "Sign in with Google to view unlocked creator cosmetics and keepsakes."
                        } else {
                            "No unlocked gifts yet. Drops sent to your Google email or redeemed codes appear here."
                        },
                        style = AppGlassTypography.caption
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                activeGrants.forEach { grant ->
                    val accent = categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
                    val cosmetics = grant.entitlements.filterIsInstance<GiftEntitlement.CosmeticUnlock>()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeCard)
                            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                            .border(EuthopiarGlassTokens.HairlineWidth, accent.copy(alpha = 0.35f), ShapeCard)
                            .padding(Dimens.spacing16)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText),
                                    style = AppGlassTypography.caption.copy(color = accent, fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = formatGiftExpirySummary(grant.expiresAtMs),
                                    style = AppGlassTypography.caption
                                )
                            }
                            Spacer(modifier = Modifier.height(Dimens.spacing4))
                            Text(
                                text = grant.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            )
                            if (cosmetics.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    cosmetics.take(3).forEach { item ->
                                        val cleanKey = CosmeticSanitizer.sanitizeCosmeticKey(item.key) ?: item.key
                                        val wornBy = ProfileRepository.findProfileWearingCosmetic(item.slot.wireName, cleanKey)
                                        Row(
                                            modifier = Modifier
                                                .clip(ShapeM)
                                                .background(Color.White.copy(alpha = 0.06f))
                                                .border(
                                                    EuthopiarGlassTokens.HairlineWidth,
                                                    if (wornBy != null) accent.copy(alpha = 0.6f) else EuthopiarGlassTokens.HairlineBorder,
                                                    ShapeM
                                                )
                                                .padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (item.slot == CosmeticSlot.PIXEL_BANNER) {
                                                val banner = remember(cleanKey, item.label) {
                                                    PixelArtCatalog.resolveBanner(cleanKey, item.label)
                                                }
                                                PixelBannerBitmapImage(
                                                    bundled = banner,
                                                    remoteArtUrl = item.artUrl,
                                                    animate = true,
                                                    contentDescription = item.label,
                                                    modifier = Modifier
                                                        .size(width = 34.dp, height = 20.dp)
                                                        .clip(ShapeS)
                                                )
                                            } else {
                                                com.euthopiar.ui.profile.GiftedAvatarThumbnail(
                                                    avatarKey = cleanKey,
                                                    label = item.label,
                                                    artUrl = item.artUrl,
                                                    contentDescription = item.label,
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .clip(CircleShape)
                                                )
                                            }
                                            if (wornBy != null) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = wornBy.name,
                                                    style = AppGlassTypography.caption.copy(color = Color.White, fontSize = 11.sp),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    Box(
                                        modifier = Modifier
                                            .clip(ShapeFull)
                                            .background(Color.White)
                                            .pressable(
                                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                                role = Role.Button,
                                                onClick = { equipDialogGrant = grant }
                                            )
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Equip",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = EuthopiarColors.TextDark
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pastGrants.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Dimens.spacing20))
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
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite42,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = grant.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = EuthopiarColors.TextWhite54
                                )
                            )
                            Text(
                                text = grant.revokeReason ?: if (grant.statusEnum == GiftStatus.REVOKED) "Revoked" else "Expired",
                                style = AppGlassTypography.caption
                            )
                        }
                    }
                }
            }
        }
    }

    equipDialogGrant?.let { grant ->
        PostUnboxEquipDialog(
            grant = grant,
            onDismiss = { equipDialogGrant = null },
            onEquippedFeedback = onShowMessage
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
                }
            )
        }
    }

    pendingTransferConfirm?.let { (transferEmail, transferId) ->
        com.euthopiar.ui.components.EuthopiarGlassDialog(
            title = "Shift Supporter Perks Here?",
            message = "This Buy Me a Coffee membership or donation is currently active on another Google account. Shifting it to this account will immediately revoke those perks & supporter cosmetics from the old account (7-day transfer cooldown applies).",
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
                    )
                    isClaimingBmac = false
                    res.fold(
                        onSuccess = { shiftedGrant ->
                            bmacEmailInput = ""
                            bmacIdInput = ""
                            bmacIsError = false
                            bmacStatusMessage = "Moved ${shiftedGrant.title} to this account!"
                            if (shiftedGrant.hasPendingChoices) {
                                choicePickerGrant = shiftedGrant
                            } else if (shiftedGrant.entitlements.any { it is GiftEntitlement.CosmeticUnlock }) {
                                equipDialogGrant = shiftedGrant
                            }
                        },
                        onFailure = { err ->
                            val c = (err as? GiftApiException)?.code ?: ""
                            bmacIsError = true
                            bmacStatusMessage = GiftManager.humanizeGiftError(c, err.message)
                        }
                    )
                }
            },
            onDismiss = { pendingTransferConfirm = null }
        )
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
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(
                    fontFamily = if (monospace) FontFamily.Monospace else AppFontFamily,
                    fontSize = 14.sp,
                    color = EuthopiarColors.TextWhite42
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                letterSpacing = if (monospace) 0.8.sp else 0.sp
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
