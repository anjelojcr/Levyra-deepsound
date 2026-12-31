package com.luc4n3x.levyra.data.locallibrary

import android.content.Context
import com.luc4n3x.levyra.data.LyricsRepository
import com.luc4n3x.levyra.data.local.LocalMediaDao
import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.Track
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val MAX_DOCTOR_BATCH_LRC = 40

internal data class LocalDuplicateGroup(
    val key: String,
    val best: LocalMediaEntity,
    val redundant: List<LocalMediaEntity>
)

internal data class LocalTagCleanupSuggestion(
    val media: LocalMediaEntity,
    val suggestedTitle: String,
    val suggestedArtist: String,
    val suggestedAlbum: String = media.album
) {
    fun toTagEdits(): LocalTagEdits = LocalTagEdits(
        title = suggestedTitle,
        artist = suggestedArtist,
        album = suggestedAlbum,
        albumArtist = media.albumArtist,
        genre = media.genre,
        year = media.year.takeIf { it > 0 }?.toString().orEmpty(),
        trackNumber = media.trackNumber.takeIf { it > 0 }?.toString().orEmpty(),
        discNumber = media.discNumber.takeIf { it > 0 }?.toString().orEmpty(),
        composer = media.composer,
        lyricist = media.lyricist,
        comment = media.comment,
        copyright = media.copyright
    )
}

internal data class LocalDoctorReport(
    val duplicates: List<LocalDuplicateGroup> = emptyList(),
    val cleanupSuggestions: List<LocalTagCleanupSuggestion> = emptyList(),
    val totalLocalCount: Int = 0
)

internal data class BatchLrcProgress(
    val running: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0,
    val saved: Int = 0,
    val alreadyPresent: Int = 0,
    val blockedByStorage: Int = 0,
    val finished: Boolean = false
)

private val JUNK_BRACKET_PATTERN = Regex(
    """\s*[\(\[](?:official\s*(?:music\s*)?(?:video|audio|lyric(?:s)?|visualizer|mv)|lyric(?:s)?\s*video|audio\s*only|hd|4k|hq|320\s*kbps|256\s*kbps|192\s*kbps|128\s*kbps|mp3|flac|remaster(?:ed)?\s*\d{0,4}|video\s*oficial|audio\s*oficial|letra)[\)\]]""",
    RegexOption.IGNORE_CASE
)
private val URL_JUNK_PATTERN = Regex("""\b(?:https?://\S+|www\.\S+)\b""", RegexOption.IGNORE_CASE)
private val LEADING_TRACK_NUMBER_PATTERN = Regex("""^\s*\d{1,3}[\s._-]+(?=[A-Za-zÀ-ÿ])""")
private val MULTI_SPACE_PATTERN = Regex("""\s{2,}""")
private val LOSSLESS_EXTS = setOf("flac", "alac", "wav", "wave", "aiff", "aif", "ape")

internal fun cleanDirtyTrackMetadata(rawTitle: String, rawArtist: String): Pair<String, String> {
    var title = rawTitle.trim()
    var artist = rawArtist.trim()
    val unknownArtist = artist.isBlank() ||
        artist.equals("<unknown>", ignoreCase = true) ||
        artist.equals("unknown", ignoreCase = true) ||
        artist.equals("unknown artist", ignoreCase = true)

    if (title.contains('_') && !title.contains(' ')) {
        title = title.replace('_', ' ')
    }
    title = URL_JUNK_PATTERN.replace(title, " ")
    title = JUNK_BRACKET_PATTERN.replace(title, "")
    title = LEADING_TRACK_NUMBER_PATTERN.replace(title, "")
    title = MULTI_SPACE_PATTERN.replace(title, " ").trim(' ', '-', '_', '.')

    if (unknownArtist) {
        val dashIdx = title.indexOf(" - ")
        if (dashIdx in 2..(title.length - 3)) {
            val candidateArtist = title.substring(0, dashIdx).trim()
            val candidateTitle = title.substring(dashIdx + 3).trim()
            if (candidateArtist.isNotBlank() && candidateTitle.isNotBlank()) {
                artist = candidateArtist
                title = candidateTitle
            }
        }
    }

    if (artist.contains('_') && !artist.contains(' ')) {
        artist = artist.replace('_', ' ')
    }
    artist = MULTI_SPACE_PATTERN.replace(artist, " ").trim()
    return title to artist
}

