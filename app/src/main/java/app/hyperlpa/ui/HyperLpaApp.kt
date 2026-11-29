package app.hyperlpa.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.hyperlpa.data.settings.FloatingBottomBarStyle
import app.hyperlpa.data.settings.NavigationLabels
import app.hyperlpa.data.settings.NavigationStyle
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.ui.adaptive.rememberIsWideWindow
import app.hyperlpa.ui.components.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import app.hyperlpa.data.settings.ProfileLayout
import top.yukonga.miuix.kmp.glass.*
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShadows
import app.hyperlpa.ui.theme.LocalDarkTheme
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.appBackdropBlur
import app.hyperlpa.ui.components.liquid.NzbLiquidGlassNavigationBar
import app.hyperlpa.ui.components.rememberAppBackdrop
import app.hyperlpa.ui.navigation.AppRoute
import app.hyperlpa.ui.navigation.AppTab
import app.hyperlpa.ui.navigation.titleRes
import app.hyperlpa.ui.screens.AboutScreen
import app.hyperlpa.ui.screens.AdvancedSettingsScreen
import app.hyperlpa.ui.screens.AidManagerScreen
import app.hyperlpa.ui.screens.AppearanceSettingsScreen
import app.hyperlpa.ui.screens.BatchDownloadScreen
import app.hyperlpa.ui.screens.BackupRestoreSettingsScreen
import app.hyperlpa.ui.screens.CompatibilityWizardScreen
import app.hyperlpa.ui.screens.OnboardingScreen
import app.hyperlpa.ui.screens.DownloadProfileScreen
import app.hyperlpa.ui.screens.ScanQrCodeScreen
import app.hyperlpa.ui.screens.ProfileDownloadConfirmationScreen
import app.hyperlpa.ui.screens.ProfileDownloadResultScreen
import app.hyperlpa.ui.screens.EuiccDetailsScreen
import app.hyperlpa.ui.screens.LogsScreen
import app.hyperlpa.ui.screens.NotificationHistoryScreen
import app.hyperlpa.ui.screens.NotificationSettingsScreen
import app.hyperlpa.ui.screens.NotificationsScreen
import app.hyperlpa.ui.screens.PrivacySettingsScreen
import app.hyperlpa.ui.screens.ProfileDetailsScreen
import app.hyperlpa.ui.screens.ProfileDisplaySettingsScreen
import app.hyperlpa.ui.screens.ProfilesScreen
import app.hyperlpa.ui.screens.ReaderSettingsScreen
import app.hyperlpa.ui.screens.RemoteReadersScreen
import app.hyperlpa.ui.screens.ScheduledRemindersScreen
import app.hyperlpa.ui.screens.SettingsScreen
import app.hyperlpa.ui.screens.StatisticsScreen
import app.hyperlpa.ui.screens.TagManagerScreen
import app.hyperlpa.ui.screens.TagsAndRemindersScreen
import app.hyperlpa.ui.screens.ToolsScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import app.hyperlpa.ui.components.Os4IconDropdownMenu as OverlayIconDropdownMenu
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.Settings
import top.yukonga.miuix.kmp.icon.glass.Tune
import top.yukonga.miuix.kmp.icon.glass.Messages
import top.yukonga.miuix.kmp.icon.glass.BankCards
import top.yukonga.miuix.kmp.icon.glass.More
import top.yukonga.miuix.kmp.icon.glass.Timer
import top.yukonga.miuix.kmp.icon.glass.Download
import top.yukonga.miuix.kmp.icon.glass.ChevronBackward
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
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
    val navSurface = MiuixTheme.colorScheme.surface
    val swipeBackDirection = when (LocalLayoutDirection.current) {
        LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
        else -> NavSwipeDirection.LeftToRight
    }

    val navigationOwner = backStack.lastOrNull() as? AppRoute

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
    val profileNameRedaction = state.settings.profileNameRedaction
    val eidRedaction = state.settings.eidRedaction
    val iccidRedaction = state.settings.iccidRedaction
    CompositionLocalProvider(
        LocalMiuixSnackbar provides showSnackbar,
        LocalDialogBackdrop provides finishedPage,
        LocalPlainTextMotion provides { text, modifier, alignment, content ->
            key(profileNameRedaction, eidRedaction, iccidRedaction) {
                PreferenceTextMotion(text, modifier, alignment, content)
            }
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = navSurface,
            snackbarHost = {
                if (backStack.lastOrNull() != AppRoute.Shell) {
                    SnackbarHost(state = snackbarHostState)
                }
            },
        ) { _ ->
            Box(Modifier.fillMaxSize().then(if (finishedPage != null) Modifier.layerBackdrop(finishedPage) else Modifier)) {
                RootTabBackHandler(
                    rootTabBack = rootTabBack,
                    isRootRoute = backStack.size == 1 && backStack.lastOrNull() == AppRoute.Shell,
                )
                // Draw the saved start page and its loader immediately. The combined
                // data flow must not hold the whole page at zero opacity during startup.
                NavDisplay(
                backStack = backStack,
                onBack = { viewModel.navigateBack(navigationOwner) },
                transition = if (viewModel.instantNavigation) InstantNavTransition else NavTransitions.MiuixDefault,
                enablePredictiveBack = state.settings.predictiveBack,
                effects = NavDisplayEffects(
                    enableCornerClip = true,
                    cornerClipRadius = navCornerRadius,
                    cornerClipMode = NavCornerClipMode.Leading,
                    dimAmount = 0.5f,
                    blockInputDuringTransition = false,
                    backdropColor = navSurface,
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
                ProfileDetailsScreen(
                    profile = profile,
                    lpa = currentState.value.lpa,
                    settings = currentState.value.settings,
                    suggestedTags = currentState.value.profiles.flatMap { it.tags }.toSet(),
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
                transition = NavTransitions.MiuixDefault,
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
            entry<AppRoute.ScanQrCode>(transition = ScannerTransition, swipeDismiss = swipeBackDirection) {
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
                transition = NavTransitions.MiuixDefault,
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
                transition = NavTransitions.MiuixDefault,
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
                app.hyperlpa.ui.screens.RemoteDevicesScreen(
                    viewModel.remoteDevices, { viewModel.navigateBack(AppRoute.RemoteDevices) },
                    onOpenDevice = { viewModel.navigate(AppRoute.PhoneNotificationHistory(it), AppRoute.RemoteDevices) },
                    onOpenPhoneNotifications = { viewModel.navigate(AppRoute.PhoneNotificationSettings, AppRoute.RemoteDevices) },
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
                                    Icon(MiuixIcons.Glass.ChevronBackward, stringResource(app.hyperlpa.R.string.common_back))
                                }
                            })
                    }) { padding ->
                    NotificationsScreen(state = currentState.value, listState = listState,
                        modifier = Modifier.fillMaxSize().horizontalCutoutPadding().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                        contentPadding = padding, scrollBehavior = scroll,
                        onProcess = viewModel::processNotification, onDelete = viewModel::deleteNotification,
                        refreshPending = viewModel.profileRefreshPending, onRefresh = viewModel::refreshProfiles)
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
                )
            }
            entry<AppRoute.FirstRunSetup>(
                transition = InstantNavTransition,
                swipeDismiss = NavSwipeDirection.None,
            ) {
                OnboardingScreen(
                    state = currentState.value,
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

            OperationProgressDialog(operation = state.lpa.operation, onLockChange = viewModel::updateOperationPopupLock)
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
    val arrivalCount = remember(inbox) { inbox.values.sumOf { history -> history.entries.count(history::isNew) } }
    val arrivalDescription = stringResource(app.hyperlpa.R.string.phone_inbox_new_arrivals)
    val inboxBadge: @Composable () -> Unit = {
        MutationVisibility(arrivalCount > 0, resize = false) {
            Badge(modifier = Modifier.semantics {
                contentDescription = arrivalDescription
            })
        }
    }
    val inboxOpen = state.selectedTab == AppTab.NOTIFICATIONS && viewModel.navigationBackStack.lastOrNull() == AppRoute.Shell
    LaunchedEffect(inboxOpen, inbox) {
        if (inboxOpen && arrivalCount > 0) viewModel.remoteDevices.acknowledgePhoneInboxArrivals()
    }
    val tabs = AppTab.entries
    val pagerState = rememberPagerState(initialPage = state.selectedTab.ordinal) { tabs.size }
    val mainPagerState = rememberMainPagerState(pagerState, rootTabBack)
    val selectedTab by rememberUpdatedState(state.selectedTab)
    val scrollBehaviors = tabs.map { MiuixScrollBehavior() }

    rootTabBack.onBack = remember(mainPagerState) {
        { mainPagerState.animateToPage(AppTab.PROFILES.ordinal) }
    }

    LaunchedEffect(pagerState.currentPage) { mainPagerState.syncPage() }
    LaunchedEffect(state.selectedTab) {
        mainPagerState.animateToPage(state.selectedTab.ordinal)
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
                if (tab != selectedTab) viewModel.selectTab(tab)
            }
    }

    val navigationItems = listOf(
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_profiles), MiuixIcons.Glass.BankCards),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_notifications), MiuixIcons.Glass.Messages),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_tools), MiuixIcons.Glass.Tune),
        NavigationItem(stringResource(app.hyperlpa.R.string.nav_settings), MiuixIcons.Glass.Settings),
    )
    val isWide = rememberIsWideWindow()
    val navigateTo: (Int) -> Unit = { index ->
        if (index != mainPagerState.selectedPage) mainPagerState.animateToPage(index)
    }
    val pagerContent: @Composable (Modifier, PaddingValues) -> Unit = { modifier, outerPadding ->
        MainTabPager(
            state = pagerState,
            modifier = modifier,
        ) { page ->
            val tab = tabs[page]
            MainTabPage(
                tab = tab,
                state = state,
                viewModel = viewModel,
                scrollBehavior = scrollBehaviors[page],
                outerPadding = outerPadding,
                bluetoothReaderState = bluetoothReaderState,
                onResolveReaderAccess = onResolveReaderAccess,
            )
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
                            selected = mainPagerState.selectedPage == index,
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
        val profilesLoading = state.isProfilesLoading && mainPagerState.selectedPage == AppTab.PROFILES.ordinal
        val backdrop = rememberAppBackdrop(captureContent = !profilesLoading)
        val blurActive = backdrop != null
        val showLabels = state.settings.navigationLabels == NavigationLabels.ICON_AND_TEXT
        val regularBarColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface

        Scaffold(
            containerColor = MiuixTheme.colorScheme.surface,
            snackbarHost = { SnackbarHost(state = snackbarHostState) },
            bottomBar = {
                val floatingStyle = state.settings.floatingBottomBarStyle
                    .takeIf { state.settings.navigationStyle == NavigationStyle.FLOATING }
                MutationContent(floatingStyle to showLabels) { (shownStyle, showLabels) ->
                if (shownStyle != null) {
                    if (shownStyle == FloatingBottomBarStyle.IOS_LIKE) {
                        NzbLiquidGlassNavigationBar(
                            items = navigationItems,
                            badge = { index -> inboxBadge.takeIf { index == AppTab.NOTIFICATIONS.ordinal } },
                            selectedIndex = mainPagerState.selectedPage,
                            onItemClick = navigateTo,
                            backdrop = backdrop,
                            isBlurActive = blurActive,
                            isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f,
                            showLabels = showLabels,
                        )
                    } else {
                        GlassNavigationBar(
                            modifier = Modifier.horizontalCutoutPadding().padding(horizontal = 24.dp),
                            items = navigationItems.map { GlassNavigationItem(it.icon, if (showLabels) it.label else null, it.label) },
                            selectedIndex = mainPagerState.selectedPage, onSelect = navigateTo, backdrop = backdrop,
                            style = GlassDefaults.style(LocalDarkTheme.current),
                            stroke = GlassEdgeStrokes.forTheme(LocalDarkTheme.current),
                            badge = { index -> inboxBadge.takeIf { index == AppTab.NOTIFICATIONS.ordinal }?.invoke() },
                        )
                    }
                } else {
                    Box(Modifier.glassPanel(backdrop = backdrop,
                        shape = top.yukonga.miuix.kmp.material.GlassShape(0.dp),
                        style = GlassDefaults.style(LocalDarkTheme.current),
                        material = GlassNavigationBarDefaults.material(),
                        stroke = GlassEdgeStrokes.forTheme(LocalDarkTheme.current), shadow = null, shading = false)) {
                        NavigationBar(
                            color = regularBarColor,
                            mode = if (showLabels) {
                                NavigationBarDisplayMode.IconAndText
                            } else {
                                NavigationBarDisplayMode.IconOnly
                            },
                        ) {
                            navigationItems.forEachIndexed { index, item ->
                                NavigationBarItem(
                                    selected = mainPagerState.selectedPage == index,
                                    onClick = { navigateTo(index) },
                                    icon = item.icon,
                                    label = item.label,
                                    badge = inboxBadge.takeIf { index == AppTab.NOTIFICATIONS.ordinal },
                                )
                            }
                        }
                    }
                }
                }
            },
        ) { padding ->
            // Keep the capture's coordinates and layer through the first Profiles result.
            val viewport = Modifier.fillMaxSize()
            pagerContent(if (backdrop == null) viewport else viewport.layerBackdrop(backdrop), padding)
        }
    }
}

