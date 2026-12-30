package com.example.scoutface.brain

/** Asking what time it is right now, in the ways people say it. The clock answers, never a brain. */
object ScoutTimeQuestion {
    private const val LEAD = "(?:(?:hey|hi|ok|okay|so|and|please|um|uh|excuse me|do you know|can you tell me|could you tell me|" +
        "tell me|do you happen to know|i asked|i said|no|[a-z]+) ){0,3}?"
    private const val TAIL = "(?: (?:right now|now|please|exactly|currently|at the moment|here|again|today|there))*"

    // Whole sentences only: "what time is the school play" and "what time is it in Tokyo" are other questions.
    private val ASKS = Regex(
        "^$LEAD(?:" +
            "what time(?: is| is it| it is| is at| is this| do you have| do you got| have you got)?|" +
            "what is (?:the )?(?:current )?time(?: is it| it is)?|" +
            "(?:do you have|have you got|you got|got) the time|" +
            "the (?:current )?time|" +
            "how late is it|" +
            "what does the clock say" +
        ")$TAIL$"
    )

    fun matches(text: String): Boolean =
        ASKS.matches(text.lowercase().replace("what's", "what is").replace("whats", "what is").replace("?", "").trim())

    /** Words that make the current time matter to an answer, like "is it too late to call her". */
    fun mentionsTime(text: String): Boolean =
        text.split(" ").any { it in setOf("time", "clock", "late", "early", "hour", "hours", "tonight", "morning", "afternoon", "evening", "now") }
}
