package com.example.domain.model

import kotlinx.serialization.Serializable

enum class EnhancementQuality(val label: String, val description: String) {
    NATURAL("Natural", "True-to-life texture, subtle denoising, balanced contrast"),
    BALANCED("Balanced", "Crisp clarity, eye & hair detail recovery, adaptive HDR"),
    ULTRA_HD("Ultra HD", "Maximum detail restoration & 2x AI resolution upscaling")
}

enum class ProcessingMode(val label: String, val description: String) {
    AUTO_HARDWARE("Auto (GPU/NNAPI)", "Uses NNAPI/GPU acceleration when supported, CPU fallback"),
    ON_DEVICE_NNAPI("On-Device NNAPI", "Forces hardware NPU/GPU delegate where available"),
    ON_DEVICE_CPU("On-Device CPU", "Deterministic multi-threaded XNNPACK/CPU execution")
}

enum class ImageResolutionPreset(val label: String, val maxLongEdgePx: Int) {
    STANDARD_12MP("Standard (12MP)", 4000),
    HIGH_RES("High Resolution", 4800),
    UPSCALED_2X("AI 2x Upscale", 6000)
}

enum class AppThemeMode(val label: String) {
    LIQUID_OBSIDIAN("Liquid Obsidian"),
    FROSTED_GRAPHITE("Frosted Graphite")
}

@Serializable
enum class PortraitBackgroundStyle(val label: String) {
    ORIGINAL("Original"),
    NATURAL_BLUR("Natural Blur"),
    STRONG_BLUR("Strong Blur"),
    SOFT_BOKEH("Soft Bokeh"),
    STUDIO_DARK("Studio Dark"),
    STUDIO_WARM("Golden Bokeh"),
    CUSTOM_IMAGE("Custom Photo")
}

@Serializable
enum class PortraitLightingMode(val label: String) {
    NATURAL("Natural"),
    STUDIO_KEY("Studio Key"),
    CONTOUR("Contour"),
    REMBRANDT("Rembrandt")
}

@Serializable
data class PortraitParameters(
    val blurIntensity: Float = 0.58f,
    val bokehStrength: Float = 0.62f,
    val lightingMode: PortraitLightingMode = PortraitLightingMode.NATURAL,
    val lightingIntensity: Float = 0.45f,
    val backgroundStyle: PortraitBackgroundStyle = PortraitBackgroundStyle.NATURAL_BLUR,
    val customBackgroundUri: String? = null,
    val focusX: Float = 0.5f,
    val focusY: Float = 0.42f,
    val selectedSubjectIndex: Int = 0
)

enum class ProcessingStage(val label: String) {
    PREPARING("Securing original photo"),
    ANALYZING_SCENE("Detecting faces & subject masks"),
    PORTRAIT_SEGMENTATION("Separating hair, shoulders & depth"),
    FACE_RESTORATION("Restoring facial & eye micro-detail"),
    AI_ENHANCEMENT("Denoising, sharpening & HDR tone mapping"),
    PORTRAIT_RENDERING("Rendering optical bokeh & portrait lighting"),
    SAVING_RESULT("Writing full-resolution MediaStore photo"),
    COMPLETED("Enhancement complete"),
    FAILED("Preserved original after processing fallback")
}

data class ProcessingProgress(
    val stage: ProcessingStage = ProcessingStage.PREPARING,
    val progress: Float = 0f,
    val detail: String = ""
)

@Serializable
data class ProcessingTelemetry(
    val engineSummary: String = "On-Device AI Engine",
    val usedOnnxSuperResolution: Boolean = false,
    val usedOnnxFaceRestoration: Boolean = false,
    val usedMlKitSegmentation: Boolean = false,
    val usedMlKitFaceDetection: Boolean = false,
    val usedNnapiAcceleration: Boolean = false,
    val facesDetected: Int = 0,
    val processingTimeMs: Long = 0L,
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val outputWidth: Int = 0,
    val outputHeight: Int = 0,
    val notes: String = ""
)

data class AppSettings(
    val aiAutoEnhance: Boolean = true,
    val aiFaceRestoration: Boolean = true,
    val aiPortraitMode: Boolean = true,
    val automaticBackgroundBlur: Boolean = true,
    val faceEnhancement: Boolean = true,
    val saveOriginalPhoto: Boolean = true,
    val autoSaveEnhancedPhoto: Boolean = true,
    val enhancementQuality: EnhancementQuality = EnhancementQuality.NATURAL,
    val defaultBlurIntensity: Float = 0.58f,
    val imageResolution: ImageResolutionPreset = ImageResolutionPreset.STANDARD_12MP,
    val processingMode: ProcessingMode = ProcessingMode.AUTO_HARDWARE,
    val themeMode: AppThemeMode = AppThemeMode.LIQUID_OBSIDIAN
)

enum class AiModelId(
    val fileName: String,
    val displayName: String,
    val purpose: String,
    val downloadUrl: String,
    val approxSizeMb: Int
) {
    REALESRGAN_X2(
        fileName = "RealESRGAN_x2plus.onnx",
        displayName = "Real-ESRGAN x2 Plus",
        purpose = "Neural denoising, deblurring & 2x super-resolution upscaling",
        downloadUrl = "https://huggingface.co/SceneWorks/real-esrgan-onnx/resolve/main/real_esrgan_x2.onnx",
        approxSizeMb = 67
    ),
    GFPGAN_V14(
        fileName = "GFPGANv1.4.onnx",
        displayName = "GFPGAN v1.4 Face Restore",
        purpose = "Identity-preserving 512px face, eye & skin texture restoration",
        downloadUrl = "https://huggingface.co/facefusion/models-3.0.0/resolve/main/gfpgan_1.4.onnx",
        approxSizeMb = 340
    )
}

data class AiModelStatus(
    val spec: AiModelId,
    val isInstalled: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val statusMessage: String = ""
)
