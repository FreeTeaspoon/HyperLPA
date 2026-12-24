package app.hyperlpa.ui

import android.app.Application
import android.app.LocaleConfig
import android.app.LocaleManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.LocaleList
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.hyperlpa.BuildConfig
import app.hyperlpa.remote.DeviceCommand
import app.hyperlpa.remote.DeviceAction
import app.hyperlpa.remote.DeviceSnapshot
import app.hyperlpa.remote.RemoteArtwork
import app.hyperlpa.remote.DeviceCrypto
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepository
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.backup.HyperLpaBackupManager
import app.hyperlpa.data.cloud.NekokoCloudService
import app.hyperlpa.data.history.NotificationHistoryEntry
import app.hyperlpa.data.history.NotificationHistoryStore
import app.hyperlpa.data.metadata.PendingProfileIconImport
import app.hyperlpa.data.metadata.ProfileMetadata
import app.hyperlpa.data.metadata.ProfileIconStorage
import app.hyperlpa.data.metadata.ProfileMetadataStore
import app.hyperlpa.data.metadata.normalizeEuiccEid
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.AppSettingsStore
import app.hyperlpa.data.settings.NavigationLabels
import app.hyperlpa.data.settings.ProfileLayout
import app.hyperlpa.data.settings.PhoneFormatStrategy
import app.hyperlpa.data.settings.ProfileNameRedactionMode
import app.hyperlpa.data.settings.ProfileSort
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.data.settings.ThemeAccent
import app.hyperlpa.data.settings.ThemeMode
import app.hyperlpa.data.settings.ThemePalette
import app.hyperlpa.data.support.SupportReportBuilder
import app.hyperlpa.domain.model.DownloadRequest
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.OperationOutcome
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.provisioning.ProvisioningCoordinator
import app.hyperlpa.reminders.withProfileReminderIsolation
import app.hyperlpa.ui.components.prefetchAppIcon
import app.hyperlpa.ui.navigation.AppRoute
import app.hyperlpa.ui.navigation.AppTab
import app.hyperlpa.ui.screens.NotificationListenerAccessCache
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.Collator
import java.time.Instant
import java.util.Locale

enum class AppearanceEditorSheet {
    THEME,
    EFFECTS,
    CARDS,
    PAGE,
}

@androidx.compose.runtime.Immutable
data class AppearanceEditorState(
    val visible: Boolean = false,
    val exiting: Boolean = false,
    val applying: Boolean = false,
    val initialSheet: AppearanceEditorSheet? = null,
    val returnTab: AppTab = AppTab.SETTINGS,
    val previewTab: AppTab = AppTab.SETTINGS,
    val useSampleProfiles: Boolean = false,
    val sessionId: Int = 0,
)

data class HyperLpaUiState(
    val settingsLoaded: Boolean = false,
    val initialDataLoaded: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val lpa: LpaRepositoryState = LpaRepositoryState(),
    val searchQuery: String = "",
    val activationCodeDraft: String = "",
    val metadata: Map<String, ProfileMetadata> = emptyMap(),
    val providerIcons: Map<String, String> = emptyMap(),
    val euiccNames: Map<String, String> = emptyMap(),
    val operatorIcons: Map<String, ByteArray> = emptyMap(),
    val profileSizePredictions: Map<String, Long> = emptyMap(),
    val downloadPreviewIcon: ByteArray? = null,
    val estimatedDownloadBytes: Long? = null,
    val downloadPreviewEnrichmentLoading: Boolean = false,
    val showCancelDownloadConfirmation: Boolean = false,
    val pendingProfileDisableConfirmation: String? = null,
    val profileEnrichmentReady: Boolean = false,
    val notificationHistory: List<NotificationHistoryEntry> = emptyList(),
    val requestedProfileSwitchIccid: String? = null,
    val requestedProfileSwitchEnabled: Boolean = false,
    private val precomputedAllProfiles: List<ProfileInfo>? = null,
) {
    val currentEuiccName: String?
        get() = normalizeEuiccEid(lpa.euiccInfo?.eid)?.let { eid -> euiccNames[eid] }

    val allProfiles: List<ProfileInfo> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        precomputedAllProfiles ?: computeAllProfiles(
            profiles = lpa.profiles,
            operation = lpa.operation,
            eid = lpa.euiccInfo?.eid,
            metadata = metadata,
            providerIcons = providerIcons,
            profileSizePredictions = profileSizePredictions,
            profileSort = settings.profileSort,
            sortAscending = settings.sortAscending,
            requestedProfileSwitchIccid = requestedProfileSwitchIccid,
            requestedProfileSwitchEnabled = requestedProfileSwitchEnabled,
        )
    }

    val profiles: List<ProfileInfo> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (searchQuery.isBlank()) allProfiles else allProfiles.filter { profile ->
            profile.nickname.contains(searchQuery, ignoreCase = true) ||
                profile.name.contains(searchQuery, ignoreCase = true) ||
                profile.providerName.contains(searchQuery, ignoreCase = true) ||
                profile.iccid.contains(searchQuery, ignoreCase = true) ||
                profile.tags.any { tag -> tag.contains(searchQuery, ignoreCase = true) }
        }
    }
}

private fun computeAllProfiles(
    profiles: List<ProfileInfo>,
    operation: LpaOperation,
    eid: String?,
    metadata: Map<String, ProfileMetadata>,
    providerIcons: Map<String, String>,
    profileSizePredictions: Map<String, Long>,
    profileSort: ProfileSort,
    sortAscending: Boolean,
    requestedProfileSwitchIccid: String?,
    requestedProfileSwitchEnabled: Boolean,
): List<ProfileInfo> {
    if (profiles.isEmpty()) return emptyList()
    val operationPreview = profilesWithOptimisticSwitch(profiles, operation)
    val switchPreview = requestedProfileSwitchIccid?.let { iccid ->
        profilesWithOptimisticSwitch(
            profiles = operationPreview,
            targetIccid = iccid,
            enabled = requestedProfileSwitchEnabled,
        )
    } ?: operationPreview
    val enriched = switchPreview.map { profile ->
        val extra = metadata[profile.iccid]
        val measuredBytes = extra
            ?.installedBytes
            ?.takeIf { extra.installedEid == null || extra.installedEid == eid }
        val predictedBytes = if (measuredBytes == null) profileSizePredictions[profile.iccid] else null
        profile.copy(
            tags = extra?.tags.orEmpty(),
            reminderAt = extra?.reminderAt,
            customIconUri = resolveProfileIconUri(
                metadata = extra,
                providerName = profile.providerName,
                providerIcons = providerIcons,
            ),
            smdpAddress = extra?.smdpAddress ?: profile.smdpAddress,
            isPinned = extra?.isPinned == true,
            estimatedBytes = measuredBytes ?: predictedBytes,
            sizeIsEstimated = measuredBytes == null && predictedBytes != null,
        )
    }
    if (profileSort == ProfileSort.SLOT_ORDER) {
        val ordered = if (sortAscending) enriched else enriched.asReversed()
        val pinned = ArrayList<ProfileInfo>()
        val unpinned = ArrayList<ProfileInfo>(ordered.size)
        for (profile in ordered) {
            if (profile.isPinned) pinned.add(profile) else unpinned.add(profile)
        }
        return if (pinned.isEmpty()) ordered else pinned + unpinned
    }
    val baseComparator = when (profileSort) {
        ProfileSort.NAME -> compareBy<ProfileInfo> { it.nickname.ifBlank { it.name }.lowercase() }
        ProfileSort.PROVIDER -> compareBy { it.providerName.lowercase() }
        ProfileSort.ICCID -> compareBy { it.iccid }
        ProfileSort.STATE -> compareBy { it.state.ordinal }
        ProfileSort.SLOT_ORDER -> error("Handled above")
    }
    val directed = if (sortAscending) baseComparator else baseComparator.reversed()
    return enriched.sortedWith(compareByDescending<ProfileInfo> { it.isPinned }.then(directed))
}

internal fun resolveProfileIconUri(
    metadata: ProfileMetadata?,
    providerName: String?,
    providerIcons: Map<String, String>,
): String? = metadata?.iconUri ?: providerIconKey(providerName)
    ?.takeIf { metadata?.isProviderIconHidden != true }
    ?.let(providerIcons::get)

internal fun profilesWithOptimisticSwitch(
    profiles: List<ProfileInfo>,
    operation: LpaOperation,
): List<ProfileInfo> {
    val switching = operation as? LpaOperation.Switching ?: return profiles
    return profilesWithOptimisticSwitch(
        profiles = profiles,
        targetIccid = switching.iccid,
        enabled = switching.enable,
    )
}

internal fun profilesWithOptimisticSwitch(
    profiles: List<ProfileInfo>,
    targetIccid: String,
    enabled: Boolean,
): List<ProfileInfo> {
    val previousEnabledIccid = profiles
        .singleOrNull { profile ->
            profile.iccid != targetIccid && profile.state == ProfileState.ENABLED
        }
        ?.iccid
    return profiles.map { profile ->
        val displayedState = when {
            profile.iccid == targetIccid -> if (enabled) {
                ProfileState.ENABLED
            } else {
                ProfileState.DISABLED
            }
            enabled && profile.iccid == previousEnabledIccid -> ProfileState.DISABLED
            else -> profile.state
        }
        if (displayedState == profile.state) profile else profile.copy(state = displayedState)
    }
}

