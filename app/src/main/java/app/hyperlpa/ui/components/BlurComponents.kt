package app.hyperlpa.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.hyperlpa.ui.theme.LocalBlurEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun rememberAppBackdrop(): LayerBackdrop? {
    if (
        !LocalBlurEnabled.current ||
        !isRenderEffectSupported() ||
        !isRuntimeShaderSupported()
    ) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.settledColorScheme.surface)
}

@Composable
internal fun BackdropViewport(
    backdrop: LayerBackdrop?,
    loading: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        val viewport = Modifier.fillMaxSize()
        if (loading && backdrop != null) Box(Modifier.matchParentSize().layerBackdrop(backdrop))
        content(if (loading || backdrop == null) viewport else viewport.layerBackdrop(backdrop))
    }
}

@Composable
fun rememberContentBackdrop(): LayerBackdrop? {
    if (
        !LocalBlurEnabled.current ||
        !isRenderEffectSupported() ||
        !isRuntimeShaderSupported()
    ) return null
    return rememberLayerBackdrop()
}
