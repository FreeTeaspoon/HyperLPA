package app.hyperlpa.ui.screens

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.hyperlpa.R
import app.hyperlpa.remote.DeviceCrypto
import app.hyperlpa.remote.RemoteDevicesUiState
import app.hyperlpa.ui.components.DialogActionRow
import app.hyperlpa.ui.components.GroupedCard
import app.hyperlpa.ui.components.Os4Dialog
import app.hyperlpa.ui.components.TextInputDialog
import app.hyperlpa.ui.components.WithoutTextMotion
import app.hyperlpa.ui.theme.LocalDarkTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PairingActions(
    state: RemoteDevicesUiState,
    onCreate: ((Boolean) -> Unit) -> Unit,
    onCopy: (String) -> Unit,
    onClearError: () -> Unit,
    onScan: () -> Unit,
    onPair: (String, (Boolean) -> Unit) -> Unit,
) {
    val expires = state.invitationExpiresAt
    var expired by remember(expires) { mutableStateOf(expires <= System.currentTimeMillis()) }
    var showCode by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var entering by remember { mutableStateOf(false) }
    // Android's delay clock pauses in deep sleep, while the invitation expires in wall time.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (expires <= System.currentTimeMillis()) expired = true
    }
    val code = state.invitation?.takeUnless { expired }
    LaunchedEffect(code, expires) {
        if (code != null) {
            delay(expires - System.currentTimeMillis())
            expired = true
        }
        showCode = false
    }

    GroupedCard {
        ArrowPreference(
            title = stringResource(R.string.remote_add_device),
            enabled = state.connected,
            onClick = {
                onClearError()
                adding = true
            },
        )
        ArrowPreference(
            title = stringResource(if (code == null) R.string.remote_create_code else R.string.remote_show_code),
            enabled = code != null || state.connected,
            onClick = {
                if (code != null) showCode = true
                else onCreate { success -> showCode = success }
            },
        )
    }
    PairingCodeDialog(code.takeIf { showCode }, expires, onDismiss = { showCode = false }, onCopy = onCopy)

    Os4Dialog(
        show = adding,
        title = stringResource(R.string.remote_add_device),
        onDismissRequest = { adding = false },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PairingChoice(MiuixIcons.Symbol.Scan, stringResource(R.string.activation_scan_qr), Modifier.weight(1f)) {
                if (adding) {
                    adding = false
                    onScan()
                }
            }
            PairingChoice(MiuixIcons.Symbol.Keyboard, stringResource(R.string.remote_enter_code), Modifier.weight(1f)) {
                if (adding) {
                    adding = false
                    entering = true
                }
            }
        }
    }
    TextInputDialog(
        show = entering,
        confirmEnabled = !state.busy,
        error = state.error,
        title = stringResource(R.string.remote_enter_code),
        summary = stringResource(R.string.remote_enter_code_summary),
        label = stringResource(R.string.remote_code_label),
        initialValue = "",
        confirmText = stringResource(R.string.remote_pair),
        maxLength = 4096,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation(),
        onDismiss = { entering = false },
        onConfirm = { input -> onPair(input) { success -> if (success) entering = false } },
    )
}

