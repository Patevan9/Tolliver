package com.example.scoutface.brain

/**
 * How alike two faces must be, for the AuraFace model. These numbers belong to that model:
 * a different one needs new numbers, and faces saved by another model cannot be compared.
 *
 * Measured on 812 public photos of 220 people, cropped the way the app crops faces:
 * at 0.40, the right person matched 96% of the time and strangers 6 times in a million
 * comparisons; at 0.45 no strangers matched. The previous model, at its own setting,
 * managed 31% and 3,440 in a million.
 */
object ScoutFaceMatch {
    /** Enough to recognize someone. */
    const val SAME_PERSON = 0.40f

    /** The second face in view: a little looser, as before. */
    const val SECOND_PERSON = 0.38f

    /** Sure enough to say a name out loud or learn a new picture of them. */
    const val SURE = 0.50f

    /** Not sure alone, but enough when two looks in a row agree. See ScoutWhoIsHere. */
    const val LIKELY = 0.45f

    private const val NORMAL_GAP_MS = 2_000L
    private const val LONGEST_GAP_MS = 6_000L

    /** Time between looks at who is there. Slower phones look less often, to save battery. */
    fun gapMs(lastRunMs: Long): Long = (lastRunMs * 10).coerceIn(NORMAL_GAP_MS, LONGEST_GAP_MS)

    /** How long a recognized name stays current: until the next look should have finished. */
    fun freshForMs(lastRunMs: Long): Long = gapMs(lastRunMs) + maxOf(200L, lastRunMs * 2)
}
