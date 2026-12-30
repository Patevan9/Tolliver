package com.example.scoutface.brain

import com.example.scoutface.IntentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutWhoLineTest {
    @Test fun `he says he is not sure rather than guessing`() {
        assertEquals("I see someone, but I'm not sure who it is.", ScoutWhoLine.forFaces(1, null))
        assertEquals("I see someone, but I'm not sure who it is.", ScoutWhoLine.forFaces(1, " "))
        assertEquals("I see two people, but I'm not sure who they are.", ScoutWhoLine.forFaces(2, null, null))
        assertEquals("I see Ann and someone else, but I'm not sure who.", ScoutWhoLine.forFaces(2, null, "Ann"))
    }

    @Test fun `he names the people he is sure of`() {
        assertEquals("I see Ann.", ScoutWhoLine.forFaces(1, "Ann"))
        assertEquals("I see Ann and Leo.", ScoutWhoLine.forFaces(2, "Ann", "Leo"))
    }

    @Test fun `asking who somebody is looks at the camera`() {
        for (q in listOf("who is this", "who's here", "who is with me", "who is that person", "do you recognize me", "do you know who i am", "do you know who this is")) {
            assertTrue(q, ScoutVisionGate.asksWhatIsInView(q))
            assertEquals(q, IntentType.UNKNOWN, ScoutIntentRouter.route(q))
        }
        for (q in listOf("who is my wife", "who is that", "who is this song by", "do you know me and my son like pizza", "who is here for dinner tomorrow")) {
            assertFalse(q, ScoutVisionGate.asksWhatIsInView(q))
        }
    }
}
