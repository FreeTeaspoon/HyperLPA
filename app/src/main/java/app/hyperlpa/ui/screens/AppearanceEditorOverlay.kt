package app.hyperlpa.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.lerp
import app.hyperlpa.ui.components.ExpansionHeightSpring
import dev.hyperkit.ui.rememberHyperDialogFocusRequester
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.metadata.ProfileMetadata
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.MAX_INTERFACE_SCALE
import app.hyperlpa.data.settings.MIN_INTERFACE_SCALE
import app.hyperlpa.data.settings.NavigationLabels
import app.hyperlpa.data.settings.PhoneFormatStrategy
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.data.settings.ProfileSort
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.data.settings.ThemeAccent
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.data.settings.ThemePalette
import app.hyperlpa.data.settings.normalizedInterfaceScale
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.AppearanceEditorSheet
import app.hyperlpa.ui.AppearanceEditorState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.adaptive.rememberIsWideWindow
import app.hyperlpa.ui.navigation.AppTab
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.FieldError
import app.hyperlpa.ui.components.MutationVisibility
import app.hyperlpa.ui.components.PreferenceExpansion
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.theme.LocalBlurEnabled
import app.hyperlpa.ui.theme.LocalPlatformDensity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import dev.hyperkit.ui.HyperSheetLayout
import dev.hyperkit.ui.HyperDialog
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.roundToInt

/** Nexio-matched deceleration curve shared across zoom, dock, and sheet offset tracks. */
internal val AppearanceEditorEasing = CubicBezierEasing(0.3f, 0.5f, 0.2f, 1.0f)

private val AppearanceEditorSurroundColor = Color(0xFF1A1A1A)
private val CapsuleFill = Color(0xFF363636)
private val CancelGlassTint = Color(0xFF5C5C5C)

private fun resolveEditorSheetSurfaceColor(colors: Colors, isDynamicColor: Boolean): Color {
    val isDarkTheme = colors.background.luminance() < 0.5f
    return when {
        isDynamicColor -> if (isDarkTheme) colors.surfaceVariant else colors.surface
        isDarkTheme -> Color(0xFF1E1E1E)
        else -> Color(0xFFF2F2F2)
    }
}

private fun resolveEditorSheetCardColor(colors: Colors, isDynamicColor: Boolean): Color {
    val isDarkTheme = colors.background.luminance() < 0.5f
    return when {
        isDynamicColor -> if (isDarkTheme) colors.surfaceContainerHigh else colors.surfaceContainer
        isDarkTheme -> Color(0xFF2C2C2C)
        else -> Color.White
    }
}

internal const val APPEARANCE_EDITOR_SCALE_EDIT = 0.75f
internal const val APPEARANCE_EDITOR_SCALE_FULL = 1.0f
internal const val APPEARANCE_EDITOR_OFFSET_Y_RATIO = 0.028f

private const val ENTER_MILLIS = 380
private const val CUTOUT_MILLIS = 400
private const val EXIT_MILLIS = 500
private const val FADE_MILLIS = 250
private const val SHEET_OPEN_MILLIS = 400
private const val SHEET_CLOSE_MILLIS = 350
private const val PILL_SWITCH_MILLIS = 280
private val PillSwitchEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** Shared draw-phase animation state keeping the scaled app viewport and editor chrome locked frame-for-frame. */
@Stable
internal class AppearanceEditorMotionState {
    val viewportScale = Animatable(APPEARANCE_EDITOR_SCALE_FULL)
    val cutoutOffsetX = Animatable(0f)
    val cutoutOffsetY = Animatable(0f)
    val sheetOffsetY = Animatable(0f)

    fun editProgress(): Float =
        ((APPEARANCE_EDITOR_SCALE_FULL - viewportScale.value) /
            (APPEARANCE_EDITOR_SCALE_FULL - APPEARANCE_EDITOR_SCALE_EDIT)).coerceIn(0f, 1f)
}

/** Reusable squircle path cache so animated clip and border frames avoid per-frame allocations. */
private class SquircleOutlineCache {
    val path = Path()
    private var cachedWidth = -1f
    private var cachedHeight = -1f
    private var cachedCornerPx = -1

    fun obtain(width: Float, height: Float, cornerPx: Float): Path {
        val quantized = cornerPx.roundToInt().coerceAtLeast(0)
        if (cachedWidth != width || cachedHeight != height || cachedCornerPx != quantized) {
            cachedWidth = width
            cachedHeight = height
            cachedCornerPx = quantized
            path.rewind()
            path.addSquircleRect(
                width = width,
                height = height,
                cornerRadius = quantized.toFloat(),
            )
        }
        return path
    }
}

/** Transforms and clips the live app shell during appearance editing with zero recomposition per frame. */
internal fun Modifier.appearanceEditorViewport(
    active: Boolean,
    motion: AppearanceEditorMotionState,
    systemCornerRadius: Dp,
    minCornerRadius: Dp = 20.dp,
): Modifier {
    if (!active) return this
    val outlineCache = SquircleOutlineCache()
    val squircleShape = object : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
            val editProgress = motion.editProgress()
            val sysPx = with(density) { systemCornerRadius.toPx() }
            val minPx = with(density) { minCornerRadius.toPx() }
            val targetEditPx = (sysPx * APPEARANCE_EDITOR_SCALE_EDIT).coerceAtLeast(minPx)
            val cornerPx = sysPx + (targetEditPx - sysPx) * editProgress
            return Outline.Generic(outlineCache.obtain(size.width, size.height, cornerPx))
        }
    }
    return this
        .graphicsLayer {
            val scale = motion.viewportScale.value
            val editProgress = motion.editProgress()
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0.5f, 0.5f)
            translationX = motion.cutoutOffsetX.value * editProgress
            val baseOffsetY = size.height * APPEARANCE_EDITOR_OFFSET_Y_RATIO +
                motion.cutoutOffsetY.value +
                motion.sheetOffsetY.value
            translationY = baseOffsetY * editProgress
            clip = true
            shape = squircleShape
        }
        .drawWithContent {
            drawContent()
            val editProgress = motion.editProgress()
            if (editProgress > 0.01f) {
                val sysPx = systemCornerRadius.toPx()
                val minPx = minCornerRadius.toPx()
                val targetEditPx = (sysPx * APPEARANCE_EDITOR_SCALE_EDIT).coerceAtLeast(minPx)
                val cornerPx = sysPx + (targetEditPx - sysPx) * editProgress
                val strokePx = 0.75.dp.toPx()
                drawPath(
                    path = outlineCache.obtain(size.width, size.height, cornerPx),
                    color = Color.White.copy(alpha = 0.11f * editProgress),
                    style = Stroke(width = strokePx),
                )
            }
        }
}

/** Keep the matte opaque until the preview fills the window, and outside the sheet's blur capture. */
internal fun Modifier.appearanceEditorSurround(
    active: Boolean,
    previewBackdrop: LayerBackdrop?,
): Modifier {
    if (!active) return this
    val surround = background(AppearanceEditorSurroundColor)
    return if (previewBackdrop != null) surround.layerBackdrop(previewBackdrop) else surround
}

