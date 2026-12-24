package app.hyperlpa.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.data.settings.NavigationLabels
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.adaptive.rememberIsWideWindow
import app.hyperlpa.ui.components.*
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.Os4BackIcon
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import app.hyperlpa.ui.components.Os4IconDropdownMenu as OverlayIconDropdownMenu
import app.hyperlpa.ui.components.rememberAppBackdrop
import app.hyperlpa.ui.navigation.AppRoute
import app.hyperlpa.ui.navigation.AppTab
import app.hyperlpa.ui.navigation.titleRes
import app.hyperlpa.ui.screens.AboutScreen
import app.hyperlpa.ui.screens.AdvancedSettingsScreen
import app.hyperlpa.ui.screens.AidManagerScreen
import app.hyperlpa.ui.screens.AppearanceEditorMotionState
import app.hyperlpa.ui.screens.AppearanceEditorOverlay
import app.hyperlpa.ui.screens.AppearanceSettingsScreen
import app.hyperlpa.ui.screens.appearanceEditorSurround
import app.hyperlpa.ui.screens.appearanceEditorViewport
import app.hyperlpa.ui.theme.PaletteCrossfadeHost
import app.hyperlpa.ui.screens.rememberAppearanceSampleState
import app.hyperlpa.ui.screens.BackupRestoreSettingsScreen
import app.hyperlpa.ui.screens.BatchDownloadScreen
import app.hyperlpa.ui.screens.CompatibilityWizardScreen
import app.hyperlpa.ui.screens.DownloadProfileScreen
import app.hyperlpa.ui.screens.EuiccDetailsScreen
import app.hyperlpa.ui.screens.LogsScreen
import app.hyperlpa.ui.screens.NotificationHistoryScreen
import app.hyperlpa.ui.screens.NotificationSettingsScreen
import app.hyperlpa.ui.screens.NotificationsScreen
import app.hyperlpa.ui.screens.OnboardingScreen
import app.hyperlpa.ui.screens.rememberSetupHandoff
import app.hyperlpa.ui.screens.PrivacySettingsScreen
import app.hyperlpa.ui.screens.ProfileDetailsScreen
import app.hyperlpa.ui.screens.ProfileDisplaySettingsScreen
import app.hyperlpa.ui.screens.ProfileDownloadConfirmationScreen
import app.hyperlpa.ui.screens.ProfileDownloadResultScreen
import app.hyperlpa.ui.screens.ProfilesScreen
import app.hyperlpa.ui.screens.ReaderSettingsScreen
import app.hyperlpa.ui.screens.RemoteReadersScreen
import app.hyperlpa.ui.screens.ScanQrCodeScreen
import app.hyperlpa.ui.screens.ScheduledRemindersScreen
import app.hyperlpa.ui.screens.SettingsScreen
import app.hyperlpa.ui.screens.StatisticsScreen
import app.hyperlpa.ui.screens.TagManagerScreen
import app.hyperlpa.ui.screens.TagsAndRemindersScreen
import app.hyperlpa.ui.screens.ToolsScreen
import dev.hyperkit.motion.MutationVisibility
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Stable
internal class RootTabBackState {
    val targetPage = mutableStateOf(0)
    var onBack: () -> Unit = {}
}

