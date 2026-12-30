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
    random: Random = Random.Default
): List<Track> {
    val bonuses = HashMap<String, Int>()
    val pool = candidates.asSequence()
        .filter { isLocalPlaybackUri(it.streamUrl) && it.streamUrl !in unavailable }
        .filterNot { exclusions.excludesTrack(it) || rules.reasonFor(it) != null || profile.feedback.isExplicitlyAvoided(it) }
        .distinctBy { it.streamUrl }
        .distinctBy { ListenIdentity.trackKey(it.id, it.title, it.artist) }
        .distinctBy(LevyraPersonalOrbit::identityKey)
        .toList()
    for (track in pool) {
        val genreMatch = current != null && track.genre.isNotBlank() && track.genre.equals(current.genre, ignoreCase = true)
        val similarEnergy = current != null && current.energy > 0 && track.energy > 0 && abs(track.energy - current.energy) <= 10
        val usualArtist = contextArtist.isNotBlank() && track.artist.equals(contextArtist, ignoreCase = true)
        var bonus = random.nextInt(16)
        if (genreMatch) bonus += 24
        if (similarEnergy) bonus += 12
        if (usualArtist) bonus += 32
        bonuses[ListenIdentity.trackKey(track.id, track.title, track.artist)] = bonus
    }
    val ranked = ListeningSignalRanker.rank(
        candidates = pool,
        profile = profile,
        limit = 30,
        artistRunLimit = 1,
        bonusScores = bonuses
    )
    if (current == null || ranked.size < 2 || LevyraPersonalOrbit.identityKey(ranked.first()) != LevyraPersonalOrbit.identityKey(current)) {
        return ranked
    }
    return ranked.drop(1) + ranked.first()
}
