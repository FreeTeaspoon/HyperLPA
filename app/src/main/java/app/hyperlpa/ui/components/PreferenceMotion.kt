package app.hyperlpa.ui.components

import androidx.compose.animation.core.Transition
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import dev.hyperkit.motion.HyperChipRow
import dev.hyperkit.motion.preferenceExpansionLayer as hyperExpansionLayer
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
    HyperChipRow(
        items = tags,
        limit = limit,
        keyOf = { it },
        overflow = { count -> chip(overflowLabel(count)) },
        chip = chip,
    )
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
