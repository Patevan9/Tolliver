package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutNameCallTest {
    private val name = "Tolliver"

    @Test fun `only his name`() {
        for (s in listOf("tolliver", "toliver", "taliver", "oliver", "to liver")) assertTrue(s, ScoutNameCall.isOnlyName(listOf(s), name))
        assertTrue(ScoutNameCall.isOnlyName(listOf("all over", "tolliver"), name))
    }

    @Test fun `a question or another word is not only his name`() {
        for (s in listOf("tolliver what do you see", "what do you see", "over", "hello", "i live here", "")) assertFalse(s, ScoutNameCall.isOnlyName(listOf(s), name))
        assertFalse(ScoutNameCall.isOnlyName(emptyList(), name))
        assertFalse(ScoutNameCall.isOnlyName(listOf("what do you see", "tolliver"), name))
    }

    @Test fun `his name split in two or only in another guess still counts`() {
        assertTrue(ScoutNameCall.hearsName(listOf("to liver what do you see"), name))
        assertTrue(ScoutNameCall.hearsName(listOf("all of her what do you see", "tolliver what do you see"), name))
    }

    @Test fun `calling him again and again is still only his name`() {
        for (s in listOf("tolliver tolliver", "tolliver tolliver tolliver", "tolliver oliver toliver", "to liver to liver")) assertTrue(s, ScoutNameCall.isOnlyName(listOf(s), name))
        for (s in listOf("tolliver tolliver what time is it", "tolliver hello", "tolliver yes")) assertFalse(s, ScoutNameCall.isOnlyName(listOf(s), name))
    }

    @Test fun `he answers about a second and a half after the voice stops`() {
        assertEquals(1_300L, ScoutNameCall.answerDelayMs(50_000L, 50_000L))
        assertEquals(500L, ScoutNameCall.answerDelayMs(50_000L, 49_200L))
        assertEquals("the phone already waited", 0L, ScoutNameCall.answerDelayMs(50_000L, 45_000L))
        assertEquals("loudness never reported", 1_300L, ScoutNameCall.answerDelayMs(50_000L, 0L))
    }

    @Test fun `he stays quiet once a question begins`() {
        assertEquals(ScoutNameCall.Next.LISTEN, ScoutNameCall.next(true, 0L, 1_300L))
        assertEquals(ScoutNameCall.Next.LISTEN, ScoutNameCall.next(true, 5_000L, 9_000L))
        assertEquals("loudness never reported", ScoutNameCall.Next.LISTEN, ScoutNameCall.next(true, 50_000L, 1_300L))
        assertEquals("microphone open, but no voice since the call", ScoutNameCall.Next.ANSWER, ScoutNameCall.next(true, 1_500L, 1_300L))
        assertEquals("a voice just started", ScoutNameCall.Next.LOOK_AGAIN, ScoutNameCall.next(false, 100L, 1_300L))
        assertEquals("steady noise does not silence him", ScoutNameCall.Next.ANSWER, ScoutNameCall.next(false, 100L, 4_000L))
        assertEquals(ScoutNameCall.Next.ANSWER, ScoutNameCall.next(false, 1_500L, 1_300L))
    }

    @Test fun `his own answer is not taken for an answer to it`() {
        for (a in ScoutNameCall.ANSWERS.map { TextNormalizer.normalizeUtterance(it) }) {
            assertTrue(a, ScoutNameCall.isOwnAnswer(a, a))
            for (s in listOf("yes what time is it", "what time is it", "tolliver", "no", "")) assertFalse(s, ScoutNameCall.isOwnAnswer(s, a))
        }
        assertTrue(ScoutNameCall.isOwnAnswer("listening", TextNormalizer.normalizeUtterance("I'm listening.")))
        assertFalse("a real yes later", ScoutNameCall.isOwnAnswer("yes", ""))
    }

    @Test fun `ordinary talk does not wake him`() {
        for (s in listOf("i want to live here", "it is all over now", "told her to leave", "what do you see", "the delivery is late", "to love her")) assertFalse(s, ScoutNameCall.hearsName(listOf(s), name))
    }

    @Test fun `short names are not loosened`() {
        assertFalse(ScoutNameCall.hearsName(listOf("what is that", "mat is here"), "Max"))
        assertFalse(ScoutNameCall.hearsName(listOf("she said", "go out now"), "Scout"))
        assertTrue(ScoutNameCall.hearsName(listOf("max what time is it"), "Max"))
    }
}