class HyperLpaViewModel(
    application: Application,
    private val settingsStore: AppSettingsStore,
    private val metadataStore: ProfileMetadataStore,
    private val repository: LpaRepository,
    private val cloudService: NekokoCloudService,
    private val notificationHistoryStore: NotificationHistoryStore,
    private val supportReportBuilder: SupportReportBuilder,
    private val provisioningCoordinator: ProvisioningCoordinator,
    initialSettings: AppSettings,
) : AndroidViewModel(application) {
    internal val remoteDevices = (application as app.hyperlpa.HyperLpaApplication).remoteDevices
    internal val phoneNotificationApps = phoneNotificationApps(
        states = remoteDevices.ui,
        scope = viewModelScope,
        defaultMessagesApp = { runCatching { android.provider.Telephony.Sms.getDefaultSmsPackage(application) }.getOrNull() },
        label = { app.hyperlpa.ui.components.appLabel(application, it) },
    )
    private val backupManager = HyperLpaBackupManager(application, settingsStore, metadataStore)
    private val profileIconStorage = ProfileIconStorage(application)
    private val backStack = navBackStackOf(AppRoute.Shell)
    val navigationBackStack: NavBackStack = backStack

    // Snapshot state, not flows: the display must see these in the same frame as the back stack.
    var operationPopupLocked by mutableStateOf(false)
        private set
    private var backAfterOperation = false
    private val popupLockOwners = mutableSetOf<String>()
    fun refreshAppLanguage(configurationLocales: LocaleList? = null) {
        if (configurationLocales != null && configurationLocales == lastRefreshedConfigurationLocales) {
            return
        }
        if (configurationLocales != null) {
            lastRefreshedConfigurationLocales = configurationLocales
        }
        appLanguageRefreshJob?.cancel()
        appLanguageRefreshJob = viewModelScope.launch {
            appLanguageMutex.withLock {
                val cachedOptions = cachedLanguageOptions
                val languageState = withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val options = cachedOptions ?: loadAppLanguageOptions(app)
                    val current = app.getSystemService(LocaleManager::class.java)?.applicationLocales?.get(0)
                    AppLanguageState(options, resolveSelectedLanguageIndex(options, current))
                }
                cachedLanguageOptions = languageState.options
                _appLanguageState.value = languageState
            }
        }
    }

    fun selectAppLanguage(index: Int) {
        viewModelScope.launch {
            appLanguageMutex.withLock {
                val current = _appLanguageState.value
                val targetLocale = current.options.getOrNull(index)?.locale
                val locales = targetLocale?.let { LocaleList(it) } ?: LocaleList.getEmptyLocaleList()
                val applied = withContext(Dispatchers.IO) {
                    val localeManager = getApplication<Application>().getSystemService(LocaleManager::class.java)
                        ?: return@withContext false
                    localeManager.applicationLocales = locales
                    true
                }
                if (applied) {
                    _appLanguageState.value = current.copy(selectedIndex = if (targetLocale != null) index else -1)
                }
            }
        }
    }

    fun updateOperationPopupLock(locked: Boolean, owner: String = "lpa") {
        if (locked) popupLockOwners.add(owner) else popupLockOwners.remove(owner)
        operationPopupLocked = popupLockOwners.isNotEmpty()
        if (!operationPopupLocked && backAfterOperation) { backAfterOperation = false; navigateBack() }
    }

    var firstRunHandoffPending by mutableStateOf(false)
        private set
    var instantNavigation by mutableStateOf(false)
        private set
    // Pull-to-refresh settles as finished unless it sees the refresh in the gesture's own frame,
    // which the repository cannot guarantee once the refresh waits for a lock or a paired device.
    var profileRefreshPending by mutableStateOf(false)
        private set
    var profileRetryPending by mutableStateOf(false)
        private set
    private var startRouteResolved = false
    private val _selectedTab = MutableStateFlow(AppTab.PROFILES)
    val selectedTab = _selectedTab.asStateFlow()
    private val searchQuery = MutableStateFlow("")
    private var readerConnectionJob: Job? = null
    private val activationCodeDraft = MutableStateFlow("")
    private val cloudProfileData = MutableStateFlow(CloudProfileData())
    private val cloudRefreshToken = MutableStateFlow(0)
    private val cloudProfileDataCache = object :
        LinkedHashMap<CloudEnrichmentKey, CloudProfileData>(4, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<CloudEnrichmentKey, CloudProfileData>,
        ): Boolean = size > MaxCloudProfileSnapshots
    }
    private val downloadPreviewCloudData = MutableStateFlow(DownloadPreviewCloudData())
    private var suppressedCloudProfileSource: CloudEnrichmentKey? = null
    private var suppressedDownloadPreviewSource: DownloadPreviewCloudSourceKey? = null
    private val showCancelDownloadConfirmation = MutableStateFlow(false)
    private val pendingProfileDisableConfirmation = MutableStateFlow<String?>(null)
    private val requestedProfileSwitch = MutableStateFlow<ProfileSwitchRequest?>(null)
    private var profileSwitchRequestSequence = 0L
    private val cloudEnrichmentSemaphore = Semaphore(CloudEnrichmentConcurrency)
    // Serializes settings/profile-metadata edits with backup snapshots and restores. Repository
    // operations have their own mutex; restore additionally acquires that barrier before commit.
    private val dataMutationMutex = Mutex()
    private val _backupOperationInProgress = MutableStateFlow(false)
    val backupOperationInProgress = _backupOperationInProgress.asStateFlow()
    private val _backupOperationKind = MutableStateFlow<BackupOperationKind?>(null)
    val backupOperationKind = _backupOperationKind.asStateFlow()
    private val _appLanguageState = MutableStateFlow(AppLanguageState())
    val appLanguageState = _appLanguageState.asStateFlow()
    private val appLanguageMutex = Mutex()
    private var appLanguageRefreshJob: Job? = null
    private var lastRefreshedConfigurationLocales: LocaleList? = null
    private var cachedLanguageOptions: List<AppLanguageOption>? = null
    val batchDownloadState = provisioningCoordinator.batchState
    val singleDownloadActive = provisioningCoordinator.singleDownloadActive
    private var simStateRefreshJob: Job? = null
    private var profileDownloadFinishInProgress = false
    private var pendingBackupPassword: CharArray? = null
    private var notificationPermissionContinuation: ((Boolean) -> Unit)? = null
    private var runtimePermissionRequestInProgress = false
    private var onboardingReaderSetupStarted = false
    var finishingFirstRun by mutableStateOf(false)
        private set

    private val _appearanceDraft = MutableStateFlow<AppSettings?>(null)
    private val _appearanceEditor = MutableStateFlow(AppearanceEditorState())
    val appearanceEditor = _appearanceEditor.asStateFlow()
    private val effectiveSettings = combine(
        settingsStore.settings,
        _appearanceDraft,
    ) { persisted, draft -> draft ?: persisted }

    private var cachedAllProfilesKey: AllProfilesCacheKey? = null
    private var cachedAllProfilesValue: List<ProfileInfo> = emptyList()

    @Suppress("UNCHECKED_CAST")
    val state = combine(
        effectiveSettings,
        repository.state,
        searchQuery,
        activationCodeDraft,
        metadataStore.metadata,
        metadataStore.providerIcons,
        cloudRefreshToken,
        cloudProfileData,
        downloadPreviewCloudData,
        showCancelDownloadConfirmation,
        notificationHistoryStore.history,
        pendingProfileDisableConfirmation,
        metadataStore.euiccNames,
        requestedProfileSwitch,
        remoteDevices.view,
    ) { values ->
        val settings = values[0] as AppSettings
        val lpa = values[1] as LpaRepositoryState
        val remote = (values[14] as DeviceSnapshot?).takeIf {
            lpa.selectedReader?.deviceId != null && it?.lpa?.selectedReaderId == lpa.selectedReaderId
        }
        val metadata = remote?.metadata ?: values[4] as Map<String, ProfileMetadata>
        val providerIcons = remote?.providerIcons ?: values[5] as Map<String, String>
        val refreshToken = values[6] as Int
        val previewCloudData = values[8] as DownloadPreviewCloudData
        val requestedSwitch = values[13] as ProfileSwitchRequest?
        val expectedCloudInput = CloudInputs(
            loadOperatorIcons = settings.loadOperatorIcons,
            estimateProfileSize = settings.estimateProfileSize,
            profiles = lpa.profiles,
            eid = lpa.euiccInfo?.eid,
            metadata = metadata,
            refreshToken = refreshToken,
        )
        val expectedEnrichmentKey = expectedCloudInput.enrichmentKey
        // A card shown again, as after a reader switch, uses its cached cloud data in the same
        // update as its profiles, so its operator icons never arrive a frame after the list.
        val cloudData = (values[7] as CloudProfileData).let { current ->
            val sourceKey = expectedEnrichmentKey.copy(refreshToken = 0)
            current.takeIf { it.input?.enrichmentKey == expectedEnrichmentKey }
                ?: cachedCloudProfileData(sourceKey)
                    ?.takeIf { suppressedCloudProfileSource != sourceKey }
                    ?.copy(input = expectedCloudInput)
                ?: current
        }
        val allProfilesKey = AllProfilesCacheKey(
            profiles = lpa.profiles,
            switchingOperation = lpa.operation as? LpaOperation.Switching,
            eid = lpa.euiccInfo?.eid,
            metadata = metadata,
            providerIcons = providerIcons,
            profileSizePredictions = cloudData.profileSizePredictions,
            profileSort = settings.profileSort,
            sortAscending = settings.sortAscending,
            requestedProfileSwitchIccid = requestedSwitch?.iccid,
            requestedProfileSwitchEnabled = requestedSwitch?.enabled ?: false,
        )
        val precomputedProfiles = if (cachedAllProfilesKey == allProfilesKey) {
            cachedAllProfilesValue
        } else {
            computeAllProfiles(
                profiles = lpa.profiles,
                operation = lpa.operation,
                eid = lpa.euiccInfo?.eid,
                metadata = metadata,
                providerIcons = providerIcons,
                profileSizePredictions = cloudData.profileSizePredictions,
                profileSort = settings.profileSort,
                sortAscending = settings.sortAscending,
                requestedProfileSwitchIccid = requestedSwitch?.iccid,
                requestedProfileSwitchEnabled = requestedSwitch?.enabled ?: false,
            ).also { computed ->
                cachedAllProfilesKey = allProfilesKey
                cachedAllProfilesValue = computed
            }
        }
        HyperLpaUiState(
            settingsLoaded = true,
            initialDataLoaded = true,
            settings = settings,
            lpa = lpa,
            searchQuery = values[2] as String,
            activationCodeDraft = values[3] as String,
            metadata = metadata,
            providerIcons = providerIcons,
            operatorIcons = cloudData.operatorIcons,
            profileSizePredictions = cloudData.profileSizePredictions,
            downloadPreviewIcon = previewCloudData.operatorIcon,
            estimatedDownloadBytes = previewCloudData.estimatedBytes,
            downloadPreviewEnrichmentLoading = previewCloudData.loading,
            showCancelDownloadConfirmation = values[9] as Boolean,
            notificationHistory = remote?.history ?: values[10] as List<NotificationHistoryEntry>,
            pendingProfileDisableConfirmation = values[11] as String?,
            euiccNames = remote?.euiccNames ?: values[12] as Map<String, String>,
            requestedProfileSwitchIccid = requestedSwitch?.iccid,
            requestedProfileSwitchEnabled = requestedSwitch?.enabled ?: false,
            profileEnrichmentReady = lpa.profiles.isEmpty() ||
                (!settings.loadOperatorIcons && !settings.estimateProfileSize) ||
                (cloudData.complete && cloudData.input?.enrichmentKey == expectedEnrichmentKey),
            precomputedAllProfiles = precomputedProfiles,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HyperLpaUiState(
            settingsLoaded = true,
            settings = initialSettings,
            lpa = repository.state.value,
        ),
    )

    init {
        refreshAppLanguage(getApplication<Application>().resources.configuration.locales)
        viewModelScope.launch(Dispatchers.IO) {
            // Defer launcher icon prefetching until onboarding finishes so first-launch animation stays free of PM/GC stalls.
            if (!initialSettings.compatibilityWizardCompleted) {
                settingsStore.settings.first { it.compatibilityWizardCompleted }
            }
            val application = getApplication<Application>()
            runCatching { NotificationListenerAccessCache.refresh(application) }
            val iconPx = kotlin.math.round(40f * application.resources.displayMetrics.density).toInt().coerceAtLeast(1)
            runCatching { prefetchAppIcon(application, application.packageName, iconPx) }
            val apps = phoneNotificationApps.first { it != null }.orEmpty()
            for ((pkg, _) in apps.take(16)) {
                runCatching { prefetchAppIcon(application, pkg, iconPx) }
            }
        }
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                repository.updateSettings(settings)
                if (!repository.state.value.initialized && settings.compatibilityWizardCompleted) {
                    repository.discoverReaders(autoConnect = settings.autoLoadProfiles)
                }
            }
        }
        viewModelScope.launch {
            repository.localState
                .map { lpa ->
                    lpa.profiles.associate { profile -> profile.iccid to profile.providerName }
                }
                .distinctUntilChanged()
                .collect { providerNamesByIccid ->
                    dataMutationMutex.withLock {
                        metadataStore.recordProviderIdentities(providerNamesByIccid)
                    }
                }
        }
        viewModelScope.launch {
            combine(
                settingsStore.settings,
                repository.state,
                metadataStore.metadata,
                cloudRefreshToken,
                remoteDevices.view,
            ) { settings, lpa, metadata, refreshToken, remote ->
                CloudInputs(
                    loadOperatorIcons = settings.loadOperatorIcons,
                    estimateProfileSize = settings.estimateProfileSize,
                    profiles = lpa.profiles,
                    eid = lpa.euiccInfo?.eid,
                    metadata = remote?.metadata?.takeIf {
                        lpa.selectedReader?.deviceId != null && remote.lpa.selectedReaderId == lpa.selectedReaderId
                    } ?: metadata,
                    refreshToken = refreshToken,
                )
            }
                .distinctUntilChanged { previous, current ->
                    previous.enrichmentKey == current.enrichmentKey
                }
                .collectLatest { input ->
                    val sourceKey = input.enrichmentKey.copy(refreshToken = 0)
                    if (suppressedCloudProfileSource == sourceKey) {
                        cloudProfileData.value = CloudProfileData(input = input)
                        return@collectLatest
                    }
                    suppressedCloudProfileSource = null
                    cachedCloudProfileData(sourceKey)?.let { cached ->
                        cloudProfileData.value = cached.copy(input = input)
                    }
                    val refreshed = supervisorScope {
                        val icons = async {
                            if (!input.loadOperatorIcons) return@async emptyMap()
                            var accumulated = cachedCloudProfileData(sourceKey)?.operatorIcons.orEmpty()
                            var lastPublishedAt = 0L
                            var dirty = false
                            input.profiles.take(MaxUiOperatorIconEntries).map { profile ->
                                async<Unit> {
                                    val icon = cloudEnrichmentSemaphore.withPermit {
                                        try {
                                            cloudService.loadOperatorIcon(profile)
                                        } catch (error: Throwable) {
                                            if (error is CancellationException) throw error
                                            null
                                        }
                                    }
                                    // These children resume on the ViewModel dispatcher. Batch
                                    // incremental emissions so large cards don't trigger N rebuilds.
                                    if (icon != null) {
                                        accumulated = boundedOperatorIconMap(
                                            (accumulated + (profile.iccid to icon)).toList(),
                                        )
                                        dirty = true
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        if (now - lastPublishedAt >= 120L) {
                                            lastPublishedAt = now
                                            dirty = false
                                            val partial = CloudProfileData(
                                                input = input,
                                                operatorIcons = accumulated,
                                                profileSizePredictions = cachedCloudProfileData(sourceKey)
                                                    ?.profileSizePredictions.orEmpty(),
                                                complete = false,
                                            )
                                            cacheCloudProfileData(sourceKey, partial)
                                            cloudProfileData.value = partial
                                        }
                                    }
                                }
                            }.awaitAll()
                            if (dirty) {
                                val partial = CloudProfileData(
                                    input = input,
                                    operatorIcons = accumulated,
                                    profileSizePredictions = cachedCloudProfileData(sourceKey)
                                        ?.profileSizePredictions.orEmpty(),
                                    complete = false,
                                )
                                cacheCloudProfileData(sourceKey, partial)
                                cloudProfileData.value = partial
                            }
                            accumulated
                        }

                        val sizes = async {
                            if (!input.estimateProfileSize) return@async emptyMap()
                            val candidates = input.profiles.filter { profile ->
                                input.metadata[profile.iccid]?.let { metadata ->
                                    metadata.installedBytes != null &&
                                        (metadata.installedEid == null || metadata.installedEid == input.eid)
                                } != true
                            }
                            if (candidates.isEmpty()) return@async emptyMap()
                            val results = LinkedHashMap<String, Long>(candidates.size)
                            for (profile in candidates) {
                                val enriched = profile.copy(
                                    smdpAddress = input.metadata[profile.iccid]?.smdpAddress
                                        ?: profile.smdpAddress,
                                )
                                val size = try {
                                    cloudService.predictProfileSize(
                                        profile = enriched,
                                        eid = input.eid,
                                    )
                                } catch (error: Throwable) {
                                    if (error is CancellationException) throw error
                                    null
                                }
                                if (size != null) results[profile.iccid] = size
                            }
                            results
                        }

                        CloudProfileData(
                            input = input,
                            operatorIcons = icons.await(),
                            profileSizePredictions = sizes.await(),
                        )
                    }
                    cacheCloudProfileData(sourceKey, refreshed)
                    cloudProfileData.value = refreshed
                }
        }
        viewModelScope.launch {
            combine(
                settingsStore.settings,
                repository.state.map { it.pendingProfileDownload },
                repository.state.map { it.euiccInfo?.eid },
                cloudRefreshToken,
            ) { settings, preview, eid, refreshToken ->
                DownloadPreviewCloudInput(settings, preview, eid, refreshToken)
            }
                .distinctUntilChanged()
                .collectLatest { input ->
                    if (suppressedDownloadPreviewSource == input.sourceKey) {
                        downloadPreviewCloudData.value = DownloadPreviewCloudData()
                        return@collectLatest
                    }
                    suppressedDownloadPreviewSource = null
                    val preview = input.preview
                    if (preview == null) {
                        if (repository.state.value.completedProfileDownload == null) {
                            downloadPreviewCloudData.value = DownloadPreviewCloudData()
                        } else {
                            // Keep the icon shown on the confirmation page available while the
                            // completed-download result is displayed. It is cleared when the
                            // result route is finished or when a new preview starts.
                            downloadPreviewCloudData.value = downloadPreviewCloudData.value.copy(
                                estimatedBytes = null,
                                loading = false,
                            )
                        }
                        return@collectLatest
                    }
                    val loadIcon = input.settings.loadOperatorIcons
                    val estimateSize = input.settings.estimateProfileSize
                    downloadPreviewCloudData.value = DownloadPreviewCloudData(
                        loading = loadIcon || estimateSize,
                    )
                    downloadPreviewCloudData.value = supervisorScope {
                        val icon = async {
                            if (!loadIcon) return@async null
                            try {
                                cloudService.loadOperatorIcon(preview.profile)
                            } catch (error: Throwable) {
                                if (error is CancellationException) throw error
                                null
                            }
                        }
                        val size = async {
                            if (!estimateSize) return@async null
                            try {
                                cloudService.predictProfileSize(
                                    profile = preview.profile,
                                    eid = input.eid,
                                )
                            } catch (error: Throwable) {
                                if (error is CancellationException) throw error
                                null
                            }
                        }
                        DownloadPreviewCloudData(
                            operatorIcon = icon.await(),
                            estimatedBytes = size.await(),
                        )
                    }
                }
        }
        viewModelScope.launch {
            repository.state.collect { lpa ->
                pendingProfileDisableConfirmation.value?.let { pendingIccid ->
                    val stillEnabled = lpa.profiles.any { profile ->
                        profile.iccid == pendingIccid && profile.state == ProfileState.ENABLED
                    }
                    if (!stillEnabled) pendingProfileDisableConfirmation.value = null
                }
                val top = backStack.lastOrNull()
                when {
                    lpa.pendingProfileDownload != null &&
                        (lpa.operation as? LpaOperation.Downloading)?.stage ==
                        app.hyperlpa.domain.model.DownloadStage.CONFIRMING &&
                        top == AppRoute.DownloadProfile -> {
                        backStack.add(AppRoute.ConfirmProfileDownload)
                    }
                    lpa.completedProfileDownload != null &&
                        lpa.operation is LpaOperation.Idle &&
                        top !is AppRoute.ProfileDownloadResult -> {
                        val resultRoute = AppRoute.ProfileDownloadResult(lpa.completedProfileDownload)
                        if (top == AppRoute.ConfirmProfileDownload) {
                            backStack.add(resultRoute)
                        } else {
                            backStack.removeAll { route ->
                                route == AppRoute.DownloadProfile ||
                                    route == AppRoute.ConfirmProfileDownload ||
                                    route is AppRoute.ProfileDownloadResult
                            }
                            backStack.add(resultRoute)
                        }
                        showCancelDownloadConfirmation.value = false
                    }
                    lpa.pendingProfileDownload == null &&
                        lpa.completedProfileDownload == null &&
                        lpa.operation is LpaOperation.Idle &&
                        top == AppRoute.ConfirmProfileDownload -> {
                        backStack.removeAt(backStack.lastIndex)
                        showCancelDownloadConfirmation.value = false
                    }
                }
            }
        }
        viewModelScope.launch {
            var firstEmission = true
            provisioningCoordinator.batchState.collect { batch ->
                if (firstEmission && batch.running && backStack.lastOrNull() == AppRoute.Shell) {
                    backStack.add(AppRoute.BatchDownload)
                }
                firstEmission = false
            }
        }
    }

    internal val phoneInboxTarget = MutableStateFlow<app.hyperlpa.ui.screens.PhoneInboxTarget?>(null)

    fun openPhoneInbox(deviceId: String, entryId: String) {
        backStack.clear()
        backStack.add(AppRoute.Shell)
        _selectedTab.value = AppTab.NOTIFICATIONS
        phoneInboxTarget.value = app.hyperlpa.ui.screens.PhoneInboxTarget(deviceId, entryId)
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    internal fun selectedTabSnapshot(): AppTab = _selectedTab.value

    fun navigationSnapshot(): NavigationSnapshot = NavigationSnapshot(
        selectedTab = selectedTabSnapshot().name,
        route = backStack.lastOrNull().toPersistedRoute(),
        routes = backStack.mapNotNull { it.toPersistedRoute() },
    )

    fun resolveStartRoute(settings: AppSettings) {
        if (startRouteResolved) return
        if (shouldOpenCompatibilityWizard(
                settingsLoaded = true,
                wizardCompleted = settings.compatibilityWizardCompleted,
                activationCodeDraft = activationCodeDraft.value,
                currentRoute = backStack.singleOrNull() as? AppRoute,
            )
        ) {
            backStack[0] = AppRoute.FirstRunSetup
        }
        startRouteResolved = true
    }

    fun restoreNavigation(snapshot: NavigationSnapshot) {
        _selectedTab.value = AppTab.entries.firstOrNull { it.name == snapshot.selectedTab }
            ?: AppTab.PROFILES
        val routes = snapshot.routes.mapNotNull { it.toAppRoute() }
        val restoredRoute = snapshot.route.toAppRoute()
        backStack.clear()
        if (routes.isNotEmpty()) {
            if (routes.first() == AppRoute.FirstRunSetup && AppRoute.Shell !in routes) {
                backStack.addAll(routes)
            } else {
                backStack.add(AppRoute.Shell)
                backStack.addAll(routes.filter { it != AppRoute.Shell && it != AppRoute.FirstRunSetup })
            }
            return
        }
        if (restoredRoute == AppRoute.FirstRunSetup) {
            backStack.add(AppRoute.FirstRunSetup)
            return
        }
        backStack.add(AppRoute.Shell)
        if (restoredRoute != null && restoredRoute != AppRoute.Shell) {
            backStack.add(restoredRoute)
        }
    }

    private val routeGuard = app.hyperlpa.ui.navigation.RouteTransitionGuard(backStack)

    fun navigate(route: AppRoute, expected: NavKey? = backStack.lastOrNull()) {
        if (firstRunHandoffPending || instantNavigation || profileDownloadFinishInProgress) return
        if (routeGuard.open(expected, route)) backStack.add(route)
    }

    fun navigateBack() = navigateBack(backStack.lastOrNull())

    fun navigateBack(expected: NavKey?) {
        if (!routeGuard.back(expected) || firstRunHandoffPending || instantNavigation) return
        if (operationPopupLocked) { backAfterOperation = true; return }
        if (profileDownloadFinishInProgress) return
        fun pop() {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        }
        when (backStack.lastOrNull()) {
            AppRoute.ConfirmProfileDownload -> {
                val operation = repository.state.value.operation as? LpaOperation.Downloading
                if (operation?.stage == app.hyperlpa.domain.model.DownloadStage.CONFIRMING) {
                    showCancelDownloadConfirmation.value = true
                }
            }
            AppRoute.DownloadProfile -> {
                pop()
                activationCodeDraft.value = ""
                if (singleDownloadActive.value) provisioningCoordinator.cancelSingleDownload()
            }
            AppRoute.CompatibilityWizard -> dismissCompatibilityWizard()
            is AppRoute.ProfileDownloadResult -> finishProfileDownload()
            else -> pop()
        }
    }

    fun updateSearchQuery(value: String) {
        searchQuery.value = value.take(MaxSearchQueryCharacters)
    }

    fun handleActivationCode(value: String): Boolean {
        val activationCode = extractActivationCode(value) ?: return false
        activationCodeDraft.value = activationCode
        if (backStack.lastOrNull() != AppRoute.FirstRunSetup &&
            state.value.settings.compatibilityWizardCompleted) {
            navigate(AppRoute.DownloadProfile)
        }
        return true
    }

    fun finishQrScan(value: String?): Int? {
        if (backStack.lastOrNull() != AppRoute.ScanQrCode) return null
        navigateBack(AppRoute.ScanQrCode)
        return when {
            value == null -> R.string.activation_error_qr_read
            !handleActivationCode(value) -> R.string.activation_error_invalid
            else -> null
        }
    }

    fun setActivationCodeDraft(value: String) {
        activationCodeDraft.value = value
    }

    fun refreshReaders(): Job = viewModelScope.launch {
        dataMutationMutex.withLock {
            if (!onboardingReaderSetupStarted && !settingsStore.settings.first().compatibilityWizardCompleted) return@withLock
            repository.discoverReaders(autoConnect = true, includeRemoteReaders = true)
        }
    }

    suspend fun enableOnboardingReader(reader: OnboardingReader): Boolean = try {
        onboardingReaderSetupStarted = true
        dataMutationMutex.withLock {
            when (reader) {
                OnboardingReader.PHONE -> {
                    settingsStore.setEnableNBridge(true)
                    settingsStore.setEnableOmapi(true)
                }
                OnboardingReader.USB -> settingsStore.setEnableUsbCcid(true)
                OnboardingReader.BLUETOOTH -> settingsStore.setEnableBle(true)
                OnboardingReader.PAIRED_DEVICE -> Unit
            }
            repository.updateSettings(settingsStore.settings.first())
        }
        true
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        repository.reportFailure(error)
        false
    }

    fun checkOnboardingReader(reader: OnboardingReader): Job = viewModelScope.launch {
        try {
            dataMutationMutex.withLock {
                repository.updateSettings(settingsStore.settings.first())
                repository.discoverReaders(autoConnect = false, includeRemoteReaders = reader == OnboardingReader.PAIRED_DEVICE)
                val candidates = repository.state.value.readers.filter { it.available && reader.accepts(it) }
                    .sortedBy { it.eid == null }
                for (candidate in candidates) {
                    if (repository.connect(candidate.id) is OperationOutcome.Success) {
                        settingsStore.setLastReaderId(candidate.id)
                        break
                    }
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            repository.reportFailure(error)
        }
    }
    fun onSimStateChanged() {
        if (!onboardingReaderSetupStarted && !state.value.settings.compatibilityWizardCompleted) return
        simStateRefreshJob?.cancel()
        simStateRefreshJob = viewModelScope.launch {
            delay(1_200)
            if (repository.state.value.operation !is LpaOperation.Idle) return@launch
            repository.discoverReaders(autoConnect = true)
        }
    }
    fun connectReader(readerId: String) {
        val operation = repository.state.value.operation
        if (operationPopupLocked || dataMutationMutex.isLocked || requestedProfileSwitch.value != null ||
            singleDownloadActive.value || batchDownloadState.value.running ||
            operation !is LpaOperation.Idle && operation !is LpaOperation.Connecting
        ) return
        readerConnectionJob?.cancel()
        // Publish the target before yielding. Connections can be replaced; card mutations cannot.
        readerConnectionJob = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (repository.connect(readerId) is OperationOutcome.Success) {
                    coroutineContext.ensureActive()
                    settingsStore.setLastReaderId(readerId)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                repository.reportFailure(error)
            }
        }
    }
    fun disconnectReader() = launch { repository.disconnectSession() }
    fun refreshProfiles() = requestProfileRefresh(fromPull = true)

    fun retryProfiles() = requestProfileRefresh(fromPull = false)

    private fun requestProfileRefresh(fromPull: Boolean) {
        if (profileRefreshPending || profileRetryPending) return
        profileRefreshPending = fromPull
        profileRetryPending = !fromPull
        val clearPending = {
            profileRefreshPending = false
            profileRetryPending = false
        }
        readerAction(onRejected = clearPending) {
            try {
                repository.refresh()
            } finally {
                clearPending()
            }
        }
    }
    fun setProfileEnabled(iccid: String, enabled: Boolean) {
        if (operationPopupLocked || requestedProfileSwitch.value != null || dataMutationMutex.isLocked || readerConnectionJob?.isActive == true ||
            repository.state.value.readerSnapshotPendingRefresh ||
            repository.state.value.operation !is LpaOperation.Idle
        ) return
        val profiles = state.value.profiles
        if (requiresLastEnabledProfileConfirmation(profiles, iccid, enabled)) {
            pendingProfileDisableConfirmation.value = iccid
            return
        }
        if (enabled && pendingProfileDisableConfirmation.value == iccid) {
            pendingProfileDisableConfirmation.value = null
        }
        enqueueProfileSwitch(iccid, enabled)
    }
    fun enableProfileFromDownloadResult(iccid: String) {
        if (iccid.isBlank()) return
        setProfileEnabled(iccid, enabled = true)
        finishProfileDownload()
    }
    fun cancelLastEnabledProfileDisable() {
        pendingProfileDisableConfirmation.value = null
    }
    fun confirmLastEnabledProfileDisable() {
        val iccid = pendingProfileDisableConfirmation.value ?: return
        pendingProfileDisableConfirmation.value = null
        val stillEnabled = repository.state.value.profiles.any { profile ->
            profile.iccid == iccid && profile.state == ProfileState.ENABLED
        }
        if (stillEnabled) enqueueProfileSwitch(iccid, enabled = false, allowDisconnect = true)
    }
    fun deleteProfile(iccid: String, onComplete: (Boolean) -> Unit = {}) = readerAction(onRejected = { onComplete(false) }) {
        onComplete(repository.deleteProfile(iccid) is OperationOutcome.Success)
    }
    fun renameProfile(iccid: String, nickname: String) = readerAction { repository.renameProfile(iccid, nickname) }
    fun downloadProfile(request: DownloadRequest): Boolean = readerConnectionJob?.isActive != true &&
        provisioningCoordinator.startSingleDownload(request)
    fun startBatchDownload(requests: List<DownloadRequest>) {
        provisioningCoordinator.startBatchDownload(requests)
    }
    fun resumeBatchDownload() {
        provisioningCoordinator.resumeInterruptedBatch()
    }
    fun retryFailedBatchDownload() {
        provisioningCoordinator.retryFailedBatch()
    }
    fun cancelBatchDownload() = provisioningCoordinator.cancelBatchDownload()
    fun clearBatchDownload() = provisioningCoordinator.clearBatchDownload()
    fun confirmProfileDownload() = provisioningCoordinator.confirmSingleDownload()
    fun cancelProfileDownload() = provisioningCoordinator.cancelSingleDownload()
    fun dismissCancelProfileDownload() {
        showCancelDownloadConfirmation.value = false
    }
    fun confirmCancelProfileDownload() {
        showCancelDownloadConfirmation.value = false
        if (backStack.lastOrNull() == AppRoute.ConfirmProfileDownload) {
            backStack.removeAt(backStack.lastIndex)
        }
        provisioningCoordinator.cancelSingleDownload()
    }
    fun finishProfileDownload() {
        if (profileDownloadFinishInProgress || backStack.lastOrNull() !is AppRoute.ProfileDownloadResult) return
        profileDownloadFinishInProgress = true
        val predecessor = backStack.getOrNull(backStack.lastIndex - 1)
        if (predecessor == AppRoute.Shell || predecessor is AppRoute.ProfileDownloadHistorySlot) {
            popProfileDownloadResult()
        }
    }

    fun onProfileDownloadResultSettled(route: AppRoute.ProfileDownloadResult) {
        if (backStack.lastOrNull() != route) return
        val previousIndex = backStack.lastIndex - 1
        if (previousIndex > 0 && backStack[previousIndex] !is AppRoute.ProfileDownloadHistorySlot) {
            backStack[previousIndex] = AppRoute.ProfileDownloadHistorySlot(slot = 0)
        } else if (profileDownloadFinishInProgress) {
            popProfileDownloadResult()
        }
    }

    private fun popProfileDownloadResult() {
        showCancelDownloadConfirmation.value = false
        activationCodeDraft.value = ""
        _selectedTab.value = AppTab.PROFILES
        repository.clearProfileDownloadResult()
        downloadPreviewCloudData.value = DownloadPreviewCloudData()
        backStack.removeAt(backStack.lastIndex)
        if (backStack.lastOrNull() == AppRoute.Shell) profileDownloadFinishInProgress = false
    }

    fun onProfileDownloadHistorySettled(route: AppRoute.ProfileDownloadHistorySlot) {
        if (!profileDownloadFinishInProgress || backStack.lastOrNull() != route) return
        instantNavigation = true
        backStack.removeAll { it != AppRoute.Shell }
        profileDownloadFinishInProgress = false
    }
    fun processNotification(sequenceNumber: Long) = readerAction { repository.processNotification(sequenceNumber) }
    fun deleteNotification(sequenceNumber: Long) = readerAction { repository.deleteNotification(sequenceNumber) }
    fun resendNotification(entry: NotificationHistoryEntry) = readerAction {
        repository.resendNotification(entry)
    }
    fun refreshNotificationHistory(): Job = viewModelScope.launch {
        try {
            dataMutationMutex.withLock {
                if (remoteDevices.isSelected) repository.refresh() else notificationHistoryStore.reload()
            }
        } catch (error: Exception) { repository.reportFailure(error) }
    }
    fun clearLocalNotificationHistory(onComplete: (Boolean) -> Unit) = launch {
        if (remoteDevices.isSelected) { onComplete(false); return@launch }
        try { notificationHistoryStore.clear(); onComplete(true) }
        catch (error: Exception) { repository.reportFailure(error); onComplete(false) }
    }
    fun deleteNotificationHistoryEntry(entry: NotificationHistoryEntry) = readerAction {
        if (remoteDevices.isSelected) remoteDevices.execute(DeviceCommand(DeviceAction.DELETE_HISTORY, history = entry, confirmed = true))
        else notificationHistoryStore.delete(entry)
    }
    fun resetEuiccMemory() = readerAction(repository::resetEuiccMemory)
    fun setDefaultSmdpAddress(address: String) = readerAction {
        repository.setDefaultSmdpAddress(address)
    }
    fun discoverProfiles(smdsAddress: String?) = readerAction {
        repository.discoverProfiles(smdsAddress)
    }
    fun useDiscoveredSmdpAddress(address: String) {
        if (!routeGuard.open(AppRoute.EuiccDetails, AppRoute.DownloadProfile)) return
        activationCodeDraft.value = address
        navigate(AppRoute.DownloadProfile, AppRoute.EuiccDetails)
    }
    fun clearFailure() = repository.clearFailure()

    fun retainNotificationPermissionContinuation(continuation: (Boolean) -> Unit) {
        notificationPermissionContinuation?.invoke(false)
        notificationPermissionContinuation = continuation
    }

    fun completeNotificationPermissionRequest(granted: Boolean) {
        val continuation = notificationPermissionContinuation
        notificationPermissionContinuation = null
        continuation?.invoke(granted)
    }

    @Synchronized
    fun beginRuntimePermissionRequest(): Boolean {
        if (runtimePermissionRequestInProgress) return false
        runtimePermissionRequestInProgress = true
        return true
    }

    @Synchronized
    fun completeRuntimePermissionRequest() {
        runtimePermissionRequestInProgress = false
    }

    fun setProfileTags(iccid: String, tags: Set<String>) = readerAction {
        if (remoteDevices.isSelected) remoteDevices.execute(DeviceCommand(DeviceAction.TAGS, iccid = iccid, tags = tags))
        else metadataStore.setTags(iccid, tags)
    }
    fun setProfilePinned(iccid: String, pinned: Boolean) = readerAction {
        if (remoteDevices.isSelected) remoteDevices.execute(DeviceCommand(DeviceAction.PIN, iccid = iccid, enabled = pinned))
        else metadataStore.setPinned(iccid, pinned)
    }
    fun setEuiccName(eid: String, name: String?) = readerAction {
        if (remoteDevices.isSelected) remoteDevices.execute(DeviceCommand(DeviceAction.EUICC_NAME, text = name))
        else metadataStore.setEuiccName(eid, name)
    }
    fun setProfileReminder(iccid: String, label: String, reminderAt: Instant?) = readerAction {
        if (remoteDevices.isSelected) {
            remoteDevices.execute(DeviceCommand(DeviceAction.REMINDER, iccid = iccid, text = label, number = reminderAt?.toEpochMilli()))
            return@readerAction
        }
        withProfileReminderIsolation {
            withContext(NonCancellable) {
                if (reminderAt != null && !state.value.settings.scheduledReminders) {
                    settingsStore.setScheduledReminders(true)
                    metadataStore.syncReminders(currentReminderSchedules(), enabled = true)
                }
                metadataStore.setReminder(iccid, label, reminderAt, enabled = reminderAt != null)
            }
        }
    }
    fun setProfileIcon(
        iccid: String,
        uri: String?,
        applyToProvider: Boolean = false,
        providerName: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = readerAction(onRejected = { onComplete(false) }) {
        if (remoteDevices.isSelected) {
            val outcome = runCatching {
                val encoded = uri?.let { withContext(Dispatchers.IO) { DeviceCrypto.encode(RemoteArtwork.read(getApplication(), it)) } }
                remoteDevices.execute(DeviceCommand(DeviceAction.ICON, iccid = iccid, applyToProvider = applyToProvider, image = encoded))
            }
            onComplete(outcome.getOrNull() is OperationOutcome.Success)
            return@readerAction
        }
        var pendingImport: PendingProfileIconImport? = null
        var importCommitted = false
        val result = runCatching {
            val providerKey = providerIconKey(providerName)
            require(!applyToProvider || providerKey != null) { "The profile has no provider identity" }
            if (uri == null) {
                withContext(NonCancellable) {
                    if (applyToProvider) {
                        metadataStore.setProviderIconUri(requireNotNull(providerKey), null)
                    } else {
                        metadataStore.setIconUri(iccid, null, providerName)
                    }
                    runCatching { metadataStore.cleanupOrphanedIconFiles() }
                }
                return@runCatching
            }
            val filePrefix = if (applyToProvider) {
                "provider_${requireNotNull(providerKey).filter { it.isLetterOrDigit() }}"
            } else {
                "profile_${iccid.filter { it.isLetterOrDigit() }}"
            }
            val imported = importProfileIcon(uri, filePrefix)
            pendingImport = imported
            val storedUri = imported.liveFile.toUri().toString()
            if (applyToProvider) {
                commitProviderIconAndClearOverrides(
                    providerKey = requireNotNull(providerKey),
                    storedUri = storedUri,
                    onCommitted = { importCommitted = true },
                )
            } else {
                withContext(NonCancellable) {
                    metadataStore.setIconUri(iccid, storedUri, providerName)
                    importCommitted = true
                    runCatching { metadataStore.cleanupOrphanedIconFiles() }
                }
            }
        }
        result.exceptionOrNull()?.let { error ->
            if (!importCommitted) {
                withContext(NonCancellable + Dispatchers.IO) {
                    pendingImport?.let(profileIconStorage::discard)
                }
            }
            if (error is CancellationException) throw error
        }
        onComplete(result.isSuccess)
    }

    fun setProfileProviderIconHidden(
        iccid: String,
        hidden: Boolean,
        providerName: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = readerAction(onRejected = { onComplete(false) }) {
        if (remoteDevices.isSelected) {
            onComplete(remoteDevices.execute(DeviceCommand(DeviceAction.HIDE_PROVIDER_ICON, iccid = iccid, enabled = hidden)) is OperationOutcome.Success)
            return@readerAction
        }
        val result = runCatching {
            withContext(NonCancellable) {
                metadataStore.setProviderIconHidden(
                    iccid = iccid,
                    hidden = hidden,
                    providerName = providerName,
                )
                if (hidden) {
                    viewModelScope.launch(Dispatchers.IO) {
                        runCatching { metadataStore.cleanupOrphanedIconFiles() }
                    }
                }
            }
        }
        result.exceptionOrNull()?.let { error ->
            if (error is CancellationException) throw error
        }
        onComplete(result.isSuccess)
    }

    fun applyProfileIconToProvider(
        iccid: String,
        providerName: String?,
        onComplete: (Boolean) -> Unit = {},
    ) = readerAction(onRejected = { onComplete(false) }) {
        if (remoteDevices.isSelected) {
            onComplete(remoteDevices.execute(DeviceCommand(DeviceAction.APPLY_PROVIDER_ICON, iccid = iccid)) is OperationOutcome.Success)
            return@readerAction
        }
        var pendingImport: PendingProfileIconImport? = null
        var importCommitted = false
        val result = runCatching {
            val providerKey = providerIconKey(providerName)
                ?: error("The profile has no provider identity")
            val sourceUri = state.value.metadata[iccid]?.iconUri
                ?: state.value.providerIcons[providerKey]
                ?: error("No custom image is available")
            val imported = importProfileIcon(
                sourceUri = sourceUri,
                filePrefix = "provider_${providerKey.filter { it.isLetterOrDigit() }}",
            )
            pendingImport = imported
            val storedUri = imported.liveFile.toUri().toString()
            commitProviderIconAndClearOverrides(
                providerKey = providerKey,
                storedUri = storedUri,
                onCommitted = { importCommitted = true },
            )
        }
        result.exceptionOrNull()?.let { error ->
            if (!importCommitted) {
                withContext(NonCancellable + Dispatchers.IO) {
                    pendingImport?.let(profileIconStorage::discard)
                }
            }
            if (error is CancellationException) throw error
        }
        onComplete(result.isSuccess)
    }

    private suspend fun commitProviderIconAndClearOverrides(
        providerKey: String,
        storedUri: String,
        onCommitted: () -> Unit,
    ) = withContext(NonCancellable) {
        val matchingIccids = state.value.lpa.profiles
            .filter { providerIconKey(it.providerName) == providerKey }
            .map(ProfileInfo::iccid)
        metadataStore.setProviderIconAndClearProfileOverrides(
            providerName = providerKey,
            iconUri = storedUri,
            profileIccids = matchingIccids,
        )
            .also { onCommitted() }
            .also {
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { metadataStore.cleanupOrphanedIconFiles() }
                }
            }
    }

    private suspend fun importProfileIcon(
        sourceUri: String,
        filePrefix: String,
    ): PendingProfileIconImport {
        var pending: PendingProfileIconImport? = null
        try {
            return withContext(Dispatchers.IO) {
                val created = profileIconStorage.createPendingImport(filePrefix)
                pending = created
                copyIconToPrivateStorage(sourceUri, created.stagingFile)
                profileIconStorage.promote(created)
                created
            }
        } catch (error: Throwable) {
            pending?.let { abandoned ->
                withContext(NonCancellable + Dispatchers.IO) {
                    profileIconStorage.discard(abandoned)
                }
            }
            throw error
        }
    }

    private fun copyIconToPrivateStorage(sourceUri: String, destination: File) {
        val input = getApplication<Application>().contentResolver
            .openInputStream(sourceUri.toUri())
            ?: error("The selected image could not be opened")
        try {
            input.use { source ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MaxStoredProfileIconBytes) { "The selected image is too large" }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            validateStoredIcon(destination)
        } catch (error: Throwable) {
            destination.delete()
            throw error
        }
    }

    private fun validateStoredIcon(file: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width in 1..MaxStoredProfileIconDimension)
        require(height in 1..MaxStoredProfileIconDimension)
        require(width.toLong() * height <= MaxStoredProfileIconPixels)

        var sampleSize = 1
        while (
            width / sampleSize > MaxDecodedProfileIconDimension ||
            height / sampleSize > MaxDecodedProfileIconDimension
        ) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.path,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: error("The selected image could not be decoded")
        decoded.recycle()
    }

    fun clearCloudCaches() = launch {
        val snapshot = state.value
        val nextRefreshToken = cloudRefreshToken.value + 1
        val profileInput = CloudInputs(
            loadOperatorIcons = snapshot.settings.loadOperatorIcons,
            estimateProfileSize = snapshot.settings.estimateProfileSize,
            profiles = snapshot.lpa.profiles,
            eid = snapshot.lpa.euiccInfo?.eid,
            metadata = snapshot.metadata,
            refreshToken = nextRefreshToken,
        )
        suppressedCloudProfileSource = profileInput.enrichmentKey.copy(refreshToken = 0)
        suppressedDownloadPreviewSource = DownloadPreviewCloudInput(
            settings = snapshot.settings,
            preview = snapshot.lpa.pendingProfileDownload,
            eid = snapshot.lpa.euiccInfo?.eid,
            refreshToken = nextRefreshToken,
        ).sourceKey
        synchronized(cloudProfileDataCache) { cloudProfileDataCache.clear() }
        cloudRefreshToken.value = nextRefreshToken
        cloudProfileData.value = CloudProfileData(input = profileInput)
        downloadPreviewCloudData.value = DownloadPreviewCloudData()
        cloudService.clearAllCaches()
    }

    private fun cachedCloudProfileData(key: CloudEnrichmentKey): CloudProfileData? =
        synchronized(cloudProfileDataCache) { cloudProfileDataCache[key] }

    private fun cacheCloudProfileData(key: CloudEnrichmentKey, data: CloudProfileData) {
        synchronized(cloudProfileDataCache) { cloudProfileDataCache[key] = data }
    }

    fun exportSupportReport(uri: Uri, onComplete: (Boolean) -> Unit) {
        val snapshot = state.value
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    val report = supportReportBuilder.build(
                        settings = snapshot.settings,
                        repositoryState = snapshot.lpa,
                        notificationHistory = snapshot.notificationHistory,
                    )
                    getApplication<Application>().contentResolver
                        .openOutputStream(uri, "wt")
                        ?.bufferedWriter()
                        ?.use { writer -> writer.write(report) }
                        ?: error("Could not open the support report destination")
                }.isSuccess
            }
            onComplete(success)
        }
    }

    @Synchronized
    fun prepareBackup(passphrase: String): Boolean {
        if (passphrase.isNotEmpty() && passphrase.length !in MinBackupPasswordCharacters..MaxBackupPasswordCharacters) return false
        if (!_backupOperationInProgress.compareAndSet(expect = false, update = true)) return false
        pendingBackupPassword?.fill('\u0000')
        pendingBackupPassword = passphrase.toCharArray()
        return true
    }

    @Synchronized
    fun cancelPreparedBackup() {
        val password = pendingBackupPassword ?: return
        pendingBackupPassword = null
        password.fill('\u0000')
        _backupOperationInProgress.value = false
    }

    fun createPreparedBackup(uri: Uri, onComplete: (Boolean) -> Unit) {
        val password = synchronized(this) {
            pendingBackupPassword.also { pendingBackupPassword = null }
        }
        if (password == null) {
            _backupOperationInProgress.value = false
            onComplete(false)
            return
        }
        _backupOperationKind.value = BackupOperationKind.CREATE
        viewModelScope.launch {
            var success = false
            try {
                dataMutationMutex.withLock {
                    repository.withExclusiveOperation {
                        withContext(Dispatchers.IO) {
                            val backup = backupManager.createBackup(
                                passphrase = password.takeIf { it.isNotEmpty() },
                            )
                            getApplication<Application>().contentResolver
                                .openOutputStream(uri, "wt")
                                ?.bufferedWriter()
                                ?.use { writer -> writer.write(backup) }
                                ?: error("Could not open the backup destination")
                        }
                    }
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // The UI reports a generic failure without exposing path or backup contents.
            } finally {
                password.fill('\u0000')
                _backupOperationKind.value = null
                _backupOperationInProgress.value = false
                onComplete(success)
            }
        }
    }

    fun restoreBackup(uri: Uri, passphrase: String, onComplete: (Boolean) -> Unit) {
        if (!_backupOperationInProgress.compareAndSet(expect = false, update = true)) {
            onComplete(false)
            return
        }
        val password = passphrase.toCharArray()
        _backupOperationKind.value = BackupOperationKind.RESTORE
        viewModelScope.launch {
            var success = false
            try {
                val rawBackup = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.use { input -> input.readTextLimited(MaxBackupBytes) }
                        ?: error("Could not open the backup")
                }
                dataMutationMutex.withLock {
                    provisioningCoordinator.withProvisioningQuiesced {
                        // Once provisioning is idle and the durable restore begins, finish either
                        // its commit or rollback even if the Activity is recreated. The repository
                        // closes its live session before the transaction and rebuilds every
                        // endpoint from the final committed settings without reconnecting.
                        withContext(NonCancellable) {
                            repository.withReadersDisconnectedForStateReplacement(
                                readCommittedSettings = settingsStore::snapshot,
                            ) {
                                withContext(Dispatchers.IO) {
                                    backupManager.restoreBackup(
                                        rawBackup = rawBackup,
                                        passphrase = password.takeIf { it.isNotEmpty() },
                                    )
                                }
                            }
                        }
                    }
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Completion still runs so the screen cannot remain disabled after a failure.
            } finally {
                password.fill('\u0000')
                _backupOperationKind.value = null
                _backupOperationInProgress.value = false
                onComplete(success)
            }
        }
    }

    fun resetSettings(onComplete: (Boolean) -> Unit) {
        if (!_backupOperationInProgress.compareAndSet(expect = false, update = true)) {
            onComplete(false)
            return
        }
        _backupOperationKind.value = BackupOperationKind.RESET
        viewModelScope.launch {
            var success = false
            try {
                dataMutationMutex.withLock {
                    provisioningCoordinator.withProvisioningQuiesced {
                        withContext(NonCancellable) {
                            repository.withReadersDisconnectedForStateReplacement(
                                readCommittedSettings = settingsStore::snapshot,
                            ) {
                                withProfileReminderIsolation {
                                    val settings = settingsStore.resetToDefaults()
                                    metadataStore.syncReminders(
                                        reminders = currentReminderSchedules(),
                                        enabled = settings.scheduledReminders,
                                    )
                                }
                            }
                        }
                    }
                }
                success = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Completion still runs so the screen cannot remain disabled after a failure.
            } finally {
                _backupOperationKind.value = null
                _backupOperationInProgress.value = false
                onComplete(success)
            }
        }
    }

    fun setThemeMode(value: ThemeMode) = launch { settingsStore.setThemeMode(value) }
    fun setUseMonet(value: Boolean) = launch { settingsStore.setUseMonet(value) }
    fun setPureBlack(value: Boolean) = launch { settingsStore.setPureBlack(value) }
    fun setAccent(value: ThemeAccent) = launch { settingsStore.setAccent(value) }
    fun setPalette(value: ThemePalette) = launch { settingsStore.setPalette(value) }
    fun setBlurEnabled(value: Boolean) = launch { settingsStore.setBlurEnabled(value) }
    fun setPredictiveBack(value: Boolean) = launch { settingsStore.setPredictiveBack(value) }
    fun setDensityScale(value: Float) = launch { settingsStore.setDensityScale(value) }
    fun setNavigationLabels(value: NavigationLabels) = launch { settingsStore.setNavigationLabels(value) }
    fun setProfileLayout(value: ProfileLayout) = launch { settingsStore.setProfileLayout(value) }
    fun setProfileSort(value: ProfileSort) = launch { settingsStore.setProfileSort(value) }
    fun setSortAscending(value: Boolean) = launch { settingsStore.setSortAscending(value) }
    fun setShowProfileSearch(value: Boolean) = launch { settingsStore.setShowProfileSearch(value) }
    fun setPhoneFormatStrategy(value: PhoneFormatStrategy) =
        launch { settingsStore.setPhoneFormatStrategy(value) }
    fun setProfileNameRedaction(value: ProfileNameRedactionMode) =
        launch { settingsStore.setProfileNameRedaction(value) }
    fun setShowProfileNameOnHome(value: Boolean) = launch { settingsStore.setShowProfileNameOnHome(value) }
    fun setShowProfileCountryFlagOnHome(value: Boolean) =
        launch { settingsStore.setShowProfileCountryFlagOnHome(value) }
    fun setShowProfileProviderOnHome(value: Boolean) = launch { settingsStore.setShowProfileProviderOnHome(value) }
    fun setShowProfileIccidOnHome(value: Boolean) = launch { settingsStore.setShowProfileIccidOnHome(value) }
    fun setShowProfileIconOnHome(value: Boolean) = launch { settingsStore.setShowProfileIconOnHome(value) }
    fun setShowProfileTagsOnHome(value: Boolean) = launch { settingsStore.setShowProfileTagsOnHome(value) }
    fun setShowProfileRemindersOnHome(value: Boolean) =
        launch { settingsStore.setShowProfileRemindersOnHome(value) }
    fun setShowProfileSizeOnHome(value: Boolean) = launch { settingsStore.setShowProfileSizeOnHome(value) }
    fun setShowProfileSwitchOnHome(value: Boolean) = launch { settingsStore.setShowProfileSwitchOnHome(value) }
    fun setShowReaderSelectorOnHome(value: Boolean) = launch { settingsStore.setShowReaderSelectorOnHome(value) }
    fun setShowEidOnHome(value: Boolean) = launch { settingsStore.setShowEidOnHome(value) }
    fun setShowStorageBarOnHome(value: Boolean) = launch { settingsStore.setShowStorageBarOnHome(value) }

    fun openAppearanceEditor(initialSheet: AppearanceEditorSheet? = null) {
        val current = _appearanceEditor.value
        if (current.visible && !current.exiting) {
            if (initialSheet != null) {
                val targetTab = if (initialSheet == AppearanceEditorSheet.CARDS || initialSheet == AppearanceEditorSheet.PAGE) {
                    AppTab.PROFILES
                } else {
                    current.previewTab
                }
                _appearanceEditor.value = current.copy(initialSheet = initialSheet, previewTab = targetTab)
            }
            return
        }
        val currentState = state.value
        val startTab = if (selectedTabSnapshot() == AppTab.PROFILES) AppTab.PROFILES else AppTab.SETTINGS
        _appearanceDraft.value = currentState.settings
        _appearanceEditor.value = AppearanceEditorState(
            visible = true,
            exiting = false,
            applying = false,
            initialSheet = initialSheet,
            returnTab = startTab,
            previewTab = startTab,
            useSampleProfiles = currentState.lpa.profiles.isEmpty(),
            sessionId = current.sessionId + 1,
        )
    }

    fun updateAppearanceDraft(transform: (AppSettings) -> AppSettings) {
        val base = _appearanceDraft.value ?: state.value.settings
        _appearanceDraft.value = transform(base)
    }

    fun setAppearanceEditorPreviewTab(tab: AppTab) {
        if (tab != AppTab.PROFILES && tab != AppTab.SETTINGS) return
        _appearanceEditor.update { it.copy(previewTab = tab) }
    }

    fun setAppearanceEditorSampleProfiles(useSample: Boolean) {
        _appearanceEditor.update { it.copy(useSampleProfiles = useSample) }
    }

    fun consumeAppearanceEditorInitialSheet() {
        _appearanceEditor.update { it.copy(initialSheet = null) }
    }

    fun cancelAppearanceEditor() {
        val current = _appearanceEditor.value
        if (!current.visible || current.exiting) return
        _appearanceDraft.value = null
        _appearanceEditor.value = current.copy(
            exiting = true,
            applying = false,
            initialSheet = null,
            previewTab = current.returnTab,
        )
    }

    fun applyAppearanceEditor() {
        val current = _appearanceEditor.value
        if (!current.visible || current.exiting || current.applying) return
        val draft = _appearanceDraft.value
        _appearanceEditor.value = current.copy(applying = true, initialSheet = null)
        viewModelScope.launch {
            if (draft != null) {
                dataMutationMutex.withLock {
                    settingsStore.updateAppearanceAndDisplay(draft)
                }
            }
            val latest = _appearanceEditor.value
            if (latest.visible && !latest.exiting) {
                if (latest.previewTab != latest.returnTab) {
                    selectTab(latest.previewTab)
                }
                _appearanceEditor.update { editor ->
                    if (editor.visible && !editor.exiting) editor.copy(exiting = true) else editor
                }
            }
        }
    }

    fun finishAppearanceEditorExit() {
        _appearanceDraft.value = null
        _appearanceEditor.update {
            it.copy(visible = false, exiting = false, applying = false, initialSheet = null)
        }
    }
    fun setAutoLoadProfiles(value: Boolean) = launch { settingsStore.setAutoLoadProfiles(value) }
    fun setEnableNBridge(value: Boolean) = launch { settingsStore.setEnableNBridge(value) }
    fun setEnableOmapi(value: Boolean) = launch { settingsStore.setEnableOmapi(value) }
    fun setEnableUsbCcid(value: Boolean) = launch { settingsStore.setEnableUsbCcid(value) }
    fun setEnableTelephony(value: Boolean) = launch {
        settingsStore.setEnableTelephony(BuildConfig.HAS_PRIVILEGED_TELEPHONY && value)
    }
    fun setEnableBle(value: Boolean) = launch { settingsStore.setEnableBle(value) }
    fun setEnableRemote(value: Boolean) = launch { settingsStore.setEnableRemote(value) }
    fun setNotificationInitialLoad(value: Boolean) = launch { settingsStore.setNotificationInitialLoad(value) }
    fun setNotificationAfterSwitch(value: Boolean) = launch { settingsStore.setNotificationAfterSwitch(value) }
    fun setNotificationAfterDelete(value: Boolean) = launch { settingsStore.setNotificationAfterDelete(value) }
    fun setNotificationBeforeDownload(value: Boolean) = launch { settingsStore.setNotificationBeforeDownload(value) }
    fun setNotificationAfterDownload(value: Boolean) = launch { settingsStore.setNotificationAfterDownload(value) }
    fun setNotificationAutoSend(value: Boolean) = launch { settingsStore.setNotificationAutoSend(value) }
    fun setNotificationAutoRemove(value: Boolean) = launch { settingsStore.setNotificationAutoRemove(value) }
    fun setScheduledReminders(value: Boolean) = launch {
        withProfileReminderIsolation {
            withContext(NonCancellable) {
                settingsStore.setScheduledReminders(value)
                metadataStore.syncReminders(
                    reminders = currentReminderSchedules(),
                    enabled = value,
                )
            }
        }
    }
    private var dismissingCompatibilityWizard = false

    fun dismissCompatibilityWizard() {
        if (backStack.lastOrNull() != AppRoute.CompatibilityWizard || dismissingCompatibilityWizard) return
        dismissingCompatibilityWizard = true
        launch {
            try {
                settingsStore.setCompatibilityWizardCompleted(true)
                if (navigationBackStack.lastOrNull() == AppRoute.CompatibilityWizard) {
                    navigationBackStack.removeAt(navigationBackStack.lastIndex)
                }
            } finally {
                dismissingCompatibilityWizard = false
            }
        }
    }
    fun finishFirstRunSetup() {
        if (backStack.lastOrNull() != AppRoute.FirstRunSetup || finishingFirstRun) return
        finishingFirstRun = true
        launch {
            try {
                // Serialize completion after the user's preference writes, before navigating.
                settingsStore.setCompatibilityWizardCompleted(true)
                backStack.add(AppRoute.Shell)
                firstRunHandoffPending = true
            } finally {
                finishingFirstRun = false
            }
        }
    }

    fun setOnboardingPreference(preference: OnboardingPreference, value: Boolean) {
        when (preference) {
            OnboardingPreference.OPERATOR_ICONS -> setLoadOperatorIcons(value)
            OnboardingPreference.SIZE_ESTIMATES -> setEstimateProfileSize(value)
            OnboardingPreference.PROFILE_ICONS -> setShowProfileIconOnHome(value)
            OnboardingPreference.PROFILE_SIZES -> setShowProfileSizeOnHome(value)
            OnboardingPreference.ICCID -> setShowProfileIccidOnHome(value)
            OnboardingPreference.NAMES -> setShowProfileNameOnHome(value)
            OnboardingPreference.PROVIDERS -> setShowProfileProviderOnHome(value)
            OnboardingPreference.COUNTRY_FLAGS -> setShowProfileCountryFlagOnHome(value)
            OnboardingPreference.TAGS -> setShowProfileTagsOnHome(value)
            OnboardingPreference.REMINDERS -> setShowProfileRemindersOnHome(value)
            OnboardingPreference.SWITCHES -> setShowProfileSwitchOnHome(value)
            OnboardingPreference.SEARCH -> setShowProfileSearch(value)
            OnboardingPreference.READER_SELECTOR -> setShowReaderSelectorOnHome(value)
            OnboardingPreference.EID -> setShowEidOnHome(value)
            OnboardingPreference.STORAGE_BAR -> setShowStorageBarOnHome(value)
        }
    }

    /** Drops the first-run page from under the shell once the shell's open animation has settled. */
    fun completeFirstRunHandoff() {
        firstRunHandoffPending = false
        if (backStack.toList() != listOf(AppRoute.FirstRunSetup, AppRoute.Shell)) return
        // Removing the root shifts the shell to index 0 while the display still sits at index 1.
        // An instant transition keeps that one-frame correction from replaying as a back animation.
        instantNavigation = true
        backStack.removeAt(0)
    }

    fun endInstantNavigation() {
        instantNavigation = false
        if (activationCodeDraft.value.isNotBlank() && backStack.lastOrNull() == AppRoute.Shell) {
            navigate(AppRoute.DownloadProfile)
        }
    }
    fun setEidRedaction(value: RedactionMode) = launch { settingsStore.setEidRedaction(value) }
    fun setIccidRedaction(value: RedactionMode) = launch { settingsStore.setIccidRedaction(value) }
    fun setLoadOperatorIcons(value: Boolean) = launch { settingsStore.setLoadOperatorIcons(value) }
    fun setEstimateProfileSize(value: Boolean) = launch { settingsStore.setEstimateProfileSize(value) }
    fun setHideProfileDeletion(value: Boolean) = launch { settingsStore.setHideProfileDeletion(value) }
    fun setHideEuiccMemoryReset(value: Boolean) = launch { settingsStore.setHideEuiccMemoryReset(value) }
    fun setDeveloperMode(value: Boolean) = launch { settingsStore.setDeveloperMode(value) }
    fun setApduLogging(value: Boolean) = launch { settingsStore.setApduLogging(value) }
    fun setEs10xMss(value: Int) = launch { settingsStore.setEs10xMss(value) }
    fun setImei(value: String) = launch { settingsStore.setImei(value) }
    fun setIsdrAids(value: List<String>) = launch { settingsStore.setIsdrAids(value) }
    fun setRemoteReaderUrls(value: List<String>, onComplete: (Boolean) -> Unit = {}) {
        launch {
            val success = try {
                val updated = settingsStore.setRemoteReaderUrls(value)
                repository.updateSettings(updated)
                repository.reloadRemoteReadersAfterConfigurationChange()
                true
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                false
            }
            onComplete(success)
        }
    }
    fun setRemoteReaderToken(
        endpointUrl: String,
        bearerToken: String?,
        onComplete: (Boolean) -> Unit = {},
    ) {
        launch {
            val success = try {
                val updated = settingsStore.setRemoteReaderToken(endpointUrl, bearerToken)
                repository.updateSettings(updated)
                repository.reloadRemoteReadersAfterConfigurationChange()
                true
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                false
            }
            onComplete(success)
        }
    }

    private fun readerAction(block: suspend () -> Unit) = readerAction(onRejected = {}, block = block)

    private fun readerAction(onRejected: () -> Unit, block: suspend () -> Unit) {
        if (readerConnectionJob?.isActive == true || operationPopupLocked) {
            onRejected()
            return
        }
        val selected = repository.state.value.selectedReaderId
        val affinity = repository.selectedReaderAffinitySnapshot()
        launch {
            // Revocation or reader removal must never redirect queued work onto a local SIM.
            if (readerConnectionJob?.isActive != true && selected == repository.state.value.selectedReaderId &&
                affinity == repository.selectedReaderAffinitySnapshot()) block() else onRejected()
        }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                dataMutationMutex.withLock { block() }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                repository.reportFailure(error)
            }
        }
    }

    private fun enqueueProfileSwitch(iccid: String, enabled: Boolean, allowDisconnect: Boolean = false) {
        val request = ProfileSwitchRequest(
            sequence = ++profileSwitchRequestSequence,
            iccid = iccid,
            enabled = enabled,
        )
        requestedProfileSwitch.value = request
        readerAction(onRejected = { requestedProfileSwitch.compareAndSet(request, null) }) {
            // A newer tap can replace this request while it waits for the active eUICC command.
            if (requestedProfileSwitch.value != request) return@readerAction
            try {
                repository.setProfileEnabled(request.iccid, request.enabled, allowDisconnect)
            } finally {
                requestedProfileSwitch.compareAndSet(request, null)
            }
        }
    }

    private fun currentReminderSchedules(): Map<String, Pair<String, Instant?>> {
        val fallbackProfileName = getApplication<Application>().getString(R.string.profile_default_name)
        val profileLabels = state.value.lpa.profiles.associate { profile ->
            val label = profile.nickname.ifBlank { profile.name.ifBlank { fallbackProfileName } }
            profile.iccid to label
        }
        return state.value.metadata.mapValues { (iccid, metadata) ->
            val label = profileLabels[iccid]
                ?: metadata.reminderLabel
                ?: fallbackProfileName
            label to metadata.reminderAt
        }
    }

    override fun onCleared() {
        synchronized(this) {
            pendingBackupPassword?.fill('\u0000')
            pendingBackupPassword = null
            notificationPermissionContinuation = null
        }
    }

    class Factory(
        private val application: Application,
        private val settingsStore: AppSettingsStore,
        private val metadataStore: ProfileMetadataStore,
        private val repository: LpaRepository,
        private val cloudService: NekokoCloudService,
        private val notificationHistoryStore: NotificationHistoryStore,
        private val supportReportBuilder: SupportReportBuilder,
        private val provisioningCoordinator: ProvisioningCoordinator,
        private val initialSettings: AppSettings,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HyperLpaViewModel(
            application = application,
            settingsStore = settingsStore,
            metadataStore = metadataStore,
            repository = repository,
            cloudService = cloudService,
            notificationHistoryStore = notificationHistoryStore,
            supportReportBuilder = supportReportBuilder,
            provisioningCoordinator = provisioningCoordinator,
            initialSettings = initialSettings,
        ) as T
    }
}

