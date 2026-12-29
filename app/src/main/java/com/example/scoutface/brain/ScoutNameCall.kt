package com.example.scoutface.brain

/** Hearing his name called, including the ways speech recognition commonly gets it wrong. */
object ScoutNameCall {
    /** How long he waits for the rest after hearing only his name. */
    const val WAIT_FOR_REST_MS = 15_000L

    /** [heard] is the best guess first, then the phone's other guesses, all normalized. */
    fun hearsName(heard: List<String>, name: String): Boolean =
        heard.isNotEmpty() && (FuzzyNameMatcher.matchesName(heard[0], name) || heard.any { matchesClosely(it, name) })

    /** Somebody said his name and stopped, like "Tolliver..." before the question. */
    fun isOnlyName(heard: List<String>, name: String): Boolean {
        val best = heard.firstOrNull()?.split(" ")?.filter { it.isNotBlank() }.orEmpty()
        if (best.isEmpty() || best.size > 2) return false
        return (best.size == 1 && FuzzyNameMatcher.matchesName(best[0], name)) ||
            heard.any { FuzzyNameMatcher.isAlmostExactly(it.replace(" ", ""), name) }
    }

    // Also his name split in two, like "to liver".
    private fun matchesClosely(text: String, name: String): Boolean {
        val words = text.split(" ").filter { it.isNotBlank() }
        return words.any { FuzzyNameMatcher.isAlmostExactly(it, name) } ||
            words.zipWithNext().any { (a, b) -> FuzzyNameMatcher.isAlmostExactly(a + b, name) }
    }
}
