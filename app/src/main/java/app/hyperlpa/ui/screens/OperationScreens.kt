package app.hyperlpa.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.downloadRequestErrorResource
import app.hyperlpa.data.metadata.normalizeProfileTags
import app.hyperlpa.data.metadata.providerIconKey
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.data.settings.RedactionMode
import app.hyperlpa.domain.model.ActivityLogEntry
import app.hyperlpa.domain.model.DownloadRequest
import app.hyperlpa.domain.model.DownloadStage
import app.hyperlpa.domain.model.EuiccInfo
import app.hyperlpa.domain.model.LogLevel
import app.hyperlpa.domain.model.LpaNotification
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ProfileClass
import app.hyperlpa.domain.model.ProfileDownloadPreview
import app.hyperlpa.domain.model.ProfileDownloadResult
import app.hyperlpa.domain.model.ProfileInfo
import app.hyperlpa.domain.model.ProfileState
import app.hyperlpa.domain.model.ReaderInfo
import app.hyperlpa.domain.model.analyzeIccid
import app.hyperlpa.domain.model.buildActivationCode
import app.hyperlpa.domain.model.normalizeRspServerAddress
import app.hyperlpa.domain.model.takeUnicodeCodePoints
import app.hyperlpa.provisioning.BatchDownloadError
import app.hyperlpa.provisioning.BatchDownloadStatus
import app.hyperlpa.provisioning.BatchDownloadUiState
import app.hyperlpa.provisioning.BatchLineError
import app.hyperlpa.provisioning.BatchLineException
import app.hyperlpa.provisioning.MaxProvisioningQueueItems
import app.hyperlpa.provisioning.parseBatchDownloadLine
import app.hyperlpa.reminders.formatReminderDate
import app.hyperlpa.reminders.toReminderDate
import app.hyperlpa.reminders.toReminderInstant
import app.hyperlpa.ui.LocalMiuixSnackbar
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.DisclosurePreference
import app.hyperlpa.ui.components.EmptyState
import app.hyperlpa.ui.components.ExpansionHeightSpring
import app.hyperlpa.ui.components.FormattedProfileDisplayName
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.InlineMetadata
import app.hyperlpa.ui.components.LoadingState
import app.hyperlpa.ui.components.LocalDialogBackdrop
import app.hyperlpa.ui.components.MiuixDatePickerDialog
import app.hyperlpa.ui.components.MutationContent
import app.hyperlpa.ui.components.MutationVisibility
import app.hyperlpa.ui.components.Os4BottomSheet as OverlayBottomSheet
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
import app.hyperlpa.ui.components.Os4DropdownPreference as OverlayDropdownPreference
import app.hyperlpa.ui.components.Os4IconButton as IconButton
import app.hyperlpa.ui.components.Os4ListSearch
import app.hyperlpa.ui.components.Os4SearchButton
import app.hyperlpa.ui.components.behindSearch
import app.hyperlpa.ui.components.PageStart
import app.hyperlpa.ui.components.PageStateKind
import app.hyperlpa.ui.components.PreferenceExpansion
import app.hyperlpa.ui.components.PreferenceValueExpansion
import app.hyperlpa.ui.components.ProfileArtworkState
import app.hyperlpa.ui.components.ProfileTagChips
import app.hyperlpa.ui.components.ProfilesStateIcon
import app.hyperlpa.ui.components.ReaderStateIcon
import app.hyperlpa.ui.components.ResolvedProfileArtwork
import app.hyperlpa.ui.components.SectionHeading
import app.hyperlpa.ui.components.TextInputDialog
import app.hyperlpa.ui.components.ValuePreference
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.components.WorkflowAction
import app.hyperlpa.ui.components.effect.ProfileGradientBackdrop
import app.hyperlpa.ui.components.formatProfileDisplayName
import app.hyperlpa.ui.components.inlinePageStateItem
import app.hyperlpa.ui.components.lazyGroup
import app.hyperlpa.ui.components.matchLegacyExtendedIconSize
import app.hyperlpa.ui.components.mutationItem
import app.hyperlpa.ui.components.redactIdentifier
import app.hyperlpa.ui.components.rememberProfileArtwork
import app.hyperlpa.ui.components.rememberRevealList
import app.hyperlpa.ui.components.rememberRowReorder
import app.hyperlpa.ui.components.revealingPreferenceGroup
import app.hyperlpa.ui.components.rowMutation
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton as PlainIconButton
import top.yukonga.miuix.kmp.basic.LocalPlainTextMotion
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import dev.hyperkit.ui.HyperSheetLayout
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Log1
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class DeleteProfileStep { Warning, Confirm, Confirmed }

