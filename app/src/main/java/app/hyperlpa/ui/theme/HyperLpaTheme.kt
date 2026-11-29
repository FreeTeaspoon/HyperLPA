package app.hyperlpa.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.normalizedInterfaceScale
import app.hyperlpa.data.settings.ThemeAccent
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.data.settings.ThemePalette
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import top.yukonga.miuix.kmp.theme.platformDynamicColors
import top.yukonga.miuix.kmp.material.DefaultRuntimeShaderCache
import top.yukonga.miuix.kmp.material.LocalRuntimeShaderCache

val LocalBlurEnabled = staticCompositionLocalOf { true }
internal val LocalBlurAmount = staticCompositionLocalOf<State<Float>?> { null }
internal val LocalMotionBlurEnabled = compositionLocalOf { true }
val LocalPlatformDensity = staticCompositionLocalOf<Density?> { null }
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun HyperLpaTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    // The library's local default creates a separate cache for every consumer.
    // Keep compiled blur programs across route disposal and reopening instead.
    val shaderCache = remember { DefaultRuntimeShaderCache() }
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
    val dynamicSeed = if (settings.useMonet && settings.accent == ThemeAccent.SYSTEM) {
        platformDynamicColors(isDark).primary
    } else {
        null
    }
    val keyColor = when {
        !settings.useMonet -> null
        settings.accent == ThemeAccent.SYSTEM -> dynamicSeed
        else -> settings.accent.seedColor
    }
    val controller = remember(colorMode, keyColor, settings.palette) {
        ThemeController(
            colorSchemeMode = colorMode,
            keyColor = keyColor,
            colorSpec = ThemeColorSpec.Spec2025,
            paletteStyle = settings.palette.toMiuixPalette(),
        )
    }
    val generatedColors = controller.currentColors()
    val colors = remember(generatedColors, isDark, settings.useMonet, settings.pureBlack) {
        if (settings.useMonet && isDark && settings.pureBlack) {
            generatedColors.copy(background = Color.Black, surface = Color.Black)
        } else {
            generatedColors
        }
    }

    val interfaceScale by animateFloatAsState(normalizedInterfaceScale(settings.densityScale), tween(150), label = "Interface scale")
    val blurAmount = animateFloatAsState(if (settings.blurEnabled) 1f else 0f, tween(150), label = "Blur amount")
    val keepBackdrop by remember(blurAmount) { derivedStateOf { blurAmount.value > 0f } }
    AnimatedPaletteTheme(controller, colors) {
        val platformDensity = LocalDensity.current
        val scaledDensity = remember(platformDensity, interfaceScale) {
            Density(
                density = platformDensity.density * interfaceScale,
                fontScale = platformDensity.fontScale,
            )
        }
        SystemBarsEffect(isDark = isDark)
        CompositionLocalProvider(
            LocalRuntimeShaderCache provides shaderCache,
            LocalDensity provides scaledDensity,
            LocalPlatformDensity provides platformDensity,
            LocalBlurEnabled provides (settings.blurEnabled || keepBackdrop),
            LocalBlurAmount provides blurAmount,
            LocalMotionBlurEnabled provides settings.blurEnabled,
            LocalDarkTheme provides isDark,
            LocalContentColor provides MiuixTheme.colorScheme.onSurface,
            content = content,
        )
    }
}

