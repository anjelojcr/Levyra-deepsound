package com.luc4n3x.levyra.player

import android.content.Context
import android.net.Uri
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.domain.Track
import java.io.IOException
import kotlin.math.ln
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class FingerprintCollector {
    private var sum = 0.0
    private var transient = 0.0
    private var previous = 0f
    private var count = 0
    private var index = 0
    private val power = FloatArray(300)
    private val color = FloatArray(300)

    fun accept(samples: FloatArray, frames: Int, rate: Int) {
        val period = (rate / 10).coerceAtLeast(1)
        for (frame in 0 until frames) {
            if (index == power.size) break
            val mono = (samples[frame * 2] + samples[frame * 2 + 1]) * 0.5f
            sum += mono * mono
            val change = mono - previous
            transient += change * change
            previous = mono
            if (++count < period) continue
            power[index] = ln(1e-9 + sum / count).toFloat()
            color[index] = ln(1e-8 + transient / (1e-8 + sum)).toFloat()
            count = 0
            sum = 0.0
            transient = 0.0
            index++
        }
    }

    fun finish(): AudioSignature? = if (index < 75) null else AudioSignature(power.copyOf(index), color.copyOf(index))
}

internal class AudioSignature(private val power: FloatArray, private val color: FloatArray) {
    fun matches(other: AudioSignature): Boolean {
        for (shift in -18..18) {
            if (correlation(power, other.power, shift) > 0.91 && correlation(color, other.color, shift) > 0.84) return true
        }
        return false
    }

    private fun correlation(a: FloatArray, b: FloatArray, shift: Int): Double {
        val start = maxOf(0, -shift)
        val end = minOf(a.size, b.size - shift)
        val n = end - start
        if (n < 70 || n * 5 < maxOf(a.size, b.size) * 4) return 0.0
        var x = 0.0
        var y = 0.0
        var xx = 0.0
        var xy = 0.0
        var yy = 0.0
        for (i in start until end) {
            val u = a[i].toDouble()
            val v = b[i + shift].toDouble()
            x += u
            y += v
            xx += u * u
            xy += u * v
            yy += v * v
        }
        val vx = xx - x * x / n
        val vy = yy - y * y / n
        if (vx < n * 0.01 || vy < n * 0.01) return 0.0
        return (xy - x * y / n) / sqrt(vx * vy)
    }
}

internal data class AudioTwin(val first: Track, val second: Track, val firstKbps: Long?, val secondKbps: Long?)
internal data class TwinScan(val pairs: List<AudioTwin>, val checked: Int, val total: Int, val unreadable: Int)

internal fun fingerprintCandidates(tracks: List<Track>): List<Track> {
    val local = tracks.asSequence().filter { isLocalPlaybackUri(it.streamUrl) && it.durationMs >= 12000L }
        .distinctBy { it.streamUrl }.sortedBy { it.durationMs }.toList()
    return local.filterIndexed { i, song ->
        (i > 0 && song.durationMs - local[i - 1].durationMs <= 3000L) ||
            (i < local.lastIndex && local[i + 1].durationMs - song.durationMs <= 3000L)
    }
}

internal suspend fun scanAudioTwins(context: Context, tracks: List<Track>, publish: (TwinScan) -> Unit) =
    withContext(Dispatchers.Default) {
        val candidates = fingerprintCandidates(tracks)
        val window = ArrayDeque<Pair<Track, AudioSignature>>()
        val matches = mutableListOf<AudioTwin>()
        var failed = 0
        publish(TwinScan(emptyList(), 0, candidates.size, 0))
        for ((index, track) in candidates.withIndex()) {
            ensureActive()
            while (window.isNotEmpty() && (window.size >= 96 || track.durationMs - window.first().first.durationMs > 3000)) {
                window.removeFirst()
            }
            val signature = LocalSound.fingerprint(context, track)
            if (signature != null) {
                val match = window.firstOrNull { signature.matches(it.second) }?.first
                if (match != null) {
                    matches.add(AudioTwin(match, track, estimateKbps(context, match), estimateKbps(context, track)))
                } else window.addLast(track to signature)
            } else failed++
            publish(TwinScan(matches.toList(), index + 1, candidates.size, failed))
            if (matches.size >= 50) break
        }
    }

private suspend fun estimateKbps(context: Context, track: Track): Long? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openAssetFileDescriptor(Uri.parse(track.streamUrl), "r")?.use {
            it.length.takeIf { n -> n > 0L }?.let { bytes -> bytes * 8L / track.durationMs }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }
}
