package app.hyperlpa.remote

import android.content.Context
import android.os.Build
import android.provider.Telephony
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepository
import app.hyperlpa.data.ReaderAffinity
import app.hyperlpa.data.history.NotificationHistoryStore
import app.hyperlpa.data.metadata.ProfileMetadata
import app.hyperlpa.data.metadata.ProfileMetadataStore
import app.hyperlpa.data.metadata.normalizeProfileTags
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.data.settings.AppSettingsStore
import app.hyperlpa.domain.model.DownloadStage
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.OperationFailure
import app.hyperlpa.domain.model.OperationOutcome
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.reminders.normalizeReminderInstant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class RemotePeerUi(val id: String, val name: String, val approved: Boolean, val incoming: Boolean, val online: Boolean,
    val groupOwner: Boolean = false, val notificationSource: Boolean = true)
data class RemoteDevicesUiState(
    val loaded: Boolean = false,
    val relay: String = "",
    val name: String = "",
    val enabled: Boolean = false,
    val connected: Boolean = false,
    val busy: Boolean = false,
    val peers: List<RemotePeerUi> = emptyList(),
    val invitation: String? = null,
    val invitationExpiresAt: Long = 0,
    val error: String? = null,
    val pendingOperations: Int = 0,
    val sharePhoneNotifications: Boolean = false,
    val notificationApps: Set<String> = emptySet(),
    val allowedNotificationApps: Set<String> = emptySet(),
    val notificationPeers: Set<String> = emptySet(),
    val remoteNotificationAlerts: Boolean = false,
)

data class PhoneNotificationView(
    val deviceId: String = "",
    val entries: List<PhoneNotificationEntry> = emptyList(),
    val available: Boolean = false,
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val refreshing: Boolean = false,
    val clearing: Boolean = false,
    val error: String? = null,
    val refreshError: String? = null,
)

