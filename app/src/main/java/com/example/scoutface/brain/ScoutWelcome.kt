package com.example.scoutface.brain

/** What he says once to somebody new, and after he is given another name. Callers pass the name he has now. */
object ScoutWelcome {
    /** In scout_prefs: he has said his welcome all the way through, or was stopped by a tap. */
    const val PREF_WELCOMED = "welcome_spoken"

    /** In scout_prefs: Settings gave him a new name and he has not said so yet. */
    const val PREF_RENAMED = "robot_name_changed"

    fun firstWelcome(name: String): String =
        "Hi! I'm $name. Just look at me and say hello, or ask me a question. You can also call me by my name."

    fun renamed(name: String): String = "From now on, you can call me $name."
}
