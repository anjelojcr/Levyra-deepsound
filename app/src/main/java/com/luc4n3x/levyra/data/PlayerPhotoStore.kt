package com.luc4n3x.levyra.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.luc4n3x.levyra.data.locallibrary.LocalArtworkProcessor
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

private val photoId = longPreferencesKey("player_photo_id")
private val blur = intPreferencesKey("player_photo_blur")
private val brightness = intPreferencesKey("player_photo_brightness")
private val transparency = intPreferencesKey("player_photo_transparency")
private val photoLock = Mutex()

internal data class PlayerPhoto(
    val id: Long = 0L,
    val blurDp: Int = 0,
    val brightnessPercent: Int = 80,
    val transparencyPercent: Int = 10
) {
    val opacity get() = (100 - transparencyPercent) / 100f
    val light get() = brightnessPercent / 100f
}

internal fun playerPhoto(prefs: Preferences): PlayerPhoto = PlayerPhoto(
    id = prefs[photoId]?.coerceAtLeast(0L) ?: 0L,
    blurDp = prefs[blur]?.coerceIn(0, 32) ?: 0,
    brightnessPercent = prefs[brightness]?.coerceIn(0, 150) ?: 80,
    transparencyPercent = prefs[transparency]?.coerceIn(0, 100) ?: 10
)

internal class PlayerPhotoStore(context: Context) {
    private val app = context.applicationContext
    private val preferences = app.levyraDataStore
    private val directory by lazy { File(app.noBackupFilesDir, "player_photo") }
    val settings = preferences.data.map(::playerPhoto).distinctUntilChanged()

    suspend fun file(id: Long): File? = withContext(Dispatchers.IO) {
        File(directory, "$id.jpg").takeIf { it.isFile && it.length() > 0 }
    }

    suspend fun choose(uri: Uri) = withContext(Dispatchers.IO) {
        if (uri.scheme != "content" || uri.authority.isNullOrEmpty()) throw IOException("Invalid photo URI")
        photoLock.withLock {
            val photo = LocalArtworkProcessor(app).prepare(uri.toString()) ?: throw IOException("Invalid photo")
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Photo storage unavailable")
            val id = System.currentTimeMillis()
            val target = File(directory, "$id.jpg")
            if (!target.createNewFile()) throw IOException("Photo already exists")
            try {
                target.writeBytes(photo.bytes)
                preferences.edit { it[photoId] = id }
            } catch (failure: IOException) {
                if (!target.delete()) failure.addSuppressed(IOException("Incomplete photo"))
                throw failure
            }
            cleanExcept(target)
        }
    }

    suspend fun adjust(photo: PlayerPhoto) {
        preferences.edit {
            if (it[photoId] == photo.id) {
                it[blur] = photo.blurDp
                it[brightness] = photo.brightnessPercent
                it[transparency] = photo.transparencyPercent
            }
        }
    }

    suspend fun remove() = withContext(Dispatchers.IO) {
        photoLock.withLock {
            preferences.edit { it.remove(photoId) }
            cleanExcept(null)
        }
    }

    private fun cleanExcept(current: File?) {
        directory.listFiles()?.forEach { old ->
            if (old != current && old.extension == "jpg" && old.nameWithoutExtension.toLongOrNull() != null && !old.delete()) {
                Timber.w("Failed to remove an unused player photo")
            }
        }
    }
}
