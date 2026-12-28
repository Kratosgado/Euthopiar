package com.euthopiar.data.telemetry

import android.content.Context
import com.euthopiar.core.telemetry.FeedbackHubClient
import com.euthopiar.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight, strictly in-app-only reply tracker and device-token store for
 * Bug Reports, Feature Requests, and Support Tickets.
 *
 * Uses a dedicated CSPRNG 32-byte token stored in `euthopiar_support_secret`
 * (excluded from Android cloud backup & device transfer) — never reusing
 * `AppCrashReporter`'s public `anonymous_install_hash`.
 */
object FeedbackInboxManager {
    private const val PREFS_NAME = "euthopiar_support_secret"
    private const val KEY_DEVICE_TOKEN = "support_install_token_hex"
    private const val KEY_HAS_SUBMITTED = "has_submitted_feedback"
    private const val KEY_HAS_UNCLAIMED_ANON = "has_unclaimed_anon_reports"
    private const val KEY_LAST_CHECK_MS = "last_inbox_check_ms"
    private const val KEY_LAST_NOTIFIED_AT = "last_notified_admin_reply_at"

    // Kept at 6 hours to keep Supabase log ingestion near zero (manual open passes force = true).
    private const val MIN_POLL_INTERVAL_MS = 6L * 60L * 60L * 1000L
    private const val SIGNED_IN_COLD_DISCOVERY_MS = 48L * 60L * 60L * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkInFlight = AtomicBoolean(false)

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _pendingReplyAlert = MutableStateFlow<String?>(null)
    val pendingReplyAlert: StateFlow<String?> = _pendingReplyAlert.asStateFlow()

    fun consumePendingReplyAlert() {
        _pendingReplyAlert.value = null
    }

    fun getOrCreateInstallToken(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_TOKEN, null)
        if (!existing.isNullOrBlank() && existing.length == 64) {
            return existing
        }
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY_DEVICE_TOKEN, hex).apply()
        return hex
    }

    fun recordSubmission(context: Context, linkedToAccount: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_HAS_SUBMITTED, true)
            .apply {
                if (!linkedToAccount) putBoolean(KEY_HAS_UNCLAIMED_ANON, true)
            }
            .apply()
    }

    fun setUnreadCount(count: Int) {
        _unreadCount.value = count.coerceAtLeast(0)
    }

    fun hasUnclaimedAnonReports(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HAS_UNCLAIMED_ANON, false)
    }

    suspend fun claimAnonReportsIfNeeded(context: Context, accessToken: String?) {
        if (accessToken.isNullOrBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_UNCLAIMED_ANON, false)) return
        val token = getOrCreateInstallToken(context)
        FeedbackHubClient.claimDeviceReports(accessToken, token).onSuccess {
            prefs.edit().putBoolean(KEY_HAS_UNCLAIMED_ANON, false).apply()
        }
    }

    fun checkForRepliesAsync(context: Context, force: Boolean = false) {
        val appCtx = context.applicationContext
        if (!checkInFlight.compareAndSet(false, true)) return
        scope.launch {
            try {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val lastCheck = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
                val hasSubmitted = prefs.getBoolean(KEY_HAS_SUBMITTED, false)
                val syncManager = runCatching { SupabaseSyncManager.getInstance(appCtx) }.getOrNull()
                val isSignedIn = syncManager?.sessionFlow?.value != null

                if (!force) {
                    if (hasSubmitted && (now - lastCheck) < MIN_POLL_INTERVAL_MS) return@launch
                    if (!hasSubmitted) {
                        if (!isSignedIn || (now - lastCheck) < SIGNED_IN_COLD_DISCOVERY_MS) return@launch
                    }
                }

                val accessToken = if (isSignedIn) runCatching { syncManager?.giftClient?.getValidAccessToken() }.getOrNull() else null
                if (isSignedIn && accessToken.isNullOrBlank()) {
                    // Do not fall back to the anonymous bucket and wipe a signed-in user's unread dot.
                    return@launch
                }
                val installToken = getOrCreateInstallToken(appCtx)
                if (!accessToken.isNullOrBlank() && prefs.getBoolean(KEY_HAS_UNCLAIMED_ANON, false)) {
                    claimAnonReportsIfNeeded(appCtx, accessToken)
                }

                FeedbackHubClient.fetchMyTicketsSummary(accessToken, installToken)
                    .onSuccess { summary ->
                        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()
                        if (summary.hasItems && !hasSubmitted) {
                            prefs.edit().putBoolean(KEY_HAS_SUBMITTED, true).apply()
                        }
                        _unreadCount.value = summary.unreadCount
                        val latest = summary.latestAdminReplyAt
                        val lastNotified = prefs.getString(KEY_LAST_NOTIFIED_AT, null)
                        if (summary.unreadCount > 0 && !latest.isNullOrBlank() && latest != lastNotified) {
                            prefs.edit().putString(KEY_LAST_NOTIFIED_AT, latest).apply()
                            val alertMsg = if (summary.unreadCount == 1) {
                                "Euthopiar replied to your report"
                            } else {
                                "${summary.unreadCount} new support replies waiting"
                            }
                            _pendingReplyAlert.value = alertMsg
                            com.euthopiar.data.notifications.EuthopiarNotifications.notifyTicketReply(
                                context = appCtx,
                                message = alertMsg,
                                replyTimestamp = latest,
                            )
                        }
                    }
            } catch (_: Exception) {
                // Silent background poll — never spam user with network errors.
            } finally {
                checkInFlight.set(false)
            }
        }
    }
}
