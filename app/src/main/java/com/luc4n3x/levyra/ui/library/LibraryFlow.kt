package com.luc4n3x.levyra.ui.library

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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.viewmodel.LibraryViewModel
import kotlinx.coroutines.Dispatchers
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

    val preview by produceState<List<Track>?>(null) {
        val downloads = withContext(Dispatchers.Default) { offline.map { it.download } }
        value = viewModel.listeningFlow(songs, downloads)
    }
    var tracks by remember(preview) { mutableStateOf(preview.orEmpty()) }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.value("listeningFlowSummary"))
                if (preview == null) {
                    CircularProgressIndicator()
                } else {
                    Text(strings.formatTrackCount(tracks.size))
                    if (tracks.size > 1) {
                        TextButton(onClick = {
                            val shuffled = tracks.shuffled()
                            tracks = if (shuffled.first() == tracks.first()) shuffled.drop(1) + shuffled.first() else shuffled
                        }) { Text(strings.shuffle) }
                    }
                    tracks.forEachIndexed { index, track ->
                        Text("${index + 1}. ${track.title} · ${track.artist}")
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                enabled = tracks.isNotEmpty(),
                onClick = {
                    open = false
                    viewModel.playListeningFlow(tracks)
                }
            ) { Text(strings.play) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(strings.cancel) }
        }
    )
}
