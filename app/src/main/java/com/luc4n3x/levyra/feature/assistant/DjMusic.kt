package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.isLocalPlaybackUri
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.viewmodel.downloadKeyFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val DJ_RESULT_LIMIT = 25

internal data class DjMusicAccess(
    val search: suspend (String, Int) -> List<Track>,
    val download: (List<Track>) -> Unit,
    val saved: Set<String>,
    val running: Set<String>,
    val progress: Map<String, Int>
) {
    fun eligible(track: Track): Boolean {
        val key = downloadKeyFor(track)
        return key !in saved && key !in running && !track.isLiveRadio() && !isLocalPlaybackUri(track.streamUrl)
    }
}

internal enum class DjVerb { Find, Play, Download }

internal data class DjRequest(
    val verb: DjVerb,
    val query: String = "",
    val count: Int = DJ_RESULT_LIMIT,
    val index: Int? = null,
    val artist: Boolean = false,
    val device: Boolean = false
)

private val command = Regex(
    """^(?:(?:por favor|please)\s+)?(busca(?:me|r)?|encuentra(?:me)?|search(?: for)?|find|descarga(?:me|r|la|las|lo|los)?|baja(?:me|r|la|las)?|download|pon(?:me|la|las)?|reproduce(?:me|la|las)?|play)(?:\s+|$)"""
)
private val numberOfSongs = Regex("""^(?:(?:las?|los?|the)\s+)?(?:top\s+)?(\d{1,2})\s*(?:primeras?|mejores|mas populares|canciones|temas|tracks|songs|most popular|first|top)?(?:\s+|$)""")
private val byArtist = Regex("""^(?:(?:las?|los?|todas las|todos los|the|all)\s+)?(?:(?:mejores|mas populares|top)\s+)?(?:canciones|musica|temas|songs|tracks|music|artista|artist)(?:\s+(?:de|del|by|from))?\s+""")
private val ordinal = Regex("""^(?:(?:la|el|the|cancion|song|numero)\s+)*(primera?|primero|segunda?|segundo|tercera?|tercero|cuarta?|cuarto|quinta?|quinto|first|second|third|fourth|fifth|#?\d{1,2})(?:\s+(?:cancion|song))?$""")
private val ordinalWords = listOf(listOf("primera", "primero", "primer", "first"), listOf("segunda", "segundo", "second"),
    listOf("tercera", "tercero", "tercer", "third"), listOf("cuarta", "cuarto", "fourth"), listOf("quinta", "quinto", "fifth"))

internal fun djRequest(prompt: String, currentArtist: String?, hasResults: Boolean): DjRequest? {
    val text = prompt.trim().trimEnd('?', '!', '.').replace(Regex("""\s+"""), " ")
    val lower = clean(text)
    val match = command.find(lower) ?: return null
    val word = match.groupValues[1]
    val verb = when {
        word.startsWith("descarga") || word.startsWith("baja") || word == "download" -> DjVerb.Download
        word.startsWith("pon") || word.startsWith("reproduce") || word == "play" -> DjVerb.Play
        else -> DjVerb.Find
    }
    var query = text.drop(match.value.length).trim()
    if (verb == DjVerb.Find) {
        val also = Regex("""(?:y\s+)?(?:descarga(?:me|la|las)?|download)\b""").find(clean(query))
        if (also != null && also.range.first == 0 && also.value.startsWith("y ")) {
            return djRequest("descarga " + query.drop(also.value.length), currentArtist, hasResults)
        }
    }
    val reference = clean(query)
    if (word.startsWith("baja") && reference.removePrefix("el ").startsWith("volumen")) return null
    if (verb != DjVerb.Find) {
        if (reference in listOf("todas", "todos", "todos los resultados", "all", "them", "las canciones", "esas")) {
            return DjRequest(verb)
        }
        if (reference in listOf("esta", "esta cancion", "la actual", "this song", "this one") ||
            (reference.isEmpty() && (word.endsWith("la") || word.endsWith("lo")))) {
            return DjRequest(verb, index = if (hasResults && (reference.isEmpty() || reference == "this one")) 0 else -1)
        }
        val row = ordinal.matchEntire(reference)?.groupValues?.get(1)
        if (row != null) {
            val position = row.removePrefix("#").toIntOrNull() ?: (ordinalWords.indexOfFirst { row in it } + 1)
            return DjRequest(verb, index = if (position > 0) position - 1 else DJ_RESULT_LIMIT)
        }
    }
    val explicitArtist = byArtist.containsMatchIn(reference)
    if (verb == DjVerb.Play && !explicitArtist && !word.startsWith("ponme") && !word.startsWith("reproduceme")) return null
    var count = DJ_RESULT_LIMIT
    val amount = numberOfSongs.find(reference)
    if (amount != null && (hasResults || amount.value.trim() != amount.groupValues[1])) {
        count = amount.groupValues[1].toInt().coerceIn(0, DJ_RESULT_LIMIT)
        query = query.drop(amount.value.length).trim()
    }
    if (clean(query) in listOf("este artista", "del artista actual", "de este artista", "this artist", "by this artist")) {
        return DjRequest(verb, currentArtist.orEmpty(), count, artist = true)
    }
    val prefix = byArtist.find(clean(query)) ?: if (amount != null) Regex("""^(?:de|by|from)\s+""").find(clean(query)) else null
    if (prefix != null) query = query.drop(prefix.value.length).trim()
    if (clean(query) in listOf("este artista", "this artist")) query = currentArtist.orEmpty()
    val local = Regex("""(?:^|\s+)(?:en mi dispositivo|en el dispositivo|en mi biblioteca|on device|in my library)$""").find(clean(query))
    if (local != null) query = query.take(local.range.first).trim()
    return DjRequest(verb, query, count, artist = prefix != null, device = local != null)
}

internal suspend fun AssistantLibraryContext.djResults(
    request: DjRequest,
    previous: List<Track>
): List<Track> = withContext(Dispatchers.Default) {
    val index = request.index
    if (index != null) return@withContext listOfNotNull(if (index == -1) currentTrack else previous.getOrNull(index))
    if (request.count == 0) return@withContext emptyList()
    if (request.query.isBlank()) {
        return@withContext if (request.artist || request.verb == DjVerb.Find) emptyList() else previous.take(request.count)
    }
    val needle = clean(request.query)
    val library = if (request.device) localSongs.asSequence() else localSongs.asSequence().plus(favorites)
    val local = library.filter { track ->
        clean(track.artist).contains(needle) || !request.artist &&
            (clean(track.title).contains(needle) || clean(track.album).contains(needle))
    }.distinctBy(::downloadKeyFor).take(DJ_RESULT_LIMIT).toList()
    if (request.device || LocalModePolicy.isEnabled() || music == null) return@withContext local.take(request.count)
    val remote = music.search(request.query, DJ_RESULT_LIMIT)
        .filter { !request.artist || clean(it.artist).contains(needle) }
    (remote + local).distinctBy(::downloadKeyFor).take(request.count)
}
