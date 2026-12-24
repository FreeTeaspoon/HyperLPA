package app.hyperlpa.ui.screens

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.remote.*
import app.hyperlpa.ui.theme.HyperLpaTheme
import app.hyperlpa.ui.components.Os4MenuHost
import androidx.compose.runtime.Composable
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold

class PhoneNotificationInboxScreenTest {
    @get:Rule val compose = createComposeRule()
    private val now = System.currentTimeMillis()
    private val devices = RemoteDevicesUiState(loaded = true, peers = listOf(
        RemotePeerUi("one", "Travel phone", true, false, true),
        RemotePeerUi("two", "Home phone", true, false, false)))
    private fun entry(id: String, title: String, time: Long) =
        PhoneNotificationEntry(id, "org.example.messages", title, "Message body", time, appLabel = "Messages")

    @Test fun combinesDevicesWithoutReadControlsAndKeepsPendingEuiccAccessibleWithoutAReader() {
        var inbox by mutableStateOf(mapOf(
            "one" to PhoneInboxDevice().snapshot(listOf(entry("same", "Travel message", now)), true, now),
            "two" to PhoneInboxDevice().snapshot(listOf(entry("same", "Home message", now + 1)), true, now)))
        var pendingOpened = false
        compose.setContent {
            InboxTestTheme(settings = AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(inbox, devices, emptyMap(), padding, MiuixScrollBehavior(),
                        pendingEuiccCount = 1,
                        onArchive = { id, entry, archived -> inbox = inbox + (id to
                            if (archived) inbox.getValue(id).archive(entry) else inbox.getValue(id).restore(entry)) },
                        onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = { pendingOpened = true })
                }
            }
        }
        compose.onNodeWithText("Home message").assertIsDisplayed()
        compose.onNodeWithText("Travel message").assertIsDisplayed()
        compose.onNodeWithText("Messages on", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Message actions").assertDoesNotExist()
        compose.onNodeWithText("Unread only").assertDoesNotExist()
        messageActions("two/same").assertHasClickAction()
        messageActions("two/same").performClick()
        compose.onNodeWithText("Messages on Home phone", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Offline", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Message actions", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Archive", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Home message").assertDoesNotExist()
        compose.onNodeWithText("Travel message").assertIsDisplayed()
        showArchived()
        compose.onNodeWithText("Home message").assertIsDisplayed()
        compose.onNodeWithText("Travel message").assertDoesNotExist()
        messageActions("two/same").performClick()
        compose.onNodeWithText("Restore", useUnmergedTree = true).performClick()
        compose.onNodeWithText("No archived notifications").assertIsDisplayed()
        showInbox()
        compose.onNodeWithText("Home message").assertIsDisplayed()
        compose.onNodeWithText("Pending eUICC notifications").performClick()
        assertTrue(pendingOpened)
    }

