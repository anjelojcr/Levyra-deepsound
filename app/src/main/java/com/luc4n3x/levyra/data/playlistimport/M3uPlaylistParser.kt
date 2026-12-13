package com.luc4n3x.levyra.data.playlistimport

import com.luc4n3x.levyra.data.local.LocalMediaEntity
import com.luc4n3x.levyra.domain.Track
import java.net.URLDecoder
import java.util.Locale

internal const val MAX_LOCAL_M3U_BYTES = 2 * 1024 * 1024
internal const val MAX_LOCAL_M3U_ENTRIES = 5_000

internal fun decodeLocalM3uBytes(bytes: ByteArray): String? {
    if (bytes.isEmpty() || bytes.size > MAX_LOCAL_M3U_BYTES) return null
    val text = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte() -> String(bytes, 2, bytes.size - 2, java.nio.charset.Charset.forName("UTF-16LE"))
        bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte() -> String(bytes, 2, bytes.size - 2, java.nio.charset.Charset.forName("UTF-16BE"))
        else -> String(bytes, Charsets.UTF_8)
    }
    return text.replace("\u0000", "").takeIf { it.isNotBlank() }
}

internal data class LocalM3uEntry(
    val rawPath: String,
    val extinfTitle: String = "",
    val extinfArtist: String = "",
    val durationSec: Int = -1
)

internal data class LocalM3uDraft(
    val name: String,
    val entries: List<LocalM3uEntry>,
    val truncated: Boolean = false
)

internal data class LocalM3uMatchResult(
    val playlistName: String,
    val matchedTracks: List<Track>,
    val totalEntries: Int,
    val unmatchedCount: Int
)

sealed interface LocalM3uImportOutcome {
    data class Imported(val playlistName: String, val matchedCount: Int, val totalCount: Int) : LocalM3uImportOutcome
    data class NoMatches(val totalCount: Int) : LocalM3uImportOutcome
    data object EmptyOrInvalid : LocalM3uImportOutcome
    data object TooLarge : LocalM3uImportOutcome
    data object Failed : LocalM3uImportOutcome
}

internal fun defaultM3uPlaylistName(fileName: String): String {
    val clean = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
    val stripped = clean
        .removeSuffix(".m3u8")
        .removeSuffix(".M3U8")
        .removeSuffix(".m3u")
        .removeSuffix(".M3U")
        .trim()
    return stripped.ifBlank { "Playlist" }.take(80)
}

internal fun parseLocalM3u(rawText: String, fallbackName: String): LocalM3uDraft {
    val cleaned = rawText.removePrefix("\uFEFF")
    val entries = ArrayList<LocalM3uEntry>()
    var playlistName = ""
    var pendingTitle = ""
    var pendingArtist = ""
    var pendingDuration = -1
    var truncated = false

    for (rawLine in cleaned.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#PLAYLIST:", ignoreCase = true)) {
            val candidate = line.substringAfter(':').trim().take(80)
            if (candidate.isNotBlank() && playlistName.isBlank()) {
                playlistName = candidate
            }
            continue
        }
        if (line.startsWith("#EXTINF:", ignoreCase = true)) {
            val payload = line.substringAfter(':')
            val commaIndex = payload.indexOf(',')
            val durationPart = if (commaIndex >= 0) payload.substring(0, commaIndex) else payload
            pendingDuration = durationPart.trim().substringBefore(' ').toIntOrNull() ?: -1
            val label = if (commaIndex >= 0) payload.substring(commaIndex + 1).trim() else ""
            val (artist, title) = splitExtinfLabel(label)
            pendingArtist = artist
            pendingTitle = title
            continue
        }
        if (line.startsWith("#")) continue
        if (entries.size >= MAX_LOCAL_M3U_ENTRIES) {
            truncated = true
            break
        }
        entries += LocalM3uEntry(
            rawPath = line,
            extinfTitle = pendingTitle,
            extinfArtist = pendingArtist,
            durationSec = pendingDuration
        )
        pendingTitle = ""
        pendingArtist = ""
        pendingDuration = -1
    }

    return LocalM3uDraft(
        name = playlistName.ifBlank { defaultM3uPlaylistName(fallbackName) },
        entries = entries,
        truncated = truncated
    )
}

