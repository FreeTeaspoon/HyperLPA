package app.hyperlpa.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.ui.components.BackdropViewport
import app.hyperlpa.ui.components.effect.ProfileGradientBackdrop
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/** A transparent failed GPU program would expose the red source instead of the green capture. */
class BackdropRenderingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun profileGradientUsesCachedColorsOnTheFirstFrameAfterReopening() {
        val visible = mutableStateOf(true)
        val artwork = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
        }
        compose.setContent {
            MiuixTheme(colors = lightColorScheme(surface = Color.White)) {
                Box(Modifier.size(100.dp).background(Color.White).testTag("gradient")) {
                    if (visible.value) ProfileGradientBackdrop(artwork)
                }
            }
        }

        fun sample() = compose.onNodeWithTag("gradient").captureToImage().toPixelMap().let {
            it[it.width / 2, it.height / 2]
        }

        compose.waitUntil(timeoutMillis = 5_000) { sample().green < 0.8f }
        compose.waitForIdle()
        val settled = sample()

        compose.runOnIdle { visible.value = false }
        assertEquals(Color.White, sample())
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { visible.value = true }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(settled, sample())
    }

    @Test fun standardAndExtendedBlendsRenderCapturedPixelsWithAndWithoutMask() {
        val loading = mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                val backdrop = rememberLayerBackdrop(backgroundColor = Color.Green)
                val blends = listOf(
                    BlendColorEntry(Color(0xCC4A4A4A), BlurBlendMode.ColorBurn),
                    BlendColorEntry(Color(0xFF4F4F4F), BlurBlendMode.LinearLight),
                    BlendColorEntry(Color(0xFF1AF200), BlurBlendMode.Lab),
                )
                Box(Modifier.fillMaxSize()) {
                    BackdropViewport(backdrop, loading = loading.value) { Box(it.background(Color.Red)) }
                    Column {
                        repeat(4) { i ->
                            Box(Modifier.size(80.dp).testTag("capture$i").textureBlur(
                                backdrop, RoundedCornerShape(0.dp), blurRadius = if (i == 0) 0f else 150f,
                                colors = BlurColors(blendColors = if (i >= 2) blends else emptyList()),
                                contentBlendMode = if (i == 1 || i == 2) BlendMode.DstIn else BlendMode.SrcOver,
                            ).background(if (i == 1 || i == 2) Color.Black else Color.Transparent))
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1000)
        repeat(4) { i ->
            val pixels = compose.onNodeWithTag("capture$i").captureToImage().toPixelMap()
            val color = pixels[pixels.width / 2, pixels.height / 2]
            assertEquals(1f, color.alpha, .01f)
            assertTrue("Capture $i must render green instead of transparent red: $color", color.green > .5f && color.red < .15f)
        }
        compose.runOnIdle { loading.value = false }
        compose.mainClock.advanceTimeByFrame()
        val loaded = compose.onNodeWithTag("capture0").captureToImage().toPixelMap()
        assertEquals(Color.Red, loaded[loaded.width / 2, loaded.height / 2])
    }
}
