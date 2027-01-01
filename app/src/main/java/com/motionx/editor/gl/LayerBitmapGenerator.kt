package com.motionx.editor.gl

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.motionx.editor.model.Layer
import com.motionx.editor.model.LayerType
import com.motionx.editor.model.ShapeType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object LayerBitmapGenerator {

    private val imageCache = mutableMapOf<String, Bitmap>()
    private val videoFrameCache = mutableMapOf<String, Bitmap>()

    fun clearCaches() {
        imageCache.clear()
        videoFrameCache.clear()
    }

    fun generateBitmapForLayer(context: Context, layer: Layer, projectTimeMs: Long): Bitmap? {
        return when (layer.type) {
            LayerType.TEXT -> renderTextBitmap(layer)
            LayerType.SHAPE -> renderShapeBitmap(layer)
            LayerType.IMAGE -> loadImageBitmap(context, layer.mediaUri)
            LayerType.VIDEO -> loadVideoFrame(context, layer, projectTimeMs)
            LayerType.GROUP -> null
        }
    }

    private fun renderTextBitmap(layer: Layer): Bitmap {
        val width = 768
        val height = 384
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb.toInt()
            textSize = layer.textSizeSp * 2.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(12f, 0f, 4f, Color.argb(140, 0, 0, 0))
        }
        val fm = paint.fontMetrics
        val y = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(layer.textContent.ifBlank { "MotionX" }, width / 2f, y, paint)
        return bmp
    }

    private fun renderShapeBitmap(layer: Layer): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb.toInt()
            style = Paint.Style.FILL
        }
        val pad = 48f
        when (layer.shapeType) {
            ShapeType.RECTANGLE -> {
                canvas.drawRoundRect(pad, pad, size - pad, size - pad, 36f, 36f, paint)
            }
            ShapeType.CIRCLE -> {
                canvas.drawCircle(size / 2f, size / 2f, size / 2f - pad, paint)
            }
            ShapeType.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(size / 2f, pad)
                    lineTo(size - pad, size - pad)
                    lineTo(pad, size - pad)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            ShapeType.STAR -> {
                val path = Path()
                val cx = size / 2f
                val cy = size / 2f
                val outerR = size / 2f - pad
                val innerR = outerR * 0.44f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outerR else innerR
                    val angle = (-90.0 + i * 36.0) * PI / 180.0
                    val x = cx + (r * cos(angle)).toFloat()
                    val y = cy + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }
        }
        return bmp
    }

    private fun loadImageBitmap(context: Context, uriStr: String?): Bitmap? {
        if (uriStr.isNullOrBlank()) return null
        imageCache[uriStr]?.let { if (!it.isRecycled) return it }
        return try {
            val uri = Uri.parse(uriStr)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
                val decoded = BitmapFactory.decodeStream(stream, null, opts)
                if (decoded != null) {
                    val scaled = if (decoded.width > 1080 || decoded.height > 1080) {
                        val ratio = 1080f / maxOf(decoded.width, decoded.height)
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * ratio).toInt().coerceAtLeast(1),
                            (decoded.height * ratio).toInt().coerceAtLeast(1),
                            true
                        )
                    } else decoded
                    imageCache[uriStr] = scaled
                    scaled
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadVideoFrame(context: Context, layer: Layer, projectTimeMs: Long): Bitmap? {
        val uriStr = layer.mediaUri ?: return null
        // Quantize to ~150ms buckets for snappy timeline scrubbing
        val localMs = (projectTimeMs - layer.startMs).coerceAtLeast(0L)
        val bucket = (localMs / 150L) * 150L
        val key = "${uriStr}_$bucket"
        videoFrameCache[key]?.let { if (!it.isRecycled) return it }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriStr))
            val frame = retriever.getFrameAtTime(
                bucket * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC
            )
            if (frame != null) {
                if (videoFrameCache.size > 40) {
                    videoFrameCache.clear()
                }
                videoFrameCache[key] = frame
            }
            frame
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }
}
