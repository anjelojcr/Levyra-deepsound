package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DeviceDownloadCopyTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun keepsBothFilesAndTheOfflineRecord() = runBlocking {
        val source = files.newFile("track.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val destination = files.newFolder("Music").toPath()
        val record = DownloadRecord(
            "id", Track("id", "Title", "Artist", videoUrl = ""), DownloadStatus.COMPLETED,
            filePath = source.absolutePath, bytesDownloaded = source.length()
        )
        val first = record.saveToDevice(files.root.toPath(), destination)
        val second = record.saveToDevice(files.root.toPath(), destination)
        assertEquals("track.m4a", first.fileName.toString())
        assertEquals("track (2).m4a", second.fileName.toString())
        assertArrayEquals(source.readBytes(), first.toFile().readBytes())
        assertArrayEquals(source.readBytes(), second.toFile().readBytes())
        assertTrue(record.isPlayable)
    }

    @Test fun refusesIncompleteAndForeignFiles() {
        val source = files.newFile("track.mp3").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val destination = files.newFolder("Music").toPath()
        val record = DownloadRecord(
            "id", Track("id", "Title", "Artist", videoUrl = ""), DownloadStatus.COMPLETED,
            filePath = source.absolutePath, bytesDownloaded = source.length()
        )
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { record.copy(status = DownloadStatus.DOWNLOADING).saveToDevice(files.root.toPath(), destination) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { record.saveToDevice(destination, destination) }
        }
        assertThrows(IllegalStateException::class.java) {
            runBlocking { record.copy(bytesDownloaded = 8).saveToDevice(files.root.toPath(), destination) }
        }
        assertTrue(destination.toFile().listFiles()!!.isEmpty())
    }
}
