package app.hyperlpa.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.hyperlpa.R
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.navigation.AppRoute
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.MobileNetwork
import top.yukonga.miuix.kmp.icon.symbol.MoreConnections
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object SettingsAccents {
    val Blue = Color(0xFF3482FF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Red = Color(0xFFFA382E)
    val Orange = Color(0xFFFF8A00)
    val Gray = Color(0xFF8C9DB0)
}

internal val SettingsIconBadgeSize = 28.dp
internal val SettingsIconGlyphSize = 21.dp
internal val SettingsIconEndPadding = 8.dp
internal val SettingsIconSlotWidth = SettingsIconBadgeSize + SettingsIconEndPadding

internal enum class SettingsGroup(
    @param:StringRes val titleRes: Int,
    val symbol: VariableSymbol,
    val accent: Color,
) {
    LANGUAGE(R.string.settings_language, MiuixIcons.Symbol.Translate, SettingsAccents.Blue),
    APPEARANCE(R.string.settings_appearance_theme, MiuixIcons.Symbol.Theme, SettingsAccents.Purple),
    PROFILE_DISPLAY(R.string.settings_profile_display, MiuixIcons.Symbol.GridView, SettingsAccents.Orange),
    READERS(R.string.settings_reader_types, MiuixIcons.Symbol.MobileNetwork, SettingsAccents.Green),
    REMOTE_DEVICES(R.string.remote_title, MiuixIcons.Symbol.MoreConnections, SettingsAccents.Blue),
    COMPATIBILITY(R.string.settings_compatibility_setup, MiuixIcons.Symbol.AuthenticityCheck, SettingsAccents.Orange),
    NOTIFICATIONS(R.string.settings_notification_processing, MiuixIcons.Symbol.Notifications, SettingsAccents.Red),
    ADVANCED(R.string.settings_advanced_lpa, MiuixIcons.Symbol.Tune, SettingsAccents.Gray),
    PRIVACY(R.string.settings_privacy_cloud, MiuixIcons.Symbol.PrivacySecurity, SettingsAccents.Purple),
    BACKUP(R.string.settings_backup_restore, MiuixIcons.Symbol.CloudFill, SettingsAccents.Blue),
    ABOUT(R.string.settings_about, MiuixIcons.Symbol.Info, SettingsAccents.Gray),
}

@Immutable
internal data class SettingsSearchEntry(
    val id: String,
    val group: SettingsGroup,
    val title: String,
    val summary: String? = null,
    val ancestors: List<String> = emptyList(),
    val route: AppRoute? = null,
) {
    val breadcrumb: String
        get() = if (ancestors.isEmpty()) {
            summary.orEmpty()
        } else {
            (ancestors + title).joinToString(" / ")
        }
}

@Immutable
internal data class SettingsSearchGroupResult(
    val group: SettingsGroup,
    val entries: List<SettingsSearchEntry>,
)

@Composable
internal fun SettingsEntryIcon(
    symbol: VariableSymbol,
    accent: Color,
    useMonet: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val background = if (useMonet) scheme.primary else accent
    val foreground = if (useMonet) scheme.onPrimary else Color.White
    Box(
        modifier = modifier
            .size(SettingsIconBadgeSize)
            .squircleBackground(color = background, cornerRadius = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol, weight = SymbolWeights.Medium, defaultSize = SettingsIconGlyphSize),
            contentDescription = null,
            modifier = Modifier.size(SettingsIconGlyphSize),
            tint = foreground,
        )
    }
}

@Composable
internal fun SettingsRowIcon(
    group: SettingsGroup,
    useMonet: Boolean,
) {
    SettingsEntryIcon(
        symbol = group.symbol,
        accent = group.accent,
        useMonet = useMonet,
        modifier = Modifier.padding(end = SettingsIconEndPadding),
    )
}

@Composable
internal fun rememberSettingsSearchIndex(): List<SettingsSearchEntry> {
    val configuration = LocalConfiguration.current
    val resources = LocalResources.current
    return remember(configuration, resources) {
        buildSettingsSearchIndex(resources::getString)
    }
}

