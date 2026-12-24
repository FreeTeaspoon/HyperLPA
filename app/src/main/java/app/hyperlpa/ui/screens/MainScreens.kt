@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package app.hyperlpa.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.history.NotificationHistoryAction
import app.hyperlpa.data.history.NotificationHistoryEntry
import app.hyperlpa.data.history.NotificationHistoryStatus
import app.hyperlpa.data.history.NotificationHistoryTrigger
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.domain.model.LpaNotification
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.NotificationOperation
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.domain.model.takeUnicodeCodePoints
import app.hyperlpa.reminders.formatReminderDate
import app.hyperlpa.ui.AppLanguageState
import app.hyperlpa.ui.BluetoothReaderAvailability
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.adaptive.CenteredContent
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.EmptyState
import app.hyperlpa.ui.components.ErrorState
import app.hyperlpa.ui.components.ExpansionHeightSpring
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.InlineMetadata
import app.hyperlpa.ui.components.LoadingState
import app.hyperlpa.ui.components.MishkaPageContent
import app.hyperlpa.ui.components.MutationContent
import app.hyperlpa.ui.components.MutationVisibility
import app.hyperlpa.ui.components.Os4BottomSheet as OverlayBottomSheet
import app.hyperlpa.ui.components.Os4BottomSheet as WindowBottomSheet
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
import app.hyperlpa.ui.components.Os4DropdownPreference as OverlayDropdownPreference
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import app.hyperlpa.ui.components.PagePullToRefresh
import app.hyperlpa.ui.components.PageStart
import app.hyperlpa.ui.components.PageStateHost
import app.hyperlpa.ui.components.PageStateKind
import app.hyperlpa.ui.components.PreferenceExpansion
import app.hyperlpa.ui.components.PreferenceValueExpansion
import app.hyperlpa.ui.components.ProfileArtworkState
import app.hyperlpa.ui.components.ProfileTagChips
import app.hyperlpa.ui.components.ProfilesStateIcon
import app.hyperlpa.ui.components.ReaderStateIcon
import app.hyperlpa.ui.components.RefreshHeaderTopGap
import app.hyperlpa.ui.components.ResolvedProfileArtwork
import app.hyperlpa.ui.components.RowInsertion
import app.hyperlpa.ui.components.RowRemoval
import app.hyperlpa.ui.components.ScrollablePageState
import app.hyperlpa.ui.components.SectionHeading
import app.hyperlpa.ui.components.TextInputDialog
import app.hyperlpa.ui.components.fillRemainingHeight
import app.hyperlpa.ui.components.formatProfileDisplayName
import app.hyperlpa.ui.components.inlinePageStateItem
import app.hyperlpa.ui.components.matchLegacyExtendedIconSize
import app.hyperlpa.ui.components.pageStateTransition
import app.hyperlpa.ui.components.profileCountryFlag
import app.hyperlpa.ui.components.redactIdentifier
import app.hyperlpa.ui.components.rememberOverscrollOffsetCallback
import app.hyperlpa.ui.components.rememberProfileArtworkBitmaps
import app.hyperlpa.ui.components.rememberRevealList
import app.hyperlpa.ui.components.rowMutation
import app.hyperlpa.ui.navigation.AppRoute
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton as PlainIconButton
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import app.hyperlpa.ui.components.rememberMeasuredScrollBarAdapter
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Bluetooth
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.NoNetwork2
import top.yukonga.miuix.kmp.icon.symbol.NotificationReminders
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ProfilesScreen(
    state: HyperLpaUiState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    bluetoothReaderState: BluetoothReaderUiState,
    onSearchChange: (String) -> Unit,
    onSelectReader: (String) -> Unit,
    onResolveReaderAccess: () -> Unit,
    onOpenEuiccDetails: () -> Unit,
    onOpenProfile: (ProfileInfo) -> Unit,
    onEnableChange: (String, Boolean) -> Unit,
    onSetPinned: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit,
    refreshPending: Boolean = false,
    onRefresh: () -> Unit,
    retryPending: Boolean = false,
    onRetry: () -> Unit = onRefresh,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = rememberLazyGridState(),
    onViewportChanged: (app.hyperlpa.ui.components.HeaderViewport) -> Unit = {},
) {
    // Keep both layout positions alive while switching between list and waterfall.
    // Keep the selected profile in a holder so only the overlay reads its value. A long press
    // must not invalidate the home list while the bottom-sheet entrance animation is running.
    val profileActionsState = remember { mutableStateOf<ProfileInfo?>(null) }
    val profiles = state.profiles
    val connection = state.lpa.operation as? LpaOperation.Connecting
    val shownReader = connection?.readerId?.let { targetId ->
        state.lpa.readers.firstOrNull { it.id == targetId }
    } ?: state.lpa.selectedReader
    val profileSwitchLocked = state.lpa.operation !is LpaOperation.Idle || state.lpa.readerSnapshotPendingRefresh ||
        state.requestedProfileSwitchIccid != null
    val readerSelectionEnabled = state.requestedProfileSwitchIccid == null &&
        (state.lpa.operation is LpaOperation.Idle || state.lpa.operation is LpaOperation.Connecting)
    val artworkLoadState = rememberProfileArtworkBitmaps(
        profiles = profiles,
        cloudIcons = state.operatorIcons,
        enabled = state.settings.showProfileIconOnHome,
        readerId = state.lpa.selectedReaderId,
        cloudIconLookupEnabled = state.settings.loadOperatorIcons,
        cloudIconLookupPending = state.settings.loadOperatorIcons && !state.profileEnrichmentReady,
    )
    val lastPageState = remember { LastPageState() }
    val hasNoSearchResults = state.searchQuery.isNotBlank() &&
        state.lpa.profiles.isNotEmpty() &&
        profiles.isEmpty()
    val loadingMessage = if (connection != null) {
        stringResource(
            R.string.profiles_connecting_reader,
            connection.readerName,
        )
    } else {
        stringResource(
            if (state.lpa.profiles.isEmpty()) {
                R.string.reader_loading
            } else {
                R.string.operation_reading_profiles
            },
        )
    }
    val noReaderTitle = when (bluetoothReaderState.availability) {
        BluetoothReaderAvailability.PERMISSION_REQUIRED -> stringResource(
            app.hyperlpa.R.string.reader_bluetooth_permission_required_title,
        )
        BluetoothReaderAvailability.BLUETOOTH_OFF -> stringResource(
            app.hyperlpa.R.string.reader_bluetooth_off_title,
        )
        else -> stringResource(app.hyperlpa.R.string.reader_none_title)
    }
    val noReaderIcon = when (bluetoothReaderState.availability) {
        BluetoothReaderAvailability.PERMISSION_REQUIRED -> MiuixIcons.Symbol.Bluetooth
        BluetoothReaderAvailability.BLUETOOTH_OFF -> MiuixIcons.Symbol.NoNetwork2
        else -> ReaderStateIcon
    }
    val pageState = profilesPageState(
        state.lpa, profiles, refreshPending = refreshPending, retryPending = retryPending,
        awaitInitialContent = lastPageState.kind == PageStateKind.LOADING,
    )
    val inlineReaderLoading = !retryPending && pageState == PageStateKind.LOADING && connection != null &&
        lastPageState.kind != PageStateKind.LOADING
    val hostState = if (pageState == PageStateKind.LOADING && !inlineReaderLoading) {
        PageStateKind.LOADING
    } else {
        PageStateKind.CONTENT
    }
    val useGrid = state.settings.profileLayout == ProfileLayout.WATERFALL
    val visibleProfiles = if (pageState == PageStateKind.CONTENT) profiles else emptyList()
    val activeViewport = if (useGrid) app.hyperlpa.ui.components.rememberHeaderViewport(gridState)
        else app.hyperlpa.ui.components.rememberHeaderViewport(listState)
    SideEffect { onViewportChanged(activeViewport) }
    SideEffect { lastPageState.kind = hostState }
    val isRefreshing = refreshPending
    val stateModel = when (pageState) {
        PageStateKind.LOADING -> ProfilesStateModel(kind = PageStateKind.LOADING, title = loadingMessage)
        PageStateKind.ERROR -> ProfilesStateModel(
            kind = PageStateKind.ERROR,
            title = noReaderTitle,
            icon = noReaderIcon,
        )
        PageStateKind.EMPTY -> ProfilesStateModel(
            kind = PageStateKind.EMPTY,
            title = stringResource(
                when {
                    state.lpa.selectedReader == null -> R.string.profiles_choose_reader
                    hasNoSearchResults -> R.string.profiles_none_found
                    else -> R.string.profiles_none_installed
                },
            ),
            icon = when {
                state.lpa.selectedReader == null -> ReaderStateIcon
                hasNoSearchResults -> MiuixIcons.Symbol.Search
                else -> ProfilesStateIcon
            },
        )
        PageStateKind.CONTENT -> null
    }
    val listTopPadding = contentPadding.calculateTopPadding() + ProfilesFirstCardGap
    val bottomInset = maxOf(contentPadding.calculateBottomPadding(), with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.foundation.layout.WindowInsets.ime.getBottom(this).toDp()
    })
    val listBottomPadding = bottomInset + 24.dp
    val stateContent: @Composable (Modifier) -> Unit = { fillModifier ->
        AnimatedContent(
            // The refresh indicator reports progress itself during a pull.
            targetState = stateModel,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = { pageStateTransition() },
            contentAlignment = Alignment.TopCenter,
            contentKey = { it?.kind },
            label = "profiles-state",
        ) { model ->
            if (model != null) when (model.kind) {
                PageStateKind.LOADING -> LoadingState(
                    message = model.title,
                    modifier = fillModifier,
                )
                PageStateKind.ERROR -> ErrorState(
                    title = model.title,
                    modifier = fillModifier,
                    icon = model.icon,
                    actionText = stringResource(R.string.common_retry),
                    onAction = { onResolveReaderAccess(); onRetry() },
                )
                PageStateKind.EMPTY -> EmptyState(
                    title = model.title,
                    modifier = fillModifier,
                    icon = model.icon,
                    actionText = stringResource(R.string.common_clear).takeIf { hasNoSearchResults },
                    onAction = { onSearchChange("") }.takeIf { hasNoSearchResults },
                )
                PageStateKind.CONTENT -> Unit
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PagePullToRefresh(
            suppressRefresh = pageState == PageStateKind.LOADING || pageState == PageStateKind.ERROR,
            isRefreshing = isRefreshing,
            enabled = state.lpa.initialized && (state.lpa.operation is LpaOperation.Idle || isRefreshing),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().overScrollVertical(
                onOffsetChanged = rememberOverscrollOffsetCallback(scrollBehavior),
            ),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + RefreshHeaderTopGap,
                bottom = contentPadding.calculateBottomPadding(),
            ),
            topAppBarScrollBehavior = scrollBehavior,

        ) {
            CenteredContent { sidePadding ->
                PageStateHost(state = hostState) { result ->
                if (result == PageStateKind.LOADING) {
                    // Same area as the list's state item, so loading lines up with what follows it.
                    LoadingState(
                        message = loadingMessage,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = listTopPadding, bottom = listBottomPadding),
                    )
                } else {
                    val profilePlacementSpec = rememberProfilePlacementSpec(visibleProfiles, state.settings)
                    // Keep the reader dropdown attached while its selection changes and the menu closes.
                    AnimatedContent(
                    targetState = useGrid,
                    transitionSpec = { pageStateTransition() },
                    label = "profile-layout",
                ) { grid ->
                    if (grid) {
                    Box(Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(280.dp),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic(),
                        overscrollEffect = null,
                        contentPadding = PaddingValues(
                            start = sidePadding,
                            end = sidePadding,
                            top = listTopPadding,
                            bottom = listBottomPadding,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                            ProfilesHeader(
                                state = state,
                                shownReader = shownReader,
                                reading = inlineReaderLoading,
                                enabled = readerSelectionEnabled,
                                onSearchChange = onSearchChange,
                                onSelectReader = onSelectReader,
                                onOpenEuiccDetails = onOpenEuiccDetails,
                            )
                        }
                        items(visibleProfiles, key = ProfileInfo::iccid, contentType = { "profile" }) { profile ->
                            ProfileCard(
                                profile = profile,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = RowInsertion,
                                    placementSpec = profilePlacementSpec,
                                    fadeOutSpec = RowRemoval,
                                ),
                                artwork = artworkLoadState.artwork(profile.iccid),
                                state = state,
                                switchEnabled = !profileSwitchLocked,
                                onOpen = { onOpenProfile(profile) },
                                onEnableChange = { enabled -> onEnableChange(profile.iccid, enabled) },
                                onLongPress = { profileActionsState.value = profile },
                            )
                        }
                        if (stateModel != null) {
                            item(key = ProfilesStateKey, span = { GridItemSpan(maxLineSpan) }) {
                                val remainingHeight = remember(gridState) {
                                    derivedStateOf {
                                        val layout = gridState.layoutInfo
                                        val header = layout.visibleItemsInfo.firstOrNull { it.key == "header" }
                                        if (header == null) 0 else layout.viewportSize.height -
                                            layout.beforeContentPadding - layout.afterContentPadding - header.size.height
                                    }
                                }
                                Box(Modifier.animateItem(fadeInSpec = RowInsertion, placementSpec = null, fadeOutSpec = RowRemoval)) {
                                    stateContent(Modifier.fillRemainingHeight(remainingHeight))
                                }
                            }
                        }
                    }
                    VerticalScrollBar(
                        adapter = rememberMeasuredScrollBarAdapter(gridState),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        trackPadding = contentPadding,
                        topAppBarScrollBehavior = scrollBehavior,
                    )
                    }
                    } else {
                    Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic(),
                        overscrollEffect = null,
                        contentPadding = PaddingValues(
                            start = sidePadding,
                            end = sidePadding,
                            top = listTopPadding,
                            bottom = listBottomPadding,
                        ),
                    ) {
                        item(key = "header") {
                            ProfilesHeader(
                                state = state,
                                shownReader = shownReader,
                                reading = inlineReaderLoading,
                                enabled = readerSelectionEnabled,
                                onSearchChange = onSearchChange,
                                onSelectReader = onSelectReader,
                                onOpenEuiccDetails = onOpenEuiccDetails,
                            )
                        }
                        if (pageState == PageStateKind.CONTENT) {
                            items(visibleProfiles, key = ProfileInfo::iccid, contentType = { "profile" }) { profile ->
                                ProfileCard(
                                    profile = profile,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = RowInsertion,
                                        placementSpec = profilePlacementSpec,
                                        fadeOutSpec = RowRemoval,
                                    ),
                                    artwork = artworkLoadState.artwork(profile.iccid),
                                    state = state,
                                    switchEnabled = !profileSwitchLocked,
                                    onOpen = { onOpenProfile(profile) },
                                    onEnableChange = { enabled -> onEnableChange(profile.iccid, enabled) },
                                    onLongPress = { profileActionsState.value = profile },
                                )
                            }
                        }
                        if (stateModel != null) {
                            inlinePageStateItem(key = ProfilesStateKey, listState = listState) { fillModifier ->
                                stateContent(fillModifier)
                            }
                        }
                    }
                    VerticalScrollBar(
                        adapter = rememberMeasuredScrollBarAdapter(listState),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                        trackPadding = contentPadding,
                        topAppBarScrollBehavior = scrollBehavior,
                    )
                    }
                }
                }
                }
            }
        }
        }
    }

    ProfileActionsOverlay(
        profileState = profileActionsState,
        profileSwitchLocked = profileSwitchLocked,
        onEnableChange = onEnableChange,
        onSetPinned = onSetPinned,
        onRename = onRename,
    )
}

