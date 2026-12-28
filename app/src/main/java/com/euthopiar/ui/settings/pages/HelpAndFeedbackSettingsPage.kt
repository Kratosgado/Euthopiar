package com.euthopiar.ui.settings.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.euthopiar.core.telemetry.EcosystemLinks
import com.euthopiar.core.telemetry.FeedbackHubClient
import com.euthopiar.core.telemetry.FeedbackKind
import com.euthopiar.core.telemetry.FeedbackSubmitRequest
import com.euthopiar.core.telemetry.FeedbackSubmitResponse
import com.euthopiar.core.telemetry.TicketReplyItem
import com.euthopiar.core.telemetry.UserSupportTicket
import com.euthopiar.data.preferences.PreferencesRepository
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import com.euthopiar.data.telemetry.AppCrashReporter
import com.euthopiar.data.telemetry.AppDiagnosticsSnapshot
import com.euthopiar.data.telemetry.FeedbackInboxManager
import com.euthopiar.ui.components.IsolateSeparateWindowOverlayLocals
import com.euthopiar.ui.settings.components.SettingsScaffold
import com.euthopiar.ui.settings.components.SettingsV3Divider
import com.euthopiar.ui.settings.components.SettingsV3NavRow
import com.euthopiar.ui.settings.components.SettingsV3SectionLabel
import com.euthopiar.ui.settings.components.SettingsV3Slab
import com.euthopiar.ui.settings.components.SettingsV3ToggleRow
import com.euthopiar.ui.settings.components.SettingsV3Tokens
import com.euthopiar.ui.theme.dialogContentMorph
import com.euthopiar.ui.theme.AppFontFamily
import com.euthopiar.ui.theme.AppSmallFontFamily
import com.euthopiar.ui.theme.ApplyWindowBlurEffect
import com.euthopiar.ui.theme.DialogSizeClass
import com.euthopiar.ui.theme.Dimens
import com.euthopiar.ui.theme.EuthopiarColors
import com.euthopiar.ui.theme.EuthopiarDialogTokens
import com.euthopiar.ui.theme.LocalAmoledMode
import com.euthopiar.ui.theme.LocalGlassStyle
import com.euthopiar.ui.theme.LocalReduceMotion
import com.euthopiar.ui.theme.LocalUiBlurEnabled
import com.euthopiar.ui.theme.isLowEndHardware
import com.euthopiar.ui.theme.pressable
import com.euthopiar.ui.theme.tabularNumbers
import com.euthopiar.ui.walkthrough.WalkthroughCoordinator
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime

private val StatusAnsweredMint = EuthopiarColors.Success
private val StatusErrorRose = EuthopiarColors.DestructiveText
private val SupportDialogShape get() = EuthopiarDialogTokens.ShapeModal

/**
 * System Category V3 — Help & feedback.
 *
 * - Send feedback slab with clean chevron-only rows (Bug report, Feature request, Private ticket).
 * - My reports & tickets slab with quiet Refresh action and green unread indicator dot.
 * - Diagnostics & guide slab with Automatic crash reporting toggle and moved Replay setup walkthrough.
 * - Community slab with live Discord, Telegram, and GitHub links.
 * - Calm V3.1 restyled FeedbackComposerDialog & TicketConversationDialog keeping 100% of logic.
 */
