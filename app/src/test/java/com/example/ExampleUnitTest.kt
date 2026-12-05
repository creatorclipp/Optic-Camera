package com.example

import com.example.domain.model.AiModelId
import com.example.domain.model.AppSettings
import com.example.domain.model.AppThemeMode
import com.example.domain.model.CameraMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.HdrModeOption
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingTelemetry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `default settings enable AI Auto Enhance with Natural quality and Liquid Obsidian theme`() {
        val defaults = AppSettings()
        assertTrue(defaults.aiAutoEnhance)
        assertTrue(defaults.aiFaceRestoration)
        assertTrue(defaults.aiPortraitMode)
        assertTrue(defaults.saveOriginalPhoto)
        assertTrue(defaults.autoSaveEnhancedPhoto)
        assertEquals(EnhancementQuality.NATURAL, defaults.enhancementQuality)
        assertEquals(AppThemeMode.LIQUID_OBSIDIAN, defaults.themeMode)
    }

    @Test
    fun `camera modes strictly contain only PHOTO and PORTRAIT`() {
        assertEquals(
            listOf(CameraMode.PHOTO, CameraMode.PORTRAIT),
            CameraMode.entries
        )
    }

    @Test
    fun `hdr modes support AUTO ON and OFF`() {
        assertEquals(
            listOf(HdrModeOption.AUTO, HdrModeOption.ON, HdrModeOption.OFF),
            HdrModeOption.entries
        )
    }

    @Test
    fun `portrait parameters and telemetry roundtrip cleanly through kotlinx serialization`() {
        val json = Json { ignoreUnknownKeys = true }
        val params = PortraitParameters(
            blurIntensity = 0.75f,
            bokehStrength = 0.80f,
            lightingMode = PortraitLightingMode.REMBRANDT,
            lightingIntensity = 0.6f,
            backgroundStyle = PortraitBackgroundStyle.STUDIO_WARM
        )
        val decodedParams = json.decodeFromString<PortraitParameters>(json.encodeToString(params))
        assertEquals(params, decodedParams)

        val telemetry = ProcessingTelemetry(
            engineSummary = "Real-ESRGAN ONNX + GFPGAN ONNX",
            usedOnnxSuperResolution = true,
            usedOnnxFaceRestoration = true,
            facesDetected = 2,
            processingTimeMs = 2450L
        )
        val decodedTelemetry = json.decodeFromString<ProcessingTelemetry>(json.encodeToString(telemetry))
        assertEquals(telemetry, decodedTelemetry)
    }

    @Test
    fun `onnx model specs use secure https urls`() {
        AiModelId.entries.forEach { model ->
            assertTrue(model.downloadUrl.startsWith("https://"))
            assertTrue(model.fileName.endsWith(".onnx"))
        }
    }
}