@Composable
fun ProfileDetailsScreen(
    profile: ProfileInfo?,
    lpa: LpaRepositoryState,
    settings: AppSettings,
    suggestedTags: Set<String>,
    operatorIcon: ByteArray?,
    iconLookupPending: Boolean = false,
    hasProfileIcon: Boolean,
    hasProviderIcon: Boolean,
    isProviderIconHidden: Boolean,
    onBack: () -> Unit,
    onEnableChange: (Boolean) -> Unit,
    profileSwitchEnabled: Boolean = true,
    onSetPinned: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    onDelete: ((Boolean) -> Unit) -> Unit,
    onSetTags: (Set<String>) -> Unit,
    onSetReminder: (String, Instant?) -> Unit,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit,
    onSetIcon: (uri: String?, applyToProvider: Boolean, onComplete: (Boolean) -> Unit) -> Unit,
    onSetProviderIconHidden: (hidden: Boolean, onComplete: (Boolean) -> Unit) -> Unit,
    onApplyIconToProvider: (onComplete: (Boolean) -> Unit) -> Unit,
) {
    var showRename by remember { mutableStateOf(false) }
    var deleteStep by remember(profile?.iccid) { mutableStateOf<DeleteProfileStep?>(null) }
    var showClearReminder by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showCustomReminderDatePicker by rememberSaveable { mutableStateOf(false) }
    var pendingCustomReminderDate by rememberSaveable { mutableStateOf<String?>(null) }
    var showIconOptions by remember { mutableStateOf(false) }
    var showRemoveProfileIconConfirmation by remember { mutableStateOf(false) }
    var showRemoveSharedProviderIconForProfileConfirmation by remember { mutableStateOf(false) }
    var showRemoveProviderIconConfirmation by remember { mutableStateOf(false) }
    var pickForProvider by rememberSaveable(profile?.iccid) { mutableStateOf(false) }
    var technicalDetailsExpanded by rememberSaveable(profile?.iccid) { mutableStateOf(false) }
    val context = LocalContext.current
    val showSnackbar = LocalMiuixSnackbar.current
    val reminderPermissionRequired = stringResource(R.string.profile_reminder_permission_required)
    val iconImportFailed = stringResource(R.string.profile_icon_import_failed)
    val iconUpdateFailed = stringResource(R.string.profile_icon_update_failed)
    val filePickerUnavailable = stringResource(R.string.common_file_picker_unavailable)
    val reportIconResult: (Boolean) -> Unit = { success ->
        if (!success) {
            showSnackbar(iconImportFailed, SnackbarDuration.Long)
        }
    }
    val reportIconUpdateResult: (Boolean) -> Unit = { success ->
        if (!success) {
            showSnackbar(iconUpdateFailed, SnackbarDuration.Long)
        }
    }
    val providerFallback = stringResource(R.string.profile_provider_fallback)
    val providerLabel = profile?.providerName?.trim().orEmpty().ifBlank { providerFallback }
    val canShareByProvider = providerIconKey(profile?.providerName) != null
    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val applyToProvider = pickForProvider
        pickForProvider = false
        uri?.let { onSetIcon(it.toString(), applyToProvider, reportIconResult) }
    }
    val fallbackName = stringResource(app.hyperlpa.R.string.profile_default_name)
    val reminderLabel = profile?.nickname?.ifBlank { profile.name }.orEmpty().ifBlank { fallbackName }
    val reminderNow = Instant.now()
    val reminderZone = ZoneId.systemDefault()
    val reminderToday = LocalDate.now(reminderZone)
    val reminderFirstSelectableDate = reminderToday.plusDays(1)
    val reminderLatestDate = reminderToday.plusYears(100)
    val reminderInitialDate = profile?.reminderAt
        ?.takeIf { it.isAfter(reminderNow) }
        ?.toReminderDate(reminderZone)
        ?.coerceIn(reminderFirstSelectableDate, reminderLatestDate)
        ?: reminderFirstSelectableDate
    val setReminder: (Instant) -> Unit = { reminderAt ->
        onRequestNotificationPermission { granted ->
            showReminder = false
            if (granted) {
                onSetReminder(reminderLabel, reminderAt)
            } else {
                // The sheet is drawn above the snackbar, so it has to close first.
                showSnackbar(reminderPermissionRequired, SnackbarDuration.Long)
            }
        }
    }
    LaunchedEffect(pendingCustomReminderDate) {
        val selectedDate = pendingCustomReminderDate
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (selectedDate != null) {
            pendingCustomReminderDate = null
            setReminder(selectedDate.toReminderInstant(reminderZone))
        }
    }
    val displayName = remember(
        profile,
        settings.phoneFormatStrategy,
        settings.profileNameRedaction,
        fallbackName,
    ) {
        profile?.let {
            formatProfileDisplayName(
                profile = it,
                strategy = settings.phoneFormatStrategy,
                fallback = fallbackName,
                redactionMode = settings.profileNameRedaction,
            )
        }
    }
    val formattedNickname = remember(profile, settings.phoneFormatStrategy) {
        profile?.nickname?.takeIf(String::isNotBlank)?.let { nicknameValue ->
            formatProfileDisplayName(
                rawName = nicknameValue,
                strategy = settings.phoneFormatStrategy,
                mcc = profile.mcc,
                mnc = profile.mnc,
                iccid = profile.iccid,
            ).fullText
        }
    }
    val artwork = rememberProfileArtwork(
        profile, operatorIcon, readerId = lpa.selectedReaderId,
        cloudIconLookupEnabled = settings.loadOperatorIcons,
        cloudIconLookupPending = iconLookupPending,
    )
    val iccidDetails = remember(profile?.iccid) { profile?.iccid?.let(::analyzeIccid) }
    val collapsedTitle = displayName?.nameText
        ?.takeIf(String::isNotBlank)
        ?: profile?.providerName?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.profile_collapsed_title)
    val profileLoadingMessage = when (val operation = lpa.operation) {
        is LpaOperation.DiscoveringReaders -> operation.message
        is LpaOperation.Connecting -> stringResource(
            R.string.profiles_connecting_reader,
            operation.readerName,
        )
        is LpaOperation.Refreshing -> operation.message
        else -> stringResource(R.string.reader_loading)
    }
    val openTagsEditor: () -> Unit = {
        showTags = true
    }
    val openReminderEditor: () -> Unit = {
        showReminder = true
    }

    DetailLazyScaffold(
        title = "",
        onBack = onBack,
        collapsedTitle = collapsedTitle,
        collapsedBarRevealStart = 132.dp,
        fadeArtworkOnCollapse = true,
        background = { ProfileGradientBackdrop(bitmap = artwork.bitmap) },
        pageState = when {
            profile != null -> PageStateKind.CONTENT
            isProfileDetailsLoading(profile, lpa) -> PageStateKind.LOADING
            else -> PageStateKind.EMPTY
        },
        pageStateContent = { kind ->
            if (kind == PageStateKind.LOADING) {
                LoadingState(message = profileLoadingMessage, modifier = Modifier.fillMaxSize())
            } else {
                EmptyState(
                    title = stringResource(R.string.profile_unavailable_title),
                    icon = ProfilesStateIcon,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
    ) { _ ->
        if (profile != null) {
            item {
                ProfileHero(
                    profile = profile,
                    settings = settings,
                    artwork = artwork,
                    displayName = requireNotNull(displayName),
                    onOpenIconOptions = { showIconOptions = true },
                    onOpenTags = openTagsEditor,
                    onOpenReminder = openReminderEditor,
                )
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.profile_section)) }
            item {
                GroupedCard {
                    SwitchPreference(
                        checked = profile.state == ProfileState.ENABLED,
                        onCheckedChange = onEnableChange,
                        enabled = profileSwitchEnabled,
                        title = stringResource(R.string.profile_enabled),
                        summary = if (profile.state == ProfileState.ENABLED) {
                            stringResource(R.string.profile_enabled_summary)
                        } else {
                            stringResource(R.string.profile_disabled_summary)
                        },
                    )
                    SwitchPreference(
                        checked = profile.isPinned,
                        onCheckedChange = onSetPinned,
                        title = stringResource(R.string.profile_pinned),
                        summary = if (profile.isPinned) {
                            stringResource(R.string.profile_pinned_summary)
                        } else {
                            stringResource(R.string.profile_unpinned_summary)
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.profile_detail_display_name),
                        summary = formattedNickname ?: stringResource(R.string.profile_use_profile_name),
                        onClick = { showRename = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.profile_custom_icon),
                        summary = when {
                            hasProfileIcon -> stringResource(R.string.profile_custom_icon_profile_summary)
                            isProviderIconHidden -> stringResource(R.string.profile_custom_icon_hidden_summary)
                            hasProviderIcon -> stringResource(
                                R.string.profile_custom_icon_provider_summary,
                                providerLabel,
                            )
                            else -> stringResource(R.string.profile_custom_icon_choose_summary)
                        },
                        onClick = { showIconOptions = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.profile_tags),
                        summary = profile.tags.takeIf { it.isNotEmpty() }?.joinToString()
                            ?: stringResource(R.string.profile_no_tags),
                        onClick = openTagsEditor,
                    )
                    ArrowPreference(
                        title = stringResource(R.string.profile_reminder),
                        summary = profile.reminderAt?.formatReminderDate()
                            ?: stringResource(R.string.profile_no_reminder),
                        onClick = openReminderEditor,
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.profile_identifiers_section)) }
            item {
                GroupedCard {
                    ValuePreference(
                        title = "ICCID",
                        value = redactIdentifier(profile.iccid, settings.iccidRedaction),
                    )
                    ValuePreference(
                        title = stringResource(R.string.profile_iccid_checksum),
                        value = when (iccidDetails?.checksumValid) {
                            true -> stringResource(R.string.profile_checksum_valid)
                            false -> stringResource(R.string.profile_checksum_invalid)
                            null -> stringResource(R.string.common_unavailable)
                        },
                    )
                    if (settings.iccidRedaction == RedactionMode.NONE) {
                        iccidDetails?.issuerPrefix?.let { prefix ->
                            ValuePreference(title = stringResource(R.string.profile_issuer_prefix), value = prefix)
                        }
                    }
                    ValuePreference(
                        title = "ISD-P AID",
                        value = profile.isdPAid.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.profile_metadata_section)) }
            item {
                GroupedCard {
                    ValuePreference(
                        title = stringResource(R.string.profile_name),
                        value = profile.name.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                    ValuePreference(
                        title = stringResource(R.string.profile_euicc_nickname),
                        value = profile.nickname.ifBlank { stringResource(R.string.profile_not_set) },
                    )
                    ValuePreference(
                        title = stringResource(R.string.profile_class),
                        value = stringResource(profile.profileClass.labelResource()),
                    )
                    ValuePreference(
                        title = stringResource(R.string.profile_provider),
                        value = profile.providerName.ifBlank { stringResource(R.string.profile_unknown_value) },
                    )
                    PreferenceExpansion(visible = !profile.mcc.isNullOrBlank() || !profile.mnc.isNullOrBlank(), blur = true) {
                        ValuePreference(
                            title = stringResource(R.string.profile_network),
                            value = listOfNotNull(
                                profile.mcc?.let { stringResource(R.string.profile_mcc, it) },
                                profile.mnc?.let { stringResource(R.string.profile_mnc, it) },
                            ).joinToString(", "),
                        )
                    }
                    PreferenceValueExpansion(profile.estimatedBytes?.takeIf { it > 0 }) { bytes ->
                        ValuePreference(
                            title = stringResource(
                                if (profile.sizeIsEstimated) {
                                    R.string.profile_estimated_storage
                                } else {
                                    R.string.profile_measured_storage
                                },
                            ),
                            value = if (profile.sizeIsEstimated) {
                                stringResource(R.string.profile_size_estimated, formatBytes(bytes.toInt()))
                            } else {
                                formatBytes(bytes.toInt())
                            },
                        )
                    }
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.profile_advanced_section)) }
            item {
                GroupedCard {
                    DisclosurePreference(
                        title = stringResource(R.string.profile_technical_data),
                        expanded = technicalDetailsExpanded,
                        summary = if (technicalDetailsExpanded) {
                            stringResource(R.string.profile_technical_hide)
                        } else {
                            stringResource(R.string.profile_technical_summary)
                        },
                        onClick = { technicalDetailsExpanded = !technicalDetailsExpanded },
                    )
                    PreferenceExpansion(visible = technicalDetailsExpanded) {
                        Column {
                            profile.gid1?.takeIf(String::isNotBlank)?.let { ValuePreference("GID1", it) }
                            profile.gid2?.takeIf(String::isNotBlank)?.let { ValuePreference("GID2", it) }
                            profile.smdpAddress?.takeIf(String::isNotBlank)?.let {
                                ValuePreference(stringResource(R.string.profile_notification_address), it)
                            }
                            if (profile.notificationOperations.isNotEmpty()) {
                                ValuePreference(
                                    stringResource(R.string.profile_notification_events),
                                    formatTechnicalValues(profile.notificationOperations),
                                )
                            }
                            profile.dpOid?.takeIf(String::isNotBlank)?.let { ValuePreference("DP OID", it) }
                            if (profile.profilePolicyRules.isNotEmpty()) {
                                ValuePreference(
                                    stringResource(R.string.profile_policy_rules),
                                    formatTechnicalValues(profile.profilePolicyRules),
                                )
                            }
                            if (profile.gid1.isNullOrBlank() &&
                                profile.gid2.isNullOrBlank() &&
                                profile.smdpAddress.isNullOrBlank() &&
                                profile.notificationOperations.isEmpty() &&
                                profile.dpOid.isNullOrBlank() &&
                                profile.profilePolicyRules.isEmpty()
                            ) {
                                ValuePreference(
                                    stringResource(R.string.profile_technical_data_label),
                                    stringResource(R.string.profile_technical_empty),
                                )
                            }
                        }
                    }
                }
            }
            item("profile-danger", contentType = PageStart.Heading) {
                PreferenceExpansion(visible = !settings.hideProfileDeletion, blur = true) {
                    SectionHeading(stringResource(R.string.profile_danger_zone))
                    GroupedCard {
                        ArrowPreference(
                            title = stringResource(R.string.profile_delete),
                            enabled = !settings.hideProfileDeletion,
                            summary = stringResource(R.string.profile_delete_summary),
                            titleColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.titleColor(
                                color = MiuixTheme.colorScheme.error,
                            ),
                            onClick = { deleteStep = DeleteProfileStep.Warning },
                        )
                    }
                }
            }
        }
    }

    ProfileRenameDialog(
        show = showRename,
        nickname = profile?.nickname.orEmpty(),
        onDismiss = { showRename = false },
        onRename = { value ->
            onRename(value)
            showRename = false
        },
    )

    fun dismissDeleteStep(step: DeleteProfileStep) {
        if (deleteStep == step) deleteStep = null
    }

    OverlayDialog(
        show = deleteStep == DeleteProfileStep.Warning && !settings.hideProfileDeletion,
        title = stringResource(R.string.profile_delete_first_title),
        summary = stringResource(R.string.profile_delete_first_summary),
        onDismissRequest = { dismissDeleteStep(DeleteProfileStep.Warning) },
    ) {
        DialogActionRow(
            onCancel = { dismissDeleteStep(DeleteProfileStep.Warning) },
            confirmText = stringResource(R.string.common_continue),
            destructive = true,
            onConfirm = {
                if (deleteStep == DeleteProfileStep.Warning) deleteStep = DeleteProfileStep.Confirm
            },
        )
    }

    OverlayDialog(
        show = deleteStep == DeleteProfileStep.Confirm && !settings.hideProfileDeletion,
        onDismissFinished = {
            if (deleteStep == DeleteProfileStep.Confirmed) {
                deleteStep = null
                onDelete { success -> if (success) onBack() }
            }
        },
        title = stringResource(R.string.profile_delete_final_title),
        summary = stringResource(profileDeleteFinalSummaryRes(profile?.state)),
        onDismissRequest = { dismissDeleteStep(DeleteProfileStep.Confirm) },
    ) {
        DialogActionRow(
            onCancel = { dismissDeleteStep(DeleteProfileStep.Confirm) },
            confirmText = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                if (deleteStep == DeleteProfileStep.Confirm) deleteStep = DeleteProfileStep.Confirmed
            },
        )
    }

    ProfileTagsSheet(
        show = showTags,
        title = stringResource(R.string.profile_tags_title),
        initialTags = profile?.tags.orEmpty(),
        suggestedTags = suggestedTags,
        onCancel = { showTags = false },
        onSave = { tags ->
            onSetTags(tags)
            showTags = false
        },
    )

    val reminderScroll = rememberScrollState()
    // Saving may publish the new date before the outgoing sheet has finished closing.
    var sheetReminder by remember { mutableStateOf(profile?.reminderAt) }
    if (showReminder) sheetReminder = profile?.reminderAt
    OverlayBottomSheet(
        scrollOffset = { reminderScroll.value.toFloat() },
        show = showReminder,
        title = stringResource(R.string.profile_reminder_title_sheet),
        onDismissRequest = { showReminder = false },
    ) { padding ->
        Column(Modifier.verticalScroll(reminderScroll).padding(padding)) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SheetOption(
                    stringResource(R.string.reminder_week),
                    reminderToday.plusDays(7).toReminderInstant(reminderZone).formatReminderDate(reminderZone),
                ) {
                    setReminder(reminderToday.plusDays(7).toReminderInstant(reminderZone))
                }
                SheetOption(
                    stringResource(R.string.reminder_month),
                    reminderToday.plusDays(30).toReminderInstant(reminderZone).formatReminderDate(reminderZone),
                ) {
                    setReminder(reminderToday.plusDays(30).toReminderInstant(reminderZone))
                }
                SheetOption(
                    stringResource(R.string.reminder_choose_date),
                ) {
                    if (showReminder) {
                        showReminder = false
                        showCustomReminderDatePicker = true
                    }
                }
                sheetReminder?.let { saved ->
                    SheetOption(stringResource(R.string.reminder_clear), saved.formatReminderDate(), destructive = true) {
                        if (showReminder) {
                            showReminder = false
                            showClearReminder = true
                        }
                    }
                }
            }
            BottomSheetFooterSpacer()
        }
    }

    OverlayDialog(show = showClearReminder, title = stringResource(R.string.reminder_clear),
        summary = stringResource(R.string.reminder_clear_confirmation), onDismissRequest = { showClearReminder = false }) {
        DialogActionRow(onCancel = { showClearReminder = false }, confirmText = stringResource(R.string.common_clear),
            destructive = true, onConfirm = {
                if (showClearReminder) {
                    showClearReminder = false
                    onSetReminder(reminderLabel, null)
                }
            })
    }

    MiuixDatePickerDialog(
        show = showCustomReminderDatePicker,
        initialDate = reminderInitialDate,
        minimumDate = reminderFirstSelectableDate,
        maximumDate = reminderLatestDate,
        title = stringResource(R.string.reminder_choose_date),
        cancelText = stringResource(R.string.common_cancel),
        confirmText = stringResource(R.string.common_ok),
        onDismissRequest = { showCustomReminderDatePicker = false },
        onDateSelected = { selectedDate ->
            pendingCustomReminderDate = selectedDate.toString()
        },
    )

    val iconOptionsScroll = rememberScrollState()
    OverlayBottomSheet(
        scrollOffset = { iconOptionsScroll.value.toFloat() },
        show = showIconOptions,
        title = stringResource(R.string.profile_custom_icon),
        onDismissRequest = { showIconOptions = false },
    ) { padding ->
        Column(Modifier.verticalScroll(iconOptionsScroll).padding(padding)) {
            GlassCard(Modifier.fillMaxWidth()) {
                SheetOption(
                    stringResource(R.string.profile_icon_choose_profile),
                ) {
                    if (showIconOptions) {
                        pickForProvider = false
                        showIconOptions = false
                        runCatching { pickIcon.launch("image/*") }
                            .onFailure { showSnackbar(filePickerUnavailable, SnackbarDuration.Long) }
                    }
                }
                if (hasProviderIcon && isProviderIconHidden) {
                    SheetOption(
                        stringResource(R.string.profile_icon_restore_profile),
                    ) {
                        onSetProviderIconHidden(false, reportIconUpdateResult)
                        showIconOptions = false
                    }
                }
                if (hasProfileIcon) {
                    SheetOption(
                        stringResource(R.string.profile_icon_remove_profile),
                        destructive = true,
                    ) {
                        if (showIconOptions) {
                            showIconOptions = false
                            showRemoveProfileIconConfirmation = true
                        }
                    }
                }
                if (hasProviderIcon && !hasProfileIcon && !isProviderIconHidden) {
                    SheetOption(
                        stringResource(R.string.profile_icon_remove_shared_profile),
                        destructive = true,
                    ) {
                        if (showIconOptions) {
                            showIconOptions = false
                            showRemoveSharedProviderIconForProfileConfirmation = true
                        }
                    }
                }
            }
            if (canShareByProvider || hasProviderIcon) {
                Spacer(Modifier.height(8.dp))
                GlassCard(Modifier.fillMaxWidth()) {
                    if (canShareByProvider) {
                        SheetOption(
                            stringResource(R.string.profile_icon_choose_provider, providerLabel),
                        ) {
                            if (showIconOptions) {
                                pickForProvider = true
                                showIconOptions = false
                                runCatching { pickIcon.launch("image/*") }.onFailure {
                                    pickForProvider = false
                                    showSnackbar(filePickerUnavailable, SnackbarDuration.Long)
                                }
                            }
                        }
                    }
                    if (canShareByProvider && (hasProfileIcon || hasProviderIcon)) {
                        SheetOption(
                            stringResource(R.string.profile_icon_use_provider, providerLabel),
                        ) {
                            onApplyIconToProvider(reportIconUpdateResult)
                            showIconOptions = false
                        }
                    }
                    if (hasProviderIcon) {
                        SheetOption(
                            stringResource(R.string.profile_icon_remove_provider, providerLabel),
                            destructive = true,
                        ) {
                            if (showIconOptions) {
                                showIconOptions = false
                                showRemoveProviderIconConfirmation = true
                            }
                        }
                    }
                }
            }
            BottomSheetFooterSpacer()
        }
    }

    OverlayDialog(
        show = showRemoveSharedProviderIconForProfileConfirmation,
        title = stringResource(R.string.profile_icon_remove_title),
        summary = stringResource(R.string.profile_icon_remove_shared_profile_confirmation_summary),
        onDismissRequest = { showRemoveSharedProviderIconForProfileConfirmation = false },
    ) {
        DialogActionRow(
            onCancel = { showRemoveSharedProviderIconForProfileConfirmation = false },
            confirmText = stringResource(R.string.common_remove),
            destructive = true,
            onConfirm = {
                if (showRemoveSharedProviderIconForProfileConfirmation) {
                    showRemoveSharedProviderIconForProfileConfirmation = false
                    onSetProviderIconHidden(true, reportIconUpdateResult)
                }
            },
        )
    }

    OverlayDialog(
        show = showRemoveProfileIconConfirmation,
        title = stringResource(R.string.profile_icon_remove_title),
        summary = stringResource(R.string.profile_icon_remove_summary),
        onDismissRequest = { showRemoveProfileIconConfirmation = false },
    ) {
        DialogActionRow(
            onCancel = { showRemoveProfileIconConfirmation = false },
            confirmText = stringResource(R.string.common_remove),
            destructive = true,
            onConfirm = {
                if (showRemoveProfileIconConfirmation) {
                    showRemoveProfileIconConfirmation = false
                    onSetIcon(null, false, reportIconUpdateResult)
                }
            },
        )
    }

    OverlayDialog(
        show = showRemoveProviderIconConfirmation,
        title = stringResource(R.string.profile_icon_remove_provider_title, providerLabel),
        summary = stringResource(R.string.profile_icon_remove_provider_confirmation_summary),
        onDismissRequest = { showRemoveProviderIconConfirmation = false },
    ) {
        DialogActionRow(
            onCancel = { showRemoveProviderIconConfirmation = false },
            confirmText = stringResource(R.string.common_remove),
            destructive = true,
            onConfirm = {
                if (showRemoveProviderIconConfirmation) {
                    showRemoveProviderIconConfirmation = false
                    onSetIcon(null, true, reportIconUpdateResult)
                }
            },
        )
    }
}

