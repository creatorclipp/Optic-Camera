package com.example.ui.camera

import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPhotoProcessor
import com.example.camera.CameraController
import com.example.data.local.PhotoHistoryRepository
import com.example.data.media.MediaStoreRepository
import com.example.data.settings.SettingsRepository
import com.example.domain.model.AppSettings
import com.example.domain.model.CameraMode
import com.example.domain.model.FlashModeOption
import com.example.domain.model.HardwareCapabilities
import com.example.domain.model.HdrModeOption
import com.example.domain.model.ImageResolutionPreset
import com.example.domain.model.PhotoRecord
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingProgress
import com.example.domain.model.ProcessingStage
import com.example.domain.model.TimerOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CameraUiState(
    val cameraMode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val flashMode: FlashModeOption = FlashModeOption.AUTO,
    val hdrMode: HdrModeOption = HdrModeOption.AUTO,
    val timerOption: TimerOption = TimerOption.OFF,
    val zoomRatio: Float = 1.0f,
    val countdownSecondsLeft: Int = 0,
    val isCapturing: Boolean = false,
    val isPortraitSheetOpen: Boolean = false,
    val portraitParams: PortraitParameters = PortraitParameters(),
    val capabilities: HardwareCapabilities = HardwareCapabilities(),
    val focusIndicatorPoint: Pair<Float, Float>? = null,
    val cameraError: String? = null
)

data class ActiveProcessingState(
    val isProcessing: Boolean = false,
    val sourcePreviewUri: String? = null,
    val progress: ProcessingProgress = ProcessingProgress(),
    val elapsedMs: Long = 0L,
    val canCancelSafely: Boolean = true
)

sealed interface CameraEvent {
    data object NavigateToProcessing : CameraEvent
    data object ProcessingCancelled : CameraEvent
    data class ProcessingComplete(val recordId: Long) : CameraEvent
    data class ShowMessage(val message: String) : CameraEvent
}

