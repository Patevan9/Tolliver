package com.example.scoutface.brain

import com.example.scoutface.IntentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutOnlineQuestionTest {
    @Test fun `asking whether he is online checks the phone`() {
        for (q in listOf("are you online", "tolliver are you online", "are you online right now", "are you offline", "are you online or offline",
            "are you connected to the internet", "are you connected", "are you on wifi", "are you in airplane mode", "do you have internet",
            "is the wifi working", "but are you still online")) {
            assertTrue(q, ScoutOnlineQuestion.matches(q))
            assertEquals(q, IntentType.CONNECTIVITY, ScoutIntentRouter.route(q))
        }
    }

    @Test fun `other questions are left alone`() {
        for (q in listOf("what is the internet", "are you online banking safe", "should i buy it online", "are you my friend", "do you like the internet")) {
            assertFalse(q, ScoutOnlineQuestion.matches(q))
        }
        assertEquals(IntentType.GO_ONLINE, ScoutIntentRouter.route("go online"))
        assertEquals(IntentType.GO_OFFLINE, ScoutIntentRouter.route("go offline"))
        assertEquals(IntentType.CONNECTIVITY, ScoutIntentRouter.route("online status"))
    }

    @Test fun `without internet he never says he is online`() {
        for (cloud in listOf(true, false)) assertTrue(ScoutOnlineQuestion.answer(false, cloud).startsWith("I'm offline"))
        assertEquals("I'm online right now.", ScoutOnlineQuestion.answer(true, true))
        assertTrue(ScoutOnlineQuestion.mentions("so you work without the internet"))
    }
}
