package app.hyperlpa.ui

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import app.hyperlpa.ui.components.HeaderBlurState
import app.hyperlpa.ui.components.HeaderViewport
import org.junit.Assert.*
import org.junit.Test
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBarState

class HeaderBlurStateTest {
    private val bar = TopAppBarState(-100f, -50f, -12f)
    private val scroll = object : ScrollBehavior {
        override val state = bar
        override val isPinned = false
        override val snapAnimationSpec: AnimationSpec<Float>? = null
        override val flingAnimationSpec: DecayAnimationSpec<Float>? = null
        override val nestedScrollConnection = object : NestedScrollConnection {}
    }
    private var measured = false
    private var backward = false
    private var forward = false
    private val viewport = HeaderViewport({ measured }, { backward }, { forward })

    @Test fun shortPageFallbackRequiresMeasurementAndTracksCollapse() {
        val blur = HeaderBlurState(viewport, scroll, 48f, true)
        assertFalse(blur.usesCollapseFallback)
        measured = true
        assertTrue(blur.usesCollapseFallback)
        assertTrue(blur.isContentScrolled)
        bar.heightOffset = 0f
        assertFalse(blur.isContentScrolled)
    }

    @Test fun longListTracksActualOverlapAtBothEnds() {
        measured = true
        val blur = HeaderBlurState(viewport, scroll, 48f, true)
        assertTrue(blur.usesCollapseFallback)
        // Larger text or a smaller window gives the same page a real scroll range.
        forward = true
        assertFalse(blur.usesCollapseFallback)
        forward = false
        backward = true
        assertFalse(blur.usesCollapseFallback)
        bar.contentOffset = -96f
        assertTrue(blur.isContentScrolled)
        backward = false
        assertTrue(blur.usesCollapseFallback)
    }

    @Test fun almostFittingPageUsesCollapseUntilItHasEnoughActualScrollForTheRamp() {
        measured = true
        forward = true
        var range = 12f
        val actual = HeaderViewport({ measured }, { backward }, { forward }, { range })
        val blur = HeaderBlurState(actual, scroll, 48f, true)
        assertTrue(blur.usesCollapseFallback)
        bar.contentOffset = 0f
        bar.heightOffset = -100f
        assertTrue(blur.isContentScrolled)
        range = 48f
        assertFalse(blur.usesCollapseFallback)
        range = 12f
        forward = false
        backward = true
        assertTrue(blur.usesCollapseFallback)
        bar.heightOffset = 0f
        backward = false
        assertFalse(blur.isContentScrolled)
    }

    @Test fun fixedHeaderTracksOnlyContentOverlap() {
        measured = true
        val blur = HeaderBlurState(viewport, scroll, 48f, false)
        assertFalse(blur.usesCollapseFallback)
        assertFalse(blur.isContentScrolled)
        backward = true
        assertTrue(blur.isContentScrolled)
    }
}
