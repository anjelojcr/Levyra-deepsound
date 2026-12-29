package com.luc4n3x.levyra.player.offline

import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ensureActive

internal fun File.matchesDeviceAudio(other: InputStream, context: CoroutineContext): Boolean {
    val candidate = DataInputStream(other)
    val expected = ByteArray(64 * 1024)
    val actual = ByteArray(expected.size)
    inputStream().use { source ->
        while (true) {
            context.ensureActive()
            val count = source.read(expected)
            if (count < 0) return candidate.read() < 0
            try {
                candidate.readFully(actual, 0, count)
            } catch (_: EOFException) {
                return false
            }
            if (!expected.contentEquals(actual)) return false
        }
    }
}

internal fun File.writeOfflineCopy(output: OutputStream, context: CoroutineContext) {
    val expected = length()
    var written = 0L
    inputStream().use { source ->
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            context.ensureActive()
            val read = source.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            written += read
        }
        output.flush()
    }
    if (written == 0L || written != expected) throw IOException("Incomplete audio copy")
}

internal fun File.copyToMusicDirectory(dir: File, name: String, context: CoroutineContext): File {
    require(name == File(name).name)
    val target = createUniqueFile(dir, name)
    try {
        target.outputStream().use { writeOfflineCopy(it, context) }
        context.ensureActive()
        return target
    } catch (error: Throwable) {
        try {
            Files.deleteIfExists(target.toPath())
        } catch (cleanup: IOException) {
            error.addSuppressed(cleanup)
        }
        throw error
    }
}

private fun createUniqueFile(dir: File, name: String): File {
    val base = name.substringBeforeLast('.', name)
    val ext = name.substringAfterLast('.', "")
    var candidate = File(dir, name)
    var index = 2
    while (!candidate.createNewFile()) {
        candidate = File(dir, if (ext.isBlank()) "$base ($index)" else "$base ($index).$ext")
        index++
    }
    return candidate
}