@Composable
fun HyperLpaApp(
    state: HyperLpaUiState,
    backStack: NavBackStack,
    viewModel: HyperLpaViewModel,
    snackbarHostState: SnackbarHostState,
    notificationPermissionGranted: Boolean,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onTestProfileReminder: () -> Unit,
    bluetoothReaderState: BluetoothReaderUiState,
    onResolveReaderAccess: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestRemoteNotificationPermission: ((Boolean) -> Unit) -> Unit = onRequestNotificationPermission,
    launchUptimeMs: Long = 0L,
) {
    val currentState = rememberUpdatedState(state)
    val currentNotificationPermissionGranted = rememberUpdatedState(notificationPermissionGranted)
    val currentBluetoothReaderState = rememberUpdatedState(bluetoothReaderState)
    val currentOnResolveReaderAccess = rememberUpdatedState(onResolveReaderAccess)
    val currentOnRequestBluetoothPermission = rememberUpdatedState(onRequestBluetoothPermission)
    val currentOnOpenBluetoothSettings = rememberUpdatedState(onOpenBluetoothSettings)
    val rootTabBack = remember { RootTabBackState() }
    val aboutArtwork = rememberAboutArtwork()
    val navCornerRadius = if (rememberIsWideWindow()) 0.dp else rememberNavSystemCornerRadius()
    val navSurface = MiuixTheme.settledColorScheme.surface
    val swipeBackDirection = when (LocalLayoutDirection.current) {
        LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
        else -> NavSwipeDirection.LeftToRight
    }

    val navigationOwner = backStack.lastOrNull() as? AppRoute

    // The root scaffold cannot see the height of a destination's floating button or IME.
    val detailOwnsSnackbar = when (navigationOwner) {
        AppRoute.DownloadProfile, AppRoute.BatchDownload, AppRoute.RemoteDevices,
        is AppRoute.ProfileDownloadResult -> true
        AppRoute.ConfirmProfileDownload -> state.lpa.pendingProfileDownload != null
        else -> false
    }
    val detailSnackbarHost: @Composable () -> Unit = {
        if (detailOwnsSnackbar && LocalNavTransitionScope.current.entryKey == navigationOwner) {
            SnackbarHost(state = snackbarHostState)
        }
    }
    val snackbarScope = rememberCoroutineScope()
    val showSnackbar: (String, top.yukonga.miuix.kmp.basic.SnackbarDuration) -> Unit = remember(
        snackbarHostState,
        snackbarScope,
    ) {
        { message, duration ->
            snackbarScope.launch {
                snackbarHostState.showSnackbar(message = message, duration = duration)
            }
        }
    }

    val finishedPage = rememberAppBackdrop()
    val appearanceEditor by viewModel.appearanceEditor.collectAsStateWithLifecycle()
    val editorMotion = remember { AppearanceEditorMotionState() }
    val editorBackdrop = if (
        appearanceEditor.visible &&
        app.hyperlpa.ui.theme.LocalBlurEnabled.current &&
        isRenderEffectSupported() &&
        isRuntimeShaderSupported()
    ) {
        rememberLayerBackdrop()
    } else {
        null
    }
    val profileNameRedaction = state.settings.profileNameRedaction
    val eidRedaction = state.settings.eidRedaction
    val iccidRedaction = state.settings.iccidRedaction
    val plainTextMotion = remember(profileNameRedaction, eidRedaction, iccidRedaction) {
        val motion: top.yukonga.miuix.kmp.basic.PlainTextMotion = { text, modifier, alignment, content ->
            key(profileNameRedaction, eidRedaction, iccidRedaction) {
                PreferenceTextMotion(text, modifier, alignment, content)
            }
        }
        motion
    }
    CompositionLocalProvider(
        LocalMiuixSnackbar provides showSnackbar,
        LocalDetailSnackbarHost provides detailSnackbarHost,
        LocalDialogBackdrop provides finishedPage,
        LocalPlainTextMotion provides plainTextMotion,
    ) {
        val onFirstRunIntro = backStack.lastOrNull() == AppRoute.FirstRunSetup && !viewModel.firstRunHandoffPending
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = if (onFirstRunIntro) Color.Black else navSurface,
            snackbarHost = {
                if (navigationOwner != AppRoute.Shell && !detailOwnsSnackbar) {
                    SnackbarHost(state = snackbarHostState)
                }
            },
        ) { _ ->
            Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .appearanceEditorSurround(
                        active = appearanceEditor.visible,
                        previewBackdrop = editorBackdrop,
                    ),
            ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .appearanceEditorViewport(
                        active = appearanceEditor.visible,
                        motion = editorMotion,
                        systemCornerRadius = navCornerRadius,
                    )
                    .then(if (finishedPage != null) Modifier.layerBackdrop(finishedPage) else Modifier),
            ) {
                PaletteCrossfadeHost(active = appearanceEditor.visible) {
                RootTabBackHandler(
                    rootTabBack = rootTabBack,
                    isRootRoute = backStack.size == 1 && backStack.lastOrNull() == AppRoute.Shell && !appearanceEditor.visible,
                )
                // Draw the saved start page and its loader immediately. The combined
                // data flow must not hold the whole page at zero opacity during startup.
                NavDisplay(
                backStack = backStack,
                onBack = { viewModel.navigateBack(navigationOwner) },
                transition = when {
                    viewModel.instantNavigation -> InstantNavTransition
                    viewModel.firstRunHandoffPending -> rememberSetupHandoff()
                    else -> HyperLpaNavTransition
                },
                enablePredictiveBack = state.settings.predictiveBack,
                effects = NavDisplayEffects(
                    enableCornerClip = true,
                    cornerClipRadius = navCornerRadius,
                    cornerClipMode = if (viewModel.firstRunHandoffPending) NavCornerClipMode.All else NavCornerClipMode.Leading,
                    dimAmount = 0.5f,
                    blockInputDuringTransition = viewModel.firstRunHandoffPending,
                    backdropColor = if (onFirstRunIntro) Color.Black else navSurface,
                ),
                ) {
                entry<AppRoute.Shell>(swipeDismiss = swipeBackDirection) {
                    when {
                        viewModel.firstRunHandoffPending -> OnNavEntrySettled(AppRoute.FirstRunSetup) {
                            viewModel.completeFirstRunHandoff()
                        }
                        viewModel.instantNavigation -> OnNavEntrySettled(AppRoute.Shell) {
                            viewModel.endInstantNavigation()
                        }
                    }
                    Os4MenuHost(active = backStack.lastOrNull() == AppRoute.Shell) {
                        MainShell(
                            state = currentState.value,
                            viewModel = viewModel,
                            bluetoothReaderState = currentBluetoothReaderState.value,
                            onResolveReaderAccess = { currentOnResolveReaderAccess.value() },
                            snackbarHostState = snackbarHostState,
                            rootTabBack = rootTabBack,
                        )
                    }
                }
            entry<AppRoute.ProfileDetails>(swipeDismiss = swipeBackDirection) { route ->
                val profile = currentState.value.allProfiles.firstOrNull { it.iccid == route.iccid }
                val suggestedTags = remember(currentState.value.profiles) {
                    currentState.value.profiles.flatMapTo(linkedSetOf()) { it.tags }
                }
                ProfileDetailsScreen(
                    profile = profile,
                    lpa = currentState.value.lpa,
                    settings = currentState.value.settings,
                    suggestedTags = suggestedTags,
                    operatorIcon = currentState.value.operatorIcons[route.iccid],
                    iconLookupPending = currentState.value.settings.loadOperatorIcons &&
                        !currentState.value.profileEnrichmentReady,
                    hasProfileIcon = currentState.value.metadata[route.iccid]?.iconUri != null,
                    isProviderIconHidden = currentState.value.metadata[route.iccid]
                        ?.isProviderIconHidden == true,
                    hasProviderIcon = hasProviderIcon(
                        providerName = profile?.providerName,
                        providerIcons = currentState.value.providerIcons,
                    ),
                    onBack = { viewModel.navigateBack(route) },
                    onEnableChange = { enabled -> viewModel.setProfileEnabled(route.iccid, enabled) },
                    profileSwitchEnabled = currentState.value.lpa.operation is LpaOperation.Idle &&
                        !currentState.value.lpa.readerSnapshotPendingRefresh,
                    onSetPinned = { pinned -> viewModel.setProfilePinned(route.iccid, pinned) },
                    onRename = { nickname -> viewModel.renameProfile(route.iccid, nickname) },
                    onDelete = { complete -> viewModel.deleteProfile(route.iccid, complete) },
                    onSetTags = { tags -> viewModel.setProfileTags(route.iccid, tags) },
                    onSetReminder = { label, instant -> viewModel.setProfileReminder(route.iccid, label, instant) },
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onSetIcon = { uri, applyToProvider, onComplete ->
                        viewModel.setProfileIcon(
                            iccid = route.iccid,
                            uri = uri,
                            applyToProvider = applyToProvider,
                            providerName = profile?.providerName,
                            onComplete = onComplete,
                        )
                    },
                    onSetProviderIconHidden = { hidden, onComplete ->
                        viewModel.setProfileProviderIconHidden(
                            iccid = route.iccid,
                            hidden = hidden,
                            providerName = profile?.providerName,
                            onComplete = onComplete,
                        )
                    },
                    onApplyIconToProvider = { onComplete ->
                        viewModel.applyProfileIconToProvider(
                            route.iccid,
                            profile?.providerName,
                            onComplete,
                        )
                    },
                )
            }
            entry<AppRoute.DownloadProfile>(
                swipeDismiss = swipeBackDirection,
            ) {
                val singleDownloadActive by viewModel.singleDownloadActive.collectAsStateWithLifecycle()
                val draft = currentState.value.activationCodeDraft
                var visibleDraft by remember { mutableStateOf(draft) }
                if (AppRoute.DownloadProfile in backStack) visibleDraft = draft
                DownloadProfileScreen(
                    initialValue = visibleDraft,
                    imei = currentState.value.settings.imei,
                    busy = singleDownloadActive,
                    readers = currentState.value.lpa.readers,
                    selectedReaderId = currentState.value.lpa.selectedReaderId,
                    readerSelectable = currentState.value.lpa.operation is LpaOperation.Idle,
                    onBack = { viewModel.navigateBack(AppRoute.DownloadProfile) },
                    onValueChange = viewModel::setActivationCodeDraft,
                    onScanQr = { viewModel.navigate(AppRoute.ScanQrCode, AppRoute.DownloadProfile) },
                    onSelectReader = viewModel::connectReader,
                    onFindReaders = {
                        currentOnResolveReaderAccess.value()
                        viewModel.refreshReaders()
                    },
                    onContinue = viewModel::downloadProfile,
                )
            }
            entry<AppRoute.ScanQrCode>(swipeDismiss = swipeBackDirection) {
                val resources = LocalResources.current
                ScanQrCodeScreen(
                    active = backStack.lastOrNull() == AppRoute.ScanQrCode,
                    onBack = { viewModel.navigateBack(AppRoute.ScanQrCode) },
                    onResult = { value ->
                        viewModel.finishQrScan(value)?.let { message ->
                            showSnackbar(resources.getString(message), SnackbarDuration.Long)
                        }
                    },
                )
            }
            entry<AppRoute.ConfirmProfileDownload>(
                swipeDismiss = NavSwipeDirection.None,
            ) {
                val livePreview = currentState.value.lpa.pendingProfileDownload
                var retainedPreview by remember { mutableStateOf(livePreview) }
                var retainedIcon by remember { mutableStateOf(currentState.value.downloadPreviewIcon) }
                var retainedEstimatedBytes by remember {
                    mutableStateOf(currentState.value.estimatedDownloadBytes)
                }
                var retainedEnrichmentLoading by remember {
                    mutableStateOf(currentState.value.downloadPreviewEnrichmentLoading)
                }
                LaunchedEffect(
                    livePreview,
                    currentState.value.downloadPreviewIcon,
                    currentState.value.estimatedDownloadBytes,
                    currentState.value.downloadPreviewEnrichmentLoading,
                ) {
                    if (livePreview != null) {
                        retainedPreview = livePreview
                        retainedIcon = currentState.value.downloadPreviewIcon
                        retainedEstimatedBytes = currentState.value.estimatedDownloadBytes
                        retainedEnrichmentLoading = currentState.value.downloadPreviewEnrichmentLoading
                    }
                }
                (livePreview ?: retainedPreview)?.let { preview ->
                    ProfileDownloadConfirmationScreen(
                        preview = preview,
                        iccidRedaction = currentState.value.settings.iccidRedaction,
                        cloudIcon = if (livePreview != null) {
                            currentState.value.downloadPreviewIcon
                        } else {
                            retainedIcon
                        },
                        estimatedDownloadBytes = if (livePreview != null) {
                            currentState.value.estimatedDownloadBytes
                        } else {
                            retainedEstimatedBytes
                        },
                        enrichmentLoading = if (livePreview != null) {
                            currentState.value.downloadPreviewEnrichmentLoading
                        } else {
                            retainedEnrichmentLoading
                        },
                        downloadOperation = currentState.value.lpa.operation as? LpaOperation.Downloading,
                        showCancelConfirmation = currentState.value.showCancelDownloadConfirmation,
                        onBack = { viewModel.navigateBack(AppRoute.ConfirmProfileDownload) },
                        onDownload = viewModel::confirmProfileDownload,
                        onDismissCancelConfirmation = viewModel::dismissCancelProfileDownload,
                        onConfirmCancel = viewModel::confirmCancelProfileDownload,
                    )
                }
            }
            entry<AppRoute.ProfileDownloadResult>(
                swipeDismiss = NavSwipeDirection.None,
            ) { route ->
                val resultIndex = backStack.lastIndex
                if (backStack.getOrNull(resultIndex) == route) {
                    OnNavEntrySettled(backStack.getOrNull(resultIndex - 1)) {
                        viewModel.onProfileDownloadResultSettled(route)
                    }
                }
                val result = route.result
                val profile = currentState.value.profiles
                    .firstOrNull { it.iccid == result.profile.iccid }
                    ?: result.profile
                ProfileDownloadResultScreen(
                    result = result,
                    profile = profile,
                    cloudIcon = currentState.value.downloadPreviewIcon
                        ?: currentState.value.operatorIcons[result.profile.iccid],
                    busy = currentState.value.lpa.operation !is LpaOperation.Idle,
                    onBack = { viewModel.navigateBack(route) },
                    onEnable = { viewModel.enableProfileFromDownloadResult(profile.iccid) },
                    onRename = { nickname -> viewModel.renameProfile(profile.iccid, nickname) },
                    onDone = viewModel::finishProfileDownload,
                )
            }
            entry<AppRoute.ProfileDownloadHistorySlot>(
                transition = InstantNavTransition,
                swipeDismiss = NavSwipeDirection.None,
            ) { route ->
                if (backStack.lastOrNull() == route) {
                    OnNavEntrySettled(route) { viewModel.onProfileDownloadHistorySettled(route) }
                }
                Os4MenuHost(active = false) {
                    MainShell(
                        state = currentState.value,
                        viewModel = viewModel,
                        bluetoothReaderState = currentBluetoothReaderState.value,
                        onResolveReaderAccess = { currentOnResolveReaderAccess.value() },
                        snackbarHostState = snackbarHostState,
                        rootTabBack = rootTabBack,
                    )
                }
            }
            entry<AppRoute.BatchDownload>(swipeDismiss = swipeBackDirection) {
                val batchState by viewModel.batchDownloadState.collectAsStateWithLifecycle()
                BatchDownloadScreen(
                    imei = currentState.value.settings.imei,
                    state = batchState,
                    onBack = { viewModel.navigateBack(AppRoute.BatchDownload) },
                    onDownload = viewModel::startBatchDownload,
                    onResume = viewModel::resumeBatchDownload,
                    onRetry = viewModel::retryFailedBatchDownload,
                    onCancel = viewModel::cancelBatchDownload,
                    onClear = viewModel::clearBatchDownload,
                )
            }
            entry<AppRoute.EuiccDetails>(swipeDismiss = swipeBackDirection) {
                EuiccDetailsScreen(
                    info = currentState.value.lpa.euiccInfo,
                    initializing = currentState.value.awaitingInitialReader,
                    cardName = currentState.value.currentEuiccName,
                    reader = currentState.value.lpa.selectedReader,
                    installedProfileCount = currentState.value.lpa.profiles.size,
                    enabledProfileCount = currentState.value.lpa.profiles.count {
                        it.state == ProfileState.ENABLED
                    },
                    discoveredSmdpAddresses = currentState.value.lpa.discoveredSmdpAddresses,
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.EuiccDetails) },
                    onSetCardName = { name ->
                        currentState.value.lpa.euiccInfo?.eid?.let { eid ->
                            viewModel.setEuiccName(eid, name)
                        }
                    },
                    onReset = viewModel::resetEuiccMemory,
                    onSetDefaultSmdpAddress = viewModel::setDefaultSmdpAddress,
                    onDiscoverProfiles = viewModel::discoverProfiles,
                    onUseDiscoveredAddress = viewModel::useDiscoveredSmdpAddress,
                )
            }
            entry<AppRoute.RemoteDevices>(swipeDismiss = swipeBackDirection) {
                Os4MenuHost(active = backStack.lastOrNull() == AppRoute.RemoteDevices) {
                    app.hyperlpa.ui.screens.RemoteDevicesScreen(
                        viewModel.remoteDevices, { viewModel.navigateBack(AppRoute.RemoteDevices) },
                        onOpenDevice = { viewModel.navigate(AppRoute.PhoneNotificationHistory(it), AppRoute.RemoteDevices) },
                        onOpenPhoneNotifications = { viewModel.navigate(AppRoute.PhoneNotificationSettings, AppRoute.RemoteDevices) },
                        onScanPairingCode = { viewModel.navigate(AppRoute.ScanPairingCode, AppRoute.RemoteDevices) },
                    )
                }
            }
            entry<AppRoute.ScanPairingCode>(swipeDismiss = swipeBackDirection) {
                app.hyperlpa.ui.screens.ScanPairingCodeScreen(
                    active = backStack.lastOrNull() == AppRoute.ScanPairingCode,
                    onBack = { viewModel.navigateBack(AppRoute.ScanPairingCode) },
                    onPair = { viewModel.remoteDevices.pair(it) },
                )
            }
            entry<AppRoute.PhoneInboxSettings>(swipeDismiss = swipeBackDirection) {
                app.hyperlpa.ui.screens.PhoneInboxSettingsScreen(
                    devices = viewModel.remoteDevices,
                    onBack = { viewModel.navigateBack(AppRoute.PhoneInboxSettings) },
                    onRequestPermission = onRequestRemoteNotificationPermission,
                    onOpenSystemSettings = onOpenNotificationSettings,
                    onOpenSharing = { viewModel.navigate(AppRoute.PhoneNotificationSettings, AppRoute.PhoneInboxSettings) },
                )
            }
            entry<AppRoute.PendingEuiccNotifications>(swipeDismiss = swipeBackDirection) {
                val scroll = MiuixScrollBehavior()
                val backdrop = rememberAppBackdrop()
                val listState = rememberLazyListState()
                Scaffold(containerColor = MiuixTheme.colorScheme.surface,
                    topBar = {
                        Os4TopAppBar(title = stringResource(app.hyperlpa.R.string.phone_inbox_pending_euicc),
                            backdrop = backdrop, scrollBehavior = scroll, viewport = rememberHeaderViewport(listState),
                            navigationIcon = {
                                IconButton(onClick = { viewModel.navigateBack(AppRoute.PendingEuiccNotifications) }) {
                                    Os4BackIcon(stringResource(app.hyperlpa.R.string.common_back))
                                }
                            })
                    }) { padding ->
                    Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
                        NotificationsScreen(state = currentState.value, listState = listState,
                            modifier = Modifier.fillMaxSize().horizontalCutoutPadding(),
                            contentPadding = padding, scrollBehavior = scroll,
                            onProcess = viewModel::processNotification, onDelete = viewModel::deleteNotification,
                            refreshPending = viewModel.profileRefreshPending, onRefresh = viewModel::refreshProfiles,
                            retryPending = viewModel.profileRetryPending, onRetry = viewModel::retryProfiles)
                    }
                }
            }
            entry<AppRoute.PhoneNotificationSettings>(swipeDismiss = swipeBackDirection) {
                app.hyperlpa.ui.screens.PhoneNotificationSettingsScreen(
                    viewModel.remoteDevices, { viewModel.navigateBack(AppRoute.PhoneNotificationSettings) },
                    onOpenHistory = { viewModel.navigate(AppRoute.PhoneNotificationHistory("local"), AppRoute.PhoneNotificationSettings) },
                    apps = viewModel.phoneNotificationApps.collectAsStateWithLifecycle().value,
                )
            }
            entry<AppRoute.PhoneNotificationHistory>(swipeDismiss = swipeBackDirection) { route ->
                Os4MenuHost(active = backStack.lastOrNull() == route) {
                    app.hyperlpa.ui.screens.PhoneNotificationHistoryScreen(
                        viewModel.remoteDevices, route.deviceId, { viewModel.navigateBack(route) },
                    )
                }
            }
            entry<AppRoute.ReaderSettings>(swipeDismiss = swipeBackDirection) {
                ReaderSettingsScreen(
                    state = currentState.value,
                    onBack = { viewModel.navigateBack(AppRoute.ReaderSettings) },
                    viewModel = viewModel,
                    bluetoothReaderState = currentBluetoothReaderState.value,
                    onRefreshReaders = { viewModel.refreshReaders().join() },
                    onRequestBluetoothPermission = {
                        currentOnRequestBluetoothPermission.value()
                    },
                    onOpenBluetoothSettings = { currentOnOpenBluetoothSettings.value() },
                    onOpenRemoteReaders = { viewModel.navigate(AppRoute.RemoteReaders, AppRoute.ReaderSettings) },
                )
            }
            entry<AppRoute.RemoteReaders>(swipeDismiss = swipeBackDirection) {
                RemoteReadersScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.RemoteReaders) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.CompatibilityWizard>(swipeDismiss = swipeBackDirection) {
                CompatibilityWizardScreen(
                    state = currentState.value,
                    firstRun = false,
                    onBack = { viewModel.navigateBack(AppRoute.CompatibilityWizard) },
                    onRefreshReaders = { viewModel.refreshReaders().join() },
                    onContinue = viewModel::dismissCompatibilityWizard,
                    bluetoothReaderState = currentBluetoothReaderState.value,
                    onOpenReaderSettings = {
                        viewModel.navigate(AppRoute.ReaderSettings, AppRoute.CompatibilityWizard)
                    },
                    onOpenRemoteDevices = {
                        viewModel.navigate(AppRoute.RemoteDevices, AppRoute.CompatibilityWizard)
                    },
                )
            }
            entry<AppRoute.FirstRunSetup>(
                transition = InstantNavTransition,
                swipeDismiss = NavSwipeDirection.None,
            ) {
                val language by viewModel.appLanguageState.collectAsStateWithLifecycle()
                val locales = LocalConfiguration.current.locales
                LaunchedEffect(locales) { viewModel.refreshAppLanguage(locales) }
                OnboardingScreen(
                    state = currentState.value,
                    language = language,
                    onSelectLanguage = viewModel::selectAppLanguage,
                    bluetoothReaderState = currentBluetoothReaderState.value,
                    onPreferenceChange = viewModel::setOnboardingPreference,
                    onLayoutChange = viewModel::setProfileLayout,
                    onCheckReader = { reader ->
                        if (viewModel.enableOnboardingReader(reader)) when {
                            reader == OnboardingReader.BLUETOOTH && !currentBluetoothReaderState.value.permissionGranted ->
                                currentOnRequestBluetoothPermission.value()
                            reader == OnboardingReader.BLUETOOTH && !currentBluetoothReaderState.value.adapterEnabled ->
                                currentOnOpenBluetoothSettings.value()
                            else -> viewModel.checkOnboardingReader(reader).join()
                        }
                    },
                    onOpenPairedDevices = { viewModel.navigate(AppRoute.RemoteDevices, AppRoute.FirstRunSetup) },
                    onFinish = viewModel::finishFirstRunSetup,
                    finishing = viewModel.finishingFirstRun,
                    active = backStack.lastOrNull() == AppRoute.FirstRunSetup,
                    launchUptimeMs = launchUptimeMs,
                )
            }
            entry<AppRoute.NotificationSettings>(swipeDismiss = swipeBackDirection) {
                NotificationSettingsScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.NotificationSettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.NotificationHistory>(swipeDismiss = swipeBackDirection) {
                NotificationHistoryScreen(
                    state = currentState.value,
                    onBack = { viewModel.navigateBack(AppRoute.NotificationHistory) },
                    onDeleteHistoryEntry = viewModel::deleteNotificationHistoryEntry,
                    onResendNotification = viewModel::resendNotification,
                    onRefreshHistory = viewModel::refreshNotificationHistory,
                    onClearLocalHistory = viewModel::clearLocalNotificationHistory,
                )
            }
            entry<AppRoute.AppearanceSettings>(swipeDismiss = swipeBackDirection) {
                AppearanceSettingsScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.AppearanceSettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.ProfileDisplaySettings>(swipeDismiss = swipeBackDirection) {
                ProfileDisplaySettingsScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.ProfileDisplaySettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.PrivacySettings>(swipeDismiss = swipeBackDirection) {
                PrivacySettingsScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.PrivacySettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.AdvancedSettings>(swipeDismiss = swipeBackDirection) {
                AdvancedSettingsScreen(
                    settings = currentState.value.settings,
                    onBack = { viewModel.navigateBack(AppRoute.AdvancedSettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.BackupRestoreSettings>(swipeDismiss = swipeBackDirection) {
                BackupRestoreSettingsScreen(
                    onBack = { viewModel.navigateBack(AppRoute.BackupRestoreSettings) },
                    viewModel = viewModel,
                )
            }
            entry<AppRoute.AidManager>(swipeDismiss = swipeBackDirection) {
                AidManagerScreen(
                    aids = currentState.value.settings.isdrAids,
                    onBack = { viewModel.navigateBack(AppRoute.AidManager) },
                    onSave = viewModel::setIsdrAids,
                )
            }
            entry<AppRoute.TagsAndReminders>(swipeDismiss = swipeBackDirection) {
                TagsAndRemindersScreen(settings = currentState.value.settings, onBack = { viewModel.navigateBack(AppRoute.TagsAndReminders) },
                    onOpenTagManager = { viewModel.navigate(AppRoute.TagManager, AppRoute.TagsAndReminders) },
                    onOpenReminderSettings = { viewModel.navigate(AppRoute.ReminderSettings, AppRoute.TagsAndReminders) })
            }
            entry<AppRoute.ReminderSettings>(swipeDismiss = swipeBackDirection) {
                app.hyperlpa.ui.screens.ReminderSettingsScreen(
                    settings = currentState.value.settings,
                    notificationPermissionGranted = currentNotificationPermissionGranted.value,
                    onBack = { viewModel.navigateBack(AppRoute.ReminderSettings) },
                    onOpenScheduledReminders = { viewModel.navigate(AppRoute.ScheduledReminders, AppRoute.ReminderSettings) },
                    onSetRemindersEnabled = viewModel::setScheduledReminders,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onTestNotification = onTestProfileReminder,
                )
            }
            entry<AppRoute.TagManager>(swipeDismiss = swipeBackDirection) {
                TagManagerScreen(
                    profiles = currentState.value.allProfiles,
                    initializing = currentState.value.awaitingInitialReader,
                    onBack = { viewModel.navigateBack(AppRoute.TagManager) },
                    onSetTags = viewModel::setProfileTags,
                )
            }
            entry<AppRoute.ScheduledReminders>(swipeDismiss = swipeBackDirection) {
                ScheduledRemindersScreen(
                    profiles = currentState.value.allProfiles,
                    initializing = currentState.value.awaitingInitialReader,
                    onBack = { viewModel.navigateBack(AppRoute.ScheduledReminders) },
                    onOpen = { profile -> viewModel.navigate(AppRoute.ProfileDetails(profile.iccid), AppRoute.ScheduledReminders) },
                )
            }
            entry<AppRoute.Statistics>(swipeDismiss = swipeBackDirection) {
                StatisticsScreen(
                    profiles = currentState.value.allProfiles,
                    initializing = currentState.value.awaitingInitialReader,
                    notifications = currentState.value.lpa.notifications,
                    onBack = { viewModel.navigateBack(AppRoute.Statistics) },
                )
            }
            entry<AppRoute.Logs>(swipeDismiss = swipeBackDirection) {
                LogsScreen(
                    logs = currentState.value.lpa.logs,
                    onBack = { viewModel.navigateBack(AppRoute.Logs) },
                    onExportSupportReport = viewModel::exportSupportReport,
                )
            }
            entry<AppRoute.About>(swipeDismiss = swipeBackDirection) {
                val motion = top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope.current
                AboutScreen(
                    onBack = { viewModel.navigateBack(AppRoute.About) },
                    animateBackground = !motion.isRunning,
                    artwork = aboutArtwork.value,
                )
            }
        }

            val remoteSaving by viewModel.remoteDevices.remoteSaving.collectAsStateWithLifecycle()
            OperationProgressDialog(
                operation = state.lpa.operation,
                remoteSaving = remoteSaving,
                onLockChange = viewModel::updateOperationPopupLock,
            )
            OperationFailureDialog(
                failure = state.lpa.failure.takeUnless { viewModel.operationPopupLocked },
                onDismiss = viewModel::clearFailure,
            )
            LastEnabledProfileDisableDialog(
                show = state.pendingProfileDisableConfirmation != null,
                onCancel = viewModel::cancelLastEnabledProfileDisable,
                onConfirm = viewModel::confirmLastEnabledProfileDisable,
            )
                }
            }
            }
            AppearanceEditorOverlay(
                editorState = appearanceEditor,
                settings = state.settings,
                hasRealProfiles = state.lpa.profiles.isNotEmpty(),
                motion = editorMotion,
                editorBackdrop = editorBackdrop,
                onUpdateDraft = viewModel::updateAppearanceDraft,
                onSelectPreviewTab = viewModel::setAppearanceEditorPreviewTab,
                onToggleSampleProfiles = viewModel::setAppearanceEditorSampleProfiles,
                onConsumeInitialSheet = viewModel::consumeAppearanceEditorInitialSheet,
                onCancel = viewModel::cancelAppearanceEditor,
                onApply = viewModel::applyAppearanceEditor,
                onExitFinished = viewModel::finishAppearanceEditorExit,
            )
            }
        }
    }
}

@Composable
private fun RootTabBackHandler(
    rootTabBack: RootTabBackState,
    isRootRoute: Boolean,
) {
    val navigationEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navigationEventState,
        isBackEnabled = isRootRoute && rootTabBack.targetPage.value != AppTab.PROFILES.ordinal,
        onBackCompleted = { rootTabBack.onBack() },
    )
}

