package com.example.scoutface.brain

/** "I'm not Leo", "that's not Leo", "stop calling me Leo": the face in view is not who he said. */
object ScoutNotMe {
    private const val END = "(?: (?:please|again|anymore|now))*(?:,? (?:i'm|i am|my name is|it's|it is|this is|that's|that is|he is|she is) .*)?$"
    private val WRONG_NAME = listOf(
        Regex("\\b(?:i'm|i am|im|that's|that is|thats|this is|it's|it is|my name is|my name's|my name isn't|this isn't|that isn't) (?:not )?([a-z]+)$END"),
        Regex("\\b(?:stop calling|don't call|do not call|quit calling) me ([a-z]+)$END"),
        Regex("\\byou (?:called|just called|keep calling) me ([a-z]+)(?: again)?$")
    )

    /** The name he should not have used, or null. The caller checks it is somebody he knows. */
    fun parse(text: String): String? {
        val s = text.lowercase().replace('\u2019', '\'').replace("?", "").trim()
        WRONG_NAME[0].find(s)?.let { if (it.value.contains(" not ") || it.value.contains("n't ")) return it.groupValues[1] }
        return WRONG_NAME.drop(1).firstNotNullOfOrNull { it.find(s)?.groupValues?.get(1) }
    }
}
