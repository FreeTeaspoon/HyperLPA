@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package app.hyperlpa.ui.components

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.ui.LocalDetailSnackbarHost
import app.hyperlpa.ui.adaptive.CenteredContent
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import dev.hyperkit.motion.MutationVisibility
import dev.hyperkit.motion.PreferenceValueExpansion
import kotlinx.coroutines.flow.collect
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefreshState
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun DetailLazyScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    showTopBar: Boolean = true,
    fullWidth: Boolean = false,
    refreshEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    workflowAction: WorkflowAction? = null,
    background: (@Composable BoxScope.() -> Unit)? = null,
    collapsedTitle: String? = null,
    collapsedBarRevealStart: Dp = 0.dp,
    fadeArtworkOnCollapse: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    scrollOnlyWhenOverflowing: Boolean = false,
    packStaticContent: Boolean = true,
    parentScrollBehavior: ScrollBehavior? = null,
    extraTopPadding: Dp = 0.dp,
    pageState: PageStateKind = PageStateKind.CONTENT,
    refreshOnError: Boolean = true,
    pageStateContent: @Composable (PageStateKind) -> Unit = {},
    content: LazyListScope.(sidePadding: Dp) -> Unit,
) {
    val scrollingEnabled by remember(listState, scrollOnlyWhenOverflowing) {
        derivedStateOf {
            !scrollOnlyWhenOverflowing || listState.canScrollForward || listState.canScrollBackward
        }
    }
    var retainedContent by remember { mutableStateOf(content) }
    if (pageState == PageStateKind.CONTENT) retainedContent = content
    val scrollBehavior = MiuixScrollBehavior()
    val contentScrollBehavior = if (showTopBar) scrollBehavior else parentScrollBehavior
    val listScrollBehavior = contentScrollBehavior.takeIf { onRefresh == null }
    val hasBackground = background != null
    val backdrop = rememberAppBackdrop()
    val fadeArtwork = fadeArtworkOnCollapse && hasBackground && backdrop == null && showTopBar
    val scrollBarAdapter = rememberMeasuredScrollBarAdapter(listState)
    val backgroundScrollOffset by remember(scrollBarAdapter, hasBackground) {
        derivedStateOf {
            if (hasBackground) scrollBarAdapter.scrollOffset.toFloat().coerceAtLeast(0f) else 0f
        }
    }
    val barRevealStart = with(LocalDensity.current) { collapsedBarRevealStart.toPx() }
    val barRevealDistance = with(LocalDensity.current) { 56.dp.toPx() }
    val collapsedBarProgress by remember(barRevealStart, barRevealDistance, hasBackground) {
        derivedStateOf {
            if (hasBackground) {
                val linearProgress = (
                    (backgroundScrollOffset - barRevealStart) / barRevealDistance
                ).coerceIn(0f, 1f)
                val remaining = 1f - linearProgress
                1f - remaining * remaining
            } else {
                1f
            }
        }
    }
    // LazyColumn repositions content near the end when an item shrinks, but that
    // layout correction does not pass through either nested scroll connection.
    LaunchedEffect(listState, scrollBehavior, hasBackground) {
        var previousSnapshot: ListViewportSnapshot? = null
        snapshotFlow {
            val scrolling = listState.isScrollInProgress
            ListViewportSnapshot(
                isScrollInProgress = scrolling,
                itemOffsets = if (scrolling) {
                    emptyMap()
                } else {
                    listState.layoutInfo.visibleItemsInfo.associate { item ->
                        item.key to item.offset
                    }
                },
            )
        }.collect { snapshot ->
            val previous = previousSnapshot
            if (previous != null &&
                !previous.isScrollInProgress &&
                !snapshot.isScrollInProgress
            ) {
                val anchorKey = snapshot.itemOffsets.keys.firstOrNull(previous.itemOffsets::containsKey)
                if (anchorKey != null) {
                    val contentDisplacement =
                        snapshot.itemOffsets.getValue(anchorKey) - previous.itemOffsets.getValue(anchorKey)
                    if (contentDisplacement != 0) {
                        // Keep a regular large title collapsed when LazyColumn automatically
                        // repositions shortened content near the end. Gradient pages also move
                        // their artwork, so their small bar still follows that visual correction.
                        if (hasBackground) {
                            scrollBehavior.state.heightOffset += contentDisplacement
                        }
                        scrollBehavior.state.contentOffset += contentDisplacement
                    }
                }
            }
            previousSnapshot = snapshot
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (hasBackground) Color.Transparent else MiuixTheme.colorScheme.surface,
            snackbarHost = LocalDetailSnackbarHost.current,
            bottomBar = {
                val action = workflowAction?.takeIf { pageState == PageStateKind.CONTENT }
                PreferenceValueExpansion(action) { shown ->
                    WorkflowActionBar(if (action == null) shown.copy(enabled = false, onClick = {}) else shown, backdrop)
                }
            },
            topBar = {
                if (showTopBar) {
                    val navigationIcon: @Composable () -> Unit = {
                        MutationVisibility(showBackButton, resize = false) {
                            IconButton(onClick = { if (showBackButton) onBack() }) {
                                Os4BackIcon(stringResource(app.hyperlpa.R.string.common_back))
                            }
                        }
                    }
                    Os4TopAppBar(
                        title = if (hasBackground) collapsedTitle.orEmpty() else title,
                        backdrop = backdrop, scrollBehavior = scrollBehavior,
                        viewport = rememberHeaderViewport(listState),
                        fixed = hasBackground || title.isBlank(),
                        artworkFallbackAlpha = if (fadeArtwork) ({ collapsedBarProgress }) else null,
                        titleAlpha = { if (hasBackground) collapsedBarProgress else 1f },
                        navigationIcon = navigationIcon, actions = actions,
                    )
                }
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
            ) {
                if (background != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = -backgroundScrollOffset
                                if (fadeArtwork) alpha = 1f - collapsedBarProgress
                            },
                        content = background,
                    )
                }
                val topInset = if (showTopBar) padding.calculateTopPadding()
                    else maxOf(padding.calculateTopPadding(), extraTopPadding)
                val list: @Composable () -> Unit = {
                    CenteredContent(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalCutoutPadding(),
                        maxWidth = if (fullWidth) null else app.hyperlpa.ui.adaptive.MaximumContentWidth,
                    ) { sidePadding ->
                        val pageContent = MishkaPageContent { retainedContent(sidePadding) }
                        val pullState = LocalPagePullState.current
                        val pullClearance = if (pageContent.startsWithHeading && !hasBackground) {
                            (12.dp - 8.dp) * (pullState?.visualProgress ?: 0f)
                        } else 0.dp
                        val listContentPadding = PaddingValues(
                            start = sidePadding,
                            end = sidePadding,
                            top = topInset + (if (hasBackground) 0.dp else pageContent.topPadding + pullClearance),
                            bottom = maxOf(padding.calculateBottomPadding(), androidx.compose.foundation.layout.WindowInsets.ime.getBottom(LocalDensity.current).let { with(LocalDensity.current) { it.toDp() } }) + 24.dp,
                        )
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .scrollEndHaptic()
                                    .then(listScrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier),
                                state = listState,
                                userScrollEnabled = scrollingEnabled,
                                overscrollEffect = null,
                                contentPadding = listContentPadding,
                            ) {
                                if (packStaticContent) pageContent.packedContent(this)
                                else pageContent.content(this)
                            }
                            VerticalScrollBar(
                                adapter = scrollBarAdapter,
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                                trackPadding = PaddingValues(
                                    top = topInset,
                                    bottom = padding.calculateBottomPadding(),
                                ),
                                topAppBarScrollBehavior = contentScrollBehavior,
                            )
                        }
                    }
                }
                val result: @Composable (Modifier) -> Unit = { viewportModifier ->
                    PageStateHost(state = pageState, modifier = viewportModifier) { target ->
                        if (target == PageStateKind.CONTENT) list()
                        else ScrollablePageState(
                            listState = listState,
                            modifier = Modifier.horizontalCutoutPadding(),
                            scrollBehavior = listScrollBehavior,
                            contentPadding = PaddingValues(
                                top = topInset,
                                bottom = maxOf(padding.calculateBottomPadding(), with(LocalDensity.current) {
                                    androidx.compose.foundation.layout.WindowInsets.ime.getBottom(this).toDp()
                                }),
                            ),
                        ) { pageStateContent(target) }
                    }
                }
                val viewportModifier = Modifier.fillMaxSize().overScrollVertical(
                    isEnabled = { scrollingEnabled },
                    onOffsetChanged = rememberOverscrollOffsetCallback(contentScrollBehavior),
                )
                if (onRefresh != null) {
                    PagePullToRefresh(
                        suppressRefresh = pageState == PageStateKind.LOADING ||
                            (pageState == PageStateKind.ERROR && !refreshOnError),
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh,
                        enabled = refreshEnabled,
                        modifier = viewportModifier,
                        contentPadding = PaddingValues(top = topInset + RefreshHeaderTopGap),
                        topAppBarScrollBehavior = contentScrollBehavior) { result(Modifier.fillMaxSize()) }
                } else result(viewportModifier)
            }
        }
    }
}

