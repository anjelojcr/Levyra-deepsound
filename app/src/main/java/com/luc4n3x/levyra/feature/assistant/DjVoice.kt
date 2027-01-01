package com.luc4n3x.levyra.feature.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.viewmodel.LevyraUiState
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class DjIntroductions(tracks: List<Track>) {
    private val songs = tracks.associateBy(::playbackQueueIdentity)
    private var last: String? = null

    fun next(song: Track): String? {
        val id = playbackQueueIdentity(song)
        val track = songs[id] ?: return null
        if (last == id) return null
        val start = if (last == null) "AI DJ. " else ""
        last = id
        return start + track.title.take(90) + ". " + track.artist.take(70)
    }
}

internal suspend fun announceDjMix(
    context: Context,
    startIndex: Int,
    state: StateFlow<LevyraUiState>,
    queue: StateFlow<PlaybackQueueSnapshot>
) {
    val spaceId = queue.value.spaceId
    val tracks = queue.value.tracks.drop(startIndex)
    if (tracks.isEmpty()) return
    val identities = tracks.mapTo(hashSetOf(), ::playbackQueueIdentity)
    val intros = DjIntroductions(tracks)
    val language = state.value.languageCode
    val locale = Locale.forLanguageTag(language.replace('_', '-'))
    val ready = CompletableDeferred<Int>()
    fun unavailable() {
        val strings = LevyraStrings.forCode(language)
        Toast.makeText(context, strings.value("djAnnounce") + " · " + strings.value("djUnavailable"), Toast.LENGTH_SHORT).show()
    }
    val engine = try {
        TextToSpeech(context) { ready.complete(it) }
    } catch (_: SecurityException) {
        return unavailable()
    }
    try {
        val initialized = withTimeoutOrNull(5000) { ready.await() } == TextToSpeech.SUCCESS
        val supported = initialized && withContext(Dispatchers.IO) {
            val voice = engine.voices.orEmpty().filter {
                !it.isNetworkConnectionRequired && it.locale.language == locale.language &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
            }.maxByOrNull { if (it.locale == locale) 1 else 0 }
            voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS && engine.voice?.isNetworkConnectionRequired == false
        }
        if (!supported) return unavailable()
        val session = queue.distinctUntilChanged { before, after ->
            before.spaceId == after.spaceId && before.tracks === after.tracks
        }.map { snapshot ->
            snapshot.spaceId == spaceId && snapshot.tracks.size == startIndex + tracks.size &&
                (startIndex until snapshot.tracks.size).all { index ->
                    playbackQueueIdentity(snapshot.tracks[index]) in identities
                }
        }.distinctUntilChanged()
        val playback = state.map { snapshot ->
            Triple(snapshot.currentTrack, snapshot.isPlaying, snapshot.isVideoMode || snapshot.jam.isActive)
        }.distinctUntilChanged { old, new ->
            old.first?.id == new.first?.id && old.first?.streamUrl == new.first?.streamUrl &&
                old.second == new.second && old.third == new.third
        }
        session.combine(playback) { active, playing -> active to playing }
            .takeWhile { (active, playing) -> active && !playing.third }
            .collect { (_, playing) ->
                engine.stop()
                val track = playing.first ?: return@collect
                if (!playing.second) return@collect
                val text = intros.next(track) ?: return@collect
                if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dj") == TextToSpeech.ERROR) unavailable()
            }
    } catch (_: SecurityException) {
        unavailable()
    } finally {
        engine.stop()
        engine.shutdown()
    }
}
