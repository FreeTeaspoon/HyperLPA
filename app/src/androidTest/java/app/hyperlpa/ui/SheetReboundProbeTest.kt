package app.hyperlpa.ui

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.components.Os4BottomSheet
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet

class SheetReboundProbeTest {
    @get:Rule val rule = createComposeRule()
    @Test fun glass() = probe(true)
    @Test fun overlay() = probe(false)

    private fun probe(glass: Boolean) {
        val clock = rule.mainClock
        var show by mutableStateOf(true)
        var requested = -1L
        var finished = -1L
        val dismiss = { requested = clock.currentTime; show = false }
        val done = { finished = clock.currentTime }
        rule.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                Scaffold {
                    val sheet = Modifier.testTag("probe")
                    if (glass) {
                        Os4BottomSheet(show, dismiss, modifier = sheet, title = "Glass", onDismissFinished = done) {
                            Box(Modifier.fillMaxWidth().height(220.dp))
                        }
                    } else {
                        OverlayBottomSheet(show, modifier = sheet, title = "Overlay", onDismissRequest = dismiss, onDismissFinished = done) {
                            Box(Modifier.fillMaxWidth().height(220.dp))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        clock.autoAdvance = false
        val root = rule.onRoot()
        fun y() = rule.onAllNodesWithTag("probe", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top
        for (delay in listOf(-1, 96, 240, 288, 320, 352, 384, 416, 480, 800)) {
            rule.runOnIdle { show = true; requested = -1; finished = -1 }
            clock.advanceTimeBy(1104)
            val rest = y()!!
            val handleY = rest + with(rule.density) { 12.dp.toPx() }
            if (delay >= 0) {
                root.performTouchInput {
                    down(Offset(centerX, handleY))
                    for (i in 1..16) moveTo(Offset(centerX, handleY - rest * 0.84f * i / 16), 16)
                    advanceEventTime(128)
                }
                clock.advanceTimeBy(32)
            }
            val pulled = y()
            if (delay >= 0) {
                root.performTouchInput { up() }
                clock.advanceTimeBy(delay.toLong())
            }
            val rebound = y()
            root.performTouchInput { click(Offset(centerX, rest * 0.3f)) }
            clock.advanceTimeBy(80)
            val after = y()
            clock.advanceTimeBy(896)
            rule.waitForIdle()
            Log.i("SheetProbe", "glass=$glass delay=$delay rest=$rest pulled=$pulled before=$rebound after80=$after request=$requested finish=$finished elapsed=${finished-requested}")
            check(requested >= 0 && finished >= requested && y() == null)
        }
        clock.autoAdvance = true
    }
}
