package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoutWhoIsHereTest {
    private val who = ScoutWhoIsHere().apply { onFaces(1, 0) }

    @Test fun `one sure look is enough`() {
        who.onLook("Ann", .55f, 0); assertEquals("Ann", who.nameToSay(100))
    }

    @Test fun `a blurry look or two does not make him forget`() {
        who.onLook("Ann", .55f, 0); who.onLook(null, null, 2000); who.onLook("Ann", .41f, 4000); who.onLook(null, null, 6000); who.onLook(null, null, 8000)
        assertEquals("Ann", who.nameToSay(8100))
    }

    @Test fun `three unclear looks in a row and he no longer says it`() {
        who.onLook("Ann", .55f, 0); repeat(3) { who.onLook(null, null, 2000L * (it + 1)) }
        assertNull(who.nameToSay(6100))
    }

    @Test fun `two likely looks in a row count, one does not`() {
        who.onLook("Ann", .46f, 0); assertNull(who.nameToSay(100))
        who.onLook("Ann", .47f, 2000); assertEquals("Ann", who.nameToSay(2100))
    }

    @Test fun `weak looks never add up`() {
        repeat(20) { who.onLook("Ann", .44f, it * 2000L) }; assertNull(who.nameToSay(40_000))
    }

    @Test fun `likely looks with a gap or another name between do not count`() {
        who.onLook("Ann", .46f, 0); who.onLook(null, null, 2000); who.onLook("Ann", .46f, 4000); assertNull(who.nameToSay(4100))
        who.onLook("Bob", .46f, 6000); who.onLook("Ann", .46f, 8000); assertNull(who.nameToSay(8100))
    }

    @Test fun `somebody else drops the first name at once`() {
        who.onLook("Ann", .60f, 0); who.onLook("Bob", .42f, 2000); assertNull(who.nameToSay(2100))
        who.onLook("Bob", .60f, 4000); assertEquals("Bob", who.nameToSay(4100))
    }

    @Test fun `leaving drops the name but one missed frame does not`() {
        who.onFaces(1, 1000); who.onLook("Ann", .60f, 1000)
        who.onFaces(0, 1300); assertEquals("Ann", who.nameToSay(1300))
        who.onFaces(0, 2100); assertNull(who.nameToSay(2100))
    }

    @Test fun `when one of two people leaves he looks again first`() {
        who.onFaces(2, 100); who.onLook("Ann", .60f, 100); who.onFaces(1, 500); assertNull(who.nameToSay(500))
    }

    @Test fun `an old look is not used`() {
        who.onLook("Ann", .60f, 0); assertNull(who.nameToSay(15_001))
    }
}
