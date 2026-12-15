package com.euthopiar.core.sync

import com.euthopiar.core.debrid.DebridManager
import com.euthopiar.core.debrid.DebridProviderType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DebridManagerTest {

    @Test
    fun testDebridManagerValidationDisabled() = runBlocking {
        val manager = DebridManager.getInstance()
        val res = manager.verifyAccount(DebridProviderType.NONE, "")
        assertTrue(res.isFailure)
    }

    @Test
    fun testDebridEmptyKeyFailsSafely() = runBlocking {
        val manager = DebridManager.getInstance()
        val res = manager.verifyAccount(DebridProviderType.REAL_DEBRID, "")
        assertTrue(res.isFailure)
    }

    @Test
    fun testDebridResolveStreamBlankApiKeyReturnsFailure() = runBlocking {
        val manager = DebridManager.getInstance()
        val res = manager.resolveStream(
            providerType = DebridProviderType.REAL_DEBRID,
            apiKey = "",
            linkOrMagnet = "magnet:?xt=urn:btih:test",
            originalResolutionLabel = "4K UHD",
            originalQuality = "2160p"
        )
        assertTrue("Blank API key must return failure Result", res.isFailure)
    }
}
