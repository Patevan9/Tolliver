package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoutForgetCommandTest {

    @Test fun `direct commands name the person`() {
        for (s in listOf(
            "forget diana", "Forget Diana.", "tolliver forget diana", "hey scout forget diana",
            "please forget diana", "can you forget diana", "could you please forget diana",
            "i want you to forget diana", "forget diana please", "forget diana now", "forget about diana"
        )) assertEquals(s, "diana", ScoutForgetCommand.parse(s))
    }

    @Test fun `reminders never erase anyone`() {
        for (s in listOf(
            "don't forget diana's birthday", "don't forget diana", "dont forget diana",
            "don\u2019t forget diana", "never forget diana", "do not forget diana",
            "tolliver don't forget diana", "please don't forget elijah",
            "i won't forget diana", "you can't forget diana"
        )) assertNull(s, ScoutForgetCommand.parse(s))
    }

    @Test fun `talking about forgetting never erases anyone`() {
        for (s in listOf(
            "i forget diana", "i always forget names", "did you forget diana", "did you forget diana?",
            "you forget elijah", "you don't know elijah's birthday", "you don't know elijah",
            "forget diana's birthday", "forget what i said", "forget it", "forget me", "forget everything",
            "forget my name", "what did i forget today", "i forget where diana went"
        )) assertNull(s, ScoutForgetCommand.parse(s))
    }

    @Test fun `he cannot be told to forget himself`() {
        assertNull(ScoutForgetCommand.parse("forget tolliver"))
        assertNull(ScoutForgetCommand.parse("forget buddy", companionName = "Buddy"))
    }
}
