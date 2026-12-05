package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photo_records")
data class PhotoRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val originalUri: String?,
    val enhancedUri: String?,
    val cameraMode: String,
    val isEnhanced: Boolean,
    val isPortrait: Boolean,
    val isVideo: Boolean = false,
    val portraitParametersJson: String? = null,
    val telemetryJson: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)
