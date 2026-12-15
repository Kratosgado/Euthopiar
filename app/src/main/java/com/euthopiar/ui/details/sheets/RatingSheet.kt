package com.euthopiar.ui.details.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.ShapeL

private val StarGold = Color(0xFFF5C84B)

/**
 * Rating dialog: ten tappable stars for a 1–10 score, with Save, Clear and Cancel.
 *
 * [currentRating] is the saved score (null when unrated). [onSave] receives the new score, or null to
 * clear it. While [isSaving] is true the controls are disabled; [errorMessage] is shown under the stars.
 */
@Composable
fun RatingSheet(
    title: String,
    currentRating: Int?,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selected by remember(currentRating) { mutableIntStateOf(currentRating ?: 0) }
    val changed = selected != (currentRating ?: 0)

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !isSaving,
                    onClick = onDismiss
                )
                .padding(Dimens.spacing20),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .clip(ShapeL)
                    .background(EuthopiarColors.SurfaceLow)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(Dimens.spacing20),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Text(
                    text = "Rate",
                    color = EuthopiarColors.TextWhite72,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (selected == 0) "Not rated" else "$selected / 10",
                    color = if (selected == 0) EuthopiarColors.TextWhite72 else StarGold,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth()) {
                    for (value in 1..10) {
                        Icon(
                            imageVector = if (value <= selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Rate $value out of 10",
                            tint = if (value <= selected) StarGold else EuthopiarColors.TextWhite72,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .clickable(enabled = !isSaving) {
                                    selected = value
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                }
                                .padding(1.dp)
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(text = errorMessage, color = EuthopiarColors.Error, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(Dimens.spacing4))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentRating != null) {
                        PillButton(
                            text = "Clear",
                            enabled = !isSaving,
                            filled = false,
                            modifier = Modifier.weight(1f)
                        ) { onSave(null) }
                    }
                    PillButton(
                        text = "Cancel",
                        enabled = !isSaving,
                        filled = false,
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss
                    )
                    PillButton(
                        text = if (isSaving) "" else "Save",
                        enabled = !isSaving && changed && selected in 1..10,
                        filled = true,
                        loading = isSaving,
                        modifier = Modifier.weight(1f)
                    ) { onSave(selected) }
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    enabled: Boolean,
    filled: Boolean,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(
                when {
                    filled && enabled -> Color.White
                    filled -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(18.dp).aspectRatio(1f))
        } else {
            Text(
                text = text,
                color = when {
                    filled && enabled -> Color.Black
                    enabled -> Color.White
                    else -> Color.White.copy(alpha = 0.4f)
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
