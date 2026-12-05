package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.data.media.MediaStoreRepository
import com.example.domain.model.AiModelId
import com.example.domain.model.AppSettings
import com.example.domain.model.CameraMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingProgress
import com.example.domain.model.ProcessingStage
import com.example.domain.model.ProcessingTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AiProcessingResult(
    val originalUri: String,
    val enhancedUri: String?,
    val telemetry: ProcessingTelemetry,
    val succeeded: Boolean
)

class AiPhotoProcessor(
    private val context: Context,
    private val mediaStoreRepository: MediaStoreRepository,
    private val onnxModelManager: OnnxModelManager,
    private val onnxInferenceRunner: OnnxInferenceRunner,
    private val faceAndSegAnalyzer: FaceAndSegmentationAnalyzer,
    private val computationalEnhancer: ComputationalEnhancer
) {

    suspend fun processPhoto(
        sourceUri: Uri,
        cameraMode: CameraMode,
        settings: AppSettings,
        portraitParameters: PortraitParameters?,
        saveOriginalToGallery: Boolean,
        hdrEnabled: Boolean = true,
        onProgress: (ProcessingProgress) -> Unit
    ): AiProcessingResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        onProgress(ProcessingProgress(ProcessingStage.PREPARING, 0.08f, "Safeguarding original frame"))

        // Step 2: Safeguard the original image immediately so it can never be lost
        val persistedOriginalUri: Uri = if (saveOriginalToGallery) {
            val origBmp = mediaStoreRepository.decodeOrientedBitmap(sourceUri, 4800)
            val savedGalleryOrig = if (origBmp != null) {
                val res = mediaStoreRepository.saveBitmapToMediaStore(
                    bitmap = origBmp,
                    fileName = mediaStoreRepository.generateTimestampName("OPTIC_ORIG"),
                    sourceExifUri = sourceUri,
                    quality = 96
                )
                origBmp.recycle()
                res.getOrNull()
            } else null
            savedGalleryOrig ?: mediaStoreRepository.copyUriToPrivateOriginal(sourceUri) ?: sourceUri
        } else {
            mediaStoreRepository.copyUriToPrivateOriginal(sourceUri) ?: sourceUri
        }

        // If AI Auto Enhance is OFF and not Portrait Mode, preserve original directly
        val isPortraitActive = cameraMode == CameraMode.PORTRAIT && settings.aiPortraitMode
        if (!settings.aiAutoEnhance && !isPortraitActive) {
            val meta = mediaStoreRepository.readExifMetadata(persistedOriginalUri.toString())
            val elapsed = System.currentTimeMillis() - startTime
            onProgress(ProcessingProgress(ProcessingStage.COMPLETED, 1f, "Original photo preserved"))
            return@withContext AiProcessingResult(
                originalUri = persistedOriginalUri.toString(),
                enhancedUri = persistedOriginalUri.toString(),
                telemetry = ProcessingTelemetry(
                    engineSummary = "Original Capture (AI Enhance OFF)",
                    processingTimeMs = elapsed,
                    originalWidth = meta.width,
                    originalHeight = meta.height,
                    outputWidth = meta.width,
                    outputHeight = meta.height
                ),
                succeeded = true
            )
        }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        val isLowMemory = activityManager?.isLowRamDevice == true || memInfo.lowMemory

        val decodeCap = if (isLowMemory) {
            minOf(settings.imageResolution.maxLongEdgePx, 1920)
        } else {
            minOf(settings.imageResolution.maxLongEdgePx, 3072)
        }

        val workingBitmap = mediaStoreRepository.decodeOrientedBitmap(sourceUri, decodeCap)
            ?: return@withContext AiProcessingResult(
                originalUri = persistedOriginalUri.toString(),
                enhancedUri = null,
                telemetry = ProcessingTelemetry(
                    engineSummary = "Fallback: Original Preserved",
                    notes = "Unable to decode source image"
                ),
                succeeded = false
            )

        val origW = workingBitmap.width
        val origH = workingBitmap.height

        var currentBmp = workingBitmap
        var usedOnnxSuperRes = false
        var usedOnnxFaceRestore = false
        var usedNnapi = false
        var usedMlKitFace = false
        var usedMlKitSeg = false
        var facesCount = 0

        try {
            // Step 3-4: ML Kit Face Detection & Portrait Subject Segmentation
            onProgress(
                ProcessingProgress(
                    ProcessingStage.ANALYZING_SCENE,
                    0.22f,
                    "Running ML Kit facial landmark & subject analysis"
                )
            )
            val needFaces = settings.aiFaceRestoration || settings.faceEnhancement || isPortraitActive
            val needSeg = isPortraitActive
            val sceneAnalysis = faceAndSegAnalyzer.analyze(
                bitmap = currentBmp,
                runFaceDetection = needFaces,
                runSubjectSegmentation = needSeg
            )
            usedMlKitFace = needFaces
            usedMlKitSeg = needSeg && sceneAnalysis.foregroundMask != null
            facesCount = sceneAnalysis.faces.size

            if (isPortraitActive) {
                onProgress(
                    ProcessingProgress(
                        ProcessingStage.PORTRAIT_SEGMENTATION,
                        0.36f,
                        if (usedMlKitSeg) "Subject, hair & shoulder mask extracted" else "Using focus-depth fallback mask"
                    )
                )
            }

            // Step 5: Face Restoration (GFPGAN ONNX if installed, else landmark eye/skin preservation)
            if ((settings.aiFaceRestoration || settings.faceEnhancement) && sceneAnalysis.faces.isNotEmpty()) {
                onProgress(
                    ProcessingProgress(
                        ProcessingStage.FACE_RESTORATION,
                        0.50f,
                        "Restoring ${sceneAnalysis.faces.size} face(s) while preserving identity"
                    )
                )
                val gfpganLoaded = onnxModelManager.openSession(AiModelId.GFPGAN_V14, settings.processingMode)
                if (gfpganLoaded != null) {
                    val (session, nnapi) = gfpganLoaded
                    usedNnapi = usedNnapi || nnapi
                    val restored = runCatching {
                        onnxInferenceRunner.runGfpganFaceRestore(
                            env = onnxModelManager.getEnvironment(),
                            session = session,
                            target = currentBmp,
                            faceBoxes = sceneAnalysis.faces.map { it.boundingBox }
                        )
                    }.getOrNull()
                    session.close()
                    if (restored != null) {
                        if (currentBmp !== workingBitmap) currentBmp.recycle()
                        currentBmp = restored
                        usedOnnxFaceRestore = true
                    }
                }
            }

            // Step 6: AI Image Enhancement & Super-Resolution (Real-ESRGAN ONNX when available + Computational HDR)
            onProgress(
                ProcessingProgress(
                    ProcessingStage.AI_ENHANCEMENT,
                    0.68f,
                    "Applying denoising, HDR tone mapping & detail recovery"
                )
            )

            val shouldRunSuperRes = settings.enhancementQuality == EnhancementQuality.ULTRA_HD ||
                settings.imageResolution == com.example.domain.model.ImageResolutionPreset.UPSCALED_2X
            if (shouldRunSuperRes && !isLowMemory) {
                val esrganLoaded = onnxModelManager.openSession(AiModelId.REALESRGAN_X2, settings.processingMode)
                if (esrganLoaded != null) {
                    val (session, nnapi) = esrganLoaded
                    usedNnapi = usedNnapi || nnapi
                    // Downsample input before 2x ONNX pass if already large so output stays crisp and memory-safe
                    val preSr = if (maxOf(currentBmp.width, currentBmp.height) > 1600) {
                        val ratio = 1600f / maxOf(currentBmp.width, currentBmp.height)
                        Bitmap.createScaledBitmap(
                            currentBmp,
                            (currentBmp.width * ratio).toInt().coerceAtLeast(64),
                            (currentBmp.height * ratio).toInt().coerceAtLeast(64),
                            true
                        )
                    } else currentBmp

                    val upscaled = runCatching {
                        onnxInferenceRunner.runRealEsrganTiled(
                            env = onnxModelManager.getEnvironment(),
                            session = session,
                            source = preSr,
                            lowMemoryMode = isLowMemory
                        ) { tileFrac ->
                            onProgress(
                                ProcessingProgress(
                                    ProcessingStage.AI_ENHANCEMENT,
                                    0.68f + tileFrac * 0.14f,
                                    "Real-ESRGAN neural restoration ${(tileFrac * 100).toInt()}%"
                                )
                            )
                        }
                    }.getOrNull()
                    session.close()
                    if (preSr !== currentBmp) preSr.recycle()
                    if (upscaled != null) {
                        if (currentBmp !== workingBitmap) currentBmp.recycle()
                        currentBmp = upscaled
                        usedOnnxSuperRes = true
                    }
                }
            }

            // Computational natural HDR, white balance, denoising & landmark eye clarity pass
            val enhancedComp = computationalEnhancer.enhancePhoto(
                source = currentBmp,
                quality = settings.enhancementQuality,
                cameraMode = cameraMode,
                faces = sceneAnalysis.faces,
                enhanceFaceDetails = settings.faceEnhancement || settings.aiFaceRestoration,
                hdrEnabled = hdrEnabled
            )
            if (currentBmp !== workingBitmap) currentBmp.recycle()
            currentBmp = enhancedComp

            // Step 7: Portrait Depth Bokeh, Studio Lighting & Background Replacement
            if (isPortraitActive && portraitParameters != null) {
                onProgress(
                    ProcessingProgress(
                        ProcessingStage.PORTRAIT_RENDERING,
                        0.84f,
                        "Rendering DSLR bokeh & portrait lighting"
                    )
                )
                val effectiveParams = if (!settings.automaticBackgroundBlur &&
                    portraitParameters.backgroundStyle == PortraitBackgroundStyle.NATURAL_BLUR
                ) {
                    portraitParameters.copy(backgroundStyle = PortraitBackgroundStyle.ORIGINAL)
                } else {
                    portraitParameters
                }

                val customBg = loadPortraitBackgroundBitmap(effectiveParams)
                val portraitOut = computationalEnhancer.renderPortraitEffects(
                    enhancedForeground = currentBmp,
                    mask = sceneAnalysis.foregroundMask,
                    maskWidth = sceneAnalysis.maskWidth,
                    maskHeight = sceneAnalysis.maskHeight,
                    faces = sceneAnalysis.faces,
                    params = effectiveParams,
                    customBackground = customBg
                )
                customBg?.recycle()
                if (portraitOut !== currentBmp) {
                    currentBmp.recycle()
                    currentBmp = portraitOut
                }
            }

            // Step 8-9: Save final enhanced photo to MediaStore
            onProgress(
                ProcessingProgress(
                    ProcessingStage.SAVING_RESULT,
                    0.94f,
                    "Writing enhanced JPEG with EXIF metadata"
                )
            )
            val prefix = if (isPortraitActive) "OPTIC_PORTRAIT" else "OPTIC_AI"
            val savedResult = if (settings.autoSaveEnhancedPhoto) {
                mediaStoreRepository.saveBitmapToMediaStore(
                    bitmap = currentBmp,
                    fileName = mediaStoreRepository.generateTimestampName(prefix),
                    sourceExifUri = sourceUri,
                    quality = 96
                )
            } else {
                Result.success(mediaStoreRepository.saveTempCaptureFile(currentBmp, prefix))
            }

            val finalUri = savedResult.getOrThrow().toString()
            val outW = currentBmp.width
            val outH = currentBmp.height
            val elapsed = System.currentTimeMillis() - startTime

            val summaryParts = buildList {
                if (usedOnnxSuperRes) add("Real-ESRGAN ONNX")
                if (usedOnnxFaceRestore) add("GFPGAN ONNX")
                if (usedMlKitSeg) add("ML Kit Segmentation")
                if (usedMlKitFace && facesCount > 0) add("ML Kit Face ($facesCount)")
                add("Computational HDR+")
            }

            onProgress(ProcessingProgress(ProcessingStage.COMPLETED, 1f, "Ready"))
            return@withContext AiProcessingResult(
                originalUri = persistedOriginalUri.toString(),
                enhancedUri = finalUri,
                telemetry = ProcessingTelemetry(
                    engineSummary = summaryParts.joinToString(" + "),
                    usedOnnxSuperResolution = usedOnnxSuperRes,
                    usedOnnxFaceRestoration = usedOnnxFaceRestore,
                    usedMlKitSegmentation = usedMlKitSeg,
                    usedMlKitFaceDetection = usedMlKitFace,
                    usedNnapiAcceleration = usedNnapi,
                    facesDetected = facesCount,
                    processingTimeMs = elapsed,
                    originalWidth = origW,
                    originalHeight = origH,
                    outputWidth = outW,
                    outputHeight = outH,
                    notes = if (!usedOnnxSuperRes && !usedOnnxFaceRestore) {
                        "Using bundled ML Kit + Computational HDR+ (install optional ONNX weights in Settings for neural 2x/GFPGAN)"
                    } else ""
                ),
                succeeded = true
            )
        } catch (t: Throwable) {
            Log.e("AiPhotoProcessor", "AI processing failed, preserving original", t)
            onProgress(
                ProcessingProgress(
                    ProcessingStage.FAILED,
                    1f,
                    "Preserved original safely: ${t.localizedMessage ?: "fallback"}"
                )
            )
            return@withContext AiProcessingResult(
                originalUri = persistedOriginalUri.toString(),
                enhancedUri = persistedOriginalUri.toString(),
                telemetry = ProcessingTelemetry(
                    engineSummary = "Original Preserved (Safe Fallback)",
                    processingTimeMs = System.currentTimeMillis() - startTime,
                    originalWidth = origW,
                    originalHeight = origH,
                    outputWidth = origW,
                    outputHeight = origH,
                    notes = t.localizedMessage ?: "Processing fallback"
                ),
                succeeded = false
            )
        } finally {
            if (!workingBitmap.isRecycled && workingBitmap !== currentBmp) {
                workingBitmap.recycle()
            }
            if (!currentBmp.isRecycled) {
                currentBmp.recycle()
            }
        }
    }

    private suspend fun loadPortraitBackgroundBitmap(params: PortraitParameters): Bitmap? {
        return when (params.backgroundStyle) {
            PortraitBackgroundStyle.STUDIO_DARK -> {
                BitmapFactory.decodeResource(
                    context.resources,
                    R.drawable.img_studio_backdrop_dark_1796490463257
                )
            }
            PortraitBackgroundStyle.STUDIO_WARM -> {
                BitmapFactory.decodeResource(
                    context.resources,
                    R.drawable.img_studio_backdrop_warm_1796490464095
                )
            }
            PortraitBackgroundStyle.CUSTOM_IMAGE -> {
                params.customBackgroundUri?.let { uriStr ->
                    mediaStoreRepository.decodeOrientedBitmap(Uri.parse(uriStr), 1920)
                }
            }
            else -> null
        }
    }
}