val RefreshHeaderTopGap = 12.dp
private val LocalPagePullState = staticCompositionLocalOf<PullToRefreshState?> { null }

@Composable
internal fun rememberOverscrollOffsetCallback(scrollBehavior: ScrollBehavior?): ((Float) -> Unit)? {
    val state = scrollBehavior?.state ?: return null
    return remember(state) { { offset: Float -> state.overscrollOffset = offset } }
}

@Composable
internal fun PagePullToRefresh(
    suppressRefresh: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier,
    contentPadding: PaddingValues,
    topAppBarScrollBehavior: ScrollBehavior?,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Reset the header when the page takes over loading or recovery.
    // Keep the content outside the key so its composition and scroll state survive.
    val refreshState = key(suppressRefresh) { rememberPullToRefreshState() }
    PullToRefresh(
        isRefreshing = isRefreshing && !suppressRefresh,
        onRefresh = onRefresh,
        modifier = modifier,
        enabled = enabled && !suppressRefresh,
        pullToRefreshState = refreshState,
        contentPadding = contentPadding,
        topAppBarScrollBehavior = topAppBarScrollBehavior,
        showSuccessOnCompletion = false,
        content = {
            CompositionLocalProvider(LocalPagePullState provides refreshState, content = content)
        },
    )
}

