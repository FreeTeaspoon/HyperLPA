package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.AppLanguageOption
import app.hyperlpa.ui.AppLanguageState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.navigation.AppRoute
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior

class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val sampleLanguageState = AppLanguageState(
        options = listOf(AppLanguageOption(locale = java.util.Locale.ENGLISH, displayName = "English")),
        selectedIndex = -1,
    )

    @Test
    fun searchFiltersSubSettingsAndNavigatesToTargetRoute() {
        var navigated: AppRoute? = null
        var openedSheet: app.hyperlpa.ui.AppearanceEditorSheet? = null
        var editorOpened = false
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                SettingsScreen(
                    state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                    languageState = sampleLanguageState,
                    onSelectLanguage = {},
                    contentPadding = PaddingValues(0.dp),
                    scrollBehavior = MiuixScrollBehavior(),
                    onNavigate = { navigated = it },
                    onOpenAppearanceEditor = { sheet ->
                        editorOpened = true
                        openedSheet = sheet
                    },
                )
            }
        }

        compose.onNodeWithContentDescription("Search settings").assertIsDisplayed()
        compose.onNodeWithText("Appearance & display").assertIsDisplayed()

        compose.onNodeWithContentDescription("Search settings").performTextInput("Monet")
        compose.onNodeWithText("Monet Colors").assertIsDisplayed()
        compose.onNodeWithText("Monet Colors").performClick()

        compose.runOnIdle {
            assertEquals(null, navigated)
            assertEquals(true, editorOpened)
            assertEquals(app.hyperlpa.ui.AppearanceEditorSheet.THEME, openedSheet)
        }
    }

    @Test
    fun emptySearchShowsEmptyStateAndClearRestoresSettings() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                SettingsScreen(
                    state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                    languageState = sampleLanguageState,
                    onSelectLanguage = {},
                    contentPadding = PaddingValues(0.dp),
                    scrollBehavior = MiuixScrollBehavior(),
                    onNavigate = {},
                )
            }
        }

        compose.onNodeWithContentDescription("Search settings").performTextInput("zzznomatch")
        compose.onNodeWithText("No matching settings").assertIsDisplayed()
        compose.onNodeWithText("Clear").performClick()
        compose.onNodeWithText("Appearance & display").assertIsDisplayed()
    }

    @Test
    fun rendersAllFilledSettingsGroupIcons() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                Column {
                    SettingsGroup.entries.forEach { group ->
                        SettingsRowIcon(group = group, useMonet = false)
                    }
                }
            }
        }
        compose.waitForIdle()
    }
}
