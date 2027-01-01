@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.luc4n3x.levyra.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.luc4n3x.levyra.automix.analysis.FeatureExtractor
import com.luc4n3x.levyra.automix.analysis.MusicalKey
import com.luc4n3x.levyra.automix.analysis.TrackAnalyzer
import com.luc4n3x.levyra.automix.plan.MixIntensity
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.ReplayGainMode
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.StudioOptions
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.recognition.AudioFingerprint
import com.luc4n3x.levyra.player.automix.AutoMixPcmDecoder
import java.io.IOException
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

internal data class SoundPrint(
    val peaks: FloatArray,
    val bpm: Int?,
    val energy: Int,
    val rmsDb: Int,
    val clipped: Boolean,
    val tilt: Int
)

internal class SignalCollector(private val durationMs: Long) {
    private val peaks = FloatArray(160)
    private var framesSeen = 0L
    private var sum = 0.0
    private var high = 0.0
    private var last = 0f
    private var saturating = 0
    private var clipped = false

    fun accept(samples: FloatArray, frames: Int, rate: Int) {
        val expected = (durationMs * rate / 1000).coerceAtLeast(1L)
        for (i in 0 until frames) {
            val left = samples[2 * i]
            val right = samples[2 * i + 1]
            val peak = maxOf(abs(left), abs(right))
            val bin = (framesSeen * peaks.size / expected).toInt().coerceAtMost(peaks.lastIndex)
            peaks[bin] = maxOf(peaks[bin], peak.coerceAtMost(1f))
            sum += (left * left + right * right) * 0.5
            val diff = left - last
            high += diff * diff
            last = left
            saturating = if (peak >= 0.9999f) saturating + 1 else 0
            if (saturating >= 3) clipped = true
            framesSeen++
        }
    }

    fun finish(bpm: Int?): SoundPrint? {
        if (framesSeen == 0L || !sum.isFinite()) return null
        val db = (10 * log10((sum / framesSeen).coerceAtLeast(1e-10))).roundToInt()
        val tilt = when {
            db < -55 -> 0
            high < sum * 0.025 -> 1
            high > sum * 0.15 -> -1
            else -> 0
        }
        return SoundPrint(peaks, bpm, ((db + 42) * 3).coerceIn(0, 100), db, clipped, tilt)
    }
}

internal object LocalSound {
    private val entries = LinkedHashMap<Pair<String, Long>, SoundPrint>(64, 0.75f, true)
    private val decoderLock = Mutex()
    val active = MutableStateFlow<Pair<String, SoundPrint>?>(null)

    fun cached(track: Track) = synchronized(entries) { entries[track.streamUrl to track.durationMs] }
    fun trim() = synchronized(entries) { entries.clear() }

