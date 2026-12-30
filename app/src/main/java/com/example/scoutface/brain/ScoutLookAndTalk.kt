package com.example.scoutface.brain

/**
 * Somebody who looks at him and talks is talking to him, name or not. The phone's speech service
 * often drops his name while the question itself arrives, and drops a bare call altogether.
 * Looking alone is not enough: when his camera can see that the mouth stays still, the voice is
 * somebody else's or the television's. Knows only faces, mouth movement and loudness, never who it is.
 */
class ScoutLookAndTalk {
    enum class Verdict { CALL, NO_VOICE, NOT_LOOKING, TOO_SHORT, TOO_LONG, WEAK, WAIT }

    private var lookStartMs = 0L
    private var lookLastMs = -NEVER
    private var motion: Float? = null
    private var motionMs = -NEVER
    private var lastTalkMs = -NEVER

    private var turnStartMs = 0L
    private val levels = ArrayDeque<Float>()
    private var voiceStartMs = 0L
    private var peak = 0f
    private var lookedInTurn = false
    private var turnMotion: Float? = null
    private var softMotion = 0f // whether or not a voice stood out
    private var phoneHeardTalk = false
    private var unanswered = 0
    private var lastCallMs = -NEVER

    /** When a voice was last clearly louder than the room. 0 if never. */
    @get:Synchronized var lastVoiceMs = 0L
        private set

    /** A voice stood out from the room in this listening turn. */
    val heardVoice: Boolean @Synchronized get() = voiceStartMs != 0L

    /** Loudness of the room and the loudest voice in this turn, for the diagnostic report. */
    val roomLevel: Float @Synchronized get() = floor() ?: 0f
    val peakLevel: Float @Synchronized get() = peak

    /** Every camera picture. [mouthMotion] is about the same face, null when it cannot be measured. */
    @Synchronized fun onFace(looking: Boolean, mouthMotion: Float?, nowMs: Long) {
        if (looking) {
            if (nowMs - lookLastMs > LOOK_GAP_MS) lookStartMs = nowMs
            lookLastMs = nowMs
            motion = mouthMotion
            motionMs = nowMs
            softMotion = maxOf(softMotion, mouthMotion ?: 0f)
            if (nowMs - lastTalkMs <= MOUTH_RECENT_MS) noteMouth()
        }
    }

    @Synchronized fun startTurn(nowMs: Long) {
        turnStartMs = nowMs
        voiceStartMs = 0L
        peak = 0f
        lookedInTurn = false
        turnMotion = null
        softMotion = 0f
        lastTalkMs = -NEVER
        phoneHeardTalk = false
    }

    /** The phone says somebody began to talk. It says so for room noise too. */
    @Synchronized fun onPhoneHeardTalk(nowMs: Long) {
        phoneHeardTalk = true
        if (isLooking(nowMs)) lookedInTurn = true
    }

    @Synchronized fun onLoudness(db: Float, nowMs: Long) {
        if (nowMs - turnStartMs < SETTLE_MS) return // the first readings of a turn are not real
        val room = floor()
        levels.addLast(db)
        if (levels.size > LEVELS) levels.removeFirst()
        if (room == null || db < room + VOICE_ABOVE_ROOM_DB) return
        // A click or cough earlier in the turn is not part of this.
        if (voiceStartMs == 0L || nowMs - lastVoiceMs > NEW_TALK_MS) { voiceStartMs = nowMs; peak = db }
        lastVoiceMs = nowMs
        peak = maxOf(peak, db)
        onTalk(nowMs)
    }

    /** Somebody is talking right now, by loudness or because the phone is making out words. */
    @Synchronized fun onTalk(nowMs: Long) {
        if (isLooking(nowMs)) lookedInTurn = true
        lastTalkMs = nowMs
        if (nowMs - motionMs <= MOUTH_RECENT_MS) noteMouth()
    }

    private fun noteMouth() { motion?.let { turnMotion = maxOf(turnMotion ?: 0f, it) } }

    private val mouthMoved get() = (turnMotion ?: 0f) >= ScoutSpeakerFocus.MIN_MOTION
    /** Seen during the talking, and it did not move. Not the same as not seen. */
    private val mouthStill get() = turnMotion.let { it != null && it < STILL }

    @Synchronized fun isLooking(nowMs: Long): Boolean =
        nowMs - lookLastMs <= LOOK_RECENT_MS && lookLastMs - lookStartMs >= LOOK_MS

