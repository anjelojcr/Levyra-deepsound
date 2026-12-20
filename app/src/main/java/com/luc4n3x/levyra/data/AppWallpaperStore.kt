package com.luc4n3x.levyra.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.luc4n3x.levyra.data.locallibrary.LocalArtworkProcessor
import java.io.File
import java.io.IOException
import timber.log.Timber

private const val APP_WALLPAPER_DIRECTORY = "app_wallpaper"
private const val APP_WALLPAPER_PREFIX = "wallpaper_"
private const val APP_WALLPAPER_SUFFIX = ".jpg"
private const val APP_WALLPAPER_MAX_EDGE_PX = 1600
private const val APP_WALLPAPER_JPEG_QUALITY = 84

internal class AppWallpaperStore(context: Context) {
    private val appContext = context.applicationContext
    private val directory = File(appContext.filesDir, APP_WALLPAPER_DIRECTORY)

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
                inSampleSize = homeCoverSampleSize(bounds.outWidth, bounds.outHeight, APP_WALLPAPER_MAX_EDGE_PX)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return null
        val scaled = scaleToMaxEdge(decoded, APP_WALLPAPER_MAX_EDGE_PX)
        try {
            if (!directory.isDirectory && !directory.mkdirs()) return null
            val target = File(directory, "$APP_WALLPAPER_PREFIX${System.currentTimeMillis()}$APP_WALLPAPER_SUFFIX")
            val temp = File(directory, "${target.name}.tmp")
            temp.outputStream().use { stream ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, APP_WALLPAPER_JPEG_QUALITY, stream)) {
                    throw IOException("Failed to encode app wallpaper")
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            directory.listFiles().orEmpty()
                .filter { it.isFile && it.name != target.name && it.name.startsWith(APP_WALLPAPER_PREFIX) }
                .forEach { it.delete() }
            return target.takeIf { it.isFile && it.length() > 0L }
        } catch (error: Throwable) {
            Timber.w(error, "Failed to persist app wallpaper")
            return null
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    fun clear() {
        directory.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith(APP_WALLPAPER_PREFIX) }
            .forEach { it.delete() }
    }

    private fun scaleToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / longEdge.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}
