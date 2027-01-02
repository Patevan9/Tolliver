package com.example.scoutface.brain

/**
 * When to show new people how to begin. Asked once a second. Permission pop-ups and the download
 * screen cover his face on the first start, so time only counts while nothing is in front of him,
 * and the hint is finished only after it has been seen for [SHOW_TICKS] in one go.
 */
class ScoutStartHint {
    enum class Do { WAIT, SHOW, DONE }

    private var clearTicks = 0

    fun tick(faceInFront: Boolean): Do {
        clearTicks = if (faceInFront) clearTicks + 1 else 0
        return when {
            clearTicks <= SETTLE_TICKS -> Do.WAIT
            clearTicks <= SETTLE_TICKS + SHOW_TICKS -> Do.SHOW
            else -> Do.DONE
        }
    }

    companion object {
        /** In scout_prefs: the hint was on screen for its whole time. */
        const val PREF_SEEN = "start_hint_seen"
        const val TICK_MS = 1000L
        const val SETTLE_TICKS = 2
        const val SHOW_TICKS = 12

        fun text(name: String): String = "Say \"$name\" to start talking\n→  Swipe right for Settings"
    }
}
