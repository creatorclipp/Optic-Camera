package com.example.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PhotoHistoryRepository
import com.example.data.media.MediaStoreRepository
import com.example.domain.model.GalleryCategory
import com.example.domain.model.PhotoRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val selectedCategory: GalleryCategory = GalleryCategory.ALL,
    val photos: List<PhotoRecord> = emptyList(),
    val totalCount: Int = 0
)

class GalleryViewModel(
    private val photoHistoryRepository: PhotoHistoryRepository,
    private val mediaStoreRepository: MediaStoreRepository
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(GalleryCategory.ALL)

    val uiState: StateFlow<GalleryUiState> = combine(
        photoHistoryRepository.observeRecords(),
        selectedCategory
    ) { records, category ->
        val filtered = when (category) {
            GalleryCategory.ALL -> records
            GalleryCategory.ENHANCED -> records.filter { it.isEnhanced }
            GalleryCategory.ORIGINAL -> records.filter { it.originalUri != null }
            GalleryCategory.PORTRAIT -> records.filter { it.isPortrait }
            GalleryCategory.RECENT -> records.take(24)
        }
        GalleryUiState(
            selectedCategory = category,
            photos = filtered,
            totalCount = records.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GalleryUiState())

    fun selectCategory(category: GalleryCategory) {
        selectedCategory.value = category
    }

    fun deleteRecord(record: PhotoRecord) {
        viewModelScope.launch {
            mediaStoreRepository.deleteUri(record.enhancedUri)
            if (record.originalUri != record.enhancedUri) {
                mediaStoreRepository.deleteUri(record.originalUri)
            }
            photoHistoryRepository.deleteRecord(record.id)
        }
    }

    class Factory(
        private val photoHistoryRepository: PhotoHistoryRepository,
        private val mediaStoreRepository: MediaStoreRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GalleryViewModel(photoHistoryRepository, mediaStoreRepository) as T
        }
    }
}
