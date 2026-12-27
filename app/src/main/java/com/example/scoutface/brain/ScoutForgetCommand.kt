package com.example.scoutface.brain

/**
 * Decides whether an utterance is a genuine "forget <name>" command.
 *
 * Forgetting a person deletes their saved face, so a false match is real data
 * loss. The old check matched "forget <word>" anywhere, which meant "don't
 * forget Diana's birthday" erased Diana. The whole utterance must now be the
 * command: an optional lead-in, "forget", one name, and an optional polite ending.
 * Anything else ("don't forget...", "did you forget...", "forget Diana's
 * birthday") is left for the rest of the pipeline.
 */
object ScoutForgetCommand {

    private const val POLITE = """(?:please|now|okay|ok|right now|for me)"""

    // Lead-ins that keep this a direct request. "[a-z]+" is the companion's own
    // name being addressed ("tolliver forget diana"); NOT_A_NAME_LEAD below
    // rejects ordinary words in that slot ("never forget diana").
    private val COMMAND = Regex(
        """^(?:(?:hey|okay|ok)\s+)?(?:([a-z]+)\s+)?(?:please\s+)?""" +
            """(?:(?:can|could|would|will) you\s+(?:please\s+)?|i (?:want|need) you to\s+|you (?:can|should)\s+)?""" +
            """(?:please\s+)?forget\s+(?:about\s+)?([a-z]+)(?:\s+$POLITE)*$"""
    )

    private val NOT_A_NAME_LEAD = setOf(
        "i", "we", "you", "they", "he", "she", "it", "never", "not", "dont", "don't", "cant",
        "can't", "cannot", "wont", "won't", "didnt", "didn't", "doesnt", "doesn't", "did", "do",
        "does", "to", "always", "often", "sometimes", "might", "may", "could", "would", "should",
        "will", "ill", "i'll", "you'll", "lets", "let's", "why", "how", "when", "who", "what",
        "people", "if", "and", "but", "or", "almost", "just"
    )

    private val NOT_A_TARGET = setOf(
        "scout", "tolliver", "patevan", "me", "you", "it", "this", "that", "him", "her", "them",
        "us", "my", "your", "our", "his", "their", "the", "a", "an", "to", "about", "i",
        "what", "who", "how", "when", "where", "why", "if", "everything", "nothing",
        "something", "anything", "everyone", "everybody", "someone", "please", "now", "okay", "ok"
    )

    /** Returns the lowercase name to forget, or null when this isn't that command. */
    fun parse(utterance: String, companionName: String? = null): String? {
        val s = utterance.lowercase()
            .replace('\u2019', '\'')
            .replace(Regex("""[.,!]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (s.contains('?')) return null
        val m = COMMAND.find(s) ?: return null
        val lead = m.groupValues[1]
        val target = m.groupValues[2]
        if (lead in NOT_A_NAME_LEAD) return null
        if (target in NOT_A_TARGET || target == companionName?.lowercase()) return null
        return target
    }
}
