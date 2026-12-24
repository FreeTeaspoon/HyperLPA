package app.hyperlpa.ui.components

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.hyperkit.motion.HyperDisclosureChevron
import dev.hyperkit.ui.HyperLoadingState
import dev.hyperkit.ui.HyperEmptyState
import dev.hyperkit.ui.HyperSubmitButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hyperlpa.R
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ECard
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.NoCardSelected
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    SmallTitle(
        text = text,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun GroupedCard(
    modifier: Modifier = Modifier,
    bottomSpacing: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = bottomSpacing),
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = if (onClick != null || onLongPress != null) {
            PressFeedbackType.Sink
        } else {
            PressFeedbackType.None
        },
        onClick = onClick,
        onLongPress = onLongPress,
        content = content,
    )
}

@Composable
fun DisclosurePreference(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
    summary: String? = null,
) {
    BasicComponent(
        title = title,
        summary = summary,
        endActions = { HyperDisclosureChevron(expanded) },
        onClick = onClick,
        onClickLabel = stringResource(if (expanded) R.string.accessibility_show_less else R.string.accessibility_show_more),
        role = Role.Button,
    )
}

@Composable
fun ValuePreference(title: String, value: String) {
    BasicComponent(
        title = title,
        summary = value,
        titleColor = BasicComponentDefaults.titleColor(
            disabledColor = MiuixTheme.colorScheme.onBackground,
        ),
        summaryColor = BasicComponentDefaults.summaryColor(
            disabledColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        ),
        enabled = false,
    )
}

@Composable
fun PrimaryPageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    WithoutTextMotion {
        HyperSubmitButton(
            text = text, onClick = onClick, enabled = enabled, busy = busy,
            modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
            submittingContentDescription = text,
        )
    }
}

@Composable
fun TipCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    TipCard(modifier = modifier) {
        Text(
            text = text,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun TipCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp, bottom = 6.dp),
        insideMargin = PaddingValues(0.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            content = content,
        )
    }
}

enum class PageStateKind {
    LOADING,
    EMPTY,
    ERROR,
    CONTENT,
}

// Loading, empty and error states share this line so switching between them does not jump.
// A bias scales the lift with the free space, which keeps short windows balanced.
val PageStateAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.12f)

val ProfilesStateIcon: VariableSymbol get() = MiuixIcons.Symbol.ECard

val ReaderStateIcon: VariableSymbol get() = MiuixIcons.Symbol.NoCardSelected

const val PageStateFadeInMillis = dev.hyperkit.ui.HyperPageStateFadeInMillis
const val PageStateFadeOutMillis = dev.hyperkit.ui.HyperPageStateFadeOutMillis

fun pageStateTransition(): ContentTransform = dev.hyperkit.ui.hyperPageStateTransition()

@Composable
internal fun MutationVisibility(
    visible: Boolean,
    resize: Boolean = true,
    content: @Composable () -> Unit,
) {
    val enter = fadeIn(tween(PageStateFadeInMillis))
    val exit = fadeOut(tween(PageStateFadeOutMillis))
    AnimatedVisibility(
        visible = visible,
        enter = if (resize) enter + expandVertically(tween(PageStateFadeInMillis), expandFrom = Alignment.Top) else enter,
        exit = if (resize) exit + shrinkVertically(tween(PageStateFadeOutMillis), shrinkTowards = Alignment.Top) else exit,
    ) { content() }
}

@Composable
internal fun <T> MutationContent(
    state: T,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            ContentTransform(
                fadeIn(tween(PageStateFadeInMillis)),
                fadeOut(tween(PageStateFadeOutMillis)),
                sizeTransform = SizeTransform { _, _ -> tween(PageStateFadeInMillis) },
            )
        },
        contentKey = contentKey,
        label = "in-place content",
    ) { content(it) }
}

internal val RowInsertion = tween<Float>(PageStateFadeInMillis)
internal val RowRemoval = tween<Float>(PageStateFadeOutMillis)

internal fun LazyItemScope.rowMutation(modifier: Modifier = Modifier): Modifier =
    modifier.animateItem(fadeInSpec = RowInsertion, fadeOutSpec = RowRemoval)

internal fun LazyListScope.mutationItem(
    key: String,
    contentType: Any? = null,
    animatePlacement: Boolean = true,
    content: @Composable () -> Unit,
) {
    item(key = key, contentType = contentType) {
        val modifier = if (animatePlacement) {
            rowMutation()
        } else {
            Modifier.animateItem(fadeInSpec = RowInsertion, placementSpec = null, fadeOutSpec = RowRemoval)
        }
        Box(modifier) { content() }
    }
}

/**
 * Cross-fades the complete result, including content, without changing external list state.
 */
@Composable
fun PageStateHost(
    state: PageStateKind,
    modifier: Modifier = Modifier,
    content: @Composable (PageStateKind) -> Unit,
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = { pageStateTransition() },
        contentAlignment = Alignment.Center,
        label = "page-state",
    ) { target ->
        content(target)
    }
}

