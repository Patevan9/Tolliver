package com.example.scoutface.brain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * The small things a listener or speaker does without thinking: a nod while someone talks to
 * him, a dip of the head on a phrase, a glance away mid-sentence, a lean, a look around an
 * empty room. Every gesture is slight, eased in and out, and spaced irregularly.
 *
 * Call [update] once per frame, then read the outputs.
 */
class ScoutBodyLanguage(private val random: Random = Random.Default) {
    /** Head dip, in ScoutHeadTurn tilt units: positive is down. */
    var nod = 0f; private set
    /** Head lean, -1 to 1. */
    var lean = 0f; private set
    /** Extra eyebrow lift in drawing units. */
    var brow = 0f; private set
    /** Where the eyes wander, added to where they already look. */
    var lookX = 0f; private set
    var lookY = 0f; private set

    /** True while something is moving or about to, so the view keeps drawing smoothly. */
    val isMoving: Boolean
        get() = gestureEnd > 0L || lookEnd > 0L || abs(leanTarget - lean) > 0.004f || brow > 0.1f

    private var gestureStart = 0L
    private var gestureEnd = 0L
    private var gestureSize = 0f
    private var gestureDips = 1
    private var gestureBrow = 0f

    private var lookEnd = 0L
    private var lastDirection = -1

    private var leanStep = 0f
    private var leanTarget = 0f
    private var postureLean = 0f
    private var nextPostureAt = 0L
    private var listenSide = 1f

    private var hearingSince = 0L
    private var speakingSince = 0L
    private var lastSpokeAt = 0L
    private var quietSince = 0L
    private var nextNodAt = 0L
    private var nextAccentAt = 0L
    private var nextAwayAt = 0L
    private var nextGlanceAt = 0L
    private var wasPleased = false
    private var lastBlinkAt = 0L

    fun update(
        now: Long, dtMs: Float,
        hearing: Boolean, speaking: Boolean, thinking: Boolean,
        personPresent: Boolean, attentive: Boolean,
        pleased: Boolean, uncertain: Boolean, tired: Boolean = false
    ) {
        // Only a conversation with him earns a nod, not a television in the background.
        val inConversation = attentive || (lastSpokeAt > 0L && now - lastSpokeAt < 30_000L)

        if (hearing && !speaking) {
            if (hearingSince == 0L) {
                hearingSince = now
                listenSide = if (random.nextBoolean()) 1f else -1f
                nextNodAt = now + random.nextLong(2_200, 3_800)
            }
            if (inConversation && now >= nextNodAt) {
                val twice = random.nextFloat() < 0.35f
                gesture(now, random.between(0.22f, 0.36f), if (twice) 2 else 1, if (twice) 950L else 620L, 3f)
                nextNodAt = now + random.nextLong(4_500, 9_000)
            }
        } else hearingSince = 0L

        if (speaking) {
            if (speakingSince == 0L) {
                speakingSince = now
                nextAccentAt = now + random.nextLong(350, 1_000)
                nextAwayAt = now + random.nextLong(5_000, 8_500)
            }
            lastSpokeAt = now
            // Normally a spoken word sets the accent off (see [onWord]); some voices never report words.
            if (now >= nextAccentAt + 700L) accent(now)
            if (now >= nextAwayAt) {
                val side = if (random.nextBoolean()) 1f else -1f
                look(now, side * random.between(14f, 24f), random.between(-9f, 5f), random.nextLong(500, 950))
                nextAwayAt = now + random.nextLong(7_000, 12_500)
            }
        } else if (speakingSince != 0L) {
            // A small settling dip as he hands the conversation back.
            if (now - speakingSince > 1_500L && !thinking) gesture(now, 0.16f, 1, 600L, 0f)
            speakingSince = 0L
            endLook()
        }

        if (pleased && !wasPleased) gesture(now, -0.24f, 1, 720L, 0f)
        wasPleased = pleased

        val alone = !personPresent && !hearing && !speaking && !thinking
        if (!alone) {
            // Someone arrived or spoke: attention goes to them at once.
            if (quietSince != 0L) endLook()
            quietSince = 0L
        } else {
            if (quietSince == 0L) { quietSince = now; nextGlanceAt = now + random.nextLong(6_000, 11_000) }
            if (now >= nextGlanceAt) {
                lookAround(now)
                // The longer nothing happens, the more he settles.
                val calm = (if (now - quietSince > 180_000L) 2 else 1) * (if (tired) 2 else 1)
                nextGlanceAt = now + random.nextLong(8_000, 17_000) * calm
            }
        }

        if (now >= nextPostureAt) {
            if (nextPostureAt != 0L) postureLean = random.between(-0.28f, 0.28f)
            nextPostureAt = now + random.nextLong(9_000, 20_000)
        }

        if (gestureEnd > 0L && now >= gestureEnd) gestureEnd = 0L
        nod = 0f
        var browTarget = 0f
        if (gestureEnd > 0L) {
            val t = (now - gestureStart).toFloat() / (gestureEnd - gestureStart)
            val wave = sin(PI.toFloat() * t * gestureDips)
            // A second dip is smaller than the first.
            val fade = if (t * gestureDips >= 1f) 0.55f else 1f
            nod = gestureSize * wave * wave * fade
            browTarget = gestureBrow
        }
        brow += (browTarget - brow) * ease(dtMs, 130f)

        if (lookEnd > 0L && now >= lookEnd) endLook()

        leanTarget = when {
            uncertain -> -0.75f
            pleased -> 0.6f
            hearing && inConversation -> listenSide * 0.65f
            thinking || speaking -> postureLean * 0.5f
            else -> postureLean
        }
        // Two steps, so the lean starts as gently as it ends.
        leanStep += (leanTarget - leanStep) * ease(dtMs, 300f)
        lean += (leanStep - lean) * ease(dtMs, 300f)
    }

