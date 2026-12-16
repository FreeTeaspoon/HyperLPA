@file:OptIn(top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi::class)

package app.hyperlpa.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hyperlpa.R
import app.hyperlpa.remote.*
import app.hyperlpa.ui.LocalMiuixSnackbar
import app.hyperlpa.ui.adaptive.CenteredContent
import app.hyperlpa.ui.components.*
import app.hyperlpa.ui.components.Os4DropdownPreference as OverlayDropdownPreference
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal data class PhoneInboxTarget(val deviceId: String, val entryId: String)

@Composable
internal fun PhoneNotificationInboxScreen(
    inbox: Map<String, PhoneInboxDevice>,
    devices: RemoteDevicesUiState,
    views: Map<String, PhoneNotificationView>,
    contentPadding: PaddingValues,
    scrollBehavior: ScrollBehavior,
    modifier: Modifier = Modifier,
    pendingEuiccCount: Int = 0,
    refreshing: Boolean = false,
    refreshFailure: PhoneInboxRefreshFailure? = null,
    target: PhoneInboxTarget? = null,
    onTargetConsumed: () -> Unit = {},
    onArchive: (String, PhoneNotificationEntry, Boolean) -> Unit = { _, _, _ -> },
    onDelete: (String, PhoneNotificationEntry) -> Unit = { _, _ -> },
    onRefresh: (String?) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenPendingEuicc: () -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
) {
    var selectedDevice by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val peers = remember(devices.peers) { devices.peers.filter { it.approved && it.notificationSource } }
    val peersById = remember(peers) { peers.associateBy { it.id } }
    val sourceIds = peersById.keys
    val selected = selectedDevice.takeIf { it in sourceIds }
    val entries = remember(inbox, sourceIds, selected, showArchived) {
        inbox.filterKeys { it in sourceIds && (selected == null || selected == it) }.flatMap { (id, history) ->
            history.entries.filter { history.isArchived(it) == showArchived }.map { id to it }
        }.sortedByDescending { it.second.timestamp }
    }
    LaunchedEffect(target, inbox, sourceIds, selected, showArchived) {
        val current = target ?: return@LaunchedEffect
        val archivedTarget = inbox[current.deviceId]?.entries?.firstOrNull { it.id == current.entryId }
            ?.let { inbox.getValue(current.deviceId).isArchived(it) } == true
        if (selected != null || showArchived != archivedTarget) {
            selectedDevice = null
            showArchived = archivedTarget
            return@LaunchedEffect
        }
        val index = entries.indexOfFirst { it.first == current.deviceId && it.second.id == current.entryId }
        if (index >= 0) {
            listState.animateScrollToItem(index + 1)
            onTargetConsumed()
        } else if (inbox[current.deviceId]?.loaded == true || peers.none { it.id == current.deviceId }) {
            onTargetConsumed()
        }
    }
    val visibleViews = remember(views, sourceIds, selected) {
        views.filterKeys { id -> id in sourceIds && (selected == null || selected == id) }
    }
    val firstLoad = !devices.loaded || (entries.isEmpty() && visibleViews.values.any { it.loading && !it.loaded })
    val failedDevice = visibleViews.entries.firstOrNull { it.value.refreshError != null }
    val failure = refreshFailure?.takeIf { it.deviceId == null || selected == null || selected == it.deviceId }?.message
        ?: failedDevice?.let { (id, view) ->
            stringResource(R.string.phone_inbox_source_failure, peersById[id]?.name.orEmpty(), view.refreshError.orEmpty())
        }
    val context = LocalContext.current
    val snackbar = LocalMiuixSnackbar.current
    val copied = stringResource(R.string.phone_notifications_code_copied)
    val codeLabel = stringResource(R.string.phone_notifications_code_label)
    var deleteTarget by remember { mutableStateOf<Pair<String, PhoneNotificationEntry>?>(null) }
    var deleteRequested by remember { mutableStateOf(false) }
    PagePullToRefresh(
        suppressRefresh = firstLoad,
        isRefreshing = refreshing || visibleViews.values.any { it.refreshing },
        onRefresh = { onRefresh(selected) },
        modifier = modifier.fillMaxSize().overScrollVertical(
            onOffsetChanged = rememberOverscrollOffsetCallback(scrollBehavior),
        ),
        contentPadding = PaddingValues(top = contentPadding.calculateTopPadding() + RefreshHeaderTopGap),
        topAppBarScrollBehavior = scrollBehavior,
    ) {
        CenteredContent { sidePadding ->
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().testTag("phone-inbox-list").scrollEndHaptic(),
                overscrollEffect = null,
                contentPadding = PaddingValues(start = sidePadding, end = sidePadding,
                    top = contentPadding.calculateTopPadding() + 12.dp,
                    bottom = contentPadding.calculateBottomPadding() + 24.dp),
            ) {
                item(key = "inbox-controls", contentType = "inbox-controls") {
                    Column {
                        MutationVisibility(peers.isNotEmpty() || inbox.isNotEmpty()) {
                            WithoutTextMotion {
                                GroupedCard {
                                    OverlayDropdownPreference(
                                        title = stringResource(R.string.phone_inbox_device_filter),
                                        items = listOf(stringResource(R.string.phone_inbox_all_devices)) + peers.map { it.name },
                                        selectedIndex = peers.indexOfFirst { it.id == selected } + 1,
                                        onSelectedIndexChange = { selectedDevice = peers.getOrNull(it - 1)?.id },
                                    )
                                    OverlayDropdownPreference(
                                        title = stringResource(R.string.phone_inbox_view),
                                        items = listOf(stringResource(R.string.phone_inbox_inbox), stringResource(R.string.phone_inbox_archived)),
                                        selectedIndex = if (showArchived) 1 else 0,
                                        onSelectedIndexChange = { showArchived = it == 1 },
                                    )
                                }
                            }
                        }
                        PreferenceValueExpansion(pendingEuiccCount.takeIf { it > 0 }) { count ->
                            WithoutTextMotion {
                                GroupedCard {
                                    ArrowPreference(title = stringResource(R.string.phone_inbox_pending_euicc),
                                        summary = stringResource(R.string.phone_inbox_pending_count, count),
                                        enabled = pendingEuiccCount > 0, onClick = onOpenPendingEuicc)
                                }
                            }
                        }
                        MutationContent(failure, contentKey = { it != null }) { message ->
                            if (message != null) {
                                WithoutTextMotion {
                                    GroupedCard {
                                        ArrowPreference(title = stringResource(R.string.phone_inbox_refresh_failed),
                                            summary = message, onClick = { onRefresh(selected) })
                                    }
                                }
                            }
                        }
                    }
                }
                if (entries.isEmpty()) {
                    inlinePageStateItem(key = "inbox-state", listState = listState) { stateModifier ->
                        PageStateHost(state = if (firstLoad) PageStateKind.LOADING else PageStateKind.EMPTY,
                            modifier = Modifier.fillMaxWidth()) { kind ->
                            if (kind == PageStateKind.LOADING) LoadingState(stringResource(R.string.common_loading), stateModifier)
                            else MutationContent(showArchived) { archived ->
                                WithoutTextMotion {
                                    EmptyState(
                                        title = stringResource(if (archived) R.string.phone_inbox_archive_empty else R.string.phone_notifications_empty),
                                        icon = if (archived) MiuixIcons.Symbol.FolderFill else MiuixIcons.Symbol.Messages,
                                        modifier = stateModifier,
                                        actionText = when {
                                            archived -> stringResource(R.string.phone_inbox_show_inbox)
                                            peers.isEmpty() -> stringResource(R.string.remote_title)
                                            else -> null
                                        },
                                        onAction = when {
                                            archived -> ({ showArchived = false })
                                            peers.isEmpty() -> onOpenDevices
                                            else -> null
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                items(entries, key = { (id, entry) -> "$id/${entry.id}" }, contentType = { "phone-notification" }) { (id, entry) ->
                    val peer = peersById[id]
                    val source = peer?.name.orEmpty()
                    PhoneNotificationRow(entry, rowMutation(Modifier.testTag("phone-notification/$id/${entry.id}")),
                        sourceName = source, offline = peer?.online != true, archived = showArchived,
                        onArchive = { onArchive(id, entry, !showArchived) },
                        onDelete = { deleteTarget = id to entry; deleteRequested = true },
                        onCopyCode = { code ->
                            context.copySensitive(codeLabel, code)
                            snackbar(copied, SnackbarDuration.Short)
                        })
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
    app.hyperlpa.ui.components.Os4Dialog(
        show = deleteRequested,
        title = stringResource(R.string.phone_inbox_delete_title),
        summary = stringResource(R.string.phone_inbox_delete_summary),
        onDismissRequest = { deleteRequested = false },
        onDismissFinished = { if (!deleteRequested) deleteTarget = null },
    ) {
        DialogActionRow(
            onCancel = { deleteRequested = false },
            confirmText = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                if (deleteRequested) {
                    deleteRequested = false
                    deleteTarget?.let { (id, entry) -> onDelete(id, entry) }
                }
            },
        )
    }

}

@Composable
internal fun PhoneInboxSettingsScreen(
    devices: RemoteDevices,
    onBack: () -> Unit,
    onRequestPermission: ((Boolean) -> Unit) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenSharing: () -> Unit,
) {
    val state by devices.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var alertsAvailable by remember { mutableStateOf(true) }
    LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        alertsAvailable = hasRemoteNotificationPermission(context)
    }
    DetailLazyScaffold(title = stringResource(R.string.phone_inbox_alerts_title), onBack = onBack) { _ ->
        item {
            GroupedCard {
                SwitchPreference(title = stringResource(R.string.phone_inbox_alerts_enabled),
                    summary = stringResource(if (state.remoteNotificationAlerts && !alertsAvailable)
                        R.string.phone_inbox_alerts_blocked else R.string.phone_inbox_alerts_enabled_summary),
                    checked = state.remoteNotificationAlerts,
                    onCheckedChange = { enabled ->
                        if (!enabled) devices.setRemoteNotificationAlerts(false)
                        else onRequestPermission { granted ->
                            alertsAvailable = granted
                            if (granted) devices.setRemoteNotificationAlerts(true)
                        }
                    })
                ArrowPreference(title = stringResource(R.string.phone_inbox_system_settings), onClick = onOpenSystemSettings)
            }
        }
        item { GroupedCard {
            ArrowPreference(title = stringResource(R.string.phone_notifications_title), onClick = onOpenSharing)
        } }
    }
}
