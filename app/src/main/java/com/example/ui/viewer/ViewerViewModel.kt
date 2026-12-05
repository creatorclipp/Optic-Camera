package com.example.ui.viewer

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPhotoProcessor
import com.example.data.local.PhotoHistoryRepository
import com.example.data.media.MediaStoreRepository
import com.example.data.settings.SettingsRepository
import com.example.domain.model.CameraMode
import com.example.domain.model.PhotoExifMetadata
import com.example.domain.model.PhotoRecord
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ViewerUiState(
    val record: PhotoRecord? = null,
    val exifMetadata: PhotoExifMetadata = PhotoExifMetadata(),
    val portraitParams: PortraitParameters = PortraitParameters(),
    val isReprocessing: Boolean = false,
    val reprocessProgress: ProcessingProgress = ProcessingProgress(),
    val statusMessage: String? = null,
    val isDeleted: Boolean = false
)

class ViewerViewModel(
    private val recordId: Long,
    private val photoHistoryRepository: PhotoHistoryRepository,
    private val mediaStoreRepository: MediaStoreRepository,
    private val settingsRepository: SettingsRepository,
    private val aiPhotoProcessor: AiPhotoProcessor
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewerUiState())
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

    init {
        loadRecord()
    }

    private fun loadRecord() {
        viewModelScope.launch {
            val rec = photoHistoryRepository.getById(recordId)
            if (rec != null) {
                val meta = mediaStoreRepository.readExifMetadata(rec.displayUri)
                _uiState.update {
                    it.copy(
                        record = rec,
                        exifMetadata = meta,
                        portraitParams = rec.portraitParameters ?: PortraitParameters()
                    )
                }
            }
        }
    }

    fun updatePortraitParams(transform: (PortraitParameters) -> PortraitParameters) {
        _uiState.update { it.copy(portraitParams = transform(it.portraitParams)) }
    }

    fun reprocessPhoto(forcePortraitMode: Boolean = false) {
        val rec = _uiState.value.record ?: return
        val sourceStr = rec.originalUri ?: rec.displayUri
        viewModelScope.launch {
            _uiState.update { it.copy(isReprocessing = true, statusMessage = null) }
            val appSettings = settingsRepository.settingsFlow.first()
            val mode = if (forcePortraitMode || rec.isPortrait) CameraMode.PORTRAIT else rec.cameraMode
            val pParams = if (mode == CameraMode.PORTRAIT) _uiState.value.portraitParams else null

            val result = aiPhotoProcessor.processPhoto(
                sourceUri = Uri.parse(sourceStr),
                cameraMode = mode,
                settings = appSettings.copy(aiAutoEnhance = true),
                portraitParameters = pParams,
                saveOriginalToGallery = false
            ) { prog ->
                _uiState.update { it.copy(reprocessProgress = prog) }
            }

            if (result.enhancedUri != null) {
                photoHistoryRepository.updateEnhancedResult(
                    recordId = rec.id,
                    enhancedUri = result.enhancedUri,
                    portraitParameters = pParams,
                    telemetry = result.telemetry
                )
                loadRecord()
                _uiState.update {
                    it.copy(
                        isReprocessing = false,
                        statusMessage = "Enhanced photo updated (${result.telemetry.processingTimeMs}ms)"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isReprocessing = false,
                        statusMessage = "Reprocessing failed; original preserved"
                    )
                }
            }
        }
    }

    fun saveCopyToGallery() {
        val rec = _uiState.value.record ?: return
        viewModelScope.launch {
            val bmp = mediaStoreRepository.decodeOrientedBitmap(Uri.parse(rec.displayUri), 4800)
            if (bmp == null) {
                _uiState.update { it.copy(statusMessage = "Unable to decode photo for export") }
                return@launch
            }
            val res = mediaStoreRepository.saveBitmapToMediaStore(
                bitmap = bmp,
                fileName = mediaStoreRepository.generateTimestampName("OPTIC_EXPORT"),
                sourceExifUri = Uri.parse(rec.originalUri ?: rec.displayUri),
                quality = 97
            )
            bmp.recycle()
            _uiState.update {
                it.copy(
                    statusMessage = if (res.isSuccess) "Saved copy to Pictures/OpticAI" else "Save failed"
                )
            }
        }
    }

    fun deletePhoto() {
        val rec = _uiState.value.record ?: return
        viewModelScope.launch {
            mediaStoreRepository.deleteUri(rec.enhancedUri)
            if (rec.originalUri != rec.enhancedUri) {
                mediaStoreRepository.deleteUri(rec.originalUri)
            }
            photoHistoryRepository.deleteRecord(rec.id)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val recordId: Long,
        private val photoHistoryRepository: PhotoHistoryRepository,
        private val mediaStoreRepository: MediaStoreRepository,
        private val settingsRepository: SettingsRepository,
        private val aiPhotoProcessor: AiPhotoProcessor
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ViewerViewModel(
                recordId = recordId,
                photoHistoryRepository = photoHistoryRepository,
                mediaStoreRepository = mediaStoreRepository,
                settingsRepository = settingsRepository,
                aiPhotoProcessor = aiPhotoProcessor
            ) as T
        }
    }
}
