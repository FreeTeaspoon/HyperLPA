package app.hyperlpa.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.theme.LocalMotionBlurEnabled
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion

private const val TextCrossfadeMillis = 320
private const val TextBlurAttackMillis = 140
private const val TextBlurReattackMinimumMillis = 40
private const val TextBlurReleaseMillis = 180
private const val MaxTextTransitions = 48
private val TextBlurRadius = 8.dp
private val ExpansionBlurRadius = 12.dp
private val ExpansionHeightSpring = spring(
    dampingRatio = 0.9f,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = IntSize.VisibilityThreshold,
)
private val IncomingLabelHeight = HorizontalAlignmentLine(::maxOf)
private var activeTextTransitions = 0

@Composable
internal fun WithoutTextMotion(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPlainTextMotion provides null, content = content)
}

private class TextMotionTracks {
    val crossfade by lazy { Animatable(1f) }
    val blur by lazy { Animatable(0f) }
    var restingHeight: Int? = null
    val measureRestingLabel = Modifier.onSizeChanged { restingHeight = it.height }
}

@Composable
internal fun PreferenceTextMotion(
    text: String,
    modifier: Modifier,
    textAlign: TextAlign,
    content: @Composable (String, Modifier) -> Unit,
) {
    val blurEnabled = LocalMotionBlurEnabled.current
    var current by remember { mutableStateOf(text) }
    var settled by remember { mutableStateOf(text) }
    var layers by remember { mutableStateOf(emptyMap<String, Float>()) }
    var hasBlurTrack by remember { mutableStateOf(false) }
    val tracks = remember { TextMotionTracks() }

    // Most labels never change while mounted. Keep them on the normal text layout path.
    if (text == settled && current == settled && layers.isEmpty() && !hasBlurTrack) {
        content(text, modifier.then(tracks.measureRestingLabel))
        return
    }

    LaunchedEffect(text) {
        if (text != current) {
            val crossfade = tracks.crossfade
            val progress = if (layers.isEmpty()) 1f else crossfade.value
            val weights = layers.mapValues { (_, alpha) -> alpha * (1f - progress) }.toMutableMap()
            weights[current] = weights.getOrDefault(current, 0f) + progress
            val animateBlur = blurEnabled && activeTextTransitions < MaxTextTransitions
            if (animateBlur) activeTextTransitions++
            try {
                crossfade.snapTo(0f)
                layers = weights.filterValues { it > 0.01f }
                current = text
                coroutineScope {
                    launch {
                        crossfade.animateTo(1f, tween(TextCrossfadeMillis, easing = FastOutSlowInEasing))
                        layers = emptyMap()
                    }
                    if (animateBlur) {
                        val blur = tracks.blur
                        hasBlurTrack = true
                        val initialBlur = blur.value
                        if (initialBlur < 1f) {
                            val attack = ((1f - initialBlur) * TextBlurAttackMillis).roundToInt()
                                .coerceIn(TextBlurReattackMinimumMillis, TextBlurAttackMillis)
                            val easing = if (initialBlur > 0f) LinearOutSlowInEasing else FastOutSlowInEasing
                            blur.animateTo(1f, tween(attack, easing = easing))
                        }
                        blur.animateTo(0f, tween(TextBlurReleaseMillis, easing = FastOutSlowInEasing))
                    } else if (hasBlurTrack) {
                        tracks.blur.snapTo(0f)
                    }
                    hasBlurTrack = false
                }
            } finally {
                if (animateBlur) activeTextTransitions--
            }
        } else {
            // A rapid retarget can cancel a transition before its replacement label is set.
            layers = emptyMap()
            hasBlurTrack = false
        }
        settled = text
    }

    val outgoing = layers
    Layout(
        modifier = modifier.then(TextMotionSizeElement(tracks)).then(
            if (blurEnabled && hasBlurTrack) Modifier.graphicsLayer {
                applyMotionBlur(TextBlurRadius, tracks.blur.value)
            } else Modifier,
        ),
        content = {
            outgoing.forEach { (value, weight) ->
                if (value != current) {
                    content(
                        value,
                        Modifier.clearAndSetSemantics { }.graphicsLayer { alpha = weight * (1f - tracks.crossfade.value) },
                    )
                }
            }
            content(current, if (outgoing.isEmpty()) Modifier else Modifier.graphicsLayer {
                val progress = tracks.crossfade.value
                alpha = outgoing.getOrDefault(current, 0f) * (1f - progress) + progress
            })
        },
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints) }
        val width = labels.maxOf { it.width }
        val height = labels.maxOf { it.height }
        layout(width, height, alignmentLines = mapOf(IncomingLabelHeight to labels.last().height)) {
            labels.forEach { label ->
                val freeWidth = width - label.width
                val x = when (textAlign) {
                    TextAlign.Center -> freeWidth / 2
                    TextAlign.Right -> freeWidth
                    TextAlign.End -> if (layoutDirection == LayoutDirection.Ltr) freeWidth else 0
                    TextAlign.Start, TextAlign.Unspecified -> if (layoutDirection == LayoutDirection.Rtl) freeWidth else 0
                    else -> 0
                }
                label.place(x, 0)
            }
        }
    }
}

private data class TextMotionSizeElement(val tracks: TextMotionTracks) : ModifierNodeElement<TextMotionSizeNode>() {
    override fun create() = TextMotionSizeNode(tracks)

    override fun update(node: TextMotionSizeNode) {
        node.tracks = tracks
    }
}

