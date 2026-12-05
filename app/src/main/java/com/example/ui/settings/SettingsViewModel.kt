package com.example.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.OnnxModelManager
import com.example.data.local.PhotoHistoryRepository
import com.example.data.media.MediaStoreRepository
import com.example.data.settings.SettingsRepository
import com.example.domain.model.AiModelId
import com.example.domain.model.AiModelStatus
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.ImageResolutionPreset
import com.example.domain.model.ProcessingMode
import com.example.domain.model.StorageSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val mediaStoreRepository: MediaStoreRepository,
    private val photoHistoryRepository: PhotoHistoryRepository,
    private val onnxModelManager: OnnxModelManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val modelStatuses: StateFlow<List<AiModelStatus>> = onnxModelManager.modelStatuses

    private val _storageSummary = MutableStateFlow(StorageSummary())
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    init {
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch {
            val count = photoHistoryRepository.observeRecords().first().size
            _storageSummary.value = mediaStoreRepository.computeStorageSummary(count)
            onnxModelManager.refreshStatuses()
        }
    }

    fun setAiAutoEnhance(v: Boolean) = viewModelScope.launch { settingsRepository.setAiAutoEnhance(v) }
    fun setAiFaceRestoration(v: Boolean) = viewModelScope.launch { settingsRepository.setAiFaceRestoration(v) }
    fun setAiPortraitMode(v: Boolean) = viewModelScope.launch { settingsRepository.setAiPortraitMode(v) }
    fun setAutoBackgroundBlur(v: Boolean) = viewModelScope.launch { settingsRepository.setAutomaticBackgroundBlur(v) }
    fun setFaceEnhancement(v: Boolean) = viewModelScope.launch { settingsRepository.setFaceEnhancement(v) }
    fun setSaveOriginal(v: Boolean) = viewModelScope.launch { settingsRepository.setSaveOriginalPhoto(v) }
    fun setAutoSaveEnhanced(v: Boolean) = viewModelScope.launch { settingsRepository.setAutoSaveEnhancedPhoto(v) }
    fun setEnhancementQuality(q: EnhancementQuality) = viewModelScope.launch { settingsRepository.setEnhancementQuality(q) }
    fun setDefaultBlur(v: Float) = viewModelScope.launch { settingsRepository.setDefaultBlurIntensity(v) }
    fun setImageResolution(p: ImageResolutionPreset) = viewModelScope.launch { settingsRepository.setImageResolution(p) }
    fun setProcessingMode(m: ProcessingMode) = viewModelScope.launch { settingsRepository.setProcessingMode(m) }
    fun setThemeMode(t: AppThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(t) }

    fun downloadModel(modelId: AiModelId) {
        viewModelScope.launch {
            onnxModelManager.downloadModel(modelId)
            refreshStorage()
        }
    }

    fun importLocalModel(modelId: AiModelId, uri: Uri) {
        viewModelScope.launch {
            onnxModelManager.importLocalModel(modelId, uri)
            refreshStorage()
        }
    }

    fun deleteModel(modelId: AiModelId) {
        viewModelScope.launch {
            onnxModelManager.deleteModel(modelId)
            refreshStorage()
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val mediaStoreRepository: MediaStoreRepository,
        private val photoHistoryRepository: PhotoHistoryRepository,
        private val onnxModelManager: OnnxModelManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                settingsRepository = settingsRepository,
                mediaStoreRepository = mediaStoreRepository,
                photoHistoryRepository = photoHistoryRepository,
                onnxModelManager = onnxModelManager
            ) as T
        }
    }
}
