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
}
