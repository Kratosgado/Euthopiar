package com.euthopiar.ui.recommender

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.data.recommender.GeminiModelOption
import com.euthopiar.data.recommender.GeminiVaultSnapshot
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.EuthopiarSlideUpSheet
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.EuthopiarSlideUpTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.destructiveDialogPill
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

private const val GOOGLE_AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

/**
 * Google AI Studio BYOK setup sheet built strictly on [EuthopiarSlideUpSheet],
 * [EuthopiarDialogTokens], and [SettingsV3Tokens]:
 * - Unified drag-to-dismiss slide-up sheet (inline overlay in Recommender, standalone window in Settings)
 * - Circular `36.dp` close disc inside a `48.dp` target matching OAuth connect dialogs
 * - Recessed `SettingsV3Tokens.well` model picker with `20.dp` `CircleShape` radio dots
 * - `destructiveDialogPill` error & removal accents, `ImeAction.Done` submit, rotation-safe state
 */
@Composable
fun GeminiKeySetupSheet(
    vaultState: GeminiVaultSnapshot,
    isVerifying: Boolean,
    isRefreshingModels: Boolean,
    errorMessage: String?,
    statusBanner: String?,
    onVerifyAndSave: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onSelectModel: (String) -> Unit,
    onClearKey: () -> Unit,
    onClearFeedback: () -> Unit,
    onDismiss: () -> Unit,
    inlineHazeState: HazeState? = null,
    useInlineOverlay: Boolean = inlineHazeState != null
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current

    var keyInput by rememberSaveable { mutableStateOf("") }
    var showKeyText by rememberSaveable { mutableStateOf(false) }
    var isInputFocused by rememberSaveable { mutableStateOf(false) }
    var showKeyForm by rememberSaveable(vaultState.hasKey) { mutableStateOf(!vaultState.hasKey) }
    var showRemoveDialog by rememberSaveable { mutableStateOf(false) }

    val inputBorderColor by animateColorAsState(
        targetValue = when {
            !errorMessage.isNullOrBlank() -> EuthopiarDialogTokens.DestructiveBorderColor
            isInputFocused -> EuthopiarColors.HairlineBorderActive
            else -> SettingsV3Tokens.HairlineStrong
        },
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverExit, easing = Motion.EaseOutQuint),
        label = "geminiKeyBorder"
    )

    val canSubmit = keyInput.trim().length >= 16 && !isVerifying
    val sheetTitle = stringResource(R.string.gemini_sheet_title)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SettingsV3Tokens.canvas(isAmoled))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = Dimens.spacing12),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = sheetTitle,
                        style = AppTypography.titleMedium.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EuthopiarDialogTokens.TitleColor
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (vaultState.hasKey) {
                            stringResource(R.string.gemini_sheet_saved_sub, vaultState.maskedKey)
                        } else {
                            stringResource(R.string.gemini_sheet_free_sub)
                        },
                        style = AppTypography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = EuthopiarDialogTokens.CaptionColor
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(EuthopiarDialogTokens.MinTouchTarget)
                        .pressable(
                            scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCompact,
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
                            .border(EuthopiarGlassTokens.HairlineWidth, SettingsV3Tokens.HairlineStrong, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.gemini_close_desc),
                            tint = EuthopiarDialogTokens.SecondaryButtonFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

        SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = EuthopiarSlideUpTokens.HorizontalPadding,
                    vertical = Dimens.spacing16
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
        ) {
            if (!statusBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SettingsV3Tokens.ControlShape)
                        .background(SettingsV3Tokens.well(isAmoled))
                        .border(0.75.dp, EuthopiarColors.HairlineBorderActive, SettingsV3Tokens.ControlShape)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = SettingsV3Tokens.TextPrimary,
                        modifier = Modifier.size(Dimens.iconS)
                    )
                    Text(
                        text = statusBanner,
                        style = AppTypography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SettingsV3Tokens.ControlShape)
                        .destructiveDialogPill(SettingsV3Tokens.ControlShape)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = EuthopiarDialogTokens.DestructiveTextColor,
                        modifier = Modifier
                            .size(Dimens.iconS)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = AppTypography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = EuthopiarDialogTokens.DestructiveTextColor
                        )
                    )
                }
            }

            if (vaultState.hasKey) {
                VerifiedModelsSection(
                    isAmoled = isAmoled,
                    reduceMotion = reduceMotion,
                    vaultState = vaultState,
                    isRefreshing = isRefreshingModels,
                    onSelectModel = onSelectModel,
                    onRefreshModels = onRefreshModels
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetPillButton(
                        text = stringResource(
                            if (showKeyForm) R.string.gemini_hide_key_form else R.string.gemini_change_key
                        ),
                        isAmoled = isAmoled,
                        reduceMotion = reduceMotion,
                        onClick = { showKeyForm = !showKeyForm },
                        modifier = Modifier.weight(1f)
                    )

                    SheetPillButton(
                        text = stringResource(R.string.gemini_remove),
                        isAmoled = isAmoled,
                        reduceMotion = reduceMotion,
                        leadingIcon = Icons.Outlined.DeleteOutline,
                        isMutedDanger = true,
                        onClick = { showRemoveDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedVisibility(
                visible = !vaultState.hasKey || showKeyForm,
                enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter)) + fadeIn(),
                exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SimpleStepRow(
                        number = "1",
                        title = stringResource(R.string.gemini_step1_title),
                        subtitle = stringResource(R.string.gemini_step1_sub),
                        isAmoled = isAmoled
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(
                                    minWidth = EuthopiarDialogTokens.MinTouchTarget,
                                    minHeight = EuthopiarDialogTokens.MinTouchTarget
                                )
                                .pressable(
                                    scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClick = {
                                        runCatching { uriHandler.openUri(GOOGLE_AI_STUDIO_KEY_URL) }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 34.dp)
                                    .clip(CircleShape)
                                    .background(SettingsV3Tokens.well(isAmoled))
                                    .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.gemini_open),
                                    style = AppTypography.labelMedium.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SettingsV3Tokens.TextPrimary
                                    ),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = SettingsV3Tokens.TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    SimpleStepRow(
                        number = "2",
                        title = stringResource(R.string.gemini_step2_title),
                        subtitle = stringResource(R.string.gemini_step2_sub),
                        isAmoled = isAmoled
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SimpleStepRow(
                            number = "3",
                            title = stringResource(R.string.gemini_step3_title),
                            subtitle = stringResource(R.string.gemini_step3_sub),
                            isAmoled = isAmoled
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = EuthopiarDialogTokens.MinTouchTarget)
                                .clip(SettingsV3Tokens.ControlShape)
                                .background(SettingsV3Tokens.well(isAmoled))
                                .border(
                                    width = if (isInputFocused || !errorMessage.isNullOrBlank()) Dimens.StrokeWidth else 0.75.dp,
                                    color = inputBorderColor,
                                    shape = SettingsV3Tokens.ControlShape
                                )
                                .padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 10.dp)
                            ) {
                                if (keyInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.gemini_key_placeholder),
                                        style = AppTypography.bodyMedium.copy(
                                            fontSize = 13.5.sp,
                                            color = SettingsV3Tokens.TextMuted
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = keyInput,
                                    onValueChange = {
                                        keyInput = it.trim()
                                        onClearFeedback()
                                    },
                                    enabled = !isVerifying,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { if (canSubmit) onVerifyAndSave(keyInput.trim()) }
                                    ),
                                    textStyle = AppTypography.bodyMedium.copy(
                                        fontSize = 13.5.sp,
                                        color = SettingsV3Tokens.TextPrimary
                                    ),
                                    cursorBrush = SolidColor(Color.White),
                                    visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isInputFocused = it.isFocused }
                                )
                            }

                            IconButton(
                                onClick = { showKeyText = !showKeyText },
                                modifier = Modifier.size(EuthopiarDialogTokens.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(
                                        if (showKeyText) R.string.gemini_hide_key_desc else R.string.gemini_show_key_desc
                                    ),
                                    tint = SettingsV3Tokens.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(
                                        minWidth = EuthopiarDialogTokens.MinTouchTarget,
                                        minHeight = EuthopiarDialogTokens.MinTouchTarget
                                    )
                                    .pressable(
                                        enabled = !isVerifying,
                                        scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCompact,
                                        role = Role.Button,
                                        onClick = {
                                            val clip = clipboard.getText()?.text?.trim()
                                            if (!clip.isNullOrBlank()) {
                                                keyInput = clip
                                                onClearFeedback()
                                            }
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .clip(SettingsV3Tokens.ControlShape)
                                        .background(SettingsV3Tokens.slab(isAmoled))
                                        .border(0.75.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.ControlShape)
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = null,
                                        tint = SettingsV3Tokens.TextPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.gemini_paste),
                                        style = AppTypography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = SettingsV3Tokens.TextPrimary
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = EuthopiarDialogTokens.MinTouchTarget)
                                .pressable(
                                    enabled = canSubmit,
                                    scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCard,
                                    role = Role.Button,
                                    onClick = { if (canSubmit) onVerifyAndSave(keyInput.trim()) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 46.dp)
                                    .clip(EuthopiarDialogTokens.ShapePill)
                                    .background(
                                        if (canSubmit || isVerifying) {
                                            EuthopiarDialogTokens.primaryButtonBg(glassStyle)
                                        } else {
                                            SettingsV3Tokens.ElevatedThumb
                                        }
                                    )
                                    .then(
                                        if (!canSubmit && !isVerifying) {
                                            Modifier.border(
                                                0.75.dp,
                                                SettingsV3Tokens.HairlineStrong,
                                                EuthopiarDialogTokens.ShapePill
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = Dimens.spacing16, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isVerifying) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = EuthopiarDialogTokens.PrimaryButtonFg
                                        )
                                        Text(
                                            text = stringResource(R.string.gemini_testing_models),
                                            style = AppTypography.labelLarge.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EuthopiarDialogTokens.PrimaryButtonFg
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.gemini_connect),
                                        style = AppTypography.labelLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (canSubmit) {
                                                EuthopiarDialogTokens.PrimaryButtonFg
                                            } else {
                                                SettingsV3Tokens.TextMuted
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = SettingsV3Tokens.TextMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.gemini_privacy_note),
                    style = AppTypography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        color = SettingsV3Tokens.TextMuted
                    )
                )
            }
        }
        }
        }
    }

    if (showRemoveDialog) {
        EuthopiarGlassDialog(
            title = stringResource(R.string.gemini_remove_title),
            message = stringResource(R.string.gemini_remove_msg),
            confirmText = stringResource(R.string.gemini_remove_confirm),
            dismissText = stringResource(R.string.action_cancel),
            icon = Icons.Outlined.DeleteOutline,
            isDestructive = true,
            hazeState = inlineHazeState,
            useInWindowHost = useInlineOverlay,
            onConfirm = {
                showRemoveDialog = false
                onClearKey()
                showKeyForm = true
            },
            onDismiss = { showRemoveDialog = false }
        )
    }
}

