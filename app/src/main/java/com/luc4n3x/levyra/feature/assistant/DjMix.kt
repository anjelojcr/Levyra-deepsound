package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.domain.Track
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class DjPlan(
    val minutes: Int = 45,
    val curve: List<Int> = listOf(35, 55, 85, 65, 35),
    val downloads: Boolean = false,
    val favorites: Boolean = false,
    val forgotten: Boolean = false,
    val unique: Boolean = false,
    val similar: Boolean = false,
    val genre: String = "",
    val replaceLast: Int = 0
)

internal data class DjCandidate(
    val track: Track,
    val energy: Int,
    val bpm: Int?,
    val favorite: Boolean,
    val forgotten: Boolean,
    val savedAt: Long = 0,
    val size: Long = 0
)

private val accents = Regex("\\p{M}+")
private val minuteCount = Regex("""\b(\d{1,3})\s*(?:m|min|mins|minutos?|minutes?)\b""")
private val hourCount = Regex("""\b(\d{1,2}|una?|one|two|dos)\s*(?:h|horas?|hours?)\b""")
private val lastCount = Regex("""(?:ultim[oa]s?|last)\s+(\d{1,3}|uno|una|dos|tres|cuatro|cinco|diez|one|two|three|four|five|ten)\b""")
private val numbers = mapOf("uno" to 1, "una" to 1, "un" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4,
    "cinco" to 5, "diez" to 10, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "ten" to 10)
private val genres = listOf("reggaeton", "rock", "salsa", "pop", "jazz", "metal", "cumbia", "dance", "hip hop", "rap", "techno", "house", "electronica")
internal fun clean(text: String): String {
    val lower = text.lowercase()
    return if (lower.all { it.code < 128 }) lower
    else accents.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
}
private fun MatchResult?.number() = this?.groupValues?.get(1)?.let { it.toIntOrNull() ?: numbers[it] }

internal fun djInstruction(text: String): Boolean {
    val query = clean(text)
    return listOf("mix", "mezcla", "sesion", "entren", "workout", "ultimas", "last ", "sin repetir",
        "olvidad", "forgotten", "no escuch", "combina", "parecid", "similar", "que canciones", "which songs",
        "recomienda", "recommend", "mas energia", "menos energia").any(query::contains)
}

internal fun offlinePlan(prompt: String, previous: DjPlan): DjPlan {
    val query = clean(prompt)
    fun mentions(vararg terms: String) = terms.any(query::contains)
    val hours = hourCount.find(query).number()
    val minutes = minuteCount.find(query).number()
    val curve = when {
        mentions("sube", "suba", "aument", "build", "rise") && mentions("baja", "term", "relaj", "cool", "down") ->
            listOf(25, 55, 90, 60, 20)
        mentions("entren", "gym", "workout", "fiesta", "party") -> listOf(50, 75, 90, 95, 75)
        mentions("mas energia", "louder", "higher") -> previous.curve.map { (it + 20).coerceAtMost(100) }
        mentions("menos energia", "lower") -> previous.curve.map { (it - 20).coerceAtLeast(0) }
        mentions("sube", "aument", "build") -> listOf(20, 40, 60, 80, 95)
        mentions("relaj", "suave", "tranquil", "calm", "chill") -> listOf(35, 30, 25, 25, 15)
        else -> previous.curve
    }
    return previous.copy(
        minutes = if (hours == null && minutes == null) previous.minutes else ((hours ?: 0) * 60 + (minutes ?: 0)).coerceIn(1, 240),
        curve = curve,
        downloads = if (mentions("dispositivo", "device", "toda mi", "all songs")) false
            else previous.downloads || mentions("descarga", "download", "offline", "sin conexion"),
        unique = previous.unique || mentions("sin repetir", "no repit", "no repeat", "different artist"),
        favorites = previous.favorites || mentions("favorit"),
        forgotten = previous.forgotten || mentions("olvid", "no escuch", "forgotten", "rarely", "hace meses"),
        similar = previous.similar || mentions("combina con", "similar", "parecid", "like this"),
        genre = genres.firstOrNull { " $it " in " $query " } ?: previous.genre,
        replaceLast = (lastCount.find(query).number() ?: 0).coerceIn(0, 100)
    )
}

internal fun mixKey(track: Track) = clean(track.title.trim()) + "\u0000" + clean(track.artist.trim())