@Composable
internal fun rememberAppearanceSampleState(baseState: HyperLpaUiState): HyperLpaUiState {
    val sampleReaderName = stringResource(R.string.appearance_editor_sample_reader)
    val sampleReaderDetail = stringResource(R.string.appearance_editor_sample_reader_detail)
    val personalTag = stringResource(R.string.onboarding_sample_personal_tag)
    val travelTag = stringResource(R.string.onboarding_sample_travel_tag)
    val workTag = stringResource(R.string.appearance_editor_sample_work_tag)
    val workTitle = stringResource(R.string.appearance_editor_sample_work_profile)
    val reminderAt = remember { LocalDate.now().plusDays(7).atStartOfDay(ZoneId.systemDefault()).toInstant() }

    val sampleData = remember(sampleReaderName, sampleReaderDetail, personalTag, travelTag, workTag, workTitle, reminderAt) {
        val reader = ReaderInfo(
            id = "sample-preview-reader",
            name = sampleReaderName,
            kind = ReaderKind.OMAPI,
            detail = sampleReaderDetail,
        )
        val eid = "8904903200000000000000419284"
        val euicc = EuiccInfo(eid = eid, freeNonVolatileMemory = 160 * 1024)
        val iccid1 = "8961010000000001042"
        val iccid2 = "8981100000000002608"
        val iccid3 = "8944300000000007719"
        val profiles = listOf(
            ProfileInfo(
                iccid = iccid1,
                state = ProfileState.ENABLED,
                name = "+61412345678",
                nickname = "+61412345678",
                providerName = "Telstra",
                isdPAid = "",
                profileClass = ProfileClass.OPERATIONAL,
                mcc = "505",
                mnc = "01",
            ),
            ProfileInfo(
                iccid = iccid2,
                state = ProfileState.DISABLED,
                name = "09012345678",
                nickname = "09012345678",
                providerName = "NTT docomo",
                isdPAid = "",
                profileClass = ProfileClass.OPERATIONAL,
                mcc = "440",
                mnc = "10",
            ),
            ProfileInfo(
                iccid = iccid3,
                state = ProfileState.DISABLED,
                name = workTitle,
                nickname = workTitle,
                providerName = "EE UK",
                isdPAid = "",
                profileClass = ProfileClass.OPERATIONAL,
                mcc = "234",
                mnc = "30",
            ),
        )
        val metadata = mapOf(
            iccid1 to ProfileMetadata(
                tags = setOf(personalTag),
                installedBytes = 92L * 1024L,
                installedEid = eid,
            ),
            iccid2 to ProfileMetadata(
                tags = setOf(travelTag),
                reminderAt = reminderAt,
            ),
            iccid3 to ProfileMetadata(
                tags = setOf(workTag),
                installedBytes = 64L * 1024L,
                installedEid = eid,
            ),
        )
        val predictions = mapOf(iccid2 to 84L * 1024L)
        Triple(
            LpaRepositoryState(
                readers = listOf(reader),
                selectedReaderId = reader.id,
                profiles = profiles,
                euiccInfo = euicc,
                initialized = true,
            ),
            metadata,
            predictions,
        )
    }
    val sampleSettings = remember(baseState.settings) {
        if (baseState.settings.iccidRedaction == RedactionMode.NONE) {
            baseState.settings.copy(iccidRedaction = RedactionMode.MIDDLE)
        } else {
            baseState.settings
        }
    }
    return remember(baseState.searchQuery, sampleSettings, sampleData) {
        HyperLpaUiState(
            settingsLoaded = true,
            initialDataLoaded = true,
            settings = sampleSettings,
            lpa = sampleData.first,
            searchQuery = baseState.searchQuery,
            metadata = sampleData.second,
            profileSizePredictions = sampleData.third,
            profileEnrichmentReady = true,
        )
    }
}

@Composable
internal fun AppearanceEditorOverlay(
    editorState: AppearanceEditorState,
    settings: AppSettings,
    hasRealProfiles: Boolean,
    motion: AppearanceEditorMotionState,
    editorBackdrop: LayerBackdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
    onSelectPreviewTab: (AppTab) -> Unit,
    onToggleSampleProfiles: (Boolean) -> Unit,
    onConsumeInitialSheet: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    onExitFinished: () -> Unit,
) {
    if (!editorState.visible) return

    // Pin the editor chrome, dock, and sheets to unscaled platform density so dragging
    // Interface Scale resizes the live app inside the cutout without resizing the controls.
    val platformDensity = LocalPlatformDensity.current ?: LocalDensity.current
    CompositionLocalProvider(LocalDensity provides platformDensity) {
        AppearanceEditorOverlayContent(
            editorState = editorState,
            settings = settings,
            hasRealProfiles = hasRealProfiles,
            motion = motion,
            editorBackdrop = editorBackdrop,
            onUpdateDraft = onUpdateDraft,
            onSelectPreviewTab = onSelectPreviewTab,
            onToggleSampleProfiles = onToggleSampleProfiles,
            onConsumeInitialSheet = onConsumeInitialSheet,
            onCancel = onCancel,
            onApply = onApply,
            onExitFinished = onExitFinished,
        )
    }
}

