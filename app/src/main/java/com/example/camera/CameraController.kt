package com.example.camera

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.domain.model.CameraMode
import com.example.domain.model.FlashModeOption
import com.example.domain.model.HardwareCapabilities
import com.example.domain.model.HdrModeOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class CameraController(
    private val context: Context
) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var boundCamera: Camera? = null
    private var imageCapture: ImageCapture? = null

    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)

    suspend fun initialize(): Boolean = withContext(Dispatchers.Main) {
        runCatching {
            val provider = ProcessCameraProvider.getInstance(context).await(mainExecutor)
            cameraProvider = provider
            extensionsManager = runCatching {
                ExtensionsManager.getInstanceAsync(context, provider).await(mainExecutor)
            }.getOrNull()
            true
        }.getOrDefault(false)
    }

    fun bindCameraSession(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        cameraMode: CameraMode,
        isFrontCamera: Boolean,
        flashMode: FlashModeOption,
        hdrMode: HdrModeOption,
        zoomRatio: Float,
        onCapabilitiesReady: (HardwareCapabilities) -> Unit,
        onCameraError: (String) -> Unit
    ) {
        val provider = cameraProvider ?: return
        try {
            provider.unbindAll()

            val baseSelector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            val effectiveSelector = resolveExtensionSelector(
                baseSelector = baseSelector,
                cameraMode = cameraMode,
                hdrMode = hdrMode
            )

            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                .build()

            val preview = Preview.Builder()
                .setResolutionSelector(resolutionSelector)
                .build()
                .apply {
                    surfaceProvider = previewView.surfaceProvider
                }

            val imgCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setResolutionSelector(resolutionSelector)
                .setFlashMode(mapFlashMode(flashMode))
                .build()
            imageCapture = imgCapture

            val useCaseGroup = UseCaseGroup.Builder()
                .addUseCase(preview)
                .addUseCase(imgCapture)
                .apply { previewView.viewPort?.let { setViewPort(it) } }
                .build()

            val camera = provider.bindToLifecycle(lifecycleOwner, effectiveSelector, useCaseGroup)
            boundCamera = camera

            val torchActive = flashMode == FlashModeOption.TORCH && camera.cameraInfo.hasFlashUnit()
            camera.cameraControl.enableTorch(torchActive)

            val zoomState = camera.cameraInfo.zoomState.value
            val minZ = zoomState?.minZoomRatio ?: 1f
            val maxZ = zoomState?.maxZoomRatio ?: 8f
            camera.cameraControl.setZoomRatio(zoomRatio.coerceIn(minZ, maxZ))

            onCapabilitiesReady(inspectCapabilities(provider, camera.cameraInfo, baseSelector))
        } catch (t: Throwable) {
            Log.e("CameraController", "Camera bind failed", t)
            onCameraError(t.localizedMessage ?: "Camera unavailable on this device")
        }
    }

    fun setZoomRatio(zoomRatio: Float) {
        val camera = boundCamera ?: return
        val zoomState = camera.cameraInfo.zoomState.value
        val minZ = zoomState?.minZoomRatio ?: 1f
        val maxZ = zoomState?.maxZoomRatio ?: 8f
        camera.cameraControl.setZoomRatio(zoomRatio.coerceIn(minZ, maxZ))
    }

    fun setFlashMode(flashMode: FlashModeOption) {
        imageCapture?.flashMode = mapFlashMode(flashMode)
        val camera = boundCamera ?: return
        if (camera.cameraInfo.hasFlashUnit()) {
            camera.cameraControl.enableTorch(flashMode == FlashModeOption.TORCH)
        }
    }

    fun focusAtPoint(previewView: PreviewView, x: Float, y: Float) {
        val camera = boundCamera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        camera.cameraControl.startFocusAndMetering(action)
    }

    suspend fun capturePhotoToFile(): Result<Uri> = suspendCancellableCoroutine { cont ->
        val capture = imageCapture
        if (capture == null) {
            cont.resume(Result.failure(IllegalStateException("Camera capture not ready")))
            return@suspendCancellableCoroutine
        }
        val captureDir = File(context.cacheDir, "raw_captures").apply { mkdirs() }
        val photoFile = File(captureDir, "OPTIC_CAP_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        capture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val savedUri = outputFileResults.savedUri ?: Uri.fromFile(photoFile)
                    if (cont.isActive) cont.resume(Result.success(savedUri))
                }

                override fun onError(exception: ImageCaptureException) {
                    if (cont.isActive) cont.resume(Result.failure(exception))
                }
            }
        )
    }

    private fun resolveExtensionSelector(
        baseSelector: CameraSelector,
        cameraMode: CameraMode,
        hdrMode: HdrModeOption
    ): CameraSelector {
        val ext = extensionsManager ?: return baseSelector
        val targetMode = when {
            cameraMode == CameraMode.PORTRAIT -> ExtensionMode.BOKEH
            hdrMode != HdrModeOption.OFF -> ExtensionMode.HDR
            else -> return baseSelector
        }
        return if (runCatching { ext.isExtensionAvailable(baseSelector, targetMode) }.getOrDefault(false)) {
            ext.getExtensionEnabledCameraSelector(baseSelector, targetMode)
        } else {
            baseSelector
        }
    }

    private fun inspectCapabilities(
        provider: ProcessCameraProvider,
        cameraInfo: CameraInfo,
        baseSelector: CameraSelector
    ): HardwareCapabilities {
        val zoomState = cameraInfo.zoomState.value
        val minZ = zoomState?.minZoomRatio ?: 1f
        val maxZ = zoomState?.maxZoomRatio ?: 8f
        val ext = extensionsManager
        val bokehExt = ext?.let {
            runCatching { it.isExtensionAvailable(baseSelector, ExtensionMode.BOKEH) }.getOrDefault(false)
        } ?: false
        val hdrExt = ext?.let {
            runCatching { it.isExtensionAvailable(baseSelector, ExtensionMode.HDR) }.getOrDefault(false)
        } ?: false
        val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(true)
        val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(true)

        return HardwareCapabilities(
            hasBackCamera = hasBack,
            hasFrontCamera = hasFront,
            hasFlash = cameraInfo.hasFlashUnit(),
            minZoom = minZ,
            maxZoom = maxZ,
            isBokehExtensionSupported = bokehExt,
            isHdrExtensionSupported = hdrExt
        )
    }

    private fun mapFlashMode(flashMode: FlashModeOption): Int = when (flashMode) {
        FlashModeOption.OFF, FlashModeOption.TORCH -> ImageCapture.FLASH_MODE_OFF
        FlashModeOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashModeOption.ON -> ImageCapture.FLASH_MODE_ON
    }

    private suspend fun <T> com.google.common.util.concurrent.ListenableFuture<T>.await(
        executor: Executor
    ): T = suspendCancellableCoroutine { cont ->
        addListener({
            try {
                if (cont.isActive) cont.resume(get())
            } catch (t: Throwable) {
                if (cont.isActive) cont.resumeWithException(t)
            }
        }, executor)
    }
}
