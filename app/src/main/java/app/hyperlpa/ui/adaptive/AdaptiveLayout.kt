package app.hyperlpa.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.theme.LocalPlatformDensity

private val WideWindowThreshold = 600.dp
private val ExpandedWindowThreshold = 1200.dp
val MaximumContentWidth = 880.dp

enum class WindowMode {
    COMPACT,
    WIDE,
    EXPANDED,
}

@Composable
fun rememberWindowMode(): WindowMode {
    val size = LocalWindowInfo.current.containerSize
    val density = LocalPlatformDensity.current ?: LocalDensity.current
    val width = with(density) { size.width.toDp() }
    return when {
        width >= ExpandedWindowThreshold -> WindowMode.EXPANDED
        width >= WideWindowThreshold -> WindowMode.WIDE
        else -> WindowMode.COMPACT
    }
}

@Composable
fun rememberIsWideWindow(): Boolean = rememberWindowMode() != WindowMode.COMPACT

@Composable
fun CenteredContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp? = MaximumContentWidth,
    content: @Composable (sidePadding: Dp) -> Unit,
) {
    val wide = rememberIsWideWindow()
    if (!wide || maxWidth == null) {
        Box(modifier = modifier.fillMaxSize()) {
            content(0.dp)
        }
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val sidePadding = ((this.maxWidth - maxWidth) / 2).coerceAtLeast(0.dp)
        content(sidePadding)
    }
}

@Composable
fun CenteredBox(
    modifier: Modifier = Modifier,
    maxWidth: Dp = MaximumContentWidth,
    content: @Composable (Modifier) -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        content(
            Modifier
                .fillMaxSize()
                .then(
                    Modifier,
                ),
        )
    }
}

@Composable
fun Modifier.horizontalCutoutPadding(): Modifier = windowInsetsPadding(
    WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .only(WindowInsetsSides.Horizontal),
)
