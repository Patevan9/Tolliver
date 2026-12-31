package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoutNotMeTest {
    @Test fun `telling him he used the wrong name`() {
        for (q in listOf("i'm not leo", "i am not leo", "no i'm not leo", "that's not leo", "that is not leo", "my name is not leo", "my name isn't leo",
            "stop calling me leo", "don't call me leo again", "you called me leo", "i'm not leo i'm sam", "i am not leo, i am sam")) assertEquals(q, "leo", ScoutNotMe.parse(q))
    }

    @Test fun `ordinary sentences are left alone`() {
        for (q in listOf("i'm leo", "my name is leo", "this is leo", "i am leo's dad", "what is not to like", "i do not see leo")) assertNull(q, ScoutNotMe.parse(q))
    }

    @Test fun `belonging to somebody is not being them`() {
        for (q in listOf("i am leo's dad", "this is ann's chair", "that is leo's room")) assertNull(q, TeachExtractor.extract(q)?.takeIf { it.first == FactKey.NAME })
        assertEquals(FactKey.NAME to "Leo", TeachExtractor.extract("this is leo"))
        assertEquals(FactKey.NAME to "Sam", TeachExtractor.extract("i am not leo, i am sam"))
    }
}
