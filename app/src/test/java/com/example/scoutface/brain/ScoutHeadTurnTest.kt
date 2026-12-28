package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutHeadTurnTest {
    private val eye = 332f

    @Test fun `facing ahead leaves the face exactly as drawn`() {
        assertEquals(0f, ScoutHeadTurn.amount(0f, 80f), 0f)
        assertEquals(-eye, ScoutHeadTurn.offsetAfter(-eye, 0f), 0f)
        assertEquals(1f, ScoutHeadTurn.widthAfter(eye, 0f), 0f)
    }

    @Test fun `looking left moves every feature left and narrows the far eye`() {
        val t = ScoutHeadTurn.amount(-80f, 80f)
        assertEquals(-1f, t, 0.001f)
        assertTrue(ScoutHeadTurn.offsetAfter(-eye, t) < -eye - 180f)
        assertTrue(ScoutHeadTurn.offsetAfter(eye, t) < eye - 180f)
        assertTrue(ScoutHeadTurn.offsetAfter(0f, t, ScoutHeadTurn.MOUTH_FORWARD) < ScoutHeadTurn.offsetAfter(0f, t))
        assertTrue(ScoutHeadTurn.widthAfter(-eye, t) < 0.85f)
        assertTrue(ScoutHeadTurn.widthAfter(eye, t) > 1.08f)
        assertTrue(ScoutHeadTurn.sizeAfter(-eye, t) < ScoutHeadTurn.sizeAfter(eye, t))
    }

    @Test fun `left and right turns mirror each other`() {
        assertEquals(-ScoutHeadTurn.offsetAfter(-eye, -0.6f), ScoutHeadTurn.offsetAfter(eye, 0.6f), 0.01f)
        assertEquals(ScoutHeadTurn.widthAfter(-eye, -0.6f), ScoutHeadTurn.widthAfter(eye, 0.6f), 0.0001f)
    }

    @Test fun `the turn grows smoothly and never passes its limit`() {
        val steps = (0..200 step 5).map { ScoutHeadTurn.amount(it.toFloat(), 80f) }
        assertTrue(steps.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(1f, steps.last(), 0.001f)
    }

    @Test fun `eyes stay on the screen and apart at full turn`() {
        val far = 960f + ScoutHeadTurn.offsetAfter(-eye, -1f) - (237f + 24f) * ScoutHeadTurn.widthAfter(-eye, -1f)
        assertTrue(far > 100f)
        val gap = ScoutHeadTurn.offsetAfter(eye, -1f) - 237f * ScoutHeadTurn.widthAfter(eye, -1f) -
                (ScoutHeadTurn.offsetAfter(-eye, -1f) + 237f * ScoutHeadTurn.widthAfter(-eye, -1f))
        assertTrue(gap > 100f)
    }

    @Test fun `looking up and down moves the face that way`() {
        assertEquals(0f, ScoutHeadTurn.tiltShift(0f), 0f)
        assertEquals(0f, ScoutHeadTurn.tiltLid(0f), 0f)
        assertTrue(ScoutHeadTurn.tiltShift(-1f) < -100f)
        assertTrue(ScoutHeadTurn.tiltShift(1f) > 100f)
    }

    @Test fun `eyes open wider looking up and lids lower looking down`() {
        assertTrue(ScoutHeadTurn.tiltLid(-1f) < 0f)
        assertTrue(ScoutHeadTurn.tiltLid(1f) > 0.1f)
    }

    @Test fun `mouth stays on a wide low screen when looking down`() {
        val mouth = 1080f * 0.46f + 282f + ScoutHeadTurn.tiltShift(1f, ScoutHeadTurn.MOUTH_TILT_FORWARD)
        assertTrue(mouth < 980f)
    }
}
