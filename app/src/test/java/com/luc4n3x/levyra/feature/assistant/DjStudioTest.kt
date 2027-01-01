package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.ListenEvent
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.DjSegment
import com.luc4n3x.levyra.player.queue.PlaybackQueueSnapshot
import com.luc4n3x.levyra.ui.assistant.DjTool
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.settings.GuideTarget
import com.luc4n3x.levyra.ui.settings.featureGuide
import com.luc4n3x.levyra.ui.settings.guideRows
import java.time.Instant
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DjStudioTest {
    private fun song(i: Int, artist: String = "A$i") =
        Track("$i", "T$i", artist, "", 180_000, "content://media/$i", "", "", "", "local",
            emptySet(), 50, 0, 0, 0, 0, 0)

    private val pool = (1..30).map { DjCandidate(song(it), 50, null, false, false) }

    @Test fun pastSundayNightRespectsLocalCalendarAndMatchesOnlyPlayableTracks() {
        fun utc(s: String) = Instant.parse(s).toEpochMilli()
        val now = utc("2026-12-30T03:30:00Z")
        val zone = TimeZone.getTimeZone("America/Lima")
        val range = requireNotNull(djRecall("¿Qué escuché el domingo pasado por la noche?", now, zone))
        assertEquals(utc("2026-12-27T23:00:00Z"), range.from)
        assertEquals(utc("2026-12-28T05:00:00Z"), range.until)
        val event = ListenEvent("3", "T3", "A3", 12000, 180000, false, range.from)
        val events = range.matching(listOf(event.copy(startedAt = range.until), event,
            event.copy(startedAt = range.from - 1), event.copy(trackId = "x", title = "Gone", startedAt = range.from + 1)))
        assertEquals(2, events.size)
        assertEquals(listOf(song(3)), range.tracks(events, pool))
        assertNull(djRecall("haz una mezcla para entrenar", now, zone))
        val yesterday = requireNotNull(djRecall("¿Qué escuché ayer a las 9 pm?", now, zone))
        assertEquals(utc("2026-12-29T02:00:00Z"), yesterday.from)
    }

    @Test fun followUpPreservesFirstFiveAndChangesEnergy() {
        val text = "Ahora hazlo más tranquilo, pero conserva las primeras cinco"
        assertTrue(djFollowUp(text))
        assertEquals(5, keepFirst(text))
        assertEquals(3, keepFirst("keep the first 3"))
        assertEquals(0, keepFirst("últimas cinco"))
        val previous = pool.takeLast(8).map { it.track }
        val next = offlinePlan(text, DjPlan())
        assertTrue(next.curve.average() < DjPlan().curve.average())
        val locked = previous.take(keepFirst(text)).mapTo(hashSetOf()) { it.streamUrl }
        assertEquals(previous.take(5), arrangeMix(pool, next, previous, null, locked).take(5))
    }

    @Test fun dailyRulesRoundTripAndRegenerateByDay() {
        val recipe = DjRecipe("Día", DjPlan(minutes = 40, unique = true, downloads = true, genre = "rock"))
        assertEquals(listOf(recipe), decodeRecipes(JSONArray().put(recipe.encode())))
        assertEquals(dailyPool(pool, 10), dailyPool(pool, 10))
        assertNotEquals(dailyPool(pool, 10), dailyPool(pool, 11))
        assertEquals(pool.toSet(), dailyPool(pool, 11).toSet())
        assertTrue(DjPlan().withStyle(DjStyle.Discover).unique)
        assertTrue(DjPlan().withStyle(DjStyle.Nostalgia).forgotten)
        assertTrue(DjPlan().withStyle(DjStyle.Party).curve.average() > DjPlan().withStyle(DjStyle.Romance).curve.average())
        assertEquals(recipe.plan, recipe.plan.withStyle(DjStyle.Custom))
    }

    @Test fun preferenceVotesAreBoundedAndNoVotesPreserveRanking() {
        val votes = preferredArtists(emptyMap(), "A8", "A1")
        assertEquals(song(8), arrangeMix(pool, DjPlan(), emptyList(), null, emptySet(), votes = votes).first())
        assertEquals(song(1), arrangeMix(pool, DjPlan(), emptyList(), null, emptySet()).first())
        var many = votes
        repeat(200) { many = preferredArtists(many, "a$it", "b$it") }
        assertTrue(many.size <= 100)
        assertEquals(votes, preferredArtists(votes, "A1", "a1"))
    }

    @Test fun fittedModelIsReusedOnlyWhileInputsMatch() {
        val cache = DjTrainingCache()
        val favorites = listOf(song(1))
        val first = requireNotNull(cache.get(favorites, emptyList(), pool, 128))
        assertSame(first, cache.get(favorites, emptyList(), pool.toList(), 128))
        assertNotEquals(first, cache.get(listOf(song(2)), emptyList(), pool, 128))
        assertNull(cache.get(emptyList(), emptyList(), pool, 128))
    }

    @Test fun liveChangesPreservePinsAndStopAfterManualQueueMutation() {
        val songs = listOf(song(1), song(2, "A1"), song(3), song(4))
        val queue = PlaybackQueueSnapshot(tracks = songs, currentIndex = 0)
        val live = DjLiveMix(queue, 0, setOf(song(3).streamUrl))
        val adjusted = requireNotNull(live.decision(queue, songs.first(), false))
        assertEquals(listOf(song(4), song(3), song(2, "A1")), adjusted)
        assertNull(live.decision(queue.copy(generation = 2), songs.first(), false))
        assertNull(live.decision(queue.copy(shuffleEnabled = true), songs.first(), false))
        assertNull(live.decision(queue, song(4), false))
        assertFalse(djThermalLimit(1))
        assertTrue(djThermalLimit(2))
    }

    @Test fun audioDistanceAndJourneyUseMeasuredSoundAndRespectEndpoints() {
        fun clip(i: Int, energy: Int) = DjClip(song(i), DjSegment(energy, 100 + energy / 4, 35, 50, 0, null))
        val first = clip(1, 20)
        val last = clip(5, 90)
        val clips = listOf(first, last, clip(4, 75), clip(3, 55), clip(2, 32))
        assertEquals(first.sound, DjSegment.decode(first.sound.encode()))
        val bass = first.sound.copy(spectrum = List(8) { if (it == 0) 100 else 0 })
        val treble = bass.copy(spectrum = bass.spectrum.reversed())
        assertEquals(bass, DjSegment.decode(bass.encode()))
        assertTrue(bass.distance(bass) < bass.distance(treble))
        assertNull(DjSegment.decode("12,345,0,0,1,1,1"))
        assertEquals(song(2), soundMatches(first, clips).first())
        assertEquals((1..5).map { song(it) }, djJourney(first, last, clips, 15))
        assertTrue(djJourney(first, first, clips, 15).isEmpty())
        assertTrue(djJourney(first, last, clips, 3).isEmpty())
        assertEquals(5, djJourney(first, last, clips + clips, 20).size)
    }

    @Test fun pricesAreOptionalAndCachedRepliesDoNotInventCharges() {
        val raw = """{"data":[{"id":"open","pricing":{"prompt":"0","completion":"0","request":"0"}},
            {"id":"other"},{"id":"paid","pricing":{"prompt":"0.01","completion":"0.02"}}]}"""
        val models = AssistantAiProvider.OpenRouter.catalogModels(raw).associateBy { it.id }
        assertTrue(models.getValue("open").rate?.free == true)
        assertNull(models.getValue("other").rate)
        val response = JSONObject("""{"usage":{"prompt_tokens":2,"completion_tokens":3,"total_tokens":5}}""")
        val usage = DjUsage().plusResponse(response, models.getValue("paid").rate)
        assertEquals(5L, usage.tokens)
        assertEquals(0.08, requireNotNull(usage.usd), 0.00001)
        val unknown = DjUsage().plusResponse(JSONObject("""{"usageMetadata":{"totalTokenCount":27}}"""), null)
        assertEquals(27L, unknown.tokens)
        assertNull(unknown.usd)
        assertFalse(DjCloudOptions().autoLoad)
        assertFalse(DjCloudOptions().conversation)
        assertEquals(AssistantAiProvider.Offline, DjCloudOptions().backup)
    }

    @Test fun everyLanguageCanOpenEachToolFromTheGuide() {
        for (strings in LevyraStrings.all()) {
            val guide = guideRows(featureGuide(strings), "4.4")
            assertEquals(DjTool.entries, guide.filter { it.target == GuideTarget.DjWorkbench }.mapNotNull { it.tool })
            for (key in listOf("djDuel", "djJourney", "djLiveLearn", "djSoundMatch", "djAutoModels", "djSendBackup",
                "collectionParty", "audioPresetCustom", "mixDiscoveryLabel", "vaultBackupDaily", "chargingOnly",
                "removeFromFavorites", "playlistName", "recognitionNoMatch", "cacheClearTitle", "insightsSearchHistory")) {
                assertTrue(strings.code + key, strings.value(key).isNotBlank() && strings.value(key) != key)
            }
        }
    }
}