internal fun requiresLastEnabledProfileConfirmation(
    profiles: List<ProfileInfo>,
    targetIccid: String,
    requestedEnabled: Boolean,
): Boolean = !requestedEnabled &&
    profiles.count { profile -> profile.state == ProfileState.ENABLED } == 1 &&
    profiles.any { profile ->
        profile.iccid == targetIccid && profile.state == ProfileState.ENABLED
    }

internal fun extractActivationCode(value: String): String? {
    if (value.length > MaxActivationInputCharacters) return null
    val trimmed = value.trim()
    if (trimmed.startsWith("LPA:", ignoreCase = true)) return trimmed
    val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return null
    if (!uri.isHierarchical) return null
    return runCatching {
        listOf("carddata", "activationCode", "activation_code", "code")
            .firstNotNullOfOrNull { key -> uri.getQueryParameter(key) }
    }.getOrNull()
        ?.trim()
        ?.takeIf { it.startsWith("LPA:", ignoreCase = true) }
}

data class NavigationSnapshot(
    val selectedTab: String,
    val route: String?,
    val routes: List<String> = emptyList(),
)

private const val MaxStoredProfileIconBytes = 4L * 1024L * 1024L
private const val MaxStoredProfileIconDimension = 16_384
private const val MaxStoredProfileIconPixels = 64_000_000L
private const val MaxDecodedProfileIconDimension = 2_048
private const val MinBackupPasswordCharacters = 10
private const val MaxBackupPasswordCharacters = 128
private const val MaxActivationInputCharacters = 4_096
private const val CloudEnrichmentConcurrency = 4

