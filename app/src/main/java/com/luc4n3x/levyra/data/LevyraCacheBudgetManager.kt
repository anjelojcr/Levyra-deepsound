package com.luc4n3x.levyra.data

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import com.luc4n3x.levyra.player.LevyraMediaCache
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class LevyraCacheSummary(
    val totalBytes: Long,
    val mediaCacheBytes: Long,
    val artworkCacheBytes: Long
)

internal object LevyraCacheBudgetManager {
    private val SAFE_CACHE_DIRS = listOf(
        "image_cache",
        "coil3_disk_cache",
        "motion_posters",
        "artwork_cache"
    )

    @OptIn(UnstableApi::class)
    suspend fun inspect(context: Context): LevyraCacheSummary = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val mediaBytes = LevyraMediaCache.currentOrNull()?.cacheSpace
            ?: directorySize(File(appContext.cacheDir, "levyra_media_cache"))
        val artworkBytes = SAFE_CACHE_DIRS.sumOf { name -> directorySize(File(appContext.cacheDir, name)) }
        LevyraCacheSummary(
            totalBytes = mediaBytes + artworkBytes,
            mediaCacheBytes = mediaBytes,
            artworkCacheBytes = artworkBytes
        )
    }

    @OptIn(UnstableApi::class)
    suspend fun clearNonEssential(context: Context): Long = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val before = inspect(appContext).totalBytes
        if (LevyraMediaCache.currentOrNull() != null) {
            LevyraMediaCache.clearCachedResources()
        } else {
            clearDirectoryContents(File(appContext.cacheDir, "levyra_media_cache"))
        }
        runCatching {
            val loader = SingletonImageLoader.get(appContext)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        SAFE_CACHE_DIRS.forEach { name ->
            clearDirectoryContents(File(appContext.cacheDir, name))
        }
        val after = inspect(appContext).totalBytes
        (before - after).coerceAtLeast(0L)
    }

    internal fun formatMegabytes(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
        return if (mb < 10.0) String.format(java.util.Locale.ROOT, "%.1f MB", mb) else "${mb.toInt()} MB"
    }

    private fun directorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter(File::isFile).sumOf { runCatching { it.length() }.getOrDefault(0L) }
    }

    private fun clearDirectoryContents(dir: File) {
        if (!dir.isDirectory) return
        dir.listFiles().orEmpty().forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }
}