    @Test fun onlyChangesToTheSelectedTabProduceOneTick() {
        val ticks = mutableListOf<HapticFeedbackType>()
        val feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks += hapticFeedbackType
            }
        }
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                CompositionLocalProvider(LocalHapticFeedback provides feedback) {
                    Scaffold { padding ->
                        PhoneNotificationInboxScreen(emptyMap(), devices, emptyMap(), padding, MiuixScrollBehavior(),
                            onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                    }
                }
            }
        }
        showInbox()
        compose.runOnIdle { assertTrue(ticks.isEmpty()) }
        compose.onNodeWithText("Archived", useUnmergedTree = true).performTouchInput { click() }
        showArchived()
        compose.runOnIdle { assertEquals(listOf(HapticFeedbackType.TextHandleMove), ticks) }
        showInbox()
        compose.runOnIdle { assertEquals(List(2) { HapticFeedbackType.TextHandleMove }, ticks) }
    }

    @Test fun finalMessageSheetSurvivesRowRemovalUntilBothExitAnimationsFinish() {
        val message = entry("last", "Final message", now)
        var history by mutableStateOf(PhoneInboxDevice().snapshot(listOf(message), true, now))
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(mapOf("one" to history), devices, emptyMap(), padding, MiuixScrollBehavior(),
                        onArchive = { _, item, archive -> history = if (archive) history.archive(item) else history.restore(item) },
                        onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        fun checkExit(action: String, empty: String) {
            messageActions("one/last").performClick()
            val origin = compose.onNodeWithText("Messages on Travel phone", useUnmergedTree = true)
            origin.assertIsDisplayed()
            compose.mainClock.autoAdvance = false
            try {
                compose.onNodeWithText(action, useUnmergedTree = true).performClick()
                compose.mainClock.advanceTimeBy(64)
                compose.onNodeWithTag("phone-notification/one/last").assertDoesNotExist()
                origin.assertExists()
            } finally {
                compose.mainClock.autoAdvance = true
            }
            compose.onNodeWithText(empty).assertIsDisplayed()
            origin.assertDoesNotExist()
        }
        checkExit("Archive", "No notifications yet")
        showArchived()
        checkExit("Restore", "No archived notifications")
        showInbox()
        messageActions("one/last").assertIsDisplayed()
    }

    @Test fun deviceDropdownFiltersAndLargeHistoryRemainsLazyAndReachesLastEntry() {
        val entries = (0..149).map { entry("entry-$it", "Message $it", now - it) }
        val inbox = mapOf("one" to PhoneInboxDevice().snapshot(entries, true, now),
            "two" to PhoneInboxDevice().snapshot(listOf(entry("home", "Only home", now + 1)), true, now))
        compose.setContent {
            InboxTestTheme(settings = AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(inbox, devices, emptyMap(), padding, MiuixScrollBehavior(),
                        onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        assertTrue(compose.onAllNodes(hasText("Message ", substring = true)).fetchSemanticsNodes().size < 30)
        compose.onNodeWithText("Device").performClick()
        compose.onNodeWithText("Home phone", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Only home").assertIsDisplayed()
        compose.onNodeWithText("Message 0").assertDoesNotExist()
        compose.onNodeWithText("Device").performClick()
        compose.onNodeWithText("Travel phone", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("phone-inbox-list").performScrollToKey("one/entry-149")
        compose.onNodeWithText("Message 149").assertIsDisplayed()
    }

    @Test fun filteringDoesNotRefreshOrExposeBackgroundErrors() {
        var refreshes = 0
        val inbox = mapOf("one" to PhoneInboxDevice().snapshot(listOf(entry("one", "Travel message", now)), true, now),
            "two" to PhoneInboxDevice().snapshot(listOf(entry("two", "Home message", now + 1)), true, now))
        val views = mapOf("one" to PhoneNotificationView("one", loaded = true, error = "Background timeout"),
            "two" to PhoneNotificationView("two", loaded = true, error = "Disconnected"))
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(inbox, devices, views, padding, MiuixScrollBehavior(),
                        onRefresh = { refreshes++ },
                        onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        showArchived()
        showInbox()
        compose.onNodeWithText("Device").performClick()
        compose.onNodeWithText("Home phone", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Home message").assertIsDisplayed()
        compose.onNodeWithText("Could not refresh notifications").assertDoesNotExist()
        assertEquals(0, refreshes)
    }

    @Test fun refreshFailureIsScopedToSourceAndRemainsDuringRetry() {
        var refreshing by mutableStateOf(false)
        var requested: String? = "not-called"
        val inbox = mapOf("one" to PhoneInboxDevice().snapshot(listOf(entry("one", "Travel message", now)), true, now))
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(inbox, devices,
                        mapOf("one" to PhoneNotificationView("one", loaded = true,
                            refreshing = refreshing, refreshError = "Timed out")),
                        padding, MiuixScrollBehavior(),
                        onRefresh = { requested = it; refreshing = true },
                        onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        compose.onNodeWithText("Travel phone: Timed out").assertIsDisplayed()
        compose.onNodeWithText("Device").performClick()
        compose.onNodeWithText("Home phone", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Could not refresh notifications").assertDoesNotExist()
        compose.onNodeWithText("Device").performClick()
        compose.onNodeWithText("Travel phone", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Could not refresh notifications").performClick()
        assertEquals("one", requested)
        compose.onNodeWithText("Travel phone: Timed out").assertIsDisplayed()
        compose.onNodeWithText("Travel message").assertIsDisplayed()
    }

    @Test fun sheetKeepsTimeBesideSenderAndCodeClickableBelowSource() {
        val message = entry("code", "Northbank", now).copy(
            packageName = "com.google.android.apps.messaging",
            text = "Your sign-in code is 482913. It expires in 5 minutes.",
        )
        var copied = ""
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold {
                    PhoneNotificationActions(message, sourceName = "K90", onCopyCode = { copied = it },
                        onDismissFinished = {}, onArchive = {}, onDelete = {})
                }
            }
        }
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val sender = bounds(message.title)
        val time = bounds(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(now)))
        val source = bounds("Messages on K90")
        val body = bounds(message.text)
        assertTrue(sender.right < time.left && time.center.y in sender.top..sender.bottom)
        assertTrue(source.top >= sender.bottom && body.top > source.bottom)
        assertEquals(sender.left, source.left, 1f)
        assertTrue(body.left < sender.left && body.bottom < bounds("Copy").top)
        compose.onNodeWithText(message.text, useUnmergedTree = true).performFirstLinkClick()
        compose.runOnIdle { assertEquals("482913", copied) }
    }

    @Test fun localizedCodeCopiesAsciiDigitsWhileFullCopyKeepsTheOriginalMessage() {
        val message = entry("localized", "Northbank", now).copy(text = "您的验证码是００４３２１，５分钟内有效。")
        var copied = ""
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold {
                    PhoneNotificationActions(message, onCopyCode = { copied = it }, onDismissFinished = {})
                }
            }
        }
        compose.onNodeWithText(message.text, useUnmergedTree = true).performFirstLinkClick()
        compose.runOnIdle { assertEquals("004321", copied) }
        compose.onNodeWithText("Copy", useUnmergedTree = true).performClick()
        compose.runOnIdle {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            assertEquals(message.text, clip?.getItemAt(0)?.text?.toString())
        }
    }

    @Test fun copyMessageCopiesBodyAsSensitiveWithoutChangingTheList() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val message = entry("copy", "Your verification code", now).copy(text = "Your code is 123456. Do not share it.")
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(mapOf("one" to PhoneInboxDevice().snapshot(listOf(message), true, now)),
                        devices, emptyMap(), padding, MiuixScrollBehavior(),
                        onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        messageActions("one/copy").performClick()
        compose.onNodeWithText("Copy", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Your verification code").assertIsDisplayed()
        messageActions("one/copy").assertHasClickAction()
        compose.runOnIdle {
            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
            assertNotNull(clip)
            assertEquals(message.text, clip!!.getItemAt(0).text.toString())
            assertTrue(clip.description.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"))
        }
    }
    @Test fun deletingSavedCopyRequiresConfirmationAndCancelKeepsMessage() {
        val message = entry("delete", "Remove this copy", now)
        var inbox by mutableStateOf(mapOf("one" to PhoneInboxDevice().snapshot(listOf(message), true, now)))
        var deletions = 0
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(inbox, devices, emptyMap(), padding, MiuixScrollBehavior(),
                        onDelete = { id, deleted ->
                            deletions++
                            inbox = inbox + (id to inbox.getValue(id).delete(deleted))
                        }, onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        messageActions("one/delete").performClick()
        compose.onNodeWithText("Delete", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Delete saved copy?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Remove this copy").assertIsDisplayed()
        assertEquals(0, deletions)
        messageActions("one/delete").performClick()
        compose.onNodeWithText("Delete", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.waitUntil(5_000) { deletions == 1 }
        compose.onNodeWithText("Remove this copy").assertDoesNotExist()
        showArchived()
        compose.onNodeWithText("Remove this copy").assertDoesNotExist()
    }

    @Test fun duplicateAppTitleAppearsOnlyOnceAndArchivedAlertTargetOpensArchive() {
        val message = entry("target", "Messages", now)
        var consumed = false
        compose.setContent {
            InboxTestTheme(AppSettings()) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(mapOf("one" to PhoneInboxDevice().snapshot(listOf(message), true, now).archive(message)),
                        devices, emptyMap(), padding, MiuixScrollBehavior(), target = PhoneInboxTarget("one", "target"),
                        onTargetConsumed = { consumed = true }, onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        compose.waitUntil(5_000) { consumed }
        compose.onNodeWithText("Messages on Travel phone").assertDoesNotExist()
        compose.onAllNodesWithText("Messages", substring = true).assertCountEquals(1)
        messageActions("one/target").performClick()
        compose.onNodeWithText("Travel phone", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Messages on Travel phone", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Restore", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun compactCardKeepsContentAndActionsAccessibleAtDoubleTextSize() {
        checkCompactLayout(LayoutDirection.Ltr)
    }

    @Test fun compactCardMirrorsAtDoubleTextSize() {
        checkCompactLayout(LayoutDirection.Rtl)
    }

    private fun checkCompactLayout(direction: LayoutDirection) {
        val message = entry("compact", "Delivery update", now).copy(text = "Ready to collect.")
        val source = "Messages on The phone with a longer device name"
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = 2f),
                LocalLayoutDirection provides direction,
            ) {
                InboxTestTheme(AppSettings()) {
                    Scaffold {
                        Box(Modifier.width(320.dp)) {
                            var opened by androidx.compose.runtime.remember { mutableStateOf(false) }
                            PhoneNotificationRow(message, Modifier.testTag("compact-card"),
                                onCopyCode = {}, onOpen = { opened = true })
                            if (opened) PhoneNotificationActions(message, onDismissFinished = { opened = false },
                                sourceName = "The phone with a longer device name",
                                onCopyCode = {}, onArchive = {}, onDelete = {})
                        }
                    }
                }
            }
        }
        val card = compose.onNodeWithTag("compact-card").fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Delivery update", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val body = compose.onNodeWithText("Ready to collect.", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText(source, substring = true).assertDoesNotExist()
        assertTrue("Title $title, body $body, card $card", body.top >= title.bottom)
        if (direction == LayoutDirection.Ltr) assertEquals(title.left, body.left, 1f)
        else assertEquals(title.right, body.right, 1f)
        for (bounds in listOf(title, body)) {
            assertTrue(bounds.left >= card.left && bounds.right <= card.right)
            assertTrue(bounds.top >= card.top && bounds.bottom <= card.bottom)
        }
        compose.onNodeWithText("Delivery update").performClick()
        val subtitle = compose.onNodeWithText(source, useUnmergedTree = true).assertIsDisplayed()
        val heading = compose.onNode(hasText("Delivery update") and SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.Heading), useUnmergedTree = true)
        assertTrue(heading.fetchSemanticsNode().boundsInRoot.bottom < subtitle.fetchSemanticsNode().boundsInRoot.top)
        compose.onNodeWithText("Copy", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Archive", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Delete", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test fun archivedTabOnlyShowsApprovedSourcesWithBlurOff() {
        val message = entry("one", "Archived parcel", now)
        val saved = PhoneInboxDevice().snapshot(listOf(message), true, now).archive(message)
        val sources = devices.copy(peers = devices.peers + RemotePeerUi("unknown", "Other", false, false, true))
        compose.setContent {
            InboxTestTheme(AppSettings(blurEnabled = false)) {
                Scaffold { padding ->
                    PhoneNotificationInboxScreen(mapOf("one" to saved, "unknown" to saved), sources,
                        emptyMap(), padding, MiuixScrollBehavior(), onRefresh = {}, onOpenDevices = {}, onOpenPendingEuicc = {})
                }
            }
        }
        showArchived()
        compose.onAllNodesWithText("Archived parcel").assertCountEquals(1)
        compose.onNodeWithTag("phone-notification/one/one").assertIsDisplayed()
        compose.onNodeWithTag("phone-notification/unknown/one").assertDoesNotExist()
        showInbox()
        compose.onNodeWithText("Archived parcel").assertDoesNotExist()
    }

    private fun messageActions(key: String) = compose.onNode(
        hasClickAction() and hasParent(hasTestTag("phone-notification/$key")),
    )

    private fun showArchived() {
        compose.onNodeWithText("Archived", useUnmergedTree = true).performClick()
    }

    private fun showInbox() {
        compose.onNodeWithText("Inbox", useUnmergedTree = true).performClick()
    }

}

/** Match the application's window-level menu host for isolated message rows. */
@Composable
private fun InboxTestTheme(settings: AppSettings, content: @Composable () -> Unit) {
    HyperLpaTheme(settings) { Os4MenuHost(content = content) }
}
