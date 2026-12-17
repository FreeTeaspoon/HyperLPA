package app.hyperlpa.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CompatibilityWizardScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun assertCollapsibleTitleDisplayed(title: String) {
        val nodes = compose.onAllNodesWithText(title)
        val count = nodes.fetchSemanticsNodes().size
        assertTrue("Expected at least one '$title' node", count >= 1)
        var anyDisplayed = false
        for (i in 0 until count) {
            if (runCatching { nodes[i].assertIsDisplayed() }.isSuccess) {
                anyDisplayed = true
                break
            }
        }
        assertTrue("Expected '$title' to be displayed", anyDisplayed)
    }

    @Test
    fun firstRunExplainsMissingReaderWithOnlyContinue() {
        var continued = false
        val state = HyperLpaUiState(
            settings = AppSettings(blurEnabled = false),
            lpa = LpaRepositoryState(initialized = true),
        )

        compose.setContent {
            HyperLpaTheme(settings = state.settings) {
                CompatibilityWizardScreen(
                    state = state,
                    firstRun = true,
                    onBack = {},
                    onRefreshReaders = {},
                    onContinue = { continued = true },
                )
            }
        }

        assertCollapsibleTitleDisplayed("Compatibility setup")
        compose.onNodeWithText("No eUICC reader found", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No available readers detected", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No readers found").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.onNodeWithText("BRAND:", substring = true).assertDoesNotExist()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Continue"))
        compose.onNodeWithText("Continue").performClick()
        assertTrue(continued)
    }

    @Test
    fun settingsModeShowsStructuredCardsAndLinksWithoutBottomBackButton() {
        val sim1 = ReaderInfo(id = "sim1", name = "SIM1", kind = ReaderKind.OMAPI)
        val usb = ReaderInfo(id = "usb", name = "USB reader", kind = ReaderKind.USB_CCID)
        val sim2 = ReaderInfo(
            id = "sim2",
            name = "SIM2",
            kind = ReaderKind.OMAPI,
            available = false,
            detail = "No SIM card detected",
        )
        val state = HyperLpaUiState(
            settings = AppSettings(themeMode = ThemeMode.LIGHT, blurEnabled = true),
            lpa = LpaRepositoryState(
                initialized = true,
                readers = listOf(usb, sim2, sim1),
                selectedReaderId = sim1.id,
                euiccInfo = EuiccInfo(eid = "89049032000000000000000000000000"),
            ),
        )
        var openedReaders = false
        var openedRemote = false

        compose.setContent {
            HyperLpaTheme(settings = state.settings) {
                CompatibilityWizardScreen(
                    state = state,
                    firstRun = false,
                    onBack = {},
                    onRefreshReaders = {},
                    onContinue = {},
                    bluetoothReaderState = BluetoothReaderUiState(
                        enabled = false,
                        supported = true,
                        permissionGranted = false,
                        adapterEnabled = false,
                    ),
                    onOpenReaderSettings = { openedReaders = true },
                    onOpenRemoteDevices = { openedRemote = true },
                )
            }
        }

        assertCollapsibleTitleDisplayed("Compatibility setup")
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy compatibility report").assertIsDisplayed()
        compose.onNodeWithText("Ready for eSIM profiles", substring = true).assertIsDisplayed()
        compose.onNodeWithText("1 reader can reach an eUICC", substring = true).assertIsDisplayed()
        compose.onNodeWithText("SIM1").assertIsDisplayed()
        compose.onNodeWithText("USB reader").assertIsDisplayed()
        compose.onNodeWithText("SIM2").assertIsDisplayed()
        compose.onNodeWithText("USB CCID, no eUICC detected").assertIsDisplayed()
        compose.onNodeWithText("Supported, disabled in Reader types").assertIsDisplayed()

        val list = compose.onNode(hasScrollToNodeAction())
        list.performScrollToNode(hasText("Hardware support"))
        compose.onNodeWithText("Hardware support").assertIsDisplayed()
        list.performScrollToNode(hasText("Device"))
        compose.onNodeWithText("Device").assertIsDisplayed()
        list.performScrollToNode(hasText("Codename"))
        compose.onNodeWithText("Codename").assertIsDisplayed()
        list.performScrollToNode(hasText("Reader setup"))
        compose.onNodeWithText("Reader setup").assertIsDisplayed()
        compose.onNodeWithText("Back").assertDoesNotExist()
        compose.onNodeWithText("Continue").assertDoesNotExist()

        list.performScrollToNode(hasText("Reader types"))
        compose.onNodeWithText("Reader types").performClick()
        list.performScrollToNode(hasText("Remote devices"))
        compose.onNodeWithText("Remote devices").performClick()
        assertTrue(openedReaders)
        assertTrue(openedRemote)
    }

    @Test
    fun partialVerdictDisplaysWhenReadersHaveNoEuicc() {
        val state = HyperLpaUiState(
            settings = AppSettings(themeMode = ThemeMode.LIGHT, blurEnabled = true),
            lpa = LpaRepositoryState(
                initialized = true,
                readers = listOf(ReaderInfo(id = "usb", name = "USB reader", kind = ReaderKind.USB_CCID)),
            ),
        )

        compose.setContent {
            HyperLpaTheme(settings = state.settings) {
                CompatibilityWizardScreen(
                    state = state,
                    firstRun = false,
                    onBack = {},
                    onRefreshReaders = {},
                    onContinue = {},
                    bluetoothReaderState = BluetoothReaderUiState(
                        enabled = true,
                        supported = true,
                        permissionGranted = false,
                        adapterEnabled = true,
                    ),
                    onOpenReaderSettings = {},
                    onOpenRemoteDevices = {},
                )
            }
        }

        compose.onNodeWithText("Readers found, no eUICC yet", substring = true).assertIsDisplayed()
        compose.onNodeWithText("1 available reader, no eUICC detected", substring = true).assertIsDisplayed()
    }

    @Test
    fun showsFullPageLoaderUntilInitialCheckCompletes() {
        var uiState by mutableStateOf(
            HyperLpaUiState(
                settings = AppSettings(themeMode = ThemeMode.DARK, blurEnabled = true),
                lpa = LpaRepositoryState(initialized = false),
            ),
        )

        compose.setContent {
            HyperLpaTheme(settings = uiState.settings) {
                CompatibilityWizardScreen(
                    state = uiState,
                    firstRun = false,
                    onBack = {},
                    onRefreshReaders = {},
                    onContinue = {},
                    bluetoothReaderState = BluetoothReaderUiState(
                        enabled = true,
                        supported = true,
                        permissionGranted = true,
                        adapterEnabled = true,
                    ),
                    onOpenReaderSettings = {},
                    onOpenRemoteDevices = {},
                )
            }
        }

        compose.onNodeWithText("Checking eUICC access...").assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy compatibility report").assertDoesNotExist()

        val sim = ReaderInfo(id = "sim1", name = "SIM1", kind = ReaderKind.OMAPI)
        uiState = uiState.copy(
            lpa = LpaRepositoryState(
                initialized = true,
                readers = listOf(sim),
                selectedReaderId = sim.id,
                euiccInfo = EuiccInfo(eid = "89049032000000000000000000000000"),
            ),
        )

        compose.onNodeWithText("Ready for eSIM profiles", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy compatibility report").assertIsDisplayed()
    }

    @Test
    fun unavailableVerdictRendersCleanlyInDarkMode() {
        val state = HyperLpaUiState(
            settings = AppSettings(themeMode = ThemeMode.DARK, blurEnabled = true),
            lpa = LpaRepositoryState(initialized = true),
        )

        compose.setContent {
            HyperLpaTheme(settings = state.settings) {
                CompatibilityWizardScreen(
                    state = state,
                    firstRun = false,
                    onBack = {},
                    onRefreshReaders = {},
                    onContinue = {},
                    bluetoothReaderState = BluetoothReaderUiState(
                        enabled = false,
                        supported = true,
                        permissionGranted = false,
                        adapterEnabled = false,
                    ),
                    onOpenReaderSettings = {},
                    onOpenRemoteDevices = {},
                )
            }
        }

        compose.onNodeWithText("No eUICC reader found", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No available readers detected", substring = true).assertIsDisplayed()
        compose.onNodeWithText("No readers found").assertIsDisplayed()
        compose.onNodeWithText("Back").assertDoesNotExist()
    }
}
