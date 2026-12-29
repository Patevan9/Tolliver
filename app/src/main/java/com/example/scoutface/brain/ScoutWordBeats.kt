package com.example.scoutface.brain

/**
 * Keeps his mouth going for as long as he is really talking. The voice engine says when a
 * word starts, never how long it lasts, and some engines report a whole phrase at once or go
 * quiet before the end.
 */
class ScoutWordBeats {
    private var beatsLeft = 0
    private var sinceBeatMs = 0f

    /** The engine began a word or phrase of this many characters. */
    fun onWord(chars: Int) {
        beatsLeft = ((chars + 1) / CHARS_PER_BEAT).coerceIn(1, MAX_BEATS) - 1
        sinceBeatMs = 0f
    }

    /** True when the current word is long enough to need another mouth movement now. */
    fun update(dtMs: Float): Boolean {
        sinceBeatMs += dtMs
        if (beatsLeft == 0 || sinceBeatMs < BEAT_MS) return false
        beatsLeft--
        sinceBeatMs = 0f
        return true
    }

    /** He is still talking, but the engine has said nothing for longer than any normal pause. */
    val engineWentQuiet get() = beatsLeft == 0 && sinceBeatMs > QUIET_MS

    fun reset() { beatsLeft = 0; sinceBeatMs = 0f }

    companion object {
        /** Roughly one syllable at his normal speaking speed. */
        const val CHARS_PER_BEAT = 4
        const val BEAT_MS = 230f
        const val QUIET_MS = 1200f
        private const val MAX_BEATS = 60
    }
}
