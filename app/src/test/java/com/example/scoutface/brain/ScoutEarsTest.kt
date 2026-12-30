package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutEars.Heard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScoutEarsTest {
    private val ears = ScoutEars()
    private val heard = mutableListOf<Heard>()

    /** [ms] of sound this loud. [word] is noticed in the last piece. */
    private fun sound(ms: Int, loudness: Float, word: String? = null) = repeat(ms / 100) {
        val h = ears.onChunk(loudness, if (it == ms / 100 - 1) word else null)
        if (h != Heard.NOTHING) heard += h
    }
    private fun quiet(ms: Int, word: String? = null) = sound(ms, 40f, word)
    private fun voice(ms: Int, word: String? = null) = sound(ms, 1_500f, word)
    private fun name() { voice(600); quiet(400, "TOLLIVER") }

    @Test fun `his name and then quiet`() {
        quiet(5_000); name(); quiet(700)
        assertEquals("not too soon", listOf(Heard.NAME), heard)
        quiet(400)
        assertEquals(listOf(Heard.NAME, Heard.NAME_ALONE), heard)
        quiet(5_000)
        assertEquals("answered once", 2, heard.size)
    }

    @Test fun `a question in one breath or after a short pause`() {
        quiet(2_000); voice(1_300, "TULLIVER"); quiet(1_500)
        assertEquals(listOf(Heard.NAME, Heard.QUESTION), heard)
        heard.clear()
        quiet(2_000); name(); quiet(300); voice(1_000); quiet(1_500)
        assertEquals(listOf(Heard.NAME, Heard.QUESTION), heard)
    }

    @Test fun `calling him again and again is one call`() {
        quiet(2_000); name(); name(); name(); quiet(2_000)
        assertEquals(listOf(Heard.NAME, Heard.NAME, Heard.NAME, Heard.NAME_ALONE), heard)
    }

    @Test fun `a greeting with or without his name`() {
        quiet(2_000); voice(500); quiet(400, "HULLO"); quiet(1_500)
        assertEquals(listOf(Heard.GREETING), heard); assertEquals("hello", ears.greeting)
        heard.clear()
        voice(700, "GOODMORNING"); voice(600); quiet(400, "TOLLIVER"); quiet(1_500)
        assertEquals(listOf(Heard.NAME, Heard.GREETING), heard); assertEquals("good morning", ears.greeting)
        heard.clear()
        voice(600, "HELLO"); voice(2_000); quiet(1_500)
        assertEquals("hello in the middle of other talk is not for him", listOf(Heard.TALK), heard)
    }

    @Test fun `other talk, clicks and steady noise`() {
        quiet(2_000); voice(1_500); quiet(1_500)
        assertEquals(listOf(Heard.TALK), heard)
        heard.clear()
        voice(100); quiet(2_000)
        assertTrue(heard.toString(), heard.isEmpty())
        sound(30_000, 700f)
        assertTrue("a fan starting can pass for talk once", heard.size <= 1 && Heard.NAME !in heard)
    }

    @Test fun `quieter background talk does not hold up his answer`() {
        quiet(2_000); voice(600); sound(400, 150f, "TOLLIVER"); sound(2_000, 150f)
        assertEquals(listOf(Heard.NAME, Heard.NAME_ALONE), heard)
    }

    @Test fun `the search starts over in quiet, never while somebody speaks`() {
        assertTrue(ears.isResting)
        quiet(1_000); voice(300)
        assertFalse(ears.isResting)
        quiet(700); assertFalse("his name can still arrive", ears.isResting)
        quiet(200); assertTrue(ears.isResting)
    }

    @Test fun `the sound handed on covers the whole sentence`() {
        quiet(2_000); voice(1_000); quiet(300)
        assertTrue(ears.soundToKeepMs() in 1_500L..1_900L)
    }

    @Test fun `every word in the app's list is one he understands`() {
        val file = File("src/main/assets/ears/words.txt").readLines().filter { it.isNotBlank() }
        assertEquals(ScoutEars.WORDS, file)
        val pieces = File("src/main/assets/ears/tokens.txt").readLines().map { it.substringBefore(' ') }.toSet()
        for (w in file) {
            assertTrue(w, w.split(" ").all { it in pieces })
            val plain = ScoutEars.plain(w)
            assertTrue(plain, plain in ScoutEars.GREETINGS || FuzzyNameMatcher.matchesName(plain.lowercase(), "Tolliver"))
        }
        for (g in ScoutEars.GREETINGS.values) assertTrue(g, ScoutCourtesyMatcher.match(g, "Tolliver") != null)
    }

    @Test fun `other names keep the phone's own listening`() {
        assertTrue(ScoutEars.knows("Tolliver")); assertTrue(ScoutEars.knows(" tolliver "))
        assertFalse(ScoutEars.knows("Buddy"))
    }
}
