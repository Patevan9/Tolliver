package com.example.scoutface

import android.app.AlertDialog
import android.content.Context

/**
 * Nothing goes online until the person has read what is sent and said yes. Checked where
 * online features are used, not only where they are switched on, so no other route
 * (a voice command, an old setting) can skip it.
 */
object OnlineConsent {

    // Raise the number if more is ever sent than the text below says: everyone is asked again.
    private const val PREF_AGREED = "online_consent_v1"

    private fun prefs(context: Context) = context.getSharedPreferences("scout_prefs", Context.MODE_PRIVATE)

    fun given(context: Context): Boolean = prefs(context).getBoolean(PREF_AGREED, false)

    fun ask(context: Context, onAnswer: (Boolean) -> Unit) {
        AlertDialog.Builder(context)
            .setTitle("Before Tolliver goes online")
            .setMessage(
                "Online Features are optional. He works without them.\n\n" +
                "What is sent:\n" +
                "  · Cloud AI, only if you add your own Google Gemini key: your question and up to " +
                "6 recent chat messages go to Google. They can include names or personal things " +
                "just said by anyone he heard.\n" +
                "  · Weather: your approximate location goes to the U.S. National Weather Service.\n\n" +
                "What is never sent:\n" +
                "  · His saved memories, camera pictures or face data\n\n" +
                "With a free Gemini key, Google may use what is sent to improve its products, and " +
                "people may review it. Google may charge you if you use a paid key. Google requires you " +
                "to be 18 or older to use a Gemini key.\n\n" +
                "You can turn this off at any time."
            )
            .setPositiveButton("I agree") { _, _ ->
                prefs(context).edit().putBoolean(PREF_AGREED, true).apply()
                onAnswer(true)
            }
            .setNegativeButton("Stay offline") { _, _ -> onAnswer(false) }
            .setOnCancelListener { onAnswer(false) }
            .show()
    }
}
