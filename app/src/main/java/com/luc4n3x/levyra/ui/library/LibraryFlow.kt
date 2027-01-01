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

    LibraryFlowDialog(viewModel, songs, offline) { open = false }
}

@Composable
internal fun LibraryFlowDialog(
    viewModel: LibraryViewModel,
    songs: List<Track>,
    offline: List<LibraryOfflineItem>,
    onClose: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val title = "Flow · ${strings.mixForYou}"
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
    var history by remember(library, request.capsuleDays, request.forgotten, request.discovery) { mutableStateOf<Map<String, Long>?>(null) }
    var reasons by remember { mutableStateOf(false) }
    LaunchedEffect(library, request) {
        val source = library ?: return@LaunchedEffect
        failed = false
        try {
            if (request.description.isNotEmpty()) delay(300)
            if (history == null && (request.forgotten || request.capsuleDays > 0 || request.discovery)) {
                history = viewModel.flowHistory(source, request.capsuleDays)
            }
            tracks = viewModel.listeningFlow(source, request, history.orEmpty())
            loading = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = { onClose() },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.luc4n3x.levyra.ui.player.StudioEntry()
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
                    if (week.genres.isNotEmpty()) {
                        Text(week.genres.take(3).joinToString("  ·  ") { trend ->
                            val previous = trend.previous?.let { "$it% → " }.orEmpty()
                            "${trend.name} $previous${trend.current}%"
                        })
                    }
                    FingerprintScan(source.candidates)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.luc4n3x.levyra.domain.FlowActivity.entries.forEach { activity ->
                            FilterChip(
                                selected = request.activity == activity,
                                onClick = { request = request.copy(activity = if (activity == request.activity) null else activity) },
                                label = { Text(strings.value(activity.titleKey)) }
                            )
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60, 90, 120).forEach { minutes ->
                            FilterChip(
                                selected = request.minutes == minutes,
                                onClick = { request = request.copy(minutes = if (minutes == request.minutes) 0 else minutes, infinite = false) },
                                label = { Text(strings.formatSleepTimerMinutes(minutes)) }
                            )
                        }
                    }
                    FilterChip(
                        selected = request.discovery,
                        onClick = {
                            val enable = !request.discovery
                            request = request.copy(discovery = enable, infinite = enable && request.minutes == 0)
                        },
                        label = { Text("Radio · " + strings.value("collectionDiscovery")) }
                    )
                    Text(strings.value("timeCapsule"))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 180, 365).forEach { days ->
                            FilterChip(
                                selected = request.capsuleDays == days,
                                onClick = {
                                    request = request.copy(capsuleDays = if (request.capsuleDays == days) 0 else days, forgotten = false)
                                },
                                label = { Text("−" + strings.formatReplayPeriod(days)) }
                            )
                        }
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
                        onClick = { request = request.copy(forgotten = !request.forgotten, capsuleDays = 0) },
                        label = { Text(strings.value("flowForgotten")) }
                    )
                    FilterChip(
                        selected = request.infinite,
                        onClick = { request = request.copy(infinite = !request.infinite, minutes = 0) },
                        label = { Text(strings.value("flowInfinite")) }
                    )
                }
                if (failed) {
                    Text(strings.value("operationFailed"))
                } else if (loading) {
                    CircularProgressIndicator()
                } else {
                    Text(strings.formatTrackCount(tracks.size))
                    if (request.minutes > 0) {
                        val total = remember(tracks) { tracks.sumOf { it.durationMs } }
                        Text(android.text.format.DateUtils.formatElapsedTime(total / 1000L))
                    }
                    if (tracks.size > 1) {
                        TextButton(onClick = {
                            val shuffled = tracks.shuffled()
                            tracks = if (shuffled.first() == tracks.first()) shuffled.drop(1) + shuffled.first() else shuffled
                        }) { Text(strings.shuffle) }
                    }
                    if (tracks.isEmpty() || (request.infinite && tracks.size == 1)) Text(strings.value("mixLabErrorBody"))
                    FilterChip(
                        selected = reasons,
                        onClick = { reasons = !reasons },
                        label = { Text(strings.value("whyThisTrack")) }
                    )
                    tracks.take(limit).forEachIndexed { index, track ->
                        Text("${index + 1}. ${track.title} · ${track.artist}")
                        if (reasons) library?.let { source ->
                            val key = com.luc4n3x.levyra.domain.ListenIdentity.trackKey(track.id, track.title, track.artist)
                            val reason = when {
                                request.capsuleDays > 0 -> strings.value("timeCapsule") + " · " + strings.formatReplayPeriod(request.capsuleDays)
                                request.forgotten -> strings.value("flowForgotten")
                                request.activity != null -> strings.value(checkNotNull(request.activity).titleKey)
                                request.discovery && key !in history.orEmpty() -> strings.value("collectionDiscovery")
                                key in source.profile.favoriteKeys -> strings.value("favorites")
                                key in source.profile.playlistKeys -> strings.value("playlists")
                                track.artist.isNotBlank() && track.artist.equals(source.contextArtist, true) -> strings.value("artists") + " · " + track.artist
                                request.description.isNotBlank() -> strings.search + " · " + request.description
                                request.mood != null -> source.moods.firstOrNull { it.id == request.mood }?.title.orEmpty()
                                track.genre.isNotBlank() && track.genre.equals(source.current?.genre, true) -> strings.value("genres") + " · " + track.genre
                                key in source.profile.tracks -> strings.value("yourSound")
                                else -> strings.value("mixForYou")
                            }
                            Text(reason, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        }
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
                    onClose()
                    viewModel.playListeningFlow(tracks, request.infinite)
                }
            ) { Text(strings.play) }
        },
        dismissButton = {
            TextButton(onClick = { onClose() }) { Text(strings.cancel) }
        }
    )
}
