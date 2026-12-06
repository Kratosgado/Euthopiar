package com.euthopiar.ui.gifts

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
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
import com.euthopiar.core.gifts.GiftCategory
import com.euthopiar.core.gifts.GiftEntitlement
import com.euthopiar.core.gifts.GiftGrantRecord
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.profile.ProfileRepository
import com.euthopiar.data.profile.UserProfile
import com.euthopiar.ui.components.RegisterSeparateOverlayWindow
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.profile.ProfileAvatarImage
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
import com.euthopiar.ui.theme.ShapeS
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun categoryAccentColor(category: GiftCategory, overrideHex: String? = null): Color {
    val cleanHex = overrideHex?.takeIf { CosmeticSanitizer.sanitizeHexColor(it, "") == it.trim() }
    if (cleanHex != null) {
        runCatching { return Color(android.graphics.Color.parseColor(cleanHex)) }
    }
    return when (category) {
        GiftCategory.COMMUNITY -> Color(0xFF46D2FF)
        GiftCategory.GOODWILL -> Color(0xFFB388FF)
        GiftCategory.SUPPORTER -> Color(0xFFFFB84D)
    }
}

fun categoryDisplayBadge(category: GiftCategory, customBadge: String? = null): String {
    if (!customBadge.isNullOrBlank()) return customBadge.trim()
    return when (category) {
        GiftCategory.COMMUNITY -> "Community Drop"
        GiftCategory.GOODWILL -> "Creator Gift"
        GiftCategory.SUPPORTER -> "Supporter Perk"
    }
}

fun formatGiftExpirySummary(expiresAtMs: Long?): String {
    if (expiresAtMs == null) return "Lifetime keepsake"
    val df = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    return "Active until ${df.format(Date(expiresAtMs))}"
}

/**
 * Calm obsidian-glass unboxing dialog shown after claiming/unwrapping a gift with cosmetics.
 * Prompts the user immediately to equip any unlocked Avatar or Pixel Scene onto ONE household profile.
 */
