package com.example.scoutface.brain

/**
 * Decides what a call was, from loudness and the words the built-in name listener notices, one
 * [CHUNK_MS] piece of sound at a time. Used while he waits to be called, because the phone's own
 * speech service often drops his name. No text of what people say ever exists here.
 */
class ScoutEars {
    enum class Heard {
        NOTHING,
        /** His name, just now. Whether a question follows is not known yet. */
        NAME,
        /** His name and then quiet. */
        NAME_ALONE,
        /** His name with other words, now finished. */
        QUESTION,
        /** A greeting on its own or with his name. See [greeting]. */
        GREETING,
        /** Somebody spoke and stopped, without his name. */
        TALK
    }

    var greeting = ""
        private set
    var isVoice = false
        private set

    /**
     * Nobody has spoken for a moment. The listener's search has to be started over while this is
     * true: left alone through a quiet spell, it misses the next word, which is usually his name.
     */
    val isResting: Boolean get() = nowMs - quietSinceMs >= RESTING_MS

    private var quietSinceMs = -RESTING_MS
    private var nowMs = 0L
    private val recent = ArrayDeque<Float>()
    private var startedMs = -1L
    private var lastVoiceMs = -1L
    private var voicedMs = 0L
    private var nameMs = -1L
    private var greetMs = -1L
    private var names = 0
    private var voicedAfter = 0L
    private var peak = 0f

    /** How long ago the current talking began, with a little lead-in. */
    fun soundToKeepMs(): Long = if (startedMs < 0) 0L else nowMs - startedMs + LEAD_IN_MS

    fun onChunk(loudness: Float, word: String?): Heard {
        nowMs += CHUNK_MS
        val floor = recent.minOrNull() ?: loudness
        // While somebody talks, much quieter talk in the background does not count.
        isVoice = loudness > maxOf(QUIETEST_VOICE, floor * ABOVE_FLOOR, peak * OF_SPEAKER)
        if (isVoice) peak = maxOf(peak, loudness)
        recent.addLast(loudness)
        if (recent.size > FLOOR_CHUNKS) recent.removeFirst()
        if (isVoice) {
            quietSinceMs = nowMs
            if (startedMs < 0) startedMs = nowMs
            lastVoiceMs = nowMs
            voicedMs += CHUNK_MS
            if (nameMs >= 0 || greetMs >= 0) voicedAfter += CHUNK_MS
        }

        if (word != null) {
            if (startedMs < 0) startedMs = maxOf(0L, nowMs - 1_000L)
            if (lastVoiceMs < 0) lastVoiceMs = nowMs - HEARD_LATE_MS
            val hello = GREETINGS[word]
            if (hello == null) {
                names++
                nameMs = nowMs
                voicedAfter = 0L
                return Heard.NAME
            }
            if (nameMs < 0 && voicedMs <= GREETING_MAX_MS) {
                greeting = hello
                greetMs = nowMs
                voicedAfter = 0L
            }
        }

        if (startedMs < 0) return Heard.NOTHING
        val quietMs = nowMs - lastVoiceMs
        val tooLong = nowMs - startedMs >= LONGEST_MS
        // His name is noticed about half a second late, so by then a short question can be over.
        // How long they spoke tells it apart from the name alone.
        val callMs = names * NAME_MS + (if (greetMs >= 0) GREETING_MS else 0L) + SPARE_MS
        val moreWords = voicedAfter >= MORE_WORDS_MS || (names > 0 && voicedMs >= callMs)
        return when {
            nameMs >= 0 && moreWords ->
                if (quietMs >= END_OF_TALK_MS || nowMs - nameMs >= LONGEST_MS) finish(Heard.QUESTION) else Heard.NOTHING
            nameMs >= 0 && greetMs >= 0 -> if (quietMs >= END_OF_TALK_MS) finish(Heard.GREETING) else Heard.NOTHING
            nameMs >= 0 -> if (quietMs >= ScoutNameCall.ANSWER_AFTER_MS) finish(Heard.NAME_ALONE) else Heard.NOTHING
            greetMs >= 0 && !moreWords -> if (quietMs >= END_OF_TALK_MS) finish(Heard.GREETING) else Heard.NOTHING
            quietMs >= END_OF_TALK_MS || tooLong ->
                finish(if (voicedMs >= SHORTEST_TALK_MS && !tooLong) Heard.TALK else Heard.NOTHING)
            else -> Heard.NOTHING
        }
    }

    private fun finish(heard: Heard): Heard {
        startedMs = -1L; lastVoiceMs = -1L; voicedMs = 0L
        nameMs = -1L; greetMs = -1L; names = 0; voicedAfter = 0L; peak = 0f
        return heard
    }

    companion object {
        const val CHUNK_MS = 100L
        const val LONGEST_MS = 8_000L
        private const val LEAD_IN_MS = 400L
        private const val HEARD_LATE_MS = 400L
        private const val RESTING_MS = 800L
        private const val END_OF_TALK_MS = 900L
        private const val MORE_WORDS_MS = 300L
        private const val NAME_MS = 700L
        private const val GREETING_MS = 600L
        private const val SPARE_MS = 100L
        private const val GREETING_MAX_MS = 1_500L
        private const val SHORTEST_TALK_MS = 300L
        private const val QUIETEST_VOICE = 90f // of 32768
        private const val ABOVE_FLOOR = 2.5f
        private const val OF_SPEAKER = 0.15f
        private const val FLOOR_CHUNKS = 30

        /** The only name the listener has been measured with. Others keep the phone's own listening. */
        fun knows(name: String): Boolean = TextNormalizer.normalizeUtterance(name) == "tolliver"

        /** What the listener writes down for a greeting, and the words his greetings code expects. */
        val GREETINGS = mapOf(
            "HELLO" to "hello", "HULLO" to "hello", "HALLO" to "hello",
            "GOODMORNING" to "good morning", "GOODNIGHT" to "good night",
            "GOODBYE" to "goodbye", "THANKYOU" to "thank you", "WELCOMEBACK" to "welcome back"
        )

        /** His name the ways the listener spells it, and the greetings, in the pieces its model knows. */
        val WORDS = listOf(
            "▁TO LL I VER", "▁T UL LI VER", "▁PO LL I VER", "▁PO LI VER", "▁TO LI VER", "▁P UL LI VER",
            "▁HE LL O", "▁HU LL O", "▁HA LL O", "▁GOOD ▁MORNING", "▁GOOD ▁NIGHT", "▁GOOD B Y E",
            "▁GOOD ▁BY E", "▁THAN K ▁YOU", "▁WE L C OM E ▁BACK"
        )

        /** "GOOD BYE" and "▁GOOD ▁BY E" both become "GOODBYE". */
        fun plain(word: String): String = word.replace("▁", "").replace(" ", "").uppercase()
    }
}
