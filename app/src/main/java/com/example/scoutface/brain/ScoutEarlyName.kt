package com.example.scoutface.brain

/**
 * His name in the phone's early guesses, while somebody is still talking. An unusual name can be
 * there and then be missing from the finished words, or the turn can end in "no match".
 * Only the name is taken from the guesses, never the question. One listening turn at a time.
 */
class ScoutEarlyName {
    /** The name was there almost letter for letter, even if a later guess dropped it. */
    var heardClearly = false
        private set

    /** When the guess became his name and nothing else. 0 when it is not. */
    var onlyNameSinceMs = 0L
        private set

    fun startTurn() {
        heardClearly = false
        onlyNameSinceMs = 0L
    }

    /** [guesses] best first, normalized. True when the guess has just become only his name. */
    fun onGuess(guesses: List<String>, name: String, nowMs: Long): Boolean {
        val heard = guesses.filter { it.isNotBlank() }
        if (heard.isEmpty()) return false
        if (heard.any { ScoutNameCall.matchesClosely(it, name) }) heardClearly = true
        if (!ScoutNameCall.isOnlyName(heard, name)) {
            onlyNameSinceMs = 0L
            return false
        }
        if (onlyNameSinceMs != 0L) return false
        onlyNameSinceMs = nowMs
        return true
    }

    /** The turn ended without words, but he was called. */
    fun wasCalled(): Boolean = heardClearly || onlyNameSinceMs != 0L
}
