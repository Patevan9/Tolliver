package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ScoutEyeContactTest {
    private val halfViewPerMm = 320f / 0.7265f // 640 wide picture, 36 degrees each side

    /** Picture position and size of a face [rightMm] right of the screen's middle. */
    private fun seen(rightMm: Float, camRightMm: Float, distMm: Float): Pair<Float, Float> =
        320f - (rightMm - camRightMm) / distMm * halfViewPerMm to ScoutEyeContact.FACE_WIDTH_MM / distMm * halfViewPerMm

    private fun across(rightMm: Float, camRightMm: Float, distMm: Float): Float {
        val (x, w) = seen(rightMm, camRightMm, distMm)
        return ScoutEyeContact.across(x, w, 640f, camRightMm)
    }

    @Test fun `straight in front is the middle wherever the camera is and however far away`() {
        for (cam in listOf(-73f, 0f, 73f)) for (d in listOf(300f, 500f, 900f))
            assertEquals("cam $cam at $d", 0f, across(0f, cam, d), 0.001f)
    }

    @Test fun `left and right of him stay left and right, equally`() {
        for (cam in listOf(-73f, 73f)) {
            val r = across(150f, cam, 500f); val l = across(-150f, cam, 500f)
            assertTrue(r < 0f && l > 0f) // the picture is reversed
            assertEquals(l, -r, 0.001f)
        }
    }

    @Test fun `a camera above him does not make him look down`() {
        // Face level with the middle of the screen, camera 70 mm above it, half a metre away.
        val w = 150f / 500f * halfViewPerMm
        val y = 240f + 70f / 500f * halfViewPerMm
        assertEquals(0f, ScoutEyeContact.down(y, w, 480f, -70f), 0.001f)
    }

    @Test fun `nearly centered is eye contact and there is no jump at the edge of it`() {
        val e = ScoutEyeContact()
        assertEquals(0f to 0f, e.aim(0.06f, -0.06f, 0f, true))
        assertTrue(e.aim(0.09f, 0f, 0f, true).first in 0.001f..0.03f)
    }

    @Test fun `a person at the edge is still looked at fully`() {
        assertTrue(ScoutEyeContact().aim(-0.9f, 0f, 0f, true).first < -0.85f)
    }

    @Test fun `with a tilted phone he comes to rest on the person`() {
        val e = ScoutEyeContact(); var out = 1f
        repeat(100) { out = e.aim(0.25f, -0.2f, 150f, true).first }
        assertEquals(0f, out, 0f)
    }

    @Test fun `someone well to the side is still turned towards after settling`() {
        val e = ScoutEyeContact(); var out = 0f
        repeat(200) { out = e.aim(0.8f, 0f, 150f, true).first }
        assertTrue("$out", out > 0.35f)
    }

    @Test fun `with two people he does not settle, and each is looked at the same amount`() {
        val e = ScoutEyeContact()
        repeat(100) { e.aim(0.5f, 0f, 150f, false) }
        val a = e.aim(0.5f, 0f, 150f, false).first; val b = e.aim(-0.5f, 0f, 150f, false).first
        assertTrue(a > 0.4f)
        assertEquals(a, -b, 0.001f)
    }

    @Test fun `settling is gradual`() {
        val e = ScoutEyeContact(); var last = e.aim(0.4f, 0f, 0f, true).first
        repeat(60) { val n = e.aim(0.4f, 0f, 150f, true).first; assertTrue(abs(n - last) < 0.03f); last = n }
    }
}
