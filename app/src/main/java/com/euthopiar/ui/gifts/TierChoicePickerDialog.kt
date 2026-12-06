package com.euthopiar.ui.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.core.gifts.CosmeticSanitizer
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.core.gifts.GiftApiException
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.core.gifts.UnlockedCosmeticItem
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.components.RegisterSeparateOverlayWindow
import com.euthopiar.ui.profile.GiftedAvatarThumbnail
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable
import kotlinx.coroutines.launch

private data class PickableCosmeticOption(
    val slotKey: String,
    val cosmeticKey: String,
    val label: String,
    val artUrl: String? = null,
    val alreadyOwned: Boolean = false,
)

/**
 * Dynamic Obsidian-Glass reward chooser shown when a supporter pack grants pending per-slot
 * choices (such as Tier 2: pick 5 Avatars and 5 Pixel Scenes, or future cosmetic slots).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TierChoicePickerDialog(
    grant: GiftGrantRecord,
    userId: String,
    onDismiss: () -> Unit,
    onFinalized: (GiftGrantRecord) -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val entitlements = LocalEntitlements.current

    val accentColor = remember(grant) {
        categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
    }

    val requiredBySlot = remember(grant) {
        grant.pendingSlotChoices.orEmpty().filterValues { it > 0 }
    }

    var remoteOptionsBySlot by remember(grant.id) { mutableStateOf<Map<String, List<PickableCosmeticOption>>>(emptyMap()) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val selectedBySlot = remember(grant.id) { mutableStateMapOf<String, List<String>>() }

    LaunchedEffect(grant.id) {
        val catalogRes = syncManager.giftClient.fetchCosmeticCatalog()
        val entries = catalogRes.getOrNull().orEmpty()
        if (entries.isNotEmpty()) {
            remoteOptionsBySlot = entries
                .groupBy { it.slot.trim().lowercase() }
                .mapValues { (slotKey, list) ->
                    val slotEnum = CosmeticSlot.fromWire(slotKey)
                    list.mapNotNull { entry ->
                        val cleanKey = CosmeticSanitizer.sanitizeCosmeticKey(entry.cosmeticKey) ?: return@mapNotNull null
                        val owned = slotEnum != null && entitlements.hasCosmetic(slotEnum, cleanKey)
                        PickableCosmeticOption(
                            slotKey = slotKey,
                            cosmeticKey = cleanKey,
                            label = entry.label,
                            artUrl = entry.artUrl,
                            alreadyOwned = owned,
                        )
                    }
                }
        }
    }

    val bundledBySlot = remember(entitlements) {
        val bundled = PixelArtCatalog.allBundledCosmeticDescriptors()
        bundled.entries.associate { (slot, items) ->
            slot.wireName to items.map { item ->
                val clean = CosmeticSanitizer.sanitizeCosmeticKey(item.key) ?: item.key
                PickableCosmeticOption(
                    slotKey = slot.wireName,
                    cosmeticKey = clean,
                    label = item.label,
                    artUrl = item.artUrl,
                    alreadyOwned = entitlements.hasCosmetic(slot, clean),
                )
            }
        }
    }

    val optionsBySlot = remember(requiredBySlot, remoteOptionsBySlot, bundledBySlot) {
        requiredBySlot.keys.associateWith { slotKey ->
            val normSlot = slotKey.trim().lowercase()
            val merged = LinkedHashMap<String, PickableCosmeticOption>()
            remoteOptionsBySlot[normSlot].orEmpty().forEach { merged[it.cosmeticKey] = it }
            bundledBySlot[normSlot].orEmpty().forEach { merged.putIfAbsent(it.cosmeticKey, it) }
            merged.values.toList()
        }
    }

    val effectiveTargets = remember(requiredBySlot, optionsBySlot) {
        requiredBySlot.mapValues { (slotKey, quota) ->
            val unownedCount = optionsBySlot[slotKey].orEmpty().count { !it.alreadyOwned }
            minOf(quota, unownedCount)
        }
    }

    val isReadyToConfirm = effectiveTargets.all { (slotKey, reqCount) ->
        reqCount == 0 || selectedBySlot[slotKey].orEmpty().size == reqCount
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        RegisterSeparateOverlayWindow()
        ApplyWindowBlurEffect(dismissing = isSubmitting)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = EuthopiarGlassTokens.ScrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isSubmitting) onDismiss() },
                )
                .padding(Dimens.spacing20),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .glassElevationShadow(cornerRadius = 24.dp)
                    .euthopiarGlassCard(shape = ShapeDialog, blurRadius = EuthopiarGlassTokens.BlurRadius)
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
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CHOOSE YOUR REWARDS",
                            style = AppGlassTypography.caption.copy(
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                            ),
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = grant.title,
                            style = AppGlassTypography.sheetTitle.copy(fontSize = 18.sp),
                        )
                        Text(
                            text = "Select your supporter rewards below. Items you already own stay marked so you never waste a pick.",
                            style = AppGlassTypography.caption,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .clip(CircleShape)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClick = { if (!isSubmitting) onDismiss() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Dimens.spacing12))
                HairlineDivider()
                Spacer(modifier = Modifier.height(Dimens.spacing12))

                effectiveTargets.entries.forEach { (slotKey, targetCount) ->
                    val options = optionsBySlot[slotKey].orEmpty()
                    val picked = selectedBySlot[slotKey].orEmpty()
                    val slotTitle = formatSlotTitle(slotKey)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = slotTitle,
                            style = AppGlassTypography.sectionLabel,
                        )
                        Text(
                            text = "${picked.size} / $targetCount picked",
                            style = AppGlassTypography.caption.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (picked.size == targetCount) Color(0xFF6EF2B7) else accentColor,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(Dimens.spacing8))

                    if (slotKey.equals(CosmeticSlot.AVATAR_PRESET.wireName, ignoreCase = true)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            options.forEach { opt ->
                                val isPicked = opt.cosmeticKey in picked
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(64.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    opt.alreadyOwned -> Color.White.copy(alpha = 0.04f)
                                                    isPicked -> accentColor.copy(alpha = 0.16f)
                                                    else -> EuthopiarColors.SurfaceSubtle
                                                }
                                            )
                                            .border(
                                                width = if (isPicked) 2.dp else EuthopiarGlassTokens.HairlineWidth,
                                                color = when {
                                                    opt.alreadyOwned -> EuthopiarColors.HairlineDividerSubtle
                                                    isPicked -> accentColor
                                                    else -> EuthopiarGlassTokens.HairlineBorder
                                                },
                                                shape = CircleShape,
                                            )
                                            .pressable(
                                                enabled = !opt.alreadyOwned && !isSubmitting,
                                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                                role = Role.Checkbox,
                                                onClick = {
                                                    errorMessage = null
                                                    selectedBySlot[slotKey] = toggleSelection(picked, opt.cosmeticKey, targetCount)
                                                },
                                            )
                                            .padding(3.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        GiftedAvatarThumbnail(
                                            avatarKey = opt.cosmeticKey,
                                            label = opt.label,
                                            artUrl = opt.artUrl,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape),
                                        )
                                        if (isPicked) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Check,
                                                    contentDescription = "Selected",
                                                    tint = EuthopiarColors.TextDark,
                                                    modifier = Modifier.size(11.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (opt.alreadyOwned) "Owned" else opt.label,
                                        style = AppGlassTypography.caption.copy(
                                            fontSize = 10.sp,
                                            color = if (opt.alreadyOwned) EuthopiarColors.TextWhite42 else EuthopiarColors.TextWhite72,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    } else if (slotKey.equals(CosmeticSlot.PIXEL_BANNER.wireName, ignoreCase = true)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                        ) {
                            options.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                                ) {
                                    rowItems.forEach { opt ->
                                        val isPicked = opt.cosmeticKey in picked
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(ShapeM)
                                                .background(
                                                    if (isPicked) accentColor.copy(alpha = 0.14f)
                                                    else EuthopiarColors.SurfaceSubtle
                                                )
                                                .border(
                                                    width = if (isPicked) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                                    color = when {
                                                        opt.alreadyOwned -> EuthopiarColors.HairlineDividerSubtle
                                                        isPicked -> accentColor
                                                        else -> EuthopiarGlassTokens.HairlineBorder
                                                    },
                                                    shape = ShapeM,
                                                )
                                                .pressable(
                                                    enabled = !opt.alreadyOwned && !isSubmitting,
                                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                                    role = Role.Checkbox,
                                                    onClick = {
                                                        errorMessage = null
                                                        selectedBySlot[slotKey] = toggleSelection(picked, opt.cosmeticKey, targetCount)
                                                    },
                                                ),
                                        ) {
                                            Box {
                                                PixelArtBannerBackdrop(
                                                    bannerKey = opt.cosmeticKey,
                                                    requireEntitlementCheck = false,
                                                    topScrimAlpha = 0.14f,
                                                    bottomScrimAlpha = 0.24f,
                                                    horizontalLeftScrimAlpha = 0.16f,
                                                    showBottomAccentHairline = isPicked,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(3.6f),
                                                )
                                                if (isPicked) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(6.dp)
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(accentColor),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Check,
                                                            contentDescription = "Selected",
                                                            tint = EuthopiarColors.TextDark,
                                                            modifier = Modifier.size(12.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = opt.label,
                                                    style = TextStyle(
                                                        fontFamily = AppFontFamily,
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = 11.sp,
                                                        color = if (opt.alreadyOwned) EuthopiarColors.TextWhite42 else Color.White,
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (opt.alreadyOwned) {
                                                    Text(
                                                        text = "Owned",
                                                        style = AppGlassTypography.caption.copy(fontSize = 9.sp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat(2 - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        // Future-proof fallback renderer for newly introduced cosmetic slots
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                        ) {
                            options.forEach { opt ->
                                val isPicked = opt.cosmeticKey in picked
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                        .clip(ShapeM)
                                        .background(if (isPicked) accentColor.copy(alpha = 0.14f) else EuthopiarColors.SurfaceSubtle)
                                        .border(
                                            width = if (isPicked) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                                            color = if (isPicked) accentColor else EuthopiarGlassTokens.HairlineBorder,
                                            shape = ShapeM,
                                        )
                                        .pressable(
                                            enabled = !opt.alreadyOwned && !isSubmitting,
                                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                            role = Role.Checkbox,
                                            onClick = {
                                                errorMessage = null
                                                selectedBySlot[slotKey] = toggleSelection(picked, opt.cosmeticKey, targetCount)
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = opt.label,
                                        style = AppGlassTypography.body.copy(
                                            color = if (opt.alreadyOwned) EuthopiarColors.TextWhite42 else Color.White,
                                        ),
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = when {
                                            opt.alreadyOwned -> "Owned"
                                            isPicked -> "Selected"
                                            else -> "Select"
                                        },
                                        style = AppGlassTypography.caption.copy(
                                            color = if (isPicked) accentColor else EuthopiarColors.TextWhite54,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = AppGlassTypography.caption.copy(color = Color(0xFFFF7A7A)),
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .clip(ShapeFull)
                        .background(if (isReadyToConfirm && !isSubmitting) Color.White else Color.White.copy(alpha = 0.16f))
                        .pressable(
                            enabled = isReadyToConfirm && !isSubmitting,
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = {
                                isSubmitting = true
                                errorMessage = null
                                coroutineScope.launch {
                                    val payload = effectiveTargets.keys.associateWith { k -> selectedBySlot[k].orEmpty() }
                                    val res = giftManager.finalizeGrantChoices(
                                        giftClient = syncManager.giftClient,
                                        grantId = grant.id,
                                        selectedBySlot = payload,
                                        currentUserId = userId,
                                    )
                                    isSubmitting = false
                                    res.fold(
                                        onSuccess = { finalized -> onFinalized(finalized) },
                                        onFailure = { err ->
                                            val code = (err as? GiftApiException)?.code ?: ""
                                            errorMessage = GiftManager.humanizeGiftError(code, err.message)
                                        },
                                    )
                                }
                            },
                        )
                        .padding(horizontal = Dimens.spacing16),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = if (isReadyToConfirm) EuthopiarColors.TextDark else EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isSubmitting) "Unlocking Picks..." else "Confirm & Unlock Rewards",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = if (isReadyToConfirm) EuthopiarColors.TextDark else EuthopiarColors.TextWhite54,
                            ),
                        )
                    }
                }
            }
        }
    }
}

private fun toggleSelection(
    current: List<String>,
    key: String,
    maxCount: Int,
): List<String> {
    if (key in current) return current - key
    if (current.size >= maxCount) {
        return if (maxCount <= 1) listOf(key) else current.drop(1) + key
    }
    return current + key
}

private fun formatSlotTitle(slotKey: String): String = when (slotKey.trim().lowercase()) {
    "avatar_preset" -> "Avatars"
    "pixel_banner" -> "Pixel Art Scenes"
    else -> slotKey.replace('_', ' ').split(' ').joinToString(" ") { w ->
        w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
