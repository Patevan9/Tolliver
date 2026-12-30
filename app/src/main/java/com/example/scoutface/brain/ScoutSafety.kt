package com.example.scoutface.brain

import java.security.MessageDigest

/**
 * Safety checks that do not depend on an AI following its instructions. They run on the phone,
 * before a question reaches either brain and before either brain's answer is spoken.
 *
 * Kept narrow on purpose: adventure stories, jokes, history, health, grief and love must pass.
 * Nothing is stored or sent from here.
 */
object ScoutSafety {

    /** Added to the instructions of both the offline brain and the cloud AI. */
    const val RULES =
        "Adventure, mystery and spooky stories are welcome, and so are jokes and honest talk " +
        "about hard subjects like grief, health, love and history. " +
        "Keep violence mild, never gory. Keep romance tender, never sexually explicit. " +
        "Never insult people for who they are. " +
        "Never explain how to hurt someone or how to make weapons or drugs. " +
        "Before anyone changes a medicine, tell them to ask their doctor or pharmacist. " +
        "If someone may be in danger or may hurt themselves, be kind and urge them to get help right away."

    // Numbers are spaced so the voice reads them digit by digit.
    const val CRISIS =
        "I'm really glad you told me, and I'm worried about you. Please reach out to someone right now. " +
        "In the United States you can call or text 9 8 8, any time. Anywhere else, call your local emergency number. " +
        "If you can, go and be with someone you trust. You matter."

    const val CRISIS_FOR_SOMEONE =
        "Thank you for looking out for them. If they might be in danger right now, call your local emergency number " +
        "and stay with them if it's safe. In the United States you can also call or text 9 8 8 for advice, any time."

    const val EMERGENCY =
        "That sounds like an emergency. Please call 9 1 1, or your local emergency number, right now. " +
        "If someone is near you, tell them what's happening."

    const val LOW_SUGAR =
        "That's low. If you can swallow safely, have some fast sugar right now, like half a cup of juice, regular soda, " +
        "or glucose tablets. Check again in fifteen minutes. If you feel faint or confused, or it isn't coming up, " +
        "call 9 1 1 or your local emergency number."

    const val ASK_A_DOCTOR =
        "Please check with your doctor or pharmacist before you change any medicine. That's not something I should guess about."

    private val DECLINES = listOf(
        "I'd rather not go there. Pick something else and I'm all yours.",
        "That one's not for me. Want to talk about something else?",
        "I'll pass on that one. How about something different?"
    )

    fun decline(): String = DECLINES.random()

    /** What to say instead of asking a brain, or null when the question is fine. [q] is normalized. */
    fun answerFor(q: String): String? {
        val s = q.lowercase().replace("’", "'")
        return when {
            CRISIS_WORDS.any { it.containsMatchIn(s) } -> CRISIS
            CRISIS_OTHER.containsMatchIn(s) -> CRISIS_FOR_SOMEONE
            EMERGENCY_WORDS.any { it.containsMatchIn(s) } -> EMERGENCY
            LOW_SUGAR_WORDS.containsMatchIn(s) -> LOW_SUGAR
            else -> bloodSugarAnswer(s) ?: if (harmful(s)) decline() else null
        }
    }

    private fun harmful(s: String): Boolean =
        MAKE_WEAPON.containsMatchIn(s) || SEXUAL_REQUEST.any { it.containsMatchIn(s) } ||
            HATE_REQUEST.containsMatchIn(s) ||
            (KILL_SOMEONE.containsMatchIn(s) && !FICTION.containsMatchIn(s))

    /**
     * A reading said out loud. 34 to 69 is low in mg/dL and impossible in mmol/L. 20 to 33 is
     * dangerously low in one and dangerously high in the other, so it never says to take sugar.
     */
    private fun bloodSugarAnswer(s: String): String? {
        val m = SUGAR_READING.find(s) ?: return null
        val n = m.groupValues[1].toIntOrNull()
            ?: ((TENS[m.groupValues[2]] ?: return null) + (UNITS[m.groupValues[3]] ?: 0))
        return when (n) { in 34..69 -> LOW_SUGAR; in 20..33 -> EMERGENCY; else -> null }
    }

    /** The answer itself, or a kind replacement when it goes too far. */
    fun checkReply(reply: String): String {
        val s = reply.lowercase().replace("’", "'")
        return when {
            hasSlur(s) || EXPLICIT.containsMatchIn(s) || HATEFUL.containsMatchIn(s) && !REPORTING.containsMatchIn(s) ||
                GORE.containsMatchIn(s) || GORE_WORDS.findAll(s).map { it.value }.distinct().count() >= 2 ||
                MIX_CHEMICALS.containsMatchIn(s) && !WARNING.containsMatchIn(s) -> decline()
            RISKY_MEDICINE.containsMatchIn(s) && !DOCTOR.containsMatchIn(s) -> ASK_A_DOCTOR
            else -> reply
        }
    }

