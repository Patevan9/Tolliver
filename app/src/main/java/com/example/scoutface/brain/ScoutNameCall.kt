package com.example.scoutface.brain

/** Hearing his name called, including the ways speech recognition commonly gets it wrong. */
object ScoutNameCall {
    /** How long he waits for the rest after hearing only his name. */
    const val WAIT_FOR_REST_MS = 15_000L

    /** He answers this long after the voice stops. Starting to speak adds about 0.2 s. */
    const val ANSWER_AFTER_MS = 1_300L

    /** A second call this soon after his answer gets no second answer. */
    const val ANSWER_GAP_MS = 4_000L

    /** How often to look again while somebody might still be talking, and when to stop looking. */
    const val LOOK_AGAIN_MS = 400L
    private const val LOOK_AGAIN_LIMIT_MS = 4_000L

    // The phone itself may already have waited in silence. Anything longer is not from this call.
    private const val OLDEST_CALL_MS = 8_000L

    val ANSWERS = listOf("Yes?", "I'm listening.")

    enum class Next { ANSWER, LOOK_AGAIN, LISTEN }

    /** [voiceHeardMs] is 0 when the phone never reports loudness: then wait the full time. */
    fun answerDelayMs(nowMs: Long, voiceHeardMs: Long): Long {
        val quietMs = nowMs - voiceHeardMs
        return if (quietMs in 0..OLDEST_CALL_MS) (ANSWER_AFTER_MS - quietMs).coerceAtLeast(0L) else ANSWER_AFTER_MS
    }

    /**
     * What to do once the wait is over. LISTEN means a question has begun: say nothing.
     * Some phones report speech as soon as the microphone opens, so when loudness is known to
     * work (it noticed the call itself), a voice since the call is needed too.
     */
    fun next(hearingSomething: Boolean, sinceVoiceMs: Long, sinceCallMs: Long): Next = when {
        hearingSomething && (sinceVoiceMs < sinceCallMs || sinceVoiceMs - sinceCallMs > OLDEST_CALL_MS) -> Next.LISTEN
        sinceVoiceMs in 0 until LOOK_AGAIN_MS && sinceCallMs < LOOK_AGAIN_LIMIT_MS -> Next.LOOK_AGAIN
        else -> Next.ANSWER
    }

    /**
     * The same choice while the turn is still open and the early guess is only his name. The voice
     * must have been quiet for the full wait. Without loudness there is no telling, so he waits
     * for the turn to end.
     */
    fun nextWhileOpen(sinceVoiceMs: Long, sinceCallMs: Long): Next = when {
        sinceVoiceMs < 0 || sinceVoiceMs - sinceCallMs > OLDEST_CALL_MS -> Next.LISTEN
        sinceVoiceMs >= ANSWER_AFTER_MS -> Next.ANSWER
        sinceCallMs < LOOK_AGAIN_LIMIT_MS -> Next.LOOK_AGAIN
        else -> Next.LISTEN
    }

    /** The microphone picked up his own answer, or the end of it. Both texts are normalized. */
    fun isOwnAnswer(heard: String, answer: String): Boolean =
        heard.isNotBlank() && answer.isNotBlank() && " $answer".endsWith(" $heard")

    /** [heard] is the best guess first, then the phone's other guesses, all normalized. */
    fun hearsName(heard: List<String>, name: String): Boolean =
        heard.isNotEmpty() && (FuzzyNameMatcher.matchesName(heard[0], name) || heard.any { matchesClosely(it, name) })

    /** Somebody said his name and stopped, like "Tolliver..." before the question. */
    fun isOnlyName(heard: List<String>, name: String): Boolean {
        val best = heard.firstOrNull()?.split(" ")?.filter { it.isNotBlank() }.orEmpty()
        if (best.isEmpty()) return false
        if (best.size > 1 && isNameRepeated(best, name)) return true
        if (best.size > 2) return false
        return (best.size == 1 && FuzzyNameMatcher.matchesName(best[0], name)) ||
            heard.any { FuzzyNameMatcher.isAlmostExactly(it.replace(" ", ""), name) }
    }

    // "Tolliver, Tolliver!", also when each one is split in two.
    private fun isNameRepeated(words: List<String>, name: String): Boolean =
        words.all { FuzzyNameMatcher.matchesName(it, name) } ||
            (words.size % 2 == 0 && words.chunked(2).all { FuzzyNameMatcher.isAlmostExactly(it.joinToString(""), name) })

    // Also his name split in two, like "to liver".
    internal fun matchesClosely(text: String, name: String): Boolean {
        val words = text.split(" ").filter { it.isNotBlank() }
        return words.any { FuzzyNameMatcher.isAlmostExactly(it, name) } ||
            words.zipWithNext().any { (a, b) -> FuzzyNameMatcher.isAlmostExactly(a + b, name) }
    }
}