/**
 * The list height left below the items before [itemKey], so an inline page state can center in
 * the free space instead of taking a full viewport below the content. Zero once the content
 * above already fills the viewport.
 */
@Composable
fun rememberRemainingListHeight(listState: LazyListState, itemKey: Any): State<Int> =
    remember(listState, itemKey) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val items = layoutInfo.visibleItemsInfo
            val itemIndex = items.indexOfFirst { it.key == itemKey }
            // Offsets are only complete while the first item is still on screen.
            if (itemIndex < 0 || items.first().index != 0) return@derivedStateOf 0
            val occupied = (0 until itemIndex).sumOf { items[it].size + layoutInfo.mainAxisItemSpacing }
            layoutInfo.viewportSize.height - layoutInfo.beforeContentPadding -
                layoutInfo.afterContentPadding - occupied
        }
    }

fun Modifier.fillRemainingHeight(remainingHeight: State<Int>): Modifier = layout { measurable, constraints ->
    val minHeight = remainingHeight.value.coerceIn(0, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = minHeight))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/**
 * A page state below other list content. The item fades with the shared page-state timing. [content]
 * receives a modifier that stretches the state over the height left under that content.
 */
fun LazyListScope.inlinePageStateItem(
    key: Any,
    listState: LazyListState,
    content: @Composable (fillModifier: Modifier) -> Unit,
) {
    item(key = key, contentType = InlinePageStateContentType) {
        val remainingHeight = rememberRemainingListHeight(listState, key)
        Box(
            modifier = Modifier.animateItem(
                fadeInSpec = tween(PageStateFadeInMillis),
                placementSpec = null,
                fadeOutSpec = tween(PageStateFadeOutMillis),
            ),
        ) {
            content(Modifier.fillRemainingHeight(remainingHeight))
        }
    }
}

private data class ListViewportSnapshot(
    val isScrollInProgress: Boolean,
    val itemOffsets: Map<Any, Int>,
)

fun redactIdentifier(
    value: String,
    mode: RedactionMode,
): String {
    if (mode == RedactionMode.NONE || value.isEmpty()) return value
    return when (mode) {
        RedactionMode.NONE -> value
        RedactionMode.FULL -> "•".repeat(8)
        RedactionMode.MIDDLE -> {
            if (value.length < 8) return "•".repeat(value.length)
            val visible = (value.length / 4).coerceIn(2, 6)
            value.take(visible) + "•".repeat(4) + value.takeLast(visible)
        }
    }
}

/** A viewport-sized state that participates in native pull nested scrolling. */
@Composable
fun ScrollablePageState(
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize().scrollEndHaptic()
            .then(scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier),
        overscrollEffect = null,
        contentPadding = contentPadding,
    ) {
        item(key = "page-state") {
            Box(Modifier.fillParentMaxSize(), content = content)
        }
    }
}
