package com.example.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.example.domain.model.CameraMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ComputationalEnhancer {

    /**
     * Multi-stage computational photography pass:
     * 1. Shadow-highlight adaptive HDR tone mapping & exposure recovery
     * 2. Edge-preserving noise removal (stronger in Night mode, gentle in Natural)
     * 3. Gray-world white balance & natural color optimization
     * 4. Micro-detail & hair texture sharpening (preserving facial identity & skin texture)
     * 5. Landmark-guided eye clarity & iris catchlight enhancement
     */
    fun enhancePhoto(
        source: Bitmap,
        quality: EnhancementQuality,
        cameraMode: CameraMode,
        faces: List<DetectedFaceRegion>,
        enhanceFaceDetails: Boolean,
        hdrEnabled: Boolean = true
    ): Bitmap {
        val w = source.width
        val h = source.height
        val total = w * h
        val pixels = IntArray(total)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val isPortrait = cameraMode == CameraMode.PORTRAIT

        // 1. Compute scene luminance & white balance statistics (strided for speed)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLum = 0.0
        var samples = 0
        val stride = max(1, total / 25_000)

        for (i in 0 until total step stride) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            sumR += r
            sumG += g
            sumB += b
            sumLum += 0.299 * r + 0.587 * g + 0.114 * b
            samples++
        }

        val avgR = (sumR / samples).coerceAtLeast(1.0)
        val avgG = (sumG / samples).coerceAtLeast(1.0)
        val avgB = (sumB / samples).coerceAtLeast(1.0)
        val avgGray = (avgR + avgG + avgB) / 3.0
        val avgLum = (sumLum / samples).toFloat()

        // Gentle white balance gains (capped to preserve golden-hour / skin tones naturally)
        val wbStrength = 0.22
        val gainR = (1.0 + wbStrength * ((avgGray / avgR) - 1.0)).coerceIn(0.88, 1.14).toFloat()
        val gainG = (1.0 + wbStrength * ((avgGray / avgG) - 1.0)).coerceIn(0.92, 1.08).toFloat()
        val gainB = (1.0 + wbStrength * ((avgGray / avgB) - 1.0)).coerceIn(0.88, 1.16).toFloat()

        // Exposure correction & low-light adaptive lift
        val targetMidLum = 118f
        val exposureGain = if (avgLum < 92f) {
            (targetMidLum / avgLum.coerceAtLeast(24f)).coerceIn(1.0f, 1.38f)
        } else if (avgLum > 185f) {
            0.94f
        } else {
            1.0f
        }

        // Compute low-pass luminance for local HDR tone mapping & unsharp detail
        val luma = FloatArray(total)
        for (i in 0 until total) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF) * gainR
            val g = ((c shr 8) and 0xFF) * gainG
            val b = (c and 0xFF) * gainB
            luma[i] = (0.299f * r + 0.587f * g + 0.114f * b).coerceIn(0f, 255f)
        }

        val blurredLuma = separableBoxBlurFloat(luma, w, h, radius = 3)

        // Denoise blend (edge-preserving soft bilateral approximation)
        val denoiseAmount = when {
            avgLum < 75f -> 0.34f
            quality == EnhancementQuality.ULTRA_HD -> 0.28f
            quality == EnhancementQuality.BALANCED -> 0.22f
            else -> 0.16f
        }

        val sharpenAmount = when {
            quality == EnhancementQuality.ULTRA_HD -> 0.52f
            quality == EnhancementQuality.BALANCED -> 0.40f
            isPortrait -> 0.34f
            else -> 0.28f
        }

        val hdrShadowLift = when {
            !hdrEnabled -> 0.08f
            quality == EnhancementQuality.ULTRA_HD -> 0.34f
            else -> 0.26f
        }
        val vibranceAmount = when (quality) {
            EnhancementQuality.NATURAL -> 0.08f
            EnhancementQuality.BALANCED -> 0.13f
            EnhancementQuality.ULTRA_HD -> 0.16f
        }

        val outPixels = IntArray(total)
        val denoisedLuma = edgePreservingSmooth(luma, w, h, sigmaRange = if (avgLum < 75f) 22f else 16f)

        for (i in 0 until total) {
            val c = pixels[i]
            var r = ((c shr 16) and 0xFF) * gainR
            var g = ((c shr 8) and 0xFF) * gainG
            var b = (c and 0xFF) * gainB

            val origL = luma[i].coerceAtLeast(1f)
            val smoothL = denoisedLuma[i]
            val localMean = blurredLuma[i]

            // Combine denoising with high-frequency detail recovery
            val cleanL = origL * (1f - denoiseAmount) + smoothL * denoiseAmount
            val detail = (cleanL - localMean)

            // Shadow lift & highlight roll-off (Reinhard-like adaptive curve)
            val normL = (cleanL * exposureGain) / 255f
            val liftedNorm = if (normL < 0.45f) {
                val shadowBoost = (1f - normL / 0.45f).pow(1.4f) * hdrShadowLift * 0.35f
                normL + shadowBoost
            } else {
                // Soft highlight preservation
                normL / (1f + (normL - 0.45f) * 0.12f)
            }

            // Add crisp local micro-detail (attenuated gently in deep shadows to avoid noise boost)
            val detailScale = if (normL < 0.15f) 0.55f else 1.0f
            val targetL = (liftedNorm * 255f + detail * sharpenAmount * detailScale).coerceIn(0f, 255f)

            val ratio = targetL / origL
            r *= ratio
            g *= ratio
            b *= ratio

            // Natural vibrance (protects skin/warm tones from oversaturation)
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 1f) (maxC - minC) / maxC else 0f
            val vibScale = 1f + vibranceAmount * (1f - sat)
            val lNow = 0.299f * r + 0.587f * g + 0.114f * b
            r = lNow + (r - lNow) * vibScale
            g = lNow + (g - lNow) * vibScale
            b = lNow + (b - lNow) * vibScale

            outPixels[i] = Color.rgb(
                r.roundToInt().coerceIn(0, 255),
                g.roundToInt().coerceIn(0, 255),
                b.roundToInt().coerceIn(0, 255)
            )
        }

        // 5. Eye & facial micro-detail boost in detected eye ROIs (identity-safe, zero smoothing!)
        if (enhanceFaceDetails && faces.isNotEmpty()) {
            enhanceEyesAndFacialMicroDetail(outPixels, w, h, faces)
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * Renders DSLR-style Portrait Mode depth-of-field bokeh, anti-halo hair boundaries,
     * directional Portrait Lighting, and optional Studio/Custom Background replacement.
     */
    fun renderPortraitEffects(
        enhancedForeground: Bitmap,
        mask: FloatArray?,
        maskWidth: Int,
        maskHeight: Int,
        faces: List<DetectedFaceRegion>,
        params: PortraitParameters,
        customBackground: Bitmap?
    ): Bitmap {
        val w = enhancedForeground.width
        val h = enhancedForeground.height

        // If user chose Original Background and Natural Lighting with zero blur, return directly
        if (params.backgroundStyle == PortraitBackgroundStyle.ORIGINAL &&
            params.lightingMode == PortraitLightingMode.NATURAL
        ) {
            return enhancedForeground
        }

        // Build full-resolution smooth alpha mask
        val fullAlpha = if (mask != null && maskWidth > 0 && maskHeight > 0) {
            buildRefinedSubjectMask(
                rawMask = mask,
                maskW = maskWidth,
                maskH = maskHeight,
                targetW = w,
                targetH = h,
                faces = faces,
                focusX = params.focusX,
                focusY = params.focusY
            )
        } else {
            // Fallback radial subject protection centered around detected face or focus point
            buildFallbackFocusMask(w, h, faces, params.focusX, params.focusY)
        }

        // Prepare background layer
        val bgLayer = when (params.backgroundStyle) {
            PortraitBackgroundStyle.ORIGINAL -> enhancedForeground
            PortraitBackgroundStyle.STUDIO_DARK,
            PortraitBackgroundStyle.STUDIO_WARM,
            PortraitBackgroundStyle.CUSTOM_IMAGE -> {
                if (customBackground != null) {
                    val scaledBg = scaleCenterCrop(customBackground, w, h)
                    val blurRadius = (params.blurIntensity * 14f).roundToInt().coerceIn(2, 16)
                    val blurredBg = fastStackBlur(scaledBg, blurRadius)
                    if (scaledBg != customBackground) scaledBg.recycle()
                    blurredBg
                } else {
                    renderSyntheticStudioBackdrop(w, h, dark = params.backgroundStyle == PortraitBackgroundStyle.STUDIO_DARK)
                }
            }
            PortraitBackgroundStyle.NATURAL_BLUR -> {
                val radius = (8f + params.blurIntensity * 22f).roundToInt().coerceIn(4, 34)
                renderBokehBlur(enhancedForeground, radius, params.bokehStrength)
            }
            PortraitBackgroundStyle.STRONG_BLUR -> {
                val radius = (18f + params.blurIntensity * 30f).roundToInt().coerceIn(10, 48)
                renderBokehBlur(enhancedForeground, radius, params.bokehStrength * 1.15f)
            }
            PortraitBackgroundStyle.SOFT_BOKEH -> {
                val radius = (14f + params.blurIntensity * 24f).roundToInt().coerceIn(8, 40)
                renderBokehBlur(enhancedForeground, radius, (params.bokehStrength + 0.35f).coerceAtMost(1.3f))
            }
        }

        val fgPixels = IntArray(w * h)
        enhancedForeground.getPixels(fgPixels, 0, w, 0, 0, w, h)

        val bgPixels = IntArray(w * h)
        bgLayer.getPixels(bgPixels, 0, w, 0, 0, w, h)
        if (bgLayer !== enhancedForeground) {
            bgLayer.recycle()
        }

        // Apply Portrait Lighting to foreground subject & subtle vignette to background
        val lightCenterX = faces.firstOrNull()?.boundingBox?.centerX() ?: (params.focusX * w)
        val lightCenterY = faces.firstOrNull()?.boundingBox?.centerY() ?: (params.focusY * h)
        val lightRadius = max(w, h) * 0.42f

        val outPixels = IntArray(w * h)
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val idx = rowOffset + x
                val alpha = fullAlpha[idx]

                val fg = fgPixels[idx]
                var fgR = ((fg shr 16) and 0xFF).toFloat()
                var fgG = ((fg shr 8) and 0xFF).toFloat()
                var fgB = (fg and 0xFF).toFloat()

                val bg = bgPixels[idx]
                var bgR = ((bg shr 16) and 0xFF).toFloat()
                var bgG = ((bg shr 8) and 0xFF).toFloat()
                var bgB = (bg and 0xFF).toFloat()

                if (params.lightingMode != PortraitLightingMode.NATURAL) {
                    val dist = hypot((x - lightCenterX), (y - lightCenterY)) / lightRadius
                    val strength = params.lightingIntensity.coerceIn(0f, 1f)
                    when (params.lightingMode) {
                        PortraitLightingMode.STUDIO_KEY -> {
                            val keyGain = 1f + strength * 0.22f * exp(-dist * dist * 1.2f)
                            fgR *= keyGain; fgG *= keyGain; fgB *= keyGain
                            val bgDim = 1f - strength * 0.28f * dist.coerceIn(0f, 1f)
                            bgR *= bgDim; bgG *= bgDim; bgB *= bgDim
                        }
                        PortraitLightingMode.CONTOUR -> {
                            val rim = if (alpha in 0.18f..0.85f) 1f + strength * 0.25f else 1f
                            val keyGain = (1f + strength * 0.15f * exp(-dist * dist)) * rim
                            fgR *= keyGain; fgG *= keyGain; fgB *= keyGain
                            val bgDim = 1f - strength * 0.45f
                            bgR *= bgDim; bgG *= bgDim; bgB *= bgDim
                        }
                        PortraitLightingMode.REMBRANDT -> {
                            val dx = (x - lightCenterX) / lightRadius
                            val directional = (1f + strength * 0.28f * (-dx * 0.7f + 0.3f)).coerceIn(0.82f, 1.26f)
                            fgR *= directional; fgG *= directional; fgB *= directional
                            val bgDim = 1f - strength * 0.55f
                            bgR *= bgDim; bgG *= bgDim; bgB *= bgDim
                        }
                        PortraitLightingMode.NATURAL -> Unit
                    }
                }

                val r = (fgR * alpha + bgR * (1f - alpha)).roundToInt().coerceIn(0, 255)
                val g = (fgG * alpha + bgG * (1f - alpha)).roundToInt().coerceIn(0, 255)
                val b = (fgB * alpha + bgB * (1f - alpha)).roundToInt().coerceIn(0, 255)
                outPixels[idx] = Color.rgb(r, g, b)
            }
        }

        return Bitmap.createBitmap(outPixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun enhanceEyesAndFacialMicroDetail(
        pixels: IntArray,
        w: Int,
        h: Int,
        faces: List<DetectedFaceRegion>
    ) {
        for (face in faces) {
            val eyeRadius = (face.boundingBox.width() * 0.11f).roundToInt().coerceIn(8, 90)
            listOfNotNull(face.leftEye, face.rightEye).forEach { eye ->
                val cx = eye.x.roundToInt()
                val cy = eye.y.roundToInt()
                val x0 = (cx - eyeRadius).coerceIn(1, w - 2)
                val x1 = (cx + eyeRadius).coerceIn(1, w - 2)
                val y0 = (cy - eyeRadius).coerceIn(1, h - 2)
                val y1 = (cy + eyeRadius).coerceIn(1, h - 2)

                val copy = pixels.clone()
                for (y in y0..y1) {
                    for (x in x0..x1) {
                        val d = hypot((x - cx).toFloat(), (y - cy).toFloat())
                        if (d > eyeRadius) continue
                        val weight = (1f - d / eyeRadius) * 0.42f
                        val idx = y * w + x
                        val center = copy[idx]
                        val top = copy[(y - 1) * w + x]
                        val bot = copy[(y + 1) * w + x]
                        val left = copy[y * w + (x - 1)]
                        val right = copy[y * w + (x + 1)]

                        val avgR = (((top shr 16) and 0xFF) + ((bot shr 16) and 0xFF) + ((left shr 16) and 0xFF) + ((right shr 16) and 0xFF)) * 0.25f
                        val avgG = (((top shr 8) and 0xFF) + ((bot shr 8) and 0xFF) + ((left shr 8) and 0xFF) + ((right shr 8) and 0xFF)) * 0.25f
                        val avgB = ((top and 0xFF) + (bot and 0xFF) + (left and 0xFF) + (right and 0xFF)) * 0.25f

                        val cr = ((center shr 16) and 0xFF).toFloat()
                        val cg = ((center shr 8) and 0xFF).toFloat()
                        val cb = (center and 0xFF).toFloat()

                        val nr = (cr + (cr - avgR) * weight * 1.35f).roundToInt().coerceIn(0, 255)
                        val ng = (cg + (cg - avgG) * weight * 1.35f).roundToInt().coerceIn(0, 255)
                        val nb = (cb + (cb - avgB) * weight * 1.35f).roundToInt().coerceIn(0, 255)
                        pixels[idx] = Color.rgb(nr, ng, nb)
                    }
                }
            }
        }
    }

    private fun buildRefinedSubjectMask(
        rawMask: FloatArray,
        maskW: Int,
        maskH: Int,
        targetW: Int,
        targetH: Int,
        faces: List<DetectedFaceRegion>,
        focusX: Float,
        focusY: Float
    ): FloatArray {
        val out = FloatArray(targetW * targetH)
        for (y in 0 until targetH) {
            val my = (y.toFloat() / targetH) * (maskH - 1)
            val y0 = my.toInt().coerceIn(0, maskH - 1)
            val y1 = (y0 + 1).coerceIn(0, maskH - 1)
            val fy = my - y0

            for (x in 0 until targetW) {
                val mx = (x.toFloat() / targetW) * (maskW - 1)
                val x0 = mx.toInt().coerceIn(0, maskW - 1)
                val x1 = (x0 + 1).coerceIn(0, maskW - 1)
                val fx = mx - x0

                val c00 = rawMask[y0 * maskW + x0]
                val c10 = rawMask[y0 * maskW + x1]
                val c01 = rawMask[y1 * maskW + x0]
                val c11 = rawMask[y1 * maskW + x1]
                val interp = (c00 * (1f - fx) + c10 * fx) * (1f - fy) + (c01 * (1f - fx) + c11 * fx) * fy

                // Smooth sigmoid-like transition around 0.5 to keep hair & shoulder edges natural
                val smooth = ((interp - 0.22f) / 0.56f).coerceIn(0f, 1f)
                out[y * targetW + x] = smooth * smooth * (3f - 2f * smooth)
            }
        }

        // Ensure detected faces & upper shoulders are never clipped
        for (face in faces) {
            val box = face.boundingBox
            val minX = (box.left - box.width() * 0.15f).toInt().coerceIn(0, targetW - 1)
            val maxX = (box.right + box.width() * 0.15f).toInt().coerceIn(0, targetW - 1)
            val minY = (box.top - box.height() * 0.15f).toInt().coerceIn(0, targetH - 1)
            val maxY = (box.bottom + box.height() * 0.15f).toInt().coerceIn(0, targetH - 1)
            val cx = box.centerX()
            val cy = box.centerY()
            val rx = (box.width() * 0.65f).coerceAtLeast(1f)
            val ry = (box.height() * 0.65f).coerceAtLeast(1f)
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    val norm = ((x - cx) / rx).pow(2) + ((y - cy) / ry).pow(2)
                    if (norm <= 1f) {
                        val idx = y * targetW + x
                        out[idx] = max(out[idx], (1f - norm * 0.25f).coerceIn(0.85f, 1f))
                    }
                }
            }
        }

        // Smooth edge feathering
        return separableBoxBlurFloat(out, targetW, targetH, radius = 2)
    }

    private fun buildFallbackFocusMask(
        w: Int,
        h: Int,
        faces: List<DetectedFaceRegion>,
        focusX: Float,
        focusY: Float
    ): FloatArray {
        val out = FloatArray(w * h)
        val cx = faces.firstOrNull()?.boundingBox?.centerX() ?: (focusX * w)
        val cy = faces.firstOrNull()?.boundingBox?.centerY() ?: (focusY * h)
        val rx = w * 0.34f
        val ry = h * 0.44f
        for (y in 0 until h) {
            for (x in 0 until w) {
                val d = sqrt(((x - cx) / rx).pow(2) + ((y - cy) / ry).pow(2))
                val alpha = (1f - ((d - 0.55f) / 0.75f)).coerceIn(0f, 1f)
                out[y * w + x] = alpha * alpha * (3f - 2f * alpha)
            }
        }
        return out
    }

    private fun renderBokehBlur(
        source: Bitmap,
        radius: Int,
        bokehStrength: Float
    ): Bitmap {
        // Highlight-preserving bokeh expansion before stack blur produces creamy specular bokeh discs
        val downscale = if (max(source.width, source.height) > 1600) 2 else 1
        val workW = (source.width / downscale).coerceAtLeast(64)
        val workH = (source.height / downscale).coerceAtLeast(64)
        val small = if (downscale > 1) Bitmap.createScaledBitmap(source, workW, workH, true) else source.copy(Bitmap.Config.ARGB_8888, false)

        val pixels = IntArray(workW * workH)
        small.getPixels(pixels, 0, workW, 0, 0, workW, workH)
        if (bokehStrength > 0.25f) {
            val boost = bokehStrength * 0.35f
            for (i in pixels.indices) {
                val c = pixels[i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                if (lum > 185f) {
                    val mult = 1f + boost * ((lum - 185f) / 70f)
                    pixels[i] = Color.rgb(
                        (r * mult).roundToInt().coerceAtMost(255),
                        (g * mult).roundToInt().coerceAtMost(255),
                        (b * mult).roundToInt().coerceAtMost(255)
                    )
                }
            }
        }
        val prepped = Bitmap.createBitmap(pixels, workW, workH, Bitmap.Config.ARGB_8888)
        if (small !== source) small.recycle()
        val blurredSmall = fastStackBlur(prepped, (radius / downscale).coerceAtLeast(2))
        prepped.recycle()
        return if (downscale > 1) {
            val full = Bitmap.createScaledBitmap(blurredSmall, source.width, source.height, true)
            blurredSmall.recycle()
            full
        } else {
            blurredSmall
        }
    }

    private fun renderSyntheticStudioBackdrop(w: Int, h: Int, dark: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = if (dark) {
            intArrayOf(Color.rgb(42, 46, 56), Color.rgb(16, 18, 24), Color.rgb(7, 8, 11))
        } else {
            intArrayOf(Color.rgb(184, 130, 68), Color.rgb(66, 78, 98), Color.rgb(22, 26, 36))
        }
        paint.shader = android.graphics.RadialGradient(
            w * 0.5f,
            h * 0.36f,
            max(w, h) * 0.72f,
            colors,
            floatArrayOf(0f, 0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        return bmp
    }

    private fun scaleCenterCrop(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val scale = max(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
        val scaledW = scale * src.width
        val scaledH = scale * src.height
        val left = (targetW - scaledW) / 2f
        val top = (targetH - scaledH) / 2f
        val dest = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(dest)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(src, null, RectF(left, top, left + scaledW, top + scaledH), paint)
        return dest
    }

    private fun edgePreservingSmooth(src: FloatArray, w: Int, h: Int, sigmaRange: Float): FloatArray {
        val dst = FloatArray(src.size)
        val invTwoSigmaSq = 1f / (2f * sigmaRange * sigmaRange)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val center = src[row + x]
                var sum = center
                var weightSum = 1f
                val xStart = (x - 1).coerceAtLeast(0)
                val xEnd = (x + 1).coerceAtMost(w - 1)
                val yStart = (y - 1).coerceAtLeast(0)
                val yEnd = (y + 1).coerceAtMost(h - 1)
                for (ny in yStart..yEnd) {
                    val nRow = ny * w
                    for (nx in xStart..xEnd) {
                        if (nx == x && ny == y) continue
                        val valN = src[nRow + nx]
                        val diff = valN - center
                        val wt = exp(-(diff * diff) * invTwoSigmaSq)
                        sum += valN * wt
                        weightSum += wt
                    }
                }
                dst[row + x] = sum / weightSum
            }
        }
        return dst
    }

    private fun separableBoxBlurFloat(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
        val temp = FloatArray(src.size)
        val dst = FloatArray(src.size)
        val div = (radius * 2 + 1).toFloat()

        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (dx in -radius..radius) {
                sum += src[row + dx.coerceIn(0, w - 1)]
            }
            for (x in 0 until w) {
                temp[row + x] = sum / div
                val removeX = (x - radius).coerceIn(0, w - 1)
                val addX = (x + radius + 1).coerceIn(0, w - 1)
                sum += src[row + addX] - src[row + removeX]
            }
        }

        for (x in 0 until w) {
            var sum = 0f
            for (dy in -radius..radius) {
                sum += temp[dy.coerceIn(0, h - 1) * w + x]
            }
            for (y in 0 until h) {
                dst[y * w + x] = sum / div
                val removeY = (y - radius).coerceIn(0, h - 1)
                val addY = (y + radius + 1).coerceIn(0, h - 1)
                sum += temp[addY * w + x] - temp[removeY * w + x]
            }
        }
        return dst
    }

    private fun fastStackBlur(bitmap: Bitmap, radius: Int): Bitmap {
        val r = radius.coerceIn(1, 50)
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = r + r + 1

        val rArr = IntArray(wh)
        val gArr = IntArray(wh)
        val bArr = IntArray(wh)
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in 0 until 256 * divsum) dv[i] = i / divsum

        var yw = 0
        var yi = 0
        val stack = Array(div) { IntArray(3) }
        val r1 = r + 1

        for (y in 0 until h) {
            var rsum = 0; var gsum = 0; var bsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rinsum = 0; var ginsum = 0; var binsum = 0

            for (i in -r..r) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + r]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs; gsum += sir[1] * rbs; bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
            }
            var stackpointer = r
            for (x in 0 until w) {
                rArr[yi] = dv[rsum]; gArr[yi] = dv[gsum]; bArr[yi] = dv[bsum]
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - r + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + r + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xff0000) shr 16
                sir[1] = (p and 0x00ff00) shr 8
                sir[2] = p and 0x0000ff
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rsum = 0; var gsum = 0; var bsum = 0
            var routsum = 0; var goutsum = 0; var boutsum = 0
            var rinsum = 0; var ginsum = 0; var binsum = 0
            var yp = -r * w
            for (i in -r..r) {
                yi = max(0, yp) + x
                val sir = stack[i + r]
                sir[0] = rArr[yi]; sir[1] = gArr[yi]; sir[2] = bArr[yi]
                val rbs = r1 - abs(i)
                rsum += rArr[yi] * rbs; gsum += gArr[yi] * rbs; bsum += bArr[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = r
            for (y in 0 until h) {
                pix[yi] = (0xff000000.toInt() or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum])
                rsum -= routsum; gsum -= goutsum; bsum -= boutsum
                val stackstart = stackpointer - r + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]; goutsum -= sir[1]; boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = rArr[p]; sir[1] = gArr[p]; sir[2] = bArr[p]
                rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                rsum += rinsum; gsum += ginsum; bsum += binsum
                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]
                routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                rinsum -= sir[0]; ginsum -= sir[1]; binsum -= sir[2]
                yi += w
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }
}
