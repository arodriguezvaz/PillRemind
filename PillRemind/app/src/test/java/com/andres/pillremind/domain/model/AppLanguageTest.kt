package com.andres.pillremind.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun `fromLanguageTag returns SYSTEM for null or blank`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag("   "))
    }

    @Test
    fun `fromLanguageTag maps Spanish tags`() {
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLanguageTag("es"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLanguageTag("es-ES"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromLanguageTag("ES"))
    }

    @Test
    fun `fromLanguageTag maps English tags`() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTag("en"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTag("en-US"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTag("EN"))
    }

    @Test
    fun `fromLanguageTag falls back to SYSTEM for unsupported tags`() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag("fr"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag("gl-ES"))
    }
}
