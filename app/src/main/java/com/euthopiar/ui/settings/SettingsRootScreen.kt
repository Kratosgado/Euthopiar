package com.euthopiar.ui.settings

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.core.gifts.CosmeticSlot
import com.euthopiar.data.gifts.GiftManager
import com.euthopiar.data.gifts.LocalEntitlements
import com.euthopiar.data.gifts.PixelArtCatalog
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.preferences.SettingsAmbienceSource
import com.euthopiar.data.profile.CustomAvatarRepository
import com.euthopiar.data.profile.ProfileManager
import com.euthopiar.data.profile.getAvatarGlowColor
import com.euthopiar.ui.components.EuthopiarStickyHeaderBar
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.gifts.PixelArtBannerBackdrop
import com.euthopiar.ui.gifts.VaultGiftConfettiOverlay
import com.euthopiar.ui.gifts.VaultGiftDropCard
import com.euthopiar.ui.gifts.rememberVaultGiftBurstController
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.zIndex
import com.euthopiar.ui.profile.AvatarWithThinRing
import com.euthopiar.ui.profile.ProfileManagementSheet
import com.euthopiar.ui.settings.components.GoogleCloudInlineDrawer
import com.euthopiar.ui.settings.components.settingsPressable
import com.euthopiar.ui.settings.models.SettingsCategory
import com.euthopiar.ui.settings.models.SettingsPage
import com.euthopiar.ui.settings.models.isVisibleFor
import com.euthopiar.ui.settings.search.SettingsSearchBar
import com.euthopiar.ui.settings.search.buildHighlightedSearchText
import com.euthopiar.ui.settings.search.getAllSettingsSearchEntries
import com.euthopiar.ui.settings.search.rankAndGroupSettingsSearchEntries
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalNavigationLayout
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.gpuStaggeredEntrance
import com.euthopiar.ui.theme.liquidBackdropSource
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberActiveScreenLiquidBackdropController
import com.euthopiar.ui.theme.rememberCenteredContentPadding
import com.euthopiar.ui.theme.tabularNumbers
import com.euthopiar.ui.walkthrough.WalkthroughCoordinator
import com.euthopiar.ui.walkthrough.WalkthroughStep
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Palette & geometry for the unslopped Option A V3 Settings hub.
 * Strict 4dp grid, locked 52dp rows, flush 52dp optical divider rail, chevron-only navigation.
 */
private object SettingsHubTokens {
    val CanvasAmoled = Color(0xFF000000)
    val CanvasObsidian = Color(0xFF0A0A0D)
    val SlabAmoled = Color(0xFF1C1C1E)
    val SlabObsidian = Color(0xFF1C1C1E)
    val Hairline = Color.White.copy(alpha = 0.06f)
    val Divider = Color.White.copy(alpha = 0.08f)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9B9BA6)
    val TextMuted = Color(0xFF70707A)
    val IconTint = Color(0xFFFFFFFF)
    val ChevronTint = Color(0xFF5E5E66)
    val PressedOverlay = Color.White.copy(alpha = 0.045f)
    val PillScrimFill = Color(0xFF0C0C10).copy(alpha = 0.56f)
    val PillScrimBorder = Color.White.copy(alpha = 0.16f)

    val SlabRadius = 12.dp
    val SlabShape = RoundedCornerShape(12.dp)
    val SearchShape = RoundedCornerShape(10.dp)
    val ChipShape = RoundedCornerShape(10.dp)
    val RowHeight = 52.dp
    val SearchRowHeight = 64.dp
    val DividerIndent = 52.dp // 16dp slab pad + 24dp icon box + 12dp gap = flush with label
    val SectionGap = 24.dp

    fun canvas(isAmoled: Boolean): Color = if (isAmoled) CanvasAmoled else CanvasObsidian
    fun slab(isAmoled: Boolean): Color = if (isAmoled) SlabAmoled else SlabObsidian
}

private data class SearchChipItem(
    val label: String,
    val query: String,
    val isHistory: Boolean,
)

private val DefaultSuggestedQueries = listOf(
    SearchChipItem("Subtitles", "subtitles", false),
    SearchChipItem("AMOLED", "amoled", false),
    SearchChipItem("Trakt", "trakt", false),
    SearchChipItem("Cache", "cache", false),
    SearchChipItem("Dolby Atmos", "atmos", false),
    SearchChipItem("Gifts", "gift", false),
)
private val KidsSuggestedQueries = listOf(
    SearchChipItem("Subtitles", "subtitles", false),
    SearchChipItem("AMOLED", "amoled", false),
    SearchChipItem("Cache", "cache", false),
    SearchChipItem("Gifts", "gift", false),
)
private val EmptyFallbackQueries = listOf(
    SearchChipItem("Subtitles", "subtitles", false),
    SearchChipItem("HEVC", "hevc", false),
    SearchChipItem("Cache", "cache", false),
    SearchChipItem("Trakt", "trakt", false),
)
private val QuickJumpIds = listOf("subtitles", "amoled_black", "storage_cache", "creator_gifts")

