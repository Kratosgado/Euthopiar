package com.euthopiar.ui.gifts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WorkspacePremium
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.core.gifts.BmacSupporterEntry
import com.euthopiar.data.common.DonationConfig
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.ui.settings.components.OpenSettingsSectionHeader
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsTokens
import com.euthopiar.ui.settings.components.settingsGlass
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.ShapeCard
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private enum class SupporterFilterTab(val label: String) {
    ALL("All"),
    MEMBERS("Members"),
    DONATORS("Donators"),
}

@Composable
fun SupportersWallScreen(
    onBack: () -> Unit,
    onOpenGiftBox: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }

    val wall by giftManager.supportersWall.collectAsState()
    var isLoading by remember { mutableStateOf(wall == null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var activeFilter by remember { mutableStateOf(SupporterFilterTab.ALL) }

    fun loadWall(isManual: Boolean) {
        coroutineScope.launch {
            if (isManual) isRefreshing = true else if (wall == null) isLoading = true
            loadError = null
            val res = giftManager.refreshSupportersWall(syncManager.giftClient)
            isLoading = false
            isRefreshing = false
            res.exceptionOrNull()?.let { err ->
                if (wall == null) {
                    loadError = "Unable to load Buy Me a Coffee supporters right now."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadWall(isManual = false)
    }

    val members = remember(wall) { wall?.members.orEmpty() }
    val donators = remember(wall) { wall?.donators.orEmpty() }
    val totalCount = members.size + donators.size

    SettingsScaffold(
        title = "BMAC Supporters",
        onBack = onBack,
        modifier = modifier,
    ) { hazeState ->
        // 1. Hero Community Appreciation Glass Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                .padding(Dimens.spacing16),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .settingsGlass(
                            shape = RoundedCornerShape(SettingsTokens.RadiusTileEmblem),
                            hazeState = hazeState,
                            blurRadius = 18.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Coffee,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Community Wall",
                        style = AppTypography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = EuthopiarColors.TextWhite96,
                        ),
                    )
                    Text(
                        text = "Buy Me a Coffee members & donators helping keep Euthopiar independent.",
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
                            onClickLabel = "Refresh Supporters Wall",
                            onClick = { if (!isRefreshing) loadWall(isManual = true) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh",
                            tint = EuthopiarColors.TextWhite88,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing16))

            // Tabular Metrics Row (Obsidian chrome)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SupporterMetricTile(
                    value = (wall?.membersCount ?: members.size).toString(),
                    label = "Active Members",
                    modifier = Modifier.weight(1f),
                )
                SupporterMetricTile(
                    value = (wall?.donatorsCount ?: donators.size).toString(),
                    label = "Donators",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(Dimens.spacing16))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .clip(ShapeFull)
                        .background(Color.White)
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            role = Role.Button,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(DonationConfig.BUY_ME_A_COFFEE_URL))
                                    )
                                }
                            },
                        )
                        .padding(horizontal = Dimens.spacing12),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Join on BMAC",
                            style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = EuthopiarColors.TextDark,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                if (onOpenGiftBox != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .background(EuthopiarColors.SurfaceSubtle)
                            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = onOpenGiftBox,
                            )
                            .padding(horizontal = Dimens.spacing12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CardGiftcard,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Claim Perks",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 2. Segmented Filter Strip
        Spacer(modifier = Modifier.height(Dimens.spacing16))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SupporterFilterTab.entries.forEach { tab ->
                val count = when (tab) {
                    SupporterFilterTab.ALL -> totalCount
                    SupporterFilterTab.MEMBERS -> members.size
                    SupporterFilterTab.DONATORS -> donators.size
                }
                val selected = activeFilter == tab
                Box(
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(if (selected) Color.White else EuthopiarColors.SurfaceSubtle)
                        .border(
                            width = EuthopiarGlassTokens.HairlineWidth,
                            color = if (selected) Color.White else EuthopiarGlassTokens.HairlineBorder,
                            shape = ShapeFull,
                        )
                        .pressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClick = { activeFilter = tab },
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "${tab.label} ($count)",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (selected) EuthopiarColors.TextDark else EuthopiarColors.TextWhite82,
                        ).tabularNumbers(),
                    )
                }
            }
        }

        // 3. Body Content (Loading / Error / Empty / Members & Donators Lists)
        when {
            isLoading -> {
                Spacer(modifier = Modifier.height(Dimens.spacing24))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                        .padding(Dimens.spacing24),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Loading verified supporters...",
                            style = AppGlassTypography.caption,
                        )
                    }
                }
            }

            loadError != null && totalCount == 0 -> {
                Spacer(modifier = Modifier.height(Dimens.spacing24))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                        .padding(Dimens.spacing20),
                ) {
                    Text(
                        text = loadError.orEmpty(),
                        style = AppGlassTypography.body,
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing12))
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(ShapeFull)
                            .background(Color.White)
                            .pressable(
                                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                                role = Role.Button,
                                onClick = { loadWall(isManual = true) },
                            )
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Try Again",
                            style = AppGlassTypography.primaryButton.copy(fontSize = 12.sp),
                        )
                    }
                }
            }

            totalCount == 0 -> {
                Spacer(modifier = Modifier.height(Dimens.spacing24))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                        .padding(Dimens.spacing20),
                ) {
                    Text(
                        text = "First supporter spots are open",
                        style = AppTypography.titleSmall.copy(color = Color.White),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Every verified Buy Me a Coffee member and donator appears here cleanly with their badge — emails remain strictly private.",
                        style = AppGlassTypography.caption,
                    )
                }
            }

            else -> {
                if (activeFilter != SupporterFilterTab.DONATORS && members.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Buy Me a Coffee members (${members.size})")
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        members.forEach { supporter ->
                            SupporterWallEntryRow(supporter = supporter, hazeState = hazeState)
                        }
                    }
                }

                if (activeFilter != SupporterFilterTab.MEMBERS && donators.isNotEmpty()) {
                    OpenSettingsSectionHeader(title = "Donators (${donators.size})")
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        donators.forEach { supporter ->
                            SupporterWallEntryRow(supporter = supporter, hazeState = hazeState)
                        }
                    }
                }

                val filteredEmpty = (activeFilter == SupporterFilterTab.MEMBERS && members.isEmpty()) ||
                    (activeFilter == SupporterFilterTab.DONATORS && donators.isEmpty())
                if (filteredEmpty) {
                    Spacer(modifier = Modifier.height(Dimens.spacing20))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .settingsGlass(shape = ShapeCard, hazeState = hazeState)
                            .padding(Dimens.spacing16),
                    ) {
                        Text(
                            text = if (activeFilter == SupporterFilterTab.MEMBERS) {
                                "No active BMAC members listed yet."
                            } else {
                                "No one-time BMAC donators listed yet."
                            },
                            style = AppGlassTypography.caption,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupporterMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(ShapeM)
            .background(EuthopiarColors.SurfaceSubtle)
            .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeM)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = value,
            style = AppTypography.titleLarge.tabularNumbers().copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = Color.White,
            ),
            maxLines = 1,
        )
        Text(
            text = label,
            style = AppGlassTypography.caption.copy(
                fontSize = 11.sp,
                color = EuthopiarColors.TextWhite54,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SupporterWallEntryRow(
    supporter: BmacSupporterEntry,
    hazeState: HazeState?,
) {
    val accent = remember(supporter.accentHex) { parseSupporterAccent(supporter.accentHex) }
    val initial = remember(supporter.displayName) {
        supporter.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "E"
    }
    val dateText = remember(supporter.supportedAtMs) {
        if (supporter.supportedAtMs > 0L) {
            SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(supporter.supportedAtMs))
        } else {
            null
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .settingsGlass(shape = ShapeM, hazeState = hazeState)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(EuthopiarColors.SurfaceSubtle)
                .border(
                    width = if (supporter.isMembership || supporter.isFeatured) 1.dp else EuthopiarGlassTokens.HairlineWidth,
                    color = accent.copy(alpha = if (supporter.isMembership || supporter.isFeatured) 0.55f else 0.24f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White,
                ),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = supporter.displayName,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(ShapeFull)
                        .background(EuthopiarColors.SurfaceElevated)
                        .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeFull)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = supporter.tierLabel,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            color = EuthopiarColors.TextWhite88,
                        ),
                        maxLines = 1,
                    )
                }
            }

            if (!supporter.publicNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = supporter.publicNote.orEmpty(),
                    style = AppGlassTypography.caption.copy(
                        fontSize = 12.sp,
                        color = EuthopiarColors.TextWhite72,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (dateText != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (supporter.isMembership) "Member · $dateText" else dateText,
                    style = AppGlassTypography.caption.copy(
                        fontSize = 10.sp,
                        color = EuthopiarColors.TextWhite54,
                    ).tabularNumbers(),
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = when {
                supporter.isMembership -> Icons.Outlined.WorkspacePremium
                supporter.isFeatured -> Icons.Outlined.AutoAwesome
                else -> Icons.Outlined.FavoriteBorder
            },
            contentDescription = null,
            tint = if (supporter.isMembership || supporter.isFeatured) accent.copy(alpha = 0.85f) else EuthopiarColors.TextWhite45,
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun parseSupporterAccent(hex: String?): Color {
    val clean = hex?.trim().orEmpty()
    if (clean.isEmpty()) return Color.White
    return runCatching {
        Color(android.graphics.Color.parseColor(clean))
    }.getOrDefault(Color.White)
}
