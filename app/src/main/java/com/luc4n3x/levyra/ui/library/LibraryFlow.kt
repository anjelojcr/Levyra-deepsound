package com.luc4n3x.levyra.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.FlowLibrary
import com.luc4n3x.levyra.domain.FlowRequest
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun LibraryFlow(
    viewModel: LibraryViewModel,
    songs: List<Track> = emptyList(),
    offline: List<LibraryOfflineItem> = emptyList()
) {
    val strings = LocalLevyraStrings.current
    val title = "Flow · ${strings.mixForYou}"
    var open by remember(songs, offline) { mutableStateOf(false) }
    FilledTonalButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(title)
    }
    if (!open) return

    var library by remember { mutableStateOf<FlowLibrary?>(null) }
    var request by remember { mutableStateOf(FlowRequest()) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember(request) { mutableStateOf(true) }
    var tracks by remember(request) { mutableStateOf(emptyList<Track>()) }
    var limit by remember(request) { mutableStateOf(10) }
    LaunchedEffect(songs, offline) {
        try {
            val downloads = withContext(Dispatchers.Default) { offline.map { it.download } }
            library = viewModel.flowLibrary(songs, downloads)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    LaunchedEffect(library, request) {
        val source = library ?: return@LaunchedEffect
        failed = false
        try {
            if (request.description.isNotEmpty()) delay(300)
            tracks = viewModel.listeningFlow(source, request)
            loading = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                library?.let { source ->
                    val week = source.week
                    if (week.hasSignal) {
                        Text(listOfNotNull(
                            strings.value("pulseWeek"),
                            strings.formatPlayCount(week.plays),
                            strings.formatSleepTimerMinutes(week.totalMinutes.toInt()),
                            week.artists.firstOrNull()?.name,
                            week.tracks.firstOrNull()?.title
                        ).joinToString(" · "))
                    }
                    OutlinedTextField(
                        value = request.description,
                        onValueChange = { request = request.copy(description = it.take(120)) },
                        label = { Text(strings.value("flowDescription")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        source.moods.forEach { mood ->
                            val selected = mood.id == request.mood
                            FilterChip(
                                selected = selected,
                                onClick = { request = request.copy(mood = if (selected) null else mood.id) },
                                label = { Text(mood.title) }
                            )
                        }
                    }
                    FilterChip(
                        selected = request.forgotten,
                        onClick = { request = request.copy(forgotten = !request.forgotten) },
                        label = { Text(strings.value("flowForgotten")) }
                    )
                    FilterChip(
                        selected = request.infinite,
                        onClick = { request = request.copy(infinite = !request.infinite) },
                        label = { Text(strings.value("flowInfinite")) }
                    )
                }
                if (failed) {
                    Text(strings.value("operationFailed"))
                } else if (loading) {
                    CircularProgressIndicator()
                } else {
                    Text(strings.formatTrackCount(tracks.size))
                    if (tracks.size > 1) {
                        TextButton(onClick = {
                            val shuffled = tracks.shuffled()
                            tracks = if (shuffled.first() == tracks.first()) shuffled.drop(1) + shuffled.first() else shuffled
                        }) { Text(strings.shuffle) }
                    }
                    if (tracks.isEmpty() || (request.infinite && tracks.size == 1)) Text(strings.value("mixLabErrorBody"))
                    tracks.take(limit).forEachIndexed { index, track ->
                        Text("${index + 1}. ${track.title} · ${track.artist}")
                    }
                    if (tracks.size > limit) {
                        TextButton(onClick = { limit += 10 }) { Text(strings.value("insightsLoadMore")) }
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = tracks.isNotEmpty() && (!request.infinite || tracks.size > 1),
                onClick = {
                    open = false
                    viewModel.playListeningFlow(tracks, request.infinite)
                }
            ) { Text(strings.play) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(strings.cancel) }
        }
    )
}
