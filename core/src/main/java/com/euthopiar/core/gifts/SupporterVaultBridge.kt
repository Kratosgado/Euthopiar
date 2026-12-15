package com.euthopiar.core.gifts

/**
 * Open-core seam for protected supporter asset resolution and official-build verification.
 *
 * Open-source / FOSS builds run cleanly with [FossSupporterVaultBridge] without needing
 * any official distribution signing checks or server asset endpoints. Official release builds
 * register a platform implementation via reflection at app startup.
 */
interface SupporterVaultBridge {
    val isOfficialBuild: Boolean

    suspend fun resolveProtectedAssetUrl(
        assetKey: String,
        accessToken: String,
    ): Result<String>

    fun verifyClientIntegrityHint(): Boolean

    fun clearVaultCache() {}
}

object FossSupporterVaultBridge : SupporterVaultBridge {
    override val isOfficialBuild: Boolean = false

    override suspend fun resolveProtectedAssetUrl(
        assetKey: String,
        accessToken: String,
    ): Result<String> = Result.failure(
        UnsupportedOperationException("Official build required for protected supporter assets.")
    )

    override fun verifyClientIntegrityHint(): Boolean = true
}

object SupporterVaultRegistry {
    @Volatile
    var bridge: SupporterVaultBridge = FossSupporterVaultBridge
}
