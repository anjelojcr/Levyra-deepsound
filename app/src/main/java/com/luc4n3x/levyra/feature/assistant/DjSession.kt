package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import android.os.BatteryManager
import android.os.PowerManager
import com.luc4n3x.levyra.domain.ListeningStudio
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.LocalSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal fun analysisKey(track: Track, modified: Long, size: Long) =
    track.streamUrl + "|" + track.durationMs + "|" + modified + "|" + size

internal fun allowDjAnalysis(powerSave: Boolean, battery: Int, travel: Boolean): Boolean =
    !powerSave && !travel && battery !in 0..20

internal class DjSession(context: Context) {
    private val app = context.applicationContext
    private val settings by lazy { app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE) }
    private val analysis by lazy { app.getSharedPreferences("dj_signal_v1", Context.MODE_PRIVATE) }
    val memory get() = settings.getBoolean("memory", false)
    val budget get() = settings.getInt("budget", 1).coerceIn(0, 25)

    fun configure(remember: Boolean, megabytes: Int) {
        val edit = settings.edit().putBoolean("memory", remember).putInt("budget", megabytes)
        if (!remember) edit.remove("curve").remove("minutes").remove("unique")
        edit.apply()
    }

    fun recall(): DjPlan {
        if (!memory) return DjPlan()
        val curve = settings.getString("curve", null)?.split(",")?.mapNotNull(String::toIntOrNull)
        return DjPlan(
            minutes = settings.getInt("minutes", 45).coerceIn(1, 240),
            unique = settings.getBoolean("unique", false),
            curve = curve?.takeIf { it.size == 5 && it.all { n -> n in 0..100 } } ?: DjPlan().curve
        )
    }

    fun remember(plan: DjPlan) {
        if (memory) settings.edit().putInt("minutes", plan.minutes)
            .putString("curve", plan.curve.joinToString(",")).putBoolean("unique", plan.unique).apply()
    }

    private fun canAnalyze() = allowDjAnalysis(
        app.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true,
        app.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1,
        StudioFeature.Travel in ListeningStudio.options.value
    )

    suspend fun prepare(
        library: AssistantLibraryContext,
        plan: DjPlan,
        previous: List<Track>,
        locked: Set<String>,
        measure: Boolean
    ): List<Track> = withContext(Dispatchers.Default) {
        val pool = library.catalog(plan.downloads, plan.forgotten)
        val cache = withContext(Dispatchers.IO) { analysis.all }
        val edits = mutableMapOf<String, Int>()
        var remaining = if (measure) 6 else 0
        val measured = pool.map { row ->
            ensureActive()
            val track = row.track
            val media = library.localMediaByUri[track.streamUrl]
            val key = analysisKey(track, media?.dateModifiedMs ?: row.savedAt, media?.sizeBytes ?: row.size)
            val packed = cache[key] as? Int
            if (packed != null) return@map row.copy(energy = packed / 1000, bpm = (packed % 1000).takeIf { it > 0 })
            if (remaining <= 0) return@map row
            if (!canAnalyze()) {
                remaining = 0
                return@map row
            }
            remaining--
            val signal = LocalSound.analyze(app, track, refresh = true) ?: return@map row
            edits[key] = signal.energy * 1000 + (signal.bpm ?: 0)
            row.copy(energy = signal.energy, bpm = signal.bpm)
        }
        if (edits.isNotEmpty()) withContext(Dispatchers.IO) {
            val edit = analysis.edit()
            cache.keys.take((cache.size + edits.size - 1000).coerceAtLeast(0)).forEach(edit::remove)
            edits.forEach { (key, value) -> edit.putInt(key, value) }
            edit.apply()
        }
        ensureActive()
        arrangeMix(measured, plan, previous, library.currentTrack, locked)
    }
}
