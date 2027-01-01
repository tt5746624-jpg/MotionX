package com.motionx.editor.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class AspectRatioPreset(
    val label: String,
    val width: Int,
    val height: Int
) {
    RATIO_16_9("16:9", 1280, 720),
    RATIO_9_16("9:16", 720, 1280),
    RATIO_1_1("1:1", 1080, 1080),
    RATIO_4_5("4:5", 1080, 1350)
}

@Serializable
enum class LayerType {
    VIDEO, IMAGE, TEXT, SHAPE, GROUP
}

@Serializable
enum class ShapeType(val label: String) {
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    TRIANGLE("Triangle"),
    STAR("Star")
}

@Serializable
enum class BlendMode(val label: String, val shaderId: Int) {
    NORMAL("Normal", 0),
    SCREEN("Screen", 1),
    MULTIPLY("Multiply", 2),
    OVERLAY("Overlay", 3),
    ADD("Add / Linear Dodge", 4)
}

@Serializable
enum class MaskMode(val label: String) {
    NONE("None"),
    CLIP_TO_BELOW("Mask / Clip"),
    INVERT_MASK("Invert Mask")
}

@Serializable
enum class EffectType(val label: String, val defaultParams: Map<String, Float>) {
    TILES_MIRROR(
        "Tiles / Mirror",
        mapOf("crop" to 1.0f, "mirror" to 1.0f, "offset" to 0.0f)
    ),
    MOTION_BLUR(
        "Motion Blur",
        mapOf("tune" to 1.0f)
    ),
    GAUSSIAN_BLUR(
        "Gaussian Blur",
        mapOf("strength" to 0.35f)
    ),
    OSCILLATE_SHAKE(
        "Oscillate / Shake",
        mapOf("frequency" to 3.5f, "magnitude" to 28.0f, "angle" to 45.0f)
    ),
    GLOW(
        "Glow / Bloom",
        mapOf("intensity" to 0.55f, "radius" to 0.4f)
    ),
    CHROMATIC_ABERRATION(
        "Chromatic Aberration",
        mapOf("shift" to 0.015f)
    ),
    VIGNETTE(
        "Vignette",
        mapOf("strength" to 0.45f)
    ),
    EXPOSURE_GAMMA(
        "Exposure / Gamma",
        mapOf("exposure" to 0.0f, "gamma" to 1.0f)
    )
}

@Serializable
data class CubicBezier(
    val x1: Float = 0.25f,
    val y1: Float = 0.1f,
    val x2: Float = 0.25f,
    val y2: Float = 1.0f
) {
    companion object {
        val LINEAR = CubicBezier(0.0f, 0.0f, 1.0f, 1.0f)
        val EASE_IN = CubicBezier(0.42f, 0.0f, 1.0f, 1.0f)
        val EASE_OUT = CubicBezier(0.0f, 0.0f, 0.58f, 1.0f)
        val EASE_IN_OUT = CubicBezier(0.42f, 0.0f, 0.58f, 1.0f)
        val OVERSHOOT = CubicBezier(0.34f, 1.56f, 0.64f, 1.0f)
        val SNAP = CubicBezier(0.16f, 1.0f, 0.3f, 1.0f)
    }
}

@Serializable
data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val value: Float,
    val easing: CubicBezier = CubicBezier.EASE_IN_OUT
)

@Serializable
data class AnimatedProperty(
    val baseValue: Float,
    val keyframes: List<Keyframe> = emptyList()
)

@Serializable
data class TransformTrack(
    val posX: AnimatedProperty = AnimatedProperty(0f),
    val posY: AnimatedProperty = AnimatedProperty(0f),
    val scaleX: AnimatedProperty = AnimatedProperty(1f),
    val scaleY: AnimatedProperty = AnimatedProperty(1f),
    val rotation: AnimatedProperty = AnimatedProperty(0f),
    val opacity: AnimatedProperty = AnimatedProperty(1f)
)

@Serializable
data class LayerEffect(
    val id: String = UUID.randomUUID().toString(),
    val type: EffectType,
    val enabled: Boolean = true,
    val params: Map<String, Float> = type.defaultParams
)

@Serializable
data class Layer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: LayerType,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    val zIndex: Int = 0,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val mediaUri: String? = null,
    val textContent: String = "MotionX",
    val textSizeSp: Float = 64f,
    val colorArgb: Long = 0xFF00E5A0,
    val shapeType: ShapeType = ShapeType.RECTANGLE,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val maskMode: MaskMode = MaskMode.NONE,
    val groupId: String? = null,
    val transform: TransformTrack = TransformTrack(),
    val effects: List<LayerEffect> = emptyList()
)

@Serializable
data class AudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val uri: String,
    val startMs: Long = 0L,
    val endMs: Long = 10000L,
    val volume: Float = 1.0f,
    val waveformPeaks: List<Float> = List(48) { idx ->
        0.25f + 0.65f * kotlin.math.abs(kotlin.math.sin(idx * 0.65f)).toFloat()
    }
)

@Serializable
data class BeatMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = "Beat"
)

@Serializable
data class MotionProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled Project",
    val width: Int = 720,
    val height: Int = 1280,
    val fps: Int = 30,
    val durationMs: Long = 8000L,
    val backgroundColorArgb: Long = 0xFF0D0F14,
    val layers: List<Layer> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val beatMarkers: List<BeatMarker> = emptyList(),
    val lastModifiedMs: Long = System.currentTimeMillis()
)

@Serializable
data class PresetPackage(
    val presetName: String = "MotionX Preset",
    val version: Int = 1,
    val transform: TransformTrack,
    val effects: List<LayerEffect>,
    val blendMode: BlendMode = BlendMode.NORMAL
)

enum class TransformPropertyType(
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float
) {
    POS_X("Position X", -1.5f, 1.5f, 0f),
    POS_Y("Position Y", -1.5f, 1.5f, 0f),
    SCALE_X("Scale X", 0.05f, 4.0f, 1f),
    SCALE_Y("Scale Y", 0.05f, 4.0f, 1f),
    ROTATION("Rotation", -360f, 360f, 0f),
    OPACITY("Opacity", 0f, 1f, 1f)
}
