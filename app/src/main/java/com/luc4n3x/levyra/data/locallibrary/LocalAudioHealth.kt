package com.luc4n3x.levyra.data.locallibrary

import android.content.ContentUris
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class TrashedAudio(val uri: Uri, val name: String)

@RequiresApi(Build.VERSION_CODES.R)
internal fun trashedAudio(context: Context): List<TrashedAudio> {
    val columns = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.VOLUME_NAME)
    val query = Bundle().apply { putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY) }
    return checkNotNull(context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, query, null)).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                val collection = MediaStore.Audio.Media.getContentUri(cursor.getString(2))
                add(TrashedAudio(ContentUris.withAppendedId(collection, cursor.getLong(0)), cursor.getString(1).orEmpty()))
            }
        }
    }
}

internal suspend fun unreadableAudio(context: Context, rows: Collection<LocalMediaEntity>): List<String> =
    rows.filter { row ->
        currentCoroutineContext().ensureActive()
        isLocalAudioDeleteUri(row.contentUri, row.volumeName, row.mediaStoreId) && !hasAudioSample(context, row.contentUri)
    }.map { it.displayName }

private fun hasAudioSample(context: Context, uri: String): Boolean {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(context, Uri.parse(uri), null)
        val audio = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return false
        extractor.selectTrack(audio)
        extractor.sampleTime >= 0
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        false
    } catch (_: RuntimeException) {
        false
    } finally {
        extractor.release()
    }
}
