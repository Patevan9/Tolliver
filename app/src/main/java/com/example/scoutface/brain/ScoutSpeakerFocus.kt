package com.example.scoutface.brain

import kotlin.math.abs

/**
 * Picks which visible face to look at: the person who is talking, as best a
 * front camera and one microphone can tell.
 *
 * With one face there is nothing to decide. With several, the talker is the face
 * whose mouth is moving while the microphone hears a voice. Without clear evidence
 * the eyes stay where they are rather than darting around, and with nobody chosen
 * yet they go to the nearest (largest) face.
 *
 * This only steers the eyes. It never identifies anyone and stores nothing beyond
 * about a second of mouth measurements. Not thread-safe: call from one thread.
 */
class ScoutSpeakerFocus {

    /**
     * @param trackingId the detector's id for this face across frames, if it has one
     * @param area       face size, any consistent unit
     * @param mouthOpen  nose-to-lower-lip distance / face height, or null if not measurable
     */
    data class Face(val trackingId: Int?, val area: Float, val mouthOpen: Float?)

    private class Sample(val atMs: Long, val value: Float)

    private val history = HashMap<Int, ArrayDeque<Sample>>()
    private var focusId: Int? = null
    private var lastEvidenceMs = 0L
    private var challengerId: Int? = null
    private var challengerSinceMs = 0L

    /**
     * Index into [faces] of the face to look at, or -1 if there are none.
     *
     * @param voiceHeard the microphone is picking up a voice right now
     * @param replying   he is answering; keep looking at whoever he is answering
     */
    fun choose(faces: List<Face>, nowMs: Long, voiceHeard: Boolean, replying: Boolean = false): Int {
        if (faces.isEmpty()) return -1
        record(faces, nowMs)

        val largest = faces.indices.maxByOrNull { faces[it].area } ?: 0
        val current = faces.indexOfFirst { it.trackingId != null && it.trackingId == focusId }

        if (faces.size == 1) {
            focusOn(faces[0].trackingId)
            return 0
        }

        if (!replying && voiceHeard) {
            val talker = clearTalker(faces)
            if (talker >= 0) {
                val id = faces[talker].trackingId
                if (id == focusId || current < 0) {
                    focusOn(id)
                    lastEvidenceMs = nowMs
                    return talker
                }
                if (challengerId != id) {
                    challengerId = id
                    challengerSinceMs = nowMs
                }
                if (nowMs - challengerSinceMs >= SWITCH_CONFIRM_MS) {
                    focusOn(id)
                    lastEvidenceMs = nowMs
                    return talker
                }
            } else {
                challengerId = null
            }
        }

        if (current >= 0) {
            val recentlyTalking = nowMs - lastEvidenceMs < HOLD_AFTER_TALKING_MS
            if (replying || recentlyTalking || faces[largest].area < faces[current].area * MUCH_CLOSER) {
                return current
            }
        }
        focusOn(faces[largest].trackingId)
        return largest
    }

    /** How much the mouth of the face he is looking at moves. Null when it cannot be seen well enough. */
    fun focusMouthMotion(): Float? =
        if ((focusId?.let { history[it]?.size } ?: 0) < MIN_SAMPLES) null else mouthMotion(focusId)

    fun reset() {
        history.clear()
        focusOn(null)
        lastEvidenceMs = 0L
    }

    private fun focusOn(id: Int?) {
        focusId = id
        challengerId = null
    }

    private fun record(faces: List<Face>, nowMs: Long) {
        for (f in faces) {
            val id = f.trackingId ?: continue
            val m = f.mouthOpen ?: continue
            history.getOrPut(id) { ArrayDeque() }.addLast(Sample(nowMs, m))
        }
        val it = history.values.iterator()
        while (it.hasNext()) {
            val q = it.next()
            while (q.isNotEmpty() && nowMs - q.first().atMs > WINDOW_MS) q.removeFirst()
            if (q.isEmpty()) it.remove()
        }
    }

    /** Average frame-to-frame mouth change; 0 until there are enough samples. */
    private fun mouthMotion(id: Int?): Float {
        val q = history[id ?: return 0f] ?: return 0f
        if (q.size < MIN_SAMPLES) return 0f
        var total = 0f
        for (i in 1 until q.size) total += abs(q[i].value - q[i - 1].value)
        return total / (q.size - 1)
    }

    private fun clearTalker(faces: List<Face>): Int {
        val motion = faces.map { mouthMotion(it.trackingId) }
        val best = motion.indices.maxByOrNull { motion[it] } ?: return -1
        val runnerUp = motion.filterIndexed { i, _ -> i != best }.maxOrNull() ?: 0f
        return if (motion[best] >= MIN_MOTION && motion[best] >= runnerUp * CLEAR_LEAD) best else -1
    }

    companion object {
        const val WINDOW_MS = 1_200L
        const val MIN_SAMPLES = 4
        /** Below this, mouth change is detector jitter, not speech. */
        const val MIN_MOTION = 0.012f
        /** The talker's mouth must move this much more than anyone else's. */
        const val CLEAR_LEAD = 1.5f
        const val SWITCH_CONFIRM_MS = 300L
        const val HOLD_AFTER_TALKING_MS = 6_000L
        /** With nobody talking, someone must be this much closer to draw the eyes away. */
        const val MUCH_CLOSER = 1.4f
    }
}
