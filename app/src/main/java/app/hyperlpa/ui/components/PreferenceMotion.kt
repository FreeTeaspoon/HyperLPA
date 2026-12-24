package app.hyperlpa.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import dev.hyperkit.motion.preferenceExpansionLayer as hyperExpansionLayer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion

internal val ExpansionHeightSpring = dev.hyperkit.motion.ExpansionHeightSpring

@Composable
internal fun WithoutTextMotion(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPlainTextMotion provides null, content = content)
}

@Composable
internal fun PreferenceTextMotion(
    text: String,
    modifier: Modifier,
    textAlign: TextAlign,
    content: @Composable (String, Modifier) -> Unit,
) = dev.hyperkit.motion.BlurMotionText(text, modifier, textAlign, content)

@Composable
internal fun <T : Any> InlineMetadata(
    value: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val hasValue = value != null
    var mounted by remember { mutableStateOf(hasValue) }
    val transitionState = remember { MutableTransitionState(hasValue) }
    if (hasValue) mounted = true
    if (!mounted) return
    transitionState.targetState = hasValue
    val visibility = rememberTransition(transitionState, label = "Inline metadata")
    val layer = visibility.preferenceExpansionLayer(blur = true)
    visibility.AnimatedVisibility(
        visible = { it },
        modifier = modifier,
        enter = expandHorizontally(ExpansionHeightSpring, expandFrom = Alignment.Start, clip = false),
        exit = shrinkHorizontally(ExpansionHeightSpring, shrinkTowards = Alignment.Start, clip = false),
    ) {
        // Keep the last displayed value only for this slot's exit.
        var previous by remember { mutableStateOf(value) }
        if (value != null) SideEffect { previous = value }
        val displayed = value ?: previous
        if (displayed != null) Column(layer) { content(displayed) }
    }
}

/** Keeps the last value drawable until the enclosing row has finished closing. */
@Composable
internal fun <T : Any> PreferenceValueExpansion(value: T?, content: @Composable (T) -> Unit) {
    PreferenceExpansion(visible = value != null, blur = true) {
        var previous by remember { mutableStateOf(value) }
        if (value != null) SideEffect { previous = value }
        (value ?: previous)?.let { content(it) }
    }
}

internal typealias RevealList<T, K> = dev.hyperkit.motion.RevealList<T, K>

@Composable
internal fun <T, K> rememberRevealList(
    entries: List<T>,
    keyOf: (T) -> K,
): RevealList<T, K> = dev.hyperkit.motion.rememberRevealList(entries, ready = true, keyOf = keyOf)

@Composable
internal fun ProfileTagChips(
    tags: List<String>,
    limit: Int,
    overflowLabel: @Composable (Int) -> String,
    chip: @Composable (String) -> Unit,
) {
    val visible = tags.take(limit)
    val rows = rememberRevealList(visible) { it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        rows.entries.forEachIndexed { index, tag ->
            key(tag) {
                rows.Row(tag, inline = true) {
                    val gap by animateDpAsState(
                        if (index == 0) 0.dp else 6.dp, spring(stiffness = 420f), label = "Tag gap",
                    )
                    Box(Modifier.padding(start = gap)) { chip(tag) }
                }
            }
        }
        InlineMetadata((tags.size - visible.size).takeIf { it > 0 }) { count ->
            Box(Modifier.padding(start = 6.dp)) { chip(overflowLabel(count)) }
        }
    }
}

@Composable
internal fun PreferenceExpansion(
    visible: Boolean,
    alignment: Alignment.Vertical = Alignment.Top,
    blur: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    dev.hyperkit.motion.PreferenceExpansion(visible, alignment, blur, content)
}

@Composable
internal fun PreferenceExpansion(
    visibility: Transition<Boolean>,
    contentModifier: Modifier,
    alignment: Alignment.Vertical = Alignment.Top,
    clip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) = dev.hyperkit.motion.PreferenceExpansion(visibility, contentModifier, alignment, clip, content)

@Composable
internal fun Transition<Boolean>.preferenceExpansionLayer(blur: Boolean): Modifier =
    hyperExpansionLayer(blur)
