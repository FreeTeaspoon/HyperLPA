package app.hyperlpa.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.hyperlpa.R
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.components.ErrorState
import app.hyperlpa.ui.components.HeaderViewport
import app.hyperlpa.ui.components.MutationContent
import app.hyperlpa.ui.components.Os4BackIcon
import app.hyperlpa.ui.components.Os4IconButton
import app.hyperlpa.ui.components.Os4TopAppBar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ScanQrCodeScreen(
    active: Boolean,
    onBack: () -> Unit,
    onResult: (String?) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val permission = Manifest.permission.CAMERA
    fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasCameraPermission()) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var permissionPending by rememberSaveable { mutableStateOf(false) }
    val requestPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = hasCameraPermission()
        permissionPending = false
    }
    val motion = LocalNavTransitionScope.current
    val interactive = active && !motion.isRunning
    LaunchedEffect(interactive) {
        if (interactive && !granted && !permissionRequested) {
            permissionRequested = true
            permissionPending = true
            requestPermission.launch(permission)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasCameraPermission() }

    var torchOn by remember { mutableStateOf<Boolean?>(null) }
    var cameraFailed by remember { mutableStateOf(false) }
    val entryOwner = LocalLifecycleOwner.current
    val hostOwner = activity as? LifecycleOwner ?: entryOwner
    val currentOnResult by rememberUpdatedState(onResult)
    val preview = if (granted && !cameraFailed) remember(context) { QrCameraPreview(context) } else null
    if (preview != null) {
        // Camera activation can make Android switch refresh rates halfway through a slide.
        // Keep the window's current display mode until the leaving preview is disposed.
        DisposableEffect(activity) {
            val window = activity?.window
            val mode = activity?.display?.mode
            if (window != null && mode != null && mode.refreshRate > 60f &&
                window.attributes.preferredDisplayModeId == 0
            ) {
                window.attributes = window.attributes.apply { preferredDisplayModeId = mode.modeId }
                onDispose {
                    if (window.attributes.preferredDisplayModeId == mode.modeId) {
                        window.attributes = window.attributes.apply { preferredDisplayModeId = 0 }
                    }
                }
            } else {
                onDispose {}
            }
        }
        DisposableEffect(preview, hostOwner, entryOwner) {
            preview.onTorchChanged = { torchOn = it }
            preview.onCameraError = { cameraFailed = true }
            preview.onResult = { value ->
                if (entryOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) currentOnResult(value)
            }
            val observer = LifecycleEventObserver { owner, _ ->
                preview.setHostStarted(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
            }
            hostOwner.lifecycle.addObserver(observer)
            onDispose {
                hostOwner.lifecycle.removeObserver(observer)
                preview.setHostStarted(false)
                torchOn = null
            }
        }
    }

    val showError = cameraFailed || (!granted && permissionRequested && !permissionPending)
    val openSettings = !granted && permissionRequested &&
        activity?.shouldShowRequestPermissionRationale(permission) == false
    val viewport = remember { HeaderViewport({ true }, { false }, { false }) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Os4TopAppBar(
                title = stringResource(R.string.activation_scan_qr),
                backdrop = null,
                scrollBehavior = MiuixScrollBehavior(),
                viewport = viewport,
                fixed = true,
                navigationIcon = {
                    Os4IconButton(onClick = onBack) {
                        Os4BackIcon(stringResource(R.string.common_back))
                    }
                },
                actions = {
                    Box(Modifier.size(GlassTopAppBarDefaults.ButtonSize), contentAlignment = Alignment.Center) {
                        torchOn?.let { enabled -> TorchAction(enabled) { preview?.toggleTorch() } }
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding).horizontalCutoutPadding(),
            contentAlignment = Alignment.Center,
        ) {
            MutationContent(showError) { errorVisible ->
            if (errorVisible) {
                ErrorState(
                    title = stringResource(if (cameraFailed) R.string.activation_scanner_camera_unavailable else R.string.activation_scanner_camera_permission),
                    message = stringResource(if (cameraFailed) R.string.activation_scanner_camera_error else R.string.activation_error_camera_permission),
                    modifier = Modifier.fillMaxSize(),
                    icon = MiuixIcons.Symbol.Scan,
                    actionText = stringResource(when {
                        cameraFailed -> R.string.common_retry
                        openSettings -> R.string.activation_scanner_open_settings
                        else -> R.string.activation_scanner_camera_permission
                    }),
                    onAction = {
                        if (active) when {
                            cameraFailed -> cameraFailed = false
                            openSettings -> context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            )
                            else -> {
                                permissionPending = true
                                requestPermission.launch(permission)
                            }
                        }
                    },
                )
            } else {
                val topInset = padding.calculateTopPadding()
                val bottomInset = padding.calculateBottomPadding()
                val verticalInset = maxOf(topInset, bottomInset)
                Box(
                    Modifier.padding(top = verticalInset - topInset, bottom = verticalInset - bottomInset)
                        .padding(24.dp)
                        .sizeIn(maxWidth = 280.dp, maxHeight = 280.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black),
                ) {
                    if (preview != null) {
                        AndroidView(
                            factory = { preview },
                            modifier = Modifier.matchParentSize(),
                            update = { it.update(active, interactive) },
                        )
                    }
                    ScanGuide()
                }
            }
            }
        }
    }
}

@Composable
private fun TorchAction(torchOn: Boolean, onClick: () -> Unit) {
    Os4IconButton(onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_scanner_torch),
            contentDescription = stringResource(if (torchOn) R.string.activation_scanner_torch_off else R.string.activation_scanner_torch_on),
            modifier = Modifier.size(28.dp),
            tint = androidx.compose.animation.animateColorAsState(
                if (torchOn) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                animationSpec = androidx.compose.animation.core.tween(150),
                label = "Torch tint",
            ).value,
        )
    }
}

@Composable
private fun ScanGuide() {
    Canvas(Modifier.fillMaxSize()) {
        val halfEdge = size.minDimension / 2 - minOf(16.dp.toPx(), size.minDimension / 4)
        val cornerLength = minOf(22.dp.toPx(), halfEdge)
        for (horizontal in listOf(-1f, 1f)) {
            for (vertical in listOf(-1f, 1f)) {
                val corner = center + Offset(horizontal * halfEdge, vertical * halfEdge)
                val horizontalEdge = corner - Offset(horizontal * cornerLength, 0f)
                val verticalEdge = corner - Offset(0f, vertical * cornerLength)
                drawLine(Color.Black.copy(alpha = 0.55f), corner, horizontalEdge, 5.dp.toPx(), StrokeCap.Round)
                drawLine(Color.Black.copy(alpha = 0.55f), corner, verticalEdge, 5.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, corner, horizontalEdge, 3.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, corner, verticalEdge, 3.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
