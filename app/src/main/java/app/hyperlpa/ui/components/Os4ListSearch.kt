package app.hyperlpa.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.adaptive.CenteredContent
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.theme.LocalBlurEnabled
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
internal fun Os4SearchButton(label: String, onClick: () -> Unit) {
    Os4IconButton(onClick = onClick) {
        Icon(rememberSymbolPainter(MiuixIcons.Symbol.Search, defaultSize = 28.dp), contentDescription = label)
    }
}

// Keep the page and its scroll position mounted, but expose only search results to accessibility.
internal fun Modifier.behindSearch(expanded: Boolean): Modifier =
    if (expanded) clearAndSetSemantics {} else this

@Composable
internal fun Os4ListSearch(
    expanded: Boolean,
    label: String,
    onDismiss: () -> Unit,
    results: LazyListScope.(String) -> Unit,
) {
    val list = rememberLazyListState()
    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismiss,
        label = label,
        scrollOffset = { if (list.firstVisibleItemIndex > 0) Float.MAX_VALUE else list.firstVisibleItemScrollOffset.toFloat() },
        scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding + 12.dp,
        horizontalInsetsModifier = Modifier.horizontalCutoutPadding(),
        blurEnabled = LocalBlurEnabled.current,
        searchIcon = remember { MiuixIcons.Symbol.Search.toImageVector() },
        closeIcon = remember { MiuixIcons.Symbol.Close1.toImageVector() },
    ) { query ->
        LaunchedEffect(query) { list.scrollToItem(0) }
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() +
            GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2 + 12.dp
        CenteredContent(Modifier.horizontalCutoutPadding()) { side ->
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize().navigationBarsPadding().scrollEndHaptic(),
                contentPadding = PaddingValues(start = side, end = side, top = top, bottom = 12.dp),
            ) {
                results(query.trim())
            }
        }
    }
}
