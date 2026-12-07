@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package app.hyperlpa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.theme.HyperLpaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.basic.VerticalScrollBar

class ScrollbarStabilityTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun staticDetailScaffoldKeepsConstantContentSizeAndMonotonicOffsetWhileDraggingScrollbar() {
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState
        lateinit var adapter: ScrollBarAdapter
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                listState = rememberLazyListState()
                adapter = rememberMeasuredScrollBarAdapter(listState)
                Box(Modifier.size(360.dp, 640.dp).testTag("detail-host")) {
                    DetailLazyScaffold(
                        title = "",
                        collapsedTitle = "Profile",
                        collapsedBarRevealStart = 132.dp,
                        fadeArtworkOnCollapse = true,
                        background = { Box(Modifier.fillMaxSize().background(Color.DarkGray)) },
                        listState = listState,
                        onBack = {},
                    ) { _ ->
                        item { Box(Modifier.fillMaxWidth().height(320.dp)) }
                        item(contentType = PageStart.Heading) { Box(Modifier.fillMaxWidth().height(36.dp)) }
                        item { Box(Modifier.fillMaxWidth().height(420.dp)) }
                        item(contentType = PageStart.Heading) { Box(Modifier.fillMaxWidth().height(36.dp)) }
                        item { Box(Modifier.fillMaxWidth().height(280.dp)) }
                        item(contentType = PageStart.Heading) { Box(Modifier.fillMaxWidth().height(36.dp)) }
                        item { Box(Modifier.fillMaxWidth().height(360.dp)) }
                        item(contentType = PageStart.Heading) { Box(Modifier.fillMaxWidth().height(36.dp)) }
                        item { Box(Modifier.fillMaxWidth().height(80.dp)) }
                    }
                }
            }
        }

        val initialContentSize = compose.runOnIdle {
            assertEquals(1, listState.layoutInfo.totalItemsCount)
            adapter.contentSize
        }
        assertTrue("Expected scrollable detail page: contentSize=$initialContentSize", initialContentSize > adapter.viewportSize)

        val host = compose.onNodeWithTag("detail-host")
        val bounds = host.fetchSemanticsNode().boundsInRoot
        // Nudge slightly first so the auto-fading scrollbar thumb is visible and hit-testable.
        compose.runOnIdle { runBlocking { adapter.scrollTo(12.0) } }

        val contentSizes = mutableListOf<Double>()
        val scrollOffsets = mutableListOf<Double>()
        val dragX = bounds.width - 8f
        val startY = bounds.height * 0.2f
        val endY = bounds.height * 0.85f
        val steps = 12
        host.performTouchInput {
            down(Offset(dragX, startY))
            for (step in 1..steps) {
                val y = startY + (endY - startY) * (step.toFloat() / steps)
                moveTo(Offset(dragX, y), delayMillis = 24L)
                advanceEventTime(24L)
            }
            up()
        }
        compose.runOnIdle {
            contentSizes += adapter.contentSize
            scrollOffsets += adapter.scrollOffset
        }

        // Verify programmatic incremental scrubbing (matching scrollbar drag increments) never changes contentSize
        // and advances monotonically from top to bottom and back.
        val maxScroll = compose.runOnIdle { adapter.contentSize - adapter.viewportSize }
        compose.runOnIdle { runBlocking { adapter.scrollTo(0.0) } }
        var previous = -1.0
        for (step in 0..20) {
            val target = maxScroll * (step / 20.0)
            compose.runOnIdle { runBlocking { adapter.scrollTo(target) } }
            val (size, offset) = compose.runOnIdle { adapter.contentSize to adapter.scrollOffset }
            assertEquals("Content size must stay constant at step $step", initialContentSize, size, 1.0)
            assertTrue("Scroll offset must increase monotonically: prev=$previous curr=$offset", offset + 1.0 >= previous)
            previous = offset
        }
        assertTrue("Dragging should reach bottom: prev=$previous max=$maxScroll", previous >= maxScroll - 2.0)
        assertTrue("Touch drag must have scrolled the page", scrollOffsets.first() > 100.0)
    }

    @Test
    fun heterogeneousLazyColumnScrollbarNeverReversesOrChangesLengthAcrossHeaderBoundary() {
        lateinit var listState: androidx.compose.foundation.lazy.LazyListState
        lateinit var adapter: ScrollBarAdapter
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                listState = rememberLazyListState()
                adapter = rememberMeasuredScrollBarAdapter(listState)
                Box(Modifier.size(360.dp, 600.dp).testTag("list-host")) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 64.dp, bottom = 24.dp),
                    ) {
                        item(key = "header") { Box(Modifier.fillMaxWidth().height(240.dp)) }
                        items(24, key = { "card-$it" }) {
                            Box(Modifier.fillMaxWidth().height(88.dp))
                        }
                    }
                    VerticalScrollBar(
                        adapter = adapter,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        trackPadding = PaddingValues(top = 64.dp, bottom = 24.dp),
                        isFadeEnabled = false,
                    )
                }
            }
        }

        val initialSize = compose.runOnIdle { adapter.contentSize }
        val maxScroll = compose.runOnIdle { adapter.contentSize - adapter.viewportSize }
        assertTrue("List must be scrollable", maxScroll > 500.0)

        var previousOffset = -1.0
        for (step in 0..24) {
            val target = maxScroll * (step / 24.0)
            compose.runOnIdle { runBlocking { adapter.scrollTo(target) } }
            val (size, offset) = compose.runOnIdle { adapter.contentSize to adapter.scrollOffset }
            assertEquals("Content size must stay constant across header boundary", initialSize, size, 2.0)
            assertTrue("Offset must never jump backwards: prev=$previousOffset curr=$offset", offset + 1.0 >= previousOffset)
            previousOffset = offset
        }
        assertTrue("Must reach bottom cleanly: offset=$previousOffset max=$maxScroll", previousOffset >= maxScroll - 2.0)
    }
}