internal fun hasProviderIcon(
    providerName: String?,
    providerIcons: Map<String, String>,
): Boolean = providerIconKey(providerName)?.let(providerIcons::containsKey) == true

@Composable
private fun MainShell(
    state: HyperLpaUiState,
    viewModel: HyperLpaViewModel,
    bluetoothReaderState: BluetoothReaderUiState,
    onResolveReaderAccess: () -> Unit,
    snackbarHostState: SnackbarHostState,
    rootTabBack: RootTabBackState,
) {
    val inbox by viewModel.remoteDevices.phoneInbox.collectAsStateWithLifecycle()
    val arrivalCount = remember(inbox) { inbox.values.sumOf { history -> history.messages.count(history::isNew) } }
    val currentArrivalCount = rememberUpdatedState(arrivalCount)
    val arrivalDescription = stringResource(app.hyperlpa.R.string.phone_inbox_new_arrivals)
    val inboxBadge: @Composable () -> Unit = remember(arrivalDescription) {
        {
            MutationVisibility(currentArrivalCount.value > 0, resize = false) {
                Badge(modifier = Modifier.semantics {
                    contentDescription = arrivalDescription
                })
            }
        }
    }
    val tabs = AppTab.entries
    // Seed the pager from restored navigation. SyncSelectedTabEffect handles later changes.
    val initialTab = remember(viewModel) { viewModel.selectedTabSnapshot() }
    val pagerState = rememberPagerState(initialPage = initialTab.ordinal) { tabs.size }
    val mainPagerState = rememberMainPagerState(pagerState, rootTabBack)
    val scrollBehaviors = tabs.map { MiuixScrollBehavior() }
    val navTransition = LocalNavTransitionScope.current
    val maxBeyondViewportPages = (tabs.size - 1).coerceAtLeast(1)
    var beyondViewportPageCount by remember { mutableIntStateOf(1) }
    LaunchedEffect(navTransition, maxBeyondViewportPages) {
        if (beyondViewportPageCount >= maxBeyondViewportPages) return@LaunchedEffect
        snapshotFlow { !navTransition.isRunning && navTransition.relativeDepth == 0f }.first { it }
        withFrameNanos { }
        beyondViewportPageCount = maxBeyondViewportPages
    }

    rootTabBack.onBack = remember(mainPagerState) {
        { mainPagerState.animateToPage(AppTab.PROFILES.ordinal) }
    }

    val appearanceEditor by viewModel.appearanceEditor.collectAsStateWithLifecycle()
    val useSampleProfiles = appearanceEditor.visible && appearanceEditor.useSampleProfiles
    val otherPreviewTab = if (appearanceEditor.returnTab == AppTab.PROFILES) AppTab.SETTINGS else AppTab.PROFILES
    val showOtherPreview = appearanceEditor.visible && appearanceEditor.previewTab == otherPreviewTab
    val otherPreviewProgress = remember { Animatable(0f) }
    LaunchedEffect(appearanceEditor.visible, appearanceEditor.sessionId, showOtherPreview) {
        if (!appearanceEditor.visible) {
            otherPreviewProgress.snapTo(0f)
        } else {
            otherPreviewProgress.animateTo(
                targetValue = if (showOtherPreview) 1f else 0f,
                animationSpec = tween(280, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
            )
        }
    }
    val renderOtherPreview by remember {
        derivedStateOf { otherPreviewProgress.value > 0.001f }
    }
    LaunchedEffect(
        appearanceEditor.visible,
        appearanceEditor.applying,
        appearanceEditor.exiting,
        appearanceEditor.previewTab,
        appearanceEditor.returnTab,
    ) {
        if (
            appearanceEditor.visible &&
            appearanceEditor.applying &&
            appearanceEditor.exiting &&
            appearanceEditor.previewTab != appearanceEditor.returnTab
        ) {
            snapshotFlow { otherPreviewProgress.value >= 0.99f }.first { it }
            mainPagerState.snapToPage(appearanceEditor.previewTab.ordinal)
        }
    }

    LaunchedEffect(pagerState.currentPage) { mainPagerState.syncPage() }
    SyncSelectedTabEffect(
        viewModel = viewModel,
        pagerState = pagerState,
        mainPagerState = mainPagerState,
        inboxKey = inbox,
        arrivalCount = arrivalCount,
        appearanceEditorVisible = appearanceEditor.visible,
    )

    val displayedSelectedPage = if (appearanceEditor.visible) {
        appearanceEditor.previewTab.ordinal
    } else {
        mainPagerState.selectedPage
    }
    val previewSlideDirection = if (otherPreviewTab == AppTab.PROFILES) -1f else 1f

    val navigationItems = listOf(
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_profiles), remember { MiuixIcons.Symbol.BankCards.toImageVector() }),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_notifications), remember { MiuixIcons.Symbol.Messages.toImageVector() }),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_tools), remember { MiuixIcons.Symbol.Tune.toImageVector() }),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_settings), remember { MiuixIcons.Symbol.Settings.toImageVector() }),
    )
    val isWide = rememberIsWideWindow()
    val navigateTo: (Int) -> Unit = { index ->
        if (index != mainPagerState.selectedPage) mainPagerState.animateToPage(index)
    }
    val pagerContent: @Composable (Modifier, PaddingValues) -> Unit = { modifier, outerPadding ->
        Box(modifier) {
            MainTabPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = if (appearanceEditor.visible) otherPreviewProgress.value else 0f
                        if (p > 0.001f) {
                            alpha = 1f - p
                            translationX = -previewSlideDirection * size.width * 0.14f * p
                            val s = 1f - 0.03f * p
                            scaleX = s
                            scaleY = s
                        }
                    },
                beyondViewportPageCount = beyondViewportPageCount,
            ) { page ->
                val tab = tabs[page]
                MainTabPage(
                    tab = tab,
                    active = mainPagerState.selectedPage == page && viewModel.navigationBackStack.lastOrNull() == AppRoute.Shell,
                    state = state,
                    viewModel = viewModel,
                    scrollBehavior = scrollBehaviors[page],
                    outerPadding = outerPadding,
                    bluetoothReaderState = bluetoothReaderState,
                    onResolveReaderAccess = onResolveReaderAccess,
                    useSampleProfiles = useSampleProfiles,
                )
            }
            if (appearanceEditor.visible && renderOtherPreview) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = otherPreviewProgress.value
                            alpha = p
                            translationX = previewSlideDirection * size.width * 0.14f * (1f - p)
                            val s = 0.97f + 0.03f * p
                            scaleX = s
                            scaleY = s
                        },
                ) {
                    MainTabPage(
                        tab = otherPreviewTab,
                        active = false,
                        state = state,
                        viewModel = viewModel,
                        scrollBehavior = scrollBehaviors[otherPreviewTab.ordinal],
                        outerPadding = outerPadding,
                        bluetoothReaderState = bluetoothReaderState,
                        onResolveReaderAccess = onResolveReaderAccess,
                        useSampleProfiles = useSampleProfiles,
                    )
                }
            }
        }
    }

    if (isWide) {
        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
        ) { _ ->
            Row(Modifier.fillMaxSize()) {
                NavigationRail {
                    navigationItems.forEachIndexed { index, item ->
                        NavigationRailItem(
                            selected = displayedSelectedPage == index,
                            onClick = { navigateTo(index) },
                            icon = item.icon,
                            label = item.label,
                            badge = inboxBadge.takeIf { index == AppTab.NOTIFICATIONS.ordinal },
                        )
                    }
                }
                pagerContent(
                    Modifier.weight(1f).fillMaxHeight(),
                    PaddingValues(0.dp),
                )
            }
        }
    } else {
        val profilesLoading = !useSampleProfiles && state.isProfilesLoading && displayedSelectedPage == AppTab.PROFILES.ordinal
        val backdrop = rememberAppBackdrop()
        val showLabels = state.settings.navigationLabels == NavigationLabels.ICON_AND_TEXT
        val glassNavigationItems = remember(navigationItems, showLabels, arrivalDescription) {
            navigationItems.mapIndexed { index, item ->
                GlassNavigationItem(
                    icon = item.icon,
                    label = item.label.takeIf { showLabels },
                    contentDescription = item.label,
                    badge = inboxBadge.takeIf { index == AppTab.NOTIFICATIONS.ordinal },
                )
            }
        }

        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
            bottomBar = {
                GlassNavigationBar(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    items = glassNavigationItems,
                    selectedIndex = displayedSelectedPage,
                    onSelect = navigateTo,
                    backdrop = backdrop,
                )
            },
        ) { padding ->
            BackdropViewport(backdrop, profilesLoading) { viewport -> pagerContent(viewport, padding) }
        }
    }
}