private fun formatRecentDisplayLabel(raw: String): String {
    val trimmed = raw.trim()
    val known = mapOf(
        "amoled" to "AMOLED",
        "oled" to "OLED",
        "hevc" to "HEVC",
        "hdr" to "HDR",
        "tv" to "TV",
        "p2p" to "P2P",
        "dts" to "DTS",
        "ac3" to "AC3",
        "eac3" to "EAC3",
        "subdl" to "SubDL",
        "simkl" to "Simkl",
        "trakt" to "Trakt",
        "atmos" to "Dolby Atmos",
        "gift" to "Gifts",
    )
    known[trimmed.lowercase()]?.let { return it }
    return trimmed.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsRootScreen(
    onNavigateToPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val profileManager = remember { ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()

    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    var showProfileSheet by remember { mutableStateOf(false) }
    var isCloudExpanded by rememberSaveable { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var recentQueries by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    val giftManager = remember(context) { GiftManager.getInstance(context) }
    val unopenedGiftsCount by giftManager.unopenedGiftsCount.collectAsState()
    val vaultBurstController = rememberVaultGiftBurstController()
    var isGiftHoldActive by remember { mutableStateOf(false) }
    var settingsRootOffset by remember { mutableStateOf(Offset.Zero) }
    val siblingAlpha by animateFloatAsState(
        targetValue = if (isGiftHoldActive && !reduceMotion) 0.44f else 1f,
        animationSpec = if (reduceMotion) snap() else tween(180, easing = Motion.EaseOutQuint),
        label = "giftSiblingDim"
    )

    val searchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val hazeState = rememberHazeState()
    val liquidBackdropController = rememberActiveScreenLiquidBackdropController()

    fun openSearch() {
        isSearchOpen = true
    }

    fun dismissSearch() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        searchQuery = ""
        isSearchOpen = false
    }

    fun recordRecent(raw: String) {
        val cleaned = raw.trim().lowercase()
        if (cleaned.length < 2) return
        val next = ArrayList<String>(6)
        next.add(cleaned)
        recentQueries.filterTo(next) { it != cleaned }
        if (next.size > 6) next.subList(6, next.size).clear()
        recentQueries = next
    }

    // Request keyboard focus cleanly after the pinned search layer enters composition
    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            withFrameNanos { }
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    BackHandler(enabled = isSearchOpen || isCloudExpanded) {
        when {
            isSearchOpen -> dismissSearch()
            isCloudExpanded -> isCloudExpanded = false
        }
    }

    val allSearchEntries = remember { getAllSettingsSearchEntries() }
    val currentConfig = LocalConfiguration.current
    val visibleSearchEntries = remember(allSearchEntries, activeProfile) {
        allSearchEntries.filter { it.page.isVisibleFor(activeProfile) }
    }
    val groupedSearchResults = remember(searchQuery, visibleSearchEntries, currentConfig) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            rankAndGroupSettingsSearchEntries(
                entries = visibleSearchEntries,
                rawQuery = searchQuery,
                pageTitleProvider = { page -> context.getString(page.titleRes) },
                categoryTitleProvider = { cat -> context.getString(cat.titleRes) },
                maxResults = 16,
            )
        }
    }
    val quickJumpEntries = remember(visibleSearchEntries) {
        val byId = visibleSearchEntries.associateBy { it.id }
        QuickJumpIds.mapNotNull { byId[it] }
    }
    val hasUserRecents = recentQueries.isNotEmpty()
    val displayedChips = remember(recentQueries, activeProfile) {
        if (recentQueries.isNotEmpty()) {
            recentQueries.map { q ->
                SearchChipItem(
                    label = formatRecentDisplayLabel(q),
                    query = q,
                    isHistory = true,
                )
            }
        } else {
            if (activeProfile.isKids) KidsSuggestedQueries else DefaultSuggestedQueries
        }
    }

    // One-shot GPU entrance tracking across scroll/subpage returns
    val revealedKeys = remember { mutableSetOf<Any>() }
    var hasAnimatedHeader by rememberSaveable { mutableStateOf(false) }
    var headerTriggered by remember { mutableStateOf(hasAnimatedHeader || reduceMotion) }

    LaunchedEffect(Unit) {
        if (!hasAnimatedHeader && !reduceMotion) {
            headerTriggered = true
            hasAnimatedHeader = true
        }
    }

    val headerAlpha by animateFloatAsState(
        targetValue = if (headerTriggered || hasAnimatedHeader || reduceMotion) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "settingsHeaderAlpha"
    )
    val headerTranslationY by animateFloatAsState(
        targetValue = if (headerTriggered || hasAnimatedHeader || reduceMotion) 0f else 8f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringSnappy,
        label = "settingsHeaderY"
    )
    val cloudChevronRotation by animateFloatAsState(
        targetValue = if (isCloudExpanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200, easing = Motion.EaseOutQuint),
        label = "cloudChevronRotation"
    )

    val collapseThresholdPx = with(density) { 52.dp.roundToPx() }
    val showStickyHeader by remember(collapseThresholdPx) {
        derivedStateOf {
            !isSearchOpen && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > collapseThresholdPx)
        }
    }

    val backgroundColor = SettingsHubTokens.canvas(isAmoled)
    val prefs = remember(context) { PreferencesRepository.getInstance(context) }
    val ambienceSource by prefs.settingsAmbienceSource.collectAsState(initial = SettingsAmbienceSource.BANNER)
    val entitlements = LocalEntitlements.current
    val rawBannerKey = activeProfile.equippedPixelBannerKey()
    val hasUnlockedBanner = !rawBannerKey.isNullOrBlank() &&
        entitlements.hasCosmetic(CosmeticSlot.PIXEL_BANNER, rawBannerKey)
    val bannerMeta = remember(rawBannerKey, hasUnlockedBanner) {
        if (hasUnlockedBanner) PixelArtCatalog.resolveBanner(rawBannerKey!!) else null
    }
    val hasCollectorAvatar = activeProfile.avatarId.startsWith("gift:") &&
        entitlements.hasCosmetic(CosmeticSlot.AVATAR_PRESET, activeProfile.avatarId)

    val profileAvatarAccent by produceState(
        initialValue = remember(activeProfile.avatarId) {
            resolveInstantAvatarAccent(activeProfile.avatarId)
        },
        key1 = activeProfile.avatarId,
        key2 = ambienceSource,
    ) {
        if (ambienceSource != SettingsAmbienceSource.PROFILE) return@produceState
        value = withContext(Dispatchers.Default) {
            resolveAvatarAmbienceColor(context, activeProfile.avatarId)
        }
    }

    val activeSourceColor: Color? = when (ambienceSource) {
        SettingsAmbienceSource.BANNER -> bannerMeta?.accentColor
        SettingsAmbienceSource.PROFILE -> profileAvatarAccent
    }
    val hasAmbientLight = activeSourceColor != null
    val ambientAccent by animateColorAsState(
        targetValue = activeSourceColor ?: Color(0xFF8C8C96),
        animationSpec = if (reduceMotion) snap() else tween(420, easing = Motion.EaseOutQuint),
        label = "settingsAmbientAccent"
    )
    val ambientStrength by animateFloatAsState(
        targetValue = if (hasAmbientLight) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(420, easing = Motion.EaseOutQuint),
        label = "settingsAmbientStrength"
    )
    // Pure AMOLED contrast: only top-left glow, Search, and twin pills pick up a gentle tint.
    // Lower slabs stay crisp neutral #1C1C1E on pure #000000 black.
    val ambientSearchFill = lerp(SettingsHubTokens.slab(isAmoled), ambientAccent, 0.055f * ambientStrength)
    val ambientGeneralSlab = lerp(SettingsHubTokens.slab(isAmoled), ambientAccent, 0.03f * ambientStrength)
    val ambientHairline = lerp(Color.White, ambientAccent, 0.16f * ambientStrength).copy(alpha = 0.06f)
    val ambientDivider = SettingsHubTokens.Divider
    val ambientPrimaryPillFill = lerp(Color.White, ambientAccent, 0.20f * ambientStrength)
    val ambientPrimaryPillInk = Color(0xFF0A0A0D)
    val ambientSecondaryPillFill = lerp(Color(0xFF1F1F24), ambientAccent, 0.14f * ambientStrength)
    val ambientSecondaryPillInk = lerp(Color(0xFFF5F5F7), ambientAccent, 0.10f * ambientStrength)
    val ambientSubtitleInk = lerp(SettingsHubTokens.TextSecondary, ambientAccent, 0.18f * ambientStrength)

    val navLayout = LocalNavigationLayout.current
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = if (navLayout.hasBottomNav) {
        Dimens.bottomClearanceFloating + Dimens.spacing24 + navBarBottomInset
    } else {
        Dimens.spacing24 + navBarBottomInset
    }

    val showEcosystem = !activeProfile.isKids && (
        SettingsPage.Plugins.isVisibleFor(activeProfile) ||
            SettingsPage.Integrations.isVisibleFor(activeProfile) ||
            SettingsPage.TvCompanion.isVisibleFor(activeProfile)
        )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .onGloballyPositioned { coords -> settingsRootOffset = coords.positionInRoot() }
    ) {
        // Underlying Settings LazyColumn stays completely frozen at its exact scroll offset when Search opens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(backgroundColor)
                    if (ambientStrength > 0.005f) {
                        // Subtle single top-left ambient light matching YouTube dark mode — dissolves cleanly into pure black
                        val peakAlpha = (if (isAmoled) 0.17f else 0.22f) * ambientStrength
                        val midAlpha = (if (isAmoled) 0.06f else 0.085f) * ambientStrength
                        drawRect(
                            brush = Brush.radialGradient(
                                0.0f to ambientAccent.copy(alpha = peakAlpha),
                                0.42f to ambientAccent.copy(alpha = midAlpha),
                                0.78f to ambientAccent.copy(alpha = 0.012f * ambientStrength),
                                1.0f to Color.Transparent,
                                center = Offset(size.width * 0.14f, 64.dp.toPx()),
                                radius = size.width * 0.90f,
                            )
                        )
                    }
                }
                .hazeSource(state = hazeState)
                .liquidBackdropSource(liquidBackdropController, active = liquidBackdropController != null)
        ) {
            val centeredPadding = rememberCenteredContentPadding(
                maxContentWidth = Dimens.maxContentWidth,
                bottom = listBottomPadding
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = centeredPadding
            ) {
                // 1. Pure minimal header ("Settings" only — zero top-right badges)
                item(key = "header_title") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = Dimens.spacing20)
                            .padding(top = Dimens.spacing24, bottom = Dimens.spacing16)
                            .graphicsLayer {
                                alpha = headerAlpha
                                translationY = headerTranslationY * this.density
                            }
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 32.sp,
                                lineHeight = 37.sp,
                                letterSpacing = (-0.64).sp,
                                color = SettingsHubTokens.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                }

                // 2. Inline Search trigger pill (quiet tinted neutral)
                item(key = "header_search") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .padding(bottom = Dimens.spacing20)
                            .graphicsLayer {
                                alpha = headerAlpha
                                translationY = headerTranslationY * this.density
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(SettingsHubTokens.SearchShape)
                                .background(ambientSearchFill)
                                .border(1.dp, ambientHairline, SettingsHubTokens.SearchShape)
                                .settingsPressable(
                                    scaleDown = 0.985f,
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.settings_search_placeholder),
                                    onClick = { openSearch() }
                                )
                                .padding(horizontal = 14.dp)
                                .tvFocusable(shape = SettingsHubTokens.SearchShape),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = SettingsHubTokens.IconTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_search_short_placeholder),
                                style = AppTypography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    color = SettingsHubTokens.TextMuted
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3. Profile Area (banner strictly constrained inside the rounded profile box — zero edge lighting, zero banner title)
                item(key = "account_cloud_slab") {
                    val profileTierTag = remember(entitlements) {
                        when {
                            entitlements.hasCreatorAllAccess -> "Creator Full Access"
                            entitlements.hasBadge("member_plus") || entitlements.hasFeature("member_plus_access") -> "Member Plus"
                            entitlements.hasBadge("bmac_member") -> "Member"
                            entitlements.hasAllCosmeticsAccess -> "Supporter Plus"
                            entitlements.unlockedBadges.isNotEmpty() -> entitlements.unlockedBadges.first().label.ifBlank { "Supporter" }
                            entitlements.hasAnyCosmetics -> "Supporter"
                            else -> null
                        }
                    }
                    val fallbackSubtitle = when {
                        activeProfile.isKids && activeProfile.isPinLocked -> stringResource(R.string.settings_profile_kids_locked)
                        activeProfile.isKids -> stringResource(R.string.settings_profile_kids)
                        hasUnlockedBanner -> null
                        else -> stringResource(R.string.settings_account_manage_hint)
                    }
                    val profileActionText = if (activeProfile.isKids && activeProfile.isPinLocked) {
                        stringResource(R.string.settings_account_unlock)
                    } else {
                        stringResource(R.string.settings_account_switch)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .graphicsLayer { alpha = siblingAlpha }
                            .gpuStaggeredEntrance(
                                key = "account_cloud_slab",
                                index = 0,
                                revealedKeys = revealedKeys
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (hasUnlockedBanner) Modifier.heightIn(min = 96.dp) else Modifier)
                                .clip(RoundedCornerShape(14.dp))
                                .settingsPressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.settings_account_manage_hint),
                                    onClick = { showProfileSheet = true }
                                )
                                .tvFocusable(shape = RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (hasUnlockedBanner) {
                                PixelArtBannerBackdrop(
                                    bannerKey = rawBannerKey,
                                    animate = true,
                                    topScrimAlpha = 0.16f,
                                    bottomScrimAlpha = 0.30f,
                                    horizontalLeftScrimAlpha = 0.62f,
                                    showBottomAccentHairline = false,
                                    modifier = Modifier.matchParentSize()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = if (hasUnlockedBanner) Dimens.spacing16 else 0.dp,
                                        vertical = if (hasUnlockedBanner) Dimens.spacing20 else 4.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarWithThinRing(
                                    avatarId = activeProfile.avatarId,
                                    avatarSize = if (hasUnlockedBanner) 52.dp else 56.dp,
                                    ringGap = 2.dp,
                                    ringBorderWidth = 1.dp,
                                    ringColor = when {
                                        hasAmbientLight -> ambientPrimaryPillFill.copy(alpha = 0.55f)
                                        hasCollectorAvatar -> GoldAccent.copy(alpha = 0.60f)
                                        else -> Color.White.copy(alpha = 0.22f)
                                    }
                                )

                                Spacer(modifier = Modifier.width(Dimens.spacing12))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = activeProfile.name,
                                        style = TextStyle(
                                            fontFamily = AppFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 20.sp,
                                            lineHeight = 24.sp,
                                            letterSpacing = (-0.3).sp,
                                            color = SettingsHubTokens.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!activeProfile.isKids && profileTierTag != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (hasUnlockedBanner) Color.Black.copy(alpha = 0.38f)
                                                    else ambientAccent.copy(alpha = 0.14f)
                                                )
                                                .border(
                                                    width = 0.6.dp,
                                                    color = Color.White.copy(alpha = if (hasUnlockedBanner) 0.18f else 0.12f),
                                                    shape = CircleShape
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                tint = GoldAccent.copy(alpha = 0.92f),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = profileTierTag,
                                                style = TextStyle(
                                                    fontFamily = AppFontFamily,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 10.5.sp,
                                                    lineHeight = 13.sp,
                                                    color = Color(0xFFF5F5F7).copy(alpha = 0.92f)
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else if (fallbackSubtitle != null) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = fallbackSubtitle,
                                            style = AppTypography.bodySmall.copy(
                                                fontSize = 12.5.sp,
                                                color = ambientSubtitleInk
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Twin ambient-tinted pill buttons (left washed-white primary, right tinted-dark cloud toggle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(ambientPrimaryPillFill)
                                    .settingsPressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClickLabel = profileActionText,
                                        onClick = { showProfileSheet = true }
                                    )
                                    .tvFocusable(shape = CircleShape)
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profileActionText,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp,
                                        color = ambientPrimaryPillInk
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(ambientSecondaryPillFill)
                                    .border(
                                        width = 0.75.dp,
                                        color = ambientHairline.copy(alpha = if (hasUnlockedBanner) 0.14f else 0.08f),
                                        shape = CircleShape
                                    )
                                    .settingsPressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClickLabel = stringResource(R.string.settings_google_cloud_title),
                                        onClick = { isCloudExpanded = !isCloudExpanded }
                                    )
                                    .tvFocusable(shape = CircleShape)
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Cloud,
                                    contentDescription = null,
                                    tint = ambientSecondaryPillInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.settings_google_cloud_title),
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = ambientSecondaryPillInk
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = ambientSecondaryPillInk.copy(alpha = 0.78f),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .graphicsLayer { rotationZ = cloudChevronRotation }
                                )
                            }
                        }

                        // Inline slide-down Google Cloud drawer opens cleanly inside a matching tinted slab
                        AnimatedVisibility(
                            visible = isCloudExpanded,
                            enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(180, easing = Motion.EaseOutQuint)) + expandVertically(tween(240, easing = Motion.EaseOutQuint)),
                            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(120)) + shrinkVertically(tween(180, easing = Motion.EaseOutQuint))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = Dimens.spacing12)
                                    .clip(SettingsHubTokens.SlabShape)
                                    .border(1.dp, ambientHairline, SettingsHubTokens.SlabShape)
                            ) {
                                GoogleCloudInlineDrawer(expanded = true)
                            }
                        }
                    }
                }

                // 3b. Conditional 3D Vault Gift Card (strictly shown ONLY when unopenedGiftsCount > 0)
                if (unopenedGiftsCount > 0) {
                    item(key = "vault_gift_drop") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.spacing20)
                                .padding(top = Dimens.spacing12)
                                .zIndex(10f)
                        ) {
                            VaultGiftDropCard(
                                unopenedCount = unopenedGiftsCount,
                                burstController = vaultBurstController,
                                rootOffsetPx = settingsRootOffset,
                                onHoldActiveChanged = { isGiftHoldActive = it },
                                onOpenGiftBox = { giftManager.requestOpenGiftBox() },
                            )
                        }
                    }
                }

                // 4. General Slab (Playback, Appearance)
                item(key = "section_general") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .padding(top = SettingsHubTokens.SectionGap)
                            .graphicsLayer { alpha = siblingAlpha }
                            .gpuStaggeredEntrance(
                                key = "section_general",
                                index = 1,
                                revealedKeys = revealedKeys
                            )
                    ) {
                        SettingsSlabSectionLabel(stringResource(SettingsCategory.General.titleRes))
                        SettingsGroupSlab(
                            isAmoled = isAmoled,
                            surfaceColor = ambientGeneralSlab,
                            borderColor = SettingsHubTokens.Hairline
                        ) {
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.Playback.titleRes),
                                icon = SettingsPage.Playback.icon,
                                onClick = { onNavigateToPage(SettingsPage.Playback.route) }
                            )
                            SettingsSlabDivider(color = ambientDivider)
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.Appearance.titleRes),
                                icon = SettingsPage.Appearance.icon,
                                onClick = { onNavigateToPage(SettingsPage.Appearance.route) }
                            )
                        }
                    }
                }

                // 5. Ecosystem Slab (Hidden in Kids Mode only)
                if (showEcosystem) {
                    item(key = "section_ecosystem") {
                        val rowDensity = LocalDensity.current
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Dimens.spacing20)
                                .padding(top = SettingsHubTokens.SectionGap)
                                .graphicsLayer { alpha = siblingAlpha }
                                .gpuStaggeredEntrance(
                                    key = "section_ecosystem",
                                    index = 2,
                                    revealedKeys = revealedKeys
                                )
                        ) {
                            SettingsSlabSectionLabel(stringResource(SettingsCategory.Ecosystem.titleRes))
                            SettingsGroupSlab(
                                isAmoled = isAmoled,
                                surfaceColor = SettingsHubTokens.slab(isAmoled),
                                borderColor = SettingsHubTokens.Hairline
                            ) {
                                SettingsChevronRow(
                                    title = stringResource(SettingsPage.Plugins.titleRes),
                                    icon = SettingsPage.Plugins.icon,
                                    onClick = {
                                        WalkthroughCoordinator.instance.onTargetTapped(WalkthroughStep.STEP_2_PLUGINS_TILE)
                                        onNavigateToPage(SettingsPage.Plugins.route)
                                    },
                                    modifier = Modifier.onGloballyPositioned { coordinates ->
                                        val bounds = coordinates.boundsInRoot()
                                        val radiusPx = with(rowDensity) { SettingsHubTokens.SlabRadius.toPx() }
                                        WalkthroughCoordinator.instance.reportTarget(
                                            step = WalkthroughStep.STEP_2_PLUGINS_TILE,
                                            bounds = bounds,
                                            cornerRadiusPx = radiusPx,
                                            isInteractive = false
                                        )
                                    }
                                )
                                SettingsSlabDivider(color = ambientDivider)
                                SettingsChevronRow(
                                    title = stringResource(SettingsPage.Integrations.titleRes),
                                    icon = SettingsPage.Integrations.icon,
                                    onClick = { onNavigateToPage(SettingsPage.Integrations.route) }
                                )
                                SettingsSlabDivider(color = ambientDivider)
                                SettingsChevronRow(
                                    title = stringResource(SettingsPage.TvCompanion.titleRes),
                                    icon = SettingsPage.TvCompanion.icon,
                                    onClick = { onNavigateToPage(SettingsPage.TvCompanion.route) }
                                )
                            }
                        }
                    }
                }

                // 6. Community Slab (Always visible — fixes Kids Mode bug where Gifts & Supporters were hidden)
                item(key = "section_community") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .padding(top = SettingsHubTokens.SectionGap)
                            .graphicsLayer { alpha = siblingAlpha }
                            .gpuStaggeredEntrance(
                                key = "section_community",
                                index = 3,
                                revealedKeys = revealedKeys
                            )
                    ) {
                        SettingsSlabSectionLabel(stringResource(R.string.settings_section_community))
                        SettingsGroupSlab(
                            isAmoled = isAmoled,
                            surfaceColor = SettingsHubTokens.slab(isAmoled),
                            borderColor = SettingsHubTokens.Hairline
                        ) {
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.Gifts.titleRes),
                                icon = SettingsPage.Gifts.icon,
                                onClick = { onNavigateToPage(SettingsPage.Gifts.route) }
                            )
                            SettingsSlabDivider(color = ambientDivider)
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.Supporters.titleRes),
                                icon = SettingsPage.Supporters.icon,
                                onClick = { onNavigateToPage(SettingsPage.Supporters.route) }
                            )
                        }
                    }
                }

                // 7. System Slab
                item(key = "section_system") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20)
                            .padding(top = SettingsHubTokens.SectionGap)
                            .graphicsLayer { alpha = siblingAlpha }
                            .gpuStaggeredEntrance(
                                key = "section_system",
                                index = 4,
                                revealedKeys = revealedKeys
                            )
                    ) {
                        SettingsSlabSectionLabel(stringResource(R.string.settings_section_system))
                        SettingsGroupSlab(
                            isAmoled = isAmoled,
                            surfaceColor = SettingsHubTokens.slab(isAmoled),
                            borderColor = SettingsHubTokens.Hairline
                        ) {
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.Storage.titleRes),
                                icon = SettingsPage.Storage.icon,
                                onClick = { onNavigateToPage(SettingsPage.Storage.route) }
                            )
                            if (SettingsPage.HelpFeedback.isVisibleFor(activeProfile)) {
                                SettingsSlabDivider(color = ambientDivider)
                                SettingsChevronRow(
                                    title = stringResource(SettingsPage.HelpFeedback.titleRes),
                                    icon = SettingsPage.HelpFeedback.icon,
                                    onClick = { onNavigateToPage(SettingsPage.HelpFeedback.route) }
                                )
                            }
                            if (SettingsPage.Updates.isVisibleFor(activeProfile)) {
                                SettingsSlabDivider(color = ambientDivider)
                                SettingsChevronRow(
                                    title = stringResource(SettingsPage.Updates.titleRes),
                                    icon = SettingsPage.Updates.icon,
                                    onClick = { onNavigateToPage(SettingsPage.Updates.route) }
                                )
                            }
                            SettingsSlabDivider(color = ambientDivider)
                            SettingsChevronRow(
                                title = stringResource(SettingsPage.About.titleRes),
                                icon = SettingsPage.About.icon,
                                onClick = { onNavigateToPage(SettingsPage.About.route) }
                            )
                        }
                    }
                }

                // 8. Quiet bottom version caption (zero version badge at top!)
                item(key = "app_version_caption") {
                    val versionName = remember(context) {
                        try {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
                        } catch (_: Exception) {
                            null
                        }
                    }
                    val caption = if (versionName != null) {
                        stringResource(R.string.settings_version_footer, versionName)
                    } else {
                        stringResource(R.string.settings_version_caption_fallback)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Dimens.spacing20, bottom = Dimens.spacing8),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = caption,
                            style = AppTypography.labelSmall.tabularNumbers().copy(
                                fontSize = 12.sp,
                                color = SettingsHubTokens.TextMuted
                            )
                        )
                    }
                }
            }
        }

        // Full-screen unclipped physics confetti burst escaping freely above the gift card
        VaultGiftConfettiOverlay(
            controller = vaultBurstController,
            modifier = Modifier.zIndex(20f)
        )

        // Sticky compact frosted header when scrolling past "Settings"
        EuthopiarStickyHeaderBar(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (showStickyHeader) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* Consume touches when visible */ }
                    } else {
                        Modifier
                    }
                ),
            visible = showStickyHeader,
            glassFraction = { 1f },
            hazeState = hazeState,
            liquidBackdropController = liquidBackdropController,
            horizontalBasePadding = Dimens.spacing20,
            includeRailClearance = false,
            maxContentWidth = Dimens.maxContentWidth
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp,
                        color = SettingsHubTokens.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Opens the dedicated Search overlay immediately — zero scroll-to-top yank!
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .settingsPressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.settings_search_short_placeholder),
                            onClick = { openSearch() }
                        ),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(SettingsHubTokens.ChipShape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, SettingsHubTokens.Hairline, SettingsHubTokens.ChipShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.settings_search_short_placeholder),
                            tint = SettingsHubTokens.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Dedicated GPU-composited Search overlay — zero scroll jump, zero width thrashing
        AnimatedVisibility(
            visible = isSearchOpen,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                fadeIn(tween(durationMillis = 190, easing = Motion.EaseOutQuint)) +
                    slideInVertically(
                        animationSpec = tween(durationMillis = 220, easing = Motion.EaseOutQuint),
                        initialOffsetY = { (it * 0.02f).toInt() }
                    )
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                fadeOut(tween(durationMillis = 130, easing = Motion.EaseOutQuint)) +
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 150, easing = Motion.EaseOutQuint),
                        targetOffsetY = { (it * 0.015f).toInt() }
                    )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* Block touch bleed to frozen list behind */ }
                    )
                    .statusBarsPadding()
                    .imePadding()
            ) {
                // Full-width pinned search header (no expandHorizontally relayout thrashing!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.spacing16, bottom = Dimens.spacing12),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = Dimens.maxContentWidth)
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing20),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            focusRequester = searchFocusRequester,
                            onSearchAction = {
                                recordRecent(searchQuery)
                                keyboardController?.hide()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(Dimens.spacing8))

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = { dismissSearch() }
                                )
                                .padding(horizontal = Dimens.spacing4),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.settings_search_cancel),
                                style = AppTypography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    color = SettingsHubTokens.TextSecondary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Scrollable search body above keyboard
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        bottom = listBottomPadding.coerceAtLeast(Dimens.spacing24)
                    )
                ) {
                    if (searchQuery.isBlank()) {
                        item(key = "overlay_recent") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = Dimens.maxContentWidth)
                                        .fillMaxWidth()
                                        .padding(top = Dimens.spacing4)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = Dimens.spacing20)
                                            .padding(bottom = Dimens.spacing8),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (hasUserRecents) R.string.settings_search_recent
                                                else R.string.settings_search_suggestions
                                            ),
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                color = SettingsHubTokens.TextSecondary
                                            ),
                                            maxLines = 1,
                                            modifier = Modifier
                                                .padding(start = Dimens.spacing16)
                                                .semantics { heading() }
                                        )
                                        if (hasUserRecents) {
                                            Box(
                                                modifier = Modifier
                                                    .settingsPressable(
                                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                                        role = Role.Button,
                                                        onClickLabel = stringResource(R.string.settings_search_clear_recent),
                                                        onClick = { recentQueries = ArrayList() }
                                                    )
                                                    .padding(horizontal = Dimens.spacing8, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.settings_search_clear_recent),
                                                    style = TextStyle(
                                                        fontFamily = AppFontFamily,
                                                        fontWeight = FontWeight.Normal,
                                                        fontSize = 12.sp,
                                                        lineHeight = 16.sp,
                                                        color = SettingsHubTokens.TextMuted
                                                    )
                                                )
                                            }
                                        }
                                    }

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = Dimens.spacing20),
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        items(
                                            items = displayedChips,
                                            key = { "${it.isHistory}_${it.query}" }
                                        ) { item ->
                                            SearchSuggestionPill(
                                                item = item,
                                                isAmoled = isAmoled,
                                                onClick = {
                                                    searchQuery = item.query
                                                    recordRecent(item.query)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (quickJumpEntries.isNotEmpty()) {
                            item(key = "overlay_quick_jump") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = Dimens.maxContentWidth)
                                            .fillMaxWidth()
                                            .padding(horizontal = Dimens.spacing20)
                                            .padding(top = SettingsHubTokens.SectionGap)
                                    ) {
                                        SettingsSlabSectionLabel(stringResource(R.string.settings_search_quick_jump))
                                        SettingsGroupSlab(isAmoled = isAmoled) {
                                            quickJumpEntries.forEachIndexed { index, entry ->
                                                if (index > 0) SettingsSlabDivider()
                                                SettingsSearchResultRow(
                                                    title = AnnotatedString(entry.title),
                                                    subtitle = AnnotatedString(stringResource(entry.page.titleRes)),
                                                    icon = entry.icon,
                                                    onClick = {
                                                        recordRecent(entry.title)
                                                        dismissSearch()
                                                        onNavigateToPage(entry.page.route)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (groupedSearchResults.isEmpty()) {
                        item(key = "overlay_empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = Dimens.maxContentWidth)
                                        .fillMaxWidth()
                                        .padding(horizontal = Dimens.spacing20)
                                        .padding(top = Dimens.spacing4)
                                ) {
                                    SettingsGroupSlab(isAmoled = isAmoled) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = Dimens.spacing20, vertical = 32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = stringResource(R.string.settings_search_empty_title, searchQuery.trim()),
                                                style = AppTypography.bodyMedium.copy(
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = SettingsHubTokens.TextPrimary
                                                ),
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(R.string.settings_search_empty_hint),
                                                style = AppTypography.bodySmall.copy(
                                                    fontSize = 12.5.sp,
                                                    color = SettingsHubTokens.TextSecondary
                                                ),
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(Dimens.spacing16))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8, Alignment.CenterHorizontally),
                                                verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                            ) {
                                                val fallbackHints = if (activeProfile.isKids) KidsSuggestedQueries else EmptyFallbackQueries
                                                fallbackHints.forEach { hint ->
                                                    SearchSuggestionPill(
                                                        item = hint,
                                                        isAmoled = isAmoled,
                                                        onClick = { searchQuery = hint.query }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        groupedSearchResults.forEachIndexed { groupIdx, (page, entries) ->
                            item(key = "overlay_group_${page.route}") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = Dimens.maxContentWidth)
                                            .fillMaxWidth()
                                            .padding(horizontal = Dimens.spacing20)
                                            .padding(top = if (groupIdx == 0) Dimens.spacing4 else Dimens.spacing16)
                                    ) {
                                        SettingsSlabSectionLabel(stringResource(page.titleRes))
                                        SettingsGroupSlab(isAmoled = isAmoled) {
                                            entries.forEachIndexed { index, entry ->
                                                if (index > 0) SettingsSlabDivider()
                                                SettingsSearchResultRow(
                                                    title = buildHighlightedSearchText(entry.title, searchQuery),
                                                    subtitle = buildHighlightedSearchText(entry.description, searchQuery),
                                                    icon = entry.icon,
                                                    onClick = {
                                                        recordRecent(searchQuery)
                                                        dismissSearch()
                                                        onNavigateToPage(entry.page.route)
                                                    }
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
        }
    }

    if (showProfileSheet) {
        ProfileManagementSheet(
            onDismiss = { showProfileSheet = false }
        )
    }
}

@Composable
private fun SettingsSlabSectionLabel(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = TextStyle(
            fontFamily = AppFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = SettingsHubTokens.TextSecondary
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(horizontal = Dimens.spacing16)
            .padding(bottom = Dimens.spacing8)
            .semantics { heading() }
    )
}

@Composable
private fun SettingsGroupSlab(
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    surfaceColor: Color = SettingsHubTokens.slab(isAmoled),
    borderColor: Color = SettingsHubTokens.Hairline,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsHubTokens.SlabShape)
            .background(surfaceColor)
            .border(1.dp, borderColor, SettingsHubTokens.SlabShape),
        content = content
    )
}

@Composable
private fun SettingsSlabDivider(
    color: Color = SettingsHubTokens.Divider
) {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = color,
        modifier = Modifier.padding(start = SettingsHubTokens.DividerIndent)
    )
}

/**
 * Pure chevron-only 52dp row: monochrome 18dp icon in 24dp box, 12dp gap, 15sp Regular label, muted chevron.
 */
@Composable
private fun SettingsChevronRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    chevronRotationDegrees: Float = 0f,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedBg = if (isPressed) SettingsHubTokens.PressedOverlay else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SettingsHubTokens.RowHeight)
            .background(pressedBg)
            .pressable(
                scaleDown = 0.985f,
                interactionSource = interactionSource,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = Dimens.spacing16, vertical = 14.dp)
            .tvFocusable(shape = RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SettingsHubTokens.IconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = SettingsHubTokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SettingsHubTokens.ChevronTint,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = chevronRotationDegrees }
        )
    }
}

@Composable
private fun SettingsSearchResultRow(
    title: AnnotatedString,
    subtitle: AnnotatedString,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedBg = if (isPressed) SettingsHubTokens.PressedOverlay else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SettingsHubTokens.SearchRowHeight)
            .background(pressedBg)
            .pressable(
                scaleDown = 0.985f,
                interactionSource = interactionSource,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12)
            .tvFocusable(shape = RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SettingsHubTokens.IconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    color = SettingsHubTokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingsHubTokens.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SettingsHubTokens.ChevronTint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun SearchSuggestionPill(
    item: SearchChipItem,
    isAmoled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val baseFill = if (isAmoled) Color(0xFF141418) else Color(0xFF17171D)
    val pressedFill = if (isAmoled) Color(0xFF1F1F26) else Color(0xFF23232C)
    val borderColor = Color(0xFFEDEDF0).copy(alpha = if (isPressed) 0.16f else 0.09f)

    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressable(
                scaleDown = 0.96f,
                interactionSource = interactionSource,
                role = Role.Button,
                onClick = onClick
            )
            .tvFocusable(shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(if (isPressed) pressedFill else baseFill)
                .border(1.dp, borderColor, CircleShape)
                .padding(start = 11.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (item.isHistory) Icons.Outlined.History else Icons.Outlined.Search,
                contentDescription = null,
                tint = SettingsHubTokens.TextMuted,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = item.label,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    color = if (item.isHistory) SettingsHubTokens.TextPrimary else Color(0xFFC8C8D2)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun resolveInstantAvatarAccent(avatarId: String): Color {
    if (avatarId.startsWith("gift:")) {
        if (PixelArtCatalog.isAnimatedAvatar(avatarId)) {
            return PixelArtCatalog.resolveAvatar(avatarId).accentColor
        }
        return GoldAccent
    }
    return getAvatarGlowColor(avatarId)
}

private fun resolveAvatarAmbienceColor(context: android.content.Context, avatarId: String): Color {
    if (!avatarId.startsWith("gift:") && !avatarId.startsWith("custom:")) {
        return getAvatarGlowColor(avatarId)
    }
    if (PixelArtCatalog.isAnimatedAvatar(avatarId)) {
        return PixelArtCatalog.resolveAvatar(avatarId).accentColor
    }
    val bitmap = runCatching {
        if (avatarId.startsWith("custom:")) {
            val fileName = avatarId.removePrefix("custom:")
            val file = CustomAvatarRepository.getAvatarFile(context, fileName)
            if (file.exists()) {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } else null
        } else {
            val uri = PixelArtCatalog.resolveBundledAvatarAssetUri(avatarId) ?: return@runCatching null
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            if (uri.startsWith("file:///android_asset/")) {
                context.assets.open(uri.removePrefix("file:///android_asset/")).use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else if (uri.startsWith("file://")) {
                BitmapFactory.decodeFile(java.io.File(java.net.URI(uri)).absolutePath, opts)
            } else null
        }
    }.getOrNull() ?: return resolveInstantAvatarAccent(avatarId)

    return try {
        val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, 16, 16, true)
        val hsv = FloatArray(3)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumW = 0.0
        for (y in 0 until scaled.height) {
            for (x in 0 until scaled.width) {
                val px = scaled.getPixel(x, y)
                val a = android.graphics.Color.alpha(px)
                if (a < 180) continue
                android.graphics.Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                // Skip near-black and washed-out white background pixels
                if (valB < 0.18f || (sat < 0.15f && valB > 0.85f)) continue
                val w = (sat * sat + 0.12f) * valB
                sumR += android.graphics.Color.red(px) * w
                sumG += android.graphics.Color.green(px) * w
                sumB += android.graphics.Color.blue(px) * w
                sumW += w
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        if (sumW > 0.0) {
            val r = (sumR / sumW).toInt().coerceIn(0, 255)
            val g = (sumG / sumW).toInt().coerceIn(0, 255)
            val b = (sumB / sumW).toInt().coerceIn(0, 255)
            val outHsv = FloatArray(3)
            android.graphics.Color.RGBToHSV(r, g, b, outHsv)
            // Lift luminance slightly so ambient glow reads cleanly on OLED black
            outHsv[1] = outHsv[1].coerceAtLeast(0.32f)
            outHsv[2] = outHsv[2].coerceAtLeast(0.72f)
            Color(android.graphics.Color.HSVToColor(outHsv))
        } else {
            resolveInstantAvatarAccent(avatarId)
        }
    } finally {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}
