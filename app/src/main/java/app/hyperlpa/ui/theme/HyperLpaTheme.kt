package app.hyperlpa.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.normalizedInterfaceScale
import app.hyperlpa.data.settings.ThemeAccent
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.data.settings.ThemePalette
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.material.DefaultRuntimeShaderCache
import top.yukonga.miuix.kmp.material.LocalRuntimeShaderCache
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.theme.platformDynamicColors
import top.yukonga.miuix.kmp.theme.prewarmPlatformDynamicColors
import top.yukonga.miuix.kmp.theme.resolveDynamicColors

val LocalBlurEnabled = staticCompositionLocalOf { true }
internal val LocalMotionBlurEnabled = dev.hyperkit.motion.LocalHyperBlurEnabled
val LocalPlatformDensity = staticCompositionLocalOf<Density?> { null }
val LocalDarkTheme = staticCompositionLocalOf { false }

private data class SeedPaletteCacheKey(
    val seedArgb: Int,
    val paletteStyle: ThemePaletteStyle,
    val dark: Boolean,
)

private val seedPaletteCache = ConcurrentHashMap<SeedPaletteCacheKey, Colors>()

private fun cachedSeedColors(
    seed: Color,
    paletteStyle: ThemePaletteStyle,
    dark: Boolean,
): Colors {
    val key = SeedPaletteCacheKey(seed.toArgb(), paletteStyle, dark)
    seedPaletteCache[key]?.let { return it }
    val resolved = resolveDynamicColors(
        seed = seed,
        colorSpec = ThemeColorSpec.Spec2025,
        paletteStyle = paletteStyle,
        dark = dark,
    )
    if (seedPaletteCache.size > 48) seedPaletteCache.clear()
    seedPaletteCache[key] = resolved
    return resolved
}

@Composable
fun HyperLpaTheme(
    settings: AppSettings,
    forceDarkSystemBars: Boolean = false,
    content: @Composable () -> Unit,
) {
    // The library's local default creates a separate cache for every consumer.
    // Keep compiled blur programs across route disposal and reopening instead.
    val shaderCache = remember { DefaultRuntimeShaderCache() }
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorMode = when {
        !settings.useMonet && settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.Light
        !settings.useMonet && settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.Dark
        !settings.useMonet -> ColorSchemeMode.System
        settings.themeMode == ThemeMode.LIGHT -> ColorSchemeMode.MonetLight
        settings.themeMode == ThemeMode.DARK -> ColorSchemeMode.MonetDark
        else -> ColorSchemeMode.MonetSystem
    }
    val paletteStyle = settings.palette.toMiuixPalette()

    // Pre-warm Monet dynamic palettes off the UI thread so toggling Monet on hits cache in O(1).
    LaunchedEffect(context, isDark, settings.accent, paletteStyle) {
        withContext(Dispatchers.Default) {
            if (settings.accent == ThemeAccent.SYSTEM) {
                prewarmPlatformDynamicColors(context, isDark)
            } else {
                cachedSeedColors(settings.accent.seedColor, paletteStyle, isDark)
            }
        }
    }

    val staticLightColors = remember { lightColorScheme() }
    val staticDarkColors = remember { darkColorScheme() }
    val generatedColors = when {
        !settings.useMonet -> if (isDark) staticDarkColors else staticLightColors
        settings.accent == ThemeAccent.SYSTEM -> platformDynamicColors(isDark)
        else -> remember(settings.accent, paletteStyle, isDark) {
            cachedSeedColors(settings.accent.seedColor, paletteStyle, isDark)
        }
    }
    val colors = remember(generatedColors, isDark, settings.useMonet, settings.pureBlack) {
        if (settings.useMonet && isDark && settings.pureBlack) {
            generatedColors.copy(surface = Color.Black)
        } else {
            generatedColors
        }
    }

    val interfaceScale by animateFloatAsState(normalizedInterfaceScale(settings.densityScale), tween(150), label = "Interface scale")
    val platformDensity = LocalDensity.current
    val scaledDensity = remember(platformDensity, interfaceScale) {
        Density(
            density = platformDensity.density * interfaceScale,
            fontScale = platformDensity.fontScale,
        )
    }
    SystemBarsEffect(isDark = isDark || forceDarkSystemBars)
    MiuixTheme(
        colors = colors,
        colorSchemeMode = colorMode,
        animateColors = true,
        colorAnimationMillis = 180,
    ) {
        CompositionLocalProvider(
            LocalRuntimeShaderCache provides shaderCache,
            LocalDensity provides scaledDensity,
            LocalPlatformDensity provides platformDensity,
            LocalBlurEnabled provides settings.blurEnabled,
            LocalMotionBlurEnabled provides settings.blurEnabled,
            LocalDarkTheme provides isDark,
        ) {
            ThemeContentColorBridge(content)
        }
    }
}

@Composable
private fun ThemeContentColorBridge(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides MiuixTheme.colorScheme.onSurface,
        content = content,
    )
}

/**
 * Keeps [content] at a stable composition slot while switching between normal in-place color
 * animation (when [active] is false) and a single-recomposition GPU [GraphicsLayer] crossfade
 * (when [active] is true, such as the zoomed-out shell behind the appearance editor).
 */
