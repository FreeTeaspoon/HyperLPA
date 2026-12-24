package app.hyperlpa.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import app.hyperlpa.HyperLpaApplication
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ThemeAccent
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.ui.AppearanceEditorSheet
import app.hyperlpa.ui.AppearanceEditorState
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaApp
import app.hyperlpa.ui.HyperLpaViewModel
import app.hyperlpa.ui.navigation.AppTab
import app.hyperlpa.ui.theme.HyperLpaTheme
import app.hyperlpa.ui.theme.PaletteCrossfadeHost
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

class AppearanceEditorOverlayTest {
    @get:Rule val compose = createComposeRule()

    private val store = ViewModelStore()
    private lateinit var application: HyperLpaApplication
    private lateinit var originalSettings: AppSettings

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        originalSettings = runBlocking { application.settingsStore.settings.first() }
    }

    @After
    fun tearDown() {
        compose.runOnUiThread { store.clear() }
        runBlocking { application.settingsStore.replaceSettings(originalSettings) }
    }

    @Test
    fun liveEditorSheetsToggleAndCancelRollsBackCleanly() = runEditorScenario(blurEnabled = true)

    @Test
    fun liveEditorWorksWithBlurDisabledAndApplyPersistsAtomically() = runApplyScenario(blurEnabled = false)

    @Test
    fun sheetBlursPreviewStripesWithoutPickingUpDarkSurround() {
        val settings = AppSettings(themeMode = ThemeMode.LIGHT, useMonet = false, blurEnabled = true)
        compose.setContent {
            HyperLpaTheme(settings = settings) {
                val motion = remember { AppearanceEditorMotionState() }
                val preview = rememberLayerBackdrop()
                Box(Modifier.widthIn(max = 420.dp).fillMaxSize().testTag("stripe-fixture")) {
                    Box(
                        Modifier.fillMaxSize()
                            .appearanceEditorSurround(active = true, previewBackdrop = preview)
                            .appearanceEditorViewport(true, motion, systemCornerRadius = 20.dp)
                            .drawBehind {
                                val stripe = 6.dp.toPx()
                                for (i in 0..(size.width / stripe).toInt()) {
                                    drawLine(
                                        if (i % 2 == 0) Color.Red else Color.Blue,
                                        Offset((i + 0.5f) * stripe, 0f),
                                        Offset((i + 0.5f) * stripe, size.height),
                                        strokeWidth = stripe,
                                    )
                                }
                            },
                    )
                    AppearanceEditorOverlay(
                        editorState = AppearanceEditorState(visible = true, initialSheet = AppearanceEditorSheet.THEME),
                        settings = settings,
                        hasRealProfiles = false,
                        motion = motion,
                        editorBackdrop = preview,
                        onUpdateDraft = {},
                        onSelectPreviewTab = {},
                        onToggleSampleProfiles = {},
                        onConsumeInitialSheet = {},
                        onCancel = {},
                        onApply = {},
                        onExitFinished = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val fixture = compose.onNodeWithTag("stripe-fixture")
        val title = compose.onNodeWithText("Theme & color").fetchSemanticsNode().boundsInRoot
        val y = (title.center.y - fixture.fetchSemanticsNode().boundsInRoot.top).toInt()
        val pixels = fixture.captureToImage().toPixelMap()
        // The clear part of the header should mix both stripes, even at a stripe's center.
        for (percent in 73..77) {
            val glass = pixels[pixels.width * percent / 100, y]
            assertTrue(
                "Expected frosted purple over red and blue stripes, got $glass",
                glass.red > glass.green + 0.08f && glass.blue > glass.green + 0.08f,
            )
        }
        val margin = pixels[pixels.width * 96 / 100, y]
        assertTrue("Expected light sheet outside preview, got $margin", margin.luminance() > 0.55f)
    }

    private fun mountApp(initial: AppSettings): HyperLpaViewModel {
        runBlocking { application.settingsStore.replaceSettings(initial) }
        lateinit var viewModel: HyperLpaViewModel
        compose.runOnUiThread {
            viewModel = ViewModelProvider(
                store,
                HyperLpaViewModel.Factory(
                    application = application,
                    settingsStore = application.settingsStore,
                    metadataStore = application.metadataStore,
                    repository = application.lpaRepository,
                    cloudService = application.cloudService,
                    notificationHistoryStore = application.notificationHistoryStore,
                    supportReportBuilder = application.supportReportBuilder,
                    provisioningCoordinator = application.provisioningCoordinator,
                    initialSettings = initial,
                ),
            )[HyperLpaViewModel::class.java]
            viewModel.resolveStartRoute(initial)
        }
        val snackbar = SnackbarHostState()
        compose.setContent {
            val uiState = viewModel.state.collectAsStateWithLifecycle().value
            val editor = viewModel.appearanceEditor.collectAsStateWithLifecycle().value
            HyperLpaTheme(
                settings = uiState.settings,
                forceDarkSystemBars = editor.visible && !editor.exiting,
            ) {
                HyperLpaApp(
                    state = uiState,
                    backStack = viewModel.navigationBackStack,
                    viewModel = viewModel,
                    snackbarHostState = snackbar,
                    notificationPermissionGranted = true,
                    onRequestNotificationPermission = {},
                    onOpenNotificationSettings = {},
                    onTestProfileReminder = {},
                    bluetoothReaderState = BluetoothReaderUiState(false, false, false, false),
                    onResolveReaderAccess = {},
                    onRequestBluetoothPermission = {},
                    onOpenBluetoothSettings = {},
                )
            }
        }
        compose.waitForIdle()
        return viewModel
    }

    private fun runEditorScenario(blurEnabled: Boolean) {
        val base = AppSettings(
            themeMode = ThemeMode.LIGHT,
            blurEnabled = blurEnabled,
            compatibilityWizardCompleted = true,
            showProfileCountryFlagOnHome = false,
            showProfileSearch = false,
            useMonet = false,
        )
        val viewModel = mountApp(base)

        compose.runOnIdle {
            viewModel.selectTab(AppTab.SETTINGS)
            viewModel.openAppearanceEditor()
        }
        compose.waitForIdle()

        // Opening from Settings must zoom out Settings in place rather than jumping to Profiles.
        assertEquals(AppTab.SETTINGS, viewModel.appearanceEditor.value.returnTab)
        assertEquals(AppTab.SETTINGS, viewModel.appearanceEditor.value.previewTab)

        // Top bar + 4 circular dock icons + zoomed matte surround.
        compose.onNodeWithTag("appearance-editor-overlay").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-cancel").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-apply").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-preview-profiles").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-preview-settings").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-dock-theme").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-dock-effects").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-dock-cards").assertIsDisplayed()
        compose.onNodeWithTag("appearance-editor-dock-page").assertIsDisplayed()

        // Verify dark matte surround pixel at corner outside the 0.75x squircle viewport.
        val rootPixels = compose.onRoot().captureToImage().toPixelMap()
        val surroundPixel = rootPixels[8, rootPixels.height / 2]
        assertTrue(
            "Expected matte #1A1A1A surround beside zoomed viewport, got $surroundPixel",
            surroundPixel.red < 0.2f && surroundPixel.green < 0.2f && surroundPixel.blue < 0.2f,
        )

        // Verify Cancel and Apply pills stay bright over the matte surround.
        val cancelPixels = compose.onNodeWithTag("appearance-editor-cancel").captureToImage().toPixelMap()
        val cancelEdge = cancelPixels[8, cancelPixels.height / 2]
        assertTrue(
            "Expected bright frosted Cancel pill over #1A1A1A, got $cancelEdge",
            cancelEdge.luminance() > 0.08f && cancelEdge.red > 0.28f,
        )
        val applyPixels = compose.onNodeWithTag("appearance-editor-apply").captureToImage().toPixelMap()
        val applyEdge = applyPixels[8, applyPixels.height / 2]
        assertTrue(
            "Expected vibrant Apply pill over #1A1A1A, got $applyEdge",
            applyEdge.blue > 0.45f || applyEdge.luminance() > 0.12f,
        )

        // 1. Card elements sheet: opening Cards glides preview to Profiles and exposes all 9 chips.
        compose.onNodeWithTag("appearance-editor-dock-cards").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.PROFILES, viewModel.appearanceEditor.value.previewTab)
        compose.onNodeWithText("Card elements").assertIsDisplayed()
        listOf("Icon", "Name", "Flag", "Provider", "ICCID", "Switch", "Tags", "Reminders", "Size").forEach { label ->
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        compose.onNodeWithText("Number format").assertIsDisplayed()
        compose.onNodeWithText("Flag").performClick()
        compose.onNodeWithText("Reminders").performClick()
        compose.onNodeWithText("Provider").performClick()
        compose.waitForIdle()
        assertTrue(viewModel.state.value.settings.showProfileCountryFlagOnHome)
        assertTrue(viewModel.state.value.settings.showProfileRemindersOnHome)
        assertTrue(viewModel.state.value.settings.showProfileProviderOnHome)
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()

        // 2. Page & order sheet: verify header chips + layout + sort + ascending.
        compose.onNodeWithTag("appearance-editor-dock-page").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Page & order").assertIsDisplayed()
        compose.onNodeWithText("Reader").assertIsDisplayed()
        compose.onNode(isToggleable() and hasText("EID")).assertIsDisplayed()
        compose.onNodeWithText("Search").assertIsDisplayed()
        compose.onNodeWithText("Profile layout").assertIsDisplayed()
        compose.onNodeWithText("Sort profiles by").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ascending order").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Storage bar").performScrollTo().performClick()
        compose.onNode(isToggleable() and hasText("EID")).performScrollTo().performClick()
        compose.onNodeWithText("Search").performClick()
        compose.waitForIdle()
        assertFalse(viewModel.state.value.settings.showEidOnHome)
        assertFalse(viewModel.state.value.settings.showStorageBarOnHome)
        assertTrue(viewModel.state.value.settings.showProfileSearch)
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()

        // 3. Theme & color sheet: verify Theme Mode dropdown stays bright (not black) and Monet expands.
        compose.onNodeWithTag("appearance-editor-dock-theme").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Theme & color").assertIsDisplayed()
        compose.onNodeWithText("Theme Mode").performClick()
        compose.waitForIdle()
        val darkOption = compose.onNodeWithText("Dark")
        darkOption.assertIsDisplayed()
        val popupPixels = darkOption.captureToImage().toPixelMap()
        val popupEdge = popupPixels[2, 2]
        assertTrue(
            "Expected light-mode dropdown popup over sheet to stay bright (not black), got $popupEdge",
            popupEdge.luminance() > 0.45f,
        )
        darkOption.performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Monet Colors").performClick()
        compose.waitForIdle()
        assertTrue(viewModel.state.value.settings.useMonet)
        compose.onNodeWithText("Color Style").assertIsDisplayed()
        compose.onNodeWithText("Accent Color").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()

        // 4. Effects & chrome sheet: verify Blur, Predictive Back, Interface Scale, Bottom Bar.
        compose.onNodeWithTag("appearance-editor-dock-effects").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Effects & chrome").assertIsDisplayed()
        compose.onNodeWithText("Blur Effects").assertIsDisplayed()
        compose.onNodeWithText("Predictive Back Gesture").assertIsDisplayed()
        compose.onNodeWithText("Interface Scale").assertIsDisplayed()
        compose.onNodeWithText("Bottom Bar Options").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription("Close")).fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()

        // Cancel must discard every draft edit and zoom back to normal.
        exitWithDarkSurround(viewModel, "appearance-editor-cancel")
        compose.waitUntil(timeoutMillis = 15_000) { !viewModel.appearanceEditor.value.visible }
        compose.waitForIdle()

        val afterCancel = runBlocking { application.settingsStore.settings.first() }
        assertFalse(afterCancel.showProfileCountryFlagOnHome)
        assertFalse(afterCancel.showProfileSearch)
        assertTrue(afterCancel.showStorageBarOnHome)
        assertFalse(afterCancel.useMonet)
        assertFalse(viewModel.state.value.settings.showProfileCountryFlagOnHome)
    }

    private fun exitWithDarkSurround(viewModel: HyperLpaViewModel, buttonTag: String) {
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithTag(buttonTag).performClick()
            // Apply saves asynchronously before the zoom starts.
            compose.waitUntil(timeoutMillis = 10_000) { viewModel.appearanceEditor.value.exiting }
            repeat(3) { frame ->
                compose.mainClock.advanceTimeBy(80)
                val pixels = compose.onRoot().captureToImage().toPixelMap()
                val edge = pixels[2, pixels.height / 2]
                assertTrue(
                    "Expected dark surround during $buttonTag at ${(frame + 1) * 80} ms, got $edge",
                    edge.red < 0.2f && edge.green < 0.2f && edge.blue < 0.2f,
                )
            }
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun runApplyScenario(blurEnabled: Boolean) {
        val base = AppSettings(
            themeMode = ThemeMode.LIGHT,
            blurEnabled = blurEnabled,
            compatibilityWizardCompleted = true,
            showProfileCountryFlagOnHome = false,
            showProfileIccidOnHome = true,
            showProfileSearch = false,
            sortAscending = true,
        )
        val viewModel = mountApp(base)

        // Opening from the Profiles top-bar button zooms Profiles out directly.
        compose.onNodeWithTag("profiles-appearance-editor-button").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.PROFILES, viewModel.appearanceEditor.value.returnTab)
        assertEquals(AppTab.PROFILES, viewModel.appearanceEditor.value.previewTab)

        // Top pill switches smoothly to Settings preview and back when opening Cards.
        compose.onNodeWithTag("appearance-editor-preview-settings").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.SETTINGS, viewModel.appearanceEditor.value.previewTab)

        compose.onNodeWithTag("appearance-editor-dock-cards").performClick()
        compose.waitForIdle()
        assertEquals(AppTab.PROFILES, viewModel.appearanceEditor.value.previewTab)
        compose.onNodeWithText("Card elements").assertIsDisplayed()

        compose.onNodeWithText("Flag").performClick()
        compose.onNodeWithText("ICCID").performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("appearance-editor-dock-page").performClick()
        compose.waitForIdle()
        val search = compose.onNodeWithText("Search")
        val storage = compose.onNodeWithText("Storage bar")
        val gap = storage.getUnclippedBoundsInRoot().top - search.getUnclippedBoundsInRoot().bottom
        assertTrue("Storage press feedback must clear the chips (gap = $gap)", gap >= 7.5.dp)
        search.performClick()
        storage.performClick()
        compose.onNodeWithText("Ascending order").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasContentDescription("Close")).fetchSemanticsNodes().isEmpty()
        }
        compose.waitForIdle()

        exitWithDarkSurround(viewModel, "appearance-editor-apply")
        compose.waitUntil(timeoutMillis = 15_000) { !viewModel.appearanceEditor.value.visible }
        compose.waitForIdle()

        val persisted = runBlocking { application.settingsStore.settings.first() }
        assertTrue(persisted.showProfileCountryFlagOnHome)
        assertFalse(persisted.showProfileIccidOnHome)
        assertTrue(persisted.showProfileSearch)
        assertFalse(persisted.showStorageBarOnHome)
        assertFalse(persisted.sortAscending)
        assertEquals(blurEnabled, persisted.blurEnabled)
    }

    @Test
    fun monetToggleCrossfadesPreviewWithoutPerFrameRecompositionStorm() {
        val settingsState = mutableStateOf(
            AppSettings(
                themeMode = ThemeMode.LIGHT,
                useMonet = false,
                accent = ThemeAccent.GREEN,
            ),
        )
        var previewRecompositions = 0
        var lastSettledPrimary = Color.Unspecified
        compose.setContent {
            HyperLpaTheme(settings = settingsState.value) {
                PaletteCrossfadeHost(active = true) {
                    previewRecompositions++
                    val primary = MiuixTheme.colorScheme.primary
                    lastSettledPrimary = MiuixTheme.settledColorScheme.primary
                    Box(Modifier.fillMaxSize().background(primary).testTag("crossfade-preview"))
                }
            }
        }
        compose.waitForIdle()
        val initialPrimary = lastSettledPrimary
        val baselineRecompositions = previewRecompositions

        // Toggle Monet on and let the 180ms GPU crossfade complete.
        compose.runOnIdle {
            settingsState.value = settingsState.value.copy(useMonet = true)
        }
        compose.waitForIdle()
        val recompositionsForMonetOn = previewRecompositions - baselineRecompositions
        assertTrue(
            "Expected Monet primary to differ from standard primary",
            lastSettledPrimary != initialPrimary,
        )
        assertTrue(
            "Expected single-commit GPU crossfade (<= 3 recompositions), got $recompositionsForMonetOn",
            recompositionsForMonetOn <= 3,
        )

        // Toggle Monet back off and confirm clean return without recomposition storm.
        val afterOnRecompositions = previewRecompositions
        compose.runOnIdle {
            settingsState.value = settingsState.value.copy(useMonet = false)
        }
        compose.waitForIdle()
        val recompositionsForMonetOff = previewRecompositions - afterOnRecompositions
        assertEquals(initialPrimary, lastSettledPrimary)
        assertTrue(
            "Expected single-commit GPU crossfade on revert (<= 3 recompositions), got $recompositionsForMonetOff",
            recompositionsForMonetOff <= 3,
        )
    }
}
