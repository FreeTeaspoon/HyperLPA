package app.hyperlpa.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.hyperlpa.BuildConfig
import app.hyperlpa.R
import app.hyperlpa.data.LpaRepositoryState
import app.hyperlpa.data.settings.AppSettings
import app.hyperlpa.domain.model.LpaOperation
import app.hyperlpa.domain.model.ReaderKind
import app.hyperlpa.ui.BluetoothReaderAvailability
import app.hyperlpa.ui.BluetoothReaderUiState
import app.hyperlpa.ui.HyperLpaUiState
import app.hyperlpa.ui.LocalMiuixSnackbar
import app.hyperlpa.ui.components.DetailLazyScaffold
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.LoadingState
import app.hyperlpa.ui.components.MutationContent
import app.hyperlpa.ui.components.MutationVisibility
import app.hyperlpa.ui.components.Os4IconButton
import app.hyperlpa.ui.components.PageStateKind
import app.hyperlpa.ui.components.PageStart
import app.hyperlpa.ui.components.PrimaryPageButton
import app.hyperlpa.ui.components.SectionHeading
import app.hyperlpa.ui.components.ValuePreference
import app.hyperlpa.ui.theme.LocalDarkTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

internal enum class CompatibilityVerdict {
    READY,
    NO_EUICC,
    NONE,
}

internal enum class CompatibilityCheckTone {
    READY,
    ATTENTION,
    UNAVAILABLE,
}

@Immutable
internal data class CompatibilityReaderEntry(
    val id: String,
    val name: String,
    val kind: ReaderKind,
    val available: Boolean,
    val hasEuicc: Boolean,
    val detail: String?,
)

@Immutable
internal data class CompatibilitySnapshot(
    val readers: List<CompatibilityReaderEntry>,
) {
    val availableCount: Int get() = readers.count { it.available }
    val euiccCount: Int get() = readers.count { it.available && it.hasEuicc }
    val verdict: CompatibilityVerdict
        get() = when {
            euiccCount > 0 -> CompatibilityVerdict.READY
            availableCount > 0 -> CompatibilityVerdict.NO_EUICC
            else -> CompatibilityVerdict.NONE
        }
}

@Immutable
internal data class CompatibilityHardwareEntry(
    val title: String,
    val summary: String,
    val tone: CompatibilityCheckTone,
    val statusDescription: String,
)

@Immutable
internal data class CompatibilityDeviceInfo(
    val model: String,
    val device: String,
    val androidVersion: String,
    val appVersion: String,
)

private data class VerdictVisuals(
    val container: Color,
    val badge: Color,
    val accentText: Color,
    @param:DrawableRes val iconRes: Int,
)

private val ReadyDotColor = Color(0xFF34C759)
private val AttentionDotColor = Color(0xFFFF9500)

internal fun buildCompatibilitySnapshot(lpa: LpaRepositoryState): CompatibilitySnapshot {
    val entries = lpa.readers
        .map { reader ->
            val hasEuicc = reader.available &&
                (reader.eid != null || (reader.id == lpa.selectedReaderId && lpa.euiccInfo != null))
            CompatibilityReaderEntry(
                id = reader.id,
                name = reader.name,
                kind = reader.kind,
                available = reader.available,
                hasEuicc = hasEuicc,
                detail = reader.detail,
            )
        }
        .sortedWith(
            compareByDescending<CompatibilityReaderEntry> { it.hasEuicc }
                .thenByDescending { it.available },
        )
    return CompatibilitySnapshot(readers = entries)
}

internal fun formatDeviceModel(brand: String, model: String): String {
    val cleanBrand = brand.trim()
    val cleanModel = model.trim()
    if (cleanBrand.isEmpty()) return cleanModel
    if (cleanModel.isEmpty()) return capitalizeLeadingAscii(cleanBrand)
    if (cleanModel.startsWith(cleanBrand, ignoreCase = true)) return cleanModel
    return "${capitalizeLeadingAscii(cleanBrand)} $cleanModel"
}

private fun capitalizeLeadingAscii(value: String): String {
    if (value.isEmpty() || value.any(Char::isUpperCase)) return value
    return value.replaceFirstChar { it.uppercaseChar() }
}