internal fun buildSettingsSearchIndex(text: (Int) -> String): List<SettingsSearchEntry> = buildList {
    fun groupEntry(
        id: String,
        group: SettingsGroup,
        route: AppRoute?,
        summaryRes: Int? = null,
    ) {
        add(
            SettingsSearchEntry(
                id = id,
                group = group,
                title = text(group.titleRes),
                summary = summaryRes?.let(text),
                ancestors = emptyList(),
                route = route,
            ),
        )
    }

    fun itemEntry(
        id: String,
        group: SettingsGroup,
        title: String,
        route: AppRoute,
        summary: String? = null,
        section: String? = null,
    ) {
        add(
            SettingsSearchEntry(
                id = id,
                group = group,
                title = title,
                summary = summary,
                ancestors = listOfNotNull(text(group.titleRes), section),
                route = route,
            ),
        )
    }

    // Language (inline dropdown)
    groupEntry("language", SettingsGroup.LANGUAGE, route = null, summaryRes = R.string.settings_language_system)

    // Appearance & Theme
    val appearance = SettingsGroup.APPEARANCE
    val colorSection = text(R.string.appearance_color_theme)
    val effectsSection = text(R.string.appearance_interface_effects)
    val navSection = text(R.string.appearance_bottom_navigation)
    groupEntry("appearance", appearance, AppRoute.AppearanceSettings, R.string.settings_appearance_theme_summary)
    itemEntry("theme-mode", appearance, text(R.string.appearance_theme_mode), AppRoute.AppearanceSettings, section = colorSection)
    itemEntry("monet", appearance, text(R.string.appearance_monet_colors), AppRoute.AppearanceSettings, text(R.string.appearance_monet_colors_summary), colorSection)
    itemEntry("color-style", appearance, text(R.string.appearance_color_style), AppRoute.AppearanceSettings, section = colorSection)
    itemEntry("accent-color", appearance, text(R.string.appearance_accent_color), AppRoute.AppearanceSettings, section = colorSection)
    itemEntry("pure-black", appearance, text(R.string.appearance_pure_black), AppRoute.AppearanceSettings, text(R.string.appearance_pure_black_summary), colorSection)
    itemEntry("blur-effects", appearance, text(R.string.appearance_blur_effects), AppRoute.AppearanceSettings, text(R.string.appearance_blur_effects_summary), effectsSection)
    itemEntry("predictive-back", appearance, text(R.string.appearance_predictive_back), AppRoute.AppearanceSettings, text(R.string.appearance_predictive_back_summary), effectsSection)
    itemEntry("interface-scale", appearance, text(R.string.appearance_interface_scale), AppRoute.AppearanceSettings, text(R.string.appearance_interface_scale_summary), effectsSection)
    itemEntry("bottom-bar-options", appearance, text(R.string.appearance_bottom_bar_options), AppRoute.AppearanceSettings, section = navSection)

    // Profile display
    val display = SettingsGroup.PROFILE_DISPLAY
    val layoutSection = text(R.string.profile_display_layout_section)
    val pageSection = text(R.string.profile_display_page_section)
    val cardsSection = text(R.string.profile_display_home_cards)
    val homeReaderSection = text(R.string.profile_display_home_reader)
    groupEntry("profile-display", display, AppRoute.ProfileDisplaySettings, R.string.settings_profile_display_summary)
    itemEntry("profile-layout", display, text(R.string.profile_display_layout), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_layout_summary), layoutSection)
    itemEntry("profile-sort", display, text(R.string.profile_display_sort), AppRoute.ProfileDisplaySettings, section = pageSection)
    itemEntry("profile-ascending", display, text(R.string.profile_display_ascending), AppRoute.ProfileDisplaySettings, section = pageSection)
    itemEntry("profile-search", display, text(R.string.profile_display_search), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_search_summary), pageSection)
    itemEntry("profile-phone-format", display, text(R.string.profile_display_phone_format), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_phone_format_summary), pageSection)
    itemEntry("profile-name", display, text(R.string.profile_display_name), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_name_summary), cardsSection)
    itemEntry("profile-flag", display, text(R.string.profile_display_country_flag), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_country_flag_summary), cardsSection)
    itemEntry("profile-provider", display, text(R.string.profile_display_provider), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_provider_summary), cardsSection)
    itemEntry("profile-iccid", display, text(R.string.profile_display_iccid), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_iccid_summary), cardsSection)
    itemEntry("profile-icon", display, text(R.string.profile_display_icon), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_icon_summary), cardsSection)
    itemEntry("profile-tags", display, text(R.string.profile_display_tags), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_tags_summary), cardsSection)
    itemEntry("profile-reminders", display, text(R.string.profile_display_reminders), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_reminders_summary), cardsSection)
    itemEntry("profile-size", display, text(R.string.profile_display_size), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_size_summary), cardsSection)
    itemEntry("profile-switch", display, text(R.string.profile_display_switch), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_switch_summary), cardsSection)
    itemEntry("profile-reader-selector", display, text(R.string.profile_display_reader_selector), AppRoute.ProfileDisplaySettings, text(R.string.profile_display_reader_selector_summary), homeReaderSection)
    itemEntry("profile-eid", display, "EID", AppRoute.ProfileDisplaySettings, text(R.string.profile_display_eid_summary), homeReaderSection)

    // Reader types
    val readers = SettingsGroup.READERS
    val readerBehaviour = text(R.string.reader_settings_behaviour)
    val readerBackends = text(R.string.reader_backends_section)
    val readerDiagnostics = text(R.string.reader_diagnostics_section)
    groupEntry("readers", readers, AppRoute.ReaderSettings, R.string.settings_reader_types_summary)
    itemEntry("reader-auto-connect", readers, text(R.string.reader_connect_automatically), AppRoute.ReaderSettings, text(R.string.reader_connect_automatically_summary), readerBehaviour)
    itemEntry("reader-nbridge", readers, "NBridge", AppRoute.ReaderSettings, text(R.string.reader_nbridge_summary), readerBackends)
    itemEntry("reader-omapi", readers, text(R.string.reader_omapi_title), AppRoute.ReaderSettings, text(R.string.reader_omapi_summary), readerBackends)
    itemEntry("reader-usb", readers, "USB CCID", AppRoute.ReaderSettings, text(R.string.reader_usb_summary), readerBackends)
    itemEntry("reader-telephony", readers, text(R.string.reader_telephony_title), AppRoute.ReaderSettings, text(R.string.reader_telephony_summary), readerBackends)
    itemEntry("reader-ble", readers, text(R.string.reader_bluetooth_title), AppRoute.ReaderSettings, text(R.string.reader_bluetooth_summary), readerBackends)
    itemEntry("reader-remote", readers, text(R.string.reader_remote_title), AppRoute.RemoteReaders, text(R.string.reader_remote_summary), readerBackends)
    itemEntry("reader-remote-addresses", readers, text(R.string.reader_remote_addresses), AppRoute.RemoteReaders, section = text(R.string.reader_remote_title))
    itemEntry("reader-copy-diagnostics", readers, text(R.string.reader_copy_diagnostics), AppRoute.ReaderSettings, text(R.string.reader_copy_diagnostics_summary), readerDiagnostics)

    // Remote devices
    val remote = SettingsGroup.REMOTE_DEVICES
    groupEntry("remote-devices", remote, AppRoute.RemoteDevices, R.string.remote_settings_summary)
    itemEntry("remote-access", remote, text(R.string.remote_access), AppRoute.RemoteDevices, text(R.string.remote_access_summary))
    itemEntry("remote-relay", remote, text(R.string.remote_relay_address), AppRoute.RemoteDevices)
    itemEntry("remote-device-name", remote, text(R.string.remote_device_name), AppRoute.RemoteDevices)
    itemEntry("remote-phone-notifications", remote, text(R.string.phone_notifications_title), AppRoute.PhoneNotificationSettings)
    itemEntry("remote-peers", remote, text(R.string.remote_peers), AppRoute.RemoteDevices)

    // Compatibility setup
    groupEntry("compatibility", SettingsGroup.COMPATIBILITY, AppRoute.CompatibilityWizard, R.string.settings_compatibility_setup_summary)

    // Notification processing
    val notifications = SettingsGroup.NOTIFICATIONS
    val notifCheck = text(R.string.notification_settings_check_section)
    val notifProcessing = text(R.string.notification_settings_processing)
    groupEntry("notifications", notifications, AppRoute.NotificationSettings, R.string.settings_notification_processing_summary)
    itemEntry("notif-after-connect", notifications, text(R.string.notification_settings_after_connecting), AppRoute.NotificationSettings, section = notifCheck)
    itemEntry("notif-after-switch", notifications, text(R.string.notification_settings_after_switching), AppRoute.NotificationSettings, section = notifCheck)
    itemEntry("notif-after-delete", notifications, text(R.string.notification_settings_after_deleting), AppRoute.NotificationSettings, section = notifCheck)
    itemEntry("notif-before-download", notifications, text(R.string.notification_settings_before_downloading), AppRoute.NotificationSettings, section = notifCheck)
    itemEntry("notif-after-download", notifications, text(R.string.notification_settings_after_downloading), AppRoute.NotificationSettings, section = notifCheck)
    itemEntry("notif-auto-send", notifications, text(R.string.notification_settings_auto_send), AppRoute.NotificationSettings, text(R.string.notification_settings_auto_send_summary), notifProcessing)
    itemEntry("notif-auto-remove", notifications, text(R.string.notification_settings_auto_remove), AppRoute.NotificationSettings, text(R.string.notification_settings_auto_remove_summary), notifProcessing)

    // Advanced LPA settings
    val advanced = SettingsGroup.ADVANCED
    val protocolSection = text(R.string.advanced_lpa_protocol)
    val diagnosticsSection = text(R.string.advanced_diagnostics)
    groupEntry("advanced", advanced, AppRoute.AdvancedSettings, R.string.settings_advanced_lpa_summary)
    itemEntry("advanced-mss", advanced, text(R.string.advanced_mss), AppRoute.AdvancedSettings, section = protocolSection)
    itemEntry("advanced-imei", advanced, "IMEI", AppRoute.AdvancedSettings, text(R.string.advanced_imei_dialog_summary), protocolSection)
    itemEntry("advanced-isdr", advanced, text(R.string.advanced_isdr_identifiers), AppRoute.AidManager, section = protocolSection)
    itemEntry("advanced-dev-mode", advanced, text(R.string.advanced_developer_mode), AppRoute.AdvancedSettings, text(R.string.advanced_developer_mode_summary), diagnosticsSection)
    itemEntry("advanced-apdu-log", advanced, text(R.string.advanced_apdu_logging), AppRoute.AdvancedSettings, text(R.string.advanced_apdu_logging_summary), diagnosticsSection)
    itemEntry("advanced-hide-delete", advanced, text(R.string.advanced_hide_deletion), AppRoute.AdvancedSettings, text(R.string.advanced_hide_deletion_summary), diagnosticsSection)
    itemEntry("advanced-hide-reset", advanced, text(R.string.advanced_hide_memory_reset), AppRoute.AdvancedSettings, text(R.string.advanced_hide_memory_reset_summary), diagnosticsSection)

    // Privacy & Nekoko Cloud
    val privacy = SettingsGroup.PRIVACY
    val identifiersSection = text(R.string.privacy_sensitive_identifiers)
    val namesSection = text(R.string.privacy_profile_names)
    val cloudSection = text(R.string.privacy_nekoko_cloud)
    groupEntry("privacy", privacy, AppRoute.PrivacySettings, R.string.settings_privacy_cloud_summary)
    itemEntry("privacy-eid", privacy, text(R.string.privacy_eid_redaction), AppRoute.PrivacySettings, text(R.string.privacy_eid_redaction_summary), identifiersSection)
    itemEntry("privacy-iccid", privacy, text(R.string.privacy_iccid_redaction), AppRoute.PrivacySettings, text(R.string.privacy_iccid_redaction_summary), identifiersSection)
    itemEntry("privacy-names", privacy, text(R.string.privacy_profile_name_redaction), AppRoute.PrivacySettings, text(R.string.privacy_profile_name_redaction_summary), namesSection)
    itemEntry("privacy-icons", privacy, text(R.string.privacy_operator_icons), AppRoute.PrivacySettings, text(R.string.privacy_operator_icons_summary), cloudSection)
    itemEntry("privacy-size", privacy, text(R.string.privacy_profile_size), AppRoute.PrivacySettings, text(R.string.privacy_profile_size_summary), cloudSection)
    itemEntry("privacy-clear-cache", privacy, text(R.string.privacy_clear_cloud_caches_title), AppRoute.PrivacySettings, text(R.string.privacy_clear_cloud_caches_summary), cloudSection)

    // Backup & restore
    val backup = SettingsGroup.BACKUP
    groupEntry("backup", backup, AppRoute.BackupRestoreSettings, R.string.settings_backup_restore_summary)
    itemEntry("backup-create", backup, text(R.string.backup_create), AppRoute.BackupRestoreSettings, text(R.string.backup_create_summary))
    itemEntry("backup-restore", backup, text(R.string.backup_restore), AppRoute.BackupRestoreSettings, text(R.string.backup_restore_summary))
    itemEntry("backup-reset", backup, text(R.string.backup_reset_settings), AppRoute.BackupRestoreSettings, text(R.string.backup_reset_settings_summary))

    // About HyperLPA
    val about = SettingsGroup.ABOUT
    groupEntry("about", about, AppRoute.About, R.string.settings_about_summary)
    itemEntry("about-project", about, text(R.string.about_project), AppRoute.About)
    itemEntry("about-icons", about, text(R.string.about_operator_icons), AppRoute.About)
}

