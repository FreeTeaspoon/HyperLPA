package app.hyperlpa.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.hyperlpa.R
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.ui.AppLanguageState
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.OnboardingPreference
import app.hyperlpa.ui.OnboardingReader
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.adaptive.rememberIsWideWindow
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.Os4DropdownPreference as OverlayDropdownPreference
import app.hyperlpa.ui.components.PagePullToRefresh
import app.hyperlpa.ui.components.PreferenceExpansion
import app.hyperlpa.ui.components.PreferenceValueExpansion
import app.hyperlpa.ui.components.ProfileArtworkState
import app.hyperlpa.ui.components.animation.rememberSystemAnimationsEnabled
import app.hyperlpa.ui.components.pageStateTransition
import app.hyperlpa.ui.onboardingConnectedReader
import app.hyperlpa.ui.theme.LocalBlurEnabled
import app.hyperlpa.ui.theme.LocalDarkTheme
import app.hyperlpa.ui.theme.LocalMotionBlurEnabled
import com.haooz.chedule.ui.activities.oobe.HyperOSGlowBackdrop
import com.haooz.chedule.ui.activities.oobe.LanguageTitleText
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.pressfeedback.SinkFeedback
import com.haooz.nexioui.theme.LocalNexioColorScheme
import com.haooz.nexioui.theme.LocalNexioDark
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.softglass.SoftGlassTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ActionBarHeight = 56.dp
private val LanguageCardRadius = 20.dp
private const val LaunchZoomClearanceMs = 600L
private const val MinShaderWarmupHoldMs = 220L

private val WarmupExpandPolygonShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val inset = minOf(w, h) * 0.18f
        val path = Path().apply {
            moveTo(inset, 0f)
            lineTo(w - inset, 0f)
            lineTo(w, inset)
            lineTo(w, h - inset)
            lineTo(w - inset, h)
            lineTo(inset, h)
            lineTo(0f, h - inset)
            lineTo(0f, inset)
            close()
        }
        return Outline.Generic(path)
    }
}

private data class ReaderCheckResult(
    val reader: OnboardingReader,
    val found: Boolean,
    val readerName: String?,
)

/** One first-run destination; safe presentation state survives activity/process recreation. */
@Composable
fun OnboardingScreen(
    state: HyperLpaUiState,
    bluetoothReaderState: BluetoothReaderUiState,
    onPreferenceChange: (OnboardingPreference, Boolean) -> Unit,
    onLayoutChange: (ProfileLayout) -> Unit,
    onCheckReader: suspend (OnboardingReader) -> Unit,
    onOpenPairedDevices: () -> Unit,
    onFinish: () -> Unit,
    language: AppLanguageState = AppLanguageState(),
    onSelectLanguage: (Int) -> Unit = {},
    finishing: Boolean = false,
    active: Boolean = true,
    launchUptimeMs: Long = 0L,
) {
    val animations = rememberSystemAnimationsEnabled()
    val dark = LocalDarkTheme.current
    val baseColor = remember(dark) { setupBaseColor(dark) }
    val navCornerRadius = if (rememberIsWideWindow()) 0.dp else rememberNavSystemCornerRadius()
    val setupBackStack = rememberNavBackStack<OnboardingNavRoute>(OnboardingNavRoute.Welcome)
    // Play the black-to-bright intro ripple only once per launch; returning via Back stays bright.
    var introPlayed by rememberSaveable { mutableStateOf(false) }

    SetupMaterials(dark) {
        NavDisplay(
            backStack = setupBackStack,
            onBack = {
                if (active && !finishing && setupBackStack.size > 1) {
                    setupBackStack.removeLastOrNull()
                }
            },
            transition = if (animations) {
                NavTransitions.expansion(
                    containerColor = baseColor,
                    cornerRadius = WelcomeButtonSize / 2,
                )
            } else {
                NavTransitions.None
            },
            enablePredictiveBack = state.settings.predictiveBack && active && !finishing,
            effects = NavDisplayEffects(
                enableCornerClip = true,
                cornerClipRadius = navCornerRadius,
                cornerClipMode = NavCornerClipMode.Leading,
                dimAmount = 0.28f,
                blockInputDuringTransition = true,
                backdropColor = Color.Unspecified,
            ),
        ) {
            entry<OnboardingNavRoute.Welcome>(swipeDismiss = NavSwipeDirection.None) {
                val isTop = setupBackStack.lastOrNull() == OnboardingNavRoute.Welcome
                val navTransition = LocalNavTransitionScope.current
                WelcomeRouteContent(
                    playIntro = !introPlayed,
                    onIntroFinished = { introPlayed = true },
                    animations = animations,
                    dark = dark,
                    language = language,
                    launchUptimeMs = launchUptimeMs,
                    isTop = isTop,
                    navTransitionRunning = navTransition.isRunning,
                    navRelativeDepth = { navTransition.relativeDepth },
                    active = active && !finishing,
                    onStart = {
                        introPlayed = true
                        if (setupBackStack.lastOrNull() == OnboardingNavRoute.Welcome) {
                            setupBackStack.add(OnboardingNavRoute.Setup)
                        }
                    },
                )
            }

            entry<OnboardingNavRoute.Setup>(swipeDismiss = NavSwipeDirection.None) {
                val isTop = setupBackStack.lastOrNull() == OnboardingNavRoute.Setup
                val navTransition = LocalNavTransitionScope.current
                SetupRouteContent(
                    state = state,
                    language = language,
                    onSelectLanguage = onSelectLanguage,
                    bluetoothReaderState = bluetoothReaderState,
                    onPreferenceChange = onPreferenceChange,
                    onLayoutChange = onLayoutChange,
                    onCheckReader = onCheckReader,
                    onOpenPairedDevices = onOpenPairedDevices,
                    onFinish = onFinish,
                    onBackToWelcome = {
                        if (setupBackStack.size > 1) {
                            setupBackStack.removeLastOrNull()
                        }
                    },
                    animations = animations,
                    dark = dark,
                    isTop = isTop,
                    navTransitionRunning = navTransition.isRunning,
                    finishing = finishing,
                    active = active,
                )
            }
        }
    }
}

