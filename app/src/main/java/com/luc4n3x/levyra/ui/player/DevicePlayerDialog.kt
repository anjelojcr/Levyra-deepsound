package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryCatalog
import com.luc4n3x.levyra.data.locallibrary.localPrimaryArtist
import com.luc4n3x.levyra.data.locallibrary.playerAlbumTracks
import com.luc4n3x.levyra.data.locallibrary.playerArtistTracks
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class DevicePlayerPage { Album, Artist }

@Composable
internal fun DevicePlayerDialog(
    track: Track,
    page: DevicePlayerPage,
    catalog: LocalLibraryCatalog,
    onPlay: (List<Track>, Track) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalLevyraStrings.current
    val title = if (page == DevicePlayerPage.Album) track.album else localPrimaryArtist(track.artist)
    val tracks by produceState(listOf(track), page, track, catalog) {
        value = withContext(Dispatchers.Default) {
            when (page) {
                DevicePlayerPage.Album -> catalog.playerAlbumTracks(track, title)
                DevicePlayerPage.Artist -> catalog.playerArtistTracks(track, title)
            }.ifEmpty { listOf(track) }
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                items(tracks) { song ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = strings.play) {
                                onClose()
                                onPlay(tracks, song)
                            }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(strings.close) } }
    )
}