    /** Finished words without his name, from nobody he was talking with. Are they for him? */
    @Synchronized fun isForHim(words: String, nowMs: Long): Boolean {
        val looked = lookedInTurn || isLooking(nowMs)
        // The television can talk while somebody looks at him, but it does not move their mouth.
        return looked && !mouthStill && (mouthMoved || soundsLikeRequest(words))
    }

    /** Whoever looks at him was not the one talking. */
    val someoneElseTalked: Boolean @Synchronized get() = mouthStill

    /** One misheard word, like "Oliver". */
    @Synchronized fun isWordForHim(nowMs: Long): Boolean = (lookedInTurn || isLooking(nowMs)) && !mouthStill

    /**
     * Something short was said and then nothing. [guessedWords] is how many words the phone has
     * made out so far; with none it gets more time to come up with some.
     */
    @Synchronized fun shortCall(nowMs: Long, guessedWords: Int, turnEnded: Boolean): Verdict {
        if (nowMs - lastCallMs > FORGIVE_MS) unanswered = 0
        if (guessedWords > 1) return Verdict.TOO_LONG
        if (voiceStartMs == 0L) {
            // Too soft to stand out, but the mouth moved while the phone heard talking.
            if (!turnEnded || !phoneHeardTalk) return Verdict.NO_VOICE
            if (!lookedInTurn) return Verdict.NOT_LOOKING
            return if (softMotion >= ScoutSpeakerFocus.MIN_MOTION && unanswered < MAX_UNANSWERED) Verdict.CALL else Verdict.WEAK
        }
        val spokeMs = lastVoiceMs - voiceStartMs
        if (spokeMs > LONGEST_CALL_MS) return Verdict.TOO_LONG
        if (!lookedInTurn) return Verdict.NOT_LOOKING
        if (!turnEnded && nowMs - lastVoiceMs < (if (guessedWords == 1) ScoutNameCall.ANSWER_AFTER_MS else NO_WORDS_WAIT_MS))
            return Verdict.WAIT
        if (spokeMs < SHORTEST_CALL_MS) return Verdict.TOO_SHORT
        val loud = peak - (floor() ?: peak) >= CLEARLY_LOUD_DB
        val sure = !mouthStill &&
            if (unanswered >= MAX_UNANSWERED) loud && mouthMoved else loud || mouthMoved || guessedWords == 1
        return if (sure) Verdict.CALL else Verdict.WEAK
    }

    /** He said "Yes?" to a [shortCall]. If nobody ever says more, it was probably only noise. */
    @Synchronized fun onAnswered(nowMs: Long) { unanswered++; lastCallMs = nowMs }

    /** Somebody did say something to him. */
    @Synchronized fun onRealTurn() { unanswered = 0 }

    /** Most mouth movement during the talking, for the diagnostic report. Null when not seen. */
    val mouthLevel: Float? @Synchronized get() = turnMotion

    // Most of the time nobody talks, so the quieter readings are the room.
    private fun floor(): Float? =
        if (levels.size < MIN_LEVELS) null else levels.sorted()[levels.size / 4]

    companion object {
        private const val NEVER = 1_000_000L
        const val LOOK_MS = 700L
        /** A blink or a missed picture does not count as looking away. */
        private const val LOOK_GAP_MS = 700L
        private const val LOOK_RECENT_MS = 1_200L
        private const val MOUTH_RECENT_MS = 500L
        /** Well under [ScoutSpeakerFocus.MIN_MOTION]: in between, he cannot be sure and does not hold back. */
        private const val STILL = 0.005f
        private const val SETTLE_MS = 300L
        private const val LEVELS = 150
        private const val MIN_LEVELS = 8
        private const val VOICE_ABOVE_ROOM_DB = 3f
        private const val CLEARLY_LOUD_DB = 5f
        private const val SHORTEST_CALL_MS = 150L
        private const val LONGEST_CALL_MS = 1_800L
        private const val NEW_TALK_MS = 1_000L
        const val NO_WORDS_WAIT_MS = 2_000L
        private const val MAX_UNANSWERED = 3
        private const val FORGIVE_MS = 180_000L

        private val REQUEST_STARTS = setOf(
            "what", "whats", "where", "wheres", "who", "whos", "whose", "when", "whens", "why", "how", "hows", "which",
            "is", "are", "am", "do", "does", "did", "can", "could", "will", "would", "should", "have",
            "tell", "show", "remember", "remind", "read", "sing", "play", "give", "explain", "help", "describe",
            "open", "stop", "repeat", "say", "look", "please", "hello", "hi", "hey"
        )

        fun soundsLikeRequest(words: String): Boolean =
            words.replace("'", "").trim().substringBefore(' ') in REQUEST_STARTS
    }
}
