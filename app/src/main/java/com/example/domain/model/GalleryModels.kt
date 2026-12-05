package com.example.domain.model

enum class GalleryCategory(val label: String) {
    ALL("All Photos"),
    ENHANCED("Enhanced"),
    ORIGINAL("Originals"),
    PORTRAIT("Portraits"),
    RECENT("Recent")
}

data class PhotoExifMetadata(
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val iso: String? = null,
    val shutterSpeed: String? = null,
    val fNumber: String? = null,
    val focalLength: String? = null,
    val dateTaken: String? = null,
    val deviceModel: String? = null,
    val mimeType: String = "image/jpeg"
)

data class PhotoRecord(
    val id: Long,
    val displayUri: String,
    val originalUri: String?,
    val enhancedUri: String?,
    val cameraMode: CameraMode,
    val isEnhanced: Boolean,
    val isPortrait: Boolean,
    val isVideo: Boolean,
    val createdAtMillis: Long,
    val portraitParameters: PortraitParameters?,
    val telemetry: ProcessingTelemetry?,
    val title: String
)

data class StorageSummary(
    val galleryBytes: Long = 0L,
    val modelsBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val photoCount: Int = 0
)