internal fun shouldOpenCompatibilityWizard(
    settingsLoaded: Boolean,
    wizardCompleted: Boolean,
    activationCodeDraft: String,
    currentRoute: AppRoute?,
): Boolean = settingsLoaded &&
    !wizardCompleted &&
    currentRoute == AppRoute.Shell

private fun NavKey?.toPersistedRoute(): String? = when (val route = this as? AppRoute) {
    null -> null
    AppRoute.Shell -> "shell"
    AppRoute.CompatibilityWizard -> "compatibility"

    is AppRoute.ProfileDownloadResult,
    is AppRoute.ProfileDownloadHistorySlot,
    AppRoute.ConfirmProfileDownload,
    -> null
    AppRoute.FirstRunSetup -> "first-run-setup"
    is AppRoute.ProfileDetails -> "profile:${route.iccid}"
    AppRoute.DownloadProfile -> "download"
    AppRoute.ScanQrCode -> "scan-qr"
    AppRoute.BatchDownload -> "batch"
    AppRoute.EuiccDetails -> "euicc"
    AppRoute.ReaderSettings -> "readers"
    AppRoute.RemoteReaders -> "remote-readers"
    AppRoute.RemoteDevices -> "remote-devices"
    AppRoute.ScanPairingCode -> null
    AppRoute.PhoneNotificationSettings -> "phone-notification-settings"
    is AppRoute.PhoneNotificationHistory -> "phone-notifications:${route.deviceId}"
    AppRoute.NotificationSettings -> "notifications"
    AppRoute.NotificationHistory -> "notification-history"
    AppRoute.PendingEuiccNotifications -> "pending-euicc-notifications"
    AppRoute.PhoneInboxSettings -> "phone-inbox-settings"
    AppRoute.AppearanceSettings -> "appearance"
    AppRoute.ProfileDisplaySettings -> "profile-display"
    AppRoute.PrivacySettings -> "privacy"
    AppRoute.AdvancedSettings -> "advanced"
    AppRoute.BackupRestoreSettings -> "backup"
    AppRoute.AidManager -> "aids"
    AppRoute.TagsAndReminders -> "tags-reminders"
    AppRoute.ReminderSettings -> "reminder-settings"
    AppRoute.TagManager -> "tags"
    AppRoute.ScheduledReminders -> "reminders"
    AppRoute.Statistics -> "statistics"
    AppRoute.Logs -> "logs"
    AppRoute.About -> "about"
}