@Composable
private fun SyncSelectedTabEffect(
    viewModel: HyperLpaViewModel,
    pagerState: PagerState,
    mainPagerState: MainPagerState,
    inboxKey: Any,
    arrivalCount: Int,
    appearanceEditorVisible: Boolean,
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val tabs = AppTab.entries
    val inboxOpen = selectedTab == AppTab.NOTIFICATIONS && viewModel.navigationBackStack.lastOrNull() == AppRoute.Shell
    LaunchedEffect(inboxOpen, inboxKey) {
        if (inboxOpen && arrivalCount > 0) viewModel.remoteDevices.acknowledgePhoneInboxArrivals()
    }
    LaunchedEffect(selectedTab, appearanceEditorVisible) {
        if (!appearanceEditorVisible) {
            mainPagerState.animateToPage(selectedTab.ordinal)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to mainPagerState.navigating }
            .distinctUntilChanged()
            .collect { (page, navigating) ->
                // Cancelling one programmatic scroll can briefly settle its intermediate page.
                // Wait for the latest request to finish before publishing a page to the model,
                // otherwise that stale result can cancel the newer tab animation.
                if (navigating) return@collect
                val tab = tabs[page]
                if (tab != currentSelectedTab) viewModel.selectTab(tab)
            }
    }
}

