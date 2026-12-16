// HyperLPA Android source adaptation, 2026-12-16. See third_party/nexio/README.md.
// SPDX-License-Identifier: AGPL-3.0-only
// Nexio Schedule, HaoZai000 and contributors.
/** HyperOS 4 实时背景的状态。 */
package com.haooz.chedule.ui.activities.oobe

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue

@Stable
internal class HyperOSBackdropState {
    /** AdmissionAnimator.mLightProgress（0 → 1，影响网格形变幅度）。 */
    var lightProgress by mutableFloatStateOf(0f)

    /** rippleMask：圆形揭示进度 / 不透明度。 */
    var rippleProgress by mutableFloatStateOf(0f)
    var rippleOpacity by mutableFloatStateOf(0f)

    /** rippleWave：白色光环扩散。 */
    var waveProgress by mutableFloatStateOf(0f)
    var waveOpacity by mutableFloatStateOf(0f)

    /** 光环中心 Y 比例：0.4425 → 0.5。 */
    var waveCenterY by mutableFloatStateOf(0.4425f)

    /** 字标（LogoOverlayView）：opacity / scale / Y（以 2608 高为参考的像素）/ 模糊半径。 */
    var logoOpacity by mutableFloatStateOf(0f)
    var logoScale by mutableFloatStateOf(0.848f)
    var logoYRef by mutableFloatStateOf(234f)
    var logoBlur by mutableFloatStateOf(0f)

    /** 进入语言页后光色收束到 #F7F7F7 的程度：0 正常流光，1 收束到位，返回时退回 0。 */
    var settingProgress by mutableFloatStateOf(0f)

    /** 玻璃按钮在根坐标系中的位置（像素），供按钮阴影/焦散使用。 */
    var buttonCenterX by mutableFloatStateOf(0f)
    var buttonCenterY by mutableFloatStateOf(0f)
    var buttonHalf by mutableFloatStateOf(0f)
    var buttonRadius by mutableFloatStateOf(0f)
    var buttonShadowAlpha by mutableFloatStateOf(0f)

    fun snapToSettled() {
        lightProgress = 1f
        rippleProgress = 1f
        rippleOpacity = 1f
        waveProgress = 1.2f
        waveOpacity = 0.8f
        waveCenterY = 0.5f
        logoOpacity = 1f
        logoScale = 1f
        logoYRef = 0f
        logoBlur = 0f
        settingProgress = 0f
    }
}
