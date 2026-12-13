package com.luc4n3x.levyra.data.playlistimport

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistParserTest {
    private fun localMedia(
        id: Long,
        relativePath: String,
        displayName: String,
        title: String,
        artist: String,
        durationMs: Long = 200_000L
    ): LocalMediaEntity {
        val fullPath = "/storage/emulated/0/${relativePath.trimEnd('/')}/$displayName"
        return LocalMediaEntity(
            id = id,
            identityKey = "id-$id",
            contentUri = "content://media/external/audio/media/$id",
            volumeName = "external_primary",
            mediaStoreId = id,
            filePath = fullPath,
            relativePath = relativePath,
            displayName = displayName,
            folderKey = relativePath.lowercase(),
            folderName = relativePath.trimEnd('/').substringAfterLast('/'),
            title = title,
            artist = artist,
            album = "Album $id",
            albumArtist = artist,
            genre = "Rock",
            composer = "",
            lyricist = "",
            comment = "",
            copyright = "",
            customTags = "",
            fullTagSearchText = "",
            year = 2025,
            trackNumber = id.toInt(),
            discNumber = 1,
            durationMs = durationMs,
            mimeType = "audio/flac",
            bitrate = 900_000,
            sizeBytes = 10_000_000L,
            dateAddedMs = 1L,
            dateModifiedMs = 1L,
            albumId = id,
            albumKey = "alb-$id",
            artistKey = "art-$id",
            contentFingerprint = "fp-$id",
            levyraTrackId = "",
            isLevyraDownload = false,
            available = true,
            missingSince = 0L,
            lastSeenAt = 1L
        )
    }

    @Test
    fun parseExtractsPlaylistNameExtinfMetadataAndStripsBom() {
        val raw = "\uFEFF#EXTM3U\n" +
            "#PLAYLIST:Gimnasio 2026\n" +
            "#EXTINF:215,Daft Punk - Harder Better\n" +
            "Music\\Electro\\01 Harder Better.mp3\n" +
            "#EXTINF:180,Solo Track\n" +
            "file:///storage/emulated/0/Music/Solo%20Track.flac\n"

        val draft = parseLocalM3u(raw, "fallback.m3u8")
        assertEquals("Gimnasio 2026", draft.name)
        assertFalse(draft.truncated)
        assertEquals(2, draft.entries.size)
        assertEquals("Daft Punk", draft.entries[0].extinfArtist)
        assertEquals("Harder Better", draft.entries[0].extinfTitle)
        assertEquals(215, draft.entries[0].durationSec)
        assertEquals("", draft.entries[1].extinfArtist)
        assertEquals("Solo Track", draft.entries[1].extinfTitle)
    }

    @Test
    fun matchResolvesPathsUrlEncodingDuplicatesExtinfAndSkipsUnmatched() {
        val trackA = localMedia(1L, "Music/Rock/", "01 Intro.mp3", "Intro Rock", "Band A")
        val trackB = localMedia(2L, "Music/Pop/", "01 Intro.mp3", "Intro Pop", "Band B")
        val trackC = localMedia(3L, "Music/Electro/", "Harder Better.flac", "Harder Better", "Daft Punk", 224_000L)
        val entities = listOf(trackA, trackB, trackC)
        val mediaByUri = entities.associateBy { it.contentUri }
        val songs = entities.map { it.toLocalTrack() }

        val raw = """
            #EXTM3U
            Music\Pop\01 Intro.mp3
            file:///storage/emulated/0/Music/Rock/01%20Intro.mp3
            #EXTINF:224,Daft Punk - Harder Better
            C:\Users\OldPC\DifferentFolder\MovedFile.mp3
            https://example.com/remote-only.mp3
            Music\Pop\01 Intro.mp3
        """.trimIndent()

        val draft = parseLocalM3u(raw, "My Mix.m3u8")
        assertEquals("My Mix", draft.name)

        val result = matchLocalM3uEntries(draft, mediaByUri, songs)
        assertEquals(5, result.totalEntries)
        assertEquals(1, result.unmatchedCount)
        assertEquals(listOf("local:id-2", "local:id-1", "local:id-3"), result.matchedTracks.map { it.id })
    }

    @Test
    fun parserCapsEntriesAtMaximumLimit() {
        val huge = buildString {
            append("#EXTM3U\n")
            repeat(MAX_LOCAL_M3U_ENTRIES + 25) { idx ->
                append("song_$idx.mp3\n")
            }
        }
        val draft = parseLocalM3u(huge, "big.m3u")
        assertTrue(draft.truncated)
        assertEquals(MAX_LOCAL_M3U_ENTRIES, draft.entries.size)
    }
}
