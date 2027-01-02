package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import com.luc4n3x.levyra.data.ListeningPulseStore
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.LocalSound
import java.time.LocalDate
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import timber.log.Timber
import org.json.JSONObject

internal data class DjRecipe(val name: String, val plan: DjPlan) {
    fun encode(): JSONObject = JSONObject().put("name", name)
        .put("minutes", plan.minutes).put("curve", JSONArray(plan.curve))
        .put("downloads", plan.downloads).put("favorites", plan.favorites)
        .put("forgotten", plan.forgotten).put("unique", plan.unique)
        .put("similar", plan.similar).put("genre", plan.genre)
}

internal fun decodeRecipes(rows: JSONArray): List<DjRecipe> = buildList {
    for (index in 0 until minOf(rows.length(), 8)) {
        val row = rows.optJSONObject(index) ?: continue
        val name = row.optString("name").trim().take(80)
        if (name.isNotEmpty()) add(DjRecipe(name, applyDjPlan(DjPlan(), row)))
    }
}

internal data class DjRecallResult(val songs: List<Track>, val summary: String)

internal class DjTools(context: Context) {
    private val app = context.applicationContext
    val localModel = DjLocalModel(app)
    private val preferences by lazy { app.getSharedPreferences("dj_studio_v1", Context.MODE_PRIVATE) }
    private val audio = DjAudioIndex(app)
    val charging get() = preferences.getBoolean("charging", false)
    val live get() = preferences.getBoolean("live", false)

    fun setLive(enabled: Boolean) {
        preferences.edit().putBoolean("live", enabled).apply()
    }

    fun setCharging(enabled: Boolean) {
        preferences.edit().putBoolean("charging", enabled).apply()
        scheduleDjScan(app, enabled)
    }

    fun recipes(): List<DjRecipe> = try {
        decodeRecipes(JSONArray(preferences.getString("daily", "[]") ?: "[]"))
    } catch (_: JSONException) {
        Timber.w("Could not read daily DJ rules")
        emptyList()
    }

    fun saveRecipes(list: List<DjRecipe>) {
        preferences.edit().putString("daily", JSONArray(list.take(8).map { it.encode() }).toString()).apply()
    }

    fun votes(): Map<String, Int> {
        val entries = try {
            JSONObject(preferences.getString("votes", "{}") ?: "{}")
        } catch (_: JSONException) {
            Timber.w("Could not read DJ votes")
            return emptyMap()
        }
        return entries.keys().asSequence().take(100).associateWith { entries.optInt(it).coerceIn(-4, 4) }
    }

    fun vote(preferred: Track, other: Track) {
        preferences.edit().putString("votes", JSONObject(preferredArtists(votes(), preferred.artist, other.artist)).toString()).apply()
    }

    fun resetVotes() {
        preferences.edit().remove("votes").apply()
    }

    suspend fun cacheBytes(): Long = withContext(Dispatchers.IO) {
        localModel.cacheBytes() + listOf(DJ_SEGMENTS, "dj_signal_v1", DJ_CATALOG).sumOf { name ->
            File(app.applicationInfo.dataDir, "shared_prefs/$name.xml").length()
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        localModel.clearCache()
        audio.clear()
        app.getSharedPreferences("dj_signal_v1", Context.MODE_PRIVATE).edit().clear().apply()
        app.getSharedPreferences(DJ_CATALOG, Context.MODE_PRIVATE).edit().clear().apply()
    }

    suspend fun history(range: DjRecall, library: AssistantLibraryContext): DjRecallResult = withContext(Dispatchers.IO) {
        val events = range.matching(ListeningPulseStore(app).eventsWindow(9))
        val matches = if (events.isEmpty()) emptyList() else range.tracks(events, library.catalog(false, false))
        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
        val summary = events.take(12).joinToString("\n") {
            time.format(java.util.Date(it.startedAt)) + " · " + it.title + " · " + it.artist
        }
        DjRecallResult(matches, summary)
    }

    suspend fun clips(library: AssistantLibraryContext, start: Track, end: Track?, offset: Long, minutes: Int): List<Track> =
        withContext(Dispatchers.Default) {
            val pool = library.catalog(false, false)
            val from = pool.firstOrNull { it.track.streamUrl == start.streamUrl } ?: return@withContext emptyList()
            if (end == null) {
                if (!app.canAnalyzeMusic()) return@withContext emptyList()
                val segment = LocalSound.djSegment(app, from.track, offset) ?: return@withContext emptyList()
                val clips = audio.scan(pool.filterNot { it.track.streamUrl == start.streamUrl }, 10, false)
                return@withContext soundMatches(DjClip(start, segment), clips)
            }
            val endpoints = setOf(start.streamUrl, end.streamUrl)
            val clips = audio.scan(pool, (minutes / 3 + 5).coerceIn(8, 24), false, endpoints)
            val first = clips.firstOrNull { it.track.streamUrl == start.streamUrl } ?: return@withContext emptyList()
            val last = clips.firstOrNull { it.track.streamUrl == end.streamUrl } ?: return@withContext emptyList()
            djJourney(first, last, clips, minutes)
        }

    suspend fun daily(session: DjSession, recipe: DjRecipe, library: AssistantLibraryContext, learn: Boolean): List<Track> =
        session.prepare(library.copy(currentTrack = null), recipe.plan, emptyList(), emptySet(), false, learn,
            day = LocalDate.now().toEpochDay())
}
