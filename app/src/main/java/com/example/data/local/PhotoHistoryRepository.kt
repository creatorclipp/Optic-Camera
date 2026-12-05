package com.example.data.local

import com.example.domain.model.CameraMode
import com.example.domain.model.PhotoRecord
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingTelemetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PhotoHistoryRepository(private val dao: PhotoRecordDao) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeRecords(): Flow<List<PhotoRecord>> =
        dao.observeAll().map { list -> list.mapNotNull { it.toDomain() } }

    suspend fun getById(id: Long): PhotoRecord? = dao.getById(id)?.toDomain()

    suspend fun findByUri(uri: String): PhotoRecord? = dao.findByUri(uri)?.toDomain()

    suspend fun saveRecord(
        title: String,
        originalUri: String?,
        enhancedUri: String?,
        cameraMode: CameraMode,
        isEnhanced: Boolean,
        isPortrait: Boolean,
        isVideo: Boolean = false,
        portraitParameters: PortraitParameters? = null,
        telemetry: ProcessingTelemetry? = null
    ): Long {
        val entity = PhotoRecordEntity(
            title = title,
            originalUri = originalUri,
            enhancedUri = enhancedUri,
            cameraMode = cameraMode.name,
            isEnhanced = isEnhanced,
            isPortrait = isPortrait,
            isVideo = isVideo,
            portraitParametersJson = portraitParameters?.let { json.encodeToString(it) },
            telemetryJson = telemetry?.let { json.encodeToString(it) }
        )
        return dao.insert(entity)
    }

    suspend fun updateEnhancedResult(
        recordId: Long,
        enhancedUri: String,
        portraitParameters: PortraitParameters?,
        telemetry: ProcessingTelemetry?
    ) {
        val existing = dao.getById(recordId) ?: return
        dao.update(
            existing.copy(
                enhancedUri = enhancedUri,
                isEnhanced = true,
                portraitParametersJson = portraitParameters?.let { json.encodeToString(it) }
                    ?: existing.portraitParametersJson,
                telemetryJson = telemetry?.let { json.encodeToString(it) }
                    ?: existing.telemetryJson
            )
        )
    }

    suspend fun deleteRecord(id: Long) {
        dao.deleteById(id)
    }

    private fun PhotoRecordEntity.toDomain(): PhotoRecord? {
        val display = enhancedUri ?: originalUri ?: return null
        val mode = runCatching { CameraMode.valueOf(cameraMode) }.getOrDefault(CameraMode.PHOTO)
        val portrait = portraitParametersJson?.let {
            runCatching { json.decodeFromString<PortraitParameters>(it) }.getOrNull()
        }
        val telemetry = telemetryJson?.let {
            runCatching { json.decodeFromString<ProcessingTelemetry>(it) }.getOrNull()
        }
        return PhotoRecord(
            id = id,
            displayUri = display,
            originalUri = originalUri,
            enhancedUri = enhancedUri,
            cameraMode = mode,
            isEnhanced = isEnhanced,
            isPortrait = isPortrait,
            isVideo = isVideo,
            createdAtMillis = createdAtMillis,
            portraitParameters = portrait,
            telemetry = telemetry,
            title = title
        )
    }
}
