package com.euthopiar.core.telemetry

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

enum class FeedbackKind(val wireName: String) {
    BUG("bug"),
    FEATURE("feature"),
    TICKET("ticket"),
}

@Serializable
data class FeedbackSubmitRequest(
    val kind: String,
    val title: String,
    val body: String,
    @SerialName("steps_to_reproduce") val stepsToReproduce: String? = null,
    @SerialName("contact_handle") val contactHandle: String? = null,
    val platform: String = "mobile",
    @SerialName("app_version") val appVersion: String = "",
    @SerialName("version_code") val versionCode: Int? = null,
    @SerialName("device_model") val deviceModel: String = "",
    @SerialName("android_sdk") val androidSdk: Int? = null,
    @SerialName("active_plugins") val activePlugins: List<String> = emptyList(),
    val breadcrumbs: List<String> = emptyList(),
    @SerialName("install_hash") val installHash: String = "",
)

@Serializable
data class FeedbackSubmitResponse(
    val ok: Boolean = false,
    val id: String = "",
    @SerialName("short_code") val shortCode: String = "",
    val kind: String = "",
    val status: String = "open",
    @SerialName("linked_to_account") val linkedToAccount: Boolean = false,
    @SerialName("linked_to_device") val linkedToDevice: Boolean = false,
    val error: String? = null,
)

