package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.assistant.AssistantLibraryContext
import com.luc4n3x.levyra.feature.assistant.DjPlan
import com.luc4n3x.levyra.feature.assistant.DjRecipe
import com.luc4n3x.levyra.feature.assistant.DjSession
import com.luc4n3x.levyra.feature.assistant.DjStyle
import com.luc4n3x.levyra.feature.assistant.withStyle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraPanelSoft
import com.luc4n3x.levyra.ui.theme.LevyraText
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.luc4n3x.levyra.feature.assistant.DjRecall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber

internal enum class DjTool(val label: String) {
    Journey("djJourney"), Clip("djSoundMatch"), Duel("djDuel"), Daily("vaultBackupDaily"), History("insightsSearchHistory")
}

@Composable
internal fun DjPersonalities(plan: DjPlan, style: DjStyle, change: (DjPlan, DjStyle) -> Unit) {
    val strings = LocalLevyraStrings.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in DjStyle.entries) {
            val name = when (option) {
                DjStyle.Standard -> strings.value("playerDeckDefaultBadge")
                DjStyle.Nostalgia -> "Nostalgia"
                DjStyle.Romance -> "Romance"
                DjStyle.Party -> strings.value("collectionParty")
                DjStyle.Discover -> strings.value("mixDiscoveryLabel")
                DjStyle.Custom -> strings.value("audioPresetCustom")
            }
            FilterChip(style == option, {
                val base = if (option == DjStyle.Custom) plan else DjPlan(minutes = plan.minutes, downloads = plan.downloads)
                change(base.withStyle(option), option)
            }, { Text(name) })
        }
    }
}

@Composable
internal fun DjWorkbench(
    library: AssistantLibraryContext,
    session: DjSession,
    plan: DjPlan,
    tool: DjTool?,
    select: (DjTool?) -> Unit,
    render: (Track, Track?, Long, Int) -> Unit,
    daily: (DjRecipe) -> Unit,
    recall: (String, DjRecall) -> Unit,
    trained: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in DjTool.entries) {
            FilterChip(tool == option, { select(option.takeUnless { tool == option }) }, {
                Text(if (option == DjTool.Daily) strings.value("playlists") + " · " + strings.value(option.label)
                    else strings.value(option.label))
            })
        }
    }
    if (tool == null) return
    Surface(shape = RoundedCornerShape(20.dp), color = LevyraPanelSoft) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tool == DjTool.History) {
                val today = LocalDate.now()
                val zone = ZoneId.systemDefault()
                val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                var daysAgo by remember { mutableIntStateOf(1) }
                val date = today.minusDays(daysAgo.toLong())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (n in 0..7) {
                        FilterChip(daysAgo == n, { daysAgo = n }, { Text(today.minusDays(n.toLong()).format(formatter)) })
                    }
                }
                for (range in listOf(0 to 24, 0 to 6, 6 to 12, 12 to 18, 18 to 24)) {
                    val label = date.format(formatter) + " · " + range.first + "–" + range.second + " h"
                    TextButton({
                        val from = date.atStartOfDay().plusHours(range.first.toLong()).atZone(zone)
                        val until = date.atStartOfDay().plusHours(range.second.toLong()).atZone(zone)
                        recall(label, DjRecall(from.toInstant().toEpochMilli(), until.toInstant().toEpochMilli()))
                    }) { Text(label) }
                }
                return@Column
            }
            if (tool == DjTool.Daily) {
                DjDaily(session, plan, daily)
                return@Column
            }
            var songs by remember { mutableStateOf<List<Track>?>(null) }
            var failed by remember { mutableStateOf(false) }
            LaunchedEffect(library.localSongs, library.favorites, tool) {
                failed = false
                songs = null
                try {
                    songs = withContext(Dispatchers.Default) {
                        library.catalog(false, false).asSequence().map { it.track }
                            .filter { it.durationMs >= 6000 }.distinctBy { it.streamUrl }.toList()
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Timber.w("DJ library unavailable (%s)", failure.javaClass.simpleName)
                    failed = true
                }
            }
            val available = songs
            when {
                failed -> Text(strings.value("djUnavailable"), color = LevyraMuted)
                available == null -> CircularProgressIndicator()
                available.size < 2 -> Text(strings.value("relayLibraryEmpty"), color = LevyraMuted)
                tool == DjTool.Duel -> DjDuel(available, session, library.playing, trained)
                else -> DjPicker(available, library.currentTrack, plan.minutes, tool == DjTool.Clip, render)
            }
        }
    }
}

