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
    now: Long = System.currentTimeMillis()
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
        bonuses[key] = bonus
    }
    val ranked = ListeningSignalRanker.rank(
        candidates = pool,
        profile = profile,
        limit = if (request.infinite) 90 else 30,
        artistRunLimit = 1,
        bonusScores = bonuses
    )
    if (request.description.isNotBlank() || current == null || ranked.size < 2 || LevyraPersonalOrbit.identityKey(ranked.first()) != LevyraPersonalOrbit.identityKey(current)) {
        return ranked
    }
    return ranked.drop(1) + ranked.first()
}