@Composable
fun DownloadProfileScreen(
    initialValue: String,
    imei: String,
    busy: Boolean,
    readers: List<ReaderInfo>,
    selectedReaderId: String?,
    readerSelectable: Boolean,
    onBack: () -> Unit,
    onValueChange: (String) -> Unit,
    onScanQr: () -> Unit,
    onSelectReader: (String) -> Unit,
    onFindReaders: () -> Unit,
    onContinue: (DownloadRequest) -> Boolean,
) {
    var localValue by remember(initialValue) { mutableStateOf(initialValue) }
    var startRejected by remember { mutableStateOf(false) }
    // The confirmation code is a credential, so it stays out of saved state.
    var confirmationCode by remember(initialValue) { mutableStateOf("") }
    var imeiOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var showFieldEditor by remember { mutableStateOf(false) }
    var editingField by remember { mutableStateOf<DownloadField?>(null) }
    var validationAttempted by rememberSaveable { mutableStateOf(false) }
    var imageScanError by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val activationTooLong = stringResource(R.string.activation_error_too_long)
    val clipboardEmpty = stringResource(R.string.activation_error_clipboard_empty)
    val imageOpenError = stringResource(R.string.activation_error_image_open)
    val noQrError = stringResource(R.string.activation_error_no_qr)
    val qrReadError = stringResource(R.string.activation_error_qr_read)
    val filePickerUnavailable = stringResource(R.string.common_file_picker_unavailable)
    val downloadNotStarted = stringResource(R.string.activation_error_download_not_started)
    val imageDecodeScope = rememberCoroutineScope()
    val barcodeScanner = remember {
        lazy {
            BarcodeScanning.getClient(
                BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
            )
        }
    }
    DisposableEffect(barcodeScanner) {
        onDispose { if (barcodeScanner.isInitialized()) barcodeScanner.value.close() }
    }
    fun acceptActivationCode(value: CharSequence?, missingError: String) {
        if (value.isNullOrBlank()) {
            imageScanError = missingError
            return
        }
        if (value.length > MaxActivationInputCharacters) {
            imageScanError = activationTooLong
            return
        }
        val code = normalizeActivationInput(value.toString())
        if (code.isBlank()) {
            imageScanError = missingError
            return
        }
        if (code != localValue) confirmationCode = ""
        localValue = code
        onValueChange(code)
        imageScanError = null
    }
    val pickQrImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        imageScanError = null
        imageDecodeScope.launch {
            val decoded = try {
                withContext(Dispatchers.IO) { decodeBoundedQrImage(context, uri) }
            } catch (_: Exception) {
                imageScanError = imageOpenError
                return@launch
            }
            try {
                barcodeScanner.value.process(decoded.image)
                    .addOnSuccessListener { barcodes ->
                        acceptActivationCode(barcodes.firstNotNullOfOrNull(Barcode::getRawValue), noQrError)
                    }
                    .addOnFailureListener {
                        imageScanError = qrReadError
                    }
                    .addOnCompleteListener {
                        decoded.bitmap.recycle()
                    }
            } catch (_: RuntimeException) {
                decoded.bitmap.recycle()
                imageScanError = qrReadError
            }
        }
    }
    val effectiveImei = imeiOverride ?: imei
    val parsedRequest = remember(localValue, effectiveImei) {
        runCatching { DownloadRequest.parse(localValue, effectiveImei.takeIf(String::isNotBlank)) }
    }
    val requestResult = remember(parsedRequest, confirmationCode) {
        parsedRequest.map { request ->
            if (request.confirmationCodeRequired || confirmationCode.isNotBlank()) {
                request.withConfirmationCode(confirmationCode)
            } else {
                request
            }
        }
    }
    val confirmationCodeRequired = parsedRequest.getOrNull()?.confirmationCodeRequired == true
    fun replaceActivationCode(code: String) {
        localValue = code
        onValueChange(code)
    }
    fun editedActivationCode(edit: (DownloadRequest) -> DownloadRequest): Result<String> = runCatching {
        val edited = edit(parsedRequest.getOrNull() ?: DownloadRequest(smdpAddress = ""))
        buildActivationCode(edited.smdpAddress, edited.matchingId, edited.smdpOid, edited.confirmationCodeRequired)
            .also(DownloadRequest::parse)
    }
    DetailLazyScaffold(
        title = stringResource(R.string.action_download_profile),
        onBack = onBack,
        workflowAction = WorkflowAction(
            text = stringResource(
                if (busy) R.string.activation_checking_profile else R.string.common_continue,
            ),
            onClick = {
                validationAttempted = true
                startRejected = requestResult.getOrNull()
                    ?.takeIf(DownloadRequest::hasRequiredConfirmationCode)
                    ?.let(onContinue) == false
            },
            busy = busy,
            enabled = requestResult.getOrNull()?.hasRequiredConfirmationCode == true,
        ),
        actions = {
            IconButton(
                onClick = onScanQr,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Scan, defaultSize = 28.dp),
                    contentDescription = stringResource(R.string.activation_scan_qr),
                )
            }
        },
    ) { _ ->
        item(contentType = PageStart.Inset) {
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        value = localValue,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        onValueChange = {
                            val bounded = it.take(MaxActivationInputCharacters)
                            if (bounded != localValue) {
                                confirmationCode = ""
                                imageScanError = null
                                startRejected = false
                            }
                            localValue = bounded
                            onValueChange(bounded)
                        },
                        label = stringResource(R.string.activation_entry_label),
                        useLabelAsPlaceholder = true,
                        minLines = 2,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

            }
        }
        item {
            GroupedCard(
                modifier = Modifier.padding(top = 6.dp),
            ) {
                ArrowPreference(
                    title = stringResource(app.hyperlpa.R.string.activation_paste),
                    summary = stringResource(app.hyperlpa.R.string.activation_paste_summary),
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val item = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
                        acceptActivationCode(item?.coerceToText(context), clipboardEmpty)
                    },
                )
                ArrowPreference(
                    title = stringResource(app.hyperlpa.R.string.activation_image),
                    summary = stringResource(app.hyperlpa.R.string.activation_image_summary),
                    onClick = {
                        runCatching { pickQrImage.launch("image/*") }
                            .onFailure { imageScanError = filePickerUnavailable }
                    },
                )
            }
        }
        item {
            GroupedCard {
                val parsed = parsedRequest.getOrNull()
                ArrowPreference(
                    title = "SM-DP+",
                    summary = parsed?.smdpAddress ?: stringResource(R.string.activation_waiting_valid),
                    enabled = !busy,
                    onClick = { editingField = DownloadField.SmdpAddress; showFieldEditor = true },
                )
                ArrowPreference(
                    title = stringResource(R.string.activation_matching_id),
                    summary = stringResource(
                        if (parsed?.matchingId.isNullOrEmpty()) {
                            R.string.activation_not_included
                        } else {
                            R.string.activation_included
                        },
                    ),
                    enabled = !busy && parsed != null,
                    onClick = { editingField = DownloadField.MatchingId; showFieldEditor = true },
                )
                PreferenceValueExpansion(parsed?.smdpOid?.takeIf(String::isNotBlank)) { smdpOid ->
                    ArrowPreference(
                        title = "SM-DP+ OID",
                        summary = smdpOid,
                        enabled = !busy && parsed?.smdpOid == smdpOid,
                        onClick = { editingField = DownloadField.SmdpOid; showFieldEditor = true },
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.activation_confirmation_code),
                    summary = when {
                        confirmationCode.isNotBlank() -> stringResource(R.string.activation_entered)
                        confirmationCodeRequired -> stringResource(R.string.activation_required)
                        else -> stringResource(R.string.activation_not_required)
                    },
                    summaryColor = if (validationAttempted && confirmationCodeRequired && confirmationCode.isBlank()) {
                        BasicComponentDefaults.summaryColor(color = MiuixTheme.colorScheme.error)
                    } else {
                        BasicComponentDefaults.summaryColor()
                    },
                    enabled = !busy && parsed != null,
                    onClick = { editingField = DownloadField.ConfirmationCode; showFieldEditor = true },
                )
                ArrowPreference(
                    title = "IMEI",
                    summary = effectiveImei.ifBlank { stringResource(R.string.activation_not_supplied) },
                    enabled = !busy,
                    onClick = { editingField = DownloadField.Imei; showFieldEditor = true },
                )
                MutationContent(readers, contentKey = { it.isEmpty() }) { visibleReaders ->
                if (visibleReaders.isEmpty()) {
                    ArrowPreference(
                        title = stringResource(R.string.download_install_to),
                        summary = stringResource(R.string.profiles_find_readers),
                        enabled = !busy && readerSelectable,
                        onClick = onFindReaders,
                    )
                } else {
                    val selectedReader = visibleReaders.firstOrNull { it.id == selectedReaderId }
                    OverlayDropdownPreference(
                        title = stringResource(R.string.download_install_to),
                        summary = selectedReader?.detail ?: stringResource(R.string.profiles_select_reader),
                        items = visibleReaders.map { it.name },
                        selectedIndex = visibleReaders.indexOf(selectedReader),
                        enabled = !busy && readerSelectable,
                        onSelectedIndexChange = { index -> readers.getOrNull(index)?.id?.let(onSelectReader) },
                    )
                }
                }
            }
        }
        item("activation-feedback") {
            Column {
                PreferenceValueExpansion(requestResult.exceptionOrNull()?.takeIf { validationAttempted }) { error ->
                    PageErrorText(localizedDownloadRequestError(error))
                }
                PreferenceExpansion(visible = validationAttempted && requestResult.getOrNull()?.let {
                    it.confirmationCodeRequired && it.confirmationCode.isNullOrBlank()
                } == true, blur = true) {
                    PageErrorText(stringResource(R.string.failure_confirmation_code_required))
                }
                PreferenceValueExpansion(imageScanError) { PageErrorText(it) }
                PreferenceExpansion(visible = startRejected && !busy, blur = true) { PageErrorText(downloadNotStarted) }
            }
        }
    }
    val parsed = parsedRequest.getOrNull()
    val resources = LocalResources.current
    val closeEditor = { showFieldEditor = false }
    fun errorFor(result: Result<*>): String? =
        result.exceptionOrNull()?.let { resources.getString(downloadRequestErrorResource(it)) }
    TextInputDialog(
        show = showFieldEditor && editingField == DownloadField.SmdpAddress,
        onDismissFinished = { if (!showFieldEditor) editingField = null },
        title = "SM-DP+",
        summary = stringResource(R.string.download_smdp_dialog_summary),
        label = stringResource(R.string.download_smdp_label),
        initialValue = parsed?.smdpAddress.orEmpty(),
        maxLength = 253,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        validate = { value -> errorFor(editedActivationCode { it.copy(smdpAddress = value.trim()) }) },
        onDismiss = closeEditor,
        onConfirm = { value ->
            editedActivationCode { it.copy(smdpAddress = value.trim()) }.onSuccess(::replaceActivationCode)
            closeEditor()
        },
    )
    TextInputDialog(
        show = showFieldEditor && editingField == DownloadField.MatchingId,
        onDismissFinished = { if (!showFieldEditor) editingField = null },
        title = stringResource(R.string.activation_matching_id),
        summary = stringResource(R.string.download_matching_id_dialog_summary),
        initialValue = parsed?.matchingId.orEmpty(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
        maxLength = 1_024,
        allowBlank = true,
        validate = { value ->
            if ('$' in value) {
                resources.getString(R.string.activation_error_matching_invalid)
            } else {
                errorFor(editedActivationCode { it.copy(matchingId = value.trim().ifEmpty { null }) })
            }
        },
        onDismiss = closeEditor,
        onConfirm = { value ->
            editedActivationCode { it.copy(matchingId = value.trim().ifEmpty { null }) }.onSuccess(::replaceActivationCode)
            closeEditor()
        },
    )
    TextInputDialog(
        show = showFieldEditor && editingField == DownloadField.SmdpOid,
        onDismissFinished = { if (!showFieldEditor) editingField = null },
        title = "SM-DP+ OID",
        summary = stringResource(R.string.download_oid_dialog_summary),
        initialValue = parsed?.smdpOid.orEmpty(),
        maxLength = 256,
        allowBlank = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        validate = { value -> errorFor(editedActivationCode { it.copy(smdpOid = value.trim().ifEmpty { null }) }) },
        onDismiss = closeEditor,
        onConfirm = { value ->
            editedActivationCode { it.copy(smdpOid = value.trim().ifEmpty { null }) }.onSuccess(::replaceActivationCode)
            closeEditor()
        },
    )
    TextInputDialog(
        show = showFieldEditor && editingField == DownloadField.ConfirmationCode,
        onDismissFinished = { if (!showFieldEditor) editingField = null },
        title = stringResource(R.string.activation_confirmation_code),
        summary = stringResource(R.string.activation_confirmation_help),
        initialValue = confirmationCode,
        maxLength = 128,
        allowBlank = !confirmationCodeRequired,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation(),
        validate = { value -> errorFor(runCatching { DownloadRequest(smdpAddress = "").withConfirmationCode(value) }) },
        onDismiss = closeEditor,
        onConfirm = { value ->
            confirmationCode = value.trim()
            closeEditor()
        },
    )
    TextInputDialog(
        show = showFieldEditor && editingField == DownloadField.Imei,
        onDismissFinished = { if (!showFieldEditor) editingField = null },
        title = "IMEI",
        summary = stringResource(R.string.download_imei_dialog_summary),
        initialValue = effectiveImei,
        maxLength = 16,
        allowBlank = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        inputFilter = { it.filter(Char::isDigit) },
        onDismiss = closeEditor,
        onConfirm = { value ->
            imeiOverride = value
            closeEditor()
        },
    )
}

