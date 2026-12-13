package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.data.CustomLyricsParse
import com.luc4n3x.levyra.data.CustomLyricsParser
import com.luc4n3x.levyra.domain.LyricLine
import java.io.File
import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalSidecarLyricsTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun siblingLrcNameStripsLastExtensionSafely() {
        assertEquals("01 - Track.lrc", siblingLrcFileName("01 - Track.flac"))
        assertEquals("song.v2.lrc", siblingLrcFileName("/storage/emulated/0/Music/song.v2.mp3"))
        assertEquals("NoExt.lrc", siblingLrcFileName("NoExt"))
        assertEquals("", siblingLrcFileName(".hidden"))
        assertEquals("", siblingLrcFileName("   "))
    }

    @Test
    fun decodeHandlesUtf8BomUtf16AndRejectsOversizedPayloads() {
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "[00:05.00]Hola mundo".toByteArray(Charsets.UTF_8)
        assertEquals("[00:05.00]Hola mundo", decodeSidecarLrcBytes(utf8Bom))

        val utf16Le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "[00:10.50]Line".toByteArray(Charset.forName("UTF-16LE"))
        assertEquals("[00:10.50]Line", decodeSidecarLrcBytes(utf16Le))

        assertNull(decodeSidecarLrcBytes(ByteArray(0)))
        assertNull(decodeSidecarLrcBytes(ByteArray(MAX_LOCAL_LRC_BYTES + 1) { 'a'.code.toByte() }))
    }

    @Test
    fun readSiblingLrcReadsMatchingFileAndParsesSyncedTimestamps() {
        val dir = tempFolder.newFolder("album")
        val audio = File(dir, "01 Midnight.flac").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        File(dir, "01 Midnight.LRC").writeText("[00:01.00]First line\n[00:04.50]Second line", Charsets.UTF_8)

        val raw = readSiblingLrcFromFile(audio)
        assertNotNull(raw)
        val parsed = CustomLyricsParser.parse(raw!!) as? CustomLyricsParse.Valid
        assertNotNull(parsed)
        assertTrue(parsed!!.synced)
        assertEquals(2, parsed.lines.size)
        assertEquals("First line", parsed.lines[0].text)
        assertEquals(1_000L, parsed.lines[0].startMs)
    }

    @Test
    fun readSiblingLrcReturnsNullWhenMissingOrTooLarge() {
        val dir = tempFolder.newFolder("missing")
        val audio = File(dir, "Track.mp3").apply { writeBytes(byteArrayOf(1)) }
        assertNull(readSiblingLrcFromFile(audio))

        val hugeLrc = File(dir, "Track.lrc")
        hugeLrc.writeBytes(ByteArray(MAX_LOCAL_LRC_BYTES + 16) { 'x'.code.toByte() })
        assertNull(readSiblingLrcFromFile(audio))
    }

    @Test
    fun formatAndWriteSiblingLrcRoundTripsCleanly() {
        val dir = tempFolder.newFolder("write")
        val audio = File(dir, "02 Aurora.flac").apply { writeBytes(byteArrayOf(1, 2)) }
        val formatted = formatLyricsAsLrc(
            lines = listOf(
                LyricLine(startMs = 1_050L, endMs = 4_000L, text = "Line one"),
                LyricLine(startMs = 65_200L, endMs = 70_000L, text = "Line two")
            ),
            synced = true,
            title = "Aurora",
            artist = "Artist"
        )
        assertTrue(formatted.contains("[ti:Aurora]"))
        assertTrue(formatted.contains("[00:01.05]Line one"))
        assertTrue(formatted.contains("[01:05.20]Line two"))

        val savedName = writeSiblingLrcToFile(audio, formatted)
        assertEquals("02 Aurora.lrc", savedName)
        val restored = readSiblingLrcFromFile(audio)
        assertNotNull(restored)
        val parsed = CustomLyricsParser.parse(restored!!) as? CustomLyricsParse.Valid
        assertNotNull(parsed)
        assertTrue(parsed!!.synced)
        assertEquals(2, parsed.lines.size)
        assertEquals(65_200L, parsed.lines[1].startMs)
    }
}
