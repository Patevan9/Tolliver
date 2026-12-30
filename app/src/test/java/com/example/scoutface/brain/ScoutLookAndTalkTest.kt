package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutLookAndTalk.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScoutLookAndTalkTest {
    private val look = ScoutLookAndTalk()
    private var now = 100_000L
    private val chance = Random(4)

    /** Loudness readings and camera pictures every 100 ms. Returns when he would say "Yes?", or -1. */
    private fun pass(ms: Int, db: Float, looking: Boolean = true, mouth: Float? = null, words: Int = 0): Long {
        var called = -1L
        repeat(ms / 100) {
            now += 100
            look.onFace(looking, mouth, now)
            look.onLoudness(db + chance.nextFloat() - 0.5f, now)
            if (called < 0 && look.shortCall(now, words, turnEnded = false) == Verdict.CALL) called = now
        }
        return called
    }
    private fun settle(room: Float = 0f, looking: Boolean = true) { look.startTurn(now); pass(3_000, room, looking) }

    @Test fun `a short call from somebody looking at him, and not too soon`() {
        settle()
        assertEquals(-1L, pass(600, 7f))
        val end = now
        val at = pass(3_000, 0f) - end
        assertTrue("$at", at in 1_800L..2_200L)
    }

    @Test fun `sooner when the phone made out one unknown word`() {
        settle(); pass(600, 7f)
        val end = now
        assertTrue(pass(3_000, 0f, words = 1) - end in 1_100L..1_500L)
    }

    @Test fun `a noisy room that is not quiet`() {
        settle(room = 5f); pass(600, 11f)
        assertTrue(pass(3_000, 5f) > 0)
    }

    @Test fun `the first readings of a turn do not make the room look loud`() {
        settle(room = 4f)
        repeat(6) {
            look.startTurn(now)
            repeat(2) { now += 100; look.onLoudness(-2f, now) }
            assertEquals(-1L, pass(6_000, 4f))
            assertFalse(look.heardVoice)
        }
    }

    @Test fun `not when nobody looks, and not for long talk or a click`() {
        settle(looking = false); pass(600, 7f, looking = false)
        assertEquals(-1L, pass(3_000, 0f, looking = false))
        assertEquals(Verdict.NOT_LOOKING, look.shortCall(now, 0, turnEnded = true))
        settle(); pass(2_600, 7f)
        assertEquals(-1L, pass(3_000, 0f))
        assertEquals(Verdict.TOO_LONG, look.shortCall(now, 0, turnEnded = true))
        settle(); pass(100, 9f)
        assertEquals(-1L, pass(3_000, 0f))
    }

    @Test fun `a click first does not spoil the call after it`() {
        settle(); pass(100, 9f); pass(1_500, 0f); pass(600, 7f)
        assertTrue(pass(3_000, 0f) > 0)
    }

    @Test fun `words on their way are never cut off`() {
        settle(); pass(900, 7f, words = 0)
        assertEquals(-1L, pass(1_700, 0f, words = 0))
        assertEquals(-1L, pass(5_000, 0f, words = 4))
    }

    @Test fun `a soft voice counts when the mouth moves`() {
        settle(); pass(600, 4.2f, mouth = 0.008f)
        assertEquals("no mouth, not loud", -1L, pass(3_000, 0f))
        settle(); pass(600, 4.2f, mouth = 0.03f)
        assertTrue(pass(3_000, 0f) > 0)
        settle(); look.onPhoneHeardTalk(now); pass(600, 1f, mouth = 0.03f); pass(3_000, 0f)
        assertEquals(Verdict.CALL, look.shortCall(now, 0, turnEnded = true))
    }

    @Test fun `after three calls that led nowhere he wants to see the mouth move`() {
        repeat(3) { settle(); pass(600, 7f); assertTrue(pass(3_000, 0f) > 0); look.onAnswered(now) }
        settle(); pass(600, 7f)
        assertEquals(-1L, pass(3_000, 0f))
        settle(); pass(600, 7f, mouth = 0.03f)
        assertTrue(pass(3_000, 0f) > 0)
        look.onRealTurn()
        settle(); pass(600, 7f)
        assertTrue(pass(3_000, 0f) > 0)
    }

    @Test fun `a whole question needs no name`() {
        settle(); pass(900, 7f, words = 4); pass(4_000, 0f, looking = false)
        assertTrue("looked away while waiting", look.isForHim("what time is it", now))
        assertFalse("statement without a moving mouth, like the television", look.isForHim("the storm is moving east", now))
        settle(); pass(900, 7f, mouth = 0.03f)
        assertTrue(look.isForHim("i slept badly last night", now))
        settle(looking = false); pass(900, 7f, looking = false, mouth = 0.03f)
        assertFalse(look.isForHim("what time is it", now))
    }

    @Test fun `a passing glance is not looking, a blink is`() {
        look.onFace(true, null, now); now += 400; look.onFace(true, null, now)
        assertFalse(look.isLooking(now))
        now += 500; look.onFace(false, null, now - 200); look.onFace(true, null, now)
        assertTrue(look.isLooking(now))
        assertFalse(look.isLooking(now + 1_500))
    }

    @Test fun `looking at him while somebody else talks`() {
        settle(); pass(600, 9f, mouth = 0.002f)
        assertEquals("no yes for another person's short word", -1L, pass(3_000, 0f, mouth = 0.002f))
        assertFalse(look.isWordForHim(now))
        settle(); pass(900, 9f, mouth = 0.002f, words = 4)
        assertFalse("another person's question", look.isForHim("what time is it", now))
        settle(); pass(900, 9f, mouth = 0.03f, words = 4)
        assertTrue("their own question", look.isForHim("what time is it", now))
    }

    @Test fun `a mouth he cannot see well does not make him deaf`() {
        for (m in listOf(null, 0.008f)) {
            settle(); pass(900, 9f, mouth = m, words = 4)
            assertTrue("$m", look.isForHim("what time is it", now))
        }
    }
}
