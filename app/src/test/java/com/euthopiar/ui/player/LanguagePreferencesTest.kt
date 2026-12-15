package com.euthopiar.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguagePreferencesTest {
    @Test fun normalizesCommonForms() {
        assertEquals("en", LanguagePreferences.normalize("eng"))
        assertEquals("fr", LanguagePreferences.normalize("fre"))
        assertEquals("pt", LanguagePreferences.normalize("pt-BR"))
        assertEquals("ja", LanguagePreferences.normalize("Japanese"))
        assertEquals(null, LanguagePreferences.normalize("und"))
    }

    @Test fun targetsSkipNonLanguageValues() {
        assertEquals(emptyList<String>(), LanguagePreferences.subtitleTargets("none", null))
        assertEquals(listOf("es", "en"), LanguagePreferences.subtitleTargets("es", "en"))
        assertEquals(listOf("ja"), LanguagePreferences.audioTargets("original", "default", "ja"))
    }

    @Test fun ranksPrimaryBeforeSecondary() {
        val t = listOf("es", "en")
        assertEquals(0, LanguagePreferences.rank("spa", t))
        assertEquals(1, LanguagePreferences.rank("en", t))
        assertFalse(LanguagePreferences.matches("de", t))
        assertTrue(LanguagePreferences.matches("eng", t))
    }
}
