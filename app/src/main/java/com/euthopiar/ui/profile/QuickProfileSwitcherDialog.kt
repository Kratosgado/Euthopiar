package com.euthopiar.ui.profile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.BackHandler
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.profile.ProfileRepository
import com.euthopiar.data.profile.UserProfile
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.components.LocalOverlayDepth
import com.euthopiar.ui.components.RegisterInWindowGlassOverlay
import com.euthopiar.ui.components.rememberWindowSafeGlassOverlayHost
import com.euthopiar.ui.components.tvFocusable
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeFull
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.dialogContentMorph
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * Quick Profile Switcher Dialog adhering to [EuthopiarGlassTokens] and GPU dialog motion.
 */
@Composable
fun QuickProfileSwitcherDialog(
    onDismissRequest: () -> Unit,
    onManageProfilesClick: () -> Unit,
    hazeState: HazeState? = null,
) {
    val profiles by ProfileRepository.profiles.collectAsState()
    val activeProfileId by ProfileRepository.activeProfileId.collectAsState()
    val entitlements = com.euthopiar.data.gifts.LocalEntitlements.current

    var pendingUnlockProfile by remember { mutableStateOf<UserProfile?>(null) }
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val motionSpec = EuthopiarDialogTokens.motionFor(glassStyle)
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val dialogAnim = remember { Animatable(if (reduceMotion) 1f else 0f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            dialogAnim.animateTo(
                targetValue = 1f,
                animationSpec = motionSpec.enterSpring
            )
        } else {
            dialogAnim.snapTo(1f)
        }
    }

    fun animateDismiss(onFinished: () -> Unit) {
        if (isClosing) return
        isClosing = true
        coroutineScope.launch {
            if (!reduceMotion) {
                dialogAnim.animateTo(
                    0f,
                    tween(motionSpec.exitDurationMs, easing = EuthopiarDialogTokens.ExitEasing)
                )
            }
            onFinished()
        }
    }

    val animVal = dialogAnim.value
    val enterLiftPx = with(density) { motionSpec.enterLiftDp.toPx() }
    val initialScale = motionSpec.initialScale
    val cardScale = if (reduceMotion) 1f else initialScale + (1f - initialScale) * animVal
    val cardTranslationY = if (reduceMotion) 0f else (1f - animVal).coerceIn(0f, 1f) * enterLiftPx

    val renderSwitcherBody: @Composable (HazeState?) -> Unit = { activeHaze ->
        val bottomSlidePx = with(density) { 42.dp.toPx() }
        val sheetTranslationY = if (reduceMotion) 0f else (1f - animVal).coerceIn(0f, 1f) * bottomSlidePx
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { animateDismiss { onDismissRequest() } }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            val overlayDepth = if (activeHaze == null) 0 else LocalOverlayDepth.current
            com.euthopiar.ui.components.EuthopiarDialogSpotlightScrim(
                alpha = if (reduceMotion) 1f else animVal.coerceIn(0f, 1f),
                overlayDepth = overlayDepth,
                blurActiveOverride = if (activeHaze != null) true else null,
            )
            val windowDims = rememberWindowDimensions()
            val resolvedMaxHeight = EuthopiarDialogTokens.maxDialogHeight(
                availableHeight = maxHeight,
                isCuratedHero = false,
                imeVisible = false
            )
            Box(
                modifier = Modifier
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing12, baseEnd = Dimens.spacing12, includeRailClearance = false)
                    .padding(bottom = Dimens.spacing16)
                    .widthIn(max = if (windowDims.isWideViewport) 480.dp else Dimens.maxDialogWidth)
                    .fillMaxWidth()
                    .heightIn(max = resolvedMaxHeight)
                    .graphicsLayer {
                        alpha = animVal.coerceIn(0f, 1f)
                        scaleX = cardScale
                        scaleY = cardScale
                        translationY = sheetTranslationY
                    }
                    .glassElevationShadow(
                        cornerRadius = EuthopiarDialogTokens.RadiusModal,
                        elevationAlpha = if (isLiquidGlass) 0.36f else 0.22f,
                        ambientBlur = 20.dp,
                        ambientDrop = 10.dp
                    )
                    .euthopiarGlassCard(
                        shape = ShapeDialog,
                        hazeState = activeHaze ?: hazeState,
                        useSpecularBrush = true,
                        scrimBacked = true
                    )
                    .dialogContentMorph(reduceMotion = reduceMotion)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                        )
                    }
                    QuickProfileSwitcherHeader(
                        onClose = { animateDismiss { onDismissRequest() } },
                    )

                    HairlineDivider()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing24, vertical = Dimens.spacing20),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            profiles.forEach { item ->
                                QuickProfileSwitcherRow(
                                    item = item,
                                    isActive = item.id == activeProfileId,
                                    entitlements = entitlements,
                                    onClick = {
                                        if (item.id != activeProfileId) {
                                            if (item.isPinLocked) {
                                                pendingUnlockProfile = item
                                            } else {
                                                animateDismiss {
                                                    ProfileRepository.unlockProfile(item.id)
                                                    ProfileRepository.selectProfile(item.id)
                                                    onDismissRequest()
                                                }
                                            }
                                        } else {
                                            animateDismiss { onDismissRequest() }
                                        }
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing24))

                        QuickProfileManageButton(
                            isLiquidGlass = isLiquidGlass,
                            onClick = {
                                animateDismiss {
                                    onDismissRequest()
                                    onManageProfilesClick()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = { animateDismiss { onDismissRequest() } },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(
                blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                dismissing = isClosing,
            )
            renderSwitcherBody(null)
        }
    }

    pendingUnlockProfile?.let { target ->
        DetroitProfileUnlockDialog(
            profile = target,
            onDismissRequest = { pendingUnlockProfile = null },
            onUnlocked = {
                ProfileRepository.unlockProfile(target.id)
                ProfileRepository.selectProfile(target.id)
                pendingUnlockProfile = null
                onDismissRequest()
            },
            hazeState = hazeState
        )
    }
}

@Composable
private fun QuickProfileSwitcherHeader(
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Dimens.spacing24, end = Dimens.spacing12, top = Dimens.spacing16, bottom = Dimens.spacing16),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Who's watching?",
                style = AppGlassTypography.sheetTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(Dimens.spacing4))
            Text(
                text = "Choose a profile",
                style = AppGlassTypography.sheetSubtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing8))

        Box(
            modifier = Modifier
                .size(Dimens.minTouchTarget)
                .adaptiveGlassPressable(
                    liquidSwellScale = 1.08f,
                    frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                    role = Role.Button,
                    onClickLabel = "Close",
                    onClick = onClose
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color(0xFF0B0D14).copy(alpha = 0.48f))
                    .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close",
                    tint = EuthopiarColors.TextWhite96,
                    modifier = Modifier.size(Dimens.iconM),
                )
            }
        }
    }
}

