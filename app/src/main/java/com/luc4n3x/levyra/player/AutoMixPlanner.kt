package com.luc4n3x.levyra.player

import com.luc4n3x.levyra.automix.plan.MixIntensity
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.normalizeListeningGenre
import com.luc4n3x.levyra.domain.RepeatMode
import com.luc4n3x.levyra.domain.Track
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class AutoMixPlan(val transitionMs: Long, val preloadLeadMs: Long)
data class CrossfadeGains(val outgoing: Float, val incoming: Float)

private val danceGenres = setOf("dance", "dance pop", "edm", "electronic", "house", "deep house", "techno", "trance", "disco", "drum and bass")
private val gentleGenres = setOf("ambient", "classical", "clásica", "acoustic", "folk", "jazz", "piano", "soundtrack")

internal fun LevyraAudioSettings.transitionIntensity(
    outgoing: String,
    incoming: String,
    fallback: MixIntensity = autoMixIntensity
): MixIntensity {
    if (!autoMixByGenre) return fallback
    val from = normalizeListeningGenre(outgoing).lowercase()
    val to = normalizeListeningGenre(incoming).lowercase()
    return when {
        from.isEmpty() || to.isEmpty() -> fallback
        from in gentleGenres || to in gentleGenres -> MixIntensity.SUBTLE
        from in danceGenres && to in danceGenres -> MixIntensity.CLUB
        from != to -> MixIntensity.SUBTLE
        else -> fallback
    }
}

internal fun planAutoMix(
    current: Track,
    next: Track?,
    settings: LevyraAudioSettings,
    repeatMode: RepeatMode,
    videoMode: Boolean,
    lowRam: Boolean,
    shuffleEnabled: Boolean = false
): AutoMixPlan? {
    val normalized = settings.normalized()
    if (!normalized.gaplessEnabled || normalized.crossfadeSeconds <= 0 || next == null) return null
    if (repeatMode == RepeatMode.One || videoMode || lowRam || current.durationMs <= MIN_TRACK_MS) return null
    if (continuesSameRelease(current, next, shuffleEnabled)) return null
    val base = normalized.crossfadeSeconds * 1_000L
    val adaptive = if (normalized.djSoftMode) {
        val energyDistance = abs(current.energy - next.energy)
        val vocalOverlap = (current.vocal + next.vocal) / 2
        when {
            vocalOverlap >= 70 -> base - 1_500L
            energyDistance <= 15 -> base + 1_500L
            energyDistance >= 45 -> base - 1_000L
            else -> base
        }
    } else base
    val genreAdjustment = if (normalized.autoMixEnabled) {
        when (normalized.transitionIntensity(current.genre, next.genre, MixIntensity.BALANCED)) {
            MixIntensity.CLUB -> 1_500L
            MixIntensity.SUBTLE -> -1_500L
            MixIntensity.BALANCED -> 0L
        }
    } else 0L
    val transition = (adaptive + genreAdjustment).coerceIn(MIN_TRANSITION_MS, MAX_TRANSITION_MS)
        .coerceAtMost(current.durationMs / 4L)
    return AutoMixPlan(
        transitionMs = transition,
        preloadLeadMs = (transition + PRELOAD_MARGIN_MS).coerceAtMost(MAX_PRELOAD_LEAD_MS)
    )
}

internal fun continuesSameRelease(current: Track, next: Track, shuffleEnabled: Boolean): Boolean {
    val runningOrderKnown = current.trackNumber > 0 && next.trackNumber > 0
    val sameRelease = catalogIdentityMatch(current.albumBrowseId, next.albumBrowseId)
        ?: catalogIdentityMatch(current.upc, next.upc)
        ?: (runningOrderKnown && sameTitledRelease(current, next))
    if (!sameRelease) return false
    return if (runningOrderKnown) followsInRunningOrder(current, next) else !shuffleEnabled
}

private fun catalogIdentityMatch(first: String, second: String): Boolean? {
    val left = first.trim()
    val right = second.trim()
    if (left.isEmpty() || right.isEmpty()) return null
    return left.equals(right, ignoreCase = true)
}

private fun sameTitledRelease(current: Track, next: Track): Boolean =
    catalogIdentityMatch(current.album, next.album) == true &&
        catalogIdentityMatch(current.artist, next.artist) == true

private fun followsInRunningOrder(current: Track, next: Track): Boolean {
    val currentDisc = current.discNumber
    val nextDisc = next.discNumber
    val sameDisc = currentDisc == nextDisc || currentDisc <= 0 || nextDisc <= 0
    if (sameDisc && next.trackNumber == current.trackNumber + 1) return true
    return currentDisc > 0 && nextDisc == currentDisc + 1 && next.trackNumber == 1
}

internal fun equalPowerCrossfade(progress: Float): CrossfadeGains {
    val t = progress.coerceIn(0f, 1f)
    val angle = t * (PI.toFloat() / 2f)
    return CrossfadeGains(outgoing = cos(angle), incoming = sin(angle))
}

private const val MIN_TRACK_MS = 30_000L
private const val MIN_TRANSITION_MS = 800L
private const val MAX_TRANSITION_MS = 12_000L
private const val PRELOAD_MARGIN_MS = 8_000L
private const val MAX_PRELOAD_LEAD_MS = 20_000L
