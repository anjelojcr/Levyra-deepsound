package com.luc4n3x.levyra.domain

import java.text.Normalizer
import kotlin.math.abs

internal data class FlowRequest(
    val description: String = "",
    val mood: String? = null,
    val forgotten: Boolean = false,
    val infinite: Boolean = false,
    val capsuleDays: Int = 0,
    val activity: FlowActivity? = null,
    val minutes: Int = 0,
    val discovery: Boolean = false
)

internal enum class FlowActivity(val titleKey: String, val energy: Int, val styles: Set<String>) {
    Workout("collectionWorkout", 85, setOf("dance", "rock", "workout", "house", "edm")),
    Drive("driveMode", 63, setOf("pop", "indie", "rock", "road", "drive")),
    Focus("collectionFocus", 35, setOf("piano", "ambient", "instrumental", "lofi")),
    Party("collectionParty", 90, setOf("dance", "party", "reggaeton", "disco", "techno")),
    Relax("collectionChill", 22, setOf("chill", "ambient", "sleep", "acoustic"))
}

internal data class FlowLibrary(
    val candidates: List<Track>,
    val profile: ListeningSignalProfile,
    val contextArtist: String,
    val current: Track?,
    val exclusions: ArtistExclusions,
    val rules: ContentFilterRules,
    val unavailable: Set<String>,
    val moods: List<Mood>,
    val week: ListeningDna
)

internal fun capsuleKeys(events: List<ListenEvent>, days: Int, now: Long): Map<String, Long> {
    val center = now - days * 86_400_000L
    return events.asSequence()
        .filter { it.startedAt in (center - 7L * 86_400_000L)..(center + 7L * 86_400_000L) }
        .filter { ListenPlayPolicy.isCountedPlay(it.listenedMs, it.trackDurationMs, it.completed) }
        .associate { ListenIdentity.trackKey(it) to it.startedAt }
}

internal fun isForgotten(lastPlayed: Long?, now: Long): Boolean =
    lastPlayed != null && lastPlayed > 0 && now - lastPlayed >= 30L * 86_400_000

private val accents = Regex("""[\u0300-\u036F]+""")
private val separators = Regex("""[^\p{L}\p{N}]+""")
private val yearPattern = Regex("""\b(19\d{2}|20\d{2})(s)?\b""")
private val fillers = setOf("quiero", "del", "los", "las", "anos", "viajar", "escuchar", "pon", "from", "years", "musica", "canciones", "para", "con", "por", "una", "music", "songs", "for", "the", "and", "with")
private val descriptions = mapOf(
    "chill" to setOf("tranquila", "tranquilo", "relajar", "relajante", "calma", "suave", "relax", "soft", "calm", "sleep", "dormir", "acoustic", "acustico", "jazz", "lofi", "piano", "ambient"),
    "drive" to setOf("conducir", "manejar", "carretera", "viaje", "noche", "nocturna", "road", "night", "driving", "synthwave"),
    "gym" to setOf("entrenar", "gimnasio", "correr", "energia", "energica", "workout", "running", "rock", "metal"),
    "party" to setOf("fiesta", "bailar", "baile", "dance", "reggaeton", "edm", "salsa", "cumbia", "house"),
    "focus" to setOf("concentracion", "estudiar", "trabajar", "instrumental", "study", "work", "classical", "clasica"),
    "romance" to setOf("romance", "romantica", "romantico", "amor", "balada", "bolero", "bachata", "love", "romantic", "ballad"),
    "sad" to setOf("triste", "tristes", "melancolia", "balada", "ballad", "heartbreak")
)

private fun words(text: String): Set<String> =
    separators.split(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(accents, ""))
        .filterTo(linkedSetOf()) { it.isNotBlank() && it !in fillers && (it.length >= 3 || it.first().code > 255) }

internal class FlowDescription(request: FlowRequest, moods: List<Mood>) {
    private val year = yearPattern.find(request.description.lowercase())
    private val first = year?.groupValues?.get(1)?.toInt()
    private val decade = year != null && (year.groupValues[2].isNotEmpty() ||
        request.description.lowercase().contains("los " + year.value) ||
        request.description.lowercase().contains("años " + year.value))
    private val terms = words(yearPattern.replace(request.description.lowercase(), ""))
    private val romance = descriptions.getValue("romance").takeIf { it.any(terms::contains) }
    private val selected = moods.filter { mood ->
        if (request.mood != null) mood.id == request.mood
        else terms.isNotEmpty() && (words(mood.title).any(terms::contains) ||
            mood.id in terms || descriptions[mood.id].orEmpty().any(terms::contains))
    }
    private val tags = selected.map { mood ->
        mood.tags + descriptions[mood.id].orEmpty() + words(mood.title) + mood.id
    }
    private val active = request.description.isNotBlank() || request.mood != null

    fun score(track: Track): Int {
        if (!active) return 0
        if (first != null) {
            val released = track.year.ifBlank { track.releaseDate }.take(4).toIntOrNull() ?: return -1
            if (released !in first..(first + if (decade) 9 else 0)) return -1
            if (terms.isEmpty() && selected.isEmpty()) return 1
        }
        val metadata = words(track.title + " " + track.artist + " " + track.album + " " + track.genre) + track.moodTags
        val direct = terms.count(metadata::contains)
        val matches = tags.count { it.any(metadata::contains) } + if (romance?.any(metadata::contains) == true) 1 else 0
        val energy = track.energy > 0 && selected.any { abs(track.energy - it.energyTarget) <= 12 }
        if (direct == 0 && matches == 0 && !energy) return -1
        return direct * 90 + matches * 60 + if (energy) 20 else 0
    }
}
