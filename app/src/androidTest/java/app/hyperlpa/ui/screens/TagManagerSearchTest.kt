package app.hyperlpa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.components.rememberRevealList
import app.hyperlpa.ui.components.rememberRowReorder
import app.hyperlpa.ui.components.revealingPreferenceGroup
import kotlin.math.abs
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TagManagerSearchTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun glassSearchFiltersTagsAndProfilesAndClearsBoth() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                TagManagerScreen(
                    profiles = listOf(
                        profile("test-travel", "Travel eSIM", "Holiday"),
                        profile("test-work", "Work eSIM", "Business"),
                    ),
                    onBack = {},
                    onSetTags = { _, _ -> },
                )
            }
        }

        compose.onNodeWithText("Work eSIM").assertIsDisplayed()
        val search = compose.onNode(hasSetTextAction())
        search.assertDoesNotExist()
        compose.onNodeWithContentDescription("Search tags or profiles").performClick()
        search.assertIsFocused().performTextInput("holiday")
        compose.onNodeWithText("Travel eSIM").assertIsDisplayed()
        compose.onNodeWithText("Work eSIM").assertDoesNotExist()
        compose.onNodeWithText("Business", substring = true).assertDoesNotExist()

        search.performImeAction()
        compose.onNodeWithText("Travel eSIM").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear").performClick()
        compose.onNodeWithText("Work eSIM").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear").assertDoesNotExist()
        search.performTextInput("business")
        compose.onAllNodesWithText("Business")[0].performClick()
        search.assertDoesNotExist()
        compose.onNodeWithText("Work eSIM").assertIsDisplayed()
        compose.onNodeWithText("Travel eSIM").assertDoesNotExist()
        compose.onNodeWithContentDescription("Clear").performClick()
        compose.onNodeWithText("Travel eSIM").assertIsDisplayed()
    }

    @Test
    fun filteringThirteenProfilesPlacesTheLastMatchImmediatelyAndClearingExpandsThem() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                TagManagerScreen(
                    profiles = List(12) { profile("work-$it", "Office SIM $it", "Business") } +
                        profile("travel", "Trip SIM", "Holiday"),
                    onBack = {},
                    onSetTags = { _, _ -> },
                )
            }
        }
        val heading = compose.onNodeWithText("Profiles")
        val initial = heading.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false
        compose.onAllNodesWithText("Holiday")[0].performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Office SIM 0").assertDoesNotExist()
        compose.onNodeWithText("Trip SIM").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(64)
        val during = heading.getUnclippedBoundsInRoot().top
        compose.mainClock.advanceTimeBy(650)
        compose.onNodeWithText("Office SIM 0").assertDoesNotExist()
        assertTrue(heading.getUnclippedBoundsInRoot().top < during && during < initial)

        compose.onNodeWithContentDescription("Clear").performClick()
        compose.mainClock.advanceTimeBy(80)
        val reopening = heading.getUnclippedBoundsInRoot().top
        compose.mainClock.advanceTimeBy(650)
        compose.onNodeWithText("Office SIM 0").assertIsDisplayed()
        assertTrue(heading.getUnclippedBoundsInRoot().top > reopening)
    }

    @Test
    fun selectingOneTagDropsDiscardedRowsEvenWithTwoMatchingProfiles() {
        val profiles = listOf(profile("first", "First match", "Travel")) +
            List(12) { profile("other-$it", "Other SIM $it", "Work") } +
            profile("last", "Last match", "Travel")
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                TagManagerScreen(profiles, onBack = {}, onSetTags = { _, _ -> })
            }
        }
        compose.mainClock.autoAdvance = false
        repeat(2) {
            compose.onAllNodesWithText("Travel")[0].performClick()
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithText("First match").assertIsDisplayed()
            compose.onNodeWithText("Last match").assertIsDisplayed()
            compose.onNodeWithText("Other SIM", substring = true).assertDoesNotExist()
            compose.mainClock.advanceTimeBy(150)
            compose.onNodeWithText("Other SIM", substring = true).assertDoesNotExist()
            compose.onNodeWithContentDescription("Clear").performClick()
            compose.mainClock.advanceTimeBy(96)
        }
    }

    @Test
    fun retainedTagsSlideOnTheirFirstReorder() {
        val entries = mutableStateOf(listOf("Work", "Travel"))
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                val rows = rememberRevealList(entries.value) { it }
                val reorder = rememberRowReorder(entries.value)
                val state = rememberLazyListState()
                LazyColumn(Modifier.size(180.dp), state = state) {
                    revealingPreferenceGroup(rows, state, "tag", key = { it }, reorder = reorder) {
                        Box(Modifier.fillMaxWidth().height(60.dp).testTag(it))
                    }
                }
            }
        }
        fun top() = compose.onNodeWithTag("Work").getUnclippedBoundsInRoot().top
        val start = top()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { entries.value = entries.value.reversed() }
        compose.mainClock.advanceTimeBy(96)
        val middle = top()
        compose.mainClock.advanceTimeBy(600)
        val end = top()
        assertTrue("tag position: $start, $middle, $end", start < middle && middle < end)
    }

    @Test
    fun bottomCornerAndFillStaySolidWhenReversingAFilter() {
        val entries = mutableStateOf(listOf("kept", "filtered"))
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                val rows = rememberRevealList(entries.value) { it }
                val state = rememberLazyListState()
                LazyColumn(Modifier.size(180.dp).background(Color.Magenta).testTag("list"), state = state) {
                    revealingPreferenceGroup(rows, state, "profile", key = { it }) {
                        Box(Modifier.fillMaxWidth().height(60.dp))
                    }
                    item { Box(Modifier.size(1.dp).testTag("end")) }
                }
            }
        }
        // Compare the same strip of pixels relative to the moving bottom of the card.
        fun edgePixels(): List<Color> {
            val pixels = compose.onNodeWithTag("list").captureToImage().toPixelMap()
            val end = compose.onNodeWithTag("end").getUnclippedBoundsInRoot().top -
                compose.onNodeWithTag("list").getUnclippedBoundsInRoot().top
            val (left, bottom) = with(compose.density) { 12.dp.roundToPx() to (end.roundToPx() - 6.dp.roundToPx()) }
            return (-2..2).flatMap { dy -> (0..pixels.width / 3).map { x -> pixels[left + x, bottom + dy] } }
        }

        val reference = edgePixels()
        assertTrue(reference.distinct().size > 1)
        fun assertStableEdge() {
            // Green measures the card's coverage against the magenta background.
            // Allow two 8-bit levels for GPU antialiasing at fractional coverage.
            val error = reference.zip(edgePixels()).maxOf { (rest, moving) -> abs(rest.green - moving.green) }
            assertTrue("Maximum change in edge coverage was $error", error <= 2.01f / 255f)
        }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { entries.value = listOf("kept") }
        compose.mainClock.advanceTimeBy(128)
        assertStableEdge()
        compose.runOnIdle { entries.value = listOf("kept", "filtered") }
        compose.mainClock.advanceTimeBy(80)
        assertStableEdge()
    }

    private fun profile(id: String, name: String, tag: String) = ProfileInfo(
        iccid = id,
        state = ProfileState.DISABLED,
        name = name,
        nickname = "",
        providerName = "",
        isdPAid = "",
        profileClass = ProfileClass.OPERATIONAL,
        tags = setOf(tag),
    )
}
