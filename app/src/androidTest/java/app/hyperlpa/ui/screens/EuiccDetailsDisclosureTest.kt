package app.hyperlpa.ui.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EuiccDetailsDisclosureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun keysAndPolicyDisclosesDetailsAndUpdatesTheClickAction() {
        val settings = AppSettings(blurEnabled = false)
        compose.setContent {
            HyperLpaTheme(settings) {
                EuiccDetailsScreen(
                    info = EuiccInfo(eid = "89049032000000000000000000000000", signingKeyIds = setOf("test-key")),
                    cardName = null,
                    reader = null,
                    installedProfileCount = 0,
                    enabledProfileCount = 0,
                    discoveredSmdpAddresses = emptyList(),
                    settings = settings,
                    onBack = {},
                    onSetCardName = {},
                    onReset = {},
                    onSetDefaultSmdpAddress = {},
                    onDiscoverProfiles = {},
                    onUseDiscoveredAddress = {},
                )
            }
        }

        val title = "Keys and policy"
        val details = "Signing key IDs (1)"
        val scroller = compose.onNode(hasScrollAction())
        val row = compose.onNodeWithText(title)

        scroller.performScrollToNode(hasText(title))
        assertEquals("Show more", row.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        compose.onNodeWithText(details).assertDoesNotExist()

        row.performClick()
        assertEquals("Show less", row.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        scroller.performScrollToNode(hasText(details))
        compose.onNodeWithText(details).assertIsDisplayed()

        scroller.performScrollToNode(hasText(title))
        row.performClick()
        assertEquals("Show more", row.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        compose.onNodeWithText(details).assertDoesNotExist()
    }
}