internal fun searchSettings(
    query: String,
    index: List<SettingsSearchEntry>,
): List<SettingsSearchGroupResult> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()
    val grouped = index
        .filter { entry ->
            entry.title.contains(trimmed, ignoreCase = true) ||
                entry.summary?.contains(trimmed, ignoreCase = true) == true ||
                entry.ancestors.any { it.contains(trimmed, ignoreCase = true) }
        }
        .sortedBy { entry ->
            when {
                entry.title.contains(trimmed, ignoreCase = true) -> 0
                entry.ancestors.any { it.contains(trimmed, ignoreCase = true) } -> 1
                else -> 2
            }
        }
        .groupBy { it.group }
    return SettingsGroup.entries.mapNotNull { group ->
        grouped[group]?.let { entries -> SettingsSearchGroupResult(group, entries) }
    }
}

internal fun highlightedSearchTitle(
    title: String,
    query: String,
    highlightColor: Color,
): AnnotatedString {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return AnnotatedString(title)
    return buildAnnotatedString {
        var start = 0
        while (start < title.length) {
            val match = title.indexOf(trimmed, startIndex = start, ignoreCase = true)
            if (match < 0) {
                append(title.substring(start))
                break
            }
            append(title.substring(start, match))
            withStyle(SpanStyle(color = highlightColor)) {
                append(title.substring(match, match + trimmed.length))
            }
            start = match + trimmed.length
        }
    }
}

@Composable
internal fun SettingsSearchResultRow(
    entry: SettingsSearchEntry,
    query: String,
    showIcon: Boolean,
    useMonet: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val highlighted = remember(entry.title, query, colors.primary) {
        highlightedSearchTitle(entry.title, query, colors.primary)
    }
    BasicComponent(
        startAction = {
            if (showIcon) {
                SettingsRowIcon(group = entry.group, useMonet = useMonet)
            } else {
                Spacer(Modifier.width(SettingsIconSlotWidth))
            }
        },
        onClick = onClick,
    ) {
        WithoutTextMotion {
            Text(
                text = highlighted,
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.breadcrumb.isNotBlank()) {
                Text(
                    text = entry.breadcrumb,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