private fun String?.toAppRoute(): AppRoute? = when {
    this == null -> null
    startsWith("profile:") -> substringAfter("profile:")
        .takeIf(String::isNotBlank)
        ?.let(AppRoute::ProfileDetails)
    startsWith("phone-notifications:") -> substringAfter("phone-notifications:")
        .takeIf { it == "local" || it.matches(Regex("[a-f0-9-]{36}")) }
        ?.let(AppRoute::PhoneNotificationHistory)
    else -> when (this) {
        "shell" -> AppRoute.Shell
        "compatibility" -> AppRoute.CompatibilityWizard
        "first-run-setup" -> AppRoute.FirstRunSetup
        "download" -> AppRoute.DownloadProfile
        "scan-qr" -> AppRoute.ScanQrCode
        "batch" -> AppRoute.BatchDownload
        "euicc" -> AppRoute.EuiccDetails
        "readers" -> AppRoute.ReaderSettings
        "remote-readers" -> AppRoute.RemoteReaders
        "remote-devices" -> AppRoute.RemoteDevices
        "phone-notification-settings" -> AppRoute.PhoneNotificationSettings
        "notifications" -> AppRoute.NotificationSettings
        "notification-history" -> AppRoute.NotificationHistory
        "pending-euicc-notifications" -> AppRoute.PendingEuiccNotifications
        "phone-inbox-settings" -> AppRoute.PhoneInboxSettings
        "appearance" -> AppRoute.AppearanceSettings
        "profile-display" -> AppRoute.ProfileDisplaySettings
        "privacy" -> AppRoute.PrivacySettings
        "advanced" -> AppRoute.AdvancedSettings
        "backup" -> AppRoute.BackupRestoreSettings
        "aids" -> AppRoute.AidManager
        "tags-reminders" -> AppRoute.TagsAndReminders
        "reminder-settings" -> AppRoute.ReminderSettings
        "tags" -> AppRoute.TagManager
        "reminders" -> AppRoute.ScheduledReminders
        "statistics" -> AppRoute.Statistics
        "logs" -> AppRoute.Logs
        "about" -> AppRoute.About
        else -> null
    }
}

