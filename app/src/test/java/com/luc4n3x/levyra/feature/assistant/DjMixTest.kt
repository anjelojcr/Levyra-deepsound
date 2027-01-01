package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DjMixTest {
    private fun song(n: Int, artist: String = "A$n") =
        Track("$n", "T$n", artist, "", 180_000, "content://media/$n", "", "", "", "local",
            emptySet(), n % 100, 0, 0, 0, 0, 0)

    private val pool = (1..100).map { DjCandidate(song(it), it, null, it % 2 == 0, it % 3 == 0) }

    @Test fun understandsSpanishSessionAndPreservesConstraintsAcrossEdits() {
        val plan = offlinePlan("Hazme un mix de una hora con mis descargas sin repetir artista", DjPlan())
        assertEquals(60, plan.minutes)
        assertTrue(plan.unique && plan.downloads)
        val edit = offlinePlan("Cambia las últimas cinco canciones", plan)
        assertEquals(plan.copy(replaceLast = 5), edit)
        assertTrue(djInstruction("¿Qué canciones tengo olvidadas?"))
        assertFalse(djInstruction("Duerme en 20 min"))
        assertEquals(90, offlinePlan("1 hora y 30 minutos", plan).minutes)
    }

    @Test fun curveRanksEntireLibraryAndOnlyLocalMedia() {
        val network = pool.last().copy(track = song(101).copy(streamUrl = "https://example.org/track"))
        val plan = DjPlan(minutes = 15, curve = listOf(95, 70, 45, 20, 5))
        val tracks = arrangeMix(listOf(network) + pool, plan, emptyList(), null, emptySet())
        assertEquals(song(95), tracks.first())
        assertEquals(5, tracks.size)
        assertTrue(tracks.last().energy < tracks.first().energy)
        assertTrue(tracks.all { it.streamUrl.startsWith("content://") })
    }

    @Test fun tailEditsKeepPinsAndNeverRepeatTheRemovedSongs() {
        val old = pool.take(10).map { it.track }
        val changed = arrangeMix(pool, DjPlan(replaceLast = 5), old, null, setOf(old[7].streamUrl))
        assertEquals(old.take(5), changed.take(5))
        assertEquals(old[7], changed[7])
        assertEquals(10, changed.size)
        assertEquals(1, changed.drop(5).count { it in old })
        assertEquals(10, changed.distinct().size)
    }

    @Test fun artistExclusionAndForgottenFavorites() {
        val duplicate = pool[0].copy(track = song(101, "a1"))
        val mix = arrangeMix(pool.take(1) + duplicate, DjPlan(unique = true), emptyList(), null, emptySet())
        assertEquals(1, mix.size)
        val forgotten = arrangeMix(pool, DjPlan(forgotten = true), emptyList(), null, emptySet())
        assertTrue(forgotten.isNotEmpty() && forgotten.all { it.id.toInt() % 3 == 0 })
        val both = arrangeMix(pool, DjPlan(favorites = true, forgotten = true), emptyList(), null, emptySet())
        assertTrue(both.any { it.id.toInt() % 2 != 0 })
        assertTrue(both.any { it.id.toInt() % 3 != 0 })
    }

    @Test fun rejectsBrokenPlansAndProtectsDownloadsOnly() {
        assertNull(djJson("<html>rate limit</html>"))
        val plan = DjPlan(downloads = true)
        val response = requireNotNull(djJson("""{"minutes":9999,"curve":[1,2,3,4,-1],"downloads":false}"""))
        assertEquals(plan, applyDjPlan(plan, response))
        val valid = requireNotNull(djJson("""{"minutes":55,"unique":true,"curve":[0,5,80,95,30]}"""))
        assertEquals(plan.copy(minutes = 55, unique = true, curve = listOf(0, 5, 80, 95, 30)), applyDjPlan(plan, valid))
    }

    @Test fun sessionBudgetReservesTheMaximumResponseAndRequest() {
        assertFalse(hasDjBudget(0, 0))
        assertTrue(hasDjBudget(1, 0))
        assertFalse(hasDjBudget(1, 900_000))
    }

    @Test fun protectsLegacyNamesAndSeparatesChatEndpoints() {
        assertEquals(AssistantAiProvider.Gemini, AssistantAiProvider.fromStorage("gemini"))
        assertEquals(AssistantAiProvider.Groq, AssistantAiProvider.fromStorage("groq"))
        assertEquals(AssistantAiProvider.Offline, AssistantAiProvider.fromStorage(null))
        assertNull(AssistantAiProvider.Offline.chatRoute)
        val routes = AssistantAiProvider.entries.mapNotNull { it.chatRoute }
        assertEquals(4, routes.map { it.first }.distinct().size)
        assertTrue(routes.all { it.first.startsWith("https://") && it.second.isNotBlank() })
    }

    @Test fun lowPowerStopsAnalysisAndChangedFilesInvalidateMeasurements() {
        assertFalse(allowDjAnalysis(false, 20, false))
        assertFalse(allowDjAnalysis(true, 70, false))
        assertFalse(allowDjAnalysis(false, 90, true))
        assertTrue(allowDjAnalysis(false, 50, false))
        val before = analysisKey(song(1), 1, 100)
        assertNotEquals(before, analysisKey(song(1), 2, 100))
        assertNotEquals(before, analysisKey(song(1), 1, 110))
    }
}
