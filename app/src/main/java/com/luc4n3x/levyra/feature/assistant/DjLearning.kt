package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.Track
import kotlin.math.exp
import kotlin.math.roundToInt

internal data class DjOptions(
    val learn: Boolean = false,
    val surroundings: Boolean = false,
    val announce: Boolean = false
)

internal fun djTrainingLimit(lowRam: Boolean, memoryMb: Int): Int = when {
    lowRam || memoryMb < 192 -> 128
    memoryMb < 384 -> 512
    else -> 2048
}

internal class DjTaste private constructor() {
    private val artists = HashMap<String, Double>()
    private val genres = HashMap<String, Double>()
    private val energy = DoubleArray(5)

    fun bonus(row: DjCandidate, artist: String): Int {
        val score = predict(artist, row.track.genre.trim().lowercase(), row.energy)
        return (score * 8).roundToInt().coerceIn(-12, 18)
    }

    private fun predict(artist: String, genre: String, level: Int): Double =
        (artists[artist] ?: 0.0) + (genres[genre] ?: 0.0) +
            if (level in 1..100) energy[(level - 1) / 20] else 0.0

    private fun update(artist: String, genre: String, level: Int, gradient: Double) {
        if (artist.isNotEmpty()) artists[artist] = ((artists[artist] ?: 0.0) * 0.99 + gradient).coerceIn(-2.0, 2.0)
        if (genre.isNotEmpty()) genres[genre] = ((genres[genre] ?: 0.0) * 0.99 + gradient * 0.45).coerceIn(-0.8, 0.8)
        if (level in 1..100) {
            val bin = (level - 1) / 20
            energy[bin] = (energy[bin] * 0.99 + gradient * 0.2).coerceIn(-0.5, 0.5)
        }
    }

    private fun learn(preferred: Track, background: DjCandidate, rate: Double) {
        if (preferred.streamUrl.isNotBlank() && preferred.streamUrl == background.track.streamUrl) return
        val artist = preferred.artist.trim().lowercase()
        val genre = preferred.genre.trim().lowercase()
        val otherArtist = background.track.artist.trim().lowercase()
        val otherGenre = background.track.genre.trim().lowercase()
        val difference = predict(artist, genre, preferred.energy) - predict(otherArtist, otherGenre, background.energy)
        val gradient = rate / (1.0 + exp(difference))
        update(artist, genre, preferred.energy, gradient)
        update(otherArtist, otherGenre, background.energy, -gradient)
    }

    companion object {
        fun fit(favorites: List<Track>, recent: List<Track>, library: List<DjCandidate>, limit: Int): DjTaste? {
            if (library.size < 2 || (favorites.isEmpty() && recent.isEmpty())) return null
            val model = DjTaste()
            repeat(3) { epoch ->
                var index = epoch % library.size
                fun train(tracks: List<Track>, rate: Double) {
                    for (position in 0 until minOf(tracks.size, limit)) {
                        model.learn(tracks[position], library[index], rate)
                        index = (index + 997) % library.size
                    }
                }
                train(favorites, 0.65)
                train(recent, 0.28)
            }
            return model
        }
    }
}

internal class DjTrainingCache {
    private var key: Long? = null
    private var cached: DjTaste? = null

    fun get(favorites: List<Track>, recent: List<Track>, pool: List<DjCandidate>, limit: Int): DjTaste? {
        var signature = limit.toLong()
        fun add(n: Int) {
            signature = signature * 1000003 + n
        }
        fun track(song: Track) {
            add(song.streamUrl.hashCode())
            add(song.artist.hashCode())
            add(song.genre.hashCode())
            add(song.energy)
        }
        for (history in listOf(favorites, recent)) {
            add(history.size)
            for (i in 0 until minOf(history.size, limit)) track(history[i])
        }
        add(pool.size)
        for (row in pool) {
            track(row.track)
            add(row.energy)
        }
        if (signature != key) {
            cached = DjTaste.fit(favorites, recent, pool, limit)
            key = signature
        }
        return cached
    }
}
