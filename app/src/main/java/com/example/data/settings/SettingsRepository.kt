package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.ImageResolutionPreset
import com.example.domain.model.ProcessingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "opticai_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AI_AUTO_ENHANCE = booleanPreferencesKey("ai_auto_enhance")
        val AI_FACE_RESTORATION = booleanPreferencesKey("ai_face_restoration")
        val AI_PORTRAIT_MODE = booleanPreferencesKey("ai_portrait_mode")
        val AUTO_BG_BLUR = booleanPreferencesKey("auto_bg_blur")
        val FACE_ENHANCEMENT = booleanPreferencesKey("face_enhancement")
        val SAVE_ORIGINAL = booleanPreferencesKey("save_original")
        val AUTO_SAVE_ENHANCED = booleanPreferencesKey("auto_save_enhanced")
        val ENHANCEMENT_QUALITY = stringPreferencesKey("enhancement_quality")
        val DEFAULT_BLUR_INTENSITY = floatPreferencesKey("default_blur_intensity")
        val IMAGE_RESOLUTION = stringPreferencesKey("image_resolution")
        val PROCESSING_MODE = stringPreferencesKey("processing_mode")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            aiAutoEnhance = prefs[Keys.AI_AUTO_ENHANCE] ?: true,
            aiFaceRestoration = prefs[Keys.AI_FACE_RESTORATION] ?: true,
            aiPortraitMode = prefs[Keys.AI_PORTRAIT_MODE] ?: true,
            automaticBackgroundBlur = prefs[Keys.AUTO_BG_BLUR] ?: true,
            faceEnhancement = prefs[Keys.FACE_ENHANCEMENT] ?: true,
            saveOriginalPhoto = prefs[Keys.SAVE_ORIGINAL] ?: true,
            autoSaveEnhancedPhoto = prefs[Keys.AUTO_SAVE_ENHANCED] ?: true,
            enhancementQuality = prefs[Keys.ENHANCEMENT_QUALITY]?.let {
                runCatching { EnhancementQuality.valueOf(it) }.getOrNull()
            } ?: EnhancementQuality.NATURAL,
            defaultBlurIntensity = prefs[Keys.DEFAULT_BLUR_INTENSITY] ?: 0.58f,
            imageResolution = prefs[Keys.IMAGE_RESOLUTION]?.let {
                runCatching { ImageResolutionPreset.valueOf(it) }.getOrNull()
            } ?: ImageResolutionPreset.STANDARD_12MP,
            processingMode = prefs[Keys.PROCESSING_MODE]?.let {
                runCatching { ProcessingMode.valueOf(it) }.getOrNull()
            } ?: ProcessingMode.AUTO_HARDWARE,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.LIQUID_OBSIDIAN
        )
    }

    suspend fun setAiAutoEnhance(enabled: Boolean) = updateBool(Keys.AI_AUTO_ENHANCE, enabled)
    suspend fun setAiFaceRestoration(enabled: Boolean) = updateBool(Keys.AI_FACE_RESTORATION, enabled)
    suspend fun setAiPortraitMode(enabled: Boolean) = updateBool(Keys.AI_PORTRAIT_MODE, enabled)
    suspend fun setAutomaticBackgroundBlur(enabled: Boolean) = updateBool(Keys.AUTO_BG_BLUR, enabled)
    suspend fun setFaceEnhancement(enabled: Boolean) = updateBool(Keys.FACE_ENHANCEMENT, enabled)
    suspend fun setSaveOriginalPhoto(enabled: Boolean) = updateBool(Keys.SAVE_ORIGINAL, enabled)
    suspend fun setAutoSaveEnhancedPhoto(enabled: Boolean) = updateBool(Keys.AUTO_SAVE_ENHANCED, enabled)

    suspend fun setEnhancementQuality(quality: EnhancementQuality) {
        context.settingsDataStore.edit { it[Keys.ENHANCEMENT_QUALITY] = quality.name }
    }

    suspend fun setDefaultBlurIntensity(value: Float) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_BLUR_INTENSITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setImageResolution(preset: ImageResolutionPreset) {
        context.settingsDataStore.edit { it[Keys.IMAGE_RESOLUTION] = preset.name }
    }

    suspend fun setProcessingMode(mode: ProcessingMode) {
        context.settingsDataStore.edit { it[Keys.PROCESSING_MODE] = mode.name }
    }

    suspend fun setThemeMode(theme: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = theme.name }
    }

    private suspend fun updateBool(key: Preferences.Key<Boolean>, value: Boolean) {
        context.settingsDataStore.edit { it[key] = value }
    }
}
