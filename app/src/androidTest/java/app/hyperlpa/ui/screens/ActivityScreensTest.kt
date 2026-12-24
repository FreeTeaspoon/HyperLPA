package app.hyperlpa.ui.screens

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.hyperlpa.data.history.NotificationHistoryAction
import app.hyperlpa.data.history.NotificationHistoryEntry
import app.hyperlpa.data.history.NotificationHistoryStatus
import app.hyperlpa.data.history.NotificationHistoryTrigger
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ActivityLogEntry
import app.hyperlpa.domain.model.LogLevel
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.navigation.AppRoute
import app.hyperlpa.ui.theme.HyperLpaTheme
import java.time.Instant
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold

class ActivityScreensTest {
    @get:Rule val compose = createComposeRule()

    @Test fun toolsGoDirectlyToTagsAndReminders() {
        val destinations = mutableListOf<AppRoute>()
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                Scaffold { padding ->
                    ToolsScreen(HyperLpaUiState(), contentPadding = padding, scrollBehavior = MiuixScrollBehavior(),
                        onNavigate = { destinations.add(it) })
                }
            }
        }
        compose.onNodeWithText("Download profile").assertDoesNotExist()
        compose.onNodeWithText("ISD-R AIDs").assertDoesNotExist()
        compose.onNodeWithText("Tag manager").performClick()
        compose.onNodeWithText("Profile reminders").performClick()
        compose.onNodeWithText("Activity logs").performClick()
        assertEquals(listOf(AppRoute.TagManager, AppRoute.ReminderSettings, AppRoute.Logs), destinations)
    }

    @Test fun problemsFilterRetainsBothErrorsAndWarnings() {
        val logs = listOf(
            ActivityLogEntry(Instant.now(), LogLevel.INFO, "Profile refresh", "3 profiles"),
            ActivityLogEntry(Instant.now(), LogLevel.WARNING, "Reader", "USB unavailable"),
            ActivityLogEntry(Instant.now(), LogLevel.ERROR, "Download profile", "Download failed"),
        )
        compose.setContent {
            HyperLpaTheme(AppSettings()) { LogsScreen(logs, onBack = {}, onExportSupportReport = { _, _ -> }) }
        }
        compose.onNodeWithText("Log level").assertDoesNotExist()
        val filter = compose.onNodeWithText("Show only problems")
        val export = compose.onNodeWithContentDescription("Export support report")
        assertTrue(filter.fetchSemanticsNode().boundsInRoot.top >= export.fetchSemanticsNode().boundsInRoot.bottom)
        filter.performClick()
        compose.onNodeWithText("3 profiles").assertDoesNotExist()
        compose.onNodeWithText("USB unavailable").assertIsDisplayed()
        compose.onNodeWithText("Download failed").assertIsDisplayed()
        filter.performClick()
        compose.onNodeWithText("3 profiles").assertIsDisplayed()
    }

    @Test fun historyKeepsOutcomeAndLegacyIdentifiersWithBlur() = history(true)
    @Test fun historyKeepsOutcomeAndLegacyIdentifiersWithoutBlur() = history(false)

    private fun history(blur: Boolean) {
        val entry = NotificationHistoryEntry(
            timestampEpochMillis = System.currentTimeMillis(),
            action = NotificationHistoryAction.SEND,
            status = NotificationHistoryStatus.FAILED,
            trigger = NotificationHistoryTrigger.MANUAL,
            notificationOperation = "ENABLE",
            endpointHost = "test.example.org",
            failureCode = "rejected",
            profileName = "Test profile",
            providerName = "Test carrier",
            redactedIccid = "****1234",
            sequenceNumber = 42,
        )
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = blur)) {
                Scaffold {
                    NotificationHistoryScreen(
                        HyperLpaUiState(notificationHistory = listOf(entry)),
                        onBack = {}, onDeleteHistoryEntry = {}, onResendNotification = {},
                        onRefreshHistory = { Job().apply { complete() } }, onClearLocalHistory = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Test profile").performClick()
        val header = compose.onNodeWithText("Notification details").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val failure = compose.onNodeWithText("Rejected").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(header.bottom <= failure.top)
        compose.onNodeWithText("****1234").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("test.example.org").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Notification details").assertDoesNotExist()
        compose.onNodeWithText("Test profile").assertIsDisplayed()
    }
}
