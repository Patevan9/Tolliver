package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutNameCall.Next
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutEarlyNameTest {
    private val early = ScoutEarlyName()
    private fun guess(s: String, atMs: Long = 100L, name: String = "Tolliver") = early.onGuess(listOf(s), name, atMs)

    @Test fun `his name counts when the phone drops it later`() {
        assertTrue(guess("tolliver"))
        assertFalse(guess("what time is it", 900L))
        assertTrue(early.heardClearly)
        assertEquals("a question has begun", 0L, early.onlyNameSinceMs)
        assertTrue(early.wasCalled())
    }

    @Test fun `only his name is reported once per call`() {
        assertTrue(guess("tolliver", 100L))
        assertFalse(guess("tolliver", 300L))
        assertEquals(100L, early.onlyNameSinceMs)
        assertFalse("an empty guess changes nothing", guess("", 400L))
        assertTrue(early.wasCalled())
    }

    @Test fun `a new turn forgets`() {
        guess("tolliver")
        early.startTurn()
        assertFalse(early.wasCalled())
    }

    @Test fun `other talk is not his name`() {
        for (s in listOf("what time is it", "tell of her", "deliver the mail", "all over the place", "oliver is home")) guess(s)
        assertFalse(early.wasCalled())
        guess("oliver"); guess("oliver is home")
        assertFalse("a loose match that turned into something else", early.wasCalled())
    }

    @Test fun `works for a new name and a split name`() {
        assertTrue(guess("buddy", name = "Buddy"))
        early.startTurn()
        assertTrue(guess("to liver"))
        assertTrue(early.heardClearly)
    }

    @Test fun `he answers early only after real quiet`() {
        assertEquals(Next.ANSWER, ScoutNameCall.nextWhileOpen(1_300L, 1_300L))
        assertEquals(Next.LOOK_AGAIN, ScoutNameCall.nextWhileOpen(900L, 1_300L))
        assertEquals("still talking: the finished words decide", Next.LISTEN, ScoutNameCall.nextWhileOpen(100L, 4_000L))
        assertEquals("loudness never reported", Next.LISTEN, ScoutNameCall.nextWhileOpen(1_000_000L, 1_300L))
    }
}
