package com.euthopiar.ui.gifts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.R
import com.euthopiar.data.common.DonationConfig
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.profile.HairlineDivider
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarGlassTokens
import com.euthopiar.ui.theme.EuthopiarLiquidGlassTokens
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.GoldAccent
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.ShapeDialog
import com.euthopiar.ui.theme.ShapeM
import com.euthopiar.ui.theme.adaptiveGlassPressable
import com.euthopiar.ui.theme.euthopiarGlassCard
import com.euthopiar.ui.theme.glassElevationShadow
import com.euthopiar.ui.theme.pressable

internal fun openSupportUrlWithClipboardFallback(
    context: Context,
    url: String,
    clipboardLabel: String,
    onMessage: (String) -> Unit,
) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(clipboardLabel, cleanUrl))
            onMessage("Support link copied to clipboard")
        }.onFailure {
            onMessage("Unable to open support link")
        }
    }
}

@Composable
fun SupportProviderChooserDialog(
    userEmail: String? = null,
    onDismiss: () -> Unit,
    onProviderOpened: (() -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val scrimTint = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimTint else Color.Black
    val scrimAlpha = if (isLiquidGlass) EuthopiarLiquidGlassTokens.DialogScrimAlpha else EuthopiarGlassTokens.ScrimAlpha

    val notifyMessage: (String) -> Unit = remember(context, onShowMessage) {
        onShowMessage ?: { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val razorpayEnabled = remember { DonationConfig.isRazorpayConfigured() }
    val title = stringResource(R.string.support_chooser_title)
    val subtitle = stringResource(R.string.support_chooser_subtitle)
    val bmacTitle = stringResource(R.string.support_provider_bmac_title)
    val bmacSubtitle = stringResource(R.string.support_provider_bmac_subtitle)
    val razorpayTitle = stringResource(R.string.support_provider_razorpay_title)
    val razorpaySubtitle = if (razorpayEnabled) {
        stringResource(R.string.support_provider_razorpay_subtitle)
    } else {
        stringResource(R.string.support_provider_razorpay_soon)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            ApplyWindowBlurEffect(dismissing = false)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimTint.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                    .padding(Dimens.spacing20),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(max = 580.dp)
                        .glassElevationShadow(
                            cornerRadius = EuthopiarGlassTokens.RadiusDialog,
                            elevationAlpha = if (isLiquidGlass) 0.36f else 0.24f,
                            ambientBlur = 20.dp,
                            ambientDrop = 10.dp,
                        )
                        .euthopiarGlassCard(
                            shape = ShapeDialog,
                            isAmoled = isAmoled,
                            useSpecularBrush = true,
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.spacing20),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = AppGlassTypography.sheetTitle.copy(fontSize = 18.sp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = "Close",
                                    onClick = onDismiss,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Close",
                                tint = EuthopiarColors.TextWhite54,
                                modifier = Modifier.size(Dimens.iconM),
                            )
                        }
                    }

                    Text(
                        text = subtitle,
                        style = AppGlassTypography.caption.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = EuthopiarColors.TextWhite72,
                        ),
                    )

                    if (!userEmail.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val emailHint = stringResource(R.string.support_copy_email_hint, userEmail)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ShapeM)
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(
                                    width = EuthopiarGlassTokens.HairlineWidth,
                                    color = GoldAccent.copy(alpha = 0.28f),
                                    shape = ShapeM,
                                )
                                .pressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    role = Role.Button,
                                    onClickLabel = emailHint,
                                    onClick = {
                                        runCatching {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Euthopiar Account Email", userEmail))
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            notifyMessage("Copied $userEmail")
                                        }
                                    },
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = emailHint,
                                style = AppGlassTypography.caption.copy(
                                    fontSize = 11.5.sp,
                                    color = GoldAccent.copy(alpha = 0.94f),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                tint = GoldAccent.copy(alpha = 0.90f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HairlineDivider()
                    Spacer(modifier = Modifier.height(14.dp))

                    // Option 1: Buy Me a Coffee (Global)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .adaptiveGlassPressable(
                                liquidSwellScale = 1.02f,
                                frostedScaleDown = EuthopiarMotionTokens.PressScaleCard,
                                role = Role.Button,
                                onClickLabel = bmacTitle,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onDismiss()
                                    openSupportUrlWithClipboardFallback(
                                        context = context,
                                        url = DonationConfig.buildBmacUrl(),
                                        clipboardLabel = bmacTitle,
                                        onMessage = notifyMessage,
                                    )
                                    onProviderOpened?.invoke()
                                },
                            )
                            .clip(ShapeM)
                            .background(Color.White)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Coffee,
                            contentDescription = null,
                            tint = EuthopiarColors.TextDark,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bmacTitle,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = EuthopiarColors.TextDark,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = bmacSubtitle,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 11.5.sp,
                                    color = EuthopiarColors.TextDark.copy(alpha = 0.72f),
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.OpenInNew,
                            contentDescription = null,
                            tint = EuthopiarColors.TextDark.copy(alpha = 0.72f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Option 2: Razorpay (India · UPI)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp)
                            .then(
                                if (razorpayEnabled) {
                                    Modifier.adaptiveGlassPressable(
                                        liquidSwellScale = 1.02f,
                                        frostedScaleDown = EuthopiarMotionTokens.PressScaleCard,
                                        role = Role.Button,
                                        onClickLabel = razorpayTitle,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onDismiss()
                                            openSupportUrlWithClipboardFallback(
                                                context = context,
                                                url = DonationConfig.buildRazorpayUrl(userEmail),
                                                clipboardLabel = razorpayTitle,
                                                onMessage = notifyMessage,
                                            )
                                            onProviderOpened?.invoke()
                                        },
                                    )
                                } else {
                                    Modifier.alpha(0.60f)
                                }
                            )
                            .clip(ShapeM)
                            .background(EuthopiarColors.SurfaceSubtle)
                            .border(
                                width = EuthopiarGlassTokens.HairlineWidth,
                                color = EuthopiarGlassTokens.HairlineBorder,
                                shape = ShapeM,
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CurrencyRupee,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = razorpayTitle,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.5.sp,
                                    color = Color.White,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = razorpaySubtitle,
                                style = AppGlassTypography.caption.copy(
                                    fontSize = 11.5.sp,
                                    color = EuthopiarColors.TextWhite72,
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (razorpayEnabled) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInNew,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite72,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
