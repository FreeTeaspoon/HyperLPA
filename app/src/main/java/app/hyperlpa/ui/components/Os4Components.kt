// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
package app.hyperlpa.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.adaptive.rememberIsWideWindow
import app.hyperlpa.ui.theme.LocalDarkTheme
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.*
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.material.*
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Finished page only. The root Scaffold's overlay layer is outside this capture. */
val LocalDialogBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** The active scroll host reports its actual laid-out range, including lists and grids. */
class HeaderViewport(
    val measured: () -> Boolean,
    val canScrollBackward: () -> Boolean,
    val canScrollForward: () -> Boolean,
    val scrollRangePx: () -> Float = {
        if (!canScrollBackward() && !canScrollForward()) 0f else Float.POSITIVE_INFINITY
    },
)

@Composable
fun rememberHeaderViewport(list: LazyListState): HeaderViewport = remember(list) {
    HeaderViewport({ list.layoutInfo.viewportSize.height > 0 }, { list.canScrollBackward }, { list.canScrollForward }) {
        val info = list.layoutInfo
        val items = info.visibleItemsInfo
        if (!list.canScrollBackward && !list.canScrollForward) 0f
        else if (items.firstOrNull()?.index == 0 && items.lastOrNull()?.index == info.totalItemsCount - 1) {
            (items.last().offset + items.last().size - items.first().offset +
                info.beforeContentPadding + info.afterContentPadding - info.viewportSize.height).coerceAtLeast(0).toFloat()
        } else Float.POSITIVE_INFINITY
    }
}

@Composable
fun rememberHeaderViewport(grid: LazyGridState): HeaderViewport = remember(grid) {
    HeaderViewport({ grid.layoutInfo.viewportSize.height > 0 }, { grid.canScrollBackward }, { grid.canScrollForward }) {
        val info = grid.layoutInfo
        val items = info.visibleItemsInfo
        if (!grid.canScrollBackward && !grid.canScrollForward) 0f
        else if (items.firstOrNull()?.index == 0 && items.lastOrNull()?.index == info.totalItemsCount - 1) {
            (items.maxOf { it.offset.y + it.size.height } - items.minOf { it.offset.y } +
                info.beforeContentPadding + info.afterContentPadding - info.viewportSize.height).coerceAtLeast(0).toFloat()
        } else Float.POSITIVE_INFINITY
    }
}

class HeaderBlurState(
    private val viewport: HeaderViewport,
    private val scroll: ScrollBehavior,
    private val rampDistancePx: Float,
    private val collapsible: Boolean,
) {
    val usesCollapseFallback: Boolean
        get() = collapsible && viewport.measured() && viewport.scrollRangePx() < rampDistancePx
    val isContentScrolled: Boolean
        get() = viewport.canScrollBackward() || (usesCollapseFallback && scroll.state.collapsedFraction > 0f)
}

@Composable
fun Os4TopAppBar(
    title: String,
    backdrop: LayerBackdrop?,
    scrollBehavior: ScrollBehavior,
    viewport: HeaderViewport,
    modifier: Modifier = Modifier,
    fixed: Boolean = false,
    artworkFallbackAlpha: (() -> Float)? = null,
    titleAlpha: () -> Float = { 1f },
    defaultWindowInsetsPadding: Boolean = true,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val wide = rememberIsWideWindow()
    val compact = !wide && !fixed && title.isNotBlank()
    val ramp = with(LocalDensity.current) { GlassTopAppBarDefaults.ProgressiveBlurRampDistance.toPx() }
    val overlap = remember(viewport, scrollBehavior, ramp, compact) {
        HeaderBlurState(viewport, scrollBehavior, ramp, compact)
    }
    val scrolled by remember(overlap) { derivedStateOf { overlap.isContentScrolled } }
    GlassTopAppBar(
        title = title,
        modifier = modifier,
        expandable = compact,
        progressiveBlur = backdrop != null,
        backdrop = backdrop,
        isContentScrolled = scrolled,
        scrollBehavior = scrollBehavior,
        titleAlpha = titleAlpha,
        backgroundAlpha = { if (backdrop == null) artworkFallbackAlpha?.invoke() ?: 1f else 1f },
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        navigationIcon = navigationIcon,
        actions = actions,
    )
}

@Composable
fun Os4IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shadow: GlassShadow = GlassShadows.Regular, content: @Composable () -> Unit) {
    if (enabled) GlassIconButton(onClick = onClick, modifier = modifier, shadow = shadow, content = content)
}

@Composable
internal fun Os4BackIcon(
    contentDescription: String,
    tint: Color = LocalContentColor.current,
) {
    val layoutDirection = LocalLayoutDirection.current
    Icon(
        painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(28.dp).graphicsLayer {
            scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
        },
    )
}

@Composable
fun Os4Dialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    summary: String? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    GlassDialog(show = show, onDismissRequest = onDismissRequest,
        backdrop = LocalDialogBackdrop.current, modifier = modifier,
        title = title, summary = summary, stroke = GlassEdgeStrokes.forTheme(LocalDarkTheme.current),
        onDismissFinished = onDismissFinished, content = content)
}

@Composable
fun DialogActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, role: GlassDialogButtonRole = GlassDialogButtonRole.Primary) {
    val haptic = LocalHapticFeedback.current
    GlassDialogButton(onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onClick()
    }, modifier = modifier, enabled = enabled, role = role) {
        Text(text, style = MiuixTheme.textStyles.button)
    }
}

