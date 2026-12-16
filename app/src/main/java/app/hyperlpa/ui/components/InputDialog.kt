package app.hyperlpa.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.hyperlpa.R
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassTextField
import app.hyperlpa.ui.components.Os4Dialog as OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DialogActionRow(
    onCancel: () -> Unit,
    cancelText: String? = null,
    confirmText: String,
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    onConfirm: () -> Unit,
) {
    val resolvedCancelText = cancelText ?: stringResource(R.string.common_cancel)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DialogActionButton(text = resolvedCancelText, onClick = onCancel, modifier = Modifier.weight(1f),
            role = top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Normal)
        DialogActionButton(text = confirmText, onClick = onConfirm, enabled = confirmEnabled,
            role = if (destructive) top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Destructive
                else top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary,
            modifier = Modifier.weight(1f))
    }
}

@Composable
fun TextInputDialog(
    show: Boolean,
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    label: String = title,
    confirmText: String = stringResource(R.string.common_save),
    maxLength: Int = 256,
    allowBlank: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    inputFilter: (String) -> String = { it },
    validate: (String) -> String? = { null },
    error: String? = null,
    onDismissFinished: () -> Unit = {},
    confirmEnabled: Boolean = true,
) {
    var mounted by remember { mutableStateOf(show) }
    if (show) mounted = true
    if (!mounted) return
    var retainedTitle by remember { mutableStateOf(title) }
    var retainedSummary by remember { mutableStateOf(summary) }
    if (show) { retainedTitle = title; retainedSummary = summary }
    OverlayDialog(
        show = show,
        modifier = modifier,
        title = retainedTitle,
        summary = retainedSummary,
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
    ) {
        var value by remember { mutableStateOf(TextFieldValue(initialValue, TextRange(initialValue.length))) }
        // A failure reported by the caller describes the submitted text, so editing hides it.
        var editedSinceError by remember(error) { mutableStateOf(false) }
        var submitted by remember { mutableStateOf(false) }
        var wasOpen by remember { mutableStateOf(show) }
        var wasConfirmEnabled by remember { mutableStateOf(confirmEnabled) }
        var lastError by remember { mutableStateOf(error) }
        if (show && (!wasOpen || (!wasConfirmEnabled && confirmEnabled) || (error != null && error != lastError))) {
            submitted = false
        }
        wasOpen = show
        wasConfirmEnabled = confirmEnabled
        lastError = error
        val focusRequester = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(show) {
            if (show) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
        val validationError = value.text.takeIf { it.isNotBlank() }?.let(validate)
        val shownError = validationError ?: error.takeUnless { editedSinceError }
        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
        val canConfirm = confirmEnabled && validationError == null && (allowBlank || value.text.isNotBlank())
        val submit: (Boolean) -> Unit = { performHaptic ->
            if (show && canConfirm && !submitted) {
                submitted = true
                if (performHaptic) {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                }
                onConfirm(value.text)
            }
        }
        GlassTextField(
            value = value,
            onValueChange = { input ->
                val filtered = inputFilter(input.text)
                if (filtered.length <= maxLength) {
                    if (filtered != value.text) {
                        editedSinceError = true
                        submitted = false
                    }
                    value = if (filtered == input.text) input else TextFieldValue(filtered, TextRange(filtered.length))
                }
            },
            label = label,
            useLabelAsPlaceholder = true,
            singleLine = true,
            keyboardOptions = keyboardOptions.copy(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit(true) }),
            visualTransformation = visualTransformation,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        MutationContent(shownError, contentKey = { it != null }) { message ->
            if (message != null) FieldError(message)
        }
        Spacer(Modifier.height(12.dp))
        DialogActionRow(
            onCancel = onDismiss,
            confirmText = confirmText,
            confirmEnabled = canConfirm,
            onConfirm = { submit(false) },
        )
    }
}

@Composable
fun FieldError(message: String, modifier: Modifier = Modifier) {
    WithoutTextMotion {
        Text(message, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.error,
            modifier = modifier.padding(top = 8.dp).semantics { error(message); liveRegion = LiveRegionMode.Polite })
    }
}
