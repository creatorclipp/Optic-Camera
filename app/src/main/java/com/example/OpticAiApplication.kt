package com.example

import android.app.Application
import com.example.ai.AiPhotoProcessor
import com.example.ai.ComputationalEnhancer
import com.example.ai.FaceAndSegmentationAnalyzer
import com.example.ai.OnnxInferenceRunner
import com.example.ai.OnnxModelManager
import com.example.data.local.OpticDatabase
import com.example.data.local.PhotoHistoryRepository
import com.example.data.media.MediaStoreRepository
import com.example.data.settings.SettingsRepository

class OpticAiApplication : Application() {

    lateinit var database: OpticDatabase
        private set
    lateinit var photoHistoryRepository: PhotoHistoryRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var mediaStoreRepository: MediaStoreRepository
        private set
    lateinit var onnxModelManager: OnnxModelManager
        private set
    lateinit var aiPhotoProcessor: AiPhotoProcessor
        private set

    override fun onCreate() {
        super.onCreate()
        database = OpticDatabase.getInstance(this)
        photoHistoryRepository = PhotoHistoryRepository(database.photoRecordDao())
        settingsRepository = SettingsRepository(this)
        mediaStoreRepository = MediaStoreRepository(this)
        onnxModelManager = OnnxModelManager(this)
        aiPhotoProcessor = AiPhotoProcessor(
            context = this,
            mediaStoreRepository = mediaStoreRepository,
            onnxModelManager = onnxModelManager,
            onnxInferenceRunner = OnnxInferenceRunner(),
            faceAndSegAnalyzer = FaceAndSegmentationAnalyzer(),
            computationalEnhancer = ComputationalEnhancer()
        )
    }
}
