package app.hyperlpa.ui.screens

import androidx.compose.animation.animateContentSize
import app.hyperlpa.ui.components.ExpansionHeightSpring
import app.hyperlpa.ui.components.InlineMetadata
import app.hyperlpa.ui.components.PreferenceValueExpansion
import dev.hyperkit.ui.rememberHyperDialogFocusRequester
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.glass.GlassCard
import app.hyperlpa.ui.components.Os4BottomSheet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.hyperlpa.R
import app.hyperlpa.remote.PhoneNotificationEntry
import app.hyperlpa.remote.PhoneNotificationListener
import app.hyperlpa.remote.RemoteDevices
import app.hyperlpa.remote.RemoteDevicesUiState
import app.hyperlpa.remote.RemotePeerUi
import app.hyperlpa.remote.detectOtp
import app.hyperlpa.remote.otpDigits
import app.hyperlpa.ui.LocalMiuixSnackbar
import app.hyperlpa.ui.components.AppIcon
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.EmptyState
import app.hyperlpa.ui.components.ErrorCard
import app.hyperlpa.ui.components.FieldError
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.LoadingState
import app.hyperlpa.ui.components.MutationContent
import app.hyperlpa.ui.components.MutationVisibility
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import app.hyperlpa.ui.components.Os4IconDropdownMenu as OverlayIconDropdownMenu
import app.hyperlpa.ui.components.Os4ListSearch
import app.hyperlpa.ui.components.Os4SearchButton
import app.hyperlpa.ui.components.behindSearch
import app.hyperlpa.ui.components.PageStart
import app.hyperlpa.ui.components.PageStateKind
import app.hyperlpa.ui.components.PreferenceExpansion
import app.hyperlpa.ui.components.RevealList
import app.hyperlpa.ui.components.SectionHeading
import app.hyperlpa.ui.components.TextInputDialog
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.components.WorkflowAction
import app.hyperlpa.ui.components.appLabel
import app.hyperlpa.ui.components.cachedAppLabel
import app.hyperlpa.ui.components.lazyGroup
import app.hyperlpa.ui.components.mutationItem
import app.hyperlpa.ui.components.preferenceExpansionLayer
import app.hyperlpa.ui.components.rememberRevealList
import app.hyperlpa.ui.components.rowMutation
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.NoNetwork1
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val RemoteSetupGuideUrl = "https://github.com/FreeTeaspoon/HyperLPA/blob/main/relay/README.md"
private const val LocalHistory = "local"
private const val HiddenNotificationText = "Sensitive notification content hidden"
private val OnlineColor = Color(0xFF34C759)

