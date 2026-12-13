package com.luc4n3x.levyra.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.luc4n3x.levyra.data.locallibrary.LocalArtworkProcessor
import java.io.File
import java.io.IOException
import timber.log.Timber

private const val HOME_COVER_DIRECTORY = "home_cover"
private const val HOME_COVER_FILE_PREFIX = "cover_"
private const val HOME_COVER_FILE_SUFFIX = ".jpg"
private const val HOME_COVER_MAX_EDGE_PX = 1280
private const val HOME_COVER_JPEG_QUALITY = 90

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
            if (!directory.isDirectory && !directory.mkdirs()) return null
            val target = File(directory, "$HOME_COVER_FILE_PREFIX${System.currentTimeMillis()}$HOME_COVER_FILE_SUFFIX")
            val temp = File(directory, "${target.name}.tmp")
            temp.outputStream().use { stream ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, HOME_COVER_JPEG_QUALITY, stream)) {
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
        } catch (error: Throwable) {
            Timber.w(error, "Failed to persist custom home cover")
            return null
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    fun clear() {
        directory.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(HOME_COVER_FILE_PREFIX) }
            .forEach { it.delete() }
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
