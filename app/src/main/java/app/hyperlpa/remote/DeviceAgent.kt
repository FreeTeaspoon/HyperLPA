package app.hyperlpa.remote

import android.content.Context
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepository
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.history.NotificationHistoryStore
import app.hyperlpa.data.metadata.ProfileIconStorage
import app.hyperlpa.data.metadata.ProfileMetadataStore
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.AppSettingsStore
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.OperationFailure
import app.hyperlpa.domain.model.OperationOutcome
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Owns accepted commands independently of the controller connection and Android Activity. */
internal interface DeviceHost {
    val busy: Boolean
    fun isBusyWith(peer: String): Boolean
    fun accept(peer: PairedDevice, message: DeviceMessage, expires: Long)
    fun status(peer: PairedDevice, id: String)
    fun decision(peer: String, id: String, confirmed: Boolean)
    fun cancelPendingConfirmation()
}

internal class DeviceAgent(
    private val context: Context,
    private val local: LpaRepository,
    private val settings: AppSettingsStore,
    private val metadata: ProfileMetadataStore,
    private val history: NotificationHistoryStore,
    private val devices: RemoteDevices,
    private val scope: CoroutineScope,
) : DeviceHost {
    private val repository = LpaRepository(context, metadata, history)
    private val operationLock = Mutex()
    private val warmSessionMutex = Mutex()
    @Volatile private var warmSessionIdleJob: Job? = null
    @Volatile private var activePeer: String? = null
    @Volatile private var activeId: String? = null
    @Volatile private var latest: DeviceMessage? = null
    @Volatile private var catalog: Pair<Long, DeviceSnapshot>? = null
    private val lastHostStates = ConcurrentHashMap<String, LpaRepositoryState>()
    // Journal records omit snapshots; keep the last few so a status reply can still carry one.
    private val recentResults = object : LinkedHashMap<String, DeviceMessage>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DeviceMessage>) = size > 4
    }
    private var previewTimeout: Job? = null
    private val cancelRequested = java.util.concurrent.atomic.AtomicBoolean(false)
    private val queued = java.util.concurrent.atomic.AtomicInteger(0)
    override val busy: Boolean get() = activeId != null || queued.get() > 0
    override fun isBusyWith(peer: String): Boolean = activePeer == peer

    init {
        local.beforeLocalHardwareAccess = { closeWarmHostSession() }
    }

    private suspend fun closeWarmHostSession() {
        warmSessionIdleJob?.cancel()
        warmSessionIdleJob = null
        warmSessionMutex.withLock {
            if (repository.hasActiveSession()) {
                runCatching { repository.disconnectSession() }
            }
        }
    }

    private fun scheduleWarmSessionIdleClose() {
        warmSessionIdleJob?.cancel()
        warmSessionIdleJob = scope.launch {
            delay(WarmSessionIdleMillis)
            warmSessionMutex.withLock {
                if (repository.hasActiveSession() && activeId == null) {
                    runCatching { repository.disconnectSession() }
                }
            }
        }
    }

    private fun rememberHostState(state: LpaRepositoryState) {
        val readerId = state.selectedReaderId ?: return
        if (state.euiccInfo?.eid == null) return
        if (lastHostStates.size >= 8 && !lastHostStates.containsKey(readerId)) {
            lastHostStates.keys.firstOrNull()?.let(lastHostStates::remove)
        }
        lastHostStates[readerId] = state
    }

    override fun accept(peer: PairedDevice, message: DeviceMessage, expires: Long) {
        val command = message.command ?: return
        if (!UuidRegex.matches(message.requestId)) return
        if (command.action == DeviceAction.READERS) {
            scope.launch { devices.send(peer, catalog(message.requestId)) }
            return
        }
        val readOnly = command.action in ReadOnlyActions
        val record = if (readOnly) {
            null
        } else {
            val fingerprint = DeviceCrypto.fingerprint(DeviceJson.encodeToString(DeviceCommand.serializer(), command))
            val previous = devices.record(peer.id, message.requestId)
            if (previous != null) {
                if (previous.fingerprint == fingerprint) status(peer, message.requestId)
                else devices.send(peer, failed(message.requestId, R.string.remote_request_conflict))
                return
            }
            val created = DeviceOperationRecord(peer.id, message.requestId, fingerprint, System.currentTimeMillis(), command.readerId, command.eid)
            try {
                devices.saveRecord(created)
            } catch (_: Exception) {
                devices.send(peer, failed(message.requestId, R.string.remote_storage_unavailable))
                return
            }
            if (command.action !in LocalStorageActions) {
                devices.send(peer, DeviceMessage("result", requestId = message.requestId))
            }
            created
        }
        queued.incrementAndGet()
        scope.launch {
            // A controller sends its next command as soon as the previous result arrives, while
            // this phone may still be finishing that operation. Queue behind it instead of failing.
            val acquired = try {
                withTimeoutOrNull((expires - System.currentTimeMillis()).coerceAtLeast(0)) {
                    operationLock.lock()
                } != null
            } finally { queued.decrementAndGet() }
            if (!acquired) {
                val result = failed(message.requestId, R.string.remote_operation_running)
                if (record != null) runCatching { devices.saveRecord(record.copy(result = result)) }
                devices.send(peer, result)
                return@launch
            }
            run(peer, message.requestId, command, record, expires)
        }
    }

    private suspend fun catalog(requestId: String): DeviceMessage {
        fun reply(snapshot: DeviceSnapshot?) = DeviceMessage("result", requestId = requestId, snapshot = snapshot,
            outcome = OperationOutcome.Success, done = true)
        fun fresh() = catalog?.takeIf { System.currentTimeMillis() - it.first < CatalogLifetimeMillis }?.second
        fresh()?.let { return reply(it) }
        val localReaders = local.localState.value.takeIf { it.initialized && it.readers.isNotEmpty() }?.readers
        if (localReaders != null) {
            val snapshot = DeviceSnapshot(lpa = LpaRepositoryState(readers = localReaders, initialized = true))
            catalog = System.currentTimeMillis() to snapshot
            return reply(snapshot)
        }
        if (withTimeoutOrNull(CatalogWaitMillis) { operationLock.lock() } == null) {
            return catalog?.second?.let(::reply) ?: failed(requestId, R.string.remote_operation_running)
        }
        try {
            fresh()?.let { return reply(it) }
            val snapshot = runCatching {
                local.withDeviceHostingSession {
                    repository.updateSettings(settings.settings.first())
                    repository.discoverReaders(autoConnect = false, includeRemoteReaders = true)
                    rememberCatalog()
                }
            }.getOrNull()
            return reply(snapshot)
        } finally { operationLock.unlock() }
    }

    private fun rememberCatalog(): DeviceSnapshot = DeviceSnapshot(lpa = app.hyperlpa.data.LpaRepositoryState(
        readers = repository.state.value.readers, initialized = true,
    )).also { catalog = System.currentTimeMillis() to it }

    /** Runs one accepted command. The caller has acquired [operationLock]; it is released here. */
    private suspend fun run(peer: PairedDevice, requestId: String, command: DeviceCommand, record: DeviceOperationRecord?, expires: Long) {
        activePeer = peer.id
        activeId = requestId
        cancelRequested.set(false)
        latest = DeviceMessage("result", requestId = requestId)
        val wakeLock = context.getSystemService(android.os.PowerManager::class.java)
            .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "HyperLPA:remote-operation")
        var progress: Job? = null
        var cancellation: Job? = null
        val revision = AtomicLong(0)
        var executionStarted = false
        var committedResult: DeviceMessage? = null
        try {
            wakeLock.acquire(30 * 60 * 1000L)
            val wantArtwork = !peer.groupOwner && peer.managedBy.isEmpty()
            val includeHistory = !command.omitHistory
            val includeProfileIcons = wantArtwork && !command.omitProfileIcons
            val cachedLocalState = resolveLocalStorageCommandState(command)
            if (cachedLocalState != null) {
                val startedAt = android.os.SystemClock.elapsedRealtime()
                check(System.currentTimeMillis() < expires) { context.getString(R.string.remote_command_expired) }
                validate(command)
                executionStarted = true
                val result = executeLocalStorageCommand(command, cachedLocalState)
                val execMs = android.os.SystemClock.elapsedRealtime() - startedAt
                val completed = DeviceMessage("result", requestId = requestId,
                    outcome = result, done = true, revision = revision.incrementAndGet())
                if (record != null) devices.saveRecord(record.copy(result = completed))
                committedResult = completed
                val snapStart = android.os.SystemClock.elapsedRealtime()
                val reported = completed.copy(snapshot = runCatching {
                    snapshot(
                        state = cachedLocalState,
                        includeArtwork = wantArtwork,
                        includeHistory = includeHistory,
                        includeProfileIcons = includeProfileIcons,
                        knownImages = command.knownImages,
                        includeLogs = false,
                    )
                }.getOrNull())
                val snapMs = android.os.SystemClock.elapsedRealtime() - snapStart
                synchronized(recentResults) { recentResults["${peer.id}/$requestId"] = reported }
                latest = reported
                devices.send(peer, reported)
                logHostPerf(command.action, "local-storage", execMs, snapMs, android.os.SystemClock.elapsedRealtime() - startedAt)
                return
            }

            val startedAt = android.os.SystemClock.elapsedRealtime()
            check(System.currentTimeMillis() < expires) { context.getString(R.string.remote_command_expired) }
            validate(command)
            val initialSettings = settings.settings.first()

            // Fast path: reuse the host phone's already-open local hardware session when it is
            // already connected to the target reader, avoiding teardown and double card reads.
            if (command.action != DeviceAction.DOWNLOAD) {
                val liveResult = local.executeOnLiveSessionForHost(command, initialSettings, ProfileScopedHardwareActions)
                if (liveResult != null) {
                    executionStarted = true
                    val execMs = android.os.SystemClock.elapsedRealtime() - startedAt
                    val (result, finalState) = liveResult
                    if (result is OperationOutcome.Success && finalState.euiccInfo?.eid != null) {
                        rememberHostState(finalState)
                    }
                    val completed = DeviceMessage("result", requestId = requestId,
                        outcome = result, done = true, revision = revision.incrementAndGet(),
                        downloadResult = finalState.completedProfileDownload)
                    if (record != null) devices.saveRecord(record.copy(result = completed))
                    committedResult = completed
                    val snapStart = android.os.SystemClock.elapsedRealtime()
                    val reported = completed.copy(snapshot = runCatching {
                        snapshot(
                            state = finalState,
                            includeArtwork = wantArtwork,
                            includeHistory = includeHistory,
                            includeProfileIcons = includeProfileIcons,
                            knownImages = command.knownImages,
                            cachedSettings = initialSettings,
                        )
                    }.getOrNull())
                    val snapMs = android.os.SystemClock.elapsedRealtime() - snapStart
                    synchronized(recentResults) { recentResults["${peer.id}/$requestId"] = reported }
                    latest = reported
                    devices.send(peer, reported)
                    logHostPerf(command.action, "live-session", execMs, snapMs, android.os.SystemClock.elapsedRealtime() - startedAt)
                    return
                }
            }

            // Second fast path: when the host phone has no local session open (e.g. background
            // service), run on the agent's own warm session and keep it open briefly across
            // back-to-back remote commands.
            if (command.action != DeviceAction.DOWNLOAD && !local.hasActiveSession()) {
                var handledOnWarmSession = false
                warmSessionIdleJob?.cancel()
                warmSessionIdleJob = null
                warmSessionMutex.withLock {
                    if (!local.hasActiveSession()) {
                        handledOnWarmSession = true
                        repository.updateSettings(initialSettings)
                        val alreadyConnected = repository.hasActiveSessionFor(command.readerId)
                        if (!alreadyConnected) {
                            val targetKind = readerKindForId(command.readerId)
                            if (!repository.hasDiscoveredReader(command.readerId)) {
                                repository.discoverReaders(
                                    autoConnect = false,
                                    includeRemoteReaders = targetKind == null || targetKind == ReaderKind.REMOTE,
                                    providerKinds = targetKind?.let(::setOf),
                                )
                                if (targetKind == null) rememberCatalog()
                            }
                            val reader = repository.state.value.readers.firstOrNull { it.id == command.readerId && it.deviceId == null }
                                ?: error(context.getString(R.string.remote_reader_unavailable))
                            val connection = repository.connect(reader.id)
                            if (connection !is OperationOutcome.Success) {
                                val failedMsg = DeviceMessage("result", requestId = requestId, outcome = connection, done = true,
                                    revision = revision.incrementAndGet())
                                if (record != null) devices.saveRecord(record.copy(result = failedMsg))
                                committedResult = failedMsg
                                latest = failedMsg
                                devices.send(peer, failedMsg)
                                return@withLock
                            }
                        }
                        val actualEid = repository.state.value.euiccInfo?.eid
                        check(actualEid != null && (command.eid.isBlank() && command.action == DeviceAction.REFRESH || actualEid == command.eid)) {
                            context.getString(R.string.remote_card_changed)
                        }
                        executionStarted = true
                        val result = if (command.action == DeviceAction.REFRESH && alreadyConnected) {
                            repository.refresh()
                        } else {
                            execute(command)
                        }
                        val execMs = android.os.SystemClock.elapsedRealtime() - startedAt
                        val finalState = repository.state.value
                        if (result is OperationOutcome.Success && finalState.euiccInfo?.eid != null) {
                            rememberHostState(finalState)
                        }
                        val completed = DeviceMessage("result", requestId = requestId,
                            outcome = result, done = true, revision = revision.incrementAndGet(),
                            downloadResult = finalState.completedProfileDownload)
                        if (record != null) devices.saveRecord(record.copy(result = completed))
                        committedResult = completed
                        val snapStart = android.os.SystemClock.elapsedRealtime()
                        val reported = completed.copy(snapshot = runCatching {
                            snapshot(
                                state = finalState,
                                includeArtwork = wantArtwork,
                                includeHistory = includeHistory,
                                includeProfileIcons = includeProfileIcons,
                                knownImages = command.knownImages,
                                cachedSettings = initialSettings,
                            )
                        }.getOrNull())
                        val snapMs = android.os.SystemClock.elapsedRealtime() - snapStart
                        synchronized(recentResults) { recentResults["${peer.id}/$requestId"] = reported }
                        latest = reported
                        devices.send(peer, reported)
                        logHostPerf(command.action, if (alreadyConnected) "warm-hit" else "warm-cold", execMs, snapMs, android.os.SystemClock.elapsedRealtime() - startedAt)
                    }
                }
                if (handledOnWarmSession) {
                    scheduleWarmSessionIdleClose()
                    return
                }
            }

            // Fallback path: DOWNLOAD (which needs live progress/confirmation) or when the host
            // phone currently holds an active local session on a different reader.
            closeWarmHostSession()
            val outcome = local.withDeviceHostingSession {
                try {
                    check(System.currentTimeMillis() < expires) { context.getString(R.string.remote_command_expired) }
                    repository.updateSettings(initialSettings)
                    val targetKind = readerKindForId(command.readerId)
                    repository.discoverReaders(
                        autoConnect = false,
                        includeRemoteReaders = targetKind == null || targetKind == ReaderKind.REMOTE,
                        providerKinds = targetKind?.let(::setOf),
                    )
                    if (targetKind == null) rememberCatalog()
                    val reader = repository.state.value.readers.firstOrNull { it.id == command.readerId && it.deviceId == null }
                        ?: error(context.getString(R.string.remote_reader_unavailable))
                    val connection = repository.connect(reader.id)
                    if (connection !is OperationOutcome.Success) return@withDeviceHostingSession connection
                    val actualEid = repository.state.value.euiccInfo?.eid
                    check(actualEid != null && (command.eid.isBlank() && command.action == DeviceAction.REFRESH || actualEid == command.eid)) {
                        context.getString(R.string.remote_card_changed)
                    }
                    if (command.action == DeviceAction.DOWNLOAD) {
                        progress = scope.launch {
                            repository.state.collect { state ->
                                // Keep the preview and installation progress tied to this operation.
                                val snapshot = snapshot(
                                    state = state,
                                    includeArtwork = false,
                                    includeHistory = false,
                                    includeProfileIcons = false,
                                    cachedSettings = initialSettings,
                                )
                                val update = DeviceMessage("result", requestId = requestId,
                                    snapshot = snapshot, revision = revision.incrementAndGet())
                                latest = update
                                devices.send(peer, update)
                                if (state.pendingProfileDownload != null && previewTimeout == null) {
                                    previewTimeout = scope.launch { delay(120_000); repository.cancelProfileDownload() }
                                }
                                delay(500)
                            }
                        }
                        cancellation = scope.launch {
                            while (true) {
                                if (cancelRequested.get()) repository.cancelProfileDownload()
                                delay(100)
                            }
                        }
                    }
                    check(!cancelRequested.get()) { context.getString(R.string.remote_download_cancelled) }
                    executionStarted = true
                    val result = execute(command)
                    progress?.cancelAndJoin()
                    val finalState = repository.state.value
                    if (result is OperationOutcome.Success && finalState.euiccInfo?.eid != null) {
                        rememberHostState(finalState)
                    }
                    val completed = DeviceMessage("result", requestId = requestId,
                        outcome = result, done = true, revision = revision.incrementAndGet(),
                        downloadResult = finalState.completedProfileDownload)
                    // Commit before reporting success. A repeated command can only retrieve this result.
                    if (record != null) devices.saveRecord(record.copy(result = completed))
                    committedResult = completed
                    // Report now rather than after this phone reopens its own reader.
                    val reported = completed.copy(snapshot = runCatching {
                        snapshot(
                            state = finalState,
                            includeArtwork = wantArtwork,
                            includeHistory = includeHistory,
                            includeProfileIcons = includeProfileIcons,
                            knownImages = command.knownImages,
                            cachedSettings = initialSettings,
                        )
                    }.getOrNull())
                    synchronized(recentResults) { recentResults["${peer.id}/$requestId"] = reported }
                    latest = reported
                    devices.send(peer, reported)
                    result
                } finally {
                    withContext(NonCancellable) {
                        progress?.cancelAndJoin()
                        repository.disconnectSession()
                    }
                }
            }
            if (committedResult == null) {
                val result = DeviceMessage("result", requestId = requestId, outcome = outcome, done = true,
                    revision = revision.incrementAndGet())
                if (record != null) devices.saveRecord(record.copy(result = result))
                latest = result
                devices.send(peer, result)
            }
        } catch (error: Exception) {
            progress?.cancel()
            cancellation?.cancel()
            val committed = committedResult
            if (committed != null) {
                devices.send(peer, latest?.takeIf { it.done } ?: committed)
            } else {
                val result = if (executionStarted || error is CancellationException) DeviceMessage("result", requestId = requestId,
                    outcome = OperationOutcome.Unverified(OperationFailure(context.getString(R.string.remote_title), context.getString(R.string.remote_outcome_unknown))), done = true)
                else DeviceMessage("result", requestId = requestId,
                    outcome = OperationOutcome.Failed(OperationFailure(context.getString(R.string.remote_title),
                        error.message?.take(200) ?: context.getString(R.string.remote_action_failed))), done = true)
                if (record != null) runCatching { devices.saveRecord(record.copy(result = result)) }
                devices.send(peer, result)
            }
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
            progress?.cancel()
            cancellation?.cancel()
            previewTimeout?.cancel(); previewTimeout = null
            activeId = null; activePeer = null; latest = null
            operationLock.unlock()
        }
    }

    override fun status(peer: PairedDevice, id: String) {
        val current = latest?.takeIf { activePeer == peer.id && activeId == id }
        val record = devices.record(peer.id, id)
        when {
            current != null -> devices.send(peer, current)
            record?.result != null -> devices.send(peer,
                synchronized(recentResults) { recentResults["${peer.id}/$id"] } ?: record.result)
            record == null -> devices.send(peer, DeviceMessage("missing", requestId = id))
        }
    }

    override fun decision(peer: String, id: String, confirmed: Boolean) {
        if (peer != activePeer || id != activeId) return
        if (confirmed && repository.state.value.pendingProfileDownload == null) return
        previewTimeout?.cancel(); previewTimeout = null
        if (confirmed) repository.confirmProfileDownload() else { cancelRequested.set(true); repository.cancelProfileDownload() }
    }

    override fun cancelPendingConfirmation() { if (repository.state.value.pendingProfileDownload != null) repository.cancelProfileDownload() }

    private fun validate(command: DeviceCommand) {
        require(command.readerId.length in 1..1024 && command.eid.length <= 32 && command.iccid.length <= 64)
        require(command.text.orEmpty().length <= 1024 && command.tags.size <= 32 && command.tags.all { it.length <= 80 })
        require(command.image.orEmpty().length <= 350_000)
        require(command.knownImages.size <= 256 && command.knownImages.all { ArtworkKeyRegex.matches(it) })
        command.download?.let { download ->
            app.hyperlpa.domain.model.normalizeRspServerAddress(download.smdpAddress)
            require(download.matchingId.orEmpty().length <= 4096 && download.smdpOid.orEmpty().length <= 256)
            download.withConfirmationCode(download.confirmationCode)
            require(download.hasRequiredConfirmationCode && download.imei.orEmpty().length <= 16)
        }
        if (command.action in ConfirmedActions)
            check(command.confirmed) { context.getString(R.string.remote_confirmation_required) }
        if (command.action == DeviceAction.SETTINGS) check(command.settings != null) { "Settings are required" }
        if (command.action != DeviceAction.REFRESH) require(EidRegex.matches(command.eid))
    }

    private fun resolveLocalStorageCommandState(command: DeviceCommand): LpaRepositoryState? {
        if (command.action !in LocalStorageActions) return null
        if (command.readerId.isBlank() || command.eid.isBlank()) return null
        val localState = local.localState.value
        if (localState.selectedReaderId == command.readerId &&
            localState.euiccInfo?.eid != null &&
            localState.euiccInfo.eid != command.eid
        ) {
            return null
        }
        val candidate = local.cachedStateForHost(command.readerId, command.eid)
            ?: lastHostStates[command.readerId]?.takeIf { it.euiccInfo?.eid == command.eid }
            ?: return null
        if (command.action in ProfileScopedLocalActions && candidate.profiles.none { it.iccid == command.iccid }) {
            return null
        }
        return candidate
    }

    private fun readerKindForId(readerId: String): ReaderKind? = when {
        readerId.startsWith("nbridge:") -> ReaderKind.NBRIDGE
        readerId.startsWith("omapi:") -> ReaderKind.OMAPI
        readerId.startsWith("telephony:") -> ReaderKind.TELEPHONY
        readerId.startsWith("usb:") -> ReaderKind.USB_CCID
        readerId.startsWith("ble:") -> ReaderKind.BLE
        readerId.startsWith("remote:") || readerId.startsWith("remote-unavailable:") -> ReaderKind.REMOTE
        else -> null
    }

    private suspend fun executeLocalStorageCommand(command: DeviceCommand, state: LpaRepositoryState): OperationOutcome {
        val profile = state.profiles.firstOrNull { it.iccid == command.iccid }
        if (command.action in ProfileScopedLocalActions) {
            check(profile != null) { context.getString(R.string.remote_profile_missing) }
        }
        return when (command.action) {
            DeviceAction.DELETE_HISTORY -> {
                val entry = requireNotNull(command.history)
                check(entry.eid == command.eid && history.history.value.contains(entry))
                history.delete(entry)
                OperationOutcome.Success
            }
            DeviceAction.TAGS -> {
                metadata.setTags(command.iccid, command.tags)
                OperationOutcome.Success
            }
            DeviceAction.PIN -> {
                metadata.setPinned(command.iccid, command.enabled)
                OperationOutcome.Success
            }
            DeviceAction.EUICC_NAME -> {
                metadata.setEuiccName(command.eid, command.text)
                OperationOutcome.Success
            }
            DeviceAction.REMINDER -> {
                if (command.number != null) settings.setScheduledReminders(true)
                metadata.setReminder(command.iccid, command.text.orEmpty(), command.number?.let(Instant::ofEpochMilli), command.number != null)
                OperationOutcome.Success
            }
            DeviceAction.ICON -> {
                val imageStore = ProfileIconStorage(context)
                val pending = command.image?.let { image ->
                    val bytes = RemoteArtwork.normalize(DeviceCrypto.decode(image))
                    imageStore.createPendingImport("remote-profile").also { it.stagingFile.writeBytes(bytes) }
                }
                var committed = false
                try {
                    val uri = pending?.let(imageStore::promote)
                    if (command.applyToProvider) {
                        val provider = requireNotNull(providerIconKey(profile?.providerName))
                        metadata.setProviderIconAndClearProfileOverrides(provider, uri,
                            state.profiles.filter { providerIconKey(it.providerName) == provider }.map { it.iccid })
                    } else metadata.setIconUri(command.iccid, uri, profile?.providerName)
                    committed = true
                } finally { if (!committed && pending != null) imageStore.discard(pending) }
                scope.launch { runCatching { metadata.cleanupOrphanedIconFiles() } }
                OperationOutcome.Success
            }
            DeviceAction.HIDE_PROVIDER_ICON -> {
                metadata.setProviderIconHidden(command.iccid, command.enabled, profile?.providerName)
                OperationOutcome.Success
            }
            DeviceAction.APPLY_PROVIDER_ICON -> {
                val provider = requireNotNull(providerIconKey(profile?.providerName))
                val metadataSnapshot = metadata.snapshot()
                val uri = metadataSnapshot.metadata[command.iccid]?.iconUri ?: metadataSnapshot.providerIcons[provider]
                check(uri != null)
                metadata.setProviderIconAndClearProfileOverrides(provider, uri,
                    state.profiles.filter { providerIconKey(it.providerName) == provider }.map { it.iccid })
                OperationOutcome.Success
            }
            DeviceAction.SETTINGS -> {
                settings.applyRemoteSettings(requireNotNull(command.settings))
                OperationOutcome.Success
            }
            else -> error("Unsupported operation")
        }
    }

    private suspend fun execute(command: DeviceCommand): OperationOutcome {
        val state = repository.state.value
        if (command.action in LocalStorageActions) {
            return executeLocalStorageCommand(command, state)
        }
        val profile = state.profiles.firstOrNull { it.iccid == command.iccid }
        if (command.action in ProfileScopedHardwareActions) check(profile != null) {
            context.getString(R.string.remote_profile_missing)
        }
        return when (command.action) {
            DeviceAction.READERS, DeviceAction.REFRESH -> OperationOutcome.Success
            DeviceAction.SWITCH -> repository.setProfileEnabled(command.iccid, command.enabled, command.confirmed)
            DeviceAction.DELETE -> repository.deleteProfile(command.iccid)
            DeviceAction.RENAME -> repository.renameProfile(command.iccid, command.text.orEmpty())
            DeviceAction.DOWNLOAD -> repository.downloadProfile(requireNotNull(command.download), command.confirmBeforeInstall)
            DeviceAction.PROCESS_NOTIFICATION -> repository.processNotification(requireNotNull(command.number))
            DeviceAction.DELETE_NOTIFICATION -> repository.deleteNotification(requireNotNull(command.number))
            DeviceAction.RESEND_NOTIFICATION -> {
                val entry = requireNotNull(command.history)
                check(entry.eid == command.eid && history.history.value.contains(entry))
                repository.resendNotification(entry)
            }
            DeviceAction.RESET -> repository.resetEuiccMemory()
            DeviceAction.SET_SMDP -> repository.setDefaultSmdpAddress(command.text.orEmpty())
            DeviceAction.DISCOVER -> repository.discoverProfiles(command.text)
            else -> error("Unsupported operation")
        }
    }

    private suspend fun snapshot(
        state: LpaRepositoryState = repository.state.value,
        includeArtwork: Boolean = true,
        includeHistory: Boolean = includeArtwork,
        includeProfileIcons: Boolean = includeArtwork,
        knownImages: Set<String> = emptySet(),
        includeLogs: Boolean = true,
        cachedSettings: AppSettings? = null,
    ): DeviceSnapshot {
        val ids = state.profiles.mapTo(hashSetOf()) { it.iccid }
        val extras = metadata.metadata.first().filterKeys { it in ids }
        val providers = if (includeArtwork) {
            val providerKeys = state.profiles.mapNotNullTo(hashSetOf()) { providerIconKey(it.providerName) }
            metadata.providerIcons.first().filterKeys { it in providerKeys }
        } else {
            emptyMap()
        }
        val images = linkedMapOf<String, String>()
        fun image(uri: String?): String? = uri?.let {
            if (!includeArtwork) return@let null
            runCatching {
                val (key, encoded) = RemoteArtwork.readEncoded(context, it, 256)
                if (key !in knownImages) {
                    images[key] = encoded
                }
                key
            }.getOrNull()
        }
        val currentSettings = cachedSettings ?: settings.settings.first()
        return DeviceSnapshot(
            lpa = state.copy(
                logs = if (includeLogs) state.logs.takeLast(30) else emptyList(),
                profiles = state.profiles.map {
                    if (includeProfileIcons) it else it.copy(iconBase64 = null)
                },
            ),
            metadata = extras.mapValues { (_, value) -> value.copy(iconUri = image(value.iconUri)) },
            providerIcons = if (includeArtwork) providers.mapNotNull { (key, uri) -> image(uri)?.let { key to it } }.toMap() else emptyMap(),
            euiccNames = metadata.euiccNames.first().filterKeys { it == state.euiccInfo?.eid },
            history = if (includeHistory) history.history.value.filter { it.eid == state.euiccInfo?.eid } else emptyList(),
            images = images,
            settings = RemoteSettings(
                autoLoadProfiles = currentSettings.autoLoadProfiles,
                autoLoadRemoteReaders = currentSettings.autoLoadRemoteReaders,
                enableNBridge = currentSettings.enableNBridge,
                enableOmapi = currentSettings.enableOmapi,
                enableTelephony = currentSettings.enableTelephony,
                enableUsbCcid = currentSettings.enableUsbCcid,
                enableBle = currentSettings.enableBle,
                enableRemote = currentSettings.enableRemote,
                notificationInitialLoad = currentSettings.notificationInitialLoad,
                notificationAfterSwitch = currentSettings.notificationAfterSwitch,
                notificationAfterDelete = currentSettings.notificationAfterDelete,
                notificationBeforeDownload = currentSettings.notificationBeforeDownload,
                notificationAfterDownload = currentSettings.notificationAfterDownload,
                notificationAutoSend = currentSettings.notificationAutoSend,
                notificationAutoRemove = currentSettings.notificationAutoRemove,
                scheduledReminders = currentSettings.scheduledReminders,
                loadOperatorIcons = currentSettings.loadOperatorIcons,
                estimateProfileSize = currentSettings.estimateProfileSize,
                hideProfileDeletion = currentSettings.hideProfileDeletion,
                hideEuiccMemoryReset = currentSettings.hideEuiccMemoryReset,
                apduLogging = currentSettings.apduLogging,
            ),
            logs = if (includeLogs) state.logs.takeLast(50) else emptyList(),
            artworkIncluded = includeArtwork,
            historyIncluded = includeHistory,
            profileIconsIncluded = includeProfileIcons,
        )
    }

    private fun logHostPerf(action: DeviceAction, path: String, execMs: Long, snapMs: Long, totalMs: Long) {
        if (android.util.Log.isLoggable(RemotePerfTag, android.util.Log.DEBUG)) {
            android.util.Log.d(RemotePerfTag, "host action=$action path=$path execMs=$execMs snapMs=$snapMs totalMs=$totalMs")
        }
    }

    private fun failed(id: String, message: Int) = DeviceMessage("result", requestId = id, done = true,
        outcome = OperationOutcome.Failed(OperationFailure(context.getString(R.string.remote_title), context.getString(message))))
}