@Composable
internal fun RemoteDevicesScreen(
    devices: RemoteDevices,
    onBack: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onOpenPhoneNotifications: () -> Unit,
    onScanPairingCode: () -> Unit,
    state: RemoteDevicesUiState = devices.ui.collectAsStateWithLifecycle().value,
) {
    val context = LocalContext.current
    val refreshScope = rememberCoroutineScope()
    val requestLocalNetworkPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) refreshScope.launch { devices.refresh(discoverCatalogs = false) }
    }
    var refreshing by remember { mutableStateOf(false) }
    val showSnackbar = LocalMiuixSnackbar.current
    val codeLabel = stringResource(R.string.remote_code_label)
    val codeCopied = stringResource(R.string.remote_code_copied)
    // Credentials deliberately do not survive Activity/process recreation in saved state.
    var address by remember { mutableStateOf("") }
    var enrollment by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf(false) }
    var configuring by remember { mutableStateOf(false) }
    var dialogPeer by remember { mutableStateOf<RemotePeerUi?>(null) }
    var showPeerDialog by remember { mutableStateOf(false) }
    var removeRelay by remember { mutableStateOf(false) }
    var editRelay by remember { mutableStateOf(false) }
    var relayDraft by remember { mutableStateOf("") }
    var relayEnrollment by remember { mutableStateOf("") }
    var relayTested by remember { mutableStateOf(false) }
    val configured = state.loaded && state.relay.isNotBlank()
    val (approved, pending) = remember(state.peers) { state.peers.partition { it.approved } }
    val paired = androidx.compose.runtime.key(configured) { rememberRevealList(approved) { it.id } }
    val requests = androidx.compose.runtime.key(configured) { rememberRevealList(pending) { it.id } }
    LaunchedEffect(state.loaded, state.relay) {
        if (state.loaded) { address = state.relay; name = state.name; if (state.relay.isNotBlank()) enrollment = "" }
    }
    DisposableEffect(devices) { onDispose(devices::clearError) }
    DetailLazyScaffold(
        title = stringResource(R.string.remote_title),
        onBack = onBack,
        actions = {
            MutationVisibility(configured, resize = false) {
                OverlayIconDropdownMenu(
                    entry = DropdownEntry(listOf(DropdownItem(
                        text = stringResource(R.string.remote_remove_relay),
                        onClick = { removeRelay = true },
                    ))),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.More, defaultSize = 28.dp),
                        contentDescription = stringResource(R.string.remote_more_options),
                    )
                }
            }
        },
        workflowAction = if (!state.loaded || configured) null else WorkflowAction(
            text = stringResource(R.string.remote_save),
            onClick = {
                configuring = true
                devices.configure(address, enrollment, name) { configuring = false }
            },
            busy = configuring,
            enabled = !state.busy && address.isNotBlank() && enrollment.isNotBlank() && name.isNotBlank(),
        ),
        packStaticContent = false,
        isRefreshing = refreshing,
        refreshEnabled = configured && !state.busy,
        onRefresh = {
            if (!refreshing) {
                refreshing = true
                refreshScope.launch {
                    try {
                        devices.refresh()
                    } finally {
                        refreshing = false
                    }
                }
            }
        },
        pageState = if (state.loaded) PageStateKind.CONTENT else PageStateKind.LOADING,
        pageStateContent = { LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize()) },
    ) { _ ->
        when {
            !state.loaded -> Unit
            !configured -> {
                state.error?.let { message -> mutationItem("remote-setup-error", PageStart.Inset) { ErrorCard(message) } }

                mutationItem("relay-address-title", PageStart.Heading) { SectionHeading(stringResource(R.string.remote_relay_address)) }
                mutationItem("relay-address") {
                    Column {
                    FormField(address, { if (it.length <= 253) address = it },
                        stringResource(R.string.remote_relay_address_hint), keyboardType = KeyboardType.Uri)
                    RemoteSetupGuidance()
                    }
                }
                mutationItem("relay-enrollment-title", PageStart.Heading) { SectionHeading(stringResource(R.string.remote_enrollment_key)) }
                mutationItem("relay-enrollment") {
                    FormField(enrollment, { if (it.length <= 256) enrollment = it },
                        stringResource(R.string.remote_enrollment_key_hint), keyboardType = KeyboardType.Password,
                        visualTransformation = PasswordVisualTransformation())
                }
                mutationItem("relay-device-name-title", PageStart.Heading) { SectionHeading(stringResource(R.string.remote_device_name)) }
                mutationItem("relay-device-name") {
                    FormField(name, { if (it.length <= 80) name = it },
                        stringResource(R.string.remote_device_name_hint), last = true)
                }
            }
            else -> {
                state.error?.let { message -> mutationItem("remote-setup-error", PageStart.Inset) { ErrorCard(message) } }
                mutationItem("remote-access") {
                    GroupedCard {
                        val status = when {
                            !state.enabled -> R.string.remote_access_summary
                            state.connected -> R.string.remote_connected
                            else -> R.string.remote_disconnected
                        }
                        WithoutTextMotion {
                            SwitchPreference(
                                modifier = Modifier.animateContentSize(ExpansionHeightSpring),
                                title = stringResource(R.string.remote_access),
                                summary = if (state.pendingOperations > 0) {
                                    stringResource(status) + "\n" + stringResource(R.string.remote_pending_operations)
                                } else stringResource(status),
                                checked = state.enabled,
                                onCheckedChange = { enabled ->
                                    devices.setEnabled(enabled)
                                    if (enabled && Build.VERSION.SDK_INT >= 37 &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            app.hyperlpa.remote.LanPeerTransport.LocalNetworkPermission,
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        runCatching {
                                            requestLocalNetworkPermission.launch(
                                                app.hyperlpa.remote.LanPeerTransport.LocalNetworkPermission,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                item("remote-pairing") {
                    PairingActions(
                        state = state,
                        onCreate = devices::createInvitation,
                        onCopy = { code ->
                            val current = devices.ui.value
                            if (code == current.invitation && current.invitationExpiresAt > System.currentTimeMillis()) {
                                context.copySensitive(codeLabel, code)
                                showSnackbar(codeCopied, SnackbarDuration.Short)
                            }
                        },
                        onClearError = devices::clearError,
                        onScan = onScanPairingCode,
                        onPair = devices::pair,
                    )
                }
                peerGroup("request", R.string.remote_requests, requests, pending) { peer ->
                    dialogPeer = peer
                    showPeerDialog = true
                }
                peerGroup("peer", R.string.remote_peers, paired, approved) { onOpenDevice(it.id) }
                item("this-phone-heading", contentType = PageStart.Heading) {
                    SectionHeading(stringResource(R.string.onboarding_reader_phone))
                }
                item("this-phone") {
                    GroupedCard {
                        ArrowPreference(
                            title = stringResource(R.string.remote_device_name),
                            summary = state.name,
                            onClick = { editingName = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.phone_notifications_title),
                            summary = stringResource(if (state.sharePhoneNotifications) R.string.phone_notifications_on
                                else R.string.phone_notifications_off),
                            onClick = onOpenPhoneNotifications,
                        )
                        ArrowPreference(
                            title = stringResource(R.string.remote_relay_address),
                            summary = state.relay.removePrefix("https://"),
                            onClick = {
                                relayDraft = state.relay
                                relayEnrollment = ""
                                relayTested = false
                                devices.clearError()
                                editRelay = true
                            },
                        )
                    }
                }
            }
        }
    }
    TextInputDialog(
        show = editingName,
        title = stringResource(R.string.remote_device_name),
        summary = stringResource(R.string.remote_name_summary),
        initialValue = state.name,
        maxLength = 80,
        onDismiss = { editingName = false },
        onConfirm = { value ->
            if (value.trim() != state.name) devices.setName(value)
            editingName = false
        },
    )
    OverlayDialog(
        show = editRelay,
        onDismissFinished = { if (!editRelay) { relayDraft = ""; relayEnrollment = ""; relayTested = false } },
        title = stringResource(R.string.remote_relay_address),
        summary = stringResource(R.string.remote_relay_edit_summary),
        onDismissRequest = {
            editRelay = false
        },
    ) {
        val focusRequester = rememberHyperDialogFocusRequester(editRelay)
        val haptic = LocalHapticFeedback.current
        var submitting by remember { mutableStateOf(false) }
        var wasOpen by remember { mutableStateOf(editRelay) }
        if (editRelay && !wasOpen) submitting = false
        wasOpen = editRelay
        val canSubmit = !state.busy && !submitting && relayDraft.isNotBlank()
        val submitRelay: (Boolean) -> Unit = { performHaptic ->
            if (editRelay && canSubmit) {
                submitting = true
                if (performHaptic) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                if (relayTested) {
                    devices.setRelay(relayDraft, relayEnrollment) { success ->
                        submitting = false
                        if (success) {
                            editRelay = false
                        }
                    }
                } else {
                    val testedAddress = relayDraft
                    devices.testRelay(testedAddress) { success ->
                        submitting = false
                        relayTested = success && editRelay && relayDraft == testedAddress
                    }
                }
            }
        }
        Column {
            GlassTextField(
                value = relayDraft,
                onValueChange = {
                    if (it.length <= 253) {
                        relayDraft = it
                        relayTested = false
                    }
                },
                label = stringResource(R.string.remote_relay_address_hint),
                useLabelAsPlaceholder = true,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            Spacer(Modifier.height(12.dp))
            GlassTextField(
                value = relayEnrollment,
                onValueChange = { if (it.length <= 256) relayEnrollment = it },
                label = stringResource(R.string.remote_enrollment_key),
                useLabelAsPlaceholder = true,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submitRelay(true) }),
                modifier = Modifier.fillMaxWidth(),
            )
            MutationContent(state.error, contentKey = { it != null }) { message ->
                message?.let { FieldError(it) }
            }
            MutationVisibility(relayTested) {
                Text(
                    text = stringResource(R.string.remote_relay_test_success),
                    color = OnlineColor,
                    style = MiuixTheme.textStyles.footnote1,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            DialogActionRow(
                onCancel = {
                    editRelay = false
                },
                confirmText = stringResource(if (relayTested) R.string.remote_save_relay else R.string.remote_test_relay),
                confirmEnabled = canSubmit,
                onConfirm = { submitRelay(false) },
            )
        }
    }
    val peer = dialogPeer
    OverlayDialog(
        show = showPeerDialog && peer != null,
        onDismissFinished = { if (!showPeerDialog) dialogPeer = null },
        title = if (peer?.incoming == true) stringResource(R.string.remote_incoming_request) else peer?.name,
        summary = peer?.let {
            stringResource(if (it.incoming && it.groupOwner) R.string.remote_group_owner_summary
                else if (it.incoming) R.string.remote_incoming_summary else R.string.remote_outgoing_summary, it.name)
        },
        onDismissRequest = { showPeerDialog = false },
    ) {
        if (peer?.incoming == true) {
            DialogActionRow(
                onCancel = {
                    if (showPeerDialog) {
                        showPeerDialog = false
                        devices.forget(peer.id)
                    }
                },
                cancelText = stringResource(R.string.remote_remove),
                confirmText = stringResource(R.string.remote_approve),
                confirmEnabled = state.connected,
                onConfirm = {
                    if (showPeerDialog) {
                        showPeerDialog = false
                        devices.approve(peer.id)
                    }
                },
            )
        } else {
            DialogActionRow(
                onCancel = { showPeerDialog = false },
                confirmText = stringResource(R.string.remote_remove),
                destructive = true,
                onConfirm = {
                    if (showPeerDialog) {
                        showPeerDialog = false
                        peer?.let { devices.forget(it.id) }
                    }
                },
            )
        }
    }
    OverlayDialog(
        show = removeRelay,
        title = stringResource(R.string.remote_remove_relay_title),
        summary = stringResource(R.string.remote_remove_relay_summary),
        onDismissRequest = { removeRelay = false },
    ) {
        DialogActionRow(
            onCancel = { removeRelay = false },
            confirmText = stringResource(R.string.remote_remove),
            destructive = true,
            onConfirm = {
                if (removeRelay) {
                    removeRelay = false
                    devices.unregister()
                }
            },
        )
    }
}

@Composable
private fun RemoteSetupGuidance() {
    val guide = stringResource(R.string.remote_setup_guide)
    val linkStyle = TextLinkStyles(SpanStyle(color = MiuixTheme.colorScheme.primary))
    Column(Modifier.padding(horizontal = 12.dp).padding(bottom = 6.dp)) {
        Text(
            text = buildAnnotatedString {
                withLink(LinkAnnotation.Url(RemoteSetupGuideUrl, linkStyle)) { append(guide) }
            },
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    last: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = placeholder,
        useLabelAsPlaceholder = true,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        visualTransformation = visualTransformation,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = if (last) 12.dp else 6.dp),
    )
}

private fun LazyListScope.peerGroup(
    key: String,
    heading: Int,
    peers: RevealList<RemotePeerUi, String>,
    activePeers: List<RemotePeerUi>,
    onOpen: (RemotePeerUi) -> Unit,
) {
    if (peers.entries.isEmpty()) return
    item("$key-heading", contentType = PageStart.Heading) {
        peers.Group { SectionHeading(stringResource(heading)) }
    }
    lazyGroup(
        entries = peers.entries,
        key = { it.id },
        contentType = key,
        rowModifier = { Modifier },
        wrapRow = { peer, content -> peers.Row(peer.id, content = content) },
    ) { peer ->
        ArrowPreference(
            title = peer.name,
            enabled = peer in activePeers,
            summary = when {
                peer.approved -> null
                peer.incoming -> stringResource(R.string.remote_needs_approval)
                else -> stringResource(R.string.remote_waiting_approval)
            },
            startAction = if (peer.approved) {
                { StatusDot(peer.online, stringResource(if (peer.online) R.string.remote_online else R.string.remote_offline)) }
            } else null,
            onClick = { onOpen(peer) },
        )
    }
}

@Composable
private fun StatusDot(online: Boolean, description: String) {
    val color = androidx.compose.animation.animateColorAsState(
        if (online) OnlineColor else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.35f),
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "Peer status",
    )
    Box(
        Modifier
            .padding(end = 12.dp)
            .size(8.dp)
            .clip(CircleShape)
            .background(color.value)
            .semantics { contentDescription = description },
    )
}

@Composable
internal fun PhoneNotificationSettingsScreen(
    devices: RemoteDevices,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    apps: List<Pair<String, String>>?,
    state: RemoteDevicesUiState = devices.ui.collectAsStateWithLifecycle().value,
) {
    val context = LocalContext.current
    val showSnackbar = LocalMiuixSnackbar.current
    val listenerGranted = rememberNotificationListenerGranted()
    val commandCopied = stringResource(R.string.phone_notifications_adb_copied)
    var showSensitiveNotificationSetup by remember { mutableStateOf(false) }
    val sensitiveNotificationCommand = remember(context.packageName) {
        "adb shell cmd appops set --user 0 ${context.packageName} RECEIVE_SENSITIVE_NOTIFICATIONS allow"
    }
    val sharing = state.sharePhoneNotifications
    val visibility = updateTransition(sharing, label = "Phone notification sharing")
    val revealLayer = visibility.preferenceExpansionLayer(blur = true)
    // Keep the lazy rows through the exit so they share the controls' fade and blur.
    val showSharingOptions = sharing || visibility.currentState || visibility.isRunning
    val sourceApps = if (showSharingOptions) apps.orEmpty() else emptyList()
    val recipients = remember(state.peers) { state.peers.filter { it.approved } }
    var searching by remember(sharing) { mutableStateOf(false) }
    val searchLabel = stringResource(R.string.phone_notifications_search_apps)
    DisposableEffect(devices) { onDispose(devices::clearError) }
    DetailLazyScaffold(
        title = stringResource(R.string.phone_notifications_title),
        onBack = onBack,
        modifier = Modifier.behindSearch(searching),
        actions = {
            MutationVisibility(sharing && sourceApps.isNotEmpty(), resize = false) {
                Os4SearchButton(searchLabel) { searching = true }
            }
        },
        pageState = if (apps == null) PageStateKind.LOADING else PageStateKind.CONTENT,
        pageStateContent = { LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize()) },
    ) { _ ->
        item("phone-sharing-error", contentType = PageStart.Inset) {
            PreferenceValueExpansion(state.error) { ErrorCard(it) }
        }
        item(key = "phone-sharing-options") {
            GroupedCard {
                SwitchPreference(
                    title = stringResource(R.string.phone_notifications_share),
                    summary = stringResource(R.string.phone_notifications_share_summary),
                    checked = sharing,
                    onCheckedChange = devices::setPhoneNotificationSharing,
                )
                PreferenceExpansion(visibility, revealLayer) {
                    ArrowPreference(
                        title = stringResource(R.string.phone_notifications_access),
                        summary = stringResource(if (listenerGranted) R.string.phone_notifications_access_granted
                            else R.string.phone_notifications_access_required),
                        enabled = sharing,
                        onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    )
                    if (Build.VERSION.SDK_INT >= 35) {
                        ArrowPreference(
                            title = stringResource(R.string.phone_notifications_adb_title),
                            summary = stringResource(R.string.phone_notifications_adb_summary),
                            enabled = sharing,
                            onClick = { showSensitiveNotificationSetup = true },
                        )
                    }
                }
                ArrowPreference(
                    title = stringResource(R.string.phone_notifications_this_phone),
                    onClick = onOpenHistory,
                )
            }
        }
        if (showSharingOptions && recipients.isNotEmpty()) {
            mutationItem("notification-recipients-heading", contentType = PageStart.Heading) {
                SectionHeading(stringResource(R.string.phone_notifications_share_with), modifier = revealLayer)
            }
            lazyGroup(
                entries = recipients,
                key = { it.id },
                contentType = "notification-recipient",
                rowModifier = { rowMutation(revealLayer) },
            ) { peer ->
                SwitchPreference(
                    title = peer.name,
                    checked = peer.id in state.notificationPeers,
                    enabled = sharing,
                    onCheckedChange = { devices.setNotificationPeer(peer.id, it) },
                )
            }
        }
        if (sourceApps.isNotEmpty()) {
            mutationItem("notification-sources-heading", contentType = PageStart.Heading) {
                SectionHeading(stringResource(R.string.phone_notifications_apps), modifier = revealLayer)
            }
        }
        notificationAppRows(sourceApps, state, devices::setNotificationApp, revealLayer)
    }
    Os4ListSearch(expanded = searching, label = searchLabel, onDismiss = { searching = false }) { query ->
        val matches = searchNotificationApps(sourceApps, query)
        if (matches.isEmpty()) {
            item("app-search-empty") {
                Box(rowMutation()) {
                    EmptyState(stringResource(R.string.phone_notifications_no_matching_apps),
                        icon = MiuixIcons.Symbol.Search, modifier = Modifier.fillParentMaxSize())
                }
            }
        } else {
            notificationAppRows(matches, state, devices::setNotificationApp)
        }
    }
    val adbTitle = stringResource(R.string.phone_notifications_adb_title)
    OverlayDialog(
        show = showSensitiveNotificationSetup,
        title = adbTitle,
        summary = stringResource(R.string.phone_notifications_adb_instructions),
        onDismissRequest = { showSensitiveNotificationSetup = false },
    ) {
        Column {
            Text(sensitiveNotificationCommand, style = MiuixTheme.textStyles.body2)
            Spacer(Modifier.height(12.dp))
            DialogActionRow(
                onCancel = { showSensitiveNotificationSetup = false },
                confirmText = stringResource(R.string.phone_notifications_adb_copy),
                onConfirm = {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(
                        ClipData.newPlainText(adbTitle, sensitiveNotificationCommand),
                    )
                    showSnackbar(commandCopied, SnackbarDuration.Short)
                    showSensitiveNotificationSetup = false
                },
            )
        }
    }
}

private val AppSearchWhitespace = Regex("\\s+")

internal fun searchNotificationApps(apps: List<Pair<String, String>>, query: String): List<Pair<String, String>> {
    if (query.isBlank()) return apps
    val terms = query.trim().split(AppSearchWhitespace)
    return apps.filter { (packageName, label) ->
        terms.all { label.contains(it, ignoreCase = true) || packageName.contains(it, ignoreCase = true) }
    }
}

private fun LazyListScope.notificationAppRows(
    apps: List<Pair<String, String>>,
    state: RemoteDevicesUiState,
    onChange: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    lazyGroup(apps, key = { it.first }, contentType = "notification-sources", rowModifier = { rowMutation(modifier) }) { (pkg, label) ->
        SwitchPreference(
            title = label,
            checked = pkg in state.allowedNotificationApps,
            enabled = state.sharePhoneNotifications,
            startAction = { AppIcon(pkg, label, Modifier.padding(end = 12.dp)) },
            onCheckedChange = { onChange(pkg, it) },
        )
    }
}

@Composable
internal fun PhoneNotificationHistoryScreen(devices: RemoteDevices, deviceId: String, onBack: () -> Unit) {
    val state by devices.ui.collectAsStateWithLifecycle()
    val phoneView by devices.phoneView.collectAsStateWithLifecycle()
    val inbox by devices.phoneInbox.collectAsStateWithLifecycle()
    val localNotifications by devices.localNotifications.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val showSnackbar = LocalMiuixSnackbar.current
    val codeLabel = stringResource(R.string.phone_notifications_code_label)
    val codeCopied = stringResource(R.string.phone_notifications_code_copied)
    val local = deviceId == LocalHistory
    val peer = state.peers.firstOrNull { it.id == deviceId }
    val refreshScope = rememberCoroutineScope()
    var localRefreshing by remember { mutableStateOf(false) }
    var clearRequested by remember { mutableStateOf(false) }
    var removeRequested by remember { mutableStateOf(false) }
    var removingDevice by remember { mutableStateOf(false) }
    var removeDialogExiting by remember { mutableStateOf(false) }
    var deviceRemoved by remember { mutableStateOf(false) }
    LaunchedEffect(deviceRemoved, removeDialogExiting) {
        if (deviceRemoved && !removeDialogExiting) onBack()
    }
    LaunchedEffect(deviceId) {
        if (local) devices.reloadLocalPhoneNotifications() else devices.refreshPhoneNotifications(deviceId)
    }
    DisposableEffect(deviceId) {
        onDispose {
            if (!local) devices.closePhoneNotifications(deviceId)
            devices.clearError()
        }
    }
    var clearingPopupLocked by remember { mutableStateOf(false) }
    val view = phoneView.takeIf { it.deviceId == deviceId }
    var activeMessage by remember(deviceId) { mutableStateOf<PhoneNotificationEntry?>(null) }
    val history = inbox[deviceId]
    val entries = if (local) localNotifications else history?.messages.orEmpty().filterNot { history?.isArchived(it) == true }
    val available = local || view?.available == true
    val pageLoading = !local && (view == null || (view.loading && !available && entries.isEmpty()))
    val title = if (local) state.name else peer?.name.orEmpty()
    val copyCode: (String) -> Unit = { code ->
        context.copySensitive(codeLabel, code)
        showSnackbar(codeCopied, SnackbarDuration.Short)
    }
    DetailLazyScaffold(
        title = title.ifBlank { stringResource(R.string.phone_notifications_title) },
        onBack = onBack,
        isRefreshing = if (local) localRefreshing else view?.refreshing == true,
        refreshEnabled = view?.clearing != true && !clearingPopupLocked,
        refreshOnError = false,
        onRefresh = {
            if (!local) {
                devices.refreshPhoneNotifications(deviceId, userInitiated = true)
            } else if (!localRefreshing) {
                localRefreshing = true
                refreshScope.launch {
                    try {
                        devices.reloadLocalPhoneNotifications().join()
                    } finally {
                        localRefreshing = false
                    }
                }
            }
        },
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MutationVisibility(entries.isNotEmpty(), resize = false) {
                    IconButton(enabled = !clearingPopupLocked && view?.clearing != true, onClick = { clearRequested = true }) {
                        Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete, defaultSize = 28.dp), contentDescription = stringResource(R.string.phone_notifications_clear))
                    }
                }
                MutationVisibility(peer != null, resize = false) {
                    OverlayIconDropdownMenu(
                        entry = DropdownEntry(listOf(DropdownItem(
                            text = stringResource(R.string.remote_remove_device),
                            onClick = { if (!removingDevice) removeRequested = true },
                        ))),
                    ) {
                        Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.More, defaultSize = 28.dp), contentDescription = stringResource(R.string.remote_more_options))
                    }
                }
            }
        },
        pageState = when {
            pageLoading -> PageStateKind.LOADING
            !available && entries.isEmpty() -> PageStateKind.ERROR
            available && entries.isEmpty() -> PageStateKind.EMPTY
            else -> PageStateKind.CONTENT
        },
        pageStateContent = { kind ->
            if (kind == PageStateKind.LOADING) {
                LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize())
            } else {
                if (kind == PageStateKind.ERROR) {
                    val defaultUnavailable = stringResource(R.string.phone_notifications_unavailable)
                    app.hyperlpa.ui.components.ErrorState(
                        title = stringResource(R.string.phone_notifications_unavailable_title),
                        message = view?.error?.takeUnless { it == defaultUnavailable }.orEmpty(),
                        icon = MiuixIcons.Symbol.NoNetwork1,
                        actionText = stringResource(R.string.common_retry),
                        onAction = { devices.refreshPhoneNotifications(deviceId, retry = true) },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    EmptyState(
                        title = stringResource(R.string.phone_notifications_empty),
                        icon = MiuixIcons.Symbol.Messages,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        },
    ) { _ ->
        (view?.error ?: state.error)?.let { message -> mutationItem("phone-history-error", PageStart.Inset) { ErrorCard(message) } }
        when {
            pageLoading -> Unit
            entries.isEmpty() -> Unit
            else -> items(entries.sortedByDescending { it.timestamp }, key = { it.id }, contentType = { "phone-notification" }) { entry ->
                PhoneNotificationRow(entry, rowMutation(), onCopyCode = copyCode, onOpen = { activeMessage = entry })
            }
        }
    }
    activeMessage?.let { entry ->
        val current = entries.firstOrNull { it.id == entry.id }
        PhoneNotificationActions(
            current ?: entry, onCopyCode = copyCode, onDismissFinished = { activeMessage = null },
            available = current != null,
        )
    }
    app.hyperlpa.ui.components.CompactProgressDialog(
        stringResource(R.string.phone_notifications_clear).takeIf { view?.clearing == true }) { clearingPopupLocked = it }
    OverlayDialog(
        show = clearRequested,
        title = stringResource(R.string.phone_notifications_clear_title),
        summary = if (local) stringResource(R.string.phone_notifications_clear_local_summary)
            else stringResource(R.string.phone_notifications_clear_remote_summary, title),
        onDismissRequest = { clearRequested = false },
    ) {
        DialogActionRow(
            onCancel = { clearRequested = false },
            confirmText = stringResource(R.string.common_clear),
            destructive = true,
            onConfirm = {
                if (clearRequested) {
                    clearRequested = false
                    devices.clearPhoneNotifications(deviceId)
                }
            },
        )
    }
    OverlayDialog(
        show = removeRequested,
        onDismissFinished = { removeDialogExiting = false },
        title = stringResource(R.string.remote_remove_title),
        summary = stringResource(R.string.remote_remove_summary),
        onDismissRequest = { removeRequested = false },
    ) {
        DialogActionRow(
            onCancel = { removeRequested = false },
            confirmText = stringResource(R.string.remote_remove),
            destructive = true,
            onConfirm = {
                if (removeRequested && !removingDevice) {
                    removingDevice = true
                    removeDialogExiting = true
                    removeRequested = false
                    devices.forget(deviceId) { success ->
                        deviceRemoved = success
                        if (!success) removingDevice = false
                    }
                }
            },
        )
    }
}

private data class NotificationContent(
    val title: String,
    val body: String,
    val message: AnnotatedString,
    val hidden: Boolean,
    val appName: String,
)

@Composable
private fun notificationContent(entry: PhoneNotificationEntry, onCopyCode: (String) -> Unit): NotificationContent {
    val context = LocalContext.current
    val appName by produceState(entry.appLabel.ifBlank { cachedAppLabel(entry.packageName) }, entry.packageName, entry.appLabel) {
        if (entry.appLabel.isBlank()) value = appLabel(context, entry.packageName)
    }
    val hidden = entry.text.trim().equals(HiddenNotificationText, ignoreCase = true)
    val body = if (hidden) stringResource(R.string.phone_notifications_content_hidden) else entry.text.trim()
    val code = remember(body, hidden) { if (hidden) null else detectOtp(body) }
    val codeStyle = TextLinkStyles(SpanStyle(color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.Bold))
    val message = buildAnnotatedString {
        if (code == null) append(body)
        else {
            append(body, 0, code.first)
            val value = body.substring(code)
            withLink(LinkAnnotation.Clickable("otp", codeStyle) { onCopyCode(otpDigits(value)) }) { append(value) }
            append(body, code.last + 1, body.length)
        }
    }
    return NotificationContent(entry.title.trim().ifBlank { appName }, body, message, hidden, appName)
}

private fun notificationTime(timestamp: Long): String {
    val format = if (DateUtils.isToday(timestamp)) {
        DateFormat.getTimeInstance(DateFormat.SHORT)
    } else {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    }
    return format.format(Date(timestamp))
}

@Composable
internal fun PhoneNotificationRow(
    entry: PhoneNotificationEntry,
    modifier: Modifier,
    onCopyCode: (String) -> Unit,
    onOpen: () -> Unit,
) {
    val (title, body, message) = notificationContent(entry, onCopyCode)
    val time = notificationTime(entry.timestamp)
    val keyboard = LocalSoftwareKeyboardController.current
    val open = { keyboard?.hide(); onOpen() }
    GroupedCard(modifier, onClick = open, onLongPress = open) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().animateContentSize(ExpansionHeightSpring),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(title, modifier = Modifier.padding(end = 12.dp),
                    style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Medium)
                WithoutTextMotion {
                    Text(time, style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            PreferenceValueExpansion(message.takeIf { body.isNotEmpty() && body != title }) { displayed ->
                Text(displayed, modifier = Modifier.padding(top = 5.dp).animateContentSize(ExpansionHeightSpring),
                    style = MiuixTheme.textStyles.body2.copy(lineHeight = 22.sp),
                    color = MiuixTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun NotificationSheetInfo(
    entry: PhoneNotificationEntry,
    content: NotificationContent,
    sourceName: String?,
    offline: Boolean,
) {
    val device = sourceName?.takeIf { it.isNotBlank() }
    val app = content.appName.takeUnless { it.equals(content.title, ignoreCase = true) }
    val source = if (app != null && device != null) {
        stringResource(R.string.phone_inbox_source, app, device)
    } else app ?: device
    val secondary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val caption = MiuixTheme.textStyles.footnote1
    SelectionContainer {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                DisableSelection {
                    AppIcon(entry.packageName, content.appName, Modifier.clearAndSetSemantics {})
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(content.title, style = MiuixTheme.textStyles.main, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 10.dp).semantics { heading() })
                        DisableSelection {
                            Text(notificationTime(entry.timestamp), style = caption, color = secondary,
                                modifier = Modifier.align(Alignment.CenterVertically))
                        }
                    }
                    PreferenceExpansion(visible = source != null || offline, blur = true) {
                        DisableSelection {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (source != null) Text(source, style = caption, color = secondary)
                                InlineMetadata(Unit.takeIf { offline }) {
                                    Text(stringResource(R.string.phone_inbox_offline), style = caption,
                                        color = secondary, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
            PreferenceValueExpansion(content.message.takeIf { content.body.isNotEmpty() && content.body != content.title }) {
                Text(it, modifier = Modifier.padding(top = 10.dp).animateContentSize(ExpansionHeightSpring),
                    style = MiuixTheme.textStyles.body1.copy(lineHeight = 23.sp))
            }
        }
    }
}

@Composable
internal fun PhoneNotificationActions(
    entry: PhoneNotificationEntry,
    onCopyCode: (String) -> Unit,
    onDismissFinished: () -> Unit,
    sourceName: String? = null,
    offline: Boolean = false,
    archived: Boolean = false,
    onArchive: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    available: Boolean = true,
) {
    val context = LocalContext.current
    val snackbar = LocalMiuixSnackbar.current
    val content = notificationContent(entry, onCopyCode)
    val copyLabel = stringResource(R.string.phone_notifications_copy_text)
    val copied = stringResource(R.string.phone_notifications_text_copied)
    val pane = stringResource(R.string.phone_inbox_message_actions)
    var showActions by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf(false) }
    // The confirmation can open and close while the sheet is still sliding away.
    var sheetFinished by remember { mutableStateOf(false) }
    var dialogMounted by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    Os4BottomSheet(
        show = showActions && available,
        modifier = Modifier.semantics { paneTitle = pane },
        onDismissRequest = { showActions = false },
        onDismissFinished = {
            sheetFinished = true
            if (!dialogMounted) onDismissFinished()
        },
        scrollOffset = { scroll.value.toFloat() },
    ) { padding ->
        Column(Modifier.verticalScroll(scroll).padding(padding).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NotificationSheetInfo(entry, content, sourceName, offline)
            GlassCard(Modifier.fillMaxWidth()) {
                if (!content.hidden && (content.body.isNotBlank() || entry.title.isNotBlank())) {
                    MessageAction(R.string.phone_inbox_copy, MiuixIcons.Symbol.Copy) {
                        if (showActions) {
                            showActions = false
                            context.copySensitive(copyLabel, content.body.ifBlank { entry.title.trim() })
                            snackbar(copied, SnackbarDuration.Short)
                        }
                    }
                }
                if (onArchive != null) {
                    MessageAction(
                        if (archived) R.string.phone_inbox_restore else R.string.phone_inbox_archive,
                        if (archived) MiuixIcons.Symbol.Undo else MiuixIcons.Symbol.Folder,
                    ) {
                        if (showActions) {
                            showActions = false
                            onArchive()
                        }
                    }
                }
                if (onDelete != null) {
                    MessageAction(R.string.phone_inbox_delete_copy, MiuixIcons.Symbol.Delete, destructive = true) {
                        if (showActions) {
                            showActions = false
                            dialogMounted = true
                            confirmDelete = true
                        }
                    }
                }
            }
        }
    }
    if (dialogMounted && onDelete != null) {
        OverlayDialog(
            show = confirmDelete,
            title = stringResource(R.string.phone_inbox_delete_title),
            summary = stringResource(R.string.phone_inbox_delete_summary),
            onDismissRequest = { confirmDelete = false },
            onDismissFinished = {
                dialogMounted = false
                if (sheetFinished) onDismissFinished()
            },
        ) {
            DialogActionRow(
                onCancel = { confirmDelete = false },
                confirmText = stringResource(R.string.common_delete),
                destructive = true,
                onConfirm = { if (confirmDelete) { confirmDelete = false; onDelete() } },
            )
        }
    }
}

@Composable
private fun MessageAction(label: Int, icon: VariableSymbol, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    BasicComponent(
        title = stringResource(label),
        titleColor = BasicComponentDefaults.titleColor(color = color),
        startAction = {
            Icon(rememberSymbolPainter(icon, defaultSize = 24.dp), contentDescription = null,
                modifier = Modifier.size(24.dp), tint = color)
        },
        onClick = onClick,
    )
}

internal object NotificationListenerAccessCache {
    @Volatile
    private var cached: Boolean? = null

    fun peek(): Boolean? = cached

    fun refresh(context: Context): Boolean {
        val appContext = context.applicationContext
        val granted = appContext.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(ComponentName(appContext, PhoneNotificationListener::class.java))
        cached = granted
        return granted
    }
}

@Composable
private fun rememberNotificationListenerGranted(): Boolean {
    val context = LocalContext.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    // Seed from the pre-warmed cache so initial composition never blocks the UI thread on Binder IPC,
    // and refresh off-main whenever the screen returns to STARTED/RESUMED.
    var granted by remember(context) {
        mutableStateOf(NotificationListenerAccessCache.peek() ?: NotificationListenerAccessCache.refresh(context))
    }
    LaunchedEffect(context, lifecycle) {
        if (lifecycle.isAtLeast(Lifecycle.State.STARTED)) {
            granted = withContext(Dispatchers.IO) { NotificationListenerAccessCache.refresh(context) }
        }
    }
    return granted
}

internal fun Context.copySensitive(label: String, value: String) {
    val clip = ClipData.newPlainText(label, value)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