@Composable
private fun MainTabPage(
    tab: AppTab,
    active: Boolean,
    state: HyperLpaUiState,
    viewModel: HyperLpaViewModel,
    scrollBehavior: ScrollBehavior,
    outerPadding: PaddingValues,
    bluetoothReaderState: BluetoothReaderUiState,
    onResolveReaderAccess: () -> Unit,
    useSampleProfiles: Boolean = false,
) {
    val profilesState = if (tab == AppTab.PROFILES && useSampleProfiles) {
        rememberAppearanceSampleState(state)
    } else {
        state
    }
    val profilesLoading = tab == AppTab.PROFILES && !useSampleProfiles && profilesState.isProfilesLoading
    val backdrop = rememberAppBackdrop()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val listViewport = rememberHeaderViewport(listState)
    var profilesViewport by remember { mutableStateOf(listViewport) }
    val viewport = if (tab == AppTab.PROFILES) profilesViewport else listViewport
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
                Os4TopAppBar(
                    title = stringResource(tab.titleRes),
                    backdrop = backdrop, viewport = viewport,
                    scrollBehavior = scrollBehavior,
                    actions = {
                        when (tab) {
                            AppTab.PROFILES -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = { viewModel.openAppearanceEditor() },
                                    modifier = Modifier.testTag("profiles-appearance-editor-button"),
                                ) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Theme, defaultSize = 28.dp),
                                        contentDescription = stringResource(app.hyperlpa.R.string.settings_appearance_theme),
                                    )
                                }
                                IconButton(onClick = { viewModel.navigate(AppRoute.DownloadProfile, AppRoute.Shell) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Download, defaultSize = 28.dp),
                                        contentDescription = stringResource(app.hyperlpa.R.string.action_download_profile),
                                    )
                                }
                            }
                            AppTab.NOTIFICATIONS -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = { viewModel.navigate(AppRoute.NotificationHistory, AppRoute.Shell) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Timer, defaultSize = 28.dp),
                                        contentDescription = stringResource(
                                            app.hyperlpa.R.string.notification_history_title,
                                        ),
                                    )
                                }
                                OverlayIconDropdownMenu(entry = DropdownEntry(buildList {
                                    add(DropdownItem(text = stringResource(app.hyperlpa.R.string.phone_inbox_alerts_title),
                                        onClick = { viewModel.navigate(AppRoute.PhoneInboxSettings, AppRoute.Shell) }))
                                    add(DropdownItem(text = stringResource(app.hyperlpa.R.string.remote_title),
                                        onClick = { viewModel.navigate(AppRoute.RemoteDevices, AppRoute.Shell) }))
                                })) {
                                    Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.More, defaultSize = 28.dp), stringResource(app.hyperlpa.R.string.remote_more_options))
                                }
                            }
                            AppTab.TOOLS,
                            AppTab.SETTINGS,
                            -> Unit
                        }
                    },
                )
        },
    ) { innerPadding ->
        val contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = outerPadding.calculateBottomPadding(),
        )
        val modifier = Modifier.fillMaxSize()
        BackdropViewport(backdrop, profilesLoading) { viewportModifier ->
            Box(viewportModifier.horizontalCutoutPadding()) {
            when (tab) {
                AppTab.PROFILES -> ProfilesScreen(
                    listState = listState, gridState = gridState, onViewportChanged = { profilesViewport = it },
                    state = profilesState,
                    modifier = modifier,
                    contentPadding = contentPadding,
                    scrollBehavior = scrollBehavior,
                    bluetoothReaderState = bluetoothReaderState,
                    onSearchChange = viewModel::updateSearchQuery,
                    onSelectReader = viewModel::connectReader,
                    onResolveReaderAccess = onResolveReaderAccess,
                    onOpenEuiccDetails = { viewModel.navigate(AppRoute.EuiccDetails, AppRoute.Shell) },
                    onOpenProfile = { profile -> viewModel.navigate(AppRoute.ProfileDetails(profile.iccid), AppRoute.Shell) },
                    onEnableChange = viewModel::setProfileEnabled,
                    onSetPinned = viewModel::setProfilePinned,
                    onRename = viewModel::renameProfile,
                    refreshPending = viewModel.profileRefreshPending,
                    onRefresh = viewModel::refreshProfiles,
                    retryPending = viewModel.profileRetryPending,
                    onRetry = viewModel::retryProfiles,
                )
                AppTab.NOTIFICATIONS -> {
                    val inbox by viewModel.remoteDevices.phoneInbox.collectAsStateWithLifecycle()
                    val remoteState by viewModel.remoteDevices.ui.collectAsStateWithLifecycle()
                    val notificationViews by viewModel.remoteDevices.phoneNotificationViews.collectAsStateWithLifecycle()
                    val inboxRefreshing by viewModel.remoteDevices.inboxRefreshing.collectAsStateWithLifecycle()
                    val inboxRefreshFailure by viewModel.remoteDevices.inboxRefreshFailure.collectAsStateWithLifecycle()
                    val inboxTarget by viewModel.phoneInboxTarget.collectAsStateWithLifecycle()
                    app.hyperlpa.ui.screens.PhoneNotificationInboxScreen(
                        listState = listState,
                        inbox = inbox, devices = remoteState, views = notificationViews, refreshing = inboxRefreshing,
                        refreshFailure = inboxRefreshFailure,
                        modifier = modifier, contentPadding = contentPadding, scrollBehavior = scrollBehavior,
                        pendingEuiccCount = state.lpa.notifications.size,
                        target = inboxTarget,
                        onTargetConsumed = { viewModel.phoneInboxTarget.value = null },
                        onArchive = { id, entry, archived -> viewModel.remoteDevices.archivePhoneInboxEntry(id, entry, archived) },
                        onDelete = { id, entry -> viewModel.remoteDevices.deletePhoneInboxEntry(id, entry) },
                        onRefresh = { deviceId -> viewModel.remoteDevices.refreshPhoneInbox(deviceId) },
                        onOpenDevices = { viewModel.navigate(AppRoute.RemoteDevices, AppRoute.Shell) },
                        onOpenPendingEuicc = { viewModel.navigate(AppRoute.PendingEuiccNotifications, AppRoute.Shell) },
                    )
                }
                AppTab.TOOLS -> ToolsScreen(
                    listState = listState,
                    state = state,
                    modifier = modifier,
                    contentPadding = contentPadding,
                    scrollBehavior = scrollBehavior,
                    onNavigate = { viewModel.navigate(it, AppRoute.Shell) },
                )
                AppTab.SETTINGS -> {
                    val languageState by viewModel.appLanguageState.collectAsStateWithLifecycle()
                    val configurationLocales = LocalConfiguration.current.locales
                    LaunchedEffect(configurationLocales) {
                        viewModel.refreshAppLanguage(configurationLocales)
                    }
                    SettingsScreen(
                        listState = listState,
                        state = state,
                        languageState = languageState,
                        onSelectLanguage = viewModel::selectAppLanguage,
                        modifier = modifier,
                        contentPadding = contentPadding,
                        scrollBehavior = scrollBehavior,
                        onNavigate = { viewModel.navigate(it, AppRoute.Shell) },
                        onOpenAppearanceEditor = viewModel::openAppearanceEditor,
                        active = active,
                    )
                }
            }
            }
        }
    }
}