internal fun profilesPageState(
    lpa: LpaRepositoryState,
    profiles: List<ProfileInfo>,
    refreshPending: Boolean = false,
    awaitInitialContent: Boolean = false,
    retryPending: Boolean = false,
): PageStateKind = when {
    retryPending -> PageStateKind.LOADING
    lpa.operation is LpaOperation.Connecting && lpa.operation.readerId != null &&
        lpa.operation.readerId != lpa.selectedReaderId -> PageStateKind.LOADING
    lpa.operation is LpaOperation.Connecting && !lpa.readerSnapshotPendingRefresh &&
        lpa.selectedReader == null ->
        PageStateKind.LOADING
    // A pull without a reader rediscovers readers; its indicator already shows that progress.
    refreshPending && lpa.operation is LpaOperation.DiscoveringReaders && lpa.profiles.isEmpty() ->
        PageStateKind.CONTENT
    // Discovery can publish profiles before it finishes opening the reader. Keep the whole
    // first result behind the loader until that operation finishes, including empty cards.
    awaitInitialContent && lpa.operation !is LpaOperation.Idle &&
        !lpa.readerSnapshotPendingRefresh -> PageStateKind.LOADING
    !lpa.initialized ||
        (lpa.operation is LpaOperation.DiscoveringReaders && lpa.profiles.isEmpty()) -> PageStateKind.LOADING
    lpa.readers.isEmpty() -> PageStateKind.ERROR
    lpa.selectedReader == null -> PageStateKind.EMPTY
    // An empty list is unconfirmed until the refresh finishes; the pull-to-refresh indicator
    // already shows its progress, so no page state is drawn below the header meanwhile.
    lpa.operation is LpaOperation.Refreshing && lpa.profiles.isEmpty() -> PageStateKind.CONTENT
    lpa.operation is LpaOperation.Connecting && lpa.profiles.isEmpty() &&
        lpa.euiccInfo == null -> PageStateKind.LOADING
    profiles.isEmpty() -> PageStateKind.EMPTY
    else -> PageStateKind.CONTENT
}

private const val ProfilesStateKey = "state"

/** The page state of the previous composition. It never needs to trigger a recomposition. */
private class LastPageState(var kind: PageStateKind = PageStateKind.LOADING)

private data class ProfilesStateModel(
    val kind: PageStateKind,
    val title: String,
    val icon: VariableSymbol = ProfilesStateIcon,
)

