package app.hyperlpa.ui.screens

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.hyperlpa.R
import app.hyperlpa.ui.theme.LocalDarkTheme
import app.hyperlpa.ui.theme.LocalMotionBlurEnabled
import com.haooz.chedule.ui.activities.oobe.HYPEROS_LOGO_CENTER_RATIO
import com.haooz.chedule.ui.activities.oobe.HyperOSBackdropState
import com.haooz.chedule.ui.activities.oobe.HyperOSButtonShadowTransform
import com.haooz.chedule.ui.activities.oobe.HyperOSGlowBackdrop
import com.haooz.chedule.ui.activities.oobe.HyperOSWelcomeBackdrop
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.internal.GlassDragStretchRatio
import com.haooz.nexioui.internal.GlassDragTranslationDamping
import com.haooz.nexioui.internal.computeDragTransform
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val SetupBlue = Color(0xff3482ff)

internal fun setupBaseColor(dark: Boolean): Color =
    if (dark) Color(0xff111926) else Color(0xffeff6ff)

internal fun setupSurface(dark: Boolean) = Brush.verticalGradient(
    if (dark) listOf(Color(0xff15233b), Color(0xff111926), Color(0xff0b1019))
    else listOf(Color(0xffe3eeff), Color(0xffeff6ff), Color(0xfff8fbff)),
)

private val QuadOutEasing = Easing { t -> 1f - (1f - t) * (1f - t) }

@Volatile
private var cachedGlobeAtlas: ImageBitmap? = null

internal fun preloadOnboardingGlobe(resources: Resources): ImageBitmap {
    cachedGlobeAtlas?.let { return it }
    val decoded = BitmapFactory.decodeResource(resources, R.drawable.onboarding_globe)
        .asImageBitmap()
        .apply { prepareToDraw() }
    cachedGlobeAtlas = decoded
    return decoded
}

/**
 * Full-screen HyperOS 4 live mesh glow + black-to-bright ripple reveal + UDF-beveled
 * glass wordmark, shared by the Welcome and Ready screens.
 */
