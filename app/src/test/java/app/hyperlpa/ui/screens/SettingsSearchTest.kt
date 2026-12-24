package app.hyperlpa.ui.screens

import androidx.compose.ui.graphics.Color
import app.hyperlpa.R
import app.hyperlpa.ui.navigation.AppRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    private val sampleEntries = listOf(
        SettingsSearchEntry(
            id = "appearance",
            group = SettingsGroup.APPEARANCE,
            title = "Appearance & Theme",
            summary = "Color mode, palette, interface scale and bottom bar style",
            route = AppRoute.AppearanceSettings,
        ),
        SettingsSearchEntry(
            id = "monet",
            group = SettingsGroup.APPEARANCE,
            title = "Monet Colors",
            summary = "Use the system dynamic color palette when available",
            ancestors = listOf("Appearance & Theme", "Color & Theme"),
            route = AppRoute.AppearanceSettings,
        ),
        SettingsSearchEntry(
            id = "blur",
            group = SettingsGroup.APPEARANCE,
            title = "Blur Effects",
            summary = "Enable blur effects for bars and layered surfaces",
            ancestors = listOf("Appearance & Theme", "Interface & Effects"),
            route = AppRoute.AppearanceSettings,
        ),
        SettingsSearchEntry(
            id = "nbridge",
            group = SettingsGroup.READERS,
            title = "NBridge",
            summary = "Use Nekoko-compatible privileged bridge slots",
            ancestors = listOf("Reader types", "Reader backends"),
            route = AppRoute.ReaderSettings,
        ),
        SettingsSearchEntry(
            id = "privacy",
            group = SettingsGroup.PRIVACY,
            title = "Privacy & Nekoko Cloud",
            summary = "Redaction, operator icons and profile size predictions",
            route = AppRoute.PrivacySettings,
        ),
    )

    @Test
    fun blankQueryReturnsEmpty() {
        assertTrue(searchSettings("", sampleEntries).isEmpty())
        assertTrue(searchSettings("   ", sampleEntries).isEmpty())
    }

    @Test
    fun matchesTitleAndSummaryAndPreservesSettingsGroupOrder() {
        val results = searchSettings("nekoko", sampleEntries)
        assertEquals(listOf(SettingsGroup.READERS, SettingsGroup.PRIVACY), results.map { it.group })
        assertEquals(listOf("nbridge"), results[0].entries.map { it.id })
        assertEquals(listOf("privacy"), results[1].entries.map { it.id })
    }

    @Test
    fun titleMatchesRankBeforeSummaryMatchesWithinSameGroup() {
        val results = searchSettings("palette", listOf(
            SettingsSearchEntry(
                id = "summary-hit",
                group = SettingsGroup.APPEARANCE,
                title = "Monet Colors",
                summary = "Dynamic palette",
                ancestors = listOf("Appearance & Theme"),
                route = AppRoute.AppearanceSettings,
            ),
            SettingsSearchEntry(
                id = "title-hit",
                group = SettingsGroup.APPEARANCE,
                title = "Color Palette",
                summary = "Choose shades",
                ancestors = listOf("Appearance & Theme"),
                route = AppRoute.AppearanceSettings,
            ),
        ))
        assertEquals(1, results.size)
        assertEquals(listOf("title-hit", "summary-hit"), results[0].entries.map { it.id })
    }

    @Test
    fun breadcrumbUsesSlashesAndAvoidsRepeatingTopLevelTitle() {
        val topLevel = sampleEntries.first { it.id == "appearance" }
        assertEquals("Color mode, palette, interface scale and bottom bar style", topLevel.breadcrumb)
        assertFalse(topLevel.breadcrumb.contains("·"))

        val nested = sampleEntries.first { it.id == "monet" }
        assertEquals("Appearance & Theme / Color & Theme / Monet Colors", nested.breadcrumb)
        assertFalse(nested.breadcrumb.contains("·"))
    }

    @Test
    fun highlightedSearchTitleMarksAllCaseInsensitiveOccurrences() {
        val accent = Color(0xFF3482FF)
        val styled = highlightedSearchTitle("EID and eid redaction", "eid", accent)
        assertEquals("EID and eid redaction", styled.text)
        assertEquals(2, styled.spanStyles.size)
        assertEquals(0, styled.spanStyles[0].start)
        assertEquals(3, styled.spanStyles[0].end)
        assertEquals(accent, styled.spanStyles[0].item.color)
        assertEquals(8, styled.spanStyles[1].start)
        assertEquals(11, styled.spanStyles[1].end)
        assertEquals(accent, styled.spanStyles[1].item.color)
    }

    @Test
    fun fullIndexHasUniqueIdsAndRoutesForEveryNonLanguageEntry() {
        val index = buildSettingsSearchIndex { resId -> "res_$resId" }
        assertEquals(index.size, index.map { it.id }.toSet().size)
        assertEquals(SettingsGroup.entries.toSet(), index.map { it.group }.toSet())
        index.forEach { entry ->
            if (entry.group == SettingsGroup.LANGUAGE) {
                assertNull(entry.route)
            } else {
                assertNotNull("Missing route for ${entry.id}", entry.route)
            }
        }
        assertTrue(index.any { it.id == "monet" && it.title == "res_${R.string.appearance_monet_colors}" })
    }

    @Test
    fun appearanceAndProfileDisplayEntriesMapToLiveEditorSheets() {
        val index = buildSettingsSearchIndex { resId -> "res_$resId" }.associateBy { it.id }
        assertNull(index.getValue("appearance").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.THEME, index.getValue("monet").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.EFFECTS, index.getValue("interface-scale").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.CARDS, index.getValue("profile-iccid").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.CARDS, index.getValue("profile-phone-format").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.PAGE, index.getValue("profile-layout").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.PAGE, index.getValue("profile-reader-selector").editorSheet)
        assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.PAGE, index.getValue("profile-storage-bar").editorSheet)
    }
}
