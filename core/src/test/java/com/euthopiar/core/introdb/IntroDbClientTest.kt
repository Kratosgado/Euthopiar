package com.euthopiar.core.introdb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntroDbClientTest {
    @Test
    fun readsSegmentsAndIgnoresUnknownFields() {
        val parsed = IntroDbClient.parse(
            """{"imdb_id":"tt1","intro":{"start_sec":60,"end_sec":90.5,"confidence":1},"recap":null,
               "outro":{"start_sec":3431,"end_sec":3500},"no_recap":true}"""
        )
        assertEquals(90.5, parsed.intro?.endSec!!, 0.0)
        assertEquals(3431.0, parsed.outro?.startSec!!, 0.0)
        assertNull(parsed.recap)
    }

    @Test
    fun dropsEmptyOrBackwardsSegments() {
        val parsed = IntroDbClient.parse(
            """{"intro":{"start_sec":90,"end_sec":60},"recap":{"start_sec":5}}"""
        )
        assertNull(parsed.intro)
        assertNull(parsed.recap)
    }
}
