package app.hyperlpa.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import app.hyperlpa.ui.theme.LocalMotionBlurEnabled
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

@Serializable
internal sealed interface OnboardingNavRoute : NavKey {
    @Serializable data object Welcome : OnboardingNavRoute
    @Serializable data object Setup : OnboardingNavRoute
}

internal enum class SetupStep { Language, Reader, Online, Profiles, Ready }

internal enum class IllustrationKind { Language, Reader, Online, Profiles }

internal fun Float.unit() = coerceIn(0f, 1f)

/**
 * Continuous step track inside the Setup container (Language -> Reader -> Online -> Profiles -> Ready),
 * using Nexio's 270 ms zoom + fade + focus-blur transition across every setup step.
 */
@Stable
internal class SetupStepMotion(initial: SetupStep) {
    var target by mutableStateOf(initial)
        private set
    var source by mutableStateOf(initial)
        private set
    private val position = Animatable(initial.ordinal.toFloat())
    var prepared by mutableStateOf(initial)
        private set

    val moving get() = source != target
    val positionValue get() = position.value
    val finish get() = visibility(SetupStep.Ready)

    fun visibility(step: SetupStep): Float = (1f - abs(position.value - step.ordinal)).unit()

    fun advance() {
        if (!moving && target != SetupStep.Ready) {
            move(SetupStep.entries[target.ordinal + 1])
        }
    }

    fun back() {
        if (target != SetupStep.Language && (!moving || source < target)) {
            move(SetupStep.entries[target.ordinal - 1])
        }
    }

    private fun move(step: SetupStep) {
        source = target
        target = step
    }

    suspend fun settle(animationsEnabled: Boolean, prepareAllowed: Boolean = true) {
        val end = target.ordinal.toFloat()
        if (animationsEnabled && moving) {
            position.animateTo(end, tween(270, easing = FastOutSlowInEasing))
        } else {
            position.snapTo(end)
        }
        source = target
        if (prepareAllowed) {
            withFrameNanos { }
            prepared = SetupStep.entries.getOrNull(target.ordinal + 1) ?: target
        }
    }
}

@Composable
internal fun rememberSetupStepMotion(
    animationsEnabled: Boolean,
    prepareAllowed: Boolean = true,
): SetupStepMotion {
    val motion = rememberSaveable(
        saver = Saver(
            save = { it.target.name },
            restore = { SetupStepMotion(SetupStep.valueOf(it)) },
        ),
    ) { SetupStepMotion(SetupStep.Language) }
    LaunchedEffect(motion.target, animationsEnabled, prepareAllowed) {
        motion.settle(animationsEnabled, prepareAllowed)
    }
    return motion
}

// A prepared neighbour is measured, but never placed, drawn, announced or hit-tested.
internal fun Modifier.setupPage(visible: Boolean) = layout { measurable, constraints ->
    val page = measurable.measure(constraints)
    layout(page.width, page.height) { if (visible) page.place(0, 0) }
}

internal fun GraphicsLayerScope.focusBlur(radiusDp: Float) {
    val radius = radiusDp * density
    if (radius >= 0.5f && alpha > 0.001f) {
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    } else {
        renderEffect = null
    }
}

@Composable
internal fun Modifier.setupStepLayer(step: SetupStep, motion: SetupStepMotion): Modifier {
    val blur = LocalMotionBlurEnabled.current
    return graphicsLayer {
        val visible = motion.visibility(step)
        val away = 1f - visible
        alpha = visible
        val zoom = 0.985f + 0.015f * visible
        scaleX = zoom
        scaleY = zoom
        outsets = LayerOutsets.Zero
        if (blur && away > 0.001f) {
            focusBlur(8f * away)
        } else {
            renderEffect = null
        }
    }
}

private fun homeSpring(t: Float): Float {
    if (t >= 1f) return 1f
    // Unit step response, damping ratio .65 and natural angular frequency 10.5.
    return 1f - exp(-6.825f * t) * (cos(7.98f * t) + 0.855f * sin(7.98f * t))
}

@Composable
internal fun rememberSetupHandoff() = run {
    val blur = LocalMotionBlurEnabled.current
    remember(blur) {
        navGraphicsTransition(
            motion = NavMotion(programmatic = NavSettleSpec.Tween(durationMillis = 700, easing = LinearEasing)),
            scrim = { 0f },
        ) { entry ->
            val depth = entry.relativeDepth
            if (depth > 0f) {
                val exit = (depth * 700f / 360f).unit()
                scaleX = 1f - 0.2f * homeSpring(exit)
                scaleY = scaleX
                alpha = 1f - sin(exit * 1.5707964f)
                if (blur && alpha > 0.01f) {
                    val radius = 8.dp.toPx() * exit
                    if (radius > 0.01f) renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                }
            } else {
                val enter = (1f + depth).unit()
                scaleX = 1f + 0.36f * (1f - homeSpring(enter))
                scaleY = scaleX
                alpha = sin(((700f * enter - 60f) / 230f).unit() * 1.5707964f)
            }
        }
    }
}