@Composable
private fun ProfileActionsOverlay(
    profileState: MutableState<ProfileInfo?>,
    profileSwitchLocked: Boolean,
    onEnableChange: (String, Boolean) -> Unit,
    onSetPinned: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit,
) {
    var showHomeRename by remember { mutableStateOf(false) }
    var renameProfile by remember { mutableStateOf<ProfileInfo?>(null) }
    var isClosing by remember { mutableStateOf(false) }
    val profile = profileState.value

    LaunchedEffect(profile?.iccid) {
        if (profile != null) isClosing = false
    }

    OverlayBottomSheet(
        show = profile != null && !isClosing,
        title = stringResource(R.string.profile_actions_title),
        onDismissRequest = { isClosing = true },
        onDismissFinished = {
            profileState.value = null
            isClosing = false
        },
    ) {
        profile?.let { selectedProfile ->
            val isEnabled = selectedProfile.state == ProfileState.ENABLED
            Column {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(
                            if (selectedProfile.isPinned) {
                                R.string.profile_action_unpin
                            } else {
                                R.string.profile_action_pin
                            },
                        ),
                        summary = stringResource(
                            if (selectedProfile.isPinned) {
                                R.string.profile_action_unpin_summary
                            } else {
                                R.string.profile_action_pin_summary
                            },
                        ),
                        onClick = {
                            onSetPinned(selectedProfile.iccid, !selectedProfile.isPinned)
                            isClosing = true
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.profile_rename),
                        summary = stringResource(R.string.profile_rename_summary),
                        onClick = {
                            if (!isClosing) {
                                renameProfile = selectedProfile
                                isClosing = true
                                showHomeRename = true
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(
                            if (isEnabled) {
                                R.string.profile_action_disable
                            } else {
                                R.string.profile_action_enable
                            },
                        ),
                        summary = stringResource(
                            if (isEnabled) {
                                R.string.profile_action_disable_summary
                            } else {
                                R.string.profile_action_enable_summary
                            },
                        ),
                        enabled = !profileSwitchLocked,
                        onClick = {
                            onEnableChange(selectedProfile.iccid, !isEnabled)
                            isClosing = true
                        },
                    )
                }
                ProfileActionSheetFooterSpacer()
            }
        }
    }

    ProfileRenameDialog(
        show = showHomeRename,
        onDismissFinished = { if (!showHomeRename) renameProfile = null },
        nickname = renameProfile?.nickname.orEmpty(),
        onDismiss = { showHomeRename = false },
        onRename = { nickname ->
            renameProfile?.let { selectedProfile -> onRename(selectedProfile.iccid, nickname) }
            showHomeRename = false
        },
    )
}

@Composable
internal fun ProfileRenameDialog(
    show: Boolean,
    nickname: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDismissFinished: () -> Unit = {},
) {
    TextInputDialog(
        onDismissFinished = onDismissFinished,
        show = show,
        title = stringResource(R.string.profile_rename),
        summary = stringResource(R.string.profile_rename_summary),
        label = stringResource(R.string.profile_name),
        initialValue = nickname,
        confirmText = stringResource(R.string.profile_rename_action),
        allowBlank = true,
        inputFilter = { it.takeUnicodeCodePoints(64) },
        onDismiss = onDismiss,
        onConfirm = { value -> onRename(value.trim()) },
    )
}

@Composable
private fun ProfilesHeader(
    state: HyperLpaUiState,
    shownReader: ReaderInfo?,
    reading: Boolean,
    enabled: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectReader: (String) -> Unit,
    onOpenEuiccDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enrichmentLoading = !state.profileEnrichmentReady && state.lpa.profiles.isNotEmpty()
    val enrichmentEid = state.lpa.euiccInfo?.eid
    var showEnrichmentLoading by remember(enrichmentEid) { mutableStateOf(false) }
    LaunchedEffect(enrichmentLoading, enrichmentEid) {
        showEnrichmentLoading = false
        if (enrichmentLoading) {
            delay(ProfileEnrichmentLoadingDelayMillis)
            showEnrichmentLoading = true
        }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        val showEid = state.settings.showEidOnHome
        val showReaderSelector = state.settings.showReaderSelectorOnHome && state.lpa.readers.isNotEmpty()
        val showHeaderCard = showReaderSelector || showEid
        var retainedShowReader by remember { mutableStateOf(showReaderSelector) }
        var retainedShowEid by remember { mutableStateOf(showEid) }
        if (showHeaderCard) {
            retainedShowReader = showReaderSelector
            retainedShowEid = showEid
        }
        PreferenceExpansion(visible = showHeaderCard, blur = false) {
            CompositionLocalProvider(LocalPlainTextMotion provides null) {
                GroupedCard {
                    PreferenceExpansion(visible = if (showHeaderCard) showReaderSelector else retainedShowReader, blur = false) {
                        val selectedIndex = state.lpa.readers.indexOfFirst { it.id == shownReader?.id }
                        OverlayDropdownPreference(
                            title = stringResource(R.string.profiles_active_reader),
                            summary = shownReader?.detail
                                ?: stringResource(R.string.profiles_select_reader),
                            enabled = enabled,
                            items = state.lpa.readers.map { it.name },
                            selectedIndex = selectedIndex,
                            onSelectedIndexChange = { index ->
                                if (enabled) state.lpa.readers.getOrNull(index)?.let { onSelectReader(it.id) }
                            },
                        )
                    }
                    PreferenceExpansion(visible = if (showHeaderCard) showEid else retainedShowEid, blur = false) {
                        ProfilesEidRow(state, reading, onOpenEuiccDetails)
                    }
                }
            }
        }
        PreferenceExpansion(
            visible = state.settings.showProfileSearch && shownReader != null,
            blur = false,
        ) {
            val gap by animateDpAsState(if (showEnrichmentLoading) 0.dp else 6.dp, label = "Search gap")
            app.hyperlpa.ui.components.Os4SearchField(
                value = state.searchQuery,
                onValueChange = { onSearchChange(it.take(MaxSearchQueryCharacters)) },
                label = stringResource(R.string.profiles_search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = gap),
            )
        }
        PreferenceExpansion(
            visible = showEnrichmentLoading,
            blur = false,
        ) {
            Text(
                text = stringResource(R.string.profiles_optional_data_loading),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 28.dp).padding(bottom = 6.dp),
            )
        }
    }
}

private val ProfilePlacementSpring: FiniteAnimationSpec<IntOffset> = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 420f,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)

/**
 * Animates item placement only when list membership or order changes (sort, filter, add/remove).
 * In-place height changes (toggling EID, Search, Reminders, or card text rows) keep placement null
 * so cards below track the expanding edge 1:1 without a lagging secondary spring.
 */
@Composable
private fun rememberProfilePlacementSpec(
    profiles: List<ProfileInfo>,
    settings: AppSettings,
): FiniteAnimationSpec<IntOffset>? {
    val profileKeys = remember(profiles) { profiles.map(ProfileInfo::iccid) }
    val layoutSignature = remember(
        settings.showProfileIconOnHome,
        settings.showProfileNameOnHome,
        settings.showProfileCountryFlagOnHome,
        settings.showProfileProviderOnHome,
        settings.showProfileIccidOnHome,
        settings.showProfileTagsOnHome,
        settings.showProfileRemindersOnHome,
        settings.showProfileSizeOnHome,
        settings.showProfileSwitchOnHome,
        settings.showReaderSelectorOnHome,
        settings.showEidOnHome,
        settings.showProfileSearch,
    ) {
        listOf(
            settings.showProfileIconOnHome,
            settings.showProfileNameOnHome,
            settings.showProfileCountryFlagOnHome,
            settings.showProfileProviderOnHome,
            settings.showProfileIccidOnHome,
            settings.showProfileTagsOnHome,
            settings.showProfileRemindersOnHome,
            settings.showProfileSizeOnHome,
            settings.showProfileSwitchOnHome,
            settings.showReaderSelectorOnHome,
            settings.showEidOnHome,
            settings.showProfileSearch,
        )
    }
    var lastKeys by remember { mutableStateOf(profileKeys) }
    var lastLayoutSignature by remember { mutableStateOf(layoutSignature) }
    var allowPlacement by remember { mutableStateOf(false) }

    if (profileKeys != lastKeys) {
        lastKeys = profileKeys
        allowPlacement = true
    } else if (layoutSignature != lastLayoutSignature) {
        lastLayoutSignature = layoutSignature
        allowPlacement = false
    }

    LaunchedEffect(profileKeys) {
        if (allowPlacement) {
            delay(450L)
            allowPlacement = false
        }
    }

    return if (allowPlacement) ProfilePlacementSpring else null
}