internal fun analyzeLocalLibraryDoctor(media: Collection<LocalMediaEntity>): LocalDoctorReport {
    val available = media.filter { it.available }
    val grouped = LinkedHashMap<String, MutableList<LocalMediaEntity>>()
    available.forEach { item ->
        val normTitle = normalizeDoctorKey(item.title)
        val normArtist = normalizeDoctorKey(item.artist)
        val key = when {
            normTitle.isNotEmpty() && normArtist.isNotEmpty() -> "$normArtist|$normTitle"
            item.contentFingerprint.isNotBlank() -> "fp:${item.contentFingerprint}"
            else -> ""
        }
        if (key.isNotEmpty()) {
            grouped.getOrPut(key) { ArrayList() }.add(item)
        }
    }

    val durations = grouped.flatMap { (key, matches) ->
        if (matches.size < 2) return@flatMap emptyList()
        val bins = mutableListOf<MutableList<LocalMediaEntity>>()
        for (match in matches.sortedBy { it.durationMs }) {
            val bin = bins.lastOrNull()
            if (bin == null || match.durationMs - bin.first().durationMs > 2_000L ||
                (bin.first().durationMs <= 0L && match.durationMs > 0L)
            ) bins.add(mutableListOf(match)) else bin.add(match)
        }
        bins.map { group -> "$key|${group.first().durationMs}" to group }
    }
    val duplicates = durations.mapNotNull { (key, items) ->
        if (items.size < 2) return@mapNotNull null
        val ranked = items.sortedWith(
            compareByDescending<LocalMediaEntity> { isLosslessEntity(it) }
                .thenByDescending { it.bitrate }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.id }
        )
        LocalDuplicateGroup(
            key = key,
            best = ranked.first(),
            redundant = ranked.drop(1)
        )
    }.sortedByDescending { it.redundant.size }

    val albums = mutableMapOf<Pair<String, String>, String?>()
    for (row in available) {
        if (row.album.isBlank() || row.album.equals("<unknown>", true) || row.folderKey.isBlank() || row.artist.isBlank()) continue
        val key = row.folderKey to row.artist.trim().lowercase()
        if (key !in albums) albums[key] = row.album.trim()
        else if (!albums[key].equals(row.album.trim(), true)) albums[key] = null
    }
    val cleanups = available.mapNotNull { item ->
        val title = item.title.takeUnless { it.isBlank() || it.equals("<unknown>", true) }
            ?: item.displayName.substringBeforeLast('.')
        val (cleanTitle, cleanArtist) = cleanDirtyTrackMetadata(title, item.artist)
        val album = if (item.album.isBlank() || item.album.equals("<unknown>", true)) {
            albums[item.folderKey to cleanArtist.lowercase()] ?: item.album
        } else item.album
        if (cleanTitle.isBlank()) return@mapNotNull null
        val titleChanged = cleanTitle != item.title.trim()
        val artistChanged = cleanArtist.isNotBlank() && cleanArtist != item.artist.trim()
        if (!titleChanged && !artistChanged && album == item.album) return@mapNotNull null
        LocalTagCleanupSuggestion(
            media = item,
            suggestedTitle = cleanTitle,
            suggestedArtist = cleanArtist.ifBlank { item.artist },
            suggestedAlbum = album
        )
    }

    return LocalDoctorReport(
        duplicates = duplicates,
        cleanupSuggestions = cleanups,
        totalLocalCount = available.size
    )
}

internal suspend fun batchFetchAndSaveLocalLrc(
    context: Context,
    localMediaDao: LocalMediaDao,
    lyricsRepository: LyricsRepository,
    tracks: List<Track>,
    languageCode: String,
    onProgress: (BatchLrcProgress) -> Unit
): BatchLrcProgress = withContext(Dispatchers.IO) {
    val batch = tracks.take(MAX_DOCTOR_BATCH_LRC)
    var processed = 0
    var saved = 0
    var alreadyPresent = 0
    var blocked = 0
    onProgress(BatchLrcProgress(running = true, processed = 0, total = batch.size))
    for (track in batch) {
        currentCoroutineContext().ensureActive()
        val existing = loadLocalSidecarLrc(
            context = context,
            localMediaDao = localMediaDao,
            mediaUri = track.streamUrl.takeIf(::isLocalPlaybackUri).orEmpty(),
            localIdentityKey = localMediaIdentityKey(track).orEmpty()
        )
        if (!existing.isNullOrBlank()) {
            alreadyPresent += 1
        } else {
            val fetched = runCatching {
                lyricsRepository.fetch(
                    title = track.title,
                    artist = track.artist,
                    durationSec = (track.durationMs / 1_000L).coerceAtLeast(0L),
                    album = track.album,
                    languageCode = languageCode,
                    translate = false
                )
            }.onFailure { error ->
                if (error is CancellationException) throw error
            }.getOrNull()
            if (fetched != null && fetched.lines.isNotEmpty()) {
                when (saveLocalSidecarLrc(context, localMediaDao, track, fetched.lines, fetched.synced)) {
                    is LocalSidecarLrcWriteResult.Saved -> saved += 1
                    is LocalSidecarLrcWriteResult.NeedsPicker -> blocked += 1
                    else -> Unit
                }
            }
        }
        processed += 1
        onProgress(
            BatchLrcProgress(
                running = true,
                processed = processed,
                total = batch.size,
                saved = saved,
                alreadyPresent = alreadyPresent,
                blockedByStorage = blocked
            )
        )
    }
    val finalProgress = BatchLrcProgress(
        running = false,
        processed = processed,
        total = batch.size,
        saved = saved,
        alreadyPresent = alreadyPresent,
        blockedByStorage = blocked,
        finished = true
    )
    onProgress(finalProgress)
    finalProgress
}

private fun isLosslessEntity(entity: LocalMediaEntity): Boolean {
    val ext = entity.displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val mime = entity.mimeType.lowercase(Locale.ROOT)
    return ext in LOSSLESS_EXTS || mime.contains("flac") || mime.contains("alac") || mime.contains("wav")
}

private val DOCTOR_SEPARATORS = Regex("[^\\p{L}\\p{Nd}]+")

private fun normalizeDoctorKey(raw: String): String =
    raw.trim()
        .lowercase(Locale.ROOT)
        .replace(JUNK_BRACKET_PATTERN, "")
        .replace(DOCTOR_SEPARATORS, " ")
        .trim()