@Composable
internal fun WelcomeGlowHero(
    accessibilityLabel: String,
    playIntro: Boolean,
    startIntro: Boolean = true,
    animate: Boolean,
    animateDrift: Boolean = animate,
    active: Boolean,
    frozen: Boolean = false,
    exitProgress: () -> Float = { 0f },
    buttonBottomPadding: Dp = 0.dp,
    buttonAlpha: () -> Float = { 0f },
    buttonHighlight: InteractiveHighlight? = null,
    semanticsVisible: Boolean = true,
    glowBackdrop: HyperOSGlowBackdrop? = null,
    onIntroFinished: () -> Unit = {},
    onFrameRendered: () -> Unit = {},
) {
    val appName = stringResource(R.string.app_name)
    val wordmark = remember(appName) { OnboardingWordmarkCache.obtain(appName) }
    val blurEnabled = LocalMotionBlurEnabled.current
    val backdrop = remember {
        HyperOSBackdropState().apply {
            if (!playIntro || !animate) snapToSettled()
        }
    }
    var introLogoOpacity by remember { mutableFloatStateOf(if (!playIntro || !animate) 1f else 0f) }
    var introLogoScale by remember { mutableFloatStateOf(if (!playIntro || !animate) 1f else 0.848f) }
    var introLogoYRef by remember { mutableFloatStateOf(if (!playIntro || !animate) 0f else 234f) }

    LaunchedEffect(playIntro, startIntro, animate) {
        if (!playIntro || !animate) {
            backdrop.snapToSettled()
            introLogoOpacity = 1f
            introLogoScale = 1f
            introLogoYRef = 0f
            glowBackdrop?.bumpVersion()
            onFrameRendered()
            return@LaunchedEffect
        }
        if (!startIntro) return@LaunchedEffect
        coroutineScope {
            // Exact HyperOS 4 / Nexio AdmissionAnimator startup timeline (black -> bright pastel glow + white wave).
            launch {
                animate(0f, 1f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 109.6622f)) { value, _ ->
                    backdrop.lightProgress = value
                    onFrameRendered()
                }
            }
            launch {
                delay(120)
                animate(0f, 1f, animationSpec = tween(1000, easing = QuadOutEasing)) { value, _ ->
                    backdrop.rippleProgress = value
                    onFrameRendered()
                }
            }
            launch {
                delay(120)
                animate(0f, 1f, animationSpec = tween(850, easing = QuadOutEasing)) { value, _ ->
                    backdrop.rippleOpacity = value
                    onFrameRendered()
                }
            }
            launch {
                delay(150)
                animate(0f, 1.2f, animationSpec = tween(2000, easing = QuadOutEasing)) { value, _ ->
                    backdrop.waveProgress = value
                    onFrameRendered()
                }
            }
            launch {
                delay(150)
                animate(0f, 0.8f, animationSpec = tween(1800, easing = QuadOutEasing)) { value, _ ->
                    backdrop.waveOpacity = value
                    onFrameRendered()
                }
            }
            launch {
                delay(300)
                animate(0.4425f, 0.5f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 48.7383f)) { value, _ ->
                    backdrop.waveCenterY = value
                    onFrameRendered()
                }
            }
            launch {
                delay(300)
                animate(0f, 1f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 48.7383f)) { value, _ ->
                    introLogoOpacity = value
                    introLogoScale = 0.848f + (1f - 0.848f) * value
                    introLogoYRef = 234f * (1f - value)
                    onFrameRendered()
                }
            }
        }
        onIntroFinished()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val screenW = maxWidth
        val screenH = maxHeight
        val isTablet = screenW >= 600.dp
        val targetLogoWidthDp = (if (isTablet) wordmark.widthDpTablet else wordmark.widthDpPhone)
            .coerceAtMost(screenW.value * 0.82f).dp
        val targetLogoHeightDp = targetLogoWidthDp * (wordmark.logo.height.toFloat() / wordmark.logo.width.toFloat())
        val buttonSizePx = with(density) { WelcomeButtonSize.toPx() }
        val buttonCenterXPx = with(density) { screenW.toPx() * 0.5f }
        val buttonCenterYPx = with(density) { (screenH - buttonBottomPadding - WelcomeButtonSize / 2).toPx() }

        HyperOSWelcomeBackdrop(
            state = backdrop,
            logo = wordmark.logo,
            udf = wordmark.udf,
            logoWidthDpPhone = wordmark.widthDpPhone,
            logoWidthDpTablet = wordmark.widthDpTablet,
            active = active,
            frozen = frozen,
            animateDrift = animateDrift,
            exitProgress = exitProgress,
            introLogoOpacity = { introLogoOpacity },
            introLogoScale = { introLogoScale },
            introLogoYRef = { introLogoYRef },
            buttonCenterX = buttonCenterXPx,
            buttonCenterY = buttonCenterYPx,
            buttonHalf = if (buttonHighlight != null) buttonSizePx / 2f else 0f,
            buttonAlpha = buttonAlpha,
            buttonTransform = { drawDensity ->
                val hl = buttonHighlight
                if (hl == null) {
                    HyperOSButtonShadowTransform.Identity
                } else {
                    val drag = computeDragTransform(
                        width = buttonSizePx,
                        height = buttonSizePx,
                        fraction = 0f,
                        pressProgress = hl.pressProgress,
                        offset = hl.offset,
                        density = drawDensity,
                        stretchRatio = GlassDragStretchRatio,
                        translationDamping = GlassDragTranslationDamping,
                        pressScaleDp = 2f,
                    )
                    HyperOSButtonShadowTransform(
                        translationX = drag.translationX,
                        translationY = drag.translationY,
                        scaleX = drag.scaleX,
                        scaleY = drag.scaleY,
                        pressProgress = hl.pressProgress,
                    )
                }
            },
            blurEnabled = blurEnabled,
            glowBackdrop = glowBackdrop,
            onFrameRendered = onFrameRendered,
            modifier = Modifier.fillMaxSize(),
        )

        // Expose exact wordmark bounds to TalkBack and UI verification tests without drawing duplicate text.
        if (semanticsVisible) {
            val logoTopDp = screenH * HYPEROS_LOGO_CENTER_RATIO - targetLogoHeightDp / 2
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = logoTopDp)
                    .size(targetLogoWidthDp, targetLogoHeightDp)
                    .semantics {
                        heading()
                        text = AnnotatedString(appName)
                        contentDescription = accessibilityLabel
                    },
            )
        }
    }
}

