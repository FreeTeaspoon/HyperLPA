package app.hyperlpa.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.ExperimentalTransitionApi
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.createChildTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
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
private val ExpansionBlurRadius = 8.dp
internal val ExpansionHeightSpring = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 420f,
    visibilityThreshold = IntSize.VisibilityThreshold,
)
private val IncomingLabelHeight = HorizontalAlignmentLine(::maxOf)
private var activeTextTransitions = 0

@Composable
internal fun WithoutTextMotion(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPlainTextMotion provides null, content = content)
}

private class TextMotionState(initialText: String) {
    var settled: String = initialText
    var restingHeight: Int? = null
    val measureRestingLabel = Modifier.onSizeChanged { restingHeight = it.height }
    var active: ActiveTextMotion? = null
}

private class ActiveTextMotion(initialText: String) {
    var current by mutableStateOf(initialText)
    var settled by mutableStateOf(initialText)
    var layers by mutableStateOf(emptyMap<String, Float>())
    var hasBlurTrack by mutableStateOf(false)
    val crossfade by lazy { Animatable(1f) }
    val blur by lazy { Animatable(0f) }
}

@Composable
internal fun PreferenceTextMotion(
    text: String,
    modifier: Modifier,
    textAlign: TextAlign,
    content: @Composable (String, Modifier) -> Unit,
) {
    // Most labels never change while mounted. Keep them on a single plain state holder
    // with zero snapshot state allocations until a text update actually happens.
    val state = remember { TextMotionState(text) }
    val existing = state.active
    if (existing == null) {
        if (text == state.settled) {
            content(text, modifier.then(state.measureRestingLabel))
            return
        }
        state.active = ActiveTextMotion(state.settled)
    }
    val motion = checkNotNull(state.active)
    val blurEnabled = LocalMotionBlurEnabled.current
    if (text == motion.settled && motion.current == motion.settled && motion.layers.isEmpty() && !motion.hasBlurTrack) {
        content(text, modifier.then(state.measureRestingLabel))
        return
    }

    LaunchedEffect(text) {
        if (text != motion.current) {
            val crossfade = motion.crossfade
            val progress = if (motion.layers.isEmpty()) 1f else crossfade.value
            val weights = motion.layers.mapValues { (_, alpha) -> alpha * (1f - progress) }.toMutableMap()
            weights[motion.current] = weights.getOrDefault(motion.current, 0f) + progress
            val animateBlur = blurEnabled && activeTextTransitions < MaxTextTransitions
            if (animateBlur) activeTextTransitions++
            try {
                crossfade.snapTo(0f)
                motion.layers = weights.filterValues { it > 0.01f }
                motion.current = text
                coroutineScope {
                    launch {
                        crossfade.animateTo(1f, tween(TextCrossfadeMillis, easing = FastOutSlowInEasing))
                        motion.layers = emptyMap()
                    }
                    if (animateBlur) {
                        val blur = motion.blur
                        motion.hasBlurTrack = true
                        val initialBlur = blur.value
                        if (initialBlur < 1f) {
                            val attack = ((1f - initialBlur) * TextBlurAttackMillis).roundToInt()
                                .coerceIn(TextBlurReattackMinimumMillis, TextBlurAttackMillis)
                            val easing = if (initialBlur > 0f) LinearOutSlowInEasing else FastOutSlowInEasing
                            blur.animateTo(1f, tween(attack, easing = easing))
                        }
                        blur.animateTo(0f, tween(TextBlurReleaseMillis, easing = FastOutSlowInEasing))
                    } else if (motion.hasBlurTrack) {
                        motion.blur.snapTo(0f)
                    }
                    motion.hasBlurTrack = false
                }
            } finally {
                if (animateBlur) activeTextTransitions--
            }
        } else {
            // A rapid retarget can cancel a transition before its replacement label is set.
            motion.layers = emptyMap()
            motion.hasBlurTrack = false
        }
        motion.settled = text
        state.settled = text
    }

    val outgoing = motion.layers
    Layout(
        modifier = modifier.then(TextMotionSizeElement(state)).then(
            if (blurEnabled && motion.hasBlurTrack) Modifier.graphicsLayer {
                applyMotionBlur(TextBlurRadius, motion.blur.value)
            } else Modifier,
        ),
        content = {
            outgoing.forEach { (value, weight) ->
                if (value != motion.current) {
                    content(
                        value,
                        Modifier.clearAndSetSemantics { }.graphicsLayer { alpha = weight * (1f - motion.crossfade.value) },
                    )
                }
            }
            content(motion.current, if (outgoing.isEmpty()) Modifier else Modifier.graphicsLayer {
                val progress = motion.crossfade.value
                alpha = outgoing.getOrDefault(motion.current, 0f) * (1f - progress) + progress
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

private data class TextMotionSizeElement(val state: TextMotionState) : ModifierNodeElement<TextMotionSizeNode>() {
    override fun create() = TextMotionSizeNode(state)

    override fun update(node: TextMotionSizeNode) {
        node.state = state
    }
}

private class TextMotionSizeNode(var state: TextMotionState) : Modifier.Node(), LayoutModifierNode {
    private var heightAnimation: Animatable<Float, *>? = null
    private var targetHeight: Int? = null
    private var animationJob: Job? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val child = measurable.measure(constraints)
        val incomingHeight = child[IncomingLabelHeight]
        val measuredHeight = if (incomingHeight >= 0) incomingHeight else child.height
        val previousHeight = targetHeight ?: state.restingHeight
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

/** The parent owns membership so composing an existing lazy row never starts an entrance. */
internal class RevealList<T, K>(
    val entries: List<T>,
    private val membership: Transition<Set<K>>,
    private val animated: Boolean,
) {
    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Row(key: K, inline: Boolean = false, content: @Composable () -> Unit) {
        if (!animated) {
            content()
            return
        }
        val visible = membership.createChildTransition(label = "Row membership") { key in it }
        val layer = visible.preferenceExpansionLayer(blur = true)
        if (inline) {
            visible.AnimatedVisibility(
                visible = { it },
                enter = expandHorizontally(ExpansionHeightSpring, expandFrom = Alignment.Start, clip = false),
                exit = shrinkHorizontally(ExpansionHeightSpring, shrinkTowards = Alignment.Start, clip = false),
            ) { Box(layer) { content() } }
        } else {
            PreferenceExpansion(visible, layer, clip = false) { content() }
        }
    }

    @OptIn(ExperimentalTransitionApi::class)
    @Composable
    fun Heading(content: @Composable () -> Unit) {
        if (!animated) {
            content()
            return
        }
        val visible = membership.createChildTransition(label = "Group membership") { it.isNotEmpty() }
        PreferenceExpansion(visible, visible.preferenceExpansionLayer(blur = true), clip = false) { content() }
    }
}

@Composable
internal fun <T, K> rememberRevealList(
    entries: List<T>,
    keyOf: (T) -> K,
): RevealList<T, K> {
    val keys: Set<K> = remember(entries) { entries.mapTo(linkedSetOf(), keyOf) }
    val initialKeys = remember { keys }
    var animated by remember { mutableStateOf(false) }
    if (!animated && keys != initialKeys) animated = true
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
    return remember(displayed, membership, animated) { RevealList(displayed, membership, animated) }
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
    var mounted by remember { mutableStateOf(visible) }
    val transitionState = remember { MutableTransitionState(visible) }
    if (visible) mounted = true
    if (!mounted) return
    transitionState.targetState = visible
    val visibility = rememberTransition(transitionState, label = "Preference expansion")
    PreferenceExpansion(
        visibility = visibility,
        contentModifier = visibility.preferenceExpansionLayer(blur),
        alignment = alignment,
        clip = !blur,
        content = content,
    )
}

@Composable
internal fun PreferenceExpansion(
    visibility: Transition<Boolean>,
    contentModifier: Modifier,
    alignment: Alignment.Vertical = Alignment.Top,
    clip: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    visibility.AnimatedVisibility(
        visible = { it },
        enter = expandVertically(ExpansionHeightSpring, expandFrom = alignment, clip = clip),
        exit = shrinkVertically(ExpansionHeightSpring, shrinkTowards = alignment, clip = clip),
    ) {
        Column(modifier = contentModifier, content = content)
    }
}

@Composable
internal fun Transition<Boolean>.preferenceExpansionLayer(blur: Boolean): Modifier {
    val blurEnabled = blur && LocalMotionBlurEnabled.current
    val opacity = animateFloat(
        transitionSpec = { tween(if (targetState) 180 else 140) },
        label = "Preference expansion opacity",
    ) { if (it) 1f else 0f }
    val clarity = if (blurEnabled) animateFloat(
        transitionSpec = { tween(if (targetState) 300 else 140, easing = FastOutSlowInEasing) },
        label = "Preference expansion blur",
    ) { if (it) 1f else 0f } else null
    val effectVisible by remember(opacity, clarity) {
        derivedStateOf { opacity.value != 1f || (clarity?.value ?: 1f) != 1f }
    }
    return if (effectVisible) Modifier.graphicsLayer {
        alpha = opacity.value
        applyMotionBlur(ExpansionBlurRadius, if (alpha > 0f) 1f - (clarity?.value ?: 1f) else 0f)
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
