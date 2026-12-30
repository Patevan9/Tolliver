package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutIntroductionTest {
    private val her = floatArrayOf(1f, 0f, 0f)
    private val herAgain = floatArrayOf(0.8f, 0.6f, 0f)
    private val somebodyElse = floatArrayOf(0f, 0f, 1f)
    private val intro = ScoutIntroduction().apply { expect("Ann", 1_000) }

    @Test fun `two clear looks at the same new face save it once`() {
        assertNull(intro.onStranger(her, 0.1f, true, 2_000))
        assertEquals("Ann", intro.onStranger(herAgain, 0.1f, true, 4_000))
        assertNull(intro.onStranger(her, 0.1f, true, 6_000))
    }

    @Test fun `a poor look at somebody he knows is never saved as the new person`() {
        repeat(20) { assertNull(intro.onStranger(her, 0.36f, true, 2_000L + it * 2_000)) }
        repeat(20) { assertNull(intro.onStranger(her, 0.1f, false, 2_000L + it * 2_000)) }
    }

    @Test fun `two different faces do not count as agreeing`() {
        assertNull(intro.onStranger(her, 0.1f, true, 2_000)); assertNull(intro.onStranger(somebodyElse, 0.1f, true, 4_000))
    }

    @Test fun `he stops waiting after a while`() {
        assertEquals("Ann", intro.waitingFor(100_000)); assertNull(intro.waitingFor(130_000))
        assertNull(intro.onStranger(her, 0.1f, true, 131_000)); assertNull(intro.onStranger(her, 0.1f, true, 133_000))
    }

    @Test fun `only pointing somebody out is about a face`() {
        for (q in listOf("this is my wife ann", "that is my son leo", "tolliver this is ann", "that person is my son leo")) assertTrue(q, ScoutIntroduction.pointsAtSomebody(q))
        for (q in listOf("my wife's name is ann", "my wife is ann", "my son is leo", "my son's name is leo")) assertFalse(q, ScoutIntroduction.pointsAtSomebody(q))
    }

    @Test fun `a weak guess is not something he sees`() {
        assertFalse(ScoutSceneTrust.sureEnough("Dog", 0.85f)); assertTrue(ScoutSceneTrust.sureEnough("dog", 0.93f))
        assertFalse(ScoutSceneTrust.sureEnough("chair", 0.6f)); assertTrue(ScoutSceneTrust.sureEnough("chair", 0.82f))
    }
}
