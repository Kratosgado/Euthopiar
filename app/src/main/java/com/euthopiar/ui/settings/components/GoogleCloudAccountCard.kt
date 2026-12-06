package com.euthopiar.ui.settings.components

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.euthopiar.R
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.data.sync.supabase.SyncStatus
import com.euthopiar.ui.components.EuthopiarGlassDialog
import com.euthopiar.ui.components.LocalSnackbarController
import com.euthopiar.ui.theme.AppGlassTypography
import com.euthopiar.ui.theme.AppTypography
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarMotionTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.Motion
import com.euthopiar.ui.theme.ShapeL
import com.euthopiar.ui.theme.tabularNumbers
import com.euthopiar.ui.util.findActivity
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun GoogleCloudAccountCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val haptic = LocalHapticFeedback.current
    val snackbarController = LocalSnackbarController.current
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    val reduceMotion = LocalReduceMotion.current

    val prefs = remember { PreferencesRepository.getInstance(context) }
    val syncManager = remember { SupabaseSyncManager.getInstance(context) }
    val profileManager = remember(context) { com.euthopiar.data.profile.ProfileManager.getInstance(context) }
    val activeProfile by profileManager.activeProfile.collectAsState()
    val equippedBannerKey = activeProfile.equippedPixelBannerKey()

    val session by syncManager.sessionFlow.collectAsState()
    val syncStatus by syncManager.syncStatus.collectAsState()
    val syncErrorMessage by syncManager.syncErrorMessage.collectAsState()
    val lastSyncTs by syncManager.lastSyncTimestamp.collectAsState()

    val syncPlayback by prefs.supabaseSyncPlayback.collectAsState(initial = true)
    val syncWatchlist by prefs.supabaseSyncWatchlist.collectAsState(initial = true)
    val syncPlaylists by prefs.supabaseSyncPlaylists.collectAsState(initial = true)
    val syncSettings by prefs.supabaseSyncSettings.collectAsState(initial = true)
    val syncAddons by prefs.supabaseSyncAddons.collectAsState(initial = true)

    var isConnecting by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    // Only run pulse transition while actively syncing and motion is enabled (zero idle GPU work)
    val pulseAlpha = if (syncStatus == SyncStatus.SYNCING && !reduceMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulseSync")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0.40f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = Motion.EaseOutQuint),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        anim
    } else {
        1f
    }

    // Smooth Animatable rotation that spins only while SYNCING and settles cleanly
    val syncRotation = remember { Animatable(0f) }
    LaunchedEffect(syncStatus, reduceMotion) {
        if (syncStatus == SyncStatus.SYNCING && !reduceMotion) {
            while (isActive) {
                syncRotation.animateTo(
                    targetValue = syncRotation.value + 360f,
                    animationSpec = tween(durationMillis = 900, easing = LinearEasing)
                )
            }
        } else {
            syncRotation.snapTo(0f)
        }
    }

    val surfaceBg = if (isAmoled) {
        EuthopiarColors.GlassAmoledBase.copy(alpha = 0.92f)
    } else {
        EuthopiarColors.SurfaceLow.copy(alpha = 0.80f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(surfaceBg)
            .border(
                width = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineBorder,
                shape = ShapeL
            )
    ) {
        if (!equippedBannerKey.isNullOrBlank()) {
            com.euthopiar.ui.gifts.PixelArtBannerBackdrop(
                bannerKey = equippedBannerKey,
                topScrimAlpha = 0.40f,
                bottomScrimAlpha = 0.68f,
                horizontalLeftScrimAlpha = 0.56f,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.spacing16)
        ) {
            if (session == null) {
            // Unlinked State: Connect Google Account Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(Dimens.spacing48)
                        .clip(RoundedCornerShape(14.dp))
                        .background(EuthopiarColors.SurfaceSubtle)
                        .border(
                            width = Dimens.HairlineWidth,
                            color = EuthopiarColors.HairlineBorder,
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_google_logo),
                        contentDescription = "Google",
                        modifier = Modifier.size(Dimens.iconL)
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Google Cloud Sync",
                        style = AppTypography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing4))
                    Text(
                        text = "Sync continue watching, watchlist, playlists & settings",
                        style = AppGlassTypography.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .settingsPressable(
                            enabled = !isConnecting,
                            scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                            onClick = {
                                if (activity == null) {
                                    snackbarController.show("Unable to launch Google Sign-In here. Please try reopening Settings.")
                                    return@settingsPressable
                                }
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isConnecting = true
                                scope.launch {
                                    val res = syncManager.signInWithGoogle(activity)
                                    isConnecting = false
                                    if (res.isFailure) {
                                        val err = res.exceptionOrNull()?.message ?: "Sign in failed"
                                        snackbarController.show(err)
                                    }
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(Dimens.chipHeight)
                            .clip(CircleShape)
                            .background(if (isConnecting) Color.White.copy(alpha = 0.70f) else Color.White)
                            .padding(horizontal = Dimens.spacing16),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = EuthopiarColors.TextDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Connect",
                                style = AppGlassTypography.primaryButton.copy(fontSize = 13.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            // Linked State: Connected Google Account Card + Granular Sync Controls
            val currentSession = session!!
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(Dimens.spacing48)
                            .clip(CircleShape)
                            .background(EuthopiarColors.SurfaceElevated)
                            .border(
                                width = Dimens.HairlineWidth,
                                color = EuthopiarColors.HairlineBorder,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!currentSession.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(currentSession.avatarUrl)
                                    .crossfade(!reduceMotion)
                                    .build(),
                                contentDescription = currentSession.displayName ?: "User Avatar",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            val initials = (currentSession.displayName ?: currentSession.email ?: "U")
                                .take(1).uppercase()
                            Text(
                                text = initials,
                                style = AppTypography.titleMedium.copy(color = Color.White)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(Dimens.spacing12))

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            Text(
                                text = currentSession.displayName ?: currentSession.email?.substringBefore("@") ?: "Google Account",
                                style = AppTypography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = EuthopiarColors.TextWhite96
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Image(
                                painter = painterResource(id = R.drawable.ic_google_logo),
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.iconS)
                            )
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing2))

                        Text(
                            text = currentSession.email ?: "Cloud sync active",
                            style = AppGlassTypography.caption,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing4))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                        ) {
                            val pulseColor = when (syncStatus) {
                                SyncStatus.SYNCING -> EuthopiarColors.Warning
                                SyncStatus.ERROR -> EuthopiarColors.Error
                                else -> EuthopiarColors.Success
                            }

                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .graphicsLayer { alpha = pulseAlpha }
                                    .clip(CircleShape)
                                    .background(pulseColor)
                            )

                            val statusText = when (syncStatus) {
                                SyncStatus.SYNCING -> "Syncing library..."
                                SyncStatus.ERROR -> "Sync error — retry"
                                else -> formatRelativeTime(lastSyncTs)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)) {
                                Text(
                                    text = statusText,
                                    style = AppTypography.labelSmall.tabularNumbers().copy(
                                        color = if (syncStatus == SyncStatus.ERROR) EuthopiarColors.DestructiveText else EuthopiarColors.TextWhite72
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (syncStatus == SyncStatus.ERROR && !syncErrorMessage.isNullOrBlank()) {
                                    Text(
                                        text = syncErrorMessage.orEmpty(),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = AppTypography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            color = EuthopiarColors.DestructiveText.copy(alpha = 0.85f)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(Dimens.spacing8))

                    // Actions: Manual Sync Button & Manage Accordion Pill (48dp touch wrappers)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.minTouchTarget)
                                .settingsPressable(
                                    enabled = syncStatus != SyncStatus.SYNCING,
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    onClickLabel = "Sync now",
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        scope.launch {
                                            syncManager.syncAll(forceFull = true)
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(Dimens.chipHeight)
                                    .clip(CircleShape)
                                    .background(EuthopiarColors.SurfaceSubtle)
                                    .border(
                                        width = Dimens.HairlineWidth,
                                        color = EuthopiarColors.HairlineBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = "Sync now",
                                    tint = EuthopiarColors.TextWhite88,
                                    modifier = Modifier
                                        .size(Dimens.iconM)
                                        .graphicsLayer { rotationZ = syncRotation.value }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        isExpanded = !isExpanded
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(Dimens.chipHeight)
                                    .clip(CircleShape)
                                    .background(if (isExpanded) EuthopiarColors.SurfaceSelected else EuthopiarColors.SurfaceSubtle)
                                    .border(
                                        width = Dimens.HairlineWidth,
                                        color = if (isExpanded) EuthopiarColors.HairlineBorderActive else EuthopiarColors.HairlineBorder,
                                        shape = CircleShape
                                    )
                                    .padding(horizontal = Dimens.spacing12),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                                ) {
                                    Text(
                                        text = if (isExpanded) "Close" else "Manage",
                                        style = AppTypography.labelMedium.copy(color = EuthopiarColors.TextWhite96),
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = EuthopiarColors.TextWhite72,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                }
                            }
                        }
                    }
                }

                // Expandable Granular Sync Preferences (hairline-divided, zero nested cards)
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = if (reduceMotion) {
                        fadeIn(snap())
                    } else {
                        expandVertically(spring(dampingRatio = 0.84f, stiffness = 400f)) +
                            fadeIn(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint))
                    },
                    exit = if (reduceMotion) {
                        fadeOut(snap())
                    } else {
                        shrinkVertically(spring(dampingRatio = 0.90f, stiffness = 460f)) +
                            fadeOut(tween(Motion.DurationExit, easing = Motion.EaseOutQuint))
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Dimens.spacing16)
                    ) {
                        HorizontalDivider(
                            color = EuthopiarColors.HairlineDividerSubtle,
                            thickness = Dimens.HairlineWidth
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing12))

                        Text(
                            text = "Sync categories",
                            style = AppGlassTypography.sectionLabel
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing8))

                        SyncPreferenceRow(
                            title = "Playback & Progress",
                            subtitle = "Sync continue watching position and watch history",
                            checked = syncPlayback,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlayback(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Watchlist & Bookmarks",
                            subtitle = "Sync saved titles and custom status across devices",
                            checked = syncWatchlist,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncWatchlist(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Playlists & Collections",
                            subtitle = "Sync user-created custom playlists and collections",
                            checked = syncPlaylists,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlaylists(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Settings & Preferences",
                            subtitle = "Sync subtitle styling, player gestures & theme settings",
                            checked = syncSettings,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncSettings(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

                        SyncPreferenceRow(
                            title = "Plugins & Add-ons",
                            subtitle = "Sync installed provider scrapers, repos & Stremio add-ons",
                            checked = syncAddons,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncAddons(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )

                        HorizontalDivider(
                            color = EuthopiarColors.HairlineDividerSubtle,
                            thickness = Dimens.HairlineWidth
                        )

                        Spacer(modifier = Modifier.height(Dimens.spacing8))

                        // Disconnect Button Row (>= 48dp touch target)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = EuthopiarMotionTokens.PressScaleCard,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showDisconnectDialog = true
                                    }
                                )
                                .padding(horizontal = Dimens.spacing4),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = EuthopiarColors.DestructiveText,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing12))
                            Text(
                                text = "Disconnect Google Account",
                                style = AppTypography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EuthopiarColors.DestructiveText
                                )
                            )
                        }
                    }
                }
            }
        }
        }
    }

    if (showDisconnectDialog) {
        val email = session?.email ?: "this Google account"
        EuthopiarGlassDialog(
            title = "Google Cloud Account",
            message = "Signed in as $email.\n\nDisconnecting will stop cloud synchronization across devices. Your local watch history, watchlist, and playlists will remain safely on this device.",
            confirmText = "Disconnect",
            dismissText = "Keep Connected",
            icon = Icons.Outlined.CloudOff,
            onConfirm = {
                showDisconnectDialog = false
                scope.launch {
                    syncManager.signOut()
                    snackbarController.show("Google account disconnected")
                }
            },
            onDismiss = {
                showDisconnectDialog = false
            }
        )
    }
}

@Composable
private fun SyncPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .semantics(mergeDescendants = true) { role = Role.Switch }
            .settingsPressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCard,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(vertical = Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = EuthopiarColors.TextWhite96
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(Dimens.spacing2))
            Text(
                text = subtitle,
                style = AppGlassTypography.caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(Dimens.spacing12))

        CustomGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Not synced yet"
    val diffMs = System.currentTimeMillis() - timestampMs
    if (diffMs < 45_000L) return "Synced just now"
    val mins = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    if (mins < 60L) return "Synced ${mins}m ago"
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    if (hours < 24L) return "Synced ${hours}h ago"
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return "Synced ${days}d ago"
}

