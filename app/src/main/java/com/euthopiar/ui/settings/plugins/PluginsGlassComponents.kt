package com.euthopiar.ui.settings.plugins

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.components.EuthopiarSwitch
import com.euthopiar.ui.components.EuthopiarSwitchSize
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarRadii
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.adaptiveHorizontalSafePadding
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.rememberWindowDimensions
import kotlinx.coroutines.launch

/**
 * Standard Design Tokens for the Plugins & Addons subsystem.
 * Unified onto Settings V3 calm monochrome surfaces (#1C1C1E slabs, #121214 wells, 12dp/10dp radii, #FFFFFF icons).
 */
object PluginsGlassTokens {
    val BaseDarkBackground = SettingsV3Tokens.CanvasObsidian
    val AmoledBackground = SettingsV3Tokens.CanvasAmoled

    val GlassFill = SettingsV3Tokens.SlabObsidian
    val GlassFillPressed = Color(0xFF262629)
    val GlassFillDisabled = SettingsV3Tokens.WellObsidian

    val HairlineBorder = SettingsV3Tokens.Hairline
    val HairlineDivider = SettingsV3Tokens.Divider

    val SheetGlassFill = EuthopiarColors.GlassBaseDark.copy(alpha = 0.60f)
    val SheetGlassFallback = EuthopiarColors.GlassFallbackDark
    val SheetGlassAmoledFill = EuthopiarColors.GlassAmoledBase.copy(alpha = 0.66f)

    val DialogGlassFill = EuthopiarColors.GlassBaseDark.copy(alpha = 0.60f)
    val DialogGlassFallback = EuthopiarColors.GlassFallbackDark
    val DialogGlassAmoledFill = EuthopiarColors.GlassAmoledBase.copy(alpha = 0.66f)

    val TextPrimary = SettingsV3Tokens.TextPrimary
    val TextSecondary = SettingsV3Tokens.TextSecondary
    val TextTertiary = SettingsV3Tokens.TextMuted
    val TextSheetBody = SettingsV3Tokens.TextSecondary
    val TextDark = SettingsV3Tokens.DarkInk

    val HairlineWidth = 0.75.dp

    val RadiusTiny = 8.dp
    val RadiusInput = 10.dp
    val RadiusIcon = 12.dp
    val RadiusProviderIcon = 12.dp
    val RadiusSheet = EuthopiarRadii.sheet
    val RadiusDialog = EuthopiarRadii.dialog
    val RadiusPill = 999.dp
}

/**
 * Checks if the device has low RAM to eliminate background blurs cleanly.
 */
fun Context.isLowEndDevice(): Boolean = isLowEndHardware()

/**
 * Standard V3 surface modifier without blur (for list rows, tiles, previews).
 */
fun Modifier.pluginsRowGlass(
    shape: Shape = RoundedCornerShape(PluginsGlassTokens.RadiusIcon),
    border: Boolean = true
): Modifier = this
    .clip(shape)
    .background(SettingsV3Tokens.SlabObsidian, shape)
    .then(
        if (border) Modifier.border(1.dp, SettingsV3Tokens.Hairline, shape)
        else Modifier
    )

/**
 * Tactile spring press feedback delegating to canonical [Modifier.pressable] in `ui/theme/Motion.kt`.
 */
fun Modifier.pluginsPressable(
    enabled: Boolean = true,
    scaleDown: Float = EuthopiarMotionTokens.PressScaleLarge,
    pressedAlpha: Float = 0.90f,
    role: Role? = Role.Button,
    onClick: () -> Unit
): Modifier = pressable(
    enabled = enabled,
    scaleDown = scaleDown,
    pressedAlpha = pressedAlpha,
    role = role,
    onClick = onClick
)

/**
 * 0.5dp Hairline Divider.
 */
@Composable
fun PluginsHairlineDivider(
    modifier: Modifier = Modifier,
    color: Color = PluginsGlassTokens.HairlineDivider
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = PluginsGlassTokens.HairlineWidth,
        color = color
    )
}

/**
 * Shared Euthopiar Switch wrapper preserving the PluginsGlassToggle API.
 */
@Composable
fun PluginsGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    EuthopiarSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        size = EuthopiarSwitchSize.STANDARD,
        modifier = modifier
    )
}

/**
 * Primary Solid White Pill Button inside a 48dp minimum touch target.
 */
