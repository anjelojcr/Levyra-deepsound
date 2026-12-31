package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.DownloadOwnership
import com.luc4n3x.levyra.domain.DownloadedTrack
import com.luc4n3x.levyra.domain.Track
import kotlin.math.abs

internal fun downloadKeyFor(track: Track): String {
    val raw = track.id.ifBlank { track.videoUrl.ifBlank { "${track.artist}:${track.title}" } }
    return raw.ifBlank { "unknown-${track.hashCode()}" }
}

internal data class DownloadReview(
    val allowed: List<Track>,
    val fresh: List<Track>,
    val saved: List<Track>,
    val active: List<Track>,
    val similar: List<Track>,
    val repeated: Int
) {
    val needsReview get() = saved.isNotEmpty() || active.isNotEmpty() || similar.isNotEmpty() || repeated > 0
}

private val spaces = Regex("\\s+")

private fun recording(title: String, artist: String): Pair<String, String>? {
    if (title.isBlank() || artist.isBlank()) return null
    fun clean(value: String) = value.trim().lowercase().replace(spaces, " ")
    return clean(title) to clean(artist)
}

internal fun reviewDownloads(
    requested: List<Track>,
    downloads: List<DownloadedTrack>,
    device: List<Track>,
    running: Set<String>,
    skipExisting: Boolean
): DownloadReview {
    val byId = downloads.associateBy { it.trackId }
    val wanted = requested.mapNotNullTo(hashSetOf()) { recording(it.title, it.artist) }
    val durations = hashMapOf<Pair<String, String>, MutableList<Long>>()
    fun remember(title: String, artist: String, duration: Long) {
        if (duration <= 0) return
        val key = recording(title, artist) ?: return
        if (key in wanted) durations.getOrPut(key) { mutableListOf() }.add(duration)
    }
    downloads.forEach { remember(it.title, it.artist, it.durationMs) }
    device.forEach { remember(it.title, it.artist, it.durationMs) }
    val seen = hashSetOf<String>()
    val allowed = mutableListOf<Track>()
    val fresh = mutableListOf<Track>()
    val saved = mutableListOf<Track>()
    val active = mutableListOf<Track>()
    val similar = mutableListOf<Track>()
    var repeated = 0
    for (track in requested) {
        if (track.id.isBlank() && track.videoUrl.isBlank() && track.title.isBlank()) continue
        val key = downloadKeyFor(track)
        val existing = byId[key]
        val identity = recording(track.title, track.artist)
        when {
            !seen.add(key) -> repeated++
            key in running -> active.add(track)
            existing != null && existing.ownership != DownloadOwnership.SMART_OFFLINE -> {
                saved.add(track)
                if (!skipExisting) allowed.add(track)
            }
            else -> {
                allowed.add(track)
                if (existing == null && identity != null && track.durationMs > 0 &&
                    durations[identity]?.any { abs(it - track.durationMs) <= 3000L } == true
                ) similar.add(track) else fresh.add(track)
                remember(track.title, track.artist, track.durationMs)
            }
        }
    }
    return DownloadReview(allowed, fresh, saved, active, similar, repeated)
}
