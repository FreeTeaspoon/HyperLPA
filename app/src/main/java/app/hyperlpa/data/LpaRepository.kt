package app.hyperlpa.data

import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.hyperlpa.BuildConfig
import app.hyperlpa.R
import app.hyperlpa.remote.RemoteDevices
import app.hyperlpa.remote.DeviceCommand
import app.hyperlpa.remote.DeviceAction
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import app.hyperlpa.data.cloud.decodeMccMnc
import app.hyperlpa.data.history.NotificationHistoryAction
import app.hyperlpa.data.history.NotificationHistoryEntry
import app.hyperlpa.data.history.NotificationHistoryRecord
import app.hyperlpa.data.history.NotificationHistoryStatus
import app.hyperlpa.data.history.NotificationHistoryStore
import app.hyperlpa.data.history.NotificationHistoryTrigger
import app.hyperlpa.data.metadata.ProfileMetadataStore
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.ActivityLogEntry
import app.hyperlpa.domain.model.DownloadRequest
import app.hyperlpa.domain.model.DownloadRequestException
import app.hyperlpa.domain.model.DownloadStage
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.LogLevel
import app.hyperlpa.domain.model.LpaNotification
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.NotificationOperation
import app.hyperlpa.domain.model.OperationFailure
import app.hyperlpa.domain.model.OperationOutcome
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileDownloadPreview
import app.hyperlpa.domain.model.ProfileDownloadResult
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.domain.model.normalizeRspServerAddress
import app.hyperlpa.lpa.LpaSession
import app.hyperlpa.lpa.LpaSessionFactory
import app.hyperlpa.lpa.ReaderEndpoint
import app.hyperlpa.lpa.ReaderProvider
import app.hyperlpa.lpa.nineEsimProductName
import app.hyperlpa.lpa.platform.NBridgeReaderProvider
import app.hyperlpa.lpa.platform.BluetoothLeReaderProvider
import app.hyperlpa.lpa.platform.OmapiReaderProvider
import app.hyperlpa.lpa.platform.RemoteReaderConfig
import app.hyperlpa.lpa.platform.RemoteReaderProvider
import app.hyperlpa.lpa.platform.TelephonyReaderProvider
import app.hyperlpa.lpa.platform.UsbCcidReaderProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.typeblog.lpac_jni.LocalProfileAssistant
import net.typeblog.lpac_jni.LocalProfileInfo
import net.typeblog.lpac_jni.LocalProfileNotification
import net.typeblog.lpac_jni.ProfileDownloadInput
import net.typeblog.lpac_jni.ProfileDownloadState
import net.typeblog.lpac_jni.RemoteProfileInfo
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicBoolean

private const val MaxReaderProfiles = 128
private const val MaxReaderNotifications = 128
private const val MaxReaderSnapshots = 8
private const val InitialNotificationDelayMillis = 750L
private const val InitialEuiccMetadataDelayMillis = 150L
private const val PostSwitchFollowUpDelayMillis = 150L

internal fun shouldAttemptInitialNotificationDelivery(
    notificationAutoSend: Boolean,
    hasValidatedInternet: Boolean,
): Boolean = notificationAutoSend && hasValidatedInternet

internal fun shouldScheduleInitialNotificationDelivery(
    notificationInitialLoad: Boolean,
    notificationAutoSend: Boolean,
    pendingNotificationCount: Int,
): Boolean = notificationInitialLoad && notificationAutoSend && pendingNotificationCount > 0

internal fun shouldAttemptPostSwitchNotificationDelivery(
    notificationAfterSwitch: Boolean,
    notificationAutoSend: Boolean,
    hasValidatedInternet: Boolean,
): Boolean = notificationAfterSwitch && notificationAutoSend && hasValidatedInternet

private enum class SessionRefreshScope {
    FULL,
    PROFILE_SWITCH_STATE,
}

/** Identifies both the logical reader and the physical eUICC currently behind it. */
internal data class ReaderAffinity(
    val readerId: String,
    val eid: String,
)

/** A last-known authoritative card snapshot, retained only for this repository process. */
internal data class ReaderSnapshot(
    val profiles: List<ProfileInfo>,
    val notifications: List<LpaNotification>,
    val euiccInfo: EuiccInfo,
    val discoveredSmdpAddresses: List<String>,
)

internal fun LpaRepositoryState.withReaderSnapshot(
    readerId: String,
    snapshot: ReaderSnapshot,
): LpaRepositoryState = copy(
    selectedReaderId = readerId,
    profiles = snapshot.profiles,
    notifications = snapshot.notifications,
    euiccInfo = snapshot.euiccInfo,
    pendingProfileDownload = null,
    completedProfileDownload = null,
    discoveredSmdpAddresses = snapshot.discoveredSmdpAddresses,
    readerSnapshotPendingRefresh = true,
)

/** A reader the user chose whose session has not opened yet, and its cached card if any. */
private data class ConnectionPreview(
    val sequence: Long,
    val readerId: String,
    val readerName: String,
    val snapshot: ReaderSnapshot?,
)

/** Presents [preview] exactly as opening its reader will once the session starts to open. */
private fun LpaRepositoryState.withConnectionPreview(preview: ConnectionPreview?): LpaRepositoryState {
    if (preview == null) return this
    val presented = when {
        preview.snapshot != null -> withReaderSnapshot(preview.readerId, preview.snapshot)
        selectedReaderId == preview.readerId -> this
        else -> copy(
            selectedReaderId = null,
            profiles = emptyList(),
            notifications = emptyList(),
            euiccInfo = null,
            discoveredSmdpAddresses = emptyList(),
            readerSnapshotPendingRefresh = false,
        )
    }
    return presented.copy(operation = LpaOperation.Connecting(preview.readerName, preview.readerId), failure = null)
}

internal data class CachedEuiccConfiguredAddresses(
    val defaultSmdpAddress: String = "",
    val rootSmdsAddress: String = "",
)

internal fun cachedEuiccConfiguredAddresses(
    previousInfo: EuiccInfo?,
    eid: String,
): CachedEuiccConfiguredAddresses {
    val matchingInfo = previousInfo?.takeIf { info -> info.eid == eid }
    return CachedEuiccConfiguredAddresses(
        defaultSmdpAddress = matchingInfo?.defaultSmdpAddress.orEmpty(),
        rootSmdsAddress = matchingInfo?.rootSmdsAddress.orEmpty(),
    )
}

internal sealed interface BoundProfileDownloadResult {
    data class Attempted(val outcome: OperationOutcome) : BoundProfileDownloadResult
    data object ReaderMismatch : BoundProfileDownloadResult
}

