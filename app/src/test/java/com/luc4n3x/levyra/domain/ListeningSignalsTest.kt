package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSignalsTest {

    private val now = 1_750_000_000_000L

    private fun track(id: String, artist: String, title: String = "Title $id"): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        durationMs = 200_000L,
        streamUrl = "",
        videoUrl = "",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "youtube",
        moodTags = setOf("music"),
        energy = 50,
        vocal = 50,
        replayScore = 50,
        cacheScore = 50,
        accentStart = 0,
        accentEnd = 0
    )

    private fun event(
        id: String,
        artist: String,
        listenedMs: Long,
        completed: Boolean = false,
        durationMs: Long = 200_000L,
        startedAt: Long = now
    ): ListenEvent = ListenEvent(
        trackId = id,
        title = "Title $id",
        artist = artist,
        listenedMs = listenedMs,
        trackDurationMs = durationMs,
        completed = completed,
        startedAt = startedAt
    )

    @Test
    fun `completion ratio uses listened over duration and saturates at one`() {
        assertEquals(0.5, ListeningSignalEngine.completionRatio(event("a", "A", 100_000L)), 0.001)
        assertEquals(1.0, ListeningSignalEngine.completionRatio(event("a", "A", 400_000L)), 0.001)
        assertEquals(1.0, ListeningSignalEngine.completionRatio(event("a", "A", 1_000L, completed = true)), 0.001)
    }

    @Test
    fun `unknown duration falls back to the counted play threshold`() {
        val short = event("a", "A", 10_000L, durationMs = 0L)
        val long = event("a", "A", 45_000L, durationMs = 0L)
        assertEquals(0.0, ListeningSignalEngine.completionRatio(short), 0.001)
        assertEquals(1.0, ListeningSignalEngine.completionRatio(long), 0.001)
    }

    @Test
    fun `repeated early skips build a strong negative signal that suppresses the track`() {
        val events = List(3) { index ->
            event("skipme", "Noisy", 8_000L, startedAt = now - index * 1_000L)
        }
        val profile = ListeningSignalEngine.build(events, nowMs = now)
        val signal = profile.tracks.getValue("skipme")

        assertEquals(3, signal.plays)
        assertEquals(0, signal.countedPlays)
        assertEquals(3, signal.earlySkips)
        assertTrue(profile.isSuppressed(track("skipme", "Noisy")))
    }

    @Test
    fun `a favorited track is never suppressed`() {
        val events = List(3) { event("skipme", "Noisy", 8_000L) }
        val profile = ListeningSignalEngine.build(
            events = events,
            favorites = listOf(track("skipme", "Noisy")),
            nowMs = now
        )
        assertFalse(profile.isSuppressed(track("skipme", "Noisy")))
    }

    private fun local(id: String, artist: String = id) =
        track(id, artist).copy(streamUrl = "content://music/$id", energy = 0)

    @Test
    fun localDescriptionMatchesSpanishMoodAndRealMetadataOnly() {
        val moods = listOf(
            Mood("chill", "Calma", "", "", 30, setOf("ambient"), 0, 0),
            Mood("drive", "Viaje", "", "", 60, setOf("night"), 0, 0)
        )
        val library = listOf(
            local("day").copy(genre = "Metal"),
            local("late").copy(genre = "Ambient", title = "Noche"),
            local("work").copy(genre = "Ambient")
        )
        fun find(request: FlowRequest) = buildListeningFlow(
            library, ListeningSignalProfile(), "", null, ArtistExclusions(), ContentFilterRules.Inactive,
            emptySet(), kotlin.random.Random(1), request, moods
        )
        assertEquals(listOf("late", "work"), find(FlowRequest("música tranquila para conducir de noche")).map { it.id })
        assertEquals(setOf("late", "work"), find(FlowRequest(mood = "chill")).map { it.id }.toSet())
        assertTrue(find(FlowRequest("unmatched")).isEmpty())
    }

    @Test
    fun forgottenMixRequiresAPreviousListenAtLeastThirtyDaysAgo() {
        val now = 100L * 86_400_000L
        val library = listOf(local("new"), local("recent"), local("older"))
        val mix = buildListeningFlow(
            library, ListeningSignalProfile(), "", null, ArtistExclusions(), ContentFilterRules.Inactive, emptySet(),
            request = FlowRequest(forgotten = true),
            lastPlayed = mapOf("recent" to now - 60000, "older" to now - 30L * 86_400_000L),
            now = now
        )
        assertEquals("older", mix.single().id)
    }

    @Test
    fun decadeAndCapsuleRequireMatchingMetadataAndRecordedListens() {
        val request = FlowDescription(FlowRequest("música romántica de los 2000 para viajar"), emptyList())
        val track = local("r").copy(year = "2006", genre = "Balada")
        assertTrue(request.score(track) > 0)
        assertEquals(-1, request.score(track.copy(year = "2010")))
        assertEquals(-1, request.score(track.copy(year = "")))
        val center = now - 180L * 86_400_000L
        val heard = event("r", "r", 130000L, startedAt = center)
        val events = listOf(heard, event("skip", "s", 1200L, startedAt = center), event("today", "t", 180000L))
        assertEquals(mapOf(ListenIdentity.trackKey(heard) to center), capsuleKeys(events, 180, now))
        assertTrue(capsuleKeys(events, 365, now).isEmpty())
    }

    @Test
    fun infiniteFlowRetainsEligibleSongsBeyondFirstWindow() {
        val songs = (0..136).map { local("song$it") }
        val mix = buildListeningFlow(
            songs, ListeningSignalProfile(), "", null, ArtistExclusions(), ContentFilterRules.Inactive,
            emptySet(), kotlin.random.Random(1), FlowRequest(infinite = true)
        )
        assertEquals(songs.map { it.id }.toSet(), mix.map { it.id }.toSet())
    }

    @Test
    fun duplicateReviewSeparatesSavedActiveSimilarAndDifferentVersions() {
        val saved = DownloadedTrack(1L, "saved", "Title", "Singer", "", 180000, "song", "content://1", "audio/mp4", true, 1)
        val song = local("saved").copy(title = "Title", artist = "Singer", durationMs = 180000)
        val busy = local("busy")
        val match = song.copy(id = "other", title = "  TITLE ", durationMs = 183000)
        val live = song.copy(id = "live", durationMs = 190000)
        val selection = listOf(song, busy, match, live, live)
        val check = com.luc4n3x.levyra.viewmodel.reviewDownloads(selection, listOf(saved), emptyList(), setOf("busy"), true)
        assertTrue(check.needsReview)
        assertEquals(listOf(busy), check.active)
        assertEquals(listOf(song), check.saved)
        assertEquals(listOf(match), check.similar)
        assertEquals(listOf(live), check.fresh)
        assertEquals(listOf(match, live), check.allowed)
        assertEquals(1, check.repeated)
        val manual = com.luc4n3x.levyra.viewmodel.reviewDownloads(listOf(song), listOf(saved), emptyList(), emptySet(), false)
        assertEquals(listOf(song), manual.allowed)
        assertTrue(manual.fresh.isEmpty())
        val device = com.luc4n3x.levyra.viewmodel.reviewDownloads(listOf(match), emptyList(), listOf(song), emptySet(), true)
        assertEquals(listOf(match), device.similar)
    }

    @Test
    fun durationMixKeepsCompleteTracksAndNeverExceedsBudget() {
        val pool = listOf(4L, 8L, 7L, 3L).mapIndexed { i, minutes -> local("s$i").copy(durationMs = minutes * 60000) }
        val result = timedMix(pool, 15)
        assertEquals(15L * 60000, result.sumOf { it.durationMs })
        assertTrue(result.all { it in pool })
        assertTrue(timedMix(pool, 1).isEmpty())
    }

    @Test
    fun acousticScanRequiresTwoDistinctLocalFilesOfSimilarDuration() {
        val song = local("a").copy(durationMs = 180000)
        val same = local("b").copy(durationMs = 181000)
        val remote = same.copy(streamUrl = "https://example.invalid")
        val other = local("z").copy(durationMs = 161000)
        val candidates = com.luc4n3x.levyra.player.fingerprintCandidates(listOf(same, song, remote, song, other))
        assertEquals(listOf(song, same), candidates)
    }

    @Test
    fun exerciseFlowUsesEnergyAndStyleAsSignals() {
        val a = local("a").copy(energy = 20, genre = "ambient")
        val b = local("b").copy(energy = 85, genre = "rock")
        fun first(activity: FlowActivity) = buildListeningFlow(
            listOf(a, b), ListeningSignalProfile(), "", null, ArtistExclusions(), ContentFilterRules.Inactive,
            emptySet(), kotlin.random.Random(1), FlowRequest(activity = activity)
        ).first()
        assertEquals(b, first(FlowActivity.Workout))
        assertEquals(a, first(FlowActivity.Relax))
    }

    private fun flow(
        songs: List<Track>,
        profile: ListeningSignalProfile = ListeningSignalProfile(),
        artist: String = "",
        current: Track? = null,
        exclusions: ArtistExclusions = ArtistExclusions(),
        rules: ContentFilterRules = ContentFilterRules.Inactive,
        unavailable: Set<String> = emptySet()
    ) = buildListeningFlow(songs, profile, artist, current, exclusions, rules, unavailable, kotlin.random.Random(17))

    @Test
    fun `flow without history offers a bounded mix and leaves the source untouched`() {
        val songs = (1..50).map { local("song$it") }
        val before = songs.toList()
        val mix = flow(songs)
        assertEquals(30, mix.distinct().size)
        assertTrue(songs.containsAll(mix))
        assertEquals(before, songs)
        assertTrue(flow(emptyList()).isEmpty())
    }

    @Test
    fun `flow respects blocked content exclusions feedback and missing or remote files`() {
        val blocked = local("abcdefghijk")
        val unavailable = local("missing")
        val avoided = local("avoid")
        val songs = listOf(blocked, unavailable, avoided, local("artist"), track("online", "Remote"))
        val profile = ListeningSignalProfile(feedback = RecommendationFeedback(avoidedTrackKeys = setOf("avoid")))
        fun eligible(pool: List<Track>) = flow(
            pool, profile,
            exclusions = ArtistExclusions.from(listOf(ExcludedArtist("", "artist", now))),
            rules = ContentFilterRules(blockedTrackKeys = contentTrackKeys(blocked)),
            unavailable = setOf(unavailable.streamUrl)
        )
        assertTrue(eligible(songs).isEmpty())
        assertEquals(listOf(local("ok")), eligible(songs + local("ok")))
    }

    @Test
    fun `flow learns from completions and skips and separates repeated artists`() {
        val events = List(4) { event("skipped", "Noisy", 6_000) } +
            listOf(event("a", "Pair", 200_000, true), event("b", "Pair", 200_000, true))
        val mix = flow(
            listOf(local("skipped", "Noisy"), local("new"), local("a", "Pair"), local("b", "Pair")),
            ListeningSignalEngine.build(events, nowMs = now)
        )
        assertEquals(listOf("Pair", "new", "Pair"), mix.map { it.artist })
    }

    @Test
    fun `flow uses time of day artist genre and energy when known`() {
        val other = local("other")
        val match = local("match").copy(genre = "Rock", energy = 70)
        val seed = local("seed").copy(genre = "rock", energy = 75)
        val songs = listOf(other, match)
        assertEquals(match, flow(songs, artist = "Match").first())
        assertEquals(match, flow(songs, current = seed).first())
        assertEquals(other, flow(songs, artist = "match", current = match).first())
    }

    @Test
    fun `flow keeps one copy per recording and keeps the local uri`() {
        val song = local("unique")
        val duplicate = song.copy(id = "copy", streamUrl = "file:///other")
        assertEquals(listOf(song), flow(listOf(song, duplicate, song.copy(id = "alias"))))
    }

    @Test
    fun `completed repeats outrank a barely played track`() {
        val events = listOf(
            event("loved", "Alpha", 200_000L, completed = true),
            event("loved", "Alpha", 200_000L, completed = true),
            event("meh", "Beta", 12_000L)
        )
        val profile = ListeningSignalEngine.build(events, nowMs = now)
        assertTrue(profile.trackScore(track("loved", "Alpha")) > profile.trackScore(track("meh", "Beta")))
    }

    @Test
    fun `followed artists and playlist presence raise the score`() {
        val plain = ListeningSignalEngine.build(emptyList(), nowMs = now)
        val boosted = ListeningSignalEngine.build(
            events = emptyList(),
            playlistTracks = listOf(track("t1", "Alpha")),
            followedArtists = listOf("Alpha"),
            nowMs = now
        )
        assertEquals(0, plain.trackScore(track("t1", "Alpha")))
        assertTrue(boosted.trackScore(track("t1", "Alpha")) > 0)
    }

    @Test
    fun `artist affinity is credited to every collaborator`() {
        val events = listOf(event("duet", "Alpha feat. Beta", 200_000L, completed = true))
        val profile = ListeningSignalEngine.build(events, nowMs = now)

        assertTrue(profile.artists.containsKey("alpha"))
        assertTrue(profile.artists.containsKey("beta"))
        assertTrue(profile.artistScore("Beta") > 0)
    }

    @Test
    fun `ranker keeps original order when there is no signal`() {
        val candidates = listOf(track("a", "Alpha"), track("b", "Beta"))
        val ranked = ListeningSignalRanker.rank(candidates, ListeningSignalProfile())
        assertEquals(candidates, ranked)
    }

    @Test
    fun `ranker drops suppressed candidates but never returns an empty list`() {
        val events = List(3) { event("skipme", "Noisy", 8_000L) }
        val profile = ListeningSignalEngine.build(events, nowMs = now)

        val mixed = ListeningSignalRanker.rank(
            listOf(track("skipme", "Noisy"), track("keep", "Alpha")),
            profile
        )
        assertEquals(listOf(track("keep", "Alpha")), mixed)

        val onlySuppressed = ListeningSignalRanker.rank(listOf(track("skipme", "Noisy")), profile)
        assertEquals(1, onlySuppressed.size)
    }

    @Test
    fun `ranker limits consecutive tracks from the same artist`() {
        val candidates = listOf(
            track("a1", "Alpha"),
            track("a2", "Alpha"),
            track("a3", "Alpha"),
            track("b1", "Beta")
        )
        val profile = ListeningSignalEngine.build(
            events = listOf(event("a1", "Alpha", 200_000L, completed = true)),
            followedArtists = listOf("Alpha"),
            nowMs = now
        )
        val ranked = ListeningSignalRanker.rank(candidates, profile, limit = 3, artistRunLimit = 2)

        assertEquals(3, ranked.size)
        assertEquals("Beta", ranked[2].artist)
    }

    @Test
    fun `deferred higher ranked artist becomes eligible after another artist`() {
        val candidates = listOf(
            track("a1", "Alpha"),
            track("a2", "Alpha"),
            track("a3", "Alpha"),
            track("b1", "Beta"),
            track("c1", "Charlie")
        )
        val profile = ListeningSignalEngine.build(
            events = listOf(
                event("a1", "Alpha", 200_000L, completed = true),
                event("a2", "Alpha", 200_000L, completed = true),
                event("a3", "Alpha", 200_000L, completed = true)
            ),
            nowMs = now
        )

        val ranked = ListeningSignalRanker.rank(candidates, profile, limit = 4, artistRunLimit = 2)

        assertEquals(listOf("a1", "a2", "b1", "a3"), ranked.map { it.id })
    }

    @Test
    fun `context artist keeps the hero artist in front and exempt from the run limit`() {
        val candidates = listOf(
            track("b1", "Beta"),
            track("a1", "Alpha"),
            track("a2", "Alpha"),
            track("a3", "Alpha")
        )
        val profile = ListeningSignalEngine.build(
            events = listOf(event("b1", "Beta", 200_000L, completed = true)),
            followedArtists = listOf("Beta"),
            nowMs = now
        )
        val ranked = ListeningSignalRanker.rank(
            candidates = candidates,
            profile = profile,
            limit = 4,
            contextArtist = "Alpha",
            artistRunLimit = 2
        )

        assertEquals(listOf("Alpha", "Alpha", "Alpha", "Beta"), ranked.map { it.artist })
    }

    @Test
    fun `reorder only mode keeps every candidate so repeated ranking cannot shrink a shelf`() {
        val events = List(3) { event("skipme", "Noisy", 8_000L) }
        val profile = ListeningSignalEngine.build(events, nowMs = now)
        val shelf = listOf(track("skipme", "Noisy"), track("keep", "Alpha"))

        var current = shelf
        repeat(5) {
            current = ListeningSignalRanker.rank(
                candidates = current,
                profile = profile,
                limit = current.size,
                dropSuppressed = false
            )
        }

        assertEquals(shelf.size, current.size)
        assertEquals(shelf.map { it.id }.toSet(), current.map { it.id }.toSet())
        assertEquals("keep", current.first().id)
    }

    @Test
    fun `context artist survives suppression of its own catalogue`() {
        val events = List(3) { event("a1", "Alpha", 8_000L) }
        val profile = ListeningSignalEngine.build(events, nowMs = now)
        val ranked = ListeningSignalRanker.rank(
            candidates = listOf(track("a1", "Alpha")),
            profile = profile,
            contextArtist = "Alpha"
        )
        assertEquals(1, ranked.size)
    }
}