internal fun matchLocalM3uEntries(
    draft: LocalM3uDraft,
    mediaByUri: Map<String, LocalMediaEntity>,
    songs: List<Track>
): LocalM3uMatchResult {
    if (draft.entries.isEmpty() || songs.isEmpty()) {
        return LocalM3uMatchResult(
            playlistName = draft.name,
            matchedTracks = emptyList(),
            totalEntries = draft.entries.size,
            unmatchedCount = draft.entries.size
        )
    }

    val byContentUri = HashMap<String, Track>(songs.size)
    val byFullPath = HashMap<String, Track>(songs.size)
    val byRelativePath = HashMap<String, Track>(songs.size)
    val byFileName = HashMap<String, MutableList<IndexedLocalSong>>(songs.size)
    val byStem = HashMap<String, MutableList<IndexedLocalSong>>(songs.size)
    val byArtistTitle = HashMap<String, Track>(songs.size)
    val byTitleOnly = HashMap<String, MutableList<Track>>(songs.size)

    songs.forEach { track ->
        val media = mediaByUri[track.streamUrl]
        val contentKey = track.streamUrl.trim().lowercase(Locale.ROOT)
        if (contentKey.isNotBlank()) byContentUri.putIfAbsent(contentKey, track)

        val normalizedFull = normalizeM3uPath(media?.filePath.orEmpty())
        val normalizedRel = normalizeM3uPath(
            listOf(media?.relativePath.orEmpty(), media?.displayName.orEmpty())
                .filter { it.isNotBlank() }
                .joinToString("/")
        )
        val fileName = media?.displayName
            ?.trim()
            ?.ifBlank { normalizedFull.substringAfterLast('/') }
            .orEmpty()
            .lowercase(Locale.ROOT)
        val pathSegments = (normalizedFull.ifBlank { normalizedRel })
            .split('/')
            .filter { it.isNotBlank() }
        val indexed = IndexedLocalSong(track = track, pathSegments = pathSegments)

        if (normalizedFull.isNotBlank()) byFullPath.putIfAbsent(normalizedFull, track)
        if (normalizedRel.isNotBlank()) byRelativePath.putIfAbsent(normalizedRel, track)
        if (fileName.isNotBlank()) {
            byFileName.getOrPut(fileName) { ArrayList() }.add(indexed)
            val stem = fileName.substringBeforeLast('.', fileName).trim()
            if (stem.isNotBlank()) {
                byStem.getOrPut(stem) { ArrayList() }.add(indexed)
            }
        }
        val cleanTitle = normalizeM3uToken(track.title)
        val cleanArtist = normalizeM3uToken(track.artist)
        if (cleanTitle.isNotBlank()) {
            if (cleanArtist.isNotBlank()) {
                byArtistTitle.putIfAbsent("$cleanArtist|$cleanTitle", track)
            }
            byTitleOnly.getOrPut(cleanTitle) { ArrayList() }.add(track)
        }
    }

    val matched = ArrayList<Track>()
    val seenIds = HashSet<String>()
    var unmatched = 0

    draft.entries.forEach { entry ->
        val resolved = resolveSingleM3uEntry(
            entry = entry,
            byContentUri = byContentUri,
            byFullPath = byFullPath,
            byRelativePath = byRelativePath,
            byFileName = byFileName,
            byStem = byStem,
            byArtistTitle = byArtistTitle,
            byTitleOnly = byTitleOnly
        )
        if (resolved == null) {
            unmatched += 1
        } else if (seenIds.add(resolved.id)) {
            matched += resolved
        }
    }

    return LocalM3uMatchResult(
        playlistName = draft.name,
        matchedTracks = matched,
        totalEntries = draft.entries.size,
        unmatchedCount = unmatched
    )
}

private data class IndexedLocalSong(
    val track: Track,
    val pathSegments: List<String>
)