private enum class DownloadField { SmdpAddress, MatchingId, SmdpOid, ConfirmationCode, Imei }

private data class DecodedQrImage(
    val image: InputImage,
    val bitmap: Bitmap,
)

private fun decodeBoundedQrImage(context: Context, uri: Uri): DecodedQrImage {
    val encoded = context.contentResolver.openInputStream(uri)?.use { input ->
        input.readBytesLimited(MaxQrEncodedImageBytes)
    } ?: throw IllegalArgumentException("The selected image could not be opened")
    try {
        val source = ImageDecoder.createSource(ByteBuffer.wrap(encoded))
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val sourceWidth = info.size.width
            val sourceHeight = info.size.height
            require(sourceWidth in 1..MaxQrSourceDimension)
            require(sourceHeight in 1..MaxQrSourceDimension)
            val longestEdge = maxOf(sourceWidth, sourceHeight)
            if (longestEdge > MaxQrDecodedEdge) {
                val scale = MaxQrDecodedEdge.toDouble() / longestEdge.toDouble()
                decoder.setTargetSize(
                    maxOf(1, (sourceWidth * scale).roundToInt()),
                    maxOf(1, (sourceHeight * scale).roundToInt()),
                )
            }
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
            decoder.setMemorySizePolicy(ImageDecoder.MEMORY_POLICY_LOW_RAM)
        }
        return DecodedQrImage(
            image = InputImage.fromBitmap(bitmap, 0),
            bitmap = bitmap,
        )
    } finally {
        encoded.fill(0)
    }
}

private fun InputStream.readBytesLimited(maxBytes: Int): ByteArray {
    val output = ByteArrayOutputStream(minOf(32 * 1024, maxBytes))
    val buffer = ByteArray(32 * 1024)
    var total = 0
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        if (count == 0) continue
        require(total <= maxBytes - count) { "The selected image is too large" }
        output.write(buffer, 0, count)
        total += count
    }
    return output.toByteArray()
}

private fun normalizeActivationInput(value: String): String {
    if (value.length > MaxActivationInputCharacters) return ""
    val trimmed = value.trim()
    if (trimmed.startsWith("LPA:", ignoreCase = true)) return trimmed
    val uri = runCatching { trimmed.toUri() }.getOrNull() ?: return trimmed
    return runCatching {
        listOf("carddata", "activationCode", "activation_code", "code")
            .firstNotNullOfOrNull(uri::getQueryParameter)
    }.getOrNull()
        ?.trim()
        ?.takeIf { it.startsWith("LPA:", ignoreCase = true) }
        ?: trimmed
}

@Composable
private fun localizedDownloadRequestError(error: Throwable): String =
    stringResource(downloadRequestErrorResource(error))

