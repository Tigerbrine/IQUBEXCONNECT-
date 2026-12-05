package com.example.ble

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.net.Uri
import com.example.model.ClusterImageTarget
import com.example.model.ClusterResolutionPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class PreparedClusterImage(
    val localFilePath: String,
    val compressedBytes: ByteArray,
    val width: Int,
    val height: Int,
    val quality: Int
)

/**
 * Decodes, center-crops, scales, and JPEG-compresses images picked via Android Photo Picker
 * to match the iQube TFT cluster resolution before chunked BLE transfer.
 */
object ClusterImageEncoder {

    suspend fun prepareImageFromUri(
        context: Context,
        uri: Uri,
        target: ClusterImageTarget,
        preset: ClusterResolutionPreset,
        quality: Int = 78
    ): Result<PreparedClusterImage> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            // First decode bounds only to prevent OOM on high-MP gallery photos
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: error("Unable to open selected image")

            val srcW = boundsOpts.outWidth.coerceAtLeast(1)
            val srcH = boundsOpts.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while ((srcW / sampleSize) > preset.width * 2 && (srcH / sampleSize) > preset.height * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Failed to decode image")

            val croppedScaled = centerCropScale(decoded, preset.width, preset.height)
            if (croppedScaled != decoded) {
                decoded.recycle()
            }

            val outStream = ByteArrayOutputStream()
            val clampedQuality = quality.coerceIn(30, 95)
            croppedScaled.compress(Bitmap.CompressFormat.JPEG, clampedQuality, outStream)
            val compressedBytes = outStream.toByteArray()

            // Persist local app-private preview so it survives restarts without storage permissions
            val filename = when (target) {
                ClusterImageTarget.WALLPAPER -> "cluster_wallpaper_preview.jpg"
                ClusterImageTarget.WELCOME_PHOTO -> "cluster_welcome_preview.jpg"
            }
            val localFile = File(context.filesDir, filename)
            FileOutputStream(localFile).use { fos ->
                fos.write(compressedBytes)
            }
            croppedScaled.recycle()

            PreparedClusterImage(
                localFilePath = localFile.absolutePath,
                compressedBytes = compressedBytes,
                width = preset.width,
                height = preset.height,
                quality = clampedQuality
            )
        }
    }

    suspend fun loadPreparedFileBytes(
        filePath: String,
        preset: ClusterResolutionPreset,
        quality: Int
    ): Result<PreparedClusterImage> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            require(file.exists()) { "Selected image file not found" }
            val decoded = BitmapFactory.decodeFile(file.absolutePath)
                ?: error("Unable to decode saved preview")
            val scaled = centerCropScale(decoded, preset.width, preset.height)
            if (scaled != decoded) decoded.recycle()

            val outStream = ByteArrayOutputStream()
            val clampedQuality = quality.coerceIn(30, 95)
            scaled.compress(Bitmap.CompressFormat.JPEG, clampedQuality, outStream)
            scaled.recycle()

            PreparedClusterImage(
                localFilePath = filePath,
                compressedBytes = outStream.toByteArray(),
                width = preset.width,
                height = preset.height,
                quality = clampedQuality
            )
        }
    }

    private fun centerCropScale(src: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val srcAspect = src.width.toFloat() / src.height.toFloat()
        val dstAspect = targetWidth.toFloat() / targetHeight.toFloat()

        val cropRect = if (srcAspect > dstAspect) {
            val newW = (src.height * dstAspect).toInt().coerceAtMost(src.width)
            val left = (src.width - newW) / 2
            Rect(left, 0, left + newW, src.height)
        } else {
            val newH = (src.width / dstAspect).toInt().coerceAtMost(src.height)
            val top = (src.height - newH) / 2
            Rect(0, top, src.width, top + newH)
        }

        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(src, cropRect, Rect(0, 0, targetWidth, targetHeight), null)
        return output
    }
}
