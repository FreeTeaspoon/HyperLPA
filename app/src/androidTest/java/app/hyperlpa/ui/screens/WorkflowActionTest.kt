package app.hyperlpa.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.domain.model.DownloadRequest
import app.hyperlpa.domain.model.DownloadStage
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileDownloadPreview
import app.hyperlpa.domain.model.ProfileDownloadResult
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.provisioning.BatchDownloadUiState
import app.hyperlpa.ui.LocalDetailSnackbarHost
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.WorkflowAction
import app.hyperlpa.ui.theme.HyperLpaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text

class WorkflowActionTest {
    @get:Rule val compose = createComposeRule()

    private val profile = ProfileInfo(
        iccid = "", state = ProfileState.DISABLED, name = "Test profile",
        nickname = "", providerName = "Test carrier", isdPAid = "", profileClass = ProfileClass.TESTING,
    )

    @Test fun disabledActionSoftensBlueButKeepsTheLabelAndObscuresUnderlyingStrokes() {
        val enabled = mutableStateOf(true)
        val settings = mutableStateOf(AppSettings())
        compose.setContent {
            HyperLpaTheme(settings.value) {
                DetailLazyScaffold(
                    title = "Test", onBack = {},
                    workflowAction = WorkflowAction("Continue", onClick = {}, enabled = enabled.value),
                    background = {
                        // High-contrast strokes like lettering in a reader row, at every scroll offset.
                        Canvas(Modifier.fillMaxSize()) {
                            drawRect(Color.White)
                            val stroke = 2.dp.toPx()
                            var x = stroke
                            while (x < size.width) {
                                drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height), stroke)
                                x += 2 * stroke
                            }
                        }
                    },
                ) { _ -> item { Text("Review") } }
            }
        }
        val button = compose.onNodeWithText("Continue")
        for (theme in listOf(ThemeMode.LIGHT, ThemeMode.DARK)) {
            for (blur in listOf(false, true)) {
                compose.runOnIdle {
                    settings.value = AppSettings(themeMode = theme, blurEnabled = blur)
                    enabled.value = true
                }
                val active = button.assertIsEnabled().captureToImage().toPixelMap()
                compose.runOnIdle { enabled.value = false }
                val faded = button.assertIsNotEnabled().captureToImage().toPixelMap()
                val y = active.height / 2
                val fillX = active.width / 4
                val labelX = (active.width / 3 until 2 * active.width / 3).maxBy { active[it, y].red }
                val sample = "$theme blur=$blur"
                val blue = active[fillX, y].blue - active[fillX, y].red
                val mutedBlue = faded[fillX, y].blue - faded[fillX, y].red
                assertTrue(sample, mutedBlue > 0f && mutedBlue < blue)
                assertTrue(sample, faded[labelX, y].red > 0.9f)
                // A partially transparent layer would expose the sharp alternating black and white.
                val reds = (faded.width / 5 until faded.width / 3).map { faded[it, y].red }
                assertTrue("$sample stroke contrast: ${reds.max() - reds.min()}", reds.max() - reds.min() < 0.08f)
            }
        }
    }

    @Test fun scrollingLeavesActionFixedAndLastRowClearWithEitherBlurSetting() {
        val blur = mutableStateOf(true)
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = blur.value)) {
                DetailLazyScaffold(
                    title = "Test", onBack = {},
                    workflowAction = WorkflowAction("Continue", onClick = {}),
                ) { _ ->
                    items(40) { Text("Row $it", modifier = Modifier.height(64.dp)) }
                }
            }
        }
        for (enabled in listOf(true, false)) {
            compose.runOnIdle { blur.value = enabled }
            val list = compose.onNode(hasScrollToIndexAction())
            list.performScrollToIndex(0)
            val button = compose.onNodeWithText("Continue").assertIsDisplayed()
            val resting = button.getUnclippedBoundsInRoot()
            assertTrue(resting.bottom - resting.top >= 49.5.dp)
            list.performScrollToIndex(39)
            assertEquals(resting, button.getUnclippedBoundsInRoot())
            val last = compose.onNodeWithText("Row 39").assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(last.bottom < resting.top)
        }
    }

    @Test fun feedbackSitsAboveTheFloatingAction() {
        val host = SnackbarHostState()
        compose.setContent {
            HyperLpaTheme(AppSettings()) {
                val snackbar: @androidx.compose.runtime.Composable () -> Unit = { SnackbarHost(state = host) }
                CompositionLocalProvider(LocalDetailSnackbarHost provides snackbar) {
                    DetailLazyScaffold(
                        title = "Test", onBack = {},
                        workflowAction = WorkflowAction("Continue", onClick = {}),
                    ) { _ -> item { Text("Review") } }
                }
                LaunchedEffect(host) { host.showSnackbar("Test feedback") }
            }
        }
        val message = compose.onNodeWithText("Test feedback").assertIsDisplayed().getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Continue").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(message.bottom < button.top)
    }

    @Test fun activationValidatesAndReportsBusyWithoutResubmitting() {
        val busy = mutableStateOf(false)
        var submissions = 0
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = false)) {
                DownloadProfileScreen(
                    initialValue = "", imei = "", busy = busy.value, readers = emptyList(),
                    selectedReaderId = null, readerSelectable = false, onBack = {}, onValueChange = {},
                    onScanQr = {}, onSelectReader = {}, onFindReaders = {},
                    onContinue = {
                        submissions++
                        busy.value = true
                        true
                    },
                )
            }
        }
        val button = compose.onNodeWithText("Continue")
        button.assertIsNotEnabled()
        compose.onNode(hasSetTextAction()).performTextReplacement("example.org")
        button.assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Checking profile…").assertIsNotEnabled()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate))
        assertEquals(1, submissions)
    }

    @Test fun batchRejectsDuplicatesAndSubmitsCurrentList() {
        var submitted = emptyList<DownloadRequest>()
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                BatchDownloadScreen(
                    imei = "", state = BatchDownloadUiState(loading = false), onBack = {},
                    onDownload = { submitted = it }, onResume = {}, onRetry = {}, onCancel = {}, onClear = {},
                )
            }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("example.org\nexample.org")
        compose.onNodeWithText("Download 2 profiles").assertIsNotEnabled()
        field.performTextReplacement("example.org")
        compose.onNodeWithText("Download 1 profile").assertIsEnabled().performClick()
        assertEquals("example.org", submitted.single().smdpAddress)
    }

    @Test fun downloadDisappearsDuringProgressAndDoneRespectsBusy() {
        val downloading = mutableStateOf(false)
        val finished = mutableStateOf(false)
        var done = false
        compose.setContent {
            HyperLpaTheme(AppSettings(blurEnabled = true)) {
                if (!finished.value) {
                    ProfileDownloadConfirmationScreen(
                        preview = ProfileDownloadPreview(profile, DownloadRequest("example.org")),
                        iccidRedaction = RedactionMode.FULL, cloudIcon = null, estimatedDownloadBytes = null,
                        enrichmentLoading = false,
                        downloadOperation = if (downloading.value) LpaOperation.Downloading(DownloadStage.PREPARING) else null,
                        showCancelConfirmation = false, onBack = {}, onDownload = { downloading.value = true },
                        onDismissCancelConfirmation = {}, onConfirmCancel = {},
                    )
                } else {
                    ProfileDownloadResultScreen(
                        result = ProfileDownloadResult(profile), profile = profile, cloudIcon = null,
                        busy = downloading.value, onBack = {}, onEnable = {}, onRename = {}, onDone = { done = true },
                    )
                }
            }
        }
        compose.onNodeWithText("Download").assertIsDisplayed().performClick()
        compose.onNodeWithText("Download").assertDoesNotExist()
        compose.runOnIdle { finished.value = true }
        compose.onNodeWithText("Done").assertIsNotEnabled()
        compose.runOnIdle { downloading.value = false }
        compose.onNodeWithText("Done").assertIsEnabled().performClick()
        assertTrue(done)
    }
}
