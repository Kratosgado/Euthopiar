package com.euthopiar.ui.settings.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.euthopiar.ui.theme.AppSmallFontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.R
import com.euthopiar.core.sync.simkl.SimklClient
import com.euthopiar.core.sync.trakt.TraktClient
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.destructiveDialogPill
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.pressable
import dev.chrisbanes.haze.HazeState
import java.net.URLDecoder
import kotlinx.coroutines.launch

private val OAUTH_CODE_REGEX = Regex("""(?:^|[?&#])code=([^&#]+)""")

/**
 * Single shared helper for extracting an OAuth 2.0 authorization code from either a pasted
 * redirect URL (e.g., `Euthopiar://auth/trakt?code=...&state=...`) or a bare code string.
 */
fun extractOAuthCode(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return ""
    val rawCode = OAUTH_CODE_REGEX.find(trimmed)?.groupValues?.getOrNull(1) ?: trimmed
    return if ('%' in rawCode) {
        runCatching { URLDecoder.decode(rawCode, "UTF-8") }.getOrDefault(rawCode)
    } else {
        rawCode
    }
}

@Immutable
private data class OAuthTrackerDialogSpec(
    val trackerName: String,
    val subtitle: String,
    val browserHelperCopy: String,
    val inputLabel: String,
    val inputPlaceholder: String,
    val accentColor: Color,
    val rimHighlight: Color,
    val bloomColor: Color,
    val headerBrandMark: @Composable () -> Unit
)

/**
 * Vector emblem representing the Trakt checkmark badge.
 */
