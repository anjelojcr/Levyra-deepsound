package com.luc4n3x.levyra.data

import android.content.Context
import android.util.AtomicFile
import com.luc4n3x.levyra.domain.Track
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

internal const val MAX_MOMENTS_PER_TRACK = 16
internal const val MAX_TOTAL_MOMENTS = 400
internal const val MAX_MEMORY_NOTES = 500
internal const val MAX_MOMENT_LABEL_CHARS = 60
internal const val MAX_MEMORY_NOTE_CHARS = 280
internal const val MIN_LOOP_SPAN_MS = 1_000L

data class TrackMoment(
    val id: String,
    val trackKey: String,
    val label: String,
    val startMs: Long,
    val endMs: Long? = null,
    val createdAtMs: Long
) {
    val isLoopable: Boolean get() = endMs != null && endMs >= startMs + MIN_LOOP_SPAN_MS
}

data class MusicMemoryNote(
    val targetKey: String,
    val title: String,
    val note: String,
    val updatedAtMs: Long
)

data class MomentsAndNotesSnapshot(
    val moments: List<TrackMoment> = emptyList(),
    val notes: Map<String, MusicMemoryNote> = emptyMap()
) {
    fun momentsFor(trackKey: String): List<TrackMoment> =
        if (trackKey.isBlank()) emptyList() else moments.filter { it.trackKey == trackKey }.sortedBy { it.startMs }

    fun noteFor(trackKey: String): MusicMemoryNote? =
        if (trackKey.isBlank()) null else notes[trackKey]
}

internal fun momentTrackKey(track: Track): String {
    val cleanId = track.id.trim()
    if (cleanId.isNotEmpty()) return cleanId
    return "${track.artist.trim().lowercase(Locale.ROOT)}|${track.title.trim().lowercase(Locale.ROOT)}"
}

internal fun formatMomentTimestamp(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1_000L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
}

internal fun shouldLoopMomentBack(positionMs: Long, moment: TrackMoment): Boolean {
    val end = moment.endMs ?: return false
    if (end < moment.startMs + MIN_LOOP_SPAN_MS) return false
    return positionMs >= end
}

internal fun serializeMomentsAndNotes(snapshot: MomentsAndNotesSnapshot): JSONObject {
    val momentsArray = JSONArray()
    snapshot.moments.take(MAX_TOTAL_MOMENTS).forEach { m ->
        momentsArray.put(
            JSONObject()
                .put("id", m.id)
                .put("trackKey", m.trackKey)
                .put("label", m.label)
                .put("startMs", m.startMs)
                .put("endMs", m.endMs ?: -1L)
                .put("createdAtMs", m.createdAtMs)
        )
    }
    val notesArray = JSONArray()
    snapshot.notes.values.take(MAX_MEMORY_NOTES).forEach { n ->
        notesArray.put(
            JSONObject()
                .put("targetKey", n.targetKey)
                .put("title", n.title)
                .put("note", n.note)
                .put("updatedAtMs", n.updatedAtMs)
        )
    }
    return JSONObject()
        .put("version", 1)
        .put("moments", momentsArray)
        .put("notes", notesArray)
}

internal fun parseMomentsAndNotes(json: JSONObject?): MomentsAndNotesSnapshot {
    if (json == null) return MomentsAndNotesSnapshot()
    val moments = ArrayList<TrackMoment>()
    val momentsJson = json.optJSONArray("moments")
    if (momentsJson != null) {
        for (i in 0 until minOf(momentsJson.length(), MAX_TOTAL_MOMENTS)) {
            val item = momentsJson.optJSONObject(i) ?: continue
            val trackKey = item.optString("trackKey").trim()
            if (trackKey.isEmpty()) continue
            val startMs = item.optLong("startMs", -1L)
            if (startMs < 0L) continue
            val rawEnd = item.optLong("endMs", -1L)
            val endMs = rawEnd.takeIf { it >= startMs + MIN_LOOP_SPAN_MS }
            val id = item.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
            moments += TrackMoment(
                id = id,
                trackKey = trackKey,
                label = item.optString("label").trim().take(MAX_MOMENT_LABEL_CHARS),
                startMs = startMs,
                endMs = endMs,
                createdAtMs = item.optLong("createdAtMs", 0L).coerceAtLeast(0L)
            )
        }
    }
    val notes = LinkedHashMap<String, MusicMemoryNote>()
    val notesJson = json.optJSONArray("notes")
    if (notesJson != null) {
        for (i in 0 until minOf(notesJson.length(), MAX_MEMORY_NOTES)) {
            val item = notesJson.optJSONObject(i) ?: continue
            val key = item.optString("targetKey").trim()
            val note = item.optString("note").trim().take(MAX_MEMORY_NOTE_CHARS)
            if (key.isEmpty() || note.isEmpty()) continue
            notes[key] = MusicMemoryNote(
                targetKey = key,
                title = item.optString("title").trim().take(120),
                note = note,
                updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L)
            )
        }
    }
    return MomentsAndNotesSnapshot(moments = moments, notes = notes)
}

internal class TrackMomentsAndNotesStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "levyra_moments_notes.json")
    private val lock = Any()
    private val _snapshot = MutableStateFlow(MomentsAndNotesSnapshot())
    val snapshot: StateFlow<MomentsAndNotesSnapshot> = _snapshot.asStateFlow()

    suspend fun load(): MomentsAndNotesSnapshot = withContext(Dispatchers.IO) {
        val loaded = synchronized(lock) {
            if (!file.isFile || file.length() !in 1L..2_000_000L) {
                MomentsAndNotesSnapshot()
            } else {
                runCatching { parseMomentsAndNotes(JSONObject(file.readText(Charsets.UTF_8))) }
                    .onFailure { Timber.w(it, "Failed reading moments and notes") }
                    .getOrDefault(MomentsAndNotesSnapshot())
            }
        }
        _snapshot.value = loaded
        loaded
    }

    suspend fun addMoment(
        trackKey: String,
        label: String,
        startMs: Long,
        endMs: Long?
    ): TrackMoment? {
        val cleanKey = trackKey.trim()
        if (cleanKey.isEmpty() || startMs < 0L) return null
        val safeEnd = endMs?.takeIf { it >= startMs + MIN_LOOP_SPAN_MS }
        val moment = TrackMoment(
            id = UUID.randomUUID().toString(),
            trackKey = cleanKey,
            label = label.trim().take(MAX_MOMENT_LABEL_CHARS),
            startMs = startMs,
            endMs = safeEnd,
            createdAtMs = System.currentTimeMillis()
        )
        mutate { current ->
            val others = current.moments.filter { it.trackKey != cleanKey }
            val forTrack = (current.moments.filter { it.trackKey == cleanKey } + moment)
                .sortedBy { it.startMs }
                .takeLast(MAX_MOMENTS_PER_TRACK)
            val combined = (others + forTrack).takeLast(MAX_TOTAL_MOMENTS)
            current.copy(moments = combined)
        }
        return moment
    }

    suspend fun deleteMoment(momentId: String) {
        mutate { current -> current.copy(moments = current.moments.filterNot { it.id == momentId }) }
    }

    suspend fun saveNote(targetKey: String, title: String, note: String) {
        val cleanKey = targetKey.trim()
        val cleanNote = note.trim().take(MAX_MEMORY_NOTE_CHARS)
        if (cleanKey.isEmpty()) return
        mutate { current ->
            val next = LinkedHashMap(current.notes)
            if (cleanNote.isEmpty()) {
                next.remove(cleanKey)
            } else {
                next[cleanKey] = MusicMemoryNote(
                    targetKey = cleanKey,
                    title = title.trim().take(120),
                    note = cleanNote,
                    updatedAtMs = System.currentTimeMillis()
                )
                while (next.size > MAX_MEMORY_NOTES) {
                    val oldestKey = next.entries.minByOrNull { it.value.updatedAtMs }?.key ?: break
                    next.remove(oldestKey)
                }
            }
            current.copy(notes = next)
        }
    }

    suspend fun replaceAll(incoming: MomentsAndNotesSnapshot) {
        mutate { incoming }
    }

    private suspend fun mutate(transform: (MomentsAndNotesSnapshot) -> MomentsAndNotesSnapshot) {
        withContext(Dispatchers.IO) {
            synchronized(lock) {
                val updated = transform(_snapshot.value)
                persistLocked(updated)
                _snapshot.value = updated
            }
        }
    }

    private fun persistLocked(snapshot: MomentsAndNotesSnapshot) {
        val atomic = AtomicFile(file)
        var output: FileOutputStream? = null
        try {
            output = atomic.startWrite()
            output.write(serializeMomentsAndNotes(snapshot).toString().toByteArray(Charsets.UTF_8))
            atomic.finishWrite(output)
            output = null
        } catch (error: Throwable) {
            output?.let(atomic::failWrite)
            Timber.w(error, "Failed persisting moments and notes")
        }
    }
}
