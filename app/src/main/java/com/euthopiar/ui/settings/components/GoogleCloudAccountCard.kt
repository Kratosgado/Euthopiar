package com.euthopiar.ui.settings.components

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
    modifier: Modifier = Modifier,
    embeddedInSlab: Boolean = false,
    emailMasked: Boolean = false,
    onToggleEmailMask: (() -> Unit)? = null,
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

    val containerModifier = if (embeddedInSlab) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(surfaceBg)
            .border(
                width = Dimens.HairlineWidth,
                color = EuthopiarColors.HairlineBorder,
                shape = ShapeL
            )
    }

    Box(modifier = containerModifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (embeddedInSlab) Dimens.spacing16 else Dimens.spacing16,
                    vertical = if (embeddedInSlab) 8.dp else Dimens.spacing16
                )
        ) {
            if (session == null) {
            // Unlinked State: Connect Google Account Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(if (embeddedInSlab) 32.dp else Dimens.spacing48)
                        .clip(if (embeddedInSlab) CircleShape else RoundedCornerShape(14.dp))
                        .background(EuthopiarColors.SurfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_google_logo),
                        contentDescription = "Google",
                        modifier = Modifier.size(if (embeddedInSlab) 18.dp else Dimens.iconL)
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.spacing12))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (embeddedInSlab) "Not signed in" else "Google Cloud Sync",
                        style = AppTypography.titleSmall.copy(
                            fontSize = if (embeddedInSlab) 13.5.sp else 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (embeddedInSlab) "Sign in to sync watchlist & settings" else "Sync continue watching, watchlist, playlists & settings",
                        style = AppGlassTypography.caption,
                        maxLines = if (embeddedInSlab) 1 else 2,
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
                GoogleCloudLinkedHeaderRow(
                    currentSession = currentSession,
                    syncStatus = syncStatus,
                    syncErrorMessage = syncErrorMessage,
                    lastSyncTs = lastSyncTs,
                    pulseAlpha = pulseAlpha,
                    syncRotationDegrees = syncRotation.value,
                    isExpanded = isExpanded,
                    reduceMotion = reduceMotion,
                    embeddedInSlab = embeddedInSlab,
                    emailMasked = emailMasked,
                    onToggleEmailMask = onToggleEmailMask,
                    onSyncNow = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            syncManager.syncAll(forceFull = true)
                        }
                    },
                    onToggleExpanded = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isExpanded = !isExpanded
                    },
                )

                GoogleCloudSyncPreferencesDrawer(
                    visible = isExpanded,
                    reduceMotion = reduceMotion,
                    syncPlayback = syncPlayback,
                    syncWatchlist = syncWatchlist,
                    syncPlaylists = syncPlaylists,
                    syncSettings = syncSettings,
                    syncAddons = syncAddons,
                    onSyncPlaybackChange = { checked ->
                        scope.launch {
                            prefs.setSupabaseSyncPlayback(checked)
                            if (checked) syncManager.scheduleSync(300L)
                        }
                    },
                    onSyncWatchlistChange = { checked ->
                        scope.launch {
                            prefs.setSupabaseSyncWatchlist(checked)
                            if (checked) syncManager.scheduleSync(300L)
                        }
                    },
                    onSyncPlaylistsChange = { checked ->
                        scope.launch {
                            prefs.setSupabaseSyncPlaylists(checked)
                            if (checked) syncManager.scheduleSync(300L)
                        }
                    },
                    onSyncSettingsChange = { checked ->
                        scope.launch {
                            prefs.setSupabaseSyncSettings(checked)
                            if (checked) syncManager.scheduleSync(300L)
                        }
                    },
                    onSyncAddonsChange = { checked ->
                        scope.launch {
                            prefs.setSupabaseSyncAddons(checked)
                            if (checked) syncManager.scheduleSync(300L)
                        }
                    },
                    onDisconnectClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showDisconnectDialog = true
                    },
                )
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
            dismissText = "Keep connected",
            isDestructive = true,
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
private fun GoogleCloudLinkedHeaderRow(
    currentSession: com.euthopiar.core.sync.supabase.SupabaseSession,
    syncStatus: SyncStatus,
    syncErrorMessage: String?,
    lastSyncTs: Long,
    pulseAlpha: Float,
    syncRotationDegrees: Float,
    isExpanded: Boolean,
    reduceMotion: Boolean,
    embeddedInSlab: Boolean,
    emailMasked: Boolean,
    onToggleEmailMask: (() -> Unit)?,
    onSyncNow: () -> Unit,
    onToggleExpanded: () -> Unit,
) {
    val context = LocalContext.current
    val rawEmail = currentSession.email ?: "Cloud sync active"
    val displayedEmail = remember(rawEmail, emailMasked) {
        if (emailMasked) maskEmailForPrivacy(rawEmail) else rawEmail
    }

    if (embeddedInSlab) {
        // Calm V6.1 single-row layout: Google G + email/sync status + Eye privacy toggle + chevron
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Dimens.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .settingsPressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                        onClickLabel = if (isExpanded) "Hide sync options" else "Manage Google Cloud Sync",
                        onClick = onToggleExpanded
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(EuthopiarColors.SurfaceSubtle),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_google_logo),
                        contentDescription = "Google",
                        modifier = Modifier.size(17.dp)
                    )
                }

                Spacer(modifier = Modifier.width(11.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayedEmail,
                        style = AppTypography.bodyMedium.tabularNumbers().copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val dotColor = when (syncStatus) {
                            SyncStatus.SYNCING -> EuthopiarColors.Warning
                            SyncStatus.ERROR -> EuthopiarColors.Error
                            else -> Color(0xFF4AD9A8)
                        }
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .graphicsLayer { alpha = pulseAlpha }
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        val statusText = when (syncStatus) {
                            SyncStatus.SYNCING -> "Syncing..."
                            SyncStatus.ERROR -> "Sync failed — tap sync"
                            else -> formatRelativeTime(lastSyncTs)
                        }
                        Text(
                            text = statusText,
                            style = AppTypography.labelSmall.tabularNumbers().copy(
                                fontSize = 11.5.sp,
                                color = if (syncStatus == SyncStatus.ERROR) EuthopiarColors.DestructiveText else Color(0xFFA0A5B2)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (syncStatus == SyncStatus.ERROR || syncStatus == SyncStatus.SYNCING) {
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .settingsPressable(
                            enabled = syncStatus != SyncStatus.SYNCING,
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            onClickLabel = "Retry sync",
                            onClick = onSyncNow
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = "Sync now",
                        tint = if (syncStatus == SyncStatus.ERROR) EuthopiarColors.DestructiveText else EuthopiarColors.TextWhite72,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = syncRotationDegrees }
                    )
                }
            }

            if (onToggleEmailMask != null) {
                Box(
                    modifier = Modifier
                        .size(Dimens.minTouchTarget)
                        .settingsPressable(
                            scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                            onClickLabel = if (emailMasked) "Show email" else "Hide email",
                            onClick = onToggleEmailMask
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (emailMasked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (emailMasked) "Show email" else "Hide email",
                        tint = Color(0xFFA0A5B2),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Icon(
                imageVector = if (isExpanded) Icons.Outlined.KeyboardArrowUp else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = Color(0xFF6C717F),
                modifier = Modifier
                    .padding(end = 2.dp)
                    .size(17.dp)
            )
        }
        return
    }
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
                            text = syncErrorMessage,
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
                        onClick = onSyncNow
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
                            .graphicsLayer { rotationZ = syncRotationDegrees }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .settingsPressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                        onClick = onToggleExpanded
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
}

@Composable
private fun GoogleCloudSyncPreferencesDrawer(
    visible: Boolean,
    reduceMotion: Boolean,
    syncPlayback: Boolean,
    syncWatchlist: Boolean,
    syncPlaylists: Boolean,
    syncSettings: Boolean,
    syncAddons: Boolean,
    onSyncPlaybackChange: (Boolean) -> Unit,
    onSyncWatchlistChange: (Boolean) -> Unit,
    onSyncPlaylistsChange: (Boolean) -> Unit,
    onSyncSettingsChange: (Boolean) -> Unit,
    onSyncAddonsChange: (Boolean) -> Unit,
    onDisconnectClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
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
                onCheckedChange = onSyncPlaybackChange
            )
            HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

            SyncPreferenceRow(
                title = "Watchlist & Bookmarks",
                subtitle = "Sync saved titles and custom status across devices",
                checked = syncWatchlist,
                onCheckedChange = onSyncWatchlistChange
            )
            HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

            SyncPreferenceRow(
                title = "Playlists & Collections",
                subtitle = "Sync user-created custom playlists and collections",
                checked = syncPlaylists,
                onCheckedChange = onSyncPlaylistsChange
            )
            HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

            SyncPreferenceRow(
                title = "Settings & Preferences",
                subtitle = "Sync subtitle styling, player gestures & theme settings",
                checked = syncSettings,
                onCheckedChange = onSyncSettingsChange
            )
            HorizontalDivider(color = EuthopiarColors.HairlineDividerSubtle, thickness = Dimens.HairlineWidth)

            SyncPreferenceRow(
                title = "Plugins & Add-ons",
                subtitle = "Sync installed provider scrapers, repos & Stremio add-ons",
                checked = syncAddons,
                onCheckedChange = onSyncAddonsChange
            )

            HorizontalDivider(
                color = EuthopiarColors.HairlineDividerSubtle,
                thickness = Dimens.HairlineWidth
            )

            Spacer(modifier = Modifier.height(Dimens.spacing8))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Dimens.minTouchTarget)
                    .settingsPressable(
                        scaleDown = EuthopiarMotionTokens.PressScaleCard,
                        onClick = onDisconnectClick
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

private fun maskEmailForPrivacy(email: String): String {
    val atIdx = email.indexOf('@')
    if (atIdx <= 0) return "••••••"
    val first = email.substring(0, 1)
    val domain = email.substring(atIdx)
    return "$first••••$domain"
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

/**
 * Unslopped Option A V3 inline slide-down Google Cloud drawer designed to live directly
 * underneath the minimal `Google Cloud` chevron row inside the Account & Cloud slab.
 * Uses a subtly recessed surface, 4dp spacing rhythm, privacy-masked email toggle,
 * single-announcement switch rows, and zero nested card borders.
 */
@Composable
fun GoogleCloudInlineDrawer(
    expanded: Boolean,
    modifier: Modifier = Modifier,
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
    var emailMasked by remember { mutableStateOf(true) }
    var showDisconnectDialog by remember { mutableStateOf(false) }

    val isSyncingVisible = expanded && syncStatus == SyncStatus.SYNCING && !reduceMotion
    val syncRotation = remember { Animatable(0f) }
    LaunchedEffect(isSyncingVisible) {
        if (isSyncingVisible) {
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

    val pulseAlpha = if (isSyncingVisible) {
        val infiniteTransition = rememberInfiniteTransition(label = "cloudDrawerPulse")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0.40f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = Motion.EaseOutQuint),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cloudDrawerPulseAlpha"
        )
        anim
    } else {
        1f
    }

    val drawerWellColor = if (isAmoled) Color(0xFF0A0A0D) else Color(0xFF0F0F13)
    val hairlineColor = Color(0xFFEDEDF0).copy(alpha = 0.06f)
    val primaryInk = Color(0xFFEDEDF0)
    val secondaryInk = Color(0xFF9B9BA6)
    val mutedInk = Color(0xFF6F6F7B)

    AnimatedVisibility(
        visible = expanded,
        enter = if (reduceMotion) {
            fadeIn(snap())
        } else {
            expandVertically(
                animationSpec = tween(durationMillis = 260, easing = Motion.EaseOutQuint),
                expandFrom = Alignment.Top
            ) + fadeIn(
                animationSpec = tween(durationMillis = 200, delayMillis = 30, easing = Motion.EaseOutQuint)
            )
        },
        exit = if (reduceMotion) {
            fadeOut(snap())
        } else {
            shrinkVertically(
                animationSpec = tween(durationMillis = 190, easing = Motion.EaseOutQuint),
                shrinkTowards = Alignment.Top
            ) + fadeOut(
                animationSpec = tween(durationMillis = 120, easing = Motion.EaseOutQuint)
            )
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(drawerWellColor)
        ) {
            HorizontalDivider(thickness = 0.75.dp, color = hairlineColor)

            Crossfade(
                targetState = session,
                animationSpec = if (reduceMotion) snap() else tween(durationMillis = 180, easing = Motion.EaseOutQuint),
                label = "cloudDrawerSessionCrossfade"
            ) { currentSession ->
                if (currentSession == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .border(1.dp, Color(0xFFEDEDF0).copy(alpha = 0.08f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_google_logo),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(Dimens.spacing12))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cloud backup off",
                                    style = AppTypography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primaryInk
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Sync history, watchlist & settings across devices",
                                    style = AppTypography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        color = secondaryInk
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Dimens.spacing16))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .clip(CircleShape)
                                .background(if (isConnecting) Color.White.copy(alpha = 0.72f) else Color(0xFFF5F5F7))
                                .settingsPressable(
                                    enabled = !isConnecting,
                                    scaleDown = 0.985f,
                                    onClickLabel = "Continue with Google",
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
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = EuthopiarColors.TextDark,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_google_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Continue with Google",
                                        style = AppTypography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = EuthopiarColors.TextDark
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Private to your account · Local data stays on device",
                            style = AppTypography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                color = mutedInk
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    val rawEmail = currentSession.email ?: "Cloud sync active"
                    val displayedEmail = remember(rawEmail, emailMasked) {
                        if (emailMasked) maskEmailForPrivacy(rawEmail) else rawEmail
                    }
                    val dotColor = when (syncStatus) {
                        SyncStatus.SYNCING -> EuthopiarColors.Warning
                        SyncStatus.ERROR -> EuthopiarColors.Error
                        else -> Color(0xFF4CC38A)
                    }
                    val statusText = when (syncStatus) {
                        SyncStatus.SYNCING -> "Syncing..."
                        SyncStatus.ERROR -> "Sync failed — retry"
                        else -> formatRelativeTime(lastSyncTs)
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Account header band
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = Dimens.spacing16, end = 6.dp, top = Dimens.spacing12, bottom = Dimens.spacing12),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .border(1.dp, Color(0xFFEDEDF0).copy(alpha = 0.10f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!currentSession.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(currentSession.avatarUrl)
                                            .crossfade(!reduceMotion)
                                            .build(),
                                        contentDescription = currentSession.displayName ?: "Google avatar",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                    )
                                } else {
                                    val initial = (currentSession.displayName ?: currentSession.email ?: "G")
                                        .take(1).uppercase()
                                    Text(
                                        text = initial,
                                        style = AppTypography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            color = primaryInk
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(Dimens.spacing12))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = displayedEmail,
                                        style = AppTypography.bodyMedium.tabularNumbers().copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = primaryInk
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .graphicsLayer { alpha = pulseAlpha }
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = statusText,
                                        style = AppTypography.labelSmall.tabularNumbers().copy(
                                            fontSize = 11.5.sp,
                                            color = if (syncStatus == SyncStatus.ERROR) EuthopiarColors.DestructiveText else secondaryInk
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (syncStatus == SyncStatus.ERROR && !syncErrorMessage.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = syncErrorMessage.orEmpty(),
                                        style = AppTypography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            color = EuthopiarColors.DestructiveText.copy(alpha = 0.85f)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .settingsPressable(
                                        scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                                        onClickLabel = if (emailMasked) "Show email" else "Hide email",
                                        onClick = { emailMasked = !emailMasked }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (emailMasked) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (emailMasked) "Show email" else "Hide email",
                                    tint = secondaryInk,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(44.dp)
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
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, Color(0xFFEDEDF0).copy(alpha = 0.09f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = "Sync now",
                                        tint = primaryInk,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .graphicsLayer { rotationZ = syncRotation.value }
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor)

                        Text(
                            text = "Sync across devices",
                            style = AppTypography.labelSmall.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = mutedInk
                            ),
                            modifier = Modifier.padding(
                                start = Dimens.spacing16,
                                end = Dimens.spacing16,
                                top = Dimens.spacing12,
                                bottom = 4.dp
                            )
                        )

                        InlineSyncSwitchRow(
                            title = "Playback & progress",
                            subtitle = "Continue watching & history",
                            checked = syncPlayback,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlayback(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor, modifier = Modifier.padding(start = Dimens.spacing16))

                        InlineSyncSwitchRow(
                            title = "Watchlist",
                            subtitle = "Saved titles & status",
                            checked = syncWatchlist,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncWatchlist(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor, modifier = Modifier.padding(start = Dimens.spacing16))

                        InlineSyncSwitchRow(
                            title = "Playlists",
                            subtitle = "Custom collections",
                            checked = syncPlaylists,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncPlaylists(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor, modifier = Modifier.padding(start = Dimens.spacing16))

                        InlineSyncSwitchRow(
                            title = "Settings",
                            subtitle = "Theme, player & captions",
                            checked = syncSettings,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncSettings(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )
                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor, modifier = Modifier.padding(start = Dimens.spacing16))

                        InlineSyncSwitchRow(
                            title = "Plugins & addons",
                            subtitle = "Repos & stream scrapers",
                            checked = syncAddons,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    prefs.setSupabaseSyncAddons(checked)
                                    if (checked) syncManager.scheduleSync(300L)
                                }
                            }
                        )

                        HorizontalDivider(thickness = 0.75.dp, color = hairlineColor)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Dimens.minTouchTarget)
                                .settingsPressable(
                                    scaleDown = 0.985f,
                                    onClickLabel = "Disconnect Google account",
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showDisconnectDialog = true
                                    }
                                )
                                .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = EuthopiarColors.DestructiveText,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(Dimens.spacing12))
                            Text(
                                text = "Disconnect account",
                                style = AppTypography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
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

    if (showDisconnectDialog) {
        val email = session?.email ?: "this Google account"
        EuthopiarGlassDialog(
            title = "Google Cloud Account",
            message = "Signed in as $email.\n\nDisconnecting will stop cloud synchronization across devices. Your local watch history, watchlist, and playlists will remain safely on this device.",
            confirmText = "Disconnect",
            dismissText = "Keep connected",
            isDestructive = true,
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
private fun InlineSyncSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { next ->
                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                    onCheckedChange(next)
                }
            )
            .padding(horizontal = Dimens.spacing16, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppTypography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xFFEDEDF0)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = AppTypography.bodySmall.copy(
                    fontSize = 11.5.sp,
                    color = Color(0xFF8E8E98)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(Dimens.spacing12))
        com.euthopiar.ui.components.EuthopiarSwitch(
            checked = checked,
            onCheckedChange = null
        )
    }
}


