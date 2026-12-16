package app.hyperlpa.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.components.EmptyState
import app.hyperlpa.ui.components.ErrorState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ErrorStateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun errorStateExposesTitleAndMessageWithoutAnAction() {
        compose.setContent {
            HyperLpaTheme(settings = AppSettings()) {
                ErrorState(
                    title = "Reader unavailable",
                    message = "Connect a reader and try again.",
                )
            }
        }

        compose.onNodeWithText("Reader unavailable").assertIsDisplayed()
        compose.onNodeWithText("Connect a reader and try again.").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertDoesNotExist()
    }

    @Test
    fun errorStateSupportsSingleLineWithCompactAction() {
        var retries = 0
        compose.setContent {
            HyperLpaTheme(settings = AppSettings()) {
                ErrorState(
                    title = "No eUICC reader found",
                    actionText = "Retry",
                    onAction = { retries++ },
                )
            }
        }

        compose.onNodeWithText("No eUICC reader found").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun emptyStateHidesSubtitleByDefault() {
        compose.setContent {
            HyperLpaTheme(settings = AppSettings()) {
                EmptyState(
                    title = "No profiles installed",
                    message = "Unused detail",
                )
            }
        }

        compose.onNodeWithText("No profiles installed").assertIsDisplayed()
        compose.onNodeWithText("Unused detail").assertDoesNotExist()
    }
}
