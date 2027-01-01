package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.buildLocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.playerAlbumTracks
import com.luc4n3x.levyra.data.locallibrary.playerArtistTracks
import java.lang.management.ManagementFactory
import kotlin.system.measureNanoTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DjLibraryScaleTest {
    private fun media(i: Int) = LocalMediaEntity(
        identityKey = "$i", contentUri = "content://media/$i", volumeName = "disk", mediaStoreId = i.toLong(),
        filePath = "", relativePath = "Music/", displayName = "$i.mp3", folderKey = "music", folderName = "Music",
        title = "Canción $i", artist = "Intérprete ${i / 6}", album = "Álbum ${i / 3}", albumArtist = "",
        composer = "", lyricist = "", comment = "", copyright = "", customTags = "", fullTagSearchText = "",
        genre = "Rock", year = 2020, trackNumber = i % 3 + 1, discNumber = 1, durationMs = 180_000,
        mimeType = "audio/mpeg", bitrate = 192_000, sizeBytes = 4_300_000, dateAddedMs = 0, dateModifiedMs = 0,
        albumId = i / 3L, albumKey = "al${i / 3}", artistKey = "ar${i / 6}", contentFingerprint = "",
        levyraTrackId = "", isLevyraDownload = false, available = true, missingSince = 0, lastSeenAt = 1
    )

    @Test fun mixAndPlayerLinksInLargeLibrary() {
        val catalog = buildLocalLibraryCatalog(List(12_000, ::media))
        assertEquals(12_000, catalog.songs.size)
        val pool = catalog.songs.mapIndexed { i, track -> DjCandidate(track, i % 100, null, false, false) }
        sample("DJ") {
            val tracks = arrangeMix(pool, DjPlan(minutes = 90, unique = true), emptyList(), null, emptySet())
            assertEquals(30, tracks.size)
            assertEquals(30, tracks.map { it.artist }.distinct().size)
        }
        sample("links") {
            repeat(1000) {
                val track = catalog.songs[it * 11]
                assertTrue(track in catalog.playerAlbumTracks(track, track.album))
                assertTrue(track in catalog.playerArtistTracks(track, track.artist))
            }
        }
    }

    private fun sample(label: String, run: () -> Unit) {
        val bean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
        val thread = Thread.currentThread().id
        fun allocated() = bean?.takeIf { it.isThreadAllocatedMemoryEnabled }?.getThreadAllocatedBytes(thread) ?: 0L
        repeat(3) { run() }
        val samples = List(7) {
            val start = allocated()
            measureNanoTime(run) to (allocated() - start)
        }
        println("$label median ns=${samples.map { it.first }.sorted()[3]} bytes=${samples.map { it.second }.sorted()[3]}")
    }
}
