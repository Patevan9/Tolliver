package com.example.scoutface.brain

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Turns the drawn face as if it were on a rounded head. When he looks to one side every
 * feature travels that way, the far eye narrows and the near eye widens.
 */
object ScoutHeadTurn {
    /** Radius of the imagined head, in the face's own drawing units. */
    const val HEAD_RADIUS = 1100f
    const val MAX_TURN_DEGREES = 17f

    /** The head also leans a little into the turn. */
    const val MAX_LEAN_DEGREES = 4f

    /** How much smaller the far side and larger the near side becomes at full turn. */
    private const val DEPTH = 0.05f

    /** Up and down: a shorter radius, so the whole face stays on a wide, low screen. */
    const val TILT_RADIUS = 700f
    const val MAX_TILT_DEGREES = 10f
    const val MOUTH_TILT_FORWARD = 1.2f

    /** The mouth sits further forward than the eyes, so it travels a little more. */
    const val MOUTH_FORWARD = 1.12f

    /** How far the head turns, -1 (left) to 1 (right). Small looks still show as a turn. */
    fun amount(look: Float, maxLook: Float): Float {
        val t = (look / maxLook).coerceIn(-1f, 1f)
        return t * (1.5f - 0.5f * abs(t))
    }

    /**
     * How far a feature moves up (negative) or down when the head tilts. [tilt] is -1 (up) to
     * 1 (down). The mouth is further forward, so it closes in on the eyes when he looks up
     * and drops away from them when he looks down.
     */
    fun tiltShift(tilt: Float, forward: Float = 1f): Float =
        TILT_RADIUS * forward *
            sin(Math.toRadians((tilt.coerceIn(-1f, 1f) * MAX_TILT_DEGREES).toDouble())).toFloat()

    /** Extra upper-lid closure: eyes open wider looking up, lids lower looking down. */
    fun tiltLid(tilt: Float): Float {
        val t = tilt.coerceIn(-1f, 1f)
        return if (t > 0f) t * 0.16f else t * 0.06f
    }

    private fun angle(turn: Float) =
        Math.toRadians((turn.coerceIn(-1f, 1f) * MAX_TURN_DEGREES).toDouble()).toFloat()

    /** Where a feature [offset] from the middle of the face lands once the head has turned. */
    fun offsetAfter(offset: Float, turn: Float, forward: Float = 1f): Float {
        if (turn == 0f) return offset
        val r = HEAD_RADIUS * forward
        return r * sin(asin((offset / r).coerceIn(-0.9f, 0.9f)) + angle(turn))
    }

    /** How wide that feature looks compared with facing straight ahead. */
    fun widthAfter(offset: Float, turn: Float): Float {
        if (turn == 0f) return 1f
        val a = asin((offset / HEAD_RADIUS).coerceIn(-0.9f, 0.9f))
        return cos(a + angle(turn)) / cos(a) * sizeAfter(offset, turn)
    }

    /** Overall size of that feature: the far side is further away, the near side closer. */
    fun sizeAfter(offset: Float, turn: Float): Float =
        1f - DEPTH * turn.coerceIn(-1f, 1f) * (offset / 332f).coerceIn(-1f, 1f)
}
