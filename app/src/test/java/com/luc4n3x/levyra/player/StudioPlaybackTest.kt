package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.automix.plan.MixIntensity
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.StudioOptions
import com.luc4n3x.levyra.domain.TransportKey
import com.luc4n3x.levyra.ui.share.encodeStoryLoop
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPlaybackTest {
    @Test
    fun installedSettingsRemainUnchangedUntilEnabled() {
        val audio = LevyraAudioSettings(equalizerEnabled = true, preampDb = -4f)
        val options = StudioOptions()
        assertEquals(audio, studioAudio(audio, options, null))
        assertFalse(options.darkAt(23))
        assertEquals(TransportKey.entries, options.visibleControls())
        val requested = options.copy(
            enabled = setOf(StudioFeature.Clock),
            hidden = setOf(TransportKey.Shuffle, TransportKey.Play)
        ).move(3, -1)
        assertTrue(requested.darkAt(22))
        assertTrue(requested.darkAt(6))
        assertFalse(requested.darkAt(7))
        assertEquals(listOf(TransportKey.Previous, TransportKey.Next, TransportKey.Play, TransportKey.Repeat), requested.visibleControls())
    }

    @Test
    fun stereoPeaksShowSaturationAndDriveTemporaryEq() {
        val input = SignalCollector(1000L)
        assertNull(input.finish(null))
        input.accept(FloatArray(1000) { 0f }, 500, 1000)
        input.accept(FloatArray(1000) { 1f }, 500, 1000)
        val measured = checkNotNull(input.finish(115))
        assertTrue(measured.clipped)
        assertEquals(-3, measured.rmsDb)
        assertEquals(0f, measured.peaks.first(), 0f)
        assertEquals(1f, measured.peaks.last(), 0f)
        val options = StudioOptions(setOf(StudioFeature.SmartEq, StudioFeature.PeakGuard, StudioFeature.Normalize))
        val base = LevyraAudioSettings()
        val applied = studioAudio(base, options, measured)
        assertTrue(applied.preampDb <= -3f)
        assertTrue(applied.bandLevels != base.bandLevels)
        assertTrue(applied.replayGainActive)
        assertEquals(base, studioAudio(base, StudioOptions(), measured))
    }

    @Test
    fun incompatibleTransitionsAndPreloadDepth() {
        assertNull(djIntensity(125.0, 95.0, null, null))
        assertNull(djIntensity(125.0, 125.0, floatArrayOf(.92f), floatArrayOf(.1f)))
        assertEquals(MixIntensity.CLUB, djIntensity(60.0, 120.0, floatArrayOf(.52f), floatArrayOf(.45f)))
        assertEquals(3, predictiveDepth(0, 0))
        assertEquals(4, predictiveDepth(6, 4))
        assertEquals(1, predictiveDepth(6, 0))
    }

    @Test
    fun animatedCardDecodesAndChangesBetweenFrames() = runBlocking {
        val stream = ByteArrayOutputStream()
        encodeStoryLoop(stream, IntArray(160 * 260) { 0xff112244.toInt() }, 160, 260)
        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        ImageIO.createImageInputStream(stream.toByteArray().inputStream()).use {
            reader.input = it
            assertEquals(24, reader.getNumImages(true))
            assertEquals(160, reader.read(0).width)
            val a = reader.read(1)
            val b = reader.read(12)
            assertTrue((0 until a.width).any { x -> (0 until a.height).any { y -> a.getRGB(x, y) != b.getRGB(x, y) } })
            assertEquals(a.width, reader.read(23).width)
        }
        reader.dispose()
    }
}
