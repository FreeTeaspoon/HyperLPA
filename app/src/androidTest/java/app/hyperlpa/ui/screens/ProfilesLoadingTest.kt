package app.hyperlpa.ui.screens

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.LocalMiuixSnackbar
import app.hyperlpa.ui.components.PreferenceTextMotion
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBarState

class ProfilesLoadingTest {
    @get:Rule val compose = createComposeRule()

    private val reader = ReaderInfo("reader", "Test reader", ReaderKind.OMAPI)
    private val profile = ProfileInfo(
        iccid = "profile", state = ProfileState.ENABLED, name = "Test profile", nickname = "",
        providerName = "Provider", isdPAid = "", profileClass = ProfileClass.OPERATIONAL,
    )
    private val info = EuiccInfo(eid = "89049032000000000000000000000000")
    private val loaded = HyperLpaUiState(
        settingsLoaded = true,
        settings = AppSettings(showProfileIconOnHome = false, showProfileSearch = true),
        profileEnrichmentReady = true,
        lpa = LpaRepositoryState(
            readers = listOf(reader), selectedReaderId = reader.id,
            profiles = listOf(profile), euiccInfo = info, initialized = true,
        ),
    )

    @Test
    fun storageBarSharesEidRowAndCanBeHiddenIndependently() {
        val state = mutableStateOf(loaded)
        show({ state.value })
        val row = compose.onNodeWithText("EID")
        val originalHeight = row.fetchSemanticsNode().boundsInRoot.height
        val free = compose.onNodeWithText("160 KiB free", useUnmergedTree = true)
        val bar = compose.onNodeWithContentDescription(
            "Estimated profile data, 224 KiB", useUnmergedTree = true,
        )
        val partial = compose.onNodeWithContentDescription(
            "Estimated profile data, 160 KiB", useUnmergedTree = true,
        )
        val unmeasured = compose.onNodeWithContentDescription(
            "Estimated profile data, 64.0 KiB", useUnmergedTree = true,
        )
        free.assertDoesNotExist()
        unmeasured.assertDoesNotExist()
        val withStorage = loaded.copy(
            lpa = loaded.lpa.copy(
                euiccInfo = info.copy(freeNonVolatileMemory = 160 * 1024),
                profiles = listOf(profile, profile.copy(iccid = "other", name = "Travel")),
            ),
            profileSizePredictions = mapOf(profile.iccid to 96L * 1024, "other" to 128L * 1024),
        )
        compose.runOnIdle { state.value = withStorage }
        free.assertIsDisplayed()
        bar.assertIsDisplayed().assertHeightIsEqualTo(3.dp)
        val bounds = row.fetchSemanticsNode().boundsInRoot
        assertEquals(originalHeight, bounds.height, 1f)
        val eid = compose.onNodeWithText(info.eid, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val indicator = bar.fetchSemanticsNode().boundsInRoot
        val label = free.fetchSemanticsNode().boundsInRoot
        assertTrue(eid.bottom <= label.top && label.bottom <= bounds.bottom)
        assertEquals(eid.left, indicator.left, 1f)
        assertTrue(indicator.width > indicator.height && indicator.right < label.left)
        assertEquals(label.center.y, indicator.center.y, 1f)

        compose.runOnIdle {
            state.value = withStorage.copy(settings = withStorage.settings.copy(showStorageBarOnHome = false))
        }
        free.assertDoesNotExist()
        bar.assertDoesNotExist()
        compose.onNodeWithText(info.eid, useUnmergedTree = true).assertIsDisplayed()
        assertEquals(originalHeight, row.fetchSemanticsNode().boundsInRoot.height, 1f)

        compose.runOnIdle { state.value = withStorage.copy(searchQuery = "Travel") }
        bar.assertIsDisplayed()
        compose.runOnIdle { state.value = withStorage.copy(profileSizePredictions = mapOf("other" to 128L * 1024)) }
        free.assertIsDisplayed()
        bar.assertDoesNotExist()
        partial.assertIsDisplayed()
        assertEquals(indicator, partial.fetchSemanticsNode().boundsInRoot)
        assertEquals(originalHeight, row.fetchSemanticsNode().boundsInRoot.height, 1f)
        compose.runOnIdle { state.value = withStorage.copy(profileSizePredictions = emptyMap()) }
        free.assertIsDisplayed()
        unmeasured.assertIsDisplayed()
        assertEquals(indicator, unmeasured.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { state.value = loaded }
        free.assertDoesNotExist()
        unmeasured.assertDoesNotExist()
    }

    @Test
    fun artworkAndCloudLoadingLeaveBrowsingAndSwitchingEnabled() {
        val state = mutableStateOf(loaded.copy(
            settings = loaded.settings.copy(showProfileIconOnHome = true, loadOperatorIcons = true),
            profileEnrichmentReady = false,
            lpa = loaded.lpa.copy(profiles = listOf(profile.copy(customIconUri = "file:///missing-icon.png"))),
        ))
        show({ state.value })
        assertControlsEnabled()
        compose.runOnIdle { state.value = state.value.copy(profileEnrichmentReady = true) }
        assertControlsEnabled()
    }

    @Test
    fun onlyConflictingOperationsStayLockedThroughTheSwitchTail() {
        val state = mutableStateOf(loaded)
        show({ state.value })
        assertControlsEnabled()

        compose.runOnIdle {
            state.value = loaded.copy(
                requestedProfileSwitchIccid = profile.iccid,
                lpa = loaded.lpa.copy(operation = LpaOperation.Switching(profile.iccid, false)),
            )
        }
        assertControlsDisabled()
        compose.runOnIdle {
            state.value = state.value.copy(lpa = loaded.lpa)
        }
        // An idle repository alone must not release the controls before the queued action ends.
        assertControlsDisabled()
        compose.runOnIdle { state.value = loaded }
        assertControlsEnabled()
    }

    @Test
    fun uncachedSwitchKeepsHeaderAndCutsToTheNewCardOnTheFirstFrame() {
        val target = ReaderInfo("target", "Second reader", ReaderKind.OMAPI)
        val targetInfo = EuiccInfo(eid = "89049032000000000000000000000001")
        val targetProfile = profile.copy(iccid = "second-profile", name = "Second profile")
        val online = loaded.copy(lpa = loaded.lpa.copy(readers = listOf(reader, target)))
        val state = mutableStateOf(online)
        show({ state.value })
        assertControlsEnabled()
        val eidTitle = compose.onNodeWithText("EID", useUnmergedTree = true)
        val originalTop = eidTitle.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = false

        compose.runOnIdle {
            state.value = online.copy(lpa = online.lpa.copy(
                operation = LpaOperation.Connecting(target.name, target.id),
            ))
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Active reader").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Second reader", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Reading…").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("Test profile", substring = true).assertDoesNotExist()
        compose.onNodeWithText(info.eid, useUnmergedTree = true).assertDoesNotExist()
        assertEquals(originalTop, eidTitle.getUnclippedBoundsInRoot().top)

        compose.runOnIdle {
            state.value = state.value.copy(lpa = state.value.lpa.copy(
                selectedReaderId = null, euiccInfo = targetInfo, profiles = listOf(targetProfile),
            ))
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Reading…").assertIsDisplayed()
        compose.onNodeWithText(targetInfo.eid, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Second profile", substring = true).assertDoesNotExist()

        compose.runOnIdle {
            state.value = state.value.copy(lpa = state.value.lpa.copy(
                selectedReaderId = target.id, operation = LpaOperation.Idle,
            ), profileEnrichmentReady = false)
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Reading…").assertDoesNotExist()
        compose.onNodeWithText(targetInfo.eid, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Second profile", substring = true).assertIsDisplayed()
        assertEquals(originalTop, eidTitle.getUnclippedBoundsInRoot().top)
        assertControlsEnabled()
    }

    @Test
    fun startupKeepsOneLoaderUntilDiscoveryFinishes() {
        val state = mutableStateOf(loaded.copy(lpa = LpaRepositoryState()))
        show({ state.value })
        assertResultHidden()
        compose.runOnIdle {
            state.value = loaded.copy(
                lpa = loaded.lpa.copy(operation = LpaOperation.DiscoveringReaders("Looking for readers")),
            )
        }
        assertResultHidden()
        compose.runOnIdle { state.value = loaded }
        assertControlsEnabled()
    }

    @Test
    fun switchingToAnOfflineReaderKeepsTheEidRowInPlace() {
        val offline = ReaderInfo("offline", "Offline reader", ReaderKind.OMAPI)
        val online = loaded.copy(lpa = loaded.lpa.copy(readers = listOf(reader, offline)))
        val state = mutableStateOf(online)
        show({ state.value })

        val eidTitle = compose.onNodeWithText("EID", useUnmergedTree = true)
        val originalTop = eidTitle.getUnclippedBoundsInRoot().top
        compose.runOnIdle {
            state.value = online.copy(lpa = online.lpa.copy(
                selectedReaderId = offline.id, euiccInfo = null, profiles = emptyList(),
            ))
        }
        assertEquals(originalTop, eidTitle.getUnclippedBoundsInRoot().top)
        compose.onNodeWithText("Unavailable").assertIsDisplayed().assertHasNoClickAction()

        compose.runOnIdle { state.value = online }
        assertEquals(originalTop, eidTitle.getUnclippedBoundsInRoot().top)
    }

    @Test
    fun eidChevronKeepsTheVisibleHeightOfTheReaderDetailsArrow() {
        show({ loaded })
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val row = compose.onNodeWithText("EID").captureToImage().asAndroidBitmap()
        val backgroundX = row.width - (4 * density).roundToInt()
        val arrowRange = row.width - (29 * density).roundToInt() until
            row.width - (15 * density).roundToInt()
        val glyphRows = (0 until row.height).filter { y ->
            val background = row.getPixel(backgroundX, y)
            arrowRange.any { x ->
                val pixel = row.getPixel(x, y)
                val contrast = abs(Color.red(pixel) - Color.red(background)) +
                    abs(Color.green(pixel) - Color.green(background)) +
                    abs(Color.blue(pixel) - Color.blue(background))
                contrast > 72
            }
        }
        assertTrue("The reader-details chevron should be visible", glyphRows.isNotEmpty())
        val glyphHeight = (glyphRows.last() - glyphRows.first() + 1) / density
        assertTrue("Expected a roughly 14 dp chevron, measured ${glyphHeight} dp", glyphHeight in 11f..16f)
    }

    @Test
    fun cachedReaderConnectionKeepsProfileColorsAndBrowsing() {
        val state = mutableStateOf(loaded)
        var opened = 0
        show({ state.value }, onOpenProfile = { opened++ })
        val before = compose.onNodeWithText("Test profile", substring = true)
            .captureToImage().asAndroidBitmap()
        compose.runOnIdle {
            state.value = loaded.copy(lpa = loaded.lpa.copy(
                operation = LpaOperation.Connecting(reader.name), readerSnapshotPendingRefresh = true,
            ))
        }
        assertControlsDisabled()
        compose.onNodeWithText("Test profile", substring = true).performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        val after = compose.onNodeWithText("Test profile", substring = true)
            .captureToImage().asAndroidBitmap()
        assertTrue("Connecting must not fade the profile card or its switch", before.sameAs(after))
        val context = ApplicationProvider.getApplicationContext<Context>()
        File(context.filesDir, "profiles-connecting-test.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun readerMenuCanReplaceAConnectionWithoutAWaitMessage() {
        val other = ReaderInfo("other", "Other reader", ReaderKind.OMAPI)
        val state = mutableStateOf(loaded.copy(lpa = loaded.lpa.copy(
            readers = listOf(reader, other), operation = LpaOperation.Connecting(reader.name),
            readerSnapshotPendingRefresh = true,
        )))
        var selected: String? = null
        var message: String? = null
        show({ state.value }, onSelectReader = { selected = it }, onSnackbar = { message = it })
        compose.onNodeWithText("Active reader").assertIsEnabled().performClick()
        compose.onNodeWithText("Other reader").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(other.id, selected)
            assertEquals(null, message)
        }
    }

    @Test
    fun cardMutationDisablesReaderChangesWithoutAWaitMessage() {
        val other = ReaderInfo("other", "Other reader", ReaderKind.OMAPI)
        val state = mutableStateOf(loaded.copy(lpa = loaded.lpa.copy(readers = listOf(reader, other))))
        var selected: String? = null
        var message: String? = null
        show({ state.value }, onSelectReader = { selected = it }, onSnackbar = { message = it })
        assertControlsEnabled()
        compose.runOnIdle {
            state.value = state.value.copy(lpa = state.value.lpa.copy(
                operation = LpaOperation.Switching(profile.iccid, false),
            ))
        }
        compose.onNodeWithText("Active reader").assertHasNoClickAction().performTouchInput { click() }
        compose.onNodeWithText("Other reader").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(null, selected)
            assertEquals(null, message)
        }
    }

    @Test
    fun profileListReportsEachScrollDeltaOnce() = checkScrollDelta(ProfileLayout.LIST)

    @Test
    fun profileWaterfallReportsEachScrollDeltaOnce() = checkScrollDelta(ProfileLayout.WATERFALL)

    private fun checkScrollDelta(layout: ProfileLayout) {
        val settings = loaded.settings.copy(profileLayout = layout)
        val profiles = List(24) { index -> profile.copy(iccid = "profile-$index", name = "Profile $index") }
        val state = loaded.copy(settings = settings, lpa = loaded.lpa.copy(profiles = profiles))
        val list = LazyListState()
        val grid = LazyGridState()
        val toolbar = TopAppBarState(0f, 0f, 0f)
        show({ state }, listState = list, gridState = grid, toolbarState = toolbar)

        fun visibleOffsets(): Map<Any, Int> = if (layout == ProfileLayout.WATERFALL) {
            grid.layoutInfo.visibleItemsInfo.associate { it.key to it.offset.y }
        } else {
            list.layoutInfo.visibleItemsInfo.associate { it.key to it.offset }
        }

        val before = compose.runOnIdle { visibleOffsets() }
        compose.onNode(hasScrollAction()).performTouchInput {
            down(Offset(width * .5f, height * .75f))
            repeat(8) { moveBy(Offset(0f, -height * .018f), delayMillis = 32) }
            advanceEventTime(150)
            up()
        }
        compose.runOnIdle {
            val after = visibleOffsets()
            val anchor = after.keys.first { it in before && it in profiles.map(ProfileInfo::iccid) }
            val displacement = after.getValue(anchor) - before.getValue(anchor)
            assertTrue("The gesture must move a visible profile", displacement < 0)
            assertEquals("The toolbar must see the displacement once", displacement.toFloat(), toolbar.contentOffset, 1f)
        }
    }

    private fun show(
        state: () -> HyperLpaUiState,
        onOpenProfile: (ProfileInfo) -> Unit = {},
        onSelectReader: (String) -> Unit = {},
        onSnackbar: (String) -> Unit = {},
        listState: LazyListState? = null,
        gridState: LazyGridState? = null,
        toolbarState: TopAppBarState? = null,
    ) {
        compose.setContent {
            val current = state()
            HyperLpaTheme(settings = current.settings) {
                CompositionLocalProvider(
                    LocalMiuixSnackbar provides { message, _ -> onSnackbar(message) },
                    LocalPlainTextMotion provides { text, modifier, alignment, content ->
                        PreferenceTextMotion(text, modifier, alignment, content)
                    },
                ) {
                Scaffold { padding ->
                    ProfilesScreen(
                        state = current, contentPadding = padding,
                        scrollBehavior = if (toolbarState == null) MiuixScrollBehavior() else MiuixScrollBehavior(toolbarState),
                        bluetoothReaderState = BluetoothReaderUiState(false, false, false, false),
                        onSearchChange = {}, onSelectReader = onSelectReader, onResolveReaderAccess = {},
                        onOpenEuiccDetails = {}, onOpenProfile = onOpenProfile, onEnableChange = { _, _ -> },
                        onSetPinned = { _, _ -> }, onRename = { _, _ -> }, onRefresh = {},
                        listState = listState ?: rememberLazyListState(),
                        gridState = gridState ?: rememberLazyGridState(),
                    )
                }
                }
            }
        }
    }

    private fun assertResultHidden() {
        compose.onNodeWithText("Active reader").assertDoesNotExist()
        compose.onNodeWithText("EID").assertDoesNotExist()
        compose.onNodeWithText("Test profile", substring = true).assertDoesNotExist()
    }

    private fun assertControlsDisabled() {
        compose.onNodeWithText("EID").assertIsEnabled()
        compose.onNodeWithText("Test profile", substring = true).assertIsEnabled()
        compose.onNode(hasSetTextAction()).assertIsEnabled()
        compose.onNode(isToggleable()).assertIsNotEnabled()
    }

    private fun assertControlsEnabled() {
        compose.onNodeWithText("Active reader").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("EID").assertIsDisplayed().assertIsEnabled()
        compose.onNode(isToggleable()).assertIsEnabled()
    }
}