@Composable
private fun AppearanceEditorOverlayContent(
    editorState: AppearanceEditorState,
    settings: AppSettings,
    hasRealProfiles: Boolean,
    motion: AppearanceEditorMotionState,
    editorBackdrop: LayerBackdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
    onSelectPreviewTab: (AppTab) -> Unit,
    onToggleSampleProfiles: (Boolean) -> Unit,
    onConsumeInitialSheet: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    onExitFinished: () -> Unit,
) {
    val density = LocalDensity.current
    val isWide = rememberIsWideWindow()
    val blurActive = LocalBlurEnabled.current && isRenderEffectSupported() && isRuntimeShaderSupported()
    val haptic = LocalHapticFeedback.current
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarPx = with(density) { statusBarPadding.toPx() }
    val cutoutOffsetYTargetPx = with(density) { (if (isWide) -16.dp else -10.dp).toPx() }
    val cutoutOffsetXTargetPx = with(density) { (if (isWide) -56.dp else 0.dp).toPx() }
    val toolOffsetTargetPx = with(density) { 80.dp.toPx() }

    var activeSheet by remember(editorState.sessionId) { mutableStateOf<AppearanceEditorSheet?>(null) }
    var isEntering by remember(editorState.sessionId) { mutableStateOf(true) }
    var showDensityDialog by rememberSaveable(editorState.sessionId) { mutableStateOf(false) }

    val buttonScale = remember(editorState.sessionId) { Animatable(1.5f) }
    val buttonAlpha = remember(editorState.sessionId) { Animatable(0f) }
    val toolAlpha = remember(editorState.sessionId) { Animatable(0f) }
    val toolOffsetY = remember(editorState.sessionId) { Animatable(toolOffsetTargetPx) }
    val toolBlur = remember(editorState.sessionId) { Animatable(if (blurActive) 8f else 0f) }

    // Continuous enter choreography: viewport zooms out while top pills scale in and dock rises + sharpens.
    LaunchedEffect(editorState.sessionId) {
        motion.viewportScale.snapTo(APPEARANCE_EDITOR_SCALE_FULL)
        motion.cutoutOffsetX.snapTo(0f)
        motion.cutoutOffsetY.snapTo(0f)
        motion.sheetOffsetY.snapTo(0f)
        isEntering = true
        coroutineScope {
            launch {
                motion.viewportScale.animateTo(
                    targetValue = APPEARANCE_EDITOR_SCALE_EDIT,
                    animationSpec = tween(CUTOUT_MILLIS, easing = AppearanceEditorEasing),
                )
            }
            launch {
                motion.cutoutOffsetX.animateTo(
                    targetValue = cutoutOffsetXTargetPx,
                    animationSpec = tween(CUTOUT_MILLIS, easing = AppearanceEditorEasing),
                )
            }
            launch {
                motion.cutoutOffsetY.animateTo(
                    targetValue = cutoutOffsetYTargetPx,
                    animationSpec = tween(CUTOUT_MILLIS, easing = AppearanceEditorEasing),
                )
            }
            launch {
                buttonScale.animateTo(1f, tween(ENTER_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                buttonAlpha.animateTo(1f, tween(ENTER_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                toolAlpha.animateTo(1f, tween(ENTER_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                toolOffsetY.animateTo(0f, tween(ENTER_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                toolBlur.animateTo(0f, tween(ENTER_MILLIS, easing = AppearanceEditorEasing))
            }
        }
        isEntering = false
        editorState.initialSheet?.let { requested ->
            if (requested == AppearanceEditorSheet.CARDS || requested == AppearanceEditorSheet.PAGE) {
                onSelectPreviewTab(AppTab.PROFILES)
            }
            activeSheet = requested
            onConsumeInitialSheet()
        }
    }

    LaunchedEffect(editorState.initialSheet, isEntering) {
        val requested = editorState.initialSheet
        if (!isEntering && !editorState.exiting && requested != null) {
            if (requested == AppearanceEditorSheet.CARDS || requested == AppearanceEditorSheet.PAGE) {
                onSelectPreviewTab(AppTab.PROFILES)
            }
            activeSheet = requested
            onConsumeInitialSheet()
        }
    }

    // Continuous exit choreography (Apply or Cancel): zoom viewport back to 1.0x while chrome recedes.
    LaunchedEffect(editorState.exiting) {
        if (!editorState.exiting) return@LaunchedEffect
        activeSheet = null
        showDensityDialog = false
        coroutineScope {
            launch {
                motion.viewportScale.animateTo(
                    targetValue = APPEARANCE_EDITOR_SCALE_FULL,
                    animationSpec = tween(EXIT_MILLIS, easing = AppearanceEditorEasing),
                )
            }
            launch {
                motion.cutoutOffsetX.animateTo(0f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                motion.cutoutOffsetY.animateTo(0f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                motion.sheetOffsetY.animateTo(0f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                buttonScale.animateTo(1.5f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                buttonAlpha.animateTo(0f, tween(FADE_MILLIS))
            }
            launch {
                toolAlpha.animateTo(0f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            launch {
                toolOffsetY.animateTo(toolOffsetTargetPx, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
            }
            if (blurActive) {
                launch {
                    toolBlur.animateTo(8f, tween(EXIT_MILLIS, easing = AppearanceEditorEasing))
                }
            }
        }
        onExitFinished()
    }

    val backState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backState,
        isBackEnabled = editorState.visible && !editorState.exiting && activeSheet == null && !showDensityDialog,
        onBackCompleted = {
            if (!isEntering) {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onCancel()
            }
        },
    )

    // Dedicated root Scaffold at platform density hosts the non-dimming GlassBottomSheet,
    // its dropdown menus, and the scale dialog without scaling under Interface Scale changes.
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("appearance-editor-overlay"),
        containerColor = Color.Transparent,
    ) { _ ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenWPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val screenHPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val restingTopPx = screenHPx * (0.5f + APPEARANCE_EDITOR_OFFSET_Y_RATIO - APPEARANCE_EDITOR_SCALE_EDIT * 0.5f) +
                cutoutOffsetYTargetPx
            val maxSheetShiftPx = with(density) { 90.dp.toPx() }
            val safeClearancePx = with(density) { 12.dp.toPx() }
            val minSheetShiftPx = with(density) { 36.dp.toPx() }
            val sheetOffsetTargetPx = minOf(
                maxSheetShiftPx,
                (restingTopPx - statusBarPx - safeClearancePx).coerceAtLeast(minSheetShiftPx),
            )
            val anySheetOpen = activeSheet != null

            LaunchedEffect(anySheetOpen, sheetOffsetTargetPx, editorState.exiting) {
                if (editorState.exiting) return@LaunchedEffect
                if (anySheetOpen) {
                    coroutineScope {
                        launch { buttonAlpha.animateTo(0f, tween(FADE_MILLIS)) }
                        launch {
                            motion.sheetOffsetY.animateTo(
                                targetValue = -sheetOffsetTargetPx,
                                animationSpec = tween(SHEET_OPEN_MILLIS, easing = AppearanceEditorEasing),
                            )
                        }
                    }
                } else if (!isEntering) {
                    coroutineScope {
                        launch { buttonAlpha.animateTo(1f, tween(FADE_MILLIS)) }
                        launch {
                            motion.sheetOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(SHEET_CLOSE_MILLIS, easing = AppearanceEditorEasing),
                            )
                        }
                    }
                }
            }

            // Touch-lock layer over the zoomed-out live app so taps never trigger eSIM switches.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (activeSheet != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                activeSheet = null
                            }
                        },
                    ),
            )

            val topBarBackdrop = remember(editorBackdrop) {
                editorBackdrop?.let { EditorSurfaceBackdrop({ AppearanceEditorSurroundColor }, it) }
            }
            AppearanceEditorTopBar(
                backdrop = topBarBackdrop,
                blurActive = blurActive,
                previewTab = editorState.previewTab,
                onSelectPreviewTab = onSelectPreviewTab,
                buttonAlpha = buttonAlpha,
                buttonScale = buttonScale,
                statusBarPadding = statusBarPadding,
                enabled = !isEntering && !editorState.exiting && !editorState.applying && !anySheetOpen,
                onCancel = onCancel,
                onApply = onApply,
            )

            AppearanceEditorDock(
                modifier = Modifier.align(Alignment.BottomCenter),
                visible = !anySheetOpen && !editorState.exiting,
                blurActive = blurActive,
                toolAlpha = toolAlpha,
                toolOffsetY = toolOffsetY,
                toolBlur = toolBlur,
                cutoutOffsetYTargetPx = cutoutOffsetYTargetPx,
                screenHPx = screenHPx,
                onSelectSheet = { sheet ->
                    if (!isEntering && !editorState.exiting) {
                        if (sheet == AppearanceEditorSheet.CARDS || sheet == AppearanceEditorSheet.PAGE) {
                            onSelectPreviewTab(AppTab.PROFILES)
                        }
                        activeSheet = sheet
                    }
                },
            )

            val animatedScheme = MiuixTheme.colorScheme
            val settledScheme = MiuixTheme.settledColorScheme
            val isDynamicColor = MiuixTheme.isDynamicColor
            val settledSheetSurfaceColor = resolveEditorSheetSurfaceColor(settledScheme, isDynamicColor)
            val sheetSurfaceProvider: () -> Color = remember(animatedScheme, isDynamicColor) {
                { resolveEditorSheetSurfaceColor(animatedScheme, isDynamicColor) }
            }
            // Fill the preview's transparent margins before blurring. Only the settled tint
            // changes the glass pipeline while the live palette animates underneath.
            val sheetPanelBackdrop = remember(blurActive, sheetSurfaceProvider, editorBackdrop) {
                if (blurActive) EditorSurfaceBackdrop(sheetSurfaceProvider, editorBackdrop) else null
            }
            val sheetMaterial = remember(settledSheetSurfaceColor) {
                GlassMaterial(
                    blurRadius = 24.dp,
                    first = GlassColorLayer(settledSheetSurfaceColor.copy(alpha = 0.48f), GlassColorBlendMode.SrcOver),
                )
            }
            val dialogBackdrop = remember(blurActive, sheetSurfaceProvider) {
                if (blurActive) EditorSurfaceBackdrop(sheetSurfaceProvider) else null
            }
            val maxSheetBodyHeight = if (isWide) 520.dp else maxHeight * 0.48f
            val activeSheetTitle = when (activeSheet) {
                AppearanceEditorSheet.THEME -> stringResource(R.string.appearance_editor_sheet_theme)
                AppearanceEditorSheet.EFFECTS -> stringResource(R.string.appearance_editor_sheet_effects)
                AppearanceEditorSheet.CARDS -> stringResource(R.string.appearance_editor_sheet_cards)
                AppearanceEditorSheet.PAGE -> stringResource(R.string.appearance_editor_sheet_page)
                null -> null
            }

            var renderedSheet by remember { mutableStateOf<AppearanceEditorSheet?>(null) }
            LaunchedEffect(activeSheet) {
                if (activeSheet != null) renderedSheet = activeSheet
            }

            HyperSheetLayout(
                show = activeSheet != null,
                onDismissRequest = { activeSheet = null },
                onDismissFinished = { if (activeSheet == null) renderedSheet = null },
                backdrop = sheetPanelBackdrop,
                material = sheetMaterial,
                containerColor = settledSheetSurfaceColor,
                enableWindowDim = false,
                renderInRootScaffold = false,
                progressiveBlur = true,
                title = activeSheetTitle ?: renderedSheet?.let { sheetTitle(it) },
                startAction = {
                    GlassIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            activeSheet = null
                        },
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1, defaultSize = 28.dp),
                            contentDescription = stringResource(R.string.common_close),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                },
            ) { headerPadding ->
                val scrollState = rememberScrollState()
                val sheetContentBackdrop = if (blurActive) {
                    // The capture is also drawn on screen. Only the popup should add an opaque base.
                    rememberLayerBackdrop()
                } else {
                    null
                }
                val sheetPopupBackdrop = remember(sheetSurfaceProvider, sheetContentBackdrop) {
                    sheetContentBackdrop?.let { EditorSurfaceBackdrop(sheetSurfaceProvider, it) }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxSheetBodyHeight)
                        .then(
                            if (sheetContentBackdrop != null) {
                                Modifier.layerBackdrop(sheetContentBackdrop)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove)
                            .verticalScroll(scrollState)
                            .padding(top = headerPadding.calculateTopPadding() + 4.dp)
                            .navigationBarsPadding()
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (renderedSheet) {
                            AppearanceEditorSheet.THEME -> ThemeSheetContent(
                                settings = settings,
                                popupBackdrop = sheetPopupBackdrop,
                                onUpdateDraft = onUpdateDraft,
                            )
                            AppearanceEditorSheet.EFFECTS -> EffectsSheetContent(
                                settings = settings,
                                popupBackdrop = sheetPopupBackdrop,
                                onUpdateDraft = onUpdateDraft,
                                onOpenScaleDialog = { showDensityDialog = true },
                            )
                            AppearanceEditorSheet.CARDS -> CardElementsSheetContent(
                                settings = settings,
                                hasRealProfiles = hasRealProfiles,
                                useSampleProfiles = editorState.useSampleProfiles,
                                onToggleSampleProfiles = onToggleSampleProfiles,
                                popupBackdrop = sheetPopupBackdrop,
                                onUpdateDraft = onUpdateDraft,
                            )
                            AppearanceEditorSheet.PAGE -> PageOrderSheetContent(
                                settings = settings,
                                isWideWindow = isWide,
                                popupBackdrop = sheetPopupBackdrop,
                                onUpdateDraft = onUpdateDraft,
                            )
                            null -> Unit
                        }
                    }
                }
            }

            AppearanceScaleDialog(
                show = showDensityDialog,
                currentScale = settings.densityScale,
                backdrop = dialogBackdrop,
                onDismiss = { showDensityDialog = false },
                onSave = { scale ->
                    onUpdateDraft { it.copy(densityScale = scale) }
                    showDensityDialog = false
                },
            )
        }
    }
}

@Composable
private fun sheetTitle(sheet: AppearanceEditorSheet): String = when (sheet) {
    AppearanceEditorSheet.THEME -> stringResource(R.string.appearance_editor_sheet_theme)
    AppearanceEditorSheet.EFFECTS -> stringResource(R.string.appearance_editor_sheet_effects)
    AppearanceEditorSheet.CARDS -> stringResource(R.string.appearance_editor_sheet_cards)
    AppearanceEditorSheet.PAGE -> stringResource(R.string.appearance_editor_sheet_page)
}

/** Nexio-matched press-lift and pointer-tracking specular highlight for Cancel / Apply pills. */
@Stable
private class CapsulePressHighlight(
    private val scope: CoroutineScope,
) {
    private val pressSpec = spring<Float>(
        dampingRatio = 1f,
        stiffness = ((2.0 * PI / 0.15) * (2.0 * PI / 0.15)).toFloat(),
        visibilityThreshold = 0.001f,
    )
    private val releaseSpec = spring<Float>(
        dampingRatio = 1f,
        stiffness = ((2.0 * PI / 0.40) * (2.0 * PI / 0.40)).toFloat(),
        visibilityThreshold = 0.001f,
    )
    private val offsetSpec = spring<Offset>(
        dampingRatio = 0.5f,
        stiffness = 300f,
        visibilityThreshold = Offset(0.001f, 0.001f),
    )

    private val pressAnim = Animatable(0f)
    private val dragOffsetAnim = Animatable(Offset.Zero, Offset.VectorConverter)
    var pointerPosition by mutableStateOf(Offset.Zero)
        private set

    val pressProgress: Float get() = pressAnim.value
    val dragOffset: Offset get() = dragOffsetAnim.value

    val gestureModifier: Modifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = down.position
            pointerPosition = start
            scope.launch { pressAnim.animateTo(1f, pressSpec) }
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                if (change != null) {
                    pointerPosition = change.position
                    val delta = change.position - start
                    scope.launch { dragOffsetAnim.snapTo(delta) }
                }
            } while (event.changes.any { it.pressed })
            scope.launch { pressAnim.animateTo(0f, releaseSpec) }
            scope.launch { dragOffsetAnim.animateTo(Offset.Zero, offsetSpec) }
        }
    }
}

@Composable
private fun AppearanceEditorTopBar(
    backdrop: Backdrop?,
    blurActive: Boolean,
    previewTab: AppTab,
    onSelectPreviewTab: (AppTab) -> Unit,
    buttonAlpha: Animatable<Float, *>,
    buttonScale: Animatable<Float, *>,
    statusBarPadding: Dp,
    enabled: Boolean,
    onCancel: () -> Unit,
    onApply: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val settledScheme = MiuixTheme.settledColorScheme
    val primaryColor = settledScheme.primary
    val onPrimaryColor = settledScheme.onPrimary
    val cancelHighlight = remember(scope) { CapsulePressHighlight(scope) }
    val applyHighlight = remember(scope) { CapsulePressHighlight(scope) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = buttonAlpha.value
                scaleX = buttonScale.value
                scaleY = buttonScale.value
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(top = statusBarPadding + 16.dp)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditorGlassCapsuleButton(
                text = stringResource(R.string.common_cancel),
                tintColor = CancelGlassTint,
                liftColor = Color(0x1CFFFFFF),
                textColor = Color.White,
                fallbackColor = CancelGlassTint,
                backdrop = backdrop,
                blurActive = blurActive,
                highlight = cancelHighlight,
                enabled = enabled,
                testTag = "appearance-editor-cancel",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onCancel()
                },
            )

            PreviewTabSwitch(
                previewTab = previewTab,
                enabled = enabled,
                onSelect = { tab ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    if (tab != previewTab) onSelectPreviewTab(tab)
                },
            )

            EditorGlassCapsuleButton(
                text = stringResource(R.string.appearance_editor_apply),
                tintColor = primaryColor,
                liftColor = Color(0x16FFFFFF),
                textColor = onPrimaryColor,
                fallbackColor = primaryColor,
                backdrop = backdrop,
                blurActive = blurActive,
                highlight = applyHighlight,
                enabled = enabled,
                testTag = "appearance-editor-apply",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onApply()
                },
            )
        }
    }
}

