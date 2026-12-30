package com.luc4n3x.levyra.domain

import java.text.Normalizer
import kotlin.math.abs

internal data class FlowRequest(
    val description: String = "",
    val mood: String? = null,
    val forgotten: Boolean = false,
    val infinite: Boolean = false
)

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

internal fun isForgotten(lastPlayed: Long?, now: Long): Boolean =
    lastPlayed != null && lastPlayed > 0 && now - lastPlayed >= 30L * 86_400_000

private val accents = Regex("""[\u0300-\u036F]+""")
private val separators = Regex("""[^\p{L}\p{N}]+""")
private val fillers = setOf("musica", "canciones", "para", "con", "por", "una", "music", "songs", "for", "the", "and", "with")
private val descriptions = mapOf(
    "chill" to setOf("tranquila", "tranquilo", "relajar", "relajante", "calma", "suave", "relax", "soft", "calm", "sleep", "dormir", "acoustic", "acustico", "jazz", "lofi", "piano", "ambient"),
    "drive" to setOf("conducir", "manejar", "carretera", "viaje", "noche", "nocturna", "road", "night", "driving", "synthwave"),
    "gym" to setOf("entrenar", "gimnasio", "correr", "energia", "energica", "workout", "running", "rock", "metal"),
    "party" to setOf("fiesta", "bailar", "baile", "dance", "reggaeton", "edm", "salsa", "cumbia", "house"),
    "focus" to setOf("concentracion", "estudiar", "trabajar", "instrumental", "study", "work", "classical", "clasica"),
    "sad" to setOf("triste", "tristes", "melancolia", "balada", "ballad", "heartbreak")
)

private fun words(text: String): Set<String> =
    separators.split(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(accents, ""))
        .filterTo(linkedSetOf()) { it.isNotBlank() && it !in fillers && (it.length >= 3 || it.first().code > 255) }

internal class FlowDescription(request: FlowRequest, moods: List<Mood>) {
    private val terms = words(request.description)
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
        val metadata = words(track.title + " " + track.artist + " " + track.album + " " + track.genre) + track.moodTags
        val direct = terms.count(metadata::contains)
        val matches = tags.count { it.any(metadata::contains) }
        val energy = track.energy > 0 && selected.any { abs(track.energy - it.energyTarget) <= 12 }
        if (direct == 0 && matches == 0 && !energy) return -1
        return direct * 90 + matches * 60 + if (energy) 20 else 0
    }
}
