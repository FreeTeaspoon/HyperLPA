@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package app.hyperlpa.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import kotlin.math.abs

/**
 * Scrollbar adapter for [LazyListState] that caches each measured item's height by key
 * instead of relying on Compose's visible-items-only average. Prevents the scrollbar thumb
 * from jumping, reversing, or resizing as items of different heights enter and leave the viewport.
 */
@Composable
fun rememberMeasuredScrollBarAdapter(
    listState: LazyListState,
    reverseLayout: Boolean = false,
): ScrollBarAdapter = remember(listState, reverseLayout) {
    MeasuredLazyListScrollBarAdapter(listState, reverseLayout)
}

/**
 * Scrollbar adapter for [LazyGridState] that caches each measured row's height instead of
 * relying on Compose's visible-items-only average.
 */
@Composable
fun rememberMeasuredScrollBarAdapter(
    gridState: LazyGridState,
    reverseLayout: Boolean = false,
): ScrollBarAdapter = remember(gridState, reverseLayout) {
    MeasuredLazyGridScrollBarAdapter(gridState, reverseLayout)
}

internal data class MeasuredItemSnapshot(
    val index: Int,
    val key: Any,
    val size: Int,
)

internal data class MeasuredListSnapshot(
    val totalItemsCount: Int,
    val firstVisibleItemIndex: Int,
    val firstVisibleItemScrollOffset: Int,
    val viewportSize: Int,
    val beforeContentPadding: Int,
    val afterContentPadding: Int,
    val mainAxisItemSpacing: Int,
    val reverseLayout: Boolean,
    val visibleItems: List<MeasuredItemSnapshot>,
)

internal data class ListScrollTarget(
    val index: Int,
    val scrollOffset: Int,
)

internal class MeasuredListScrollMetrics {
    private val sizeByKey = HashMap<Any, Int>()
    private val keyByIndex = HashMap<Int, Any>()
    private var lastTotalItemsCount = -1
    private var cachedFallback = 0
    private var fallbackDirty = true
    private var cachedVisibleFallback = false

    fun viewportSize(snapshot: MeasuredListSnapshot): Double =
        snapshot.viewportSize.toDouble().coerceAtLeast(0.0)

    fun contentSize(snapshot: MeasuredListSnapshot): Double {
        if (snapshot.totalItemsCount <= 0 || snapshot.visibleItems.isEmpty()) return 0.0
        val fallback = syncAndFallbackSize(snapshot)
        return computeTotalSize(snapshot, fallback)
    }

    fun scrollOffset(snapshot: MeasuredListSnapshot): Double {
        if (snapshot.totalItemsCount <= 0 || snapshot.visibleItems.isEmpty()) return 0.0
        val fallback = syncAndFallbackSize(snapshot)
        val viewport = viewportSize(snapshot)
        val total = computeTotalSize(snapshot, fallback)
        val max = (total - viewport).coerceAtLeast(0.0)
        if (max <= 0.0) return 0.0

        val spacing = snapshot.mainAxisItemSpacing
        val firstIndex = snapshot.firstVisibleItemIndex.coerceIn(0, snapshot.totalItemsCount - 1)
        var beforeFirst = 0.0
        for (i in 0 until firstIndex) {
            beforeFirst += estimatedSizeAt(i, fallback) + spacing
        }
        val logical = (beforeFirst + snapshot.firstVisibleItemScrollOffset.coerceAtLeast(0))
            .coerceIn(0.0, max)
        return if (snapshot.reverseLayout) (max - logical).coerceIn(0.0, max) else logical
    }

