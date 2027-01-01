package com.motionx.editor.engine

import com.motionx.editor.model.AnimatedProperty
import com.motionx.editor.model.CubicBezier
import com.motionx.editor.model.EffectType
import com.motionx.editor.model.Layer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class EvaluatedTransform(
    val posX: Float,
    val posY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val rotationDeg: Float,
    val opacity: Float,
    val velocityX: Float,
    val velocityY: Float
)

object AnimationEngine {

    /**
     * Evaluates a Cubic Bezier easing curve y(x) for normalized x in [0, 1].
     * Uses Newton-Raphson iteration to solve B_x(u) = x, then returns B_y(u).
     */
    fun evaluateBezier(x: Float, bezier: CubicBezier): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        if (bezier == CubicBezier.LINEAR) return x

        var u = x
        for (i in 0 until 8) {
            val bx = sampleBezierCurve(u, bezier.x1, bezier.x2) - x
            if (abs(bx) < 1e-5f) break
            val dbx = sampleBezierDerivative(u, bezier.x1, bezier.x2)
            if (abs(dbx) < 1e-6f) break
            u = (u - bx / dbx).coerceIn(0f, 1f)
        }
        return sampleBezierCurve(u, bezier.y1, bezier.y2)
    }

    private fun sampleBezierCurve(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }

    private fun sampleBezierDerivative(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * p1 + 6f * inv * u * (p2 - p1) + 3f * u * u * (1f - p2)
    }

    fun evaluateProperty(property: AnimatedProperty, layerTimeMs: Long): Float {
        val kfs = property.keyframes
        if (kfs.isEmpty()) return property.baseValue
        val sorted = kfs.sortedBy { it.timeMs }
        if (layerTimeMs <= sorted.first().timeMs) return sorted.first().value
        if (layerTimeMs >= sorted.last().timeMs) return sorted.last().value

        for (i in 0 until sorted.size - 1) {
            val k0 = sorted[i]
            val k1 = sorted[i + 1]
            if (layerTimeMs in k0.timeMs..k1.timeMs) {
                val span = (k1.timeMs - k0.timeMs).coerceAtLeast(1L)
                val rawT = (layerTimeMs - k0.timeMs).toFloat() / span.toFloat()
                val easedT = evaluateBezier(rawT, k0.easing)
                return k0.value + (k1.value - k0.value) * easedT
            }
        }
        return property.baseValue
    }

    fun evaluateLayerTransform(layer: Layer, projectTimeMs: Long): EvaluatedTransform {
        val localMs = (projectTimeMs - layer.startMs).coerceAtLeast(0L)
        val prevMs = (localMs - 16L).coerceAtLeast(0L)

        var posX = evaluateProperty(layer.transform.posX, localMs)
        var posY = evaluateProperty(layer.transform.posY, localMs)
        val prevPosX = evaluateProperty(layer.transform.posX, prevMs)
        val prevPosY = evaluateProperty(layer.transform.posY, prevMs)

        val scaleX = evaluateProperty(layer.transform.scaleX, localMs)
        val scaleY = evaluateProperty(layer.transform.scaleY, localMs)
        val rotation = evaluateProperty(layer.transform.rotation, localMs)
        val opacity = evaluateProperty(layer.transform.opacity, localMs).coerceIn(0f, 1f)

        // Apply Oscillate / Shake effect if enabled
        val shake = layer.effects.firstOrNull { it.type == EffectType.OSCILLATE_SHAKE && it.enabled }
        if (shake != null) {
            val freq = shake.params["frequency"] ?: 3.5f
            val mag = (shake.params["magnitude"] ?: 28.0f) / 500f
            val angleRad = (shake.params["angle"] ?: 45.0f) * PI / 180.0
            val sec = localMs / 1000.0
            val wave = sin(2.0 * PI * freq * sec).toFloat()
            posX += wave * mag * cos(angleRad).toFloat()
            posY += wave * mag * sin(angleRad).toFloat()
        }

        val vx = (posX - prevPosX) * 2.5f
        val vy = (posY - prevPosY) * 2.5f

        return EvaluatedTransform(
            posX = posX,
            posY = posY,
            scaleX = scaleX,
            scaleY = scaleY,
            rotationDeg = rotation,
            opacity = opacity,
            velocityX = vx,
            velocityY = vy
        )
    }
}
