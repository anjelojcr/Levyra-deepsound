package com.luc4n3x.levyra.feature.assistant

import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DjShelfTest {
    private val original = DjDiary(taste = "instrumental").append("Ayer", "Respuesta", DjPlan(minutes = 60))

    @Test
    fun previousDiaryCanBeReopenedRenamedAndContinuedWithoutLosingTheMix() {
        val previous = original.encode()
        val first = decodeDjShelf(previous, 100L)
        val next = decodeDjShelf(previous, 200L)
        assertEquals(first.active, next.active)
        assertEquals(original, next.diary())
        assertEquals(0, next.days)
        assertFalse(next.enabled)
        val chat = next.chats.single().copy(title = "Favorito", pinned = true)
        val edited = next.copy(chats = listOf(chat)).update(original.append("Hoy", "Otra respuesta"), 250L)
        val saved = decodeDjShelf(edited.encode(), 300L)
        assertEquals("Favorito", saved.chats.single().title)
        assertTrue(saved.chats.single().pinned)
        assertEquals(original.mix, saved.diary().mix)
        assertEquals(2, saved.diary().turns.size)
    }

    @Test
    fun newChatKeepsOnlyTasteAndRemovingItPreservesTheOtherChat() {
        val book = DjShelf().update(original, 10L)
        val blank = book.copy(active = "")
        assertEquals(DjDiary(taste = original.taste), blank.diary())
        val updated = blank.update(blank.diary().append("Otra", "B"), 20L)
        assertEquals(2, updated.chats.size)
        assertEquals(original, updated.copy(active = book.active).diary())
        assertEquals(blank, updated.remove(updated.active))
    }

    @Test
    fun inactivityUsesLastMessageEvenWhenPinnedAndNeverExpiresTaste() {
        val day = TimeUnit.DAYS.toMillis(1)
        val first = DjShelf().update(original, 1L)
        val pinned = first.copy(chats = listOf(first.chats.single().copy(pinned = true)))
        val recent = pinned.copy(active = "").update(original, day)
        assertEquals(recent, recent.prune(100 * day))
        val timed = recent.copy(days = 1)
        assertEquals(2, timed.prune(day).chats.size)
        val remaining = timed.prune(day + 1)
        assertEquals(recent.active, remaining.chats.single().id)
        assertEquals(DjDiary(taste = original.taste), remaining.prune(day * 2).diary())
    }

    @Test
    fun encryptedBudgetKeepsCurrentAndPinnedChatsAndDropsOldUnpinnedChats() {
        val diary = (1..12).fold(DjDiary()) { chat, index -> chat.append("Tema $index", "ñ".repeat(750)) }
        val first = DjShelf(limitKiB = 128).update(diary, 1L)
        var book = first.copy(chats = listOf(first.chats.single().copy(pinned = true)))
        repeat(10) { book = book.copy(active = "").update(diary, it + 2L) }
        val saved = decodeDjShelf(book.encode(), 20L)
        assertTrue(saved.storedBytes in 1..128 * 1024)
        assertTrue(saved.chats.size in 2 until book.chats.size)
        assertEquals(first.active, saved.chats.first().id)
        assertEquals(book.active, saved.active)
        assertEquals(diary, saved.diary())
        assertFalse(saved.chats.any { it.updated == 2L })
    }
}
