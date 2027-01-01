package com.luc4n3x.levyra.data.locallibrary

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.data.security.SafeImageUrlPolicy
import com.luc4n3x.levyra.domain.LyricsPhraseMatcher
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.recognition.RecognitionResult
import kotlinx.serialization.Serializable

@Serializable
internal data class RepairTags(
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val year: Int,
    val genre: String,
    val cover: String = ""
) {
    fun edits(row: LocalMediaEntity) = row.loadedTagEdits().copy(
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        year = year.takeIf { it > 0 }?.toString().orEmpty(),
        genre = genre
    )

    fun project(row: LocalMediaEntity) =
        row.withTagEdits(edits(row), LocalDeepTags(customTags = row.customTags))
            .copy(contentFingerprint = row.contentFingerprint)
}

internal fun LocalMediaEntity.originalTags() = RepairTags(title, artist, album, albumArtist, year, genre)

internal fun LocalMediaEntity.suggestion(result: RecognitionResult, catalog: Track?): RepairTags? {
    val title = cleanMediaStoreText(result.title).take(512)
    val artist = cleanMediaStoreText(result.artist).take(512)
    if (title.isEmpty() || artist.isEmpty()) return null
    val sameVersion = catalog?.takeIf {
        val sameRecording = if (result.isrc.isNotBlank() && it.isrc.isNotBlank()) {
            result.isrc.equals(it.isrc, ignoreCase = true)
        } else {
            title.equals(it.title.trim(), ignoreCase = true) && artist.equals(it.artist.trim(), ignoreCase = true)
        }
        sameRecording && LyricsPhraseMatcher.versionKind(title, artist) == LyricsPhraseMatcher.versionKind(it.title, it.artist) &&
            (result.album.isBlank() || it.album.isBlank() || result.album.trim().equals(it.album.trim(), ignoreCase = true))
    }
    val foundAlbum = cleanMediaStoreText(result.album).ifBlank { sameVersion?.album.orEmpty() }.take(512)
    val foundYear = result.year.toIntOrNull() ?: sameVersion?.year?.toIntOrNull()
    return RepairTags(
        title, artist, foundAlbum.ifBlank { album },
        if (foundAlbum.isBlank()) albumArtist else sameVersion?.albumArtist?.ifBlank { artist } ?: artist,
        foundYear?.takeIf { it in 1000..9999 } ?: year,
        cleanMediaStoreText(result.genre).ifBlank { sameVersion?.genre.orEmpty() }.take(128).ifBlank { genre },
        SafeImageUrlPolicy.sanitize(result.artworkUrl.ifBlank { sameVersion?.thumbnailUrl.orEmpty() })
    )
}

@Serializable
internal data class LocalRepair(
    val identity: String,
    val uri: String,
    val size: Long,
    val modified: Long,
    val duration: Long,
    val original: RepairTags,
    val proposed: RepairTags,
    val written: Boolean = false
) {
    fun matches(row: LocalMediaEntity): Boolean {
        if (!row.available || identity != row.identityKey || uri != row.contentUri || size != row.sizeBytes ||
            duration != row.durationMs) return false
        return if (written) {
            proposed.copy(cover = "") == row.originalTags()
        } else {
            modified == row.dateModifiedMs && original == row.originalTags()
        }
    }

    fun writtenTo(row: LocalMediaEntity) = copy(size = row.sizeBytes, modified = row.dateModifiedMs, written = true)
}

internal fun LocalMediaEntity.propose(tags: RepairTags) =
    LocalRepair(identityKey, contentUri, sizeBytes, dateModifiedMs, durationMs, originalTags(), tags)

private val genericName = Regex("""(?i)^(?:audio|track|pista|unknown|recording|music|song)[ _.-]*\d*$|^\d+$""")

internal fun LocalMediaEntity.needsRecognition(): Boolean =
    cleanMediaStoreText(artist).isBlank() || artist.equals("unknown", true) ||
        cleanMediaStoreText(album).isBlank() || album.equals("unknown", true) ||
        cleanMediaStoreText(title).isBlank() || genericName.matches(title.trim())
