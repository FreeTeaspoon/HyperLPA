package app.hyperlpa.ui

import app.hyperlpa.ui.components.HeaderBlurState
import app.hyperlpa.ui.components.HeaderViewport
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderBlurStateTest {
    private var measured = false
    private var backward = false
    private var forward = false
    private val viewport = HeaderViewport({ measured }, { backward }, { forward })

    @Test fun titleCollapseAloneNeverMarksContentScrolledOnShortPages() {
        measured = true
        val blur = HeaderBlurState(viewport)
        assertFalse(blur.isContentScrolled)
        forward = true
        assertFalse(blur.isContentScrolled)
    }

    @Test fun contentScrolledFollowsActualBackwardOverlapOnly() {
        measured = true
        val blur = HeaderBlurState(viewport)
        assertFalse(blur.isContentScrolled)
        backward = true
        assertTrue(blur.isContentScrolled)
        backward = false
        assertFalse(blur.isContentScrolled)
    }
}