@Composable
fun TraktBrandEmblem(
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val corner = CornerRadius(w * 0.26f, h * 0.26f)

        drawRoundRect(
            color = Color(0xFFED1C24),
            size = this.size,
            cornerRadius = corner
        )

        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.02f, h * 0.02f),
            size = Size(w * 0.96f, h * 0.96f),
            cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
            style = Stroke(width = (w * 0.04f).coerceAtLeast(1f))
        )

        drawCircle(
            color = Color.White,
            radius = w * 0.27f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = w * 0.085f)
        )

        val checkPath = Path().apply {
            moveTo(w * 0.37f, h * 0.51f)
            lineTo(w * 0.47f, h * 0.60f)
            lineTo(w * 0.65f, h * 0.40f)
        }
        drawPath(
            path = checkPath,
            color = Color.White,
            style = Stroke(
                width = w * 0.095f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Crisp emblem + wordmark lockup for Trakt.tv hero cards and sign-in modals.
 */
@Composable
fun TraktBrandWordmark(
    emblemSize: Dp = 22.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        TraktBrandEmblem(size = emblemSize)
        Text(
            text = "Trakt",
            style = AppTypography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                color = EuthopiarColors.TextWhite96
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Authentic SIMKL gradient wordmark (`ic_simkl_wordmark`), with optional monochrome tint
 * strictly for subtle background watermark silhouettes.
 */
@Composable
fun SimklGradientWordmark(
    height: Dp = 20.dp,
    modifier: Modifier = Modifier,
    tint: Color? = null
) {
    Image(
        painter = painterResource(id = R.drawable.ic_simkl_wordmark),
        contentDescription = "SIMKL",
        contentScale = ContentScale.Fit,
        colorFilter = tint?.let { ColorFilter.tint(it) },
        modifier = modifier
            .height(height)
            .aspectRatio(720f / 176f)
    )
}

@Composable
fun TraktConnectDialog(
    hazeState: HazeState? = null,
    isTraktValidating: Boolean = false,
    traktAuthError: String? = null,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
    onClearError: () -> Unit = {},
    onAuthError: (String) -> Unit = {},
    onPersistVerifier: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val subtitleText = stringResource(R.string.oauth_pkce_subtitle)
    val helperCopy = stringResource(R.string.oauth_trakt_helper)
    val inputLabelText = stringResource(R.string.oauth_paste_label)
    val inputPlaceholderText = stringResource(R.string.oauth_paste_placeholder)
    val browserErrText = stringResource(R.string.oauth_browser_err)

    val spec = remember(subtitleText, helperCopy, inputLabelText, inputPlaceholderText) {
        OAuthTrackerDialogSpec(
            trackerName = "Trakt",
            subtitle = subtitleText,
            browserHelperCopy = helperCopy,
            inputLabel = inputLabelText,
            inputPlaceholder = inputPlaceholderText,
            accentColor = Color(0xFFED1C24),
            rimHighlight = Color(0xFFFF6B71),
            bloomColor = Color(0xFFED1C24),
            headerBrandMark = { TraktBrandWordmark(emblemSize = 24.dp) }
        )
    }

    OAuthTrackerConnectDialog(
        spec = spec,
        hazeState = hazeState,
        isValidating = isTraktValidating,
        authError = traktAuthError,
        onLaunchBrowser = {
            val traktClient = TraktClient.getInstance()
            val authUrl = traktClient.getAuthorizationUrl()
            val verifier = traktClient.pendingCodeVerifier
            if (!verifier.isNullOrBlank()) {
                if (onPersistVerifier != null) {
                    onPersistVerifier(verifier)
                } else {
                    context.getSharedPreferences("trakt_auth_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("pending_code_verifier", verifier)
                        .apply()
                    coroutineScope.launch {
                        PreferencesRepository.getInstance(context).setTraktCodeVerifier(verifier)
                    }
                }
            }
            runCatching { uriHandler.openUri(authUrl) }
                .onFailure { onAuthError(browserErrText) }
        },
        onDismiss = onDismiss,
        onConnect = onConnect,
        onClearError = onClearError
    )
}

@Composable
fun SimklConnectDialog(
    hazeState: HazeState? = null,
    isSimklValidating: Boolean = false,
    simklAuthError: String? = null,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
    onClearError: () -> Unit = {},
    onAuthError: (String) -> Unit = {},
    onPersistVerifier: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val subtitleText = stringResource(R.string.oauth_pkce_subtitle)
    val helperCopy = stringResource(R.string.oauth_simkl_helper)
    val inputLabelText = stringResource(R.string.oauth_paste_label)
    val inputPlaceholderText = stringResource(R.string.oauth_paste_placeholder)
    val browserErrText = stringResource(R.string.oauth_browser_err)

    val spec = remember(subtitleText, helperCopy, inputLabelText, inputPlaceholderText) {
        OAuthTrackerDialogSpec(
            trackerName = "SIMKL",
            subtitle = subtitleText,
            browserHelperCopy = helperCopy,
            inputLabel = inputLabelText,
            inputPlaceholder = inputPlaceholderText,
            accentColor = Color(0xFF00A9E0),
            rimHighlight = Color(0xFF22D3EE),
            bloomColor = Color(0xFF00A9E0),
            headerBrandMark = { SimklGradientWordmark(height = 20.dp) }
        )
    }

    OAuthTrackerConnectDialog(
        spec = spec,
        hazeState = hazeState,
        isValidating = isSimklValidating,
        authError = simklAuthError,
        onLaunchBrowser = {
            val simklClient = SimklClient.getInstance()
            val authUrl = simklClient.getAuthorizationUrl()
            val verifier = simklClient.pendingCodeVerifier
            if (!verifier.isNullOrBlank()) {
                if (onPersistVerifier != null) {
                    onPersistVerifier(verifier)
                } else {
                    context.getSharedPreferences("simkl_auth_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putString("pending_code_verifier", verifier)
                        .apply()
                    coroutineScope.launch {
                        PreferencesRepository.getInstance(context).setSimklCodeVerifier(verifier)
                    }
                }
            }
            runCatching { uriHandler.openUri(authUrl) }
                .onFailure { onAuthError(browserErrText) }
        },
        onDismiss = onDismiss,
        onConnect = onConnect,
        onClearError = onClearError
    )
}

@Composable
private fun OAuthTrackerConnectDialog(
    spec: OAuthTrackerDialogSpec,
    hazeState: HazeState?,
    isValidating: Boolean,
    authError: String?,
    onLaunchBrowser: () -> Unit,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
    onClearError: () -> Unit
) {
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val glassStyle = LocalGlassStyle.current
    val isLiquidGlass = glassStyle == GlassStyle.LIQUID
    val motionSpec = EuthopiarDialogTokens.motionFor(glassStyle)

    var tokenInput by rememberSaveable(spec.trackerName) { mutableStateOf("") }
    var isInputFocused by remember { mutableStateOf(false) }

    var entered by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) {
        entered = true
    }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else motionSpec.initialScale,
        animationSpec = if (reduceMotion) snap() else motionSpec.enterSpring,
        label = "oauthDialogScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(
            durationMillis = Motion.DurationPopoverEnter,
            easing = Motion.EaseOutQuint
        ),
        label = "oauthDialogAlpha"
    )

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(authError, reduceMotion) {
        if (!authError.isNullOrBlank()) {
            val basePx = with(density) { EuthopiarDialogTokens.ErrorShakeAmplitudeDp.toPx() }
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = EuthopiarDialogTokens.errorShakeSpec(basePx, reduceMotion)
            )
        } else {
            shakeOffset.snapTo(0f)
        }
    }

    val inputBorderColor by animateColorAsState(
        targetValue = when {
            !authError.isNullOrBlank() -> EuthopiarDialogTokens.DestructiveBorderColor
            isInputFocused -> spec.rimHighlight.copy(alpha = 0.65f)
            else -> SettingsV3Tokens.HairlineStrong
        },
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationPopoverExit),
        label = "oauthInputBorder"
    )

    val extractAndSubmit = {
        val extracted = extractOAuthCode(tokenInput)
        if (extracted.isNotEmpty() && !isValidating) {
            onConnect(extracted)
        }
    }

    Dialog(
        onDismissRequest = { if (!isValidating) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(
                blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
                adjustResizeOnLegacy = true
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = !isValidating,
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) {
                val dialogContext = LocalContext.current
                val isLowEnd = remember(dialogContext) { dialogContext.isLowEndHardware() }
                val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
                val blurActive = EuthopiarDialogTokens.isWindowBlurActive(LocalUiBlurEnabled.current, isLowEnd)
                val spotlightBrush = remember(glassStyle, spotlightRadiusPx, blurActive) {
                    EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = 0, blurActive = blurActive)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (reduceMotion) 1f else cardAlpha }
                        .background(spotlightBrush)
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .adaptiveHorizontalSafePadding(
                            baseStart = Dimens.spacing20,
                            baseEnd = Dimens.spacing20,
                            includeRailClearance = false
                        )
                        .padding(vertical = Dimens.spacing24),
                    contentAlignment = Alignment.Center
                ) {
                    val modalShape = EuthopiarDialogTokens.ShapeModal
                    Column(
                        modifier = Modifier
                            .widthIn(max = Dimens.maxDialogWidth)
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = cardScale
                                scaleY = cardScale
                                alpha = cardAlpha
                                translationX = shakeOffset.value
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .glassElevationShadow(
                                cornerRadius = EuthopiarDialogTokens.RadiusModal,
                                elevationAlpha = if (isLiquidGlass) 0.36f else 0.24f,
                                ambientBlur = 22.dp,
                                ambientDrop = 10.dp
                            )
                            .euthopiarGlassCard(
                                shape = modalShape,
                                hazeState = hazeState,
                                isAmoled = isAmoled,
                                useSpecularBrush = isLiquidGlass,
                                scrimBacked = true
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(Dimens.spacing24)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    spec.headerBrandMark()
                                    Text(
                                        text = "OAuth 2.0 · PKCE",
                                        style = TextStyle(
                                            fontFamily = AppSmallFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 10.sp,
                                            color = EuthopiarColors.TextWhite54
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.06f))
                                            .border(0.75.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = spec.subtitle,
                                    style = AppGlassTypography.caption.copy(
                                        color = EuthopiarDialogTokens.CaptionColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(EuthopiarDialogTokens.MinTouchTarget)
                                    .pressable(
                                        enabled = !isValidating,
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClick = onDismiss
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(EuthopiarDialogTokens.secondaryButtonBg(glassStyle))
                                        .border(
                                            width = EuthopiarGlassTokens.HairlineWidth,
                                            color = SettingsV3Tokens.HairlineStrong,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.oauth_close_desc, spec.trackerName),
                                        tint = EuthopiarDialogTokens.SecondaryButtonFg,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing16))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = EuthopiarDialogTokens.ButtonHeight)
                                .clip(EuthopiarDialogTokens.ShapePill)
                                .background(EuthopiarDialogTokens.primaryButtonBg(glassStyle))
                                .pressable(
                                    enabled = !isValidating,
                                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                    pressedAlpha = 0.90f,
                                    role = Role.Button,
                                    onClick = onLaunchBrowser
                                )
                                .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing12),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = EuthopiarDialogTokens.PrimaryButtonFg,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                                Text(
                                    text = stringResource(R.string.oauth_continue_browser),
                                    style = AppGlassTypography.primaryButton.copy(
                                        color = EuthopiarDialogTokens.PrimaryButtonFg
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing12))

                        Text(
                            text = spec.browserHelperCopy,
                            style = AppGlassTypography.caption.copy(
                                color = EuthopiarDialogTokens.BodyColor
                            )
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing16))

                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = spec.rimHighlight.copy(alpha = 0.14f)
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing16))

                        Text(
                            text = spec.inputLabel,
                            style = AppTypography.labelMedium.copy(
                                color = EuthopiarDialogTokens.BodyColor
                            )
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing8))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = EuthopiarDialogTokens.MinTouchTarget)
                                .clip(SettingsV3Tokens.ControlShape)
                                .background(SettingsV3Tokens.well(isAmoled))
                                .border(
                                    width = if (isInputFocused || !authError.isNullOrBlank()) Dimens.StrokeWidth else 0.75.dp,
                                    color = inputBorderColor,
                                    shape = SettingsV3Tokens.ControlShape
                                )
                                .padding(start = Dimens.spacing16, end = Dimens.spacing4),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (tokenInput.isEmpty()) {
                                    Text(
                                        text = spec.inputPlaceholder,
                                        style = AppTypography.bodyMedium.copy(
                                            color = SettingsV3Tokens.TextMuted
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                BasicTextField(
                                    value = tokenInput,
                                    onValueChange = { updated ->
                                        tokenInput = updated
                                        if (!authError.isNullOrBlank()) {
                                            onClearError()
                                        }
                                    },
                                    enabled = !isValidating,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { extractAndSubmit() }
                                    ),
                                    textStyle = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 13.sp,
                                        color = EuthopiarDialogTokens.TitleColor
                                    ),
                                    cursorBrush = SolidColor(spec.rimHighlight),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isInputFocused = it.isFocused }
                                )
                            }

                            if (tokenInput.isNotEmpty() && !isValidating) {
                                Box(
                                    modifier = Modifier
                                        .size(EuthopiarDialogTokens.MinTouchTarget)
                                        .pressable(
                                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                            role = Role.Button,
                                            onClick = {
                                                tokenInput = ""
                                                if (!authError.isNullOrBlank()) {
                                                    onClearError()
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.oauth_clear_field_desc),
                                        tint = SettingsV3Tokens.TextSecondary,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = EuthopiarDialogTokens.MinTouchTarget)
                                    .pressable(
                                        enabled = !isValidating,
                                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                        role = Role.Button,
                                        onClick = {
                                            val pasted = clipboardManager.getText()?.text?.trim()
                                            if (!pasted.isNullOrEmpty()) {
                                                tokenInput = pasted
                                                if (!authError.isNullOrBlank()) {
                                                    onClearError()
                                                }
                                                try {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } catch (_: Exception) {}
                                            }
                                        }
                                    )
                                    .padding(horizontal = Dimens.spacing4),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(SettingsV3Tokens.ControlShape)
                                        .background(SettingsV3Tokens.slab(isAmoled))
                                        .border(
                                            width = 0.75.dp,
                                            color = SettingsV3Tokens.HairlineStrong,
                                            shape = SettingsV3Tokens.ControlShape
                                        )
                                        .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = null,
                                        tint = EuthopiarDialogTokens.SecondaryButtonFg,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Text(
                                        text = stringResource(R.string.oauth_paste_btn),
                                        style = AppTypography.labelMedium.copy(
                                            color = EuthopiarDialogTokens.SecondaryButtonFg
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = !authError.isNullOrBlank(),
                            enter = if (reduceMotion) {
                                fadeIn(snap())
                            } else {
                                expandVertically(spring(dampingRatio = 1.0f, stiffness = 440f)) +
                                    fadeIn(tween(durationMillis = Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint))
                            },
                            exit = if (reduceMotion) {
                                fadeOut(snap())
                            } else {
                                shrinkVertically(spring(dampingRatio = 1.0f, stiffness = 460f)) +
                                    fadeOut(tween(durationMillis = Motion.DurationPopoverExit))
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = Dimens.spacing12)
                                    .clip(SettingsV3Tokens.ControlShape)
                                    .destructiveDialogPill(SettingsV3Tokens.ControlShape)
                                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = EuthopiarDialogTokens.DestructiveTextColor,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                                Text(
                                    text = authError.orEmpty(),
                                    style = AppTypography.bodySmall.copy(
                                        fontWeight = FontWeight.Normal,
                                        color = EuthopiarDialogTokens.DestructiveTextColor
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing20))

                        val canSubmit = extractOAuthCode(tokenInput).isNotEmpty() && !isValidating
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(EuthopiarDialogTokens.ButtonGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.40f)
                                    .defaultMinSize(minHeight = EuthopiarDialogTokens.ButtonHeight)
                                    .clip(EuthopiarDialogTokens.ShapePill)
                                    .background(EuthopiarDialogTokens.secondaryButtonBg(glassStyle))
                                    .border(
                                        width = EuthopiarGlassTokens.HairlineWidth,
                                        color = SettingsV3Tokens.HairlineStrong,
                                        shape = EuthopiarDialogTokens.ShapePill
                                    )
                                    .pressable(
                                        enabled = !isValidating,
                                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                        role = Role.Button,
                                        onClick = onDismiss
                                    )
                                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = AppGlassTypography.secondaryButton.copy(
                                        color = EuthopiarDialogTokens.SecondaryButtonFg
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(0.60f)
                                    .defaultMinSize(minHeight = EuthopiarDialogTokens.ButtonHeight)
                                    .clip(EuthopiarDialogTokens.ShapePill)
                                    .background(
                                        if (canSubmit || isValidating) {
                                            EuthopiarDialogTokens.primaryButtonBg(glassStyle)
                                        } else {
                                            SettingsV3Tokens.ElevatedThumb
                                        }
                                    )
                                    .then(
                                        if (!canSubmit && !isValidating) {
                                            Modifier.border(
                                                0.75.dp,
                                                SettingsV3Tokens.HairlineStrong,
                                                EuthopiarDialogTokens.ShapePill
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .pressable(
                                        enabled = canSubmit,
                                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                        pressedAlpha = 0.90f,
                                        role = Role.Button,
                                        onClick = extractAndSubmit
                                    )
                                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isValidating) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(Dimens.iconS),
                                            color = EuthopiarDialogTokens.PrimaryButtonFg,
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = stringResource(R.string.oauth_verifying),
                                            style = AppGlassTypography.primaryButton.copy(
                                                color = EuthopiarDialogTokens.PrimaryButtonFg
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.oauth_verify_link),
                                        style = AppGlassTypography.primaryButton.copy(
                                            color = if (canSubmit) {
                                                EuthopiarDialogTokens.PrimaryButtonFg
                                            } else {
                                                SettingsV3Tokens.TextMuted
                                            }
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