private data class AllProfilesCacheKey(
    val profiles: List<ProfileInfo>,
    val switchingOperation: LpaOperation.Switching?,
    val eid: String?,
    val metadata: Map<String, ProfileMetadata>,
    val providerIcons: Map<String, String>,
    val profileSizePredictions: Map<String, Long>,
    val profileSort: ProfileSort,
    val sortAscending: Boolean,
    val requestedProfileSwitchIccid: String?,
    val requestedProfileSwitchEnabled: Boolean,
)

private data class ProfileSwitchRequest(
    val sequence: Long,
    val iccid: String,
    val enabled: Boolean,
)

private data class CloudInputs(
    val loadOperatorIcons: Boolean,
    val estimateProfileSize: Boolean,
    val profiles: List<ProfileInfo>,
    val eid: String?,
    val metadata: Map<String, ProfileMetadata>,
    val refreshToken: Int,
) {
    // Enabled state and reader-provided ordering do not affect either cloud lookup.
    val enrichmentKey: CloudEnrichmentKey by lazy(LazyThreadSafetyMode.PUBLICATION) {
        CloudEnrichmentKey(
            loadOperatorIcons = loadOperatorIcons,
            estimateProfileSize = estimateProfileSize,
            profiles = profiles
                .map { profile ->
                    val profileMetadata = metadata[profile.iccid]
                    CloudProfileEnrichmentKey(
                        iccid = profile.iccid,
                        name = profile.name,
                        providerName = profile.providerName,
                        mcc = profile.mcc,
                        mnc = profile.mnc,
                        gid1 = profile.gid1,
                        gid2 = profile.gid2,
                        smdpAddress = profileMetadata?.smdpAddress ?: profile.smdpAddress,
                        needsSizePrediction = profileMetadata?.let { stored ->
                            stored.installedBytes != null &&
                                (stored.installedEid == null || stored.installedEid == eid)
                        } != true,
                    )
                }
                .sortedBy(CloudProfileEnrichmentKey::iccid),
            eid = eid,
            refreshToken = refreshToken,
        )
    }
}

