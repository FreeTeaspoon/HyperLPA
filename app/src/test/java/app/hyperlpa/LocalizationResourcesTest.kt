package app.hyperlpa

import app.hyperlpa.ui.buildAppLanguageOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

class LocalizationResourcesTest {

    private val placeholderRegex = Regex("""%(?:\d+\$)?[sdfcx]""")
    private val unescapedApostropheRegex = Regex("""(?<!\\)'""")

    private val resDir: File by lazy {
        listOf(File("src/main/res"), File("app/src/main/res"))
            .firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res from ${File(".").absolutePath}")
    }

    private data class ParsedStrings(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>,
        val nonTranslatable: Set<String>,
    )

    private fun parseStringsXml(file: File): ParsedStrings {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val strings = linkedMapOf<String, String>()
        val plurals = linkedMapOf<String, Map<String, String>>()
        val nonTranslatable = linkedSetOf<String>()

        val children = doc.documentElement.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            val name = node.getAttribute("name")
            if (node.getAttribute("translatable") == "false") {
                nonTranslatable += name
            }
            when (node.tagName) {
                "string" -> strings[name] = node.textContent
                "plurals" -> {
                    val items = linkedMapOf<String, String>()
                    val itemNodes = node.getElementsByTagName("item")
                    for (j in 0 until itemNodes.length) {
                        val item = itemNodes.item(j) as Element
                        items[item.getAttribute("quantity")] = item.textContent
                    }
                    plurals[name] = items
                }
            }
        }
        return ParsedStrings(strings, plurals, nonTranslatable)
    }

    private fun placeholders(text: String): List<String> =
        placeholderRegex.findAll(text.replace("%%", "")).map { it.value }.sorted().toList()

    @Test
    fun allTranslatedLocalesMatchBaseKeysAndPlaceholders() {
        val base = parseStringsXml(File(resDir, "values/strings.xml"))
        val expectedStrings = base.strings.keys - base.nonTranslatable
        val expectedPlurals = base.plurals.keys

        val localeDirs = resDir.listFiles { file ->
            file.isDirectory && file.name.startsWith("values-") && File(file, "strings.xml").isFile
        }?.sortedBy { it.name }.orEmpty()

        assertTrue("Expected translated values-* directories", localeDirs.size >= 8)

        for (dir in localeDirs) {
            val parsed = parseStringsXml(File(dir, "strings.xml"))
            val missingStrings = expectedStrings - parsed.strings.keys
            val extraStrings = parsed.strings.keys - base.strings.keys
            val overriddenNonTranslatable = parsed.strings.keys intersect base.nonTranslatable
            val missingPlurals = expectedPlurals - parsed.plurals.keys
            val extraPlurals = parsed.plurals.keys - expectedPlurals

            assertEquals("${dir.name} missing strings", emptySet<String>(), missingStrings)
            assertEquals("${dir.name} extra strings", emptySet<String>(), extraStrings)
            assertEquals("${dir.name} overrides translatable=false", emptySet<String>(), overriddenNonTranslatable)
            assertEquals("${dir.name} missing plurals", emptySet<String>(), missingPlurals)
            assertEquals("${dir.name} extra plurals", emptySet<String>(), extraPlurals)

            for ((key, value) in parsed.strings) {
                assertTrue("${dir.name}/$key must not be blank", value.isNotBlank())
                assertEquals(
                    "${dir.name}/$key placeholders",
                    placeholders(base.strings.getValue(key)),
                    placeholders(value),
                )
                assertTrue(
                    "${dir.name}/$key contains unescaped apostrophe: $value",
                    !unescapedApostropheRegex.containsMatchIn(value),
                )
                assertTrue(
                    "${dir.name}/$key contains mojibake: $value",
                    !value.contains('\u2044') && !value.contains('\uFFFD'),
                )
            }

            for ((key, items) in parsed.plurals) {
                val baseOther = base.plurals.getValue(key).getValue("other")
                val expectedPh = placeholders(baseOther)
                assertTrue("${dir.name} plural $key must define 'other'", items.containsKey("other"))
                for ((quantity, value) in items) {
                    assertTrue("${dir.name} plural $key[$quantity] must not be blank", value.isNotBlank())
                    assertEquals(
                        "${dir.name} plural $key[$quantity] placeholders",
                        expectedPh,
                        placeholders(value),
                    )
                    assertTrue(
                        "${dir.name} plural $key[$quantity] contains unescaped apostrophe: $value",
                        !unescapedApostropheRegex.containsMatchIn(value),
                    )
                }
            }
        }
    }

    @Test
    fun traditionalChineseUsesConsistentRegionalTerminology() {
        val zhHant = parseStringsXml(File(resDir, "values-b+zh+Hant/strings.xml"))
        val disallowedMainlandTerms = listOf(
            "內存", "服務器", "構建", "粘貼", "字節", "重復", "打開",
            "搜索", "列表", "自定義", "端口", "字段", "登錄", "響應",
            "消息", "收件箱", "調試", "級別", "支持", "繼電器", "協議",
        )
        val violations = mutableListOf<String>()
        for ((key, value) in zhHant.strings) {
            for (term in disallowedMainlandTerms) {
                if (value.contains(term)) {
                    violations += "$key contains '$term': $value"
                }
            }
        }
        assertEquals("Traditional Chinese regional terminology violations", emptyList<String>(), violations)
    }

    @Test
    fun localeConfigUsesCanonicalDisplayOrder() {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(resDir, "xml/locales_config.xml"))
        val localeNodes = doc.getElementsByTagName("locale")
        val declaredTags = List(localeNodes.length) { index ->
            (localeNodes.item(index) as Element).getAttribute("android:name")
        }
        val expectedTags = buildAppLanguageOptions(declaredTags.map(Locale::forLanguageTag))
            .map { it.locale.toLanguageTag() }

        assertEquals(expectedTags, declaredTags)
    }
}
