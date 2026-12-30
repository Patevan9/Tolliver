package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutThinkingHandTest {
    private val hand = ScoutThinkingHand()

    private fun run(ms: Int, thinking: Boolean, speaking: Boolean = false, left: Boolean = false, step: Float = 16f) {
        var t = 0f
        while (t < ms) { hand.update(step, thinking, speaking, left); t += step }
    }

    @Test fun `a quick answer never shows the hand`() {
        run(3900, thinking = true); run(3000, thinking = false)
        assertFalse(hand.isVisible)
    }

    @Test fun `many ordinary answers in a row never add up`() {
        repeat(5) { run(3500, thinking = true); run(500, thinking = false); assertFalse(hand.isVisible) }
    }

    @Test fun `a long wait brings it up and it stays without needing fast drawing`() {
        run(4900, thinking = true)
        assertEquals(1f, hand.up, 0f); assertFalse(hand.isMoving)
        run(60_000, thinking = true); assertEquals(1f, hand.up, 0f)
    }

    @Test fun `it is gone before he speaks`() {
        run(8000, thinking = true); run(500, thinking = false)
        assertFalse(hand.isVisible)
    }

    @Test fun `it is up before his own thinking words, clears them and comes back`() {
        run(4900, thinking = true); assertEquals(1f, hand.up, 0f)
        run(1800, thinking = true, speaking = true); assertFalse(hand.isVisible)
        run(900, thinking = true); assertEquals(1f, hand.up, 0f)
    }

    @Test fun `it clears his mouth if he talks while it is up`() {
        run(8000, thinking = true); run(500, thinking = true, speaking = true)
        assertFalse(hand.isVisible)
    }

    @Test fun `speaking an answer starts the next question from zero`() {
        run(8000, thinking = true); run(3000, thinking = false, speaking = true)
        run(3900, thinking = true); assertFalse(hand.isVisible)
    }

    @Test fun `a blink-long gap is the same thought`() {
        run(3500, thinking = true); run(100, thinking = false); run(700, thinking = true)
        assertTrue(hand.isVisible)
    }

    @Test fun `it never swaps sides while in view`() {
        run(7500, thinking = true, left = true); assertTrue(hand.mirrored)
        run(1000, thinking = true, left = false); assertTrue(hand.mirrored)
    }

    @Test fun `it moves smoothly even on a slow phone`() {
        run(5900, thinking = true, step = 40f)
        var last = hand.up; var biggest = 0f
        repeat(30) { hand.update(40f, true, false, false); biggest = maxOf(biggest, hand.up - last); last = hand.up }
        assertTrue("step $biggest", biggest < 0.1f)
    }
}