@Composable
private fun WelcomeRouteContent(
    playIntro: Boolean,
    onIntroFinished: () -> Unit,
    animations: Boolean,
    dark: Boolean,
    language: AppLanguageState,
    launchUptimeMs: Long,
    isTop: Boolean,
    navTransitionRunning: Boolean,
    navRelativeDepth: () -> Float,
    active: Boolean,
    onStart: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val welcomeGlowBackdrop = remember { HyperOSGlowBackdrop() }
    var shaderWarmup by remember { mutableStateOf(playIntro && animations) }
    val warmupHold = remember { Animatable(if (animations && playIntro) 0f else 1f) }
    val blackVeil by remember { derivedStateOf { shaderWarmup || warmupHold.value < 1f } }
    val interactive = active && isTop && !navTransitionRunning && !blackVeil
    val currentFreeze by rememberUpdatedState(!isTop || navTransitionRunning)
    val buttonHighlight = remember(scope, dark) {
        InteractiveHighlight(
            animationScope = scope,
            isDark = { dark },
            pressFrozen = { currentFreeze },
            warmup = { shaderWarmup },
        )
    }

    // Decode the Language globe atlas off the UI thread while sitting on Welcome.
    LaunchedEffect(resources) {
        withContext(Dispatchers.Default) { preloadOnboardingGlobe(resources) }
    }

    // Draw one warmup frame at alpha=1f behind the black veil so HWUI queues POST_SHADER,
    // LOGO_SHADER, SpotlightShader, SoftGlass live button shaders, BlurMaskFilter shadows, and
    // NavExpand's stencil clip upfront. Then hold pure black with zero GPU redraws until both
    // RenderThread compilation and HyperOS's ~533 ms launcher app-open zoom have finished
    // (on both cold first-install and faster warm/reopen launches).
    val buttonEnter = remember { Animatable(if (animations && playIntro) 0f else 1f) }
    LaunchedEffect(playIntro, animations) {
        if (!animations || !playIntro) {
            shaderWarmup = false
            warmupHold.snapTo(1f)
            buttonEnter.snapTo(1f)
        } else {
            withFrameNanos { }
            withFrameNanos { }
            shaderWarmup = false
            val holdMs = if (launchUptimeMs > 0L) {
                val elapsed = (SystemClock.uptimeMillis() - launchUptimeMs).coerceAtLeast(0L)
                (LaunchZoomClearanceMs - elapsed).coerceIn(MinShaderWarmupHoldMs, LaunchZoomClearanceMs).toInt()
            } else {
                180
            }
            warmupHold.animateTo(1f, tween(holdMs, easing = LinearEasing))
            delay(700)
            buttonEnter.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 64.888f))
        }
    }

    val expansionSourceColor = if (dark) Color(0xFF192538) else Color(0xFFEFF5FF)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Keep Setup in an unclipped offscreen layer while NavExpandTransition clips the
                // entry to its morphing NavExpandShape polygon. Otherwise dropping transformPage's
                // alpha layer at progress >= 0.92f forces Skia to compile stencil-clipped Vulkan
                // pipelines for every SoftGlass button, shadow, and G2 card mid-animation.
                compositingStrategy = if (navTransitionRunning) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .then(if (!isTop) Modifier.clearAndSetSemantics { } else Modifier),
    ) {
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val welcomeButtonBottom = navBottom + minOf(100.dp, maxHeight * 0.12f)

        WelcomeGlowHero(
            accessibilityLabel = stringResource(R.string.onboarding_welcome),
            playIntro = playIntro,
            startIntro = !blackVeil,
            animate = animations,
            animateDrift = animations && active && isTop && !navTransitionRunning && !blackVeil,
            // Keep Welcome mounted and drawn throughout the handoff frame when isTop turns false
            // before NavDisplay starts its transition, preventing a 1-frame blank flash on Next.
            active = active,
            frozen = !isTop || !active || navTransitionRunning || (blackVeil && !shaderWarmup),
            buttonBottomPadding = welcomeButtonBottom,
            buttonAlpha = {
                val expandFade = (1f - (navRelativeDepth() / 0.22f)).unit()
                buttonEnter.value * expandFade
            },
            buttonHighlight = buttonHighlight,
            semanticsVisible = isTop,
            glowBackdrop = welcomeGlowBackdrop,
            onIntroFinished = onIntroFinished,
        )

        WelcomeArrowButton(
            backdrop = welcomeGlowBackdrop,
            highlight = buttonHighlight,
            enterProgress = { buttonEnter.value },
            warmupShader = shaderWarmup,
            pressFrozen = { currentFreeze },
            expansionContainerColor = expansionSourceColor,
            enabled = interactive,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = welcomeButtonBottom),
            onClick = onStart,
        )

        if (shaderWarmup) {
            SetupShaderWarmup(
                dark = dark,
                language = language,
            )
        }

        if (blackVeil) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
    }
}

/**
 * One-frame off-screen shader warmup rendered behind the opaque black launch veil on frame 0 and
 * immediately disposed before the intro ripple starts. Precompiles Setup's SoftGlass TextButton and
 * IconButton RuntimeShaders, BlurMaskFilter shadows, G2 card clip, Language globe tint, script
 * glyphs, step focus blur, and NavExpand's generic polygon clip so the first Welcome -> Language
 * transition after install or data clear holds 120 Hz without RenderThread pipeline stalls.
 */