class LpaRepository(
    context: Context,
    private val metadataStore: ProfileMetadataStore,
    private val notificationHistoryStore: NotificationHistoryStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val connectivityManager = appContext.getSystemService(ConnectivityManager::class.java)
    private val verboseLoggingEnabled = MutableStateFlow(false)
    private val providers = listOf<Pair<ReaderKind, ReaderProvider>>(
        ReaderKind.NBRIDGE to NBridgeReaderProvider(appContext),
        ReaderKind.OMAPI to OmapiReaderProvider(appContext),
        ReaderKind.TELEPHONY to TelephonyReaderProvider(appContext),
        ReaderKind.USB_CCID to UsbCcidReaderProvider(appContext, verboseLoggingEnabled),
        ReaderKind.BLE to BluetoothLeReaderProvider(appContext),
        ReaderKind.REMOTE to RemoteReaderProvider(appContext) {
            settings.remoteReaderUrls.map { endpointUrl ->
                RemoteReaderConfig(
                    endpointUrl = endpointUrl,
                    bearerToken = settings.remoteReaderTokens[endpointUrl],
                )
            }
        },
    )
    private val endpointById = linkedMapOf<String, ReaderEndpoint>()
    private val operationMutex = Mutex()
    private val downloadDecisionLock = Any()
    private val downloadCancellationRequested = AtomicBoolean(false)
    private val downloadOutcomeRequiresRefresh = AtomicBoolean(false)
    private val mutationOutcomeRequiresRefresh = AtomicBoolean(false)
    private var pendingDownloadDecision: CompletableFuture<Boolean>? = null
    @Volatile
    private var settings = AppSettings()
    @Volatile
    private var session: LpaSession? = null
    internal var beforeLocalHardwareAccess: (suspend () -> Unit)? = null
    // Survives a failed refresh/reconnect so later discovery cycles cannot silently choose a
    // different card. Explicit disconnect or a new manual selection changes this target.
    private var selectedReaderTargetId: String? = null
    private val closed = AtomicBoolean(false)
    private val backgroundScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val initialNotificationJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val initialEuiccMetadataJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val postSwitchFollowUpJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val slowDiscoveryJob = java.util.concurrent.atomic.AtomicReference<Job?>(null)
    private val discoveryGeneration = java.util.concurrent.atomic.AtomicLong(0)
    private val readerSnapshots = object : LinkedHashMap<String, ReaderSnapshot>(4, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ReaderSnapshot>,
        ): Boolean = size > MaxReaderSnapshots
    }
    private val mutableState = MutableStateFlow(LpaRepositoryState())

    internal val localState: StateFlow<LpaRepositoryState> = mutableState.asStateFlow()
    private val deviceController = MutableStateFlow<RemoteDevices?>(null)
    // A chosen reader is shown at once, even while its session waits for a deferred card read.
    private val connectionPreview = MutableStateFlow<ConnectionPreview?>(null)
    private val connectionSequence = java.util.concurrent.atomic.AtomicLong()
    private val presentationState = MutableStateFlow(LpaRepositoryState())
    val state: StateFlow<LpaRepositoryState>
        get() = if (deviceController.value == null) mutableState.asStateFlow() else presentationState.asStateFlow()
    private var devicePresentationJob: Job? = null

    init {
        devicePresentationJob = backgroundScope.launch {
            combine(mutableState, connectionPreview) { local, preview -> local.withConnectionPreview(preview) }
                .collect { presentationState.value = it }
        }
    }

    internal fun attachDevices(devices: RemoteDevices) {
        deviceController.value = devices
        devicePresentationJob?.cancel()
        devicePresentationJob = backgroundScope.launch {
            combine(mutableState, connectionPreview, devices.view, devices.readers) { local, preview, remote, readers ->
                val presented = if (preview != null) local.withConnectionPreview(preview) else remote?.lpa ?: local
                presented.copy(readers = local.readers + readers)
            }.collect { presentationState.value = it }
        }
    }

    private suspend fun remoteOrLocal(command: DeviceCommand, local: suspend () -> OperationOutcome): OperationOutcome {
        val devices = deviceController.value
        return if (devices?.isSelected == true) devices.execute(command) else local()
    }

    /** No device API may open a second hardware session while a local operation is running. */
    internal suspend fun <T> withDeviceHostingSession(block: suspend () -> T): T {
        cancelDeferredCardFollowUp()
        return operationMutex.withLock {
            val previous = mutableState.value.selectedReaderId?.let(endpointById::get)
            val hadSession = session != null
            closeSession()
            try {
                mutableState.value = mutableState.value.copy(operation = LpaOperation.Refreshing(appContext.getString(R.string.remote_host_working)))
                block()
            } finally {
                if (hadSession && previous != null) {
                    try { connectInternal(previous) }
                    catch (_: Exception) { mutationOutcomeRequiresRefresh.set(true) }
                }
                mutableState.value = mutableState.value.copy(operation = LpaOperation.Idle)
            }
        }
    }

    internal fun hasActiveSession(): Boolean = session != null

    internal fun hasActiveSessionFor(readerId: String): Boolean =
        session != null && mutableState.value.selectedReaderId == readerId

    internal fun hasDiscoveredReader(readerId: String): Boolean =
        endpointById[readerId]?.info?.available == true

    internal fun cachedStateForHost(readerId: String, eid: String): LpaRepositoryState? {
        val current = mutableState.value
        if (current.selectedReaderId == readerId && current.euiccInfo?.eid == eid && !current.readerSnapshotPendingRefresh) {
            return current
        }
        if (current.selectedReaderId == readerId && current.euiccInfo?.eid != null && current.euiccInfo.eid != eid) {
            return null
        }
        val cached = synchronized(readerSnapshots) { readerSnapshots[readerId] } ?: return null
        if (cached.euiccInfo.eid != eid) return null
        return current.withReaderSnapshot(readerId, cached).copy(readerSnapshotPendingRefresh = false)
    }

    /**
     * Runs a non-download hosted command directly on this phone's already-open hardware session
     * when it is already connected to [command.readerId], avoiding session teardown, reader
     * rediscovery, a redundant full card read, and a post-command reconnect.
     */
    internal suspend fun executeOnLiveSessionForHost(
        command: DeviceCommand,
        expectedSettings: AppSettings,
        profileScopedActions: Set<DeviceAction>,
    ): Pair<OperationOutcome, LpaRepositoryState>? {
        if (command.action == DeviceAction.DOWNLOAD || command.action == DeviceAction.READERS) return null
        cancelDeferredCardFollowUp()
        return operationMutex.withLock {
            if (session == null || mutableState.value.selectedReaderId != command.readerId) {
                return@withLock null
            }
            updateSettings(expectedSettings)
            val current = mutableState.value
            if (command.action != DeviceAction.REFRESH) {
                if (current.euiccInfo?.eid != command.eid) return@withLock null
                if (command.action in profileScopedActions && current.profiles.none { it.iccid == command.iccid }) {
                    return@withLock null
                }
            }
            val outcome = when (command.action) {
                DeviceAction.REFRESH -> withOperation(
                    LpaOperation.Refreshing(appContext.getString(R.string.operation_reading_profiles)),
                ) {
                    try {
                        refreshInternal(
                            readConfiguredAddresses = mutableState.value.euiccInfo?.defaultSmdpAddress.isNullOrBlank(),
                            readNotifications = true,
                            refreshEuiccInfo2 = false,
                        )
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        reconnectSelectedWithRetry()
                    }
                }
                DeviceAction.SWITCH -> setProfileEnabledLocked(command.iccid, command.enabled, command.confirmed)
                DeviceAction.DELETE -> deleteProfileLocked(command.iccid)
                DeviceAction.RENAME -> renameProfileLocked(command.iccid, command.text.orEmpty())
                DeviceAction.PROCESS_NOTIFICATION -> processNotificationLocked(requireNotNull(command.number))
                DeviceAction.DELETE_NOTIFICATION -> deleteNotificationLocked(requireNotNull(command.number))
                DeviceAction.RESEND_NOTIFICATION -> {
                    val entry = requireNotNull(command.history)
                    check(entry.eid == command.eid && notificationHistoryStore.history.value.contains(entry))
                    resendNotificationLocked(entry)
                }
                DeviceAction.RESET -> resetEuiccMemoryLocked()
                DeviceAction.SET_SMDP -> setDefaultSmdpAddressLocked(command.text.orEmpty())
                DeviceAction.DISCOVER -> discoverProfilesLocked(command.text)
                else -> return@withLock null
            }
            outcome to mutableState.value
        }
    }


    fun updateSettings(value: AppSettings) {
        settings = value
        verboseLoggingEnabled.value = value.developerMode && value.apduLogging
    }

    /**
     * Serializes an external application-state transaction (such as backup restore) against all
     * reader and eUICC operations. The block must not call another repository operation because
     * [operationMutex] is deliberately non-reentrant.
     */
    internal suspend fun <T> withExclusiveOperation(block: suspend () -> T): T =
        operationMutex.withLock { block() }

    /**
     * Replaces application state with every reader disconnected and no previously discovered
     * endpoint retained. In particular, remote endpoints capture an authenticated client when
     * discovered; clearing [endpointById] ensures a client holding a pre-restore bearer token can
     * never be reused after the settings transaction. The authoritative committed settings are
     * re-read and readers are rediscovered without reconnecting whether [block] commits or rolls
     * back.
     */
    internal suspend fun <T> withReadersDisconnectedForStateReplacement(
        readCommittedSettings: suspend () -> AppSettings,
        block: suspend () -> T,
    ): T = operationMutex.withLock {
        disconnectReadersForStateReplacementLocked()
        var blockFailure: Throwable? = null
        try {
            block()
        } catch (error: Throwable) {
            blockFailure = error
            throw error
        } finally {
            try {
                val committedSettings = readCommittedSettings()
                updateSettings(committedSettings)
                discoverReadersInternal(
                    autoConnect = false,
                    includeRemoteReaders = committedSettings.autoLoadRemoteReaders,
                )
            } catch (rebuildFailure: Throwable) {
                if (blockFailure != null) {
                    blockFailure.addSuppressed(rebuildFailure)
                } else {
                    // The replacement already committed and every credential-capturing endpoint
                    // was cleared before it began. A discovery failure must not misreport that
                    // durable commit as failed; the next explicit/observed refresh can retry.
                    log(
                        LogLevel.WARNING,
                        "Reader",
                        "Application state was replaced, but readers could not be rebuilt: " +
                            (rebuildFailure.message ?: rebuildFailure.javaClass.simpleName),
                    )
                }
            }
        }
    }

    suspend fun discoverReaders(
        autoConnect: Boolean = true,
        includeRemoteReaders: Boolean = settings.autoLoadRemoteReaders,
        providerKinds: Set<ReaderKind>? = null,
    ) {
        if (providerKinds == null) deviceController.value?.discover()
        cancelDeferredCardFollowUp()
        operationMutex.withLock {
            // Discovery also runs after SIM broadcasts and permission results, so it must not
            // dismiss a failure the user has not read yet.
            withOperation(
                LpaOperation.DiscoveringReaders(appContext.getString(R.string.reader_loading)),
                clearFailure = false,
            ) {
                discoverReadersInternal(autoConnect, includeRemoteReaders, providerKinds = providerKinds)
            }
        }
    }

    /**
     * Drops every endpoint that captured an old remote-reader credential and rebuilds it from
     * the committed settings. If a remote reader was selected, reconnect only that exact reader;
     * never fall through to a different attached card because a rotated credential was rejected.
     * Waiting on [operationMutex] lets an in-flight state-changing eUICC command finish first.
     */
    suspend fun reloadRemoteReadersAfterConfigurationChange() = operationMutex.withLock {
        withOperation(LpaOperation.DiscoveringReaders(appContext.getString(R.string.reader_loading))) {
            val selectedRemoteId = mutableState.value.selectedReader
                ?.takeIf { reader -> reader.kind == ReaderKind.REMOTE }
                ?.id
            val preservedNonRemoteEndpoint = if (selectedRemoteId == null) {
                mutableState.value.selectedReaderId
                    ?.let(endpointById::get)
                    ?.takeIf { endpoint -> endpoint.info.kind.enabledBy(settings) }
            } else {
                null
            }
            if (selectedRemoteId != null) {
                synchronized(readerSnapshots) { readerSnapshots.remove(selectedRemoteId) }
                closeSession()
                mutableState.value = mutableState.value.copy(
                    selectedReaderId = null,
                    profiles = emptyList(),
                    notifications = emptyList(),
                    euiccInfo = null,
                    pendingProfileDownload = null,
                    completedProfileDownload = null,
                    discoveredSmdpAddresses = emptyList(),
                    readerSnapshotPendingRefresh = false,
                )
            }
            discoverReadersInternal(
                autoConnect = false,
                includeRemoteReaders = true,
                preserveSelectedSession = preservedNonRemoteEndpoint != null,
            )
            if (
                preservedNonRemoteEndpoint != null &&
                session != null &&
                preservedNonRemoteEndpoint.info.id !in endpointById
            ) {
                endpointById[preservedNonRemoteEndpoint.info.id] = preservedNonRemoteEndpoint
                mutableState.value = mutableState.value.copy(
                    readers = (mutableState.value.readers + preservedNonRemoteEndpoint.info)
                        .distinctBy(ReaderInfo::id),
                )
            }
            selectedRemoteId
                ?.let(endpointById::get)
                ?.takeIf { endpoint -> endpoint.info.available }
                ?.let { endpoint -> connectInternal(endpoint) }
        }
    }

    private suspend fun discoverReadersInternal(
        autoConnect: Boolean,
        includeRemoteReaders: Boolean,
        preserveSelectedSession: Boolean = false,
        providerKinds: Set<ReaderKind>? = null,
    ) {
            beforeLocalHardwareAccess?.invoke()
            val generation = discoveryGeneration.incrementAndGet()
            slowDiscoveryJob.getAndSet(null)?.cancel()
            val previouslySelectedId = mutableState.value.selectedReaderId ?: selectedReaderTargetId
            val previouslySelectedEndpoint = previouslySelectedId?.let(endpointById::get)
            endpointById.clear()
            val enabledProviders = providers
                .filter { (kind, _) ->
                    (providerKinds == null || kind in providerKinds) &&
                        kind.enabledBy(settings) &&
                        (kind != ReaderKind.REMOTE || includeRemoteReaders)
                }
            val preferredSlowReader = listOfNotNull(previouslySelectedId, settings.lastReaderId)
                .any { id -> id.startsWith("ble:") || id.startsWith("remote:") }
            val (slowProviders, fastProviders) = enabledProviders.partition { (kind, _) ->
                kind == ReaderKind.BLE || kind == ReaderKind.REMOTE
            }
            val deferSlowProviders = providerKinds == null &&
                autoConnect &&
                fastProviders.isNotEmpty() &&
                slowProviders.isNotEmpty() &&
                !preferredSlowReader
            val initialProviders = if (deferSlowProviders) fastProviders else enabledProviders
            val scanStart = SystemClock.elapsedRealtime()
            val discoveredByProvider = supervisorScope {
                initialProviders.map { (kind, provider) ->
                    async {
                        val result = try {
                            Result.success(provider.listReaders())
                        } catch (error: Throwable) {
                            if (error is CancellationException) throw error
                            Result.failure(error)
                        }
                        kind to result
                    }
                }.awaitAll()
            }
            val discoveredEndpoints = buildList {
                discoveredByProvider.forEach { (kind, result) ->
                    result.onFailure { error ->
                        log(
                            LogLevel.WARNING,
                            "Reader",
                            "$kind discovery failed: ${error.message ?: error.javaClass.simpleName}",
                        )
                    }.getOrDefault(emptyList()).forEach { endpoint ->
                        val existing = endpointById[endpoint.info.id]
                        if (existing == null) {
                            endpointById[endpoint.info.id] = endpoint
                            add(endpoint)
                        } else {
                            log(
                                LogLevel.WARNING,
                                "Reader",
                                "Ignoring a duplicate reader identifier from $kind; keeping the first reader",
                            )
                        }
                    }
                }
            }
            logReaderScan(initialProviders.map { it.first }, discoveredEndpoints, scanStart)
            // A manually selected reader remains part of discovery while its live session is
            // usable, even when that provider is omitted from automatic discovery (notably a
            // remote reader when auto-load is disabled). A refresh below still proves whether
            // the session remains usable; it can never cause selection of a different reader.
            val retainedSelectedEndpoint = previouslySelectedEndpoint
                ?.takeIf { endpoint ->
                    session != null &&
                        endpoint.info.kind.enabledBy(settings) &&
                        discoveredEndpoints.none { discovered -> discovered.info.id == endpoint.info.id }
                }
            retainedSelectedEndpoint?.let { endpoint -> endpointById[endpoint.info.id] = endpoint }
            val endpoints = if (retainedSelectedEndpoint == null) {
                discoveredEndpoints
            } else {
                discoveredEndpoints + retainedSelectedEndpoint
            }
            mutableState.value = mutableState.value.copy(
                readers = endpoints.map(ReaderEndpoint::info),
                initialized = true,
            )

            var connected = false
            if (autoConnect && endpoints.isNotEmpty()) {
                val available = endpoints.filter { endpoint -> endpoint.info.available }
                val current = previouslySelectedId
                    ?.let(endpointById::get)
                val candidates = readerReconnectCandidateIds(
                    selectedReaderId = previouslySelectedId,
                    preferredReaderId = settings.lastReaderId,
                    availableReaderIds = available.map { endpoint -> endpoint.info.id },
                ).mapNotNull(endpointById::get)
                var lastFailure: Throwable? = null
                if (session != null && current != null) {
                    try {
                        refreshInternal(readConfiguredAddresses = false)
                        currentReaderAffinity()?.let(::scheduleInitialEuiccMetadataRefresh)
                        connected = true
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        lastFailure = error
                    }
                }
                for (candidate in candidates) {
                    if (connected) break
                    try {
                        connectInternal(candidate)
                        connected = true
                        break
                    } catch (error: Throwable) {
                        lastFailure = error
                        log(
                            LogLevel.WARNING,
                            "Reader",
                            "${candidate.info.name} could not be opened: ${error.message ?: error::class.java.simpleName}",
                        )
                    }
                }
                if (!connected) {
                    closeSession()
                    val failure = lastFailure?.toFailure(appContext, settings.developerMode)
                    mutableState.value = mutableState.value.copy(
                        selectedReaderId = null,
                        profiles = emptyList(),
                        notifications = emptyList(),
                        euiccInfo = null,
                        failure = failure,
                        readerSnapshotPendingRefresh = false,
                    )
                }
            } else if (
                !preserveSelectedSession &&
                (endpoints.isEmpty() || endpoints.none { endpoint -> endpoint.info.available })
            ) {
                closeSession()
                mutableState.value = mutableState.value.copy(
                    selectedReaderId = null,
                    profiles = emptyList(),
                    notifications = emptyList(),
                    euiccInfo = null,
                    readerSnapshotPendingRefresh = false,
                )
            }

            if (deferSlowProviders) {
                val slowJob = backgroundScope.launch {
                    val deferredStart = SystemClock.elapsedRealtime()
                    val slowResults = supervisorScope {
                        slowProviders.map { (kind, provider) ->
                            async {
                                val result = try {
                                    Result.success(provider.listReaders())
                                } catch (error: Throwable) {
                                    if (error is CancellationException) throw error
                                    Result.failure(error)
                                }
                                kind to result
                            }
                        }.awaitAll()
                    }
                    operationMutex.withLock {
                        if (discoveryGeneration.get() != generation) return@withLock
                        val addedEndpoints = buildList {
                            slowResults.forEach { (kind, result) ->
                                result.onFailure { error ->
                                    log(
                                        LogLevel.WARNING,
                                        "Reader",
                                        "$kind discovery failed: ${error.message ?: error.javaClass.simpleName}",
                                    )
                                }.getOrDefault(emptyList()).forEach { endpoint ->
                                    if (endpoint.info.id !in endpointById) {
                                        endpointById[endpoint.info.id] = endpoint
                                        add(endpoint)
                                    }
                                }
                            }
                        }
                        logReaderScan(slowProviders.map { it.first }, addedEndpoints, deferredStart)
                        if (addedEndpoints.isEmpty()) return@withLock
                        mutableState.value = mutableState.value.copy(
                            readers = (mutableState.value.readers + addedEndpoints.map(ReaderEndpoint::info))
                                .distinctBy(ReaderInfo::id),
                        )
                        if (session == null && autoConnect) {
                            val candidate = addedEndpoints.firstOrNull { it.info.available }
                            if (candidate != null) {
                                runCatching { connectInternal(candidate) }
                            }
                        }
                    }
                }
                slowDiscoveryJob.getAndSet(slowJob)?.cancel()
                slowJob.invokeOnCompletion { slowDiscoveryJob.compareAndSet(slowJob, null) }
            }
    }

    suspend fun connect(readerId: String): OperationOutcome {
        val devices = deviceController.value
        if (devices?.readers?.value?.any { it.id == readerId } == true) {
            val outcome = devices.select(readerId)
            // A refused selection leaves the local reader presented, so show the failure there.
            if (outcome is OperationOutcome.Failed && !devices.isSelected) {
                mutableState.value = mutableState.value.copy(failure = outcome.failure)
            }
            return outcome
        }
        cancelDeferredCardFollowUp()
        // A deferred card read of the previous reader can hold the mutex for a second or more, so
        // the choice is shown before waiting for it. Showing it first also means releasing a
        // remote reader never falls back to the local reader that was selected before it.
        val preview = mutableState.value.readers.firstOrNull { it.id == readerId }?.let { reader ->
            ConnectionPreview(connectionSequence.incrementAndGet(), reader.id, reader.name,
                synchronized(readerSnapshots) { readerSnapshots[reader.id] })
        }
        connectionPreview.value = preview
        try {
            if (devices?.isSelected == true && !devices.deselectForReaderSelection()) return remoteOperationRunning(devices)
            return operationMutex.withLock {
                val endpoint = endpointById[readerId]
                    ?: throw IllegalArgumentException(appContext.getString(R.string.failure_reader_unavailable))
                selectedReaderTargetId = readerId
                withOperation(LpaOperation.Connecting(endpoint.info.name, endpoint.info.id)) {
                    val reconnecting = presentConnectionTarget(endpoint)
                    if (preview != null) connectionPreview.compareAndSet(preview, null)
                    connectInternal(endpoint, presentedReconnect = reconnecting)
                }
            }
        } finally {
            if (preview != null) connectionPreview.compareAndSet(preview, null)
        }
    }

    private fun remoteOperationRunning(devices: RemoteDevices): OperationOutcome {
        val failure = OperationFailure(
            appContext.getString(R.string.remote_title), appContext.getString(R.string.remote_operation_running))
        // The remote reader is still presented, so the failure has to appear on its view.
        devices.showFailure(failure)
        return OperationOutcome.Failed(failure)
    }

    /** Shows a failure raised outside a card operation, such as an unexpected storage error. */
    fun reportFailure(error: Throwable) {
        val failure = error.toFailure(appContext, settings.developerMode)
        log(LogLevel.ERROR, failure.title, failure.message)
        val devices = deviceController.value
        if (devices?.isSelected == true) {
            devices.showFailure(failure)
        } else {
            mutableState.value = mutableState.value.copy(failure = failure)
        }
    }

    suspend fun refresh(): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.REFRESH)) { refreshLocal() }

    private suspend fun refreshLocal(): OperationOutcome {
        if (mutableState.value.selectedReader == null) {
            // Without a reader there is no card to read, so a pull looks for readers instead.
            discoverReaders(autoConnect = true, includeRemoteReaders = true)
            return OperationOutcome.Success
        }
        // A manual refresh is serialized with a pending profile-switch follow-up. Do not cancel
        // that follow-up here, or pulling to refresh immediately after switching can prevent the
        // automatic notification delivery from ever running.
        cancelDeferredCardRefreshes()
        return operationMutex.withLock {
            withOperation(LpaOperation.Refreshing(appContext.getString(R.string.operation_reading_profiles))) {
                try {
                    refreshInternal()
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    reconnectSelectedWithRetry()
                }
            }
        }
    }

    suspend fun setProfileEnabled(iccid: String, enabled: Boolean, allowDisconnect: Boolean = false): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.SWITCH, iccid = iccid, enabled = enabled, confirmed = allowDisconnect)) { setProfileEnabledLocal(iccid, enabled, allowDisconnect) }

    private suspend fun setProfileEnabledLocal(iccid: String, enabled: Boolean, allowDisconnect: Boolean): OperationOutcome {
        cancelDeferredCardFollowUp()
        return operationMutex.withLock {
            setProfileEnabledLocked(iccid, enabled, allowDisconnect)
        }
    }

    private suspend fun setProfileEnabledLocked(iccid: String, enabled: Boolean, allowDisconnect: Boolean): OperationOutcome =
        withOperation(LpaOperation.Switching(iccid, enabled)) {
                if (mutationOutcomeRequiresRefresh.get()) {
                throw OutcomeUnverifiedException(
                    titleRes = R.string.failure_lpa_title,
                    message = appContext.getString(R.string.failure_mutation_refresh_required),
                )
            }
            val switchAffinity = prepareProfileSwitchSession(iccid)
            check(enabled || allowDisconnect || !requiresLastEnabledProfileConsent(mutableState.value.profiles, iccid)) {
                appContext.getString(R.string.remote_last_profile_confirmation)
            }
            var assistant = requireSession().assistant
            var modemRefreshRequested = requireSession().requiresProfileSwitchRefresh
            val desiredState = if (enabled) ProfileState.ENABLED else ProfileState.DISABLED
            var switchFailure: Throwable? = null
            var successful = try {
                assistant.switchProfile(iccid, enabled, refresh = modemRefreshRequested)
            } catch (error: Throwable) {
                if (error is CancellationException) {
                    mutationOutcomeRequiresRefresh.set(true)
                    throw error
                }
                switchFailure = error
                false
            }
            if (!successful) {
                modemRefreshRequested = false
                log(
                    LogLevel.WARNING,
                    "Profile",
                    "The profile switch response was inconclusive; reconnecting to verify card state",
                )
                val observedState = verifyProfileSwitchState(
                    iccid = iccid,
                    expectedAffinity = switchAffinity,
                    originalFailure = switchFailure,
                )
                successful = observedState == desiredState
                if (!successful) {
                    // The authoritative reconnect proved that the first command did not
                    // change the requested profile, so a single no-refresh retry is safe.
                    assistant = requireSession().assistant
                    switchFailure = null
                    successful = try {
                        assistant.switchProfile(iccid, enabled, refresh = false)
                    } catch (error: Throwable) {
                        if (error is CancellationException) {
                            mutationOutcomeRequiresRefresh.set(true)
                            throw error
                        }
                        switchFailure = error
                        false
                    }
                    if (!successful) {
                        // The retry itself may have applied the mutation before its response was
                        // lost. Reconcile again before reporting a retryable failure.
                        successful = verifyProfileSwitchState(
                            iccid = iccid,
                            expectedAffinity = switchAffinity,
                            originalFailure = switchFailure,
                        ) == desiredState
                    }
                }
            }
            if (!successful) {
                throw IllegalStateException(
                    appContext.getString(
                        if (enabled) R.string.failure_profile_enable else R.string.failure_profile_disable,
                    ),
                    switchFailure,
                )
            }
            updateProfileState(iccid, enabled)
            refreshAfterProfileSwitch(reconnectFirst = modemRefreshRequested)
            schedulePostSwitchFollowUp(switchAffinity)
        }

    suspend fun deleteProfile(iccid: String): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.DELETE, iccid = iccid, confirmed = true)) { deleteProfileLocal(iccid) }

    private suspend fun deleteProfileLocal(iccid: String) = operationMutex.withLock {
        deleteProfileLocked(iccid)
    }

    private suspend fun deleteProfileLocked(iccid: String) =
        withOperation(LpaOperation.Deleting(iccid)) {
            if (mutationOutcomeRequiresRefresh.get()) {
                throw OutcomeUnverifiedException(
                    titleRes = R.string.failure_lpa_title,
                    message = appContext.getString(R.string.failure_mutation_refresh_required),
                )
            }
            // Deletion is irreversible. Refresh first so the target and the card identity are
            // authoritative, rather than trusting a profile list left by an older session.
            prepareMutationSession()
            val deletionAffinity = currentReaderAffinity()
                ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
            val targetProfile = mutableState.value.profiles.singleOrNull { profile ->
                profile.iccid == iccid
            } ?: throw IllegalStateException(
                appContext.getString(R.string.failure_profile_not_found_on_selected_reader),
            )
            if (requiresDisableBeforeDeletion(targetProfile.state)) {
                disableProfileForDeletion(iccid, deletionAffinity)
            }
            var deletionFailure: Throwable? = null
            var deleted = try {
                requireSession().assistant.deleteProfile(iccid)
            } catch (error: Throwable) {
                if (error is CancellationException) {
                    mutationOutcomeRequiresRefresh.set(true)
                    throw error
                }
                deletionFailure = error
                false
            }
            if (!deleted) {
                val reconciliation = try {
                    reconnectSelectedWithRetry(attempts = 8)
                    classifyProfileDeletionReconciliation(
                        expectedAffinity = deletionAffinity,
                        observedAffinity = currentReaderAffinity(),
                        targetIccid = iccid,
                        profilesAfterReconnect = mutableState.value.profiles
                            .mapTo(hashSetOf(), ProfileInfo::iccid),
                    )
                } catch (error: Throwable) {
                    if (error is CancellationException) {
                        mutationOutcomeRequiresRefresh.set(true)
                        throw error
                    }
                    mutationOutcomeRequiresRefresh.set(true)
                    val cause = deletionFailure?.let { original ->
                        IllegalStateException("The delete response and authoritative refresh both failed", original)
                            .apply { addSuppressed(error) }
                    } ?: error
                    throw OutcomeUnverifiedException(
                        titleRes = R.string.failure_lpa_title,
                        message = appContext.getString(R.string.failure_profile_delete_outcome_unverified),
                        cause = cause,
                    )
                }
                deleted = when (reconciliation) {
                    ProfileDeletionReconciliation.Deleted -> true
                    ProfileDeletionReconciliation.NotDeleted -> false
                    ProfileDeletionReconciliation.ReaderMismatch -> {
                        mutationOutcomeRequiresRefresh.set(true)
                        throw OutcomeUnverifiedException(
                            titleRes = R.string.failure_lpa_title,
                            message = appContext.getString(R.string.failure_profile_delete_outcome_unverified),
                            cause = deletionFailure,
                        )
                    }
                }
            }
            if (!deleted) {
                throw IllegalStateException(
                    appContext.getString(R.string.failure_profile_delete),
                    deletionFailure,
                )
            }
            mutableState.value = mutableState.value.copy(
                profiles = mutableState.value.profiles.filterNot { profile -> profile.iccid == iccid },
            )
            clearProfileMetadataAfterCardMutation(listOf(iccid), "profile deletion")
            if (settings.notificationAfterDelete) processNotificationsSafely("profile deletion")
            refreshAfterMutation("Profile deletion")
        }

    /**
     * SGP.22 only permits deleting a disabled profile. Honor the reader's profile-switch refresh
     * requirement, then verify the disabled state on the original reader and eUICC before delete.
     */
    private suspend fun disableProfileForDeletion(
        iccid: String,
        deletionAffinity: ReaderAffinity,
    ) {
        val refreshRequired = requireSession().requiresProfileSwitchRefresh
        var disableFailure: Throwable? = null
        var disabled = try {
            requireSession().assistant.switchProfile(
                iccid,
                enabled = false,
                refresh = refreshRequired,
            )
        } catch (error: Throwable) {
            if (error is CancellationException) {
                mutationOutcomeRequiresRefresh.set(true)
                throw error
            }
            disableFailure = error
            false
        }
        if (
            shouldReconcileProfileDisableBeforeDeletion(
                requiresProfileSwitchRefresh = refreshRequired,
                disableSucceeded = disabled,
            )
        ) {
            log(
                LogLevel.WARNING,
                "Profile",
                if (refreshRequired) {
                    "The pre-delete disable requested a card refresh; reconnecting to verify card state"
                } else {
                    "The pre-delete disable response was inconclusive; reconnecting to verify card state"
                },
            )
            disabled = verifyProfileSwitchState(
                iccid = iccid,
                expectedAffinity = deletionAffinity,
                originalFailure = disableFailure,
            ) == ProfileState.DISABLED
        }
        if (!disabled) {
            throw IllegalStateException(
                appContext.getString(R.string.failure_profile_disable),
                disableFailure,
            )
        }
        updateProfileState(iccid, enabled = false)
    }

    suspend fun renameProfile(iccid: String, nickname: String): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.RENAME, iccid = iccid, text = nickname)) { renameProfileLocal(iccid, nickname) }

    private suspend fun renameProfileLocal(iccid: String, nickname: String) = operationMutex.withLock {
        renameProfileLocked(iccid, nickname)
    }

    private suspend fun renameProfileLocked(iccid: String, nickname: String) =
        withOperation(LpaOperation.Renaming(iccid)) {
            prepareProfileSwitchSession(iccid)
            val trimmedNickname = nickname.trim()
            requireSession().assistant.setNickname(iccid, trimmedNickname)
            mutableState.value = mutableState.value.copy(
                profiles = mutableState.value.profiles.map { profile ->
                    if (profile.iccid == iccid) profile.copy(nickname = trimmedNickname) else profile
                },
            )
            refreshAfterProfileSwitch(reconnectFirst = false)
        }

    suspend fun downloadProfile(request: DownloadRequest, confirmBeforeInstall: Boolean = true): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.DOWNLOAD, download = request, confirmBeforeInstall = confirmBeforeInstall)) { downloadProfileLocal(request, confirmBeforeInstall) }

    private suspend fun downloadProfileLocal(
        request: DownloadRequest,
        confirmBeforeInstall: Boolean = true,
    ) = operationMutex.withLock {
        downloadProfileLocked(request, confirmBeforeInstall)
    }

    /**
     * Runs a download only while the same reader and physical eUICC that initiated it are still
     * selected. [onReady] executes under [operationMutex] after an authoritative refresh and
     * before any download-side effect, allowing a durable queue to mark the item in flight
     * without opening a reader-switch race or a process-death ambiguity window.
     */
    internal suspend fun downloadProfileBoundToReader(
        request: DownloadRequest,
        expectedAffinity: ReaderAffinity?,
        confirmBeforeInstall: Boolean,
        onReady: suspend () -> Unit = {},
    ): BoundProfileDownloadResult {
        val devices = deviceController.value
        if (devices?.isSelected == true) {
            if (expectedAffinity == null || devices.affinity() != expectedAffinity) {
                publishReaderAffinityFailure(expectedAffinity)
                return BoundProfileDownloadResult.ReaderMismatch
            }
            onReady()
            return BoundProfileDownloadResult.Attempted(devices.execute(DeviceCommand(DeviceAction.DOWNLOAD,
                download = request, confirmBeforeInstall = confirmBeforeInstall), expectedAffinity))
        }
        return operationMutex.withLock {
            val affinityMatches = expectedAffinity != null &&
                verifyReaderAffinityForProvisioning(expectedAffinity)
            if (!affinityMatches) {
                publishReaderAffinityFailure(expectedAffinity)
                return@withLock BoundProfileDownloadResult.ReaderMismatch
            }
            onReady()
            BoundProfileDownloadResult.Attempted(
                downloadProfileLocked(request, confirmBeforeInstall, sessionPrepared = true),
            )
        }
    }

    internal fun selectedReaderAffinitySnapshot(): ReaderAffinity? =
        deviceController.value.let { devices -> if (devices?.isSelected == true) devices.affinity() else currentReaderAffinity() }

    internal fun matchesSelectedReaderAffinity(expectedAffinity: ReaderAffinity): Boolean =
        selectedReaderAffinitySnapshot() == expectedAffinity

    private suspend fun downloadProfileLocked(
        request: DownloadRequest,
        confirmBeforeInstall: Boolean,
        sessionPrepared: Boolean = false,
    ): OperationOutcome {
        downloadCancellationRequested.set(false)
        mutableState.value = mutableState.value.copy(completedProfileDownload = null)
        return try {
            withOperation(LpaOperation.Downloading(DownloadStage.PREPARING)) {
                if (downloadOutcomeRequiresRefresh.get()) {
                    throw OutcomeUnverifiedException(
                        titleRes = R.string.failure_download_title,
                        message = appContext.getString(R.string.failure_download_outcome_unverified),
                    )
                }
                require(request.smdpAddress.isNotBlank()) {
                    appContext.getString(R.string.failure_smdp_address_required)
                }
                require(request.hasRequiredConfirmationCode) {
                    appContext.getString(R.string.failure_confirmation_code_required)
                }
                val downloadJob = currentCoroutineContext()[Job]
                val smdpAddress = normalizeRspServerAddress(request.smdpAddress)
                if (!sessionPrepared) prepareMutationSession()
                if (settings.notificationBeforeDownload) {
                    processNotificationsSafely("profile download preparation")
                }
                var assistant = requireSession().assistant
                val downloadAffinity = currentReaderAffinity()
                    ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
                val profilesBeforeDownload = mutableState.value.profiles.map(ProfileInfo::iccid).toSet()
                val initialFreeMemory = mutableState.value.euiccInfo?.freeNonVolatileMemory
                    ?: try {
                        assistant.euiccInfo2?.freeNvram
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        null
                    }
                var remoteProfile: RemoteProfileInfo? = null
                var latestStage = DownloadStage.PREPARING
                var lastProgressEmitNanos = 0L
                var reconciledInstalledIccid: String? = null
                try {
                    assistant.downloadProfile(
                        ProfileDownloadInput(
                            address = smdpAddress,
                            matchingId = request.matchingId,
                            smdpOid = request.smdpOid,
                            imei = request.imei,
                            confirmationCode = request.confirmationCode?.trim()?.takeIf(String::isNotEmpty),
                        ),
                    ) { stage ->
                    if (
                        downloadCancellationRequested.get() ||
                        downloadJob?.isActive == false ||
                        Thread.currentThread().isInterrupted
                    ) {
                        return@downloadProfile false
                    }
                    val mapped = when (stage) {
                        is ProfileDownloadState.Preparing -> DownloadStage.PREPARING
                        is ProfileDownloadState.Connecting -> DownloadStage.CONNECTING
                        is ProfileDownloadState.Authenticating -> DownloadStage.AUTHENTICATING
                        is ProfileDownloadState.ConfirmingDownload -> DownloadStage.CONFIRMING
                        is ProfileDownloadState.Downloading -> DownloadStage.DOWNLOADING
                        is ProfileDownloadState.Finalizing -> DownloadStage.FINALIZING
                        is ProfileDownloadState.Installing -> DownloadStage.INSTALLING
                    }
                    latestStage = mapped
                    val metadata = (stage as? ProfileDownloadState.ConfirmingDownload)?.metadata
                    val installProgress = stage as? ProfileDownloadState.Installing
                    if (metadata != null) remoteProfile = metadata
                    if (confirmBeforeInstall && stage is ProfileDownloadState.ConfirmingDownload) {
                        val decision = CompletableFuture<Boolean>()
                        synchronized(downloadDecisionLock) {
                            pendingDownloadDecision = decision
                        }
                        val cancellationHandle = downloadJob?.invokeOnCompletion {
                            decision.complete(false)
                        }
                        mutableState.value = mutableState.value.copy(
                            operation = LpaOperation.Downloading(mapped, metadata?.name),
                            pendingProfileDownload = metadata?.toPreview(
                                request,
                                initialFreeMemory,
                        ) ?: request.toPreview(
                            initialFreeMemory,
                            appContext.getString(R.string.profile_default_name),
                        ),
                        )
                        val confirmed = try {
                            runCatching(decision::get).getOrDefault(false)
                        } finally {
                            cancellationHandle?.dispose()
                            synchronized(downloadDecisionLock) {
                                if (pendingDownloadDecision === decision) pendingDownloadDecision = null
                            }
                        }
                        if (!confirmed) {
                            mutableState.value = mutableState.value.copy(pendingProfileDownload = null)
                        }
                        confirmed
                    } else {
                        val nowNanos = System.nanoTime()
                        val shouldEmit = installProgress == null ||
                            installProgress.sentBytes == 0L ||
                            installProgress.sentBytes >= installProgress.totalBytes ||
                            nowNanos - lastProgressEmitNanos >= 50_000_000L
                        if (shouldEmit) {
                            lastProgressEmitNanos = nowNanos
                            mutableState.value = mutableState.value.copy(
                                operation = LpaOperation.Downloading(
                                    stage = mapped,
                                    profileName = metadata?.name ?: remoteProfile?.name,
                                    sentBytes = installProgress?.sentBytes,
                                    totalBytes = installProgress?.totalBytes,
                                ),
                            )
                        }
                        true
                    }
                    }
                } catch (error: Throwable) {
                    val installMayHaveCompleted = latestStage == DownloadStage.FINALIZING ||
                        latestStage == DownloadStage.INSTALLING
                    if (error is CancellationException) {
                        if (installMayHaveCompleted) downloadOutcomeRequiresRefresh.set(true)
                        throw error
                    }
                    if (!installMayHaveCompleted) throw error
                    when (
                        val reconciliation = reconcileDownloadedProfile(
                            expectedAffinity = downloadAffinity,
                            profilesBeforeDownload = profilesBeforeDownload,
                            expectedIccid = remoteProfile?.iccid,
                        )
                    ) {
                        is DownloadReconciliation.Installed -> {
                            reconciledInstalledIccid = reconciliation.iccid
                            assistant = requireSession().assistant
                            log(
                                LogLevel.WARNING,
                                "Profile download",
                                "The final response was lost, but an authoritative refresh confirmed installation",
                            )
                        }
                        DownloadReconciliation.NotInstalled -> throw error
                        DownloadReconciliation.Unverified -> {
                            downloadOutcomeRequiresRefresh.set(true)
                            throw OutcomeUnverifiedException(
                                titleRes = R.string.failure_download_title,
                                message = appContext.getString(R.string.failure_download_outcome_unverified),
                                cause = error,
                            )
                        }
                    }
                }
                if (settings.notificationAfterDownload) processNotificationsSafely("profile download")
                refreshAfterMutation("Profile download", guardFutureDownloads = true)
                val installedIccid = reconciledInstalledIccid ?: remoteProfile
                    ?.iccid
                    ?.takeIf(String::isNotBlank)
                    ?: mutableState.value.profiles
                        .firstOrNull { it.iccid !in profilesBeforeDownload }
                        ?.iccid
                val finalFreeMemory = mutableState.value.euiccInfo?.freeNonVolatileMemory
                val installedBytes = if (initialFreeMemory != null && finalFreeMemory != null) {
                    (initialFreeMemory - finalFreeMemory).toLong().takeIf { it > 0 }
                } else {
                    null
                }
                if (installedIccid != null) {
                    try {
                        metadataStore.setCloudData(
                            iccid = installedIccid,
                            smdpAddress = smdpAddress,
                            installedBytes = installedBytes,
                            eid = mutableState.value.euiccInfo?.eid,
                        )
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        log(
                            LogLevel.WARNING,
                            "Nekoko Cloud",
                            "The profile was installed, but its measured size could not be saved",
                        )
                    }
                }
                if (confirmBeforeInstall) {
                    val previewProfile = mutableState.value.pendingProfileDownload?.profile
                        ?: remoteProfile?.toPreview(request, initialFreeMemory)?.profile
                        ?: request.toPreview(
                            initialFreeMemory,
                            appContext.getString(R.string.profile_default_name),
                        ).profile
                    val installedProfile = installedIccid
                        ?.let { iccid -> mutableState.value.profiles.firstOrNull { it.iccid == iccid } }
                        ?: previewProfile.copy(iccid = installedIccid ?: previewProfile.iccid)
                    mutableState.value = mutableState.value.copy(
                        pendingProfileDownload = null,
                        completedProfileDownload = ProfileDownloadResult(
                            profile = installedProfile,
                            installedBytes = installedBytes,
                            freeNonVolatileMemory = finalFreeMemory,
                        ),
                    )
                }
            }
        } finally {
            downloadCancellationRequested.set(false)
            synchronized(downloadDecisionLock) {
                pendingDownloadDecision = null
            }
            if (confirmBeforeInstall && mutableState.value.completedProfileDownload == null) {
                mutableState.value = mutableState.value.copy(pendingProfileDownload = null)
            }
        }
    }

    suspend fun processNotification(sequenceNumber: Long): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.PROCESS_NOTIFICATION, number = sequenceNumber)) { processNotificationLocal(sequenceNumber) }

    private suspend fun processNotificationLocal(sequenceNumber: Long) = operationMutex.withLock {
        processNotificationLocked(sequenceNumber)
    }

    private suspend fun processNotificationLocked(sequenceNumber: Long) =
        withOperation(LpaOperation.ProcessingNotification(sequenceNumber), activity = R.string.logs_send) {
            prepareNotificationSession()
            val assistant = requireSession().assistant
            val notification = mutableState.value.notifications
                .firstOrNull { it.sequenceNumber == sequenceNumber }
                ?.withCapturedPayload(assistant)
            val sent = try {
                deliverNotification(assistant, sequenceNumber, notification)
            } catch (error: Throwable) {
                recordNotificationOutcomeSafely(
                    action = NotificationHistoryAction.SEND,
                    status = NotificationHistoryStatus.FAILED,
                    trigger = NotificationHistoryTrigger.MANUAL,
                    operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                    endpointAddress = notification?.address,
                    notification = notification,
                    failureCode = "exception",
                )
                throw error
            }
            recordNotificationOutcomeSafely(
                action = NotificationHistoryAction.SEND,
                status = if (sent) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                trigger = NotificationHistoryTrigger.MANUAL,
                operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                endpointAddress = notification?.address,
                notification = notification,
                failureCode = if (sent) null else "rejected",
            )
            check(sent) { appContext.getString(R.string.failure_notification_send) }
            if (settings.notificationAutoRemove) {
                val removed = try {
                    assistant.deleteNotification(sequenceNumber)
                } catch (error: Throwable) {
                    recordNotificationOutcomeSafely(
                        action = NotificationHistoryAction.DELETE,
                        status = NotificationHistoryStatus.FAILED,
                        trigger = NotificationHistoryTrigger.MANUAL,
                        operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                        endpointAddress = notification?.address,
                        notification = notification,
                        failureCode = "exception",
                    )
                    throw error
                }
                recordNotificationOutcomeSafely(
                    action = NotificationHistoryAction.DELETE,
                    status = if (removed) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                    trigger = NotificationHistoryTrigger.MANUAL,
                    operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                    endpointAddress = notification?.address,
                    notification = notification,
                    failureCode = if (removed) null else "rejected",
                )
                check(removed) { appContext.getString(R.string.failure_notification_sent_remove) }
                removeNotification(sequenceNumber)
            }
            refreshNotificationsSafely("Notification processing")
        }

    suspend fun deleteNotification(sequenceNumber: Long): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.DELETE_NOTIFICATION, number = sequenceNumber, confirmed = true)) { deleteNotificationLocal(sequenceNumber) }

    private suspend fun deleteNotificationLocal(sequenceNumber: Long) = operationMutex.withLock {
        deleteNotificationLocked(sequenceNumber)
    }

    private suspend fun deleteNotificationLocked(sequenceNumber: Long) =
        withOperation(LpaOperation.ProcessingNotification(sequenceNumber), activity = R.string.logs_remove) {
            prepareNotificationSession()
            val notification = mutableState.value.notifications
                .firstOrNull { it.sequenceNumber == sequenceNumber }
                ?.withCapturedPayload(requireSession().assistant)
            val removed = try {
                requireSession().assistant.deleteNotification(sequenceNumber)
            } catch (error: Throwable) {
                recordNotificationOutcomeSafely(
                    action = NotificationHistoryAction.DELETE,
                    status = NotificationHistoryStatus.FAILED,
                    trigger = NotificationHistoryTrigger.MANUAL,
                    operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                    endpointAddress = notification?.address,
                    notification = notification,
                    failureCode = "exception",
                )
                throw error
            }
            recordNotificationOutcomeSafely(
                action = NotificationHistoryAction.DELETE,
                status = if (removed) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                trigger = NotificationHistoryTrigger.MANUAL,
                operation = notification?.operation ?: NotificationOperation.UNKNOWN,
                endpointAddress = notification?.address,
                notification = notification,
                failureCode = if (removed) null else "rejected",
            )
            check(removed) { appContext.getString(R.string.failure_notification_remove) }
            removeNotification(sequenceNumber)
            refreshNotificationsSafely("Notification removal")
        }

    /**
     * Re-sends a notification from history. New history entries carry the signed payload and can
     * therefore be sent after the eUICC has removed the notification. Legacy entries fall back to
     * the card's pending sequence when it is still present.
     */
    suspend fun resendNotification(entry: NotificationHistoryEntry): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.RESEND_NOTIFICATION, history = entry)) { resendNotificationLocal(entry) }

    private suspend fun resendNotificationLocal(entry: NotificationHistoryEntry) =
        operationMutex.withLock {
            resendNotificationLocked(entry)
        }

    private suspend fun resendNotificationLocked(entry: NotificationHistoryEntry): OperationOutcome {
        val sequenceNumber = entry.sequenceNumber
            ?: throw IllegalStateException(appContext.getString(R.string.failure_notification_resend_unavailable))
        return withOperation(LpaOperation.ProcessingNotification(sequenceNumber), activity = R.string.notification_history_option_resend) {
                val payload = entry.pendingNotificationPayload
                if (payload != null) {
                    prepareOperationSession()
                } else {
                    prepareNotificationSession()
                }
                val assistant = requireSession().assistant
                val pending = if (payload == null) {
                    mutableState.value.notifications.firstOrNull { notification ->
                        notification.sequenceNumber == sequenceNumber &&
                            (entry.iccid.isNullOrBlank() || notification.iccid == entry.iccid)
                    }
                } else {
                    null
                }
                val operation = notificationHistoryOperation(entry.notificationOperation)
                val rawAddress = entry.endpointHost
                    ?: entry.notificationAddress?.removePrefix("https://")?.removePrefix("http://")
                    ?: pending?.address
                val serverAddress = rawAddress
                    ?.let { candidate -> runCatching { normalizeRspServerAddress(candidate) }.getOrNull() }
                val notification = pending?.withCapturedPayload(assistant)
                    ?: LpaNotification(
                        sequenceNumber = sequenceNumber,
                        operation = operation,
                        address = serverAddress.orEmpty(),
                        iccid = entry.iccid.orEmpty(),
                        pendingNotificationPayload = payload,
                    )
                val sent = try {
                    when {
                        payload != null -> {
                            check(serverAddress != null) {
                                appContext.getString(R.string.failure_notification_resend_no_address)
                            }
                            assistant.replayNotification(serverAddress, payload)
                        }
                        pending != null -> deliverNotification(assistant, sequenceNumber, notification)
                        else -> throw IllegalStateException(
                            appContext.getString(R.string.failure_notification_resend_unavailable),
                        )
                    }
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    recordNotificationOutcomeSafely(
                        action = NotificationHistoryAction.SEND,
                        status = NotificationHistoryStatus.FAILED,
                        trigger = NotificationHistoryTrigger.MANUAL,
                        operation = operation,
                        endpointAddress = serverAddress ?: notification.address,
                        notification = notification,
                        failureCode = "exception",
                    )
                    throw error
                }
                recordNotificationOutcomeSafely(
                    action = NotificationHistoryAction.SEND,
                    status = if (sent) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                    trigger = NotificationHistoryTrigger.MANUAL,
                    operation = operation,
                    endpointAddress = serverAddress ?: notification.address,
                    notification = notification,
                    failureCode = if (sent) null else "rejected",
                )
                check(sent) { appContext.getString(R.string.failure_notification_send) }
            }
        }

    suspend fun resetEuiccMemory(): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.RESET, confirmed = true)) { resetEuiccMemoryLocal() }

    private suspend fun resetEuiccMemoryLocal() = operationMutex.withLock {
        resetEuiccMemoryLocked()
    }

    private suspend fun resetEuiccMemoryLocked() =
        withOperation(LpaOperation.Resetting(appContext.getString(R.string.operation_resetting_memory))) {
            if (mutationOutcomeRequiresRefresh.get()) {
                throw OutcomeUnverifiedException(
                    titleRes = R.string.failure_lpa_title,
                    message = appContext.getString(R.string.failure_mutation_refresh_required),
                )
            }
            prepareMutationSession()
            val resetAffinity = currentReaderAffinity()
                ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
            val affectedIccids = mutableState.value.profiles.map(ProfileInfo::iccid)
            val affectedEid = resetAffinity.eid
            var resetFailure: Throwable? = null
            var reconciledReset = false
            val resetReportedSuccess = try {
                requireSession().assistant.euiccMemoryReset()
            } catch (error: Throwable) {
                if (error is CancellationException) {
                    mutationOutcomeRequiresRefresh.set(true)
                    throw error
                }
                resetFailure = error
                false
            }
            if (!resetReportedSuccess) {
                val reconciliation = try {
                    reconnectSelectedWithRetry(attempts = 8)
                    classifyMemoryResetReconciliation(
                        expectedAffinity = resetAffinity,
                        observedAffinity = currentReaderAffinity(),
                        affectedIccids = affectedIccids.toSet(),
                        profilesAfterReconnect = mutableState.value.profiles
                            .mapTo(hashSetOf(), ProfileInfo::iccid),
                    )
                } catch (error: Throwable) {
                    if (error is CancellationException) {
                        markReconciliationCancelled(ReconciliationOperation.MEMORY_RESET)
                        throw error
                    }
                    mutationOutcomeRequiresRefresh.set(true)
                    val cause = resetFailure?.let { original ->
                        IllegalStateException("The reset response and authoritative refresh both failed", original)
                            .apply { addSuppressed(error) }
                    } ?: error
                    throw OutcomeUnverifiedException(
                        titleRes = R.string.failure_lpa_title,
                        message = appContext.getString(R.string.failure_memory_reset_outcome_unverified),
                        cause = cause,
                    )
                }
                if (reconciliation != MemoryResetReconciliation.Reset) {
                    mutationOutcomeRequiresRefresh.set(true)
                    throw OutcomeUnverifiedException(
                        titleRes = R.string.failure_lpa_title,
                        message = appContext.getString(R.string.failure_memory_reset_outcome_unverified),
                        cause = resetFailure,
                    )
                }
                reconciledReset = true
            }
            mutableState.value = mutableState.value.copy(
                profiles = emptyList(),
                notifications = emptyList(),
            )
            clearEuiccMetadataAfterReset(affectedEid, affectedIccids)
            refreshAfterMutation("eUICC memory reset", reconnectFirst = !reconciledReset)
        }

    suspend fun setDefaultSmdpAddress(address: String): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.SET_SMDP, text = address)) { setDefaultSmdpAddressLocal(address) }

    private suspend fun setDefaultSmdpAddressLocal(address: String) = operationMutex.withLock {
        setDefaultSmdpAddressLocked(address)
    }

    private suspend fun setDefaultSmdpAddressLocked(address: String) =
        withOperation(
            LpaOperation.Refreshing(appContext.getString(R.string.operation_updating_default_smdp)),
            activity = R.string.euicc_default_smdp_dialog,
        ) {
            prepareMutationSession()
            val normalized = normalizeRspServerAddress(address)
            check(requireSession().assistant.setDefaultSmdpAddress(normalized)) {
                appContext.getString(R.string.failure_default_smdp_rejected)
            }
            refreshAfterMutation("Default SM-DP+ address update")
        }

    suspend fun discoverProfiles(smdsAddress: String? = null): OperationOutcome =
        remoteOrLocal(DeviceCommand(DeviceAction.DISCOVER, text = smdsAddress)) { discoverProfilesLocal(smdsAddress) }

    private suspend fun discoverProfilesLocal(smdsAddress: String? = null) = operationMutex.withLock {
        discoverProfilesLocked(smdsAddress)
    }

    private suspend fun discoverProfilesLocked(smdsAddress: String? = null) =
        withOperation(
            LpaOperation.Refreshing(appContext.getString(R.string.operation_discovering_profiles)),
            activity = R.string.euicc_discover_profiles,
        ) {
            prepareOperationSession()
            val cachedAddress = smdsAddress
                ?.takeIf(String::isNotBlank)
                ?: mutableState.value.euiccInfo?.rootSmdsAddress?.takeIf(String::isNotBlank)
            val assistant = requireSession().assistant
            val configuredAddress = cachedAddress
                ?: assistant.euiccConfiguredAddresses?.rootDsAddress?.takeIf(String::isNotBlank)
            val normalized = normalizeRspServerAddress(configuredAddress.orEmpty())
            val imei = settings.imei.trim().takeIf(String::isNotEmpty)
            val discovered = assistant
                .discoverSmdpAddresses(normalized, imei)
                .map(::normalizeRspServerAddress)
                .distinct()
            mutableState.value = mutableState.value.copy(discoveredSmdpAddresses = discovered)
        }

    suspend fun disconnectSession(): OperationOutcome {
        val devices = deviceController.value
        if (devices?.isSelected == true) {
            cancelDeferredCardFollowUp()
            // Disconnecting a remote reader leaves no reader selected, not the local reader that
            // was selected before it.
            return operationMutex.withLock {
                val released = withContext(ioDispatcher) { devices.deselect(::clearSelectedReaderLocked) }
                if (released) OperationOutcome.Success else remoteOperationRunning(devices)
            }
        }
        cancelProfileDownload()
        cancelDeferredCardFollowUp()
        return operationMutex.withLock {
            withOperation(
                LpaOperation.Refreshing(appContext.getString(R.string.operation_disconnecting_reader)),
                activity = R.string.reader_disconnect,
            ) {
                clearSelectedReaderLocked()
            }
        }
    }

    private fun clearSelectedReaderLocked() {
        selectedReaderTargetId = null
        closeSession()
        mutableState.value = mutableState.value.copy(
            selectedReaderId = null,
            profiles = emptyList(),
            notifications = emptyList(),
            euiccInfo = null,
            pendingProfileDownload = null,
            completedProfileDownload = null,
            discoveredSmdpAddresses = emptyList(),
            readerSnapshotPendingRefresh = false,
        )
    }

    private fun disconnectReadersForStateReplacementLocked() {
        cancelProfileDownload()
        cancelDeferredCardFollowUp()
        selectedReaderTargetId = null
        closeSession()
        endpointById.clear()
        synchronized(readerSnapshots) { readerSnapshots.clear() }
        mutableState.value = mutableState.value.copy(
            readers = emptyList(),
            selectedReaderId = null,
            profiles = emptyList(),
            notifications = emptyList(),
            euiccInfo = null,
            pendingProfileDownload = null,
            completedProfileDownload = null,
            discoveredSmdpAddresses = emptyList(),
            initialized = false,
            readerSnapshotPendingRefresh = false,
        )
    }

    fun clearFailure() {
        deviceController.value?.clearFailure()
        mutableState.value = mutableState.value.copy(failure = null)
    }

    fun clearProfileDownloadResult() {
        deviceController.value?.clearDownloadResult()
        mutableState.value = mutableState.value.copy(completedProfileDownload = null)
    }

    fun requiresAuthoritativeRefreshBeforeDownload(): Boolean = deviceController.value.let { devices ->
        if (devices?.isSelected == true) devices.needsRefresh else downloadOutcomeRequiresRefresh.get()
    }

    fun confirmProfileDownload() {
        val devices = deviceController.value
        if (devices?.isSelected == true) devices.decideDownload(true) else resolvePendingProfileDownload(true)
    }

    fun cancelProfileDownload() {
        val devices = deviceController.value
        if (devices?.isSelected == true) { devices.decideDownload(false); return }
        downloadCancellationRequested.set(true)
        resolvePendingProfileDownload(false)
    }

    private fun resolvePendingProfileDownload(confirmed: Boolean) {
        val decision = synchronized(downloadDecisionLock) { pendingDownloadDecision }
        decision?.complete(confirmed)
    }

    private suspend fun connectInternal(
        endpoint: ReaderEndpoint,
        refreshScope: SessionRefreshScope = SessionRefreshScope.FULL,
        presentedReconnect: Boolean? = null,
    ) = withContext(ioDispatcher) {
        beforeLocalHardwareAccess?.invoke()
        val reconnectingSelectedReader = presentedReconnect ?: presentConnectionTarget(endpoint)
        var opened: LpaSession? = null
        try {
            opened = LpaSessionFactory.open(endpoint, settings, verboseLoggingEnabled)
            session = opened
            when (refreshScope) {
                // Configured SM-DP+/SM-DS addresses are useful metadata, but they are not needed
                // to publish the reader, EID, or profile list. Read them after the connection has
                // become usable so the extra ES10a APDU is outside the reader-open critical path.
                SessionRefreshScope.FULL -> refreshInternal(
                    readConfiguredAddresses = false,
                    readNotifications = false,
                    refreshEuiccInfo2 = false,
                )
                SessionRefreshScope.PROFILE_SWITCH_STATE -> refreshProfileSwitchStateInternal()
            }
            selectedReaderTargetId = endpoint.info.id
            mutableState.value = mutableState.value.copy(
                selectedReaderId = endpoint.info.id,
                readerSnapshotPendingRefresh = false,
            )
            cacheReaderSnapshot(endpoint.info.id, mutableState.value)
            if (refreshScope == SessionRefreshScope.FULL) {
                currentReaderAffinity()?.let(::scheduleInitialEuiccMetadataRefresh)
                currentReaderAffinity()?.let(::scheduleInitialNotificationRefresh)
            }
            // Explicit connections are recorded by withOperation. Include automatic
            // connections and reconnects too, without storing the reader name or ID.
            if (mutableState.value.operation !is LpaOperation.Connecting) {
                log(LogLevel.INFO, appContext.getString(R.string.common_connected),
                    "${endpoint.info.kind.displayName()}, ${profileCounts()}")
            }
        } catch (error: Throwable) {
            if (session === opened) session = null
            opened?.close()
            val hasCachedCard = mutableState.value.selectedReaderId == endpoint.info.id &&
                mutableState.value.euiccInfo != null
            if (!reconnectingSelectedReader && !hasCachedCard) {
                mutableState.value = mutableState.value.copy(
                    selectedReaderId = null,
                    profiles = emptyList(),
                    notifications = emptyList(),
                    euiccInfo = null,
                    discoveredSmdpAddresses = emptyList(),
                    readerSnapshotPendingRefresh = false,
                )
            } else {
                mutableState.value = mutableState.value.copy(readerSnapshotPendingRefresh = true)
            }
            throw error
        }
    }

    /**
     * Closes the current session and shows [endpoint]'s cached card, or no card, while its session
     * opens. Returns whether [endpoint] was already the selected reader.
     */
    private fun presentConnectionTarget(endpoint: ReaderEndpoint): Boolean {
        val stateBeforeConnection = mutableState.value
        val reconnectingSelectedReader = stateBeforeConnection.selectedReaderId == endpoint.info.id
        if (
            stateBeforeConnection.selectedReaderId != null &&
            stateBeforeConnection.euiccInfo != null &&
            !stateBeforeConnection.readerSnapshotPendingRefresh
        ) {
            cacheReaderSnapshot(stateBeforeConnection.selectedReaderId, stateBeforeConnection)
        }
        val cachedTargetSnapshot = synchronized(readerSnapshots) { readerSnapshots[endpoint.info.id] }
        closeSession()
        if (cachedTargetSnapshot != null) {
            // A target-bound snapshot can be shown safely while its new session is opened. It
            // never combines the previous reader ID with another card's profiles or EID.
            mutableState.value = mutableState.value.withReaderSnapshot(
                readerId = endpoint.info.id,
                snapshot = cachedTargetSnapshot,
            )
        } else if (!reconnectingSelectedReader) {
            mutableState.value = mutableState.value.copy(
                selectedReaderId = null,
                profiles = emptyList(),
                notifications = emptyList(),
                euiccInfo = null,
                discoveredSmdpAddresses = emptyList(),
                readerSnapshotPendingRefresh = false,
            )
        }
        return reconnectingSelectedReader
    }

    private fun cacheReaderSnapshot(readerId: String, state: LpaRepositoryState) {
        val euiccInfo = state.euiccInfo ?: return
        val snapshot = ReaderSnapshot(
            profiles = state.profiles,
            notifications = state.notifications,
            euiccInfo = euiccInfo,
            discoveredSmdpAddresses = state.discoveredSmdpAddresses,
        )
        // Also read outside operationMutex, to preview a reader choice.
        synchronized(readerSnapshots) { readerSnapshots[readerId] = snapshot }
    }

    /**
     * Loads provisioning addresses after a reader connection has published its profile snapshot.
     * This is intentionally best-effort: opening the reader must not wait for optional metadata.
     */
    private fun scheduleInitialEuiccMetadataRefresh(expectedAffinity: ReaderAffinity) {
        val job = backgroundScope.launch {
            delay(InitialEuiccMetadataDelayMillis)
            if (!operationMutex.tryLock()) return@launch
            try {
                if (currentReaderAffinity() != expectedAffinity) return@launch
                refreshEuiccMetadataSafely("reader connection")
            } finally {
                operationMutex.unlock()
            }
        }
        initialEuiccMetadataJob.getAndSet(job)?.cancel()
        job.invokeOnCompletion {
            initialEuiccMetadataJob.compareAndSet(job, null)
        }
    }

    /**
     * Notification inventory and delivery are deliberately deferred until the reader connection
     * has published its profiles. Neither the extra card command nor optional HTTPS/history work
     * belongs on the profile-page critical path.
     */
    private fun scheduleInitialNotificationRefresh(expectedAffinity: ReaderAffinity) {
        val job = backgroundScope.launch {
            delay(InitialNotificationDelayMillis)
            if (!operationMutex.tryLock()) return@launch
            try {
                if (currentReaderAffinity() != expectedAffinity) return@launch
                refreshNotificationsSafely("reader connection")
                // A reader switch cancels this job and waits for the mutex; stop between commands.
                ensureActive()
                if (
                    currentReaderAffinity() == expectedAffinity &&
                    shouldScheduleInitialNotificationDelivery(
                        notificationInitialLoad = settings.notificationInitialLoad,
                        notificationAutoSend = settings.notificationAutoSend,
                        pendingNotificationCount = mutableState.value.notifications.size,
                    ) &&
                    shouldAttemptInitialNotificationDelivery(
                        notificationAutoSend = settings.notificationAutoSend,
                        hasValidatedInternet = hasValidatedInternet(),
                    )
                ) {
                    val notificationsChanged = processNotificationsSafely("reader connection")
                    if (notificationsChanged && currentReaderAffinity() == expectedAffinity) {
                        refreshNotificationsSafely("reader connection")
                    }
                }
            } finally {
                operationMutex.unlock()
            }
        }
        initialNotificationJob.getAndSet(job)?.cancel()
        job.invokeOnCompletion {
            initialNotificationJob.compareAndSet(job, null)
        }
    }

    /**
     * Publishes the switched profile list first, then enriches eUICC metadata and optionally
     * delivers notifications without holding the switch operation or its UI state.
     */
    private fun schedulePostSwitchFollowUp(expectedAffinity: ReaderAffinity) {
        val job = backgroundScope.launch {
            delay(PostSwitchFollowUpDelayMillis)
            // This job is created while setProfileEnabled still owns the mutex. Waiting here is
            // required: a slow reader refresh must delay the follow-up, not make it disappear.
            operationMutex.withLock {
                if (currentReaderAffinity() != expectedAffinity) return@withLock
                refreshEuiccMetadataSafely("profile switch")
                if (
                    shouldAttemptPostSwitchNotificationDelivery(
                        notificationAfterSwitch = settings.notificationAfterSwitch,
                        notificationAutoSend = settings.notificationAutoSend,
                        hasValidatedInternet = hasValidatedInternet(),
                    )
                ) {
                    processNotificationsSafely("profile switch")
                }
                if (
                    settings.notificationAfterSwitch &&
                    currentReaderAffinity() == expectedAffinity
                ) {
                    refreshNotificationsSafely("profile switch")
                }
            }
        }
        postSwitchFollowUpJob.getAndSet(job)?.cancel()
        job.invokeOnCompletion {
            postSwitchFollowUpJob.compareAndSet(job, null)
        }
    }

    private fun cancelInitialNotificationRefresh() {
        initialNotificationJob.getAndSet(null)?.cancel()
    }

    private fun cancelInitialEuiccMetadataRefresh() {
        initialEuiccMetadataJob.getAndSet(null)?.cancel()
    }

    private fun cancelPostSwitchFollowUp() {
        postSwitchFollowUpJob.getAndSet(null)?.cancel()
    }

    private fun cancelDeferredCardRefreshes() {
        cancelInitialNotificationRefresh()
        cancelInitialEuiccMetadataRefresh()
    }

    private fun cancelDeferredCardFollowUp() {
        cancelDeferredCardRefreshes()
        cancelPostSwitchFollowUp()
    }

    private suspend fun reconnectSelected() {
        val selectedId = mutableState.value.selectedReaderId
            ?: selectedReaderTargetId
            ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
        val endpoint = endpointById[selectedId]
            ?: throw IllegalStateException(appContext.getString(R.string.failure_selected_reader_unavailable))
        connectInternal(endpoint)
    }

    private suspend fun reconnectSelectedWithRetry(
        attempts: Int = 5,
        refreshScope: SessionRefreshScope = SessionRefreshScope.FULL,
    ) {
        require(attempts > 0)
        val selectedId = mutableState.value.selectedReaderId
            ?: selectedReaderTargetId
            ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
        val endpoint = endpointById[selectedId]
            ?: throw IllegalStateException(appContext.getString(R.string.failure_selected_reader_unavailable))
        var lastFailure: Throwable? = null
        repeat(attempts) { attempt ->
            try {
                connectInternal(endpoint, refreshScope)
                return
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                lastFailure = error
                if (attempt < attempts - 1) delay(300L * (attempt + 1))
            }
        }
        throw IllegalStateException(appContext.getString(R.string.failure_reconnect), lastFailure)
    }

    private suspend fun reconcileDownloadedProfile(
        expectedAffinity: ReaderAffinity,
        profilesBeforeDownload: Set<String>,
        expectedIccid: String?,
    ): DownloadReconciliation {
        try {
            reconnectSelectedWithRetry(attempts = 8)
        } catch (error: Throwable) {
            if (error is CancellationException) {
                markReconciliationCancelled(ReconciliationOperation.PROFILE_DOWNLOAD)
                throw error
            }
            return DownloadReconciliation.Unverified
        }
        return classifyDownloadReconciliation(
            expectedAffinity = expectedAffinity,
            observedAffinity = currentReaderAffinity(),
            profilesBeforeDownload = profilesBeforeDownload,
            profilesAfterReconnect = mutableState.value.profiles.mapTo(hashSetOf(), ProfileInfo::iccid),
            expectedIccid = expectedIccid,
        )
    }

    private suspend fun prepareOperationSession() {
        if (session == null) reconnectSelectedWithRetry(attempts = 3)
    }

    /**
     * Proves that a live session still points at the eUICC whose profile list is on screen without
     * paying for a complete card inventory before every switch. If the session has gone stale we
     * retain the full reconnect fallback; if the EID changed, refresh the UI but never send the
     * command to the replacement card.
     */
    private suspend fun prepareProfileSwitchSession(iccid: String): ReaderAffinity {
        val expectedAffinity = currentReaderAffinity()
        var lightweightIdentityRead = false
        val observedAffinity = when {
            session == null -> {
                reconnectSelectedWithRetry(attempts = 3)
                currentReaderAffinity()
            }
            expectedAffinity == null -> {
                refreshInternal()
                currentReaderAffinity()
            }
            else -> {
                try {
                    val readerId = mutableState.value.selectedReaderId
                        ?.takeIf(String::isNotBlank)
                        ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))
                    val eid = requireSession().assistant.eID.takeIf(String::isNotBlank)
                        ?: throw IllegalStateException("The eUICC returned an empty EID")
                    lightweightIdentityRead = true
                    ReaderAffinity(readerId = readerId, eid = eid)
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    reconnectSelectedWithRetry(attempts = 3)
                    currentReaderAffinity()
                }
            }
        }

        val affinity = when (
            val preflight = classifyProfileSwitchPreflight(expectedAffinity, observedAffinity)
        ) {
            is ProfileSwitchPreflight.Ready -> preflight.affinity
            ProfileSwitchPreflight.ReaderMismatch -> {
                var refreshFailure: Throwable? = null
                if (lightweightIdentityRead) {
                    try {
                        refreshInternal()
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        refreshFailure = error
                    }
                }
                log(
                    LogLevel.WARNING,
                    "Profile",
                    "The selected eUICC changed before the profile switch; the command was not sent",
                )
                throw IllegalStateException(
                    appContext.getString(R.string.failure_selected_euicc_changed),
                    refreshFailure,
                )
            }
            ProfileSwitchPreflight.Unverified -> throw IllegalStateException(
                appContext.getString(R.string.failure_selected_reader_unavailable),
            )
        }
        check(mutableState.value.profiles.any { profile -> profile.iccid == iccid }) {
            appContext.getString(R.string.failure_profile_not_found_on_selected_reader)
        }
        return affinity
    }

    /**
     * Establishes authoritative state immediately before a card-changing command. A live
     * transport is not sufficient: a removable card may have changed since the previous read.
     */
    /**
     * Verifies card identity and refreshes only notifications before a notification command,
     * avoiding a full profile-and-icon inventory.
     */
    private suspend fun prepareNotificationSession() {
        val expectedAffinity = currentReaderAffinity()
        if (session == null || expectedAffinity == null) {
            prepareMutationSession()
            return
        }
        val eid = try {
            requireSession().assistant.eID.takeIf(String::isNotBlank)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            null
        }
        if (eid == null) {
            reconnectSelectedWithRetry(attempts = 3)
            return
        }
        if (eid != expectedAffinity.eid) {
            refreshInternal()
            throw IllegalStateException(appContext.getString(R.string.failure_selected_euicc_changed))
        }
        refreshNotificationsInternal()
    }

    private fun deliverNotification(
        assistant: LocalProfileAssistant,
        sequenceNumber: Long,
        notification: LpaNotification?,
    ): Boolean {
        val payload = notification?.pendingNotificationPayload
        val address = notification?.address?.takeIf(String::isNotBlank)
        return if (payload != null && address != null) {
            assistant.replayNotification(address, payload)
        } else {
            assistant.handleNotification(sequenceNumber)
        }
    }

    private suspend fun prepareMutationSession() {
        if (session == null) {
            reconnectSelectedWithRetry(attempts = 3)
        } else {
            refreshInternal()
        }
    }

    private fun currentReaderAffinity(): ReaderAffinity? {
        val snapshot = mutableState.value
        val readerId = snapshot.selectedReaderId?.takeIf(String::isNotBlank) ?: return null
        val eid = snapshot.euiccInfo?.eid?.takeIf(String::isNotBlank) ?: return null
        return ReaderAffinity(readerId = readerId, eid = eid)
    }

    private fun markReconciliationCancelled(operation: ReconciliationOperation) {
        val requirements = reconciliationCancellationRequirements(operation)
        if (requirements.mutationRefreshRequired) mutationOutcomeRequiresRefresh.set(true)
        if (requirements.downloadRefreshRequired) downloadOutcomeRequiresRefresh.set(true)
    }

    private suspend fun verifyReaderAffinityForProvisioning(expected: ReaderAffinity): Boolean {
        // Never probe or reconnect a different selected reader merely to discover its EID.
        if (mutableState.value.selectedReaderId != expected.readerId) return false
        try {
            if (session == null) {
                reconnectSelectedWithRetry(attempts = 3)
            } else {
                try {
                    refreshInternal()
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    reconnectSelectedWithRetry(attempts = 3)
                }
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            log(
                LogLevel.WARNING,
                "Provisioning",
                "The batch-bound eUICC could not be refreshed before download",
            )
            return false
        }
        return currentReaderAffinity() == expected
    }

    private fun publishReaderAffinityFailure(expected: ReaderAffinity?) {
        val failure = OperationFailure(
            title = appContext.getString(R.string.failure_download_title),
            message = appContext.getString(
                if (expected == null) {
                    R.string.failure_select_reader
                } else {
                    R.string.failure_selected_reader_unavailable
                },
            ),
        )
        log(LogLevel.ERROR, failure.title, failure.message)
        val devices = deviceController.value
        if (devices?.isSelected == true) {
            devices.showFailure(failure)
        } else {
            mutableState.value = mutableState.value.copy(failure = failure)
        }
    }

    private suspend fun verifyProfileSwitchState(
        iccid: String,
        expectedAffinity: ReaderAffinity,
        originalFailure: Throwable?,
    ): ProfileState {
        try {
            reconnectSelectedWithRetry(
                attempts = 8,
                refreshScope = SessionRefreshScope.PROFILE_SWITCH_STATE,
            )
            return when (
                val reconciliation = classifyProfileSwitchReconciliation(
                    expectedAffinity = expectedAffinity,
                    observedAffinity = currentReaderAffinity(),
                    targetIccid = iccid,
                    profileStatesAfterReconnect = mutableState.value.profiles
                        .associate { profile -> profile.iccid to profile.state },
                )
            ) {
                is ProfileSwitchReconciliation.Observed -> reconciliation.state
                ProfileSwitchReconciliation.Unverified -> {
                    throw IllegalStateException(
                        "The target profile state could not be verified on the original eUICC",
                    )
                }
            }
        } catch (error: Throwable) {
            if (error is CancellationException) {
                markReconciliationCancelled(ReconciliationOperation.PROFILE_SWITCH)
                throw error
            }
            mutationOutcomeRequiresRefresh.set(true)
            val cause = if (originalFailure == null) {
                error
            } else {
                IllegalStateException("The switch response and authoritative refresh both failed", originalFailure)
                    .apply { addSuppressed(error) }
            }
            throw OutcomeUnverifiedException(
                titleRes = R.string.failure_lpa_title,
                message = appContext.getString(R.string.failure_profile_switch_outcome_unverified),
                cause = cause,
            )
        }
    }

    private suspend fun refreshAfterMutation(
        operationName: String,
        reconnectFirst: Boolean = false,
        guardFutureDownloads: Boolean = false,
    ) {
        lateinit var refreshFailure: Throwable
        try {
            if (reconnectFirst) reconnectSelectedWithRetry(attempts = 8) else refreshInternal()
            return
        } catch (error: Throwable) {
            if (error is CancellationException) {
                mutationOutcomeRequiresRefresh.set(true)
                if (guardFutureDownloads) downloadOutcomeRequiresRefresh.set(true)
                throw error
            }
            refreshFailure = error
        }

        if (!reconnectFirst) {
            try {
                reconnectSelectedWithRetry(attempts = 3)
                return
            } catch (error: Throwable) {
                if (error is CancellationException) {
                    mutationOutcomeRequiresRefresh.set(true)
                    if (guardFutureDownloads) downloadOutcomeRequiresRefresh.set(true)
                    throw error
                }
                refreshFailure = error
            }
        }

        // The command reported success, but the state used to decide subsequent destructive
        // operations is no longer authoritative. A later explicit refresh clears these guards.
        mutationOutcomeRequiresRefresh.set(true)
        if (guardFutureDownloads) downloadOutcomeRequiresRefresh.set(true)

        log(
            LogLevel.WARNING,
            "Reader",
            "$operationName succeeded, but the card state could not be refreshed: " +
                (refreshFailure.message ?: refreshFailure.javaClass.simpleName),
        )
    }

    /**
     * Re-reads only identity and profile state after a successful switch. UICC REFRESH still
     * reconnects first on transports that requested it, but the reconnect uses the lightweight
     * profile-state scope instead of a full eUICC inventory.
     */
    private suspend fun refreshAfterProfileSwitch(reconnectFirst: Boolean) {
        lateinit var refreshFailure: Throwable
        try {
            if (reconnectFirst) {
                reconnectSelectedWithRetry(
                    attempts = 8,
                    refreshScope = SessionRefreshScope.PROFILE_SWITCH_STATE,
                )
            } else {
                refreshProfileSwitchStateInternal()
            }
            mutationOutcomeRequiresRefresh.set(false)
            return
        } catch (error: Throwable) {
            if (error is CancellationException) {
                mutationOutcomeRequiresRefresh.set(true)
                throw error
            }
            refreshFailure = error
        }

        if (!reconnectFirst) {
            try {
                reconnectSelectedWithRetry(
                    attempts = 3,
                    refreshScope = SessionRefreshScope.PROFILE_SWITCH_STATE,
                )
                mutationOutcomeRequiresRefresh.set(false)
                return
            } catch (error: Throwable) {
                if (error is CancellationException) {
                    mutationOutcomeRequiresRefresh.set(true)
                    throw error
                }
                refreshFailure = error
            }
        }

        mutationOutcomeRequiresRefresh.set(true)
        log(
            LogLevel.WARNING,
            "Reader",
            "Profile switch succeeded, but the card state could not be refreshed: " +
                (refreshFailure.message ?: refreshFailure.javaClass.simpleName),
        )
    }

    /** Reads only the identity and profile state needed to reconcile an uncertain switch. */
    private suspend fun refreshProfileSwitchStateInternal() = withContext(ioDispatcher) {
        val active = requireSession()
        val assistant = active.assistant
        val eid = assistant.eID
        val profiles = readValidatedProfiles(assistant)
        val previousInfo = mutableState.value.euiccInfo
        mutableState.value = mutableState.value.copy(
            profiles = profiles,
            euiccInfo = previousInfo
                ?.takeIf { info -> info.eid == eid }
                ?: EuiccInfo(eid = eid),
            failure = null,
        )
        cacheReaderSnapshot(active.reader.id, mutableState.value)
    }

    private suspend fun refreshInternal(
        readConfiguredAddresses: Boolean = true,
        readNotifications: Boolean = true,
        refreshEuiccInfo2: Boolean = true,
    ) = withContext(ioDispatcher) {
        val active = requireSession()
        val assistant = active.assistant
        val eid = assistant.eID
        val previousInfo = mutableState.value.euiccInfo
        val profiles = readValidatedProfiles(assistant)
        val localNotifications = if (readNotifications) readValidatedNotifications(assistant) else null
        val retainedNotifications = mutableState.value.notifications.takeIf {
            previousInfo?.eid == eid
        }.orEmpty()
        mutableState.value = mutableState.value.copy(
            profiles = profiles,
            notifications = localNotifications?.map(::mapNotification) ?: retainedNotifications,
            euiccInfo = readEuiccInfo(
                active = active,
                eid = eid,
                readConfiguredAddresses = readConfiguredAddresses,
                refreshEuiccInfo2 = refreshEuiccInfo2,
                previousInfo = previousInfo,
            ),
            failure = null,
        )
        downloadOutcomeRequiresRefresh.set(false)
        mutationOutcomeRequiresRefresh.set(false)
        cacheReaderSnapshot(active.reader.id, mutableState.value)
    }

    private fun readEuiccInfo(
        active: LpaSession,
        eid: String,
        readConfiguredAddresses: Boolean,
        refreshEuiccInfo2: Boolean,
        previousInfo: EuiccInfo?,
    ): EuiccInfo {
        val info = active.readEuiccInfo2(refresh = refreshEuiccInfo2)
        val cachedAddresses = cachedEuiccConfiguredAddresses(previousInfo, eid)
        val addresses = if (readConfiguredAddresses) {
            active.assistant.euiccConfiguredAddresses
        } else {
            null
        }
        val productName = nineEsimProductName(eid, info?.euiccFirmwareVersion)
            ?: if (readConfiguredAddresses) {
                active.readVendorProductName()
            } else {
                previousInfo?.takeIf { it.eid == eid }?.productName
            }
        return EuiccInfo(
            eid = eid,
            productName = productName.orEmpty(),
            sgp22Version = info?.sgp22Version?.toString().orEmpty(),
            profileVersion = info?.profileVersion?.toString().orEmpty(),
            firmwareVersion = info?.euiccFirmwareVersion?.toString().orEmpty(),
            globalPlatformVersion = info?.globalPlatformVersion?.toString().orEmpty(),
            sasAccreditationNumber = info?.sasAccreditationNumber.orEmpty(),
            protectionProfileVersion = info?.ppVersion?.toString().orEmpty(),
            freeNonVolatileMemory = info?.freeNvram,
            freeVolatileMemory = info?.freeRam,
            signingKeyIds = info?.euiccCiPKIdListForSigning.orEmpty(),
            verificationKeyIds = info?.euiccCiPKIdListForVerification.orEmpty(),
            installedApplicationCount = info?.installedApplicationCount,
            uiccCapabilities = info?.uiccCapabilities.orEmpty(),
            ts102241Version = info?.ts102241Version.orEmpty(),
            rspCapabilities = info?.rspCapabilities.orEmpty(),
            euiccCategory = info?.euiccCategory.orEmpty(),
            forbiddenProfilePolicyRules = info?.forbiddenProfilePolicyRules.orEmpty(),
            platformLabel = info?.platformLabel.orEmpty(),
            discoveryBaseUrl = info?.discoveryBaseUrl.orEmpty(),
            defaultSmdpAddress = if (readConfiguredAddresses) {
                addresses?.defaultDpAddress.orEmpty()
            } else {
                cachedAddresses.defaultSmdpAddress
            },
            rootSmdsAddress = if (readConfiguredAddresses) {
                addresses?.rootDsAddress.orEmpty()
            } else {
                cachedAddresses.rootSmdsAddress
            },
            refreshedAt = Instant.now(),
        )
    }

    /** Updates firmware/address metadata without re-reading the profile list. */
    private suspend fun refreshEuiccMetadataInternal() = withContext(ioDispatcher) {
        val active = requireSession()
        val assistant = active.assistant
        val eid = assistant.eID
        val previousInfo = mutableState.value.euiccInfo
        if (previousInfo != null && previousInfo.eid != eid) return@withContext
        mutableState.value = mutableState.value.copy(
            euiccInfo = readEuiccInfo(
                active = active,
                eid = eid,
                readConfiguredAddresses = true,
                refreshEuiccInfo2 = false,
                previousInfo = previousInfo,
            ),
            failure = null,
        )
        cacheReaderSnapshot(active.reader.id, mutableState.value)
    }

    private suspend fun refreshEuiccMetadataSafely(operationName: String) {
        try {
            refreshEuiccMetadataInternal()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            log(
                LogLevel.WARNING,
                "Reader",
                "Could not refresh eUICC metadata after $operationName: " +
                    (error.message ?: error.javaClass.simpleName),
            )
        }
    }

    private fun readValidatedProfiles(assistant: LocalProfileAssistant): List<ProfileInfo> {
        val localProfiles = assistant.profiles
        require(localProfiles.size <= MaxReaderProfiles) { "The eUICC returned too many profiles" }
        require(localProfiles.map(LocalProfileInfo::iccid).toSet().size == localProfiles.size) {
            "The eUICC returned duplicate profile ICCIDs"
        }
        return localProfiles.map(::mapProfile)
    }

    private fun readValidatedNotifications(
        assistant: LocalProfileAssistant,
    ): List<LocalProfileNotification> {
        val localNotifications = assistant.notifications
        require(localNotifications.size <= MaxReaderNotifications) {
            "The eUICC returned too many notifications"
        }
        require(
            localNotifications.map(LocalProfileNotification::seqNumber).toSet().size ==
                localNotifications.size,
        ) { "The eUICC returned duplicate notification sequence numbers" }
        return localNotifications
    }

    private suspend fun refreshNotificationsInternal() = withContext(ioDispatcher) {
        val active = requireSession()
        val localNotifications = readValidatedNotifications(active.assistant)
        mutableState.value = mutableState.value.copy(
            notifications = localNotifications.map(::mapNotification),
            failure = null,
        )
        cacheReaderSnapshot(active.reader.id, mutableState.value)
    }

    private suspend fun processNotificationsInternal(): Boolean {
        if (!settings.notificationAutoSend) return false
        val assistant = requireSession().assistant
        var changed = false
        val notifications = readValidatedNotifications(assistant)
        val pendingHistory = mutableListOf<NotificationHistoryRecord>()
        try {
            notifications.forEach { notification ->
                // A cancelled background delivery leaves the remaining notifications for later.
                currentCoroutineContext().ensureActive()
                val mapped = mapNotification(notification).withCapturedPayload(assistant)
                val sent = try {
                    deliverNotification(assistant, notification.seqNumber, mapped)
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    pendingHistory += buildNotificationHistoryRecord(
                        action = NotificationHistoryAction.SEND,
                        status = NotificationHistoryStatus.FAILED,
                        trigger = NotificationHistoryTrigger.AUTOMATIC,
                        operation = mapped.operation,
                        endpointAddress = mapped.address,
                        notification = mapped,
                        failureCode = "exception",
                    )
                    log(
                        LogLevel.WARNING,
                        "Notifications",
                        "Notification ${notification.seqNumber} failed: " +
                            (error.message ?: error.javaClass.simpleName),
                    )
                    return@forEach
                }
                pendingHistory += buildNotificationHistoryRecord(
                    action = NotificationHistoryAction.SEND,
                    status = if (sent) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                    trigger = NotificationHistoryTrigger.AUTOMATIC,
                    operation = mapped.operation,
                    endpointAddress = mapped.address,
                    notification = mapped,
                    failureCode = if (sent) null else "rejected",
                )
                if (!sent) {
                    log(
                        LogLevel.WARNING,
                        "Notifications",
                        "Notification ${notification.seqNumber} could not be sent",
                    )
                    return@forEach
                }
                if (settings.notificationAutoRemove) {
                    val removed = try {
                        assistant.deleteNotification(notification.seqNumber)
                    } catch (error: Throwable) {
                        if (error is CancellationException) throw error
                        pendingHistory += buildNotificationHistoryRecord(
                            action = NotificationHistoryAction.DELETE,
                            status = NotificationHistoryStatus.FAILED,
                            trigger = NotificationHistoryTrigger.AUTOMATIC,
                            operation = mapped.operation,
                            endpointAddress = mapped.address,
                            notification = mapped,
                            failureCode = "exception",
                        )
                        log(
                            LogLevel.WARNING,
                            "Notifications",
                            "Notification ${notification.seqNumber} was sent but removal failed: " +
                                (error.message ?: error.javaClass.simpleName),
                        )
                        return@forEach
                    }
                    pendingHistory += buildNotificationHistoryRecord(
                        action = NotificationHistoryAction.DELETE,
                        status = if (removed) NotificationHistoryStatus.SUCCEEDED else NotificationHistoryStatus.FAILED,
                        trigger = NotificationHistoryTrigger.AUTOMATIC,
                        operation = mapped.operation,
                        endpointAddress = mapped.address,
                        notification = mapped,
                        failureCode = if (removed) null else "rejected",
                    )
                    if (removed) {
                        changed = true
                        // The delete command is authoritative. Update the live queue before the
                        // best-effort refresh so a transient reader error cannot leave stale UI.
                        removeNotification(notification.seqNumber)
                    } else {
                        log(
                            LogLevel.WARNING,
                            "Notifications",
                            "Notification ${notification.seqNumber} was sent but could not be removed",
                        )
                    }
                }
            }
        } finally {
            if (pendingHistory.isNotEmpty()) {
                recordNotificationOutcomesSafely(pendingHistory)
            }
        }
        return changed
    }

    private suspend fun processNotificationsSafely(operationName: String): Boolean =
        try {
            processNotificationsInternal()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            log(
                LogLevel.WARNING,
                "Notifications",
                "Could not process notifications after $operationName: ${error.message ?: error.javaClass.simpleName}",
            )
            false
        }

    private fun hasValidatedInternet(): Boolean {
        val manager = connectivityManager ?: return false
        val network = runCatching { manager.activeNetwork }.getOrNull() ?: return false
        val capabilities = runCatching { manager.getNetworkCapabilities(network) }.getOrNull()
            ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private suspend fun refreshNotificationsSafely(operationName: String) {
        try {
            refreshNotificationsInternal()
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            log(
                LogLevel.WARNING,
                "Notifications",
                "Could not refresh notifications after $operationName: " +
                    (error.message ?: error.javaClass.simpleName),
            )
        }
    }

    private fun buildNotificationHistoryRecord(
        action: NotificationHistoryAction,
        status: NotificationHistoryStatus,
        trigger: NotificationHistoryTrigger,
        operation: NotificationOperation,
        endpointAddress: String?,
        notification: LpaNotification?,
        failureCode: String?,
    ): NotificationHistoryRecord {
        val profile = notification?.iccid?.let { iccid ->
            mutableState.value.profiles.firstOrNull { it.iccid == iccid }
        }
        return NotificationHistoryRecord(
            action = action,
            status = status,
            trigger = trigger,
            notificationOperation = operation,
            endpointAddress = endpointAddress,
            failureCode = failureCode,
            profileName = profile?.nickname?.trim()?.takeIf(String::isNotEmpty)
                ?: profile?.name?.trim()?.takeIf(String::isNotEmpty),
            providerName = profile?.providerName?.trim()?.takeIf(String::isNotEmpty),
            eid = mutableState.value.euiccInfo?.eid,
            iccid = notification?.iccid,
            sequenceNumber = notification?.sequenceNumber,
            pendingNotificationPayload = notification?.pendingNotificationPayload,
        )
    }

    private suspend fun recordNotificationOutcomesSafely(records: List<NotificationHistoryRecord>) =
        withContext(NonCancellable) {
            try {
                notificationHistoryStore.recordAll(records)
            } catch (_: Throwable) {
                log(LogLevel.WARNING, "Notification history", "The notification outcome could not be saved")
            }
        }

    private suspend fun recordNotificationOutcomeSafely(
        action: NotificationHistoryAction,
        status: NotificationHistoryStatus,
        trigger: NotificationHistoryTrigger,
        operation: NotificationOperation,
        endpointAddress: String?,
        notification: LpaNotification?,
        failureCode: String?,
    ) = recordNotificationOutcomesSafely(
        listOf(
            buildNotificationHistoryRecord(
                action = action,
                status = status,
                trigger = trigger,
                operation = operation,
                endpointAddress = endpointAddress,
                notification = notification,
                failureCode = failureCode,
            ),
        ),
    )

    private suspend fun clearProfileMetadataAfterCardMutation(
        iccids: Collection<String>,
        operationName: String,
    ) = withContext(NonCancellable) {
        iccids.distinct().forEach { iccid ->
            try {
                metadataStore.clear(iccid)
            } catch (error: Throwable) {
                log(
                    LogLevel.WARNING,
                    "Profile metadata",
                    "$operationName succeeded, but associated local metadata could not be removed: " +
                        (error.message ?: error.javaClass.simpleName),
                )
            }
        }
    }

    private suspend fun clearEuiccMetadataAfterReset(
        eid: String?,
        knownIccids: Collection<String>,
    ) = withContext(NonCancellable) {
        try {
            metadataStore.clearForEuicc(eid, knownIccids)
        } catch (error: Throwable) {
            log(
                LogLevel.WARNING,
                "Profile metadata",
                "eUICC memory reset succeeded, but its local metadata could not be removed: " +
                    (error.message ?: error.javaClass.simpleName),
            )
        }
    }

    private fun updateProfileState(iccid: String, enabled: Boolean) {
        // Do not assume single-enabled-profile behavior here. MEP-capable eUICCs may
        // keep another profile enabled; the authoritative refresh below supplies the
        // final state for every port/profile.
        mutableState.value = mutableState.value.copy(
            profiles = mutableState.value.profiles.map { profile ->
                if (profile.iccid == iccid) {
                    profile.copy(
                        state = if (enabled) ProfileState.ENABLED else ProfileState.DISABLED,
                    )
                } else profile
            },
        )
    }

    private fun removeNotification(sequenceNumber: Long) {
        mutableState.value = mutableState.value.copy(
            notifications = mutableState.value.notifications.filterNot { notification ->
                notification.sequenceNumber == sequenceNumber
            },
        )
    }

    // Each pass has its own result. A retained session isn't a reader found by
    // this scan, and Bluetooth/network discovery may finish much later.
    private fun logReaderScan(kinds: List<ReaderKind>, found: List<ReaderEndpoint>, start: Long) {
        val result = if (found.isEmpty()) appContext.getString(R.string.reader_no_readers_found)
        else appContext.resources.getQuantityString(R.plurals.reader_diagnostics_found_line, found.size, found.size) +
            ", ${appContext.getString(R.string.reader_available_now)}: ${found.count { it.info.available }}"
        val sources = kinds.joinToString { it.displayName() }.takeIf { it.isNotBlank() }
        log(LogLevel.INFO, appContext.getString(R.string.logs_reader_scan),
            listOfNotNull(sources, result, elapsedSince(start)).joinToString())
    }

    private fun elapsedSince(start: Long) =
        appContext.getString(R.string.logs_elapsed, SystemClock.elapsedRealtime() - start)

    private fun profileCounts(): String {
        val profiles = mutableState.value.profiles
        return "${appContext.getString(R.string.nav_profiles)}: ${profiles.size}, " +
            "${appContext.getString(R.string.profile_enabled)}: ${profiles.count { it.state == ProfileState.ENABLED }}"
    }

    private fun ReaderKind.displayName() = appContext.getString(readerKindLabel())

    private suspend fun withOperation(
        operation: LpaOperation,
        clearFailure: Boolean = true,
        @StringRes activity: Int = operation.activityTitle(),
        block: suspend () -> Unit,
    ): OperationOutcome {
        mutableState.value = mutableState.value.copy(
            operation = operation,
            failure = if (clearFailure) null else mutableState.value.failure,
        )
        val title = appContext.getString(activity)
        val start = SystemClock.elapsedRealtime()
        try {
            withContext(ioDispatcher) { block() }
            if (operation !is LpaOperation.DiscoveringReaders) {
                val state = mutableState.value
                val details = when (activity) {
                    R.string.logs_read_profiles, R.string.logs_connect -> profileCounts()
                    R.string.euicc_discover_profiles ->
                        "${appContext.getString(R.string.euicc_discovered_profiles)}: ${state.discoveredSmdpAddresses.size}"
                    else -> appContext.getString(R.string.notification_history_status_succeeded)
                }
                log(LogLevel.INFO, title,
                    listOfNotNull(state.selectedReader?.kind?.displayName(), details, elapsedSince(start)).joinToString())
            }
            return OperationOutcome.Success
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            val failure = error.toFailure(appContext, settings.developerMode)
            // Server-provided download errors have been observed to echo request
            // fields. Keep detailed diagnostics volatile in the operation UI, but
            // never copy them into the activity log/support-report pipeline.
            val logMessage = when {
                error is OutcomeUnverifiedException -> appContext.getString(R.string.provisioning_error_outcome_unverified)
                operation is LpaOperation.Downloading -> appContext.getString(R.string.failure_download_session)
                else -> failure.message
            }
            log(LogLevel.ERROR, title, "$logMessage  ${elapsedSince(start)}")
            mutableState.value = mutableState.value.copy(failure = failure)
            return if (error is OutcomeUnverifiedException) {
                OperationOutcome.Unverified(failure)
            } else {
                OperationOutcome.Failed(failure)
            }
        } finally {
            mutableState.value = mutableState.value.copy(operation = LpaOperation.Idle)
        }
    }

    private fun requireSession(): LpaSession = session
        ?: throw IllegalStateException(appContext.getString(R.string.failure_select_reader))

    private fun closeSession() {
        session?.close()
        session = null
    }

    private fun log(level: LogLevel, tag: String, message: String) {
        val entry = ActivityLogEntry(Instant.now(), level, tag, message)
        val current = mutableState.value.logs
        val drop = (current.size + 1 - 500).coerceAtLeast(0)
        val next = ArrayList<ActivityLogEntry>(current.size - drop + 1)
        for (index in drop until current.size) next.add(current[index])
        next.add(entry)
        mutableState.value = mutableState.value.copy(logs = next)
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        slowDiscoveryJob.getAndSet(null)?.cancel()
        cancelProfileDownload()
        cancelDeferredCardFollowUp()
        backgroundScope.cancel()
        closeSession()
        providers.forEach { (_, provider) -> provider.close() }
    }
}

private fun RemoteProfileInfo.toPreview(
    request: DownloadRequest,
    freeNonVolatileMemory: Int?,
): ProfileDownloadPreview {
    val network = decodeMccMnc(mccMnc)
    return ProfileDownloadPreview(
        profile = ProfileInfo(
            iccid = iccid,
            state = ProfileState.DISABLED,
            name = name,
            nickname = "",
            providerName = providerName,
            isdPAid = "",
            profileClass = when (profileClass) {
                net.typeblog.lpac_jni.ProfileClass.Operational -> ProfileClass.OPERATIONAL
                net.typeblog.lpac_jni.ProfileClass.Testing -> ProfileClass.TESTING
                net.typeblog.lpac_jni.ProfileClass.Provisioning -> ProfileClass.PROVISIONING
            },
            iconBase64 = iconBase64,
            mcc = network?.mcc,
            mnc = network?.mnc,
            gid1 = gid1,
            gid2 = gid2,
            smdpAddress = request.smdpAddress,
        ),
        request = request,
        freeNonVolatileMemory = freeNonVolatileMemory,
    )
}

private fun DownloadRequest.toPreview(
    freeNonVolatileMemory: Int?,
    fallbackProfileName: String,
) = ProfileDownloadPreview(
    profile = ProfileInfo(
        iccid = "",
        state = ProfileState.DISABLED,
        name = fallbackProfileName,
        nickname = "",
        providerName = "",
        isdPAid = "",
        profileClass = ProfileClass.UNKNOWN,
        smdpAddress = smdpAddress,
    ),
    request = this,
    freeNonVolatileMemory = freeNonVolatileMemory,
)

private fun LocalProfileAssistant.switchProfile(
    iccid: String,
    enabled: Boolean,
    refresh: Boolean,
): Boolean = if (enabled) {
    enableProfile(iccid, refresh)
} else {
    disableProfile(iccid, refresh)
}

@StringRes
internal fun ReaderKind.readerKindLabel(): Int = when (this) {
    ReaderKind.NBRIDGE -> R.string.reader_kind_nbridge
    ReaderKind.OMAPI -> R.string.reader_kind_omapi
    ReaderKind.TELEPHONY -> R.string.reader_kind_telephony
    ReaderKind.USB_CCID -> R.string.reader_kind_usb
    ReaderKind.BLE -> R.string.reader_kind_bluetooth
    ReaderKind.REMOTE -> R.string.reader_kind_remote
}

@StringRes
internal fun LpaOperation.activityTitle(): Int = when (this) {
    LpaOperation.Idle -> R.string.logs_title
    is LpaOperation.DiscoveringReaders -> R.string.logs_reader_scan
    is LpaOperation.Connecting -> R.string.logs_connect
    is LpaOperation.Refreshing -> R.string.logs_read_profiles
    is LpaOperation.Switching -> if (enable) R.string.profile_action_enable else R.string.profile_action_disable
    is LpaOperation.Deleting -> R.string.profile_delete
    is LpaOperation.Renaming -> R.string.profile_rename
    is LpaOperation.Downloading -> R.string.action_download_profile
    is LpaOperation.ProcessingNotification -> R.string.operation_processing_notification
    is LpaOperation.Resetting -> R.string.euicc_reset_memory
}

private fun ReaderKind.enabledBy(settings: AppSettings): Boolean = when (this) {
    ReaderKind.NBRIDGE -> settings.enableNBridge
    ReaderKind.OMAPI -> settings.enableOmapi
    ReaderKind.TELEPHONY -> BuildConfig.HAS_PRIVILEGED_TELEPHONY && settings.enableTelephony
    ReaderKind.USB_CCID -> settings.enableUsbCcid
    ReaderKind.BLE -> settings.enableBle
    ReaderKind.REMOTE -> settings.enableRemote
}

private fun mapProfile(profile: LocalProfileInfo): ProfileInfo {
    val network = decodeMccMnc(profile.mccMnc)
    return ProfileInfo(
        iccid = profile.iccid,
        state = when (profile.state) {
            LocalProfileInfo.State.Enabled -> ProfileState.ENABLED
            LocalProfileInfo.State.Disabled -> ProfileState.DISABLED
        },
        name = profile.name,
        nickname = profile.nickName,
        providerName = profile.providerName,
        isdPAid = profile.isdpAID,
        profileClass = when (profile.profileClass) {
            net.typeblog.lpac_jni.ProfileClass.Operational -> ProfileClass.OPERATIONAL
            net.typeblog.lpac_jni.ProfileClass.Testing -> ProfileClass.TESTING
            net.typeblog.lpac_jni.ProfileClass.Provisioning -> ProfileClass.PROVISIONING
        },
        iconBase64 = profile.iconBase64,
        mcc = network?.mcc,
        mnc = network?.mnc,
        gid1 = profile.gid1,
        gid2 = profile.gid2,
        smdpAddress = profile.notificationAddress,
        notificationOperations = profile.notificationOperations,
        dpOid = profile.dpOid,
        profilePolicyRules = profile.profilePolicyRules,
    )
}

private fun LpaNotification.withCapturedPayload(
    assistant: LocalProfileAssistant,
): LpaNotification = copy(
    pendingNotificationPayload = pendingNotificationPayload
        ?: runCatching { assistant.retrieveNotificationPayload(sequenceNumber) }.getOrNull(),
)

private fun notificationHistoryOperation(rawValue: String): NotificationOperation =
    runCatching { NotificationOperation.valueOf(rawValue) }
        .getOrDefault(NotificationOperation.UNKNOWN)

private fun mapNotification(notification: LocalProfileNotification): LpaNotification = LpaNotification(
    sequenceNumber = notification.seqNumber,
    operation = when (notification.profileManagementOperation) {
        LocalProfileNotification.Operation.Install -> NotificationOperation.INSTALL
        LocalProfileNotification.Operation.Enable -> NotificationOperation.ENABLE
        LocalProfileNotification.Operation.Disable -> NotificationOperation.DISABLE
        LocalProfileNotification.Operation.Delete -> NotificationOperation.DELETE
    },
    address = notification.notificationAddress,
    iccid = notification.iccid,
)

/**
 * Once a reader has been selected, discovery may only refresh or reconnect that exact reader.
 * Preferred-reader and general fallback ordering is used solely for initial selection.
 */
internal fun readerReconnectCandidateIds(
    selectedReaderId: String?,
    preferredReaderId: String?,
    availableReaderIds: List<String>,
): List<String> {
    if (selectedReaderId != null) {
        return availableReaderIds.filter { readerId -> readerId == selectedReaderId }.take(1)
    }
    return buildList {
        preferredReaderId
            ?.takeIf { preferred -> preferred in availableReaderIds }
            ?.let(::add)
        availableReaderIds.filterTo(this) { readerId -> readerId != preferredReaderId }
    }.distinct()
}

internal enum class ReconciliationOperation {
    PROFILE_SWITCH,
    MEMORY_RESET,
    PROFILE_DOWNLOAD,
}

internal data class ReconciliationRefreshRequirements(
    val mutationRefreshRequired: Boolean,
    val downloadRefreshRequired: Boolean,
)

internal fun reconciliationCancellationRequirements(
    operation: ReconciliationOperation,
): ReconciliationRefreshRequirements = when (operation) {
    ReconciliationOperation.PROFILE_SWITCH,
    ReconciliationOperation.MEMORY_RESET -> ReconciliationRefreshRequirements(
        mutationRefreshRequired = true,
        downloadRefreshRequired = false,
    )
    ReconciliationOperation.PROFILE_DOWNLOAD -> ReconciliationRefreshRequirements(
        // An unresolved install changes the card state and is also unsafe to retry.
        mutationRefreshRequired = true,
        downloadRefreshRequired = true,
    )
}

internal sealed interface ProfileSwitchReconciliation {
    data class Observed(val state: ProfileState) : ProfileSwitchReconciliation
    data object Unverified : ProfileSwitchReconciliation
}

internal sealed interface ProfileSwitchPreflight {
    data class Ready(val affinity: ReaderAffinity) : ProfileSwitchPreflight
    data object ReaderMismatch : ProfileSwitchPreflight
    data object Unverified : ProfileSwitchPreflight
}

internal fun classifyProfileSwitchPreflight(
    expectedAffinity: ReaderAffinity?,
    observedAffinity: ReaderAffinity?,
): ProfileSwitchPreflight = when {
    observedAffinity == null -> ProfileSwitchPreflight.Unverified
    expectedAffinity == null || observedAffinity == expectedAffinity ->
        ProfileSwitchPreflight.Ready(observedAffinity)
    else -> ProfileSwitchPreflight.ReaderMismatch
}

internal fun classifyProfileSwitchReconciliation(
    expectedAffinity: ReaderAffinity,
    observedAffinity: ReaderAffinity?,
    targetIccid: String,
    profileStatesAfterReconnect: Map<String, ProfileState>,
): ProfileSwitchReconciliation {
    if (observedAffinity != expectedAffinity) return ProfileSwitchReconciliation.Unverified
    val state = profileStatesAfterReconnect[targetIccid]
        ?: return ProfileSwitchReconciliation.Unverified
    return ProfileSwitchReconciliation.Observed(state)
}

internal sealed interface MemoryResetReconciliation {
    data object Reset : MemoryResetReconciliation
    data object Unverified : MemoryResetReconciliation
}

internal fun classifyMemoryResetReconciliation(
    expectedAffinity: ReaderAffinity,
    observedAffinity: ReaderAffinity?,
    affectedIccids: Set<String>,
    profilesAfterReconnect: Set<String>,
): MemoryResetReconciliation {
    if (observedAffinity != expectedAffinity || affectedIccids.isEmpty()) {
        return MemoryResetReconciliation.Unverified
    }
    return if (profilesAfterReconnect.none(affectedIccids::contains)) {
        MemoryResetReconciliation.Reset
    } else {
        MemoryResetReconciliation.Unverified
    }
}

internal sealed interface ProfileDeletionReconciliation {
    data object Deleted : ProfileDeletionReconciliation
    data object NotDeleted : ProfileDeletionReconciliation
    data object ReaderMismatch : ProfileDeletionReconciliation
}

internal fun requiresDisableBeforeDeletion(profileState: ProfileState): Boolean =
    profileState == ProfileState.ENABLED

internal fun shouldReconcileProfileDisableBeforeDeletion(
    requiresProfileSwitchRefresh: Boolean,
    disableSucceeded: Boolean,
): Boolean = requiresProfileSwitchRefresh || !disableSucceeded

internal fun classifyProfileDeletionReconciliation(
    expectedAffinity: ReaderAffinity,
    observedAffinity: ReaderAffinity?,
    targetIccid: String,
    profilesAfterReconnect: Set<String>,
): ProfileDeletionReconciliation {
    if (observedAffinity != expectedAffinity) return ProfileDeletionReconciliation.ReaderMismatch
    return if (targetIccid in profilesAfterReconnect) {
        ProfileDeletionReconciliation.NotDeleted
    } else {
        ProfileDeletionReconciliation.Deleted
    }
}

internal sealed interface DownloadReconciliation {
    data class Installed(val iccid: String) : DownloadReconciliation
    data object NotInstalled : DownloadReconciliation
    data object Unverified : DownloadReconciliation
}

internal fun classifyDownloadReconciliation(
    expectedAffinity: ReaderAffinity,
    observedAffinity: ReaderAffinity?,
    profilesBeforeDownload: Set<String>,
    profilesAfterReconnect: Set<String>,
    expectedIccid: String?,
): DownloadReconciliation {
    if (observedAffinity != expectedAffinity) return DownloadReconciliation.Unverified
    val expected = expectedIccid?.takeIf(String::isNotBlank)
    if (
        expected != null &&
        expected !in profilesBeforeDownload &&
        expected in profilesAfterReconnect
    ) {
        return DownloadReconciliation.Installed(expected)
    }
    val newlyInstalled = profilesAfterReconnect - profilesBeforeDownload
    // When authenticated SM-DP+ metadata names the expected ICCID, a different
    // concurrently-added profile is not evidence that this download succeeded.
    // The single-new-profile fallback is safe only when no expected ICCID exists.
    if (expected == null && newlyInstalled.size == 1) {
        return DownloadReconciliation.Installed(newlyInstalled.single())
    }
    if (newlyInstalled.isEmpty() && (expected == null || expected !in profilesBeforeDownload)) {
        return DownloadReconciliation.NotInstalled
    }
    return DownloadReconciliation.Unverified
}

private class OutcomeUnverifiedException(
    val titleRes: Int,
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause)

private fun Throwable.toFailure(context: Context, includeStackTrace: Boolean): OperationFailure {
    val root = generateSequence(this) { it.cause }.last()
    return when (this) {
        is OutcomeUnverifiedException -> OperationFailure(
            title = context.getString(titleRes),
            message = message ?: context.getString(R.string.failure_download_outcome_unverified),
        )
        is LocalProfileAssistant.ProfileDownloadException -> OperationFailure(
            title = context.getString(R.string.failure_download_title),
            message = lpaErrorReason.ifBlank {
                root.message ?: context.getString(R.string.failure_download_session)
            },
            diagnostic = buildString {
                lastHttpResponse?.let { append("HTTP ${it.rcode}\n") }
                lastHttpException?.message?.let { append("HTTP: $it\n") }
                lastApduResponse?.let { append("APDU: ${it.joinToString("") { byte -> "%02X".format(byte) }}\n") }
                lastApduException?.message?.let { append("Card: $it") }
            }.trim().ifEmpty { null },
        )
        else -> if (root is DownloadRequestException) {
            OperationFailure(
                title = context.getString(R.string.failure_lpa_title),
                message = context.getString(downloadRequestErrorResource(root)),
            )
        } else if (root is SecurityException) {
            OperationFailure(
                title = context.getString(R.string.failure_sim_access_title),
                message = context.getString(R.string.failure_sim_access_message),
                diagnostic = root.message,
            )
        } else {
            OperationFailure(
                title = context.getString(R.string.failure_lpa_title),
                message = root.message ?: root::class.java.simpleName,
                diagnostic = stackTraceToString().takeIf { includeStackTrace },
            )
        }
    }
}

internal fun requiresLastEnabledProfileConsent(profiles: List<ProfileInfo>, iccid: String): Boolean =
    profiles.count { it.state == ProfileState.ENABLED } == 1 &&
        profiles.any { it.iccid == iccid && it.state == ProfileState.ENABLED }
