package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.components.ProfileArtworkState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileMetadataMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun firstTagAndLastTagMoveFollowingContentGradually() = checkHeader(true)
    @Test fun firstDateAndLastDateMoveFollowingContentGradually() = checkHeader(false)

    private fun checkHeader(tag: Boolean) {
        val visible = mutableStateOf(false)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = tag)) {
                Column {
                    ProfileHeroMetadataRow(
                        if (tag && visible.value) listOf("Work") else emptyList(),
                        "Jun 12, 2030".takeIf { !tag && visible.value },
                        {}, {},
                    )
                    Box(Modifier.size(20.dp).testTag("following"))
                }
            }
        }
        fun top() = compose.onNodeWithTag("following").getUnclippedBoundsInRoot().top
        val empty = top()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { visible.value = true }
        compose.mainClock.advanceTimeBy(80)
        val opening = top()
        compose.mainClock.advanceTimeBy(600)
        val full = top()
        assertTrue("opening: $empty, $opening, $full", empty < opening && opening < full)
        compose.runOnIdle { visible.value = false }
        compose.mainClock.advanceTimeBy(80)
        val closing = top()
        assertTrue("closing: $full, $closing, $empty", empty < closing && closing < full)
        compose.runOnIdle { visible.value = true }
        compose.mainClock.advanceTimeBy(600)
        assertEquals(full, top())
        compose.runOnIdle { visible.value = false }
        compose.mainClock.advanceTimeBy(600)
        assertEquals(empty, top())
    }

    @Test fun dateAndOverflowRetargetWithoutChangingHeaderHeight() {
        val date = mutableStateOf<String?>(null)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                Column {
                    ProfileHeroMetadataRow(listOf("Home", "Work"), date.value, {}, {})
                    Box(Modifier.size(20.dp).testTag("following"))
                }
            }
        }
        val following = compose.onNodeWithTag("following")
        val initial = following.getUnclippedBoundsInRoot()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { date.value = "Jun 12, 2030" }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Work", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Jun 12, 2030", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(initial, following.getUnclippedBoundsInRoot())
        compose.runOnIdle { date.value = null }
        compose.mainClock.advanceTimeBy(80)
        compose.runOnIdle { date.value = "Sep 18, 2030" }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Sep 18, 2030", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(initial, following.getUnclippedBoundsInRoot())
    }

    @Test fun homeSizeLabelFollowsFooterWithoutDuplication() {
        val profile = ProfileInfo(
            iccid = "8900000000000001042", name = "Test", nickname = "", isdPAid = "",
            providerName = "Example", state = ProfileState.DISABLED, profileClass = ProfileClass.OPERATIONAL,
            estimatedBytes = 128L * 1024,
        )
        val tags = mutableStateOf(emptySet<String>())
        val settings = AppSettings(showProfileTagsOnHome = true, showProfileSizeOnHome = true)
        compose.setContent {
            HyperLpaTheme(settings) {
                ProfileCard(profile.copy(tags = tags.value), ProfileArtworkState(null, ready = true),
                    HyperLpaUiState(settings = settings), true, {}, {}, {}, preview = true)
            }
        }
        fun sizeTop() = compose.onNodeWithText("128 KiB", useUnmergedTree = true).getUnclippedBoundsInRoot().top
        val start = sizeTop()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { tags.value = setOf("Work") }
        compose.mainClock.advanceTimeBy(112)
        val middle = sizeTop()
        compose.mainClock.advanceTimeBy(600)
        val end = sizeTop()
        assertTrue("size position: $start, $middle, $end", start < middle && middle < end)
        compose.runOnIdle { tags.value = emptySet() }
        compose.mainClock.advanceTimeBy(600)
        assertEquals(start, sizeTop())
    }
}