@Composable
fun Os4DropdownPreference(
    items: List<String>, selectedIndex: Int, title: String, onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier, summary: String? = null, enabled: Boolean = true,
    showValue: Boolean = true,
) {
    GlassDropdownPreference(onSelectedIndexChange = onSelectedIndexChange, items = items,
        selectedIndex = selectedIndex, title = title, backdrop = LocalDialogBackdrop.current,
        modifier = modifier, summary = summary?.takeUnless { showValue && it == items.getOrNull(selectedIndex) },
        enabled = enabled, showValue = showValue,
        visuals = GlassPopupDefaults.visuals(style = GlassDefaults.style(LocalDarkTheme.current),
            stroke = GlassEdgeStrokes.forTheme(LocalDarkTheme.current)))
}

/** Records the page separately so its menus can sample it and leave with it. */
private class MenuRegistry(val visit: () -> Any?) {
    val menus = mutableStateMapOf<Any, @Composable BoxScope.(LayerBackdrop?) -> Unit>()
}
private val LocalMenuRegistry = staticCompositionLocalOf<MenuRegistry> { error("Missing OS4 menu host") }

@Composable
fun Os4MenuHost(active: Boolean = true, content: @Composable () -> Unit) {
    // A quick Back may reveal this same composition. Give each visit a fresh identity.
    val visit = rememberUpdatedState(remember(active) { if (active) Any() else null })
    val registry = remember { MenuRegistry { visit.value } }
    val scene = if (registry.menus.isNotEmpty()) rememberAppBackdrop() else null
    CompositionLocalProvider(LocalMenuRegistry provides registry) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.matchParentSize().then(if (scene != null) Modifier.layerBackdrop(scene) else Modifier)) {
                content()
            }
            registry.menus.toMap().forEach { (token, menu) ->
                key(token) { menu(scene) }
            }
        }
    }
}

@Composable
fun Os4IconDropdownMenu(entry: DropdownEntry, flatAnchor: Boolean = false,
    shadow: GlassShadow = GlassShadows.Regular, content: @Composable () -> Unit) {
    val registry = LocalMenuRegistry.current
    val token = remember { Any() }
    val anchor = rememberGlassPopupAnchor()
    var openedOn by remember { mutableStateOf<Any?>(null) }
    var show by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val dark = LocalDarkTheme.current
    val entries = listOf(entry.copy(items = entry.items.map { it.withConfirmFeedback {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    } }))
    val menu: @Composable BoxScope.(LayerBackdrop?) -> Unit = { scene ->
        GlassIconDropdownMenu(
            show = show && openedOn === registry.visit(),
            onDismissRequest = { show = false },
            anchor = anchor, anchorContent = content, entries = entries, backdrop = scene,
            visuals = GlassPopupDefaults.visuals(
                style = GlassDefaults.style(dark), stroke = GlassEdgeStrokes.forTheme(dark)),
            onDismissFinished = {
                show = false
                openedOn = null
            },
        )
    }
    val currentMenu = rememberUpdatedState(menu)
    if (openedOn != null) {
        DisposableEffect(registry, token) {
            registry.menus[token] = { scene -> currentMenu.value.invoke(this, scene) }
            onDispose { registry.menus.remove(token) }
        }
    }
    val onClick: () -> Unit = onClick@{
        val destination = registry.visit() ?: return@onClick
        if (!show || openedOn !== destination) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            openedOn = destination
            show = true
        }
    }
    val size = GlassTopAppBarDefaults.ButtonSize
    val anchorModifier = Modifier.glassPopupAnchor(anchor, cornerRadius = size / 2, floating = !flatAnchor)
    val icon: @Composable () -> Unit = { Box(Modifier.glassPopupAnchorContent(anchor)) { content() } }
    if (flatAnchor) {
        IconButton(onClick = onClick, modifier = anchorModifier.size(size), cornerRadius = size / 2, content = icon)
    } else {
        Os4IconButton(onClick = onClick, modifier = anchorModifier, shadow = shadow, content = icon)
    }
}

@Composable
fun Os4BottomSheet(
    show: Boolean, onDismissRequest: () -> Unit, modifier: Modifier = Modifier,
    title: String? = null, startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    insideMargin: androidx.compose.ui.unit.DpSize = GlassBottomSheetDefaults.InsideMargin,
    scrollOffset: (() -> Float)? = null,
    onDismissFinished: (() -> Unit)? = null, content: @Composable (PaddingValues) -> Unit,
) {
    GlassBottomSheet(show = show, onDismissRequest = onDismissRequest, backdrop = LocalDialogBackdrop.current,
        modifier = modifier, title = title, startAction = startAction, endAction = endAction,
        scrollOffset = scrollOffset, progressiveBlur = scrollOffset != null && LocalDialogBackdrop.current != null,
        insideMargin = insideMargin, stroke = GlassEdgeStrokes.forTheme(LocalDarkTheme.current),
        onDismissFinished = onDismissFinished) { padding ->
        if (scrollOffset == null) {
            Box(Modifier.padding(padding)) { content(PaddingValues(0.dp)) }
        } else {
            content(padding)
        }
    }
}

private fun DropdownItem.withConfirmFeedback(feedback: () -> Unit): DropdownItem = copy(
    onClick = onClick?.let { action -> { feedback(); action() } },
    children = children?.map { it.withConfirmFeedback(feedback) },
)
