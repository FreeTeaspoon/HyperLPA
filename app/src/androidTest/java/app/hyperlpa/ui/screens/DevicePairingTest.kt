package app.hyperlpa.ui.screens

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.remote.DeviceCrypto
import app.hyperlpa.remote.PairInvitation
import app.hyperlpa.remote.RemoteDevicesUiState
import app.hyperlpa.remote.newDeviceId
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.LocalDialogBackdrop
import app.hyperlpa.ui.components.rememberAppBackdrop
import app.hyperlpa.ui.theme.HyperLpaTheme
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop

class DevicePairingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var state by mutableStateOf(RemoteDevicesUiState(loaded = true, connected = true))
    private var created = 0
    private var copied: String? = null
    private var submitted: String? = null
    private var scanRequests = 0

    private fun setup(theme: ThemeMode = ThemeMode.LIGHT) {
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        compose.setContent {
            HyperLpaTheme(AppSettings(themeMode = theme)) {
                val backdrop = rememberAppBackdrop()
                CompositionLocalProvider(LocalDialogBackdrop provides backdrop) {
                    Scaffold {
                        Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
                            DetailLazyScaffold(title = "Remote devices", onBack = {}, packStaticContent = false) {
                                item("remote-pairing") {
                                    PairingActions(
                                        state = state,
                                        onCreate = { complete ->
                                            created++
                                            val invitation = PairInvitation(relay = "https://relay.example", device = newDeviceId(),
                                                name = "Travel phone", pair = newDeviceId(), secret = DeviceCrypto.secret(),
                                                expires = System.currentTimeMillis() + 600_000)
                                            state = state.copy(invitation = DeviceCrypto.invitationCode(invitation),
                                                invitationExpiresAt = invitation.expires)
                                            complete(true)
                                        },
                                        onCopy = { copied = it },
                                        onClearError = {},
                                        onScan = { scanRequests++ },
                                        onPair = { value, complete -> submitted = value; complete(true) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test fun lightDialogQrMatchesCopiedCode() = checkQrCode(ThemeMode.LIGHT)

    @Test fun darkDialogQrMatchesCopiedCode() = checkQrCode(ThemeMode.DARK)

    private fun checkQrCode(theme: ThemeMode) {
        setup(theme)
        compose.onNodeWithText("Create pairing code").performClick()
        val qr = compose.onNodeWithContentDescription("Pairing QR code")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription("Pairing QR code").fetchSemanticsNodes().isNotEmpty()
        }
        val copy = compose.onNodeWithText("Copy code")
        assertTrue(qr.getUnclippedBoundsInRoot().bottom <= copy.getUnclippedBoundsInRoot().top)
        val pixels = qr.assertIsDisplayed().captureToImage().asAndroidBitmap()
        val corner = android.graphics.Color.red(pixels.getPixel(1, 1))
        val margin = android.graphics.Color.red(pixels.getPixel(pixels.width / 2, 2))
        assertTrue("Expected a light quiet zone", margin > 180)
        if (theme == ThemeMode.DARK) assertTrue("The square corners must show the dialog", corner < 100)
        else assertTrue("The QR background should blend into the dialog", kotlin.math.abs(margin - corner) < 10)
        val scanned = BarcodeScanning.getClient().use { scanner ->
            Tasks.await(scanner.process(InputImage.fromBitmap(pixels, 0)), 15, TimeUnit.SECONDS).single().rawValue
        }
        assertEquals("Travel phone", DeviceCrypto.parseInvitation(requireNotNull(scanned)).name)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Close").performClick()
        compose.mainClock.advanceTimeBy(64)
        qr.assertExists()
        compose.mainClock.autoAdvance = true
        copy.assertDoesNotExist()
        compose.onNodeWithText("Show pairing code").performClick()
        copy.assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(1, created)
            assertEquals(scanned, copied)
            state = state.copy(invitation = null)
        }
        compose.onNodeWithText("Create pairing code").assertIsDisplayed()
    }

    @Test fun consumingOrExpiringAnInvitationDismissesItsDialog() {
        setup()
        val create = compose.onNodeWithText("Create pairing code")
        create.performClick()
        compose.onNodeWithText("Copy code").assertIsDisplayed()
        compose.runOnIdle { state = state.copy(invitation = null) }
        compose.onNodeWithText("Copy code").assertDoesNotExist()
        create.performClick()
        compose.runOnIdle { state = state.copy(invitationExpiresAt = System.currentTimeMillis() + 5_000) }
        compose.onNodeWithText("Copy code").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5_100)
        compose.onNodeWithText("Copy code").assertDoesNotExist()
        create.assertIsDisplayed()
    }

    @Test fun addDeviceOffersScannerAndManualEntryWithoutCameraAccess() {
        setup()
        val add = compose.onNodeWithText("Add device")
        add.performClick()
        val scan = compose.onNodeWithText("Scan QR code")
        val enter = compose.onNodeWithText("Enter pairing code")
        val left = scan.assertIsDisplayed().getUnclippedBoundsInRoot()
        val right = enter.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(left.right < right.left)
        assertEquals(left.top, right.top)
        assertEquals(left.bottom, right.bottom)
        assertTrue(left.bottom - left.top >= 112.dp)
        compose.mainClock.autoAdvance = false
        enter.performClick()
        compose.mainClock.advanceTimeBy(112)
        scan.assertExists()
        val field = compose.onNode(hasSetTextAction())
        field.assertIsFocused()
        awaitKeyboard(true)
        compose.mainClock.autoAdvance = true
        scan.assertDoesNotExist()
        field.assertIsFocused()
        awaitKeyboard(true)
        field.performTextInput("manual-pairing-code")
        compose.onNodeWithText("Pair device").performClick()
        compose.runOnIdle {
            assertEquals("manual-pairing-code", submitted)
            assertEquals(0, scanRequests)
        }
        awaitKeyboard(false)
        add.performClick()
        scan.assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        scan.performClick()
        compose.mainClock.advanceTimeBy(64)
        enter.assertExists()
        compose.runOnIdle { assertEquals(1, scanRequests) }
        compose.mainClock.autoAdvance = true
        enter.assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, scanRequests) }
    }

    private fun awaitKeyboard(visible: Boolean) {
        compose.waitUntil(10_000) {
            compose.runOnUiThread {
                ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                    ?.isVisible(WindowInsetsCompat.Type.ime()) == visible
            }
        }
    }

    @Test fun invalidScanOffersRetryAndValidScanRequiresConfirmation() {
        val invitation = PairInvitation(relay = "https://relay.example", device = newDeviceId(),
            name = "Travel phone", pair = newDeviceId(), secret = DeviceCrypto.secret(),
            expires = System.currentTimeMillis() + 600_000)
        val valid = DeviceCrypto.invitationCode(invitation)
        var code by mutableStateOf<String?>("LPA:1\$unrelated.example\$other")
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                Scaffold {
                    code?.let { value ->
                        androidx.compose.runtime.key(value) {
                            ScannedPairingDialog(value, onBack = { code = null },
                                onRetry = { code = valid }, onPair = { submitted = it })
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Pair device").assertDoesNotExist()
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Send a pairing request to Travel phone?").assertIsDisplayed()
        compose.runOnIdle { assertEquals(null, submitted) }
        compose.onNodeWithText("Pair device").performClick()
        compose.runOnIdle {
            assertEquals(valid, submitted)
            assertEquals(null, code)
        }
    }
}