@Composable
fun PluginsWhitePillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .pluginsPressable(enabled = enabled && !isLoading, scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(Dimens.spacing40)
                .clip(CircleShape)
                .background(if (enabled) Color.White else Color.White.copy(alpha = 0.40f))
                .padding(horizontal = Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.iconS),
                        strokeWidth = 2.dp,
                        color = PluginsGlassTokens.TextDark
                    )
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = PluginsGlassTokens.TextDark,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
                Text(
                    text = text,
                    style = AppGlassTypography.primaryButton,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Secondary Glass Pill Button inside a 48dp minimum touch target.
 */
@Composable
fun PluginsGlassPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .pluginsPressable(enabled = enabled && !isLoading, scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .height(Dimens.spacing40)
                .clip(CircleShape)
                .background(PluginsGlassTokens.GlassFill)
                .border(
                    PluginsGlassTokens.HairlineWidth,
                    PluginsGlassTokens.HairlineBorder,
                    CircleShape
                )
                .padding(horizontal = Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Dimens.iconS),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
                Text(
                    text = text,
                    style = AppGlassTypography.secondaryButton.copy(color = Color.White),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 40dp Circle Button inside a 48dp touch target.
 */
@Composable
fun PluginsGlassCircleButton(
    icon: ImageVector,
    onClick: () -> Unit,
    contentDescription: String?,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    isWhite: Boolean = false,
    size: Dp = Dimens.spacing40,
    modifier: Modifier = Modifier
) {
    val bg = if (isWhite) SettingsV3Tokens.ActiveWhite else SettingsV3Tokens.SlabObsidian
    val iconTint = if (isWhite) SettingsV3Tokens.DarkInk else SettingsV3Tokens.IconTint

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .pluginsPressable(
                enabled = enabled && !isLoading,
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg)
                .then(
                    if (!isWhite) Modifier.border(
                        1.dp,
                        SettingsV3Tokens.Hairline,
                        CircleShape
                    ) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconM),
                    strokeWidth = 2.dp,
                    color = iconTint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(Dimens.iconM)
                )
            }
        }
    }
}

/**
 * 48dp V3 recessed Input Field (#121214, 10dp radius) with Paste pill, Clear button, and IME support.
 */
