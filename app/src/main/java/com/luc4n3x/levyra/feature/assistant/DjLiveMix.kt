package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import android.net.Uri
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import java.io.IOException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import timber.log.Timber

internal fun adaptDjTail(current: Track, next: List<Track>, prefer: Boolean, pinned: Set<String>): List<Track> {
    fun similarity(track: Track): Int {
        val artist = if (current.artist.isNotBlank() && track.artist.equals(current.artist, true)) 90 else 0
        val genre = if (current.genre.isNotBlank() && track.genre.equals(current.genre, true)) 45 else 0
        val energy = if (current.energy > 0 && track.energy > 0) 40 - abs(current.energy - track.energy) else 0
        return artist + genre + energy
    }
    val window = next.take(12)
    val ranked = window.withIndex().filterNot { it.value.streamUrl in pinned }
        .sortedBy { it.index * 5 + similarity(it.value) * (if (prefer) -1 else 1) }.iterator()
    return window.map { if (it.streamUrl in pinned) it else ranked.next().value } + next.drop(window.size)
}

internal class DjLiveMix(snapshot: PlaybackQueueSnapshot, val first: Int, private val pinned: Set<String>) {
    private val space = snapshot.spaceId
    private val size = snapshot.tracks.size
    private var generation = snapshot.generation

    fun valid(queue: PlaybackQueueSnapshot) = queue.spaceId == space && queue.generation == generation &&
        queue.tracks.size == size && !queue.shuffleEnabled && queue.currentIndex >= first - 1

    fun decision(queue: PlaybackQueueSnapshot, track: Track, prefer: Boolean): List<Track>? {
        if (!valid(queue) || queue.currentIndex < first) return null
        val current = queue.currentTrack ?: return null
        if (playbackQueueIdentity(track) != playbackQueueIdentity(current)) return null
        val next = queue.tracks.subList(queue.currentIndex + 1, size)
        val reordered = adaptDjTail(current, next, prefer, pinned)
        return reordered.takeIf { it != next }
    }

    fun updated(queue: PlaybackQueueSnapshot) {
        generation = queue.generation
    }
}

internal suspend fun warmDjTrack(context: Context, track: Track) = withContext(Dispatchers.IO) {
    if (!isLocalPlaybackUri(track.streamUrl) || !context.canAnalyzeMusic()) return@withContext
    val uri = Uri.parse(track.streamUrl)
    if (uri.scheme != "file" && (uri.scheme != "content" || uri.authority != "media")) return@withContext
    try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(32 * 1024)
            repeat(3) {
                currentCoroutineContext().ensureActive()
                if (stream.read(buffer) <= 0) return@use
            }
        }
    } catch (failure: IOException) {
        Timber.w("DJ prefetch unavailable (%s)", failure.javaClass.simpleName)
    } catch (_: SecurityException) {
        Timber.w("DJ prefetch permission changed")
    }
}