    fun resolveTarget(snapshot: MeasuredListSnapshot, visualTargetOffset: Double): ListScrollTarget {
        val totalItems = snapshot.totalItemsCount
        if (totalItems <= 0 || snapshot.visibleItems.isEmpty()) return ListScrollTarget(0, 0)
        val fallback = syncAndFallbackSize(snapshot)
        val total = computeTotalSize(snapshot, fallback)
        val max = (total - viewportSize(snapshot)).coerceAtLeast(0.0)
        if (max <= 0.0) return ListScrollTarget(0, 0)

        val clampedVisual = visualTargetOffset.coerceIn(0.0, max)
        val logicalTarget = if (snapshot.reverseLayout) max - clampedVisual else clampedVisual
        val spacing = snapshot.mainAxisItemSpacing

        var accumulated = 0.0
        for (i in 0 until totalItems) {
            val size = estimatedSizeAt(i, fallback)
            val span = size + if (i < totalItems - 1) spacing else 0
            if (logicalTarget < accumulated + span || i == totalItems - 1) {
                val itemOffset = (logicalTarget - accumulated).toInt().coerceIn(0, size.coerceAtLeast(0))
                return ListScrollTarget(index = i, scrollOffset = itemOffset)
            }
            accumulated += span
        }
        return ListScrollTarget(totalItems - 1, 0)
    }

    private fun syncAndFallbackSize(snapshot: MeasuredListSnapshot): Int {
        if (snapshot.totalItemsCount != lastTotalItemsCount) {
            keyByIndex.clear()
            lastTotalItemsCount = snapshot.totalItemsCount
            fallbackDirty = true
        } else {
            var shifted = false
            for (item in snapshot.visibleItems) {
                val previousKey = keyByIndex[item.index]
                if (previousKey != null && previousKey != item.key) {
                    shifted = true
                    break
                }
            }
            if (shifted) {
                keyByIndex.clear()
                fallbackDirty = true
            }
        }

        for (item in snapshot.visibleItems) {
            val prevKey = keyByIndex.put(item.index, item.key)
            val prevSize = sizeByKey.put(item.key, item.size)
            if (prevKey != item.key || prevSize != item.size) {
                fallbackDirty = true
            }
        }

        if (sizeByKey.size > MAX_CACHED_KEYS) {
            val activeKeys = keyByIndex.values.toHashSet()
            sizeByKey.keys.retainAll(activeKeys)
            fallbackDirty = true
        }

        if (!fallbackDirty && !cachedVisibleFallback) {
            return cachedFallback
        }

        val knownSizes = ArrayList<Int>(keyByIndex.size.coerceAtLeast(snapshot.visibleItems.size))
        for ((index, key) in keyByIndex) {
            if (index in 0 until snapshot.totalItemsCount) {
                val size = sizeByKey[key]
                if (size != null && size > 0) knownSizes.add(size)
            }
        }
        var usedVisibleFallback = false
        if (knownSizes.isEmpty()) {
            usedVisibleFallback = true
            for (item in snapshot.visibleItems) {
                if (item.size > 0) knownSizes.add(item.size)
            }
        }
        val fallback = when {
            knownSizes.isEmpty() -> 0
            knownSizes.size < 3 -> (knownSizes.sum().toDouble() / knownSizes.size).toInt().coerceAtLeast(1)
            else -> {
                knownSizes.sort()
                knownSizes[knownSizes.size / 2]
            }
        }
        cachedFallback = fallback
        cachedVisibleFallback = usedVisibleFallback
        fallbackDirty = false
        return fallback
    }

    private fun estimatedSizeAt(index: Int, fallback: Int): Int {
        val key = keyByIndex[index]
        return if (key != null) sizeByKey[key] ?: fallback else fallback
    }

    private fun computeTotalSize(snapshot: MeasuredListSnapshot, fallback: Int): Double {
        val totalItems = snapshot.totalItemsCount
        var total = snapshot.beforeContentPadding.toDouble() + snapshot.afterContentPadding.toDouble()
        for (i in 0 until totalItems) {
            total += estimatedSizeAt(i, fallback)
        }
        total += snapshot.mainAxisItemSpacing.toDouble() * (totalItems - 1).coerceAtLeast(0)
        return total.coerceAtLeast(0.0)
    }

    private companion object {
        private const val MAX_CACHED_KEYS = 4096
    }
}

