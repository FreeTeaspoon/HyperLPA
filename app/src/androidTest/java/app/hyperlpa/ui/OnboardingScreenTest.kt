package app.hyperlpa.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.components.ProfileArtworkState
import app.hyperlpa.ui.screens.OnboardingScreen
import app.hyperlpa.ui.screens.ProfileCard
import app.hyperlpa.ui.screens.WelcomeGlowHero
import app.hyperlpa.ui.theme.HyperLpaTheme
import com.haooz.nexioui.interaction.InteractiveHighlight
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.Scaffold

class OnboardingScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun visibleScrollers() = compose.onAllNodes(hasScrollAction()).let { nodes ->
        nodes.fetchSemanticsNodes().indices.map { nodes[it] }.filter { it.isDisplayed() }
    }

    private fun isUnobstructed(text: String): Boolean {
        if (compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty()) return false
        val node = compose.onNodeWithText(text)
        if (!node.isDisplayed()) return false
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val bottomLimit = compose.onAllNodes(hasTestTag("onboarding-next")).fetchSemanticsNodes()
            .firstOrNull()?.boundsInRoot?.top ?: Float.MAX_VALUE
        val topLimit = maxOf(
            compose.onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes()
                .firstOrNull()?.boundsInRoot?.bottom ?: 0f,
            compose.onAllNodes(hasTestTag("onboarding-profile-preview")).fetchSemanticsNodes()
                .firstOrNull()?.boundsInRoot?.bottom ?: 0f,
        )
        return bounds.top >= topLimit && bounds.bottom <= bottomLimit
    }

    private fun showText(text: String) {
        val scrollTrace = mutableListOf<String>()
        for (up in listOf(true, false)) {
            repeat(10) {
                if (isUnobstructed(text)) return
                val scrollers = visibleScrollers()
                if (scrollers.isEmpty()) {
                    compose.onNodeWithText(text).assertIsDisplayed()
                    return
                }
                val scroller = scrollers.single()
                val scrollNode = scroller.fetchSemanticsNode()
                val axis = scrollNode.config[SemanticsProperties.VerticalScrollAxisRange]
                scrollTrace += "up=$up, bounds=${scrollNode.boundsInRoot}, offset=${axis.value()}, max=${axis.maxValue()}"
                scroller.performTouchInput {
                    if (up) swipeUp(durationMillis = 500) else swipeDown(durationMillis = 500)
                }
            }
        }
        throw AssertionError("Could not reveal '$text': $scrollTrace\n${compose.onRoot().printToString()}")
    }

    private fun openReader() {
        compose.onNodeWithTag("onboarding-start").performClick()
        compose.onNodeWithText("Follow system").assertIsSelected()
        compose.onNodeWithTag("onboarding-next").performClick()
    }

    @Test fun welcomeExpansionAndSetupBlurTransitionsStayInteractiveOnlyAtRestInLtrAndRtl() {
        val direction = mutableStateOf(LayoutDirection.Ltr)
        val language = mutableStateOf(AppLanguageState(listOf(AppLanguageOption(Locale.ENGLISH, "English"))))
        val textMotionLabels = mutableSetOf<String>()
        var readerChecks = 0
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides direction.value,
                LocalPlainTextMotion provides { text, modifier, _, content ->
                    textMotionLabels += text
                    content(text, modifier)
                },
            ) {
                HyperLpaTheme(AppSettings(blurEnabled = true)) {
                    OnboardingScreen(
                        state = HyperLpaUiState(settings = AppSettings()),
                        language = language.value,
                        onSelectLanguage = { language.value = language.value.copy(selectedIndex = it) },
                        bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                        onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                        onCheckReader = { readerChecks++ }, onOpenPairedDevices = {}, onFinish = {},
                    )
                }
            }
        }
        for (layout in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            compose.runOnIdle { direction.value = layout }
            val welcome = compose.onNodeWithContentDescription("Welcome to HyperLPA")
            val back = compose.onNodeWithContentDescription("Back")
            val arrow = compose.onNodeWithTag("onboarding-start")
            val next = compose.onNodeWithTag("onboarding-next")
            welcome.assertIsDisplayed()
            back.assertDoesNotExist()
            compose.onNodeWithTag("onboarding-skip").assertDoesNotExist()
            arrow.performClick()
            compose.onNodeWithText("English").performClick().assertIsSelected()
            val action = next.fetchSemanticsNode().boundsInRoot
            compose.mainClock.autoAdvance = false
            next.performClick()
            compose.mainClock.advanceTimeBy(120)
            next.assertIsNotEnabled()
            next.performTouchInput { down(center); up() }
            compose.mainClock.advanceTimeBy(1200)
            compose.onAllNodes(hasText("Check this phone")).assertCountEquals(1)
            assertEquals(action, next.fetchSemanticsNode().boundsInRoot)
            assertEquals(0, readerChecks)
            compose.mainClock.autoAdvance = true
            back.performClick()
            compose.onNodeWithText("English").assertIsSelected()
            back.performClick()
            welcome.assertIsDisplayed()
            // Returning to Welcome must stay bright (no black intro replay).
            val bg = compose.onRoot().captureToImage().toPixelMap()
            val corner = bg[24, 24]
            assertTrue("Expected bright welcome backdrop on Back, got $corner", corner.red + corner.green + corner.blue > 1.5f)
        }
        compose.runOnIdle { assertFalse("Check this phone" in textMotionLabels) }
    }

    @Test fun welcomeShadowReturnsWhileBackTransitionStillFreezesTheGlow() {
        val alpha = mutableFloatStateOf(0f)
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    Box(Modifier.size(320.dp, 480.dp).testTag("glow")) {
                        WelcomeGlowHero(
                            accessibilityLabel = "Welcome",
                            playIntro = false,
                            animate = false,
                            active = true,
                            frozen = true,
                            buttonBottomPadding = 96.dp,
                            buttonAlpha = { alpha.floatValue },
                            buttonHighlight = InteractiveHighlight(rememberCoroutineScope()),
                        )
                    }
                }
            }
        }
        val glow = compose.onNodeWithTag("glow")
        val covered = glow.captureToImage().toPixelMap()
        compose.runOnIdle { alpha.floatValue = 1f }
        val revealed = glow.captureToImage().toPixelMap()
        // Sample just outside the 48 px radius, down and right of the button centre.
        val cx = covered.width / 2
        val cy = covered.height - 96 - 48
        var changed = 0
        for (x in cx + 36 until cx + 56) {
            for (y in cy + 36 until cy + 56) {
                val a = covered[x, y]
                val b = revealed[x, y]
                if (abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) > 0.02f) changed++
            }
        }
        assertTrue("Expected the shadow before the glow resumes, changed pixels=$changed", changed > 100)
        assertEquals(covered[24, 24], revealed[24, 24])
    }

    @Test fun pressedContinueDrawsBeyondItsRestingBoundsAndReturnsOnRelease() {
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                OnboardingScreen(
                    state = HyperLpaUiState(settings = AppSettings()),
                    bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                    onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                    onCheckReader = {}, onOpenPairedDevices = {}, onFinish = {},
                )
            }
        }
        compose.onNodeWithTag("onboarding-start").performClick()
        val button = compose.onNodeWithTag("onboarding-next")
        val rest = button.fetchSemanticsNode().boundsInRoot
        compose.mainClock.autoAdvance = false
        button.performTouchInput {
            down(center)
            moveBy(Offset(0f, -height * 3f), delayMillis = 100)
        }
        compose.mainClock.advanceTimeBy(320)
        val pixels = compose.onRoot().captureToImage().toPixelMap()
        val x = (rest.left + .30f * rest.width).toInt()
        val y = (rest.top - .08f * rest.height).toInt()
        val blue = pixels[x, y]
        assertTrue("The upper edge of the pulled button was clipped: $blue", blue.blue - blue.red > .35f)
        button.performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(rest, button.fetchSemanticsNode().boundsInRoot)
        val released = compose.onRoot().captureToImage().toPixelMap()[x, y]
        assertTrue(released.blue - released.red < .35f)
        compose.onNodeWithText("Language").assertIsDisplayed()
    }

    @Test fun headerTitlesAlignConsistentlyAcrossAllSetupPages() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                Box(Modifier.size(width = 400.dp, height = 840.dp)) {
                    HyperLpaTheme(AppSettings(blurEnabled = false)) {
                        OnboardingScreen(
                            state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                            bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                            onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                            onCheckReader = {}, onOpenPairedDevices = {}, onFinish = {},
                        )
                    }
                }
            }
        }
        compose.onNodeWithTag("onboarding-start").performClick()
        val languageTop = compose.onNodeWithText("Language").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("onboarding-next").performClick()
        val readerTop = compose.onNodeWithText("Connect your reader").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("onboarding-skip").performClick()
        val onlineTop = compose.onNodeWithText("Icons & size estimates").fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag("onboarding-next").performClick()
        val profilesTop = compose.onNodeWithText("Make Profiles yours").fetchSemanticsNode().boundsInRoot.top
        assertEquals("Reader title shifted vertically relative to Language", languageTop, readerTop, 2f)
        assertEquals("Online title shifted vertically relative to Language", languageTop, onlineTop, 2f)
        assertEquals("Profiles title shifted vertically relative to Language", languageTop, profilesTop, 2f)
    }

    @Test fun readerCheckKeepsPageMountedAndRevealsInlineStatusAtomically() {
        val gate = CompletableDeferred<Unit>()
        val uiState = mutableStateOf(HyperLpaUiState(settings = AppSettings(blurEnabled = false)))
        val simReader = ReaderInfo(
            id = "omapi:SIM1",
            name = "SIM1",
            kind = ReaderKind.OMAPI,
            detail = "OMAPI SIM1",
            available = true,
        )
        compose.setContent {
            HyperLpaTheme(uiState.value.settings) {
                OnboardingScreen(
                    state = uiState.value,
                    bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                    onPreferenceChange = { _, _ -> },
                    onLayoutChange = {},
                    onCheckReader = {
                        gate.await()
                        uiState.value = uiState.value.copy(
                            lpa = LpaRepositoryState(
                                initialized = true,
                                readers = listOf(simReader),
                                selectedReaderId = simReader.id,
                                euiccInfo = EuiccInfo(eid = "8904903200000000000000419284"),
                            ),
                        )
                    },
                    onOpenPairedDevices = {},
                    onFinish = {},
                )
            }
        }
        openReader()
        compose.onNodeWithText("Check this phone").assertIsDisplayed()
        // Pause auto-advance while the indefinite button spinner is mounted.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.mainClock.advanceTimeBy(100)
        // Page must stay mounted while checking (never wiped by full-screen LoadingState).
        compose.onNodeWithText("Connect your reader").assertIsDisplayed()
        compose.onNodeWithText("This phone").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-next").assertIsNotEnabled()
        gate.complete(Unit)
        compose.mainClock.advanceTimeBy(100)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("eSIM card found · SIM1").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun profilePreviewPinsNearTopWhenScrollingAndHeaderScrollsOff() {
        val settings = mutableStateOf(AppSettings(blurEnabled = true, showProfileSearch = true))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                Box(Modifier.size(width = 400.dp, height = 820.dp)) {
                    HyperLpaTheme(settings.value) {
                        OnboardingScreen(
                            state = HyperLpaUiState(settings = settings.value),
                            bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                            onPreferenceChange = { pref, value ->
                                if (pref == OnboardingPreference.EID) {
                                    settings.value = settings.value.copy(showEidOnHome = value)
                                }
                            },
                            onLayoutChange = {},
                            onCheckReader = {},
                            onOpenPairedDevices = {},
                            onFinish = {},
                        )
                    }
                }
            }
        }
        openReader()
        compose.onNodeWithTag("onboarding-skip").performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithText("More options").assertDoesNotExist()
        val backBottom = compose.onNodeWithContentDescription("Back").fetchSemanticsNode().boundsInRoot.bottom
        val previewBefore = compose.onNodeWithTag("onboarding-profile-preview").fetchSemanticsNode().boundsInRoot
        showText("EID")
        val previewAfter = compose.onNodeWithTag("onboarding-profile-preview").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected preview to slide up to pinned position: before=$previewBefore after=$previewAfter",
            previewAfter.top < previewBefore.top - 20f,
        )
        assertTrue(
            "Expected pinned preview to stay below the Back button: backBottom=$backBottom after=$previewAfter",
            previewAfter.top >= backBottom - 2f,
        )
        compose.onNodeWithTag("onboarding-profile-preview").assertIsDisplayed()
        compose.onNodeWithText("EID").performClick()
        compose.runOnIdle { assertFalse(settings.value.showEidOnHome) }
    }

    @Test fun nonScrollablePagesStayFixedWhileOverflowPagesScrollAndReadyHasNoSubtitle() {
        val viewportHeight = mutableStateOf(820.dp)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f)) {
                Box(Modifier.size(width = 400.dp, height = viewportHeight.value)) {
                    HyperLpaTheme(AppSettings(blurEnabled = false)) {
                        OnboardingScreen(
                            state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                            bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                            onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                            onCheckReader = {}, onOpenPairedDevices = {}, onFinish = {},
                        )
                    }
                }
            }
        }
        assertEquals(0, visibleScrollers().size)
        val welcomeTop = compose.onNodeWithContentDescription("Welcome to HyperLPA").fetchSemanticsNode().boundsInRoot.top
        compose.onRoot().performTouchInput {
            down(Offset(width * .5f, height * .35f))
            moveBy(Offset(0f, 80f), delayMillis = 500)
        }
        assertEquals(welcomeTop, compose.onNodeWithContentDescription("Welcome to HyperLPA").fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.onRoot().performTouchInput { up() }
        openReader()
        // Reader content fits cleanly at 820 dp, so no scroll action should be enabled.
        assertEquals(0, visibleScrollers().size)
        val primary = compose.onNodeWithTag("onboarding-next").fetchSemanticsNode().boundsInRoot
        val skip = compose.onNodeWithTag("onboarding-skip").fetchSemanticsNode().boundsInRoot
        assertTrue(skip.bottom < primary.top)
        compose.onNodeWithTag("onboarding-skip").performClick()
        // Online content (including the inline privacy note) fits at 820 dp without scrolling.
        compose.onNodeWithText("What connects to the internet?").assertIsDisplayed()
        compose.onNodeWithText("Measured sizes and custom icons remain available with these options off.").assertIsDisplayed()
        assertEquals(0, visibleScrollers().size)
        compose.runOnIdle { viewportHeight.value = 420.dp }
        assertEquals(1, visibleScrollers().size)
        showText("Measured sizes and custom icons remain available with these options off.")
        compose.runOnIdle { viewportHeight.value = 700.dp }
        compose.onNodeWithTag("onboarding-next").performClick()
        showText("Profile name")
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithContentDescription("You are ready").assertIsDisplayed()
        compose.onNodeWithText("Connect a reader anytime.").assertDoesNotExist()
        compose.onNodeWithText("Your reader is ready.").assertDoesNotExist()
        assertEquals(0, visibleScrollers().size)
    }

    @Test fun skipReaderChooseOnlineExtrasAndAppearanceThenFinish() {
        val settings = mutableStateOf(AppSettings(blurEnabled = false))
        var readerChecks = 0
        var finished = false
        compose.setContent {
            HyperLpaTheme(settings.value) {
                // In the app the root scaffold hosts the profile layout dropdown.
                Scaffold { _ ->
                    OnboardingScreen(
                        state = HyperLpaUiState(settings = settings.value),
                        bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                        onPreferenceChange = { preference, value ->
                            settings.value = when (preference) {
                                OnboardingPreference.OPERATOR_ICONS -> settings.value.copy(loadOperatorIcons = value)
                                OnboardingPreference.SIZE_ESTIMATES -> settings.value.copy(estimateProfileSize = value)
                                OnboardingPreference.PROFILE_ICONS -> settings.value.copy(showProfileIconOnHome = value)
                                else -> settings.value
                            }
                        },
                        onLayoutChange = { settings.value = settings.value.copy(profileLayout = it) },
                        onCheckReader = { readerChecks++ },
                        onOpenPairedDevices = {},
                        onFinish = { finished = true },
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Welcome to HyperLPA").assertIsDisplayed()
        openReader()
        compose.onNodeWithTag("onboarding-skip").performClick()
        compose.onNodeWithText("Download operator icons").performClick()
        compose.onNodeWithText("Estimate profile sizes").performClick()
        compose.runOnIdle {
            assertTrue(settings.value.loadOperatorIcons)
            assertTrue(settings.value.estimateProfileSize)
            assertEquals(0, readerChecks)
        }
        compose.onNodeWithTag("onboarding-next").performClick()
        showText("Profile icon")
        compose.onNodeWithText("Profile icon").performClick()
        showText("Profile layout")
        compose.onNodeWithText("Profile layout").performClick()
        compose.onNodeWithText("Waterfall").performClick()
        compose.runOnIdle {
            assertFalse(settings.value.showProfileIconOnHome)
            assertEquals(ProfileLayout.WATERFALL, settings.value.profileLayout)
        }
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.onNodeWithContentDescription("You are ready").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.runOnIdle { assertTrue(finished) }
    }

    @Test fun stepAndReaderChoiceSurviveStateRestoration() {
        val restoration = StateRestorationTester(compose)
        var checkedReader: OnboardingReader? = null
        restoration.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                OnboardingScreen(
                    state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                    bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                    onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                    onCheckReader = { checkedReader = it }, onOpenPairedDevices = {}, onFinish = {},
                )
            }
        }
        openReader()
        compose.onNodeWithText("USB reader").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Connect your reader").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.runOnIdle { assertEquals(OnboardingReader.USB, checkedReader) }
    }

    @Test fun twoRowProfileCardShrinksSmoothlyWithoutHardCutWhenHidingIcon() {
        val showIcon = mutableStateOf(true)
        val profile = ProfileInfo(
            iccid = "8900000000000001042",
            state = ProfileState.ENABLED,
            name = "Everyday plan",
            nickname = "",
            providerName = "Example Mobile",
            isdPAid = "",
            profileClass = ProfileClass.OPERATIONAL,
            tags = setOf("Personal"),
        )
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                ProfileCard(
                    profile = profile,
                    artwork = ProfileArtworkState(null, ready = true),
                    state = HyperLpaUiState(
                        settings = AppSettings(
                            blurEnabled = false,
                            showProfileIconOnHome = showIcon.value,
                            showProfileNameOnHome = true,
                            showProfileTagsOnHome = true,
                            showProfileIccidOnHome = false,
                            showProfileProviderOnHome = false,
                            showProfileSizeOnHome = false,
                            showProfileRemindersOnHome = false,
                            showProfileSwitchOnHome = true,
                        ),
                    ),
                    switchEnabled = true,
                    onOpen = {},
                    onEnableChange = {},
                    onLongPress = {},
                    preview = true,
                    modifier = Modifier.testTag("two-row-card"),
                )
            }
        }
        val card = compose.onNodeWithTag("two-row-card")
        val initialHeight = card.fetchSemanticsNode().boundsInRoot.height
        compose.mainClock.autoAdvance = false
        showIcon.value = false
        compose.mainClock.advanceTimeBy(120)
        val midHeight = card.fetchSemanticsNode().boundsInRoot.height
        compose.mainClock.advanceTimeBy(180)
        val nearEndHeight = card.fetchSemanticsNode().boundsInRoot.height
        compose.mainClock.advanceTimeBy(400)
        val settledHeight = card.fetchSemanticsNode().boundsInRoot.height
        compose.mainClock.autoAdvance = true
        assertTrue("Expected card height to shrink when hiding icon: initial=$initialHeight settled=$settledHeight", settledHeight < initialHeight - 1f)
        assertTrue("Expected smooth shrink during animation rather than holding icon height: initial=$initialHeight mid=$midHeight", midHeight < initialHeight - 1f)
        assertTrue("Expected no hard cut at the end of icon exit: nearEnd=$nearEndHeight settled=$settledHeight", abs(nearEndHeight - settledHeight) <= 2f)
    }

    @Test fun welcomeClickNeverFlashesBlankFrameAndLanguageGlobeDrawsImmediately() {
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                OnboardingScreen(
                    state = HyperLpaUiState(settings = AppSettings(blurEnabled = true)),
                    bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                    onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                    onCheckReader = {}, onOpenPairedDevices = {}, onFinish = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Welcome to HyperLPA").assertIsDisplayed()
        val beforeCorner = compose.onRoot().captureToImage().toPixelMap()[48, 48]
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("onboarding-start").performClick()
        compose.mainClock.advanceTimeByFrame()
        // Frame 0 right after clicking Next must still render the bright Welcome glow, never flashing black/blank.
        val handoffCorner = compose.onRoot().captureToImage().toPixelMap()[48, 48]
        assertTrue(
            "Expected Welcome backdrop to stay painted on Frame 0 of Next tap: before=$beforeCorner handoff=$handoffCorner",
            handoffCorner.red + handoffCorner.green + handoffCorner.blue > 1.5f,
        )
        // Advance just enough for Language to settle and verify the globe draws immediately without blank delay frames.
        compose.mainClock.advanceTimeBy(600)
        compose.mainClock.autoAdvance = true
        val globePixels = compose.onNodeWithTag("onboarding-language-globe").captureToImage().toPixelMap()
        val bg = globePixels[0, 0]
        var painted = 0
        for (y in 0 until globePixels.height) {
            for (x in 0 until globePixels.width) {
                val p = globePixels[x, y]
                if (abs(p.red - bg.red) + abs(p.green - bg.green) + abs(p.blue - bg.blue) > 0.15f) {
                    painted++
                }
            }
        }
        assertTrue("Expected Language globe icon to draw immediately on arrival: painted=$painted", painted > 100)
    }

    @Test fun reopenLaunchUptimeHoldsBlackVeilPastWindowZoomWithoutBlockingReturn() {
        val mounted = mutableStateOf(false)
        // Clamp elapsed launch time to 0 ms (simulating an instant warm reopen, immune to emulator
        // software-render wall time during setContent) so the full 600 ms zoom clearance is verified.
        val launchTime = SystemClock.uptimeMillis() + 10_000L
        compose.setContent {
            if (mounted.value) {
                HyperLpaTheme(AppSettings(blurEnabled = false)) {
                    OnboardingScreen(
                        state = HyperLpaUiState(settings = AppSettings(blurEnabled = false)),
                        bluetoothReaderState = BluetoothReaderUiState(false, true, false, false),
                        onPreferenceChange = { _, _ -> }, onLayoutChange = {},
                        onCheckReader = {}, onOpenPairedDevices = {}, onFinish = {},
                        launchUptimeMs = launchTime,
                    )
                }
            }
        }
        compose.mainClock.autoAdvance = false
        mounted.value = true
        // Frame 0 warmup runs without leaking any duplicate test tags into semantics.
        compose.mainClock.advanceTimeByFrame()
        compose.onAllNodes(hasTestTag("onboarding-next")).assertCountEquals(0)
        // Finish frame 2 so shaderWarmup clears and warmupHold starts its 600 ms zoom-clearance hold.
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        // At 350ms after a fast warm reopen, the black veil must still cover the window so the
        // ripple never starts before HyperOS finishes its app-open corner animation.
        compose.mainClock.advanceTimeBy(350, ignoreFrameDuration = true)
        val veiled = compose.onRoot().captureToImage().toPixelMap()[48, 48]
        assertTrue(
            "Expected pure black veil to hold past 350ms on fast reopen: pixel=$veiled",
            veiled.red + veiled.green + veiled.blue < 0.08f,
        )
        // Once autoAdvance resumes, Welcome settles bright and Next -> Back stays bright.
        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("Welcome to HyperLPA").assertIsDisplayed()
        val settled = compose.onRoot().captureToImage().toPixelMap()[48, 48]
        assertTrue("Expected bright Welcome after intro settles: pixel=$settled", settled.red + settled.green + settled.blue > 1.5f)
        compose.onNodeWithTag("onboarding-start").performClick()
        compose.onNodeWithText("Language").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Welcome to HyperLPA").assertIsDisplayed()
        val returned = compose.onRoot().captureToImage().toPixelMap()[48, 48]
        assertTrue("Expected no black veil when returning from Language: pixel=$returned", returned.red + returned.green + returned.blue > 1.5f)
    }
}
