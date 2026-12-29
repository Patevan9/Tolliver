package com.example.scoutface.brain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutStuckSpeechTest {
    private fun stuck(afterMs: Long, speaking: Boolean) =
        ScoutStuckSpeech.isStuck(1_000L, 1_000L + afterMs, speaking, 45_000L, 300_000L)

    @Test fun `a long answer still being spoken is not stuck`() { assertFalse(stuck(90_000L, true)) }
    @Test fun `silence past the normal limit is stuck`() { assertTrue(stuck(46_000L, false)) }
    @Test fun `a short answer is never stuck`() { assertFalse(stuck(10_000L, false)) }
    @Test fun `an engine that claims to speak forever is still cleared`() { assertTrue(stuck(301_000L, true)) }
    @Test fun `nothing being spoken is not stuck`() {
        assertFalse(ScoutStuckSpeech.isStuck(0L, 999_999L, false, 45_000L, 300_000L))
    }
}
