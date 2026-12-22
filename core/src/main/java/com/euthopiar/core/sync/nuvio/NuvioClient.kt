package com.euthopiar.core.sync.nuvio

import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import kotlin.random.Random

/** A Nuvio backend (Supabase) endpoint: the official `api.nuvio.tv` or a self-hosted server. */
@Serializable
data class NuvioServer(val backendUrl: String, val publishableKey: String)

@Serializable
data class NuvioSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
    val userId: String,
    val email: String?
)

class NuvioApiException(val status: Int, message: String) : IOException(message) {
    /** True when a token refresh could help: 401s, expired JWTs, or the backend's "valid session required" 403. */
    val isUnauthorized: Boolean
        get() = status == 401 ||
            message.orEmpty().contains("jwt", ignoreCase = true) ||
            message.orEmpty().contains("valid session", ignoreCase = true)
}

// ----- Wire models (field names follow the Nuvio RPC contract) -----

@Serializable
data class NuvioProgress(
    @SerialName("content_id") val contentId: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("video_id") val videoId: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val position: Long = 0,
    val duration: Long = 0,
    @SerialName("last_watched") val lastWatched: Long = 0,
    @SerialName("progress_key") val progressKey: String = ""
)

@Serializable
data class NuvioWatched(
    @SerialName("content_id") val contentId: String,
    @SerialName("content_type") val contentType: String,
    val title: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    @SerialName("watched_at") val watchedAt: Long = 0
)

@Serializable
data class NuvioLibraryItem(
    @SerialName("content_id") val contentId: String,
    @SerialName("content_type") val contentType: String,
    val name: String = "",
    val poster: String? = null,
    @SerialName("poster_shape") val posterShape: String = "POSTER",
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    @SerialName("release_info") val releaseInfo: String? = null,
    @SerialName("imdb_rating") val imdbRating: Float? = null,
    val genres: List<String> = emptyList(),
    @SerialName("addon_base_url") val addonBaseUrl: String? = null,
    @SerialName("added_at") val addedAt: Long = 0
)

@Serializable
data class NuvioRemoteProfile(
    @SerialName("profile_index") val profileIndex: Int = 1,
    val name: String = ""
)

@Serializable
data class NuvioAddon(
    val url: String,
    val name: String = "",
    val enabled: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0
)

/** A change event from a `sync_pull_*_delta` RPC; [operation] is `upsert` or `delete`. */
data class NuvioDelta<T>(val eventId: Long, val operation: String, val item: T) {
    val isDelete: Boolean get() = operation.equals("delete", ignoreCase = true)
}

@Serializable
private data class ProgressDeltaRow(
    @SerialName("event_id") val eventId: Long,
    val operation: String,
    @SerialName("progress_key") val progressKey: String = "",
    @SerialName("content_id") val contentId: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("video_id") val videoId: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val position: Long = 0,
    val duration: Long = 0,
    @SerialName("last_watched") val lastWatched: Long = 0
)

@Serializable
private data class WatchedDeltaRow(
    @SerialName("event_id") val eventId: Long,
    val operation: String,
    @SerialName("content_id") val contentId: String = "",
    @SerialName("content_type") val contentType: String = "",
    val title: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    @SerialName("watched_at") val watchedAt: Long = 0
)

@Serializable
private data class LibraryDeltaRow(
    @SerialName("event_id") val eventId: Long,
    val operation: String,
    @SerialName("content_id") val contentId: String = "",
    @SerialName("content_type") val contentType: String = "",
    val name: String = "",
    val poster: String? = null,
    @SerialName("poster_shape") val posterShape: String = "POSTER",
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    @SerialName("release_info") val releaseInfo: String? = null,
    @SerialName("imdb_rating") val imdbRating: Float? = null,
    val genres: List<String> = emptyList(),
    @SerialName("addon_base_url") val addonBaseUrl: String? = null,
    @SerialName("added_at") val addedAt: Long = 0
)

/**
 * Minimal Supabase/PostgREST client for the Nuvio sync backend (`/auth/v1` + `/rest/v1/rpc`).
 * Every call is explicit about the server and access token so callers own session state.
 */
