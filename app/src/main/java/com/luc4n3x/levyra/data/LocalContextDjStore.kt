package com.luc4n3x.levyra.data

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.AtomicFile
import com.luc4n3x.levyra.domain.Track
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

internal const val MAX_CONTEXT_DJ_ENTRIES = 120

enum class ContextTimeBucket(val storageId: String) {
    Morning("morning"),
    Afternoon("afternoon"),
    Evening("evening"),
    Night("night");

    companion object {
        fun forHour(hourOfDay: Int): ContextTimeBucket = when (hourOfDay) {
            in 5..11 -> Morning
            in 12..17 -> Afternoon
            in 18..21 -> Evening
            else -> Night
        }

        fun fromStorage(raw: String): ContextTimeBucket =
            entries.firstOrNull { it.storageId.equals(raw, ignoreCase = true) } ?: Afternoon
    }
}

enum class ContextAudioRoute(val storageId: String) {
    Bluetooth("bluetooth"),
    Wired("wired"),
    Speaker("speaker");

    companion object {
        fun fromStorage(raw: String): ContextAudioRoute =
            entries.firstOrNull { it.storageId.equals(raw, ignoreCase = true) } ?: Speaker
    }
}

data class ContextDjEntry(
    val bucket: ContextTimeBucket,
    val route: ContextAudioRoute,
    val artistKey: String,
    val artistDisplay: String,
    val playCount: Int,
    val lastPlayedAtMs: Long
)

data class ContextDjPick(
    val bucket: ContextTimeBucket,
    val route: ContextAudioRoute,
    val artistLabel: String,
    val tracks: List<Track>
)

internal fun detectCurrentAudioRoute(context: Context): ContextAudioRoute {
    val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
        ?: return ContextAudioRoute.Speaker
    val outputs = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
    val hasBluetooth = outputs.any { device ->
        val t = device.type
        t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (t == AudioDeviceInfo.TYPE_BLE_HEADSET || t == AudioDeviceInfo.TYPE_BLE_SPEAKER))
    }
    if (hasBluetooth) return ContextAudioRoute.Bluetooth
    val hasWired = outputs.any { device ->
        val t = device.type
        t == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            t == AudioDeviceInfo.TYPE_USB_HEADSET ||
            t == AudioDeviceInfo.TYPE_USB_DEVICE
    }
    return if (hasWired) ContextAudioRoute.Wired else ContextAudioRoute.Speaker
}

internal fun resolveContextDjPick(
    entries: List<ContextDjEntry>,
    bucket: ContextTimeBucket,
    route: ContextAudioRoute,
    candidates: List<Track>
): ContextDjPick? {
    if (entries.isEmpty() || candidates.isEmpty()) return null
    val exact = entries.filter { it.bucket == bucket && it.route == route }
    val pool = exact.ifEmpty { entries.filter { it.bucket == bucket } }
    if (pool.isEmpty()) return null
    val ranked = pool.sortedWith(
        compareByDescending<ContextDjEntry> { it.playCount }
            .thenByDescending { it.lastPlayedAtMs }
    )
    for (entry in ranked) {
        val matched = candidates.asSequence().filter { track ->
            normalizeArtistKey(track.artist) == entry.artistKey ||
                track.artist.contains(entry.artistDisplay, ignoreCase = true)
        }.distinctBy { it.id }.take(25).toList()
        if (matched.isNotEmpty()) {
            return ContextDjPick(
                bucket = bucket,
                route = route,
                artistLabel = entry.artistDisplay,
                tracks = matched
            )
        }
    }
    return null
}

private fun normalizeArtistKey(raw: String): String =
    raw.trim()
        .substringBefore(',')
        .substringBefore(" & ")
        .substringBefore(" feat")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
        .trim()