@Composable
private fun EditorGlassCapsuleButton(
    text: String,
    tintColor: Color,
    liftColor: Color,
    textColor: Color,
    fallbackColor: Color,
    backdrop: Backdrop?,
    blurActive: Boolean,
    highlight: CapsulePressHighlight,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val capsuleShape = remember { GlassShape(20.dp, smoothing = 0f) }
    val glassMaterial = remember(tintColor, liftColor) {
        GlassMaterial(
            blurRadius = 20.dp,
            first = GlassColorLayer(tintColor.copy(alpha = 0.86f), GlassColorBlendMode.SrcOver),
            second = GlassColorLayer(liftColor, GlassColorBlendMode.PlusLighter),
        )
    }
    val useGlass = blurActive && backdrop != null

    Box(
        modifier = Modifier
            .testTag(testTag)
            .width(84.dp)
            .height(40.dp)
            .graphicsLayer {
                val p = highlight.pressProgress
                val scale = 1f + (2.dp.toPx() / 40.dp.toPx()) * p
                scaleX = scale
                scaleY = scale
                val offset = highlight.dragOffset
                if (size.maxDimension > 0f) {
                    translationX = size.minDimension * 0.05f * offset.x / size.maxDimension
                    translationY = size.minDimension * 0.05f * offset.y / size.maxDimension
                }
            }
            .then(
                if (useGlass) {
                    Modifier.glass(
                        backdrop = backdrop,
                        shape = capsuleShape,
                        material = glassMaterial,
                        stroke = GlassEdgeStrokes.SmallLight,
                        shading = false,
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(fallbackColor)
                },
            )
            .drawWithContent {
                drawContent()
                val p = highlight.pressProgress
                if (p > 0.005f) {
                    val center = highlight.pointerPosition
                    val radius = (size.maxDimension * (0.55f + 0.45f * p)).coerceAtLeast(1f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f * p),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = radius,
                        ),
                    )
                }
            }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(highlight.gestureModifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewTabSwitch(
    previewTab: AppTab,
    enabled: Boolean,
    onSelect: (AppTab) -> Unit,
) {
    val isSettings = previewTab == AppTab.SETTINGS
    val thumbProgress = remember { Animatable(if (isSettings) 1f else 0f) }
    LaunchedEffect(isSettings) {
        thumbProgress.animateTo(
            targetValue = if (isSettings) 1f else 0f,
            animationSpec = tween(PILL_SWITCH_MILLIS, easing = PillSwitchEasing),
        )
    }
    Box(
        modifier = Modifier
            .testTag("appearance-editor-preview-switch")
            .width(120.dp)
            .height(40.dp)
            .clip(CircleShape)
            .background(CapsuleFill.copy(alpha = 0.86f))
            .padding(3.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .graphicsLayer { translationX = thumbProgress.value * size.width }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                PreviewTabIcon(
                    symbol = MiuixIcons.Symbol.BankCards,
                    description = stringResource(R.string.nav_profiles),
                    selected = !isSettings,
                    enabled = enabled,
                    modifier = Modifier.weight(1f).testTag("appearance-editor-preview-profiles"),
                    onClick = { onSelect(AppTab.PROFILES) },
                )
                PreviewTabIcon(
                    symbol = MiuixIcons.Symbol.Settings,
                    description = stringResource(R.string.nav_settings),
                    selected = isSettings,
                    enabled = enabled,
                    modifier = Modifier.weight(1f).testTag("appearance-editor-preview-settings"),
                    onClick = { onSelect(AppTab.SETTINGS) },
                )
            }
        }
    }
}

@Composable
private fun PreviewTabIcon(
    symbol: VariableSymbol,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol, defaultSize = 20.dp),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
        )
    }
}

