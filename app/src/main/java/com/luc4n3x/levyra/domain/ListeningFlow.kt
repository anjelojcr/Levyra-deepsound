package com.luc4n3x.levyra.domain

import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import kotlin.math.abs
import kotlin.random.Random

internal fun buildListeningFlow(
    candidates: List<Track>,
    profile: ListeningSignalProfile,
    contextArtist: String,
    current: Track?,
    exclusions: ArtistExclusions,
    rules: ContentFilterRules,
    unavailable: Set<String>,
    random: Random = Random.Default,
    request: FlowRequest = FlowRequest(),
    moods: List<Mood> = emptyList(),
    lastPlayed: Map<String, Long> = emptyMap(),
    now: Long = System.currentTimeMillis(),
    capsule: Set<String> = emptySet()
): List<Track> {
    val description = FlowDescription(request, moods)
    val bonuses = HashMap<String, Int>()
    val sources = HashSet<String>()
    val identities = HashSet<String>()
    val seenTracks = HashSet<String>()
    val pool = ArrayList<Track>()
    for (track in candidates) {
        if (!isLocalPlaybackUri(track.streamUrl) || track.streamUrl in unavailable ||
            exclusions.excludesTrack(track) || rules.reasonFor(track) != null ||
            profile.feedback.isExplicitlyAvoided(track) || !sources.add(track.streamUrl)
        ) continue
        val key = ListenIdentity.trackKey(track.id, track.title, track.artist)
        if (request.capsuleDays != 0 && key !in capsule) continue
        if (request.forgotten && !isForgotten(lastPlayed[key], now)) continue
        val relevance = description.score(track)
        if (relevance < 0) continue
        if (!seenTracks.add(key) || !identities.add(LevyraPersonalOrbit.identityKey(track))) continue
        pool.add(track)
        val genreMatch = current != null && track.genre.isNotBlank() && track.genre.equals(current.genre, ignoreCase = true)
        val similarEnergy = current != null && current.energy > 0 && track.energy > 0 && abs(track.energy - current.energy) <= 10
        val usualArtist = contextArtist.isNotBlank() && track.artist.equals(contextArtist, ignoreCase = true)
        var bonus = random.nextInt(16) + relevance
        if (genreMatch) bonus += 24
        if (similarEnergy) bonus += 12
        if (usualArtist) bonus += 32
        request.activity?.let { activity ->
            if (track.energy > 0) bonus += 96 - 2 * abs(activity.energy - track.energy)
            if (track.genre.lowercase() in activity.styles || track.moodTags.any { it.lowercase() in activity.styles }) bonus += 95
            if (activity == FlowActivity.Focus && track.vocal > 0) bonus -= track.vocal / 2
        }
        if (request.discovery) {
            val recent = lastPlayed[key]
            bonus += when {
                recent == null -> 80
                now - recent < 86_400_000L -> -160
                now - recent < 7L * 86_400_000L -> -90
                else -> 20
            }
        }
        bonuses[key] = bonus
    }
    val front = ListeningSignalRanker.rank(
        candidates = pool,
        profile = profile,
        limit = if (request.infinite || request.minutes > 0) 90 else 30,
        artistRunLimit = 1,
        bonusScores = bonuses
    )
    val ranked = if (request.infinite && pool.size > front.size) {
        val window = front.mapTo(hashSetOf()) { it.streamUrl }
        front + pool.asSequence()
            .filterNot { it.streamUrl in window || profile.isSuppressed(it) || profile.isArtistSuppressed(it.artist) }
            .sortedByDescending { bonuses[ListenIdentity.trackKey(it.id, it.title, it.artist)] ?: 0 }
            .toList()
    } else front
    if (request.minutes > 0) return timedMix(ranked, request.minutes)
    if (request.description.isNotBlank() || current == null || ranked.size < 2 || LevyraPersonalOrbit.identityKey(ranked.first()) != LevyraPersonalOrbit.identityKey(current)) {
        return ranked
    }
    return ranked.drop(1) + ranked.first()
}

internal fun timedMix(ranked: List<Track>, minutes: Int): List<Track> {
    val target = minutes * 60_000L
    val selected = mutableListOf<Track>()
    var left = target
    for (track in ranked) {
        if (track.durationMs !in 1L..left) continue
        selected.add(track)
        left -= track.durationMs
        if (left == 0L) return selected
    }
    if (selected.isEmpty()) return selected
    val alternatives = ranked.filter { it.durationMs > 0L && it !in selected }
    for (index in selected.indices.reversed()) {
        val current = selected[index]
        val match = alternatives.filter { it.durationMs in (current.durationMs + 1)..(current.durationMs + left) }
            .maxByOrNull { it.durationMs } ?: continue
        selected[index] = match
        break
    }
    return selected
}
