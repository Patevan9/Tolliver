package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutFaceMatchTest {

    @Test fun fastPhoneKeepsTheUsualPace() {
        assertEquals(2_000L, ScoutFaceMatch.gapMs(0))
        assertEquals(2_000L, ScoutFaceMatch.gapMs(150))
        assertEquals(2_200L, ScoutFaceMatch.freshForMs(0))
    }

    @Test fun slowPhoneLooksLessOftenButNotTooRarely() {
        assertEquals(4_000L, ScoutFaceMatch.gapMs(400))
        assertEquals(6_000L, ScoutFaceMatch.gapMs(5_000))
    }

    @Test fun aNameStaysCurrentUntilTheNextLookIsDone() {
        for (run in listOf(0L, 90L, 400L, 900L, 3_000L)) {
            assertTrue(ScoutFaceMatch.freshForMs(run) > ScoutFaceMatch.gapMs(run) + run)
        }
    }

    @Test fun speakingANameNeedsMoreThanRecognizing() {
        assertTrue(ScoutFaceMatch.SURE > ScoutFaceMatch.SAME_PERSON)
        assertTrue(ScoutFaceMatch.SAME_PERSON > ScoutFaceMatch.SECOND_PERSON)
    }
}