private data class CloudEnrichmentKey(
    val loadOperatorIcons: Boolean,
    val estimateProfileSize: Boolean,
    val profiles: List<CloudProfileEnrichmentKey>,
    val eid: String?,
    val refreshToken: Int,
)

private data class CloudProfileEnrichmentKey(
    val iccid: String,
    val name: String,
    val providerName: String,
    val mcc: String?,
    val mnc: String?,
    val gid1: String?,
    val gid2: String?,
    val smdpAddress: String?,
    val needsSizePrediction: Boolean,
)

private data class CloudProfileData(
    val input: CloudInputs? = null,
    val complete: Boolean = true,
    val operatorIcons: Map<String, ByteArray> = emptyMap(),
    val profileSizePredictions: Map<String, Long> = emptyMap(),
)

private data class DownloadPreviewCloudInput(
    val settings: AppSettings,
    val preview: app.hyperlpa.domain.model.ProfileDownloadPreview?,
    val eid: String?,
    val refreshToken: Int,
) {
    val sourceKey: DownloadPreviewCloudSourceKey
        get() = DownloadPreviewCloudSourceKey(
            loadOperatorIcons = settings.loadOperatorIcons,
            estimateProfileSize = settings.estimateProfileSize,
            profile = preview?.profile,
            eid = eid,
        )
}

