package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.feature.recognition.AudioFingerprint
import com.luc4n3x.levyra.feature.recognition.AudioPreprocessor
import com.luc4n3x.levyra.feature.recognition.MusicRecognitionController
import kotlin.math.roundToInt

internal class LocalRecognitionClip {
    private var rate = 0
    private var pcm = ShortArray(0)
    private var size = 0

    fun accept(samples: FloatArray, frames: Int, sampleRate: Int) {
        require(sampleRate in 8000..192000 && frames in 0..samples.size / 2)
        if (rate == 0) {
            rate = sampleRate
            pcm = ShortArray(rate * SECONDS)
        }
        require(rate == sampleRate)
        repeat(minOf(frames, pcm.size - size)) { frame ->
            val mono = (samples[2 * frame] + samples[2 * frame + 1]) * 0.5f
            pcm[size++] = (mono.coerceIn(-1f, 1f) * Short.MAX_VALUE).roundToInt().toShort()
        }
    }

    fun finish(): AudioFingerprint? {
        if (rate == 0 || size < rate * 4) return null
        val target = MusicRecognitionController.DEFAULT_TARGET_SAMPLE_RATE_HZ
        val samples = AudioPreprocessor.resampleMono(if (size == pcm.size) pcm else pcm.copyOf(size), rate, target)
        return AudioFingerprint(samples, target, samples.size * 1000L / target)
    }

    companion object {
        const val SECONDS = 12
    }
}