@Composable
fun LoadingState(
    message: String,
    modifier: Modifier = Modifier,
) {
    WithoutTextMotion {
        HyperLoadingState(message, modifier, alignment = PageStateAlignment)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String = "",
    modifier: Modifier = Modifier,
    icon: VariableSymbol = MiuixIcons.Symbol.NoContent,
    showMessage: Boolean = false,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val visibleMessage = message.takeIf { showMessage && it.isNotBlank() }
    val stateDescription = if (visibleMessage == null) title else stringResource(
        app.hyperlpa.R.string.common_state_description,
        title,
        visibleMessage,
    )
    HyperEmptyState(
        title = title, message = message, modifier = modifier, icon = icon,
        showMessage = showMessage, actionText = actionText, onAction = onAction,
        alignment = PageStateAlignment, description = stateDescription,
    )
}

@Composable
fun ErrorState(
    title: String,
    message: String = "",
    modifier: Modifier = Modifier,
    icon: VariableSymbol = MiuixIcons.Symbol.Error1,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    EmptyState(
        title = title,
        message = message,
        modifier = modifier,
        icon = icon,
        showMessage = message.isNotBlank(),
        actionText = actionText,
        onAction = onAction,
    )
}

/** A continuous group with separately keyed, lazily composed rows. */
fun <T> androidx.compose.foundation.lazy.LazyListScope.lazyGroup(
    entries: List<T>,
    key: (T) -> Any,
    contentType: String,
    rowModifier: LazyItemScope.() -> Modifier = { rowMutation() },
    wrapRow: @Composable (T, @Composable () -> Unit) -> Unit = { _, content -> content() },
    row: @Composable (T) -> Unit,
) {
    items(count = entries.size, key = { "$contentType:${key(entries[it])}" }, contentType = { contentType }) { index ->
        val topRadius = if (index == 0) 16.dp else 0.dp
        val bottom = if (index == entries.lastIndex) 16.dp else 0.dp
        val entry = entries[index]
        wrapRow(entry) {
            Box(
                modifier = rowModifier().fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = if (index == entries.lastIndex) 6.dp else 0.dp)
                    .squircleClip(
                        topStart = topRadius,
                        topEnd = topRadius,
                        bottomEnd = bottom,
                        bottomStart = bottom,
                    )
                    .background(MiuixTheme.colorScheme.surfaceContainer),
            ) { row(entry) }
        }
    }
}

/** Track positions even before the first reorder. Membership changes already move
 * adjacent rows through HyperKit's reveal, so those offsets should follow it directly. */
@Composable
internal fun <K> rememberRowReorder(keys: List<K>): Boolean {
    var previous by remember { mutableStateOf(keys) }
    val reordered = remember(keys) {
        val retained = keys.toSet().intersect(previous.toSet())
        previous.filter { it in retained } != keys.filter { it in retained }
    }
    SideEffect { previous = keys }
    return reordered
}

/** Each lazy item paints its slice of the same rounded card, outside the row's blur layer. */
internal fun <T, K> LazyListScope.revealingPreferenceGroup(
    rows: RevealList<T, K>,
    state: LazyListState,
    contentType: String,
    key: (T) -> K,
    reorder: Boolean? = null,
    content: @Composable (T) -> Unit,
) {
    if (rows.entries.isEmpty()) {
        items(count = 0) {}
        return
    }
    fun itemKey(entry: T) = "$contentType:${key(entry)}"
    val firstKey = itemKey(rows.entries.first())
    val lastKey = itemKey(rows.entries.last())
    items(rows.entries.size, key = { itemKey(rows.entries[it]) }, contentType = { contentType }) { index ->
        val entry = rows.entries[index]
        val rowKey = itemKey(entry)
        val fill = MiuixTheme.colorScheme.surfaceContainer
        val rowClipPath = remember { Path() }
        val placement = if (reorder == null) Modifier else Modifier.animateItem(
            fadeInSpec = null,
            placementSpec = if (reorder) spring(stiffness = 420f) else snap(),
            fadeOutSpec = null,
        )
        Box(
            placement.fillMaxWidth()
                .padding(horizontal = 12.dp)
                .drawWithCache {
                    val visible = state.layoutInfo.visibleItemsInfo
                    val offset = visible.firstOrNull { it.key == rowKey }?.offset ?: 0
                    val first = visible.firstOrNull { it.key == firstKey }
                    val last = visible.firstOrNull { it.key == lastKey }
                    val radius = 16.dp.toPx()
                    // An offscreen end continues beyond this slice with a straight edge.
                    val top = first?.let { (it.offset - offset).toFloat() } ?: -radius
                    val bottom = last?.let { (it.offset + it.size - offset).toFloat() }
                        ?: (size.height + radius)
                    rowClipPath.rewind()
                    rowClipPath.addRoundRect(RoundRect(0f, top, size.width, bottom, CornerRadius(radius)))
                    onDrawWithContent {
                        clipRect {
                            drawPath(rowClipPath, fill)
                            clipPath(rowClipPath) { this@onDrawWithContent.drawContent() }
                        }
                    }
                },
        ) {
            rows.Row(key(entry)) { content(entry) }
        }
    }
    item("group-gap:$contentType", contentType = "group-gap") {
        rows.Group { Spacer(Modifier.height(6.dp)) }
    }
}
