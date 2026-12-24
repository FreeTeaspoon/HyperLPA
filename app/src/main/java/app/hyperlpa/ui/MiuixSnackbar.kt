package app.hyperlpa.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import top.yukonga.miuix.kmp.basic.SnackbarDuration

val LocalMiuixSnackbar = staticCompositionLocalOf<(String, SnackbarDuration) -> Unit> {
    { _, _ -> }
}

// A destination with a floating action owns snackbar placement in its measured scaffold.
internal val LocalDetailSnackbarHost = compositionLocalOf<@Composable () -> Unit> { {} }