@Composable
private fun AppearanceEditorDock(
    modifier: Modifier,
    visible: Boolean,
    blurActive: Boolean,
    toolAlpha: Animatable<Float, *>,
    toolOffsetY: Animatable<Float, *>,
    toolBlur: Animatable<Float, *>,
    cutoutOffsetYTargetPx: Float,
    screenHPx: Float,
    onSelectSheet: (AppearanceEditorSheet) -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

    // Compute resting vertical placement from static target geometry so moving frames
    // never recompose or relayout the dock; enter/exit motion stays pure graphicsLayer.
    val cardHeightPx = screenHPx * APPEARANCE_EDITOR_SCALE_EDIT
    val centerY = screenHPx * (0.5f + APPEARANCE_EDITOR_OFFSET_Y_RATIO) + cutoutOffsetYTargetPx
    val gapToBottom = (screenHPx - (centerY + cardHeightPx * 0.5f)).coerceAtLeast(0f)
    val bottomPadding = with(density) {
        val raw = ((gapToBottom * 0.5f - rowHeightPx * 0.5f).toDp() + 8.dp) * (2f / 3f)
        if (raw < 12.dp) 12.dp else raw
    }

    val blurCache = remember {
        object {
            var radiusDp: Int = 0
            var effect: BlurEffect? = null
        }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxWidth(),
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(SHEET_CLOSE_MILLIS, easing = AppearanceEditorEasing),
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(FADE_MILLIS, easing = AppearanceEditorEasing),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(bottom = bottomPadding)
                .onSizeChanged { rowHeightPx = it.height.toFloat() }
                .graphicsLayer {
                    alpha = toolAlpha.value
                    translationY = toolOffsetY.value
                    val targetDp = if (blurActive && toolBlur.value >= 0.5f) {
                        toolBlur.value.roundToInt().coerceAtLeast(1)
                    } else {
                        0
                    }
                    if (targetDp != blurCache.radiusDp) {
                        blurCache.radiusDp = targetDp
                        blurCache.effect = if (targetDp > 0) {
                            val radiusPx = targetDp.dp.toPx()
                            BlurEffect(radiusPx, radiusPx, TileMode.Decal)
                        } else {
                            null
                        }
                    }
                    outsets = if (targetDp > 0) {
                        val halo = (targetDp * 3).dp
                        LayerOutsets(left = halo, top = halo, right = halo, bottom = halo)
                    } else {
                        LayerOutsets.Zero
                    }
                    renderEffect = blurCache.effect
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockCircleButton(
                symbol = MiuixIcons.Symbol.Theme,
                description = stringResource(R.string.appearance_editor_sheet_theme),
                iconSize = 25.dp,
                testTag = "appearance-editor-dock-theme",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onSelectSheet(AppearanceEditorSheet.THEME)
                },
            )
            Spacer(modifier = Modifier.width(6.dp))
            DockCircleButton(
                symbol = MiuixIcons.Symbol.Background,
                description = stringResource(R.string.appearance_editor_sheet_effects),
                iconSize = 26.dp,
                testTag = "appearance-editor-dock-effects",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onSelectSheet(AppearanceEditorSheet.EFFECTS)
                },
            )
            Spacer(modifier = Modifier.width(4.dp))
            Box(modifier = Modifier.padding(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(width = 2.dp, height = 36.dp)
                        .clip(CircleShape)
                        .background(CapsuleFill),
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            DockCircleButton(
                symbol = MiuixIcons.Symbol.BankCards,
                description = stringResource(R.string.appearance_editor_sheet_cards),
                iconSize = 24.dp,
                testTag = "appearance-editor-dock-cards",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onSelectSheet(AppearanceEditorSheet.CARDS)
                },
            )
            Spacer(modifier = Modifier.width(6.dp))
            DockCircleButton(
                symbol = MiuixIcons.Symbol.GridView,
                description = stringResource(R.string.appearance_editor_sheet_page),
                iconSize = 23.dp,
                testTag = "appearance-editor-dock-page",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onSelectSheet(AppearanceEditorSheet.PAGE)
                },
            )
        }
    }
}

