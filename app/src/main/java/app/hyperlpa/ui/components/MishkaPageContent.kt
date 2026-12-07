package app.hyperlpa.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** First-item spacing after Scaffold padding, matching Mishka. */
enum class PageStart {
    Heading, // SmallTitle already supplies its native 8 dp top inset.
    Inset, // The first component already owns its 12 dp outer top inset.
    Viewport, // Centered state, full-bleed content or documented hero layout.
}

/** Marker contentType for inline page states that inspect individual LazyColumn item positions. */
internal object InlinePageStateContentType

private class StaticPageEntry(
    val key: Any?,
    val content: @Composable LazyItemScope.() -> Unit,
)

/**
 * Records the list DSL once so the first emitted item determines its top inset.
 * Conditional headings/errors are handled without adding a fake spacer item or
 * changing keys, indices, item scopes, animations or viewport-sized states.
 * Cards/inputs need 12 dp; explicitly marked headings/inset content need none.
 *
 * Pages built solely from static [item] blocks can also be emitted via [packedContent]
 * as a single measured column inside the [LazyColumn], giving exact total scroll height
 * from frame one so scrollbar length and thumb position stay completely steady.
 */
class MishkaPageContent(build: LazyListScope.() -> Unit) : LazyListScope {
    private val entries = mutableListOf<LazyListScope.() -> Unit>()
    private val staticEntries = mutableListOf<StaticPageEntry>()
    private var hasFirstItem = false
    private var hasDynamicItems = false
    var startsWithHeading = false
        private set
    var topPadding: Dp = 0.dp
        private set

    private fun first(contentType: Any?) {
        if (!hasFirstItem) {
            startsWithHeading = contentType == PageStart.Heading
            topPadding = if (contentType is PageStart) 0.dp else 12.dp
            hasFirstItem = true
        }
    }

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        first(contentType)
        if (contentType === InlinePageStateContentType) {
            hasDynamicItems = true
        } else if (!hasDynamicItems) {
            staticEntries += StaticPageEntry(key = key, content = content)
        }
        entries += { item(key = key, contentType = contentType, content = content) }
    }

    override fun items(
        count: Int,
        key: ((Int) -> Any)?,
        contentType: (Int) -> Any?,
        itemContent: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        hasDynamicItems = true
        if (count > 0 && !hasFirstItem) first(contentType(0))
        entries += { items(count = count, key = key, contentType = contentType, itemContent = itemContent) }
    }

    init { build() }

    val canPackStatic: Boolean
        get() = !hasDynamicItems && staticEntries.isNotEmpty()

    val content: LazyListScope.() -> Unit = {
        this@MishkaPageContent.entries.forEach { entry -> entry(this) }
    }

    val packedContent: LazyListScope.() -> Unit = {
        if (this@MishkaPageContent.canPackStatic) {
            val itemsToPack = this@MishkaPageContent.staticEntries
            item(key = "mishka-static-body") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    itemsToPack.forEachIndexed { index, entry ->
                        key(entry.key ?: index) {
                            entry.content(this@item)
                        }
                    }
                }
            }
        } else {
            this@MishkaPageContent.entries.forEach { entry -> entry(this) }
        }
    }
}
