package app.hyperlpa.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Alarm
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.Community
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Years
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/** Matches the RC02 Extended vectors' visible bounds within the existing icon slots. */
internal fun Modifier.matchLegacyExtendedIconSize(symbol: VariableSymbol): Modifier {
    val sizeScale = when (symbol) {
        MiuixIcons.Symbol.Copy -> 1.02f
        MiuixIcons.Symbol.Alarm,
        MiuixIcons.Symbol.Years,
        -> 1.04f
        MiuixIcons.Symbol.Download -> 1.045f
        MiuixIcons.Symbol.Backup,
        MiuixIcons.Symbol.GridView,
        -> 1.07f
        MiuixIcons.Symbol.BankCards,
        MiuixIcons.Symbol.Community,
        MiuixIcons.Symbol.File,
        MiuixIcons.Symbol.Info,
        MiuixIcons.Symbol.Notes,
        MiuixIcons.Symbol.Refresh,
        -> 1.09f
        MiuixIcons.Symbol.Layers,
        MiuixIcons.Symbol.Search,
        -> 1.11f
        MiuixIcons.Symbol.Link,
        MiuixIcons.Symbol.Tune,
        -> 1.13f
        else -> 1f
    }
    return scale(sizeScale)
}
