package com.example.ai

import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

data class DetectedFaceRegion(
    val boundingBox: RectF,
    val leftEye: PointF?,
    val rightEye: PointF?,
    val noseBase: PointF?,
    val mouthBottom: PointF?
)

data class SceneAnalysisResult(
    val faces: List<DetectedFaceRegion>,
    val foregroundMask: FloatArray?, // normalized [0f..1f] per pixel in maskWidth x maskHeight
    val maskWidth: Int,
    val maskHeight: Int
)

class FaceAndSegmentationAnalyzer {

    private val faceDetector by lazy {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        FaceDetection.getClient(options)
    }

    private val selfieSegmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    suspend fun analyze(
        bitmap: Bitmap,
        runFaceDetection: Boolean,
        runSubjectSegmentation: Boolean
    ): SceneAnalysisResult = withContext(Dispatchers.Default) {
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        val faces = if (runFaceDetection) {
            detectFaces(inputImage)
        } else {
            emptyList()
        }

        var maskArray: FloatArray? = null
        var maskW = 0
        var maskH = 0
        if (runSubjectSegmentation) {
            val seg = segmentSubject(inputImage)
            if (seg != null) {
                maskArray = seg.first
                maskW = seg.second
                maskH = seg.third
            }
        }

        SceneAnalysisResult(
            faces = faces,
            foregroundMask = maskArray,
            maskWidth = maskW,
            maskHeight = maskH
        )
    }

    private suspend fun detectFaces(image: InputImage): List<DetectedFaceRegion> =
        suspendCancellableCoroutine { cont ->
            faceDetector.process(image)
                .addOnSuccessListener { faces ->
                    val mapped = faces.map { f ->
                        DetectedFaceRegion(
                            boundingBox = RectF(f.boundingBox),
                            leftEye = f.getLandmark(FaceLandmark.LEFT_EYE)?.position,
                            rightEye = f.getLandmark(FaceLandmark.RIGHT_EYE)?.position,
                            noseBase = f.getLandmark(FaceLandmark.NOSE_BASE)?.position,
                            mouthBottom = f.getLandmark(FaceLandmark.MOUTH_BOTTOM)?.position
                        )
                    }
                    if (cont.isActive) cont.resume(mapped)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
        }

    private suspend fun segmentSubject(image: InputImage): Triple<FloatArray, Int, Int>? =
        suspendCancellableCoroutine { cont ->
            selfieSegmenter.process(image)
                .addOnSuccessListener { mask ->
                    val buffer = mask.buffer
                    buffer.rewind()
                    val floatBuf = buffer.asFloatBuffer()
                    val arr = FloatArray(floatBuf.remaining())
                    floatBuf.get(arr)
                    if (cont.isActive) cont.resume(Triple(arr, mask.width, mask.height))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }
}
