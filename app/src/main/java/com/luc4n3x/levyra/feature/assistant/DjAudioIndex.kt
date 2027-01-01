package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.locallibrary.toLocalTrack
import com.luc4n3x.levyra.domain.ListeningStudio
import com.luc4n3x.levyra.domain.StudioFeature
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.DjSegment
import com.luc4n3x.levyra.player.LocalSound
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal fun djThermalLimit(status: Int) = status >= 2

internal fun Context.canAnalyzeMusic(): Boolean {
    val power = getSystemService(PowerManager::class.java)
    if (Build.VERSION.SDK_INT >= 29 && djThermalLimit(power?.currentThermalStatus ?: 0)) return false
    return allowDjAnalysis(power?.isPowerSaveMode == true,
        getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1,
        StudioFeature.Travel in ListeningStudio.options.value)
}

internal data class DjClip(val track: Track, val sound: DjSegment)

internal fun soundMatches(source: DjClip, pool: List<DjClip>): List<Track> {
    val original = mixKey(source.track)
    return pool.asSequence().filter { it.track.streamUrl != source.track.streamUrl }
        .map { it to source.sound.distance(it.sound) }.sortedBy { it.second }
        .map { it.first.track }.distinctBy(::mixKey).filter { mixKey(it) != original }.take(25).toList()
}

internal fun djJourney(start: DjClip, finish: DjClip, pool: List<DjClip>, minutes: Int): List<Track> {
    if (start.track.streamUrl == finish.track.streamUrl || mixKey(start.track) == mixKey(finish.track)) return emptyList()
    val remaining = pool.asSequence().filter { it.track.durationMs > 0 }
        .distinctBy { it.track.streamUrl }.distinctBy { mixKey(it.track) }
        .filter { it.track.streamUrl != start.track.streamUrl && it.track.streamUrl != finish.track.streamUrl }
        .toMutableList()
    val target = minutes * 60_000L - start.track.durationMs - finish.track.durationMs
    if (target <= 0 || remaining.isEmpty()) return emptyList()
    var elapsed = 0L
    var previous = start
    val path = mutableListOf(start.track)
    while (elapsed < target && remaining.isNotEmpty() && path.size < 99) {
        val left = target - elapsed
        val chosen = remaining.minByOrNull { next ->
            val progress = ((elapsed + next.track.durationMs / 2.0) / target).coerceAtMost(1.0)
            val transition = previous.sound.distance(next.sound)
            val from = start.sound.distance(next.sound)
            val to = next.sound.distance(finish.sound)
            val energy = start.sound.energy * (1 - progress) + finish.sound.energy * progress
            val durationCost = (next.track.durationMs - left).coerceAtLeast(0) / 1500.0
            val artistCost = if (previous.track.artist.equals(next.track.artist, true)) 30 else 0
            transition + from * (1 - progress) + to * progress +
                abs(next.sound.energy - energy) + durationCost + artistCost
        } ?: break
        if (abs(left - chosen.track.durationMs) >= left && path.size > 1) break
        path.add(chosen.track)
        elapsed += chosen.track.durationMs
        previous = chosen
        remaining.remove(chosen)
    }
    path.add(finish.track)
    return path
}

private const val INDEX_WORK = "dj_charge_index_v1"
internal const val DJ_SEGMENTS = "dj_segments_v1"

internal fun scheduleDjScan(context: Context, enabled: Boolean) {
    val manager = WorkManager.getInstance(context)
    if (!enabled) {
        manager.cancelUniqueWork(INDEX_WORK)
        return
    }
    val constraints = Constraints.Builder().setRequiresCharging(true).setRequiresBatteryNotLow(true)
        .setRequiresStorageNotLow(true).build()
    manager.enqueueUniquePeriodicWork(INDEX_WORK, ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<DjIndexWorker>(1, TimeUnit.HOURS).setConstraints(constraints).build())
}

internal class DjAudioIndex(private val context: Context) {
    private val prefs by lazy { context.getSharedPreferences(DJ_SEGMENTS, Context.MODE_PRIVATE) }

    suspend fun clear() = mutex.withLock { prefs.edit().clear().apply() }

    suspend fun scan(
        rows: List<DjCandidate>,
        limit: Int,
        background: Boolean,
        endpoints: Set<String> = emptySet()
    ): List<DjClip> = withContext(Dispatchers.Default) {
        mutex.withLock {
            val previous = withContext(Dispatchers.IO) { if (background) emptyMap<String, String>() else prefs.all }
            val clips = ArrayList<DjClip>()
            val changes = mutableMapOf<String, String>()
            var scans = 0
            val ordered = if (endpoints.isEmpty()) rows else rows.filter { it.track.streamUrl in endpoints } +
                rows.filterNot { it.track.streamUrl in endpoints }
            val battery = context.getSystemService(BatteryManager::class.java)
            for (row in ordered) {
                currentCoroutineContext().ensureActive()
                val track = row.track
                val key = analysisKey(track, row.savedAt, row.size)
                val cached = previous[key] as? String
                if (cached != null) {
                    if (!background) DjSegment.decode(cached)?.let { clips.add(DjClip(track, it)) }
                    continue
                }
                if (scans >= limit) continue
                if (!context.canAnalyzeMusic() || (background && battery?.isCharging != true)) {
                    scans = limit
                    continue
                }
                scans++
                val sound = LocalSound.djSegment(context, track, track.durationMs / 3) ?: continue
                changes[key] = sound.encode()
                if (!background) clips.add(DjClip(track, sound))
            }
            if (changes.isNotEmpty()) withContext(Dispatchers.IO) {
                val edit = prefs.edit()
                val stored = if (background) prefs.all else previous
                stored.keys.take((stored.size + changes.size - 16_000).coerceAtLeast(0)).forEach(edit::remove)
                changes.forEach { (key, value) -> edit.putString(key, value) }
                edit.apply()
            }
            clips
        }
    }

    companion object {
        private val mutex = Mutex()
    }
}

class DjIndexWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val app = applicationContext
        if (!app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE).getBoolean("charging", false) ||
            !app.canAnalyzeMusic()) return@withContext Result.success()
        val dao = LevyraDatabase.get(app).localMediaDao()
        val index = app.getSharedPreferences(DJ_SEGMENTS, Context.MODE_PRIVATE)
        val settings = app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE)
        var cursor = settings.getLong("index_cursor", 0L)
        val rows = ArrayList<DjCandidate>(64)
        for (page in 0 until 32) {
            val revisions = dao.djRevisionWindow(cursor)
            if (revisions.isEmpty()) {
                cursor = 0L
                break
            }
            for (revision in revisions) {
                cursor = revision.id
                val key = analysisKey(revision.contentUri, revision.durationMs, revision.dateModifiedMs, revision.sizeBytes)
                if (index.contains(key)) continue
                val row = dao.byContentUri(revision.contentUri)?.takeIf { it.available } ?: continue
                rows.add(DjCandidate(row.toLocalTrack(), 0, null, false, false, row.dateModifiedMs, row.sizeBytes))
                if (rows.size == 64) break
            }
            if (rows.size == 64) break
        }
        if (rows.isNotEmpty()) DjAudioIndex(app).scan(rows, rows.size, background = true)
        settings.edit().putLong("index_cursor", cursor).apply()
        Result.success()
    }
}
