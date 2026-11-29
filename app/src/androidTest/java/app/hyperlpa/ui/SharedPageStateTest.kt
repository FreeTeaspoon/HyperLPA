package app.hyperlpa.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.components.*
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text

class SharedPageStateTest {
    @get:Rule val compose = createComposeRule()

    @Test fun ordinaryPageOverscrollsWhileDraggedAndReturnsOnRelease() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DetailLazyScaffold(title = "Settings", onBack = {}) {
                    item { Text("Scroll fixture") }
                }
            }
        }
        val row = compose.onNodeWithText("Scroll fixture")
        val restingTop = row.getUnclippedBoundsInRoot().top
        compose.onNode(hasScrollAction()).performTouchInput {
            down(Offset(width * .5f, height * .4f))
            repeat(8) { moveBy(Offset(0f, height * .025f), delayMillis = 32) }
        }
        assertTrue(row.getUnclippedBoundsInRoot().top > restingTop)
        compose.onNode(hasScrollAction()).performTouchInput { up() }
        compose.waitUntil(timeoutMillis = 5_000) { row.getUnclippedBoundsInRoot().top == restingTop }
    }

    @Test fun initialLoadingRejectsPullAndKeepsLoader() {
        var requests = 0
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DetailLazyScaffold(title = "History", onBack = {}, onRefresh = { requests++ },
                    pageState = PageStateKind.LOADING,
                    pageStateContent = { LoadingState("Loading fixture", Modifier.fillMaxSize()) }) {}
            }
        }
        compose.onRoot().performTouchInput { swipeDown(startY = height * .35f, endY = height * .85f, durationMillis = 700) }
        compose.onNodeWithText("Loading fixture").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, requests) }
    }

    @Test fun retryOwnsRecoveryAndPullToRefreshResumesWhenContentLoads() {
        val state = mutableStateOf(PageStateKind.ERROR)
        val refreshing = mutableStateOf(false)
        var pulls = 0
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DetailLazyScaffold(
                    title = "History",
                    onBack = {},
                    onRefresh = { pulls++; refreshing.value = true },
                    isRefreshing = refreshing.value,
                    pageState = state.value,
                    refreshOnError = false,
                    pageStateContent = { kind ->
                        if (kind == PageStateKind.LOADING) {
                            LoadingState("Loading fixture", Modifier.fillMaxSize())
                        } else {
                            ErrorState(
                                title = "Device unavailable",
                                message = "Timed out",
                                actionText = "Retry",
                                onAction = {
                                    state.value = PageStateKind.LOADING
                                    refreshing.value = true
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    },
                ) { item { Text("History entry") } }
            }
        }
        fun pullDown() = compose.onRoot().performTouchInput {
            swipeDown(startY = height * .28f, endY = height * .9f, durationMillis = 700)
        }

        pullDown()
        compose.runOnIdle { assertEquals(0, pulls) }
        compose.onNodeWithText("Retry").performClick()
        compose.onNodeWithText("Loading fixture").assertIsDisplayed()
        compose.onNodeWithText("Refreshing...").assertIsNotDisplayed()

        compose.runOnIdle {
            state.value = PageStateKind.CONTENT
            refreshing.value = false
        }
        pullDown()
        compose.onNodeWithText("History entry").assertIsDisplayed()
        compose.onNodeWithText("Refreshing...").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(1, pulls)
            state.value = PageStateKind.ERROR
        }
        compose.onNodeWithText("Retry").assertIsDisplayed()
        compose.onNodeWithText("Refreshing...").assertIsNotDisplayed()
    }

    @Test fun refreshingDoesNotBlockVerticalScrolling() {
        val list = LazyListState()
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DetailLazyScaffold(title = "History", onBack = {}, listState = list,
                    isRefreshing = true, onRefresh = {}) {
                    items(80, key = { it }) { index -> Text("History entry $index") }
                }
            }
        }
        compose.onNodeWithText("Refreshing...").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performTouchInput {
            swipeUp(startY = height * .8f, endY = height * .35f, durationMillis = 500)
        }
        compose.runOnIdle { assertTrue(list.firstVisibleItemIndex > 0) }
    }

    @Test fun deepPullAndPendingRefreshFitAboveMessageAndKeepSingleRequest() {
        var requests = 0
        val refreshing = mutableStateOf(false)
        val animatedLabels = mutableSetOf<String>()
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                CompositionLocalProvider(LocalPlainTextMotion provides { text, modifier, alignment, content ->
                    SideEffect { animatedLabels += text }
                    PreferenceTextMotion(text, modifier, alignment, content)
                }) {
                    DetailLazyScaffold(title = "History", onBack = {}, isRefreshing = refreshing.value,
                        onRefresh = { if (!refreshing.value) { requests++; refreshing.value = true } },
                        pageState = PageStateKind.EMPTY,
                        pageStateContent = { EmptyState("No messages", "Choose a source", Modifier.fillMaxSize()) }) {}
                }
            }
        }
        fun assertCentered(label: SemanticsNodeInteraction) {
            val results = mutableListOf<TextLayoutResult>()
            label.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout -> getLayout(results) }
            val layout = results.single()
            val lineCenter = (layout.getLineLeft(0) + layout.getLineRight(0)) / 2f
            assertEquals(layout.size.width / 2f, lineCenter, 1f)
        }

        val message = compose.onNodeWithText("No messages")
        val restingTop = message.getUnclippedBoundsInRoot().top
        compose.onRoot().performTouchInput {
            down(Offset(width * .5f, height * .35f))
            repeat(10) { moveBy(Offset(0f, height * .045f), delayMillis = 60) }
        }
        message.assertIsDisplayed()
        val releaseLabel = compose.onNodeWithText("Release to refresh")
        releaseLabel.assertIsDisplayed()
        assertCentered(releaseLabel)
        val releaseBounds = releaseLabel.getUnclippedBoundsInRoot()
        assertTrue(releaseBounds.bottom < message.getUnclippedBoundsInRoot().top)
        compose.onRoot().performTouchInput { up() }
        message.assertIsDisplayed()
        val refreshingLabel = compose.onNodeWithText("Refreshing...")
        refreshingLabel.assertIsDisplayed()
        assertCentered(refreshingLabel)
        val refreshingBounds = refreshingLabel.getUnclippedBoundsInRoot()
        assertEquals(releaseBounds.left, refreshingBounds.left)
        assertEquals(releaseBounds.right, refreshingBounds.right)
        assertTrue(refreshingBounds.bottom < message.getUnclippedBoundsInRoot().top)
        compose.runOnIdle {
            assertEquals(1, requests)
            assertTrue("Page text should still use text motion", "No messages" in animatedLabels)
            assertFalse("Refresh labels should skip text motion", "Release to refresh" in animatedLabels)
            assertFalse("Refresh labels should skip text motion", "Refreshing..." in animatedLabels)
        }
        compose.onRoot().performTouchInput { swipeDown(startY = height * .35f, endY = height * .85f, durationMillis = 700) }
        compose.runOnIdle { assertEquals(1, requests); refreshing.value = false }
        message.assertIsDisplayed()
        assertEquals(restingTop, message.getUnclippedBoundsInRoot().top)
    }

    @Test fun refreshHeaderReservesSpaceAboveFirstRow() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DetailLazyScaffold(title = "History", onBack = {}, onRefresh = {}) {
                    item { Text("History entry") }
                }
            }
        }
        val row = compose.onNodeWithText("History entry")
        val restingTop = row.getUnclippedBoundsInRoot().top
        compose.onNode(hasScrollAction()).performTouchInput {
            down(Offset(width * .5f, height * .35f))
            repeat(10) { moveBy(Offset(0f, height * .045f), delayMillis = 60) }
        }
        val releaseLabel = compose.onNodeWithText("Release to refresh")
        releaseLabel.assertIsDisplayed()
        assertTrue(releaseLabel.getUnclippedBoundsInRoot().bottom <= row.getUnclippedBoundsInRoot().top)
        compose.onNode(hasScrollAction()).performTouchInput { up() }
        compose.waitUntil(timeoutMillis = 5_000) { row.getUnclippedBoundsInRoot().top == restingTop }
    }

    @Test fun blockingPopupRetainsTextAndLockUntilNativeExitCompletes() {
        val message = mutableStateOf<String?>("Creating backup")
        var locked = false
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                Scaffold { CompactProgressDialog(message.value) { locked = it } }
            }
        }
        compose.onNodeWithText("Creating backup").assertIsDisplayed()
        compose.runOnIdle { assertTrue(locked) }
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { message.value = null }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.runOnIdle { assertTrue("Backend completion must not unlock the exiting popup", locked) }
        compose.onNodeWithText("Creating backup").assertExists()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        compose.runOnIdle { assertFalse(locked) }
        compose.onNodeWithText("Creating backup").assertDoesNotExist()
    }
}
