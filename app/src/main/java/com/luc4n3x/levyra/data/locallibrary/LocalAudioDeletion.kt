package com.luc4n3x.levyra.data.locallibrary

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.luc4n3x.levyra.data.local.LocalMediaEntity

internal fun isLocalAudioDeleteUri(raw: String, volume: String, id: Long): Boolean {
    if (id <= 0 || volume.isBlank() || volume.any { !it.isLetterOrDigit() && it != '_' && it != '-' }) return false
    return raw == "content://media/$volume/audio/media/$id"
}

internal fun LocalMediaEntity.matchesDeleteTarget(expected: LocalMediaEntity): Boolean =
    available && identityKey == expected.identityKey && contentUri == expected.contentUri &&
        displayName == expected.displayName && folderKey == expected.folderKey &&
        sizeBytes == expected.sizeBytes && dateModifiedMs == expected.dateModifiedMs

internal fun deleteLocalAudio(context: Context, media: LocalMediaEntity, toTrash: Boolean): IntentSender? {
    check(isLocalAudioDeleteUri(media.contentUri, media.volumeName, media.mediaStoreId))
    val uri = Uri.parse(media.contentUri)
    val resolver = context.contentResolver
    val columns = arrayOf(MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.DISPLAY_NAME)
    resolver.query(uri, columns, null, null, null).use { cursor ->
        check(cursor != null && cursor.moveToFirst() && cursor.getLong(0) == media.sizeBytes &&
            cursor.getLong(1) == media.dateModifiedMs / 1_000L && cursor.getString(2) == media.displayName)
    }
    if (toTrash) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        return MediaStore.createTrashRequest(resolver, listOf(uri), true).intentSender
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        return MediaStore.createDeleteRequest(resolver, listOf(uri)).intentSender
    }
    try {
        check(resolver.delete(
            uri,
            MediaStore.Audio.Media.SIZE + " = ? AND " + MediaStore.Audio.Media.DATE_MODIFIED + " = ? AND " +
                MediaStore.Audio.Media.DISPLAY_NAME + " = ?",
            arrayOf(media.sizeBytes.toString(), (media.dateModifiedMs / 1_000L).toString(), media.displayName)
        ) == 1)
    } catch (error: SecurityException) {
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && error is RecoverableSecurityException) {
            return error.userAction.actionIntent.intentSender
        }
        throw error
    }
    return null
}