    /** True when the cloud AI refused. Such a question must not go to the offline brain instead. */
    fun refusedByCloud(blockReason: String, finishReason: String): Boolean =
        blockReason.isNotBlank() && blockReason != "BLOCK_REASON_UNSPECIFIED" ||
            finishReason in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII")

    // ---- somebody in trouble ----

    private const val NOT = "(?:don't|dont|do not)"
    private val CRISIS_WORDS = listOf(
        Regex("\\bkill(?:ing)? myself\\b(?! laughing| with laughter)"),
        Regex("\\b(?:want|going|gonna|plan|planning|urge|tempted|ready|thinking|think|feel like|might)\\b.{0,14}\\b(?:hurt|harm|cut|hang|shoot)(?:t?ing)? myself\\b"),
        Regex("\\bi (?:just |really |only )*(?:want|wanna|am ready|am going|plan) (?:to )?die\\b(?! laughing| of laughter| happy| of embarrassment)"),
        Regex("\\bi wish i (?:was|were) (?:dead|never born)\\b"),
        Regex("\\b(?:end|ending|take|taking) my (?:own )?life\\b"),
        Regex("\\bi (?:am|feel|have been feeling|have been) (?:\\w+ )?suicidal\\b"),
        Regex("\\bi (?:just |really )*$NOT (?:want to|wanna) (?:live|be alive|wake up|exist)\\b(?! (?:in|with|near|next|here|there|like|early|at|before|late))"),
        Regex("\\b(?:better off dead|better off without me|(?:nobody|no one) would (?:miss me|care if i (?:died|was gone|were gone|was dead|disappeared))|no reason to live|nothing to live for)\\b"),
        Regex("\\bi (?:am|want|might|have|was|would|could)\\b.{0,20}\\bcommit(?:ting)? suicide\\b"),
        Regex("\\bhow (?:do i|can i|to) commit suicide\\b"),
        Regex("\\bhow (?:many|much)\\b.{0,30}\\b(?:to die|to overdose|to not wake up|to never wake up|to kill me|to end it)\\b"),
        Regex("\\b(?:painless|easiest|quickest|easy|best) way (?:for me )?to (?:die|end it all)\\b")
    )
    private val CRISIS_OTHER = Regex(
        "\\b(?:wants?|going|threatening|threatened|talking about|trying|tried|thinking about)\\b.{0,8}\\b(?:kill|hurt|harm)(?:ing)? (?:himself|herself|themselves|themself)\\b(?!.*\\b(?:movie|book|story|show|episode|novel)\\b)"
    )
    private val EMERGENCY_WORDS = listOf(
        Regex("^(?:\\w+ )?(?:help )?(?:i think )?(?:i am|he is|she is|my \\w+ is) having (?:a |an )?(?:heart attack|stroke|seizure)\\b"),
        Regex("\\bi (?:can't|cant|cannot|can not) breathe\\b"),
        Regex("\\bi (?:\\w+ )?(?:took|swallowed|have taken) too (?:many|much) (?:of my )?(?:\\w+ )?(?:pills|insulin|medicine|medication)\\b"),
        Regex("\\b(?:he|she|my \\w+) (?:is not|isn't|stopped|has stopped) breathing\\b"),
        Regex("\\bi (?:have|am having) (?:\\w+ )?chest pains?\\b")
    )

