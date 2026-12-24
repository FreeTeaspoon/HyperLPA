# HyperLPA onboarding controls

This directory contains the Android sources used by onboarding and the floating workflow buttons. The versions match the dependencies declared in Nexio Schedule 2.0.3-1212. Keeping the sources here allows offline builds and makes the local clipping fix reviewable.

| Upstream | Revision | Included sources | License |
| --- | --- | --- | --- |
| [NexioUI 0.1.8](https://github.com/HaoZai000/NexioUI/tree/0bf1db95953f35cbb4ba8a876d4da10bd129115d) | 0bf1db95 | TextButton, IconButton, chevron, text styles, interaction and material code | Apache-2.0, see LICENSE-Apache-2.0 and NOTICE-NexioUI |
| [SoftGlass 0.1.7](https://github.com/HaoZai000/SoftGlass/tree/e15c2690192f1ce2cb735232076e4fad39c84ece) | e15c2690 | Live shader, backdrop, shapes and Android rendering support | Apache-2.0, see LICENSE-Apache-2.0 |
| [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule/tree/b7e109e) | 10ac804d / b7e109e | GlowMesh.kt, HyperOSBackdrop.kt, HyperOSGlowEngine.kt, LanguageTitleText from HyperOSActivationScreen.kt, language.json and hyperos_check.xml | AGPL-3.0, see LICENSE-AGPL-3.0 |

## Local changes

* The Android implementations are compiled directly, with Kotlin Multiplatform declaration markers removed. The theme keeps the composition locals and defaults used by the buttons. HyperLPA provides the light or dark color scheme.
* TextButton applies the upstream drag transform to the completed capsule. Its translation and scale are bounded so it stays inside the footer. This keeps the glass sample, text, highlight and shadow together during a pull. Onboarding samples its live full-screen LayerBackdrop. Workflow buttons reuse the Miuix page capture through WorkflowBackdrop. Both float above the content without a footer background. Disabled buttons suppress drag and press highlights. Workflow buttons reduce only the primary tint and shadow, preserving the full backdrop blur and opaque fallback so underlying text stays obscured. The label retains its color while navigation temporarily locks clicks. The action modifier exposes the clickable surface to accessibility and UI tests.
* The Android blur helper uses the current Compose nativePaint extension. The live shader includes the capsule check from SoftGlassPanel.kt. LanguageTitleText uses the current theme and motion blur setting.
* HyperOSGlowEngine uses Miuix's Android RuntimeShader wrapper, reuses its ShaderBrush and noise buffers, drives continuous frames with an Android Choreographer FrameCallback inside a DrawModifierNode, and accepts HyperLPA's generated wordmark and UDF textures.

When distributing a build that combines these sources, retain these notices and provide the applicable corresponding source. See section 13 of the GPLv3 and AGPLv3 for the terms governing the combined work.

## Language selection

The selection checkmark and the original language.json animation come from the same Nexio Schedule revision under AGPL-3.0. The language rows use NexioUI's SinkFeedback and SoftGlass's ContinuousRoundedRectangle. The app decodes an atlas of the animation's visible frames on a worker thread. The app tints those frames with the light or dark illustration color.

To regenerate the lossless atlas, run `python3 third_party/nexio/render_language.py` with Pillow 13.0.0 and rlottie-python 1.3.8. Ordinary builds use the checked-in WebP.