internal class RemoteDevices(
    private val context: Context,
    private val repository: LpaRepository,
    settings: AppSettingsStore,
    metadata: ProfileMetadataStore,
    history: NotificationHistoryStore,
    hostFactory: ((RemoteDevices, CoroutineScope) -> DeviceHost)? = null,
    private val serviceControl: (Boolean) -> Unit = { enabled ->
        if (enabled) RemoteAccessService.start(context) else RemoteAccessService.stop(context)
    },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = DeviceStore(context)
    private val phoneNotifications = PhoneNotificationStore(context)
    private val phoneRequestJobs = mutableMapOf<String, Job>()
    private val phoneChangesPending = mutableSetOf<String>()
    private val notificationAlerts = PhoneNotificationAlerts(context)
    private val mutablePhoneInbox = MutableStateFlow<Map<String, PhoneInboxDevice>>(emptyMap())
    val phoneInbox = mutablePhoneInbox.asStateFlow()
    private val mutableInboxRefreshing = MutableStateFlow(false)
    val inboxRefreshing = mutableInboxRefreshing.asStateFlow()
    private val mutableInboxRefreshFailure = MutableStateFlow<PhoneInboxRefreshFailure?>(null)
    val inboxRefreshFailure = mutableInboxRefreshFailure.asStateFlow()
    private var inboxRefreshJob: Job? = null
    private val phoneRequestLock = Any()
    private val phoneRequests = PhoneNotificationRequests()
    private val mutablePhoneView = phoneRequests.state
    val phoneView = mutablePhoneView.asStateFlow()
    val phoneNotificationViews = phoneRequests.views.asStateFlow()
    private val mutableLocalNotifications = MutableStateFlow<List<PhoneNotificationEntry>>(emptyList())
    val localNotifications = mutableLocalNotifications.asStateFlow()
    private val configLock = Any()
    private val actionMutex = Mutex()
    @Volatile private var config = StoredDevices()
    @Volatile private var initialized = false
    @Volatile private var connected = false
    @Volatile private var running = false
    private val connectedFlow = MutableStateFlow(false)
    private val livePeerVersion = MutableStateFlow(0L)
    private val pendingVersion = MutableStateFlow(0L)
    private val artworkCacheLock = Any()
    private var artworkCacheCount = -1
    private var artworkKeysInitialized = false
    private val knownArtworkKeys = linkedSetOf<String>()
    private val ready = CompletableDeferred<Unit>()
    private val mutableUi = MutableStateFlow(RemoteDevicesUiState())
    val ui = mutableUi.asStateFlow()
    private val mutableReaders = MutableStateFlow<List<ReaderInfo>>(emptyList())
    val readers = mutableReaders.asStateFlow()
    private val mutableView = MutableStateFlow<DeviceSnapshot?>(null)
    val view = mutableView.asStateFlow()
    private val mutableRemoteSaving = MutableStateFlow(false)
    val remoteSaving = mutableRemoteSaving.asStateFlow()
    val isSelected: Boolean get() = mutableView.value != null
    val hasActiveOperation: Boolean get() = activeRequest.value != null
    val needsRefresh: Boolean get() {
        val selected = mutableView.value?.lpa?.selectedReader ?: return true
        return "${selected.deviceId}/${selected.sourceReaderId}" in config.refreshRequired ||
            config.pending.any { it.peer == selected.deviceId }
    }
    private val livePeers = ConcurrentHashMap<String, Long>()
    private val readerAvailability = ConcurrentHashMap<String, Boolean>()
    private val requestResults = ConcurrentHashMap<String, CompletableDeferred<DeviceMessage>>()
    private val requestPeers = ConcurrentHashMap<String, String>()
    private val requestRevisions = ConcurrentHashMap<String, Long>()
    private val requestSelections = ConcurrentHashMap<String, Long>()
    private val inFlightReads = ConcurrentHashMap<String, PendingDeviceRequest>()
    private val selectionRevision = AtomicLong()
    private val selectionLock = Any()
    private var cardCommandActive = false
    private val seenMessages = LinkedHashMap<String, Long>()
    private val envelopeMutex = Mutex()
    private val packets = DevicePackets()
    private val requestMutex = Mutex()
    private val peerSendMutexes = ConcurrentHashMap<String, Mutex>()
    private val catalogRequests = ConcurrentHashMap<String, String>()
    private val activeRequest = MutableStateFlow<String?>(null)
    // Last confirmed card per reader, so reselecting one shows its profiles while it refreshes.
    private val readerSnapshots = object : LinkedHashMap<String, DeviceSnapshot>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DeviceSnapshot>) = size > 8
    }
    @Volatile private var verification: Job? = null
    private val connection: RelayConnection = RelayConnection(scope, ::onConnection,
        { envelope, ephemeral -> scope.launch { receive(envelope, ephemeral) } },
        { _, _ -> mutableUi.value = mutableUi.value.copy(error = context.getString(R.string.remote_delivery_failed)) })
    private val lan: LanPeerTransport = LanPeerTransport(context, scope) { envelope ->
        scope.launch { receive(envelope, ephemeral = true) }
    }
    private val agent: DeviceHost = hostFactory?.invoke(this, scope) ?: DeviceAgent(context, repository, settings, metadata, history, this, scope)

    init {
        scope.launch {
            try {
                config = store.read().let { stored -> stored.copy(name = stored.name.ifBlank { Build.MODEL.take(80) }) }
                initialized = true
                update { it.copy(phoneInbox = boundedPhoneInbox(it.phoneInbox.filterKeys { id ->
                    it.peers.any { peer -> peer.id == id && peer.canHostPhoneNotifications() }
                }, System.currentTimeMillis())) }
                config.phoneInbox.forEach { (id, history) -> phoneRequests.seed(id, history) }
                if (config.remoteNotificationAlerts) notificationAlerts.reconcile(config.phoneInbox) else notificationAlerts.clear()
                runCatching { phoneNotifications.messages() }
                    .onSuccess { mutableLocalNotifications.value = it }
                publishUi()
                // In-flight operations from an earlier process are never executed again.
                update { saved -> saved.copy(operations = saved.operations.map { record ->
                    if (record.result != null) record else record.copy(result = DeviceMessage(
                        kind = "result", requestId = record.id, done = true,
                        outcome = unknownOutcome(),
                    ))
                }) }
                includeDefaultMessagesApp()
                ready.complete(Unit)
            } catch (_: Exception) {
                initialized = false
                mutableUi.value = RemoteDevicesUiState(loaded = true, error = context.getString(R.string.remote_storage_unavailable))
                ready.complete(Unit)
            }
        }
        scope.launch {
            ready.await()
            while (isActive) {
                if (connected) {
                    val endpoints = lan.advertisedEndpoints()
                    config.peers.filter { it.approved }.forEach { peer ->
                        send(peer, DeviceMessage("hello", name = config.name, lanEndpoints = endpoints))
                    }
                    config.pending.forEach { pending ->
                        peer(pending.peer)?.let { send(it, DeviceMessage("status", requestId = pending.id)) }
                    }
                }
                publishUi()
                updateAvailability()
                delay(20_000)
            }
        }
    }

    private fun update(transform: (StoredDevices) -> StoredDevices) = synchronized(configLock) {
        check(initialized) { context.getString(R.string.remote_storage_unavailable) }
        val next = transform(config)
        if (next == config) return@synchronized
        val pendingChanged = next.pending != config.pending
        store.write(next)
        config = next
        if (pendingChanged) pendingVersion.value += 1L
        publishUi()
    }

    /**
     * Updates in-memory state immediately and persists to disk asynchronously so completed
     * requests do not block UI unlock on flash fsync. Used only where crash-replay is safe.
     */
    private fun updateInMemoryThenPersist(transform: (StoredDevices) -> StoredDevices) {
        val changed = synchronized(configLock) {
            if (!initialized) return
            val next = transform(config)
            if (next == config) false else {
                val pendingChanged = next.pending != config.pending
                config = next
                if (pendingChanged) pendingVersion.value += 1L
                publishUi()
                true
            }
        }
        if (changed) {
            scope.launch {
                synchronized(configLock) {
                    if (initialized) runCatching { store.write(config) }
                }
            }
        }
    }

    private fun publishUi() {
        val now = System.currentTimeMillis()
        val saved = config
        mutableUi.update { it.copy(loaded = true, relay = saved.relay, name = saved.name,
            enabled = saved.enabled, connected = connected,
            peers = saved.peers.map { RemotePeerUi(it.id, it.name, it.approved, it.incoming,
                connected && now - (livePeers[it.id] ?: 0) < 60_000, it.groupOwner,
                notificationSource = it.canHostPhoneNotifications()) },
            invitation = saved.invitation?.takeIf { it.expires > now }?.let(DeviceCrypto::invitationCode),
            invitationExpiresAt = saved.invitation?.expires ?: 0,
            pendingOperations = saved.pending.size, sharePhoneNotifications = saved.sharePhoneNotifications,
            notificationApps = saved.notificationApps, allowedNotificationApps = saved.allowedNotificationApps,
            notificationPeers = saved.notificationPeers, remoteNotificationAlerts = saved.remoteNotificationAlerts) }
        mutablePhoneInbox.value = saved.phoneInbox
    }

    private fun action(onComplete: ((Boolean) -> Unit)? = null, block: suspend () -> Unit) {
        scope.launch {
            ready.await()
            actionMutex.withLock {
                mutableUi.update { it.copy(busy = true, error = null) }
                var success = false
                try { ensure(initialized, R.string.remote_storage_unavailable); block(); success = true }
                catch (error: CancellationException) { throw error }
                catch (error: Exception) {
                    // Other exception messages are English diagnostics, not text for the user.
                    val message = (error as? RemoteActionException)?.message ?: context.getString(R.string.remote_action_failed)
                    mutableUi.update { it.copy(error = message) }
                }
                finally {
                    mutableUi.update { it.copy(busy = false) }
                    if (onComplete != null) withContext(Dispatchers.Main) { onComplete(success) }
                }
            }
        }
    }

    private class RemoteActionException(message: String) : Exception(message)

    private fun ensure(condition: Boolean, message: Int) {
        if (!condition) throw RemoteActionException(context.getString(message))
    }

    /** Runs a relay request, reporting a failure the user can act on. */
    private inline fun <T> relayRequest(rejected: Int, request: () -> T): T = try {
        request()
    } catch (error: CancellationException) {
        throw error
    } catch (_: IOException) {
        throw RemoteActionException(context.getString(R.string.remote_relay_unreachable))
    } catch (_: Exception) {
        throw RemoteActionException(context.getString(rejected))
    }

    fun clearError() { mutableUi.update { it.copy(error = null) } }

    fun configure(address: String, enrollmentKey: String, name: String, onComplete: (Boolean) -> Unit = {}) = action(onComplete) {
        ensure(!running && config.peers.isEmpty(), R.string.remote_disconnect_first)
        require(name.trim().length in 1..80)
        val relay = runCatching { relayAddress(address) }
            .getOrElse { throw RemoteActionException(context.getString(R.string.remote_relay_address_invalid)) }
        val next = config.copy(relay = relay, name = name.trim())
        relayRequest(R.string.remote_relay_rejected) { connection.register(next, enrollmentKey.trim()) }
        update { next }
    }

    /** Tests the candidate's public protocol endpoint without changing registration. */
    fun testRelay(address: String, onComplete: (Boolean) -> Unit) = action(onComplete) {
        val relay = runCatching { relayAddress(address) }
            .getOrElse { throw RemoteActionException(context.getString(R.string.remote_relay_address_invalid)) }
        relayRequest(R.string.remote_relay_test_failed) { connection.test(relay) }
    }

    fun setRelay(address: String, enrollmentKey: String, onComplete: (Boolean) -> Unit) = action(onComplete) {
        ensure(!agent.busy && config.pending.isEmpty(), R.string.remote_operation_running)
        val relay = runCatching { relayAddress(address) }
            .getOrElse { throw RemoteActionException(context.getString(R.string.remote_relay_address_invalid)) }
        if (relay == config.relay) return@action
        ensure(enrollmentKey.isNotBlank(), R.string.remote_enrollment_key_required)
        val next = config.copy(relay = relay, invitation = null)
        relayRequest(R.string.remote_relay_rejected) { connection.register(next, enrollmentKey.trim()) }
        update { next }
        if (running) connection.start(next)
    }

    fun setName(name: String) = action {
        require(name.trim().length in 1..80)
        update { it.copy(name = name.trim()) }
        discover()
    }

    suspend fun shouldResume(): Boolean { ready.await(); return initialized && config.enabled && config.relay.isNotBlank() }

    fun setEnabled(enabled: Boolean) = action {
        ensure(config.relay.isNotBlank(), R.string.remote_configure_first)
        update { it.copy(enabled = enabled) }
        withContext(Dispatchers.Main) { serviceControl(enabled) }
    }

    private fun includeDefaultMessagesApp() {
        val messages = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
            ?.takeIf { it.length in 1..255 && it != context.packageName } ?: return
        // Once listed, the user's choice for the app wins over this default.
        if (messages in config.notificationApps) return
        update { it.copy(notificationApps = it.notificationApps + messages,
            allowedNotificationApps = it.allowedNotificationApps + messages) }
    }

    fun setPhoneNotificationSharing(enabled: Boolean) = action {
        update { it.copy(sharePhoneNotifications = enabled) }
        if (enabled) { includeDefaultMessagesApp(); publishPhoneNotifications() }
        else if (connected) config.peers.filter { it.approved && it.id in config.notificationPeers }.forEach {
            send(it, DeviceMessage("phone_notifications"))
        }
    }

    fun setNotificationApp(packageName: String, enabled: Boolean) = action {
        check(packageName in config.notificationApps)
        update { it.copy(allowedNotificationApps = if (enabled) it.allowedNotificationApps + packageName
            else it.allowedNotificationApps - packageName) }
        // Sharing preferences do not change the user's retained local history.
        publishPhoneNotifications()
    }

    fun setNotificationPeer(id: String, enabled: Boolean) = action {
        check(peer(id)?.approved == true)
        update { it.copy(notificationPeers = if (enabled) it.notificationPeers + id else it.notificationPeers - id) }
        send(requireNotNull(peer(id)), if (enabled && config.sharePhoneNotifications)
            DeviceMessage("phone_notifications_changed") else DeviceMessage("phone_notifications"))
        if (id == config.groupOwnerId) config.peers.filter { it.managedBy == id }.forEach {
            send(it, if (TrustedGroup.canViewNotifications(config, it))
                DeviceMessage("phone_notifications_changed") else DeviceMessage("phone_notifications"))
        }
    }

    fun recordPhoneNotification(packageName: String, notificationKey: String, title: String, text: String, timestamp: Long, appLabel: String = "") {
        scope.launch {
            ready.await()
            if (!initialized || !config.sharePhoneNotifications || packageName == context.packageName ||
                packageName.length !in 1..255 || notificationKey.length !in 1..512) return@launch
            if (packageName !in config.notificationApps) synchronized(configLock) {
                if (packageName !in config.notificationApps) update {
                    it.copy(notificationApps = (it.notificationApps + packageName).take(200).toSet())
                }
            }
            val recorded = synchronized(configLock) {
                if (!config.sharePhoneNotifications || packageName !in config.allowedNotificationApps ||
                    (title.isBlank() && text.isBlank())) false
                else runCatching {
                    phoneNotifications.record(packageName, notificationKey, title, text, timestamp, appLabel)
                }.isSuccess
            }
            if (recorded) publishPhoneNotifications()
        }
    }

    fun refreshPhoneNotifications(id: String, userInitiated: Boolean = false, retry: Boolean = false) {
        synchronized(phoneRequestLock) {
            phoneRequests.select(id)
            requestPhoneNotifications(id, userInitiated = userInitiated, retry = retry)
        }
    }

    private fun canReceiveNotifications(device: PairedDevice): Boolean =
        device.canHostPhoneNotifications()

    private fun requestPhoneNotifications(id: String, clear: Boolean = false, userInitiated: Boolean = false,
        changed: Boolean = false, retry: Boolean = false): Unit = synchronized(phoneRequestLock) {
        val device = peer(id)?.takeIf(::canReceiveNotifications) ?: return@synchronized
        phoneRequests.seed(id, config.phoneInbox[id] ?: PhoneInboxDevice())
        if (!connected && !clear && !userInitiated && !retry) return@synchronized
        val requestId = phoneRequests.begin(id, clear, userInitiated, select = false)
        if (requestId == null) {
            if (changed) phoneChangesPending += id
            return@synchronized
        }
        phoneRequestJobs.remove(id)?.cancel()
        phoneRequestJobs[id] = scope.launch {
            val accepted = connected && send(device, DeviceMessage(
                if (clear) "phone_notifications_clear" else "phone_notifications_request", requestId = requestId,
            ))
            if (accepted) delay(12_000)
            synchronized(phoneRequestLock) {
                phoneRequests.fail(requestId, context.getString(
                    if (accepted) R.string.phone_notifications_timeout else R.string.remote_delivery_failed))
                phoneRequestJobs.remove(id)
                if (phoneChangesPending.remove(id) && connected) requestPhoneNotifications(id)
            }
        }
    }

    fun refreshPhoneInbox(deviceId: String? = null): Job = synchronized(phoneRequestLock) {
        inboxRefreshJob?.takeIf { it.isActive }?.let { return@synchronized it }
        mutableInboxRefreshing.value = true
        scope.launch {
            try {
                ready.await()
                val sources = config.peers.filter(::canReceiveNotifications).filter { deviceId == null || it.id == deviceId }
                if (sources.isEmpty()) {
                    mutableInboxRefreshFailure.value = null
                    return@launch
                }
                refresh(targetPeerIds = sources.mapTo(hashSetOf()) { it.id }, discoverCatalogs = false)
                if (!connected) {
                    mutableInboxRefreshFailure.value = PhoneInboxRefreshFailure(deviceId,
                        context.getString(R.string.remote_disconnected))
                    return@launch
                }
                val online = sources.filter { System.currentTimeMillis() - (livePeers[it.id] ?: 0) < 60_000 }
                if (online.isEmpty()) {
                    mutableInboxRefreshFailure.value = PhoneInboxRefreshFailure(deviceId,
                        context.getString(R.string.phone_inbox_no_devices_online))
                    return@launch
                }
                online.forEach { requestPhoneNotifications(it.id, userInitiated = true) }
                val jobs = synchronized(phoneRequestLock) { online.mapNotNull { phoneRequestJobs[it.id] } }
                jobs.forEach { it.join() }
            } finally { mutableInboxRefreshing.value = false }
        }.also { inboxRefreshJob = it }
    }

    fun closePhoneNotifications(deviceId: String) = synchronized(phoneRequestLock) {
        // Leaving a detail page does not stop inbox delivery or another phone's request.
        phoneRequests.close(deviceId)
    }

    fun acknowledgePhoneInboxArrivals() {
        val receipts = config.phoneInbox.mapValues { (_, history) -> history.seenVersions }
        action {
            update { saved -> saved.copy(phoneInbox = saved.phoneInbox.mapValues { (id, history) ->
                history.acknowledgeArrivals(receipts[id].orEmpty())
            }) }
            notificationAlerts.reconcile(config.phoneInbox)
        }
    }

    fun archivePhoneInboxEntry(deviceId: String, entry: PhoneNotificationEntry, archived: Boolean) = action {
        update { saved -> saved.copy(phoneInbox = saved.phoneInbox.mapValues { (id, history) ->
            if (id != deviceId) history else if (archived) history.archive(entry) else history.restore(entry)
        }) }
        notificationAlerts.reconcile(config.phoneInbox)
    }

    fun deletePhoneInboxEntry(deviceId: String, entry: PhoneNotificationEntry) = action {
        update { saved -> saved.copy(phoneInbox = saved.phoneInbox.mapValues { (id, history) ->
            if (id == deviceId) history.delete(entry) else history
        }) }
        notificationAlerts.reconcile(config.phoneInbox)
    }

    fun setRemoteNotificationAlerts(enabled: Boolean) = action {
        update { it.copy(remoteNotificationAlerts = enabled) }
        if (!enabled) notificationAlerts.clear()
    }

    private fun acceptPhoneInbox(device: PairedDevice, entries: List<PhoneNotificationEntry>, available: Boolean) {
        mutableInboxRefreshFailure.update { failure -> if (failure == null || failure.deviceId == null || failure.deviceId == device.id) null else failure }
        var arrivals = emptyList<PhoneNotificationEntry>()
        update { saved ->
            if (saved.peers.none { it.id == device.id && canReceiveNotifications(it) }) return@update saved
            val previous = saved.phoneInbox[device.id] ?: PhoneInboxDevice()
            val next = previous.snapshot(entries, available, System.currentTimeMillis())
            if (next == previous) return@update saved
            arrivals = previous.arrivals(next)
            saved.copy(phoneInbox = boundedPhoneInbox(saved.phoneInbox + (device.id to next), System.currentTimeMillis()))
        }
        synchronized(configLock) {
            val current = config.phoneInbox[device.id]
            val newArrivals = arrivals.filter { current?.isNew(it) == true }
            if (config.remoteNotificationAlerts && newArrivals.isNotEmpty()) {
                notificationAlerts.show(device.id, device.name, newArrivals)
            }
            notificationAlerts.reconcile(config.phoneInbox)
        }
    }

    fun reloadLocalPhoneNotifications(): Job = scope.launch {
        ready.await()
        publishPhoneNotifications()
    }

    fun clearPhoneNotifications(deviceId: String = "local") {
        if (deviceId == "local" || deviceId == config.id) {
            action { phoneNotifications.clear(); publishPhoneNotifications() }
        } else requestPhoneNotifications(deviceId, clear = true, userInitiated = false)
    }

    suspend fun refresh(
        targetPeerIds: Set<String>? = null,
        discoverCatalogs: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        ready.await()
        if (!initialized || !config.enabled || config.relay.isBlank()) return@withContext
        val reconnecting = actionMutex.withLock {
            (running && !connected).also { if (it) connection.start(config) }
        }
        if (reconnecting) withTimeoutOrNull(5_000) { connectedFlow.first { it } }
        if (!connected) { publishUi(); return@withContext }
        val started = System.currentTimeMillis()
        val approved = config.peers.filter { it.approved && (targetPeerIds == null || it.id in targetPeerIds) }
        val endpoints = lan.advertisedEndpoints()
        approved.forEach { send(it, DeviceMessage("hello", name = config.name, lanEndpoints = endpoints)) }
        if (discoverCatalogs) discover()
        val waitTargets = if (targetPeerIds != null) approved else approved.filter(::canReceiveNotifications)
        if (waitTargets.isNotEmpty()) {
            withTimeoutOrNull(3_000) {
                livePeerVersion.first { waitTargets.all { (livePeers[it.id] ?: 0) >= started } }
            }
        }
        publishUi()
        updateAvailability()
    }

    private fun publishPhoneNotifications() {
        val entries = runCatching { phoneNotifications.messages() }.getOrElse {
            mutableUi.update { state -> state.copy(error = context.getString(R.string.remote_storage_unavailable)) }
            return
        }
        mutableLocalNotifications.value = entries
        if (connected && config.sharePhoneNotifications) config.peers.filter { it.approved && it.id in config.notificationPeers }
            .forEach { send(it, DeviceMessage("phone_notifications_changed")) }
    }

    fun startRuntime() = action {
        if (!config.enabled || config.relay.isBlank() || running) return@action
        running = true
        lan.start()
        connection.start(config)
    }

    fun stopRuntime() {
        running = false
        lan.stop()
        connection.stop()
        agent.cancelPendingConfirmation()
    }

    fun createInvitation(onComplete: (Boolean) -> Unit = {}) = action(onComplete) {
        // Queued taps must never invalidate a code that is already being shared.
        if ((config.invitation?.expires ?: 0) > System.currentTimeMillis()) return@action
        ensure(connected, R.string.remote_connect_first)
        ensure(config.peers.size < 32, R.string.remote_already_paired)
        val invitation = PairInvitation(relay = config.relay, device = config.id, name = config.name,
            pair = newDeviceId(), secret = DeviceCrypto.secret(), expires = System.currentTimeMillis() + 600_000)
        update { it.copy(invitation = invitation) }
    }

    fun pair(code: String, onComplete: (Boolean) -> Unit = {}) = action(onComplete) {
        ensure(connected, R.string.remote_connect_first)
        val invite = runCatching { DeviceCrypto.parseInvitation(code.trim()) }
            .getOrElse { throw RemoteActionException(context.getString(R.string.remote_pair_code_invalid)) }
        ensure(invite.relay == config.relay && invite.device != config.id, R.string.remote_pair_wrong_relay)
        ensure(config.peers.size < 32 && config.peers.none { it.id == invite.device }, R.string.remote_already_paired)
        val device = PairedDevice(invite.device, invite.name, invite.pair, invite.secret)
        update { it.copy(peers = it.peers + device) }
        send(device, DeviceMessage("pair", name = config.name))
    }

    fun approve(id: String) = action {
        val device = peer(id) ?: return@action
        check(device.incoming && !device.approved)
        check(!device.groupOwner || config.groupOwnerId.isEmpty() || config.groupOwnerId == id)
        update { it.copy(peers = it.peers.map { p -> if (p.id == id) p.copy(approved = true) else p },
            groupOwnerId = if (device.groupOwner) id else it.groupOwnerId) }
        send(device, DeviceMessage("paired", name = config.name, groupVersion = 1))
        discover()
    }

    fun forget(id: String, onComplete: (Boolean) -> Unit = {}) = action(onComplete) {
        val device = peer(id) ?: return@action
        send(device, DeviceMessage("unpair"))
        removePeer(id)
    }

    private fun removePeer(id: String) {
        val ids = linkedSetOf(id)
        if (config.groupOwnerId == id) {
            config.peers.filter { it.managedBy == id }.mapTo(ids) { it.id }
        }
        val clearOwner = config.groupOwnerId in ids
        var pendingForRemoved = emptyList<PendingDeviceRequest>()
        update { saved ->
            pendingForRemoved = saved.pending.filter { it.peer in ids }
            saved.copy(
                groupOwnerId = if (clearOwner) "" else saved.groupOwnerId,
                groupRevision = if (clearOwner) 0 else saved.groupRevision,
                peers = saved.peers.filterNot { p -> p.id in ids },
                pending = saved.pending.filterNot { p -> p.peer in ids },
                refreshRequired = saved.refreshRequired.filterNot { key -> ids.any { removed -> key.startsWith("$removed/") } }.toSet(),
                notificationPeers = saved.notificationPeers - ids,
                phoneInbox = saved.phoneInbox - ids,
            )
        }
        cleanupRemovedPeersState(ids, pendingForRemoved)
    }

    private fun cleanupRemovedPeersState(ids: Set<String>, pendingForRemoved: List<PendingDeviceRequest>) {
        if (ids.any(agent::isBusyWith)) agent.cancelPendingConfirmation()
        pendingForRemoved.forEach { pending ->
            requestResults[pending.id]?.complete(DeviceMessage("result", requestId = pending.id,
                done = true, outcome = unknownOutcome()))
        }
        synchronized(phoneRequestLock) {
            ids.forEach { id ->
                phoneRequests.remove(id)
                phoneRequestJobs.remove(id)?.cancel()
                phoneChangesPending.remove(id)
            }
        }
        notificationAlerts.reconcile(config.phoneInbox)
        ids.forEach { id ->
            livePeers.remove(id)
            lan.removePeer(id)
            peerSendMutexes.remove(id)
        }
        synchronized(readerSnapshots) {
            readerSnapshots.keys.removeAll { key -> ids.any { id -> key.startsWith("device:$id:") } }
        }
        mutableReaders.value = mutableReaders.value.filterNot { it.deviceId in ids }
        if (mutableView.value?.lpa?.selectedReader?.deviceId in ids) mutableView.value = null
    }

    fun unregister() = action {
        ensure(!agent.busy && config.pending.isEmpty(), R.string.remote_operation_running)
        if (config.relay.isNotBlank()) relayRequest(R.string.remote_action_failed) { connection.unregister(config) }
        stopRuntime()
        withContext(Dispatchers.Main) { serviceControl(false) }
        update { StoredDevices(name = config.name) }
        phoneNotifications.clear()
        mutableLocalNotifications.value = emptyList()
        synchronized(phoneRequestLock) {
            phoneRequestJobs.values.forEach { it.cancel() }
            phoneRequestJobs.clear()
            phoneChangesPending.clear()
            phoneRequests.views.value.keys.toList().forEach(phoneRequests::remove)
        }
        notificationAlerts.clear()
        mutableReaders.value = emptyList()
        synchronized(readerSnapshots) { readerSnapshots.clear() }
        mutableView.value = null
    }

    private fun peer(id: String): PairedDevice? = config.peers.firstOrNull { it.id == id }
    private fun onConnection(value: Boolean) {
        connected = value
        connectedFlow.value = value
        if (!value) synchronized(phoneRequestLock) {
            phoneRequestJobs.values.forEach { it.cancel() }
            phoneRequestJobs.clear()
            phoneChangesPending.clear()
            phoneRequests.disconnected(context.getString(R.string.remote_delivery_failed))
        }
        publishUi()
        updateAvailability()
        if (value) scope.launch {
            val endpoints = lan.advertisedEndpoints()
            config.peers.forEach { device ->
                send(device, DeviceMessage(
                    if (device.approved) "hello" else if (device.incoming) "pair_pending" else "pair",
                    name = config.name,
                    lanEndpoints = if (device.approved) endpoints else emptyList(),
                ))
            }
            // A result lost with the old connection is recovered now, not at the next periodic check.
            config.pending.forEach { pending ->
                peer(pending.peer)?.let { send(it, DeviceMessage("status", requestId = pending.id)) }
            }
            discover()
        }
    }

    private fun updateAvailability() {
        val now = System.currentTimeMillis()
        mutableReaders.value = mutableReaders.value.map { it.copy(available = readerAvailability[it.id] == true &&
            connected && now - (livePeers[it.deviceId.orEmpty()] ?: 0) < 60_000) }
        mutableView.update { selected -> selected?.copy(lpa = selected.lpa.copy(
            readers = mutableReaders.value,
            readerSnapshotPendingRefresh = selected.lpa.readerSnapshotPendingRefresh || !connected ||
                now - (livePeers[selected.lpa.selectedReader?.deviceId.orEmpty()] ?: 0) >= 60_000,
        )) }
    }

    internal fun send(device: PairedDevice, message: DeviceMessage): Boolean {
        if (!connected) return false
        val ephemeral = message.kind == "hello" ||
            message.kind == "hello_reply" ||
            message.kind == "status" ||
            message.kind == "phone_notifications_changed" ||
            (message.kind == "command" && message.command?.action == DeviceAction.READERS) ||
            (message.kind == "result" && !message.done)
        val allowLan = device.approved && message.kind != "hello" && message.kind != "hello_reply" && lan.canTryLan(device.id)
        return runCatching {
            val encoded = DevicePackets.encode(message)
            val envelopes = encoded.map { plaintext ->
                DeviceCrypto.encrypt(device.secret, config.id, device.id, device.pair, plaintext)
            }
            val totalBytes = encoded.sumOf { it.length }
            if (allowLan) {
                val peerLock = peerSendMutexes.computeIfAbsent(device.id) { Mutex() }
                scope.launch {
                    peerLock.withLock {
                        var usedLan = false
                        var usedRelay = false
                        for (envelope in envelopes) {
                            if (lan.send(device.id, envelope)) {
                                usedLan = true
                            } else {
                                usedRelay = true
                                connection.send(envelope, ephemeral = ephemeral)
                            }
                        }
                        if (android.util.Log.isLoggable(RemotePerfTag, android.util.Log.DEBUG)) {
                            val via = when {
                                usedLan && !usedRelay -> "lan"
                                usedLan && usedRelay -> "lan+relay"
                                ephemeral -> "signal"
                                else -> "relay"
                            }
                            android.util.Log.d(RemotePerfTag, "send kind=${message.kind} done=${message.done} via=$via parts=${envelopes.size} bytes=$totalBytes")
                        }
                    }
                }
                true
            } else {
                val allSent = envelopes.all { envelope -> connection.send(envelope, ephemeral = ephemeral) }
                if (android.util.Log.isLoggable(RemotePerfTag, android.util.Log.DEBUG)) {
                    android.util.Log.d(RemotePerfTag, "send kind=${message.kind} done=${message.done} via=${if (ephemeral) "signal" else "relay"} parts=${envelopes.size} bytes=$totalBytes")
                }
                allSent
            }
        }.getOrDefault(false)
    }

    private suspend fun receive(envelope: DeviceEnvelope, ephemeral: Boolean = false) = envelopeMutex.withLock {
        ready.await()
        try {
            if (!initialized || !config.enabled) return@withLock
            val now = System.currentTimeMillis()
            synchronized(seenMessages) {
                seenMessages.entries.removeAll { it.value <= now }
                if (envelope.id in seenMessages) {
                    if (!ephemeral) connection.acknowledge(envelope.id)
                    return@withLock
                }
            }
            val existing = peer(envelope.from)?.takeIf { it.pair == envelope.pair }
            val invitation = config.invitation?.takeIf { it.pair == envelope.pair && it.expires > now }
            val secret = existing?.secret ?: invitation?.secret ?: return@withLock
            val decoded = DeviceJson.decodeFromString(DeviceMessage.serializer(), DeviceCrypto.decrypt(secret, envelope, config.id))
            val message = if (decoded.kind == "part") {
                check(existing?.approved == true)
                packets.accept(existing.id, requireNotNull(decoded.part), envelope.expires) ?: run {
                    if (!ephemeral) connection.acknowledge(envelope.id)
                    return@withLock
                }
            } else decoded
            if (existing == null) {
                if (message.kind != "pair" || message.name.length !in 1..80 || config.peers.size >= 32) return@withLock
                if (message.groupOwner && config.groupOwnerId.isNotEmpty()) return@withLock
                val incoming = PairedDevice(envelope.from, message.name, envelope.pair, secret, incoming = true,
                    groupOwner = message.groupOwner)
                update { it.copy(invitation = null, peers = it.peers + incoming) }
                send(incoming, DeviceMessage("pair_pending", name = config.name))
            } else when (message.kind) {
                "pair" -> if (existing.incoming) send(existing, DeviceMessage(if (existing.approved) "paired" else "pair_pending", name = config.name, groupVersion = 1))
                "paired" -> if (!existing.incoming) {
                    update { it.copy(peers = it.peers.map { p -> if (p.id == existing.id) p.copy(approved = true) else p }) }
                    discover()
                }
                "unpair" -> removePeer(existing.id)
                else -> if (existing.approved) {
                    val wasOffline = now - (livePeers[existing.id] ?: 0L) >= 60_000
                    livePeers[existing.id] = now
                    livePeerVersion.value += 1L
                    when (message.kind) {
                        "hello" -> {
                            if (message.lanEndpoints.isNotEmpty()) lan.updatePeerEndpoints(existing.id, message.lanEndpoints)
                            if (message.name.length in 1..80 && message.name != existing.name) {
                                update { saved -> saved.copy(peers = saved.peers.map { if (it.id == existing.id) it.copy(name = message.name) else it }) }
                                mutableReaders.value = mutableReaders.value.map {
                                    if (it.deviceId == existing.id) {
                                        it.copy(name = it.name.removeSuffix(" on ${existing.name}") + " on " + message.name)
                                    } else it
                                }
                            }
                            send(existing, DeviceMessage("hello_reply", name = config.name, groupVersion = 1, lanEndpoints = lan.advertisedEndpoints()))
                            if (mutableReaders.value.none { it.deviceId == existing.id }) requestCatalog(existing)
                            if (canReceiveNotifications(existing) && (config.phoneInbox[existing.id]?.loaded != true || wasOffline))
                                requestPhoneNotifications(existing.id)
                        }
                        "hello_reply" -> {
                            if (message.lanEndpoints.isNotEmpty()) lan.updatePeerEndpoints(existing.id, message.lanEndpoints)
                            if (canReceiveNotifications(existing) && (config.phoneInbox[existing.id]?.loaded != true || wasOffline))
                                requestPhoneNotifications(existing.id)
                        }
                        "group_sync" -> {
                            val sync = requireNotNull(message.groupSync)
                            val previous = config.peers.filter { it.managedBy == existing.id }.mapTo(hashSetOf()) { it.id }
                            var removedIds = emptySet<String>()
                            var pendingForRemoved = emptyList<PendingDeviceRequest>()
                            update { saved ->
                                val applied = TrustedGroup.apply(saved, existing.id, sync)
                                val retainedIds = applied.peers.mapTo(hashSetOf()) { it.id }
                                removedIds = previous - retainedIds
                                pendingForRemoved = if (removedIds.isEmpty()) emptyList() else applied.pending.filter { it.peer in removedIds }
                                applied.copy(
                                    pending = if (removedIds.isEmpty()) applied.pending else applied.pending.filterNot { it.peer in removedIds },
                                    refreshRequired = if (removedIds.isEmpty()) applied.refreshRequired else applied.refreshRequired.filterNot { key -> removedIds.any { id -> key.startsWith("$id/") } }.toSet(),
                                    notificationPeers = if (removedIds.isEmpty()) applied.notificationPeers else applied.notificationPeers - removedIds,
                                    phoneInbox = applied.phoneInbox.filterKeys { id ->
                                        id !in removedIds && applied.peers.any { it.id == id && canReceiveNotifications(it) }
                                    },
                                )
                            }
                            if (removedIds.isNotEmpty()) cleanupRemovedPeersState(removedIds, pendingForRemoved)
                            synchronized(phoneRequestLock) {
                                config.peers.filterNot(::canReceiveNotifications).forEach {
                                    phoneRequests.remove(it.id)
                                    phoneRequestJobs.remove(it.id)?.cancel()
                                    phoneChangesPending.remove(it.id)
                                }
                            }
                            notificationAlerts.reconcile(config.phoneInbox)
                            send(existing, DeviceMessage("group_synced", revision = config.groupRevision, groupVersion = 1))
                            config.peers.filter { it.managedBy == existing.id }.forEach {
                                send(it, DeviceMessage("hello", name = config.name, groupVersion = 1))
                            }
                        }
                        "phone_notifications_request" -> send(existing, DeviceMessage("phone_notifications", requestId = message.requestId,
                            phoneNotifications = if (TrustedGroup.canViewNotifications(config, existing))
                                phoneNotifications.messages().filter { it.packageName in config.allowedNotificationApps }.map { it.copy(notificationKey = "") } else emptyList(),
                            phoneNotificationsAvailable = TrustedGroup.canViewNotifications(config, existing)))
                        "phone_notifications_changed" -> if (canReceiveNotifications(existing))
                            requestPhoneNotifications(existing.id, changed = true)
                        "phone_notifications" -> synchronized(phoneRequestLock) {
                            val entries = message.phoneNotifications.take(150).filter {
                                it.id.length == 36 && it.packageName.length in 1..255 &&
                                    it.title.length <= 256 && it.text.length <= 2048 && it.appLabel.length <= 80 &&
                                    (it.title.isNotBlank() || it.text.isNotBlank())
                            }
                            if (canReceiveNotifications(existing) && phoneRequests.complete(existing.id, message.requestId, entries,
                                message.phoneNotificationsAvailable, context.getString(R.string.phone_notifications_unavailable))) {
                                phoneRequestJobs.remove(existing.id)?.cancel()
                                acceptPhoneInbox(existing, entries, message.phoneNotificationsAvailable)
                                if (phoneChangesPending.remove(existing.id) && message.phoneNotificationsAvailable)
                                    requestPhoneNotifications(existing.id)
                            }
                        }
                        "phone_notifications_delete" -> if (TrustedGroup.canViewNotifications(config, existing) &&
                            message.notificationId.length == 36) {
                            phoneNotifications.delete(message.notificationId)
                            publishPhoneNotifications()
                        }
                        "phone_notifications_clear" -> {
                            val allowed = TrustedGroup.canViewNotifications(config, existing)
                            if (allowed) {
                                phoneNotifications.clear()
                                publishPhoneNotifications()
                            }
                            // The reply is emitted only after durable storage commits. Peers with an
                            // older protocol time out safely instead of displaying an invented success.
                            send(existing, DeviceMessage("phone_notifications", requestId = message.requestId,
                                phoneNotifications = if (allowed) phoneNotifications.messages().filter { it.packageName in config.allowedNotificationApps }.map { it.copy(notificationKey = "") } else emptyList(),
                                phoneNotificationsAvailable = allowed))
                        }
                        "command" -> if (existing.managedBy.isEmpty() || existing.canManageProfiles)
                            agent.accept(existing, message, envelope.expires)
                        "status" -> if (existing.managedBy.isEmpty() || existing.canManageProfiles)
                            agent.status(existing, message.requestId)
                        "decision" -> if (!message.confirmed || existing.managedBy.isEmpty() || existing.canManageProfiles)
                            agent.decision(existing.id, message.requestId, message.confirmed)
                        "cancel" -> agent.decision(existing.id, message.requestId, false)
                        "result" -> receiveResult(existing, message)
                        "missing" -> {
                            val pending = config.pending.firstOrNull { it.peer == existing.id && it.id == message.requestId }
                            if (pending != null && now - pending.started > DeviceMessageLifetime + 30_000) {
                                receiveResult(existing, DeviceMessage("result", requestId = message.requestId, done = true,
                                    outcome = unknownOutcome()))
                            }
                        }
                    }
                }
            }
            synchronized(seenMessages) {
                if (seenMessages.size >= 4096) seenMessages.remove(seenMessages.keys.first())
                seenMessages[envelope.id] = envelope.expires
            }
            if (!ephemeral) connection.acknowledge(envelope.id)
            publishUi()
            updateAvailability()
        } catch (error: CancellationException) { throw error }
        catch (_: Exception) { /* Unauthenticated, expired, or malformed frames never reach the LPA. */ }
    }

    fun discover() { scope.launch { config.peers.filter { it.approved }.forEach { requestCatalog(it) } } }

    private fun requestCatalog(device: PairedDevice) {
        // Trusted-group owners and their provisioned controllers are browsers.
        // They cannot host readers; polling them creates unanswered durable commands.
        if (device.groupOwner || device.managedBy.isNotEmpty()) {
            return
        }
        if (!connected || catalogRequests.containsValue(device.id)) {
            return
        }
        val id = newDeviceId()
        catalogRequests[id] = device.id
        send(device, DeviceMessage("command", requestId = id, command = DeviceCommand(DeviceAction.READERS)))
        scope.launch { delay(30_000); catalogRequests.remove(id) }
    }

    private fun receiveResult(device: PairedDevice, message: DeviceMessage) {
        if (catalogRequests[message.requestId] == device.id) {
            if (message.done) {
                catalogRequests.remove(message.requestId)
                message.snapshot?.let { snapshot ->
                    val remote = snapshot.lpa.readers.filter { it.deviceId == null }.take(64).map { reader -> remoteReader(device, reader) }
                    remote.forEach { readerAvailability[it.id] = it.available }
                    mutableReaders.value = mutableReaders.value.filterNot { it.deviceId == device.id } + remote
                }
            }
            return
        }
        val pending = config.pending.firstOrNull { it.id == message.requestId && it.peer == device.id }
            ?: inFlightReads[message.requestId]?.takeIf { it.peer == device.id }
        if (requestPeers[message.requestId] != device.id && pending == null) return
        if (requestResults[message.requestId]?.isCompleted == true) return
        if ((requestRevisions[message.requestId] ?: -1) > message.revision && !message.done) return
        requestRevisions[message.requestId] = message.revision
        val awaited = requestResults.containsKey(message.requestId)
        val selectedRevision = selectionRevision.get()
        val target = mutableView.value?.lpa?.selectedReader
        val applies = target != null && target.deviceId == device.id &&
            (requestSelections[message.requestId]?.let { it == selectionRevision.get() } != false) &&
            (pending == null || pending.readerId == target.sourceReaderId)
        val snapshot = message.snapshot?.takeIf { snapshot ->
            applies && snapshot.lpa.selectedReaderId == target?.sourceReaderId &&
                (pending?.eid.isNullOrBlank() || snapshot.lpa.euiccInfo?.eid == pending?.eid)
        }?.let(::materialize)
        val stale = snapshot == null || message.outcome is OperationOutcome.Unverified
        if (applies) mutableView.update { current ->
            if (current == null || current.lpa.selectedReaderId != target?.id ||
                selectedRevision != selectionRevision.get()
            ) return@update current
            // This phone owns the displayed operation, failure and download result. The host's
            // copies describe its own session, and adopting them made the progress UI jump.
            val next = snapshot?.let { fresh -> fresh.copy(lpa = fresh.lpa.copy(
                readers = mutableReaders.value, selectedReaderId = target?.id, initialized = true,
                operation = current.lpa.operation.let { own ->
                    if (own is LpaOperation.Downloading && fresh.lpa.operation is LpaOperation.Downloading) fresh.lpa.operation else own
                },
                failure = current.lpa.failure,
                completedProfileDownload = current.lpa.completedProfileDownload,
                readerSnapshotPendingRefresh = current.lpa.readerSnapshotPendingRefresh,
            )) } ?: current
            if (!message.done) next else next.copy(lpa = next.lpa.copy(
                pendingProfileDownload = null,
                completedProfileDownload = message.downloadResult ?: next.lpa.completedProfileDownload,
                // An awaited request publishes this together with the end of its operation.
                readerSnapshotPendingRefresh = when {
                    stale -> true
                    awaited -> next.lpa.readerSnapshotPendingRefresh
                    else -> next.lpa.readerSnapshotPendingRefresh && next.lpa.operation !is LpaOperation.Idle
                },
            ))
        }
        if (message.done) {
            val wasRead = inFlightReads.remove(message.requestId) != null
            val key = pending?.let { "${it.peer}/${it.readerId}" }
            val unconfirmed = !wasRead && key != null && (message.outcome is OperationOutcome.Unverified ||
                message.outcome is OperationOutcome.Success && snapshot == null)
            if (unconfirmed) {
                update { saved -> saved.copy(
                    pending = saved.pending.filterNot { p -> p.id == message.requestId && p.peer == device.id },
                    refreshRequired = saved.refreshRequired + requireNotNull(key),
                ) }
            } else if (!wasRead) {
                updateInMemoryThenPersist { saved -> saved.copy(
                    pending = saved.pending.filterNot { p -> p.id == message.requestId && p.peer == device.id },
                ) }
            }
            requestResults[message.requestId]?.complete(if (snapshot == null) message.copy(snapshot = null) else message)
            if (unconfirmed) scheduleVerification()
        }
    }

    private fun materialize(snapshot: DeviceSnapshot): DeviceSnapshot {
        val previous = mutableView.value
        val restoredHistory = if (snapshot.historyIncluded) snapshot.history else previous?.history.orEmpty()
        val restoredProfiles = if (snapshot.profileIconsIncluded) {
            snapshot.lpa.profiles
        } else {
            val previousIcons = previous?.lpa?.profiles
                ?.mapNotNull { p -> p.iconBase64?.let { p.iccid to it } }
                ?.toMap()
                .orEmpty()
            snapshot.lpa.profiles.map { profile ->
                profile.copy(iconBase64 = profile.iconBase64 ?: previousIcons[profile.iccid])
            }
        }
        val restoredLpa = snapshot.lpa.copy(profiles = restoredProfiles)
        if (!snapshot.artworkIncluded) {
            return snapshot.copy(
                metadata = snapshot.metadata.mapValues { (id, value) ->
                    value.copy(iconUri = previous?.metadata?.get(id)?.iconUri)
                },
                providerIcons = previous?.providerIcons.orEmpty(),
                history = restoredHistory,
                lpa = restoredLpa,
                images = emptyMap(),
            )
        }
        val directory = artworkDirectory()
        val now = System.currentTimeMillis()
        var wroteNewFile = false
        val uris = linkedMapOf<String, String>()
        snapshot.images.forEach { (key, encoded) ->
            if (!ArtworkKeyRegex.matches(key) || encoded.length > 350_000) return@forEach
            val file = File(directory, key)
            val alreadyVerified = synchronized(artworkCacheLock) { key in knownArtworkKeys }
            if (alreadyVerified && file.isFile) {
                if (now - file.lastModified() > 60_000L) file.setLastModified(now)
                uris[key] = android.net.Uri.fromFile(file).toString()
            } else if (file.exists()) {
                if (DeviceCrypto.fingerprint(encoded) != key) return@forEach
                if (now - file.lastModified() > 60_000L) file.setLastModified(now)
                synchronized(artworkCacheLock) { knownArtworkKeys += key }
                uris[key] = android.net.Uri.fromFile(file).toString()
            } else {
                val bytes = DeviceCrypto.decode(encoded)
                if (DeviceCrypto.fingerprint(DeviceCrypto.encode(bytes)) != key) return@forEach
                file.writeBytes(bytes)
                wroteNewFile = true
                synchronized(artworkCacheLock) { knownArtworkKeys += key }
                uris[key] = android.net.Uri.fromFile(file).toString()
            }
        }
        fun resolveUri(key: String?): String? {
            if (key == null) return null
            uris[key]?.let { return it }
            if (!ArtworkKeyRegex.matches(key)) return null
            val file = File(directory, key)
            if (!file.isFile) return null
            synchronized(artworkCacheLock) { knownArtworkKeys += key }
            return android.net.Uri.fromFile(file).toString().also { uris[key] = it }
        }
        if (wroteNewFile) {
            pruneRemoteArtworkDirectory(directory)
        }
        // Never treat a remote file/content URI as a URI on this phone.
        return snapshot.copy(
            lpa = restoredLpa,
            metadata = snapshot.metadata.mapValues { (_, value) -> value.copy(iconUri = resolveUri(value.iconUri)) },
            providerIcons = snapshot.providerIcons.mapNotNull { (key, icon) -> resolveUri(icon)?.let { key to it } }.toMap(),
            history = restoredHistory,
            images = emptyMap(),
        )
    }

    private fun artworkDirectory(): File = File(context.noBackupFilesDir, "remote-artwork").apply { mkdirs() }

    private fun currentKnownArtworkKeys(): Set<String> = synchronized(artworkCacheLock) {
        if (!artworkKeysInitialized) {
            artworkKeysInitialized = true
            val names = artworkDirectory().list().orEmpty()
            names.filter { ArtworkKeyRegex.matches(it) }.take(256).forEach { knownArtworkKeys += it }
            artworkCacheCount = names.size
        }
        knownArtworkKeys.take(256).toSet()
    }

    private fun remoteReader(device: PairedDevice, reader: ReaderInfo) = reader.copy(
        id = "device:${device.id}:${reader.id}", name = "${reader.name} on ${device.name}",
        kind = ReaderKind.REMOTE, deviceId = device.id, sourceReaderId = reader.id,
    )

    suspend fun select(id: String): OperationOutcome {
        val revision = synchronized(selectionLock) {
            val operation = mutableView.value?.lpa?.operation
            if (cardCommandActive || requestMutex.isLocked &&
                operation !is LpaOperation.Idle && operation !is LpaOperation.Connecting
            ) return failure(R.string.remote_operation_running)
            val reader = mutableReaders.value.firstOrNull { it.id == id }
                ?: return failure(R.string.remote_reader_unavailable).also(::showRejection)
            rememberView(mutableView.value)
            val nextRevision = selectionRevision.incrementAndGet()
            val cached = synchronized(readerSnapshots) { readerSnapshots[id] }
            // Display the chosen phone/card before waiting for a previous read or network reply.
            mutableView.value = (cached ?: DeviceSnapshot()).let { shown -> shown.copy(lpa = shown.lpa.copy(
                readers = mutableReaders.value, selectedReaderId = id, initialized = true,
                operation = LpaOperation.Connecting(reader.name, reader.id), failure = null,
                pendingProfileDownload = null, completedProfileDownload = null,
                readerSnapshotPendingRefresh = cached != null,
            )) }
            nextRevision
        }
        return withContext(Dispatchers.IO) {
            requestMutex.withLock {
                if (revision != selectionRevision.get()) throw CancellationException("Reader selection replaced")
                executeLocked(DeviceCommand(DeviceAction.REFRESH))
            }
        }
    }

    /** A read can be superseded without disconnecting the relay or interrupting a mutation. */
    suspend fun deselectForReaderSelection(): Boolean {
        synchronized(selectionLock) { if (cardCommandActive) return false }
        return requestMutex.withLock {
            releaseSelection()
            true
        }
    }

    /** Releases the remote reader. [beforeRelease] runs first, while this reader is still shown. */
    fun deselect(beforeRelease: () -> Unit = {}): Boolean {
        if (!requestMutex.tryLock()) return false
        try {
            beforeRelease()
            releaseSelection()
            return true
        } finally { requestMutex.unlock() }
    }

    private fun releaseSelection() = synchronized(selectionLock) {
        rememberView(mutableView.value)
        selectionRevision.incrementAndGet()
        mutableView.value = null
    }

    private fun rememberView(view: DeviceSnapshot?) {
        val lpa = view?.lpa ?: return
        val id = lpa.selectedReaderId ?: return
        if (lpa.euiccInfo == null || lpa.readerSnapshotPendingRefresh || lpa.operation !is LpaOperation.Idle) return
        synchronized(readerSnapshots) { readerSnapshots[id] = view.copy(lpa = lpa.copy(failure = null, logs = emptyList())) }
    }

    fun affinity(): ReaderAffinity? = mutableView.value?.lpa?.let { state ->
        val id = state.selectedReaderId ?: return@let null
        val eid = state.euiccInfo?.eid ?: return@let null
        ReaderAffinity(id, eid)
    }

    suspend fun execute(command: DeviceCommand, expectedAffinity: ReaderAffinity? = affinity()): OperationOutcome =
        withContext(Dispatchers.IO) {
            requestMutex.withLock {
                val accepted = synchronized(selectionLock) {
                    if (expectedAffinity != affinity()) false else {
                        cardCommandActive = true
                        true
                    }
                }
                if (!accepted) {
                    return@withLock failure(R.string.remote_card_changed).also(::showRejection)
                }
                try { executeLocked(command) }
                finally { synchronized(selectionLock) { cardCommandActive = false } }
            }
        }

    /** Runs [command] on the selected reader, showing the same operation a local reader would. */
    private suspend fun executeLocked(command: DeviceCommand, reportFailure: Boolean = true): OperationOutcome {
        val revision = selectionRevision.get()
        val operation = operationFor(command)
        val isRemoteMetadata = command.action in RemoteMetadataActions
        val beforeOptimistic = mutableView.value?.takeIf { !it.lpa.readerSnapshotPendingRefresh }
        if (isRemoteMetadata) mutableRemoteSaving.value = true
        // Publish the operation (and optimistic metadata edits) before any journal write, so the UI reacts in the same frame.
        mutableView.update { current ->
            val updated = current?.let { applyOptimisticUpdate(it, command) } ?: current
            updated?.copy(lpa = updated.lpa.copy(
                operation = if (updated.lpa.operation is LpaOperation.Connecting) updated.lpa.operation else operation,
                failure = if (reportFailure) null else updated.lpa.failure,
                completedProfileDownload = updated.lpa.completedProfileDownload.takeIf { command.action != DeviceAction.DOWNLOAD },
            ))
        }
        val (outcome, response) = try { request(command) } catch (error: CancellationException) {
            mutableView.update { current ->
                if (revision != selectionRevision.get()) current
                else rollbackOptimisticIfNeeded(current, beforeOptimistic, command)?.let { rolledBack ->
                    rolledBack.copy(lpa = rolledBack.lpa.copy(operation = LpaOperation.Idle))
                }
            }
            throw error
        } finally {
            if (isRemoteMetadata) mutableRemoteSaving.value = false
        }
        if (revision != selectionRevision.get()) return outcome
        val confirmed = response?.snapshot != null && outcome !is OperationOutcome.Unverified
        mutableView.update { current ->
            if (revision != selectionRevision.get()) current else {
                val base = if (outcome !is OperationOutcome.Success) {
                    rollbackOptimisticIfNeeded(current, beforeOptimistic, command)
                } else {
                    current
                }
                base?.copy(lpa = base.lpa.copy(
                    operation = LpaOperation.Idle,
                    readerSnapshotPendingRefresh = when {
                        confirmed -> false
                        response != null -> true
                        else -> base.lpa.readerSnapshotPendingRefresh
                    },
                    failure = if (reportFailure) outcome.failureOrNull() else base.lpa.failure,
                ))
            }
        }
        if (confirmed) rememberView(mutableView.value)
        return outcome
    }

    private fun applyOptimisticUpdate(current: DeviceSnapshot, command: DeviceCommand): DeviceSnapshot {
        if (current.lpa.readerSnapshotPendingRefresh) return current
        return when (command.action) {
            DeviceAction.PIN -> {
                val existing = current.metadata[command.iccid] ?: ProfileMetadata()
                current.copy(metadata = current.metadata + (command.iccid to existing.copy(isPinned = command.enabled)))
            }
            DeviceAction.TAGS -> {
                val existing = current.metadata[command.iccid] ?: ProfileMetadata()
                current.copy(metadata = current.metadata + (command.iccid to existing.copy(tags = normalizeProfileTags(command.tags))))
            }
            DeviceAction.EUICC_NAME -> {
                val eid = current.lpa.euiccInfo?.eid ?: return current
                val trimmed = command.text?.trim().orEmpty()
                val nextNames = if (trimmed.isEmpty()) current.euiccNames - eid else current.euiccNames + (eid to trimmed)
                current.copy(euiccNames = nextNames)
            }
            DeviceAction.REMINDER -> {
                val existing = current.metadata[command.iccid] ?: ProfileMetadata()
                val reminderAt = command.number?.let(Instant::ofEpochMilli)?.normalizeReminderInstant()
                val label = reminderAt?.let { command.text?.trim()?.takeIf(String::isNotEmpty) }
                current.copy(metadata = current.metadata + (command.iccid to existing.copy(
                    reminderAt = reminderAt,
                    reminderLabel = label,
                )))
            }
            DeviceAction.HIDE_PROVIDER_ICON -> {
                val existing = current.metadata[command.iccid] ?: ProfileMetadata()
                current.copy(metadata = current.metadata + (command.iccid to existing.copy(
                    isProviderIconHidden = command.enabled,
                    iconUri = if (command.enabled) null else existing.iconUri,
                )))
            }
            DeviceAction.APPLY_PROVIDER_ICON -> {
                val profile = current.lpa.profiles.firstOrNull { it.iccid == command.iccid } ?: return current
                val provider = providerIconKey(profile.providerName) ?: return current
                val uri = current.metadata[command.iccid]?.iconUri ?: current.providerIcons[provider] ?: return current
                val affected = current.lpa.profiles.filter { providerIconKey(it.providerName) == provider }.map { it.iccid }.toSet()
                val nextMetadata = current.metadata.toMutableMap()
                affected.forEach { iccid ->
                    nextMetadata[iccid]?.let { meta ->
                        nextMetadata[iccid] = meta.copy(iconUri = null, isProviderIconHidden = false)
                    }
                }
                current.copy(
                    metadata = nextMetadata,
                    providerIcons = current.providerIcons + (provider to uri),
                )
            }
            DeviceAction.ICON -> {
                if (command.image != null) return current
                if (command.applyToProvider) {
                    val profile = current.lpa.profiles.firstOrNull { it.iccid == command.iccid } ?: return current
                    val provider = providerIconKey(profile.providerName) ?: return current
                    val affected = current.lpa.profiles.filter { providerIconKey(it.providerName) == provider }.map { it.iccid }.toSet()
                    val nextMetadata = current.metadata.toMutableMap()
                    affected.forEach { iccid ->
                        nextMetadata[iccid]?.let { meta ->
                            nextMetadata[iccid] = meta.copy(iconUri = null, isProviderIconHidden = false)
                        }
                    }
                    current.copy(
                        metadata = nextMetadata,
                        providerIcons = current.providerIcons - provider,
                    )
                } else {
                    val existing = current.metadata[command.iccid] ?: ProfileMetadata()
                    current.copy(metadata = current.metadata + (command.iccid to existing.copy(iconUri = null)))
                }
            }
            else -> current
        }
    }

    private fun rollbackOptimisticIfNeeded(
        current: DeviceSnapshot?,
        before: DeviceSnapshot?,
        command: DeviceCommand,
    ): DeviceSnapshot? {
        if (current == null || before == null || command.action !in OptimisticActions) return current
        return current.copy(
            metadata = before.metadata,
            providerIcons = before.providerIcons,
            euiccNames = before.euiccNames,
        )
    }

    /** Sends [command] once and waits for its final result, which is null if it never arrived. */
    private suspend fun request(command: DeviceCommand): Pair<OperationOutcome, DeviceMessage?> {
        val selectedState = mutableView.value?.lpa ?: return failure(R.string.remote_reader_unavailable) to null
        val selected = selectedState.selectedReader ?: return failure(R.string.remote_reader_unavailable) to null
        val revision = selectionRevision.get()
        val device = peer(selected.deviceId.orEmpty())?.takeIf { it.approved } ?: return failure(R.string.remote_reader_unavailable) to null
        if (!connected) return failure(R.string.remote_device_offline) to null
        if (!awaitPendingResults(device)) return failure(R.string.remote_operation_running) to null
        if (revision != selectionRevision.get()) throw CancellationException("Reader selection replaced")
        val targetKey = "${device.id}/${selected.sourceReaderId}"
        if (command.action != DeviceAction.REFRESH &&
            (targetKey in config.refreshRequired || selectedState.readerSnapshotPendingRefresh)
        ) {
            // An earlier change on this card has no confirmed result. Read the card first, as a
            // local reader requires before another change.
            val eid = mutableView.value?.lpa?.euiccInfo?.eid
            val (refreshed, _) = request(DeviceCommand(DeviceAction.REFRESH))
            if (revision != selectionRevision.get()) throw CancellationException("Reader selection replaced")
            if (refreshed !is OperationOutcome.Success) return refreshed to null
            if (targetKey in config.refreshRequired) return unknownOutcome() to null
            if (mutableView.value?.lpa?.euiccInfo?.eid != eid) return failure(R.string.remote_card_changed) to null
        }
        val currentEid = mutableView.value?.lpa?.euiccInfo?.eid
        val targetEid = if (command.action == DeviceAction.REFRESH) "" else currentEid ?: selected.eid.orEmpty()
        val hasCurrentCard = currentEid != null && (targetEid.isEmpty() || currentEid == targetEid)
        // A refresh reads whichever card is present, as a local refresh does.
        val bound = command.copy(
            readerId = selected.sourceReaderId.orEmpty(),
            eid = targetEid,
            knownImages = currentKnownArtworkKeys(),
            omitHistory = hasCurrentCard && command.action in HistoryUnchangedActions,
            omitProfileIcons = hasCurrentCard && command.action in ProfileIconsUnchangedActions,
        )
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val id = newDeviceId()
        val result = CompletableDeferred<DeviceMessage>()
        val isReadOnly = command.action == DeviceAction.REFRESH || command.action == DeviceAction.DISCOVER
        val pendingRecord = PendingDeviceRequest(device.id, id, bound.readerId, bound.eid, System.currentTimeMillis())
        if (isReadOnly) {
            inFlightReads[id] = pendingRecord
        } else {
            try {
                update { it.copy(pending = it.pending + pendingRecord) }
            } catch (_: Exception) { return failure(R.string.remote_storage_unavailable) to null }
        }
        requestPeers[id] = device.id
        requestResults[id] = result
        requestSelections[id] = revision
        activeRequest.value = id
        try {
            if (!send(device, DeviceMessage("command", requestId = id, command = bound))) {
                if (isReadOnly) {
                    inFlightReads.remove(id)
                } else {
                    runCatching { update { it.copy(pending = it.pending.filterNot { p -> p.id == id }) } }
                }
                return failure(R.string.remote_delivery_failed) to null
            }
            val response = withTimeoutOrNull(if (command.action == DeviceAction.DOWNLOAD) 1_800_000L else 180_000L) {
                while (!result.isCompleted) {
                    if (withTimeoutOrNull(5_000) { result.await() } != null) break
                    // A request is sent once. Status polling never repeats the operation.
                    send(device, DeviceMessage("status", requestId = id))
                }
                result.await()
            } ?: return unknownOutcome() to null
            val outcome = response.outcome ?: unknownOutcome()
            if (android.util.Log.isLoggable(RemotePerfTag, android.util.Log.DEBUG)) {
                val totalMs = android.os.SystemClock.elapsedRealtime() - startedAt
                android.util.Log.d(RemotePerfTag, "ctrl action=${command.action} totalMs=$totalMs images=${response.snapshot?.images?.size ?: 0} ok=${outcome is OperationOutcome.Success}")
            }
            if (command.action == DeviceAction.REFRESH && outcome is OperationOutcome.Success && response.snapshot != null) {
                if (targetKey in config.refreshRequired) {
                    runCatching { update { it.copy(refreshRequired = it.refreshRequired - targetKey) } }
                }
            }
            return outcome to response
        } catch (error: CancellationException) {
            if (isReadOnly) {
                // A cancelled read changes no card state. Stop accepting its late snapshot;
                // mutations keep their durable journal and reconciliation rules.
                result.cancel()
                inFlightReads.remove(id)
            }
            throw error
        } finally {
            activeRequest.value = null
            inFlightReads.remove(id)
            requestPeers.remove(id)
            requestResults.remove(id)
            requestRevisions.remove(id)
            requestSelections.remove(id)
        }
    }

    /** Gives an earlier request's result, for example one lost with a connection, a moment to arrive. */
    private suspend fun awaitPendingResults(device: PairedDevice): Boolean {
        val waiting = config.pending.filter { it.peer == device.id }
        if (waiting.isEmpty()) return true
        waiting.forEach { send(device, DeviceMessage("status", requestId = it.id)) }
        return withTimeoutOrNull(4_000) {
            pendingVersion.first { config.pending.none { it.peer == device.id } }
        } != null
    }

    /** Re-reads the selected card after a change whose final state did not arrive with its result. */
    private fun scheduleVerification() {
        if (verification?.isActive == true) return
        verification = scope.launch {
            delay(1_000)
            requestMutex.withLock {
                val selected = mutableView.value?.lpa?.selectedReader ?: return@withLock
                if (!connected || "${selected.deviceId}/${selected.sourceReaderId}" !in config.refreshRequired) return@withLock
                executeLocked(DeviceCommand(DeviceAction.REFRESH), reportFailure = false)
            }
        }
    }

    private fun operationFor(command: DeviceCommand): LpaOperation = when (command.action) {
        DeviceAction.REFRESH -> LpaOperation.Refreshing(context.getString(R.string.operation_reading_profiles))
        DeviceAction.SWITCH -> LpaOperation.Switching(command.iccid, command.enabled)
        DeviceAction.DELETE -> LpaOperation.Deleting(command.iccid)
        DeviceAction.RENAME -> LpaOperation.Renaming(command.iccid)
        DeviceAction.DOWNLOAD -> LpaOperation.Downloading(DownloadStage.PREPARING)
        DeviceAction.PROCESS_NOTIFICATION, DeviceAction.DELETE_NOTIFICATION -> LpaOperation.ProcessingNotification(command.number ?: 0)
        DeviceAction.RESEND_NOTIFICATION -> LpaOperation.ProcessingNotification(command.history?.sequenceNumber ?: 0)
        DeviceAction.RESET -> LpaOperation.Resetting(context.getString(R.string.operation_resetting_memory))
        DeviceAction.SET_SMDP -> LpaOperation.Refreshing(context.getString(R.string.operation_updating_default_smdp))
        DeviceAction.DISCOVER -> LpaOperation.Refreshing(context.getString(R.string.operation_discovering_profiles))
        // Profile metadata edits are instant for a local reader and show no card operation.
        else -> LpaOperation.Idle
    }

    fun decideDownload(confirmed: Boolean) {
        val id = activeRequest.value ?: return
        val device = requestPeers[id]?.let(::peer) ?: return
        scope.launch { send(device, DeviceMessage(if (confirmed) "decision" else "cancel", requestId = id, confirmed = confirmed)) }
    }

    fun clearFailure() { mutableView.update { it?.copy(lpa = it.lpa.copy(failure = null)) } }
    fun clearDownloadResult() { mutableView.update { it?.copy(lpa = it.lpa.copy(completedProfileDownload = null)) } }
    private fun OperationOutcome.failureOrNull() = when (this) {
        is OperationOutcome.Failed -> failure
        is OperationOutcome.Unverified -> failure
        else -> null
    }
    private fun failure(message: Int) = OperationOutcome.Failed(OperationFailure(context.getString(R.string.remote_title), context.getString(message)))
    private fun unknownOutcome() = OperationOutcome.Unverified(OperationFailure(context.getString(R.string.remote_title), context.getString(R.string.remote_outcome_unknown)))

    /** Shows [failure] on the presented remote reader without changing its running operation. */
    internal fun showFailure(failure: OperationFailure) {
        mutableView.update { it?.copy(lpa = it.lpa.copy(failure = failure)) }
    }

    /** A request refused before it reached the device is otherwise invisible to the user. */
    private fun showRejection(outcome: OperationOutcome) {
        outcome.failureOrNull()?.let(::showFailure)
    }

    internal fun close() { lan.stop(); connection.stop(); scope.cancel() }

    internal fun record(peer: String, id: String): DeviceOperationRecord? = config.operations.firstOrNull { it.peer == peer && it.id == id }
    internal fun saveRecord(record: DeviceOperationRecord) {
        update { current ->
            val now = System.currentTimeMillis()
            val others = current.operations.filterNot { it.peer == record.peer && it.id == record.id }
            val active = others.filter { it.result == null }
            val completed = others.filter { it.result != null && now - it.started < 86_400_000 }
                .takeLast(127)
            val retained = active + completed
            check(retained.size < 1024) { context.getString(R.string.remote_operation_limit) }
            current.copy(operations = retained + record)
        }
    }

    private fun pruneRemoteArtworkDirectory(directory: File) = synchronized(artworkCacheLock) {
        if (artworkCacheCount < 0) {
            artworkCacheCount = directory.list()?.size ?: 0
        } else {
            artworkCacheCount += 1
        }
        if (artworkCacheCount <= 256) return@synchronized
        val files = directory.listFiles() ?: return@synchronized
        if (files.size <= 256) {
            artworkCacheCount = files.size
            return@synchronized
        }
        val byMtime = files.map { it to it.lastModified() }.sortedByDescending { it.second }
        byMtime.drop(256).forEach { (file, _) ->
            file.delete()
            knownArtworkKeys.remove(file.name)
        }
        artworkCacheCount = 256
    }

    private companion object {
        private const val RemotePerfTag = "HyperLPA.RemotePerf"
        private val ArtworkKeyRegex = Regex("[A-Za-z0-9_-]{43}")
        private val OptimisticActions = setOf(
            DeviceAction.PIN,
            DeviceAction.TAGS,
            DeviceAction.EUICC_NAME,
            DeviceAction.REMINDER,
            DeviceAction.HIDE_PROVIDER_ICON,
            DeviceAction.APPLY_PROVIDER_ICON,
            DeviceAction.ICON,
        )
        private val RemoteMetadataActions = OptimisticActions + DeviceAction.SETTINGS
        private val HistoryUnchangedActions = setOf(
            DeviceAction.TAGS,
            DeviceAction.PIN,
            DeviceAction.EUICC_NAME,
            DeviceAction.REMINDER,
            DeviceAction.ICON,
            DeviceAction.HIDE_PROVIDER_ICON,
            DeviceAction.APPLY_PROVIDER_ICON,
            DeviceAction.SETTINGS,
            DeviceAction.RENAME,
            DeviceAction.SWITCH,
            DeviceAction.SET_SMDP,
            DeviceAction.DISCOVER,
        )
        private val ProfileIconsUnchangedActions = setOf(
            DeviceAction.TAGS,
            DeviceAction.PIN,
            DeviceAction.EUICC_NAME,
            DeviceAction.REMINDER,
            DeviceAction.ICON,
            DeviceAction.HIDE_PROVIDER_ICON,
            DeviceAction.APPLY_PROVIDER_ICON,
            DeviceAction.SETTINGS,
            DeviceAction.RENAME,
            DeviceAction.SWITCH,
            DeviceAction.SET_SMDP,
            DeviceAction.DISCOVER,
            DeviceAction.PROCESS_NOTIFICATION,
            DeviceAction.DELETE_NOTIFICATION,
            DeviceAction.RESEND_NOTIFICATION,
            DeviceAction.DELETE_HISTORY,
            DeviceAction.DELETE,
        )
    }
}