@Composable
internal fun OnNavEntrySettled(key: Any?, onSettled: () -> Unit) {
    val motion = LocalNavTransitionScope.current
    val currentOnSettled by rememberUpdatedState(onSettled)
    LaunchedEffect(motion, key) {
        snapshotFlow { !motion.isRunning && motion.relativeDepth == 0f }.first { it }
        currentOnSettled()
    }
}

// Keep lower entries (including MainShell) composed through nested routes so closing
// depth-2+ pages never stalls rebuilding the shell, while culling draw once covered
// by two or more layers (keeping d == 1f warm so depth-1 closes avoid a frame-1 rebuild).
private object HyperLpaNavTransition : NavTransition by NavTransitions.MiuixDefault {
    override val opaqueDepth = 4f

    override fun Modifier.transformContent(scope: NavTransitionScope): Modifier =
        this then NavOcclusionCullElement(scope)
}

private data class NavOcclusionCullElement(
    val scope: NavTransitionScope,
) : ModifierNodeElement<NavOcclusionCullNode>() {
    override fun create() = NavOcclusionCullNode(scope)

    override fun update(node: NavOcclusionCullNode) {
        node.update(scope)
    }
}

private class NavOcclusionCullNode(
    private var scope: NavTransitionScope,
) : Modifier.Node(), DrawModifierNode {
    private var visible = derivedStateOf { scope.relativeDepth <= 1f }

    fun update(scope: NavTransitionScope) {
        if (this.scope === scope) return
        this.scope = scope
        visible = derivedStateOf { scope.relativeDepth <= 1f }
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (visible.value) drawContent()
    }
}