class NuvioClient(
    private val httpClient: OkHttpClient = DohDns.createOkHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // ----- discovery & auth -----

    /** Resolves `host`, `https://host` or a full URL through its `/.well-known/nuvio` document. */
    suspend fun discover(input: String): Result<NuvioServer> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = input.trim().trimEnd('/')
            require(trimmed.isNotEmpty()) { "Enter a server address" }
            val base = (if (trimmed.contains("://")) trimmed else "https://$trimmed").toHttpUrl()
            val request = Request.Builder().url(base.newBuilder().encodedPath("/.well-known/nuvio").build()).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw NuvioApiException(response.code, "Server returned HTTP ${response.code}")
                val doc = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                if (doc.str("service") != "nuvio") throw IOException("This is not a Nuvio server")
                val backend = doc.str("backend_url")?.trimEnd('/') ?: throw IOException("Server did not provide a backend URL")
                val key = doc.str("publishable_key") ?: throw IOException("Server did not provide a key")
                require(backend.startsWith("https://") || !isPublicHost(backend)) { "Public servers must use HTTPS" }
                NuvioServer(backend, key)
            }
        }
    }

    suspend fun signIn(server: NuvioServer, email: String, password: String): Result<NuvioSession> =
        tokenRequest(server, "password", buildJsonObject { put("email", email.trim()); put("password", password) })

    suspend fun refresh(server: NuvioServer, refreshToken: String): Result<NuvioSession> =
        tokenRequest(server, "refresh_token", buildJsonObject { put("refresh_token", refreshToken) })

    private suspend fun tokenRequest(server: NuvioServer, grant: String, body: JsonObject): Result<NuvioSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${server.backendUrl}/auth/v1/token".toHttpUrl().newBuilder().addQueryParameter("grant_type", grant).build()
                val request = Request.Builder().url(url)
                    .header("apikey", server.publishableKey)
                    .post(body.toString().toRequestBody(jsonMediaType)).build()
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw NuvioApiException(response.code, errorMessage(raw, "Sign-in failed (HTTP ${response.code})"))
                    val o = json.parseToJsonElement(raw).jsonObject
                    val user = o["user"] as? JsonObject
                    val expiresIn = (o["expires_in"] as? JsonPrimitive)?.longOrNull ?: 3600L
                    NuvioSession(
                        accessToken = o.str("access_token") ?: throw IOException("No access token returned"),
                        refreshToken = o.str("refresh_token") ?: throw IOException("No refresh token returned"),
                        expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                        userId = user?.str("id").orEmpty(),
                        email = user?.str("email")
                    )
                }
            }
        }

    // ----- watch progress -----

    suspend fun progressCursor(s: NuvioServer, t: String, profile: Int): Result<Long> =
        rpcLong(s, t, "sync_get_watch_progress_delta_cursor", profileParams(profile))

    suspend fun pullProgress(s: NuvioServer, t: String, profile: Int): Result<List<NuvioProgress>> =
        rpcList(s, t, "sync_pull_watch_progress", profileParams(profile), NuvioProgress.serializer())

    suspend fun pullProgressDelta(s: NuvioServer, t: String, profile: Int, since: Long, limit: Int = 900): Result<List<NuvioDelta<NuvioProgress>>> =
        rpcList(s, t, "sync_pull_watch_progress_delta", deltaParams(profile, since, limit), ProgressDeltaRow.serializer()).map { rows ->
            rows.map { r ->
                NuvioDelta(r.eventId, r.operation, NuvioProgress(r.contentId, r.contentType, r.videoId, r.season, r.episode, r.position, r.duration, r.lastWatched, r.progressKey))
            }
        }

    suspend fun pushProgress(s: NuvioServer, t: String, profile: Int, origin: String, entries: List<NuvioProgress>): Result<Unit> =
        mutate(s, t, "sync_push_watch_progress", profile, origin, "p_entries", entries, NuvioProgress.serializer())

    suspend fun deleteProgress(s: NuvioServer, t: String, profile: Int, origin: String, keys: List<String>): Result<Unit> =
        mutate(s, t, "sync_delete_watch_progress", profile, origin, "p_keys", keys, kotlinx.serialization.serializer<String>())

    // ----- watched items -----

    suspend fun watchedCursor(s: NuvioServer, t: String, profile: Int): Result<Long> =
        rpcLong(s, t, "sync_get_watched_items_delta_cursor", profileParams(profile))

    suspend fun pullWatched(s: NuvioServer, t: String, profile: Int, pageSize: Int = 1000): Result<List<NuvioWatched>> = runCatching {
        val out = mutableListOf<NuvioWatched>()
        var page = 1
        while (true) {
            val params = buildJsonObject { put("p_profile_id", profile); put("p_page", page); put("p_page_size", pageSize) }
            val rows = rpcList(s, t, "sync_pull_watched_items", params, NuvioWatched.serializer()).getOrThrow()
            out += rows
            if (rows.size < pageSize) break
            page++
        }
        out
    }

    suspend fun pullWatchedDelta(s: NuvioServer, t: String, profile: Int, since: Long, limit: Int = 900): Result<List<NuvioDelta<NuvioWatched>>> =
        rpcList(s, t, "sync_pull_watched_items_delta", deltaParams(profile, since, limit), WatchedDeltaRow.serializer()).map { rows ->
            rows.map { r -> NuvioDelta(r.eventId, r.operation, NuvioWatched(r.contentId, r.contentType, r.title, r.season, r.episode, r.watchedAt)) }
        }

    suspend fun pushWatched(s: NuvioServer, t: String, profile: Int, origin: String, items: List<NuvioWatched>): Result<Unit> =
        mutate(s, t, "sync_push_watched_items", profile, origin, "p_items", items, NuvioWatched.serializer())

    suspend fun deleteWatched(s: NuvioServer, t: String, profile: Int, origin: String, keys: List<NuvioWatchedKey>): Result<Unit> =
        mutate(s, t, "sync_delete_watched_items", profile, origin, "p_keys", keys, NuvioWatchedKey.serializer())

    // ----- library -----

    suspend fun libraryCursor(s: NuvioServer, t: String, profile: Int): Result<Long> =
        rpcLong(s, t, "sync_get_library_delta_cursor", profileParams(profile))

    suspend fun pullLibrary(s: NuvioServer, t: String, profile: Int, pageSize: Int = 500): Result<List<NuvioLibraryItem>> = runCatching {
        val out = mutableListOf<NuvioLibraryItem>()
        var offset = 0
        while (true) {
            val params = buildJsonObject { put("p_profile_id", profile); put("p_limit", pageSize); put("p_offset", offset) }
            val rows = rpcList(s, t, "sync_pull_library", params, NuvioLibraryItem.serializer()).getOrThrow()
            out += rows
            if (rows.size < pageSize) break
            offset += pageSize
        }
        out
    }

    suspend fun pullLibraryDelta(s: NuvioServer, t: String, profile: Int, since: Long, limit: Int = 900): Result<List<NuvioDelta<NuvioLibraryItem>>> =
        rpcList(s, t, "sync_pull_library_delta", deltaParams(profile, since, limit), LibraryDeltaRow.serializer()).map { rows ->
            rows.map { r ->
                NuvioDelta(
                    r.eventId, r.operation,
                    NuvioLibraryItem(r.contentId, r.contentType, r.name, r.poster, r.posterShape, r.background, r.logo, r.description, r.releaseInfo, r.imdbRating, r.genres, r.addonBaseUrl, r.addedAt)
                )
            }
        }

    suspend fun pushLibrary(s: NuvioServer, t: String, profile: Int, origin: String, items: List<NuvioLibraryItem>): Result<Unit> =
        mutate(s, t, "sync_push_library_items", profile, origin, "p_items", items, NuvioLibraryItem.serializer())

    suspend fun deleteLibrary(s: NuvioServer, t: String, profile: Int, origin: String, keys: List<NuvioLibraryKey>): Result<Unit> =
        mutate(s, t, "sync_delete_library_items", profile, origin, "p_keys", keys, NuvioLibraryKey.serializer())

    // ----- profiles -----

    suspend fun pullProfiles(s: NuvioServer, t: String): Result<List<NuvioRemoteProfile>> =
        rpcList(s, t, "sync_pull_profiles", buildJsonObject { }, NuvioRemoteProfile.serializer())
            .map { list -> list.sortedBy { it.profileIndex } }

    // ----- addons -----

    suspend fun pullAddons(s: NuvioServer, t: String, profile: Int): Result<List<NuvioAddon>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${s.backendUrl}/rest/v1/addons".toHttpUrl().newBuilder()
                .addQueryParameter("profile_id", "eq.$profile")
                .addQueryParameter("order", "sort_order.asc")
                .addQueryParameter("select", "url,name,enabled,sort_order")
                .build()
            val request = Request.Builder().url(url).header("apikey", s.publishableKey)
                .header("Authorization", "Bearer $t").get().build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw NuvioApiException(response.code, errorMessage(raw, "HTTP ${response.code}"))
                json.decodeFromString(ListSerializer(NuvioAddon.serializer()), raw)
            }
        }
    }

    suspend fun pushAddons(s: NuvioServer, t: String, profile: Int, origin: String, addons: List<NuvioAddon>): Result<Unit> =
        mutate(s, t, "sync_push_addons", profile, origin, "p_addons", addons, NuvioAddon.serializer())

    // ----- plumbing -----

    private fun profileParams(profile: Int) = buildJsonObject { put("p_profile_id", profile) }

    private fun deltaParams(profile: Int, since: Long, limit: Int) = buildJsonObject {
        put("p_profile_id", profile); put("p_since_event_id", since); put("p_limit", limit)
    }

    private suspend fun <T> mutate(
        s: NuvioServer, t: String, fn: String, profile: Int, origin: String,
        field: String, items: List<T>, serializer: kotlinx.serialization.KSerializer<T>
    ): Result<Unit> {
        if (items.isEmpty()) return Result.success(Unit)
        return runCatching {
            for (batch in items.chunked(500)) {
                val params = buildJsonObject {
                    put("p_profile_id", profile)
                    put(field, json.encodeToJsonElement(ListSerializer(serializer), batch))
                    put("p_origin_client_id", origin)
                }
                rpc(s, t, fn, params).getOrThrow()
            }
        }
    }

    private suspend fun <T> rpcList(
        s: NuvioServer, t: String, fn: String, params: JsonObject, serializer: kotlinx.serialization.KSerializer<T>
    ): Result<List<T>> = rpc(s, t, fn, params).mapCatching { element ->
        if (element is JsonPrimitive) emptyList() else json.decodeFromJsonElement(ListSerializer(serializer), element)
    }

    private suspend fun rpcLong(s: NuvioServer, t: String, fn: String, params: JsonObject): Result<Long> =
        rpc(s, t, fn, params).mapCatching { (it as? JsonPrimitive)?.longOrNull ?: 0L }

    private suspend fun rpc(s: NuvioServer, t: String, fn: String, params: JsonObject): Result<JsonElement> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url("${s.backendUrl}/rest/v1/rpc/$fn")
                    .header("apikey", s.publishableKey)
                    .header("Authorization", "Bearer $t")
                    .post(params.toString().toRequestBody(jsonMediaType)).build()
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) throw NuvioApiException(response.code, errorMessage(raw, "HTTP ${response.code}"))
                    if (raw.isBlank()) JsonPrimitive(null as String?) else json.parseToJsonElement(raw)
                }
            }
        }

    private fun errorMessage(raw: String, fallback: String): String = runCatching {
        val o = json.parseToJsonElement(raw).jsonObject
        o.str("error_description") ?: o.str("msg") ?: o.str("message") ?: o.str("error")
    }.getOrNull() ?: fallback

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun isPublicHost(url: String): Boolean {
        val host = runCatching { url.toHttpUrl().host.lowercase() }.getOrNull() ?: return true
        if (host == "localhost" || host.endsWith(".local") || host == "::1") return false
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.")) return false
        val parts = host.split('.')
        if (parts.size == 4) {
            val a = parts[0].toIntOrNull(); val b = parts[1].toIntOrNull()
            if (a == 172 && b != null && b in 16..31) return false
            if (a == 169 && b == 254) return false
        }
        return true
    }

    companion object {
        private val shared by lazy { NuvioClient() }
        fun getInstance(): NuvioClient = shared

        /** A stable per-install id so the server can avoid echoing our own writes back to us. */
        fun generateOriginClientId(): String {
            val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            return "euthopiar-" + buildString { repeat(32) { append(alphabet[Random.nextInt(alphabet.length)]) } }
        }
    }
}

@Serializable
data class NuvioWatchedKey(
    @SerialName("content_id") val contentId: String,
    val season: Int? = null,
    val episode: Int? = null
)

@Serializable
data class NuvioLibraryKey(
    @SerialName("content_id") val contentId: String,
    @SerialName("content_type") val contentType: String
)