@Composable
private fun SetupShaderWarmup(
    dark: Boolean,
    language: AppLanguageState,
) {
    val surface = remember(dark) { setupSurface(dark) }
    val baseColor = remember(dark) { setupBaseColor(dark) }
    val motionBlur = LocalMotionBlurEnabled.current
    val cardColor = if (dark) Color(0xff222e40) else Color.White
    val warmupBackdrop = rememberLayerBackdrop()
    val cardShape = remember { ContinuousRoundedRectangle(LanguageCardRadius) }
    val sampleScripts = remember(language.options) {
        language.options.joinToString(" ") { it.displayName }.ifEmpty { "English" }
    }
    Box(
        Modifier
            .size(320.dp, 220.dp)
            .clearAndSetSemantics { },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(
                    backdrop = warmupBackdrop,
                    recordKey = dark,
                ),
        ) {
            Box(Modifier.fillMaxSize().background(surface))
            Column(Modifier.fillMaxSize().padding(8.dp)) {
                SetupIllustration(IllustrationKind.Language, active = false)
                LanguageTitleText(stringResource(R.string.settings_language), motionBlur)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(cardColor)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sampleScripts, fontSize = 17.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    Icon(
                        painterResource(R.drawable.ic_onboarding_check),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = SetupBlue,
                    )
                }
            }
        }
        OnboardingBackButton(
            backdrop = warmupBackdrop,
            enabled = false,
            modifier = Modifier.align(Alignment.TopStart),
            onClick = {},
        )
        FloatingSetupButton(
            label = stringResource(R.string.common_continue),
            backdrop = warmupBackdrop,
            enabled = false,
            busy = false,
            finish = false,
            bottom = 0.dp,
            testTag = null,
            modifier = Modifier.align(Alignment.BottomCenter),
            onClick = {},
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .graphicsLayer {
                    if (motionBlur) focusBlur(8f)
                }
                .background(baseColor),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
                .graphicsLayer {
                    shape = WarmupExpandPolygonShape
                    clip = true
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .background(baseColor),
            )
        }
    }
}

