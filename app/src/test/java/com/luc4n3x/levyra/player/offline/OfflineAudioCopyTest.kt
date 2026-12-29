package com.luc4n3x.levyra.player.offline

import java.io.File
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineAudioCopyTest {
    @get:Rule val files = TemporaryFolder()

    @Test
    fun duplicateDetectionChecksBytesAcrossBlocksAndRespectsCancellation() {
        val original = ByteArray(140_003) { it.toByte() }
        val track = files.newFile("music.flac").apply { writeBytes(original) }
        assertTrue(track.matchesDeviceAudio(original.inputStream(), EmptyCoroutineContext))
        val other = original.copyOf().apply { this[lastIndex] = 5 }
        assertFalse(track.matchesDeviceAudio(other.inputStream(), EmptyCoroutineContext))
        assertFalse(track.matchesDeviceAudio(original.copyOf(100).inputStream(), EmptyCoroutineContext))
        assertFalse(track.matchesDeviceAudio((original + 1.toByte()).inputStream(), EmptyCoroutineContext))
        assertThrows(CancellationException::class.java) {
            track.matchesDeviceAudio(original.inputStream(), Job().apply { cancel() })
        }
        assertArrayEquals(original, track.readBytes())
    }

    @Test
    fun onlyOffersKnownPrivateAudioFormats() {
        val folder = "file:///data/user/0/app/files/offline_audio"
        listOf("m4a", "mp3", "aac", "wav", "ogg", "opus", "webm", "flac").forEach {
            assertTrue(canSaveOfflineAudio("$folder/test.$it"))
        }
        listOf(
            "https://example.invalid/files/offline_audio/song.mp3", "content://media/external/audio/media/7",
            "file:///storage/emulated/0/Music/song.flac", "$folder/../other.mp3",
            "$folder/part.mp3.part", "$folder/%2e%2e%2fsong.mp3", "$folder/opaque.data"
        ).forEach { assertFalse(it, canSaveOfflineAudio(it)) }
    }

    @Test
    fun copiesAllBytesAndKeepsThePrivateFileAndExistingDestination() {
        val store = OfflineAudioStore(files.newFolder("files"))
        val source = File(store.audioDirectory.apply { mkdirs() }, "test.mp3")
        val bytes = ByteArray(1024 * 1024 + 17) { it.toByte() }
        source.writeBytes(bytes)
        val dir = files.newFolder("Music")
        val existing = File(dir, "Track.mp3").apply { writeText("existing") }
        val audio = store.deviceCopySource(source.toURI().toString(), bytes.size.toLong())
        val copy = audio.copyToMusicDirectory(dir, existing.name, EmptyCoroutineContext)
        assertEquals("Track (2).mp3", copy.name)
        assertArrayEquals(bytes, copy.readBytes())
        assertArrayEquals(bytes, source.readBytes())
        assertEquals("existing", existing.readText())
    }

    @Test
    fun refusesMissingChangedAndForeignSources() {
        val store = OfflineAudioStore(files.newFolder("files"))
        val source = File(store.audioDirectory.apply { mkdirs() }, "test.mp3")
        val uri = source.toURI().toString()
        assertThrows(IllegalArgumentException::class.java) { store.deviceCopySource(uri, 3) }
        source.writeBytes(byteArrayOf(1, 2, 3))
        assertThrows(IllegalStateException::class.java) { store.deviceCopySource(uri, 4) }
        val other = OfflineAudioStore(files.newFolder("other", "files"))
        assertThrows(IllegalArgumentException::class.java) { other.deviceCopySource(uri, 3) }
    }

    @Test
    fun cancellationAndEmptyFilesLeaveNoPartialCopy() {
        val source = files.newFile("private.flac")
        val dir = files.newFolder("public")
        assertThrows(IOException::class.java) {
            source.copyToMusicDirectory(dir, "track.flac", EmptyCoroutineContext)
        }
        source.writeBytes(byteArrayOf(4, 5, 6))
        assertThrows(CancellationException::class.java) {
            source.copyToMusicDirectory(dir, "track.flac", Job().apply { cancel() })
        }
        assertTrue(dir.listFiles()!!.isEmpty())
        assertEquals(3L, source.length())
    }
}