// No motion, no dim and a zero-length settle, so a stack correction never shows as a transition.
private val InstantNavTransition = navGraphicsTransition(
    motion = NavMotion(programmatic = NavSettleSpec.Tween(durationMillis = 0, easing = LinearEasing)),
    scrim = { 0f },
) {}

private val HyperLpaUiState.isProfilesLoading: Boolean
    get() = !lpa.initialized ||
        (lpa.operation is LpaOperation.DiscoveringReaders && lpa.profiles.isEmpty())

private val HyperLpaUiState.awaitingInitialReader: Boolean
    get() = !lpa.initialized || (lpa.selectedReader == null && settings.autoLoadProfiles &&
        (lpa.operation is LpaOperation.DiscoveringReaders || lpa.operation is LpaOperation.Connecting))

@Composable
private fun LastEnabledProfileDisableDialog(
    show: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(app.hyperlpa.R.string.last_profile_disable_title),
        summary = stringResource(app.hyperlpa.R.string.last_profile_disable_summary),
        onDismissRequest = onCancel,
    ) {
        DialogActionRow(
            onCancel = onCancel,
            confirmText = stringResource(app.hyperlpa.R.string.common_disable),
            destructive = true,
            onConfirm = onConfirm,
        )
    }
}

@Composable
private fun OperationFailureDialog(
    failure: app.hyperlpa.domain.model.OperationFailure?,
    onDismiss: () -> Unit,
) {
    var retained by remember { mutableStateOf(failure) }
    if (failure != null) retained = failure
    OverlayDialog(
        show = failure != null,
        title = retained?.title,
        summary = retained?.message,
        onDismissFinished = { if (failure == null) retained = null },
        onDismissRequest = onDismiss,
    ) {
        if (!retained?.diagnostic.isNullOrBlank()) {
            Text(
                text = retained?.diagnostic.orEmpty(),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(12.dp))
        }
        app.hyperlpa.ui.components.DialogActionButton(
            text = stringResource(app.hyperlpa.R.string.common_close),
            onClick = onDismiss, modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun OperationProgressDialog(
    operation: LpaOperation,
    remoteSaving: Boolean = false,
    onLockChange: (Boolean) -> Unit,
) {
    var showDelayedRemoteSaving by remember { mutableStateOf(false) }
    LaunchedEffect(remoteSaving) {
        if (remoteSaving) {
            kotlinx.coroutines.delay(450)
            showDelayedRemoteSaving = true
        } else {
            showDelayedRemoteSaving = false
        }
    }
    val title = when (operation) {
        is LpaOperation.Deleting -> stringResource(app.hyperlpa.R.string.operation_deleting_profile)
        is LpaOperation.Renaming -> stringResource(app.hyperlpa.R.string.operation_renaming_profile)
        is LpaOperation.Downloading -> null
        is LpaOperation.ProcessingNotification -> stringResource(
            app.hyperlpa.R.string.operation_processing_notification,
        )
        is LpaOperation.Resetting -> stringResource(app.hyperlpa.R.string.operation_resetting_euicc)
        LpaOperation.Idle,
        is LpaOperation.Connecting,
        is LpaOperation.DiscoveringReaders,
        is LpaOperation.Refreshing,
        is LpaOperation.Switching,
        -> if (showDelayedRemoteSaving) {
            stringResource(app.hyperlpa.R.string.operation_saving_remote)
        } else {
            null
        }
    }

    app.hyperlpa.ui.components.CompactProgressDialog(title, onLockChange)
}

@Composable
internal fun MainTabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
    beyondViewportPageCount: Int = (state.pageCount - 1).coerceAtLeast(1),
    pageContent: @Composable PagerScope.(Int) -> Unit,
) {
    val flingBehavior = PagerDefaults.flingBehavior(
        state = state,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    HorizontalPager(
        state = state,
        modifier = modifier.pagerGestureOverride(
            pagerState = state,
            flingBehavior = flingBehavior,
        ),
        // Miuix owns touch scrolling so a vertical fling cannot block a tab swipe.
        userScrollEnabled = false,
        flingBehavior = flingBehavior,
        pageNestedScrollConnection = PagerGestureNestedScrollConnection,
        beyondViewportPageCount = beyondViewportPageCount,
        overscrollEffect = null,
        pageContent = pageContent,
    )
}

@Stable
internal class MainPagerState(
    val pagerState: PagerState,
    private val scope: CoroutineScope,
    private val rootTabBack: RootTabBackState,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set
    var navigating by mutableStateOf(false)
        private set
    private var navigationJob: Job? = null

    fun animateToPage(target: Int) {
        if (target !in 0 until pagerState.pageCount || target == selectedPage) return
        navigationJob?.cancel()
        selectedPage = target
        rootTabBack.targetPage.value = target
        navigating = true
        navigationJob = scope.launch {
            val currentJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(target)
            } finally {
                if (navigationJob == currentJob) {
                    navigating = false
                    selectedPage = pagerState.currentPage
                    rootTabBack.targetPage.value = selectedPage
                }
            }
        }
    }

    fun snapToPage(target: Int) {
        if (target !in 0 until pagerState.pageCount) return
        navigationJob?.cancel()
        selectedPage = target
        rootTabBack.targetPage.value = target
        navigating = true
        navigationJob = scope.launch {
            val currentJob = coroutineContext.job
            try {
                pagerState.scrollToPage(target)
            } finally {
                if (navigationJob == currentJob) {
                    navigating = false
                    selectedPage = pagerState.currentPage
                    rootTabBack.targetPage.value = selectedPage
                }
            }
        }
    }

    fun syncPage() {
        if (!navigating) {
            selectedPage = pagerState.currentPage
            rootTabBack.targetPage.value = selectedPage
        }
    }
}

@Composable
private fun rememberMainPagerState(
    pagerState: PagerState,
    rootTabBack: RootTabBackState,
    scope: CoroutineScope = rememberCoroutineScope(),
): MainPagerState = remember(pagerState, rootTabBack, scope) {
    MainPagerState(pagerState, scope, rootTabBack)
}
