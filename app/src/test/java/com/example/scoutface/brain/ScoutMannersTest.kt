package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutMannersTest {
    @Test fun `he never remarks on what somebody wears or relies on`() {
        for (w in listOf("Glasses", "sunglasses", "hat", "jeans", "necklace", "nail", "wheelchair", "cane")) assertFalse(w, ScoutManners.mayMention(w))
    }

    @Test fun `ordinary things in the room are still fine`() {
        for (w in listOf("chair", "couch", "television", "plant", "cup", "dog")) assertTrue(w, ScoutManners.mayMention(w))
    }

    @Test fun `he says things the way people do`() {
        assertEquals("a chair", ScoutManners.withArticle("Chair"))
        assertEquals("an umbrella", ScoutManners.withArticle("umbrella"))
        assertEquals("food", ScoutManners.withArticle("food"))
    }
}