@Composable
internal fun PaletteCrossfadeHost(
    active: Boolean,
    content: @Composable () -> Unit,
) {
    val targetColors = MiuixTheme.settledColorScheme
    val targetMode = MiuixTheme.colorSchemeMode
    val graphicsContext = LocalGraphicsContext.current
    val layers = if (active) {
        remember(graphicsContext) {
            graphicsContext.createGraphicsLayer() to graphicsContext.createGraphicsLayer()
        }.also { (layerA, layerB) ->
            DisposableEffect(graphicsContext, layerA, layerB) {
                onDispose {
                    graphicsContext.releaseGraphicsLayer(layerA)
                    graphicsContext.releaseGraphicsLayer(layerB)
                }
            }
        }
    } else {
        null
    }

    var committedColors by remember { mutableStateOf(targetColors) }
    var committedMode by remember { mutableStateOf(targetMode) }
    var activeLayerIndex by remember { mutableIntStateOf(0) }
    var hasSnapshot by remember { mutableStateOf(false) }
    var captureGate by remember { mutableStateOf<CompletableDeferred<Unit>?>(null) }
    val outgoingAlpha = remember { Animatable(0f) }

    if (!active) {
        if (committedColors !== targetColors) committedColors = targetColors
        if (committedMode != targetMode) committedMode = targetMode
        if (hasSnapshot) hasSnapshot = false
        if (captureGate != null) captureGate = null
    }

    LaunchedEffect(active, targetColors, targetMode) {
        if (!active) {
            outgoingAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        if (targetColors !== committedColors || targetMode != committedMode) {
            val gate = CompletableDeferred<Unit>()
            captureGate = gate
            try {
                withTimeoutOrNull(64L) { gate.await() }
            } finally {
                if (captureGate === gate) captureGate = null
            }
            if (gate.isCompleted) {
                activeLayerIndex = 1 - activeLayerIndex
                hasSnapshot = true
                outgoingAlpha.snapTo(1f)
            }
            committedColors = targetColors
            committedMode = targetMode
            if (hasSnapshot) {
                outgoingAlpha.animateTo(0f, animationSpec = tween(180))
                hasSnapshot = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                val activeLayers = layers
                if (!active || activeLayers == null) {
                    drawContent()
                    return@drawWithContent
                }
                val (layerA, layerB) = activeLayers
                val gate = captureGate
                if (gate != null && !gate.isCompleted) {
                    if (size.width > 0f && size.height > 0f) {
                        val nextLayer = if (activeLayerIndex == 0) layerB else layerA
                        val prevLayer = if (activeLayerIndex == 0) layerA else layerB
                        nextLayer.record {
                            this@drawWithContent.drawContent()
                            if (hasSnapshot && outgoingAlpha.value > 0.001f) {
                                prevLayer.alpha = outgoingAlpha.value
                                drawLayer(prevLayer)
                            }
                        }
                        nextLayer.alpha = 1f
                        drawLayer(nextLayer)
                        gate.complete(Unit)
                    } else {
                        drawContent()
                    }
                } else {
                    drawContent()
                    if (hasSnapshot) {
                        val alpha = outgoingAlpha.value
                        if (alpha > 0.001f) {
                            val overlay = if (activeLayerIndex == 0) layerA else layerB
                            overlay.alpha = alpha
                            drawLayer(overlay)
                        }
                    }
                }
            },
    ) {
        MiuixTheme(
            colors = if (active) committedColors else targetColors,
            colorSchemeMode = if (active) committedMode else targetMode,
            animateColors = !active,
            colorAnimationMillis = 180,
        ) {
            ThemeContentColorBridge(content)
        }
    }
}

@Composable
private fun SystemBarsEffect(isDark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(isDark) {
        (view.context.findActivity() as? ComponentActivity)?.let { activity ->
            activity.applyHyperLpaSystemBars(isDark)
        }
        onDispose {}
    }
}

internal fun ComponentActivity.applyHyperLpaSystemBars(isDark: Boolean) {
    val barStyle = SystemBarStyle.auto(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
    ) { isDark }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val ThemeAccent.seedColor: Color
    get() = when (this) {
        ThemeAccent.SYSTEM,
        ThemeAccent.BLUE,
        -> Color(0xFF3482FF)
        ThemeAccent.PURPLE -> Color(0xFF6750A4)
        ThemeAccent.PINK -> Color(0xFFB0006D)
        ThemeAccent.RED -> Color(0xFFBA1A1A)
        ThemeAccent.ORANGE -> Color(0xFFB65D00)
        ThemeAccent.YELLOW -> Color(0xFF7D5700)
        ThemeAccent.GREEN -> Color(0xFF006D3B)
        ThemeAccent.TEAL -> Color(0xFF006A6A)
    }

private fun ThemePalette.toMiuixPalette(): ThemePaletteStyle = when (this) {
    ThemePalette.TONAL_SPOT -> ThemePaletteStyle.TonalSpot
    ThemePalette.NEUTRAL -> ThemePaletteStyle.Neutral
    ThemePalette.VIBRANT -> ThemePaletteStyle.Vibrant
    ThemePalette.EXPRESSIVE -> ThemePaletteStyle.Expressive
    ThemePalette.RAINBOW -> ThemePaletteStyle.Rainbow
    ThemePalette.FRUIT_SALAD -> ThemePaletteStyle.FruitSalad
    ThemePalette.MONOCHROME -> ThemePaletteStyle.Monochrome
    ThemePalette.FIDELITY -> ThemePaletteStyle.Fidelity
    ThemePalette.CONTENT -> ThemePaletteStyle.Content
}