private fun resolveSingleM3uEntry(
    entry: LocalM3uEntry,
    byContentUri: Map<String, Track>,
    byFullPath: Map<String, Track>,
    byRelativePath: Map<String, Track>,
    byFileName: Map<String, List<IndexedLocalSong>>,
    byStem: Map<String, List<IndexedLocalSong>>,
    byArtistTitle: Map<String, Track>,
    byTitleOnly: Map<String, List<Track>>
): Track? {
    val raw = entry.rawPath.trim()
    val lowerRaw = raw.lowercase(Locale.ROOT)
    if (lowerRaw.startsWith("http://") || lowerRaw.startsWith("https://")) {
        return matchByExtinf(entry, byArtistTitle, byTitleOnly)
    }
    byContentUri[lowerRaw]?.let { return it }

    val normalized = normalizeM3uPath(raw)
    if (normalized.isNotBlank()) {
        byFullPath[normalized]?.let { return it }
        byRelativePath[normalized]?.let { return it }

        val entrySegments = normalized.split('/').filter { it.isNotBlank() && it != "." && it != ".." }
        val fileName = entrySegments.lastOrNull().orEmpty()
        if (fileName.isNotBlank()) {
            byFileName[fileName]?.let { candidates ->
                pickBestPathCandidate(entrySegments, candidates)?.let { return it }
            }
            val stem = fileName.substringBeforeLast('.', fileName).trim()
            if (stem.isNotBlank()) {
                byStem[stem]?.let { candidates ->
                    pickBestPathCandidate(entrySegments, candidates)?.let { return it }
                }
            }
        }
    }

    return matchByExtinf(entry, byArtistTitle, byTitleOnly)
}

private fun matchByExtinf(
    entry: LocalM3uEntry,
    byArtistTitle: Map<String, Track>,
    byTitleOnly: Map<String, List<Track>>
): Track? {
    val cleanTitle = normalizeM3uToken(entry.extinfTitle)
    if (cleanTitle.isBlank()) return null
    val cleanArtist = normalizeM3uToken(entry.extinfArtist)
    if (cleanArtist.isNotBlank()) {
        byArtistTitle["$cleanArtist|$cleanTitle"]?.let { return it }
    }
    val titleMatches = byTitleOnly[cleanTitle].orEmpty()
    if (titleMatches.size == 1) return titleMatches.first()
    if (entry.durationSec > 0 && titleMatches.isNotEmpty()) {
        val targetMs = entry.durationSec * 1_000L
        titleMatches.minByOrNull { kotlin.math.abs(it.durationMs - targetMs) }
            ?.takeIf { kotlin.math.abs(it.durationMs - targetMs) <= 4_000L }
            ?.let { return it }
    }
    return null
}

private fun pickBestPathCandidate(
    entrySegments: List<String>,
    candidates: List<IndexedLocalSong>
): Track? {
    if (candidates.isEmpty()) return null
    if (candidates.size == 1) return candidates.first().track
    return candidates.maxByOrNull { candidate ->
        trailingSegmentOverlap(entrySegments, candidate.pathSegments)
    }?.track
}

private fun trailingSegmentOverlap(a: List<String>, b: List<String>): Int {
    var i = a.lastIndex
    var j = b.lastIndex
    var count = 0
    while (i >= 0 && j >= 0 && a[i] == b[j]) {
        count += 1
        i -= 1
        j -= 1
    }
    return count
}

private fun splitExtinfLabel(label: String): Pair<String, String> {
    if (label.isBlank()) return "" to ""
    val separators = listOf(" - ", " – ", " — ")
    for (separator in separators) {
        val index = label.indexOf(separator)
        if (index > 0) {
            val artist = label.substring(0, index).trim()
            val title = label.substring(index + separator.length).trim()
            if (artist.isNotBlank() && title.isNotBlank()) return artist to title
        }
    }
    return "" to label.trim()
}

internal fun normalizeM3uPath(raw: String): String {
    var value = raw.trim()
    if (value.isBlank()) return ""
    if (value.startsWith("file://", ignoreCase = true)) {
        value = value.substring(7)
    }
    if (value.contains('%')) {
        value = runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }.getOrDefault(value)
    }
    value = value.replace('\\', '/')
    while (value.contains("//")) value = value.replace("//", "/")
    return value.trimStart('/').lowercase(Locale.ROOT)
}

private fun normalizeM3uToken(raw: String): String =
    raw.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{Nd}]+"), " ")
        .trim()