@Serializable
data class TicketReplyItem(
    val id: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("sender_role") val senderRole: String = "admin",
    @SerialName("sender_label") val senderLabel: String = "Euthopiar Support",
    val message: String = "",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class UserSupportTicket(
    val id: String = "",
    @SerialName("short_code") val shortCode: String = "",
    val kind: String = "ticket",
    val status: String = "open",
    val title: String = "",
    val body: String = "",
    @SerialName("custom_tag") val customTag: String? = null,
    @SerialName("target_version") val targetVersion: String? = null,
    @SerialName("app_version") val appVersion: String = "",
    @SerialName("last_admin_reply_at") val lastAdminReplyAt: String? = null,
    @SerialName("user_last_read_at") val userLastReadAt: String? = null,
    @SerialName("is_unread") val isUnread: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val replies: List<TicketReplyItem> = emptyList(),
)

data class FeedbackInboxSummary(
    val hasItems: Boolean = false,
    val unreadCount: Int = 0,
    val latestAdminReplyAt: String? = null,
)

data class TicketReplySubmissionResult(
    val reply: TicketReplyItem,
    val status: String,
)

@Serializable
private data class MyTicketsEnvelope(
    val ok: Boolean = false,
    @SerialName("has_items") val hasItems: Boolean = false,
    @SerialName("unread_count") val unreadCount: Int = 0,
    @SerialName("latest_admin_reply_at") val latestAdminReplyAt: String? = null,
    val items: List<UserSupportTicket> = emptyList(),
    val error: String? = null,
)

@Serializable
private data class TicketReplyRequest(val message: String)

@Serializable
private data class TicketReplyEnvelope(
    val ok: Boolean = false,
    val status: String? = null,
    val reply: TicketReplyItem? = null,
    val error: String? = null,
)

@Serializable
private data class MarkReadRequest(@SerialName("read_up_to") val readUpTo: String? = null)

@Serializable
private data class ClaimReportsEnvelope(
    val ok: Boolean = false,
    @SerialName("claimed_count") val claimedCount: Int = 0,
    val error: String? = null,
)

@Serializable
private data class EcosystemConfigEnvelope(
    val links: EcosystemLinksNode? = null,
    val community: EcosystemCommunityNode? = null,
)

@Serializable
private data class EcosystemLinksNode(
    val discord: String? = null,
    val telegram: String? = null,
    val x: String? = null,
    val website: String? = null,
    @SerialName("github_profile") val githubProfile: String? = null,
)

@Serializable
private data class EcosystemCommunityNode(
    val discord: String? = null,
    val telegram: String? = null,
    @SerialName("bug_report_url") val bugReportUrl: String? = null,
    @SerialName("feature_request_url") val featureRequestUrl: String? = null,
)

data class EcosystemLinks(
    val discord: String = DEFAULT_DISCORD_URL,
    val telegram: String = DEFAULT_TELEGRAM_URL,
    val githubIssues: String = DEFAULT_GITHUB_ISSUES_URL,
    val website: String = DEFAULT_WEBSITE_URL,
) {
    companion object {
        const val DEFAULT_DISCORD_URL = "https://discord.gg/dMVVvQ9BbJ"
        const val DEFAULT_TELEGRAM_URL = "https://t.me/Euthopiar"
        const val DEFAULT_GITHUB_ISSUES_URL = "https://github.com/TheARCreactorGUY/Euthopiar/issues/new/choose"
        const val DEFAULT_WEBSITE_URL = "https://thearcreactorguy.github.io/Euthopiar"
    }
}

/**
 * HTTP client for Euthopiar's Cloudflare Worker telemetry, feedback, 2-way tickets, and ecosystem config.
 */
object FeedbackHubClient {
    const val WORKER_BASE_URL = "https://euthopiar-gifts.sehgalvansh716.workers.dev"
    private const val LINKS_CACHE_TTL_MS = 30L * 60L * 1000L
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedLinks: EcosystemLinks? = null

    @Volatile
    private var cachedLinksAtMs: Long = 0L

    suspend fun uploadCrash(report: PendingCrashReport): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(report)
            val request = Request.Builder()
                .url("$WORKER_BASE_URL/telemetry/crash")
                .header("User-Agent", "Euthopiar-Android/${report.appVersion.ifBlank { "1.0" }}")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(request).execute().use { resp ->
                resp.isSuccessful || resp.code == 400 || resp.code == 413
            }
        }.getOrDefault(false)
    }

    suspend fun submitFeedback(
        requestPayload: FeedbackSubmitRequest,
        accessToken: String? = null,
        installToken: String? = null,
    ): Result<FeedbackSubmitResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val bodyStr = json.encodeToString(requestPayload)
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/submit")
                .header("User-Agent", "Euthopiar-Android/${requestPayload.appVersion.ifBlank { "1.0" }}")
                .post(bodyStr.toRequestBody(JSON_MEDIA))
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<FeedbackSubmitResponse>(raw) }.getOrNull()
                if (!resp.isSuccessful || parsed == null || !parsed.ok) {
                    val msg = parsed?.error ?: "Could not submit right now (HTTP ${resp.code}). Please try again."
                    error(msg)
                }
                parsed
            }
        }
    }

    suspend fun fetchMyTickets(
        accessToken: String?,
        installToken: String? = null,
    ): Result<List<UserSupportTicket>> = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/my-tickets")
                .header("User-Agent", "Euthopiar-Android")
                .get()
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<MyTicketsEnvelope>(raw) }.getOrNull()
                if (!resp.isSuccessful || parsed == null || !parsed.ok) {
                    error(parsed?.error ?: "Could not load your reports (HTTP ${resp.code}).")
                }
                parsed.items
            }
        }
    }

    suspend fun fetchMyTicketsSummary(
        accessToken: String?,
        installToken: String? = null,
    ): Result<FeedbackInboxSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/my-tickets?summary=1")
                .header("User-Agent", "Euthopiar-Android")
                .get()
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<MyTicketsEnvelope>(raw) }.getOrNull()
                if (!resp.isSuccessful || parsed == null || !parsed.ok) {
                    error(parsed?.error ?: "Could not check replies (HTTP ${resp.code}).")
                }
                FeedbackInboxSummary(
                    hasItems = parsed.hasItems,
                    unreadCount = parsed.unreadCount,
                    latestAdminReplyAt = parsed.latestAdminReplyAt,
                )
            }
        }
    }

    suspend fun replyToTicket(
        ticketId: String,
        message: String,
        accessToken: String?,
        installToken: String? = null,
    ): Result<TicketReplyItem> = replyToTicketWithStatus(ticketId, message, accessToken, installToken).map { it.reply }

    suspend fun replyToTicketWithStatus(
        ticketId: String,
        message: String,
        accessToken: String?,
        installToken: String? = null,
    ): Result<TicketReplySubmissionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(TicketReplyRequest(message = message.trim()))
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/my-tickets/$ticketId/reply")
                .header("User-Agent", "Euthopiar-Android")
                .post(payload.toRequestBody(JSON_MEDIA))
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<TicketReplyEnvelope>(raw) }.getOrNull()
                if (!resp.isSuccessful || parsed == null || !parsed.ok || parsed.reply == null) {
                    error(parsed?.error ?: "Failed to send reply (HTTP ${resp.code}).")
                }
                TicketReplySubmissionResult(
                    reply = parsed.reply,
                    status = parsed.status ?: "open",
                )
            }
        }
    }

    suspend fun markTicketRead(
        ticketId: String,
        readUpToIso: String?,
        accessToken: String?,
        installToken: String? = null,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(MarkReadRequest(readUpTo = readUpToIso))
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/my-tickets/$ticketId/read")
                .header("User-Agent", "Euthopiar-Android")
                .post(payload.toRequestBody(JSON_MEDIA))
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                resp.isSuccessful
            }
        }
    }

    suspend fun updateTicketStatus(
        ticketId: String,
        status: String,
        accessToken: String?,
        installToken: String? = null,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = """{"status":"${status.trim().lowercase()}"}"""
            val builder = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/my-tickets/$ticketId/status")
                .header("User-Agent", "Euthopiar-Android")
                .post(payload.toRequestBody(JSON_MEDIA))
            if (!accessToken.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $accessToken")
            }
            if (!installToken.isNullOrBlank()) {
                builder.header("X-Install-Token", installToken)
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Could not update status (${resp.code})")
                }
                status.trim().lowercase()
            }
        }
    }

    suspend fun claimDeviceReports(
        accessToken: String,
        installToken: String,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$WORKER_BASE_URL/feedback/claim-device-reports")
                .header("User-Agent", "Euthopiar-Android")
                .header("Authorization", "Bearer $accessToken")
                .header("X-Install-Token", installToken)
                .post("{}".toRequestBody(JSON_MEDIA))
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val parsed = runCatching { json.decodeFromString<ClaimReportsEnvelope>(raw) }.getOrNull()
                if (!resp.isSuccessful || parsed == null || !parsed.ok) {
                    error(parsed?.error ?: "Could not link reports (HTTP ${resp.code}).")
                }
                parsed.claimedCount
            }
        }
    }

    suspend fun fetchEcosystemLinks(forceRefresh: Boolean = false): EcosystemLinks {
        val now = System.currentTimeMillis()
        val existing = cachedLinks
        if (!forceRefresh && existing != null && (now - cachedLinksAtMs) in 0 until LINKS_CACHE_TTL_MS) {
            return existing
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("$WORKER_BASE_URL/ecosystem/config")
                    .header("User-Agent", "Euthopiar-Android")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext existing ?: EcosystemLinks()
                    val raw = resp.body?.string().orEmpty()
                    val parsed = json.decodeFromString<EcosystemConfigEnvelope>(raw)
                    val resolved = EcosystemLinks(
                        discord = safeHttps(parsed.community?.discord ?: parsed.links?.discord, EcosystemLinks.DEFAULT_DISCORD_URL),
                        telegram = safeHttps(parsed.community?.telegram ?: parsed.links?.telegram, EcosystemLinks.DEFAULT_TELEGRAM_URL),
                        githubIssues = safeHttps(parsed.community?.bugReportUrl, EcosystemLinks.DEFAULT_GITHUB_ISSUES_URL),
                        website = safeHttps(parsed.links?.website, EcosystemLinks.DEFAULT_WEBSITE_URL),
                    )
                    cachedLinks = resolved
                    cachedLinksAtMs = System.currentTimeMillis()
                    resolved
                }
            }.getOrElse { existing ?: EcosystemLinks() }
        }
    }

    private fun safeHttps(candidate: String?, fallback: String): String {
        val trimmed = candidate?.trim().orEmpty()
        return if (trimmed.startsWith("https://")) trimmed else fallback
    }
}