@Composable
private fun MainTabPage(
    tab: AppTab,
    state: HyperLpaUiState,
    viewModel: HyperLpaViewModel,
    scrollBehavior: ScrollBehavior,
    outerPadding: PaddingValues,
    bluetoothReaderState: BluetoothReaderUiState,
    onResolveReaderAccess: () -> Unit,
) {
    val inbox by viewModel.remoteDevices.phoneInbox.collectAsStateWithLifecycle()
    val remoteState by viewModel.remoteDevices.ui.collectAsStateWithLifecycle()
    val notificationViews by viewModel.remoteDevices.phoneNotificationViews.collectAsStateWithLifecycle()
    val inboxRefreshing by viewModel.remoteDevices.inboxRefreshing.collectAsStateWithLifecycle()
    val inboxRefreshFailure by viewModel.remoteDevices.inboxRefreshFailure.collectAsStateWithLifecycle()
    val inboxTarget by viewModel.phoneInboxTarget.collectAsStateWithLifecycle()
    val profilesLoading = tab == AppTab.PROFILES && state.isProfilesLoading
    val backdrop = rememberAppBackdrop(captureContent = !profilesLoading)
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
                            AppTab.PROFILES -> {
                                IconButton(onClick = { viewModel.navigate(AppRoute.DownloadProfile, AppRoute.Shell) }) {
                                    Icon(
                                        MiuixIcons.Glass.Download,
                                        contentDescription = stringResource(app.hyperlpa.R.string.action_download_profile),
                                    )
                                }
                            }
                            AppTab.NOTIFICATIONS -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(onClick = { viewModel.navigate(AppRoute.NotificationHistory, AppRoute.Shell) },
                                    shadow = GlassShadows.Float) {
                                    Icon(
                                        MiuixIcons.Glass.Timer,
                                        contentDescription = stringResource(
                                            app.hyperlpa.R.string.notification_history_title,
                                        ),
                                    )
                                }
                                OverlayIconDropdownMenu(shadow = GlassShadows.Float, entry = DropdownEntry(buildList {
                                    add(DropdownItem(text = stringResource(app.hyperlpa.R.string.phone_inbox_alerts_title),
                                        onClick = { viewModel.navigate(AppRoute.PhoneInboxSettings, AppRoute.Shell) }))
                                    add(DropdownItem(text = stringResource(app.hyperlpa.R.string.remote_title),
                                        onClick = { viewModel.navigate(AppRoute.RemoteDevices, AppRoute.Shell) }))
                                })) {
                                    Icon(MiuixIcons.Glass.More, stringResource(app.hyperlpa.R.string.remote_more_options))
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
        val viewport = modifier.horizontalCutoutPadding()
        Box(if (backdrop == null) viewport else viewport.layerBackdrop(backdrop)) {
            when (tab) {
                AppTab.PROFILES -> ProfilesScreen(
                    listState = listState, gridState = gridState, onViewportChanged = { profilesViewport = it },
                    state = state,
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
                )
                AppTab.NOTIFICATIONS -> app.hyperlpa.ui.screens.PhoneNotificationInboxScreen(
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
                AppTab.TOOLS -> ToolsScreen(
                    listState = listState,
                    state = state,
                    modifier = modifier,
                    contentPadding = contentPadding,
                    scrollBehavior = scrollBehavior,
                    onNavigate = { viewModel.navigate(it, AppRoute.Shell) },
                )
                AppTab.SETTINGS -> SettingsScreen(
                    listState = listState,
                    state = state,
                    modifier = modifier,
                    contentPadding = contentPadding,
                    scrollBehavior = scrollBehavior,
                    onNavigate = { viewModel.navigate(it, AppRoute.Shell) },
                )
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

// Keep the page behind Download Profile composed through the camera round trip.
// Rebuilding it at the end of Back otherwise stalls the last frame of the slide.
private object ScannerTransition : NavTransition by NavTransitions.MiuixDefault {
    override val opaqueDepth = 2f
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
private fun OperationProgressDialog(operation: LpaOperation, onLockChange: (Boolean) -> Unit) {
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
        -> null
    }

    app.hyperlpa.ui.components.CompactProgressDialog(title, onLockChange)
}

@Composable
internal fun MainTabPager(
    state: PagerState,
    modifier: Modifier = Modifier,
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
        beyondViewportPageCount = 1,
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
