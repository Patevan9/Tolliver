package com.example.scoutface.brain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutNameCallTest {
    private val name = "Tolliver"

    @Test fun `only his name`() {
        for (s in listOf("tolliver", "toliver", "taliver", "oliver", "to liver")) assertTrue(s, ScoutNameCall.isOnlyName(listOf(s), name))
        assertTrue(ScoutNameCall.isOnlyName(listOf("all over", "tolliver"), name))
    }

    @Test fun `a question or another word is not only his name`() {
        for (s in listOf("tolliver what do you see", "what do you see", "over", "hello", "i live here", "")) assertFalse(s, ScoutNameCall.isOnlyName(listOf(s), name))
        assertFalse(ScoutNameCall.isOnlyName(emptyList(), name))
        assertFalse(ScoutNameCall.isOnlyName(listOf("what do you see", "tolliver"), name))
    }

    @Test fun `his name split in two or only in another guess still counts`() {
        assertTrue(ScoutNameCall.hearsName(listOf("to liver what do you see"), name))
        assertTrue(ScoutNameCall.hearsName(listOf("all of her what do you see", "tolliver what do you see"), name))
    }

    @Test fun `ordinary talk does not wake him`() {
        for (s in listOf("i want to live here", "it is all over now", "told her to leave", "what do you see", "the delivery is late", "to love her")) assertFalse(s, ScoutNameCall.hearsName(listOf(s), name))
    }

    @Test fun `short names are not loosened`() {
        assertFalse(ScoutNameCall.hearsName(listOf("what is that", "mat is here"), "Max"))
        assertFalse(ScoutNameCall.hearsName(listOf("she said", "go out now"), "Scout"))
        assertTrue(ScoutNameCall.hearsName(listOf("max what time is it"), "Max"))
    }
}
