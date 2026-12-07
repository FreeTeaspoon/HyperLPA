package app.hyperlpa.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasuredScrollBarAdapterTest {
    @Test
    fun heterogeneousTwoItemListKeepsConstantSizeAndContinuousOffsetAcrossBoundary() {
        val metrics = MeasuredListScrollMetrics()
        val viewport = 800
        val before = 100
        val after = 50
        val expectedTotal = (before + 400 + 900 + after).toDouble()

        val atTop = MeasuredListSnapshot(
            totalItemsCount = 2,
            firstVisibleItemIndex = 0,
            firstVisibleItemScrollOffset = 0,
            viewportSize = viewport,
            beforeContentPadding = before,
            afterContentPadding = after,
            mainAxisItemSpacing = 0,
            reverseLayout = false,
            visibleItems = listOf(
                MeasuredItemSnapshot(0, "logoSpacer", 400),
                MeasuredItemSnapshot(1, "about", 900),
            ),
        )
        assertEquals(expectedTotal, metrics.contentSize(atTop), 0.01)
        assertEquals(0.0, metrics.scrollOffset(atTop), 0.01)

        val beforeBoundary = atTop.copy(firstVisibleItemScrollOffset = 399)
        assertEquals(expectedTotal, metrics.contentSize(beforeBoundary), 0.01)
        assertEquals(399.0, metrics.scrollOffset(beforeBoundary), 0.01)

        val afterBoundary = atTop.copy(
            firstVisibleItemIndex = 1,
            firstVisibleItemScrollOffset = 0,
            visibleItems = listOf(MeasuredItemSnapshot(1, "about", 900)),
        )
        assertEquals(expectedTotal, metrics.contentSize(afterBoundary), 0.01)
        assertEquals(400.0, metrics.scrollOffset(afterBoundary), 0.01)

        val atBottom = afterBoundary.copy(firstVisibleItemScrollOffset = 250)
        assertEquals(expectedTotal, metrics.contentSize(atBottom), 0.01)
        assertEquals(expectedTotal - viewport, metrics.scrollOffset(atBottom), 0.01)
    }

    @Test
    fun tallHeaderAboveUniformCardsEstimatesExactTotalFromFrameOneAndNeverJumpsBackwards() {
        val metrics = MeasuredListScrollMetrics()
        val heights = listOf(220) + List(20) { 92 }
        val viewport = 600
        val before = 100
        val after = 40
        val exactTotal = (before + heights.sum() + after).toDouble()

        fun snapshotAt(pixelScroll: Int): MeasuredListSnapshot {
            var remaining = pixelScroll
            var firstIdx = 0
            while (firstIdx < heights.lastIndex && remaining >= heights[firstIdx]) {
                remaining -= heights[firstIdx]
                firstIdx++
            }
            val visible = mutableListOf<MeasuredItemSnapshot>()
            var y = -remaining
            for (i in firstIdx until heights.size) {
                if (y >= viewport) break
                visible += MeasuredItemSnapshot(i, "item-$i", heights[i])
                y += heights[i]
            }
            return MeasuredListSnapshot(
                totalItemsCount = heights.size,
                firstVisibleItemIndex = firstIdx,
                firstVisibleItemScrollOffset = remaining,
                viewportSize = viewport,
                beforeContentPadding = before,
                afterContentPadding = after,
                mainAxisItemSpacing = 0,
                reverseLayout = false,
                visibleItems = visible,
            )
        }

        var previousOffset = -1.0
        val maxScroll = (exactTotal - viewport).toInt()
        for (scroll in 0..maxScroll step 17) {
            val snap = snapshotAt(scroll)
            assertEquals(exactTotal, metrics.contentSize(snap), 0.01)
            val offset = metrics.scrollOffset(snap)
            assertEquals(scroll.toDouble(), offset, 0.01)
            assertTrue("Offset must increase monotonically: prev=$previousOffset curr=$offset", offset >= previousOffset)
            previousOffset = offset
        }

        val jumpTarget = metrics.resolveTarget(snapshotAt(0), 1200.0)
        assertEquals(11, jumpTarget.index)
        assertEquals(1200 - 220 - 10 * 92, jumpTarget.scrollOffset)
    }

    @Test
    fun gridWithFullSpanHeaderAndTwoColumnCardsEstimatesExactTotal() {
        val metrics = MeasuredGridScrollMetrics()
        val viewport = 700
        val before = 100
        val after = 40
        val spacing = 12
        // Row 0: full-span header (220px), Rows 1..5: 10 cards in 2 columns (120px each).
        val expectedTotal = (before + 220 + 5 * 120 + 5 * spacing + after).toDouble()

        val atTop = MeasuredGridSnapshot(
            totalItemsCount = 11,
            firstVisibleItemIndex = 0,
            firstVisibleItemScrollOffset = 0,
            viewportSize = viewport,
            beforeContentPadding = before,
            afterContentPadding = after,
            mainAxisItemSpacing = spacing,
            reverseLayout = false,
            visibleItems = listOf(
                MeasuredGridItemSnapshot(index = 0, line = 0, lane = 0, mainAxisSize = 220),
                MeasuredGridItemSnapshot(index = 1, line = 1, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 2, line = 1, lane = 1, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 3, line = 2, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 4, line = 2, lane = 1, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 5, line = 3, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 6, line = 3, lane = 1, mainAxisSize = 120),
            ),
        )
        assertEquals(expectedTotal, metrics.contentSize(atTop), 0.01)
        assertEquals(0.0, metrics.scrollOffset(atTop), 0.01)

        val pastHeader = atTop.copy(
            firstVisibleItemIndex = 1,
            firstVisibleItemScrollOffset = 10,
            visibleItems = listOf(
                MeasuredGridItemSnapshot(index = 1, line = 1, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 2, line = 1, lane = 1, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 3, line = 2, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 4, line = 2, lane = 1, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 5, line = 3, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 6, line = 3, lane = 1, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 7, line = 4, lane = 0, mainAxisSize = 120),
                MeasuredGridItemSnapshot(index = 8, line = 4, lane = 1, mainAxisSize = 120),
            ),
        )
        assertEquals(expectedTotal, metrics.contentSize(pastHeader), 0.01)
        assertEquals(220.0 + spacing + 10.0, metrics.scrollOffset(pastHeader), 0.01)
    }
}