@Composable
fun PluginsGlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onPaste: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(
        keyboardType = KeyboardType.Uri,
        imeAction = ImeAction.Done
    ),
    onImeAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val handleIme: () -> Unit = {
        keyboardController?.hide()
        onImeAction?.invoke()
    }

    Box(
        modifier = modifier
            .height(Dimens.spacing48)
            .clip(SettingsV3Tokens.SearchShape)
            .background(SettingsV3Tokens.ControlFill)
            .border(
                1.dp,
                SettingsV3Tokens.Hairline,
                SettingsV3Tokens.SearchShape
            )
            .padding(start = Dimens.spacing16, end = Dimens.spacing4),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = AppTypography.bodyMedium.copy(color = SettingsV3Tokens.TextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = AppTypography.bodyMedium.copy(color = SettingsV3Tokens.TextPrimary),
                    cursorBrush = SolidColor(SettingsV3Tokens.ActiveWhite),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = KeyboardActions(
                        onDone = { handleIme() },
                        onSearch = { handleIme() },
                        onGo = { handleIme() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (value.isNotEmpty() && onClear != null) {
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCompact, onClick = onClear),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear",
                        tint = SettingsV3Tokens.IconTint,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                }
            } else if (value.isEmpty() && onPaste != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                        .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onPaste)
                        .padding(horizontal = Dimens.spacing4),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SettingsV3Tokens.SlabObsidian)
                            .border(
                                1.dp,
                                SettingsV3Tokens.HairlineStrong,
                                CircleShape
                            )
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing4)
                    ) {
                        Text(
                            text = "Paste",
                            style = AppTypography.labelSmall.copy(color = SettingsV3Tokens.TextPrimary),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

enum class InstallButtonState {
    EMPTY,
    READY,
    BUSY
}

/**
 * "Install repository" or "Install addon" button with GPU `graphicsLayer { translationX }` nudge
 * and `LocalReduceMotion` support.
 */
@Composable
fun PluginsInstallButton(
    state: InstallButtonState,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val nudgeOffset = remember { Animatable(0f) }
    val nudgeDistancePx = with(density) { Dimens.spacing4.toPx() }

    val isReady = state == InstallButtonState.READY
    val isBusy = state == InstallButtonState.BUSY

    val bg = when (state) {
        InstallButtonState.READY -> Color.White
        InstallButtonState.BUSY -> Color.White
        InstallButtonState.EMPTY -> PluginsGlassTokens.GlassFillDisabled
    }

    val textColor = when (state) {
        InstallButtonState.READY, InstallButtonState.BUSY -> PluginsGlassTokens.TextDark
        InstallButtonState.EMPTY -> PluginsGlassTokens.TextTertiary
    }

    Box(
        modifier = modifier
            .graphicsLayer { translationX = nudgeOffset.value }
            .fillMaxWidth()
            .height(Dimens.buttonHeight)
            .clip(CircleShape)
            .background(bg)
            .then(
                if (!isReady && !isBusy) Modifier.border(
                    PluginsGlassTokens.HairlineWidth,
                    EuthopiarColors.HairlineDividerSubtle,
                    CircleShape
                ) else Modifier
            )
            .pluginsPressable(
                enabled = true,
                scaleDown = EuthopiarMotionTokens.PressScaleCard,
                onClick = {
                    if (state == InstallButtonState.EMPTY) {
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                        if (!reduceMotion) {
                            scope.launch {
                                nudgeOffset.animateTo(nudgeDistancePx, tween(50, easing = Motion.EaseOutQuint))
                                nudgeOffset.animateTo(-nudgeDistancePx, tween(65, easing = Motion.EaseOutQuint))
                                nudgeOffset.animateTo(nudgeDistancePx * 0.5f, tween(50, easing = Motion.EaseOutQuint))
                                nudgeOffset.animateTo(0f, EuthopiarMotionTokens.SpringMicro)
                            }
                        }
                    } else if (isReady) {
                        onClick()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(Dimens.iconS),
                    strokeWidth = 2.dp,
                    color = PluginsGlassTokens.TextDark
                )
                Text(
                    text = "Installing...",
                    style = AppGlassTypography.primaryButton,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = label,
                    style = AppGlassTypography.primaryButton.copy(color = textColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Unified Glass Confirmation Dialog backed by [EuthopiarGlassDialog].
 */
@Composable
fun PluginsSharedGlassDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String = "Cancel",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    itemPreview: (@Composable () -> Unit)? = null
) {
    EuthopiarGlassDialog(
        title = title,
        message = message,
        confirmText = confirmText,
        dismissText = dismissText,
        isDestructive = isDestructive,
        itemPreview = itemPreview,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}

/**
 * Shared item preview well used across repository, addon, and scraper removal dialogs.
 */
@Composable
fun PluginsConfirmItemPreview(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsV3Tokens.SlabShape)
            .background(SettingsV3Tokens.ControlFill)
            .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape)
            .padding(Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SettingsV3Tokens.IconTint,
            modifier = Modifier.size(Dimens.iconM)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = SettingsV3Tokens.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = SettingsV3Tokens.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

sealed class StatusDialogState {
    object Installing : StatusDialogState()
    data class Success(val message: String) : StatusDialogState()
    data class Error(val message: String, val onRetry: (() -> Unit)? = null) : StatusDialogState()
}

/**
 * In-place Installation Status Dialog honoring `LocalReduceMotion`, `LocalUiBlurEnabled`,
 * `LocalAmoledMode`, and real job cancellation via [onCancel].
 */
@Composable
fun PluginsInstallStatusDialog(
    state: StatusDialogState,
    onDismiss: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val isBusy = state is StatusDialogState.Installing
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    var dialogVisible by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(Unit) { dialogVisible = true }

    val handleCancelOrDismiss: () -> Unit = {
        if (isBusy) {
            onCancel?.invoke()
        }
        onDismiss()
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (dialogVisible) EuthopiarGlassTokens.ScrimAlpha else 0f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint),
        label = "statusScrim"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (dialogVisible) 1f else EuthopiarMotionTokens.DialogInitialScale,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringDialogScale,
        label = "statusCardScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (dialogVisible) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter, easing = Motion.EaseOutQuint),
        label = "statusCardAlpha"
    )

    val glassStyle = LocalGlassStyle.current
    val isLiquidGlass = glassStyle == com.euthopiar.data.preferences.GlassStyle.LIQUID
    val density = androidx.compose.ui.platform.LocalDensity.current
    Dialog(
        onDismissRequest = handleCancelOrDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = !isBusy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals {
        ApplyWindowBlurEffect(
            enabled = uiBlurEnabled,
            blurRadiusPx = EuthopiarDialogTokens.DefaultWindowBlurPx,
            dismissing = !dialogVisible
        )
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { if (!isBusy) onDismiss() }
                ),
            contentAlignment = Alignment.Center
        ) {
            val dialogContext = androidx.compose.ui.platform.LocalContext.current
            val isLowEnd = remember(dialogContext) { dialogContext.isLowEndHardware() }
            val blurActive = EuthopiarDialogTokens.isWindowBlurActive(uiBlurEnabled, isLowEnd)
            val spotlightRadiusPx = with(density) { maxOf(maxWidth, maxHeight).toPx() * 0.65f }
            val spotlightBrush = remember(glassStyle, spotlightRadiusPx, blurActive) {
                EuthopiarDialogTokens.spotlightScrimBrush(glassStyle, spotlightRadiusPx, overlayDepth = 0, blurActive = blurActive)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (reduceMotion) 1f else cardAlpha }
                    .background(spotlightBrush)
            )
            val resolvedMaxHeight = EuthopiarDialogTokens.maxDialogHeight(
                availableHeight = maxHeight,
                isCuratedHero = false,
                imeVisible = false
            )
            Box(
                modifier = Modifier
                    .adaptiveHorizontalSafePadding(baseStart = Dimens.spacing16, baseEnd = Dimens.spacing16, includeRailClearance = false)
                    .widthIn(max = Dimens.maxDialogWidth)
                    .fillMaxWidth()
                    .heightIn(max = resolvedMaxHeight)
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        alpha = cardAlpha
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
                        shape = EuthopiarDialogTokens.ShapeModal,
                        hazeState = null,
                        isAmoled = isAmoled,
                        useSpecularBrush = isLiquidGlass,
                        scrimBacked = true
                    )
                    .padding(Dimens.spacing24)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                ) {
                    when (state) {
                        StatusDialogState.Installing -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconXL),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )

                            Text(
                                text = "Installing...",
                                style = AppTypography.titleMedium.copy(color = Color.White),
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = "Fetching manifest and resolving sources.",
                                style = AppGlassTypography.body.copy(color = PluginsGlassTokens.TextSecondary),
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.buttonHeight)
                                    .clip(CircleShape)
                                    .background(SettingsV3Tokens.ControlFill)
                                    .border(
                                        1.dp,
                                        SettingsV3Tokens.HairlineStrong,
                                        CircleShape
                                    )
                                    .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = handleCancelOrDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = AppGlassTypography.secondaryButton.copy(color = SettingsV3Tokens.TextPrimary),
                                    maxLines = 1
                                )
                            }
                        }

                        is StatusDialogState.Success -> {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(Dimens.iconXL)
                            )

                            Text(
                                text = "Installation complete",
                                style = AppTypography.titleMedium.copy(color = Color.White),
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = state.message,
                                style = AppGlassTypography.body.copy(color = PluginsGlassTokens.TextSecondary),
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(Dimens.buttonHeight)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Done",
                                    style = AppGlassTypography.primaryButton,
                                    maxLines = 1
                                )
                            }
                        }

                        is StatusDialogState.Error -> {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(Dimens.iconXL)
                            )

                            Text(
                                text = "Installation failed",
                                style = AppTypography.titleMedium.copy(color = Color.White),
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = state.message,
                                style = AppGlassTypography.body.copy(color = PluginsGlassTokens.TextSecondary),
                                textAlign = TextAlign.Center
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(Dimens.buttonHeight)
                                        .clip(CircleShape)
                                        .background(PluginsGlassTokens.GlassFill)
                                        .border(
                                            PluginsGlassTokens.HairlineWidth,
                                            PluginsGlassTokens.HairlineBorder,
                                            CircleShape
                                        )
                                        .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onDismiss),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Close",
                                        style = AppGlassTypography.secondaryButton.copy(color = Color.White),
                                        maxLines = 1
                                    )
                                }

                                if (state.onRetry != null) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(Dimens.buttonHeight)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = state.onRetry),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Retry",
                                            style = AppGlassTypography.primaryButton,
                                            maxLines = 1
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