@Composable
private fun BatchItemRow(title: String, value: String, failed: Boolean) {
    WithoutTextMotion {
        BasicComponent(
            title = title,
            summary = value,
            titleColor = BasicComponentDefaults.titleColor(
                disabledColor = MiuixTheme.colorScheme.onBackground,
            ),
            summaryColor = BasicComponentDefaults.summaryColor(
                disabledColor = if (failed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            ),
            enabled = false,
        )
    }
}

private fun batchLineErrorResource(error: Throwable?): Int = when ((error as? BatchLineException)?.reason) {
    BatchLineError.LINE_TOO_LONG -> R.string.batch_error_line_too_long
    BatchLineError.MULTIPLE_SEPARATORS -> R.string.batch_error_multiple_separators
    BatchLineError.ACTIVATION_CODE_MISSING -> R.string.batch_error_activation_code_missing
    BatchLineError.CONFIRMATION_CODE_TOO_LONG -> R.string.activation_error_confirmation_too_long
    BatchLineError.CONFIRMATION_CODE_MISSING -> R.string.batch_error_confirmation_code_missing
    null -> error?.let(::downloadRequestErrorResource) ?: R.string.activation_error_invalid
}

@Composable
private fun PageErrorText(text: String) {
    WithoutTextMotion {
        Text(
            text = text,
            color = MiuixTheme.colorScheme.error,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier
                .padding(horizontal = 28.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
fun ProfileDownloadConfirmationScreen(
    preview: ProfileDownloadPreview,
    iccidRedaction: RedactionMode,
    cloudIcon: ByteArray?,
    estimatedDownloadBytes: Long?,
    enrichmentLoading: Boolean,
    downloadOperation: LpaOperation.Downloading?,
    showCancelConfirmation: Boolean,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onDismissCancelConfirmation: () -> Unit,
    onConfirmCancel: () -> Unit,
) {
    val profile = preview.profile
    val artworkProfile = if (cloudIcon != null) profile.copy(iconBase64 = null) else profile
    val artwork = rememberProfileArtwork(artworkProfile, cloudIcon, cloudIconLookupPending = enrichmentLoading)
    val artworkBitmap = artwork.bitmap
    val displayName = profile.name.ifBlank { profile.providerName }
        .ifBlank { stringResource(R.string.profile_default_name) }
    val network = listOfNotNull(profile.mcc, profile.mnc)
        .filter(String::isNotBlank)
        .joinToString(" ")
        .ifBlank { stringResource(R.string.common_unavailable) }
    var moreExpanded by rememberSaveable { mutableStateOf(false) }
    val progressOperation = downloadOperation?.takeUnless { it.stage == DownloadStage.CONFIRMING }
    val progressVisible = progressOperation != null
    val navigationEventState = rememberNavigationEventState(
        currentInfo = NavigationEventInfo.None,
    )
    val handleBack: () -> Unit = if (progressVisible) ({}) else onBack

    NavigationBackHandler(
        state = navigationEventState,
        isBackEnabled = progressVisible,
        onBackCompleted = {},
    )

    DetailLazyScaffold(
        title = "",
        onBack = handleBack,
        showBackButton = !progressVisible,
        workflowAction = if (progressVisible) null else WorkflowAction(
            text = stringResource(R.string.common_download),
            onClick = onDownload,
        ),
        collapsedTitle = displayName,
        collapsedBarRevealStart = 132.dp,
        fadeArtworkOnCollapse = true,
        background = { ProfileGradientBackdrop(bitmap = artworkBitmap, accentFallback = true) },
    ) { _ ->
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ResolvedProfileArtwork(
                    profile = artworkProfile,
                    artwork = artwork,
                    isEnabled = true,
                    size = 72.dp,
                    cornerRadius = 18.dp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = displayName,
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                profile.providerName
                    .takeIf { it.isNotBlank() && !it.equals(displayName, ignoreCase = true) }
                    ?.let { provider ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = provider,
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
            }
        }
        item {
            GroupedCard {
                ValuePreference(
                    title = stringResource(R.string.profile_provider),
                    value = profile.providerName.ifBlank { stringResource(R.string.common_unavailable) },
                )
                ValuePreference(
                    title = "ICCID",
                    value = profile.iccid
                        .takeIf(String::isNotBlank)
                        ?.let { redactIdentifier(it, iccidRedaction) }
                        ?: stringResource(R.string.common_unavailable),
                )
                ValuePreference(
                    title = stringResource(R.string.download_available_storage),
                    value = preview.freeNonVolatileMemory?.let {
                        stringResource(R.string.download_storage_free, formatBytes(it))
                    } ?: stringResource(R.string.common_unavailable),
                )
                ValuePreference(
                    title = stringResource(R.string.download_estimated_size),
                    value = when {
                        estimatedDownloadBytes != null -> stringResource(
                            R.string.profile_size_estimated,
                            formatBytes(estimatedDownloadBytes),
                        )
                        enrichmentLoading -> stringResource(R.string.download_checking_cloud)
                        else -> stringResource(R.string.common_unavailable)
                    },
                )
                DisclosurePreference(
                    title = stringResource(R.string.download_more),
                    expanded = moreExpanded,
                    summary = if (moreExpanded) {
                        stringResource(R.string.download_hide_technical)
                    } else {
                        stringResource(R.string.download_more_summary)
                    },
                    onClick = { moreExpanded = !moreExpanded },
                )
                    PreferenceExpansion(visible = moreExpanded) {
                    Column {
                        ValuePreference(title = stringResource(R.string.profile_network), value = network)
                        ValuePreference(
                            title = stringResource(R.string.profile_class),
                            value = stringResource(profile.profileClass.labelResource()),
                        )
                        profile.gid1?.takeIf(String::isNotBlank)?.let { ValuePreference("GID1", it) }
                        profile.gid2?.takeIf(String::isNotBlank)?.let { ValuePreference("GID2", it) }
                    }
                }
            }
        }
    }

    ProfileDownloadProgressBar(progressOperation)

    OverlayDialog(
        show = showCancelConfirmation,
        title = stringResource(R.string.download_cancel_title),
        summary = stringResource(R.string.download_cancel_summary),
        onDismissRequest = onDismissCancelConfirmation,
    ) {
        DialogActionRow(
            onCancel = onDismissCancelConfirmation,
            cancelText = stringResource(R.string.download_stay_here),
            confirmText = stringResource(R.string.download_go_back),
            destructive = true,
            onConfirm = onConfirmCancel,
        )
    }
}

@Composable
internal fun ProfileDownloadProgressBar(
    operation: LpaOperation.Downloading?,
    modifier: Modifier = Modifier,
) {
    var retained by remember { mutableStateOf(operation) }
    if (operation != null) retained = operation
    val displayed = retained
    val sentBytes = displayed?.sentBytes?.coerceAtLeast(0L)
    val totalBytes = displayed?.totalBytes?.takeIf { it > 0L }
    val targetProgress = if (sentBytes != null && totalBytes != null) {
        (sentBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress ?: 0f,
        animationSpec = spring(dampingRatio = 1f, stiffness = 650f, visibilityThreshold = 0.0005f),
        label = "Downloaded fraction",
    )
    val stageText = when (displayed?.stage) {
        null -> ""
        DownloadStage.PREPARING -> stringResource(R.string.download_progress_preparing)
        DownloadStage.CONNECTING -> stringResource(R.string.download_progress_connecting)
        DownloadStage.AUTHENTICATING -> stringResource(R.string.download_progress_authenticating)
        DownloadStage.CONFIRMING -> stringResource(R.string.download_progress_preparing)
        DownloadStage.DOWNLOADING -> stringResource(R.string.download_progress_downloading)
        DownloadStage.FINALIZING -> stringResource(R.string.download_progress_finalizing)
        DownloadStage.INSTALLING -> stringResource(R.string.download_progress_installing)
    }
    top.yukonga.miuix.kmp.overlay.OverlayDialog(
        show = operation != null,
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .then(if (targetProgress == null) Modifier.clip(RoundedCornerShape(36.dp)) else Modifier),
        cornerRadius = 36.dp,
        backgroundColor = if (targetProgress == null && !app.hyperlpa.ui.theme.LocalDarkTheme.current)
            androidx.compose.ui.graphics.Color.White else MiuixTheme.colorScheme.background,
        onDismissRequest = null,
        onDismissFinished = { if (operation == null) retained = null },
    ) {
        NavigationBackHandler(state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            isBackEnabled = true, onBackCompleted = {})
        MutationContent(targetProgress != null) { determinate ->
        if (!determinate) {
            app.hyperlpa.ui.components.OperationLoadingRow(stageText)
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalPlainTextMotion provides null) {
                    Text(stageText, style = MiuixTheme.textStyles.body1, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.download_progress_detail,
                        ((targetProgress ?: progress) * 100).roundToInt(), formatBytes(sentBytes ?: 0L), formatBytes(totalBytes ?: 0L)),
                        style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            top.yukonga.miuix.kmp.basic.LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
        }
        }
    }
}

@Composable
fun ProfileDownloadResultScreen(
    result: ProfileDownloadResult,
    profile: ProfileInfo,
    cloudIcon: ByteArray?,
    busy: Boolean,
    onBack: () -> Unit,
    onEnable: () -> Unit,
    onRename: (String) -> Unit,
    onDone: () -> Unit,
) {
    var showRename by remember { mutableStateOf(false) }
    val displayName = profile.name.ifBlank { profile.providerName }
        .ifBlank { stringResource(R.string.profile_default_name) }
    val artworkProfile = if (cloudIcon != null) profile.copy(iconBase64 = null) else profile
    val artwork = rememberProfileArtwork(artworkProfile, cloudIcon)
    val artworkBitmap = artwork.bitmap

    DetailLazyScaffold(
        title = "",
        onBack = onBack,
        showBackButton = false,
        collapsedTitle = displayName,
        workflowAction = WorkflowAction(
            text = stringResource(R.string.common_done),
            onClick = onDone,
            enabled = !busy,
        ),
        collapsedBarRevealStart = 132.dp,
        fadeArtworkOnCollapse = true,
        background = { ProfileGradientBackdrop(bitmap = artworkBitmap, accentFallback = true) },
    ) { _ ->
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ResolvedProfileArtwork(
                    profile = artworkProfile,
                    artwork = artwork,
                    isEnabled = true,
                    size = 72.dp,
                    cornerRadius = 18.dp,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.download_success_title),
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        R.string.download_success_summary,
                        profile.providerName.ifBlank {
                            stringResource(R.string.download_success_profile_fallback)
                        },
                    ),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item {
            GroupedCard {
                ValuePreference(
                    title = stringResource(R.string.download_storage_used),
                    value = result.installedBytes?.let { formatBytes(it) }
                        ?: stringResource(R.string.common_unavailable),
                )
                ValuePreference(
                    title = stringResource(R.string.download_storage_free_title),
                    value = result.freeNonVolatileMemory?.let { formatBytes(it) }
                        ?: stringResource(R.string.common_unavailable),
                )
                if (profile.iccid.isNotBlank()) {
                    ArrowPreference(
                        title = stringResource(R.string.profile_detail_display_name),
                        summary = profile.nickname.ifBlank { stringResource(R.string.profile_use_profile_name) },
                        enabled = !busy,
                        onClick = { showRename = true },
                    )
                    PreferenceExpansion(visible = profile.state != ProfileState.ENABLED, blur = true) {
                        ArrowPreference(
                            title = stringResource(R.string.download_enable_profile),
                            summary = stringResource(R.string.download_enable_profile_summary),
                            enabled = !busy && profile.state != ProfileState.ENABLED,
                            onClick = onEnable,
                        )
                    }
                }
            }
        }
    }

    ProfileRenameDialog(
        show = showRename,
        nickname = profile.nickname,
        onDismiss = { showRename = false },
        onRename = { value ->
            onRename(value)
            showRename = false
        },
    )
}

@Composable
fun BatchDownloadScreen(
    imei: String,
    state: BatchDownloadUiState,
    onBack: () -> Unit,
    onDownload: (List<DownloadRequest>) -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
) {
    var values by remember { mutableStateOf("") }
    var showClearConfirmation by remember { mutableStateOf(false) }
    val batchSummary = remember(values, imei) {
        val lines = values.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .take(MaxProvisioningQueueItems + 1)
            .toList()
        val effectiveImei = imei.takeIf(String::isNotBlank)
        val parsed = lines.map { line ->
            runCatching { parseBatchDownloadLine(line, effectiveImei) }
        }
        val parsedRequests = parsed.mapNotNull(Result<DownloadRequest>::getOrNull)
        val validCount = parsedRequests.size
        val seenRequests = HashMap<Triple<String, String?, String?>, Int>(parsedRequests.size)
        var firstDuplicate: Pair<Int, Int>? = null
        var uniqueCount = 0
        parsed.forEachIndexed { line, result ->
            val request = result.getOrNull() ?: return@forEachIndexed
            val key = Triple(request.smdpAddress, request.matchingId, request.smdpOid)
            val original = seenRequests.putIfAbsent(key, line)
            if (original == null) {
                uniqueCount++
            } else if (firstDuplicate == null) {
                firstDuplicate = original to line
            }
        }
        BatchInputSummary(
            lines = lines,
            parsed = parsed,
            parsedRequests = parsedRequests,
            validCount = validCount,
            duplicateCount = validCount - uniqueCount,
            firstInvalidLine = parsed.indexOfFirst(Result<DownloadRequest>::isFailure),
            firstDuplicate = firstDuplicate,
        )
    }
    val lines = batchSummary.lines
    val parsed = batchSummary.parsed
    val parsedRequests = batchSummary.parsedRequests
    val validCount = batchSummary.validCount
    val duplicateCount = batchSummary.duplicateCount
    val withinQueueLimit = lines.size <= MaxProvisioningQueueItems
    val firstInvalidLine = batchSummary.firstInvalidLine
    val firstDuplicate = batchSummary.firstDuplicate
    val lineError = when {
        firstInvalidLine >= 0 -> stringResource(
            R.string.batch_line_error,
            firstInvalidLine + 1,
            stringResource(batchLineErrorResource(parsed[firstInvalidLine].exceptionOrNull())),
        )
        firstDuplicate != null -> stringResource(
            R.string.batch_line_duplicate,
            firstDuplicate.second + 1,
            firstDuplicate.first + 1,
        )
        else -> null
    }

    DetailLazyScaffold(
        title = stringResource(R.string.batch_download_title),
        onBack = onBack,
        workflowAction = WorkflowAction(
            text = if (state.running) {
                stringResource(R.string.batch_download_in_progress)
            } else {
                pluralStringResource(R.plurals.batch_download_profiles, validCount, validCount)
            },
            onClick = { onDownload(parsedRequests) },
            enabled = !state.loading &&
                !state.requiresClearBeforeNewBatch &&
                lines.isNotEmpty() &&
                withinQueueLimit &&
                validCount == lines.size &&
                duplicateCount == 0,
            busy = state.running,
        ),
        packStaticContent = false,
    ) { _ ->
        item {
            TextField(
                value = values,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                onValueChange = { values = it.take(MaxBatchInputCharacters) },
                label = stringResource(R.string.batch_download_instructions),
                useLabelAsPlaceholder = true,
                minLines = 8,
                maxLines = 16,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 6.dp),
            )
        }
        item {
            WithoutTextMotion {
                GroupedCard {
                    ValuePreference(title = stringResource(R.string.batch_codes), value = lines.size.toString())
                    ValuePreference(title = stringResource(R.string.batch_valid), value = validCount.toString())
                    ValuePreference(
                        title = stringResource(R.string.batch_invalid),
                        value = (lines.size - validCount).toString(),
                    )
                    ValuePreference(
                        title = stringResource(R.string.batch_queue_limit),
                        value = stringResource(
                            R.string.batch_queue_limit_value,
                            lines.size,
                            MaxProvisioningQueueItems,
                        ),
                    )
                    MutationContent(duplicateCount, contentKey = { it > 0 }) { shownCount ->
                        if (shownCount > 0) {
                        ValuePreference(
                            title = stringResource(R.string.batch_duplicates),
                            value = shownCount.toString(),
                        )
                        }
                    }
                }
            }
        }
        item("batch-feedback") {
            Column {
                PreferenceValueExpansion(lineError) { PageErrorText(it) }
                PreferenceValueExpansion(state.notice) { PageErrorText(it) }
            }
        }
        if (state.items.isNotEmpty()) {
            mutationItem("batch-queue", contentType = PageStart.Heading) {
                SectionHeading(
                    stringResource(
                        if (state.restored) R.string.batch_saved_queue else R.string.batch_queue,
                    ),
                )
            }
            lazyGroup(state.items, key = { "batch-${it.index}" }, contentType = "batch-item") { item ->
                        BatchItemRow(
                            title = "${item.index + 1}. ${item.address}",
                            failed = item.error != null || item.status == BatchDownloadStatus.FAILED,
                            value = item.detail ?: when (item.error) {
                                BatchDownloadError.DOWNLOAD_FAILED -> stringResource(
                                    app.hyperlpa.R.string.provisioning_error_download_failed,
                                )
                                BatchDownloadError.INTERRUPTED_UNVERIFIED ->
                                    stringResource(app.hyperlpa.R.string.provisioning_error_interrupted)
                                BatchDownloadError.CANCELLED_UNVERIFIED ->
                                    stringResource(
                                        app.hyperlpa.R.string.provisioning_error_cancelled_unverified,
                                    )
                                BatchDownloadError.OUTCOME_UNVERIFIED ->
                                    stringResource(
                                        app.hyperlpa.R.string.provisioning_error_outcome_unverified,
                                    )
                                null -> when (item.status) {
                                    BatchDownloadStatus.WAITING -> stringResource(R.string.batch_status_waiting)
                                    BatchDownloadStatus.DOWNLOADING -> stringResource(R.string.batch_status_downloading)
                                    BatchDownloadStatus.SUCCEEDED -> stringResource(R.string.batch_status_installed)
                                    BatchDownloadStatus.FAILED -> stringResource(R.string.batch_status_failed)
                                    BatchDownloadStatus.CANCELLED -> stringResource(R.string.batch_status_cancelled)
                                    BatchDownloadStatus.INTERRUPTED ->
                                        stringResource(app.hyperlpa.R.string.provisioning_error_interrupted)
                                }
                            },
                        )
            }
            mutationItem("batch-progress") {
                WithoutTextMotion {
                    GroupedCard {
                        ValuePreference(
                            title = stringResource(R.string.batch_progress),
                            value = stringResource(
                                R.string.batch_progress_value,
                                state.completedCount,
                                state.failedCount,
                            ),
                        )
                    }
                }
            }
        }
        val canResume = !state.running && state.resumableCount > 0
        val canRetry = !state.running && state.retryableCount > 0
        item(key = "batch-available-actions") {
            PreferenceValueExpansion(state.takeIf { it.items.isNotEmpty() && (it.running || canResume || canRetry) }) { shown ->
                GroupedCard {
                    PreferenceExpansion(visible = shown.running, blur = true) {
                        ArrowPreference(
                            title = stringResource(R.string.batch_cancel_remaining),
                            enabled = state.running,
                            onClick = onCancel,
                        )
                    }
                    PreferenceExpansion(visible = !shown.running && shown.resumableCount > 0, blur = true) {
                        ArrowPreference(
                            enabled = canResume,
                            title = pluralStringResource(
                                R.plurals.batch_resume_pending,
                                shown.resumableCount,
                                shown.resumableCount,
                            ),
                            onClick = onResume,
                        )
                    }
                    PreferenceExpansion(visible = !shown.running && shown.retryableCount > 0, blur = true) {
                        ArrowPreference(
                            enabled = canRetry,
                            title = pluralStringResource(
                                R.plurals.batch_retry_failed,
                                shown.retryableCount,
                                shown.retryableCount,
                            ),
                            onClick = onRetry,
                        )
                    }
                }
            }
        }
        item(key = "batch-clear-action") {
            PreferenceExpansion(visible = !state.running && state.hasSavedQueue, blur = true) {
                GroupedCard {
                    ArrowPreference(
                        title = stringResource(R.string.batch_clear_saved),
                        enabled = !state.running && state.hasSavedQueue,
                        titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                        onClick = { showClearConfirmation = true },
                    )
                }
            }
        }
    }

    OverlayDialog(
        show = showClearConfirmation,
        title = stringResource(R.string.batch_clear_title),
        summary = stringResource(R.string.batch_clear_summary),
        onDismissRequest = { showClearConfirmation = false },
    ) {
        DialogActionRow(
            onCancel = { showClearConfirmation = false },
            confirmText = stringResource(R.string.common_clear),
            destructive = true,
            onConfirm = {
                if (showClearConfirmation) {
                    showClearConfirmation = false
                    onClear()
                }
            },
        )
    }
}

private enum class ResetEuiccStep { Warning, Confirm, Final, Confirmed }

@Composable
fun EuiccDetailsScreen(
    info: EuiccInfo?,
    cardName: String?,
    reader: ReaderInfo?,
    installedProfileCount: Int,
    enabledProfileCount: Int,
    discoveredSmdpAddresses: List<String>,
    settings: AppSettings,
    onBack: () -> Unit,
    onSetCardName: (String) -> Unit,
    onReset: () -> Unit,
    onSetDefaultSmdpAddress: (String) -> Unit,
    onDiscoverProfiles: (String?) -> Unit,
    onUseDiscoveredAddress: (String) -> Unit,
    initializing: Boolean = false,
) {
    var resetStep by remember(info?.eid) { mutableStateOf<ResetEuiccStep?>(null) }
    var advancedDetailsExpanded by rememberSaveable(info?.eid) { mutableStateOf(false) }
    var showDefaultSmdpEditor by remember { mutableStateOf(false) }
    var showSmdsEditor by remember { mutableStateOf(false) }
    var showCardNameEditor by remember { mutableStateOf(false) }
    val discovered = androidx.compose.runtime.key(info?.eid) {
        rememberRevealList(discoveredSmdpAddresses) { it }
    }
    DetailLazyScaffold(
        title = stringResource(R.string.euicc_information_title),
        onBack = onBack,
        pageState = when {
            info != null -> PageStateKind.CONTENT
            initializing -> PageStateKind.LOADING
            else -> PageStateKind.EMPTY
        },
        pageStateContent = { kind ->
            if (kind == PageStateKind.LOADING) LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize())
            else EmptyState(
                title = stringResource(R.string.euicc_not_connected),
                icon = ReaderStateIcon,
                modifier = Modifier.fillMaxSize(),
            )
        },
    ) { _ ->
        if (info != null) {
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_identity)) }
            item {
                GroupedCard {
                    ArrowPreference(
                        title = stringResource(R.string.euicc_card_name),
                        summary = cardName ?: stringResource(R.string.euicc_card_name_not_set),
                        onClick = { showCardNameEditor = true },
                    )
                    PreferenceValueExpansion(info.productName.takeIf(String::isNotBlank)) { product ->
                        ValuePreference(
                            title = stringResource(R.string.euicc_product),
                            value = product,
                        )
                    }
                    ValuePreference(
                        title = stringResource(R.string.euicc_eid),
                        value = redactIdentifier(info.eid, settings.eidRedaction),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_category),
                        value = info.euiccCategory.takeIf(String::isNotBlank)
                            ?.let { value -> formatTechnicalValue(value) }
                            ?: stringResource(R.string.common_unavailable),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_sas_accreditation),
                        value = info.sasAccreditationNumber.ifBlank {
                            stringResource(R.string.common_unavailable)
                        },
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_firmware),
                        value = info.firmwareVersion.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_connection)) }
            item {
                GroupedCard {
                    ValuePreference(
                        title = stringResource(R.string.euicc_reader),
                        value = reader?.name ?: stringResource(R.string.common_unavailable),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_access_type),
                        value = reader?.kind?.let { stringResource(it.labelResource()) }
                            ?: stringResource(R.string.common_unavailable),
                    )
                    PreferenceValueExpansion(reader?.detail?.takeIf(String::isNotBlank)) { detail ->
                        ValuePreference(title = stringResource(R.string.euicc_reader_details), value = detail)
                    }
                    ValuePreference(
                        title = stringResource(R.string.euicc_last_refreshed),
                        value = info.refreshedAt.formatDateTime(),
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_profiles_storage)) }
            item {
                GroupedCard {
                    ValuePreference(
                        title = stringResource(R.string.euicc_installed_profiles),
                        value = installedProfileCount.toString(),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_enabled_profiles),
                        value = enabledProfileCount.toString(),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_installed_apps),
                        value = info.installedApplicationCount?.toString()
                            ?: stringResource(R.string.common_unavailable),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_free_nonvolatile),
                        value = info.freeNonVolatileMemory?.let { formatBytes(it) }
                            ?: stringResource(R.string.common_unavailable),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_free_volatile),
                        value = info.freeVolatileMemory?.let { formatBytes(it) }
                            ?: stringResource(R.string.common_unavailable),
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_specifications)) }
            item {
                GroupedCard {
                    ValuePreference(title = "SGP.22", value = info.sgp22Version.ifBlank { stringResource(R.string.common_unavailable) })
                    ValuePreference(
                        title = stringResource(R.string.euicc_profile_package),
                        value = info.profileVersion.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                    ValuePreference(title = "GlobalPlatform", value = info.globalPlatformVersion.ifBlank { stringResource(R.string.common_unavailable) })
                    ValuePreference(title = "ETSI TS 102 241", value = info.ts102241Version.ifBlank { stringResource(R.string.common_unavailable) })
                    ValuePreference(
                        title = stringResource(R.string.euicc_protection_profile),
                        value = info.protectionProfileVersion.ifBlank {
                            stringResource(R.string.common_unavailable)
                        },
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_capabilities)) }
            item {
                GroupedCard {
                    ValuePreference(
                        title = stringResource(R.string.euicc_uicc_capabilities),
                        value = formatTechnicalValues(info.uiccCapabilities),
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_remote_provisioning),
                        value = formatTechnicalValues(info.rspCapabilities),
                    )
                }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.euicc_provisioning)) }
            item {
                GroupedCard {
                    ArrowPreference(
                        title = stringResource(R.string.euicc_default_smdp),
                        summary = info.defaultSmdpAddress.ifBlank {
                            stringResource(R.string.euicc_not_configured)
                        },
                        onClick = { showDefaultSmdpEditor = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.euicc_root_smds),
                        summary = info.rootSmdsAddress.ifBlank {
                            stringResource(R.string.euicc_not_configured)
                        },
                        onClick = { showSmdsEditor = true },
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_platform_label),
                        value = info.platformLabel.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                    ValuePreference(
                        title = stringResource(R.string.euicc_discovery_service),
                        value = info.discoveryBaseUrl.ifBlank { stringResource(R.string.common_unavailable) },
                    )
                }
            }
            if (discovered.entries.isNotEmpty()) {
                item("discovered-profiles-heading", contentType = PageStart.Heading) {
                    discovered.Group { SectionHeading(stringResource(R.string.euicc_discovered_profiles)) }
                }
                item("discovered-profiles") {
                    GroupedCard(bottomSpacing = 0.dp) {
                        discovered.entries.forEach { address ->
                            androidx.compose.runtime.key(address) {
                                discovered.Row(address) {
                                    ArrowPreference(
                                        title = address,
                                        summary = stringResource(R.string.euicc_open_discovered_summary),
                                        enabled = address in discoveredSmdpAddresses,
                                        onClick = { onUseDiscoveredAddress(address) },
                                    )
                                }
                            }
                        }
                    }
                }
                item("discovered-profiles-gap") { discovered.Group { Spacer(Modifier.height(6.dp)) } }
            }
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.profile_advanced_section)) }
            item {
                GroupedCard {
                    DisclosurePreference(
                        title = stringResource(R.string.euicc_keys_policy),
                        expanded = advancedDetailsExpanded,
                        summary = if (advancedDetailsExpanded) {
                            stringResource(R.string.euicc_keys_policy_hide)
                        } else {
                            stringResource(
                                R.string.euicc_key_counts,
                                info.signingKeyIds.size,
                                info.verificationKeyIds.size,
                            )
                        },
                        onClick = { advancedDetailsExpanded = !advancedDetailsExpanded },
                    )
                    PreferenceExpansion(visible = advancedDetailsExpanded) {
                        Column {
                            ValuePreference(
                                title = stringResource(R.string.euicc_signing_keys, info.signingKeyIds.size),
                                value = formatKeyIds(info.signingKeyIds),
                            )
                            ValuePreference(
                                title = stringResource(
                                    R.string.euicc_verification_keys,
                                    info.verificationKeyIds.size,
                                ),
                                value = formatKeyIds(info.verificationKeyIds),
                            )
                            ValuePreference(
                                title = stringResource(R.string.euicc_forbidden_rules),
                                value = formatTechnicalValues(info.forbiddenProfilePolicyRules),
                            )
                        }
                    }
                }
            }
            item("euicc-maintenance", contentType = PageStart.Heading) {
                PreferenceExpansion(visible = !settings.hideEuiccMemoryReset, blur = true) {
                    SectionHeading(stringResource(R.string.euicc_maintenance))
                    GroupedCard {
                        ArrowPreference(
                            title = stringResource(R.string.euicc_reset_memory),
                            enabled = !settings.hideEuiccMemoryReset,
                            summary = stringResource(R.string.euicc_reset_memory_summary),
                            titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                            onClick = { resetStep = ResetEuiccStep.Warning },
                        )
                    }
                }
            }
        }
    }
    ProvisioningAddressDialog(
        show = showDefaultSmdpEditor,
        title = stringResource(R.string.euicc_default_smdp_dialog),
        summary = stringResource(R.string.euicc_default_smdp_dialog_summary),
        initialValue = info?.defaultSmdpAddress.orEmpty(),
        allowBlank = false,
        confirmText = stringResource(R.string.common_save),
        onDismiss = { showDefaultSmdpEditor = false },
        onConfirm = { address ->
            onSetDefaultSmdpAddress(address)
            showDefaultSmdpEditor = false
        },
    )
    ProvisioningAddressDialog(
        show = showSmdsEditor,
        title = stringResource(R.string.euicc_discover_profiles),
        summary = stringResource(R.string.euicc_discover_profiles_summary),
        initialValue = info?.rootSmdsAddress.orEmpty(),
        allowBlank = info?.rootSmdsAddress?.isNotBlank() == true,
        confirmText = stringResource(R.string.common_discover),
        onDismiss = { showSmdsEditor = false },
        onConfirm = { address ->
            onDiscoverProfiles(address.trim().takeIf(String::isNotBlank))
            showSmdsEditor = false
        },
    )
    TextInputDialog(
        show = showCardNameEditor && info != null,
        title = stringResource(R.string.euicc_card_name),
        summary = stringResource(R.string.euicc_card_name_dialog_summary),
        initialValue = cardName.orEmpty(),
        allowBlank = true,
        inputFilter = { it.takeUnicodeCodePoints(MaxEuiccNameCharacters) },
        onDismiss = { showCardNameEditor = false },
        onConfirm = { name ->
            onSetCardName(name.trim())
            showCardNameEditor = false
        },
    )
    fun dismissResetStep(step: ResetEuiccStep) {
        if (resetStep == step) resetStep = null
    }

    OverlayDialog(
        show = resetStep == ResetEuiccStep.Warning,
        title = stringResource(R.string.euicc_reset_first_title),
        summary = stringResource(R.string.euicc_reset_first_summary),
        onDismissRequest = { dismissResetStep(ResetEuiccStep.Warning) },
    ) {
        DialogActionRow(
            onCancel = { dismissResetStep(ResetEuiccStep.Warning) },
            confirmText = stringResource(R.string.common_continue),
            destructive = true,
            onConfirm = {
                if (resetStep == ResetEuiccStep.Warning) resetStep = ResetEuiccStep.Confirm
            },
        )
    }
    OverlayDialog(
        show = resetStep == ResetEuiccStep.Confirm,
        title = stringResource(R.string.euicc_reset_second_title),
        summary = stringResource(R.string.euicc_reset_second_summary),
        onDismissRequest = { dismissResetStep(ResetEuiccStep.Confirm) },
    ) {
        DialogActionRow(
            onCancel = { dismissResetStep(ResetEuiccStep.Confirm) },
            confirmText = stringResource(R.string.common_continue),
            destructive = true,
            onConfirm = {
                if (resetStep == ResetEuiccStep.Confirm) resetStep = ResetEuiccStep.Final
            },
        )
    }
    OverlayDialog(
        show = resetStep == ResetEuiccStep.Final,
        onDismissFinished = {
            if (resetStep == ResetEuiccStep.Confirmed) {
                resetStep = null
                onReset()
            }
        },
        title = stringResource(R.string.euicc_reset_final_title),
        summary = stringResource(R.string.euicc_reset_final_summary),
        onDismissRequest = { dismissResetStep(ResetEuiccStep.Final) },
    ) {
        DialogActionRow(
            onCancel = { dismissResetStep(ResetEuiccStep.Final) },
            confirmText = stringResource(R.string.common_reset),
            destructive = true,
            onConfirm = {
                if (resetStep == ResetEuiccStep.Final) resetStep = ResetEuiccStep.Confirmed
            },
        )
    }
}

