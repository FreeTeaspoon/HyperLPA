package app.hyperlpa.ui

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageOptionsTest {
    @Test
    fun loadAppLanguageOptionsOrdersLocaleConfigDeterministically() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val options = loadAppLanguageOptions(context)

        assertEquals(
            listOf("en", "de", "es", "fr", "pt-BR", "zh-Hans", "zh-Hant", "ja", "ko"),
            options.map { it.locale.toLanguageTag() },
        )
        assertEquals("English", options[0].displayName)
        assertEquals("Deutsch", options[1].displayName)
        assertEquals("Español", options[2].displayName)
        assertEquals("Français", options[3].displayName)
        assertEquals("Português (Brasil)", options[4].displayName)
        assertTrue(options[5].displayName.startsWith("中文"))
        assertTrue(options[6].displayName.startsWith("中文"))
        assertEquals("日本語", options[7].displayName)
        assertEquals("한국어", options[8].displayName)
    }
}
