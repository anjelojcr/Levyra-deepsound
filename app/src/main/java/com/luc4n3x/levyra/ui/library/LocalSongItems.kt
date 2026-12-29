package com.luc4n3x.levyra.ui.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.locallibrary.isSafeTagEditorFormat
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings

internal fun localSongColumns(tab: LocalLibraryTab, layout: LibraryLayout): Int =
    if (tab == LocalLibraryTab.Songs && layout == LibraryLayout.Grid) 2 else 1

internal fun LazyListScope.localSongItems(
    tracks: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    unavailableUris: Set<String>,
    mediaByUri: Map<String, LocalMediaEntity>,
    callbacks: LocalLibraryCallbacks,
    layout: LibraryLayout
) {
    val columns = localSongColumns(LocalLibraryTab.Songs, layout)
    items(
        count = (tracks.size + columns - 1) / columns,
        key = { "local-song-" + tracks[it * columns].streamUrl },
        contentType = { "local-" + layout.name }
    ) { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (column in 0 until columns) {
                val track = tracks.getOrNull(row * columns + column)
                if (track == null) Spacer(Modifier.weight(1f))
                else key(track.streamUrl) {
                    LocalSongItem(
                        track, tracks, currentTrack, isPlaying, favoriteIds, unavailableUris,
                        mediaByUri, callbacks, layout, Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LocalSongItem(
    track: Track,
    context: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    favoriteIds: Set<String>,
    unavailableUris: Set<String>,
    mediaByUri: Map<String, LocalMediaEntity>,
    callbacks: LocalLibraryCallbacks,
    layout: LibraryLayout,
    modifier: Modifier
) {
    val strings = LocalLevyraStrings.current
    val media = mediaByUri[track.streamUrl]
    val selected = track.streamUrl in callbacks.selectedKeys
    val selectionActive = callbacks.selectedKeys.isNotEmpty()
    val playOrSelect = {
        if (selectionActive) callbacks.onSelect(track) else callbacks.onPlay(context, track)
    }
    val queueOrSelect = {
        if (selectionActive) callbacks.onSelect(track) else callbacks.onAddToQueue(listOf(track))
    }
    Column(modifier.padding(bottom = if (layout == LibraryLayout.Grid) 12.dp else 0.dp)) {
        if (layout == LibraryLayout.Grid) {
            LibraryArtwork(
                url = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl },
                title = track.title,
                selected = selected,
                shape = LibraryArtworkShape,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).combinedClickable(
                    onClick = playOrSelect, onLongClick = queueOrSelect
                )
            )
        }
        LibraryTrackRow(
            track = track,
            selected = selected,
            selectionActive = selectionActive,
            isCurrent = currentTrack?.streamUrl == track.streamUrl,
            isPlaying = isPlaying && currentTrack?.streamUrl == track.streamUrl,
            isFavorite = track.id in favoriteIds,
            isDownloaded = true,
            downloadProgress = null,
            metadata = if (track.streamUrl in unavailableUris) strings.localFileUnavailable else media?.localAudioSummary(),
            onClick = playOrSelect,
            onLongClick = queueOrSelect,
            onFavorite = { callbacks.onToggleFavorite(track) },
            onDownload = {},
            onQueue = { callbacks.onAddToQueue(listOf(track)) },
            onEditTags = media?.takeIf { it.isSafeTagEditorFormat() }?.let { { callbacks.onEditTags(track) } },
            onDeleteDownload = { callbacks.onDeleteFile(track) },
            deleteLabel = strings.localDeleteFile,
            showArtwork = layout == LibraryLayout.List
        )
    }
}
