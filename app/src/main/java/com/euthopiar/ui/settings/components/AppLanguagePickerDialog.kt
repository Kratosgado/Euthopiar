package com.euthopiar.ui.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.R
import com.euthopiar.data.preferences.AppLanguage
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable
import dev.chrisbanes.haze.HazeState

/**
 * Language picker modal built strictly on `EuthopiarGlassDialog` and `EuthopiarDialogTokens`.
 */
@Composable
fun AppLanguagePickerDialog(
    selectedTag: String,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
    hazeState: HazeState? = null,
) {
    val activeLanguage = AppLanguage.fromTag(selectedTag)
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val systemTitle = stringResource(R.string.language_system_default)
    val systemSubtitle = stringResource(R.string.language_follow_device)
    val selectedDesc = stringResource(R.string.onboarding_selected_desc)
    val listShape = RoundedCornerShape(EuthopiarDialogTokens.RadiusInput)

    EuthopiarGlassDialog(
        title = stringResource(R.string.language_picker_title),
        message = stringResource(R.string.language_picker_subtitle),
        confirmText = stringResource(R.string.action_done),
        dismissText = null,
        icon = Icons.Outlined.Language,
        hazeState = hazeState,
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        itemPreview = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .clip(listShape)
                    .background(EuthopiarColors.SurfaceSubtle)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, listShape),
            ) {
                AppLanguage.entries.forEachIndexed { index, language ->
                    val isSelected = language == activeLanguage
                    val rowBg by animateColorAsState(
                        targetValue = if (isSelected) EuthopiarColors.SurfaceSelected else Color.Transparent,
                        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationMicro),
                        label = "langRowBg_${language.name}",
                    )
                    val titleText = if (language == AppLanguage.SYSTEM) systemTitle else language.nativeName
                    val subtitleText = when {
                        language == AppLanguage.SYSTEM -> systemSubtitle
                        language.isRtl && language.englishName != language.nativeName -> "${language.englishName} · RTL"
                        language.englishName != language.nativeName -> language.englishName
                        else -> null
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = EuthopiarDialogTokens.MinTouchTarget)
                            .background(rowBg)
                            .pressable(
                                scaleDown = 0.98f,
                                role = Role.RadioButton,
                                onClick = {
                                    try {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } catch (_: Exception) {}
                                    onSelect(language)
                                },
                            )
                            .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleText,
                                style = AppTypography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                    fontSize = 14.5.sp,
                                    color = EuthopiarDialogTokens.TitleColor,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (subtitleText != null) {
                                Spacer(modifier = Modifier.height(Dimens.spacing2))
                                Text(
                                    text = subtitleText,
                                    style = AppGlassTypography.caption.copy(
                                        color = if (isSelected) {
                                            EuthopiarDialogTokens.BodyColor
                                        } else {
                                            EuthopiarDialogTokens.CaptionColor
                                        },
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(Dimens.spacing12))

                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(EuthopiarDialogTokens.ShapePill)
                                .background(if (isSelected) Color.White else Color.Transparent)
                                .border(
                                    width = if (isSelected) 0.dp else Dimens.StrokeWidth,
                                    color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.28f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isSelected,
                                enter = if (reduceMotion) fadeIn(snap()) else {
                                    scaleIn(initialScale = 0.90f, animationSpec = EuthopiarMotionTokens.SpringMicro) +
                                        fadeIn(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                                },
                                exit = if (reduceMotion) fadeOut(snap()) else {
                                    scaleOut(targetScale = 0.90f) + fadeOut(tween(Motion.DurationMicro))
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = selectedDesc,
                                    tint = EuthopiarDialogTokens.PrimaryButtonFg,
                                    modifier = Modifier.size(Dimens.iconXS),
                                )
                            }
                        }
                    }

                    if (index < AppLanguage.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = Dimens.HairlineWidth,
                            color = EuthopiarColors.HairlineDivider,
                            modifier = Modifier.padding(horizontal = Dimens.spacing12),
                        )
                    }
                }
            }
        },
    )
}