private data class DownloadPreviewCloudSourceKey(
    val loadOperatorIcons: Boolean,
    val estimateProfileSize: Boolean,
    val profile: ProfileInfo?,
    val eid: String?,
)

private data class DownloadPreviewCloudData(
    val operatorIcon: ByteArray? = null,
    val estimatedBytes: Long? = null,
    val loading: Boolean = false,
)

internal fun boundedOperatorIconMap(
    entries: List<Pair<String, ByteArray?>>,
    maxBytes: Long = MaxUiOperatorIconBytes,
    maxEntries: Int = MaxUiOperatorIconEntries,
): Map<String, ByteArray> {
    if (maxBytes <= 0L || maxEntries <= 0) return emptyMap()
    var retainedBytes = 0L
    return buildMap {
        for ((iccid, bytes) in entries) {
            if (size >= maxEntries || bytes == null || containsKey(iccid)) continue
            if (bytes.size > maxBytes - retainedBytes) continue
            put(iccid, bytes)
            retainedBytes += bytes.size
        }
    }
}

private fun InputStream.readTextLimited(maxBytes: Int): String {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { "The selected backup is too large" }
        output.write(buffer, 0, read)
    }
    return output.toString(Charsets.UTF_8.name())
}

private const val MaxBackupBytes = 48 * 1024 * 1024
private const val MaxUiOperatorIconBytes = 8L * 1024 * 1024
private const val MaxUiOperatorIconEntries = 256
private const val MaxCloudProfileSnapshots = 8
private const val MaxSearchQueryCharacters = 256

enum class BackupOperationKind { CREATE, RESTORE, RESET }

data class AppLanguageOption(
    val locale: Locale,
    val displayName: String,
)

data class AppLanguageState(
    val options: List<AppLanguageOption> = emptyList(),
    val selectedIndex: Int = -1,
)

internal fun loadAppLanguageOptions(context: Context): List<AppLanguageOption> {
    val supported = LocaleConfig(context).supportedLocales ?: LocaleList.getEmptyLocaleList()
    return buildAppLanguageOptions(List(supported.size()) { supported[it] })
}

internal fun buildAppLanguageOptions(locales: List<Locale>): List<AppLanguageOption> =
    sortAppLanguageOptions(
        locales.map { locale ->
            AppLanguageOption(
                locale = locale,
                displayName = locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) },
            )
        },
    )

internal fun sortAppLanguageOptions(options: List<AppLanguageOption>): List<AppLanguageOption> {
    val collator = Collator.getInstance(Locale.ROOT)
    return options.sortedWith { a, b ->
        val groupComparison = languageOrderGroup(a).compareTo(languageOrderGroup(b))
        if (groupComparison != 0) return@sortedWith groupComparison

        val subRankComparison = languageSubRank(a.locale).compareTo(languageSubRank(b.locale))
        if (subRankComparison != 0) return@sortedWith subRankComparison

        val nameComparison = collator.compare(a.displayName, b.displayName)
        if (nameComparison != 0) return@sortedWith nameComparison

        a.locale.toLanguageTag().compareTo(b.locale.toLanguageTag())
    }
}

private fun languageOrderGroup(option: AppLanguageOption): Int = when {
    option.locale.language.equals("en", ignoreCase = true) -> 0
    option.locale.language.equals("zh", ignoreCase = true) -> 2
    option.locale.language.equals("ja", ignoreCase = true) -> 3
    option.locale.language.equals("ko", ignoreCase = true) -> 4
    isLatinDisplayName(option.displayName) -> 1
    else -> 5
}

private fun isLatinDisplayName(displayName: String): Boolean {
    var index = 0
    while (index < displayName.length) {
        val codePoint = displayName.codePointAt(index)
        if (Character.isLetter(codePoint)) {
            return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN
        }
        index += Character.charCount(codePoint)
    }
    return false
}

private fun languageSubRank(locale: Locale): Int = when {
    locale.language.equals("en", ignoreCase = true) -> {
        if (locale.country.isEmpty() && locale.script.isEmpty()) 0 else 1
    }
    locale.language.equals("zh", ignoreCase = true) -> when {
        locale.script.equals("Hans", ignoreCase = true) -> 0
        locale.script.equals("Hant", ignoreCase = true) -> 1
        locale.script.isEmpty() && locale.country.uppercase(Locale.ROOT) in SimplifiedChineseCountries -> 0
        locale.script.isEmpty() && locale.country.uppercase(Locale.ROOT) in TraditionalChineseCountries -> 1
        else -> 2
    }
    else -> 0
}

private val SimplifiedChineseCountries = setOf("CN", "SG")
private val TraditionalChineseCountries = setOf("TW", "HK", "MO")

internal fun resolveSelectedLanguageIndex(
    options: List<AppLanguageOption>,
    currentLocale: Locale?,
    matchesLanguageAndScript: (Locale, Locale) -> Boolean = LocaleList::matchesLanguageAndScript,
): Int {
    if (currentLocale == null) return -1
    val exactMatch = options.indexOfFirst { it.locale == currentLocale }
    return if (exactMatch >= 0) {
        exactMatch
    } else {
        options.indexOfFirst { matchesLanguageAndScript(currentLocale, it.locale) }
    }
}
