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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.euthopiar.ui.settings.components.SettingsCardTokens
import com.euthopiar.ui.settings.components.settingsPressable
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

private const val GOOGLE_AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

/**
 * Google AI Studio BYOK setup sheet aligned with Euthopiar's locked Settings grammar:
 * - Circular `36.dp` close disc inside a `48.dp` target matching OAuth connect dialogs
 * - Solid `wellFill` model list container with `20.dp` `CircleShape` radio dots
 * - `CircleShape` action pills, `SettingsCardTokens` contrast & banner polarity, `>= 48.dp` targets
 * - Secure keyboard/IME `Done` handling + destructive confirmation dialog on key removal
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

    var keyInput by rememberSaveable { mutableStateOf("") }
    var showKeyText by remember { mutableStateOf(false) }
    var isInputFocused by remember { mutableStateOf(false) }
    var showKeyForm by remember { mutableStateOf(!vaultState.hasKey) }
    var showRemoveDialog by remember { mutableStateOf(false) }

    val inputBorderColor by animateColorAsState(
        targetValue = when {
            !errorMessage.isNullOrBlank() -> SettingsCardTokens.DangerMutedInk.copy(alpha = 0.55f)
            isInputFocused -> SettingsCardTokens.FocusBorder
            else -> SettingsCardTokens.ControlBorder
        },
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverExit, easing = Motion.EaseOutQuint),
        label = "geminiKeyBorder"
    )

    val canSubmit = keyInput.trim().length >= 16 && !isVerifying

    RecommenderAdaptiveSheet(
        onDismiss = onDismiss,
        inlineHazeState = inlineHazeState,
        useInlineOverlay = useInlineOverlay
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.gemini_sheet_title),
                        style = AppTypography.titleMedium.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SettingsCardTokens.InkPrimary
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
                            color = SettingsCardTokens.InkMuted
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .settingsPressable(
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
                            .background(SettingsCardTokens.wellFill(isAmoled))
                            .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.gemini_close_desc),
                            tint = SettingsCardTokens.InkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Status / Error banners (SettingsCardTokens monochrome / muted danger polarity)
            if (!statusBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeM)
                        .background(SettingsCardTokens.wellFill(isAmoled))
                        .border(1.dp, SettingsCardTokens.FocusBorder, ShapeM)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = SettingsCardTokens.InkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusBanner,
                        style = AppTypography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = SettingsCardTokens.InkPrimary
                        )
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ShapeM)
                        .background(SettingsCardTokens.DangerMutedBg)
                        .border(1.dp, SettingsCardTokens.DangerMutedInk.copy(alpha = 0.35f), ShapeM)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = SettingsCardTokens.DangerMutedInk,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = AppTypography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            color = SettingsCardTokens.DangerMutedInk
                        )
                    )
                }
            }

            // Connected: Verified Working Models Picker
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

            // 3-Step Visual Key Entry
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
                                .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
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
                                    .background(SettingsCardTokens.wellFill(isAmoled))
                                    .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.gemini_open),
                                    style = AppTypography.labelMedium.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SettingsCardTokens.InkPrimary
                                    ),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = SettingsCardTokens.InkSecondary,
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
                                .heightIn(min = Dimens.minTouchTarget)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SettingsCardTokens.wellFill(isAmoled))
                                .border(1.dp, inputBorderColor, RoundedCornerShape(14.dp))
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
                                            color = SettingsCardTokens.InkMuted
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
                                        color = SettingsCardTokens.InkPrimary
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
                                modifier = Modifier.size(Dimens.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = if (showKeyText) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(
                                        if (showKeyText) R.string.gemini_hide_key_desc else R.string.gemini_show_key_desc
                                    ),
                                    tint = SettingsCardTokens.InkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                                    .settingsPressable(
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
                                        .clip(CircleShape)
                                        .background(SettingsCardTokens.cardFill(isAmoled))
                                        .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                                        .padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentPaste,
                                        contentDescription = null,
                                        tint = SettingsCardTokens.InkPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.gemini_paste),
                                        style = AppTypography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = SettingsCardTokens.InkPrimary
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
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
                                    .heightIn(min = 44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (canSubmit || isVerifying) Color.White
                                        else SettingsCardTokens.disabledButtonFill(isAmoled)
                                    )
                                    .then(
                                        if (!canSubmit && !isVerifying) {
                                            Modifier.border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                                        } else Modifier
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                            color = SettingsCardTokens.InkDark
                                        )
                                        Text(
                                            text = stringResource(R.string.gemini_testing_models),
                                            style = AppTypography.labelLarge.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SettingsCardTokens.InkDark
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
                                            color = if (canSubmit) SettingsCardTokens.InkDark else SettingsCardTokens.InkMuted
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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = SettingsCardTokens.InkMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.gemini_privacy_note),
                    style = AppTypography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        color = SettingsCardTokens.InkMuted
                    )
                )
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
            hazeState = null,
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
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isMutedDanger: Boolean = false
) {
    val fg = if (isMutedDanger) SettingsCardTokens.DangerMutedInk else SettingsCardTokens.InkPrimary
    val bg = if (isMutedDanger) SettingsCardTokens.DangerMutedBg else SettingsCardTokens.wellFill(isAmoled)
    val rim = if (isMutedDanger) SettingsCardTokens.DangerMutedInk.copy(alpha = 0.32f) else SettingsCardTokens.ControlBorder

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
            .settingsPressable(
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
                .background(bg)
                .border(1.dp, rim, CircleShape)
                .padding(horizontal = 16.dp, vertical = 9.dp),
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
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(SettingsCardTokens.wellFill(isAmoled))
                .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = AppTypography.labelSmall.tabularNumbers().copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SettingsCardTokens.InkPrimary
                )
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.labelLarge.copy(
                    fontSize = 14.sp,
                    color = SettingsCardTokens.InkPrimary
                )
            )
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingsCardTokens.InkMuted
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
            .clip(SettingsCardTokens.InnerPanelShape)
            .background(SettingsCardTokens.wellFill(isAmoled))
            .border(1.dp, SettingsCardTokens.ControlBorder, SettingsCardTokens.InnerPanelShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.gemini_models_title),
                    style = AppTypography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SettingsCardTokens.InkPrimary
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
                        color = SettingsCardTokens.InkMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = Dimens.minTouchTarget, minHeight = Dimens.minTouchTarget)
                    .settingsPressable(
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
                        .background(SettingsCardTokens.cardFill(isAmoled))
                        .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.6.dp,
                            color = SettingsCardTokens.InkPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            tint = SettingsCardTokens.InkPrimary,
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
                            color = SettingsCardTokens.InkPrimary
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
        targetValue = if (selected) Color.White.copy(alpha = 0.09f) else SettingsCardTokens.cardFill(isAmoled),
        animationSpec = if (reduceMotion) snap() else tween(160, easing = Motion.EaseOutQuint),
        label = "modelRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (selected) SettingsCardTokens.FocusBorder else SettingsCardTokens.Divider,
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
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(12.dp))
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        color = SettingsCardTokens.InkPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(SettingsCardTokens.wellFill(isAmoled))
                        .border(1.dp, SettingsCardTokens.ControlBorder, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = AppTypography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SettingsCardTokens.InkSecondary,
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
                    color = SettingsCardTokens.InkMuted
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Canonical 20.dp circular radio dot matching Typography & App language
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
                        .background(SettingsCardTokens.InkDark)
                )
            }
        }
    }
}