@Composable
fun HelpAndFeedbackSettingsPage(
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onNavigateHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledMode.current
    val prefsRepo = remember(context) { PreferencesRepository.getInstance(context) }
    val syncManager = remember(context) { SupabaseSyncManager.getInstance(context) }
    val session by syncManager.sessionFlow.collectAsState()
    val crashReportingEnabled by prefsRepo.crashReportingEnabled.collectAsState(initial = true)

    var activeFormKind by remember { mutableStateOf<FeedbackKind?>(null) }
    var selectedTicket by remember { mutableStateOf<UserSupportTicket?>(null) }
    var tickets by remember { mutableStateOf<List<UserSupportTicket>>(emptyList()) }
    var isLoadingTickets by remember { mutableStateOf(false) }
    var ticketsError by remember { mutableStateOf<String?>(null) }
    var ecosystemLinks by remember { mutableStateOf(EcosystemLinks()) }
    var pendingCrashes by remember { mutableIntStateOf(AppCrashReporter.pendingCrashCount(context)) }
    val diagnostics = remember(context) { AppCrashReporter.collectDiagnostics(context) }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            onShowMessage("Could not open link")
        }
    }

    fun reloadTickets() {
        scope.launch {
            isLoadingTickets = true
            ticketsError = null
            val installToken = FeedbackInboxManager.getOrCreateInstallToken(context)
            val accessToken = if (session != null) {
                syncManager.giftClient.getValidAccessToken()
            } else null
            if (session != null && accessToken.isNullOrBlank()) {
                isLoadingTickets = false
                ticketsError = "Sign in again to refresh your reports"
                return@launch
            }
            if (!accessToken.isNullOrBlank()) {
                FeedbackInboxManager.claimAnonReportsIfNeeded(context, accessToken)
            }
            FeedbackHubClient.fetchMyTickets(accessToken, installToken)
                .onSuccess { list ->
                    tickets = list
                    FeedbackInboxManager.setUnreadCount(list.count { it.isUnread })
                    selectedTicket?.let { current ->
                        selectedTicket = list.firstOrNull { it.id == current.id } ?: current
                    }
                }
                .onFailure { err ->
                    if (session == null && (err.message?.contains("401") == true)) {
                        tickets = emptyList()
                    } else {
                        ticketsError = err.message ?: "Unable to load reports right now"
                    }
                }
            isLoadingTickets = false
        }
    }

    LaunchedEffect(Unit) {
        ecosystemLinks = FeedbackHubClient.fetchEcosystemLinks()
        pendingCrashes = AppCrashReporter.pendingCrashCount(context)
    }

    LaunchedEffect(session?.userId) {
        reloadTickets()
    }

    SettingsScaffold(
        title = "Help & feedback",
        onBack = onBack,
        modifier = modifier,
        overlay = {
            activeFormKind?.let { kind ->
                FeedbackComposerDialog(
                    kind = kind,
                    isSignedIn = session != null,
                    isAmoled = isAmoled,
                    diagnostics = diagnostics,
                    onDismiss = { activeFormKind = null },
                    onSubmit = { title, body, steps, contact ->
                        val installToken = FeedbackInboxManager.getOrCreateInstallToken(context)
                        val token = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        val req = FeedbackSubmitRequest(
                            kind = kind.wireName,
                            title = title,
                            body = body,
                            stepsToReproduce = steps.takeIf { it.isNotBlank() },
                            contactHandle = if (kind == FeedbackKind.TICKET) contact.takeIf { it.isNotBlank() } else null,
                            platform = "mobile",
                            appVersion = diagnostics.appVersion,
                            versionCode = diagnostics.versionCode,
                            deviceModel = diagnostics.deviceModel,
                            androidSdk = diagnostics.androidSdk,
                            activePlugins = diagnostics.activePlugins,
                            breadcrumbs = diagnostics.breadcrumbs,
                            installHash = diagnostics.installHash,
                        )
                        val result = FeedbackHubClient.submitFeedback(req, token, installToken)
                        result.onSuccess { resp ->
                            FeedbackInboxManager.recordSubmission(
                                context = context,
                                linkedToAccount = resp.linkedToAccount,
                            )
                            val toast = when (kind) {
                                FeedbackKind.BUG -> "Bug report sent (${resp.shortCode})"
                                FeedbackKind.FEATURE -> "Feature idea posted (${resp.shortCode})"
                                FeedbackKind.TICKET -> "Ticket opened (${resp.shortCode})"
                            }
                            onShowMessage(toast)
                            reloadTickets()
                        }
                        result
                    },
                )
            }

            selectedTicket?.let { ticket ->
                LaunchedEffect(ticket.id, ticket.lastAdminReplyAt, ticket.replies.size) {
                    if (ticket.isUnread) {
                        val readUpTo = listOfNotNull(
                            ticket.lastAdminReplyAt,
                            ticket.replies.lastOrNull()?.createdAt,
                        ).maxByOrNull { ts ->
                            runCatching { OffsetDateTime.parse(ts).toInstant().toEpochMilli() }
                                .getOrElse { runCatching { Instant.parse(ts).toEpochMilli() }.getOrDefault(0L) }
                        } ?: ticket.lastAdminReplyAt
                        val installToken = FeedbackInboxManager.getOrCreateInstallToken(context)
                        val accessToken = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        val ok = FeedbackHubClient.markTicketRead(ticket.id, readUpTo, accessToken, installToken).getOrDefault(false)
                        if (ok) {
                            val updatedList = tickets.map {
                                if (it.id == ticket.id) it.copy(isUnread = false, userLastReadAt = readUpTo ?: it.userLastReadAt) else it
                            }
                            tickets = updatedList
                            if (selectedTicket?.id == ticket.id) {
                                selectedTicket = updatedList.firstOrNull { it.id == ticket.id }
                            }
                            FeedbackInboxManager.setUnreadCount(updatedList.count { it.isUnread })
                        }
                    }
                }
                TicketConversationDialog(
                    ticket = ticket,
                    isAmoled = isAmoled,
                    onDismiss = { selectedTicket = null },
                    onSendReply = { message ->
                        val installToken = FeedbackInboxManager.getOrCreateInstallToken(context)
                        val token = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        if (session != null && token.isNullOrBlank()) {
                            return@TicketConversationDialog Result.failure(IllegalStateException("Please sign in again."))
                        }
                        val res = FeedbackHubClient.replyToTicketWithStatus(ticket.id, message, token, installToken)
                        res.onSuccess { submitted ->
                            val updated = ticket.copy(
                                status = submitted.status,
                                replies = if (ticket.replies.any { it.id == submitted.reply.id }) ticket.replies else ticket.replies + submitted.reply,
                            )
                            selectedTicket = updated
                            tickets = tickets.map { if (it.id == ticket.id) updated else it }
                        }
                        res.map { it.reply }
                    },
                    onChangeStatus = { nextStatus ->
                        val installToken = FeedbackInboxManager.getOrCreateInstallToken(context)
                        val token = if (session != null) syncManager.giftClient.getValidAccessToken() else null
                        if (session != null && token.isNullOrBlank()) {
                            return@TicketConversationDialog Result.failure(IllegalStateException("Please sign in again."))
                        }
                        val res = FeedbackHubClient.updateTicketStatus(ticket.id, nextStatus, token, installToken)
                        res.onSuccess { updatedStatus ->
                            val updated = ticket.copy(status = updatedStatus)
                            selectedTicket = updated
                            tickets = tickets.map { if (it.id == ticket.id) updated else it }
                        }
                        res
                    },
                )
            }
        },
    ) { _ ->
        // 1 · Send feedback
        SettingsV3SectionLabel(title = "Send feedback", topSpacing = 4.dp)
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = "Report a bug",
                onClick = { activeFormKind = FeedbackKind.BUG }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "Request a feature",
                onClick = { activeFormKind = FeedbackKind.FEATURE }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "Private support ticket",
                onClick = { activeFormKind = FeedbackKind.TICKET }
            )
        }

        // 2 · My reports & tickets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = SettingsV3Tokens.SectionTopGap, start = Dimens.spacing16, end = Dimens.spacing16, bottom = SettingsV3Tokens.SectionLabelGap),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My reports & tickets",
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = SettingsV3Tokens.TextSecondary
                ),
                modifier = Modifier.semantics { heading() }
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .pressable(
                        scaleDown = 0.94f,
                        enabled = !isLoadingTickets,
                        role = Role.Button,
                        onClick = { reloadTickets() }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isLoadingTickets) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        color = SettingsV3Tokens.TextSecondary,
                        strokeWidth = 1.5.dp
                    )
                } else {
                    Text(
                        text = "Refresh",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = SettingsV3Tokens.TextSecondary
                        )
                    )
                }
            }
        }

        SettingsV3Slab(isAmoled = isAmoled) {
            if (tickets.isEmpty()) {
                val emptyText = when {
                    isLoadingTickets -> "Checking for replies…"
                    ticketsError != null -> ticketsError.orEmpty()
                    session == null -> "Submissions from this phone appear here with replies"
                    else -> "No submissions linked to your account yet"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .padding(horizontal = Dimens.spacing16, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = emptyText,
                        style = TextStyle(
                            fontFamily = AppSmallFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            color = if (ticketsError != null) StatusErrorRose else SettingsV3Tokens.TextMuted
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                tickets.forEachIndexed { index, item ->
                    val statusLabel = feedbackStatusLabel(item.status)
                    val kindTag = when (item.kind.lowercase()) {
                        "bug" -> "Bug"
                        "feature" -> "Feature"
                        else -> "Ticket"
                    }
                    val subtitleParts = buildList {
                        add(item.shortCode)
                        add(kindTag)
                        add(statusLabel)
                        item.customTag?.takeIf { it.isNotBlank() }?.let(::add)
                        item.targetVersion?.takeIf { it.isNotBlank() }?.let(::add)
                        if (item.isUnread) {
                            add("New reply")
                        } else if (item.replies.isNotEmpty()) {
                            add("${item.replies.size} repl${if (item.replies.size == 1) "y" else "ies"}")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 58.dp)
                            .clickable(role = Role.Button, onClick = { selectedTicket = item })
                            .padding(horizontal = Dimens.spacing16, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (item.isUnread) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(StatusAnsweredMint)
                                    )
                                }
                                Text(
                                    text = item.title,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.5.sp,
                                        lineHeight = 19.sp,
                                        color = SettingsV3Tokens.TextPrimary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = subtitleParts.joinToString(" · "),
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = SettingsV3Tokens.TextMuted
                                ).tabularNumbers(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = SettingsV3Tokens.ChevronTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (index < tickets.lastIndex) {
                        SettingsV3Divider()
                    }
                }
            }
        }

        // 3 · Diagnostics & guide
        SettingsV3SectionLabel(title = "Diagnostics & guide")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3ToggleRow(
                title = "Automatic crash reporting",
                subtitle = if (pendingCrashes == 0) {
                    "Anonymous logs · Queue synced"
                } else {
                    "Anonymous logs · $pendingCrashes pending upload"
                },
                checked = crashReportingEnabled,
                onCheckedChange = { enabled ->
                    AppCrashReporter.setEnabledSync(context, enabled)
                    scope.launch {
                        prefsRepo.setCrashReportingEnabled(enabled)
                        if (enabled) {
                            AppCrashReporter.flushPendingAsync(context, initialDelayMs = 200L)
                        }
                    }
                }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "Replay setup walkthrough",
                onClick = {
                    onNavigateHome?.invoke() ?: onBack()
                    WalkthroughCoordinator.instance.start(isFreshInstall = false)
                }
            )
        }

        // 4 · Community
        SettingsV3SectionLabel(title = "Community")
        SettingsV3Slab(isAmoled = isAmoled) {
            SettingsV3NavRow(
                title = "Discord community",
                onClick = { openExternalUrl(ecosystemLinks.discord) }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "Telegram channel",
                onClick = { openExternalUrl(ecosystemLinks.telegram) }
            )
            SettingsV3Divider()
            SettingsV3NavRow(
                title = "GitHub issues",
                onClick = { openExternalUrl(ecosystemLinks.githubIssues) }
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing20))
    }
}

private fun feedbackStatusLabel(rawStatus: String): String = when (rawStatus.lowercase()) {
    "needs_info" -> "Needs info"
    "acknowledged" -> "Taken in"
    "in_progress" -> "In progress"
    "planned" -> "Planned"
    "answered" -> "Replied"
    "fixed" -> "Fixed"
    "resolved" -> "Resolved"
    "wont_fix" -> "Won't fix"
    "closed" -> "Closed"
    else -> "Open"
}

@Composable
private fun V3DialogPillButton(
    text: String,
    isPrimary: Boolean,
    isAmoled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    enabled: Boolean = true,
) {
    val bg = when {
        isPrimary && (enabled || isLoading) -> SettingsV3Tokens.ActiveWhite
        isPrimary -> SettingsV3Tokens.ActiveWhite.copy(alpha = 0.45f)
        else -> SettingsV3Tokens.ControlFill
    }
    val fg = if (isPrimary) SettingsV3Tokens.DarkInk else SettingsV3Tokens.TextPrimary

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (isPrimary) 0.dp else 0.75.dp,
                color = if (isPrimary) Color.Transparent else SettingsV3Tokens.HairlineStrong,
                shape = CircleShape
            )
            .pressable(
                scaleDown = 0.97f,
                enabled = enabled && !isLoading,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = fg,
                strokeWidth = 1.8.dp
            )
        } else {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = if (enabled) fg else fg.copy(alpha = 0.5f)
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeedbackComposerDialog(
    kind: FeedbackKind,
    isSignedIn: Boolean,
    isAmoled: Boolean,
    diagnostics: AppDiagnosticsSnapshot,
    onDismiss: () -> Unit,
    onSubmit: suspend (title: String, body: String, steps: String, contact: String) -> Result<FeedbackSubmitResponse>,
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var submittedCode by remember { mutableStateOf<String?>(null) }

    val heading = when (kind) {
        FeedbackKind.BUG -> "Report a bug"
        FeedbackKind.FEATURE -> "Request a feature"
        FeedbackKind.TICKET -> "Private support ticket"
    }
    val subtitle = when (kind) {
        FeedbackKind.BUG -> "Posts to bug tracker with device diagnostics"
        FeedbackKind.FEATURE -> "Posts publicly to Discord #feature-requests"
        FeedbackKind.TICKET -> "Visible only to you and Euthopiar admins"
    }
    val titlePlaceholder = when (kind) {
        FeedbackKind.BUG -> "Short summary"
        FeedbackKind.FEATURE -> "Feature idea"
        FeedbackKind.TICKET -> "How can we help?"
    }
    val bodyPlaceholder = when (kind) {
        FeedbackKind.BUG -> "What happened and what you expected"
        FeedbackKind.FEATURE -> "Why this would help and how it should work"
        FeedbackKind.TICKET -> "Share details privately"
    }

    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SettingsV3Tokens.canvas(isAmoled))
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .widthIn(max = 580.dp)
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16),
                ) {
                    if (submittedCode != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusAnsweredMint,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "Submitted · $submittedCode",
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SettingsV3Tokens.TextPrimary
                                    ).tabularNumbers(),
                                )
                            }
                            Text(
                                text = when (kind) {
                                    FeedbackKind.BUG -> "Your bug report and device diagnostics are logged for triage and synced to Discord."
                                    FeedbackKind.FEATURE -> "Your idea is live in Discord #feature-requests so the community can upvote it."
                                    FeedbackKind.TICKET -> if (isSignedIn) {
                                        "Your private ticket is with Euthopiar Support. Check My reports & tickets for replies."
                                    } else {
                                        "Your private ticket is with Euthopiar Support."
                                    }
                                },
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = SettingsV3Tokens.TextSecondary
                                ),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            V3DialogPillButton(
                                text = "Done",
                                isPrimary = true,
                                isAmoled = isAmoled,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = onDismiss
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = heading,
                                    style = TextStyle(
                                        fontFamily = AppFontFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SettingsV3Tokens.TextPrimary
                                    ),
                                )
                                Text(
                                    text = subtitle,
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 12.sp,
                                        color = SettingsV3Tokens.TextSecondary
                                    ),
                                )
                            }

                            V3InputField(
                                value = title,
                                onValueChange = { title = it.take(100); errorMsg = null },
                                placeholder = titlePlaceholder,
                                singleLine = true,
                                isAmoled = isAmoled,
                            )

                            V3InputField(
                                value = body,
                                onValueChange = { body = it.take(2000); errorMsg = null },
                                placeholder = bodyPlaceholder,
                                singleLine = false,
                                minLines = 3,
                                isAmoled = isAmoled,
                            )

                            if (kind == FeedbackKind.BUG) {
                                V3InputField(
                                    value = steps,
                                    onValueChange = { steps = it.take(1000) },
                                    placeholder = "Steps to reproduce (optional)",
                                    singleLine = false,
                                    minLines = 2,
                                    isAmoled = isAmoled,
                                )
                            }

                            if (kind == FeedbackKind.TICKET && !isSignedIn) {
                                V3InputField(
                                    value = contact,
                                    onValueChange = { contact = it.take(100) },
                                    placeholder = "Discord @handle or email (optional)",
                                    singleLine = true,
                                    isAmoled = isAmoled,
                                )
                            }

                            if (kind != FeedbackKind.FEATURE) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(SettingsV3Tokens.ControlShape)
                                        .background(SettingsV3Tokens.well(isAmoled))
                                        .border(0.75.dp, SettingsV3Tokens.Hairline, SettingsV3Tokens.ControlShape)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Shield,
                                            contentDescription = null,
                                            tint = SettingsV3Tokens.TextSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Attached automatically",
                                            style = TextStyle(
                                                fontFamily = AppFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 11.5.sp,
                                                color = SettingsV3Tokens.TextPrimary
                                            )
                                        )
                                    }
                                    Text(
                                        text = "${diagnostics.shortSummaryLabel()} · zero emails",
                                        style = TextStyle(
                                            fontFamily = AppSmallFontFamily,
                                            fontSize = 11.sp,
                                            color = SettingsV3Tokens.TextMuted
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Text(
                                    text = "Avoid emails, tokens, or receipts in public ideas.",
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.sp,
                                        color = SettingsV3Tokens.TextMuted
                                    )
                                )
                            }

                            if (!errorMsg.isNullOrBlank()) {
                                Text(
                                    text = errorMsg.orEmpty(),
                                    style = TextStyle(
                                        fontFamily = AppSmallFontFamily,
                                        fontSize = 11.5.sp,
                                        color = StatusErrorRose
                                    ),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                V3DialogPillButton(
                                    text = "Cancel",
                                    isPrimary = false,
                                    isAmoled = isAmoled,
                                    enabled = !isSubmitting,
                                    modifier = Modifier.weight(1f),
                                    onClick = onDismiss
                                )
                                V3DialogPillButton(
                                    text = when (kind) {
                                        FeedbackKind.BUG -> "Submit report"
                                        FeedbackKind.FEATURE -> "Post idea"
                                        FeedbackKind.TICKET -> "Open ticket"
                                    },
                                    isPrimary = true,
                                    isAmoled = isAmoled,
                                    isLoading = isSubmitting,
                                    enabled = !isSubmitting,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val t = title.trim()
                                        val b = body.trim()
                                        if (t.length < 3 || b.length < 5) {
                                            errorMsg = "Add a short title and a few words describing it."
                                            return@V3DialogPillButton
                                        }
                                        scope.launch {
                                            isSubmitting = true
                                            errorMsg = null
                                            onSubmit(t, b, steps.trim(), contact.trim())
                                                .onSuccess { resp -> submittedCode = resp.shortCode }
                                                .onFailure { err -> errorMsg = err.message ?: "Submission failed. Please try again." }
                                            isSubmitting = false
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TicketConversationDialog(
    ticket: UserSupportTicket,
    isAmoled: Boolean,
    onDismiss: () -> Unit,
    onSendReply: suspend (String) -> Result<TicketReplyItem>,
    onChangeStatus: suspend (String) -> Result<String>,
) {
    val scope = rememberCoroutineScope()
    var replyText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var isUpdatingStatus by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }

    val uiBlurEnabled = LocalUiBlurEnabled.current
    val reduceMotion = LocalReduceMotion.current
    val glassStyle = LocalGlassStyle.current
    val density = LocalDensity.current
    val context = LocalContext.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }

    Dialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IsolateSeparateWindowOverlayLocals {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SettingsV3Tokens.canvas(isAmoled))
                    .imePadding(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .widthIn(max = 580.dp)
                        .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing16),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = ticket.title,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SettingsV3Tokens.TextPrimary
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = buildList {
                                    add(ticket.shortCode)
                                    add(when (ticket.kind.lowercase()) {
                                        "bug" -> "Bug"
                                        "feature" -> "Feature"
                                        else -> "Ticket"
                                    })
                                    add(feedbackStatusLabel(ticket.status))
                                    ticket.customTag?.takeIf { it.isNotBlank() }?.let(::add)
                                    ticket.targetVersion?.takeIf { it.isNotBlank() }?.let(::add)
                                }.joinToString(" · "),
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.5.sp,
                                    color = SettingsV3Tokens.TextMuted
                                ).tabularNumbers(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(CircleShape)
                                .background(SettingsV3Tokens.ControlFill)
                                .border(0.75.dp, SettingsV3Tokens.HairlineStrong, CircleShape)
                                .pressable(scaleDown = 0.95f, role = Role.Button, onClick = onDismiss)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Close",
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = SettingsV3Tokens.TextPrimary
                                )
                            )
                        }
                    }

                    SettingsV3Divider(startIndent = 0.dp, endIndent = 0.dp)

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ConversationBubble(
                            sender = "You",
                            message = ticket.body,
                            isAdmin = false,
                        )
                        ticket.replies.forEach { reply ->
                            ConversationBubble(
                                sender = if (reply.senderRole == "admin") reply.senderLabel.ifBlank { "Euthopiar team" } else "You",
                                message = reply.message,
                                isAdmin = reply.senderRole == "admin",
                            )
                        }
                        if (ticket.replies.isEmpty()) {
                            Text(
                                text = "Waiting for a reply from Euthopiar support. You can add more details below.",
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 12.sp,
                                    color = SettingsV3Tokens.TextMuted
                                ),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }

                    val isClosedTicket = ticket.status.lowercase() == "closed" || ticket.status.lowercase() == "wont_fix"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val actionLabel = if (isClosedTicket) "Reopen ticket" else "Close ticket"
                        val nextTarget = if (isClosedTicket) "open" else "closed"
                        Box(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isClosedTicket) SettingsV3Tokens.ControlFill
                                    else StatusErrorRose.copy(alpha = 0.14f)
                                )
                                .border(
                                    0.75.dp,
                                    if (isClosedTicket) SettingsV3Tokens.HairlineStrong
                                    else StatusErrorRose.copy(alpha = 0.34f),
                                    CircleShape
                                )
                                .pressable(scaleDown = 0.96f, role = Role.Button) {
                                    if (isUpdatingStatus) return@pressable
                                    scope.launch {
                                        isUpdatingStatus = true
                                        sendError = null
                                        onChangeStatus(nextTarget).onFailure { err ->
                                            sendError = err.message ?: "Could not update ticket."
                                        }
                                        isUpdatingStatus = false
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isUpdatingStatus) "Updating…" else actionLabel,
                                style = TextStyle(
                                    fontFamily = AppFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (isClosedTicket) SettingsV3Tokens.TextPrimary else StatusErrorRose
                                )
                            )
                        }
                        if (ticket.status.lowercase() == "resolved" || ticket.status.lowercase() == "fixed") {
                            Text(
                                text = "Solved? Tap Close to archive",
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.sp,
                                    color = SettingsV3Tokens.TextMuted
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    if (!isClosedTicket) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                V3InputField(
                                    value = replyText,
                                    onValueChange = { replyText = it.take(1200); sendError = null },
                                    placeholder = "Write a reply…",
                                    singleLine = false,
                                    minLines = 1,
                                    isAmoled = isAmoled,
                                    shape = RoundedCornerShape(18.dp),
                                )
                            }
                            V3DialogPillButton(
                                text = "Send",
                                isPrimary = true,
                                isAmoled = isAmoled,
                                isLoading = isSending,
                                enabled = !isSending && replyText.trim().length >= 2,
                                modifier = Modifier.height(40.dp),
                                onClick = {
                                    val msg = replyText.trim()
                                    if (msg.length < 2) return@V3DialogPillButton
                                    scope.launch {
                                        isSending = true
                                        sendError = null
                                        onSendReply(msg)
                                            .onSuccess { replyText = "" }
                                            .onFailure { err -> sendError = err.message ?: "Could not send reply." }
                                        isSending = false
                                    }
                                }
                            )
                        }
                        if (!sendError.isNullOrBlank()) {
                            Text(
                                text = sendError.orEmpty(),
                                style = TextStyle(
                                    fontFamily = AppSmallFontFamily,
                                    fontSize = 11.5.sp,
                                    color = StatusErrorRose
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationBubble(
    sender: String,
    message: String,
    isAdmin: Boolean,
) {
    val bg = if (isAdmin) StatusAnsweredMint.copy(alpha = 0.09f) else Color(0xFF1B1B21)
    val borderColor = if (isAdmin) StatusAnsweredMint.copy(alpha = 0.28f) else SettingsV3Tokens.Hairline
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isAdmin) Arrangement.Start else Arrangement.End
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 264.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(0.75.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (isAdmin) {
                Text(
                    text = sender,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = StatusAnsweredMint
                    ),
                )
            }
            Text(
                text = message,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = SettingsV3Tokens.TextPrimary
                ),
            )
        }
    }
}

@Composable
private fun V3InputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
    isAmoled: Boolean,
    minLines: Int = 1,
    shape: RoundedCornerShape = SettingsV3Tokens.ControlShape,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(SettingsV3Tokens.well(isAmoled))
            .border(0.75.dp, SettingsV3Tokens.Hairline, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 13.sp,
                    color = SettingsV3Tokens.TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = if (singleLine) 1 else 6,
            textStyle = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = SettingsV3Tokens.TextPrimary
            ),
            cursorBrush = SolidColor(SettingsV3Tokens.ActiveWhite),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
