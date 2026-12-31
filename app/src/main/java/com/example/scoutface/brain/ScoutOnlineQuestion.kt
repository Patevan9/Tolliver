package com.example.scoutface.brain

/** Asking whether he is online. The phone's own connection answers, never a brain: it cannot check. */
object ScoutOnlineQuestion {
    private const val LEAD = "(?:(?:hey|hi|ok|okay|so|and|but|please|um|uh|wait|no|well|then|i asked|i said|[a-z]+) ){0,3}?"
    private const val STATE = "(?:online|offline|on line|off line|connected|disconnected|on (?:the |a )?(?:internet|web|wifi|wi-fi|network)|(?:in|on) (?:airplane|flight) mode)"
    private const val TO = "(?: (?:to|with) (?:the |a |my |our )?(?:internet|web|wifi|wi-fi|network|net))?"
    private const val TAIL = "(?: (?:right now|now|currently|at the moment|today|still|yet|again|or not|or (?:online|offline)))*"

    private val ASKS = Regex(
        "^$LEAD(?:" +
            "(?:are|aren't) (?:you|we) (?:still |currently |really |even |actually )?$STATE$TO|" +
            "is (?:the |my |our |your )?(?:internet|wifi|wi-fi|phone) (?:on|working|connected|online|offline)|" +
            "do (?:you|we|i) have (?:the |an |a |any )?(?:internet|wifi|wi-fi)(?: (?:access|connection))?|" +
            "is there (?:any |an )?internet" +
        ")$TAIL$"
    )

    fun matches(text: String): Boolean =
        ASKS.matches(text.lowercase().replace("\u2019", "'").replace("?", "").trim())

    /** Words that make his connection matter to an answer, like "so you don't need the internet". */
    fun mentions(text: String): Boolean =
        Regex("\\b(?:online|offline|internet|wifi|wi-fi|airplane mode|flight mode)\\b").containsMatchIn(text.lowercase())

    /** No "yes" or "no", so the same words fit "are you online" and "are you offline". */
    fun answer(internetWorks: Boolean, cloudAiReady: Boolean): String = when {
        !internetWorks -> "I'm offline right now. I can still talk with you."
        cloudAiReady -> "I'm online right now."
        else -> "Your phone is online, but I'm using only my own offline brain."
    }
}
