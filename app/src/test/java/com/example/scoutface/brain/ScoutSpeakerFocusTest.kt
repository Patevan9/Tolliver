package com.example.scoutface.brain

import com.example.scoutface.brain.ScoutSpeakerFocus.Face
import org.junit.Assert.assertEquals
import org.junit.Test

class ScoutSpeakerFocusTest {

    private val focus = ScoutSpeakerFocus()
    private var now = 10_000L

    // One frame: face 1 is bigger; whoever is in [talking] has a moving mouth.
    private fun frame(
        i: Int, talking: Set<Int>, voice: Boolean = true, replying: Boolean = false,
        areas: Map<Int, Float> = mapOf(1 to 100f, 2 to 80f)
    ): Int {
        now += 150
        val faces = areas.map { (id, a) ->
            Face(id, a, if (id in talking) (if (i % 2 == 0) 0.18f else 0.24f) else 0.18f + (i % 2) * 0.004f)
        }
        val idx = focus.choose(faces, now, voice, replying)
        return if (idx < 0) -1 else faces[idx].trackingId!!
    }

    private fun run(n: Int, talking: Set<Int>, voice: Boolean = true, replying: Boolean = false,
                    areas: Map<Int, Float> = mapOf(1 to 100f, 2 to 80f)): Int {
        var last = -1
        repeat(n) { last = frame(it, talking, voice, replying, areas) }
        return last
    }

    @Test fun `no faces gives no choice`() = assertEquals(-1, focus.choose(emptyList(), now, true))

    @Test fun `a single face is always chosen even without a tracking id`() =
        assertEquals(0, focus.choose(listOf(Face(null, 5f, null)), now, false))

    @Test fun `starts on the nearest face`() = assertEquals(1, run(1, emptySet()))

    @Test fun `turns to the smaller face when that person is talking`() = assertEquals(2, run(12, setOf(2)))

    @Test fun `follows the conversation back and forth`() {
        assertEquals(2, run(12, setOf(2)))
        assertEquals(1, run(20, setOf(1)))
    }

    @Test fun `silent mouth movement such as chewing does not draw the eyes`() =
        assertEquals(1, run(12, setOf(2), voice = false))

    @Test fun `two people talking at once causes no darting`() {
        run(12, setOf(2))
        assertEquals(2, run(12, setOf(1, 2)))
    }

    @Test fun `keeps looking at the person he is answering`() {
        run(12, setOf(2))
        assertEquals(2, run(60, setOf(1), voice = false, replying = true))
    }

    @Test fun `stays with the last talker through a pause then settles on someone much closer`() {
        run(12, setOf(2))
        assertEquals(2, run(10, emptySet(), voice = false))
        assertEquals(1, run(60, emptySet(), voice = false, areas = mapOf(1 to 200f, 2 to 80f)))
    }

    @Test fun `similar sized faces never make the eyes flicker`() {
        run(1, emptySet())
        assertEquals(1, run(1, emptySet(), areas = mapOf(1 to 100f, 2 to 110f)))
    }

    @Test fun `moves on when the talker leaves`() {
        run(12, setOf(2))
        assertEquals(1, run(1, emptySet(), areas = mapOf(1 to 100f)))
    }

    @Test fun `faces without ids or mouth data fall back to the nearest`() =
        assertEquals(1, focus.choose(listOf(Face(null, 5f, null), Face(null, 9f, null)), now, true))
}