@Composable
private fun SetupRouteContent(
    state: HyperLpaUiState,
    language: AppLanguageState,
    onSelectLanguage: (Int) -> Unit,
    bluetoothReaderState: BluetoothReaderUiState,
    onPreferenceChange: (OnboardingPreference, Boolean) -> Unit,
    onLayoutChange: (ProfileLayout) -> Unit,
    onCheckReader: suspend (OnboardingReader) -> Unit,
    onOpenPairedDevices: () -> Unit,
    onFinish: () -> Unit,
    onBackToWelcome: () -> Unit,
    animations: Boolean,
    dark: Boolean,
    isTop: Boolean,
    navTransitionRunning: Boolean,
    finishing: Boolean,
    active: Boolean,
) {
    val motion = rememberSetupStepMotion(animations, prepareAllowed = !navTransitionRunning)
    val step = motion.target
    var reader by rememberSaveable { mutableStateOf(OnboardingReader.PHONE) }
    var checkRequested by rememberSaveable { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val latestLpa = rememberUpdatedState(state.lpa)
    val discoveryRunning = state.lpa.operation.let {
        it is LpaOperation.DiscoveringReaders || it is LpaOperation.Connecting || it is LpaOperation.Refreshing
    }
    val checking = submitting || (checkRequested && discoveryRunning)
    val connectedReader = onboardingConnectedReader(state.lpa, reader)
    var result by remember(reader) { mutableStateOf<ReaderCheckResult?>(null) }

    // Reflect readers connected externally (e.g. after returning from Paired Devices or Bluetooth Settings)
    // and catch late StateFlow combine emissions after a cold reader check completes.
    LaunchedEffect(state.lpa.initialized, connectedReader, reader, checking, checkRequested) {
        if (!checking && state.lpa.initialized && (result?.reader == reader || checkRequested)) {
            val found = connectedReader != null
            val name = connectedReader?.name
            if (result?.reader != reader || result?.found != found || result?.readerName != name) {
                if (checkRequested || found) {
                    result = ReaderCheckResult(reader, found, name)
                }
            }
        }
    }

    val runReaderCheck: () -> Unit = {
        if (!submitting && !discoveryRunning) {
            checkRequested = true
            if (reader == OnboardingReader.PAIRED_DEVICE && state.lpa.readers.none { it.available && reader.accepts(it) }) {
                onOpenPairedDevices()
            } else {
                submitting = true
                scope.launch {
                    try {
                        onCheckReader(reader)
                        // Allow StateFlow combine update from ViewModel to arrive in composition before clearing busy.
                        withFrameNanos { }
                        if (!latestLpa.value.initialized) withFrameNanos { }
                    } finally {
                        val lpa = latestLpa.value
                        if (lpa.initialized) {
                            val connected = onboardingConnectedReader(lpa, reader)
                            result = ReaderCheckResult(reader, connected != null, connected?.name)
                        }
                        submitting = false
                    }
                }
            }
        }
    }

    // On Language step, disable this inner handler so system back & predictive back pop the nested
    // NavDisplay and collapse smoothly back into the circular Welcome glass button.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = active && isTop && !finishing && !navTransitionRunning && step != SetupStep.Language,
        onBackCompleted = motion::back,
    )

    val surface = remember(dark) { setupSurface(dark) }
    val cardColor = if (dark) Color(0xff222e40) else Color.White
    val busy = step == SetupStep.Reader && (checking || refreshing)
    val interactive = active && isTop && !motion.moving && !navTransitionRunning && !finishing
    val primaryLabel = when (step) {
        SetupStep.Ready -> R.string.onboarding_open_app
        SetupStep.Reader -> when {
            result?.found == true -> R.string.common_continue
            reader == OnboardingReader.PAIRED_DEVICE && state.lpa.readers.none { it.available && reader.accepts(it) } ->
                R.string.onboarding_pair_device
            reader == OnboardingReader.BLUETOOTH && !bluetoothReaderState.permissionGranted -> R.string.reader_bluetooth_permission
            reader == OnboardingReader.BLUETOOTH && !bluetoothReaderState.adapterEnabled -> R.string.reader_bluetooth_adapter
            reader == OnboardingReader.PHONE -> R.string.onboarding_check_phone
            else -> R.string.onboarding_connect_reader
        }
        else -> R.string.common_continue
    }

    val languageScroll = rememberScrollState()
    val readerScroll = rememberScrollState()
    val onlineScroll = rememberScrollState()
    val profilesScroll = rememberScrollState()
    val readyScroll = rememberScrollState()
    val scrolls = remember(languageScroll, readerScroll, onlineScroll, profilesScroll, readyScroll) {
        mapOf(
            SetupStep.Language to languageScroll,
            SetupStep.Reader to readerScroll,
            SetupStep.Online to onlineScroll,
            SetupStep.Profiles to profilesScroll,
            SetupStep.Ready to readyScroll,
        )
    }
    var overscrollOffset by remember { mutableFloatStateOf(0f) }
    val readyVisible = step == SetupStep.Ready || motion.source == SetupStep.Ready
    val readyMounted = readyVisible || motion.prepared == SetupStep.Ready

    val backdrop = rememberLayerBackdrop()
    val readyGlowBackdrop = remember { HyperOSGlowBackdrop() }
    val glowRevision = remember { intArrayOf(0) }
    val readyOnly = step == SetupStep.Ready && !motion.moving
    val currentReadyOnly by rememberUpdatedState(readyOnly)
    val currentNavRunning by rememberUpdatedState(navTransitionRunning)
    val backdropRecordKey = remember(dark, step, language.selectedIndex, reader, result, state.settings, finishing) {
        listOf(dark, step, language.selectedIndex, reader, result, state.settings, finishing)
    }
    val mustRecordBackdrop: () -> Boolean = remember(scrolls, motion, glowRevision) {
        var lastPos = Float.NaN
        var lastScroll = -1
        var lastOverscroll = Float.NaN
        var lastGlow = -1
        {
            if (currentReadyOnly || currentNavRunning) {
                false
            } else {
                val pos = motion.positionValue
                val s = scrolls[motion.target]?.value ?: 0
                val o = overscrollOffset
                val g = glowRevision[0]
                val changed = pos != lastPos || s != lastScroll || o != lastOverscroll || g != lastGlow
                lastPos = pos
                lastScroll = s
                lastOverscroll = o
                lastGlow = g
                changed
            }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Keep Setup in an unclipped offscreen layer while NavExpandTransition clips the
                // entry to its morphing NavExpandShape polygon. Otherwise dropping transformPage's
                // alpha layer at progress >= 0.92f forces Skia to compile stencil-clipped Vulkan
                // pipelines for every SoftGlass button, shadow, and G2 card mid-animation.
                compositingStrategy = if (navTransitionRunning) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .then(if (!isTop) Modifier.clearAndSetSemantics { } else Modifier),
    ) {
        val compact = maxHeight < 740.dp
        val compactPreview = maxWidth < 560.dp
        val buttonBottom = if (compact) 16.dp else 38.dp
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val scrollTopPad = statusBarTop + ActionBarHeight + if (compact) 4.dp else 10.dp
        val scrollBottomClearance = navBottom + buttonBottom + 50.dp + 24.dp

        // Full-screen recorded layer: opaque OOBE gradient + active step content + Ready glow.
        // Keep LayerBackdrop stably attached across all steps to avoid a modifier-chain remount on Ready.
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(
                    backdrop = backdrop,
                    recordKey = backdropRecordKey,
                    mustRecord = if (finishing) null else mustRecordBackdrop,
                ),
        ) {
            Box(Modifier.fillMaxSize().background(surface))

            for (page in SetupStep.entries) {
                if (page == SetupStep.Ready) continue
                if (page.ordinal < minOf(motion.source, step).ordinal - 1) continue
                if (page > maxOf(motion.prepared, step, motion.source)) continue
                key(page) {
                    val visible = page == step || page == motion.source
                    val scroll = scrolls.getValue(page)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .setupPage(visible)
                            .setupStepLayer(page, motion)
                            .then(if (page != step) Modifier.clearAndSetSemantics { } else Modifier),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        when (page) {
                            SetupStep.Language -> {
                                ScrollableSetupPage(
                                    kind = IllustrationKind.Language,
                                    illustrationActive = step == SetupStep.Language,
                                    title = R.string.settings_language,
                                    summary = null,
                                    compact = compact,
                                    stepIndex = 1,
                                    isLanguage = true,
                                    scroll = scroll,
                                    topPad = scrollTopPad,
                                    bottomClearance = scrollBottomClearance,
                                    onOverscrollChanged = { overscrollOffset = it },
                                ) {
                                    LanguageChoices(
                                        language = language,
                                        onSelectLanguage = onSelectLanguage,
                                        enabled = interactive,
                                        cardColor = cardColor,
                                    )
                                }
                            }

                            SetupStep.Reader -> {
                                val canScrollReader by remember(scroll) {
                                    derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE }
                                }
                                val canPullRefresh = result != null && reader != OnboardingReader.PAIRED_DEVICE
                                val readerBody: @Composable () -> Unit = {
                                    ScrollableSetupPage(
                                        kind = IllustrationKind.Reader,
                                        illustrationActive = step == SetupStep.Reader,
                                        title = R.string.onboarding_reader_title,
                                        summary = when (reader) {
                                            OnboardingReader.PHONE -> R.string.onboarding_phone_hint
                                            OnboardingReader.USB -> R.string.onboarding_usb_hint
                                            OnboardingReader.BLUETOOTH -> R.string.onboarding_bluetooth_hint
                                            OnboardingReader.PAIRED_DEVICE -> R.string.onboarding_paired_hint
                                        },
                                        compact = compact,
                                        stepIndex = 2,
                                        scroll = scroll,
                                        topPad = scrollTopPad,
                                        bottomClearance = scrollBottomClearance,
                                        applyOverscroll = false,
                                        onOverscrollChanged = { overscrollOffset = it },
                                    ) {
                                        ReaderChoices(
                                            reader = reader,
                                            bluetoothReaderState = bluetoothReaderState,
                                            result = result,
                                            checking = checking || refreshing,
                                            onSelect = {
                                                reader = it
                                                checkRequested = false
                                                result = null
                                            },
                                        )
                                    }
                                }
                                PagePullToRefresh(
                                    suppressRefresh = !canPullRefresh || checking,
                                    isRefreshing = refreshing,
                                    onRefresh = {
                                        if (!checking && !refreshing && canPullRefresh) {
                                            refreshing = true
                                            scope.launch {
                                                try {
                                                    onCheckReader(reader)
                                                    withFrameNanos { }
                                                    if (!latestLpa.value.initialized) withFrameNanos { }
                                                } finally {
                                                    val lpa = latestLpa.value
                                                    if (lpa.initialized) {
                                                        val connected = onboardingConnectedReader(lpa, reader)
                                                        result = ReaderCheckResult(reader, connected != null, connected?.name)
                                                    }
                                                    refreshing = false
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .overScrollVertical(
                                            onOffsetChanged = { overscrollOffset = it },
                                            isEnabled = { canScrollReader || canPullRefresh },
                                        ),
                                    contentPadding = PaddingValues(top = statusBarTop + ActionBarHeight),
                                    topAppBarScrollBehavior = null,
                                    enabled = interactive && canPullRefresh && !checking,
                                    content = readerBody,
                                )
                            }

                            SetupStep.Online -> {
                                ScrollableSetupPage(
                                    kind = IllustrationKind.Online,
                                    illustrationActive = step == SetupStep.Online,
                                    title = R.string.onboarding_online_title,
                                    summary = R.string.onboarding_online_intro,
                                    compact = compact,
                                    stepIndex = 3,
                                    scroll = scroll,
                                    topPad = scrollTopPad,
                                    bottomClearance = scrollBottomClearance,
                                    onOverscrollChanged = { overscrollOffset = it },
                                ) {
                                    OnlineChoices(state, onPreferenceChange)
                                }
                            }

                            SetupStep.Profiles -> {
                                ProfilesSetupPage(
                                    state = state,
                                    dark = dark,
                                    illustrationActive = step == SetupStep.Profiles,
                                    compact = compact,
                                    compactPreview = compactPreview,
                                    scroll = scroll,
                                    statusBarTop = statusBarTop,
                                    topPad = scrollTopPad,
                                    bottomClearance = scrollBottomClearance,
                                    onOverscrollChanged = { overscrollOffset = it },
                                    onLayoutChange = onLayoutChange,
                                    onPreferenceChange = onPreferenceChange,
                                )
                            }

                            SetupStep.Ready -> Unit
                        }
                    }
                }
            }

            if (readyMounted) {
                WelcomeGlowHero(
                    accessibilityLabel = stringResource(R.string.onboarding_ready_title),
                    playIntro = false,
                    animate = animations,
                    animateDrift = animations && active && isTop && readyOnly && !finishing,
                    active = isTop && readyVisible,
                    frozen = finishing || !active || !isTop || !readyVisible,
                    exitProgress = { 1f - motion.finish },
                    semanticsVisible = isTop && step == SetupStep.Ready,
                    glowBackdrop = readyGlowBackdrop,
                    onFrameRendered = { glowRevision[0]++ },
                )
            }

            if (!interactive) {
                Box(
                    Modifier
                        .matchParentSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        },
                )
            }
        }

        // Top floating action bar (glass Back button + subtle "Set up later" link on Reader).
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .horizontalCutoutPadding()
                .statusBarsPadding()
                .height(ActionBarHeight)
                .graphicsLayer { alpha = 1f - motion.finish },
        ) {
            if (step != SetupStep.Ready || motion.moving) {
                OnboardingBackButton(
                    backdrop = backdrop,
                    enabled = active && isTop && !finishing && !navTransitionRunning && step != SetupStep.Ready,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp),
                    onClick = {
                        if (step == SetupStep.Language) onBackToWelcome() else motion.back()
                    },
                )
            }
            if (step == SetupStep.Reader || motion.source == SetupStep.Reader) {
                SubtleSkipAction(
                    label = stringResource(R.string.onboarding_setup_later),
                    enabled = interactive && !busy,
                    visibility = { motion.visibility(SetupStep.Reader) },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp),
                    onClick = motion::advance,
                )
            }
        }

        // Bottom floating glass action button (NO opaque footer background underneath).
        FloatingSetupButton(
            label = stringResource(primaryLabel),
            backdrop = if (readyOnly) readyGlowBackdrop else backdrop,
            enabled = interactive && !busy,
            busy = busy,
            finish = step == SetupStep.Ready,
            bottom = buttonBottom,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .horizontalCutoutPadding(),
            onClick = {
                when {
                    motion.moving || navTransitionRunning -> Unit
                    step == SetupStep.Reader && result?.found != true -> runReaderCheck()
                    step == SetupStep.Ready -> onFinish()
                    else -> motion.advance()
                }
            },
        )
    }
}