@Composable
private fun ProvisioningAddressDialog(
    show: Boolean,
    title: String,
    summary: String,
    initialValue: String,
    allowBlank: Boolean,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val tooLong = stringResource(R.string.euicc_server_address_too_long)
    val resources = LocalResources.current
    TextInputDialog(
        show = show,
        title = title,
        summary = summary,
        label = stringResource(R.string.euicc_server_address_label),
        initialValue = initialValue,
        confirmText = confirmText,
        maxLength = MaxProvisioningAddressCharacters * 4,
        allowBlank = allowBlank,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        validate = { value ->
            tooLong.takeIf { value.length > MaxProvisioningAddressCharacters }
                ?: runCatching { normalizeRspServerAddress(value) }.exceptionOrNull()
                    ?.let { resources.getString(downloadRequestErrorResource(it)) }
        },
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
fun TagsAndRemindersScreen(settings: AppSettings, onBack: () -> Unit,
    onOpenTagManager: () -> Unit, onOpenReminderSettings: () -> Unit) {
    DetailLazyScaffold(title = stringResource(R.string.tags_reminders_title), onBack = onBack) { _ ->
        item {
            GroupedCard {
                ArrowPreference(title = stringResource(R.string.tags_manager),
                    summary = stringResource(R.string.tags_manager_summary), onClick = onOpenTagManager)
                ArrowPreference(title = stringResource(R.string.reminders_profile),
                    summary = stringResource(if (settings.scheduledReminders) R.string.common_enabled else R.string.common_disabled),
                    onClick = onOpenReminderSettings)
            }
        }
    }
}

@Composable
fun ReminderSettingsScreen(
    settings: AppSettings,
    notificationPermissionGranted: Boolean,
    onBack: () -> Unit,
    onOpenScheduledReminders: () -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: ((Boolean) -> Unit) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onTestNotification: () -> Unit,
) {
    val showSnackbar = LocalMiuixSnackbar.current
    val permissionRequiredMessage = stringResource(R.string.profile_reminder_permission_required)
    val manageNotificationPermission = {
        if (notificationPermissionGranted) {
            onOpenNotificationSettings()
        } else {
            onRequestNotificationPermission { granted ->
                if (!granted) {
                    showSnackbar(permissionRequiredMessage, SnackbarDuration.Long)
                }
            }
        }
    }

    DetailLazyScaffold(title = stringResource(R.string.reminders_profile), onBack = onBack) { _ ->
        item {
            GroupedCard {
                SwitchPreference(
                    checked = settings.scheduledReminders,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            onSetRemindersEnabled(false)
                        } else {
                            onRequestNotificationPermission { granted ->
                                if (granted) {
                                    onSetRemindersEnabled(true)
                                } else {
                                    showSnackbar(permissionRequiredMessage, SnackbarDuration.Long)
                                }
                            }
                        }
                    },
                    title = stringResource(R.string.reminders_profile),
                    summary = stringResource(R.string.reminders_profile_summary),
                )
            }
        }
        item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.reminders_notifications)) }
        item {
            GroupedCard {
                ArrowPreference(
                    title = stringResource(R.string.reminders_permission),
                    summary = stringResource(
                        if (notificationPermissionGranted) {
                            R.string.reminders_permissions_active
                        } else {
                            R.string.reminders_permissions_required
                        },
                    ),
                    onClick = manageNotificationPermission,
                )
                ArrowPreference(
                    title = stringResource(R.string.reminders_test),
                    summary = stringResource(R.string.reminders_test_summary),
                    onClick = {
                        onRequestNotificationPermission { granted ->
                            if (granted) {
                                onTestNotification()
                            } else {
                                showSnackbar(permissionRequiredMessage, SnackbarDuration.Long)
                            }
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.reminders_view_scheduled),
                    summary = stringResource(R.string.reminders_view_scheduled_summary),
                    onClick = onOpenScheduledReminders,
                )
            }
        }
    }
}

