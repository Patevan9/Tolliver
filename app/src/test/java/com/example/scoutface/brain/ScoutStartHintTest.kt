package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutStartHint.Do
import org.junit.Assert.*
import org.junit.Test

class ScoutStartHintTest {
    private val settle = ScoutStartHint.SETTLE_TICKS
    private val show = ScoutStartHint.SHOW_TICKS

    @Test fun `it settles, shows for its whole time, then is done`() {
        val hint = ScoutStartHint()
        val seen = List(settle + show + 1) { hint.tick(true) }
        assertEquals(List(settle) { Do.WAIT } + List(show) { Do.SHOW } + Do.DONE, seen)
    }

    @Test fun `nothing shows while something covers his face`() {
        val hint = ScoutStartHint()
        repeat(600) { assertEquals(Do.WAIT, hint.tick(false)) }
    }

    @Test fun `a hint cut short is shown again from the start`() {
        val hint = ScoutStartHint()
        repeat(settle + show) { hint.tick(true) }
        assertEquals(Do.WAIT, hint.tick(false))
        repeat(settle) { assertEquals(Do.WAIT, hint.tick(true)) }
        repeat(show) { assertEquals(Do.SHOW, hint.tick(true)) }
        assertEquals(Do.DONE, hint.tick(true))
    }

    @Test fun `it uses the name he has now`() {
        assertTrue(ScoutStartHint.text("Samantha").startsWith("Say \"Samantha\" to start talking"))
        assertFalse(ScoutStartHint.text("Samantha").contains("Tolliver"))
    }
}