    /** A word was just spoken aloud: a good moment for an accent if one is due. */
    fun onWord(now: Long) {
        if (speakingSince != 0L && now >= nextAccentAt) accent(now)
    }

    fun onBlink(now: Long) { lastBlinkAt = now }

    /** People usually blink as they shift their gaze a long way. */
    fun blinkOnGazeShift(now: Long, distance: Float): Boolean =
        distance > 26f && now - lastBlinkAt > 1_500L && random.nextFloat() < 0.6f

    fun reset() {
        gestureEnd = 0L; nod = 0f; brow = 0f
        endLook()
        lean = 0f; leanStep = 0f; leanTarget = 0f; postureLean = 0f; nextPostureAt = 0L
        hearingSince = 0L; speakingSince = 0L; lastSpokeAt = 0L; quietSince = 0L
        wasPleased = false
    }

    private fun accent(now: Long) {
        val strong = random.nextFloat() < 0.4f
        gesture(now, if (strong) random.between(0.2f, 0.3f) else random.between(0.09f, 0.18f), 1,
            random.nextLong(430, 620), if (strong) 9f else 3f)
        nextAccentAt = now + random.nextLong(1_900, 4_400)
    }

    private fun gesture(now: Long, size: Float, dips: Int, lengthMs: Long, browLift: Float) {
        if (gestureEnd > 0L) return // never cut one movement short with another
        gestureStart = now; gestureEnd = now + lengthMs
        gestureSize = size; gestureDips = dips; gestureBrow = browLift
    }

    private fun lookAround(now: Long) {
        var d = random.nextInt(DIRECTIONS.size)
        if (d == lastDirection) d = (d + 1 + random.nextInt(DIRECTIONS.size - 1)) % DIRECTIONS.size
        lastDirection = d
        val size = random.between(0.7f, 1.1f)
        look(now, DIRECTIONS[d].first * size, DIRECTIONS[d].second * size, random.nextLong(1_300, 2_900))
    }

    private fun look(now: Long, x: Float, y: Float, lengthMs: Long) {
        lookX = x; lookY = y; lookEnd = now + lengthMs
    }

    private fun endLook() { lookX = 0f; lookY = 0f; lookEnd = 0L }

    private fun ease(dtMs: Float, tauMs: Float) = 1f - exp(-dtMs / tauMs)

    private fun Random.between(a: Float, b: Float) = a + nextFloat() * (b - a)

    private companion object {
        val DIRECTIONS = listOf(-46f to 0f, 46f to 0f, -38f to -20f, 38f to -20f, -34f to 16f, 34f to 16f, 0f to -24f)
    }
}
