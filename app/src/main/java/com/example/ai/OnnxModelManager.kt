package com.example.ai

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.domain.model.AiModelId
import com.example.domain.model.AiModelStatus
import com.example.domain.model.ProcessingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class OnnxModelManager(private val context: Context) {

    private val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _modelStatuses = MutableStateFlow<List<AiModelStatus>>(emptyList())
    val modelStatuses: StateFlow<List<AiModelStatus>> = _modelStatuses.asStateFlow()

    init {
        refreshStatuses()
    }

    fun getEnvironment(): OrtEnvironment = env

    fun refreshStatuses() {
        val currentMap = _modelStatuses.value.associateBy { it.spec }
        _modelStatuses.value = AiModelId.entries.map { spec ->
            val file = modelFile(spec)
            val existing = currentMap[spec]
            val valid = file.exists() && file.length() > 1024L
            AiModelStatus(
                spec = spec,
                isInstalled = valid,
                fileSizeBytes = if (valid) file.length() else 0L,
                isDownloading = existing?.isDownloading == true,
                downloadProgress = existing?.downloadProgress ?: 0f,
                statusMessage = existing?.statusMessage ?: if (valid) "Ready on device" else "Optional download"
            )
        }
    }

    fun isModelAvailable(modelId: AiModelId): Boolean {
        val file = modelFile(modelId)
        return file.exists() && file.length() > 1024L
    }

    fun openSession(
        modelId: AiModelId,
        processingMode: ProcessingMode
    ): Pair<OrtSession, Boolean>? {
        val file = modelFile(modelId)
        if (!file.exists() || file.length() <= 1024L) return null

        // Try hardware NNAPI first if requested
        if (processingMode != ProcessingMode.ON_DEVICE_CPU) {
            val nnapiSession = runCatching {
                val opts = OrtSession.SessionOptions().apply {
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                    setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
                    addNnapi()
                }
                env.createSession(file.absolutePath, opts)
            }.getOrNull()
            if (nnapiSession != null) {
                return nnapiSession to true
            }
        }

        // CPU/XNNPACK deterministic fallback
        return runCatching {
            val opts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
            }
            env.createSession(file.absolutePath, opts) to false
        }.onFailure {
            Log.e("OnnxModelManager", "Failed to load ONNX model ${modelId.fileName}", it)
        }.getOrNull()
    }

    suspend fun downloadModel(modelId: AiModelId): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isNetworkAvailable()) {
            updateStatus(modelId, isDownloading = false, progress = 0f, message = "Internet unavailable")
            return@withContext Result.failure(IllegalStateException("No internet connection available"))
        }

        val target = modelFile(modelId)
        val temp = File(modelsDir, "${modelId.fileName}.tmp")
        updateStatus(modelId, isDownloading = true, progress = 0.02f, message = "Connecting securely via HTTPS...")

        runCatching {
            val request = Request.Builder().url(modelId.downloadUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IllegalStateException("Empty response body")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(temp).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val progress = if (totalBytes > 0) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                            } else {
                                0.5f
                            }
                            updateStatus(
                                modelId = modelId,
                                isDownloading = true,
                                progress = progress,
                                message = "Downloading ${downloaded / (1024 * 1024)} MB..."
                            )
                        }
                    }
                }
            }

            if (temp.length() < 100_000L) {
                temp.delete()
                throw IllegalStateException("Downloaded ONNX file appears incomplete")
            }

            // Validate session parses cleanly before finalizing
            val testSession = OrtSession.SessionOptions().use { opts ->
                env.createSession(temp.absolutePath, opts)
            }
            testSession.close()

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            refreshStatuses()
            updateStatus(modelId, isDownloading = false, progress = 1f, message = "Installed & verified")
        }.onFailure { err ->
            temp.delete()
            updateStatus(
                modelId = modelId,
                isDownloading = false,
                progress = 0f,
                message = err.localizedMessage ?: "Download failed"
            )
        }
    }

    suspend fun importLocalModel(modelId: AiModelId, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val target = modelFile(modelId)
        val temp = File(modelsDir, "${modelId.fileName}.import.tmp")
        updateStatus(modelId, isDownloading = true, progress = 0.3f, message = "Validating ONNX graph...")

        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot read selected file")

            OrtSession.SessionOptions().use { opts ->
                env.createSession(temp.absolutePath, opts).close()
            }

            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            refreshStatuses()
            updateStatus(modelId, isDownloading = false, progress = 1f, message = "Imported & verified")
        }.onFailure { err ->
            temp.delete()
            updateStatus(
                modelId = modelId,
                isDownloading = false,
                progress = 0f,
                message = err.localizedMessage ?: "Invalid ONNX model file"
            )
        }
    }

    suspend fun deleteModel(modelId: AiModelId) = withContext(Dispatchers.IO) {
        modelFile(modelId).delete()
        refreshStatuses()
    }

    private fun modelFile(modelId: AiModelId): File = File(modelsDir, modelId.fileName)

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun updateStatus(
        modelId: AiModelId,
        isDownloading: Boolean,
        progress: Float,
        message: String
    ) {
        _modelStatuses.update { list ->
            list.map { item ->
                if (item.spec == modelId) {
                    item.copy(
                        isDownloading = isDownloading,
                        downloadProgress = progress,
                        statusMessage = message
                    )
                } else {
                    item
                }
            }
        }
    }
}