/**
 * 1.6s Shimmer skeleton animation modifier using `drawWithCache` and `LocalReduceMotion`.
 */
fun Modifier.pluginsShimmer(): Modifier = composed {
    val reduceMotion = LocalReduceMotion.current
    if (reduceMotion) {
        return@composed this.background(Color.White.copy(alpha = 0.06f))
    }

    val transition = rememberInfiniteTransition(label = "pluginsShimmerTransition")
    val translateAnim by transition.animateFloat(
        initialValue = -300f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pluginsShimmerAnim"
    )

    this.drawWithCache {
        val brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.04f)
            ),
            start = Offset(translateAnim, 0f),
            end = Offset(translateAnim + 300f, 300f)
        )
        onDrawBehind {
            drawRect(brush)
        }
    }
}

/**
 * Glass Toast Notification Pill honoring `LocalAmoledMode` and `LocalReduceMotion`.
 */
@Composable
fun PluginsGlassToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.CheckCircle
) {
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            kotlinx.coroutines.delay(2500)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = if (reduceMotion) fadeIn(snap()) else slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)
        ) + fadeIn(tween(Motion.DurationPopoverEnter)),
        exit = if (reduceMotion) fadeOut(snap()) else slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(Motion.DurationExit, easing = Motion.EaseOutQuint)
        ) + fadeOut(tween(Motion.DurationExit)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = Dimens.spacing24, vertical = Dimens.spacing20)
                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                .clip(CircleShape)
                .background(EuthopiarGlassTokens.fallbackFill(isAmoled))
                .border(
                    PluginsGlassTokens.HairlineWidth,
                    PluginsGlassTokens.HairlineBorder,
                    CircleShape
                )
                .pluginsPressable(scaleDown = EuthopiarMotionTokens.PressScaleCard, onClick = onDismiss)
                .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(Dimens.iconS)
                )
                Text(
                    text = message ?: "",
                    style = AppTypography.labelMedium.copy(color = Color.White),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