@Composable
fun TagManagerScreen(
    profiles: List<ProfileInfo>,
    onBack: () -> Unit,
    onSetTags: (String, Set<String>) -> Unit,
    initializing: Boolean = false,
) {
    var selected by remember { mutableStateOf<ProfileInfo?>(null) }
    var showTagEditor by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var tagSelectionRevision by remember { mutableIntStateOf(0) }
    fun selectTag(tag: String) {
        if (selectedTag != tag) {
            tagSelectionRevision++
            selectedTag = tag
        }
        searching = false
    }
    fun editProfile(profile: ProfileInfo) {
        selected = profile
        showTagEditor = true
        searching = false
    }
    val allTags = remember(profiles) {
        profiles
            .flatMap(ProfileInfo::tags)
            .groupBy(String::lowercase)
            .map { (_, tags) -> tags.first() to tags.size }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
    }
    val suggestedTags = remember(allTags) { allTags.mapTo(linkedSetOf()) { it.first } }
    val filter = selectedTag?.takeIf { it in suggestedTags }
    LaunchedEffect(filter) { if (filter == null) selectedTag = null }
    val visibleTags = remember(allTags, filter) { allTags.filter { filter == null || it.first == filter } }
    val activeTags = androidx.compose.runtime.key(profiles.isEmpty()) {
        rememberRevealList(visibleTags) { it.first.lowercase() }
    }
    val reorderTags = rememberRowReorder(visibleTags.map { it.first.lowercase() })
    val filteredProfiles = remember(profiles, filter) {
        if (filter == null) profiles else profiles.filter { profile -> profile.tags.any { it.equals(filter, ignoreCase = true) } }
    }
    val filteredProfileIccids = remember(filteredProfiles) { filteredProfiles.mapTo(hashSetOf(), ProfileInfo::iccid) }
    // Settle immediately on tag selection, then animate returning rows when the filter clears.
    val results = androidx.compose.runtime.key(tagSelectionRevision, profiles.isEmpty()) {
        rememberRevealList(filteredProfiles, ProfileInfo::iccid)
    }
    val listState = rememberLazyListState()

    DetailLazyScaffold(
        title = stringResource(R.string.profile_tags_title),
        onBack = onBack,
        modifier = Modifier.behindSearch(searching),
        actions = {
            if (profiles.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MutationVisibility(filter != null, resize = false) {
                        IconButton(onClick = { selectedTag = null }) {
                            Icon(rememberSymbolPainter(MiuixIcons.Symbol.Close1, defaultSize = 28.dp),
                                contentDescription = stringResource(R.string.common_clear))
                        }
                    }
                    Os4SearchButton(stringResource(R.string.tags_search)) { searching = true }
                }
            }
        },
        listState = listState,
        pageState = when {
            initializing && profiles.isEmpty() -> PageStateKind.LOADING
            profiles.isEmpty() -> PageStateKind.EMPTY
            else -> PageStateKind.CONTENT
        },
        pageStateContent = { kind ->
            if (kind == PageStateKind.LOADING) LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize())
            else EmptyState(
                title = stringResource(R.string.tags_no_profiles),
                icon = ProfilesStateIcon,
                modifier = Modifier.fillMaxSize(),
            )
        },
    ) { _ ->
        if (profiles.isNotEmpty()) {
            item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.tags_active)) }
            item("active-tags-empty") {
                PreferenceValueExpansion(Unit.takeIf { allTags.isEmpty() }) {
                    GroupedCard {
                        ValuePreference(stringResource(R.string.tags_none_yet), stringResource(R.string.tags_none_yet_summary))
                    }
                }
            }
            revealingPreferenceGroup(activeTags, listState, "tag", key = { it.first.lowercase() }, reorder = reorderTags) { (tag, count) ->
                TagCountRow(tag, count, enabled = filter == null || tag == filter, onSelect = ::selectTag)
            }
            item("tag-results-heading", contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.tags_profiles_section)) }
            revealingPreferenceGroup(results, listState, "tag-profile", key = ProfileInfo::iccid) { profile ->
                TagProfileRow(profile, enabled = profile.iccid in filteredProfileIccids, onEdit = ::editProfile)
            }
        }
    }
    Os4ListSearch(
        expanded = searching,
        label = stringResource(R.string.tags_search),
        onDismiss = { searching = false },
    ) { query ->
        val tags = allTags.filter { it.first.contains(query, ignoreCase = true) }
        val matches = profiles.filter { profile ->
            profile.nickname.contains(query, ignoreCase = true) ||
                profile.name.contains(query, ignoreCase = true) ||
                profile.providerName.contains(query, ignoreCase = true) ||
                profile.tags.any { it.contains(query, ignoreCase = true) }
        }
        if (tags.isNotEmpty()) {
            item { SectionHeading(stringResource(R.string.tags_active)) }
            lazyGroup(tags, key = { it.first }, contentType = "search-tag") { (tag, count) ->
                TagCountRow(tag, count, onSelect = ::selectTag)
            }
        }
        if (matches.isNotEmpty()) {
            item { SectionHeading(stringResource(R.string.tags_profiles_section)) }
            lazyGroup(matches, key = ProfileInfo::iccid, contentType = "search-profile") { profile ->
                TagProfileRow(profile, onEdit = ::editProfile)
            }
        } else if (tags.isEmpty()) {
            item {
                EmptyState(stringResource(R.string.tags_none_found), icon = MiuixIcons.Symbol.Search,
                    modifier = Modifier.fillParentMaxSize())
            }
        }
    }
    ProfileTagsSheet(
        show = showTagEditor,
        title = selected?.nickname?.ifBlank { selected?.name.orEmpty() }?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.profile_tags_title),
        initialTags = selected?.tags.orEmpty(),
        suggestedTags = suggestedTags,
        onCancel = { showTagEditor = false },
        onDismissFinished = { if (!showTagEditor) selected = null },
        onSave = { tags ->
            selected?.let { onSetTags(it.iccid, tags) }
            showTagEditor = false
        },
    )
}

@Composable
private fun TagCountRow(tag: String, count: Int, enabled: Boolean = true, onSelect: (String) -> Unit) {
    ArrowPreference(
        title = tag,
        summary = pluralStringResource(R.plurals.tags_profile_count, count, count),
        enabled = enabled,
        onClick = { onSelect(tag) },
    )
}

@Composable
private fun TagProfileRow(profile: ProfileInfo, enabled: Boolean = true, onEdit: (ProfileInfo) -> Unit) {
    ArrowPreference(
        title = profile.nickname.ifBlank { profile.name.ifBlank { stringResource(R.string.profile_default_name) } },
        summary = profile.tags.takeIf { it.isNotEmpty() }?.joinToString() ?: stringResource(R.string.profile_no_tags),
        enabled = enabled,
        onClick = { onEdit(profile) },
    )
}

@Composable
fun ScheduledRemindersScreen(
    profiles: List<ProfileInfo>,
    onBack: () -> Unit,
    onOpen: (ProfileInfo) -> Unit,
    initializing: Boolean = false,
) {
    val scheduled = profiles.filter { it.reminderAt != null }.sortedBy { it.reminderAt }
    val now = Instant.now()
    val upcoming = scheduled.filter { it.reminderAt?.isAfter(now) == true }
    val pastDue = scheduled.filterNot { it.reminderAt?.isAfter(now) == true }
    DetailLazyScaffold(
        title = stringResource(R.string.reminders_scheduled_title),
        onBack = onBack,
        packStaticContent = false,
        pageState = when {
            initializing && scheduled.isEmpty() -> PageStateKind.LOADING
            scheduled.isEmpty() -> PageStateKind.EMPTY
            else -> PageStateKind.CONTENT
        },
        pageStateContent = { kind ->
            if (kind == PageStateKind.LOADING) LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize())
            else EmptyState(
                title = stringResource(R.string.reminders_none),
                icon = MiuixIcons.Symbol.Alarm,
                modifier = Modifier.fillMaxSize(),
            )
        },
    ) { _ ->
        if (scheduled.isNotEmpty()) {
            if (upcoming.isNotEmpty()) {
                if (pastDue.isNotEmpty()) mutationItem("reminders-upcoming", contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.reminders_upcoming)) }
                lazyGroup(upcoming, key = { it.iccid }, contentType = "scheduled-reminder") { profile ->
                            ReminderManagerPreference(profile, onOpen)

                }
            }
            if (pastDue.isNotEmpty()) {
                if (upcoming.isNotEmpty()) mutationItem("reminders-overdue", contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.reminders_past_due)) }
                lazyGroup(pastDue, key = { it.iccid }, contentType = "scheduled-reminder") { profile ->
                            ReminderManagerPreference(profile, onOpen)

                }
            }
        }
    }
}

@Composable
private fun ReminderManagerPreference(
    profile: ProfileInfo,
    onOpen: (ProfileInfo) -> Unit,
) {
    ArrowPreference(
        title = profile.nickname.ifBlank {
            profile.name.ifBlank { stringResource(R.string.profile_default_name) }
        },
        summary = profile.reminderAt?.formatReminderDate(),
        onClick = { onOpen(profile) },
    )
}

@Composable
fun StatisticsScreen(
    profiles: List<ProfileInfo>,
    notifications: List<LpaNotification>,
    onBack: () -> Unit,
    initializing: Boolean = false,
) {
    val enabled = profiles.count { it.state == ProfileState.ENABLED }
    val tagged = profiles.count { it.tags.isNotEmpty() }
    val estimatedBytes = profiles.mapNotNull(ProfileInfo::estimatedBytes).sum()
    DetailLazyScaffold(
        title = stringResource(R.string.statistics_title),
        onBack = onBack,
        pageState = if (initializing) PageStateKind.LOADING else PageStateKind.CONTENT,
        pageStateContent = { LoadingState(stringResource(R.string.common_loading), Modifier.fillMaxSize()) },
    ) { _ ->
        item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.tags_profiles_section)) }
        item {
            GroupedCard {
                StatRow(stringResource(R.string.statistics_total_profiles), profiles.size.toString())
                StatRow(stringResource(R.string.statistics_enabled), enabled.toString())
                StatRow(stringResource(R.string.statistics_disabled), (profiles.size - enabled).toString())
                StatRow(stringResource(R.string.statistics_tagged), tagged.toString())
                StatRow(
                    stringResource(R.string.statistics_testing),
                    profiles.count { it.profileClass == ProfileClass.TESTING }.toString(),
                )
                StatRow(
                    stringResource(R.string.statistics_provisioning),
                    profiles.count { it.profileClass == ProfileClass.PROVISIONING }.toString(),
                )
            }
        }
        item(contentType = PageStart.Heading) { SectionHeading(stringResource(R.string.statistics_euicc_activity)) }
        item {
            GroupedCard {
                StatRow(stringResource(R.string.statistics_pending_notifications), notifications.size.toString())
                StatRow(
                    stringResource(R.string.statistics_estimated_data),
                    if (estimatedBytes > 0) {
                        formatBytes(estimatedBytes)
                    } else {
                        stringResource(R.string.statistics_not_available)
                    },
                )
                StatRow(
                    stringResource(R.string.statistics_unique_providers),
                    profiles.map(ProfileInfo::providerName).filter(String::isNotBlank).distinct().size.toString(),
                )
                StatRow(
                    stringResource(R.string.statistics_unique_tags),
                    profiles.flatMap(ProfileInfo::tags).map(String::lowercase).distinct().size.toString(),
                )
            }
        }
    }
}

@Composable
fun LogsScreen(
    logs: List<ActivityLogEntry>,
    onBack: () -> Unit,
    onExportSupportReport: (Uri, (Boolean) -> Unit) -> Unit,
) {
    val showSnackbar = LocalMiuixSnackbar.current
    var confirmExport by remember { mutableStateOf(false) }
    val logsExported = stringResource(R.string.logs_exported)
    val logsExportFailed = stringResource(R.string.logs_export_failed)
    val filePickerUnavailable = stringResource(R.string.common_file_picker_unavailable)
    val exportSupportReport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        onExportSupportReport(uri) { success ->
            showSnackbar(
                if (success) logsExported else logsExportFailed,
                SnackbarDuration.Short,
            )
        }
    }
    var issuesOnly by rememberSaveable { mutableStateOf(false) }
    val newest = remember(logs) { logs.asReversed() }
    val issues = remember(newest) { newest.filter { it.level == LogLevel.WARNING || it.level == LogLevel.ERROR } }
    val visibleLogs = if (issuesOnly) issues else newest
    val listState = rememberLazyListState()
    DetailLazyScaffold(
        title = stringResource(R.string.logs_title),
        onBack = onBack,
        listState = listState,
        actions = {
            IconButton(
                onClick = {
                    confirmExport = true
                },
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.UploadCloud, defaultSize = 28.dp),
                    contentDescription = stringResource(R.string.logs_export_report),
                )
            }
        },
    ) { _ ->

        if (issues.isNotEmpty() || issuesOnly) {
            mutationItem("issues") {
                GroupedCard {
                    SwitchPreference(
                        title = stringResource(R.string.logs_issues_only),
                        checked = issuesOnly,
                        onCheckedChange = { issuesOnly = it },
                    )
                }
            }
        }
        if (visibleLogs.isEmpty()) {
            inlinePageStateItem(key = "logs-empty", listState = listState) { stateModifier ->
                EmptyState(
                    title = stringResource(R.string.logs_empty),
                    icon = MiuixIcons.Symbol.Log1,
                    actionText = stringResource(R.string.common_clear).takeIf { issuesOnly },
                    onAction = { issuesOnly = false },
                    modifier = stateModifier,
                )
            }
        } else {
            items(visibleLogs, key = { it.id }, contentType = { "log" }) { entry ->
                Box(rowMutation()) { LogCard(entry) }
            }
        }
    }
    OverlayDialog(show = confirmExport, title = stringResource(R.string.logs_export_report),
        summary = stringResource(R.string.logs_support_included) + "\n" + stringResource(R.string.logs_support_excluded),
        onDismissRequest = { confirmExport = false }) {
        DialogActionRow(onCancel = { confirmExport = false }, confirmText = stringResource(R.string.common_save),
            onConfirm = {
                if (confirmExport) {
                    confirmExport = false
                    runCatching { exportSupportReport.launch("hyperlpa-support-report.txt") }
                        .onFailure { showSnackbar(filePickerUnavailable, SnackbarDuration.Long) }
                }
            })
    }

}

internal fun isProfileDetailsLoading(
    profile: ProfileInfo?,
    lpa: LpaRepositoryState,
): Boolean = when {
    profile != null -> false
    !lpa.initialized -> true
    lpa.operation is LpaOperation.DiscoveringReaders -> true
    lpa.operation is LpaOperation.Connecting -> true
    lpa.operation is LpaOperation.Refreshing -> true
    else -> false
}

internal fun profileDeleteFinalSummaryRes(profileState: ProfileState?): Int =
    if (profileState == ProfileState.ENABLED) {
        R.string.profile_delete_final_enabled_summary
    } else {
        R.string.profile_delete_final_disabled_summary
    }

