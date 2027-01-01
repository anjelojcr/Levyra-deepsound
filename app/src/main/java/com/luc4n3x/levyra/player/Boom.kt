package com.luc4n3x.levyra.player

import android.content.Context
import com.luc4n3x.levyra.feature.audio.LevyraAudioOutputRoute
import com.luc4n3x.levyra.feature.audio.smartAudioDeviceKey
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

internal val boomFrequencies = listOf(25, 35, 50, 71, 100, 140, 200, 280, 400, 560, 800, 1100, 1600, 2200, 3200, 4500, 6400, 9000, 12800, 18000)

internal fun BoomProfile.guidedBands(choices: List<Int>): BoomProfile =
    copy(bands = bands.mapIndexed { index, gain -> (gain + choices[index / 4]).coerceIn(-6, 6) })

internal data class BoomProfile(
    val percent: Int = 100,
    val automatic: Boolean = false,
    val bass: Int = 0,
    val voice: Int = 0,
    val air: Int = 0,
    val width: Int = 0,
    val balance: Int = 0,
    val compression: Int = 0,
    val bands: List<Int> = List(20) { 0 }
) {
    fun encode() = (listOf(percent, if (automatic) 1 else 0, bass, voice, air, width, balance, compression) + bands).joinToString(",")

    fun gain(index: Int): Int {
        val contour = when (index) {
            in 1..4 -> bass
            in 11..14 -> voice
            in 16..18 -> air
            else -> 0
        }
        return (bands[index] + contour).coerceIn(-9, 9)
    }

    companion object {
        fun decode(raw: String?): BoomProfile {
            val fields = raw?.split(',')?.map { it.toIntOrNull() ?: return BoomProfile() } ?: return BoomProfile()
            if (fields.size != 28) return BoomProfile()
            return BoomProfile(
                fields[0].coerceIn(100, 200), fields[1] == 1,
                fields[2].coerceIn(-3, 3), fields[3].coerceIn(-3, 3), fields[4].coerceIn(-3, 3),
                fields[5].coerceIn(-50, 50), fields[6].coerceIn(-100, 100), fields[7].coerceIn(0, 100),
                fields.drop(8).map { it.coerceIn(-6, 6) }
            )
        }
    }
}

internal data class BoomOutput(val key: String, val route: String, val generation: Long = 0L)
internal data class BoomSession(val output: BoomOutput? = null, val active: BoomProfile? = null)

internal object Boom {
    private val mutable = MutableStateFlow(BoomSession())
    val session = mutable.asStateFlow()
    @Volatile var reduction = 0f
    @Volatile var gain = 1f

    private var generation = 0L

    fun routeChanged(route: LevyraAudioOutputRoute?) {
        val next = route?.let { BoomOutput(smartAudioDeviceKey(it), it.routeKey + "/" + it.deviceId, generation) }
        if (mutable.value.output != next) {
            generation++
            mutable.value = BoomSession(next?.copy(generation = generation))
            reduction = 0f
            gain = 1f
        }
    }

    fun stop() {
        generation++
        mutable.value = BoomSession(mutable.value.output?.copy(generation = generation))
        gain = 1f
        reduction = 0f
    }

    fun activate(output: BoomOutput, profile: BoomProfile?) {
        if (mutable.value.output == output) mutable.value = BoomSession(output, profile)
    }

    suspend fun load(context: Context, output: BoomOutput): BoomProfile = withContext(Dispatchers.IO) {
        BoomProfile.decode(context.getSharedPreferences("boom_audio", Context.MODE_PRIVATE).getString(output.key, null))
    }

    suspend fun save(context: Context, output: BoomOutput, profile: BoomProfile): Boolean = withContext(Dispatchers.IO) {
        context.getSharedPreferences("boom_audio", Context.MODE_PRIVATE).edit().putString(output.key, profile.encode()).commit()
    }
}

internal class BoomDsp(private val rate: Int, private val channels: Int) {
    private val memory = DoubleArray(40 * channels)
    private val coeff = DoubleArray(100)
    private var filters = 0
    private var profile: BoomProfile? = null
    private val smoothing = (1.0 - exp(-1.0 / (rate * 0.08))).toFloat()
    private val rise = 1f / (rate * 0.45f)
    private var energy = 0f
    private var envelope = 0f
    private var width = 0f
    private var balance = 0f
    private var strength = 0f
    var gain = 1f
        private set

    fun reset() {
        memory.fill(0.0)
        profile = null
        filters = 0
        energy = 0f
        envelope = 0f
        gain = 1f
        width = 0f
        balance = 0f
        strength = 0f
    }

    fun select(next: BoomProfile?) {
        if (next === profile) return
        val previous = profile
        if (next == null) {
            reset()
            return
        }
        profile = next
        balance = next.balance / 100f
        width = next.width / 200f
        strength = next.compression / 100f
        if (previous != null && previous.bands == next.bands && previous.bass == next.bass &&
            previous.voice == next.voice && previous.air == next.air
        ) return
        filters = 0
        memory.fill(0.0)
        for (i in boomFrequencies.indices) {
            val db = next.gain(i)
            val frequency = boomFrequencies[i]
            if (db == 0 || frequency >= rate * 0.48) continue
            val omega = 2.0 * PI * frequency / rate
            val alpha = sin(omega) / 5.6
            val a = 10.0.pow(db / 40.0)
            val norm = 1.0 / (1.0 + alpha / a)
            val offset = 5 * filters++
            coeff[offset] = (1.0 + alpha * a) * norm
            coeff[offset + 1] = -2.0 * cos(omega) * norm
            coeff[offset + 2] = (1.0 - alpha * a) * norm
            coeff[offset + 3] = coeff[offset + 1]
            coeff[offset + 4] = (1.0 - alpha / a) * norm
        }
    }

    fun frame(samples: FloatArray, offset: Int) {
        val current = profile ?: return
        var peak = 0f
        for (c in 0 until channels) {
            var x = samples[offset + c].toDouble()
            if (!x.isFinite()) x = 0.0
            var m = c * 40
            var k = 0
            repeat(filters) {
                val y = x * coeff[k] + memory[m]
                memory[m] = x * coeff[k + 1] - y * coeff[k + 3] + memory[m + 1]
                memory[m + 1] = x * coeff[k + 2] - y * coeff[k + 4]
                x = y
                m += 2
                k += 5
            }
            samples[offset + c] = x.toFloat()
            peak = max(peak, abs(x.toFloat()))
        }
        energy += smoothing * (peak * peak - energy)
        val cap = current.percent.coerceIn(100, 200) * 0.01f
        val target = if (current.automatic) (0.18f / sqrt(max(energy, 0.0001f))).coerceIn(1f, cap) else cap
        gain += (target - gain).coerceIn(-rise * 8f, rise)
        envelope += (peak - envelope) * if (peak > envelope) smoothing * 16f else smoothing * 0.5f
        val compressed = if (envelope > 0.28f) 1f - strength * 0.8f * (1f - 0.28f / envelope) else 1f
        val multiplier = gain * compressed
        if (channels == 2) {
            val left = samples[offset]
            val right = samples[offset + 1]
            val side = width * (left - right)
            samples[offset] = (left + side) * multiplier * (1f - balance.coerceAtLeast(0f))
            samples[offset + 1] = (right - side) * multiplier * (1f + balance.coerceAtMost(0f))
        } else {
            for (c in 0 until channels) samples[offset + c] *= multiplier
        }
    }
}