@Composable
private fun AnimatedPaletteTheme(controller: ThemeController, colors: Colors, content: @Composable () -> Unit) {
    // Palette frames only update this theme. Resolving Android's dynamic palette stays outside it.
    var displayColors by remember { mutableStateOf(colors) }
    LaunchedEffect(colors) {
        val from = displayColors
        if (from !== colors) {
            animate(0f, 1f, animationSpec = tween(180)) { fraction, _ ->
                displayColors = interpolatePalette(from, colors, fraction)
            }
            displayColors = colors
        }
    }
    MiuixTheme(controller = controller) {
        MiuixTheme(colors = displayColors, content = content)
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

private fun interpolatePalette(from: Colors, to: Colors, fraction: Float): Colors = to.copy(
    primary = lerp(from.primary, to.primary, fraction),
    onPrimary = lerp(from.onPrimary, to.onPrimary, fraction),
    primaryVariant = lerp(from.primaryVariant, to.primaryVariant, fraction),
    onPrimaryVariant = lerp(from.onPrimaryVariant, to.onPrimaryVariant, fraction),
    error = lerp(from.error, to.error, fraction),
    onError = lerp(from.onError, to.onError, fraction),
    errorContainer = lerp(from.errorContainer, to.errorContainer, fraction),
    onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, fraction),
    disabledPrimary = lerp(from.disabledPrimary, to.disabledPrimary, fraction),
    disabledOnPrimary = lerp(from.disabledOnPrimary, to.disabledOnPrimary, fraction),
    disabledPrimaryButton = lerp(from.disabledPrimaryButton, to.disabledPrimaryButton, fraction),
    disabledOnPrimaryButton = lerp(from.disabledOnPrimaryButton, to.disabledOnPrimaryButton, fraction),
    disabledPrimarySlider = lerp(from.disabledPrimarySlider, to.disabledPrimarySlider, fraction),
    primaryContainer = lerp(from.primaryContainer, to.primaryContainer, fraction),
    onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, fraction),
    secondary = lerp(from.secondary, to.secondary, fraction),
    onSecondary = lerp(from.onSecondary, to.onSecondary, fraction),
    secondaryVariant = lerp(from.secondaryVariant, to.secondaryVariant, fraction),
    onSecondaryVariant = lerp(from.onSecondaryVariant, to.onSecondaryVariant, fraction),
    disabledSecondary = lerp(from.disabledSecondary, to.disabledSecondary, fraction),
    disabledOnSecondary = lerp(from.disabledOnSecondary, to.disabledOnSecondary, fraction),
    disabledSecondaryVariant = lerp(from.disabledSecondaryVariant, to.disabledSecondaryVariant, fraction),
    disabledOnSecondaryVariant = lerp(from.disabledOnSecondaryVariant, to.disabledOnSecondaryVariant, fraction),
    secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, fraction),
    onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, fraction),
    secondaryContainerVariant = lerp(from.secondaryContainerVariant, to.secondaryContainerVariant, fraction),
    onSecondaryContainerVariant = lerp(from.onSecondaryContainerVariant, to.onSecondaryContainerVariant, fraction),
    tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, fraction),
    onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, fraction),
    tertiaryContainerVariant = lerp(from.tertiaryContainerVariant, to.tertiaryContainerVariant, fraction),
    background = lerp(from.background, to.background, fraction),
    onBackground = lerp(from.onBackground, to.onBackground, fraction),
    onBackgroundVariant = lerp(from.onBackgroundVariant, to.onBackgroundVariant, fraction),
    surface = lerp(from.surface, to.surface, fraction),
    onSurface = lerp(from.onSurface, to.onSurface, fraction),
    surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, fraction),
    onSurfaceSecondary = lerp(from.onSurfaceSecondary, to.onSurfaceSecondary, fraction),
    onSurfaceVariantSummary = lerp(from.onSurfaceVariantSummary, to.onSurfaceVariantSummary, fraction),
    onSurfaceVariantActions = lerp(from.onSurfaceVariantActions, to.onSurfaceVariantActions, fraction),
    disabledOnSurface = lerp(from.disabledOnSurface, to.disabledOnSurface, fraction),
    surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, fraction),
    onSurfaceContainer = lerp(from.onSurfaceContainer, to.onSurfaceContainer, fraction),
    onSurfaceContainerVariant = lerp(from.onSurfaceContainerVariant, to.onSurfaceContainerVariant, fraction),
    surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, fraction),
    onSurfaceContainerHigh = lerp(from.onSurfaceContainerHigh, to.onSurfaceContainerHigh, fraction),
    surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, fraction),
    onSurfaceContainerHighest = lerp(from.onSurfaceContainerHighest, to.onSurfaceContainerHighest, fraction),
    outline = lerp(from.outline, to.outline, fraction),
    dividerLine = lerp(from.dividerLine, to.dividerLine, fraction),
    windowDimming = lerp(from.windowDimming, to.windowDimming, fraction),
    sliderKeyPoint = lerp(from.sliderKeyPoint, to.sliderKeyPoint, fraction),
    sliderKeyPointForeground = lerp(from.sliderKeyPointForeground, to.sliderKeyPointForeground, fraction),
    sliderBackground = lerp(from.sliderBackground, to.sliderBackground, fraction),
)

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