@Composable
private fun QuickProfileSwitcherRow(
    item: UserProfile,
    isActive: Boolean,
    entitlements: com.euthopiar.core.gifts.EntitlementSnapshot,
    onClick: () -> Unit,
) {
    val rawBannerKey = item.equippedPixelBannerKey()
    val hasUnlockedBanner = !rawBannerKey.isNullOrBlank() &&
        entitlements.hasCosmetic(com.euthopiar.core.gifts.CosmeticSlot.PIXEL_BANNER, rawBannerKey)
    val resolvedBanner = remember(rawBannerKey, hasUnlockedBanner) {
        if (hasUnlockedBanner) {
            com.euthopiar.data.gifts.PixelArtCatalog.resolveBanner(rawBannerKey!!)
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(ShapeL)
            .background(if (isActive) EuthopiarColors.SurfaceHigh else EuthopiarColors.SurfaceSubtle)
            .border(
                width = if (isActive) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                color = when {
                    isActive -> Color.White
                    hasUnlockedBanner -> GoldAccent.copy(alpha = 0.35f)
                    else -> EuthopiarGlassTokens.HairlineBorder
                },
                shape = ShapeL,
            )
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                this.role = Role.Tab
                this.selected = isActive
            }
            .tvFocusable(shape = ShapeL),
    ) {
        if (hasUnlockedBanner) {
            com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                bannerKey = rawBannerKey,
                animate = isActive,
                topScrimAlpha = 0.22f,
                bottomScrimAlpha = 0.62f,
                horizontalLeftScrimAlpha = 0.74f,
                showBottomAccentHairline = isActive,
                modifier = Modifier.matchParentSize(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                AvatarWithThinRing(
                    avatarId = item.avatarId,
                    avatarSize = 44.dp,
                    ringGap = 2.dp,
                    ringBorderWidth = if (isActive) 1.5.dp else EuthopiarGlassTokens.HairlineWidth,
                    ringColor = if (item.avatarId.startsWith("gift:")) {
                        GoldAccent.copy(alpha = 0.65f)
                    } else {
                        Color.White.copy(alpha = 0.28f)
                    },
                    isSelected = isActive,
                    showSelectedCheck = false,
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF5F5F7))
                            .border(1.5.dp, Color(0xFF101014), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit active profile",
                            tint = Color(0xFF09090C),
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = if (isActive) Color.White else EuthopiarColors.TextWhite88,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (item.isPinLocked) {
                    Text(
                        text = if (item.isKids) "Kids · PIN locked" else "${item.type.displayName} · PIN locked",
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.5.sp,
                            color = EuthopiarColors.TextWhite54,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = if (item.isKids) "Kids profile" else item.type.displayName,
                        style = AppGlassTypography.caption.copy(
                            fontSize = 11.5.sp,
                            color = EuthopiarColors.TextWhite54,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (item.isPinLocked || isActive) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.isPinLocked) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f))
                                .border(
                                    EuthopiarGlassTokens.HairlineWidth,
                                    EuthopiarGlassTokens.HairlineBorder,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "PIN",
                                tint = EuthopiarColors.TextWhite82,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .clip(ShapeFull)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(
                                    EuthopiarGlassTokens.HairlineWidth,
                                    Color.White.copy(alpha = 0.26f),
                                    ShapeFull,
                                )
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Active",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickProfileManageButton(
    isLiquidGlass: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.buttonHeight)
            .adaptiveGlassPressable(
                liquidSwellScale = 1.03f,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Button,
                onClick = onClick
            )
            .clip(CircleShape)
            .background(if (isLiquidGlass) Color.White.copy(alpha = 0.95f) else Color.White)
            .tvFocusable(shape = CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = null,
                tint = EuthopiarColors.TextDark,
                modifier = Modifier.size(Dimens.iconM)
            )
            Spacer(modifier = Modifier.width(Dimens.spacing8))
            Text(
                text = "Manage profiles",
                style = AppGlassTypography.primaryButton,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
