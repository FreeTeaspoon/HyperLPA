package app.hyperlpa.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import app.hyperlpa.ui.adaptive.horizontalCutoutPadding
import app.hyperlpa.ui.theme.LocalBlurEnabled
import app.hyperlpa.ui.theme.LocalDarkTheme
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.LocalNexioColorScheme
import com.haooz.nexioui.theme.LocalNexioDark
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.softglass.SoftGlassTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.blur.LayerBackdrop

data class WorkflowAction(
    val text: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val busy: Boolean = false,
)

// Share the page's live capture with the top bar. The button sits outside that capture.
private class WorkflowBackdrop(private val page: LayerBackdrop) : GlassBackdrop {
    override val isCoordinatesDependent = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(page) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor = 1f) }
    }
}

@Composable
internal fun WorkflowActionBar(action: WorkflowAction, page: LayerBackdrop?) {
    val backdrop = if (page != null) {
        DisposableEffect(page) {
            page.registerConsumer()
            onDispose { page.unregisterConsumer() }
        }
        remember(page) { WorkflowBackdrop(page) }
    } else {
        rememberCanvasBackdrop { }
    }
    NexioButtonMaterials(blurEnabled = page != null) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().horizontalCutoutPadding().imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            FloatingActionCapsule(
                label = action.text,
                backdrop = backdrop,
                enabled = action.enabled,
                busy = action.busy,
                primaryTintStrength = if (action.enabled || action.busy) 1f else 0.45f,
                // Follow the IME insets directly, including a reversed keyboard gesture.
                bottom = lerp(16.dp, 38.dp, ((maxHeight - 680.dp) / 60.dp).coerceIn(0f, 1f)),
                onClick = action.onClick,
            )
        }
    }
}

@Composable
internal fun NexioButtonMaterials(
    blurEnabled: Boolean = LocalBlurEnabled.current,
    content: @Composable () -> Unit,
) {
    val dark = LocalDarkTheme.current
    val desiredLevel = if (blurEnabled) NexioMaterialLevel.Soft else NexioMaterialLevel.None
    if (NexioMaterial.level != desiredLevel) NexioMaterial.level = desiredLevel
    SoftGlassTheme(isDark = dark, hasWallpaper = false) {
        CompositionLocalProvider(
            LocalNexioDark provides dark,
            LocalNexioColorScheme provides if (dark) NexioDarkColorScheme else NexioLightColorScheme,
            content = content,
        )
    }
}

@Composable
internal fun FloatingActionCapsule(
    label: String,
    backdrop: GlassBackdrop,
    enabled: Boolean,
    busy: Boolean,
    bottom: Dp,
    modifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
    finish: Boolean = false,
    primaryTintStrength: Float = 1f,
    onClick: () -> Unit,
) {
    val loading by animateFloatAsState(if (busy) 1f else 0f, tween(150), label = "Action progress")
    var restingLabel by remember { mutableStateOf(label) }
    if (!busy) restingLabel = label
    WithoutTextMotion {
        Box(
            modifier = modifier
                .widthIn(max = 656.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = bottom)
                .then(if (busy) actionModifier.clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    disabled()
                } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(
                text = restingLabel,
                enabled = enabled && !busy,
                onClick = onClick,
                backdrop = backdrop,
                minHeight = 50.dp,
                primaryTintStrength = primaryTintStrength,
                fillColor = if (finish) Color.White else null,
                textColor = (if (finish) Color.Black else Color.White).copy(alpha = 1f - loading),
                actionModifier = if (busy) Modifier else actionModifier,
            )
            if (busy || loading > 0f) {
                Box(Modifier.graphicsLayer { alpha = loading }) {
                    InfiniteProgressIndicator(size = 20.dp, color = Color.White)
                }
            }
        }
    }
}