internal data class MeasuredGridItemSnapshot(
    val index: Int,
    val line: Int,
    val lane: Int,
    val mainAxisSize: Int,
)

internal data class MeasuredGridSnapshot(
    val totalItemsCount: Int,
    val firstVisibleItemIndex: Int,
    val firstVisibleItemScrollOffset: Int,
    val viewportSize: Int,
    val beforeContentPadding: Int,
    val afterContentPadding: Int,
    val mainAxisItemSpacing: Int,
    val reverseLayout: Boolean,
    val visibleItems: List<MeasuredGridItemSnapshot>,
)

internal class MeasuredGridScrollMetrics {
    private val lineHeightByLine = HashMap<Int, Int>()
    private val firstIndexByLine = HashMap<Int, Int>()
    private var lastTotalItemsCount = -1
    private var knownSlotsPerLine = 1
    private var cachedFallbackLineHeight = 0
    private var cachedFallbackTotalLines = -1
    private var fallbackDirty = true

    fun viewportSize(snapshot: MeasuredGridSnapshot): Double =
        snapshot.viewportSize.toDouble().coerceAtLeast(0.0)

    fun contentSize(snapshot: MeasuredGridSnapshot): Double {
        val resolved = sync(snapshot) ?: return 0.0
        return computeTotalSize(snapshot, resolved.totalLines, resolved.fallbackLineHeight)
    }

    fun scrollOffset(snapshot: MeasuredGridSnapshot): Double {
        val resolved = sync(snapshot) ?: return 0.0
        val viewport = viewportSize(snapshot)
        val total = computeTotalSize(snapshot, resolved.totalLines, resolved.fallbackLineHeight)
        val max = (total - viewport).coerceAtLeast(0.0)
        if (max <= 0.0) return 0.0

        val spacing = snapshot.mainAxisItemSpacing
        val firstLine = resolved.firstVisibleLine.coerceIn(0, resolved.totalLines - 1)
        var beforeFirst = 0.0
        for (line in 0 until firstLine) {
            beforeFirst += (lineHeightByLine[line] ?: resolved.fallbackLineHeight) + spacing
        }
        val logical = (beforeFirst + snapshot.firstVisibleItemScrollOffset.coerceAtLeast(0))
            .coerceIn(0.0, max)
        return if (snapshot.reverseLayout) (max - logical).coerceIn(0.0, max) else logical
    }

    fun resolveTarget(snapshot: MeasuredGridSnapshot, visualTargetOffset: Double): ListScrollTarget {
        val resolved = sync(snapshot) ?: return ListScrollTarget(0, 0)
        val total = computeTotalSize(snapshot, resolved.totalLines, resolved.fallbackLineHeight)
        val max = (total - viewportSize(snapshot)).coerceAtLeast(0.0)
        if (max <= 0.0) return ListScrollTarget(0, 0)

        val clampedVisual = visualTargetOffset.coerceIn(0.0, max)
        val logicalTarget = if (snapshot.reverseLayout) max - clampedVisual else clampedVisual
        val spacing = snapshot.mainAxisItemSpacing

        var accumulated = 0.0
        for (line in 0 until resolved.totalLines) {
            val size = lineHeightByLine[line] ?: resolved.fallbackLineHeight
            val span = size + if (line < resolved.totalLines - 1) spacing else 0
            if (logicalTarget < accumulated + span || line == resolved.totalLines - 1) {
                val lineOffset = (logicalTarget - accumulated).toInt().coerceIn(0, size.coerceAtLeast(0))
                val targetIndex = resolveItemIndexForLine(line, snapshot.totalItemsCount)
                return ListScrollTarget(index = targetIndex, scrollOffset = lineOffset)
            }
            accumulated += span
        }
        return ListScrollTarget(snapshot.totalItemsCount - 1, 0)
    }

    private data class ResolvedGrid(
        val totalLines: Int,
        val firstVisibleLine: Int,
        val fallbackLineHeight: Int,
    )

