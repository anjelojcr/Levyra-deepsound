package com.luc4n3x.levyra.domain

enum class ListeningDnaPeriod(val days: Int) {
    Week(7),
    Month(30),
    HalfYear(182),
    AllTime(0)
}

data class DnaArtist(
    val name: String,
    val plays: Int,
    val listenedMs: Long,
    val weight: Float
)

data class DnaTrend(val name: String, val previous: Int?, val current: Int)

data class ListeningDna(
    val period: ListeningDnaPeriod = ListeningDnaPeriod.Month,
    val totalListenMs: Long = 0L,
    val plays: Int = 0,
    val distinctTracks: Int = 0,
    val distinctArtists: Int = 0,
    val completionRate: Int = 0,
    val discoveryRate: Int = 0,
    val peakHour: Int = -1,
    val artists: List<DnaArtist> = emptyList(),
    val tracks: List<PulseTrack> = emptyList(),
    val hourBuckets: List<Long> = emptyList(),
    val genres: List<DnaTrend> = emptyList(),
    val decliningArtists: List<DnaTrend> = emptyList(),
    val rediscovered: List<PulseTrack> = emptyList()
) {
    val hasSignal: Boolean
        get() = plays > 0 || totalListenMs > 0L

    val totalMinutes: Long
        get() = totalListenMs / 60_000L
}

object ListeningDnaEngine {

    private const val ArtistLimit = 8
    private const val TrackLimit = 8
    private const val HoursPerDay = 24
    private const val DayMs = 24L * 60L * 60L * 1000L
    private const val DiscoveryReferenceDays = 30L

    fun build(
        events: List<ListenEvent>,
        period: ListeningDnaPeriod,
        nowMs: Long = System.currentTimeMillis(),
        zoneOffsetMs: Long = 0L
    ): ListeningDna {
        val valid = events.filter {
            ListenPlayPolicy.isRecordableEvent(it.listenedMs) && it.startedAt in 1..nowMs
        }
        if (valid.isEmpty()) return ListeningDna(period = period, hourBuckets = List(HoursPerDay) { 0L })

        val firstSeen = HashMap<String, Long>(valid.size)
        for (event in valid) {
            val key = trackKey(event)
            val previous = firstSeen[key]
            if (previous == null || event.startedAt < previous) firstSeen[key] = event.startedAt
        }

        val windowStart = if (period.days <= 0) 0L else nowMs - period.days * DayMs
        val discoveryStart = if (windowStart > 0L) windowStart else nowMs - DiscoveryReferenceDays * DayMs
        val scoped = if (windowStart <= 0L) valid else valid.filter { it.startedAt >= windowStart }
        if (scoped.isEmpty()) return ListeningDna(period = period, hourBuckets = List(HoursPerDay) { 0L })

        val previousStart = windowStart - period.days * DayMs
        val earlier = HashSet<String>()
        val previousTracks = HashSet<String>()
        val previousArtists = LinkedHashMap<String, ArtistAccumulator>()
        val previousGenres = LinkedHashMap<String, Long>()
        val genreTimes = LinkedHashMap<String, Long>()
        val genreLabels = HashMap<String, String>()
        var previousMs = 0L
        if (period != ListeningDnaPeriod.AllTime) {
            for (event in valid) {
                if (event.startedAt >= windowStart) continue
                if (event.startedAt < previousStart) {
                    if (ListenPlayPolicy.isCountedPlay(event)) earlier.add(trackKey(event))
                    continue
                }
                previousMs += event.listenedMs
                val genre = normalizeListeningGenre(event.genre).lowercase()
                if (genre.isNotEmpty()) previousGenres[genre] = (previousGenres[genre] ?: 0L) + event.listenedMs
                val artist = event.artist.trim()
                if (artist.isNotEmpty()) previousArtists.getOrPut(artist.lowercase()) { ArtistAccumulator(artist) }.add(event)
                if (ListenPlayPolicy.isCountedPlay(event)) previousTracks.add(trackKey(event))
            }
        }
        val hourBuckets = LongArray(HoursPerDay)
        var countedPlays = 0
        val artistPlays = LinkedHashMap<String, ArtistAccumulator>()
        val trackPlays = LinkedHashMap<String, TrackAccumulator>()
        val distinctTracks = HashSet<String>(scoped.size)
        var totalListenMs = 0L
        var completed = 0
        var discovered = 0

        for (event in scoped) {
            totalListenMs += event.listenedMs
            if (period != ListeningDnaPeriod.AllTime) {
                val genre = normalizeListeningGenre(event.genre)
                if (genre.isNotEmpty()) {
                    val key = genre.lowercase()
                    genreLabels.putIfAbsent(key, genre)
                    genreTimes[key] = (genreTimes[key] ?: 0L) + event.listenedMs
                }
            }
            if (event.completed) completed += 1
            if (ListenPlayPolicy.isCountedPlay(event)) countedPlays += 1
            val hour = (((event.startedAt + zoneOffsetMs) / 3_600_000L) % HoursPerDay).toInt()
            hourBuckets[if (hour < 0) hour + HoursPerDay else hour] += event.listenedMs

            val key = trackKey(event)
            distinctTracks.add(key)
            if ((firstSeen[key] ?: event.startedAt) >= discoveryStart) discovered += 1

            val trackAccumulator = trackPlays.getOrPut(key) {
                TrackAccumulator(event.trackId, event.title, event.artist, event.startedAt)
            }
            trackAccumulator.add(event)

            val artistKey = event.artist.trim().lowercase()
            if (artistKey.isNotEmpty()) {
                artistPlays.getOrPut(artistKey) { ArtistAccumulator(event.artist.trim()) }.add(event)
            }
        }

        val artistTotal = artistPlays.values.sumOf { it.listenedMs }.coerceAtLeast(1L)
        val artists = artistPlays.values
            .sortedWith(compareByDescending<ArtistAccumulator> { it.listenedMs }.thenByDescending { it.plays })
            .take(ArtistLimit)
            .map {
                DnaArtist(
                    name = it.name,
                    plays = it.plays,
                    listenedMs = it.listenedMs,
                    weight = (it.listenedMs.toFloat() / artistTotal.toFloat()).coerceIn(0f, 1f)
                )
            }

        val genres = genreTimes.entries.sortedByDescending { it.value }.take(5).map { (key, ms) ->
            DnaTrend(
                genreLabels.getValue(key),
                if (previousGenres.isEmpty()) null else ((previousGenres[key] ?: 0L) * 100 / previousMs).toInt(),
                (ms * 100 / totalListenMs).toInt()
            )
        }
        val declining = previousArtists.mapNotNull { (key, prior) ->
            val count = artistPlays[key]?.plays ?: 0
            if (prior.plays >= 2 && count < prior.plays) DnaTrend(prior.name, prior.plays, count) else null
        }.sortedByDescending { it.previous!! - it.current }.take(4)
        val rediscovered = trackPlays.asSequence()
            .filter { (key, track) -> track.plays > 0 && key in earlier && key !in previousTracks }
            .map { it.value }
            .sortedByDescending { it.listenedMs }
            .take(5)
            .map { it.toPulseTrack() }
            .toList()
        val tracks = trackPlays.values
            .sortedWith(compareByDescending<TrackAccumulator> { it.listenedMs }.thenByDescending { it.plays })
            .take(TrackLimit)
            .map { it.toPulseTrack() }

        var peakHour = -1
        var peakValue = 0L
        for (hour in 0 until HoursPerDay) {
            if (hourBuckets[hour] > peakValue) {
                peakValue = hourBuckets[hour]
                peakHour = hour
            }
        }

        return ListeningDna(
            period = period,
            totalListenMs = totalListenMs,
            plays = countedPlays,
            distinctTracks = distinctTracks.size,
            distinctArtists = artistPlays.size,
            completionRate = (completed * 100) / scoped.size,
            discoveryRate = (discovered * 100) / scoped.size,
            peakHour = peakHour,
            artists = artists,
            tracks = tracks,
            hourBuckets = hourBuckets.toList(),
            genres = genres,
            decliningArtists = declining,
            rediscovered = rediscovered
        )
    }