@Composable
private fun SheetPillButton(
    text: String,
    isAmoled: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isMutedDanger: Boolean = false
) {
    val fg = if (isMutedDanger) EuthopiarDialogTokens.DestructiveTextColor else SettingsV3Tokens.TextPrimary

    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = EuthopiarDialogTokens.MinTouchTarget,
                minHeight = EuthopiarDialogTokens.MinTouchTarget
            )
            .pressable(
                scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCard,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .clip(CircleShape)
                .then(
                    if (isMutedDanger) {
                        Modifier.destructiveDialogPill(CircleShape)
                    } else {
                        Modifier
                            .background(SettingsV3Tokens.well(isAmoled))
                            .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                    }
                )
                .padding(horizontal = Dimens.spacing16, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                style = AppTypography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = fg
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SimpleStepRow(
    number: String,
    title: String,
    subtitle: String,
    isAmoled: Boolean,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(SettingsV3Tokens.well(isAmoled))
                .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = AppTypography.labelSmall.tabularNumbers().copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsV3Tokens.TextPrimary
                )
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.labelLarge.copy(
                    fontSize = 14.sp,
                    color = SettingsV3Tokens.TextPrimary
                )
            )
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.TextMuted
                )
            )
        }

        trailing?.invoke()
    }
}