private const val RemotePerfTag = "HyperLPA.RemotePerf"

private const val CatalogLifetimeMillis = 10_000L
private const val CatalogWaitMillis = 20_000L
private const val WarmSessionIdleMillis = 45_000L
private val UuidRegex = Regex("[a-f0-9-]{36}")
private val EidRegex = Regex("[0-9]{32}")
private val ArtworkKeyRegex = Regex("[A-Za-z0-9_-]{43}")
private val ReadOnlyActions = setOf(
    DeviceAction.REFRESH,
    DeviceAction.DISCOVER,
)
private val ConfirmedActions = setOf(
    DeviceAction.DELETE,
    DeviceAction.RESET,
    DeviceAction.DELETE_NOTIFICATION,
    DeviceAction.DELETE_HISTORY,
)
private val ProfileScopedHardwareActions = setOf(
    DeviceAction.SWITCH,
    DeviceAction.DELETE,
    DeviceAction.RENAME,
)
private val ProfileScopedLocalActions = setOf(
    DeviceAction.TAGS,
    DeviceAction.PIN,
    DeviceAction.REMINDER,
    DeviceAction.ICON,
    DeviceAction.HIDE_PROVIDER_ICON,
    DeviceAction.APPLY_PROVIDER_ICON,
)
private val LocalStorageActions = ProfileScopedLocalActions + setOf(
    DeviceAction.EUICC_NAME,
    DeviceAction.SETTINGS,
    DeviceAction.DELETE_HISTORY,
)
