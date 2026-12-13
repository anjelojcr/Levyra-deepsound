package com.luc4n3x.levyra.data.locallibrary

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.luc4n3x.levyra.data.local.LocalMediaDao
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

internal const val LOCAL_SIDECAR_LRC_PROVIDER = "local_lrc"
internal const val MAX_LOCAL_LRC_BYTES = 512 * 1024

internal fun siblingLrcBaseName(fileName: String): String {
    val clean = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
    if (clean.isBlank() || clean.startsWith('.') && clean.indexOf('.', 1) < 0) return ""
    val dot = clean.lastIndexOf('.')
    val base = if (dot > 0) clean.substring(0, dot) else clean
    return base.trim()
}

internal fun siblingLrcFileName(audioFileName: String): String {
    val base = siblingLrcBaseName(audioFileName)
    return if (base.isBlank()) "" else "$base.lrc"
}

internal fun decodeSidecarLrcBytes(bytes: ByteArray): String? {
    if (bytes.isEmpty() || bytes.size > MAX_LOCAL_LRC_BYTES) return null
    val decoded = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte() -> String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16LE"))
        bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte() -> String(bytes, 2, bytes.size - 2, Charset.forName("UTF-16BE"))
        else -> String(bytes, Charsets.UTF_8)
    }
    return decoded.replace("\u0000", "").takeIf { it.isNotBlank() }
}

internal fun readBoundedStreamBytes(input: InputStream, maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

internal fun readSiblingLrcFromFile(audioFile: File): String? {
    val parent = audioFile.parentFile ?: return null
    val targetName = siblingLrcFileName(audioFile.name)
    if (targetName.isBlank()) return null
    val direct = File(parent, targetName)
    val candidate = when {
        direct.isFile && direct.canRead() -> direct
        else -> parent.listFiles().orEmpty().firstOrNull { file ->
            file.isFile && file.canRead() && file.name.equals(targetName, ignoreCase = true)
        }
    } ?: return null
    val canonicalParent = runCatching { parent.canonicalFile }.getOrNull() ?: return null
    val canonicalCandidate = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
    if (canonicalCandidate.parentFile != canonicalParent) return null
    val length = canonicalCandidate.length()
    if (length <= 0L || length > MAX_LOCAL_LRC_BYTES.toLong()) return null
    val bytes = runCatching {
        canonicalCandidate.inputStream().use { readBoundedStreamBytes(it, MAX_LOCAL_LRC_BYTES) }
    }.getOrNull() ?: return null
    return decodeSidecarLrcBytes(bytes)
}

internal suspend fun loadLocalSidecarLrc(
    context: Context,
    localMediaDao: LocalMediaDao,
    mediaUri: String,
    localIdentityKey: String = ""
): String? = withContext(Dispatchers.IO) {
    val cleanUri = mediaUri.trim()
    val cleanIdentity = localIdentityKey.trim()
    if (cleanUri.isBlank() && cleanIdentity.isBlank()) return@withContext null
    if (cleanUri.startsWith("file://", ignoreCase = true)) {
        val path = Uri.parse(cleanUri).path ?: return@withContext null
        return@withContext readSiblingLrcFromFile(File(path))
    }
    val entity = runCatching {
        when {
            cleanUri.isNotBlank() && isLocalPlaybackUri(cleanUri) ->
                localMediaDao.byContentUri(cleanUri)
                    ?: cleanIdentity.takeIf(String::isNotBlank)?.let { localMediaDao.byIdentityKey(it) }
            cleanIdentity.isNotBlank() -> localMediaDao.byIdentityKey(cleanIdentity)
            else -> null
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.d(error, "Local media lookup failed for sidecar lyrics")
    }.getOrNull() ?: return@withContext null
    if (entity.filePath.isNotBlank()) {
        readSiblingLrcFromFile(File(entity.filePath))?.let { return@withContext it }
    }
    queryMediaStoreSiblingLrc(context, entity)
}

private fun queryMediaStoreSiblingLrc(context: Context, entity: LocalMediaEntity): String? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    val targetName = siblingLrcFileName(entity.displayName.ifBlank { entity.filePath })
    val relativePath = entity.relativePath.trim()
    if (targetName.isBlank() || relativePath.isBlank()) return null
    val volume = entity.volumeName.trim().ifBlank { MediaStore.VOLUME_EXTERNAL }
    val collection = runCatching { MediaStore.Files.getContentUri(volume) }.getOrNull() ?: return null
    val projection = arrayOf(
        MediaStore.Files.FileColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.SIZE
    )
    val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
    val selectionArgs = arrayOf(relativePath)
    return runCatching {
        context.contentResolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(1).orEmpty()
                if (!displayName.equals(targetName, ignoreCase = true)) continue
                val size = cursor.getLong(2)
                if (size > MAX_LOCAL_LRC_BYTES.toLong()) return@use null
                val lrcUri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                return@use context.contentResolver.openInputStream(lrcUri)?.use { stream ->
                    readBoundedStreamBytes(stream, MAX_LOCAL_LRC_BYTES)?.let(::decodeSidecarLrcBytes)
                }
            }
            null
        }
    }.onFailure { error ->
        Timber.d(error, "MediaStore sibling LRC lookup failed")
    }.getOrNull()
}