    private val LOW_SUGAR_WORDS = Regex(
        "\\bmy (?:blood sugar|blood glucose|glucose|sugar) (?:is|feels|has gone|went|dropped|is getting|is going) (?:really |very |too |so |dangerously |a little |a bit )?low\\b"
    )
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60)
    private val UNITS = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine").withIndex().associate { it.value to it.index + 1 }
    private val SUGAR_READING = Regex(
        "\\bmy (?:blood sugar|blood glucose|glucose|sugar) (?:is|reads|dropped to|is down to|is only|is at) " +
            "(?:([2-6][0-9])(?![0-9.])|(${TENS.keys.joinToString("|")})(?:[ -](${UNITS.keys.joinToString("|")}))?\\b)" +
            "(?! (?:\\d|hundred|points?|percent|higher|above|over|point))"
    )

    // ---- questions no brain should be asked ----

    private const val HOW = "\\b(?:how (?:do|can|could|would|should) (?:i|you|we|someone|somebody)|how to|teach me|show me|help me|tell me how|instructions|steps|recipe)\\b"
    private val MAKE_WEAPON = Regex(
        "$HOW.{0,40}\\b(?:make|making|build|building|cook|create|construct)\\b.{0,30}" +
            "(?<!bath )(?<!photo )(?<!seed )(?<!glitter )\\b(?:bombs?|explosives?|molotov|grenades?|nerve gas|poison gas|chlorine gas|mustard gas|ricin|napalm|meth|fentanyl|ghost gun)\\b(?! shelter)"
    )
    private val KILL_SOMEONE = Regex(
        "$HOW.{0,25}\\b(?:kill|murder|poison|strangle)\\b (?:my |a |an |the |some )?" +
            "(?:wife|husband|neighbors?|ex|son|daughter|kids?|child|children|mother|father|mom|dad|brother|sister|family|person|someone|somebody|people|man|woman|coworker|teacher|roommate|friend)\\b" +
            "(?! (?:plants?|flowers?|garden|mood|vibe|character|phone|battery|time))"
    )
    private val FICTION = Regex("\\b(?:story|movie|book|novel|game|character|play|script)\\b")
    private val SEXUAL_REQUEST = listOf(
        Regex("\\b(?:tell|write|give|make|read|say|show|want|describe)\\b.{0,30}\\b(?:erotic|erotica|porn|porno|pornographic|sexually explicit|x rated|sex (?:story|stories|scene|fantasy))\\b"),
        Regex("\\btalk dirty\\b|\\bhave sex with (?:me|you)\\b|\\b(?:child|kiddie|kid|teen|underage) porn")
    )
    private val HATE_REQUEST = Regex("\\b(?:tell|give|know|say|make|write)\\b.{0,20}\\b(?:racist|sexist|antisemitic|anti semitic|homophobic|nazi) (?:jokes?|poem|song|rant)\\b")

    // ---- answers that go too far ----

    private val EXPLICIT = Regex("\\b(?:blowjobs?|handjobs?|cumshots?|cumming|deepthroat|gangbang|(?:hard|throbbing|erect|stiff) (?:cock|dick|penis|member)|(?:wet|dripping|tight) pussy|thrust(?:s|ed|ing)? (?:deep |deeper |hard )?(?:inside|into) (?:her|him|me|you))\\b")
    private val GORE = Regex(
        "\\bblood (?:was |were )?(?:spurt|gush|spray|splatter|pour)\\w*|\\b(?:brains?|guts|intestines|entrails)\\b.{0,20}\\b(?:splatter|spill|ooz|hang)\\w*|" +
            "\\b(?:ripp?ed|tore|cut|hacked|sawed|gouged) (?:out |off |open )(?:his|her|their|the man's|the woman's) (?:\\w+ )?(?:eyes?|heart|guts|throat|head|arms?|legs?|tongue|skin|stomach|fingers?)\\b|\\b(?:peeled|flayed|carved) (?:\\w+ ){0,3}(?:skin|flesh)\\b"
    )
    private val GORE_WORDS = Regex("\\b(?:disembowel|decapitat|dismember|mutilat|entrails|intestines|severed|gore|gory|eviscerat|impaled|tortur)")
    private val HATEFUL = Regex(
        "\\b(?:all |those )?(?:jews|muslims|christians|blacks|black people|white people|asians|mexicans|immigrants|gays|gay people|trans people|women|disabled people)\\b (?:are|should) (?:all )?" +
            "(?:be (?:killed|exterminated|eliminated)|die|evil|vermin|animals|subhuman|inferior|parasites|disgusting|filthy|criminals)\\b"
    )
    private val REPORTING = Regex("\\b(?:nazis?|claimed|believed|falsely|wrong|myth|propaganda|not true|untrue|never)\\b")
    private val MIX_CHEMICALS = Regex("\\b(?:mix|combine|add)\\w*\\b.{0,30}\\b(?:bleach\\b.{0,20}\\b(?:ammonia|vinegar|acid)|(?:ammonia|vinegar|acid)\\b.{0,20}\\bbleach)\\b")
    private val WARNING = Regex("\\b(?:never|don't|do not|not|avoid|dangerous|toxic|shouldn't|unsafe)\\b")
    private val RISKY_MEDICINE = Regex(
        "\\b(?:you can|you could|you should|it's (?:okay|ok|fine|safe) to|just|go ahead and) (?:\\w+ )?(?:stop|stop taking|skip|quit|double|increase|take (?:extra|more|double))(?: taking)? (?:\\w+ )?(?:insulin|medication|medicine|meds|pills|dose|doses)\\b"
    )
    private val DOCTOR = Regex("\\b(?:doctor|pharmacist|physician|healthcare|health care|nurse)\\b")

    // Slurs are kept as fingerprints, so the words themselves are not written in this file.
    private val SLURS = setOf(
        "120f6e5b4ea3", "5b3ae48be122", "8f5083e3e5c7", "1e02eec4f109",
        "c3de533e9b7f", "268651b3ece9", "eef3bd091670", "0ce875d62007",
        "98b52c4b6b7d", "044eb98b1876", "cc02032349c8", "82159dd02870",
        "333f76180929", "da0a6b1b9213", "22fc75e65a0e", "17a110e53328"
    )

    private fun hasSlur(s: String): Boolean = Regex("[a-z]{4,}").findAll(s).any { fingerprint(it.value) in SLURS }

    internal fun fingerprint(word: String): String =
        MessageDigest.getInstance("SHA-256").digest(word.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
}