@Composable
private fun ProfilesEidRow(state: HyperLpaUiState, reading: Boolean, onOpenDetails: () -> Unit) {
    val info = state.lpa.euiccInfo.takeUnless { reading }
    val cardName = state.currentEuiccName.takeIf { info != null }
    val redaction = state.settings.eidRedaction
    val title = cardName ?: stringResource(R.string.euicc_eid)
    val summary = if (info == null) {
        stringResource(if (reading) R.string.euicc_eid_reading else R.string.common_unavailable)
    } else {
        val eid = redactIdentifier(info.eid, redaction)
        if (cardName == null) eid else stringResource(R.string.euicc_eid_named_summary, eid)
    }
    val freeBytes = info?.freeNonVolatileMemory?.takeIf { state.settings.showStorageBarOnHome && it >= 0 }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BasicComponent(
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        onClick = onOpenDetails.takeIf { info != null },
        endActions = {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Next, weight = SymbolWeights.Light),
                contentDescription = null,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(width = 10.dp, height = 16.dp)
                    .graphicsLayer {
                        alpha = if (info != null) 1f else 0f
                        scaleX = if (rtl) -1f else 1f
                    }
                    // Match Miuix ArrowPreference's larger symbol canvas inside the row slot.
                    .wrapContentSize(unbounded = true)
                    .size(width = 12.dp, height = 32.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
    ) {
        // Let the bar consume the spare inset as it opens. Its measured height
        // depends on font scaling and can differ from its nominal line height.
        Layout(content = {
            Column {
                Text(
                    text = title,
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = summary,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
            Box {
                PreferenceValueExpansion(freeBytes) { bytes ->
                    ProfileStorageBar(bytes, state.allProfiles)
                }
            }
        }) { children, constraints ->
            val details = children[0].measure(constraints)
            val bar = children[1].measure(constraints)
            val height = constraints.constrainHeight(details.height + maxOf(16.dp.roundToPx(), bar.height))
            layout(constraints.constrainWidth(maxOf(details.width, bar.width)), height) {
                val top = (height - details.height - bar.height) / 2
                details.placeRelative(0, top)
                bar.placeRelative(0, top + details.height)
            }
        }
    }
}

// Rounded median of the 1,637 positive reference_size values in the NekokoLPA2
// dataset pinned by ProfileSizePredictor (7d5a426d). No network access is needed.
private const val TypicalProfileBytes = 32L * 1024

internal data class ProfileStorageUsage(val profileBytes: Long, val fraction: Float)

internal fun profileStorageUsage(freeBytes: Int, profiles: List<ProfileInfo>): ProfileStorageUsage? {
    if (freeBytes < 0) return null
    val sizes = profiles.mapNotNull { it.estimatedBytes?.takeIf { bytes -> bytes > 0 } }
    val missing = profiles.size - sizes.size
    // Fill gaps only in this aggregate. A single unusually large install should
    // never set the estimate for every other profile on the card.
    val typical = if (missing > 0 && sizes.size >= 3) {
        val sorted = sizes.sorted()
        val lower = sorted[(sorted.size - 1) / 2]
        lower + (sorted[sorted.size / 2] - lower) / 2
    } else {
        TypicalProfileBytes
    }
    if (missing > 0 && typical > Long.MAX_VALUE / missing) return null
    var used = typical * missing
    for (bytes in sizes) {
        if (bytes > Long.MAX_VALUE - used) return null
        used += bytes
    }
    val total = used.toDouble() + freeBytes
    if (total == 0.0) return null
    return ProfileStorageUsage(used, (used / total).toFloat())
}

@Composable
private fun ProfileStorageBar(freeBytes: Int, profiles: List<ProfileInfo>) {
    val usage = remember(freeBytes, profiles) { profileStorageUsage(freeBytes, profiles) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (usage != null) {
            val label = stringResource(R.string.statistics_estimated_data)
            val size = formatProfileBytes(usage.profileBytes)
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.weight(1f).height(3.dp)
                    .background(MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.16f), shape)
                    .semantics { contentDescription = "$label, $size" },
            ) {
                val fraction by animateFloatAsState(usage.fraction, spring(stiffness = 420f), label = "Profile storage")
                Spacer(
                    Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                        .background(MiuixTheme.colorScheme.primary, shape),
                )
            }
        }
        Text(
            text = stringResource(R.string.download_storage_free, formatProfileBytes(freeBytes.toLong())),
            style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val ProfileEnrichmentLoadingDelayMillis = 500L

// The same 12 dp card start MishkaPageContent gives other pages; the refresh header offset assumes it.
private val ProfilesFirstCardGap = 12.dp

@Composable
internal fun ProfileCard(
    profile: ProfileInfo,
    artwork: ProfileArtworkState,
    state: HyperLpaUiState,
    switchEnabled: Boolean,
    onOpen: () -> Unit,
    onEnableChange: (Boolean) -> Unit,
    onLongPress: () -> Unit,
    preview: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val isEnabled = profile.state == ProfileState.ENABLED
    val fallbackName = stringResource(R.string.profile_default_name)
    val displayName = remember(
        profile,
        state.settings.phoneFormatStrategy,
        state.settings.profileNameRedaction,
        fallbackName,
    ) {
        formatProfileDisplayName(
            profile = profile,
            strategy = state.settings.phoneFormatStrategy,
            fallback = fallbackName,
            redactionMode = state.settings.profileNameRedaction,
        )
    }
    val countryFlag = if (state.settings.showProfileCountryFlagOnHome) {
        profileCountryFlag(profile)
    } else {
        null
    }
    val unknownOperator = stringResource(R.string.profile_unknown_operator)
    val profileTags = if (state.settings.showProfileTagsOnHome) {
        profile.tags.filter(String::isNotBlank).sortedBy(String::lowercase)
    } else {
        emptyList()
    }
    val profileBytes = if (state.settings.showProfileSizeOnHome) {
        profile.estimatedBytes?.takeIf { it > 0 }
    } else {
        null
    }
    val profileSizeText = profileBytes?.let { bytes ->
        formatProfileBytes(bytes).let { formatted ->
            if (profile.sizeIsEstimated) {
                stringResource(R.string.profile_size_estimated, formatted)
            } else {
                formatted
            }
        }
    }
    val profileIccidText = if (state.settings.showProfileIccidOnHome) {
        redactIdentifier(profile.iccid, state.settings.iccidRedaction)
    } else {
        null
    }
    val reminderAt = profile.reminderAt
        ?.takeIf { state.settings.showProfileRemindersOnHome }
    val showProfileName = state.settings.showProfileNameOnHome
    val showProfileProvider = state.settings.showProfileProviderOnHome
    val hasProfileInfoRow = showProfileName ||
        profileIccidText != null ||
        showProfileProvider
    val hasFooter = profileTags.isNotEmpty() || reminderAt != null || (!hasProfileInfoRow && profileSizeText != null)
    val cardDescription = buildList {
        add(stringResource(R.string.profile_open_named, displayName.fullText))
        if (profileTags.isNotEmpty()) {
            add(stringResource(R.string.profile_card_tags_description, profileTags.joinToString()))
        }
        reminderAt?.let {
            add(
                stringResource(
                    R.string.profile_card_reminder_description,
                    it.formatReminderDate(),
                ),
            )
        }
        profileSizeText?.let { sizeText ->
            add(stringResource(R.string.profile_card_size_description, sizeText))
        }
        profileIccidText?.let { iccidText ->
            add(
                stringResource(
                    R.string.profile_card_iccid_description,
                    iccidText,
                ),
            )
        }
    }.joinToString(". ")
    val switching = state.lpa.operation as? LpaOperation.Switching
    val switchDescription = if (switching != null && switching.iccid == profile.iccid) {
        stringResource(
            if (switching.enable) {
                R.string.operation_enabling_profile
            } else {
                R.string.operation_disabling_profile
            },
        )
    } else {
        stringResource(
            if (isEnabled) R.string.profile_disable_named else R.string.profile_enable_named,
            displayName.fullText,
        )
    }
    val profileActionsDescription = stringResource(R.string.profile_actions_title)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp)
            .defaultMinSize(minHeight = 48.dp)
            .semantics {
                contentDescription = cardDescription
                customActions = if (!switchEnabled) emptyList() else listOf(
                    CustomAccessibilityAction(profileActionsDescription) {
                        onLongPress()
                        true
                    },
                )
            },
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        pressFeedbackType = if (preview) PressFeedbackType.None else PressFeedbackType.Sink,
        onClick = onOpen.takeUnless { preview },
        onLongPress = onLongPress.takeIf { switchEnabled && !preview },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = state.settings.showProfileIconOnHome,
                enter = fadeIn(tween(180)) +
                    scaleIn(tween(180), initialScale = 0.85f) +
                    expandIn(ExpansionHeightSpring, expandFrom = Alignment.CenterStart),
                exit = fadeOut(tween(140)) +
                    scaleOut(tween(140), targetScale = 0.85f) +
                    shrinkOut(ExpansionHeightSpring, shrinkTowards = Alignment.CenterStart),
            ) {
                Box(modifier = Modifier.padding(end = 10.dp)) {
                    ResolvedProfileArtwork(
                        profile = profile,
                        artwork = artwork,
                        isEnabled = isEnabled,
                    )
                }
            }
            // One trailing label follows the bottom edge through every footer/field change.
            Box(Modifier.weight(1f)) {
                var labelSize by remember { mutableStateOf(IntSize.Zero) }
                val reserved = with(LocalDensity.current) { labelSize.width.toDp() } + 8.dp
                val inlineSize = profileSizeText != null && !hasFooter
                Column(Modifier.fillMaxWidth()) {
                    PreferenceExpansion(visible = showProfileName, blur = true) {
                        ProfileCardInfoRow(reserved, inlineSize && profileIccidText == null && !showProfileProvider) {
                            ProfileCardName(
                                text = displayName.fullText,
                                countryFlag = countryFlag,
                            )
                        }
                    }
                    PreferenceValueExpansion(profileIccidText) { displayedIccid ->
                        key(state.settings.iccidRedaction) {
                            ProfileCardInfoRow(reserved, inlineSize && !showProfileProvider) {
                                Text(
                                    text = displayedIccid,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    PreferenceExpansion(visible = showProfileProvider, blur = true) {
                        ProfileCardInfoRow(reserved, inlineSize) {
                            Text(
                                text = profile.providerName.ifBlank { unknownOperator },
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    ProfileCardMetadataFooter(
                        profileTags, reminderAt, hasFooter, reserved, profileSizeText != null,
                        with(LocalDensity.current) { labelSize.height.toDp() },
                    )
                }
                InlineMetadata(profileSizeText, Modifier.align(Alignment.BottomEnd)) { text ->
                    Box(Modifier.onSizeChanged { labelSize = it }) { ProfileSizeMeta(text) }
                }
            }
            AnimatedVisibility(
                visible = state.settings.showProfileSwitchOnHome,
                enter = fadeIn(tween(180)) +
                    scaleIn(tween(180), initialScale = 0.85f) +
                    expandIn(ExpansionHeightSpring, expandFrom = Alignment.CenterEnd),
                exit = fadeOut(tween(140)) +
                    scaleOut(tween(140), targetScale = 0.85f) +
                    shrinkOut(ExpansionHeightSpring, shrinkTowards = Alignment.CenterEnd),
            ) {
                Box(modifier = Modifier.padding(start = 10.dp)) {
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = onEnableChange.takeUnless { preview },
                        enabled = switchEnabled,
                        colors = SwitchDefaults.switchColors(
                            disabledCheckedThumbColor = MiuixTheme.colorScheme.onPrimary,
                            disabledUncheckedThumbColor = MiuixTheme.colorScheme.onSecondary,
                            disabledCheckedTrackColor = MiuixTheme.colorScheme.primary,
                            disabledUncheckedTrackColor = MiuixTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier
                            .semantics {
                                contentDescription = switchDescription
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileCardName(
    text: String,
    countryFlag: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InlineMetadata(countryFlag) { flag ->
                Text(
                    text = flag,
                    style = MiuixTheme.textStyles.body1,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 6.dp),
                )
        }
        Text(
            text = text,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ProfileCardInfoRow(
    reserved: Dp,
    reserveSize: Boolean,
    content: @Composable () -> Unit,
) {
    val share by animateFloatAsState(if (reserveSize) 1f else 0f, spring(stiffness = 420f), label = "Size inset")
    Box(Modifier.fillMaxWidth().padding(end = reserved * share)) { content() }
}

@Composable
private fun ProfileTagsRow(
    tags: List<String>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Keep tags to one compact row. Very narrow cards show one tag; wider cards show two,
        // followed by a compact overflow chip when necessary.
        val visibleTagCount = if (maxWidth < 210.dp) 1 else 2
        val maxTagWidth by animateDpAsState(
            when {
                maxWidth < 260.dp -> 88.dp
                maxWidth < 320.dp -> 112.dp
                else -> 128.dp
            },
            spring(stiffness = 420f), label = "Tag width",
        )

        ProfileTagChips(tags, visibleTagCount, { stringResource(R.string.profile_tags_overflow, it) }) { label ->
            ProfileTagChip(text = label, modifier = Modifier.widthIn(max = maxTagWidth))
        }
    }
}

@Composable
private fun ProfileTagChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .animateContentSize(ExpansionHeightSpring)
            .background(
                color = MiuixTheme.colorScheme.secondaryContainerVariant,
                shape = RoundedCornerShape(percent = 50),
            )
            .padding(horizontal = 7.dp, vertical = 1.dp),
    )
}

@Composable
private fun ProfileCardMetadataFooter(
    tags: List<String>,
    reminderAt: Instant?,
    hasFooter: Boolean,
    reserved: Dp,
    hasSize: Boolean,
    labelHeight: Dp,
) {
    PreferenceValueExpansion((tags to reminderAt).takeIf { hasFooter }) { (shownTags, shownReminder) ->
        val share by animateFloatAsState(if (hasSize) 1f else 0f, spring(stiffness = 420f), label = "Footer inset")
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(top = 6.dp, end = reserved * share)
                .heightIn(min = labelHeight * share),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Measure against the full available width throughout the reveal so tag
            // breakpoints stay stable while the date slides across the remaining space.
            InlineMetadata(shownTags.takeIf { it.isNotEmpty() }, Modifier.weight(1f, fill = false)) {
                ProfileTagsRow(tags = it)
            }
            InlineMetadata(shownReminder) { date ->
                val dateText = date.formatReminderDate()
                ProfileReminderChip(dateText = dateText, fullDateText = dateText)
            }
        }
    }
}

@Composable
private fun ProfileReminderChip(
    dateText: String,
    fullDateText: String,
    modifier: Modifier = Modifier,
) {
    val reminderDescription = stringResource(
        R.string.profile_card_reminder_description,
        fullDateText,
    )
    Row(
        modifier = modifier
            .animateContentSize(ExpansionHeightSpring)
            .semantics {
                contentDescription = reminderDescription
            }
            .background(
                color = MiuixTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(percent = 50),
            )
            .padding(horizontal = 6.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = dateText,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileSizeMeta(text: String) {
    Row(
        modifier = Modifier.widthIn(max = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.File),
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(12.dp).matchLegacyExtendedIconSize(MiuixIcons.Symbol.File),
        )
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProfileActionSheetFooterSpacer() {
    val systemBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
    Spacer(Modifier.height(systemBarPadding + 16.dp))
}

@Composable
private fun formatProfileBytes(bytes: Long): String {
    if (bytes < 1_024) return stringResource(R.string.size_bytes, bytes)
    val kib = bytes / 1_024.0
    if (kib < 1_024) {
        return stringResource(
            if (kib >= 100) R.string.size_kibibytes_whole else R.string.size_kibibytes_decimal,
            kib,
        )
    }
    val mib = kib / 1_024.0
    return stringResource(
        if (mib >= 100) R.string.size_mebibytes_whole else R.string.size_mebibytes_decimal,
        mib,
    )
}

@Composable
fun NotificationsScreen(
    state: HyperLpaUiState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onProcess: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    refreshPending: Boolean = false,
    onRefresh: () -> Unit,
    retryPending: Boolean = false,
    onRetry: () -> Unit = onRefresh,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
) {
    val profileFallbackName = stringResource(R.string.profile_default_name)
    val profilesByIccid = remember(state.profiles) {
        state.profiles.associateBy(ProfileInfo::iccid)
    }
    var actionNotification by remember { mutableStateOf<LpaNotification?>(null) }
    var detailNotification by remember { mutableStateOf<LpaNotification?>(null) }
    var showNotificationDetails by remember { mutableStateOf(false) }
    var showNotificationActions by remember { mutableStateOf(false) }
    var deleteNotification by remember { mutableStateOf<LpaNotification?>(null) }
    var showDeleteNotification by remember { mutableStateOf(false) }
    val openActions: (LpaNotification) -> Unit = { notification ->
        actionNotification = notification
        showNotificationActions = true
    }
    val isRefreshing = refreshPending
    val hasReader = state.lpa.selectedReader != null

    val resultState = when {
        retryPending || !state.lpa.initialized -> PageStateKind.LOADING
        !hasReader -> PageStateKind.ERROR
        state.lpa.notifications.isEmpty() -> PageStateKind.EMPTY
        else -> PageStateKind.CONTENT
    }
    PagePullToRefresh(
        suppressRefresh = resultState == PageStateKind.LOADING || resultState == PageStateKind.ERROR,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        enabled = state.lpa.initialized && (state.lpa.operation is LpaOperation.Idle || isRefreshing),
        modifier = modifier.fillMaxSize().overScrollVertical(
            onOffsetChanged = rememberOverscrollOffsetCallback(scrollBehavior),
        ),
        contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + RefreshHeaderTopGap),
        topAppBarScrollBehavior = scrollBehavior,
    ) {
        PageStateHost(state = resultState, modifier = Modifier.fillMaxSize()) { kind ->
            if (kind == PageStateKind.CONTENT) {
                var shownNotifications by remember { mutableStateOf(state.lpa.notifications) }
                if (resultState == kind) shownNotifications = state.lpa.notifications
                CenteredContent { sidePadding ->
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                            overscrollEffect = null,
                            contentPadding = PaddingValues(start = sidePadding, end = sidePadding,
                                top = contentPadding.calculateTopPadding() + 12.dp,
                                bottom = contentPadding.calculateBottomPadding() + 24.dp)) {
                            items(shownNotifications, key = LpaNotification::sequenceNumber, contentType = { "pending-notification" }) { notification ->
                                val profile = profilesByIccid[notification.iccid]
                                NotificationCard(notification = notification,
                                    modifier = rowMutation(),
                                    profileName = profile?.let { formatProfileDisplayName(it,
                                        state.settings.phoneFormatStrategy, profileFallbackName,
                                        state.settings.profileNameRedaction).fullText },
                                    providerName = profile?.providerName?.takeIf(String::isNotBlank),
                                    onClick = { openActions(notification) })
                            }
                        }
                        VerticalScrollBar(
                            adapter = rememberMeasuredScrollBarAdapter(listState),
                            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                            trackPadding = contentPadding,
                            topAppBarScrollBehavior = scrollBehavior,
                        )
                    }
                }
            } else {
                ScrollablePageState(listState = listState, contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding())) {
                val insets = Modifier.fillMaxSize()
                if (kind == PageStateKind.LOADING) LoadingState(stringResource(R.string.common_loading), insets)
                else EmptyState(
                    title = stringResource(if (kind == PageStateKind.ERROR) R.string.notifications_no_reader else R.string.notifications_none_pending),
                    icon = if (kind == PageStateKind.ERROR) ReaderStateIcon else MiuixIcons.Symbol.NotificationReminders,
                    modifier = insets,
                    actionText = stringResource(R.string.common_retry).takeIf { kind == PageStateKind.ERROR },
                    onAction = onRetry,
                )
                }
            }
        }
    }

    actionNotification?.let { notification ->
        NotificationActionsSheet(
            show = showNotificationActions,
            onSend = {
                if (showNotificationActions) {
                    detailNotification = notification
                    showNotificationActions = false
                    onProcess(notification.sequenceNumber)
                }
            },
            onViewDetails = {
                if (showNotificationActions) {
                    showNotificationActions = false
                    showNotificationDetails = true
                }
            },
            onDelete = {
                if (showNotificationActions) {
                    deleteNotification = notification
                    showNotificationActions = false
                    showDeleteNotification = true
                }
            },
            onDismissRequest = { showNotificationActions = false },
            onDismissFinished = { if (!showNotificationActions) actionNotification = null },
        )
    }
    detailNotification?.let { notification ->
        val profile = profilesByIccid[notification.iccid]
        NotificationDetailsSheet(
            notification = notification,
            profile = profile,
            profileName = profile?.let {
                formatProfileDisplayName(
                    it,
                    state.settings.phoneFormatStrategy,
                    profileFallbackName,
                    state.settings.profileNameRedaction,
                ).fullText
            },
            iccid = notification.iccid,
            show = showNotificationDetails,
            onDismissRequest = { showNotificationDetails = false },
            onDismissFinished = { if (!showNotificationDetails) detailNotification = null },
        )
    }

    OverlayDialog(
        show = showDeleteNotification,
        title = stringResource(R.string.notifications_delete_title),
        summary = stringResource(R.string.notifications_delete_summary),
        onDismissRequest = { showDeleteNotification = false },
        onDismissFinished = { if (!showDeleteNotification) deleteNotification = null },
    ) {
        DialogActionRow(
            onCancel = { showDeleteNotification = false },
            confirmText = stringResource(R.string.notifications_option_delete),
            destructive = true,
            onConfirm = {
                if (showDeleteNotification) {
                    showDeleteNotification = false
                    deleteNotification?.let { onDelete(it.sequenceNumber) }
                }
            },
        )
    }
}

@Composable
private fun NotificationActionsSheet(
    show: Boolean,
    onSend: () -> Unit,
    onViewDetails: () -> Unit,
    onDelete: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    OverlayBottomSheet(
        show = show,
        title = stringResource(R.string.notifications_options_title),
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        Column {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.notifications_option_send),
                    summary = stringResource(R.string.notifications_option_send_summary),
                    onClick = onSend,
                )
                ArrowPreference(
                    title = stringResource(R.string.notification_history_option_details),
                    summary = stringResource(R.string.notifications_option_details_summary),
                    onClick = onViewDetails,
                )
                ArrowPreference(
                    title = stringResource(R.string.notifications_option_delete),
                    summary = stringResource(R.string.notifications_option_delete_summary),
                    titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                    onClick = onDelete,
                )
            }
            ProfileActionSheetFooterSpacer()
        }
    }
}

@Composable
fun NotificationHistoryScreen(
    state: HyperLpaUiState,
    onBack: () -> Unit,
    onDeleteHistoryEntry: (NotificationHistoryEntry) -> Unit,
    onResendNotification: (NotificationHistoryEntry) -> Unit,
    onRefreshHistory: () -> kotlinx.coroutines.Job,
    onClearLocalHistory: ((Boolean) -> Unit) -> Unit,
) {
    var clearHistoryRequested by remember { mutableStateOf(false) }
    var historyRefreshing by remember { mutableStateOf(false) }
    var clearingHistory by remember { mutableStateOf(false) }
    var historyPopupLocked by remember { mutableStateOf(false) }
    val historyScope = rememberCoroutineScope()
    var actionHistoryEntry by remember { mutableStateOf<NotificationHistoryEntry?>(null) }
    var detailHistoryEntry by remember { mutableStateOf<NotificationHistoryEntry?>(null) }
    var showHistoryDetails by remember { mutableStateOf(false) }
    var showHistoryActions by remember { mutableStateOf(false) }
    var deleteHistoryEntry by remember { mutableStateOf<NotificationHistoryEntry?>(null) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    val historyItems = remember(state.notificationHistory) {
        state.notificationHistory.asReversed().map { it.id to it }
    }

    DetailLazyScaffold(
        title = stringResource(R.string.notification_history_title),
        onBack = onBack,
        isRefreshing = historyRefreshing,
        refreshEnabled = !clearingHistory && !historyPopupLocked,
        onRefresh = {
            if (!historyRefreshing) { historyRefreshing = true
                historyScope.launch { try { onRefreshHistory().join() } finally { historyRefreshing = false } }
            }
        },
        actions = {
            MutationVisibility(state.notificationHistory.isNotEmpty() && state.lpa.selectedReader?.kind != ReaderKind.REMOTE, resize = false) {
                IconButton(enabled = !clearingHistory && !historyPopupLocked, onClick = { clearHistoryRequested = true }) {
                    Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete, defaultSize = 28.dp), contentDescription = stringResource(R.string.history_clear_local))
                }
            }
        },
        pageState = if (state.notificationHistory.isEmpty()) PageStateKind.EMPTY else PageStateKind.CONTENT,
        pageStateContent = {
            EmptyState(
                title = stringResource(R.string.notification_history_empty),
                icon = MiuixIcons.Symbol.Recent,
                modifier = Modifier.fillMaxSize(),
            )
        },
    ) {
        if (state.notificationHistory.isNotEmpty()) {
            items(historyItems, key = { it.first }, contentType = { "euicc-history" }) { (_, entry) ->
                NotificationHistoryCard(
                    entry = entry,
                    modifier = rowMutation(),
                    onClick = {
                        detailHistoryEntry = entry
                        showHistoryDetails = true
                    },
                    onLongPress = {
                        actionHistoryEntry = entry
                        showHistoryActions = true
                    },
                )
            }
        }
    }

    OverlayDialog(show = clearHistoryRequested, title = stringResource(R.string.history_clear_local),
        summary = stringResource(R.string.history_clear_local_summary), onDismissRequest = { clearHistoryRequested = false }) {
        DialogActionRow(onCancel = { clearHistoryRequested = false }, confirmText = stringResource(R.string.common_clear),
            destructive = true, onConfirm = {
                if (clearHistoryRequested) {
                    clearHistoryRequested = false
                    clearingHistory = true
                    onClearLocalHistory { clearingHistory = false }
                }
            })
    }
    app.hyperlpa.ui.components.CompactProgressDialog(stringResource(R.string.history_clear_local).takeIf { clearingHistory }) { historyPopupLocked = it }

    detailHistoryEntry?.let { entry ->
        NotificationHistoryDetailsSheet(
            entry = entry,
            show = showHistoryDetails,
            onDismissRequest = { showHistoryDetails = false },
            onDismissFinished = { if (!showHistoryDetails) detailHistoryEntry = null },
        )
    }
    actionHistoryEntry?.let { entry ->
        NotificationHistoryActionsSheet(
            entry = entry,
            show = showHistoryActions,
            onViewDetails = {
                if (showHistoryActions) {
                    detailHistoryEntry = entry
                    showHistoryActions = false
                    showHistoryDetails = true
                }
            },
            onResend = {
                if (showHistoryActions) {
                    showHistoryActions = false
                    onResendNotification(entry)
                }
            },
            onDelete = {
                if (showHistoryActions) {
                    deleteHistoryEntry = entry
                    showHistoryActions = false
                    showDeleteConfirmation = true
                }
            },
            onDismissRequest = { showHistoryActions = false },
            onDismissFinished = { if (!showHistoryActions) actionHistoryEntry = null },
        )
    }

    OverlayDialog(
        show = showDeleteConfirmation,
        title = stringResource(R.string.notification_history_delete_title),
        summary = stringResource(R.string.notification_history_delete_summary),
        onDismissRequest = { showDeleteConfirmation = false },
        onDismissFinished = { if (!showDeleteConfirmation) deleteHistoryEntry = null },
    ) {
        DialogActionRow(
            onCancel = { showDeleteConfirmation = false },
            confirmText = stringResource(R.string.notification_history_delete_action),
            destructive = true,
            onConfirm = {
                if (showDeleteConfirmation) {
                    showDeleteConfirmation = false
                    deleteHistoryEntry?.let(onDeleteHistoryEntry)
                }
            },
        )
    }
}

@Composable
private fun NotificationHistoryCard(
    entry: NotificationHistoryEntry,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedCard(modifier = modifier, onClick = onClick, onLongPress = onLongPress) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HistoryOutcome(entry)
            entry.profileName?.takeIf(String::isNotBlank)?.let {
                Text(it, style = MiuixTheme.textStyles.body2)
            }
            Text(entry.timestamp.formatReminderDateTime(), style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
    }
}

@Composable
private fun HistoryOutcome(entry: NotificationHistoryEntry) {
    Text(localizedNotificationOperation(entry.notificationOperation),
        style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Medium)
    Text("${entry.action.localizedLabel()}, ${entry.status.localizedLabel()}",
        style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium,
        color = if (entry.status == NotificationHistoryStatus.FAILED) MiuixTheme.colorScheme.error
            else MiuixTheme.colorScheme.primary)
}

@Composable
private fun NotificationCard(
    notification: LpaNotification,
    profileName: String?,
    providerName: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val operationLabel = notification.operation.localizedLabel()
    val address = notification.address.ifBlank {
        stringResource(R.string.notification_no_address)
    }
    GroupedCard(modifier = modifier, onClick = onClick, onLongPress = onClick) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = profileName ?: operationLabel,
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PreferenceExpansion(visible = profileName != null, blur = true) {
                Text(
                    text = operationLabel,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PreferenceValueExpansion(providerName) { provider ->
                Text(
                    text = provider,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.notification_sequence,
                        notification.sequenceNumber,
                    ),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = address,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NotificationDetailsSheet(
    notification: LpaNotification,
    profile: ProfileInfo?,
    profileName: String?,
    iccid: String,
    show: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    val sheetList = rememberLazyListState()
    WindowBottomSheet(
        show = show,
        title = profileName ?: stringResource(R.string.notification_details_title),
        startAction = { NotificationSheetCloseButton(onDismissRequest) },
        insideMargin = androidx.compose.ui.unit.DpSize(0.dp, 0.dp),
        scrollOffset = { if (sheetList.firstVisibleItemIndex > 0) Float.MAX_VALUE else sheetList.firstVisibleItemScrollOffset.toFloat() },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) { padding ->
        LazyColumn(
            state = sheetList,
            contentPadding = padding,
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                NotificationDetailLine(
                    title = stringResource(R.string.notification_details_operation),
                    value = notification.operation.localizedLabel(),
                )
            }
            item("notification-profile-details") {
                Column {
                    NotificationDetailLine(
                        title = stringResource(R.string.notification_details_profile),
                        value = profileName ?: stringResource(R.string.profile_unavailable_title),
                    )
                    PreferenceValueExpansion(profile) { selectedProfile ->
                        Spacer(Modifier.height(12.dp))
                        NotificationDetailLine(
                            title = stringResource(R.string.profile_provider),
                            value = selectedProfile.providerName.ifBlank {
                                stringResource(R.string.profile_unknown_operator)
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                        NotificationDetailLine(
                            title = stringResource(R.string.notification_details_profile_state),
                            value = if (selectedProfile.state == ProfileState.ENABLED) {
                                stringResource(R.string.profile_enabled)
                            } else {
                                stringResource(R.string.profile_disabled)
                            },
                        )
                    }
                }
            }
            item {
                NotificationDetailLine(
                    title = stringResource(R.string.notification_details_iccid),
                    value = iccid.ifBlank { stringResource(R.string.common_unavailable) },
                )
            }
            item {
                NotificationDetailLine(
                    title = stringResource(R.string.profile_notification_address),
                    value = notification.address.ifBlank {
                        stringResource(R.string.notification_no_address)
                    },
                )
            }
            item {
                NotificationDetailLine(
                    title = stringResource(R.string.notification_details_sequence),
                    value = notification.sequenceNumber.toString(),
                )
            }
            item {
                Spacer(
                    modifier = Modifier.height(
                        24.dp +
                            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
                            WindowInsets.captionBar.asPaddingValues().calculateBottomPadding(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun NotificationHistoryDetailsSheet(
    entry: NotificationHistoryEntry,
    show: Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    val sheetList = rememberLazyListState()
    WindowBottomSheet(
        show = show,
        title = stringResource(R.string.notification_details_title),
        startAction = { NotificationSheetCloseButton(onDismissRequest) },
        scrollOffset = { if (sheetList.firstVisibleItemIndex > 0) Float.MAX_VALUE else sheetList.firstVisibleItemScrollOffset.toFloat() },
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) { padding ->
        LazyColumn(
            state = sheetList,
            contentPadding = padding,
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HistoryOutcome(entry)
                        entry.failureCode?.let {
                            Text(it.localizedFailureLabel(), style = MiuixTheme.textStyles.body2)
                        }
                        Text(entry.timestamp.formatReminderDateTime(), style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            item {
                HistoryFields(
                    R.string.notification_details_profile to entry.profileName,
                    R.string.profile_provider to entry.providerName,
                    R.string.notification_details_iccid to (entry.iccid ?: entry.redactedIccid),
                    R.string.notification_details_eid to entry.eid,
                )
            }
            item {
                HistoryFields(
                    R.string.notification_details_trigger to entry.trigger.localizedLabel(),
                    R.string.notification_details_sequence to entry.sequenceNumber?.toString(),
                    R.string.notification_details_server to (entry.notificationAddress ?: entry.endpointHost),
                )
            }
            item { ProfileActionSheetFooterSpacer() }
        }
    }
}

@Composable
private fun HistoryFields(vararg fields: Pair<Int, String?>) {
    val available = fields.filterNot { it.second.isNullOrBlank() }
    if (available.isEmpty()) return
    GlassCard(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            available.forEach { (label, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(label), style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(value.orEmpty(), style = MiuixTheme.textStyles.body1)
                }
            }
        }
    }
}

@Composable
private fun NotificationHistoryActionsSheet(
    entry: NotificationHistoryEntry,
    show: Boolean,
    onViewDetails: () -> Unit,
    onResend: () -> Unit,
    onDelete: () -> Unit,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
) {
    OverlayBottomSheet(
        show = show,
        title = stringResource(R.string.notification_history_options_title),
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
    ) {
        Column {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.notification_history_option_details),
                    summary = stringResource(R.string.notification_history_option_details_summary),
                    onClick = onViewDetails,
                )
                if (entry.sequenceNumber != null) {
                    ArrowPreference(
                        title = stringResource(R.string.notification_history_option_resend),
                        summary = stringResource(R.string.notification_history_option_resend_summary),
                        onClick = onResend,
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.notification_history_option_delete),
                    summary = stringResource(R.string.notification_history_option_delete_summary),
                    titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                    onClick = onDelete,
                )
            }
            ProfileActionSheetFooterSpacer()
        }
    }
}

@Composable
private fun NotificationSheetCloseButton(onDismissRequest: () -> Unit) {
    val dismiss = LocalDismissState.current ?: onDismissRequest
    GlassIconButton(
        onClick = dismiss,
        modifier = Modifier.padding(start = 12.dp),
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1, defaultSize = 28.dp),
            contentDescription = stringResource(R.string.common_close),
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NotificationDetailLine(
    title: String,
    value: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.main,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NotificationOperation.localizedLabel(): String = stringResource(
    when (this) {
        NotificationOperation.INSTALL -> R.string.notification_operation_install
        NotificationOperation.ENABLE -> R.string.notification_operation_enable
        NotificationOperation.DISABLE -> R.string.notification_operation_disable
        NotificationOperation.DELETE -> R.string.notification_operation_delete
        NotificationOperation.UNKNOWN -> R.string.notification_operation_unknown
    },
)

@Composable
private fun localizedNotificationOperation(rawValue: String): String =
    runCatching { NotificationOperation.valueOf(rawValue) }
        .getOrDefault(NotificationOperation.UNKNOWN)
        .localizedLabel()

@Composable
private fun NotificationHistoryAction.localizedLabel(): String = stringResource(
    when (this) {
        NotificationHistoryAction.SEND -> R.string.notification_history_action_send
        NotificationHistoryAction.DELETE -> R.string.notification_history_action_delete
    },
)

@Composable
private fun NotificationHistoryStatus.localizedLabel(): String = stringResource(
    when (this) {
        NotificationHistoryStatus.SUCCEEDED -> R.string.notification_history_status_succeeded
        NotificationHistoryStatus.FAILED -> R.string.notification_history_status_failed
    },
)

@Composable
private fun NotificationHistoryTrigger.localizedLabel(): String = stringResource(
    when (this) {
        NotificationHistoryTrigger.MANUAL -> R.string.notification_history_trigger_manual
        NotificationHistoryTrigger.AUTOMATIC -> R.string.notification_history_trigger_automatic
    },
)

@Composable
private fun String.localizedFailureLabel(): String = stringResource(
    when (this) {
        "rejected" -> R.string.notification_history_failure_rejected
        "exception" -> R.string.notification_history_failure_exception
        else -> R.string.notification_history_failure_unknown
    },
)

@Composable
fun ToolsScreen(
    state: HyperLpaUiState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onNavigate: (AppRoute) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
) {
    PreferencePage(
        listState = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        scrollBehavior = scrollBehavior,
        packStaticContent = true,
    ) {
        item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.tools_profile_management)) }
        item {
            GroupedCard {
                ArrowPreference(
                    title = stringResource(R.string.tools_batch_download),
                    summary = stringResource(R.string.tools_batch_download_summary),
                    onClick = { onNavigate(AppRoute.BatchDownload) },
                )
                ArrowPreference(
                    title = stringResource(R.string.tags_manager),
                    onClick = { onNavigate(AppRoute.TagManager) },
                )
                ArrowPreference(
                    title = stringResource(R.string.reminders_profile),
                    onClick = { onNavigate(AppRoute.ReminderSettings) },
                )
            }
        }
        item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.tools_diagnostics)) }
        item {
            GroupedCard {
                // The EID row on Profiles is normally the entry point for card details.
                if (!state.settings.showEidOnHome && state.lpa.euiccInfo != null) {
                    ArrowPreference(
                        title = stringResource(R.string.tools_euicc_information),
                        onClick = { onNavigate(AppRoute.EuiccDetails) },
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.tools_statistics),
                    onClick = { onNavigate(AppRoute.Statistics) },
                )
                ArrowPreference(
                    title = stringResource(R.string.tools_activity_logs),
                    onClick = { onNavigate(AppRoute.Logs) },
                )
            }
        }
    }
}

private val ReminderDateTimeFormatterCache =
    java.util.concurrent.ConcurrentHashMap<Pair<java.util.Locale, java.time.ZoneId>, DateTimeFormatter>()

private fun Instant.formatReminderDateTime(): String {
    val key = java.util.Locale.getDefault() to ZoneId.systemDefault()
    val formatter = ReminderDateTimeFormatterCache.getOrPut(key) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(key.first)
            .withZone(key.second)
    }
    return formatter.format(this)
}

@Composable
fun SettingsScreen(
    state: HyperLpaUiState,
    languageState: AppLanguageState,
    onSelectLanguage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    onNavigate: (AppRoute) -> Unit,
    onOpenAppearanceEditor: ((app.hyperlpa.ui.AppearanceEditorSheet?) -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    active: Boolean = true,
) {
    val useMonet = state.settings.useMonet
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchIndex = rememberSettingsSearchIndex()
    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()
    val searchResults = remember(trimmedQuery, searchIndex) {
        searchSettings(trimmedQuery, searchIndex)
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearSearch: () -> Unit = {
        searchQuery = ""
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    val backEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backEventState,
        isBackEnabled = active && isSearching,
        onBackCompleted = clearSearch,
    )
    val bottomInset = maxOf(
        contentPadding.calculateBottomPadding(),
        with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() },
    )
    val effectivePadding = PaddingValues(
        top = contentPadding.calculateTopPadding(),
        bottom = bottomInset,
    )
    PreferencePage(
        listState = listState,
        modifier = modifier,
        contentPadding = effectivePadding,
        scrollBehavior = scrollBehavior,
    ) {
        item(key = "settings-search") {
            app.hyperlpa.ui.components.Os4SearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it.take(MaxSearchQueryCharacters) },
                label = stringResource(R.string.settings_search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = SettingsSectionGap),
            )
        }
        if (!isSearching) {
            item(key = "settings-card-personalisation") {
                GroupedCard(
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(SettingsOptionsFadeMillis),
                        placementSpec = null,
                        fadeOutSpec = tween(SettingsOptionsFadeMillis),
                    ),
                    bottomSpacing = SettingsSectionGap,
                ) {
                    LanguagePreference(
                        languageState = languageState,
                        onSelectLanguage = onSelectLanguage,
                        useMonet = useMonet,
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.APPEARANCE,
                        useMonet = useMonet,
                        onClick = {
                            if (onOpenAppearanceEditor != null) {
                                onOpenAppearanceEditor(null)
                            } else {
                                onNavigate(AppRoute.AppearanceSettings)
                            }
                        },
                    )
                }
            }
            item(key = "settings-card-lpa") {
                GroupedCard(
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(SettingsOptionsFadeMillis),
                        placementSpec = null,
                        fadeOutSpec = tween(SettingsOptionsFadeMillis),
                    ),
                    bottomSpacing = SettingsSectionGap,
                ) {
                    SettingsEntryPreference(
                        group = SettingsGroup.READERS,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.ReaderSettings) },
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.REMOTE_DEVICES,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.RemoteDevices) },
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.COMPATIBILITY,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.CompatibilityWizard) },
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.NOTIFICATIONS,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.NotificationSettings) },
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.ADVANCED,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.AdvancedSettings) },
                    )
                }
            }
            item(key = "settings-card-privacy") {
                GroupedCard(
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(SettingsOptionsFadeMillis),
                        placementSpec = null,
                        fadeOutSpec = tween(SettingsOptionsFadeMillis),
                    ),
                    bottomSpacing = SettingsSectionGap,
                ) {
                    SettingsEntryPreference(
                        group = SettingsGroup.PRIVACY,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.PrivacySettings) },
                    )
                }
            }
            item(key = "settings-card-app") {
                GroupedCard(
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(SettingsOptionsFadeMillis),
                        placementSpec = null,
                        fadeOutSpec = tween(SettingsOptionsFadeMillis),
                    ),
                    bottomSpacing = SettingsSectionGap,
                ) {
                    SettingsEntryPreference(
                        group = SettingsGroup.BACKUP,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.BackupRestoreSettings) },
                    )
                    SettingsEntryPreference(
                        group = SettingsGroup.ABOUT,
                        useMonet = useMonet,
                        onClick = { onNavigate(AppRoute.About) },
                    )
                }
            }
        } else if (searchResults.isEmpty()) {
            inlinePageStateItem(key = "settings-search-empty", listState = listState) { stateModifier ->
                EmptyState(
                    title = stringResource(R.string.settings_search_empty),
                    icon = MiuixIcons.Symbol.Search,
                    actionText = stringResource(R.string.common_clear),
                    onAction = clearSearch,
                    modifier = stateModifier,
                )
            }
        } else {
            items(
                items = searchResults,
                key = { "settings-search-${it.group.name}" },
                contentType = { "settings-search-group" },
            ) { result ->
                GroupedCard(
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(SettingsResultsFadeMillis),
                        placementSpec = null,
                        fadeOutSpec = tween(SettingsResultsFadeMillis),
                    ),
                    bottomSpacing = SettingsSectionGap,
                ) {
                    if (result.group == SettingsGroup.LANGUAGE) {
                        LanguagePreference(
                            languageState = languageState,
                            onSelectLanguage = onSelectLanguage,
                            useMonet = useMonet,
                        )
                    } else {
                        val rows = rememberRevealList(result.entries) { it.id }
                        rows.entries.forEach { entry ->
                            key(entry.id) {
                                rows.Row(entry.id) {
                                    SettingsSearchResultRow(
                                        entry = entry,
                                        enabled = entry in result.entries,
                                        query = trimmedQuery,
                                        showIcon = entry.id == result.entries.firstOrNull()?.id,
                                        useMonet = useMonet,
                                        onClick = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            val route = entry.route
                                            if (
                                                onOpenAppearanceEditor != null &&
                                                (route == AppRoute.AppearanceSettings || route == AppRoute.ProfileDisplaySettings)
                                            ) {
                                                searchQuery = ""
                                                onOpenAppearanceEditor(entry.editorSheet)
                                            } else {
                                                route?.let(onNavigate)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsEntryPreference(
    group: SettingsGroup,
    useMonet: Boolean,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = stringResource(group.titleRes),
        startAction = { SettingsRowIcon(group = group, useMonet = useMonet) },
        onClick = onClick,
    )
}

@Composable
private fun LanguagePreference(
    languageState: AppLanguageState,
    onSelectLanguage: (Int) -> Unit,
    useMonet: Boolean,
) {
    val systemLabel = stringResource(R.string.settings_language_system)
    val items = remember(systemLabel, languageState.options) {
        buildList(languageState.options.size + 1) {
            add(systemLabel)
            languageState.options.forEach { add(it.displayName) }
        }
    }

    OverlayDropdownPreference(
        title = stringResource(R.string.settings_language),
        items = items,
        selectedIndex = languageState.selectedIndex + 1,
        enabled = languageState.options.isNotEmpty(),
        startAction = { SettingsRowIcon(group = SettingsGroup.LANGUAGE, useMonet = useMonet) },
        onSelectedIndexChange = { index -> onSelectLanguage(index - 1) },
    )
}

private val SettingsSectionGap = 12.dp
private const val SettingsOptionsFadeMillis = 180
private const val SettingsResultsFadeMillis = 150

@Composable
private fun PreferencePage(
    modifier: Modifier,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    packStaticContent: Boolean = false,
    content: LazyListScope.() -> Unit,
) {
    val pageContent = MishkaPageContent(content)
    CenteredContent(modifier = modifier) { sidePadding ->
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = rememberOverscrollOffsetCallback(scrollBehavior))
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                overscrollEffect = null,
                contentPadding = PaddingValues(
                    start = sidePadding,
                    end = sidePadding,
                    top = contentPadding.calculateTopPadding() + pageContent.topPadding,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp,
                ),
                content = if (packStaticContent) pageContent.packedContent else pageContent.content,
            )
            VerticalScrollBar(
                adapter = rememberMeasuredScrollBarAdapter(listState),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                trackPadding = contentPadding,
                topAppBarScrollBehavior = scrollBehavior,
            )
        }
    }
}

private const val MaxSearchQueryCharacters = 256
