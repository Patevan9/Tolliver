package com.example.scoutface

import com.example.scoutface.brain.ScoutReplyReport
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends one approved report to the owner's Google Form (owner approved December 29, 2026).
 * Only the preview screen's Send button may call this. The form's questions must stay in
 * place: deleting and re-adding one gives it a new number, and its default confirmation
 * message is how we know a report really arrived.
 */
object ReplyReportSender {

    private const val FORM =
        "https://docs.google.com/forms/d/e/1FAIpQLSfDJQE8Wbe79UsZrBcOoAmz9o7XgJy_u51IkvZFcDkcEtsOJw/formResponse?hl=en"
    private const val RECORDED = "response has been recorded"
    private const val TIMEOUT_MS = 15_000

    private val FIELDS = ScoutReplyReport.Fields(
        reason = "entry.2117298696",
        reply = "entry.1890554948",
        note = "entry.1120581156",
        appVersion = "entry.350789211"
    )

    /** Blocks; call off the main thread. True only when Google says it was recorded. */
    fun send(report: ScoutReplyReport): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            val c = URL(FORM).openConnection() as HttpURLConnection
            connection = c
            c.requestMethod = "POST"
            c.doOutput = true
            c.instanceFollowRedirects = false // a closed form redirects: that is not success
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            c.setRequestProperty("Accept-Language", "en")
            c.outputStream.use { it.write(report.formBody(FIELDS).toByteArray(Charsets.UTF_8)) }
            c.responseCode == HttpURLConnection.HTTP_OK &&
                c.inputStream.bufferedReader().use { it.readText() }.contains(RECORDED)
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
}