    private fun sync(snapshot: MeasuredGridSnapshot): ResolvedGrid? {
        if (snapshot.totalItemsCount <= 0 || snapshot.visibleItems.isEmpty()) return null
        if (snapshot.totalItemsCount != lastTotalItemsCount) {
            lineHeightByLine.clear()
            firstIndexByLine.clear()
            lastTotalItemsCount = snapshot.totalItemsCount
            knownSlotsPerLine = 1
            fallbackDirty = true
        }

        val visibleMaxByLine = HashMap<Int, Int>()
        val visibleFirstIndexByLine = HashMap<Int, Int>()
        var lastVisible: MeasuredGridItemSnapshot? = null
        var firstVisibleLine: Int? = null
        var maxLane = knownSlotsPerLine - 1

        for (item in snapshot.visibleItems) {
            if (item.line < 0) continue
            if (item.lane > maxLane) maxLane = item.lane
            val currentMax = visibleMaxByLine[item.line]
            if (currentMax == null || item.mainAxisSize > currentMax) {
                visibleMaxByLine[item.line] = item.mainAxisSize
            }
            val currentFirst = visibleFirstIndexByLine[item.line]
            if (currentFirst == null || item.index < currentFirst) {
                visibleFirstIndexByLine[item.line] = item.index
            }
            if (item.index == snapshot.firstVisibleItemIndex) {
                firstVisibleLine = item.line
            }
            if (lastVisible == null || item.index > lastVisible.index) {
                lastVisible = item
            }
        }

        val anchor = lastVisible ?: return null
        knownSlotsPerLine = (maxLane + 1).coerceAtLeast(1)
        for ((line, height) in visibleMaxByLine) {
            if (lineHeightByLine.put(line, height) != height) {
                fallbackDirty = true
            }
        }
        for ((line, index) in visibleFirstIndexByLine) {
            firstIndexByLine[line] = index
        }

        val resolvedFirstLine = firstVisibleLine ?: snapshot.visibleItems.firstOrNull { it.line >= 0 }?.line ?: 0
        val remainingItems = (snapshot.totalItemsCount - 1 - anchor.index).coerceAtLeast(0)
        val remainingSlotsOnAnchorLine = (knownSlotsPerLine - 1 - anchor.lane.coerceAtLeast(0)).coerceAtLeast(0)
        val itemsAfterAnchorLine = (remainingItems - remainingSlotsOnAnchorLine).coerceAtLeast(0)
        val remainingLines = if (itemsAfterAnchorLine == 0) {
            0
        } else {
            (itemsAfterAnchorLine + knownSlotsPerLine - 1) / knownSlotsPerLine
        }
        val totalLines = (anchor.line + 1 + remainingLines).coerceAtLeast(1)

        val fallback = if (!fallbackDirty && cachedFallbackTotalLines == totalLines) {
            cachedFallbackLineHeight
        } else {
            val knownHeights = ArrayList<Int>(lineHeightByLine.size)
            for ((line, height) in lineHeightByLine) {
                if (line in 0 until totalLines && height > 0) knownHeights.add(height)
            }
            val computed = when {
                knownHeights.isEmpty() -> 0
                knownHeights.size < 3 -> (knownHeights.sum().toDouble() / knownHeights.size).toInt().coerceAtLeast(1)
                else -> {
                    knownHeights.sort()
                    knownHeights[knownHeights.size / 2]
                }
            }
            cachedFallbackLineHeight = computed
            cachedFallbackTotalLines = totalLines
            fallbackDirty = false
            computed
        }
        return ResolvedGrid(
            totalLines = totalLines,
            firstVisibleLine = resolvedFirstLine,
            fallbackLineHeight = fallback,
        )
    }

    private fun resolveItemIndexForLine(targetLine: Int, totalItemsCount: Int): Int {
        firstIndexByLine[targetLine]?.let { return it.coerceIn(0, totalItemsCount - 1) }
        var nearestLine = -1
        var nearestIndex = 0
        var nearestDistance = Int.MAX_VALUE
        for ((line, index) in firstIndexByLine) {
            val distance = abs(targetLine - line)
            if (distance < nearestDistance) {
                nearestDistance = distance
                nearestLine = line
                nearestIndex = index
            }
        }
        if (nearestLine < 0) {
            return (targetLine * knownSlotsPerLine).coerceIn(0, totalItemsCount - 1)
        }
        return (nearestIndex + (targetLine - nearestLine) * knownSlotsPerLine)
            .coerceIn(0, totalItemsCount - 1)
    }

