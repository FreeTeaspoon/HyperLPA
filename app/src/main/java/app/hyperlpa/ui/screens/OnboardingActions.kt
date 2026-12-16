package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hyperlpa.R
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.theme.LocalDarkTheme
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.glass.BrightLargeTone
import com.haooz.softglass.glass.NoneFill
import com.haooz.softglass.platform.isRuntimeShaderEffectSupported
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource

internal val WelcomeButtonSize = 96.dp
private val WelcomeButtonTint = Color(0x66FFFFFF)
private val WelcomeArrowColor = Color(0xFF6B5A42)

@Composable
internal fun WelcomeArrowButton(
    backdrop: GlassBackdrop,
    highlight: InteractiveHighlight,
    enterProgress: () -> Float,
    warmupShader: Boolean,
    pressFrozen: () -> Boolean,
    expansionContainerColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.onboarding_get_started)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val liveGlass = NexioMaterial.glassEffectsEnabled() && isRuntimeShaderEffectSupported()
    val fallbackBackdrop = rememberCanvasBackdrop { drawRect(WelcomeButtonTint) }

    // Bind the circular glass button directly as Miuix's Component Expansion source so tapping it
    // expands smoothly out of the circle into the Language page (and Back collapses into it).
    Box(
        modifier = modifier
            .size(WelcomeButtonSize)
            .navTransitionSource(
                route = OnboardingNavRoute.Setup,
                cornerRadius = WelcomeButtonSize / 2,
                containerColor = expansionContainerColor,
                shape = CircleShape,
                sourceKey = "onboarding-welcome-circle",
            ),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onClick,
            backdrop = if (liveGlass) backdrop else fallbackBackdrop,
            contentDescription = label,
            enabled = enabled,
            buttonHeight = WelcomeButtonSize,
            containerColor = WelcomeButtonTint,
            fill = NoneFill,
            tone = BrightLargeTone,
            // POST_SHADER renders the live-tracking colored drop shadow + white caustic underneath.
            shadowAlpha = 0f,
            pressFrozen = pressFrozen,
            performHapticFeedback = true,
            externalHighlight = highlight,
            modifier = Modifier
                .testTag("onboarding-start")
                .graphicsLayer {
                    val enter = enterProgress().unit()
                    // On cold install frame 0 (hidden behind the black warmup veil), render at full
                    // opacity so HWUI genuinely compiles SOFT_GLASS_LIVE_SHADER + blur upfront
                    // instead of culling sub-1/255 alpha and stalling RenderThread at t=700ms.
                    alpha = if (warmupShader) 1f else enter
                    val s = if (warmupShader) 1f else 0.8f + 0.2f * enter
                    scaleX = s
                    scaleY = s
                },
        ) {
            Box(
                Modifier
                    .size(WelcomeButtonSize)
                    .graphicsLayer { if (rtl) scaleX = -1f }
                    .activationArrow(),
            )
        }
    }
}

private fun Modifier.activationArrow(): Modifier = drawWithCache {
    val center = Offset(size.width / 2f, size.height / 2f)
    val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val half = 38.dp.toPx() / 2f
    val delta = 18.dp.toPx() * 0.70710677f
    val tip = center.x + half
    val arrow = Path().apply {
        moveTo(center.x - half, center.y)
        lineTo(tip, center.y)
        moveTo(tip, center.y)
        lineTo(tip - delta, center.y - delta)
        moveTo(tip, center.y)
        lineTo(tip - delta, center.y + delta)
    }
    onDrawBehind {
        drawPath(arrow, WelcomeArrowColor, style = stroke)
    }
}

@Composable
internal fun OnboardingBackButton(
    backdrop: GlassBackdrop,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dark = LocalDarkTheme.current
    IconButton(
        onClick = onClick,
        enabled = enabled,
        icon = NexioIcons.ChevronBackward,
        backdrop = backdrop,
        contentDescription = stringResource(R.string.common_back),
        modifier = modifier,
        iconOffset = DpOffset((-2).dp, 0.dp),
        iconTint = if (dark) Color.White else Color(0xe6000000),
        performHapticFeedback = false,
    )
}

/**
 * Floating Nexio SoftGlass action capsule directly over the full-screen LayerBackdrop,
 * with no opaque footer band or gradient wash behind it.
 */
@Composable
internal fun FloatingSetupButton(
    label: String,
    backdrop: GlassBackdrop,
    enabled: Boolean,
    busy: Boolean,
    finish: Boolean,
    bottom: Dp,
    modifier: Modifier = Modifier,
    testTag: String? = "onboarding-next",
    onClick: () -> Unit,
) {
    WithoutTextMotion {
        Box(
            modifier = modifier
                .widthIn(max = 656.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = bottom),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(
                text = label,
                enabled = enabled,
                onClick = onClick,
                backdrop = backdrop,
                minHeight = 50.dp,
                fillColor = if (finish) Color.White else null,
                textColor = if (finish) Color.Black else if (busy) Color.Transparent else null,
                actionModifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
            )
            if (busy) {
                InfiniteProgressIndicator(size = 20.dp, color = Color.White)
            }
        }
    }
}
