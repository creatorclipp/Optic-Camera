package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ComputationalEnhancer
import com.example.ai.DetectedFaceRegion
import com.example.data.local.OpticDatabase
import com.example.data.local.PhotoHistoryRepository
import com.example.domain.model.CameraMode
import com.example.domain.model.EnhancementQuality
import com.example.domain.model.PortraitBackgroundStyle
import com.example.domain.model.PortraitLightingMode
import com.example.domain.model.PortraitParameters
import com.example.domain.model.ProcessingTelemetry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `read string from context returns OpticAI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("OpticAI", appName)
    }

    @Test
    fun `photo history repository persists and retrieves paired records`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, OpticDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = PhotoHistoryRepository(db.photoRecordDao())

        val id = repo.saveRecord(
            title = "Portrait_Test",
            originalUri = "content://media/external/images/media/1",
            enhancedUri = "content://media/external/images/media/2",
            cameraMode = CameraMode.PORTRAIT,
            isEnhanced = true,
            isPortrait = true,
            portraitParameters = PortraitParameters(
                blurIntensity = 0.72f,
                lightingMode = PortraitLightingMode.STUDIO_KEY,
                backgroundStyle = PortraitBackgroundStyle.SOFT_BOKEH
            ),
            telemetry = ProcessingTelemetry(
                engineSummary = "ML Kit Segmentation + Computational HDR+",
                facesDetected = 1,
                processingTimeMs = 1420L
            )
        )

        val fetched = repo.getById(id)
        assertNotNull(fetched)
        assertEquals(true, fetched?.isPortrait)
        assertEquals(0.72f, fetched?.portraitParameters?.blurIntensity ?: 0f, 0.01f)
        assertEquals(1, repo.observeRecords().first().size)
        db.close()
    }

    @Test
    fun `computational enhancer preserves dimensions and renders portrait bokeh`() {
        val enhancer = ComputationalEnhancer()
        val source = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        for (y in 0 until 128) {
            for (x in 0 until 128) {
                val shade = ((x + y) / 2).coerceIn(20, 220)
                source.setPixel(x, y, Color.rgb(shade, (shade * 0.9f).toInt(), (shade * 0.8f).toInt()))
            }
        }

        val fakeFace = DetectedFaceRegion(
            boundingBox = RectF(40f, 30f, 88f, 84f),
            leftEye = android.graphics.PointF(54f, 52f),
            rightEye = android.graphics.PointF(74f, 52f),
            noseBase = android.graphics.PointF(64f, 64f),
            mouthBottom = android.graphics.PointF(64f, 75f)
        )

        val enhanced = enhancer.enhancePhoto(
            source = source,
            quality = EnhancementQuality.BALANCED,
            cameraMode = CameraMode.PORTRAIT,
            faces = listOf(fakeFace),
            enhanceFaceDetails = true
        )
        assertEquals(128, enhanced.width)
        assertEquals(128, enhanced.height)

        val mask = FloatArray(32 * 32) { idx ->
            val mx = idx % 32
            val my = idx / 32
            if (mx in 10..22 && my in 8..28) 1f else 0f
        }

        val portrait = enhancer.renderPortraitEffects(
            enhancedForeground = enhanced,
            mask = mask,
            maskWidth = 32,
            maskHeight = 32,
            faces = listOf(fakeFace),
            params = PortraitParameters(
                blurIntensity = 0.65f,
                bokehStrength = 0.7f,
                lightingMode = PortraitLightingMode.REMBRANDT,
                backgroundStyle = PortraitBackgroundStyle.NATURAL_BLUR
            ),
            customBackground = null
        )
        assertEquals(128, portrait.width)
        assertEquals(128, portrait.height)
        assertTrue(portrait.getPixel(64, 64) != 0)

        source.recycle()
        enhanced.recycle()
        portrait.recycle()
    }
}
