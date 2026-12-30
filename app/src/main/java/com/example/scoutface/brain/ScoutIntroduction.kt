package com.example.scoutface.brain

/**
 * Whose face may be saved under a new name. He used to give the name to the next face he could
 * not place, at any later time, so one dim look at the user after "my wife's name is ..." saved
 * the user's own face as the wife's. From then on he could not tell the two apart.
 *
 * Now only somebody pointed out ("this is my wife ...") is waited for, only for a short time, and
 * a face is taken only when two clear looks agree and it does not resemble anyone he knows.
 */
class ScoutIntroduction {
    private var name: String? = null
    private var sinceMs = 0L
    private var lastLook: FloatArray? = null

    @Synchronized fun expect(newName: String, nowMs: Long) { name = newName; sinceMs = nowMs; lastLook = null }

    @Synchronized fun done() { name = null; lastLook = null }

    @Synchronized fun waitingFor(nowMs: Long): String? {
        if (name != null && nowMs - sinceMs > WAIT_MS) done()
        return name
    }

    /**
     * A look at somebody he does not recognize. [closestKnown] is how much they resemble the most
     * similar other person he knows. Returns the name once this face may be saved under it.
     */
    @Synchronized fun onStranger(look: FloatArray, closestKnown: Float, clear: Boolean, nowMs: Long): String? {
        val waiting = waitingFor(nowMs) ?: return null
        if (!clear || closestKnown >= RESEMBLES) return null
        val before = lastLook
        lastLook = look
        if (before == null || before.size != look.size) return null
        var alike = 0f
        for (i in look.indices) alike += look[i] * before[i]
        if (alike < ScoutFaceMatch.SAME_PERSON) return null
        done()
        return waiting
    }

    companion object {
        const val WAIT_MS = 120_000L

        /** Too much like somebody he knows to be a new person. */
        const val RESEMBLES = 0.30f

        private val POINTING = Regex("\\b(?:this|that|here|that person|this person) (?:is|are)\\b|\\b(?:meet|say (?:hi|hello) to)\\b")

        /** "This is my wife Ann" shows him somebody. "My wife's name is Ann" only tells him about her. */
        fun pointsAtSomebody(q: String): Boolean = POINTING.containsMatchIn(q.lowercase())
    }
}
