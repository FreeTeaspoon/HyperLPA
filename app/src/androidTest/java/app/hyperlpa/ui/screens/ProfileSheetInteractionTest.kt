package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold

class ProfileSheetInteractionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun readerSwitchInList() = readerSwitch(ProfileLayout.LIST, blur = true)
    @Test fun readerSwitchInGrid() = readerSwitch(ProfileLayout.WATERFALL, blur = false)

    private fun readerSwitch(layout: ProfileLayout, blur: Boolean) {
        val readers = listOf("Alpha", "Second fixture reader", "Third").map { ReaderInfo(it, it, ReaderKind.OMAPI) }
        var lpa by mutableStateOf(LpaRepositoryState(readers = readers, selectedReaderId = readers.first().id, initialized = true))
        val settings = AppSettings(profileLayout = layout, blurEnabled = blur, showReaderSelectorOnHome = true)
        var selections = 0
        compose.setContent {
            HyperLpaTheme(settings) {
                Scaffold {
                    ProfilesScreen(
                        state = HyperLpaUiState(settingsLoaded = true, settings = settings, lpa = lpa, profileEnrichmentReady = true),
                        contentPadding = PaddingValues(top = 120.dp),
                        scrollBehavior = MiuixScrollBehavior(),
                        bluetoothReaderState = BluetoothReaderUiState(false, false, false, false),
                        onSearchChange = {}, onResolveReaderAccess = {}, onOpenEuiccDetails = {},
                        onSelectReader = { id ->
                            selections++
                            lpa = lpa.copy(operation = LpaOperation.Connecting(id, id))
                        },
                        onOpenProfile = {}, onEnableChange = { _, _ -> }, onSetPinned = { _, _ -> },
                        onRename = { _, _ -> }, onRefresh = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Active reader", ignoreCase = true).performClick()
        compose.onNodeWithText("Third").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Second fixture reader").performClick()
        compose.mainClock.advanceTimeBy(48)
        val panelItem = compose.onNodeWithText("Third", useUnmergedTree = true)
        val exiting = panelItem.getUnclippedBoundsInRoot()
        assertTrue("Closing menu lost its anchor: $exiting", exiting.top > 80.dp && exiting.right > 80.dp)
        compose.runOnIdle {
            assertEquals(1, selections)
            lpa = lpa.copy(operation = LpaOperation.Idle, selectedReaderId = readers[1].id)
        }
        compose.mainClock.advanceTimeBy(48)
        val settling = panelItem.getUnclippedBoundsInRoot()
        assertTrue("Menu jumped during reconnection: $settling", settling.top > 80.dp && settling.right > 80.dp)
        assertTrue("The closing panel should move towards the reader row", settling != exiting)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Third", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Second fixture reader").assertIsDisplayed()
    }

    @Test fun addingTagsInTheDialogKeepsThemInTheDraftUntilSaved() {
        var saved by mutableStateOf(setOf("Work"))
        var open by mutableStateOf(true)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                Scaffold {
                    ProfileTagsSheet(open, "Profile tags", saved, setOf("Travel"), onCancel = { open = false },
                        onSave = { saved = it; open = false })
                }
            }
        }
        val input = compose.onNode(hasSetTextAction())
        val addTag = compose.onNodeWithText("Add tag")
        val add = compose.onNodeWithText("Add")
        input.assertDoesNotExist()
        addTag.performClick()
        input.performTextInput("Discarded")
        compose.onNodeWithText("Cancel").performClick()
        input.assertDoesNotExist()
        compose.onNodeWithText("Discarded").assertDoesNotExist()

        addTag.performClick()
        input.performTextInput("Home, work")
        add.performClick()
        input.assertDoesNotExist()
        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onNodeWithContentDescription("Cancel").performClick()
        addTag.assertDoesNotExist()
        compose.runOnIdle { assertEquals(setOf("Work"), saved); open = true }
        compose.onNodeWithText("Home").assertDoesNotExist()
        compose.onNodeWithText("Travel").performClick()
        addTag.performClick()
        input.performTextInput("Home, work")
        add.performClick()
        input.assertDoesNotExist()
        compose.onNodeWithContentDescription("Save").performClick()
        compose.runOnIdle { assertEquals(setOf("Work", "Home", "Travel"), saved) }
    }
}
