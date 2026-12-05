package com.example.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.nio.FloatBuffer
import kotlin.math.ceil
import kotlin.math.roundToInt

class OnnxInferenceRunner {

    /**
     * Runs tiled Real-ESRGAN (or compatible NCHW [0, 1] -> [0, 1] super-resolution ONNX model)
     * with overlap feathering so large photos never exceed device RAM.
     */
    fun runRealEsrganTiled(
        env: OrtEnvironment,
        session: OrtSession,
        source: Bitmap,
        lowMemoryMode: Boolean,
        onProgress: (Float) -> Unit
    ): Bitmap {
        val inputName = session.inputNames.firstOrNull() ?: return source
        val tileSize = if (lowMemoryMode) 128 else 256
        val overlap = 16
        val step = (tileSize - overlap * 2).coerceAtLeast(64)

        val cols = ceil(source.width.toFloat() / step).toInt().coerceAtLeast(1)
        val rows = ceil(source.height.toFloat() / step).toInt().coerceAtLeast(1)
        val totalTiles = cols * rows

        // Probe scale factor on first small tile
        val probeW = minOf(tileSize, source.width)
        val probeH = minOf(tileSize, source.height)
        val probeCrop = Bitmap.createBitmap(source, 0, 0, probeW, probeH)
        val probeOut = inferRgbTile(env, session, inputName, probeCrop, normalizeNegOneToOne = false)
        val scaleX = (probeOut.width.toFloat() / probeW.toFloat()).roundToInt().coerceIn(1, 4)
        probeCrop.recycle()
        probeOut.recycle()

        val outWidth = source.width * scaleX
        val outHeight = source.height * scaleX
        val resultBitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBitmap)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        var done = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val x0 = (c * step - overlap).coerceAtLeast(0)
                val y0 = (r * step - overlap).coerceAtLeast(0)
                val w = minOf(tileSize, source.width - x0)
                val h = minOf(tileSize, source.height - y0)

                val tile = Bitmap.createBitmap(source, x0, y0, w, h)
                val upscaledTile = inferRgbTile(
                    env = env,
                    session = session,
                    inputName = inputName,
                    tile = tile,
                    normalizeNegOneToOne = false
                )
                tile.recycle()

                val cropLeft = if (c == 0) 0 else overlap * scaleX
                val cropTop = if (r == 0) 0 else overlap * scaleX
                val validRight = if (c == cols - 1) upscaledTile.width else upscaledTile.width - overlap * scaleX
                val validBottom = if (r == rows - 1) upscaledTile.height else upscaledTile.height - overlap * scaleX

                val dstLeft = (x0 * scaleX) + cropLeft
                val dstTop = (y0 * scaleX) + cropTop

