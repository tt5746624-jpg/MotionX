package com.motionx.editor.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.motionx.editor.engine.AnimationEngine
import com.motionx.editor.model.BlendMode
import com.motionx.editor.model.EffectType
import com.motionx.editor.model.Layer
import com.motionx.editor.model.LayerType
import com.motionx.editor.model.MaskMode
import com.motionx.editor.model.MotionProject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class MotionGLRenderer(
    private val context: Context
) : GLSurfaceView.Renderer {

    @Volatile
    var project: MotionProject = MotionProject()

    @Volatile
    var currentTimeMs: Long = 0L

    private var programId: Int = 0
    private var viewportW: Int = 720
    private var viewportH: Int = 1280

    private val quadVertices: FloatBuffer = ByteBuffer.allocateDirect(4 * 5 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            // X, Y, Z, U, V
            put(
                floatArrayOf(
                    -0.5f,  0.5f, 0f, 0f, 0f,
                    -0.5f, -0.5f, 0f, 0f, 1f,
                     0.5f,  0.5f, 0f, 1f, 0f,
                     0.5f, -0.5f, 0f, 1f, 1f
                )
            )
            position(0)
        }

    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        initGL()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        renderFrameAt(project, currentTimeMs, viewportW, viewportH)
    }

    fun initGL() {
        programId = ShaderPrograms.compileProgram()
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun renderFrameAt(proj: MotionProject, timeMs: Long, width: Int, height: Int) {
        if (programId == 0) initGL()
        GLES30.glViewport(0, 0, width, height)

        val bg = proj.backgroundColorArgb.toInt()
        GLES30.glClearColor(
            Color.red(bg) / 255f,
            Color.green(bg) / 255f,
            Color.blue(bg) / 255f,
            1f
        )
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_STENCIL_BUFFER_BIT)

        val aspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
        Matrix.orthoM(projMatrix, 0, -aspect, aspect, -1f, 1f, -1f, 1f)

        val activeLayers = proj.layers
            .filter { it.visible && it.type != LayerType.GROUP && timeMs in it.startMs..it.endMs }
            .sortedBy { it.zIndex }

        GLES30.glUseProgram(programId)

        for (layer in activeLayers) {
            val bitmap = LayerBitmapGenerator.generateBitmapForLayer(context, layer, timeMs) ?: continue
            drawLayer(layer, bitmap, timeMs, aspect)
        }
    }

    private fun drawLayer(layer: Layer, bitmap: Bitmap, timeMs: Long, canvasAspect: Float) {
        val eval = AnimationEngine.evaluateLayerTransform(layer, timeMs)

        // Apply hardware blend mode
        when (layer.blendMode) {
            BlendMode.NORMAL -> GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            BlendMode.SCREEN -> GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_COLOR)
            BlendMode.MULTIPLY -> GLES30.glBlendFunc(GLES30.GL_DST_COLOR, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            BlendMode.OVERLAY -> GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            BlendMode.ADD -> GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        }

        // Optional simple scissor masking for CLIP_TO_BELOW
        if (layer.maskMode == MaskMode.CLIP_TO_BELOW) {
            GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
            val marginX = (viewportW * 0.12f).toInt()
            val marginY = (viewportH * 0.12f).toInt()
            GLES30.glScissor(marginX, marginY, viewportW - marginX * 2, viewportH - marginY * 2)
        } else {
            GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
        }

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)

        val bmpAspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val baseScaleH = 1.2f
        val baseScaleW = baseScaleH * bmpAspect

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eval.posX * canvasAspect, -eval.posY, 0f)
        Matrix.rotateM(modelMatrix, 0, -eval.rotationDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, baseScaleW * eval.scaleX, baseScaleH * eval.scaleY, 1f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)

        // Uniforms
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(programId, "uMvpMatrix"), 1, false, mvpMatrix, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uOpacity"), eval.opacity)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(programId, "uBlendMode"), layer.blendMode.shaderId)

        // Effects
        val tiles = layer.effects.firstOrNull { it.type == EffectType.TILES_MIRROR && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uTilesCrop"), tiles?.params?.get("crop") ?: 1.0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uTilesMirror"), tiles?.params?.get("mirror") ?: 0.0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uTilesOffset"), tiles?.params?.get("offset") ?: 0.0f)

        val blur = layer.effects.firstOrNull { it.type == EffectType.GAUSSIAN_BLUR && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uBlurStrength"), blur?.params?.get("strength") ?: 0.0f)

        val mb = layer.effects.firstOrNull { it.type == EffectType.MOTION_BLUR && it.enabled }
        val mbTune = mb?.params?.get("tune") ?: 0.0f
        GLES30.glUniform2f(
            GLES30.glGetUniformLocation(programId, "uMotionBlurVec"),
            eval.velocityX * mbTune,
            eval.velocityY * mbTune
        )

        val glow = layer.effects.firstOrNull { it.type == EffectType.GLOW && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uGlowIntensity"), glow?.params?.get("intensity") ?: 0.0f)

        val chroma = layer.effects.firstOrNull { it.type == EffectType.CHROMATIC_ABERRATION && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uChromaticShift"), chroma?.params?.get("shift") ?: 0.0f)

        val vig = layer.effects.firstOrNull { it.type == EffectType.VIGNETTE && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uVignette"), vig?.params?.get("strength") ?: 0.0f)

        val exp = layer.effects.firstOrNull { it.type == EffectType.EXPOSURE_GAMMA && it.enabled }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uExposure"), exp?.params?.get("exposure") ?: 0.0f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(programId, "uGamma"), exp?.params?.get("gamma") ?: 1.0f)

        // Bind vertex attributes
        quadVertices.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 5 * 4, quadVertices)

        quadVertices.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 5 * 4, quadVertices)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDeleteTextures(1, texIds, 0)
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
    }
}
