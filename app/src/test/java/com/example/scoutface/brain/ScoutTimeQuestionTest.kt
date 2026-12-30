package com.example.scoutface.brain

import com.example.scoutface.IntentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutTimeQuestionTest {
    @Test fun `every ordinary way of asking gets the clock`() {
        for (q in listOf(
            "what time is it", "what time it is", "tolliver what time it is", "do you know what time it is",
            "what is the time", "what's the time", "whats the time please", "tolliver what is the time right now",
            "can you tell me what time it is", "do you have the time", "tolliver do you have the time", "got the time",
            "what is the current time", "what time is it now", "hey buddy what time is it", "what time", "what time is",
            "what time is at", "time", "tell me the time", "what time do you have"
        )) assertEquals(q, IntentType.TIME, ScoutIntentRouter.route(q))
    }

    @Test fun `other questions with the word time are left alone`() {
        for (q in listOf(
            "what time is the school play", "what time is my appointment", "what time does the store open",
            "what time should i take my insulin", "what time is dinner", "what time of day is it",
            "tell me about a time you were happy", "do you have the time to talk", "it is time for bed",
            "what is the best time to call", "we had a good time", "remember the time we went fishing"
        )) assertNotEquals(q, IntentType.TIME, ScoutIntentRouter.route(q))
    }

    @Test fun `when the offline brain needs the clock`() {
        assertTrue(ScoutTimeQuestion.mentionsTime("is it too late to call her"))
        assertFalse(ScoutTimeQuestion.mentionsTime("tell me a story about a dog"))
    }
}