                if (validRight > cropLeft && validBottom > cropTop) {
                    val srcRect = android.graphics.Rect(cropLeft, cropTop, validRight, validBottom)
                    val dstRect = android.graphics.Rect(
                        dstLeft,
                        dstTop,
                        dstLeft + (validRight - cropLeft),
                        dstTop + (validBottom - cropTop)
                    )
                    canvas.drawBitmap(upscaledTile, srcRect, dstRect, paint)
                }
                upscaledTile.recycle()
                done++
                onProgress(done.toFloat() / totalTiles.toFloat())
            }
        }
        return resultBitmap
    }

    /**
     * Runs GFPGAN v1.4 (512x512 NCHW [-1, 1] -> [-1, 1]) on each detected face bounding box
     * and smoothly feather-blends back onto the canvas to preserve natural facial identity.
     */
    fun runGfpganFaceRestore(
        env: OrtEnvironment,
        session: OrtSession,
        target: Bitmap,
        faceBoxes: List<RectF>,
        blendStrength: Float = 0.85f
    ): Bitmap {
        if (faceBoxes.isEmpty()) return target
        val inputName = session.inputNames.firstOrNull() ?: return target
        val mutable = target.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val faceSize = 512

        for (box in faceBoxes) {
            val padW = box.width() * 0.35f
            val padH = box.height() * 0.38f
            val left = (box.left - padW).toInt().coerceIn(0, mutable.width - 1)
            val top = (box.top - padH).toInt().coerceIn(0, mutable.height - 1)
            val right = (box.right + padW).toInt().coerceIn(left + 16, mutable.width)
            val bottom = (box.bottom + padH).toInt().coerceIn(top + 16, mutable.height)

            val cropW = right - left
            val cropH = bottom - top
            val crop = Bitmap.createBitmap(mutable, left, top, cropW, cropH)
            val aligned512 = Bitmap.createScaledBitmap(crop, faceSize, faceSize, true)
            crop.recycle()

            val restored512 = inferRgbTile(
                env = env,
                session = session,
                inputName = inputName,
                tile = aligned512,
                normalizeNegOneToOne = true
            )
            aligned512.recycle()

            val resizedBack = Bitmap.createScaledBitmap(restored512, cropW, cropH, true)
            restored512.recycle()

            val masked = applyEllipticalFeatherMask(resizedBack, blendStrength)
            resizedBack.recycle()

            canvas.drawBitmap(masked, left.toFloat(), top.toFloat(), null)
            masked.recycle()
        }
        return mutable
    }

    private fun inferRgbTile(
        env: OrtEnvironment,
        session: OrtSession,
        inputName: String,
        tile: Bitmap,
        normalizeNegOneToOne: Boolean
    ): Bitmap {
        val w = tile.width
        val h = tile.height
        val planeSize = w * h
        val pixels = IntArray(planeSize)
        tile.getPixels(pixels, 0, w, 0, 0, w, h)

        val inputData = FloatArray(3 * planeSize)
        for (i in 0 until planeSize) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF) / 255f
            val g = ((c shr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            if (normalizeNegOneToOne) {
                inputData[i] = r * 2f - 1f
                inputData[planeSize + i] = g * 2f - 1f
                inputData[planeSize * 2 + i] = b * 2f - 1f
            } else {
                inputData[i] = r
                inputData[planeSize + i] = g
                inputData[planeSize * 2 + i] = b
            }
        }

        val shape = longArrayOf(1L, 3L, h.toLong(), w.toLong())
        OnnxTensor.createTensor(env, FloatBuffer.wrap(inputData), shape).use { inputTensor ->
            session.run(mapOf(inputName to inputTensor)).use { outputs ->
                val outTensor = outputs[0] as OnnxTensor
                val outShape = outTensor.info.shape
                val outH = outShape.getOrElse(2) { h.toLong() }.toInt()
                val outW = outShape.getOrElse(3) { w.toLong() }.toInt()
                val outPlane = outW * outH
                val outBuf = outTensor.floatBuffer
                val outFloats = FloatArray(outBuf.remaining())
                outBuf.get(outFloats)

                val outPixels = IntArray(outPlane)
                for (i in 0 until outPlane) {
                    var r = outFloats[i]
                    var g = outFloats[outPlane + i]
                    var b = outFloats[outPlane * 2 + i]
                    if (normalizeNegOneToOne) {
                        r = (r + 1f) * 0.5f
                        g = (g + 1f) * 0.5f
                        b = (b + 1f) * 0.5f
                    }
                    val ri = (r.coerceIn(0f, 1f) * 255f).roundToInt()
                    val gi = (g.coerceIn(0f, 1f) * 255f).roundToInt()
                    val bi = (b.coerceIn(0f, 1f) * 255f).roundToInt()
                    outPixels[i] = Color.rgb(ri, gi, bi)
                }
                return Bitmap.createBitmap(outPixels, outW, outH, Bitmap.Config.ARGB_8888)
            }
        }
    }

    private fun applyEllipticalFeatherMask(src: Bitmap, opacity: Float): Bitmap {
        val result = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(src, 0f, 0f, null)

        val cx = src.width * 0.5f
        val cy = src.height * 0.5f
        val radius = maxOf(cx, cy)
        val alphaInt = (opacity.coerceIn(0.2f, 1f) * 255f).roundToInt()

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    Color.argb(alphaInt, 255, 255, 255),
                    Color.argb(alphaInt, 255, 255, 255),
                    Color.argb(0, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val scaleMatrix = Matrix().apply {
            setScale(1f, src.height.toFloat() / src.width.toFloat().coerceAtLeast(1f), cx, cy)
        }
        maskPaint.shader.setLocalMatrix(scaleMatrix)
        canvas.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), maskPaint)
        return result
    }
}