private class TextMotionSizeNode(var tracks: TextMotionTracks) : Modifier.Node(), LayoutModifierNode {
    private var heightAnimation: Animatable<Float, *>? = null
    private var targetHeight: Int? = null
    private var animationJob: Job? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val child = measurable.measure(constraints)
        val incomingHeight = child[IncomingLabelHeight]
        val measuredHeight = if (incomingHeight >= 0) incomingHeight else child.height
        val previousHeight = targetHeight ?: tracks.restingHeight
        targetHeight = measuredHeight
        if (previousHeight != null && previousHeight != measuredHeight) {
            val animation = heightAnimation ?: Animatable(previousHeight.toFloat()).also { heightAnimation = it }
            animationJob?.cancel()
            animationJob = coroutineScope.launch {
                animation.animateTo(measuredHeight.toFloat(), tween(PageStateFadeInMillis))
            }
        }
        val height = heightAnimation?.value?.roundToInt() ?: measuredHeight
        return layout(child.width, constraints.constrainHeight(height)) { child.placeRelative(0, 0) }
    }

    override fun onReset() {
        animationJob?.cancel()
        heightAnimation = null
        targetHeight = null
    }
}

@Composable
internal fun <T : Any> InlineMetadata(
    value: T?,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val visibility = updateTransition(value != null, label = "Inline metadata")
    val layer = visibility.preferenceExpansionLayer(blur = true)
    visibility.AnimatedVisibility(
        visible = { it },
        modifier = modifier,
        enter = expandIn(ExpansionHeightSpring, expandFrom = Alignment.TopStart),
        exit = shrinkOut(ExpansionHeightSpring, shrinkTowards = Alignment.TopStart),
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

/** The parent owns membership so composing an existing lazy row never starts an entrance. */
internal class RevealList<T, K>(
    val entries: List<T>,
    private val membership: Transition<Set<K>>,
) {
    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Row(key: K, inline: Boolean = false, content: @Composable () -> Unit) {
        val visible = membership.createChildTransition(label = "Row membership") { key in it }
        val layer = visible.preferenceExpansionLayer(blur = true)
        if (inline) {
            visible.AnimatedVisibility(
                visible = { it },
                enter = expandIn(ExpansionHeightSpring, expandFrom = Alignment.TopStart),
                exit = shrinkOut(ExpansionHeightSpring, shrinkTowards = Alignment.TopStart),
            ) { Box(layer) { content() } }
        } else {
            PreferenceExpansion(visible, layer) { content() }
        }
    }

    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Heading(content: @Composable () -> Unit) {
        val visible = membership.createChildTransition(label = "Group membership") { it.isNotEmpty() }
        PreferenceExpansion(visible, visible.preferenceExpansionLayer(blur = true)) { content() }
    }
}

@Composable
internal fun <T, K> rememberRevealList(
    entries: List<T>,
    keyOf: (T) -> K,
): RevealList<T, K> {
    val keys: Set<K> = remember(entries) { entries.mapTo(linkedSetOf(), keyOf) }
    val membership = updateTransition(keys, label = "Visible rows")
    var previous by remember { mutableStateOf(entries) }
    val displayed = if (membership.currentState == keys && !membership.isRunning) entries else {
        remember(entries, previous) {
            entries.toMutableList().apply {
                // Leave each departing row in its old slot, including across interrupted edits.
                previous.forEachIndexed { index, entry ->
                    if (keyOf(entry) !in keys) add(index.coerceAtMost(size), entry)
                }
            }
        }
    }
    SideEffect { previous = displayed }
    return remember(displayed, membership) { RevealList(displayed, membership) }
}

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
                    Box(Modifier.padding(start = if (index == 0) 0.dp else 6.dp)) { chip(tag) }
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
    val visibility = updateTransition(visible, label = "Preference expansion")
    PreferenceExpansion(visibility, visibility.preferenceExpansionLayer(blur), alignment, content)
}

@Composable
internal fun PreferenceExpansion(
    visibility: Transition<Boolean>,
    contentModifier: Modifier,
    alignment: Alignment.Vertical = Alignment.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    visibility.AnimatedVisibility(
        visible = { it },
        enter = expandVertically(ExpansionHeightSpring, expandFrom = alignment),
        exit = shrinkVertically(ExpansionHeightSpring, shrinkTowards = alignment),
    ) {
        Column(modifier = contentModifier, content = content)
    }
}

@Composable
internal fun Transition<Boolean>.preferenceExpansionLayer(blur: Boolean): Modifier {
    val blurEnabled = blur && LocalMotionBlurEnabled.current
    val opacity = animateFloat(
        transitionSpec = { tween(180) },
        label = "Preference expansion opacity",
    ) { if (it) 1f else 0f }
    val clarity = if (blurEnabled) animateFloat(
        transitionSpec = { tween(if (targetState) 420 else 160, easing = FastOutSlowInEasing) },
        label = "Preference expansion blur",
    ) { if (it) 1f else 0f } else null
    val effectVisible by remember(opacity, clarity) {
        derivedStateOf { opacity.value != 1f || (clarity?.value ?: 1f) != 1f }
    }
    return if (effectVisible) Modifier.graphicsLayer {
        alpha = opacity.value
        val radius = ExpansionBlurRadius.toPx() * (1f - (clarity?.value ?: 1f))
        renderEffect = if (alpha > 0f && radius > 0.01f) BlurEffect(radius, radius, TileMode.Decal) else null
    } else Modifier
}

private fun GraphicsLayerScope.applyMotionBlur(maxRadius: Dp, fraction: Float) {
    val radius = maxRadius.toPx() * fraction
    if (radius > 0.01f) {
        val halo = maxRadius * 3
        outsets = LayerOutsets(left = halo, top = halo, right = halo, bottom = halo)
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    } else {
        outsets = LayerOutsets.Zero
        renderEffect = null
    }
}