    suspend fun djSegment(context: Context, track: Track, offset: Long): DjSegment? = withContext(Dispatchers.Default) {
        if (!isLocalPlaybackUri(track.streamUrl) || track.durationMs < 6000L) return@withContext null
        val start = offset.coerceIn(0L, (track.durationMs - 18_000L).coerceAtLeast(0L))
        val end = minOf(start + 18_000L, track.durationMs)
        decoderLock.withLock {
            val collector = SignalCollector(end - start)
            var extractor: FeatureExtractor? = null
            try {
                withTimeoutOrNull(15_000L) {
                    AutoMixPcmDecoder(context, DefaultMediaSourceFactory(context))
                        .decode(MediaItem.fromUri(track.streamUrl), start, end) { pcm, frames, rate, _ ->
                            collector.accept(pcm, frames, rate)
                            val features = extractor ?: FeatureExtractor(rate, 2, 18.0).also { extractor = it }
                            features.accept(pcm, frames)
                        }
                    val features = extractor?.finish()?.takeIf { it.frames >= 500 } ?: return@withTimeoutOrNull null
                    val window = TrackAnalyzer.analyzeWindow(features, 0.0, null).analysis
                    val bpm = window.grid?.bpm?.takeIf { it in 30.0..300.0 }?.roundToInt()
                    val signal = collector.finish(bpm)?.takeIf { it.rmsDb > -55 } ?: return@withTimeoutOrNull null
                    DjSegment.from(signal, window, features)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                Timber.w("DJ excerpt unavailable (%s)", failure.javaClass.simpleName)
                null
            } catch (failure: RuntimeException) {
                Timber.w("DJ excerpt decoding failed (%s)", failure.javaClass.simpleName)
                null
            }
        }
    }

    suspend fun recognitionClip(context: Context, track: Track): AudioFingerprint? = withContext(Dispatchers.Default) {
        if (!isLocalPlaybackUri(track.streamUrl)) return@withContext null
        val length = LocalRecognitionClip.SECONDS * 1000L
        val start = minOf(20_000L, track.durationMs / 4, (track.durationMs - length).coerceAtLeast(0L)).coerceAtLeast(0L)
        decoderLock.withLock {
            withTimeoutOrNull(20_000L) {
                val clip = LocalRecognitionClip()
                AutoMixPcmDecoder(context, DefaultMediaSourceFactory(context))
                    .decode(MediaItem.fromUri(track.streamUrl), start, start + length) { pcm, frames, rate, _ ->
                        clip.accept(pcm, frames, rate)
                    }
                clip.finish()
            }
        }
    }

    suspend fun fingerprint(context: Context, track: Track): AudioSignature? = withContext(Dispatchers.Default) {
        if (!isLocalPlaybackUri(track.streamUrl) || track.durationMs < 12000L) return@withContext null
        decoderLock.withLock {
            val start = minOf(20000L, track.durationMs / 4)
            val end = minOf(track.durationMs, start + 30000L)
            val collector = FingerprintCollector()
            try {
                withTimeoutOrNull(20000L) {
                    val decoder = AutoMixPcmDecoder(context, DefaultMediaSourceFactory(context))
                    decoder.decode(MediaItem.fromUri(track.streamUrl), start, end) { samples, frames, rate, _ ->
                        collector.accept(samples, frames, rate)
                    }
                    collector.finish()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                Timber.w("Fingerprint unavailable (%s)", failure.javaClass.simpleName)
                null
            } catch (failure: RuntimeException) {
                Timber.w("Fingerprint decode failed (%s)", failure.javaClass.simpleName)
                null
            }
        }
    }

    suspend fun analyze(context: Context, track: Track, refresh: Boolean = false): SoundPrint? = withContext(Dispatchers.Default) {
        if (!isLocalPlaybackUri(track.streamUrl) || track.durationMs !in 1L..720000L) return@withContext null
        decoderLock.withLock {
            if (!refresh) cached(track)?.let { return@withLock it }
            val collector = SignalCollector(track.durationMs)
            var features: FeatureExtractor? = null
            try {
                withTimeoutOrNull(45000L) {
                    val decoder = AutoMixPcmDecoder(context, DefaultMediaSourceFactory(context))
                    decoder.decode(MediaItem.fromUri(track.streamUrl), 0, track.durationMs) { pcm, frames, rate, _ ->
                        collector.accept(pcm, frames, rate)
                        val analyzer = features ?: FeatureExtractor(rate, 2, 30.0).also { features = it }
                        analyzer.accept(pcm, frames)
                    }
                    val window = features?.finish()
                    val bpm = window?.takeIf { it.frames >= 500 }?.let {
                        TrackAnalyzer.analyzeWindow(it, 0.0, null).analysis.grid?.bpm
                    }?.takeIf { it in 30.0..300.0 }?.roundToInt()
                    collector.finish(bpm)?.also {
                        synchronized(entries) {
                            entries[track.streamUrl to track.durationMs] = it
                            if (entries.size > 64) entries.remove(entries.keys.first())
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: IOException) {
                Timber.w("Audio analysis unavailable (%s)", failure.javaClass.simpleName)
                null
            } catch (failure: RuntimeException) {
                Timber.w("Unsupported audio (%s)", failure.javaClass.simpleName)
                null
            }
        }
    }
}

internal fun studioAudio(base: LevyraAudioSettings, options: StudioOptions, signal: SoundPrint?): LevyraAudioSettings {
    if (options.enabled.isEmpty()) return base
    val dj = StudioFeature.AutoDj in options
    val eq = StudioFeature.SmartEq in options && signal != null && !base.parametricEqualizerEnabled
    val guard = StudioFeature.PeakGuard in options
    val normalize = StudioFeature.Normalize in options
    val levels = base.bandLevels
    return base.copy(
        autoMixEnabled = dj || base.autoMixEnabled,
        autoMixAutomatic = dj || base.autoMixAutomatic,
        autoMixByGenre = dj || base.autoMixByGenre,
        equalizerEnabled = eq || base.equalizerEnabled,
        bandLevels = if (eq) levels.mapIndexed { index, level ->
            val delta = when {
                index < 3 -> -8
                index >= levels.size - 3 -> 8
                else -> 0
            }
            ((if (base.equalizerEnabled) level else 0) + delta * signal.tilt).coerceIn(-100, 100)
        } else levels,
        preampDb = when {
            guard && signal?.clipped == true -> minOf(-3f, base.preampDb)
            eq -> minOf(-1.5f, base.preampDb)
            else -> base.preampDb
        },
        replayGainEnabled = normalize || base.replayGainEnabled,
        replayGainMode = if (normalize && !base.replayGainActive) ReplayGainMode.SMART else base.replayGainMode,
        replayGainPreventClipping = normalize || guard || base.replayGainPreventClipping,
        limiterEnabled = guard || normalize || eq || base.limiterEnabled
    )
}

internal fun djIntensity(
    from: Double,
    to: Double,
    tail: FloatArray?,
    head: FloatArray?,
    outgoingKey: MusicalKey? = null,
    incomingKey: MusicalKey? = null
): MixIntensity? {
    if (from <= 0 || to <= 0 || !from.isFinite() || !to.isFinite()) return null
    val clash = outgoingKey != null && incomingKey != null &&
        outgoingKey.confidence >= 0.6f && incomingKey.confidence >= 0.6f &&
        outgoingKey.distanceTo(incomingKey) >= 3
    val ratio = to / from
    val drift = minOf(abs(ratio - 1), abs(ratio * 2 - 1), abs(ratio / 2 - 1))
    val difference = if (tail == null || head == null || tail.isEmpty() || head.isEmpty()) 0.4
        else abs(tail.takeLast(64).average() - head.take(64).average())
    return when {
        drift > 0.10 || difference > 0.6 -> null
        clash && (drift > 0.04 || difference > 0.35) -> null
        clash -> MixIntensity.SUBTLE
        drift <= 0.04 && difference < 0.18 -> MixIntensity.CLUB
        drift <= 0.07 && difference < 0.35 -> MixIntensity.BALANCED
        else -> MixIntensity.SUBTLE
    }
}