internal fun buildCompatibilityReport(
    verdictLabel: String,
    readerSummaries: List<String>,
    hardwareEntries: List<CompatibilityHardwareEntry>,
    device: CompatibilityDeviceInfo,
): String = buildString {
    appendLine("HyperLPA ${device.appVersion}")
    appendLine("Status: $verdictLabel")
    appendLine("Model: ${device.model}")
    appendLine("Device: ${device.device}")
    appendLine("Android: ${device.androidVersion}")
    if (readerSummaries.isEmpty()) {
        appendLine("Readers: None")
    } else {
        appendLine("Readers:")
        readerSummaries.forEach { summary -> appendLine("- $summary") }
    }
    if (hardwareEntries.isNotEmpty()) {
        appendLine("Hardware:")
        hardwareEntries.forEach { entry -> appendLine("- ${entry.title}: ${entry.summary}") }
    }
}.trimEnd()

@Composable
fun CompatibilityWizardScreen(
    state: HyperLpaUiState,
    firstRun: Boolean,
    onBack: () -> Unit,
    onRefreshReaders: suspend () -> Unit,
    onContinue: () -> Unit,
    bluetoothReaderState: BluetoothReaderUiState? = null,
    onOpenReaderSettings: (() -> Unit)? = null,
    onOpenRemoteDevices: (() -> Unit)? = null,
) {
    val lpa = state.lpa
    val latest = remember(lpa.readers, lpa.selectedReaderId, lpa.euiccInfo) {
        buildCompatibilitySnapshot(lpa)
    }
    val checking = !lpa.initialized || when (lpa.operation) {
        is LpaOperation.DiscoveringReaders,
        is LpaOperation.Connecting,
        is LpaOperation.Refreshing,
        -> true
        else -> false
    }
    // Readers and eUICC details arrive in steps; show the page only once a check has finished.
    var result by remember { mutableStateOf(latest.takeUnless { checking }) }
    LaunchedEffect(checking, latest) {
        if (!checking) result = latest
    }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val shown = result

    val context = LocalContext.current
    val showSnackbar = LocalMiuixSnackbar.current
    val androidVersion = stringResource(
        R.string.reader_diagnostics_android_version,
        Build.VERSION.RELEASE,
        Build.VERSION.SDK_INT,
    )
    val deviceInfo = remember(androidVersion) {
        CompatibilityDeviceInfo(
            model = formatDeviceModel(Build.BRAND, Build.MODEL),
            device = Build.DEVICE,
            androidVersion = androidVersion,
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        )
    }
    val hardwareEntries = rememberHardwareEntries(
        context = context,
        settings = state.settings,
        bluetoothReaderState = bluetoothReaderState,
    )
    val clipboardLabel = stringResource(R.string.reader_diagnostics_clipboard_label)
    val copiedMessage = stringResource(R.string.compatibility_report_copied)
    val verdictTitle = shown?.let { verdictTitleText(it.verdict) }
    val readerReportLines = shown?.readers?.map { reader ->
        val kindLabel = stringResource(reader.kind.labelResource())
        val statusLabel = readerStatusText(reader)
        "${reader.name} (${stringResource(R.string.compatibility_status_join, kindLabel, statusLabel)})"
    }.orEmpty()

    DetailLazyScaffold(
        title = stringResource(R.string.settings_compatibility_setup),
        onBack = onBack,
        showBackButton = !firstRun,
        isRefreshing = refreshing,
        refreshEnabled = shown != null && !checking,
        pageState = if (shown == null) PageStateKind.LOADING else PageStateKind.CONTENT,
        pageStateContent = { LoadingState(stringResource(R.string.compatibility_checking), Modifier.fillMaxSize()) },
        actions = {
            MutationVisibility(shown != null, resize = false) {
                Os4IconButton(
                    onClick = {
                        val title = verdictTitle ?: return@Os4IconButton
                        val report = buildCompatibilityReport(
                            verdictLabel = title,
                            readerSummaries = readerReportLines,
                            hardwareEntries = hardwareEntries,
                            device = deviceInfo,
                        )
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, report))
                        showSnackbar(copiedMessage, SnackbarDuration.Short)
                    },
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Copy, defaultSize = 28.dp),
                        contentDescription = stringResource(R.string.compatibility_copy_report),
                    )
                }
            }
        },
        onRefresh = {
            if (shown != null && !checking && !refreshing) {
                refreshing = true
                scope.launch {
                    try {
                        onRefreshReaders()
                    } finally {
                        refreshing = false
                    }
                }
            }
        },
    ) { _ ->
        shown?.let { snapshot ->
            item(key = "compatibility-verdict") {
                CompatibilityVerdictCard(snapshot = snapshot)
            }

            item(key = "compatibility-readers-heading", contentType = PageStart.Heading) {
                SectionHeading(stringResource(R.string.compatibility_section_readers))
            }
            item(key = "compatibility-readers-card") {
                GroupedCard {
                    MutationContent(snapshot.readers) { readers ->
                        Column(Modifier.fillMaxWidth()) {
                            if (readers.isEmpty()) {
                                ValuePreference(
                                    title = stringResource(R.string.reader_no_readers_found),
                                    value = stringResource(R.string.reader_no_readers_found_summary),
                                )
                            } else {
                                readers.forEach { reader ->
                                    val kindLabel = stringResource(reader.kind.labelResource())
                                    val statusLabel = readerStatusText(reader)
                                    val tone = when {
                                        reader.hasEuicc -> CompatibilityCheckTone.READY
                                        reader.available -> CompatibilityCheckTone.ATTENTION
                                        else -> CompatibilityCheckTone.UNAVAILABLE
                                    }
                                    CompatibilityStatusRow(
                                        title = reader.name,
                                        summary = stringResource(R.string.compatibility_status_join, kindLabel, statusLabel),
                                        tone = tone,
                                        statusDescription = statusLabel,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "compatibility-hardware-heading", contentType = PageStart.Heading) {
                SectionHeading(stringResource(R.string.compatibility_section_hardware))
            }
            item(key = "compatibility-hardware-card") {
                GroupedCard {
                    hardwareEntries.forEach { entry ->
                        CompatibilityStatusRow(
                            title = entry.title,
                            summary = entry.summary,
                            tone = entry.tone,
                            statusDescription = entry.statusDescription,
                        )
                    }
                }
            }

            item(key = "compatibility-device-heading", contentType = PageStart.Heading) {
                SectionHeading(stringResource(R.string.compatibility_section_device))
            }
            item(key = "compatibility-device-card") {
                GroupedCard {
                    ValuePreference(
                        title = stringResource(R.string.compatibility_device_model),
                        value = deviceInfo.model,
                    )
                    ValuePreference(
                        title = stringResource(R.string.compatibility_device_codename),
                        value = deviceInfo.device,
                    )
                    ValuePreference(
                        title = "Android",
                        value = deviceInfo.androidVersion,
                    )
                    ValuePreference(
                        title = stringResource(R.string.app_name),
                        value = deviceInfo.appVersion,
                    )
                }
            }

            if (!firstRun && (onOpenReaderSettings != null || onOpenRemoteDevices != null)) {
                item(key = "compatibility-setup-heading", contentType = PageStart.Heading) {
                    SectionHeading(stringResource(R.string.compatibility_section_setup))
                }
                item(key = "compatibility-setup-card") {
                    GroupedCard {
                        onOpenReaderSettings?.let { openReaders ->
                            ArrowPreference(
                                title = stringResource(R.string.settings_reader_types),
                                summary = stringResource(R.string.settings_reader_types_summary),
                                onClick = openReaders,
                            )
                        }
                        onOpenRemoteDevices?.let { openRemote ->
                            ArrowPreference(
                                title = stringResource(R.string.remote_title),
                                summary = stringResource(R.string.remote_settings_summary),
                                onClick = openRemote,
                            )
                        }
                    }
                }
            }

            if (firstRun) {
                item(key = "compatibility-continue") {
                    Spacer(Modifier.height(6.dp))
                    PrimaryPageButton(
                        text = stringResource(R.string.common_continue),
                        onClick = onContinue,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompatibilityVerdictCard(snapshot: CompatibilitySnapshot) {
    val dark = LocalDarkTheme.current
    val visuals = verdictVisuals(snapshot.verdict, dark)
    val containerColor by animateColorAsState(
        targetValue = visuals.container,
        animationSpec = tween(180),
        label = "Compatibility verdict container",
    )
    val badgeColor by animateColorAsState(
        targetValue = visuals.badge,
        animationSpec = tween(180),
        label = "Compatibility verdict badge",
    )
    val accentTextColor by animateColorAsState(
        targetValue = visuals.accentText,
        animationSpec = tween(180),
        label = "Compatibility verdict accent",
    )
    val title = verdictTitleText(snapshot.verdict)
    val countLine = when (snapshot.verdict) {
        CompatibilityVerdict.READY -> pluralStringResource(
            R.plurals.compatibility_count_ready,
            snapshot.euiccCount,
            snapshot.euiccCount,
        )
        CompatibilityVerdict.NO_EUICC -> pluralStringResource(
            R.plurals.compatibility_count_no_euicc,
            snapshot.availableCount,
            snapshot.availableCount,
        )
        CompatibilityVerdict.NONE -> stringResource(R.string.compatibility_count_none)
    }
    val guidance = stringResource(
        when (snapshot.verdict) {
            CompatibilityVerdict.READY -> R.string.compatibility_note
            CompatibilityVerdict.NO_EUICC -> R.string.compatibility_note_no_euicc
            CompatibilityVerdict.NONE -> R.string.compatibility_note_missing
        },
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 6.dp)
            .semantics(mergeDescendants = true) {},
        cornerRadius = 16.dp,
        colors = CardDefaults.defaultColors(color = containerColor),
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Tilt,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .squircleBackground(color = badgeColor, cornerRadius = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(visuals.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = Color.White,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = countLine,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = accentTextColor,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = guidance,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun CompatibilityStatusRow(
    title: String,
    summary: String,
    tone: CompatibilityCheckTone,
    statusDescription: String,
) {
    val dotColor by animateColorAsState(
        targetValue = when (tone) {
            CompatibilityCheckTone.READY -> ReadyDotColor
            CompatibilityCheckTone.ATTENTION -> AttentionDotColor
            CompatibilityCheckTone.UNAVAILABLE -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.35f)
        },
        animationSpec = tween(150),
        label = "Compatibility status dot",
    )
    BasicComponent(
        title = title,
        summary = summary,
        startAction = {
            Box(
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .semantics { contentDescription = statusDescription },
            )
        },
    )
}

@Composable
private fun verdictTitleText(verdict: CompatibilityVerdict): String = stringResource(
    when (verdict) {
        CompatibilityVerdict.READY -> R.string.compatibility_result_ready
        CompatibilityVerdict.NO_EUICC -> R.string.compatibility_result_no_euicc
        CompatibilityVerdict.NONE -> R.string.compatibility_result_none
    },
)

@Composable
private fun readerStatusText(reader: CompatibilityReaderEntry): String = when {
    reader.hasEuicc -> stringResource(R.string.compatibility_reader_euicc_ready)
    reader.available -> stringResource(R.string.compatibility_reader_no_euicc)
    else -> reader.detail?.takeIf(String::isNotBlank) ?: stringResource(R.string.common_unavailable)
}

private fun verdictVisuals(verdict: CompatibilityVerdict, dark: Boolean): VerdictVisuals = when (verdict) {
    CompatibilityVerdict.READY -> VerdictVisuals(
        container = if (dark) Color(0xFF152B1D) else Color(0xFFE6F6EB),
        badge = if (dark) Color(0xFF28B852) else Color(0xFF1FA847),
        accentText = if (dark) Color(0xFF5CE085) else Color(0xFF157A36),
        iconRes = R.drawable.ic_settings_compatibility,
    )
    CompatibilityVerdict.NO_EUICC -> VerdictVisuals(
        container = if (dark) Color(0xFF302614) else Color(0xFFFFF4DC),
        badge = if (dark) Color(0xFFF08C00) else Color(0xFFE07800),
        accentText = if (dark) Color(0xFFFFBA52) else Color(0xFF9A5B00),
        iconRes = R.drawable.ic_settings_readers,
    )
    CompatibilityVerdict.NONE -> VerdictVisuals(
        container = if (dark) Color(0xFF321A1A) else Color(0xFFFDECEC),
        badge = if (dark) Color(0xFFEC4D47) else Color(0xFFE53935),
        accentText = if (dark) Color(0xFFFF857D) else Color(0xFFB82924),
        iconRes = R.drawable.ic_compatibility_unavailable,
    )
}

@Composable
private fun rememberHardwareEntries(
    context: Context,
    settings: AppSettings,
    bluetoothReaderState: BluetoothReaderUiState?,
): List<CompatibilityHardwareEntry> {
    val packageManager = context.packageManager
    val omapiSupported = remember(packageManager) {
        packageManager.hasSystemFeature("android.hardware.se.omapi")
    }
    val usbHostSupported = remember(packageManager) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    }
    val bleHardwareSupported = remember(packageManager) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
    }
    val effectiveBleSupported = bluetoothReaderState?.supported ?: bleHardwareSupported
    val supportedLabel = stringResource(R.string.compatibility_status_supported)
    val supportedDisabledLabel = stringResource(R.string.compatibility_status_supported_disabled)
    val disabledLabel = stringResource(R.string.compatibility_status_disabled)
    val notSupportedLabel = stringResource(R.string.compatibility_status_not_supported)
    val notAdvertisedLabel = stringResource(R.string.reader_omapi_not_advertised)
    val permissionRequiredLabel = stringResource(R.string.compatibility_status_permission_required)
    val bluetoothOffLabel = stringResource(R.string.compatibility_status_bluetooth_off)
    val readyLabel = stringResource(R.string.compatibility_status_ready)

    val omapiEntry = when {
        omapiSupported && settings.enableOmapi -> CompatibilityHardwareEntry(
            title = stringResource(R.string.reader_omapi_title),
            summary = supportedLabel,
            tone = CompatibilityCheckTone.READY,
            statusDescription = supportedLabel,
        )
        omapiSupported -> CompatibilityHardwareEntry(
            title = stringResource(R.string.reader_omapi_title),
            summary = supportedDisabledLabel,
            tone = CompatibilityCheckTone.ATTENTION,
            statusDescription = disabledLabel,
        )
        else -> CompatibilityHardwareEntry(
            title = stringResource(R.string.reader_omapi_title),
            summary = notAdvertisedLabel,
            tone = CompatibilityCheckTone.UNAVAILABLE,
            statusDescription = notAdvertisedLabel,
        )
    }

    val usbEntry = when {
        usbHostSupported && settings.enableUsbCcid -> CompatibilityHardwareEntry(
            title = stringResource(R.string.compatibility_hardware_usb_host),
            summary = supportedLabel,
            tone = CompatibilityCheckTone.READY,
            statusDescription = supportedLabel,
        )
        usbHostSupported -> CompatibilityHardwareEntry(
            title = stringResource(R.string.compatibility_hardware_usb_host),
            summary = supportedDisabledLabel,
            tone = CompatibilityCheckTone.ATTENTION,
            statusDescription = disabledLabel,
        )
        else -> CompatibilityHardwareEntry(
            title = stringResource(R.string.compatibility_hardware_usb_host),
            summary = notSupportedLabel,
            tone = CompatibilityCheckTone.UNAVAILABLE,
            statusDescription = notSupportedLabel,
        )
    }

    val bleTitle = stringResource(R.string.compatibility_hardware_bluetooth_le)
    val bleEntry = when {
        !effectiveBleSupported -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = notSupportedLabel,
            tone = CompatibilityCheckTone.UNAVAILABLE,
            statusDescription = notSupportedLabel,
        )
        !settings.enableBle -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = supportedDisabledLabel,
            tone = CompatibilityCheckTone.ATTENTION,
            statusDescription = disabledLabel,
        )
        bluetoothReaderState?.availability == BluetoothReaderAvailability.PERMISSION_REQUIRED -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = permissionRequiredLabel,
            tone = CompatibilityCheckTone.ATTENTION,
            statusDescription = permissionRequiredLabel,
        )
        bluetoothReaderState?.availability == BluetoothReaderAvailability.BLUETOOTH_OFF -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = bluetoothOffLabel,
            tone = CompatibilityCheckTone.ATTENTION,
            statusDescription = bluetoothOffLabel,
        )
        bluetoothReaderState?.availability == BluetoothReaderAvailability.READY -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = readyLabel,
            tone = CompatibilityCheckTone.READY,
            statusDescription = readyLabel,
        )
        else -> CompatibilityHardwareEntry(
            title = bleTitle,
            summary = supportedLabel,
            tone = CompatibilityCheckTone.READY,
            statusDescription = supportedLabel,
        )
    }

    return buildList {
        add(omapiEntry)
        add(usbEntry)
        add(bleEntry)
        if (BuildConfig.HAS_PRIVILEGED_TELEPHONY) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE,
            ) == PackageManager.PERMISSION_GRANTED
            val protectedGranted = listOf(
                "android.permission.READ_PRIVILEGED_PHONE_STATE",
                "android.permission.MODIFY_PHONE_STATE",
            ).all { permission ->
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            }
            val telephonyTitle = stringResource(R.string.reader_telephony_title)
            add(
                when {
                    !settings.enableTelephony -> CompatibilityHardwareEntry(
                        title = telephonyTitle,
                        summary = disabledLabel,
                        tone = CompatibilityCheckTone.ATTENTION,
                        statusDescription = disabledLabel,
                    )
                    runtimeGranted && protectedGranted -> CompatibilityHardwareEntry(
                        title = telephonyTitle,
                        summary = readyLabel,
                        tone = CompatibilityCheckTone.READY,
                        statusDescription = readyLabel,
                    )
                    else -> CompatibilityHardwareEntry(
                        title = telephonyTitle,
                        summary = permissionRequiredLabel,
                        tone = CompatibilityCheckTone.ATTENTION,
                        statusDescription = permissionRequiredLabel,
                    )
                },
            )
        }
    }
}
