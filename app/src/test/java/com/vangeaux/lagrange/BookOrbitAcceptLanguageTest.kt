package com.treypage.tomeward

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class TomeWardAcceptLanguageTest {
    @Test
    fun `explicit languages follow the app language tag`() {
        assertEquals("zh-CN", tomeWardAcceptLanguage("zh-CN", Locale.US))
        assertEquals("en", tomeWardAcceptLanguage("en", Locale.CHINA))
        assertEquals("ru", tomeWardAcceptLanguage(AppLocale.RUSSIAN, Locale.US))
        assertEquals("en", tomeWardAcceptLanguage(AppLocale.ENGLISH, Locale("ru", "RU")))
    }

    @Test
    fun `Russian is registered as a selectable app language`() {
        val language = AppLocale.languageFor("ru")
        assertEquals("ru", language.tag)
        assertEquals("ru", language.localeOverride)
        assertEquals(R.string.language_russian, language.labelRes)
        assertEquals(1, AppLocale.choices.count { it == "ru" })
    }

    @Test
    fun `system Russian matches the supported Russian app locale`() {
        assertEquals("ru", tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale("ru")))
        assertEquals("ru", tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale("ru", "RU")))
    }

    @Test
    fun `system Simplified Chinese matches the supported Chinese app locale`() {
        assertEquals(
            "zh-CN",
            tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            "zh-CN",
            tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale("zh", "SG"))
        )
    }

    @Test
    fun `system Traditional Chinese falls back to English while the app has no Traditional UI`() {
        assertEquals(
            "en",
            tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.TRADITIONAL_CHINESE)
        )
        assertEquals("en", tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale("zh", "HK")))
    }

    @Test
    fun `unsupported system languages use the English app UI language`() {
        assertEquals("en", tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.FRANCE))
        assertEquals("en", tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.JAPAN))
    }

    @Test
    fun `future app languages become eligible without changing this mapping`() {
        val supported = listOf("en", "zh-CN", "de", "ja")
        assertEquals(
            "de",
            tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.GERMANY, supported)
        )
        assertEquals("ja", tomeWardAcceptLanguage("ja", Locale.US, supported))
        assertEquals("de", tomeWardAcceptLanguage("de-DE", Locale.US, supported))
    }

    @Test
    fun `traditional Chinese becomes eligible when the app adds a Traditional locale`() {
        val supported = listOf("en", "zh-CN", "zh-TW")
        assertEquals(
            "zh-TW",
            tomeWardAcceptLanguage(AppLocale.SYSTEM, Locale.TRADITIONAL_CHINESE, supported)
        )
    }
}
