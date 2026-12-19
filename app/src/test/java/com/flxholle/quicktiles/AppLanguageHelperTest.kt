package com.flxholle.quicktiles

import com.flxholle.quicktiles.utils.AppLanguageHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageHelperTest {

    @Test
    fun chineseVariantsResolveToSimplifiedChinese() {
        val variants = listOf(
            "zh", "zh-CN", "zh-SG", "zh-Hans", "zh-Hans-CN",
            "zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW"
        )
        for (tag in variants) {
            assertEquals(
                "Expected Simplified Chinese for $tag",
                Locale.SIMPLIFIED_CHINESE,
                AppLanguageHelper.resolveTargetLocale(Locale.forLanguageTag(tag))
            )
        }
    }

    @Test
    fun englishAndNonChineseResolveToEnglish() {
        val variants = listOf("en", "en-US", "en-GB", "ja-JP", "ko-KR", "de-DE", "tr-TR", "fr-FR", "und")
        for (tag in variants) {
            assertEquals(
                "Expected English for $tag",
                Locale.ENGLISH,
                AppLanguageHelper.resolveTargetLocale(Locale.forLanguageTag(tag))
            )
        }
    }

    @Test
    fun primaryLocaleOnlyIgnoresSecondaryChineseFallback() {
        assertEquals(
            Locale.ENGLISH,
            AppLanguageHelper.resolveTargetLocale(
                listOf(Locale.forLanguageTag("en-US"), Locale.forLanguageTag("zh-CN"))
            )
        )
        assertEquals(
            Locale.ENGLISH,
            AppLanguageHelper.resolveTargetLocale(
                listOf(Locale.forLanguageTag("ja-JP"), Locale.forLanguageTag("zh-TW"))
            )
        )
        assertEquals(
            Locale.SIMPLIFIED_CHINESE,
            AppLanguageHelper.resolveTargetLocale(
                listOf(Locale.forLanguageTag("zh-TW"), Locale.forLanguageTag("en-US"))
            )
        )
    }

    @Test
    fun emptyOrNullFallsBackToEnglish() {
        assertEquals(Locale.ENGLISH, AppLanguageHelper.resolveTargetLocale(emptyList()))
        assertEquals(Locale.ENGLISH, AppLanguageHelper.resolveTargetLocale(null as List<Locale>?))
        assertEquals(Locale.ENGLISH, AppLanguageHelper.resolveTargetLocale(null as Locale?))
    }
}
