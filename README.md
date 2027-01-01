# MotionX (`com.motionx.editor`)

Alight Motion-inspired Android Motion Graphics & Keyframe Video Editor built with **Kotlin**, **Jetpack Compose**, **OpenGL ES 3.0 (GLSL)**, and **Hardware MediaCodec MP4 Export**.

## Features Included (Phase 1 + 2 + 3)
- **Project Studio**: 16:9, 9:16, 1:1, 4:5 presets, 30/60 FPS, persistent JSON project storage.
- **Multi-Layer Timeline**: Video, Image, Text, Shape (Rect/Circle/Triangle/Star), Group, Audio waveform track, Beat Markers, Split/Duplicate/Delete, Visibility & Lock toggles.
- **Keyframe Animation & Bezier Graph Editor**: Animated Position, Scale, Rotation, Opacity with interactive touch-draggable Cubic Bezier easing curves + one-tap presets.
- **OpenGL ES 3.0 Real-Time GLSL Effects**: Tiles/Mirror, Motion Blur, Gaussian Blur, Oscillate/Shake, Glow/Bloom, Chromatic Aberration, Vignette, Exposure/Gamma.
- **Blending, Masking & Presets**: Normal/Screen/Multiply/Overlay/Add blend modes, Clip/Invert Masking, and JSON Preset Import/Export.
- **Hardware MP4 Export**: Offscreen EGL14 + OpenGL ES 3.0 + MediaCodec (H.264) + MediaMuxer saving directly to `Movies/MotionX`.

## GitHub ပေါ်တင်ပြီး APK Build နည်း
1. GitHub မှာ Repository အသစ်တစ်ခု (ဥပမာ `MotionX`) ဖွင့်ပါ။
2. ဒီ zip ထဲက ဖိုင်အားလုံး (`.github/workflows/build.yml` အပါအဝင်) ကို Repo ထဲ push/upload လုပ်ပါ။
3. GitHub Repo ရဲ့ **Actions** tab ကို ဝင်ကြည့်ပါ — `Build MotionX APK` workflow အလိုအလျောက် run နေပါလိမ့်မယ်။
4. အစိမ်းရောင် ✔ ပြပြီး ပြီးသွားရင် အောက်ဆုံးက **Artifacts -> `MotionX-debug-apk`** ကို နှိပ်ပြီး APK ဒေါင်းလုပ်ဆွဲ install လုပ်နိုင်ပါပြီ။
