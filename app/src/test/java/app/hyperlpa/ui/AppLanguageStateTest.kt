package app.hyperlpa.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageStateTest {
    private val options = listOf(
        AppLanguageOption(Locale.forLanguageTag("en"), "English"),
        AppLanguageOption(Locale.forLanguageTag("ko"), "한국어"),
        AppLanguageOption(Locale.forLanguageTag("zh-CN"), "中文 (中国)"),
    )

    @Test
    fun nullLocaleResolvesToSystemDefault() {
        assertEquals(-1, resolveSelectedLanguageIndex(options, null))
    }

    @Test
    fun exactLocaleMatchTakesPrecedence() {
        assertEquals(1, resolveSelectedLanguageIndex(options, Locale.forLanguageTag("ko")))
    }

    @Test
    fun fallsBackToLanguageAndScriptMatcher() {
        val index = resolveSelectedLanguageIndex(
            options = options,
            currentLocale = Locale.forLanguageTag("zh-Hans-SG"),
            matchesLanguageAndScript = { candidate, option ->
                candidate.language == option.language && option.country == "CN"
            },
        )
        assertEquals(2, index)
    }

    @Test
    fun unmatchedLocaleReturnsMinusOne() {
        val index = resolveSelectedLanguageIndex(
            options = options,
            currentLocale = Locale.forLanguageTag("fr"),
            matchesLanguageAndScript = { _, _ -> false },
        )
        assertEquals(-1, index)
    }

    @Test
    fun ordersSupportedLocalesDeterministicallyFromHashSetOrder() {
        val hashSetOrder = listOf("zh-Hans", "de", "zh-Hant", "ko", "pt-BR", "ja", "en", "fr", "es")
            .map(Locale::forLanguageTag)

        val orderedTags = buildAppLanguageOptions(hashSetOrder).map { it.locale.toLanguageTag() }

        assertEquals(
            listOf("en", "de", "es", "fr", "pt-BR", "zh-Hans", "zh-Hant", "ja", "ko"),
            orderedTags,
        )
    }

    @Test
    fun languageOrderIsIndependentOfSystemDefaultLocale() {
        val input = listOf("ko", "pt-BR", "zh-Hant", "fr", "en", "ja", "de", "zh-Hans", "es")
            .map(Locale::forLanguageTag)
        val expected = listOf("en", "de", "es", "fr", "pt-BR", "zh-Hans", "zh-Hant", "ja", "ko")
        val originalDefault = Locale.getDefault()
        try {
            for (tag in listOf("en-US", "ja-JP", "zh-Hans-CN", "de-DE", "tr-TR")) {
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals(
                    "Order changed under default locale $tag",
                    expected,
                    buildAppLanguageOptions(input).map { it.locale.toLanguageTag() },
                )
            }
        } finally {
            Locale.setDefault(originalDefault)
        }
    }

    @Test
    fun ordersAdditionalVariantsAndScriptsCleanly() {
        val input = listOf("ru", "zh-TW", "it", "en-GB", "zh-CN", "cs", "en", "de", "ja", "ko")
            .map(Locale::forLanguageTag)

        val orderedTags = buildAppLanguageOptions(input).map { it.locale.toLanguageTag() }

        assertEquals(
            listOf("en", "en-GB", "cs", "de", "it", "zh-CN", "zh-TW", "ja", "ko", "ru"),
            orderedTags,
        )
    }
}
