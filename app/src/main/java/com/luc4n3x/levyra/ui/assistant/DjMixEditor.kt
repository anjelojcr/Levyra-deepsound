@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.assistant.DjPlan
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import kotlin.math.roundToInt

@Composable
internal fun DjCurve(plan: DjPlan, update: (DjPlan) -> Unit) {
    val strings = LocalLevyraStrings.current
    val current by rememberUpdatedState(plan)
    val label = strings.value("djCurve")
    var selected by remember { mutableStateOf(0) }
    Text(label + " · " + plan.curve.joinToString(" / "), color = LevyraText)
    Canvas(Modifier.fillMaxWidth().height(88.dp).padding(8.dp).pointerInput(Unit) {
        fun drawAt(point: Offset) {
            val levels = current.curve.toMutableList()
            selected = (point.x / size.width * levels.lastIndex).roundToInt().coerceIn(levels.indices)
            levels[selected] = ((1f - point.y / size.height) * 100).roundToInt().coerceIn(0, 100)
            update(current.copy(curve = levels))
        }
        detectDragGestures(onDragStart = ::drawAt) { change, _ ->
            change.consume()
            drawAt(change.position)
        }
    }) {
        fun point(index: Int) = Offset(size.width * index / plan.curve.lastIndex, size.height * (1f - plan.curve[index] / 100f))
        for (index in plan.curve.indices) {
            if (index > 0) drawLine(LevyraCyan, point(index - 1), point(index), 3.dp.toPx())
            drawCircle(if (selected == index) LevyraText else LevyraCyan, 6.dp.toPx(), point(index))
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton({ selected = (selected + 1) % plan.curve.size }) { Text("${selected + 1}/5") }
        Slider(plan.curve[selected].toFloat(), { value ->
            update(plan.copy(curve = plan.curve.toMutableList().apply { set(selected, value.roundToInt()) }))
        }, modifier = Modifier.weight(1f).semantics { contentDescription = "$label ${selected + 1}" }, valueRange = 0f..100f)
    }
}

@Composable
internal fun DjTrackList(
    tracks: List<Track>,
    locked: Set<String>,
    onLock: (String) -> Unit,
    playing: Boolean,
    onFailure: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    var page by remember(tracks) { mutableStateOf(0) }
    var preview by remember(tracks) { mutableStateOf<Int?>(null) }
    LaunchedEffect(playing) { if (playing) preview = null }
    Text(strings.formatTrackCount(tracks.size) + " · " + tracks.sumOf { it.durationMs } / 60000 + " min",
        color = LevyraCyan, style = MaterialTheme.typography.titleMedium)
    for (index in page until minOf(page + 5, tracks.size)) {
        val track = tracks[index]
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text("${index + 1}. ${track.title}", color = LevyraText, maxLines = 2)
                Text(track.artist, color = LevyraMuted, maxLines = 1)
            }
            FilterChip(track.streamUrl in locked, { onLock(track.streamUrl) }, { Text(strings.value("djPin")) })
        }
        if (index < tracks.lastIndex && !playing) {
            TextButton(onClick = { preview = if (preview == index) null else index }) {
                Text((if (index == preview) strings.value("pause") else strings.value("djPreview")) +
                    " · ${index + 1} → ${index + 2}")
            }
        }
    }
    if (tracks.size > 5) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ page -= 5 }, enabled = page > 0) { Text(strings.value("previous")) }
        TextButton({ page += 5 }, enabled = page + 5 < tracks.size) { Text(strings.value("next")) }
    }
    preview?.let { index ->
        DjPreview(tracks[index], tracks[index + 1]) { failed ->
            preview = null
            if (failed) onFailure()
        }
    }
}

@Composable
internal fun DjPreview(outgoing: Track, incoming: Track?, finish: (Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(outgoing, incoming, lifecycle) {
        val player = ExoPlayer.Builder(context.applicationContext).build()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                player.stop()
                finish(false)
            }
        }
        lifecycle.addObserver(observer)
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) = finish(true)
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finish(false)
            }
        })
        fun clip(track: Track, start: Long, end: Long) = MediaItem.Builder().setUri(track.streamUrl)
            .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(start).setEndPositionMs(end).build()).build()
        player.setAudioAttributes(AudioAttributes.DEFAULT, true)
        player.setHandleAudioBecomingNoisy(true)
        if (incoming == null) {
            val start = outgoing.durationMs / 3
            player.setMediaItem(clip(outgoing, start, (start + 12_000L).coerceAtMost(outgoing.durationMs)))
        } else {
            player.setMediaItems(listOf(
                clip(outgoing, (outgoing.durationMs - 5000).coerceAtLeast(0), outgoing.durationMs),
                clip(incoming, 0, incoming.durationMs.coerceAtMost(5000))
            ))
        }
        player.prepare()
        player.play()
        onDispose {
            lifecycle.removeObserver(observer)
            player.release()
        }
    }
}
