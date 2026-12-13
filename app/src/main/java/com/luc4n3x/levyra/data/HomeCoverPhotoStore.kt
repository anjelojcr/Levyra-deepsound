package com.luc4n3x.levyra.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.luc4n3x.levyra.data.locallibrary.LocalArtworkProcessor
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

private const val HOME_COVER_DIRECTORY = "home_cover"
private const val HOME_COVER_FILE_PREFIX = "cover_"
private const val HOME_COVER_FILE_SUFFIX = ".jpg"
private const val HOME_COVER_MAX_EDGE_PX = 1280
private const val HOME_COVER_DECODE_PX = 2048
private const val HOME_COVER_JPEG_QUALITY = 90
private const val MAX_HOME_COVER_SOURCE_BYTES = 32L * 1024L * 1024L

internal fun homeCoverSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    val longEdge = maxOf(width, height)
    if (longEdge <= 0 || maxEdge <= 0) return 1
    var sample = 1
    while (longEdge / (sample * 2) >= maxEdge) sample *= 2
    return sample
}

internal class HomeCoverPhotoStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, HOME_COVER_DIRECTORY)

    fun save(uri: Uri): File? {
        val prepared = LocalArtworkProcessor(appContext).prepare(uri.toString()) ?: return null
        val bytes = prepared.bytes
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = homeCoverSampleSize(bounds.outWidth, bounds.outHeight, HOME_COVER_MAX_EDGE_PX)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return null
        val scaled = scaleToMaxEdge(decoded, HOME_COVER_MAX_EDGE_PX)
        try {
            return persistBitmap(scaled)
        } catch (error: Throwable) {
            Timber.w(error, "Failed to persist custom home cover")
            return null
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    suspend fun saveCropped(uri: Uri, crop: PlaylistCoverCrop): File? = withContext(Dispatchers.IO) {
        val sourceFile = File(appContext.cacheDir, "home-cover-${UUID.randomUUID()}.tmp")
        var cropped: Bitmap? = null
        var output: Bitmap? = null
        try {
            copySource(uri, sourceFile)
            val request = ImageRequest.Builder(appContext)
                .data(sourceFile)
                .size(Size(HOME_COVER_DECODE_PX, HOME_COVER_DECODE_PX))
                .allowHardware(false)
                .build()
            val result = SingletonImageLoader.get(appContext).execute(request) as? SuccessResult
                ?: return@withContext null
            val bitmap = result.image.toBitmap()
            val rect = playlistCoverCropRect(bitmap.width, bitmap.height, crop)
            val cut = Bitmap.createBitmap(bitmap, rect.left, rect.top, rect.size, rect.size)
            cropped = cut
            val targetSize = minOf(HOME_COVER_MAX_EDGE_PX, rect.size)
            val finalBitmap = if (cut.width == targetSize) {
                cut
            } else {
                Bitmap.createScaledBitmap(cut, targetSize, targetSize, true)
            }
            output = finalBitmap
            persistBitmap(finalBitmap)
        } catch (error: Throwable) {
            Timber.w(error, "Failed to persist cropped home cover")
            null
        } finally {
            if (output != null && output !== cropped) output.recycle()
            cropped?.recycle()
            sourceFile.delete()
        }
    }

    fun clear() {
        directory.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(HOME_COVER_FILE_PREFIX) }
            .forEach { it.delete() }
    }

    private fun copySource(source: Uri, target: File) {
        val input = appContext.contentResolver.openInputStream(source)
            ?: throw IOException("Unable to open selected home cover")
        input.use { sourceStream ->
            target.outputStream().buffered().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val read = sourceStream.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_HOME_COVER_SOURCE_BYTES) throw IOException("Selected image is too large")
                    output.write(buffer, 0, read)
                }
            }
        }
    }

    private fun persistBitmap(bitmap: Bitmap): File? {
        if (!directory.isDirectory && !directory.mkdirs()) return null
        val target = File(directory, "$HOME_COVER_FILE_PREFIX${System.currentTimeMillis()}$HOME_COVER_FILE_SUFFIX")
        val temp = File(directory, "${target.name}.tmp")
        temp.outputStream().use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, HOME_COVER_JPEG_QUALITY, stream)) {
                throw IOException("Failed to encode home cover")
            }
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        directory.listFiles().orEmpty()
            .filter { it.isFile && it.name != target.name && it.name.startsWith(HOME_COVER_FILE_PREFIX) }
            .forEach { it.delete() }
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longEdge.toFloat()
        val targetWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
