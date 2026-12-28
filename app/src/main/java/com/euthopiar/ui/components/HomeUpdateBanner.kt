package com.euthopiar.ui.components

import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.euthopiar.data.preferences.GlassStyle
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.update.AppUpdateManager
import com.euthopiar.data.update.ReleaseInfo
import com.euthopiar.data.update.UpdateCheckState
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Obsidian frosted glass banner notifying the user that a new version of Euthopiar is available.
 * Designed identically to [OfflineBanner] to preserve visual cohesion.
 */
@Composable
fun HomeUpdateBanner(
    onOpenUpdatePopup: (ReleaseInfo, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val context = LocalContext.current
    val updateManager = remember(context) { AppUpdateManager.getInstance(context) }
    val updateState by updateManager.updateState.collectAsState()
    val bannerDismissed by updateManager.bannerDismissedForSession.collectAsState()
    val preferencesRepository = remember(context) { PreferencesRepository.getInstance(context) }
    val skippedVersion by preferencesRepository.skippedUpdateVersion.collectAsState(initial = "")
    val isAmoled = LocalAmoledMode.current
    val isLiquidGlass = LocalGlassStyle.current == GlassStyle.LIQUID
    val glassPerfMode = com.euthopiar.ui.theme.LocalGlassPerformanceMode.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val canBlur = uiBlurEnabled && !isLowEnd && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    val bannerFill = EuthopiarGlassTokens.chromeFill(isAmoled)
    val fallbackFill = EuthopiarGlassTokens.fallbackFill(isAmoled)

    val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
    val currentVersion = (updateState as? UpdateCheckState.UpdateAvailable)?.currentVersion.orEmpty()
    val isVisible = availableRelease != null && !bannerDismissed && availableRelease.versionName != skippedVersion

    AnimatedVisibility(
        visible = isVisible,
        enter = if (reduceMotion) fadeIn(snap()) else {
            expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
        },
        exit = if (reduceMotion) fadeOut(snap()) else {
            shrinkVertically(tween(Motion.DurationExit, easing = HudExitEasing)) +
                fadeOut(tween(Motion.DurationExit, easing = HudExitEasing))
        },
        modifier = modifier.fillMaxWidth()
    ) {
        if (availableRelease != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing4),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .clip(ShapeFull)
                        .then(
                            if (canBlur) {
                                Modifier.hazeEffect(state = hazeState!!) {
                                    backgroundColor = EuthopiarGlassTokens.backdropBaseColor(isAmoled)
                                    blurRadius = if (isLiquidGlass) {
                                        EuthopiarLiquidGlassTokens.CrystalBlurRadius
                                    } else {
                                        EuthopiarGlassTokens.AppleFrostBlurRadius
                                    }
                                    tints = if (isLiquidGlass) {
                                        EuthopiarLiquidGlassTokens.crystalHazeTints(
                                            isAmoled = isAmoled,
                                            variant = LiquidGlassVariant.DARK_CRYSTAL
                                        )
                                    } else {
                                        EuthopiarGlassTokens.appleDarkTints(
                                            material = EuthopiarGlassTokens.AppleHazeMaterial.THIN,
                                            isAmoled = isAmoled
                                        )
                                    }
                                    noiseFactor = if (isLiquidGlass) 0f else EuthopiarGlassTokens.NoiseFactor
                                    inputScale = dev.chrisbanes.haze.HazeInputScale.Fixed(
                                        EuthopiarGlassTokens.effectiveHazeInputScale(glassPerfMode)
                                    )
                                    fallbackTint = HazeTint(fallbackFill)
                                }
                            } else {
                                Modifier.background(fallbackFill)
                            }
                        )
                        .then(
                            if (isLiquidGlass) {
                                Modifier.liquidGlassButtonEdgeOverlay(shape = ShapeFull, isAmoled = isAmoled)
                            } else {
                                Modifier.appleFrostedEdgeIllumination(
                                    shape = ShapeFull,
                                    isAmoled = isAmoled,
                                    showBodySheen = canBlur,
                                    showInnerTopGlow = canBlur
                                )
                            }
                        )
                        .pressable(
                            scaleDown = 0.98f,
                            onClickLabel = "View update v${availableRelease.versionName}",
                            onClick = { onOpenUpdatePopup(availableRelease, currentVersion) }
                        )
                        .tvFocusable(shape = ShapeFull, focusedScale = 1.02f)
                        .padding(start = 14.dp, end = Dimens.spacing4, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = LucideIcons.Download,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color(0xFF6EF2B7),
                        modifier = Modifier.size(15.dp)
                    )
                    Column(modifier = Modifier.weight(1f, fill = true)) {
                        Text(
                            text = "Euthopiar ${availableRelease.versionName} ready",
                            style = AppTypography.labelMedium.tabularNumbers(),
                            color = EuthopiarColors.TextWhite96,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sizeMb = if (availableRelease.apkSizeBytes > 0L) {
                            String.format(java.util.Locale.US, "%.1f MB · Release APK", availableRelease.apkSizeBytes / 1048576.0)
                        } else {
                            "Release APK"
                        }
                        Text(
                            text = sizeMb,
                            style = AppTypography.labelSmall.tabularNumbers(),
                            color = EuthopiarColors.TextWhite54,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(ShapeFull)
                            .background(androidx.compose.ui.graphics.Color(0xFFF5F5F7))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "View",
                            style = AppTypography.labelSmall.copy(
                                color = androidx.compose.ui.graphics.Color(0xFF09090C),
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            ),
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(Dimens.minTouchTarget)
                            .clip(ShapeFull)
                            .pressable(
                                role = Role.Button,
                                onClickLabel = "Dismiss update banner",
                                onClick = onDismiss
                            )
                            .tvFocusable(shape = ShapeFull)
                            .semantics { contentDescription = "Dismiss update banner" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LucideIcons.Close,
                            contentDescription = null,
                            tint = EuthopiarColors.TextWhite54,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                    }
                }
            }
        }
    }
}
