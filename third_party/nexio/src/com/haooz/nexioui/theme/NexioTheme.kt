// HyperLPA Android source adaptation, 2026-12-16. See third_party/nexio/README.md.
package com.haooz.nexioui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/** 当前作用域的语义色板。 */
val LocalNexioColorScheme = staticCompositionLocalOf { NexioLightColorScheme }

/** 当前作用域的文字样式。 */
val LocalNexioTextStyles = staticCompositionLocalOf { NexioTextStyles() }

/** 当前作用域是否深色。 */
val LocalNexioDark = staticCompositionLocalOf { false }

/** 当前作用域是否启用动态取色。 */
val LocalNexioDynamicColor = staticCompositionLocalOf { false }

/** 主题读取入口，用法与 Compose 的 MaterialTheme 一致。 */
object NexioTheme {

    val colorScheme: NexioColorScheme
        @Composable @ReadOnlyComposable
        get() = LocalNexioColorScheme.current

    val textStyles: NexioTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalNexioTextStyles.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalNexioDark.current

    val isDynamicColor: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalNexioDynamicColor.current
}