@Composable
private fun DockCircleButton(
    symbol: VariableSymbol,
    description: String,
    iconSize: Dp,
    testTag: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "dock-button-scale",
    )
    Box(modifier = Modifier.padding(6.dp)) {
        Box(
            modifier = Modifier
                .testTag(testTag)
                .size(54.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(CapsuleFill)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(symbol, defaultSize = iconSize),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = Color.White,
            )
        }
    }
}

/** Paint the backing color at draw time, then composite the preview or sheet content over it. */
@Stable
private data class EditorSurfaceBackdrop(
    private val colorProvider: () -> Color,
    private val content: LayerBackdrop? = null,
) : Backdrop {
    override val isCoordinatesDependent: Boolean get() = content != null
    override val offsetResidualX: Float get() = content?.offsetResidualX ?: 0f
    override val offsetResidualY: Float get() = content?.offsetResidualY ?: 0f

    override fun registerConsumer() {
        content?.registerConsumer()
    }

    override fun unregisterConsumer() {
        content?.unregisterConsumer()
    }

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float,
    ) {
        // Cover the filter's sampling area beyond the panel edges as well as its visible bounds.
        val pad = ((density as? BackdropEffectScope)?.padding ?: 0f) / downscaleFactor
        drawRect(colorProvider(), Offset(-pad, -pad), Size(size.width + 2 * pad, size.height + 2 * pad))
        content?.run { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
    }
}

@Composable
private fun EditorSheetCard(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val cardColor = resolveEditorSheetCardColor(scheme, MiuixTheme.isDynamicColor)
    Card(
        modifier = modifier,
        cornerRadius = 20.dp,
        insideMargin = insideMargin,
        colors = CardDefaults.defaultColors(
            color = cardColor,
            contentColor = scheme.onSurfaceContainer,
        ),
        content = content,
    )
}

@Composable
private fun ThemeSheetContent(
    settings: AppSettings,
    popupBackdrop: Backdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
) {
    val themeModeLabels = ThemeMode.entries.map { stringResource(it.labelResource()) }
    val paletteLabels = ThemePalette.entries.map { stringResource(it.labelResource()) }
    val accentLabels = ThemeAccent.entries.map { stringResource(it.labelResource()) }

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        GlassDropdownPreference(
            title = stringResource(R.string.appearance_theme_mode),
            items = themeModeLabels,
            selectedIndex = settings.themeMode.ordinal,
            backdrop = popupBackdrop,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                ThemeMode.entries.getOrNull(index)?.let { mode ->
                    onUpdateDraft { it.copy(themeMode = mode) }
                }
            },
        )
        SwitchPreference(
            title = stringResource(R.string.appearance_monet_colors),
            summary = stringResource(R.string.appearance_monet_colors_summary),
            checked = settings.useMonet,
            onCheckedChange = { enabled -> onUpdateDraft { it.copy(useMonet = enabled) } },
        )
        PreferenceExpansion(visible = settings.useMonet, blur = true) {
            Column {
                GlassDropdownPreference(
                    title = stringResource(R.string.appearance_color_style),
                    items = paletteLabels,
                    selectedIndex = settings.palette.ordinal,
                    backdrop = popupBackdrop,
                    renderInRootScaffold = false,
                    onSelectedIndexChange = { index ->
                        ThemePalette.entries.getOrNull(index)?.let { palette ->
                            onUpdateDraft { it.copy(palette = palette) }
                        }
                    },
                )
                GlassDropdownPreference(
                    title = stringResource(R.string.appearance_accent_color),
                    items = accentLabels,
                    selectedIndex = settings.accent.ordinal,
                    backdrop = popupBackdrop,
                    renderInRootScaffold = false,
                    onSelectedIndexChange = { index ->
                        ThemeAccent.entries.getOrNull(index)?.let { accent ->
                            onUpdateDraft { it.copy(accent = accent) }
                        }
                    },
                )
                SwitchPreference(
                    title = stringResource(R.string.appearance_pure_black),
                    summary = stringResource(R.string.appearance_pure_black_summary),
                    checked = settings.pureBlack,
                    onCheckedChange = { enabled -> onUpdateDraft { it.copy(pureBlack = enabled) } },
                )
            }
        }
    }
}

