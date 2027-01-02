package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DjMusicTest {
    private val song = Track(
        id = "track", title = "Azul", artist = "Órbita", album = "Viaje", durationMs = 150000L,
        streamUrl = "", videoUrl = "", thumbnailUrl = "", largeThumbnailUrl = "", source = "test",
        moodTags = emptySet(), energy = 50, vocal = 50, replayScore = 50, cacheScore = 0, accentStart = 0, accentEnd = 0
    )
    private val local = song.copy(id = "device", streamUrl = "content://media/external/audio/media/31")
    private val other = song.copy(id = "other", title = song.artist, artist = "Nube")
    private val access = DjMusicAccess(
        search = { _, _ -> listOf(other, song, song) },
        download = { error("A search must never start a download") },
        saved = setOf("saved"), running = setOf("busy"), progress = emptyMap()
    )
    private val library = AssistantLibraryContext(
        other, emptyList(), listOf(local), emptyMap(), emptyList(), listOf(other), emptyList(), "es", music = access
    )

    @Test
    fun explicitCommandsSupportAccentsAndRespectExistingPlaybackControls() {
        assertEquals(DjRequest(DjVerb.Find, "Órbita", artist = true), djRequest("Búscame canciones de Órbita", null, false))
        assertEquals(DjRequest(DjVerb.Download, "Órbita", 10, artist = true),
            djRequest("Descárgame las 10 más populares de Órbita", null, false))
        assertEquals(DjRequest(DjVerb.Download, "Azul"), djRequest("Busca y descarga Azul", null, false))
        assertEquals(DjRequest(DjVerb.Download, "Órbita", artist = true),
            djRequest("Descarga canciones de este artista", song.artist, false))
        assertNull(djRequest("Baja el volumen", null, false))
        assertNull(djRequest("Pon mis favoritos", null, false))
        assertNull(djRequest("Haz un mix relajante", null, false))
    }

    @Test
    fun artistSearchDeduplicatesAndDeviceSearchDoesNotSendQueries() = runBlocking {
        val artist = checkNotNull(djRequest("busca canciones de orbita", null, false))
        assertEquals(listOf(song, local), library.djResults(artist, emptyList()))
        val deviceOnly = library.copy(music = access.copy(search = { _, _ -> error("Network requested") }))
        val request = checkNotNull(djRequest("busca orbita en mi dispositivo", null, false))
        assertEquals(listOf(local), deviceOnly.djResults(request, emptyList()))
    }

    @Test
    fun followUpsAreBoundedAndNeverChooseAnotherSongWhenAReferenceIsMissing() = runBlocking {
        val previous = listOf(song, local, other)
        suspend fun resolve(text: String) = library.djResults(checkNotNull(djRequest(text, null, true)), previous)
        assertEquals(listOf(song), resolve("pon la primera"))
        assertEquals(listOf(local), resolve("play the second"))
        assertEquals(listOf(song), resolve("descárgala"))
        assertEquals(listOf(other), resolve("descarga esta canción"))
        assertEquals(previous.take(2), resolve("descarga las 2 primeras"))
        assertTrue(resolve("descarga la 9").isEmpty())
        assertTrue(resolve("descarga este artista").isEmpty())
        assertTrue(library.djResults(checkNotNull(djRequest("pon la primera", null, false)), emptyList()).isEmpty())
        assertEquals(DJ_RESULT_LIMIT, djRequest("descarga las 99 primeras", null, true)?.count)
    }

    @Test
    fun previewExcludesStoredActiveAndDeviceTracks() {
        assertTrue(access.eligible(song))
        assertFalse(access.eligible(song.copy(id = "saved")))
        assertFalse(access.eligible(song.copy(id = "busy")))
        assertFalse(access.eligible(local))
    }
}
