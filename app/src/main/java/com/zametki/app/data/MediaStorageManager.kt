package com.zametki.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class ImportedPhotoInfo(
    val path: String,
    val widthPx: Int,
    val heightPx: Int,
    val aspectRatio: Float
)

class MediaStorageManager(private val context: Context) {

    private val imagesDir: File
        get() = File(context.filesDir, "note_images").apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(context.cacheDir, "camera_capture").apply { mkdirs() }

    fun createTempCameraFile(): Pair<File, Uri> {
        val tempFile = File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    private fun openPathStream(path: String): InputStream? {
        return if (path.startsWith("file:///android_asset/")) {
            val assetRel = path.removePrefix("file:///android_asset/")
            context.assets.open(assetRel)
        } else {
            val f = File(path)
            if (f.exists()) FileInputStream(f) else null
        }
    }

    suspend fun readImageDimensions(path: String): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openPathStream(path)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            if (opts.outWidth > 0 && opts.outHeight > 0) {
                opts.outWidth to opts.outHeight
            } else {
                null
            }
        }.getOrNull()
    }

    /**
     * Copies, auto-rotates via EXIF, and downsamples an image from a content:// or file:// Uri
     * into internal app storage, returning its saved path and exact pixel aspect ratio.
     */
    suspend fun importPhotoFromUri(uri: Uri, maxDimension: Int = 1920): ImportedPhotoInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver

                val rotationDegrees = resolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (
                        exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    ) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f

                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                }

                val srcW = boundsOptions.outWidth
                val srcH = boundsOptions.outHeight
                if (srcW <= 0 || srcH <= 0) return@runCatching null

                var sampleSize = 1
                while (max(srcW / sampleSize, srcH / sampleSize) > maxDimension * 2) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return@runCatching null

                val longest = max(decoded.width, decoded.height)
                val scale = if (longest > maxDimension) {
                    maxDimension.toFloat() / longest.toFloat()
                } else {
                    1f
                }

                val finalBitmap = if (scale < 1f || rotationDegrees != 0f) {
                    val matrix = Matrix().apply {
                        if (scale < 1f) postScale(scale, scale)
                        if (rotationDegrees != 0f) postRotate(rotationDegrees)
                    }
                    Bitmap.createBitmap(
                        decoded,
                        0,
                        0,
                        decoded.width,
                        decoded.height,
                        matrix,
                        true
                    ).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }

                val outW = finalBitmap.width
                val outH = finalBitmap.height
                val ratio = (outW.toFloat() / outH.toFloat().coerceAtLeast(1f))
                    .coerceIn(0.25f, 4.0f)

                val destFile = File(imagesDir, "photo_${UUID.randomUUID()}.jpg")
                FileOutputStream(destFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    out.flush()
                }
                finalBitmap.recycle()

                ImportedPhotoInfo(
                    path = destFile.absolutePath,
                    widthPx = outW,
                    heightPx = outH,
                    aspectRatio = ratio
                )
            }.getOrNull()
        }

    /**
     * Crops the exact normalized region [normLeft, normTop, normRight, normBottom] (each in 0f..1f)
     * from [sourcePath] and writes a dedicated cover JPEG in internal app storage.
     */
    suspend fun cropCoverRegion(
        sourcePath: String,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val fullBitmap = openPathStream(sourcePath)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null

            val bmpW = fullBitmap.width
            val bmpH = fullBitmap.height
            if (bmpW <= 1 || bmpH <= 1) {
                fullBitmap.recycle()
                return@runCatching null
            }

            val safeL = normLeft.coerceIn(0f, 0.98f)
            val safeT = normTop.coerceIn(0f, 0.98f)
            val safeR = normRight.coerceIn(safeL + 0.02f, 1f)
            val safeB = normBottom.coerceIn(safeT + 0.02f, 1f)

            val x = (safeL * bmpW).roundToInt().coerceIn(0, bmpW - 1)
            val y = (safeT * bmpH).roundToInt().coerceIn(0, bmpH - 1)
            val cropW = ((safeR - safeL) * bmpW).roundToInt().coerceIn(1, bmpW - x)
            val cropH = ((safeB - safeT) * bmpH).roundToInt().coerceIn(1, bmpH - y)

            val cropped = Bitmap.createBitmap(fullBitmap, x, y, cropW, cropH)
            if (cropped !== fullBitmap) {
                fullBitmap.recycle()
            }

            val destFile = File(imagesDir, "cover_${UUID.randomUUID()}.jpg")
            FileOutputStream(destFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.JPEG, 88, out)
                out.flush()
            }
            cropped.recycle()

            destFile.absolutePath
        }.getOrNull()
    }

    suspend fun deleteLocalFileIfOwned(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        if (path.startsWith("file:///android_asset/")) return@withContext
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(context.filesDir.canonicalPath)) {
                file.delete()
            }
        }
    }
}