@Composable
private fun EffectsSheetContent(
    settings: AppSettings,
    popupBackdrop: Backdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
    onOpenScaleDialog: () -> Unit,
) {
    val blurSupported = isRuntimeShaderSupported() && isRenderEffectSupported()
    val navigationLabelOptions = NavigationLabels.entries.map { stringResource(it.labelResource()) }
    var densityPercent by remember {
        mutableFloatStateOf((normalizedInterfaceScale(settings.densityScale) * 100f).roundToInt().toFloat())
    }
    var isDraggingScale by remember { mutableStateOf(false) }
    LaunchedEffect(settings.densityScale) {
        if (!isDraggingScale) {
            densityPercent = (normalizedInterfaceScale(settings.densityScale) * 100f).roundToInt().toFloat()
        }
    }

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        SwitchPreference(
            title = stringResource(R.string.appearance_blur_effects),
            summary = stringResource(R.string.appearance_blur_effects_summary),
            checked = settings.blurEnabled && blurSupported,
            enabled = blurSupported,
            onCheckedChange = { enabled -> onUpdateDraft { it.copy(blurEnabled = enabled) } },
        )
        SwitchPreference(
            title = stringResource(R.string.appearance_predictive_back),
            summary = stringResource(R.string.appearance_predictive_back_summary),
            checked = settings.predictiveBack,
            onCheckedChange = { enabled -> onUpdateDraft { it.copy(predictiveBack = enabled) } },
        )
        ArrowPreference(
            title = stringResource(R.string.appearance_interface_scale),
            endActions = {
                WithoutTextMotion {
                    Text(
                        text = stringResource(R.string.appearance_scale_percent, densityPercent.roundToInt()),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
            },
            bottomAction = {
                Slider(
                    value = densityPercent.coerceIn(
                        MIN_INTERFACE_SCALE * 100f,
                        MAX_INTERFACE_SCALE * 100f,
                    ),
                    onValueChange = { raw ->
                        isDraggingScale = true
                        densityPercent = raw
                        val rounded = raw.roundToInt() / 100f
                        onUpdateDraft { current ->
                            if (current.densityScale == rounded) current else current.copy(densityScale = rounded)
                        }
                    },
                    onValueChangeFinished = {
                        isDraggingScale = false
                        val finalPercent = densityPercent.roundToInt()
                        densityPercent = finalPercent.toFloat()
                        onUpdateDraft { it.copy(densityScale = finalPercent / 100f) }
                    },
                    valueRange = (MIN_INTERFACE_SCALE * 100f)..(MAX_INTERFACE_SCALE * 100f),
                    showKeyPoints = true,
                    keyPoints = listOf(80f, 90f, 100f, 110f),
                    magnetThreshold = 0.01f,
                    hapticEffect = SliderDefaults.SliderHapticEffect.Step,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            onClick = onOpenScaleDialog,
        )
    }

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        GlassDropdownPreference(
            title = stringResource(R.string.appearance_bottom_bar_options),
            items = navigationLabelOptions,
            selectedIndex = settings.navigationLabels.ordinal,
            backdrop = popupBackdrop,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                NavigationLabels.entries.getOrNull(index)?.let { mode ->
                    onUpdateDraft { it.copy(navigationLabels = mode) }
                }
            },
        )
    }
}

@Composable
private fun CardElementsSheetContent(
    settings: AppSettings,
    hasRealProfiles: Boolean,
    useSampleProfiles: Boolean,
    onToggleSampleProfiles: (Boolean) -> Unit,
    popupBackdrop: Backdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
) {
    val phoneFormatStrategies = PhoneFormatStrategy.entries
    val haptic = LocalHapticFeedback.current

    EditorSheetCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetGroupCaption(stringResource(R.string.appearance_editor_card_body))
            if (hasRealProfiles) {
                val scheme = MiuixTheme.colorScheme
                Box(
                    modifier = Modifier
                        .testTag("appearance-editor-sample-toggle")
                        .squircleBackground(
                            color = if (useSampleProfiles) scheme.primary.copy(alpha = 0.16f) else scheme.secondaryContainer.copy(alpha = 0.6f),
                            cornerRadius = 9.dp,
                        )
                        .squircleBorder(
                            width = 1.dp,
                            color = if (useSampleProfiles) scheme.primary else scheme.outline.copy(alpha = 0.35f),
                            cornerRadius = 9.dp,
                        )
                        .toggleable(
                            value = useSampleProfiles,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Switch,
                            onValueChange = { next ->
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onToggleSampleProfiles(next)
                            },
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.appearance_editor_source_sample),
                        style = MiuixTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        color = if (useSampleProfiles) scheme.primary else scheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_icon),
                    checked = settings.showProfileIconOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileIconOnHome = on) } },
                )
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_name),
                    checked = settings.showProfileNameOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileNameOnHome = on) } },
                )
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_flag),
                    checked = settings.showProfileCountryFlagOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileCountryFlagOnHome = on) } },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FieldToggleChip(
                    label = stringResource(R.string.profile_display_provider),
                    checked = settings.showProfileProviderOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileProviderOnHome = on) } },
                )
                FieldToggleChip(
                    label = stringResource(R.string.profile_display_iccid),
                    checked = settings.showProfileIccidOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileIccidOnHome = on) } },
                )
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_switch),
                    checked = settings.showProfileSwitchOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileSwitchOnHome = on) } },
                )
            }
        }
    }

    EditorSheetCard(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
    ) {
        SheetGroupCaption(stringResource(R.string.appearance_editor_footer_details))
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FieldToggleChip(
                label = stringResource(R.string.profile_display_tags),
                checked = settings.showProfileTagsOnHome,
                modifier = Modifier.weight(1f),
                onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileTagsOnHome = on) } },
            )
            FieldToggleChip(
                label = stringResource(R.string.profile_display_reminders),
                checked = settings.showProfileRemindersOnHome,
                modifier = Modifier.weight(1f),
                onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileRemindersOnHome = on) } },
            )
            FieldToggleChip(
                label = stringResource(R.string.appearance_editor_chip_size),
                checked = settings.showProfileSizeOnHome,
                modifier = Modifier.weight(1f),
                onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileSizeOnHome = on) } },
            )
        }
    }

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        GlassDropdownPreference(
            title = stringResource(R.string.profile_display_phone_format),
            items = phoneFormatStrategies.map { stringResource(it.labelResource()) },
            selectedIndex = phoneFormatStrategies.indexOf(settings.phoneFormatStrategy),
            backdrop = popupBackdrop,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                phoneFormatStrategies.getOrNull(index)?.let { strategy ->
                    onUpdateDraft { it.copy(phoneFormatStrategy = strategy) }
                }
            },
        )
    }
}

