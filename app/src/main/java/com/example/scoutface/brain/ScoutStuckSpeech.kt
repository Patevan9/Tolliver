package com.example.scoutface.brain

/**
 * Decides when speech has really hung, as opposed to simply being a long answer. Calling a
 * long answer hung stops his mouth and opens the microphone while he is still talking.
 */
object ScoutStuckSpeech {
    fun isStuck(startedMs: Long, nowMs: Long, engineStillSpeaking: Boolean, normalMaxMs: Long, absoluteMaxMs: Long): Boolean {
        if (startedMs <= 0L) return false
        val spokenFor = nowMs - startedMs
        return spokenFor > absoluteMaxMs || (spokenFor > normalMaxMs && !engineStillSpeaking)
    }
}
