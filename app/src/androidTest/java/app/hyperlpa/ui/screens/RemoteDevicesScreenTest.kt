package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.core.app.ApplicationProvider
import app.hyperlpa.HyperLpaApplication
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.remote.RemoteDevicesUiState
import app.hyperlpa.remote.RemotePeerUi
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.components.Os4MenuHost
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import java.io.File

class RemoteDevicesScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun setupHasRelayAndPairingIdentityFields() {
        val app = ApplicationProvider.getApplicationContext<HyperLpaApplication>()
        compose.setContent {
            HyperLpaTheme(settings = AppSettings()) {
                RemoteDevicesScreen(app.remoteDevices, onBack = {}, onOpenDevice = {}, onOpenPhoneNotifications = {}, onScanPairingCode = {})
            }
        }
        compose.waitUntil(10_000) { app.remoteDevices.ui.value.loaded }
        // Miuix exposes expanded and collapsed title nodes during the scroll transition.
        val titles = compose.onAllNodesWithText("Remote devices")
        assertTrue(titles.fetchSemanticsNodes().indices.any { titles[it].isDisplayed() })
        compose.onNodeWithText("Relay address").assertIsDisplayed()
        compose.onNodeWithText("Enrollment key").assertIsDisplayed()
        compose.onNodeWithText("Device name").assertIsDisplayed()
        compose.onNodeWithText("Connect relay").assertIsDisplayed().assertIsNotEnabled()
        val file = File(app.filesDir, "remote-setup-test.png")
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val connected = RemoteDevicesUiState(
        loaded = true, enabled = true, connected = true, name = "Home phone", relay = "https://relay.example",
        peers = listOf(
            RemotePeerUi("tablet", "Tablet", approved = true, incoming = false, online = true),
            RemotePeerUi("work", "Work phone", approved = false, incoming = true, online = false),
        ),
        sharePhoneNotifications = true, notificationPeers = setOf("tablet"),
    )

    @Test fun devicesAndPairingComeBeforeLocalSettingsAndRemovalRequiresConfirmation() {
        val app = ApplicationProvider.getApplicationContext<HyperLpaApplication>()
        var opened: String? = null
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                Scaffold {
                    Os4MenuHost {
                        RemoteDevicesScreen(app.remoteDevices, onBack = {}, onOpenDevice = { opened = it },
                            onOpenPhoneNotifications = {}, onScanPairingCode = {}, state = connected)
                    }
                }
            }
        }
        val rows = listOf("Remote access", "Add device", "Create pairing code", "Pairing requests",
            "Work phone", "Paired devices", "Tablet", "This phone")
        rows.zipWithNext().forEach { (first, second) ->
            val a = compose.onNodeWithText(first).getUnclippedBoundsInRoot()
            val b = compose.onNodeWithText(second).getUnclippedBoundsInRoot()
            assertTrue("$first overlaps $second", a.bottom <= b.top)
        }
        compose.onNodeWithText("Waiting for your approval").assertIsDisplayed()
        compose.onNodeWithText("Tablet").performClick()
        compose.runOnIdle { assertEquals("tablet", opened) }
        compose.onNodeWithText("Relay address").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Remove relay").assertDoesNotExist()
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Remove relay").performClick()
        compose.onNodeWithText("Remove this device from the relay?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Remove this device from the relay?").assertDoesNotExist()
    }

    @Test fun notificationSettingsListOnlyApprovedRecipientsBeforeApps() {
        val app = ApplicationProvider.getApplicationContext<HyperLpaApplication>()
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                PhoneNotificationSettingsScreen(app.remoteDevices, onBack = {}, onOpenHistory = {},
                    apps = listOf(app.packageName to "HyperLPA"), state = connected)
            }
        }
        compose.onNodeWithText("Share with").assertIsDisplayed()
        compose.onNodeWithText("Tablet").onChild().assertIsOn()
        compose.onNodeWithText("Work phone").assertDoesNotExist()
        compose.onNodeWithText("Apps").performScrollTo().assertIsDisplayed()
    }

    @Test fun floatingAppSearchFiltersPackagesAndPreservesTheSharingChoices() {
        val app = ApplicationProvider.getApplicationContext<HyperLpaApplication>()
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                PhoneNotificationSettingsScreen(app.remoteDevices, onBack = {}, onOpenHistory = {},
                    apps = listOf("org.example.chat" to "Work messages", "org.example.notes" to "Notes"),
                    state = connected.copy(allowedNotificationApps = setOf("org.example.chat")))
            }
        }
        compose.onNodeWithContentDescription("Search apps").performClick()
        val input = compose.onNode(hasSetTextAction())
        input.performTextReplacement("unknown")
        compose.onNodeWithText("No matching apps").assertIsDisplayed()
        input.performTextReplacement("CHAT work")
        val messages = compose.onNodeWithText("Work messages").assertIsDisplayed()
        messages.onChild().assertIsOn()
        assertTrue(messages.getUnclippedBoundsInRoot().top >= input.getUnclippedBoundsInRoot().bottom)
        compose.onNodeWithText("Notes").assertDoesNotExist()
        compose.onNodeWithContentDescription("Clear").performClick()
        compose.onNodeWithText("Notes").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cancel").performClick()
        input.assertDoesNotExist()
        compose.onNodeWithText("Share with").assertIsDisplayed()
    }

    @Test fun localAndRemoteSimSlotsShareTheActiveReaderDropdown() {
        var selected: String? = null
        val local = ReaderInfo("local-sim1", "SIM1", ReaderKind.OMAPI)
        val remote = ReaderInfo("device:phone:sim2", "SIM2 on Travel phone", ReaderKind.REMOTE,
            deviceId = "phone", sourceReaderId = "sim2")
        val state = HyperLpaUiState(settingsLoaded = true, settings = AppSettings(),
            lpa = LpaRepositoryState(readers = listOf(local, remote), selectedReaderId = local.id, initialized = true))
        compose.setContent {
            HyperLpaTheme(settings = state.settings) {
                Scaffold { padding ->
                    ProfilesScreen(state = state, contentPadding = padding, scrollBehavior = MiuixScrollBehavior(),
                        bluetoothReaderState = BluetoothReaderUiState(false, false, false, false), onSearchChange = {}, onSelectReader = { selected = it },
                        onResolveReaderAccess = {}, onOpenEuiccDetails = {}, onOpenProfile = {}, onEnableChange = { _, _ -> },
                        onSetPinned = { _, _ -> }, onRename = { _, _ -> }, onRefresh = {})
                }
            }
        }
        compose.onNodeWithText("Active reader").performClick()
        compose.onNodeWithText("SIM2 on Travel phone").assertIsDisplayed().performClick()
        assertEquals(remote.id, selected)
    }
}