    private fun computeTotalSize(snapshot: MeasuredGridSnapshot, totalLines: Int, fallback: Int): Double {
        var total = snapshot.beforeContentPadding.toDouble() + snapshot.afterContentPadding.toDouble()
        for (line in 0 until totalLines) {
            total += lineHeightByLine[line] ?: fallback
        }
        total += snapshot.mainAxisItemSpacing.toDouble() * (totalLines - 1).coerceAtLeast(0)
        return total.coerceAtLeast(0.0)
    }
}

private class MeasuredLazyListScrollBarAdapter(
    private val listState: LazyListState,
    private val reverseLayout: Boolean,
) : ScrollBarAdapter {
    private val metrics = MeasuredListScrollMetrics()
    private var cachedLayoutInfo: LazyListLayoutInfo? = null
    private var cachedFirstIndex = -1
    private var cachedFirstOffset = -1
    private var cachedSnapshot: MeasuredListSnapshot? = null
    private var cachedViewportSize = 0.0
    private var cachedContentSize = 0.0
    private var cachedScrollOffset = 0.0

    private fun ensureFrameCache(): MeasuredListSnapshot {
        val info: LazyListLayoutInfo = listState.layoutInfo
        val firstIndex = listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        val existing = cachedSnapshot
        if (existing != null &&
            cachedLayoutInfo === info &&
            cachedFirstIndex == firstIndex &&
            cachedFirstOffset == firstOffset
        ) {
            return existing
        }
        val visible = info.visibleItemsInfo
        val items = ArrayList<MeasuredItemSnapshot>(visible.size)
        for (i in visible.indices) {
            val item = visible[i]
            items.add(MeasuredItemSnapshot(index = item.index, key = item.key, size = item.size))
        }
        val current = MeasuredListSnapshot(
            totalItemsCount = info.totalItemsCount,
            firstVisibleItemIndex = firstIndex,
            firstVisibleItemScrollOffset = firstOffset,
            viewportSize = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0),
            beforeContentPadding = info.beforeContentPadding,
            afterContentPadding = info.afterContentPadding,
            mainAxisItemSpacing = info.mainAxisItemSpacing,
            reverseLayout = info.reverseLayout || reverseLayout,
            visibleItems = items,
        )
        cachedLayoutInfo = info
        cachedFirstIndex = firstIndex
        cachedFirstOffset = firstOffset
        cachedSnapshot = current
        cachedViewportSize = metrics.viewportSize(current)
        cachedContentSize = metrics.contentSize(current)
        cachedScrollOffset = metrics.scrollOffset(current)
        return current
    }

    override val viewportSize: Double
        get() {
            ensureFrameCache()
            return cachedViewportSize
        }

    override val contentSize: Double
        get() {
            ensureFrameCache()
            return cachedContentSize
        }

    override val scrollOffset: Double
        get() {
            ensureFrameCache()
            return cachedScrollOffset
        }

    override suspend fun scrollTo(scrollOffset: Double) {
        val current = ensureFrameCache()
        val viewport = cachedViewportSize
        val total = cachedContentSize
        val max = (total - viewport).coerceAtLeast(0.0)
        if (max <= 0.0) return

        val clampedTarget = scrollOffset.coerceIn(0.0, max)
        val visualDelta = clampedTarget - cachedScrollOffset
        val logicalDelta = if (current.reverseLayout) -visualDelta else visualDelta
        if (abs(logicalDelta) <= viewport) {
            listState.scrollBy(logicalDelta.toFloat())
            return
        }
        val target = metrics.resolveTarget(current, clampedTarget)
        listState.scrollToItem(target.index, target.scrollOffset)
    }
}

