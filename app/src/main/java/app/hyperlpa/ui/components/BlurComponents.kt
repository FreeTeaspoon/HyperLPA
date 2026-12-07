package app.hyperlpa.ui.components

import androidx.compose.runtime.Composable
import app.hyperlpa.ui.theme.LocalBlurEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun rememberAppBackdrop(captureContent: Boolean? = null): LayerBackdrop? {
    if (
        !LocalBlurEnabled.current ||
        !isRenderEffectSupported() ||
        !isRuntimeShaderSupported()
    ) return null
    val surface = MiuixTheme.colorScheme.surface
    if (captureContent == null) return rememberLayerBackdrop(backgroundColor = surface)
    return rememberLayerBackdrop {
        drawRect(surface)
        if (captureContent) drawContent()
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
