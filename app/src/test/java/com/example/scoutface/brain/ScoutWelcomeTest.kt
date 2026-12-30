package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScoutWelcomeTest {
    @Test fun `the welcome uses the name he has now`() {
        assertEquals(
            "Hi! I'm Samantha. Just look at me and say hello, or ask me a question. You can also call me by my name.",
            ScoutWelcome.firstWelcome("Samantha")
        )
        assertFalse(ScoutWelcome.firstWelcome("Samantha").contains("Tolliver"))
    }

    @Test fun `a new name is said back`() {
        assertEquals("From now on, you can call me Buddy.", ScoutWelcome.renamed("Buddy"))
    }
}
