package com.luc4n3x.levyra.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.luc4n3x.levyra.feature.audio.LevyraAudioOutputRoute
import com.luc4n3x.levyra.player.offline.work.DownloadWindow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.sin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoomTest {
    @Test fun wifiPrimingRespectsDeviceLimitsAndOptIn() {
        fun allowed(
            enabled: Boolean = true,
            wifi: Boolean = true,
            validated: Boolean = true,
            unmetered: Boolean = true,
            speed: Int = 20_000,
            interactive: Boolean = true,
            constrained: Boolean = false,
            video: Boolean = false
        ) = canPrimeOnWifi(enabled, wifi, validated, unmetered, speed, interactive, constrained, video)

        assertTrue(allowed())
        assertFalse(allowed(enabled = false))
        assertFalse(allowed(wifi = false))
        assertFalse(allowed(validated = false))
        assertFalse(allowed(unmetered = false))
        assertFalse(allowed(speed = 19_999))
        assertFalse(allowed(interactive = false))
        assertFalse(allowed(constrained = true))
        assertFalse(allowed(video = true))
    }

    private val headset = LevyraAudioOutputRoute("wireless", "Audio", 8, true, 14)

    @After
    fun cleanup() {
        Boom.routeChanged(null)
    }

    @Test
    fun newInstallDoesNotAmplifyAndStaleConsentCannotCrossDevices() {
        Boom.routeChanged(headset)
        val first = checkNotNull(Boom.session.value.output)
        assertNull(Boom.session.value.active)
        Boom.activate(first, BoomProfile(percent = 180))
        assertEquals(180, Boom.session.value.active?.percent)
        Boom.routeChanged(headset.copy(deviceId = 99))
        assertNull(Boom.session.value.active)
        Boom.routeChanged(headset)
        Boom.activate(first, BoomProfile(percent = 200))
        assertNull(Boom.session.value.active)
        val current = checkNotNull(Boom.session.value.output)
        Boom.stop()
        Boom.activate(current, BoomProfile(percent = 200))
        assertNull(Boom.session.value.active)
    }

    @Test
    fun confirmedTonalClashesSoftenTransitionsAndUncertainKeysKeepExistingPlans() {
        val c = com.luc4n3x.levyra.automix.analysis.MusicalKey(0, false, .91f)
        val clash = c.copy(pitchClass = 6)
        val curve = floatArrayOf(.61f)
        val soft = djIntensity(120.0, 121.0, curve, curve, c, clash)
        assertEquals(com.luc4n3x.levyra.automix.plan.MixIntensity.SUBTLE, soft)
        assertNull(djIntensity(120.0, 128.0, curve, curve, c, clash))
        assertEquals(
            djIntensity(120.0, 121.0, curve, curve),
            djIntensity(120.0, 121.0, curve, curve, c, clash.copy(confidence = .1f))
        )
    }

    @Test
    fun profileRoundTripAndCorruptionBounds() {
        val original = BoomProfile(175, true, -1, 2, 3, 40, -34, 77, List(20) { it % 7 })
        assertEquals(original, BoomProfile.decode(original.encode()))
        assertEquals(BoomProfile(), BoomProfile.decode("1,2,invalid"))
        assertEquals(200, BoomProfile.decode(original.copy(percent = 900).encode()).percent)
        assertEquals(20, boomFrequencies.size)
    }

    @Test
    fun quietMaterialRampsToDoubleAndHonorsBalance() {
        val processor = BoomDsp(48000, 2)
        processor.select(BoomProfile(200, balance = -50))
        val pcm = floatArrayOf(0.1f, 0.1f)
        processor.frame(pcm, 0)
        assertTrue(pcm[0] < 0.101f)
        repeat(25000) {
            pcm.fill(0.1f)
            processor.frame(pcm, 0)
        }
        assertEquals(0.2f, pcm[0], 1e-5f)
        assertEquals(0.1f, pcm[1], 1e-5f)
        processor.select(null)
        pcm.fill(0.1f)
        processor.frame(pcm, 0)
        assertEquals(0.1f, pcm[0], 0f)
    }

    @Test
    fun automaticGainRecedesOnLoudPassagesAndAllFiltersStayFinite() {
        val processor = BoomDsp(44100, 2)
        processor.select(BoomProfile(200, true, bands = List(20) { if (it % 2 == 0) -4 else 4 }))
        val pcm = FloatArray(2)
        repeat(44100) {
            pcm.fill(0.01f)
            processor.frame(pcm, 0)
        }
        assertTrue(processor.gain > 1.9f)
        repeat(44100) {
            pcm.fill(sin(it * 0.33).toFloat())
            processor.frame(pcm, 0)
            assertTrue(pcm.all(Float::isFinite))
        }
        assertTrue(processor.gain < 1.15f)
    }

    @Test
    fun limiterProtectsEvenWhenRegularLimiterIsOff() {
        Boom.routeChanged(headset)
        Boom.activate(checkNotNull(Boom.session.value.output), BoomProfile(200))
        val processor = TruePeakLimiterAudioProcessor(useBoom = true).apply {
            enabled = false
            configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        }
        val input = ByteBuffer.allocateDirect(48000 * 8).order(ByteOrder.LITTLE_ENDIAN)
        repeat(48000) {
            val y = (sin(0.11 * it) * 0.94).toFloat()
            input.putFloat(y).putFloat(y)
        }
        input.flip()
        processor.queueInput(input)
        val pcm = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        var loudest = 0f
        while (pcm.hasRemaining()) loudest = maxOf(loudest, abs(pcm.float))
        assertTrue("peak $loudest", loudest in 0.75f..0.91f)
        assertTrue(processor.currentGain < 0.6f)
    }

    @Test
    fun limiterProtectsSingleFramePeaksDuringDrainAndDoesNotChangeTheOtherChannelRatio() {
        Boom.routeChanged(headset)
        Boom.activate(checkNotNull(Boom.session.value.output), BoomProfile(200))
        val processor = TruePeakLimiterAudioProcessor(useBoom = true).apply {
            enabled = false
            configure(AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        }
        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN)
        input.putShort(32766).putShort(16383).flip()
        processor.queueInput(input)
        processor.queueEndOfStream()
        val output = processor.output.order(ByteOrder.LITTLE_ENDIAN)
        val left = output.short.toInt()
        val right = output.short.toInt()
        assertTrue(left in 1..29205)
        assertTrue(abs(2 * right - left) <= 1)
    }

    @Test
    fun acousticSignatureMatchesGainChangeButRejectsOtherAudioAndSilence() {
        fun signature(seed: Int, gain: Float): AudioSignature {
            val random = kotlin.random.Random(seed)
            val collector = FingerprintCollector()
            repeat(130) {
                val amplitude = random.nextFloat() * gain
                val frequency = 0.01 + random.nextDouble() * 1.8
                val frames = FloatArray(1600) { (sin(it.div(2) * frequency) * amplitude).toFloat() }
                collector.accept(frames, 800, 8000)
            }
            return checkNotNull(collector.finish())
        }
        val a = signature(13, .52f)
        assertTrue(a.matches(signature(13, .91f)))
        assertFalse(a.matches(signature(15, .52f)))
        val silence = signature(13, 0f)
        assertFalse(silence.matches(silence))
    }

    @Test
    fun downloadSchedulePreservesImmediateJobsAndRollsOverMidnight() {
        val now = ZonedDateTime.parse("2026-10-04T23:30:00Z")
        assertEquals(0L, DownloadWindow.delayMs(-1, now))
        assertEquals(0L, DownloadWindow.delayMs(23, now))
        assertEquals(90L * 60000, DownloadWindow.delayMs(1, now))
    }
}
