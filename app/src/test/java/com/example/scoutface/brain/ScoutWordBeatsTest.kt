package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutWordBeatsTest {
    private fun beatsFor(chars: Int, ms: Int = 20_000): Int {
        val b = ScoutWordBeats(); b.onWord(chars)
        return 1 + (0 until ms step 16).count { b.update(16f) }
    }

    @Test fun `a short word moves the mouth once`() { assertEquals(1, beatsFor(3)) }

    @Test fun `a long word keeps the mouth moving`() { assertEquals(3, beatsFor(11)) }

    @Test fun `a whole phrase reported at once keeps the mouth moving through it`() {
        assertEquals(15, beatsFor(60))
        val b = ScoutWordBeats(); b.onWord(60)
        repeat(190) { b.update(16f); assertFalse(b.engineWentQuiet) }
    }

    @Test fun `an ordinary pause is still a pause`() {
        val b = ScoutWordBeats(); b.onWord(4)
        repeat(56) { assertFalse(b.update(16f)) } // about 900 ms
        assertFalse(b.engineWentQuiet)
    }

    @Test fun `a longer silence from the engine is noticed, and the next word ends it`() {
        val b = ScoutWordBeats(); b.onWord(4)
        repeat(80) { b.update(16f) }
        assertTrue(b.engineWentQuiet)
        b.onWord(4)
        assertFalse(b.engineWentQuiet)
    }

    @Test fun `odd lengths from an engine are safe`() {
        assertEquals(1, beatsFor(0)); assertEquals(1, beatsFor(-5)); assertEquals(60, beatsFor(100_000))
    }
}