@Composable
private fun VerifiedModelsSection(
    isAmoled: Boolean,
    reduceMotion: Boolean,
    vaultState: GeminiVaultSnapshot,
    isRefreshing: Boolean,
    onSelectModel: (String) -> Unit,
    onRefreshModels: () -> Unit
) {
    val bestAuto = vaultState.availableModels.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsV3Tokens.SlabShape)
            .background(SettingsV3Tokens.well(isAmoled))
            .border(0.75.dp, SettingsV3Tokens.HairlineStrong, SettingsV3Tokens.SlabShape)
            .padding(Dimens.spacing12),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = Dimens.spacing8)
            ) {
                Text(
                    text = stringResource(R.string.gemini_models_title),
                    style = AppTypography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsV3Tokens.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (vaultState.availableModels.size) {
                        0 -> stringResource(R.string.gemini_models_empty)
                        1 -> stringResource(R.string.gemini_models_count_one)
                        else -> stringResource(R.string.gemini_models_count_many, vaultState.availableModels.size)
                    },
                    style = AppTypography.bodySmall.tabularNumbers().copy(
                        fontSize = 11.5.sp,
                        color = SettingsV3Tokens.TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(
                        minWidth = EuthopiarDialogTokens.MinTouchTarget,
                        minHeight = EuthopiarDialogTokens.MinTouchTarget
                    )
                    .pressable(
                        enabled = !isRefreshing,
                        scaleDown = if (reduceMotion) 1f else EuthopiarMotionTokens.PressScaleCompact,
                        role = Role.Button,
                        onClick = onRefreshModels
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.slab(isAmoled))
                        .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.6.dp,
                            color = SettingsV3Tokens.TextPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = SettingsV3Tokens.TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isRefreshing) R.string.gemini_scanning else R.string.gemini_refresh
                        ),
                        style = AppTypography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SettingsV3Tokens.TextPrimary
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        val isAutoSelected = vaultState.preferredModelId == GeminiVaultSnapshot.AUTO_MODEL_ID
        ModelChoiceRow(
            isAmoled = isAmoled,
            reduceMotion = reduceMotion,
            title = stringResource(R.string.gemini_auto),
            subtitle = bestAuto?.let { stringResource(R.string.gemini_auto_uses, it.displayName) }
                ?: stringResource(R.string.gemini_auto_fallback),
            badge = stringResource(R.string.gemini_badge_recommended),
            selected = isAutoSelected,
            onClick = { onSelectModel(GeminiVaultSnapshot.AUTO_MODEL_ID) }
        )

        vaultState.availableModels.forEach { model: GeminiModelOption ->
            val selected = vaultState.preferredModelId.equals(model.id, ignoreCase = true)
            ModelChoiceRow(
                isAmoled = isAmoled,
                reduceMotion = reduceMotion,
                title = model.displayName,
                subtitle = model.summary,
                badge = model.badge,
                selected = selected,
                onClick = { onSelectModel(model.id) }
            )
        }
    }
}

