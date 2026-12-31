package com.euthopiar.core.introdb

import com.euthopiar.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

@Serializable
data class IntroDbSegment(
    @SerialName("start_sec") val startSec: Double? = null,
    @SerialName("end_sec") val endSec: Double? = null
) {
    val isUsable: Boolean
        get() = startSec != null && endSec != null && startSec >= 0.0 && endSec > startSec
}

/** Recap, intro and end-credit times of one episode; a segment nobody submitted is null. */
@Serializable
data class IntroDbSegments(
    val intro: IntroDbSegment? = null,
    val recap: IntroDbSegment? = null,
    val outro: IntroDbSegment? = null
)

/** Community skip times from introdb.app. Reading needs no account or key. */
class IntroDbClient(
    private val httpClient: OkHttpClient = DohDns.createOkHttpClient()
) {
    suspend fun getSegments(imdbId: String, season: Int, episode: Int): Result<IntroDbSegments> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://api.introdb.app/segments?imdb_id=$imdbId&season=$season&episode=$episode")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IOException("IntroDB HTTP ${response.code}"))
                    }
                    Result.success(parse(response.body?.string().orEmpty()))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val shared by lazy { IntroDbClient() }

        fun getInstance(): IntroDbClient = shared

        fun parse(body: String): IntroDbSegments {
            val parsed = json.decodeFromString<IntroDbSegments>(body)
            return IntroDbSegments(
                intro = parsed.intro?.takeIf { it.isUsable },
                recap = parsed.recap?.takeIf { it.isUsable },
                outro = parsed.outro?.takeIf { it.isUsable }
            )
        }
    }
}
