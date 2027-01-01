package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.automix.analysis.MusicalKey
import com.luc4n3x.levyra.automix.analysis.WindowAnalysis
import com.luc4n3x.levyra.automix.analysis.WindowFeatures
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class DjSegment(
    val energy: Int,
    val bpm: Int,
    val bass: Int,
    val vocals: Int,
    val brightness: Int,
    val key: MusicalKey?,
    val spectrum: List<Int> = emptyList()
) {
    fun encode(): String = (listOf(energy, bpm, bass, vocals, brightness,
        key?.pitchClass ?: -1, if (key?.minor == true) 1 else 0) + spectrum).joinToString(",")

    fun distance(other: DjSegment): Double {
        val rhythm = if (bpm == 0 || other.bpm == 0) 12 else minOf(
            abs(bpm - other.bpm), abs(bpm * 2 - other.bpm), abs(bpm - other.bpm * 2)
        ).coerceAtMost(45)
        val harmony = if (key != null && other.key != null) key.distanceTo(other.key) * 4 else 6
        var color = 0
        if (spectrum.size == other.spectrum.size) {
            for (i in spectrum.indices) color += abs(spectrum[i] - other.spectrum[i])
        }
        return color * 0.7 + abs(energy - other.energy) * 0.65 + rhythm + harmony +
            abs(bass - other.bass) * 0.55 + abs(vocals - other.vocals) * 0.55 + abs(brightness - other.brightness) * 7
    }

    companion object {
        fun decode(encoded: String): DjSegment? {
            val parts = encoded.split(',')
            if (parts.size != 7 && parts.size != 15) return null
            val n = parts.map { it.toIntOrNull() ?: return null }
            if (n[0] !in 0..100 || n[1] !in 0..300 || n[2] !in 0..100 || n[3] !in 0..100 ||
                n[4] !in -1..1 || n[5] !in -1..11 || n[6] !in 0..1) return null
            val key = n[5].takeIf { it >= 0 }?.let { MusicalKey(it, n[6] == 1, 1f) }
            val bands = n.drop(7)
            if (bands.any { it !in 0..100 }) return null
            return DjSegment(n[0], n[1], n[2], n[3], n[4], key, bands)
        }

        fun from(signal: SoundPrint, window: WindowAnalysis, features: WindowFeatures): DjSegment {
            val bands = DoubleArray(8)
            val bins = WindowFeatures.MEL_BINS
            for (i in features.logMel.indices) bands[(i % bins) * bands.size / bins] += features.logMel[i].toDouble()
            val total = bands.sum().coerceAtLeast(0.00001)
            val spectrum = bands.map { (100.0 * it / total).roundToInt().coerceIn(0, 100) }
            fun mean(values: FloatArray): Int = if (values.isEmpty()) 0 else
                (values.average().coerceIn(0.0, 1.0) * 100).roundToInt()
            return DjSegment(signal.energy, signal.bpm ?: 0, mean(window.bass), mean(window.vocal),
                signal.tilt, window.key?.takeIf { it.confidence >= 0.5f }, spectrum)
        }
    }
}
