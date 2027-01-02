package com.luc4n3x.levyra.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.assistant.AssistantAction
import com.luc4n3x.levyra.feature.assistant.DjMusicAccess
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.viewmodel.downloadKeyFor

@Composable
internal fun DjMusicCards(
    tracks: List<Track>,
    music: DjMusicAccess,
    busy: Boolean,
    act: (AssistantAction) -> Unit,
    preview: (List<Track>) -> Unit
) {
    val strings = LocalLevyraStrings.current
    val online = !LocalModePolicy.isEnabled()
    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(tracks, key = { _, track -> downloadKeyFor(track) }) { index, track ->
            val key = downloadKeyFor(track)
            Column(Modifier.width(250.dp).background(LevyraText.copy(alpha = 0.07f), RoundedCornerShape(20.dp)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (online && track.thumbnailUrl.isNotBlank()) AsyncImage(track.thumbnailUrl, null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f)) {
                        Text("${index + 1} · ${track.title}", color = LevyraText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, color = LevyraMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ act(AssistantAction.PlayTracks(listOf(track))) }, enabled = !busy) {
                        Icon(Icons.Rounded.PlayArrow, strings.value("play") + " · " + track.title, tint = LevyraCyan)
                    }
                    IconButton({ act(AssistantAction.QueueTracks(listOf(track))) }, enabled = !busy) {
                        Icon(Icons.Rounded.Add, strings.value("addToQueue") + " · " + track.title, tint = LevyraText)
                    }
                    when {
                        key in music.running -> Text(music.progress[key]?.takeIf { it >= 0 }?.let { "$it%" }
                            ?: strings.value("downloadInProgress"), color = LevyraCyan)
                        key in music.saved -> Text(strings.value("alreadyOffline"), color = LevyraMuted)
                        online && music.eligible(track) -> IconButton({ preview(listOf(track)) }, enabled = !busy) {
                            Icon(Icons.Rounded.Download, strings.value("download") + " · " + track.title, tint = LevyraText)
                        }
                    }
                }
            }
        }
    }
    if (online && tracks.size > 1 && tracks.any(music::eligible)) {
        TextButton({ preview(tracks) }, enabled = !busy) { Text(strings.value("download") + " · " + strings.formatTrackCount(tracks.size)) }
    }
}

@Composable
internal fun DjDownloadDialog(
    tracks: List<Track>,
    music: DjMusicAccess,
    dismiss: () -> Unit,
    confirm: (List<Track>) -> Unit
) {
    val strings = LocalLevyraStrings.current
    var excluded by remember(tracks) { mutableStateOf(emptySet<String>()) }
    val allowed = tracks.filter(music::eligible)
    val selected = allowed.filterNot { downloadKeyFor(it) in excluded }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(strings.value("download") + " · " + strings.formatTrackCount(selected.size)) },
        text = {
            Column {
                if (allowed.size < tracks.size) Text(strings.value("downloadSkipDuplicates") + " · " + (tracks.size - allowed.size))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(allowed, key = ::downloadKeyFor) { track ->
                        val key = downloadKeyFor(track)
                        val checked = key !in excluded
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) {
                            excluded = if (it) excluded - key else excluded + key
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(checked, onCheckedChange = null)
                            Text(track.title + " · " + track.artist, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({ confirm(selected) }, enabled = selected.isNotEmpty() && !LocalModePolicy.isEnabled()) {
                Text(strings.value("download"))
            }
        },
        dismissButton = { TextButton(dismiss) { Text(strings.cancel) } }
    )
}
