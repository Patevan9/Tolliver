package com.example.scoutface.brain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign

/**
 * Works out where a person is as seen from the middle of his face, not from the camera.
 *
 * The app always runs sideways, so the camera sits at one edge of the screen. Measured from
 * there, someone straight in front looks well off to one side. The person's own face is the
 * ruler: it is about [FACE_WIDTH_MM] wide, which turns the camera's known distance from the
 * middle of the screen into picture units without knowing the lens or how far away they are.
 *
 * Input offsets are picture fractions: 0 is the middle, -1 and 1 the edges.
 */
class ScoutEyeContact {
    private var restX = 0f
    private var restY = 0f

    /**
     * Where to look on one axis pair, same units and direction as the inputs.
     * [settle] is for a single person: his gaze slowly comes to rest on them, which also
     * absorbs a phone that is propped at an angle. With several people he keeps turning
     * between them instead.
     */
    fun aim(dx: Float, dy: Float, dtMs: Float, settle: Boolean): Pair<Float, Float> {
        restX = rest(restX, dx, dtMs, settle)
        restY = rest(restY, dy, dtMs, settle)
        return steady(dx - restX) to steady(dy - restY)
    }

    /** Nobody there any more: the next person is looked at afresh. */
    fun reset() { restX = 0f; restY = 0f }

    private fun rest(now: Float, seen: Float, dtMs: Float, settle: Boolean): Float {
        val target = if (settle) seen.coerceIn(-MAX_REST, MAX_REST) else 0f
        return now + (target - now) * (1f - exp(-dtMs.coerceAtLeast(0f) / REST_TAU_MS))
    }

    /** Nearly centered counts as centered, and movement grows smoothly from there. */
    private fun steady(v: Float): Float {
        val beyond = abs(v) - CONTACT_ZONE
        return if (beyond <= 0f) 0f else sign(v) * (beyond / (1f - CONTACT_ZONE)).coerceAtMost(1f)
    }

    companion object {
        /** Typical width of the box the face detector draws around an adult's face. */
        const val FACE_WIDTH_MM = 150f
        const val CONTACT_ZONE = 0.08f
        const val MAX_REST = 0.35f
        const val REST_TAU_MS = 4_000f

        /**
         * A face's distance from the middle of the screen across the picture. The front
         * camera's picture is not mirrored, so its left is the viewer's right.
         * [cameraRightMm]: how far right of the middle of the screen the camera is.
         */
        fun across(faceCenter: Float, faceWidth: Float, pictureWidth: Float, cameraRightMm: Float): Float =
            ((faceCenter - pictureWidth / 2f) - cameraRightMm / FACE_WIDTH_MM * faceWidth) / (pictureWidth / 2f)

        /** The same up and down. [cameraBelowMm] is negative when the camera is above the middle. */
        fun down(faceCenter: Float, faceWidth: Float, pictureHeight: Float, cameraBelowMm: Float): Float =
            ((faceCenter - pictureHeight / 2f) + cameraBelowMm / FACE_WIDTH_MM * faceWidth) / (pictureHeight / 2f)
    }
}