private class MeasuredLazyGridScrollBarAdapter(
    private val gridState: LazyGridState,
    private val reverseLayout: Boolean,
) : ScrollBarAdapter {
    private val metrics = MeasuredGridScrollMetrics()
    private var cachedLayoutInfo: LazyGridLayoutInfo? = null
    private var cachedFirstIndex = -1
    private var cachedFirstOffset = -1
    private var cachedSnapshot: MeasuredGridSnapshot? = null
    private var cachedViewportSize = 0.0
    private var cachedContentSize = 0.0
    private var cachedScrollOffset = 0.0

    private fun ensureFrameCache(): MeasuredGridSnapshot {
        val info: LazyGridLayoutInfo = gridState.layoutInfo
        val firstIndex = gridState.firstVisibleItemIndex
        val firstOffset = gridState.firstVisibleItemScrollOffset
        val existing = cachedSnapshot
        if (existing != null &&
            cachedLayoutInfo === info &&
            cachedFirstIndex == firstIndex &&
            cachedFirstOffset == firstOffset
        ) {
            return existing
        }
        val isVertical = info.orientation == Orientation.Vertical
        val unknownLine = if (isVertical) LazyGridItemInfo.UnknownRow else LazyGridItemInfo.UnknownColumn
        val unknownLane = if (isVertical) LazyGridItemInfo.UnknownColumn else LazyGridItemInfo.UnknownRow
        val visible = info.visibleItemsInfo
        val items = ArrayList<MeasuredGridItemSnapshot>(visible.size)
        for (i in visible.indices) {
            val item = visible[i]
            val rawLine = if (isVertical) item.row else item.column
            val rawLane = if (isVertical) item.column else item.row
            items.add(
                MeasuredGridItemSnapshot(
                    index = item.index,
                    line = if (rawLine == unknownLine) -1 else rawLine,
                    lane = if (rawLane == unknownLane) -1 else rawLane,
                    mainAxisSize = if (isVertical) item.size.height else item.size.width,
                ),
            )
        }
        val current = MeasuredGridSnapshot(
            totalItemsCount = info.totalItemsCount,
            firstVisibleItemIndex = firstIndex,
            firstVisibleItemScrollOffset = firstOffset,
            viewportSize = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(0),
            beforeContentPadding = info.beforeContentPadding,
            afterContentPadding = info.afterContentPadding,
            mainAxisItemSpacing = info.mainAxisItemSpacing,
            reverseLayout = info.reverseLayout || reverseLayout,
            visibleItems = items,
        )
        cachedLayoutInfo = info
        cachedFirstIndex = firstIndex
        cachedFirstOffset = firstOffset
        cachedSnapshot = current
        cachedViewportSize = metrics.viewportSize(current)
        cachedContentSize = metrics.contentSize(current)
        cachedScrollOffset = metrics.scrollOffset(current)
        return current
    }

    override val viewportSize: Double
        get() {
            ensureFrameCache()
            return cachedViewportSize
        }

    override val contentSize: Double
        get() {
            ensureFrameCache()
            return cachedContentSize
        }

    override val scrollOffset: Double
        get() {
            ensureFrameCache()
            return cachedScrollOffset
        }

    override suspend fun scrollTo(scrollOffset: Double) {
        val current = ensureFrameCache()
        val viewport = cachedViewportSize
        val total = cachedContentSize
        val max = (total - viewport).coerceAtLeast(0.0)
        if (max <= 0.0) return

        val clampedTarget = scrollOffset.coerceIn(0.0, max)
        val visualDelta = clampedTarget - cachedScrollOffset
        val logicalDelta = if (current.reverseLayout) -visualDelta else visualDelta
        if (abs(logicalDelta) <= viewport) {
            gridState.scrollBy(logicalDelta.toFloat())
            return
        }
        val target = metrics.resolveTarget(current, clampedTarget)
        gridState.scrollToItem(target.index, target.scrollOffset)
    }
}
