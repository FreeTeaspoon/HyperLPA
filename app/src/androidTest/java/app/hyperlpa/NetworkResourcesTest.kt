package app.hyperlpa

import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkResourcesTest {
    @Test
    fun networkCodesKeepTheirFormatInEverySupportedLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val networkLabels = mapOf(
            "en" to "Network",
            "de" to "Netzwerk",
            "es" to "Red",
            "fr" to "Réseau",
            "ja" to "ネットワーク",
            "ko" to "네트워크",
            "pt-BR" to "Rede",
            "zh-Hans" to "网络",
            "zh-Hant" to "網路",
        )

        for ((tag, label) in networkLabels) {
            val configuration = Configuration(context.resources.configuration).apply {
                setLocales(LocaleList(Locale.forLanguageTag(tag)))
            }
            val resources = context.createConfigurationContext(configuration).resources
            assertEquals(tag, label, resources.getString(R.string.profile_network))
            assertEquals(tag, "MCC 505", resources.getString(R.string.profile_mcc, "505"))
            assertEquals(tag, "MNC 02", resources.getString(R.string.profile_mnc, "02"))
        }
    }
}
