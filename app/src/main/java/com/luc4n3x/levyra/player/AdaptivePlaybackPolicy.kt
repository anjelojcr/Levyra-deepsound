package com.luc4n3x.levyra.player

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.domain.PlaybackBufferMode
import com.luc4n3x.levyra.domain.PlaybackBufferSettings
import com.luc4n3x.levyra.isMemoryConstrainedDevice
import java.util.Locale
import kotlin.math.roundToInt

internal fun canPrimeOnWifi(
    enabled: Boolean,
    wifi: Boolean,
    validated: Boolean,
    unmetered: Boolean,
    downstreamKbps: Int,
    interactive: Boolean,
    constrained: Boolean,
    videoMode: Boolean
): Boolean = enabled && wifi && validated && unmetered && downstreamKbps >= 20_000 &&
    interactive && !constrained && !videoMode

class AdaptivePlaybackPolicy(context: Context) {
    private val appContext = context.applicationContext
    private val preferences by lazy { LevyraPreferences(appContext) }
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun current(videoMode: Boolean): PlaybackPrefetchPlan {
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val lowRam = appContext.isMemoryConstrainedDevice() || memoryInfo.lowMemory
        val manufacturer = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        val aggressiveOem = isAggressiveOem(manufacturer)
        val battery = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 } ?: 100
        val charging = batteryManager.isCharging
        val powerSave = powerManager.isPowerSaveMode
        val network = connectivityManager.activeNetwork
        val capabilities = network?.let(connectivityManager::getNetworkCapabilities)
        val unmetered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
        val fastTransport = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true || capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val studio = com.luc4n3x.levyra.domain.ListeningStudio.options.value
        val travel = com.luc4n3x.levyra.domain.StudioFeature.Travel in studio
        val predict = com.luc4n3x.levyra.domain.StudioFeature.Predict in studio
        val quiet = travel || (predict && !powerManager.isInteractive)
        val saving = quiet || limitBackgroundPrefetch(preferences.smartPowerSaving(), charging, powerSave)
        val constrained = saving || lowRam || powerSave || (!charging && battery <= 20)
        val wifiPrime = canPrimeOnWifi(
            enabled = com.luc4n3x.levyra.domain.StudioFeature.Stability in studio,
            wifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            validated = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            unmetered = unmetered,
            downstreamKbps = capabilities?.linkDownstreamBandwidthKbps ?: 0,
            interactive = powerManager.isInteractive,
            constrained = constrained,
            videoMode = videoMode
        )
        val resolveCount = when {
            videoMode -> 1
            constrained -> 1
            !unmetered -> 2
            predict && fastTransport -> ListeningPace.depth()
            else -> 3
        }
        val primeCount = queuePrefetchPrimeDepth(
            resolveCount = resolveCount,
            videoMode = videoMode,
            lowRam = lowRam,
            powerConstrained = constrained,
            unmetered = unmetered
        )
        return PlaybackPrefetchPlan(
            resolveCount = resolveCount,
            primeCount = if (quiet || (saving && (!unmetered || powerSave || battery <= 20))) 0 else primeCount,
            concurrency = if (!constrained && (charging || !aggressiveOem) && unmetered && fastTransport) 2 else 1,
            primeBytes = if (wifiPrime) 1024L * 1024L else primeBytes(videoMode, constrained, unmetered, fastAndCharging = fastTransport && charging),
            staggerMs = when {
                constrained -> 120L
                wifiPrime -> 10L
                unmetered -> 30L
                else -> 70L
            },
            lowRam = lowRam,
            powerConstrained = constrained,
            manufacturer = manufacturer
        )
    }

    private fun primeBytes(videoMode: Boolean, constrained: Boolean, unmetered: Boolean, fastAndCharging: Boolean): Long = when {
        videoMode && constrained -> 192L * 1024L
        videoMode -> 384L * 1024L
        constrained -> 160L * 1024L
        fastAndCharging -> 640L * 1024L
        unmetered -> 448L * 1024L
        else -> 256L * 1024L
    }

    fun serviceBuffers(): PlaybackBufferProfile {
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val lowRam = appContext.isMemoryConstrainedDevice() || memoryInfo.lowMemory
        val manufacturer = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        val aggressiveOem = isAggressiveOem(manufacturer)
        return when {
            lowRam -> PlaybackBufferProfile(6_000, 12_000, 100, 250, 0)
            aggressiveOem -> PlaybackBufferProfile(10_000, 20_000, 100, 300, 2_000)
            else -> PlaybackBufferProfile(12_000, 24_000, 100, 300, 4_000)
        }
    }

    private fun isAggressiveOem(value: String): Boolean {
        return listOf("xiaomi", "redmi", "poco", "honor", "huawei", "samsung").any(value::contains)
    }
}

internal fun limitBackgroundPrefetch(enabled: Boolean, charging: Boolean, powerSave: Boolean): Boolean =
    enabled && (!charging || powerSave)

data class PlaybackPrefetchPlan(
    val resolveCount: Int,
    val primeCount: Int,
    val concurrency: Int,
    val primeBytes: Long,
    val staggerMs: Long,
    val lowRam: Boolean,
    val powerConstrained: Boolean,
    val manufacturer: String
)

data class PlaybackBufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackBufferMs: Int,
    val rebufferMs: Int,
    val backBufferMs: Int
)

internal fun playbackBufferProfile(
    automatic: PlaybackBufferProfile,
    settings: PlaybackBufferSettings
): PlaybackBufferProfile {
    val normalized = settings.normalized()
    if (normalized.mode == PlaybackBufferMode.AUTOMATIC) return automatic
    return PlaybackBufferProfile(
        minBufferMs = normalized.minBufferSeconds.secondsToMs(),
        maxBufferMs = normalized.maxBufferSeconds.secondsToMs(),
        playbackBufferMs = normalized.playbackBufferSeconds.secondsToMs(),
        rebufferMs = normalized.rebufferSeconds.secondsToMs(),
        backBufferMs = automatic.backBufferMs
    )
}

internal fun stabilityBufferProfile(profile: PlaybackBufferProfile, customProfile: Boolean): PlaybackBufferProfile =
    if (customProfile) profile else AdaptiveStabilityLoadControl.stableProfileOf(profile)

internal fun transitionPlaybackBufferMs(playbackBufferMs: Int): Int =
    playbackBufferMs.coerceAtMost(2_000)

private fun Float.secondsToMs(): Int = (this * 1_000f).roundToInt()

internal object ListeningPace {
    @Volatile private var skips = 0
    @Volatile private var seen = 0

    @Synchronized
    fun finish(ms: Long, completed: Boolean) {
        if (ms < 1000) return
        skips = ((skips shl 1) or (if (!completed && ms < 30000L) 1 else 0)) and 63
        seen = minOf(seen + 1, 6)
    }

    fun depth(): Int = predictiveDepth(seen, skips.countOneBits())
}

internal fun predictiveDepth(samples: Int, shortPlays: Int): Int = when {
    samples < 3 -> 3
    shortPlays * 2 >= samples -> 4
    shortPlays == 0 -> 1
    else -> 2
}
