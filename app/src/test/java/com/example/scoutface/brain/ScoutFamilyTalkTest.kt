package com.example.scoutface.brain

import com.example.scoutface.IntentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutFamilyTalkTest {
    private val names = mapOf("son" to "Marco", "wife" to "Rosa", "dog" to "Biscuit")
    private fun ask(q: String, last: String = "") = ScoutFamilyTalk.answer(
        q, last, { n -> names.entries.firstOrNull { it.value.equals(n, true) }?.key }, { names[it] }
    )

    @Test fun `told he is wrong, he agrees`() {
        val sorry = "You're right, I'm sorry. Marco is your son, not mine."
        for (q in listOf("no he is my son", "he is my son", "tolliver he is my son", "no marco is my son", "he is my son not yours"))
            assertEquals(q, sorry, ask(q, "i see my son marco"))
        assertEquals("Yes, Marco is your son.", ask("he is my son", "i see marco"))
    }

    @Test fun `teaching somebody new is left alone`() {
        assertNull(ask("he is my son"))
        assertNull(ask("he is my son", "it is 7 30 pm"))
        assertNull(ask("leo is my son", "i see marco"))
        assertNull(ask("this is my son leo", "i see marco"))
        assertNull(ask("he is my brother", "i see marco"))
    }

    @Test fun `he has no family of his own`() {
        assertTrue(ask("is marco your son")!!.startsWith("No, Marco is your son."))
        assertTrue(ask("is rosa your wife")!!.startsWith("No, Rosa is your wife."))
        assertEquals("No, not me. But you have Biscuit.", ask("do you have a dog"))
        assertEquals("No, not me.", ask("do you have a brother"))
        assertTrue(ask("who is in your family")!!.contains("family of my own"))
        for (q in listOf("do you have a minute", "do you have the time", "who is in my family", "is it your birthday", "tell me about my son", "do you have a dog joke"))
            assertNull(q, ask(q))
    }

    @Test fun `my son becomes your son in what a brain says`() {
        fun fix(r: String, q: String = "who is he") = ScoutFamilyTalk.yoursNotMine(q, r)
        assertEquals("Marco is your son. He's very dear to me.", fix("Marco is my son. He's very dear to me."))
        assertEquals("Your wife Rosa and your dear son Marco.", fix("My wife Rosa and my dear son Marco."))
        assertEquals("I'm in my own world. My favorite color is blue.", fix("I'm in my own world. My favorite color is blue."))
        assertEquals("She said \"my dog is lost\" and cried.", fix("She said \"my dog is lost\" and cried."))
        assertEquals("Once my dog ate a hat.", fix("Once my dog ate a hat.", "tell me a joke about a dog"))
        assertEquals("My person is here.", fix("My person is here."))
    }

    @Test fun `nothing answers these before the rules here do`() {
        for (q in listOf("no he is my son", "he is my son", "is marco your son", "do you have a dog", "do you see my son", "who do you see"))
            assertTrue(q, ScoutIntentRouter.route(q) in setOf(IntentType.UNKNOWN, IntentType.VISION))
    }

    @Test fun `questions about what he sees go to the camera`() {
        for (q in listOf("do you see my son", "who do you see", "do you see marco", "do you see me", "who are you looking at", "do you see my wife right now", "can you still see me"))
            assertTrue(q, ScoutVisionGate.asksWhatIsInView(q))
        for (q in listOf("do you see why i am upset", "do you see what i mean", "do you see how my son did it", "i want to see my son", "did you see my son play football yesterday", "what is my son's name"))
            assertFalse(q, ScoutVisionGate.asksWhatIsInView(q))
    }
}
