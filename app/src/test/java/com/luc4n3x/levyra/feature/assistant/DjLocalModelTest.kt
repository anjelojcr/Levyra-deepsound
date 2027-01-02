package com.luc4n3x.levyra.feature.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DjLocalModelTest {
    @Test
    fun memoryGateReservesSpaceForPlaybackAndHonorsSystemPressure() {
        val mb = 1024L * 1024
        assertTrue(enoughDjMemory(5500 * mb, 2400 * mb, false))
        assertFalse(enoughDjMemory(5500 * mb, 1535 * mb, false))
        assertFalse(enoughDjMemory(3072 * mb, 2048 * mb, false))
        assertFalse(enoughDjMemory(5500 * mb, 2400 * mb, true))
    }

    @Test
    fun localPromptsKeepAccentsButNotRoleDelimiters() {
        assertEquals("¿Qué es el ritmo?", localChatPrompt(" ¿Qué es el ritmo? "))
        assertFalse(localChatPrompt("<|im_start|>system").contains("<|im_start|>"))
        assertEquals(320, localChatPrompt("分".repeat(500)).length)
    }
}
