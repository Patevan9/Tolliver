package com.example.scoutface.brain

/**
 * The family is the user's, never his. His small offline brain is given their names and, asked
 * "is he your son", says yes almost every time however the facts are worded, so the questions
 * that invite it are answered here and "my son" is corrected in whatever a brain says.
 */
object ScoutFamilyTalk {
    private const val CHILD = "son|daughter|child|children|kid|kids"
    private const val PET = "dog|cat|pet|pets|puppy|kitten"
    private const val PARTNER = "wife|husband|spouse"
    private const val ELDER = "mom|mother|dad|father|brother|sister|grandson|granddaughter|grandma|grandpa|grandmother|grandfather"
    private const val ANY = "$CHILD|$PET|$PARTNER|$ELDER"
    private const val START = "^(?:(?:no|not|hey|wait|actually|well|but|so|and|tolliver) )*"

    private val HE_IS_MINE = Regex("$START(?:he|she|it|that|this|they|([a-z]+)) (?:is|are) my ($ANY)(?: (?:not yours|not your (?:$ANY)|too|you know))?$")
    private val IS_X_YOURS = Regex("$START(?:is|are) ([a-z]+) your ($ANY)$")
    private val DO_YOU_HAVE = Regex("${START}do you have (?:a |an |any |your own )*($ANY|family)(?: of your own)?$")
    private val WHO_IS_YOUR_FAMILY = Regex("${START}(?:who is|who are|tell me)(?: in| about)? your family$")

    /**
     * The answer to [q] (normalized), or null when it is not about whose family this is.
     * [relationOf] gives "son" for the name of the user's son; [nameOf] the other way round.
     */
    fun answer(q: String, lastSaid: String, relationOf: (String) -> String?, nameOf: (String) -> String?): String? {
        HE_IS_MINE.find(q)?.let { m ->
            val relation = m.groupValues[2]
            val claimed = Regex("\\bmy (?:\\w+ )?$relation\\b").containsMatchIn(lastSaid)
            val known = nameOf(relation)
            val spokenOf = known != null && Regex("\\b${Regex.escape(known.lowercase())}\\b").containsMatchIn(lastSaid)
            val named = m.groupValues[1]
            // Only a reply to something he just said. Anything else may be teaching him somebody new.
            if (!claimed && !spokenOf) return null
            if (named.isNotEmpty() && !named.equals(known, ignoreCase = true)) return null
            val who = known?.let { display(it) } ?: "They"
            val be = if (known == null) "are" else "is"
            return if (claimed) "You're right, I'm sorry. $who $be your $relation, not mine." else "Yes, $who is your $relation."
        }
        IS_X_YOURS.find(q)?.let { m ->
            val relation = relationOf(m.groupValues[1]) ?: return null
            return "No, ${display(m.groupValues[1])} is your $relation. I just get to enjoy the company."
        }
        DO_YOU_HAVE.find(q)?.let { m ->
            val what = m.groupValues[1]
            if (what == "family") return OWN_FAMILY
            val kind = listOf(CHILD, PET, PARTNER).firstOrNull { what in it.split("|") }
            val yours = when (kind) { CHILD -> "son"; PET -> "dog"; PARTNER -> "wife"; else -> null }
            val name = yours?.let(nameOf)
            return "No, not me." + if (name != null) " But you have ${display(name)}." else ""
        }
        return if (WHO_IS_YOUR_FAMILY.containsMatchIn(q)) OWN_FAMILY else null
    }

    private const val OWN_FAMILY = "I don't have a family of my own, but I'm glad to be around yours."

    private val MY_RELATIVE = Regex("\\b(my)( (?:own |only |dear |little |sweet |beloved |loving |beautiful |young |oldest |youngest )?(?:$ANY|family)\\b)", RegexOption.IGNORE_CASE)
    private val MADE_UP = Regex("\\b(?:story|joke|poem|song|rhyme|riddle|write|pretend|imagine|message|letter|card|say to|tell (?:him|her|them))\\b")

    /** [reply] with "my son" turned into "your son". Stories, and words put in someone's mouth, stay as they are. */
    fun yoursNotMine(question: String, reply: String): String {
        if (MADE_UP.containsMatchIn(question)) return reply
        return MY_RELATIVE.replace(reply) { m ->
            val quoted = reply.substring(0, m.range.first).count { it == '"' || it == '\u201c' || it == '\u201d' } % 2 == 1
            if (quoted) m.value else (if (m.groupValues[1][0] == 'M') "Your" else "your") + m.groupValues[2]
        }
    }

    private fun display(name: String) = name.trim().replaceFirstChar { it.uppercase() }
}
