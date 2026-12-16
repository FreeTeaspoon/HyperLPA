package app.hyperlpa.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hyperlpa.R
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.glassPress
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bluetooth
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.ECard
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.NoCardSelected
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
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
    val rotation = animateFloatAsState(
        targetValue = if (expanded) -90f else 90f,
        animationSpec = tween(200),
        label = "Disclosure chevron",
    )
    val layoutDirection = LocalLayoutDirection.current
    BasicComponent(
        title = title,
        summary = summary,
        endActions = {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                contentDescription = null,
                modifier = Modifier.size(22.dp).graphicsLayer {
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    rotationZ = if (rtl) -rotation.value else rotation.value
                    scaleX = if (rtl) -1f else 1f
                },
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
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
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
        contentAlignment = Alignment.Center) {
        TextButton(
            text = if (busy) "" else text,
            onClick = onClick,
            enabled = enabled && !busy,
            colors = ButtonDefaults.textButtonColorsPrimary(),
            modifier = Modifier.fillMaxWidth().semantics {
                if (busy) {
                    contentDescription = text
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
            },
        )
        if (busy) {
            InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onPrimary)
        }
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

object EmptyStateSpec {
    val IconSize = 56.dp
    val IconSpacing = 14.dp
    val TextSize = 17.sp
    val TextWeight = FontWeight.Normal
    const val TextAlpha = 0.7f
    val SubtitleSpacing = 6.dp
    val SubtitleSize = 13.sp
    const val SubtitleAlpha = 0.5f
    val ActionSpacing = 16.dp
}

private fun emptyStateIconWeight(icon: VariableSymbol): Float = when (icon) {
    MiuixIcons.Symbol.Search,
    MiuixIcons.Symbol.Bluetooth,
    -> SymbolWeights.Medium
    else -> icon.defaultWeight
}

const val PageStateFadeInMillis = 150
const val PageStateFadeOutMillis = 120

fun pageStateTransition(): ContentTransform = ContentTransform(
    targetContentEnter = fadeIn(tween(PageStateFadeInMillis)),
    initialContentExit = fadeOut(tween(PageStateFadeOutMillis)),
    sizeTransform = null,
)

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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 56.dp)
            .semantics(mergeDescendants = true) { contentDescription = message },
        contentAlignment = PageStateAlignment,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            InfiniteProgressIndicator(size = 20.dp)
            Spacer(Modifier.height(10.dp))
            CompositionLocalProvider(LocalPlainTextMotion provides null) {
                Text(
                    text = message,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body1,
                    textAlign = TextAlign.Center,
                )
            }
        }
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
        contentAlignment = PageStateAlignment,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 280.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = stateDescription
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        symbol = icon,
                        weight = emptyStateIconWeight(icon),
                        defaultSize = EmptyStateSpec.IconSize,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(EmptyStateSpec.IconSize),
                    tint = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
                Spacer(Modifier.height(EmptyStateSpec.IconSpacing))
                Text(
                    text = title,
                    fontSize = EmptyStateSpec.TextSize,
                    fontWeight = EmptyStateSpec.TextWeight,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = EmptyStateSpec.TextAlpha),
                    textAlign = TextAlign.Center,
                )
                if (visibleMessage != null) {
                    Spacer(Modifier.height(EmptyStateSpec.SubtitleSpacing))
                    Text(
                        text = visibleMessage,
                        fontSize = EmptyStateSpec.SubtitleSize,
                        fontWeight = FontWeight.Normal,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = EmptyStateSpec.SubtitleAlpha),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(EmptyStateSpec.ActionSpacing))
                EmptyStateActionButton(text = actionText, onClick = onAction)
            }
        }
    }
}

@Composable
private fun EmptyStateActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.72f else 1f,
        animationSpec = tween(90),
        label = "empty-state-action-alpha",
    )
    val containerColor = GlassDialogButtonDefaults.buttonColors(GlassDialogButtonRole.Normal).color
    Box(
        modifier = modifier
            .glassPress(interactionSource)
            .graphicsLayer { alpha = pressedAlpha }
            .clip(CircleShape)
            .background(containerColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minWidth = 72.dp, minHeight = 36.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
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

/** Each lazy item paints its slice of the same rounded card, outside the row's blur layer. */
internal fun <T, K> LazyListScope.revealingPreferenceGroup(
    rows: RevealList<T, K>,
    state: LazyListState,
    contentType: String,
    key: (T) -> K,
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
        val bottomGap = 6.dp
        val rowClipPath = remember { Path() }
        Box(
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = if (rowKey == lastKey) bottomGap else 0.dp)
                .drawWithCache {
                    val visible = state.layoutInfo.visibleItemsInfo
                    val offset = visible.firstOrNull { it.key == rowKey }?.offset ?: 0
                    val first = visible.firstOrNull { it.key == firstKey }
                    val last = visible.firstOrNull { it.key == lastKey }
                    val radius = 16.dp.toPx()
                    // An offscreen end continues beyond this slice with a straight edge.
                    val top = first?.let { (it.offset - offset).toFloat() } ?: -radius
                    val bottom = last?.let { (it.offset + it.size - bottomGap.roundToPx() - offset).toFloat() }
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
}