class CameraViewModel(
    private val cameraController: CameraController,
    private val settingsRepository: SettingsRepository,
    private val photoHistoryRepository: PhotoHistoryRepository,
    private val mediaStoreRepository: MediaStoreRepository,
    private val aiPhotoProcessor: AiPhotoProcessor
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val recentPhotos: StateFlow<List<PhotoRecord>> = photoHistoryRepository.observeRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _processingState = MutableStateFlow(ActiveProcessingState())
    val processingState: StateFlow<ActiveProcessingState> = _processingState.asStateFlow()

    private val _events = MutableSharedFlow<CameraEvent>()
    val events: SharedFlow<CameraEvent> = _events.asSharedFlow()

    private var timerJob: Job? = null
    private var processingJob: Job? = null
    private var isCameraInitialized = false

    init {
        viewModelScope.launch {
            settings.collect { appSettings ->
                _uiState.update { state ->
                    state.copy(
                        portraitParams = state.portraitParams.copy(
                            blurIntensity = appSettings.defaultBlurIntensity
                        )
                    )
                }
            }
        }
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        viewModelScope.launch {
            if (!isCameraInitialized) {
                isCameraInitialized = cameraController.initialize()
                if (!isCameraInitialized) {
                    _uiState.update { it.copy(cameraError = "Unable to initialize camera provider") }
                    return@launch
                }
            }
            val s = _uiState.value
            _uiState.update { it.copy(cameraError = null) }
            cameraController.bindCameraSession(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                cameraMode = s.cameraMode,
                isFrontCamera = s.isFrontCamera,
                flashMode = s.flashMode,
                hdrMode = s.hdrMode,
                zoomRatio = s.zoomRatio,
                onCapabilitiesReady = { caps ->
                    _uiState.update { it.copy(capabilities = caps) }
                },
                onCameraError = { err ->
                    _uiState.update { it.copy(cameraError = err) }
                }
            )
        }
    }

    fun selectMode(mode: CameraMode) {
        _uiState.update {
            it.copy(
                cameraMode = mode,
                isPortraitSheetOpen = mode == CameraMode.PORTRAIT
            )
        }
    }

    fun toggleFrontBackCamera() {
        _uiState.update {
            it.copy(
                isFrontCamera = !it.isFrontCamera,
                zoomRatio = 1.0f
            )
        }
    }

    fun cycleFlashMode() {
        val order = listOf(
            FlashModeOption.AUTO,
            FlashModeOption.ON,
            FlashModeOption.OFF,
            FlashModeOption.TORCH
        )
        val next = order[(order.indexOf(_uiState.value.flashMode) + 1) % order.size]
        _uiState.update { it.copy(flashMode = next) }
        cameraController.setFlashMode(next)
    }

    fun cycleHdrMode() {
        val order = HdrModeOption.entries
        val next = order[(order.indexOf(_uiState.value.hdrMode) + 1) % order.size]
        _uiState.update { it.copy(hdrMode = next) }
    }

    fun cycleTimer() {
        val all = TimerOption.entries
        val next = all[(all.indexOf(_uiState.value.timerOption) + 1) % all.size]
        _uiState.update { it.copy(timerOption = next) }
    }

    fun toggleAiAutoEnhance() {
        viewModelScope.launch {
            settingsRepository.setAiAutoEnhance(!settings.value.aiAutoEnhance)
        }
    }

    fun cycleResolutionPreset() {
        val all = ImageResolutionPreset.entries
        val current = settings.value.imageResolution
        val next = all[(all.indexOf(current) + 1) % all.size]
        viewModelScope.launch {
            settingsRepository.setImageResolution(next)
        }
    }

    fun setZoom(zoom: Float) {
        val caps = _uiState.value.capabilities
        val clamped = zoom.coerceIn(caps.minZoom, caps.maxZoom)
        _uiState.update { it.copy(zoomRatio = clamped) }
        cameraController.setZoomRatio(clamped)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float, normalizedX: Float, normalizedY: Float) {
        cameraController.focusAtPoint(previewView, x, y)
        _uiState.update { state ->
            state.copy(
                focusIndicatorPoint = x to y,
                portraitParams = state.portraitParams.copy(
                    focusX = normalizedX.coerceIn(0.05f, 0.95f),
                    focusY = normalizedY.coerceIn(0.05f, 0.95f)
                )
            )
        }
        viewModelScope.launch {
            delay(1800)
            _uiState.update { it.copy(focusIndicatorPoint = null) }
        }
    }

    fun togglePortraitSheet() {
        _uiState.update { it.copy(isPortraitSheetOpen = !it.isPortraitSheetOpen) }
    }

    fun updatePortraitBlur(value: Float) =
        _uiState.update { it.copy(portraitParams = it.portraitParams.copy(blurIntensity = value)) }

    fun updatePortraitBokeh(value: Float) =
        _uiState.update { it.copy(portraitParams = it.portraitParams.copy(bokehStrength = value)) }

    fun updatePortraitLighting(mode: PortraitLightingMode) =
        _uiState.update { it.copy(portraitParams = it.portraitParams.copy(lightingMode = mode)) }

    fun updatePortraitLightingIntensity(value: Float) =
        _uiState.update { it.copy(portraitParams = it.portraitParams.copy(lightingIntensity = value)) }

    fun updatePortraitBackground(style: PortraitBackgroundStyle, customUri: String? = null) =
        _uiState.update {
            it.copy(
                portraitParams = it.portraitParams.copy(
                    backgroundStyle = style,
                    customBackgroundUri = customUri ?: it.portraitParams.customBackgroundUri
                )
            )
        }

    fun onShutterClicked() {
        val state = _uiState.value
        if (state.isCapturing) return
        if (!mediaStoreRepository.hasSufficientStorage()) {
            viewModelScope.launch {
                _events.emit(CameraEvent.ShowMessage("Insufficient storage space to save capture"))
            }
            return
        }

        val delaySec = state.timerOption.seconds
        if (delaySec > 0) {
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                for (sec in delaySec downTo 1) {
                    _uiState.update { it.copy(countdownSecondsLeft = sec) }
                    delay(1000)
                }
                _uiState.update { it.copy(countdownSecondsLeft = 0) }
                executeStillCapture()
            }
        } else {
            executeStillCapture()
        }
    }

    fun cancelTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(countdownSecondsLeft = 0) }
    }

    private fun executeStillCapture() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCapturing = true) }
            val captureResult = cameraController.capturePhotoToFile()
            _uiState.update { it.copy(isCapturing = false) }

            captureResult.onSuccess { rawUri ->
                val state = _uiState.value
                launchProcessingJob(
                    sourceUri = rawUri,
                    mode = state.cameraMode,
                    portraitParams = if (state.cameraMode == CameraMode.PORTRAIT) state.portraitParams else null,
                    hdrEnabled = state.hdrMode != HdrModeOption.OFF
                )
            }.onFailure { err ->
                _events.emit(CameraEvent.ShowMessage(err.localizedMessage ?: "Capture failed"))
            }
        }
    }

    fun processExternalPickedPhoto(uri: Uri) {
        launchProcessingJob(
            sourceUri = uri,
            mode = _uiState.value.cameraMode,
            portraitParams = if (_uiState.value.cameraMode == CameraMode.PORTRAIT) _uiState.value.portraitParams else null,
            hdrEnabled = _uiState.value.hdrMode != HdrModeOption.OFF
        )
    }

    fun cancelProcessing() {
        if (!_processingState.value.canCancelSafely) return
        processingJob?.cancel()
        _processingState.update { it.copy(isProcessing = false) }
        viewModelScope.launch {
            _events.emit(CameraEvent.ProcessingCancelled)
            _events.emit(CameraEvent.ShowMessage("AI processing cancelled — original capture kept safe"))
        }
    }

    private fun launchProcessingJob(
        sourceUri: Uri,
        mode: CameraMode,
        portraitParams: PortraitParameters?,
        hdrEnabled: Boolean
    ) {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            val currentSettings = settings.value
            val startedAt = System.currentTimeMillis()
            _processingState.value = ActiveProcessingState(
                isProcessing = true,
                sourcePreviewUri = sourceUri.toString(),
                progress = ProcessingProgress(ProcessingStage.PREPARING, 0.05f, "Starting AI pipeline"),
                elapsedMs = 0L,
                canCancelSafely = true
            )
            _events.emit(CameraEvent.NavigateToProcessing)

            try {
                val result = aiPhotoProcessor.processPhoto(
                    sourceUri = sourceUri,
                    cameraMode = mode,
                    settings = currentSettings,
                    portraitParameters = portraitParams,
                    saveOriginalToGallery = currentSettings.saveOriginalPhoto,
                    hdrEnabled = hdrEnabled
                ) { progress ->
                    val safeToCancel = progress.stage != ProcessingStage.SAVING_RESULT &&
                        progress.stage != ProcessingStage.COMPLETED
                    _processingState.update {
                        it.copy(
                            progress = progress,
                            elapsedMs = System.currentTimeMillis() - startedAt,
                            canCancelSafely = safeToCancel
                        )
                    }
                }

                val isPortrait = mode == CameraMode.PORTRAIT && currentSettings.aiPortraitMode
                val isEnhanced = currentSettings.aiAutoEnhance || isPortrait
                val recordId = photoHistoryRepository.saveRecord(
                    title = if (isPortrait) "Portrait_${System.currentTimeMillis()}" else "Photo_${System.currentTimeMillis()}",
                    originalUri = result.originalUri,
                    enhancedUri = result.enhancedUri,
                    cameraMode = mode,
                    isEnhanced = isEnhanced && result.succeeded,
                    isPortrait = isPortrait,
                    isVideo = false,
                    portraitParameters = portraitParams,
                    telemetry = result.telemetry
                )

                _processingState.update { it.copy(isProcessing = false) }
                _events.emit(CameraEvent.ProcessingComplete(recordId))
            } catch (_: CancellationException) {
                _processingState.update { it.copy(isProcessing = false) }
            }
        }
    }

    class Factory(
        private val cameraController: CameraController,
        private val settingsRepository: SettingsRepository,
        private val photoHistoryRepository: PhotoHistoryRepository,
        private val mediaStoreRepository: MediaStoreRepository,
        private val aiPhotoProcessor: AiPhotoProcessor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CameraViewModel(
                cameraController = cameraController,
                settingsRepository = settingsRepository,
                photoHistoryRepository = photoHistoryRepository,
                mediaStoreRepository = mediaStoreRepository,
                aiPhotoProcessor = aiPhotoProcessor
            ) as T
        }
    }
}
