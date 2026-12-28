package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ScoutBodyLanguageTest {
    private class Run(seed: Int) {
        val b = ScoutBodyLanguage(Random(seed))
        var now = 1_000_000L
        val nodStarts = mutableListOf<Long>()
        val looks = mutableListOf<Pair<Float, Float>>()
        var maxNod = 0f; var maxStep = 0f; var maxLeanStep = 0f
        fun go(ms: Long, hearing: Boolean = false, speaking: Boolean = false, thinking: Boolean = false,
               person: Boolean = true, attentive: Boolean = false, pleased: Boolean = false, uncertain: Boolean = false) {
            val end = now + ms
            while (now < end) {
                val n = b.nod; val l = b.lean; val x = b.lookX to b.lookY
                b.update(now, 16f, hearing, speaking, thinking, person, attentive, pleased, uncertain)
                if (n == 0f && b.nod != 0f) nodStarts += now
                if (x != (b.lookX to b.lookY) && b.lookX to b.lookY != 0f to 0f) looks += b.lookX to b.lookY
                maxNod = maxOf(maxNod, abs(b.nod)); maxStep = maxOf(maxStep, abs(b.nod - n))
                maxLeanStep = maxOf(maxLeanStep, abs(b.lean - l))
                now += 16
            }
        }
    }

    private val seeds = 1..40

    @Test fun `he nods now and then while someone talks to him`() = seeds.forEach {
        val r = Run(it); r.go(60_000, hearing = true, attentive = true)
        assertTrue("seed $it: ${r.nodStarts.size}", r.nodStarts.size in 6..13)
        assertTrue(r.nodStarts.first() - 1_000_000L >= 2_000)
        val gaps = r.nodStarts.zipWithNext { a, b -> b - a }
        assertTrue(gaps.min() >= 4_000)
        assertTrue("evenly spaced nods look mechanical", gaps.max() - gaps.min() > 800)
    }

    @Test fun `background talk earns no nods`() {
        val r = Run(3); r.go(120_000, hearing = true)
        assertEquals(0, r.nodStarts.size)
    }

    @Test fun `every head movement stays small and smooth`() = seeds.forEach {
        val r = Run(it)
        r.go(20_000, hearing = true, attentive = true); r.go(3_000, thinking = true)
        r.go(20_000, speaking = true); r.go(2_000, pleased = true); r.go(2_000, uncertain = true)
        assertTrue(r.maxNod <= 0.37f)
        assertTrue("jump ${r.maxStep}", r.maxStep < 0.045f)
        assertTrue(r.maxLeanStep < 0.05f)
    }

    @Test fun `speech gets a few accents and rare brief glances away`() = seeds.forEach {
        val r = Run(it); r.go(60_000, speaking = true)
        assertTrue("${r.nodStarts.size}", r.nodStarts.size in 11..30)
        assertTrue("${r.looks.size}", r.looks.size in 4..9)
        assertTrue(r.looks.all { l -> abs(l.first) <= 24f })
    }

    @Test fun `short replies never look away`() = seeds.forEach {
        val r = Run(it); r.go(4_500, speaking = true)
        assertEquals(0, r.looks.size)
    }

    @Test fun `he only looks around when alone and never the same way twice running`() = seeds.forEach {
        val r = Run(it); r.go(120_000, person = true)
        assertEquals(0, r.looks.size)
        r.go(120_000, person = false)
        assertTrue("${r.looks.size}", r.looks.size in 6..15)
        r.looks.zipWithNext().forEach { (a, b) ->
            assertFalse(a.first == b.first && a.second == b.second)
        }
    }

    @Test fun `someone arriving ends a look around at once`() {
        val r = Run(5)
        while (r.b.lookX == 0f && r.b.lookY == 0f) r.go(16, person = false)
        r.go(16, person = true)
        assertEquals(0f, r.b.lookX, 0f)
        assertEquals(0f, r.b.lookY, 0f)
    }

    @Test fun `left alone for long he settles down`() {
        val early = Run(8); early.go(180_000, person = false)
        val before = early.looks.size
        early.go(180_000, person = false)
        assertTrue(early.looks.size - before < before)
    }

    @Test fun `a long gaze shift often brings a blink but never two close together`() {
        val b = ScoutBodyLanguage(Random(1))
        assertFalse(b.blinkOnGazeShift(100_000, 10f))
        val hits = (1..200).count { b.blinkOnGazeShift(100_000, 50f) }
        assertTrue(hits in 90..150)
        b.onBlink(100_000)
        assertFalse((1..50).any { b.blinkOnGazeShift(101_000, 50f) })
    }

    @Test fun `words set off accents only while speaking`() {
        val r = Run(2); r.go(2_000)
        r.b.onWord(r.now); r.go(500)
        assertEquals(0, r.nodStarts.size)
    }
}
