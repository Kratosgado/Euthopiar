package com.euthopiar.ui.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.ui.components.EuthopiarSwitch
import com.euthopiar.ui.components.EuthopiarSwitchSize
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.pressable

/**
 * Shared Option A V3.1 tokens for Settings sub-pages (strict 4dp grid, calm monochrome chrome).
 */
object SettingsV3Tokens {
    val CanvasAmoled = Color(0xFF000000)
    val CanvasObsidian = Color(0xFF0A0A0D)
    val SlabAmoled = Color(0xFF1C1C1E)
    val SlabObsidian = Color(0xFF1C1C1E)
    val WellAmoled = Color(0xFF121214)
    val WellObsidian = Color(0xFF121214)
    val ControlFill = Color(0xFF121214)
    val ActiveWhite = Color(0xFFF5F5F7)
    val DarkInk = Color(0xFF0A0A0D)
    val ElevatedThumb = Color(0xFF2C2C2E)

    val Hairline = Color.White.copy(alpha = 0.06f)
    val HairlineStrong = Color.White.copy(alpha = 0.11f)
    val Divider = Color.White.copy(alpha = 0.08f)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9B9BA6)
    val TextMuted = Color(0xFF70707A)
    val IconTint = Color(0xFFFFFFFF)
    val ChevronTint = Color(0xFF5E5E66)
    val PressedOverlay = Color.White.copy(alpha = 0.045f)

    val SlabShape = RoundedCornerShape(12.dp)
    val ControlShape = RoundedCornerShape(10.dp)
    val SearchShape = RoundedCornerShape(10.dp)
    val TileShape = RoundedCornerShape(12.dp)

    val RowMinHeight = 52.dp
    val ToggleRowMinHeight = 56.dp
    val DividerInset = 16.dp
    val DividerIndentWithIcon = 52.dp
    val SectionTopGap = 24.dp
    val SectionLabelGap = 8.dp
    val DrawerEnterMs = 260
    val DrawerExitMs = 190

    fun canvas(isAmoled: Boolean): Color = if (isAmoled) CanvasAmoled else CanvasObsidian
    fun slab(isAmoled: Boolean): Color = if (isAmoled) SlabAmoled else SlabObsidian
    fun well(isAmoled: Boolean): Color = if (isAmoled) WellAmoled else WellObsidian
}

@Composable
fun SettingsV3SectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    topSpacing: Dp = SettingsV3Tokens.SectionTopGap,
) {
    Text(
        text = title,
        style = TextStyle(
            fontFamily = AppFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = SettingsV3Tokens.TextSecondary
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(top = topSpacing, start = Dimens.spacing16, end = Dimens.spacing16, bottom = SettingsV3Tokens.SectionLabelGap)
            .semantics { heading() }
    )
}

@Composable
fun SettingsV3Slab(
    isAmoled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsV3Tokens.SlabShape)
            .background(SettingsV3Tokens.slab(isAmoled))
            .border(1.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.SlabShape),
        content = content
    )
}

@Composable
fun SettingsV3Divider(
    startIndent: Dp = SettingsV3Tokens.DividerInset,
    endIndent: Dp = SettingsV3Tokens.DividerInset,
    modifier: Modifier = Modifier,
) {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = SettingsV3Tokens.Divider,
        modifier = modifier.padding(start = startIndent, end = endIndent)
    )
}

@Composable
fun SettingsV3NavRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    leadingIcon: ImageVector? = null,
    leadingGlyph: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val bg = if (isPressed) SettingsV3Tokens.PressedOverlay else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsV3Tokens.RowMinHeight)
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null || leadingGlyph != null) {
            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = SettingsV3Tokens.IconTint,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    leadingGlyph?.invoke()
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Text(
            text = title,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (!value.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = SettingsV3Tokens.IconTint
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 136.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = SettingsV3Tokens.ChevronTint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun SettingsV3ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsV3Tokens.ToggleRowMinHeight)
            .clickable(
                role = Role.Switch,
                onClick = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                    onCheckedChange(!checked)
                }
            )
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(
                        fontFamily = AppSmallFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = SettingsV3Tokens.TextMuted
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        EuthopiarSwitch(
            checked = checked,
            onCheckedChange = { next ->
                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Throwable) {}
                onCheckedChange(next)
            },
            size = EuthopiarSwitchSize.STANDARD
        )
    }
}

@Composable
fun SettingsV3DrawerHeaderRow(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    trailingControl: (@Composable () -> Unit)? = null,
) {
    val reduceMotion = LocalReduceMotion.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(200, easing = Motion.EaseOutQuint),
        label = "v3DrawerChevron"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = SettingsV3Tokens.ToggleRowMinHeight)
            .clickable(role = Role.Button, onClick = onToggleExpand)
            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingControl != null) {
            trailingControl()
            Spacer(modifier = Modifier.width(10.dp))
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = if (expanded) SettingsV3Tokens.IconTint else SettingsV3Tokens.ChevronTint,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = rotation }
        )
    }
}

@Composable
fun SettingsV3DrawerWell(
    isAmoled: Boolean,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedVisibility(
        visible = expanded,
        enter = if (reduceMotion) {
            fadeIn(snap())
        } else {
            expandVertically(
                animationSpec = tween(SettingsV3Tokens.DrawerEnterMs, easing = Motion.EaseOutQuint),
                expandFrom = Alignment.Top
            ) + fadeIn(tween(180, easing = Motion.EaseOutQuint))
        },
        exit = if (reduceMotion) {
            fadeOut(snap())
        } else {
            shrinkVertically(
                animationSpec = tween(SettingsV3Tokens.DrawerExitMs, easing = Motion.EaseOutQuint),
                shrinkTowards = Alignment.Top
            ) + fadeOut(tween(120))
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SettingsV3Tokens.well(isAmoled))
        ) {
            HorizontalDivider(thickness = 0.75.dp, color = SettingsV3Tokens.Divider)
            content()
        }
    }
}

@Composable
fun SettingsV3ResetPill(
    text: String,
    isAmoled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Dimens.spacing24, bottom = Dimens.spacing12)
            .height(48.dp)
            .clip(CircleShape)
            .background(SettingsV3Tokens.slab(isAmoled))
            .border(1.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
            .pressable(scaleDown = 0.98f, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = AppFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
