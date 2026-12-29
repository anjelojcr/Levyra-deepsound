package com.luc4n3x.levyra.desktop.core.localmusic

import java.nio.file.Files
import java.nio.file.attribute.FileTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalAudioDeletionTest {
    @get:Rule val files = TemporaryFolder()

    private val folders get() = listOf(LocalFolder("library", files.root.absolutePath))

    @Test fun deletesOnlyTheSelectedUnchangedFile() {
        val target = files.newFile("target.mp3").toPath()
        val neighbor = files.newFile("neighbor.mp3").toPath()
        Files.write(target, byteArrayOf(1, 2, 3))
        val track = LocalTrack("selected", target.toString(), folderId = "library", fileSize = 3, modifiedAtMs = Files.getLastModifiedTime(target).toMillis())
        deleteLocalAudioFile(track, folders)
        assertFalse(Files.exists(target))
        assertTrue(Files.exists(neighbor))
    }

    @Test fun changedFileSurvivesAStaleConfirmation() {
        val target = files.newFile("changed.mp3").toPath()
        Files.write(target, byteArrayOf(1, 2, 3))
        val track = LocalTrack("selected", target.toString(), folderId = "library", fileSize = 3, modifiedAtMs = Files.getLastModifiedTime(target).toMillis())
        Files.setLastModifiedTime(target, FileTime.fromMillis(track.modifiedAtMs + 2000))
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(track, folders) }
        assertArrayEquals(byteArrayOf(1, 2, 3), Files.readAllBytes(target))
    }

    @Test fun refusesUnregisteredFoldersAndNonAudioFiles() {
        val target = files.newFile("audio.mp3").toPath()
        val track = LocalTrack("selected", target.toString(), "library", modifiedAtMs = Files.getLastModifiedTime(target).toMillis())
        val unrelated = LocalFolder("library", files.newFolder().absolutePath)
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(track, emptyList()) }
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(track, listOf(unrelated)) }
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(track.copy(available = false), folders) }
        val note = files.newFile("note.txt").toPath()
        val other = track.copy(path = note.toString(), modifiedAtMs = Files.getLastModifiedTime(note).toMillis())
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(other, folders) }
        assertTrue(Files.exists(note))
        assertTrue(Files.exists(target))
    }

    @Test fun refusesDirectoriesAndRelativePaths() {
        val dir = files.newFolder().toPath()
        assertThrows(IllegalStateException::class.java) { deleteLocalAudioFile(LocalTrack("dir", dir.toString(), "library"), folders) }
        assertTrue(Files.isDirectory(dir))
        assertThrows(IllegalArgumentException::class.java) { deleteLocalAudioFile(LocalTrack("relative", "song.mp3"), folders) }
    }
}