@Composable
private fun SubtleSkipAction(
    label: String,
    enabled: Boolean,
    visibility: () -> Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.45f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 180),
        label = "skip-press-alpha",
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 180),
        label = "skip-press-scale",
    )
    Text(
        text = label,
        color = MiuixTheme.colorScheme.primary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .graphicsLayer {
                alpha = visibility() * pressAlpha
                scaleX = pressScale
                scaleY = pressScale
            }
            .testTag("onboarding-skip")
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
    )
}

@Composable
private fun SetupMaterials(dark: Boolean, content: @Composable () -> Unit) {
    val blurEnabled = LocalBlurEnabled.current
    val desiredLevel = if (blurEnabled) NexioMaterialLevel.Soft else NexioMaterialLevel.None
    if (NexioMaterial.level != desiredLevel) {
        NexioMaterial.level = desiredLevel
    }
    SoftGlassTheme(isDark = dark, hasWallpaper = false) {
        CompositionLocalProvider(
            LocalNexioDark provides dark,
            LocalNexioColorScheme provides if (dark) NexioDarkColorScheme else NexioLightColorScheme,
            content = content,
        )
    }
}

@Composable
private fun SetupPageHeader(
    kind: IllustrationKind,
    illustrationActive: Boolean,
    @StringRes title: Int,
    @StringRes summary: Int?,
    compact: Boolean,
    stepIndex: Int,
    isLanguage: Boolean = false,
) {
    val progress = stringResource(R.string.onboarding_step, stepIndex, 4)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SetupIllustration(kind, illustrationActive)
        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 48.dp else 72.dp)
                .padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            val headingModifier = Modifier.semantics {
                heading()
                stateDescription = progress
            }
            if (isLanguage) {
                LanguageTitleText(stringResource(title), LocalMotionBlurEnabled.current, headingModifier)
            } else {
                Text(
                    stringResource(title),
                    fontSize = 32.sp,
                    lineHeight = 42.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = headingModifier,
                )
            }
            if (summary != null) {
                Text(
                    stringResource(summary),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ScrollableSetupPage(
    kind: IllustrationKind,
    illustrationActive: Boolean,
    @StringRes title: Int,
    @StringRes summary: Int?,
    compact: Boolean,
    stepIndex: Int,
    scroll: ScrollState,
    topPad: Dp,
    bottomClearance: Dp,
    isLanguage: Boolean = false,
    applyOverscroll: Boolean = true,
    onOverscrollChanged: (Float) -> Unit,
    content: @Composable () -> Unit,
) {
    val canScroll by remember(scroll) {
        derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE }
    }
    Box(
        Modifier
            .fillMaxSize()
            .horizontalCutoutPadding()
            .then(
                if (applyOverscroll) {
                    Modifier.overScrollVertical(
                        onOffsetChanged = onOverscrollChanged,
                        isEnabled = { canScroll },
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier
                .widthIn(max = 656.dp)
                .fillMaxSize()
                .then(if (canScroll) Modifier.scrollEndHaptic() else Modifier)
                .verticalScroll(scroll, enabled = canScroll, overscrollEffect = null)
                .padding(top = topPad, bottom = bottomClearance),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SetupPageHeader(
                kind = kind,
                illustrationActive = illustrationActive,
                title = title,
                summary = summary,
                compact = compact,
                stepIndex = stepIndex,
                isLanguage = isLanguage,
            )
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                content()
            }
        }
    }
}

/**
 * Make Profiles yours: scrolls the icon and title naturally off screen while pinning ONLY the live
 * Profile preview card near the top bar over a live frosted blur header, opening the lower viewport
 * for all options without a collapsed disclosure.
 */
@Composable
private fun ProfilesSetupPage(
    state: HyperLpaUiState,
    dark: Boolean,
    illustrationActive: Boolean,
    compact: Boolean,
    compactPreview: Boolean,
    scroll: ScrollState,
    statusBarTop: Dp,
    topPad: Dp,
    bottomClearance: Dp,
    onOverscrollChanged: (Float) -> Unit,
    onLayoutChange: (ProfileLayout) -> Unit,
    onPreferenceChange: (OnboardingPreference, Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val blurEnabled = LocalBlurEnabled.current
    val baseColor = remember(dark) { setupBaseColor(dark) }
    val surface = remember(dark) { setupSurface(dark) }
    val profileBackdrop = if (blurEnabled && isRenderEffectSupported() && isRuntimeShaderSupported()) {
        rememberMiuixLayerBackdrop(onDrawUnderlay = { drawRect(surface) })
    } else {
        null
    }
    val canScroll by remember(scroll) {
        derivedStateOf { scroll.maxValue in 1 until Int.MAX_VALUE }
    }

    var headerHeightPx by remember { mutableIntStateOf(0) }
    var previewHeightPx by remember { mutableIntStateOf(0) }
    var localOverscrollPx by remember { mutableFloatStateOf(0f) }

    val headerGap = if (compact) 6.dp else 10.dp
    val pinnedTop = statusBarTop + ActionBarHeight + 4.dp
    val topPadPx = with(density) { topPad.toPx() }
    val headerGapPx = with(density) { headerGap.toPx() }
    val pinnedTopPx = with(density) { pinnedTop.toPx() }
    val pinRampPx = with(density) { 28.dp.toPx() }
    val blurOverhangPx = with(density) { 28.dp.toPx() }

    val pinProgress by remember(scroll, topPadPx, headerGapPx, pinnedTopPx, pinRampPx) {
        derivedStateOf {
            val naturalY = topPadPx + headerHeightPx + headerGapPx - scroll.value
            ((pinnedTopPx - naturalY) / pinRampPx).coerceIn(0f, 1f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // Scrolling layer recorded into Miuix's LayerBackdrop (with surface underlay) so the pinned
        // preview blurs it live without painting an opaque background over Online during crossfade.
        Box(
            Modifier
                .fillMaxSize()
                .then(if (profileBackdrop != null) Modifier.miuixLayerBackdrop(profileBackdrop) else Modifier)
                .horizontalCutoutPadding()
                .overScrollVertical(
                    onOffsetChanged = { offset ->
                        localOverscrollPx = offset
                        onOverscrollChanged(offset)
                    },
                    isEnabled = { canScroll },
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 656.dp)
                    .fillMaxSize()
                    .then(if (canScroll) Modifier.scrollEndHaptic() else Modifier)
                    .verticalScroll(scroll, enabled = canScroll, overscrollEffect = null)
                    .padding(top = topPad, bottom = bottomClearance),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height },
                ) {
                    SetupPageHeader(
                        kind = IllustrationKind.Profiles,
                        illustrationActive = illustrationActive,
                        title = R.string.onboarding_appearance_title,
                        summary = null,
                        compact = compact,
                        stepIndex = 4,
                    )
                }
                Spacer(Modifier.height(headerGap))
                Spacer(Modifier.height(with(density) { previewHeightPx.toDp() }))
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ProfileChoices(
                        state = state,
                        onLayoutChange = onLayoutChange,
                        onPreferenceChange = onPreferenceChange,
                    )
                }
            }
        }

        // Progressive frosted blur band behind the top bar + pinned preview card once scrolling engages.
        if (previewHeightPx > 0 && pinProgress > 0.001f) {
            val totalBandPx = pinnedTopPx + previewHeightPx + blurOverhangPx
            val startFraction = ((pinnedTopPx + previewHeightPx * 0.88f) / totalBandPx).coerceIn(0.60f, 0.88f)
            val progressiveGradient = remember(startFraction) {
                ProgressiveBlur.Top.copy(startFraction = startFraction, curve = 0.6f)
            }
            val blurBandHeight = with(density) { totalBandPx.toDp() }
            val scrimBrush = remember(baseColor, dark, startFraction) {
                Brush.verticalGradient(
                    0f to baseColor.copy(alpha = if (dark) 0.62f else 0.54f),
                    startFraction to baseColor.copy(alpha = if (dark) 0.42f else 0.34f),
                    1f to Color.Transparent,
                )
            }
            val fallbackScrimBrush = remember(baseColor, startFraction) {
                Brush.verticalGradient(
                    0f to baseColor.copy(alpha = 0.96f),
                    startFraction to baseColor.copy(alpha = 0.90f),
                    1f to Color.Transparent,
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(blurBandHeight)
                    .graphicsLayer { alpha = pinProgress }
                    .then(
                        if (blurEnabled && profileBackdrop != null) {
                            Modifier
                                .progressiveTextureBlur(
                                    backdrop = profileBackdrop,
                                    shape = RectangleShape,
                                    blurRadius = 32f,
                                    gradient = progressiveGradient,
                                    enabled = true,
                                )
                                .background(scrimBrush)
                        } else {
                            Modifier.background(fallbackScrimBrush)
                        },
                    ),
            )
        }

        // Sticky live Profile preview: rides smoothly with the header until hitting pinnedTop, then sticks.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .horizontalCutoutPadding()
                .zIndex(1f)
                .graphicsLayer {
                    val naturalY = topPadPx + headerHeightPx + headerGapPx - scroll.value + localOverscrollPx
                    translationY = maxOf(pinnedTopPx, naturalY)
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .widthIn(max = 656.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .onSizeChanged { previewHeightPx = it.height },
            ) {
                OnboardingProfilePreview(state, singleSample = compactPreview)
            }
        }
    }
}

@Composable
private fun LanguageChoices(
    language: AppLanguageState,
    onSelectLanguage: (Int) -> Unit,
    enabled: Boolean,
    cardColor: Color,
) {
    val system = stringResource(R.string.settings_language_system)
    val cardShape = remember { ContinuousRoundedRectangle(LanguageCardRadius) }
    val feedback = remember { SinkFeedback() }
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (index in -1 until language.options.size) {
            val selected = index == language.selectedIndex
            val name = language.options.getOrNull(index)?.displayName ?: system
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(cardShape)
                    .background(cardColor)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = feedback,
                        onClick = { onSelectLanguage(index) },
                    )
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                if (selected) {
                    Icon(
                        painterResource(R.drawable.ic_onboarding_check),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = SetupBlue,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderChoices(
    reader: OnboardingReader,
    bluetoothReaderState: BluetoothReaderUiState,
    result: ReaderCheckResult?,
    checking: Boolean,
    onSelect: (OnboardingReader) -> Unit,
) {
    GroupedCard {
        OnboardingReader.entries.forEach { choice ->
            val selected = reader == choice
            val rowResult = result?.takeIf { it.reader == choice }
            RadioButtonPreference(
                title = stringResource(choice.title),
                selected = selected,
                radioButtonLocation = RadioButtonLocation.End,
                enabled = !checking && (choice != OnboardingReader.BLUETOOTH || bluetoothReaderState.supported),
                onClick = { onSelect(choice) },
            )
            PreferenceValueExpansion(rowResult) { shown ->
                ReaderInlineStatus(shown)
            }
        }
    }
}

@Composable
private fun ReaderInlineStatus(result: ReaderCheckResult) {
    val found = result.found
    val primary = MiuixTheme.colorScheme.primary
    val muted = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (found) {
            Icon(
                painter = painterResource(R.drawable.ic_onboarding_check),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = primary,
            )
        }
        val titleText = if (found) {
            val base = stringResource(R.string.onboarding_reader_found)
            val name = result.readerName?.takeIf(String::isNotBlank)
            if (name != null) "$base · $name" else base
        } else {
            stringResource(R.string.compatibility_result_none)
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = titleText,
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = if (found) FontWeight.Medium else FontWeight.Normal,
                color = if (found) primary else muted,
            )
            if (!found) {
                Text(
                    text = stringResource(R.string.onboarding_reader_missing),
                    style = MiuixTheme.textStyles.footnote2,
                    color = muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun OnlineChoices(
    state: HyperLpaUiState,
    onPreferenceChange: (OnboardingPreference, Boolean) -> Unit,
) {
    GroupedCard {
        SwitchPreference(
            title = stringResource(R.string.onboarding_download_icons),
            checked = state.settings.loadOperatorIcons,
            onCheckedChange = { onPreferenceChange(OnboardingPreference.OPERATOR_ICONS, it) },
        )
        SwitchPreference(
            title = stringResource(R.string.onboarding_estimate_sizes),
            summary = stringResource(R.string.onboarding_sizes_summary),
            checked = state.settings.estimateProfileSize,
            onCheckedChange = { onPreferenceChange(OnboardingPreference.SIZE_ESTIMATES, it) },
        )
    }
    GroupedCard {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.onboarding_online_privacy),
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(R.string.privacy_cloud_data_use_summary),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                stringResource(R.string.onboarding_local_data),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ProfileChoices(
    state: HyperLpaUiState,
    onLayoutChange: (ProfileLayout) -> Unit,
    onPreferenceChange: (OnboardingPreference, Boolean) -> Unit,
) {
    GroupedCard {
        OverlayDropdownPreference(
            title = stringResource(R.string.profile_display_layout),
            items = listOf(stringResource(R.string.profile_layout_list), stringResource(R.string.profile_layout_waterfall)),
            selectedIndex = ProfileLayout.entries.indexOf(state.settings.profileLayout),
            onSelectedIndexChange = { onLayoutChange(ProfileLayout.entries[it]) },
        )
        OnboardingSwitch(state.settings.showProfileIconOnHome, R.string.profile_display_icon, OnboardingPreference.PROFILE_ICONS, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileNameOnHome, R.string.profile_display_name, OnboardingPreference.NAMES, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileProviderOnHome, R.string.profile_display_provider, OnboardingPreference.PROVIDERS, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileIccidOnHome, R.string.profile_display_iccid, OnboardingPreference.ICCID, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileSizeOnHome, R.string.profile_display_size, OnboardingPreference.PROFILE_SIZES, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileCountryFlagOnHome, R.string.profile_display_country_flag, OnboardingPreference.COUNTRY_FLAGS, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileTagsOnHome, R.string.profile_display_tags, OnboardingPreference.TAGS, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileRemindersOnHome, R.string.profile_display_reminders, OnboardingPreference.REMINDERS, onPreferenceChange)
        OnboardingSwitch(state.settings.showProfileSwitchOnHome, R.string.profile_display_switch, OnboardingPreference.SWITCHES, onPreferenceChange)
    }
    GroupedCard {
        OnboardingSwitch(state.settings.showProfileSearch, R.string.profile_display_search, OnboardingPreference.SEARCH, onPreferenceChange)
        OnboardingSwitch(state.settings.showReaderSelectorOnHome, R.string.profile_display_reader_selector, OnboardingPreference.READER_SELECTOR, onPreferenceChange)
        OnboardingSwitch(state.settings.showEidOnHome, R.string.euicc_eid, OnboardingPreference.EID, onPreferenceChange)
    }
}

@Composable
private fun OnboardingNote(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 6.dp),
    )
}

@Composable
private fun OnboardingSwitch(
    checked: Boolean,
    @StringRes title: Int,
    preference: OnboardingPreference,
    onChange: (OnboardingPreference, Boolean) -> Unit,
) {
    SwitchPreference(checked = checked, title = stringResource(title), onCheckedChange = { onChange(preference, it) })
}

@Composable
private fun OnboardingProfilePreview(state: HyperLpaUiState, singleSample: Boolean) {
    val settings = state.settings
    val sampleTitle = stringResource(R.string.onboarding_sample_everyday)
    val travelTitle = stringResource(R.string.onboarding_sample_travel)
    val provider = stringResource(R.string.onboarding_sample_provider)
    val travelProvider = stringResource(R.string.onboarding_sample_travel_provider)
    val personalTag = stringResource(R.string.onboarding_sample_personal_tag)
    val travelTag = stringResource(R.string.onboarding_sample_travel_tag)
    val reminderAt = remember { LocalDate.now().plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant() }
    val samples = remember(sampleTitle, travelTitle, provider, travelProvider, personalTag, travelTag, settings.estimateProfileSize, singleSample) {
        if (singleSample) {
            listOf(
                ProfileInfo(
                    "8900000000000001042",
                    ProfileState.ENABLED,
                    sampleTitle,
                    "",
                    provider,
                    "",
                    ProfileClass.OPERATIONAL,
                    mcc = "505",
                    mnc = "01",
                    tags = setOf(personalTag),
                    reminderAt = reminderAt,
                    estimatedBytes = 92L * 1024,
                ),
            )
        } else {
            listOf(
                ProfileInfo(
                    "8900000000000001042",
                    ProfileState.ENABLED,
                    sampleTitle,
                    "",
                    provider,
                    "",
                    ProfileClass.OPERATIONAL,
                    mcc = "505",
                    mnc = "01",
                    tags = setOf(personalTag),
                    estimatedBytes = 92L * 1024,
                ),
                ProfileInfo(
                    "8900000000000002608",
                    ProfileState.DISABLED,
                    travelTitle,
                    "",
                    travelProvider,
                    "",
                    ProfileClass.OPERATIONAL,
                    mcc = "440",
                    mnc = "10",
                    tags = setOf(travelTag),
                    reminderAt = reminderAt,
                    estimatedBytes = (84L * 1024).takeIf { settings.estimateProfileSize },
                    sizeIsEstimated = true,
                ),
            )
        }
    }
    val bitmaps = remember { listOf(sampleArtwork("M", 0xff2767e9.toInt()), sampleArtwork("T", 0xffd56a20.toInt())) }
    val previewDescription = stringResource(R.string.onboarding_sample_preview)
    // Mask sample identifiers even if a real-profile redaction setting has not been configured.
    val previewState = state.copy(settings = settings.copy(iccidRedaction = RedactionMode.MIDDLE))
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("onboarding-profile-preview")
            .clearAndSetSemantics { contentDescription = previewDescription },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.onboarding_live_preview),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                stringResource(R.string.onboarding_sample_data),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = settings.profileLayout == ProfileLayout.WATERFALL && maxWidth >= 560.dp && samples.size > 1,
                transitionSpec = { pageStateTransition() },
                label = "onboarding-profile-layout",
            ) { waterfall ->
                if (waterfall) {
                    Row(Modifier.fillMaxWidth()) {
                        samples.forEachIndexed { index, profile ->
                            Box(Modifier.weight(1f)) {
                                PreviewCard(profile, previewState, bitmaps[index].takeIf { settings.loadOperatorIcons })
                            }
                        }
                    }
                } else {
                    Column {
                        samples.forEachIndexed { index, profile ->
                            PreviewCard(profile, previewState, bitmaps[index].takeIf { settings.loadOperatorIcons })
                        }
                    }
                }
            }
        }
        PreferenceExpansion(visible = settings.profileLayout == ProfileLayout.WATERFALL, blur = true) {
            OnboardingNote(R.string.onboarding_waterfall_hint)
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PreviewCard(profile: ProfileInfo, state: HyperLpaUiState, bitmap: Bitmap?) {
    ProfileCard(
        profile = profile,
        artwork = ProfileArtworkState(bitmap, ready = true),
        state = state,
        switchEnabled = true,
        onOpen = {},
        onEnableChange = {},
        onLongPress = {},
        preview = true,
    )
}

private val OnboardingReader.title: Int
    get() = when (this) {
        OnboardingReader.PHONE -> R.string.onboarding_reader_phone
        OnboardingReader.USB -> R.string.onboarding_reader_usb
        OnboardingReader.BLUETOOTH -> R.string.onboarding_reader_bluetooth
        OnboardingReader.PAIRED_DEVICE -> R.string.onboarding_reader_paired
    }

private fun sampleArtwork(letter: String, color: Int): Bitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).also {
    Canvas(it).apply {
        drawColor(color)
        drawText(
            letter,
            40f,
            57f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = android.graphics.Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = 48f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            },
        )
    }
}