// Each page owns its paths. Only the moving parts are redrawn, once per real visit.
// Geometry is authored on a 70-unit grid, independent of font and display density.
@Composable
internal fun SetupIllustration(kind: IllustrationKind, active: Boolean) {
    val ink = if (LocalDarkTheme.current) Color(0xff83b4ff) else SetupBlue
    if (kind == IllustrationKind.Language) {
        LanguageGlobe(ink, active)
        return
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1060, easing = LinearEasing))
        }
    }
    val stroke = remember { Stroke(4.4f, cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val sim = remember {
        Path().apply {
            moveTo(22f, 11f); lineTo(41f, 11f); lineTo(54f, 24f); lineTo(54f, 54f)
            quadraticTo(54f, 60f, 48f, 60f); lineTo(22f, 60f)
            quadraticTo(16f, 60f, 16f, 54f); lineTo(16f, 17f); quadraticTo(16f, 11f, 22f, 11f)
            close()
        }
    }
    val cloud = remember {
        Path().apply {
            moveTo(20f, 49f)
            cubicTo(3f, 49f, 3f, 25f, 20f, 25f)
            cubicTo(24f, 6f, 50f, 8f, 51f, 28f)
            cubicTo(65f, 28f, 66f, 49f, 50f, 49f)
        }
    }
    Canvas(Modifier.size(70.dp)) {
        val t = progress.value
        val pulse = sin(t * 3.1415927f)
        val bounce = sin(t * 6.2831855f) * (1f - t)
        val pivot = Offset(35f, 35f)
        scale(size.width / 70f, pivot = Offset.Zero) {
            fun line(x: Float, y: Float, x2: Float, y2: Float) =
                drawLine(ink, Offset(x, y), Offset(x2, y2), stroke.width, StrokeCap.Round)
            when (kind) {
                IllustrationKind.Reader -> rotate(-14f * bounce, pivot) {
                    translate(top = -6f * bounce) {
                        drawPath(sim, ink, style = stroke)
                        drawRoundRect(ink, Offset(25f, 33f), Size(20f, 16f), CornerRadius(4f), style = stroke)
                        line(35f, 34f, 35f, 48f)
                    }
                }
                IllustrationKind.Online -> {
                    drawPath(cloud, ink, style = stroke)
                    translate(top = -10f * bounce) {
                        line(35f, 36f, 35f, 58f)
                        line(26f, 49f, 35f, 58f)
                        line(44f, 49f, 35f, 58f)
                    }
                }
                IllustrationKind.Profiles -> repeat(3) { row ->
                    val y = 17f + row * 18f
                    val x = if (row == 1) 45f - 19f * pulse else 25f + 19f * pulse
                    line(11f, y, x - 6f, y)
                    line(x + 6f, y, 59f, y)
                    drawCircle(ink, 6f, Offset(x, y), style = stroke)
                }
                IllustrationKind.Language -> Unit
            }
        }
    }
}

// Nexio Schedule's 60 Hz globe rotation, starting directly on the first full-opacity frame
// (tile 6) so the icon is immediately visible alongside the page title, matching other steps.
@Composable
private fun LanguageGlobe(ink: Color, active: Boolean) {
    val resources = LocalResources.current
    val atlas by produceState(cachedGlobeAtlas, resources) {
        if (value == null) {
            value = withContext(Dispatchers.Default) { preloadOnboardingGlobe(resources) }
        }
    }
    val tint = remember(ink) { ColorFilter.tint(ink) }
    val frame = remember { Animatable(6f) }
    LaunchedEffect(active) {
        if (active) {
            frame.snapTo(6f)
            frame.animateTo(55f, tween(817, easing = LinearEasing))
        }
    }
    Canvas(Modifier.size(70.dp).testTag("onboarding-language-globe")) {
        val image = atlas ?: return@Canvas
        val index = frame.value.roundToInt().coerceIn(0, 55)
        val edge = image.width / 8
        drawImage(
            image = image,
            srcOffset = IntOffset((index % 8) * edge, (index / 8) * edge),
            srcSize = IntSize(edge, edge),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            colorFilter = tint,
        )
    }
}
