package com.luc4n3x.levyra.feature.assistant

import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.BoomProfile
import com.luc4n3x.levyra.player.guidedBands
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.settings.GuideTarget
import com.luc4n3x.levyra.ui.settings.featureGuide
import com.luc4n3x.levyra.ui.settings.guideRows
import com.luc4n3x.levyra.ui.settings.searchFeatures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DjEvolutionTest {
    private fun song(i: Int, artist: String = "A$i") =
        Track("$i", "T$i", artist, "", 180_000, "content://media/$i", "", "", "", "local",
            emptySet(), 50, 0, 0, 0, 0, 0)

    private val pool = (1..10).map { DjCandidate(song(it), 50, null, false, false) }
    private val plan = DjPlan(minutes = 9, curve = List(5) { 50 })

    @Test fun defaultsPreserveEarlierRankingAndHandleMissingHistory() {
        assertEquals(DjOptions(false, false, false), DjOptions())
        assertNull(DjTaste.fit(emptyList(), emptyList(), pool, 128))
        assertNull(DjTaste.fit(listOf(song(1)), emptyList(), emptyList(), 128))
        val mix = arrangeMix(pool, plan, emptyList(), null, emptySet())
        assertEquals(listOf(song(1), song(2), song(3)), mix)
        assertEquals(128, djTrainingLimit(true, 512))
        assertEquals(512, djTrainingLimit(false, 256))
        assertEquals(2048, djTrainingLimit(false, 512))
    }

    @Test fun trainingChangesRankingButKeepsLocksAndCurrentSongExclusion() {
        val model = DjTaste.fit(listOf(song(15, "A8")), listOf(song(18, "A8")), pool, 128)
        val mix = arrangeMix(pool, plan, emptyList(), null, emptySet(), model)
        assertEquals(song(8), mix.first())
        val fixed = song(4)
        val edit = arrangeMix(pool, plan, listOf(fixed), song(8), setOf(fixed.streamUrl), model)
        assertEquals(fixed, edit.first())
        assertFalse(song(8) in edit)
        assertEquals(3, edit.size)
    }

    @Test fun energyChangesAreBoundedAndManualCurvesWin() {
        assertEquals(-12, ambientShift(5f, 0))
        assertEquals(12, ambientShift(5f, 3))
        assertEquals(6, ambientShift(4000f, 0))
        assertEquals(0, ambientShift(null, 1))
        assertEquals(plan, plan.adaptToRoom(12))
        val edit = DjPlan(replaceLast = 1)
        assertEquals(edit, edit.adaptToRoom(-12))
        assertEquals(listOf(47, 67, 97, 77, 47), DjPlan().adaptToRoom(12).curve)
    }

    @Test fun onlyMixTracksAreAnnouncedAndResumeDoesNotRepeat() {
        val intros = DjIntroductions(listOf(song(1), song(2)))
        assertNull(intros.next(song(3)))
        assertEquals("AI DJ. T1. A1", intros.next(song(1)))
        assertNull(intros.next(song(1)))
        assertEquals("T2. A2", intros.next(song(2)))
        assertEquals("T1. A1", intros.next(song(1)))
    }

    @Test fun guidedSoundPreservesOriginalProfileAndLimitsChangesToChosenBands() {
        val initial = BoomProfile(percent = 143, automatic = true, bass = 2, balance = -3, bands = List(20) { 5 })
        assertEquals(initial, initial.guidedBands(List(5) { 0 }))
        val tuned = initial.guidedBands(listOf(-2, 0, 2, 0, 0))
        assertEquals(listOf(3, 5, 6, 5, 5), tuned.bands.chunked(4).map { it.distinct().single() })
        assertEquals(initial, tuned.copy(bands = initial.bands))
        assertEquals(List(20) { 5 }, initial.bands)
    }

    @Test fun modelListsUseProviderSpecificAuthenticationAndNeverUseKeysInUrls() {
        assertNull(AssistantAiProvider.Offline.modelRequest("example"))
        for (provider in AssistantAiProvider.entries.drop(1)) {
            val request = requireNotNull(provider.modelRequest("example"))
            assertTrue(request.isHttps)
            assertTrue(request.url.encodedPath.endsWith("/models"))
            assertFalse(request.url.toString().contains("example"))
            assertTrue(provider.acceptsModel(provider.defaultModel))
            if (provider == AssistantAiProvider.Gemini) {
                assertEquals("example", request.header("x-goog-api-key"))
                assertNull(request.header("Authorization"))
            } else {
                assertEquals("Bearer example", request.header("Authorization"))
                assertNull(request.header("x-goog-api-key"))
            }
        }
    }

    @Test fun catalogsRejectBadPathsDuplicatesAndNonTextModels() {
        val gemini = AssistantAiProvider.Gemini
        assertFalse(gemini.acceptsModel("../models/other"))
        assertFalse(gemini.acceptsModel("a?query"))
        assertFalse(gemini.acceptsModel("a:b"))
        assertTrue(geminiGenerationUrl("g-2.0").endsWith("/models/g-2.0:generateContent"))
        val models = """{"models":[{"name":"models/text","supportedGenerationMethods":["generateContent"]},
            {"name":"models/picture","supportedGenerationMethods":["embedContent"]}]}"""
        assertEquals(listOf("text"), gemini.parseModels(models))
        val chat = """{"data":[{"id":"a/b:free"},{"id":"a/b:free"},{"id":"x","active":false},
            {"id":"a/b","architecture":{"output_modalities":["image"]}},{"id":"../foo"},{"id":"text"}]}"""
        assertEquals(listOf("a/b:free", "text"), AssistantAiProvider.OpenRouter.parseModels(chat))
    }

    @Test fun settingsSearchFindsAllDjToolsAcrossLanguages() {
        for (strings in LevyraStrings.all()) {
            val guide = featureGuide(strings)
            val rows = guideRows(guide, "")
            assertEquals(1, rows.count { it.target == GuideTarget.Dj })
            assertEquals(1, rows.count { it.target == GuideTarget.DjSettings })
            assertEquals(2, guideRows(guide, "4.3").size)
            assertEquals(1, guideRows(guide, "Gemini").size)
            for (key in listOf("djLearn", "djAnnounce", "djSurroundings", "djModel", "djCompare")) {
                val label = strings.value(key)
                assertTrue(strings.code + key, label.isNotBlank() && label != key)
                val expected = if (key == "djCompare") GuideTarget.Boom else GuideTarget.DjSettings
                assertTrue(strings.code + key, searchFeatures(guide, label).any { it.target == expected })
            }
        }
    }
}
