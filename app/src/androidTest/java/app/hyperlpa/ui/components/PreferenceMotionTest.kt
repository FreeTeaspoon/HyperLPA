package app.hyperlpa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.theme.HyperLpaTheme
import dev.hyperkit.motion.HyperMetadataRow
import dev.hyperkit.motion.InlineMetadata
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

class PreferenceMotionTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun changingLazyGroupMembershipKeepsExitsAndDoesNotReplayExistingRows() {
        val entries = mutableStateOf(listOf("first"))
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                val rows = rememberRevealList(entries.value) { it }
                LazyColumn {
                    if (rows.entries.isNotEmpty()) {
                        item("heading") { rows.Group { Box(Modifier.size(32.dp).testTag("heading")) } }
                    }
                    lazyGroup(rows.entries, key = { it }, contentType = "fixture",
                        rowModifier = { Modifier }, wrapRow = { name, content -> rows.Row(name, content = content) },
                    ) { name -> Box(Modifier.size(48.dp).testTag(name)) }
                    item("end") { Box(Modifier.size(16.dp).testTag("end")) }
                }
            }
        }
        val end = compose.onNodeWithTag("end")
        val first = compose.onNodeWithTag("first")
        val initialTop = first.getUnclippedBoundsInRoot().top
        val initialEnd = end.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { entries.value = listOf("first", "second") }
        compose.mainClock.advanceTimeBy(80)
        val during = end.getUnclippedBoundsInRoot().top
        compose.mainClock.advanceTimeBy(600)
        assertTrue(during > initialEnd && during < end.getUnclippedBoundsInRoot().top)
        assertEquals(initialTop, first.getUnclippedBoundsInRoot().top)

        compose.runOnIdle { entries.value = emptyList() }
        compose.mainClock.advanceTimeBy(80)
        compose.onNodeWithTag("heading").assertExists()
        first.assertExists()
        compose.runOnIdle { entries.value = listOf("first") }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("second").assertDoesNotExist()
        assertEquals(initialEnd, end.getUnclippedBoundsInRoot().top)

        compose.runOnIdle { entries.value = emptyList() }
        compose.mainClock.advanceTimeBy(600)
        first.assertDoesNotExist()
        compose.onNodeWithTag("heading").assertDoesNotExist()
    }

    @Test
    fun metadataCanReverseAnExitWithoutReplayingItsNeighbor() {
        val date = mutableStateOf<String?>("Monday")
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                Column {
                    InlineMetadata("Work") { Text(it, Modifier.testTag("tag")) }
                    InlineMetadata(date.value) { Text(it) }
                }
            }
        }
        val tag = compose.onNodeWithTag("tag")
        val original = tag.getUnclippedBoundsInRoot()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { date.value = null }
        compose.mainClock.advanceTimeBy(64)
        // Retain the drawing while removing the outgoing value from accessibility.
        compose.onNodeWithText("Monday", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Monday").assertDoesNotExist()
        compose.runOnIdle { date.value = "Friday" }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Friday").assertIsDisplayed()
        compose.onNodeWithText("Monday", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(original, tag.getUnclippedBoundsInRoot())
        compose.runOnIdle { date.value = null }
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Friday").assertDoesNotExist()
    }

    @Test
    fun tallerTrailingSlotMovesTheFollowingRowInBothDirectionsWithoutBlur() {
        val trailing = mutableStateOf<String?>(null)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                Column {
                    HyperMetadataRow(
                        leading = "label",
                        trailing = trailing.value,
                        leadingContent = { _, _ -> Box(Modifier.size(16.dp).testTag("leading")) },
                        trailingContent = { Box(Modifier.size(48.dp)) },
                    )
                    Box(Modifier.size(8.dp).testTag("following"))
                }
            }
        }
        fun top() = compose.onNodeWithTag("following").getUnclippedBoundsInRoot().top
        val short = top()
        val start = compose.onNodeWithTag("leading").getUnclippedBoundsInRoot().left
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { trailing.value = "detail" }
        compose.mainClock.advanceTimeBy(112)
        val opening = top()
        compose.mainClock.advanceTimeBy(600)
        val tall = top()
        assertTrue("opening: $short, $opening, $tall", short < opening && opening < tall)
        assertEquals(start, compose.onNodeWithTag("leading").getUnclippedBoundsInRoot().left)
        compose.runOnIdle { trailing.value = null }
        compose.mainClock.advanceTimeBy(80)
        val closing = top()
        assertTrue("closing: $tall, $closing, $short", short < closing && closing < tall)
        compose.mainClock.advanceTimeBy(600)
        assertEquals(short, top())
    }

    @Test
    fun datePickerKeepsItsHeaderAndWheelOutsideTheTextMotionHook() {
        val renderedByHook = mutableSetOf<String>()
        val initial = LocalDate.of(2030, 6, 15)
        compose.setContent {
            MiuixTheme {
                CompositionLocalProvider(LocalPlainTextMotion provides { text, modifier, _, content ->
                    renderedByHook += text
                    content(text, modifier)
                }) {
                    Scaffold {
                        Text("Animated sibling")
                        MiuixDatePickerDialog(
                            show = true,
                            initialDate = initial,
                            minimumDate = initial.minusYears(1),
                            maximumDate = initial.plusYears(1),
                            title = "Custom reminder date",
                            cancelText = "Cancel",
                            confirmText = "Confirm date",
                            onDismissRequest = {},
                            onDateSelected = {},
                        )
                    }
                }
            }
        }

        compose.onNodeWithText("Custom reminder date", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("2030", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(setOf("Animated sibling"), renderedByHook) }
    }

    @Test
    fun blurFadesPastBothSidesOfAnUnchangedLabelSize() {
        val label = mutableStateOf("old")
        val blurEnabled = mutableStateOf(true)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = blurEnabled.value)) {
                Box(
                    Modifier.size(width = 160.dp, height = 100.dp).background(Color.White).testTag("blur fixture"),
                    contentAlignment = Alignment.Center,
                ) {
                    PreferenceTextMotion(label.value, Modifier, TextAlign.Center) { _, modifier ->
                        Box(modifier.size(width = 32.dp, height = 24.dp).background(Color.Black))
                    }
                }
            }
        }
        val fixture = compose.onNodeWithTag("blur fixture")
        val resting = fixture.captureToImage().toPixelMap()
        val middle = resting.height / 2
        val left = resting.width * 3 / 8
        val right = resting.width * 5 / 8
        assertEquals(1f, resting[left, middle].luminance(), 0.02f)
        assertEquals(1f, resting[right, middle].luminance(), 0.02f)

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { label.value = "new" }
        compose.mainClock.advanceTimeBy(128)
        val blurred = fixture.captureToImage().toPixelMap()

        assertTrue("The blur should extend past the left edge", blurred[left, middle].luminance() < 0.97f)
        assertTrue("The blur should extend past the right edge", blurred[right, middle].luminance() < 0.97f)
        assertEquals(1f, blurred[0, middle].luminance(), 0.02f)
        assertEquals(1f, blurred[blurred.width - 1, middle].luminance(), 0.02f)

        compose.runOnIdle { blurEnabled.value = false }
        compose.mainClock.advanceTimeByFrame()
        val sharp = fixture.captureToImage().toPixelMap()
        assertEquals(1f, sharp[left, middle].luminance(), 0.02f)
        assertEquals(1f, sharp[right, middle].luminance(), 0.02f)
    }

    @Test
    fun expansionWithBlurOffStillFadesAndMovesTheFollowingRow() =
        checkSharpExpansion(blurRequested = true, blurEnabled = false)

    @Test
    fun plainDisclosureStaysSharpWhenBlurEffectsAreOn() =
        checkSharpExpansion(blurRequested = false, blurEnabled = true)

    private fun checkSharpExpansion(blurRequested: Boolean, blurEnabled: Boolean) {
        val expanded = mutableStateOf(false)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = blurEnabled)) {
                Column(Modifier.width(160.dp).background(Color.White).testTag("expansion fixture")) {
                    PreferenceExpansion(visible = expanded.value, blur = blurRequested) {
                        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.size(width = 32.dp, height = 24.dp).background(Color.Black))
                        }
                    }
                    Box(Modifier.size(24.dp).testTag("following row"))
                }
            }
        }
        val followingRow = compose.onNodeWithTag("following row")
        val closed = followingRow.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { expanded.value = true }
        compose.mainClock.advanceTimeBy(96)
        val moving = followingRow.getUnclippedBoundsInRoot().top
        val fixture = compose.onNodeWithTag("expansion fixture").captureToImage().toPixelMap()
        val sampleY = fixture.width / 16
        val center = fixture[fixture.width / 2, sampleY].luminance()
        assertTrue("The sharp content should still fade in", center in 0.05f..0.95f)
        assertEquals(1f, fixture[fixture.width * 3 / 8, sampleY].luminance(), 0.02f)
        assertEquals(1f, fixture[fixture.width * 5 / 8, sampleY].luminance(), 0.02f)

        compose.mainClock.advanceTimeBy(500)
        assertTrue(moving > closed && moving < followingRow.getUnclippedBoundsInRoot().top)
    }

    @Test
    fun retargetedTextOnlyExposesTheCurrentLabel() {
        val label = mutableStateOf("English")
        compose.setContent {
            CompositionLocalProvider(LocalPlainTextMotion provides { text, modifier, alignment, content ->
                PreferenceTextMotion(text, modifier, alignment, content)
            }) {
                Text(label.value)
            }
        }
        compose.onNodeWithText("English").assertExists()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { label.value = "简体中文" }
        compose.mainClock.advanceTimeBy(96)
        compose.onNodeWithText("English").assertDoesNotExist()
        compose.onNodeWithText("简体中文").assertExists()

        compose.runOnIdle { label.value = "System" }
        compose.mainClock.advanceTimeBy(96)
        compose.onNodeWithText("简体中文").assertDoesNotExist()
        compose.onNodeWithText("System").assertExists()

        compose.mainClock.advanceTimeBy(480)
        compose.onNodeWithText("System").assertExists()
    }

    @Test
    fun collapsingADisclosureAfterScrollingRepositionsThePageGradually() {
        val expanded = mutableStateOf(true)
        compose.setContent {
            LazyColumn(Modifier.size(width = 160.dp, height = 240.dp), overscrollEffect = null) {
                item { Box(Modifier.size(64.dp)) }
                item {
                    PreferenceExpansion(visible = expanded.value) {
                        Box(Modifier.size(width = 64.dp, height = 128.dp))
                    }
                }
                mutationItem("following row", animatePlacement = false) {
                    Box(Modifier.size(64.dp).testTag("next row"))
                }
                item { Box(Modifier.size(width = 64.dp, height = 180.dp).testTag("static row")) }
            }
        }

        val list = compose.onNode(hasScrollAction())
        list.performTouchInput {
            down(Offset(width * .5f, height * .65f))
            repeat(6) { moveBy(Offset(0f, -height * .03f), delayMillis = 60) }
            advanceEventTime(150)
            up()
        }
        val nextRow = compose.onNodeWithTag("next row")
        val staticRow = compose.onNodeWithTag("static row")
        val before = nextRow.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { expanded.value = false }
        compose.mainClock.advanceTimeBy(128)
        val duringBounds = nextRow.getUnclippedBoundsInRoot()
        val during = duringBounds.top
        assertEquals(staticRow.getUnclippedBoundsInRoot().top, duringBounds.bottom)
        compose.mainClock.advanceTimeBy(1000)
        val after = nextRow.getUnclippedBoundsInRoot().top

        assertTrue("The next row should move during the collapse", during < before)
        assertTrue("The next row should continue moving after the sampled frame", after < during)
    }

    @Test
    fun wrappedLabelsResizeGraduallyDuringTheCrossfade() {
        val shortLabel = "A short summary"
        val longLabel = "A longer summary that wraps across several lines in a narrow preference row"
        val label = mutableStateOf(shortLabel)
        compose.setContent {
            MiuixTheme {
                CompositionLocalProvider(LocalPlainTextMotion provides { text, modifier, alignment, content ->
                    PreferenceTextMotion(text, modifier, alignment, content)
                }) {
                    Column(Modifier.width(160.dp)) {
                        Text(label.value)
                        Box(Modifier.width(24.dp).height(24.dp).testTag("next row"))
                    }
                }
            }
        }
        fun rowTop() = compose.onNodeWithTag("next row").getUnclippedBoundsInRoot().top

        val shortHeight = rowTop()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { label.value = longLabel }
        compose.mainClock.advanceTimeBy(64)
        val incomingTallHeight = rowTop()
        compose.mainClock.advanceTimeBy(500)
        val tallHeight = rowTop()

        compose.runOnIdle { label.value = shortLabel }
        compose.mainClock.advanceTimeBy(64)
        val incomingShortHeight = rowTop()
        compose.mainClock.advanceTimeBy(500)

        assertTrue(tallHeight > shortHeight)
        assertTrue(incomingTallHeight > shortHeight && incomingTallHeight < tallHeight)
        assertTrue(incomingShortHeight > shortHeight && incomingShortHeight < tallHeight)
        assertEquals(shortHeight, rowTop())
    }

    @Test
    fun emptyStateActionRemainsCenteredWhenLabelWidthsDiffer() {
        val action = mutableStateOf("Open devices")
        compose.setContent {
            MiuixTheme {
                CompositionLocalProvider(LocalPlainTextMotion provides { text, modifier, alignment, content ->
                    PreferenceTextMotion(text, modifier, alignment, content)
                }) {
                    EmptyState(title = "No notifications", message = "", actionText = action.value, onAction = {})
                }
            }
        }
        fun actionCenter(label: String): Float {
            val bounds = compose.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
            return (bounds.left.value + bounds.right.value) / 2f
        }

        val center = actionCenter("Open devices")
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { action.value = "Inbox" }
        compose.mainClock.advanceTimeBy(96)
        assertEquals(center, actionCenter("Inbox"), 1f)
        compose.mainClock.advanceTimeBy(480)
        assertEquals(center, actionCenter("Inbox"), 1f)
    }
}