    fun buildAllTime(
        lifetime: LifetimeListening,
        events: List<ListenEvent>,
        nowMs: Long = System.currentTimeMillis(),
        zoneOffsetMs: Long = 0L
    ): ListeningDna {
        val window = build(events, ListeningDnaPeriod.AllTime, nowMs, zoneOffsetMs)
        if (!lifetime.hasSignal) return window
        val artistTotal = lifetime.artists.sumOf { it.listenedMs }.coerceAtLeast(1L)
        val artists = lifetime.artists.map { artist ->
            DnaArtist(
                name = artist.name,
                plays = artist.countedPlays,
                listenedMs = artist.listenedMs,
                weight = (artist.listenedMs.toFloat() / artistTotal.toFloat()).coerceIn(0f, 1f)
            )
        }
        val completionRate = if (lifetime.eventCount > 0) {
            ((lifetime.completedCount * 100) / lifetime.eventCount).coerceIn(0, 100)
        } else {
            0
        }
        return window.copy(
            totalListenMs = lifetime.totalListenMs,
            plays = lifetime.countedPlays,
            distinctTracks = lifetime.distinctTracks,
            distinctArtists = lifetime.distinctArtists,
            completionRate = completionRate,
            discoveryRate = 0,
            artists = artists.ifEmpty { window.artists },
            tracks = lifetime.tracks.ifEmpty { window.tracks }
        )
    }

    private fun trackKey(event: ListenEvent): String = ListenIdentity.trackKey(event)

    private class ArtistAccumulator(val name: String) {
        var plays: Int = 0
        var listenedMs: Long = 0L

        fun add(event: ListenEvent) {
            if (ListenPlayPolicy.isCountedPlay(event)) plays += 1
            listenedMs += event.listenedMs
        }
    }

    private class TrackAccumulator(
        val trackId: String,
        val title: String,
        val artist: String,
        val startedAt: Long
    ) {
        fun toPulseTrack() = PulseTrack(trackId, title, artist, plays, listenedMs)

        var plays: Int = 0
        var listenedMs: Long = 0L

        fun add(event: ListenEvent) {
            if (ListenPlayPolicy.isCountedPlay(event)) plays += 1
            listenedMs += event.listenedMs
        }
    }
}