@Composable
private fun ProfileHero(
    profile: ProfileInfo,
    settings: AppSettings,
    artwork: ProfileArtworkState,
    displayName: FormattedProfileDisplayName,
    onOpenIconOptions: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenReminder: () -> Unit,
) {
    val context = LocalContext.current
    val showSnackbar = LocalMiuixSnackbar.current
    val copyPhoneLabel = stringResource(R.string.profile_copy_phone)
    val phoneClipboardLabel = stringResource(R.string.profile_phone_clipboard_label)
    val phoneCopiedMessage = stringResource(R.string.profile_phone_copied)
    val phoneNumberInteractionSource = remember { MutableInteractionSource() }
    val profileIconInteractionSource = remember { MutableInteractionSource() }
    val profileTags = profile.tags
        .filter(String::isNotBlank)
        .sortedBy(String::lowercase)
    val reminderText = profile.reminderAt?.formatReminderDate()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ResolvedProfileArtwork(
            profile = profile,
            artwork = artwork,
            isEnabled = profile.state == ProfileState.ENABLED,
            modifier = Modifier.clickable(
                interactionSource = profileIconInteractionSource,
                indication = null,
                onClickLabel = stringResource(R.string.profile_custom_icon),
                onClick = onOpenIconOptions,
            ),
            size = 78.dp,
            cornerRadius = 20.dp,
        )
        Spacer(Modifier.height(16.dp))
        androidx.compose.runtime.key(settings.profileNameRedaction) {
        MutationContent(displayName, contentKey = { it.hasPhoneNumber to it.nameText.isNotEmpty() }) { shownName ->
        if (shownName.hasPhoneNumber) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (shownName.nameText.isNotEmpty()) {
                Text(
                    text = shownName.nameText,
                    style = MiuixTheme.textStyles.title1,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = shownName.phoneText,
                style = MiuixTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable(
                    interactionSource = phoneNumberInteractionSource,
                    indication = null,
                    onClickLabel = copyPhoneLabel,
                ) {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(
                            ClipData.newPlainText(phoneClipboardLabel, shownName.phoneText),
                        )
                    showSnackbar(phoneCopiedMessage, SnackbarDuration.Short)
                },
            )
            }
        } else {
            Text(
                text = shownName.fullText,
                style = MiuixTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = profile.providerName.ifBlank { stringResource(R.string.profile_unknown_operator) },
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = redactIdentifier(profile.iccid, settings.iccidRedaction),
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        ProfileHeroMetadataRow(profileTags, reminderText, onOpenTags, onOpenReminder)
    }
}

@Composable
internal fun ProfileHeroMetadataRow(
    tags: List<String>,
    reminderText: String?,
    onOpenTags: () -> Unit,
    onOpenReminder: () -> Unit,
) {
    // Animate the whole 24 dp resting slot to the measured touch targets once.
    // Between populated states keep the same row so unchanged chips stay mounted.
    MutationContent(tags to reminderText, contentKey = { (labels, date) -> labels.isEmpty() && date == null }) { (labels, date) ->
        if (labels.isEmpty() && date == null) {
            Spacer(Modifier.fillMaxWidth().height(24.dp))
            return@MutationContent
        }
        val visibleTagCount = if (date != null) 1 else 2
        val gap by animateDpAsState(if (labels.isNotEmpty() && date != null) 2.dp else 0.dp, label = "Reminder gap")
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InlineMetadata(labels.takeIf { it.isNotEmpty() }) { displayed ->
                ProfileHeroMetadataAction(
                    onClickLabel = stringResource(R.string.profile_tags),
                    enabled = tags.isNotEmpty(),
                    onClick = onOpenTags,
                ) {
                    ProfileTagChips(displayed, visibleTagCount, { stringResource(R.string.profile_tags_overflow, it) }) {
                        ProfileHeroTagChip(text = it)
                    }
                }
            }
            Spacer(Modifier.width(gap))
            InlineMetadata(date) { dateText ->
                ProfileHeroMetadataAction(
                    onClickLabel = stringResource(R.string.profile_reminder),
                    enabled = reminderText != null,
                    onClick = onOpenReminder,
                ) {
                    Row(
                        modifier = Modifier
                            .animateContentSize(ExpansionHeightSpring)
                            .background(
                                color = MiuixTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(percent = 50),
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Alarm),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(12.dp).matchLegacyExtendedIconSize(MiuixIcons.Symbol.Alarm),
                        )
                        Text(
                            text = dateText,
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 128.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeroMetadataAction(
    onClickLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                enabled = enabled,
                indication = null,
                onClickLabel = onClickLabel,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        content()
    }
}

@Composable
private fun ProfileHeroTagChip(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onSurfaceContainerVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 104.dp)
            .animateContentSize(ExpansionHeightSpring)
            .background(
                color = MiuixTheme.colorScheme.secondaryContainerVariant,
                shape = RoundedCornerShape(percent = 50),
            )
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
private fun SheetOption(title: String, summary: String? = null, destructive: Boolean = false, onClick: () -> Unit) {
    BasicComponent(
        title = title,
        summary = summary,
        titleColor = if (destructive) BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error)
            else BasicComponentDefaults.titleColor(),
        onClick = onClick,
    )
}

@Composable
internal fun ProfileTagsSheet(
    show: Boolean,
    title: String,
    initialTags: Set<String>,
    suggestedTags: Set<String>,
    onCancel: () -> Unit,
    onDismissFinished: (() -> Unit)? = null,
    onSave: (Set<String>) -> Unit,
) {
    // Keep the draft visible through the exit and start a fresh draft on each opening.
    var lastOpening by remember { mutableStateOf<Any?>(null) }
    val opening = remember(show) { if (show) Any() else null }
    if (opening != null) lastOpening = opening
    val draftKey = lastOpening ?: return
    var tags by remember(draftKey) { mutableStateOf(initialTags) }
    var showAddTag by remember(draftKey) { mutableStateOf(false) }
    var options by remember(draftKey) {
        mutableStateOf(
            initialTags.sortedBy(String::lowercase) + suggestedTags.sortedBy(String::lowercase)
                .filter { suggestion -> initialTags.none { it.equals(suggestion, ignoreCase = true) } }.take(6),
        )
    }
    val scroll = androidx.compose.runtime.key(draftKey) { rememberScrollState() }
    HyperSheetLayout(
        show = show,
        title = title,
        backdrop = LocalDialogBackdrop.current,
        onDismissRequest = onCancel,
        onDismissFinished = {
            lastOpening = null
            onDismissFinished?.invoke()
        },
        startAction = {
            PlainIconButton(onClick = onCancel) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(R.string.common_cancel),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
        endAction = {
            PlainIconButton(onClick = { if (show) onSave(tags) }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                    contentDescription = stringResource(R.string.common_save),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        },
    ) { padding ->
        Column(Modifier.verticalScroll(scroll).padding(padding)) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val rows = rememberRevealList(options) { it }
                rows.entries.forEach { tag ->
                    key(tag) {
                        rows.Row(tag) {
                            val checked = tags.any { it.equals(tag, ignoreCase = true) }
                            CheckboxPreference(
                                title = tag,
                                checked = checked,
                                checkboxLocation = CheckboxLocation.End,
                                enabled = checked || tags.size < MaxProfileTags,
                                onCheckedChange = { add ->
                                    tags = if (add) tags + tag else tags.filterNot { it.equals(tag, ignoreCase = true) }.toSet()
                                },
                            )
                        }
                    }
                }
                ArrowPreference(
                    title = stringResource(R.string.tags_add),
                    enabled = tags.size < MaxProfileTags,
                    onClick = { if (show) showAddTag = true },
                )
            }
            BottomSheetFooterSpacer()
        }
    }
    TextInputDialog(
        show = show && showAddTag,
        title = stringResource(R.string.tags_add),
        label = stringResource(R.string.tags_input_label),
        initialValue = "",
        confirmText = stringResource(R.string.common_add),
        onDismiss = { showAddTag = false },
        onConfirm = { input ->
            if (show && showAddTag) {
                tags = tags.withTagInput(input)
                options = options + tags.filter { tag -> options.none { it.equals(tag, ignoreCase = true) } }
                showAddTag = false
            }
        },
    )
}

@Composable
private fun BottomSheetFooterSpacer() {
    val systemBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() +
        WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
    Spacer(Modifier.height(systemBarPadding + 16.dp))
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = MiuixTheme.textStyles.body1, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun LogCard(entry: ActivityLogEntry) {
    GroupedCard {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val time = entry.timestamp.formatDateTime()
            val status = when (entry.level) {
                LogLevel.ERROR -> stringResource(R.string.log_level_error)
                LogLevel.WARNING -> stringResource(R.string.log_level_warning)
                else -> null
            }
            Text(if (status != null) "$status, $time" else time, style = MiuixTheme.textStyles.footnote1,
                color = if (status != null) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurfaceVariantSummary)
            if (entry.tag.isNotBlank() && entry.tag != "LPA") {
                Text(entry.tag, style = MiuixTheme.textStyles.body1, fontWeight = FontWeight.Medium)
            }
            Text(entry.message, style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        }
    }
}

private fun Set<String>.withTagInput(input: String): Set<String> =
    normalizeProfileTags(this + input.split(',', '\n'))

private data class BatchInputSummary(
    val lines: List<String>,
    val parsed: List<Result<DownloadRequest>>,
    val parsedRequests: List<DownloadRequest>,
    val validCount: Int,
    val duplicateCount: Int,
    val firstInvalidLine: Int,
    val firstDuplicate: Pair<Int, Int>?,
)

private val OperationDateTimeFormatterCache =
    ConcurrentHashMap<Pair<Locale, ZoneId>, DateTimeFormatter>()

private fun Instant.formatDateTime(): String {
    val key = Locale.getDefault() to ZoneId.systemDefault()
    val formatter = OperationDateTimeFormatterCache.getOrPut(key) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(key.first)
            .withZone(key.second)
    }
    return formatter.format(this)
}

private fun ProfileClass.labelResource(): Int = when (this) {
    ProfileClass.OPERATIONAL -> R.string.profile_class_operational
    ProfileClass.TESTING -> R.string.profile_class_testing
    ProfileClass.PROVISIONING -> R.string.profile_class_provisioning
    ProfileClass.UNKNOWN -> R.string.profile_class_unknown
}

@Composable
private fun formatTechnicalValues(values: Set<String>): String = if (values.isEmpty()) {
    stringResource(R.string.common_unavailable)
} else {
    values.map { value -> formatTechnicalValue(value) }.sorted().joinToString()
}

@Composable
private fun formatTechnicalValue(value: String): String = when (value) {
    "notificationInstall" -> stringResource(R.string.technical_notification_install)
    "notificationLocalEnable" -> stringResource(R.string.technical_notification_local_enable)
    "notificationLocalDisable" -> stringResource(R.string.technical_notification_local_disable)
    "notificationLocalDelete" -> stringResource(R.string.technical_notification_local_delete)
    "notificationRpmEnable" -> stringResource(R.string.technical_notification_remote_enable)
    "notificationRpmDisable" -> stringResource(R.string.technical_notification_remote_disable)
    "notificationRpmDelete" -> stringResource(R.string.technical_notification_remote_delete)
    "loadRpmPackageResult" -> stringResource(R.string.technical_remote_package_result)
    "pprUpdateControl" -> stringResource(R.string.technical_ppr_update_control)
    "ppr1" -> stringResource(R.string.technical_ppr1)
    "ppr2" -> stringResource(R.string.technical_ppr2)
    "ppr3" -> stringResource(R.string.technical_ppr3)
    "contactlessSupport" -> stringResource(R.string.technical_contactless)
    "usimSupport" -> stringResource(R.string.technical_usim)
    "isimSupport" -> stringResource(R.string.technical_isim)
    "csimSupport" -> stringResource(R.string.technical_csim)
    "akaMilenage" -> stringResource(R.string.technical_aka_milenage)
    "akaCave" -> stringResource(R.string.technical_aka_cave)
    "akaTuak128" -> stringResource(R.string.technical_aka_tuak_128)
    "akaTuak256" -> stringResource(R.string.technical_aka_tuak_256)
    "gbaAuthenUsim" -> stringResource(R.string.technical_gba_authentication_usim)
    "gbaAuthenISim" -> stringResource(R.string.technical_gba_authentication_isim)
    "mbmsAuthenUsim" -> stringResource(R.string.technical_mbms_authentication)
    "eapClient" -> stringResource(R.string.technical_eap_client)
    "javacard" -> stringResource(R.string.technical_java_card)
    "multos" -> stringResource(R.string.technical_multos)
    "multipleUsimSupport" -> stringResource(R.string.technical_multiple_usims)
    "multipleIsimSupport" -> stringResource(R.string.technical_multiple_isims)
    "multipleCsimSupport" -> stringResource(R.string.technical_multiple_csims)
    "berTlvFileSupport" -> stringResource(R.string.technical_ber_tlv_files)
    "dfLinkSupport" -> stringResource(R.string.technical_df_links)
    "catTp" -> stringResource(R.string.technical_cat_tp)
    "getIdentity" -> stringResource(R.string.technical_get_identity)
    "profile-a-x25519" -> stringResource(R.string.technical_profile_a_x25519)
    "profile-b-p256" -> stringResource(R.string.technical_profile_b_p256)
    "suciCalculatorApi" -> stringResource(R.string.technical_suci_calculator_api)
    "additionalProfile" -> stringResource(R.string.technical_additional_profiles)
    "crlSupport" -> stringResource(R.string.technical_certificate_revocation_lists)
    "rpmSupport" -> stringResource(R.string.technical_remote_profile_management)
    "testProfileSupport" -> stringResource(R.string.technical_test_profiles)
    "deviceInfoExtensibilitySupport" -> stringResource(
        R.string.technical_extensible_device_information,
    )
    "basicEuicc" -> stringResource(R.string.technical_basic)
    "mediumEuicc" -> stringResource(R.string.technical_medium)
    "contactlessEuicc" -> stringResource(R.string.technical_contactless)
    "other" -> stringResource(R.string.technical_other)
    else -> value
        .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
        .replaceFirstChar(Char::uppercase)
}

@Composable
private fun formatKeyIds(values: Set<String>): String = if (values.isEmpty()) {
    stringResource(R.string.common_unavailable)
} else {
    values.map(String::uppercase).sorted().joinToString("\n")
}

@Composable
private fun formatBytes(bytes: Int): String = formatBytes(bytes.toLong())

@Composable
private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return stringResource(R.string.size_bytes, bytes)
    val kib = bytes / 1024.0
    if (kib < 1024f) {
        return stringResource(R.string.size_kibibytes_decimal, (kib * 10).roundToInt() / 10.0)
    }
    val mib = kib / 1024.0
    return stringResource(R.string.size_mebibytes_decimal, (mib * 10).roundToInt() / 10.0)
}

private const val MaxBatchInputCharacters = 128 * 1024
private const val MaxActivationInputCharacters = 4_096
private const val MaxProvisioningAddressCharacters = 253
private const val MaxEuiccNameCharacters = 64
private const val MaxProfileTags = 16
private const val MaxQrEncodedImageBytes = 16 * 1024 * 1024
private const val MaxQrDecodedEdge = 2_048
private const val MaxQrSourceDimension = 100_000
