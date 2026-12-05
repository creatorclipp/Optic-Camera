package com.example.data.media

import android.app.ActivityManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.example.domain.model.PhotoExifMetadata
import com.example.domain.model.StorageSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaStoreRepository(private val context: Context) {

    companion object {
        private const val ALBUM_RELATIVE_PATH = "Pictures/OpticAI"
        private const val VIDEO_RELATIVE_PATH = "Movies/OpticAI"
        private const val MIN_FREE_BYTES = 25L * 1024L * 1024L
    }

    fun hasSufficientStorage(): Boolean {
        return try {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes > MIN_FREE_BYTES
        } catch (_: Exception) {
            true
        }
    }

    fun createPendingImageUri(displayName: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, ALBUM_RELATIVE_PATH)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        return context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }

    fun finalizePendingImage(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            runCatching { context.contentResolver.update(uri, values, null, null) }
        }
    }

    suspend fun saveBitmapToMediaStore(
        bitmap: Bitmap,
        fileName: String,
        sourceExifUri: Uri? = null,
        quality: Int = 95
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            if (!hasSufficientStorage()) {
                throw IllegalStateException("Insufficient storage space on device")
            }
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.WIDTH, bitmap.width)
                put(MediaStore.Images.Media.HEIGHT, bitmap.height)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, ALBUM_RELATIVE_PATH)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create MediaStore image entry")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                        throw IllegalStateException("JPEG compression failed")
                    }
                } ?: throw IllegalStateException("Unable to open MediaStore output stream")

                if (sourceExifUri != null) {
                    copyExifMetadata(sourceExifUri, uri, bitmap.width, bitmap.height)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
                uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        }
    }

    suspend fun saveTempCaptureFile(bitmap: Bitmap, prefix: String): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun copyUriToPrivateOriginal(sourceUri: Uri, prefix: String = "OPTIC_ORIG"): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "originals").apply { mkdirs() }
                val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(file).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
        }

    fun buildVideoContentValues(displayName: String): ContentValues {
        return ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, VIDEO_RELATIVE_PATH)
            }
        }
    }

    suspend fun decodeOrientedBitmap(
        uri: Uri,
        maxDimension: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val safeCap = if (am?.isLowRamDevice == true) {
                minOf(maxDimension, 2048)
            } else {
                maxDimension
            }

            var inSample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / inSample > safeCap) {
                inSample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            applyExifOrientation(raw, orientation)
        }.getOrNull()
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) bitmap.recycle()
        return rotated
    }

    private fun copyExifMetadata(sourceUri: Uri, targetUri: Uri, newWidth: Int, newHeight: Int) {
        runCatching {
            val resolver = context.contentResolver
            val srcExif = resolver.openInputStream(sourceUri)?.use { ExifInterface(it) } ?: return
            resolver.openFileDescriptor(targetUri, "rw")?.use { pfd ->
                val dstExif = ExifInterface(pfd.fileDescriptor)
                val tags = listOf(
                    ExifInterface.TAG_MAKE,
                    ExifInterface.TAG_MODEL,
                    ExifInterface.TAG_ISO_SPEED_RATINGS,
                    ExifInterface.TAG_EXPOSURE_TIME,
                    ExifInterface.TAG_F_NUMBER,
                    ExifInterface.TAG_FOCAL_LENGTH,
                    ExifInterface.TAG_WHITE_BALANCE,
                    ExifInterface.TAG_DATETIME_ORIGINAL,
                    ExifInterface.TAG_DATETIME
                )
                tags.forEach { tag ->
                    srcExif.getAttribute(tag)?.let { dstExif.setAttribute(tag, it) }
                }
                dstExif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, newWidth.toString())
                dstExif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, newHeight.toString())
                dstExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                dstExif.saveAttributes()
            }
        }
    }

    suspend fun readExifMetadata(uriString: String): PhotoExifMetadata = withContext(Dispatchers.IO) {
        val uri = Uri.parse(uriString)
        var width = 0
        var height = 0
        var sizeBytes = 0L
        var mime = "image/jpeg"

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    MediaStore.MediaColumns.SIZE,
                    MediaStore.MediaColumns.WIDTH,
                    MediaStore.MediaColumns.HEIGHT,
                    MediaStore.MediaColumns.MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    val wIdx = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                    val hIdx = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                    val mIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                    if (wIdx >= 0) width = cursor.getInt(wIdx)
                    if (hIdx >= 0) height = cursor.getInt(hIdx)
                    if (mIdx >= 0) mime = cursor.getString(mIdx) ?: mime
                }
            }
        }

        var iso: String? = null
        var shutter: String? = null
        var fNum: String? = null
        var focal: String? = null
        var date: String? = null
        var model: String? = null

        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                val exp = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
                if (exp > 0.0) {
                    shutter = if (exp < 1.0) "1/${(1.0 / exp).toInt()}s" else "${String.format(Locale.US, "%.1f", exp)}s"
                }
                val f = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0)
                if (f > 0.0) fNum = "f/${String.format(Locale.US, "%.1f", f)}"
                val fl = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0)
                if (fl > 0.0) focal = "${String.format(Locale.US, "%.1f", fl)}mm"
                date = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                model = exif.getAttribute(ExifInterface.TAG_MODEL)
                if (width == 0) width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                if (height == 0) height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
            }
        }

        if (width == 0 || height == 0) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                width = opts.outWidth.coerceAtLeast(0)
                height = opts.outHeight.coerceAtLeast(0)
            }
        }

        PhotoExifMetadata(
            width = width,
            height = height,
            fileSizeBytes = sizeBytes,
            iso = iso,
            shutterSpeed = shutter,
            fNumber = fNum,
            focalLength = focal,
            dateTaken = date,
            deviceModel = model,
            mimeType = mime
        )
    }

    suspend fun deleteUri(uriString: String?): Boolean = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext false
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content" && uri.authority == "${context.packageName}.fileprovider") {
                val file = File(context.filesDir, uri.lastPathSegment ?: "")
                if (file.exists()) file.delete() else true
            } else {
                context.contentResolver.delete(uri, null, null) > 0
            }
        }.getOrDefault(false)
    }

    fun isUriAccessible(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(uriString), "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    fun createShareIntent(uriString: String, isVideo: Boolean = false): Intent {
        val uri = Uri.parse(uriString)
        return Intent(Intent.ACTION_SEND).apply {
            type = if (isVideo) "video/mp4" else "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun computeStorageSummary(photoCount: Int): StorageSummary = withContext(Dispatchers.IO) {
        val modelsDir = File(context.filesDir, "models")
        val originalsDir = File(context.filesDir, "originals")
        val modelsBytes = modelsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var galleryBytes = originalsDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

        runCatching {
            val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.SIZE)
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            } else null
            val args = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf("%OpticAI%")
            } else null
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                null
            )?.use { cursor ->
                val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                while (cursor.moveToNext()) {
                    if (sizeCol >= 0) galleryBytes += cursor.getLong(sizeCol)
                }
            }
        }

        val avail = runCatching {
            StatFs(Environment.getDataDirectory().absolutePath).availableBytes
        }.getOrDefault(0L)

        StorageSummary(
            galleryBytes = galleryBytes,
            modelsBytes = modelsBytes,
            availableBytes = avail,
            photoCount = photoCount
        )
    }

    fun generateTimestampName(prefix: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${prefix}_${stamp}.jpg"
    }
}