internal class LocalContextDjStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "levyra_context_dj.json")
    private val lock = Any()
    private val _entries = MutableStateFlow<List<ContextDjEntry>>(emptyList())
    val entries: StateFlow<List<ContextDjEntry>> = _entries.asStateFlow()

    suspend fun load(): List<ContextDjEntry> = withContext(Dispatchers.IO) {
        val parsed = synchronized(lock) {
            if (!file.isFile || file.length() !in 1L..512_000L) {
                emptyList()
            } else {
                runCatching { parseEntries(JSONArray(file.readText(Charsets.UTF_8))) }
                    .onFailure { Timber.w(it, "Failed loading local context DJ") }
                    .getOrDefault(emptyList())
            }
        }
        _entries.value = parsed
        parsed
    }

    suspend fun recordPlay(
        track: Track,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
        route: ContextAudioRoute = detectCurrentAudioRoute(appContext)
    ) = withContext(Dispatchers.IO) {
        val artistDisplay = track.artist.trim().substringBefore(',').trim()
        val artistKey = normalizeArtistKey(artistDisplay)
        if (artistKey.isEmpty() || artistDisplay.equals("unknown", ignoreCase = true)) return@withContext
        val bucket = ContextTimeBucket.forHour(hourOfDay)
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val current = _entries.value.toMutableList()
            val idx = current.indexOfFirst { it.bucket == bucket && it.route == route && it.artistKey == artistKey }
            if (idx >= 0) {
                val existing = current[idx]
                current[idx] = existing.copy(
                    artistDisplay = artistDisplay.take(80),
                    playCount = (existing.playCount + 1).coerceAtMost(10_000),
                    lastPlayedAtMs = now
                )
            } else {
                current += ContextDjEntry(
                    bucket = bucket,
                    route = route,
                    artistKey = artistKey,
                    artistDisplay = artistDisplay.take(80),
                    playCount = 1,
                    lastPlayedAtMs = now
                )
            }
            val bounded = current
                .sortedWith(compareByDescending<ContextDjEntry> { it.playCount }.thenByDescending { it.lastPlayedAtMs })
                .take(MAX_CONTEXT_DJ_ENTRIES)
            persistLocked(bounded)
            _entries.value = bounded
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            runCatching { file.delete() }
            _entries.value = emptyList()
        }
    }

    private fun parseEntries(array: JSONArray): List<ContextDjEntry> = buildList {
        for (i in 0 until minOf(array.length(), MAX_CONTEXT_DJ_ENTRIES)) {
            val item = array.optJSONObject(i) ?: continue
            val key = item.optString("artistKey").trim()
            val display = item.optString("artistDisplay").trim()
            if (key.isEmpty() || display.isEmpty()) continue
            add(
                ContextDjEntry(
                    bucket = ContextTimeBucket.fromStorage(item.optString("bucket")),
                    route = ContextAudioRoute.fromStorage(item.optString("route")),
                    artistKey = key,
                    artistDisplay = display.take(80),
                    playCount = item.optInt("playCount", 1).coerceIn(1, 10_000),
                    lastPlayedAtMs = item.optLong("lastPlayedAtMs", 0L).coerceAtLeast(0L)
                )
            )
        }
    }

    private fun persistLocked(list: List<ContextDjEntry>) {
        val array = JSONArray()
        list.forEach { entry ->
            array.put(
                JSONObject()
                    .put("bucket", entry.bucket.storageId)
                    .put("route", entry.route.storageId)
                    .put("artistKey", entry.artistKey)
                    .put("artistDisplay", entry.artistDisplay)
                    .put("playCount", entry.playCount)
                    .put("lastPlayedAtMs", entry.lastPlayedAtMs)
            )
        }
        val atomic = AtomicFile(file)
        var output: FileOutputStream? = null
        try {
            output = atomic.startWrite()
            output.write(array.toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(output)
            output = null
        } catch (error: Throwable) {
            output?.let(atomic::failWrite)
            Timber.w(error, "Failed persisting local context DJ")
        }
    }
}