@Composable
private fun DjPicker(
    songs: List<Track>,
    current: Track?,
    minutes: Int,
    clip: Boolean,
    render: (Track, Track?, Long, Int) -> Unit
) {
    val strings = LocalLevyraStrings.current
    var first by remember(songs, clip) { mutableStateOf(songs.firstOrNull { it.streamUrl == current?.streamUrl }) }
    var end by remember(songs, clip) { mutableStateOf<Track?>(null) }
    var pickEnd by remember(clip) { mutableStateOf(first != null && !clip) }
    var query by remember(clip) { mutableStateOf("") }
    var duration by remember(minutes) { mutableIntStateOf(minutes) }
    var offset by remember(first) { mutableLongStateOf(0L) }
    val start = first
    FilterChip(!pickEnd, { pickEnd = false }, { Text("A · " + (start?.title ?: strings.value("search"))) })
    if (!clip) FilterChip(pickEnd, { pickEnd = true }, { Text("B · " + (end?.title ?: strings.value("search"))) })
    OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(),
        label = { Text(strings.value("search") + if (pickEnd) " · B" else " · A") }, singleLine = true)
    var results by remember { mutableStateOf(emptyList<Track>()) }
    LaunchedEffect(songs, query, first, end, pickEnd) {
        results = emptyList()
        if (query.isNotBlank()) delay(100)
        val exclude = if (pickEnd) first else end
        val needle = query.trim()
        results = withContext(Dispatchers.Default) {
            songs.asSequence().filter { it.streamUrl != exclude?.streamUrl &&
                (it.title.contains(needle, true) || it.artist.contains(needle, true)) }.take(5).toList()
        }
    }
    for (song in results) {
        TextButton({
            if (pickEnd) end = song else {
                first = song
                pickEnd = !clip && end == null
            }
            query = ""
        }) { Text(song.title + " · " + song.artist, maxLines = 2) }
    }
    if (clip && start != null) {
        val last = (start.durationMs - 18000L).coerceAtLeast(0L)
        Text("${offset / 1000} s – ${minOf(start.durationMs, offset + 18000L) / 1000} s", color = LevyraCyan)
        if (last > 0) Slider(offset.toFloat(), { offset = it.toLong() }, valueRange = 0f..last.toFloat())
    } else if (!clip) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (n in listOf(15, 30, 40, 60, 90, minutes).distinct()) {
                FilterChip(duration == n, { duration = n }, { Text("$n min") })
            }
        }
    }
    Button({ if (start != null) render(start, if (clip) null else end, offset, duration) },
        enabled = start != null && (clip || end != null && start.streamUrl != end?.streamUrl)) {
        Text(strings.value(if (clip) "djSoundMatch" else "djJourney"))
    }
}

@Composable
private fun DjDuel(songs: List<Track>, session: DjSession, playing: Boolean, trained: () -> Unit) {
    val strings = LocalLevyraStrings.current
    var cycle by remember { mutableIntStateOf(0) }
    val pair = remember(songs, cycle) {
        val first = songs.random()
        val alternative = songs.asSequence().drop((songs.indices).random()).firstOrNull {
            !it.artist.equals(first.artist, true)
        } ?: songs.firstOrNull { !it.artist.equals(first.artist, true) }
        listOfNotNull(first, alternative)
    }
    var playingClip by remember(pair, playing) { mutableStateOf<Track?>(null) }
    var failed by remember(pair) { mutableStateOf(false) }
    if (pair.size == 2) {
        Text(strings.value("djDuel") + " · A / B", color = LevyraCyan)
        pair.forEachIndexed { i, track ->
            Button({
                session.tools.vote(track, pair[1 - i])
                playingClip = null
                trained()
                cycle++
            }, Modifier.fillMaxWidth()) { Text((if (i == 0) "A · " else "B · ") + track.title + " · " + track.artist) }
            if (!playing) TextButton({ playingClip = if (playingClip == track) null else track }) {
                Text(strings.value(if (playingClip == track) "pause" else "play"))
            }
        }
        playingClip?.let { song ->
            DjPreview(song, null) { error ->
                failed = error
                playingClip = null
            }
        }
        if (failed) Text(strings.value("djUnavailable"))
        TextButton({ cycle++ }) { Text(strings.value("next")) }
    } else Text(strings.value("recognitionNoMatch"))
    TextButton({ session.tools.resetVotes(); trained(); cycle++ }) { Text(strings.clear + " · A/B") }
}

@Composable
private fun DjDaily(session: DjSession, plan: DjPlan, show: (DjRecipe) -> Unit) {
    val strings = LocalLevyraStrings.current
    var recipes by remember { mutableStateOf(session.tools.recipes()) }
    var name by remember { mutableStateOf("") }
    Text(strings.value("mixForYou") + " · " + strings.value("vaultBackupDaily") + " · " + LocalDate.now(),
        color = LevyraCyan)
    OutlinedTextField(name, { name = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text(strings.value("playlistName")) })
    Button({
        recipes = recipes + DjRecipe(name.trim(), plan.copy(replaceLast = 0, similar = false))
        session.tools.saveRecipes(recipes)
        name = ""
    }, enabled = recipes.size < 8 && name.isNotBlank() && recipes.none { it.name.equals(name.trim(), true) }) {
        Text(strings.save + " · ${plan.minutes} min")
    }
    for (recipe in recipes) {
        Row {
            TextButton({ show(recipe) }, Modifier.weight(1f)) { Text(recipe.name + " · ${recipe.plan.minutes} min") }
            TextButton({
                recipes = recipes - recipe
                session.tools.saveRecipes(recipes)
            }) { Text(strings.delete) }
        }
    }
}