@Composable
fun PostUnboxEquipDialog(
    grant: GiftGrantRecord,
    onDismiss: () -> Unit,
    onEquippedFeedback: (String) -> Unit,
) {
    val equippableCosmetics = remember(grant) {
        grant.entitlements.filterIsInstance<GiftEntitlement.CosmeticUnlock>()
    }
    val nonCosmeticLabels = remember(grant) {
        grant.entitlements.mapNotNull { ent ->
            when (ent) {
                is GiftEntitlement.BadgeGrant -> ent.label.ifBlank { ent.key }
                is GiftEntitlement.FeatureUnlock -> ent.label.ifBlank { ent.key }
                is GiftEntitlement.QuotaOverride -> ent.label.ifBlank { "${ent.key}: ${ent.limit}" }
                else -> null
            }
        }
    }

    val profiles by ProfileRepository.profiles.collectAsState()
    val activeProfileId by ProfileRepository.activeProfileId.collectAsState()
    var selectedCosmeticIndex by remember(grant.id) { mutableIntStateOf(0) }
    val selectedCosmetic = equippableCosmetics.getOrNull(selectedCosmeticIndex)
    var pendingTransfer by remember { mutableStateOf<Pair<UserProfile, UserProfile>?>(null) }

    val accentColor = remember(grant) {
        categoryAccentColor(grant.categoryEnum, grant.presentation.accentHex)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        RegisterSeparateOverlayWindow()
        ApplyWindowBlurEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = EuthopiarGlassTokens.ScrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .glassElevationShadow(cornerRadius = 24.dp)
                    .euthopiarGlassCard(shape = ShapeDialog, blurRadius = EuthopiarGlassTokens.BlurRadius)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.spacing20)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.16f))
                                .border(EuthopiarGlassTokens.HairlineWidth, accentColor.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CardGiftcard,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(Dimens.spacing12))
                        Column {
                            Text(
                                text = categoryDisplayBadge(grant.categoryEnum, grant.presentation.badgeText).uppercase(),
                                style = AppGlassTypography.caption.copy(
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.6.sp
                                )
                            )
                            Text(
                                text = grant.title,
                                style = AppGlassTypography.sheetTitle.copy(fontSize = 18.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                role = Role.Button,
                                onClickLabel = "Close",
                                onClick = onDismiss
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(Dimens.iconM)
                        )
                    }
                }

                if (!grant.creatorNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "\"${grant.creatorNote}\"",
                        style = AppGlassTypography.body.copy(
                            color = EuthopiarColors.TextWhite88,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeM)
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
                            .padding(horizontal = Dimens.spacing12, vertical = 10.dp)
                    )
                }

                if (nonCosmeticLabels.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Also unlocked: ${nonCosmeticLabels.joinToString(" · ")}",
                        style = AppGlassTypography.caption.copy(color = Color(0xFF6EF2B7))
                    )
                }

                if (equippableCosmetics.isNotEmpty() && selectedCosmetic != null) {
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    HairlineDivider()
                    Spacer(modifier = Modifier.height(14.dp))

                    if (equippableCosmetics.size > 1) {
                        Text(
                            text = "Select unlocked item (${selectedCosmeticIndex + 1}/${equippableCosmetics.size})",
                            style = AppGlassTypography.caption
                        )
                        Spacer(modifier = Modifier.height(Dimens.spacing8))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            equippableCosmetics.forEachIndexed { idx, item ->
                                val chosen = idx == selectedCosmeticIndex
                                Box(
                                    modifier = Modifier
                                        .clip(ShapeM)
                                        .background(
                                            if (chosen) accentColor.copy(alpha = 0.20f)
                                            else EuthopiarColors.SurfaceSubtle
                                        )
                                        .border(
                                            EuthopiarGlassTokens.HairlineWidth,
                                            if (chosen) accentColor.copy(alpha = 0.85f) else EuthopiarGlassTokens.HairlineBorder,
                                            ShapeM
                                        )
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                            role = Role.Tab,
                                            onClick = { selectedCosmeticIndex = idx }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = item.label.ifBlank { item.key },
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (chosen) Color.White else EuthopiarColors.TextWhite72
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    // Visual preview of chosen cosmetic
                    CosmeticMiniPreviewCard(selectedCosmetic, accentColor)

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Equip onto which profile?",
                        style = AppGlassTypography.body.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    Text(
                        text = "Only one household profile can wear a gifted look at a time.",
                        style = AppGlassTypography.caption
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val slotWire = selectedCosmetic.slot.wireName
                    val cleanKey = CosmeticSanitizer.sanitizeCosmeticKey(selectedCosmetic.key) ?: selectedCosmetic.key

                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                        profiles.forEach { prof ->
                            val alreadyOnThis = if (selectedCosmetic.slot == CosmeticSlot.AVATAR_PRESET) {
                                prof.avatarId == cleanKey
                            } else {
                                prof.equippedCosmetics[slotWire] == cleanKey
                            }
                            val currentOwner = ProfileRepository.findProfileWearingCosmetic(
                                slot = slotWire,
                                key = cleanKey,
                                excludeProfileId = prof.id
                            )
                            val isActiveProf = prof.id == activeProfileId

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ShapeM)
                                    .background(
                                        if (alreadyOnThis) accentColor.copy(alpha = 0.16f)
                                        else Color.White.copy(alpha = 0.05f)
                                    )
                                    .border(
                                        EuthopiarGlassTokens.HairlineWidth,
                                        if (alreadyOnThis) accentColor.copy(alpha = 0.70f)
                                        else EuthopiarGlassTokens.HairlineBorder,
                                        ShapeM
                                    )
                                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                        role = Role.Button,
                                        onClick = {
                                            if (currentOwner != null) {
                                                pendingTransfer = prof to currentOwner
                                            } else {
                                                ProfileRepository.equipCosmeticExclusive(prof.id, slotWire, cleanKey)
                                                onEquippedFeedback("Equipped ${selectedCosmetic.label.ifBlank { cleanKey }} on ${prof.name}")
                                                if (equippableCosmetics.size <= 1) onDismiss()
                                            }
                                        }
                                    )
                                    .padding(horizontal = Dimens.spacing12, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileAvatarImage(avatarId = prof.avatarId, size = 34.dp)
                                Spacer(modifier = Modifier.width(Dimens.spacing12))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isActiveProf) "${prof.name} · Active" else prof.name,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 14.sp,
                                            color = Color.White
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = when {
                                        alreadyOnThis -> "Currently equipped here"
                                        currentOwner != null -> "On ${currentOwner.name} · tap to transfer"
                                        else -> "Tap to equip here"
                                    }
                                    Text(
                                        text = sub,
                                        style = AppGlassTypography.caption.copy(
                                            color = if (alreadyOnThis) accentColor else EuthopiarColors.TextWhite54
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = when {
                                        alreadyOnThis -> Icons.Outlined.Check
                                        currentOwner != null -> Icons.Outlined.SwapHoriz
                                        else -> Icons.Outlined.AutoAwesome
                                    },
                                    contentDescription = null,
                                    tint = if (alreadyOnThis) accentColor else EuthopiarColors.TextWhite54,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    pendingTransfer?.let { (targetProf, ownerProf) ->
                        Spacer(modifier = Modifier.height(Dimens.spacing12))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeM)
                                .background(Color(0xFFFFB84D).copy(alpha = 0.14f))
                                .border(EuthopiarGlassTokens.HairlineWidth, Color(0xFFFFB84D).copy(alpha = 0.50f), ShapeM)
                                .padding(Dimens.spacing12),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Move from ${ownerProf.name} to ${targetProf.name}?",
                                style = AppGlassTypography.caption.copy(color = Color.White),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing8))
                            Box(
                                modifier = Modifier
                                    .clip(ShapeFull)
                                    .background(Color.White)
                                    .pressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClick = {
                                            ProfileRepository.equipCosmeticExclusive(targetProf.id, slotWire, cleanKey)
                                            pendingTransfer = null
                                            onEquippedFeedback("Moved ${selectedCosmetic.label.ifBlank { cleanKey }} to ${targetProf.name}")
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Move",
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

                Spacer(modifier = Modifier.height(Dimens.spacing16))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .clip(ShapeFull)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (equippableCosmetics.isNotEmpty()) "Done · Keep in Vault" else "Done",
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

@Composable
private fun CosmeticMiniPreviewCard(
    cosmetic: GiftEntitlement.CosmeticUnlock,
    accentColor: Color,
) {
    val cleanKey = CosmeticSanitizer.sanitizeCosmeticKey(cosmetic.key) ?: cosmetic.key
    val title = cosmetic.label.ifBlank { cleanKey }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeM)
            .background(EuthopiarColors.SurfaceSubtle)
            .border(EuthopiarGlassTokens.HairlineWidth, accentColor.copy(alpha = 0.40f), ShapeM)
            .padding(Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (cosmetic.slot == CosmeticSlot.PIXEL_BANNER) {
            val banner = remember(cleanKey, title) { PixelArtCatalog.resolveBanner(cleanKey, title) }
            PixelBannerBitmapImage(
                bundled = banner,
                remoteArtUrl = cosmetic.artUrl,
                animate = true,
                contentDescription = title,
                modifier = Modifier
                    .size(width = 76.dp, height = 38.dp)
                    .clip(ShapeS)
                    .border(EuthopiarGlassTokens.HairlineWidth, accentColor.copy(alpha = 0.5f), ShapeS)
            )
        } else {
            com.euthopiar.ui.profile.GiftedAvatarThumbnail(
                avatarKey = cleanKey,
                label = title,
                artUrl = cosmetic.artUrl,
                contentDescription = title,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .border(EuthopiarGlassTokens.HairlineWidth, accentColor.copy(alpha = 0.6f), CircleShape)
            )
        }
        Spacer(modifier = Modifier.width(Dimens.spacing12))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color.White
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (cosmetic.slot == CosmeticSlot.PIXEL_BANNER) {
                    "Pixel Scene · Settings Card, Home Header & Switcher"
                } else {
                    "Custom Avatar · Added to Profile Avatar Row"
                },
                style = AppGlassTypography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