@Composable
private fun PairingChoice(icon: VariableSymbol, label: String, modifier: Modifier, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    GlassCard(
        modifier = modifier.fillMaxHeight().semantics { role = Role.Button },
        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 20.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onClick()
        },
    ) {
        Icon(
            painter = rememberSymbolPainter(icon, defaultSize = 64.dp),
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(64.dp).align(Alignment.CenterHorizontally),
        )
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun PairingCodeDialog(code: String?, expires: Long, onDismiss: () -> Unit, onCopy: (String) -> Unit) {
    // Retain the image during the exit animation only. Never save a pairing secret in a Bundle.
    var retained by remember { mutableStateOf(code) }
    if (code != null) retained = code
    val displayed = retained ?: return
    Os4Dialog(
        show = code != null,
        title = stringResource(R.string.remote_code_label),
        onDismissRequest = onDismiss,
        onDismissFinished = { if (code == null) retained = null },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val image by produceState<ImageBitmap?>(null, displayed) {
                value = withContext(Dispatchers.Default) { pairingQrBitmap(displayed).asImageBitmap() }
            }
            Box(
                Modifier.weight(1f, fill = false).sizeIn(maxWidth = 252.dp, maxHeight = 252.dp).aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(image, Modifier.matchParentSize(), animationSpec = tween(160), label = "Pairing QR") { bitmap ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (bitmap == null) InfiniteProgressIndicator() else Image(
                            bitmap = bitmap,
                            contentDescription = stringResource(R.string.remote_pairing_qr),
                            filterQuality = FilterQuality.None,
                            // Let the light dialog show through. Dark surfaces need a light quiet zone.
                            modifier = Modifier.matchParentSize().then(
                                if (LocalDarkTheme.current) Modifier.background(Color(0xFFF5F5F5), RoundedCornerShape(20.dp))
                                else Modifier,
                            ),
                        )
                    }
                }
            }
            WithoutTextMotion {
                val remaining by produceState(secondsLeft(expires), expires) {
                    while (value > 0) {
                        delay(1_000)
                        value = secondsLeft(expires)
                    }
                }
                Text(
                    stringResource(R.string.remote_code_expiry, DateUtils.formatElapsedTime(remaining)),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            DialogActionRow(
                cancelText = stringResource(R.string.common_close),
                onCancel = onDismiss,
                confirmText = stringResource(R.string.remote_copy_code),
                onConfirm = {
                    if (code != null) {
                        onCopy(code)
                        onDismiss()
                    }
                },
            )
        }
    }
}

private fun secondsLeft(expires: Long) = (expires - System.currentTimeMillis() + 999).coerceAtLeast(0) / 1000

private fun pairingQrBitmap(code: String): Bitmap {
    // Keep ZXing’s four-module quiet zone and scale without interpolating the module edges.
    val qr = QRCodeWriter().encode(code, BarcodeFormat.QR_CODE, 0, 0)
    val pixels = IntArray(qr.width * qr.height) { i ->
        if (qr[i % qr.width, i / qr.width]) android.graphics.Color.BLACK else android.graphics.Color.TRANSPARENT
    }
    return Bitmap.createBitmap(pixels, qr.width, qr.height, Bitmap.Config.ARGB_8888)
}

@Composable
internal fun ScanPairingCodeScreen(active: Boolean, onBack: () -> Unit, onPair: (String) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var scanned by remember { mutableStateOf<String?>(null) }
    key(attempt) {
        ScanQrCodeScreen(
            active = active && scanned == null,
            onBack = onBack,
            onResult = { scanned = it.orEmpty().trim() },
        )
    }
    scanned?.let { code ->
        ScannedPairingDialog(
            code = code,
            onBack = onBack,
            onRetry = {
                attempt++
                scanned = null
            },
            onPair = onPair,
        )
    }
}

@Composable
internal fun ScannedPairingDialog(code: String, onBack: () -> Unit, onRetry: () -> Unit, onPair: (String) -> Unit) {
    var reviewing by remember { mutableStateOf(true) }
    var retry by remember { mutableStateOf(false) }
    val name = remember(code) { runCatching { DeviceCrypto.parseInvitation(code).name }.getOrNull() }
    Os4Dialog(
        show = reviewing,
        title = stringResource(R.string.remote_add_device),
        summary = if (name == null) stringResource(R.string.remote_pair_code_invalid)
            else stringResource(R.string.remote_confirm_pair, name),
        onDismissRequest = { reviewing = false },
        onDismissFinished = { if (retry) onRetry() else onBack() },
    ) {
        DialogActionRow(
            onCancel = { reviewing = false },
            confirmText = stringResource(if (name == null) R.string.common_retry else R.string.remote_pair),
            onConfirm = {
                if (reviewing) {
                    reviewing = false
                    if (name == null) retry = true else onPair(code)
                }
            },
        )
    }
}
