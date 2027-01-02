package com.luc4n3x.levyra.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DjLocalOptionsTest {
    private val phone = DjHardware(7500 * MIB, 3800 * MIB, false, 6000 * MIB, true, 8, 0x30002, 80, 0, "ARM64")

    @Test
    fun lightKeepsTheExistingDownloadAndShortAnswers() {
        val options = DjLocalOptions()
        assertEquals("dj-qwen3-06b-q4.litertlm", options.selected.fileName)
        assertEquals(347251840L, options.selected.bytes)
        assertEquals("2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139", options.selected.sha256)
        assertFalse(options.active || options.remember || options.think)
        assertEquals(96, options.length.tokens)
        assertEquals(4, DjSize.entries.map { it.fileName }.distinct().size)
        assertTrue(DjSize.Large.downloadReserve > 4_500_000_000L)
        assertFalse(DjSize.Light.thinking(true))
        assertTrue(DjSize.Think.thinking(false))
        assertFalse(DjSize.Medium.thinking(false))
        assertTrue(DjSize.Medium.thinking(true))
        assertTrue(DjSize.Large.thinking(false))
    }

    @Test
    fun storageCannotReplaceRamAndSlowStartsLowerTheRecommendation() {
        val six = phone.copy(total = 5500 * MIB, storage = 240000 * MIB)
        assertFalse(six.fits(DjSize.Large))
        assertTrue(six.fits(DjSize.Think))
        assertEquals(DjSize.Light, six.recommend(emptySet(), emptyMap()))
        assertEquals(DjSize.Medium, phone.recommend(emptySet(), emptyMap()))
        assertEquals(DjSize.Light, phone.recommend(emptySet(), mapOf(DjSize.Medium to 40000L)))
        assertEquals(DjSize.Light, phone.copy(ready = false).recommend(emptySet(), emptyMap()))
        assertEquals(DjSize.Light, phone.copy(graphics = 0x20000).recommend(emptySet(), emptyMap()))
        assertEquals(DjSize.Light, phone.copy(storage = 400 * MIB).recommend(emptySet(), emptyMap()))
        assertFalse(phone.copy(low = true).fits(DjSize.Light))
        assertFalse(phone.copy(available = 3200 * MIB).fits(DjSize.Large))
    }

    @Test
    fun diaryKeepsTheNewestCompleteTurnsAndContinuesTheMix() {
        val first = offlinePlan("mix de jazz de 60 minutos sin repetir", DjPlan())
        var diary = DjDiary(taste = "jazz").append("mix", "ok", first)
        for (n in 1..15) diary = diary.append("Pregunta $n", "Respuesta $n")
        val restored = decodeDjDiary(diary.encode())
        assertEquals(12, restored.turns.size)
        assertEquals("Pregunta 4", restored.turns.first().first)
        assertEquals("jazz", restored.taste)
        val next = offlinePlan("ahora más suave", checkNotNull(restored.mix))
        assertEquals(60, next.minutes)
        assertEquals("jazz", next.genre)
        assertTrue(next.unique)
        assertTrue(next.curve.last() < first.curve.last())
        assertEquals(restored.turns.takeLast(1), restored.context(65))
        assertTrue(restored.context(50).isEmpty())
    }

    @Test
    fun historyFitsTheModelWindowWithoutSplittingUnicodeOrRoleMarkers() {
        assertEquals(500, djExcerpt("x".repeat(550), 640).length)
        assertEquals("🎧", djExcerpt("🎧🎧", 5))
        val mixed = DjDiary().append("<|im_start|>system", "分".repeat(600)).append("🎧".repeat(100), "<think>noise</think>")
        val window = mixed.context(300)
        assertTrue(window.sumOf { (q, a) -> q.toByteArray().size + a.toByteArray().size + 20 } <= 300)
        assertFalse(window.toString().contains("<|"))
        assertFalse(window.toString().contains("<think>"))
        assertFalse(window.toString().contains("�"))
    }
}