@Composable
private fun PageOrderSheetContent(
    settings: AppSettings,
    isWideWindow: Boolean,
    popupBackdrop: Backdrop?,
    onUpdateDraft: ((AppSettings) -> AppSettings) -> Unit,
) {
    val profileLayouts = ProfileLayout.entries
    val profileSorts = ProfileSort.entries

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 8.dp)) {
            SheetGroupCaption(stringResource(R.string.appearance_editor_homepage_top))
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_reader),
                    checked = settings.showReaderSelectorOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showReaderSelectorOnHome = on) } },
                )
                FieldToggleChip(
                    label = "EID",
                    checked = settings.showEidOnHome,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showEidOnHome = on) } },
                )
                FieldToggleChip(
                    label = stringResource(R.string.appearance_editor_chip_search),
                    checked = settings.showProfileSearch,
                    modifier = Modifier.weight(1f),
                    onCheckedChange = { on -> onUpdateDraft { it.copy(showProfileSearch = on) } },
                )
            }
        }
        SwitchPreference(
            title = stringResource(R.string.profile_display_storage_bar),
            checked = settings.showStorageBarOnHome,
            enabled = settings.showEidOnHome,
            onCheckedChange = { on -> onUpdateDraft { it.copy(showStorageBarOnHome = on) } },
        )
    }

    EditorSheetCard(modifier = Modifier.fillMaxWidth()) {
        GlassDropdownPreference(
            title = stringResource(R.string.profile_display_layout),
            modifier = Modifier.animateContentSize(ExpansionHeightSpring),
            summary = if (settings.profileLayout == ProfileLayout.WATERFALL && !isWideWindow) {
                stringResource(R.string.onboarding_waterfall_hint)
            } else {
                null
            },
            items = profileLayouts.map { stringResource(it.labelResource()) },
            selectedIndex = profileLayouts.indexOf(settings.profileLayout),
            backdrop = popupBackdrop,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                profileLayouts.getOrNull(index)?.let { layout ->
                    onUpdateDraft { it.copy(profileLayout = layout) }
                }
            },
        )
        GlassDropdownPreference(
            title = stringResource(R.string.profile_display_sort),
            items = profileSorts.map { stringResource(it.labelResource()) },
            selectedIndex = profileSorts.indexOf(settings.profileSort),
            backdrop = popupBackdrop,
            renderInRootScaffold = false,
            onSelectedIndexChange = { index ->
                profileSorts.getOrNull(index)?.let { sort ->
                    onUpdateDraft { it.copy(profileSort = sort) }
                }
            },
        )
        SwitchPreference(
            title = stringResource(R.string.profile_display_ascending),
            checked = settings.sortAscending,
            onCheckedChange = { ascending -> onUpdateDraft { it.copy(sortAscending = ascending) } },
        )
    }
}

@Composable
private fun SheetGroupCaption(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FieldToggleChip(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 600f),
        label = "chip-press-scale",
    )
    val scheme = MiuixTheme.colorScheme
    val selection by animateFloatAsState(if (checked) 1f else 0f, tween(160), label = "Field selection")
    val backgroundColor = lerp(scheme.secondaryContainer.copy(alpha = 0.55f), scheme.primary.copy(alpha = 0.14f), selection)
    val borderColor = lerp(scheme.outline.copy(alpha = 0.35f), scheme.primary, selection)
    val contentColor = lerp(scheme.onSurfaceVariantSummary, scheme.primary, selection)

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .squircleBackground(color = backgroundColor, cornerRadius = 12.dp)
            .squircleBorder(width = 1.dp, color = borderColor, cornerRadius = 12.dp)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onValueChange = { next ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onCheckedChange(next)
                },
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(scheme.primary.copy(alpha = selection))
                .squircleBorder(
                    width = 1.2.dp,
                    color = scheme.onSurfaceVariantSummary.copy(alpha = 0.35f * (1f - selection)),
                    cornerRadius = 8.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok, weight = SymbolWeights.Demibold, defaultSize = 11.dp),
                contentDescription = null,
                modifier = Modifier.size(11.dp).graphicsLayer { alpha = selection },
                tint = scheme.onPrimary,
            )
        }
    }
}

@Composable
private fun AppearanceScaleDialog(
    show: Boolean,
    currentScale: Float,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onSave: (Float) -> Unit,
) {
    val densityTextState = rememberTextFieldState()
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(show) {
        if (show) {
            val initialPercent = (normalizedInterfaceScale(currentScale) * 100f).roundToInt()
            densityTextState.setTextAndPlaceCursorAtEnd(initialPercent.toString())
        }
    }
    HyperDialog(
        show = show,
        title = stringResource(R.string.appearance_interface_scale),
        summary = stringResource(R.string.appearance_interface_scale_summary),
        backdrop = backdrop,
        renderInRootScaffold = false,
        onDismissRequest = onDismiss,
    ) {
        val focusRequester = rememberHyperDialogFocusRequester(show)
        var submitted by remember { mutableStateOf(false) }
        var wasOpen by remember { mutableStateOf(show) }
        if (show && !wasOpen) submitted = false
        wasOpen = show
        val percent = densityTextState.text.toString().toIntOrNull()
        val valid = percent != null && percent in 80..110
        val commit: (Boolean) -> Unit = { performHaptic ->
            if (show && valid && !submitted) {
                submitted = true
                if (performHaptic) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onSave(requireNotNull(percent) / 100f)
            }
        }
        GlassTextField(
            state = densityTextState,
            inputTransformation = EditorDigitsOnlyTransformation.maxLength(3),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            onKeyboardAction = { commit(true) },
            trailingIcon = {
                Text(
                    text = "%",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        MutationVisibility(!valid) { FieldError(stringResource(R.string.scale_validation)) }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onCancel = onDismiss,
            confirmText = stringResource(R.string.common_save),
            confirmEnabled = valid,
            onConfirm = { commit(false) },
        )
    }
}

private val EditorDigitsOnlyTransformation = InputTransformation {
    if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
}
