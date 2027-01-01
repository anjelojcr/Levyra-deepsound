package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.ListenEvent
import com.luc4n3x.levyra.domain.Track
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

internal enum class DjStyle { Standard, Nostalgia, Romance, Party, Discover, Custom }

internal fun DjPlan.withStyle(style: DjStyle) = when (style) {
    DjStyle.Nostalgia -> copy(forgotten = true, favorites = true, curve = listOf(35, 55, 60, 50, 35))
    DjStyle.Romance -> copy(curve = listOf(25, 35, 45, 35, 20))
    DjStyle.Party -> copy(curve = listOf(55, 75, 90, 95, 80))
    DjStyle.Discover -> copy(unique = true, forgotten = true, favorites = false)
    DjStyle.Standard, DjStyle.Custom -> this
}

private val explicitKeep = Regex("""(?:conserv\w*|manten\w*|deja|keep|respeta).{0,32}?(?:primer[ao]s?|first)\s+(\d{1,3}|una?|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|one|two|three|four|five|six|seven|eight|nine|ten)\b""")
private val keepWords = listOf("una", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez")
private val firstWords = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

internal fun keepFirst(text: String): Int {
    val token = explicitKeep.find(clean(text))?.groupValues?.get(1) ?: return 0
    return when (token) {
        "un" -> 1
        else -> token.toIntOrNull() ?: (maxOf(keepWords.indexOf(token), firstWords.indexOf(token)) + 1)
    }.coerceIn(0, 100)
}

internal fun djFollowUp(text: String): Boolean {
    val query = clean(text)
    return keepFirst(text) > 0 || listOf("ahora ", "cambia ", "hazlo ", "hazla ", "mas ", "menos ",
        "now ", "change ", "make it ", "more ", "less ").any { query.startsWith(it) }
}

internal data class DjRecall(val from: Long, val until: Long) {
    fun matching(events: List<ListenEvent>) = events.asSequence()
        .filter { it.startedAt in from until until && it.listenedMs > 0 }
        .sortedBy { it.startedAt }.take(100).toList()

    fun tracks(events: List<ListenEvent>, pool: List<DjCandidate>): List<Track> {
        val byId = pool.associate { it.track.id to it.track }
        val needed = events.filter { it.trackId.isBlank() || it.trackId !in byId }
        val byName = if (needed.isEmpty()) emptyMap() else pool.associate { mixKey(it.track) to it.track }
        return events.mapNotNull { event ->
            event.trackId.takeIf { it.isNotBlank() }?.let(byId::get)
                ?: byName[clean(event.title.trim()) + "\u0000" + clean(event.artist.trim())]
        }.distinctBy { it.streamUrl }
    }
}

private val weekdays = listOf("domingo", "lunes", "martes", "miercoles", "jueves", "viernes", "sabado")
private val weekNames = listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")
private val clockHour = Regex("""(?:a las?|at)\s+(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\b""")

internal fun djRecall(text: String, now: Long, zone: TimeZone = TimeZone.getDefault()): DjRecall? {
    val query = clean(text)
    if (listOf("escuch", "sono", "sonaba", "reproduj", "played", "listen", "history", "historial").none(query::contains)) return null
    val clock = Calendar.getInstance(zone, Locale.ROOT).apply { timeInMillis = now }
    val words = query.split(Regex("[^a-z]+")).toSet()
    val weekday = (0..6).firstOrNull { weekdays[it] in words || weekNames[it] in words }
    val back = when {
        "anteayer" in words -> 2
        "ayer" in words || "yesterday" in words || "anoche" in words || "last night" in query -> 1
        "hoy" in words || "today" in words -> 0
        weekday != null -> {
            val distance = (clock.get(Calendar.DAY_OF_WEEK) - 1 - weekday + 7) % 7
            if (distance == 0 && ("pasado" in words || "last" in words)) 7 else distance
        }
        else -> return null
    }
    val time = clockHour.find(query)
    val (hour, span) = when {
        time != null -> {
            val n = time.groupValues[1].toInt()
            if (n !in 0..23) return null
            val pm = time.groupValues[3] == "pm" || "noche" in words || "tarde" in words
            (if (pm && n in 1..11) n + 12 else if (n == 12 && time.groupValues[3] == "am") 0 else n) to 1
        }
        "madrugada" in words -> 0 to 6
        "manana" in words || "morning" in words -> 6 to 6
        "tarde" in words || "afternoon" in words -> 12 to 6
        words.any { it in listOf("anoche", "noche", "night", "evening") } -> 18 to 6
        else -> 0 to 24
    }
    clock.add(Calendar.DAY_OF_MONTH, -back)
    clock.set(Calendar.HOUR_OF_DAY, hour)
    clock.set(Calendar.MINUTE, 0)
    clock.set(Calendar.SECOND, 0)
    clock.set(Calendar.MILLISECOND, 0)
    val from = clock.timeInMillis
    clock.set(Calendar.HOUR_OF_DAY, hour + span)
    return DjRecall(from, clock.timeInMillis)
}

internal fun dailyPool(pool: List<DjCandidate>, day: Long): List<DjCandidate> =
    pool.shuffled(kotlin.random.Random(day))

internal fun preferredArtists(choices: Map<String, Int>, favorite: String, other: String): Map<String, Int> {
    val next = LinkedHashMap(choices)
    fun vote(name: String, step: Int) {
        val artist = name.trim().lowercase()
        if (artist.isNotEmpty()) next[artist] = ((next.remove(artist) ?: 0) + step).coerceIn(-4, 4)
    }
    if (!favorite.trim().equals(other.trim(), true)) {
        vote(favorite, 1)
        vote(other, -1)
    }
    while (next.size > 100) next.remove(next.keys.first())
    return next
}
