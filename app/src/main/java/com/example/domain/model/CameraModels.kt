package com.example.domain.model

enum class CameraMode(val displayName: String) {
    PHOTO("PHOTO"),
    PORTRAIT("PORTRAIT")
}

enum class FlashModeOption(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
    TORCH("Torch")
}

enum class HdrModeOption(val label: String) {
    AUTO("HDR Auto"),
    ON("HDR On"),
    OFF("HDR Off")
}

enum class TimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    THREE_SEC(3, "3s"),
    TEN_SEC(10, "10s")
}

data class HardwareCapabilities(
    val hasBackCamera: Boolean = true,
    val hasFrontCamera: Boolean = true,
    val hasFlash: Boolean = false,
    val minZoom: Float = 1f,
    val maxZoom: Float = 8f,
    val isBokehExtensionSupported: Boolean = false,
    val isHdrExtensionSupported: Boolean = false
)