@Composable
private fun ModelChoiceRow(
    isAmoled: Boolean,
    reduceMotion: Boolean,
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val rowBg by animateColorAsState(
        targetValue = if (selected) Color.White.copy(alpha = 0.09f) else SettingsV3Tokens.slab(isAmoled),
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "modelRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (selected) EuthopiarColors.HairlineBorderActive else SettingsV3Tokens.Hairline,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "modelRowBorder"
    )
    val dotColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color.Transparent,
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "modelRadioFill"
    )
    val ringColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "modelRadioRing"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(SettingsV3Tokens.ControlShape)
            .background(rowBg)
            .border(0.75.dp, rowBorder, SettingsV3Tokens.ControlShape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = Dimens.spacing12, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = AppTypography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsV3Tokens.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.well(isAmoled))
                        .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = AppTypography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SettingsV3Tokens.TextSecondary,
                            letterSpacing = 0.sp
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(1.5.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter = if (reduceMotion) fadeIn(snap()) else {
                    scaleIn(initialScale = 0.6f, animationSpec = EuthopiarMotionTokens.SpringMicro) +
                        fadeIn(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                },
                exit = if (reduceMotion) fadeOut(snap()) else {
                    scaleOut(targetScale = 0.6f) + fadeOut(tween(Motion.DurationMicro))
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(SettingsV3Tokens.DarkInk)
                )
            }
        }
    }
}
