// SPDX-License-Identifier: AGPL-3.0-only
// Nexio Schedule 2.0.3-1212, HaoZai000 and contributors.
// Extracted from HyperOSActivationScreen.kt on 2026-12-16 for HyperLPA's theme and blur preference.
package com.haooz.chedule.ui.activities.oobe

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme

private const val TITLE_MOTION_MILLIS = 280
/** 标题换字的缩放幅度 */
private const val TITLE_MOTION_SCALE = 0.05f
/** 标题换字的模糊峰值（dp） */
private val TITLE_MOTION_BLUR = 8.dp

/** 语言页标题 */
@Composable
internal fun LanguageTitleText(text: String, blurSupported: Boolean, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(text) }
    var outgoing by remember { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(text) {
        if (text == shown) return@LaunchedEffect
        // 连点换语言：接着当前进度走而不是从 0 重来，正在淡入的那条不会闪一下
        if (progress.value >= 1f) progress.snapTo(0f)
        outgoing = shown
        shown = text
        progress.animateTo(1f, tween(TITLE_MOTION_MILLIS, easing = FastOutSlowInEasing))
        outgoing = null
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        outgoing?.let { old ->
            LanguageTitleLayer(
                text = old,
                modifier = Modifier.graphicsLayer {
                    val p = progress.value
                    alpha = 1f - p
                    val s = 1f - TITLE_MOTION_SCALE * p
                    scaleX = s
                    scaleY = s
                    val blurPx = TITLE_MOTION_BLUR.toPx() * p
                    renderEffect = if (blurSupported && blurPx > 0.01f) {
                        BlurEffect(null, blurPx, blurPx, TileMode.Decal)
                    } else {
                        null
                    }
                },
            )
        }
        LanguageTitleLayer(
            text = shown,
            modifier = Modifier.graphicsLayer {
                val p = progress.value
                alpha = p
                val s = 1f - TITLE_MOTION_SCALE * (1f - p)
                scaleX = s
                scaleY = s
                val blurPx = TITLE_MOTION_BLUR.toPx() * (1f - p)
                renderEffect = if (blurSupported && blurPx > 0.01f) {
                    BlurEffect(null, blurPx, blurPx, TileMode.Decal)
                } else {
                    null
                }
            },
        )
    }
}

/** 标题的一层文字：铺满宽度、逐行居中，配合外层盒子的 Center 对齐即上下左右都居中。 */
@Composable
private fun LanguageTitleLayer(text: String, modifier: Modifier = Modifier) {
    NexioText(
        text = text,
        color = if (NexioTheme.isDark) Color.White else Color(0xE6000000),
        fontSize = 32.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.SansSerif,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}
