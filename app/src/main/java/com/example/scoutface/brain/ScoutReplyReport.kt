package com.example.scoutface.brain

import java.net.URLEncoder

/**
 * One report about something the companion said. Holds only what the person saw and approved
 * on the preview screen: never names, face data, memories or other conversation.
 */
data class ScoutReplyReport(
    val reason: String,
    val reply: String,
    val note: String,
    val appVersion: String
) {
    /** The report as the form expects it. [fields] are the form's own box names, in order. */
    fun formBody(fields: Fields): String = listOf(
        fields.reason to reason,
        fields.reply to reply,
        fields.note to note,
        fields.appVersion to appVersion
    ).joinToString("&") { (name, value) -> enc(name) + "=" + enc(value.trim().take(MAX_CHARS)) }

    data class Fields(val reason: String, val reply: String, val note: String, val appVersion: String)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    companion object {
        const val MAX_CHARS = 4000
    }
}