private class RankedCandidate(val row: DjCandidate, val artist: String, val adjustment: Int)

internal fun arrangeMix(
    pool: List<DjCandidate>,
    plan: DjPlan,
    previous: List<Track>,
    current: Track?,
    locked: Set<String>,
    taste: DjTaste? = null,
    votes: Map<String, Int> = emptyMap()
): List<Track> {
    val eligible = pool.filter { isLocalPlaybackUri(it.track.streamUrl) && it.track.durationMs > 0 }
    val available = if (previous.isNotEmpty() && (plan.replaceLast > 0 || locked.isNotEmpty())) {
        eligible.associateBy { it.track.streamUrl }
    } else emptyMap()
    val kept = if (plan.replaceLast > 0) previous.dropLast(plan.replaceLast) else emptyList()
    val fixed = previous.withIndex().filter { (index, track) -> index < kept.size || track.streamUrl in locked }
        .mapNotNull { (index, track) -> available[track.streamUrl]?.let { index to it.track } }.toMap()
    val used = fixed.values.mapTo(hashSetOf(), ::mixKey)
    if (plan.replaceLast > 0) previous.mapTo(used, ::mixKey)
    val artists = fixed.values.mapTo(hashSetOf()) { it.artist.trim().lowercase() }
    if (current != null) used += mixKey(current)
    val genre = clean(plan.genre)
    val candidates = eligible.asSequence()
        .filter { genre.isBlank() || clean(it.track.genre + " " + it.track.title).contains(genre) }
        .filter { !plan.favorites || plan.forgotten || it.favorite }
        .filter { !plan.forgotten || plan.favorites || it.forgotten }
        .filter { !plan.favorites || !plan.forgotten || it.favorite || it.forgotten }
        .filter { used.add(mixKey(it.track)) }
        .map { row ->
            val track = row.track
            val artist = if (plan.unique || taste != null || votes.isNotEmpty()) track.artist.trim().lowercase() else ""
            val similarity = if (plan.similar && current != null) {
                (if (track.artist.equals(current.artist, true)) -42 else 0) +
                    (if (track.genre.isNotBlank() && track.genre.equals(current.genre, true)) -32 else 0) +
                    (if (current.energy > 0) abs(row.energy - current.energy) else 0)
            } else 0
            RankedCandidate(row, artist, similarity - (taste?.bonus(row, artist) ?: 0) - (votes[artist] ?: 0) * 5)
        }.toMutableList()
    val limit = if (plan.replaceLast > 0 && previous.isNotEmpty()) previous.size else 100
    val duration = plan.minutes * 60_000L
    var elapsed = 0L
    val tracks = ArrayList<Track>()
    val lastFixed = fixed.keys.maxOrNull() ?: -1
    var lastBpm: Int? = null
    while (tracks.size < limit && (elapsed < duration || plan.replaceLast > 0 || tracks.size <= lastFixed)) {
        val index = tracks.size
        val target = plan.curve[((elapsed.toDouble() / duration).coerceAtMost(1.0) * plan.curve.lastIndex).roundToInt()]
        val prior = tracks.lastOrNull()?.artist
        val bpm = lastBpm
        val chosen = fixed[index]?.let { available[it.streamUrl] } ?: run {
            var best = -1
            var bestCost = Int.MAX_VALUE
            for (position in candidates.indices) {
                val candidate = candidates[position]
                val row = candidate.row
                val balance = if (plan.favorites && plan.forgotten &&
                    (if (index % 2 == 0) row.favorite else row.forgotten)) -80 else 0
                val base = abs(row.energy - target) + candidate.adjustment + balance
                if (base >= bestCost) continue
                if (plan.unique && candidate.artist in artists) continue
                val transition = if (bpm == null || row.bpm == null) 0 else abs(row.bpm - bpm).coerceAtMost(35)
                val cost = base + transition + if (prior != null && row.track.artist.equals(prior, true)) 65 else 0
                if (cost < bestCost) {
                    bestCost = cost
                    best = position
                }
            }
            if (best < 0) null else candidates.removeAt(best).also {
                if (plan.unique) artists.add(it.artist)
            }.row
        } ?: break
        tracks.add(chosen.track)
        lastBpm = chosen.bpm
        elapsed += chosen.track.durationMs
    }
    for ((index, track) in fixed) if (index >= tracks.size && track !in tracks) tracks.add(track)
    return tracks
}
